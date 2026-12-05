package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.ServiceVisits.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.person.ScheduleBook;
import com.simblocktower.foundation.person.ScheduleBook.*;
import java.nio.file.*;
import java.util.*;

/** Actual agenda, service and trip reducers. Ports are synthetic proof, not physical acceptance. */
public final class ScheduledServiceSuite {
    private static int checks,groups;
    private static final Set<Mode> WALK=Set.of(Mode.WALK);
    private static final ReceptionBook.Qualification Q=s->true;
    private static final ReceptionBook.Presence P=(p,n)->true;
    private static UUID node(int t,int n){return new UUID(905,10000+t*100+n);}
    private static UUID room(int t){return new UUID(906,t);}
    private static UUID person(int t){return new UUID(945,t);}
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_SCHEDULED_SERVICE "+why);}
    private static void setup(BusinessEconomySuite.H h,int t,int staffed,int anchor)throws Exception{setup(h,t,staffed,anchor,1000,ServiceBook.Kind.FAST_FOOD);}
    private static void setup(BusinessEconomySuite.H h,int t,int staffed,int anchor,long fee,ServiceBook.Kind kind)throws Exception{
        ServiceVisitSuite.setup(h,t,staffed,fee,0,0,kind);
        var p=h.run(()->h.r.people.planCreate(person(t),"Resident "+t,Depth.PERSISTENT,node(t,anchor)));
        h.run(()->h.r.people.planEmployment(p.id(),p.revision(),new Job(Employment.TOWER,new TowerId(new UUID(905,t)),"OFFICE_WORKER")));
    }
    private static List<Window> plan(int t){return List.of(new Window(0,30,Kind.SERVICE_NEED,room(t)),new Window(30,75,Kind.WORK,node(t,0)),new Window(80,99,Kind.SERVICE_OPTIONAL,room(t)));}
    private static void schedule(BusinessEconomySuite.H h,int t)throws Exception{h.run(()->h.r.schedules.planReplace(person(t),0,100,2,plan(t)));}
    private static SimulationDriver driver(BusinessEconomySuite.H h,ReceptionBook.Presence presence,CompletionProof complete,java.util.function.Predicate<Visit> noPurchase){
        return h.r.driver(new SimulationDriver.Ports(Q,(a,b,c)->CashTypes.RevenueProof.UNKNOWN,(a,b)->false,(a,b)->true,null,0,null,0,null,new ServiceVisits.Ports(presence,complete,noPurchase),1),WALK,128);
    }
    private static SimulationDriver driver(BusinessEconomySuite.H h){return driver(h,P,(v,r,w,n)->true,v->true);}
    private static void pump(SimulationDriver d,long target){long limit=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(20);for(;;){var r=d.pump(target,10000);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>limit)throw new AssertionError("scheduled driver "+r);Thread.yield();}}
    private static void recurrence()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h,1,1,5);setup(h,2,1,0);schedule(h,1);schedule(h,2);int base=h.r.people.size();var d=driver(h);
            pump(d,20);ok(h.r.visits.stats(room(1)).served()==1&&h.r.visits.stats(room(2)).served()==1,"at corridor admission re-arms sweep; both paid");
            pump(d,70);ok(h.r.people.require(person(1)).anchor().equals(node(1,0))&&h.r.people.require(person(2)).anchor().equals(node(2,0)),"work next, not just planned visit");
            pump(d,230);for(int t=1;t<=2;t++)ok(h.r.visits.stats(room(t)).equals(new Stats(5,0,5000)),"recurring needs and optional visits once per window");
            ok(h.r.visits.admittedThrough()==10&&h.r.visits.activeCount()==0&&h.r.people.size()==base&&h.r.people.admittedThrough()==0,"no generated persons, same identity");
            for(int t=1;t<=2;t++)ok(h.r.visits.needStats(person(t),ServiceBook.Kind.FAST_FOOD).equals(new NeedStats(3,0,0)),"only need windows, not optional visits, count toward needs");
            for(int t=1;t<=2;t++)ok(h.r.cash.source(new CashTypes.SourceKey(room(t),1)).orElseThrow().local()==5000,"exact normal service income");
        }
        pass("two towers, five recurring need/optional visits each, work windows, initial at corridor, exact normal fees, no duplicate person");
    }
    private static void expire(Path dir)throws Exception{
        Path file=dir.resolve("expiry"),cp=dir.resolve("expiry-cp");
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h,1,0,0);setup(h,2,1,0);schedule(h,1);schedule(h,2);
            // Hold physical presence for customer 1 until after the scheduled window. Route and identity stay valid.
            var d=driver(h,(p,n)->!p.id().equals(person(1)),(v,r,w,n)->true,v->!v.person().equals(person(1)));
            pump(d,29);var a=h.r.visits.visit(1).orElseThrow();ok(a.phase()==Phase.APPROACH&&a.activityUntil()==30,"approach window boundary persisted");
            pump(d,70);ok(h.r.visits.interrupted(a.serial())&&h.r.visits.stats(room(1)).earned()==0,"expiry with unresolved purchase cannot clear");
            ok(h.r.visits.stats(room(2)).served()==1&&h.r.people.require(person(2)).anchor().equals(node(2,0)),"other tower works");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(cp);
        }
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            var a=h.r.visits.visit(1).orElseThrow();ok(a.activityUntil()==30&&h.r.visits.interrupted(1),"same visit/cutoff and unresolved outcome restored");
            pump(driver(h),75);ok(h.r.visits.retired(1)&&h.r.visits.stats(room(1)).equals(new Stats(0,1,0)),"verified no-purchase then ordinary exit");
            ok(h.r.people.person(person(1)).isPresent(),"persistent resident retained");
            ok(h.r.visits.needStats(person(1),ServiceBook.Kind.FAST_FOOD).equals(new NeedStats(0,1,0))&&h.r.visits.needStats(person(2),ServiceBook.Kind.FAST_FOOD).equals(new NeedStats(1,0,0)),"separate need outcomes survive checkpoint and resolution");
        }
        pass("window expiry in approach, unresolved purchase, independent tower, real checkpoint and verified ordinary exit");
    }
    private static void insufficient()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h,1,1,5);
            h.run(()->h.r.schedules.planReplace(person(1),0,100,1,List.of(new Window(0,10,Kind.SERVICE_NEED,room(1)),new Window(10,80,Kind.WORK,node(1,0)))));
            // Service takes 10; the travel from corridor to station makes it impossible to finish by 10.
            pump(driver(h),40);ok(h.r.visits.stats(room(1)).equals(new Stats(0,1,0))&&h.r.visits.retired(1),"cannot start service that necessarily overruns work window");
            ok(h.r.people.require(person(1)).anchor().equals(node(1,0)),"work receives next agenda");
            ok(h.r.cash.source(new CashTypes.SourceKey(room(1),1)).isEmpty(),"no fee for missed service");
        }
        pass("insufficient remaining time at internal station, abandoned without fee, next work trip");
    }
    private static void denied()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h,1,1,0);schedule(h,1);
            h.reject(()->Transition.of(false,h.r.visits.planScheduled(room(1),person(1),30,Purpose.NEED,Q,WALK,128).orElseThrow()));
            var s=h.r.schedules.schedule(person(1)).orElseThrow();
            h.reject(()->h.r.schedules.planWake(person(1),s.revision(),s.agendaGeneration(),WALK,128,(p,w,u,m,b)->h.r.visits.planScheduled(w.destination(),p.id(),u+1,Purpose.NEED,Q,m,b)));
            h.reject(()->h.r.schedules.planReplace(person(1),1,100,2,List.of(new Window(0,30,Kind.SERVICE_NEED,node(1,5)))));
            h.reject(()->h.r.schedules.planReplace(person(1),1,100,2,List.of(new Window(0,30,Kind.WORK,node(1,0)),new Window(20,40,Kind.SERVICE_OPTIONAL,room(1)))));
            var r=h.r.services.room(room(1)).orElseThrow();h.run(()->h.r.services.planDisable(room(1),r.revision(),new com.simblocktower.foundation.tower.TowerRegistry.Actor(new UUID(905,101),false)));
            var d=driver(h);pump(d,25);ok(h.r.visits.admittedThrough()==0&&h.r.trips.trip(person(1)).isEmpty(),"closed room never starts trip or visit");
            pump(d,50);ok(h.r.schedules.schedule(person(1)).orElseThrow().outcome()==ScheduleBook.Outcome.AT_LOGICAL_ANCHOR,"work independent of missed need");
            pump(d,99);ok(h.r.visits.needStats(person(1),ServiceBook.Kind.FAST_FOOD).equals(new NeedStats(0,0,1))&&h.r.visits.stats(room(1)).equals(new Stats(0,0,0)),"one unadmitted need, optional failure not a penalty, no fake room visit");
            h.reject(()->Transition.of(false,h.r.visits.planMissedNeed(person(1),room(1))));
        }
        pass("invalid room target, overlapping work, closed service and missed opportunity");
    }
    private static void activeCutoff()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h,1,1,5);setup(h,2,1,5);schedule(h,1);schedule(h,2);
            var unpaid=new HashSet<>(Set.of(person(1)));var d=driver(h,P,(v,r,w,n)->!v.person().equals(person(1)),v->!unpaid.contains(v.person()));
            pump(d,20);var a=h.r.visits.visit(1).orElseThrow();ok(a.phase()==Phase.SERVING&&a.due()<30,"active service waiting for outcome");
            ok(h.r.visits.nextFutureDue().orElseThrow()==30,"scheduled cutoff indexed even after service due");
            pump(d,45);ok(h.r.visits.interrupted(1)&&h.r.visits.stats(room(1)).equals(new Stats(0,0,0)),"window expiry does not invent a successful or failed purchase");
            h.reject(()->h.r.visits.planComplete(1,a.revision(),Q,P,(v,r,w,n)->true));
            ok(h.r.visits.stats(room(2)).served()==1&&h.r.people.require(person(2)).anchor().equals(node(2,0)),"other tower continues");
            unpaid.clear();pump(d,70);ok(h.r.visits.retired(1)&&h.r.visits.needStats(person(1),ServiceBook.Kind.FAST_FOOD).equals(new NeedStats(0,1,0)),"no-purchase proof resolves interruption without fee");
            ok(h.r.people.require(person(1)).anchor().equals(node(1,0)),"late work trip, no teleport or double-booking");
        }
        pass("serving cutoff, missing completion proof, indexed wake, later explicit no-purchase resolution and work");
    }
    private static void medical()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h,1,1,0,0,ServiceBook.Kind.MEDICAL);setup(h,2,0,0,0,ServiceBook.Kind.MEDICAL);
            for(int t=1;t<=2;t++){final int k=t;h.run(()->h.r.schedules.planReplace(person(k),0,100,2,List.of(new Window(0,30,Kind.SERVICE_NEED,room(k)),new Window(30,75,Kind.WORK,node(k,0)))));}
            pump(driver(h),150);
            ok(h.r.visits.needStats(person(1),ServiceBook.Kind.MEDICAL).equals(new NeedStats(2,0,0))&&h.r.visits.stats(room(1)).equals(new Stats(2,0,0)),"medical service with staff fulfils actual needs, no fee configured");
            ok(h.r.visits.needStats(person(2),ServiceBook.Kind.MEDICAL).equals(new NeedStats(0,2,0))&&h.r.visits.stats(room(2)).equals(new Stats(0,2,0)),"medical facility without staff cannot satisfy need");
            for(int t=1;t<=2;t++)ok(h.r.cash.source(new CashTypes.SourceKey(room(t),1)).isEmpty(),"no income from free care or unserved patients");
        }
        pass("medical needs with actual staffed vs unstaffed capacity, repeated unmet evidence and no invented income");
    }
    private static void migration(Path dir)throws Exception{
        var original=Path.of("VERIFIERING/compatibility/i15a-legacy-service-schedule-checkpoint.bin");var copy=dir.resolve("legacy-copy");Files.copy(original,copy);
        try(var h=new BusinessEconomySuite.H(new FileJournal(copy))){
            var v=h.r.visits.visit(1).orElseThrow();ok(v.phase()==Phase.CORRIDOR&&v.purpose()==Purpose.GENERAL&&v.activityUntil()==Long.MAX_VALUE,"legacy active visit unchanged");
            ok(h.r.schedules.schedule(person(1)).orElseThrow().windows().getFirst().kind()==Kind.NEED,"legacy destination kind not reinterpreted");
            pump(driver(h),90);
            ok(h.r.visits.retired(1)&&h.r.visits.stats(room(1)).equals(new Stats(1,0,1000)),"old service completes exactly once");
            ok(h.r.people.require(person(1)).anchor().equals(node(1,0))&&h.r.visits.needStats(person(1),ServiceBook.Kind.FAST_FOOD).equals(new NeedStats(0,0,0)),"ordinary anchor trip never fabricated as fulfilled need");
        }
        try(var h=new BusinessEconomySuite.H(new FileJournal(copy))){ok(h.r.visits.stats(room(1)).served()==1&&h.r.visits.retired(1),"migrated journal suffix replay");}
        pass("actual I0.15a checkpoint with live service and legacy anchor schedule; suffix replay");
    }
    private static void lostAck(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();
        try(var h=new BusinessEconomySuite.H(disk)){
            setup(h,1,1,0);schedule(h,1);var s=h.r.schedules.schedule(person(1)).orElseThrow();
            disk.ambiguous=durable;disk.failOn=disk.calls+1;
            var t=h.lane.submit(()->h.r.schedules.planWake(person(1),s.revision(),s.agendaGeneration(),WALK,128,(p,w,u,m,b)->h.r.visits.planScheduled(w.destination(),p.id(),u,Purpose.NEED,Q,m,b))).orElseThrow();
            h.waitFor(t);ok(t.state()==AsyncCommandLane.State.UNKNOWN,"agenda admission unknown");
        }
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){
            ok(h.r.visits.visit(1).isPresent()==durable&&h.r.trips.trip(person(1)).isPresent()==durable,"visit + trip commit atomically");
            ok((h.r.schedules.schedule(person(1)).orElseThrow().outcome()==ScheduleBook.Outcome.ACTIVITY_ADMITTED)==durable,"agenda outcome same commit");
            pump(driver(h),25);ok(h.r.visits.admittedThrough()==1&&h.r.visits.stats(room(1)).equals(new Stats(1,0,1000)),"one admission and exact fee after retry");ok(h.r.visits.needStats(person(1),ServiceBook.Kind.FAST_FOOD).equals(new NeedStats(1,0,0)),"need result once after retry");
        }
        pass("agenda/visit/trip lost ACK durable="+durable);
    }
    public static void main(String[] args)throws Exception{var dir=Files.createTempDirectory("sbt-scheduled-service-");try{recurrence();expire(dir);insufficient();denied();activeCutoff();medical();lostAck(false);lostAck(true);migration(dir);}finally{try(var files=Files.walk(dir)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}System.out.printf("SCHEDULED_SERVICE_JVM_PASS %d checks / %d groups%n",checks+BusinessEconomySuite.fixtureChecks(),groups);}
}
