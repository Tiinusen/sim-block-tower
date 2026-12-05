package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.WasteBook.*;
import com.simblocktower.foundation.business.ServiceVisits.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry;
import com.simblocktower.foundation.core.Ids.TowerId;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.person.PersonRegistry.Depth;
import java.nio.file.*;
import java.util.*;

/** Production calendar, visit, hotel, and waste owners. All qualification/access ports are JVM fixtures. */
public final class WasteSuite {
    private static int checks,groups;
    private static final Set<Mode> WALK=Set.of(Mode.WALK);
    private static final ReceptionBook.Qualification Q=s->true;
    private static final ReceptionBook.Presence P=(p,n)->true;
    private static final Profile PROFILE=new Profile("fixture-only",5,7,30,4);
    private static UUID node(int tower,int n){return new UUID(905,10000+tower*100+n);}
    private static UUID room(int tower){return new UUID(906,tower);}
    private static TowerId tower(int tower){return new TowerId(new UUID(905,tower));}
    private static UUID person(int tower){return new UUID(960,tower);}
    private static String series(int tower){return "waste-pickup/"+tower(tower).value();}
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_WASTE "+why);}
    private static void configure(BusinessEconomySuite.H h,int t)throws Exception{h.run(()->h.r.waste.planConfigure(tower(t),PROFILE));}
    private static Center center(BusinessEconomySuite.H h,int t,int n,long capacity)throws Exception{
        var section=h.section(t,n,BuildPlanRegistry.Kind.ROOM);h.run(()->h.r.builds.planRegister(section));
        var c=new Center(tower(t),section.id(),capacity);
        h.reject(()->h.r.waste.planCenter(c,Q));h.finish(section);h.reject(()->h.r.waste.planCenter(c,s->false));h.run(()->h.r.waste.planCenter(c,Q));return c;
    }
    private static Visit serving(BusinessEconomySuite.H h,int t,long serial)throws Exception{
        h.run(()->h.r.people.planCreate(person(t),"Resident",Depth.PERSISTENT,node(t,5)));
        var v=h.run(()->h.r.visits.planBegin(serial,room(t),person(t),1,Q));
        var queued=h.run(()->h.r.visits.planQueue(serial,v.revision(),Q,P));
        var admitted=h.run(()->h.r.visits.planAdmit(serial,queued.revision(),0,Q,P));
        h.arrive(h.run(()->h.r.visits.planTravel(serial,admitted.revision(),WALK,128)));
        return h.run(()->h.r.visits.planStart(serial,admitted.revision(),Q,P));
    }
    private static Transition<Visit> completion(BusinessEconomySuite.H h,Visit v){return h.r.visits.planComplete(v.serial(),v.revision(),Q,P,(a,b,c,n)->true);}
    private static SimulationDriver driver(BusinessEconomySuite.H h,WasteBook.AccessProof access){
        return h.r.driver(new SimulationDriver.Ports(Q,(a,b,c)->CashTypes.RevenueProof.UNKNOWN,(a,b)->false,(a,b)->true,null,0,null,0,null,new ServiceVisits.Ports(P,(a,b,c,n)->true,v->true),1,null,0,null,null,null,null,access),WALK,128);
    }
    private static void pump(SimulationDriver d,long target){long limit=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(20);for(;;){var r=d.pump(target,10000);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>limit)throw new AssertionError("waste driver "+r);Thread.yield();}}
    private static void flow(Path dir)throws Exception{
        Path f=dir.resolve("flow"),cp=dir.resolve("flow-cp");
        try(var h=new BusinessEconomySuite.H(new FileJournal(f))){
            ServiceVisitSuite.setup(h,1,1,1000);ServiceVisitSuite.setup(h,2,1,1000);configure(h,1);configure(h,2);
            var a=center(h,1,4,2);var b=center(h,1,5,3);
            h.reject(()->h.r.waste.planCenter(new Center(tower(2),a.section(),2),Q));
            h.reject(()->h.r.waste.planCenter(new Center(tower(1),h.section(1,3,BuildPlanRegistry.Kind.ROOM).id(),2),Q));
            h.reject(()->h.r.offices.planRegister(new OfficeBook.Layout(new UUID(961,1),tower(1),a.section(),node(1,0)),Q));
            h.reject(()->h.r.commissioning.planDeclare(RoomCommissioning.Intent.office(new OfficeBook.Layout(new UUID(961,2),tower(1),a.section(),node(1,0)))));
            h.reject(()->h.r.waste.planConfigure(tower(1),new Profile("fixture-only",6,7,30,4)));
            var v1=serving(h,1,1);var v2=serving(h,2,2);h.advance(Math.max(v1.due(),v2.due()));
            h.reject(()->Transition.of(false,Event.of("waste.generate.v1",tower(1).value(),Source.SERVICE,5)));
            h.reject(()->{var c=completion(h,v1);return Transition.of(false,c.events().stream().filter(e->!e.kind().equals("waste.generate.v1")).toList());});
            h.run(()->completion(h,v1));h.run(()->completion(h,v2));
            h.reject(()->completion(h,v1));
            ok(h.r.waste.balance(tower(1)).equals(new Balance(5,0))&&h.r.waste.balance(tower(2)).equals(new Balance(5,0)),"actual service atomically creates waste, including tower without center");
            ok(h.r.visits.stats(room(1)).earned()==1000&&h.r.visits.stats(room(2)).earned()==1000,"unchanged monetary outcome");
            var access=h.r.waste.capacity(tower(1),h.now(),Q,(c,d)->c.equals(a)?Access.AVAILABLE:Access.UNKNOWN);
            ok(access.equals(new Capacity(2,true)),"unknown center cannot certify capacity");
            var currentAccess=new Access[]{Access.AVAILABLE};var d=driver(h,(c,tick)->currentAccess[0]);pump(d,30);
            ok(h.r.waste.balance(tower(1)).equals(new Balance(5,4))&&h.r.waste.balance(tower(2)).equals(new Balance(5,0)),"truck limit, no center no pickup");
            ok(h.r.waste.latest(tower(1)).orElseThrow().capacity()==5,"adjacency/access fixture certifies both centers");
            h.run(()->h.r.waste.planRemoveCenter(tower(1),a.section()));h.run(()->h.r.waste.planRemoveCenter(tower(1),b.section()));
            ok(h.r.waste.balance(tower(1)).backlog()==1,"decommission cannot delete waste");
            center(h,2,4,8);currentAccess[0]=Access.UNKNOWN;pump(d,60);
            ok(h.r.waste.balance(tower(2)).removed()==0&&h.r.waste.latest(tower(2)).orElseThrow().unknown(),"missing evidence not a pickup");
        }
        try(var r=new SimulationRoot(new FileJournal(f))){r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(h.r.waste.balance(tower(1)).backlog()==1&&h.r.waste.balance(tower(2)).backlog()==5,"checkpoint retains backlog");
            pump(driver(h,(c,d)->Access.AVAILABLE),120);
            ok(h.r.waste.balance(tower(2)).equals(new Balance(5,5)),"two later logical pickups, no truck body needed");
            ok(h.r.waste.balance(tower(1)).equals(new Balance(5,4)),"other tower's legitimate lack of capacity independent");
            ok(h.r.waste.latest(tower(2)).orElseThrow().generation()==3&&h.r.calendar.series(series(2)).orElseThrow().due().orElseThrow()==150,"one occurrence per interval, recurring after recovery");
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.waste.balance(tower(2)).backlog()==0,"checkpoint plus suffix replay");}
        pass("two towers, actual service/earn/waste, center ownership, capacity and truck bound, UNKNOWN, removal, recurring pickup, checkpoint and suffix");
    }
    private static void hotel()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            HotelSuite.setup(h);h.run(()->h.r.waste.planConfigure(tower(1),new Profile("hotel-fixture",5,7,100,10)));
            var id=new UUID(920,4);var guest=new UUID(960,4);
            h.run(()->h.r.people.planCreate(guest,"Guest",Depth.VISITOR,node(1,0)));
            var r=h.r.hotels.room(id).orElseThrow();var reserve=h.run(()->h.r.hotels.planReserve(id,r.revision(),guest,Q));
            h.arrive(h.run(()->h.r.hotels.planGuestTrip(id,reserve.revision(),WALK,128)));
            var occupied=h.run(()->h.r.hotels.planCheckIn(id,reserve.revision(),Q,P));h.advance(occupied.due());
            h.reject(()->h.r.hotels.planCheckout(id,occupied.revision(),Q,P,(a,b)->false));
            ok(h.r.waste.balance(tower(1)).generated()==0,"no waste from unverified stay");
            h.reject(()->{var c=h.r.hotels.planCheckout(id,occupied.revision(),Q,P,(a,b)->true);return Transition.of(false,c.events().stream().filter(e->!e.kind().equals("waste.generate.v1")).toList());});
            h.run(()->h.r.hotels.planCheckout(id,occupied.revision(),Q,P,(a,b)->true));
            ok(h.r.waste.balance(tower(1)).equals(new Balance(7,0)),"completed stay generates configured waste exactly once");
            h.reject(()->h.r.hotels.planCheckout(id,occupied.revision(),Q,P,(a,b)->true));
        }
        pass("hotel checkout atomically produces waste, absent completion and repeated checkout rejected");
    }
    private static void lostAck(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();
        try(var h=new BusinessEconomySuite.H(disk)){
            ServiceVisitSuite.setup(h,1,1,1000);configure(h,1);center(h,1,4,8);var v=serving(h,1,1);h.advance(v.due());
            disk.ambiguous=durable;disk.failOn=disk.calls+1;
            var ticket=h.lane.submit(()->completion(h,v)).orElseThrow();h.waitFor(ticket);ok(ticket.state()==AsyncCommandLane.State.UNKNOWN,"service ACK unknown");
        }
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){
            ok(h.r.waste.balance(tower(1)).generated()==(durable?5:0)&&h.r.visits.stats(room(1)).earned()==(durable?1000:0),"waste and payment same durability");
            if(!durable){var v=h.r.visits.visit(1).orElseThrow();h.run(()->completion(h,v));}
            // Advance exactly to pickup deadline, without running due work yet.
            h.run(()->h.r.calendar.planAdvance(30,100,false));
            h.reject(()->h.r.calendar.planComplete(series(1),0,OptionalLong.of(60),List.of(),"FORGED"));
            var plan=h.r.calendar.series(series(1)).orElseThrow();
            disk.ambiguous=durable;disk.failOn=disk.calls+1;
            var ticket=h.lane.submit(()->h.r.waste.planDue(tower(1),plan.generation(),Q,(c,d)->Access.AVAILABLE)).orElseThrow();h.waitFor(ticket);ok(ticket.state()==AsyncCommandLane.State.UNKNOWN,"pickup ACK unknown");
        }
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){
            ok(h.r.waste.balance(tower(1)).removed()==(durable?4:0)&&h.r.calendar.series(series(1)).orElseThrow().generation()==(durable?1:0),"pickup and recurrence same durability");
            var d=driver(h,(c,tick)->Access.AVAILABLE);pump(d,30);ok(h.r.waste.balance(tower(1)).equals(new Balance(5,4)),"one pickup after retry");
            pump(d,60);ok(h.r.waste.balance(tower(1)).equals(new Balance(5,5)),"next pickup removes only remainder");
        }
        pass("service and pickup lost ACK durable="+durable);
    }
    private static void migration(Path dir)throws Exception{
        Path cp=dir.resolve("legacy");Files.copy(Path.of("VERIFIERING/compatibility/i15b-active-service-checkpoint.bin"),cp);
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(h.r.waste.profile(tower(1)).isEmpty()&&h.r.waste.balance(tower(1)).equals(new Balance(0,0)),"new additive module initially empty");
            ok(h.r.visits.visit(1).orElseThrow().phase()==Phase.CORRIDOR,"actual legacy visit retained");
            configure(h,1);center(h,1,4,8);pump(driver(h,(c,d)->Access.AVAILABLE),60);
            ok(h.r.visits.stats(room(1)).earned()==1000&&h.r.waste.balance(tower(1)).equals(new Balance(5,5)),"legacy visit completed with new profile, no double money or waste");
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.waste.balance(tower(1)).equals(new Balance(5,5)),"legacy checkpoint plus new schema suffix replays");}
        pass("actual I0.15b checkpoint migration and new suffix");
    }
    private static void workRound(){
        var r=new WorkRound();r.reset(2,5);for(int i=0;i<2;i++){ok(r.available(),"first batch");r.take();}
        ok(!r.available()&&r.refill(2,()->{throw new AssertionError("must not recount midround");}),"resume original round");r.take();r.take();
        ok(r.refill(2,()->0),"final candidate");r.take();ok(!r.refill(2,()->5)&&r.settled(),"blocked round stops");
        r.wake();ok(!r.settled()&&r.refill(2,()->1),"real admission wakes settled round");r.take();r.progress();ok(r.refill(2,()->1),"durable progress permits another round");r.take();ok(!r.refill(2,()->1),"no perpetual retries");
        pass("shared transient round budgets, no busy loop, real wake and progress");
    }
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("sbt-waste-");try{workRound();flow(dir);hotel();lostAck(false);lostAck(true);migration(dir);}finally{try(var files=Files.walk(dir)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}
        System.out.printf("WASTE_JVM_PASS %d checks / %d groups%n",checks+BusinessEconomySuite.fixtureChecks(),groups);
    }
}
