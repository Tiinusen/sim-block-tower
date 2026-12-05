package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.SourceKey;
import com.simblocktower.foundation.business.ServiceVisits.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.*;
import java.util.*;

public final class ServiceVisitSuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(905,n);}
    private static TowerId tower(int t){return new TowerId(id(t));}
    private static Actor member(int t){return new Actor(id(100+t),false);}
    private static UUID node(int t,int n){return id(10000+t*100+n);}
    private static UUID room(int t){return new UUID(906,t);}
    private static UUID manager(int t){return new UUID(906,t+100);}
    private static UUID worker(int t,int station){return new UUID(906,t*10+station+200);}
    private static final ReceptionBook.Qualification Q=s->true;
    private static final ReceptionBook.Presence P=(p,n)->true;
    private static final Set<Mode> WALK=Set.of(Mode.WALK);
    private static final ServiceVisits.CompletionProof DONE=(v,r,s,n)->true;
    private static void ok(boolean b,String label){checks++;if(!b)throw new AssertionError(label);}
    private static void pass(String s){groups++;System.out.println("PASS_JVM_SERVICE "+s);}
    private static void createStaff(BusinessEconomySuite.H h,UUID id,UUID anchor,TowerId tower,String role)throws Exception{
        var p=h.run(()->h.r.people.planCreate(id,role,Depth.PERSISTENT,anchor));
        h.run(()->h.r.people.planEmployment(id,p.revision(),new Job(Employment.TOWER,tower,role)));
    }
    static void setup(BusinessEconomySuite.H h,int t,int staffed,long fee)throws Exception{setup(h,t,staffed,fee,0,0);}
    private static void setup(BusinessEconomySuite.H h,int t,int staffed,long fee,long open,long close)throws Exception{setup(h,t,staffed,fee,open,close,ServiceBook.Kind.FAST_FOOD);}
    static void setup(BusinessEconomySuite.H h,int t,int staffed,long fee,long open,long close,ServiceBook.Kind kind)throws Exception{
        h.setup(t,4,64);
        var section=h.section(t,3,BuildPlanRegistry.Kind.ROOM);
        h.run(()->h.r.builds.planRegister(section));h.finish(section);
        var layout=new ServiceBook.Layout(room(t),tower(t),section.id(),node(t,6),node(t,5),node(t,4),List.of(node(t,7),node(t,8)));
        var profile=new ServiceBook.Profile(kind,open,close,2,4,10,30,fee,"fixture");
        h.reject(()->h.r.services.planRegister(layout,profile,s->false));
        var r=h.run(()->h.r.services.planRegister(layout,profile,Q));
        h.reject(()->h.r.offices.planRegister(new OfficeBook.Layout(new UUID(908,t),tower(t),section.id(),node(t,6)),Q));
        createStaff(h,manager(t),node(t,6),tower(t),"SERVICE_MANAGER");
        h.reject(()->h.r.services.planActivate(room(t),r.revision(),member(t),manager(t),(x,y,z)->false,Q,P));
        h.run(()->h.r.services.planActivate(room(t),r.revision(),member(t),manager(t),(x,y,z)->true,Q,P));
        for(int i=0;i<staffed;i++){final int s=i;createStaff(h,worker(t,s),node(t,7+s),tower(t),"SERVICE_WORKER");h.run(()->h.r.services.planAssign(room(t),s,worker(t,s),0));}
    }
    private static Visit visit(BusinessEconomySuite.H h,long s){return h.r.visits.visit(s).orElseThrow();}
    private static Visit customer(BusinessEconomySuite.H h,int t,long serial,long personSerial)throws Exception{
        UUID person=managedId(personSerial);
        h.run(()->h.r.people.planCreateManaged(personSerial,"Customer "+personSerial,Depth.VISITOR,node(t,0)));
        var v=h.run(()->h.r.visits.planBegin(serial,room(t),person,1,Q));
        h.reject(()->h.r.visits.planQueue(serial,v.revision(),Q,P));
        h.arrive(h.run(()->h.r.visits.planTravel(serial,v.revision(),WALK,64)));
        return h.run(()->h.r.visits.planQueue(serial,v.revision(),Q,P));
    }
    private static UUID managedId(long n){return com.simblocktower.foundation.person.PersonRegistry.managedId(n);}
    private static Visit reserve(BusinessEconomySuite.H h,Visit v,int station)throws Exception{
        var inside=h.run(()->h.r.visits.planAdmit(v.serial(),v.revision(),station,Q,P));
        h.reject(()->h.r.visits.planStart(inside.serial(),inside.revision(),Q,P));
        h.arrive(h.run(()->h.r.visits.planTravel(inside.serial(),inside.revision(),WALK,64)));return inside;
    }
    private static Visit start(BusinessEconomySuite.H h,Visit v)throws Exception{return h.run(()->h.r.visits.planStart(v.serial(),v.revision(),Q,P));}
    private static Visit finish(BusinessEconomySuite.H h,Visit v)throws Exception{return h.run(()->h.r.visits.planComplete(v.serial(),v.revision(),Q,P,DONE));}
    private static void exit(BusinessEconomySuite.H h,Visit v)throws Exception{
        h.reject(()->h.r.visits.planExit(v.serial(),v.revision(),P));
        h.arrive(h.run(()->h.r.visits.planTravel(v.serial(),v.revision(),WALK,64)));
        h.run(()->h.r.visits.planExit(v.serial(),v.revision(),P));
        var person=h.r.people.require(v.person());h.run(()->h.r.population.planRetireVisitor(person.id(),person.revision(),p->true));
        ok(h.r.visits.retired(v.serial())&&h.r.people.retired(v.person()),"visit and person fenced after exit");
    }
    private static void flow(Path dir)throws Exception{
        Path file=dir.resolve("service-journal"),cp=dir.resolve("service-cp");
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h,1,1,500);setup(h,2,2,1000);
            var a=customer(h,1,1,1);var b=customer(h,1,2,2);var c=customer(h,1,3,3);
            final Visit firstB=b;h.reject(()->h.r.visits.planAdmit(firstB.serial(),firstB.revision(),0,Q,P));
            final Visit firstA=a;h.reject(()->h.r.visits.planAdmit(firstA.serial(),firstA.revision(),1,Q,P));
            var person=h.r.people.require(c.person());h.reject(()->h.r.population.planRetireVisitor(person.id(),person.revision(),p->true));
            a=reserve(h,a,0);b=reserve(h,b,0);final Visit c0=c;
            h.reject(()->h.r.visits.planAdmit(c0.serial(),c0.revision(),0,Q,P));
            final Visit b0=b;h.reject(()->h.r.visits.planStart(b0.serial(),b0.revision(),Q,P));
            a=start(h,a);final Visit a0=a;h.reject(()->h.r.visits.planComplete(a0.serial(),a0.revision(),Q,P,DONE));
            var d=reserve(h,customer(h,2,4,4),0);var e=reserve(h,customer(h,2,5,5),1);d=start(h,d);e=start(h,e);
            h.advance(Math.max(c.deadline(),Math.max(d.due(),e.due())));
            final Visit a1=a;h.reject(()->h.r.visits.planComplete(a1.serial(),a1.revision(),Q,P,(v,r,s,n)->false));
            h.reject(()->h.r.visits.planComplete(a1.serial(),a1.revision(),Q,(p,n)->!p.id().equals(worker(1,0)),DONE));
            final Visit c1=c;c=h.run(()->h.r.visits.planAbandon(c1.serial(),c1.revision(),false,Q,v->true));
            ok(c.outcome()==ServiceVisits.Outcome.ABANDONED,"corridor stress abandonment");
            final Visit b1=b;h.reject(()->h.r.visits.planAbandon(b1.serial(),b1.revision(),false,Q,v->true));
            a=finish(h,a);d=finish(h,d);e=finish(h,e);
            ok(h.r.visits.stats(room(1)).served()==1&&h.r.visits.stats(room(2)).served()==2,"one staff vs two staffed simultaneous stations");
            ok(h.r.cash.source(new SourceKey(room(1),1)).orElseThrow().local()==500&&h.balance(1)==0,"fee local only");
            b=start(h,b);h.advance(b.due());b=finish(h,b);
            ok(h.r.cash.source(new SourceKey(room(1),1)).orElseThrow().local()==1000,"two local 500 fees materialize one coin");
            final Visit b2=b;h.reject(()->h.r.visits.planComplete(b2.serial(),b2.revision()-1,Q,P,DONE));
            for(var v:List.of(a,b,c,d,e))exit(h,v);
            var source=h.r.cash.source(new SourceKey(room(1),1)).orElseThrow();var assigned=h.run(()->h.r.cash.planAssignLot(source.key(),source.revision(),P));
            var carried=h.run(()->h.r.cash.planConfirmPickup(assigned.serial(),assigned.revision(),P,w->true));
            var q=h.queue(carried);var service=h.start(q);h.tick(70);h.deposit(service);
            ok(h.balance(1)==1000&&h.r.cash.source(source.key()).orElseThrow().deposited()==1000,"customer fees same cashier and slots");
            ok(h.r.visits.activeCount()==0&&h.r.visits.retainedActivityOwners()==0&&h.r.visits.stats(room(1)).equals(new Stats(2,1,1000)),"bounded stats without terminal visit records");
        }
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            ok(h.r.visits.stats(room(2)).equals(new Stats(2,0,2000))&&h.balance(1)==1000,"real journal replay");
            h.reject(()->h.r.visits.planBegin(1,room(1),managedId(1),1,Q));
            var v=customer(h,2,6,6);reserve(h,v,0);
        }
        try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            var v=visit(h,6);ok(v.phase()==Phase.INTERNAL&&h.r.visits.stationHead(room(2),0).orElseThrow().serial()==6,"active internal queue checkpoint");
            v=start(h,v);h.advance(v.due());v=finish(h,v);exit(h,v);
            ok(h.r.visits.stats(room(2)).served()==3&&h.r.visits.activeCount()==0,"checkpoint suffix");
        }
        pass("two towers, 1 vs 2 staffed stations, corridor FIFO, internal queue, patience, qualified completion, shared manager deposit, retirement, real journal/checkpoint");
    }
    private static void closure()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h,1,2,1000);var a=start(h,reserve(h,customer(h,1,1,1),0));var b=customer(h,1,2,2);
            h.advance(a.due());h.run(()->h.r.cash.planDeathWithoutLot(manager(1),new CellKey("world",33,64,0),(m,p)->true));
            ok(!h.r.services.room(room(1)).orElseThrow().active(),"manager death closes immediately");
            for(int i=0;i<2;i++)ok(h.r.people.require(worker(1,i)).job().type()==Employment.UNEMPLOYED&&h.r.services.staff(room(1),i).isEmpty(),"staff released atomically");
            h.reject(()->h.r.visits.planComplete(a.serial(),a.revision(),Q,P,DONE));h.reject(()->h.r.visits.planAdmit(b.serial(),b.revision(),1,Q,P));
            var x=h.run(()->h.r.visits.planAbandon(a.serial(),a.revision(),false,Q,v->true));var y=h.run(()->h.r.visits.planAbandon(b.serial(),b.revision(),false,Q,v->true));
            exit(h,x);exit(h,y);ok(h.r.cash.source(new SourceKey(room(1),1)).isEmpty()&&h.r.visits.stats(room(1)).abandoned()==2,"closed service no fee");
        }
        pass("manager death closes room, releases staff, pending visitors exit with no revenue");
    }
    private static void lostAck(boolean ambiguous)throws Exception{
        var disk=new FoundationSuite.Disk();Visit before;
        try(var h=new BusinessEconomySuite.H(disk)){
            setup(h,1,1,1000);before=start(h,reserve(h,customer(h,1,1,1),0));h.advance(before.due());
            disk.ambiguous=ambiguous;disk.failOn=disk.calls+1;
            var ticket=h.lane.submit(()->h.r.visits.planComplete(before.serial(),before.revision(),Q,P,DONE)).orElseThrow();h.waitFor(ticket);
            ok(ticket.state()==AsyncCommandLane.State.UNKNOWN&&!h.r.healthy(),"no success on lost ACK");
        }
        try(var h=new BusinessEconomySuite.H(disk)){
            var v=visit(h,1);ok(v.phase()==(ambiguous?Phase.EXITING:Phase.SERVING),"complete or neither");
            ok(h.r.cash.source(new SourceKey(room(1),1)).isPresent()==ambiguous,"matched cash state");
            if(!ambiguous)v=finish(h,v);
            final Visit done=v;h.reject(()->h.r.visits.planComplete(done.serial(),before.revision(),Q,P,DONE));
            ok(h.r.cash.source(new SourceKey(room(1),1)).orElseThrow().earned()==1000&&h.r.visits.stats(room(1)).served()==1,"only once after retry");exit(h,v);
        }
        pass("customer completion/cash lost ACK, durable="+ambiguous);
    }
    private static void churn(Path dir)throws Exception{
        Path file=dir.resolve("churn"),cp=dir.resolve("churn-cp");
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h,1,1,1000);setup(h,2,1,1000);
            h.run(()->h.r.people.planCreateManaged(1,"Blocked",Depth.VISITOR,node(1,0)));h.run(()->h.r.visits.planBegin(1,room(1),managedId(1),1,Q));
            for(int i=2;i<=65;i++){
                var v=start(h,reserve(h,customer(h,2,i,i),0));h.advance(v.due());v=finish(h,v);exit(h,v);
                ok(h.r.visits.activeCount()==1&&h.r.visits.retainedActivityOwners()==1,"older visit remains, terminal records removed");
            }
            ok(h.r.visits.stats(room(2)).served()==64&&h.r.cash.source(new SourceKey(room(2),1)).orElseThrow().local()==64000&&h.balance(2)==0,"64 complete visits, exact local value");
            ok(visit(h,1).phase()==Phase.APPROACH,"older blocked visit not falsely finished");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(h.r.visits.activeCount()==1&&h.r.visits.retainedActivityOwners()==1,"bounded state after checkpoint");
            for(int i=2;i<=65;i++)ok(h.r.visits.retired(i)&&h.r.people.retired(managedId(i)),"no old visit resurrection");
            var p=h.r.people.require(managedId(1));h.reject(()->h.r.population.planRetireVisitor(p.id(),p.revision(),x->true));
        }
        pass("64 completed visits in real file journal while older visit waits; bounded retention and checkpoint watermark");
    }
    private static void activityGeneration()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h,1,1,0);UUID p=new UUID(907,1);h.run(()->h.r.people.planCreate(p,"Resident",Depth.PERSISTENT,node(1,5)));
            var v=h.run(()->h.r.visits.planBegin(1,room(1),p,1,Q));var q=h.run(()->h.r.visits.planQueue(1,v.revision(),Q,P));h.advance(q.deadline());
            var gone=h.run(()->h.r.visits.planAbandon(1,q.revision(),false,Q,x->true));h.arrive(h.run(()->h.r.visits.planTravel(1,gone.revision(),WALK,64)));h.run(()->h.r.visits.planExit(1,gone.revision(),P));
            h.reject(()->h.r.visits.planBegin(2,room(1),p,1,Q));h.reject(()->h.r.visits.planBegin(2,room(1),p,3,Q));
            h.run(()->h.r.visits.planBegin(2,room(1),p,2,Q));ok(h.r.visits.retainedActivityOwners()==1,"same person new activity, not retry of abandoned one");
        }
        pass("stable activity generation fences repeated abandoned intent");
    }
    private static void pump(SimulationDriver d,long target){long limit=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(20);for(;;){var r=d.pump(target,24000);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>limit)throw new AssertionError("service driver "+r);Thread.yield();}}
    private static SimulationDriver auto(BusinessEconomySuite.H h,Set<Long> denyComplete,Set<Long> denyAbandon,boolean collect){
        var ports=new SimulationDriver.Ports(Q,(a,b,c)->CashTypes.RevenueProof.QUALIFIED,(a,b)->false,(a,b)->true,null,0,null,0,null,new ServiceVisits.Ports(P,(v,r,s,n)->!denyComplete.contains(v.serial()),v->!denyAbandon.contains(v.serial())),1);
        return collect?h.r.driver(ports,WALK,128,new OfficeCollector.Ports(Q,P,w->true),1):h.r.driver(ports,WALK,128);
    }
    private static void begin(BusinessEconomySuite.H h,int tower,long serial)throws Exception{
        h.run(()->h.r.people.planCreateManaged(serial,"Customer "+serial,Depth.VISITOR,node(tower,0)));h.run(()->h.r.visits.planBegin(serial,room(tower),managedId(serial),1,Q));
    }
    private static void autonomous(Path dir)throws Exception{
        Path file=dir.resolve("auto-service"),cp=dir.resolve("auto-service-cp");var denied=new HashSet<>(Set.of(1L));var unresolved=new HashSet<>(Set.of(1L));
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h,1,1,1000,0,20);setup(h,2,1,1000);begin(h,1,1);begin(h,2,2);begin(h,2,3);
            var p=h.r.people.require(managedId(1));h.reject(()->h.r.trips.planStart(p.id(),p.revision(),node(1,8),WALK,128));
            var d=auto(h,denied,unresolved,true);pump(d,100);
            ok(h.r.visits.interrupted(1)&&visit(h,1).phase()==Phase.SERVING,"unresolved sale fenced at closing boundary");
            ok(h.r.visits.retired(2)&&h.r.visits.retired(3)&&h.r.visits.stats(room(2)).served()==2,"other tower autonomous FIFO and exits under budget one");
            ok(h.r.visits.stats(room(1)).earned()==0&&h.r.cash.source(new SourceKey(room(1),1)).isEmpty(),"denied service never earns");
            for(int i=0;i<30;i++){h.tick(10);pump(d,h.now()+1);}
            var src=h.r.cash.source(new SourceKey(room(2),1)).orElseThrow();ok(src.earned()==2000&&src.deposited()==2000&&src.outstanding()==0&&h.balance(2)==2000,"same shared cashier and custody chain, exactly 2000");
            ok(h.r.people.require(manager(2)).anchor().equals(node(2,6)),"manager returns to service anchor");
            ok(d.serviceMetrics().progressed()>0&&d.collectionMetrics().progressed()>0,"observability records actual progress");
        }
        try(var root=new SimulationRoot(new FileJournal(file))){ok(root.visits.interrupted(1),"interruption journal persisted");root.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(h.r.visits.interrupted(1)&&h.r.services.activeCount()==2,"checkpoint rebuilds interrupted state and active index");denied.clear();var d=auto(h,denied,unresolved,false);pump(d,24005);
            ok(h.r.visits.interrupted(1)&&h.r.visits.stats(room(1)).served()==0,"reopening cannot resurrect unresolved sale");
            var v=visit(h,1);h.reject(()->h.r.visits.planComplete(1,v.revision(),Q,P,DONE));unresolved.clear();pump(d,24020);
            ok(h.r.visits.retired(1)&&h.r.visits.stats(room(1)).abandoned()==1&&h.r.visits.stats(room(1)).earned()==0,"verified no-purchase allows exit without credit");
            ok(h.r.people.require(managedId(1)).anchor().equals(node(1,4)),"same customer exits through route");
        }
        pass("autonomous visits, indexed deadlines and closing boundary, interrupted custody, two towers, cashier settlement, checkpoint and reopen");
    }
    private static void interruptionAck(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();var ports=new ServiceVisits.Ports(P,DONE,v->false);
        try(var h=new BusinessEconomySuite.H(disk)){
            setup(h,1,1,1000,0,20);var v=start(h,reserve(h,customer(h,1,1,1),0));h.advance(20);
            disk.ambiguous=durable;disk.failOn=disk.calls+1;var ticket=h.lane.submit(()->h.r.visits.planStep(v.serial(),Q,ports,WALK,128)).orElseThrow();h.waitFor(ticket);ok(ticket.state()==AsyncCommandLane.State.UNKNOWN,"interruption unknown on lost ACK");
        }
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){
            ok(h.r.visits.interrupted(1)==durable,"durable interruption outcome");h.run(()->h.r.visits.planStep(1,Q,ports,WALK,128));ok(h.r.visits.interrupted(1)&&h.r.visits.stats(room(1)).earned()==0,"idempotent interruption retry");
        }
        pass("interruption lost ACK durable="+durable);
    }
    private static void migration(Path dir)throws Exception{
        Path copy=dir.resolve("old-i11b-service");Files.copy(Path.of("VERIFIERING/compatibility/i11b-active-service-checkpoint.bin"),copy);
        try(var h=new BusinessEconomySuite.H(new FileJournal(copy))){
            var v=visit(h,1);ok(v.phase()==Phase.SERVING&&!h.r.visits.interrupted(1)&&h.r.visits.nextFutureDue().orElseThrow()==v.due(),"actual I0.11b checkpoint restores old active visit and deadline index");
            ok(h.r.people.applicants(node(1,4),Employment.UNEMPLOYED,null,5).equals(List.of(managedId(2))),"old local applicant indexed from snapshot");
            var denied=h.run(()->h.r.visits.planStep(1,x->false,new ServiceVisits.Ports(P,DONE,x->true),WALK,128));
            ok(!denied.progressed()&&!h.r.visits.interrupted(1),"absence of qualification proof alone is not closure");
            var d=auto(h,Set.of(),Set.of(),false);pump(d,30);
            ok(h.r.visits.retired(1)&&h.r.visits.stats(room(1)).served()==1&&h.r.cash.source(new SourceKey(room(1),1)).orElseThrow().local()==1000,"old active visit progresses exactly once in new driver");
            var p=h.r.people.require(managedId(1));h.run(()->h.r.population.planRetireVisitor(p.id(),p.revision(),x->true));
            ok(h.r.people.retired(p.id())&&!h.r.people.applicants(node(1,4),Employment.UNEMPLOYED,null,5).contains(p.id()),"retirement clears derived recruitment index");
        }
        pass("actual I0.11b checkpoint: live service, applicant index, absent qualification and retirement");
    }
    private static void staleWorker()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h,1,1,1000);var v=start(h,reserve(h,customer(h,1,1,1),0));var p=h.r.people.require(worker(1,0));
            h.run(()->h.r.people.planEmployment(p.id(),p.revision(),new Job(Employment.UNEMPLOYED,null,"")));h.run(()->h.r.services.planReleaseStaff(room(1),0,p.id(),p.jobGeneration()));
            var step=h.run(()->h.r.visits.planStep(v.serial(),Q,new ServiceVisits.Ports(P,DONE,x->false),WALK,128));ok(step.progressed()&&h.r.visits.interrupted(1),"worker job loss fences unresolved service even before due");
            var replacement=new UUID(908,901);createStaff(h,replacement,node(1,7),tower(1),"SERVICE_WORKER");h.run(()->h.r.services.planAssign(room(1),0,replacement,0));
            var d=auto(h,Set.of(),Set.of(),false);pump(d,100);
            ok(h.r.visits.retired(1)&&h.r.visits.stats(room(1)).abandoned()==1&&h.r.cash.source(new SourceKey(room(1),1)).isEmpty(),"replacement cannot finish old worker purchase");
        }
        pass("worker generation loss and replacement, unresolved sale requires explicit no-purchase");
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-service-");try{flow(dir);closure();lostAck(false);lostAck(true);churn(dir);activityGeneration();autonomous(dir);interruptionAck(false);interruptionAck(true);migration(dir);staleWorker();}finally{try(var files=Files.walk(dir)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}System.out.printf("SERVICE_VISIT_JVM_PASS %d checks / %d groups%n",checks+BusinessEconomySuite.fixtureChecks(),groups);}
}
