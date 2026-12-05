package com.simblocktower.foundation;

import com.simblocktower.foundation.business.CashTypes.RevenueProof;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.LiftFleet.Check;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Actual journal/fleet/driver recovery. Origin/route/body/shaft observations are synthetic. */
public final class TransportRecoverySuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(905,n);}
    private static TowerId tower(int t){return new TowerId(id(t));}
    private static UUID node(int t,int n){return id(10000+t*100+n);}
    private static UUID site(int t,int n){return id(1100000+t*100+n);}
    private static UUID edge(int t,int n){return id(1200000+t*100+n);}
    private static UUID person(int t,int n){return id(1300000+t*100+n);}
    private static UUID service(int t){return id(1400000+t);}
    private static UUID car(int t){return id(1500000+t);}
    private static final Set<Mode> MODES=Set.of(Mode.WALK,Mode.STAIRS,Mode.LIFT);
    private static final LiftFleet.EvidencePort OFF=(check,a,s,c,affected,custody)->Proof.OFFSCREEN;
    private static final BodyPort BODY=new BodyPort(){public boolean uniqueBodyAt(Person p,UUID e,long g,Node a){return true;}public boolean uniqueCurrentBody(Person p,UUID e,long g){return true;}public boolean safeToUnbind(Person p){return true;}public boolean safeToSpawn(Person p,Node a){return true;}};
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_TRANSPORT_RECOVERY "+why);}
    private static void setup(BusinessEconomySuite.H h,int t,Mode mode,int stops)throws Exception{
        h.setup(t,4,64);
        for(int n=1;n<=stops;n++){int i=n;h.run(()->h.r.floors.planRegister(tower(t),i));h.run(()->h.r.routes.planNode(new Node(site(t,i),tower(t),new CellKey("world",t*32+1,64+5*i,0),NodeKind.INTERIOR)));h.run(()->h.r.routes.planEdge(new Edge(edge(t,i),node(t,1),site(t,i),mode,5,1,true)));}
        if(mode==Mode.LIFT){var stations=new ArrayList<Station>();stations.add(new Station(node(t,1),64));for(int n=1;n<=stops;n++)stations.add(new Station(site(t,n),64+5*n));h.run(()->h.r.lifts.planRegister(new Service(service(t),tower(t),Profile.SERVICE,2,1,6,stations),car(t),node(t,1),(a,b,c)->true));}
    }
    private static void create(BusinessEconomySuite.H h,int t,int n,boolean builder)throws Exception{
        var p=h.run(()->h.r.people.planCreate(person(t,n),"Recovery fixture",Depth.PERSISTENT,node(t,1)));
        if(builder)h.run(()->h.r.people.planEmployment(p.id(),p.revision(),new Job(Employment.TOWER,tower(t),"BUILDER")));
    }
    private static void bind(BusinessEconomySuite.H h,UUID id)throws Exception{
        var p=h.r.people.require(id);if(p.body().state()==BodyState.NONE){var b=h.run(()->h.r.people.planReserveBody(id,p.revision(),id(1600000+id.getLeastSignificantBits()),BODY));h.run(()->h.r.people.planConfirmBody(id,b.body().generation(),b.body().entity(),BODY));}
        else h.run(()->h.r.people.planConfirmBody(id,p.body().generation(),p.body().entity(),BODY));
    }
    private static TripCoordinator.Trip start(BusinessEconomySuite.H h,int t,int n,int stop)throws Exception{
        return h.run(()->h.r.trips.planStart(person(t,n),h.r.people.require(person(t,n)).revision(),site(t,stop),MODES,256));
    }
    private static void queue(BusinessEconomySuite.H h,TripCoordinator.Trip t,int tower)throws Exception{h.run(()->h.r.lifts.planQueue(t.person(),t.serial(),t.index(),service(tower),(p,s)->true,OFF));}
    private static void disable(BusinessEconomySuite.H h,int t,int stop)throws Exception{h.run(()->h.r.routes.planChange(edge(t,stop),1,5,false));}
    private static void alternative(BusinessEconomySuite.H h,int t,int stop)throws Exception{h.run(()->h.r.routes.planEdge(new Edge(edge(t,10+stop),node(t,0),site(t,stop),Mode.STAIRS,5,1,true)));}
    private static SimulationDriver driver(BusinessEconomySuite.H h,TripCoordinator.RecoveryPort recovery,SimulationDriver.CrewPorts crew,LiftFleet.EvidencePort evidence){
        var ports=new SimulationDriver.Ports(s->false,(o,p,d)->RevenueProof.UNKNOWN,(a,n)->true,(p,t)->true,null,0,null,0,recovery);
        var lifts=evidence==null?null:new LiftStepper.Ports((p,t)->Optional.of(service(p.id().equals(person(2,1))?2:1)),(p,s)->true,evidence);
        return h.r.driver(ports,MODES,256,null,0,crew,null,lifts);
    }
    private static void pump(SimulationDriver d,long target){long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(20);for(;;){var r=d.pump(target,100);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>limit)throw new AssertionError("driver "+r);Thread.yield();}}
    private static void walking()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h,1,Mode.WALK,1);setup(h,2,Mode.WALK,1);create(h,1,1,false);create(h,2,1,false);bind(h,person(1,1));var t=start(h,1,1,1);start(h,2,1,1);var action=h.r.trips.action(t.person()).orElseThrow();disable(h,1,1);
            boolean[] safe={false};var d=driver(h,(p,n)->safe[0],null,null);pump(d,20);
            ok(h.r.trips.trip(t.person()).orElseThrow().equals(t)&&h.r.people.require(t.person()).anchor().equals(node(1,1)),"denied origin retains trip and position");
            ok(h.r.trips.trip(person(2,1)).isEmpty()&&h.r.people.require(person(2,1)).anchor().equals(site(2,1)),"other tower progresses");
            safe[0]=true;pump(d,21);ok(h.r.trips.trip(t.person()).orElseThrow().equals(t),"no alternate preserves intent");
            alternative(h,1,1);
            var denied=h.run(()->h.r.trips.planRecoverChanged(t,MODES,256,(p,n)->{h.r.people.invalidateBodyObservation(p.id());return true;}));
            ok(denied.status()==TripCoordinator.Status.BLOCKED&&h.r.trips.trip(t.person()).orElseThrow().equals(t),"invalidation during proof denies recovery");
            pump(d,22);ok(h.r.trips.trip(t.person()).orElseThrow().equals(t),"unconfirmed active body cannot be recovered");bind(h,t.person());pump(d,23);
            var next=h.r.trips.trip(t.person()).orElseThrow();ok(next.serial()==t.serial()+1&&next.destination().equals(t.destination())&&next.steps().getFirst().from().equals(node(1,1))&&h.r.people.require(t.person()).anchor().equals(next.current().from()),"new serial, same start/destination");
            ok(h.run(()->h.r.trips.planPhysicalArrival(action,(a,n)->true)).status()==TripCoordinator.Status.STALE,"old movement proof fenced");pump(d,50);
            ok(h.r.trips.trip(t.person()).isEmpty()&&h.r.people.require(t.person()).anchor().equals(site(1,1))&&d.tripRecoveryMetrics().replans()==1,"autonomous alternate route");
        }pass("walking: no path, other tower, invalidated body, alternate route, old action fenced");
    }
    private static void withdrawal(Path dir)throws Exception{
        Path journal=dir.resolve("queue"),checkpoint=dir.resolve("queue-cp");TripCoordinator.Trip t;
        try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){
            setup(h,1,Mode.LIFT,2);create(h,1,1,false);create(h,1,2,false);t=start(h,1,1,1);var other=start(h,1,2,2);queue(h,t,1);queue(h,other,1);disable(h,1,1);
            boolean[] safe={false},cancel={false};var d=driver(h,(p,n)->!p.id().equals(t.person())||safe[0],null,(check,a,s,c,affected,custody)->check==Check.CANCEL&&!cancel[0]?Proof.DENIED:Proof.OFFSCREEN);
            pump(d,20);ok(h.r.lifts.ticket(t.person()).orElseThrow().state()==TicketState.WAITING,"denied origin retains waiting ticket");
            safe[0]=true;pump(d,21);ok(h.r.lifts.ticket(t.person()).isPresent(),"queue origin proof separately required");cancel[0]=true;pump(d,100);
            ok(h.r.lifts.ticket(t.person()).isEmpty()&&h.r.trips.trip(t.person()).orElseThrow().equals(t),"stale queue head withdrawn without loss of trip");
            ok(h.r.lifts.ticket(other.person()).isEmpty()&&h.r.trips.trip(other.person()).isEmpty()&&h.r.people.require(other.person()).anchor().equals(other.destination()),"later FIFO passenger served");
        }
        try(var r=new SimulationRoot(new FileJournal(journal))){ok(r.lifts.ticket(t.person()).isEmpty()&&r.trips.trip(t.person()).orElseThrow().equals(t),"replay retains stale intent but no old queue entry");r.exportCheckpoint(checkpoint);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(checkpoint))){
            h.run(()->h.r.routes.planChange(edge(1,1),2,5,true));var d=driver(h,(p,n)->true,null,OFF);pump(d,h.now()+100);
            ok(h.r.trips.trip(t.person()).isEmpty()&&h.r.lifts.ticket(t.person()).isEmpty()&&h.r.people.require(t.person()).anchor().equals(t.destination())&&h.r.people.require(t.person()).tripSerial()==t.serial()+1,"restored route re-admits with fresh serial after checkpoint");
        }pass("stale lift queue head withdrawal, same-shaft progress, replay/checkpoint, restored route");
    }
    private static void custody(boolean riding)throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h,1,Mode.LIFT,1);create(h,1,1,false);var t=start(h,1,1,1);queue(h,t,1);alternative(h,1,1);
            h.run(()->h.r.lifts.planReconcile(h.r.lifts.action(car(1)).orElseThrow(),OFF));h.run(()->h.r.lifts.planDispatch(h.r.lifts.action(car(1)).orElseThrow(),(p,s)->true,OFF));h.run(()->h.r.lifts.planOpened(h.r.lifts.action(car(1)).orElseThrow(),OFF));h.run(()->h.r.lifts.planExit(h.r.lifts.action(car(1)).orElseThrow(),OFF));
            ok(h.run(()->h.r.lifts.planOffer(h.r.lifts.action(car(1)).orElseThrow(),(p,s)->true,OFF)).size()==1,"offer");if(riding)h.run(()->h.r.lifts.planBoard(h.r.lifts.action(car(1)).orElseThrow(),List.of(t.person()),(p,s)->true,OFF));disable(h,1,1);
            ok(h.run(()->h.r.lifts.planRecoverChanged(t,MODES,256,(p,n)->true,OFF)).reason().equals("CARRIER_CUSTODY"),"route invalidation cannot release custody");
            h.reject(()->h.r.trips.planLiftReplacement(t.person(),t.serial(),t.index(),MODES,256));
            var state=h.r.lifts.ticket(t.person()).orElseThrow().state();ok(state==(riding?TicketState.RIDING:TicketState.OFFERED)&&h.r.trips.trip(t.person()).orElseThrow().equals(t),"original trip and custody retained");
            if(!riding){h.run(()->h.r.lifts.planReturnOffers(h.r.lifts.action(car(1)).orElseThrow(),List.of(t.person()),OFF));var replacement=h.run(()->h.r.lifts.planRecoverChanged(t,MODES,256,(p,n)->true,OFF));ok(replacement.status()==TripCoordinator.Status.REPLANNED&&h.r.lifts.ticket(t.person()).isEmpty(),"safe return allows atomic alternate");}
            var d=driver(h,(p,n)->true,null,OFF);pump(d,100);ok(h.r.trips.trip(t.person()).isEmpty()&&h.r.lifts.ticket(t.person()).isEmpty()&&h.r.people.require(t.person()).anchor().equals(t.destination()),"travel ends by appropriate owner");
        }pass("stale route with "+(riding?"riding custody and actual exit":"offered custody and safe return"));
    }
    private static void fault(boolean durable,boolean replacement)throws Exception{
        var disk=new FoundationSuite.Disk();TripCoordinator.Trip t;
        try(var h=new BusinessEconomySuite.H(disk)){setup(h,1,Mode.LIFT,1);create(h,1,1,false);t=start(h,1,1,1);queue(h,t,1);if(replacement)alternative(h,1,1);disable(h,1,1);
            disk.ambiguous=durable;disk.failOn=disk.calls+1;var x=h.lane.submit(()->h.r.lifts.planRecoverChanged(t,MODES,256,(p,n)->true,OFF)).orElseThrow();h.waitFor(x);ok(x.state()==AsyncCommandLane.State.UNKNOWN,"lost ACK never premature success");}
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){
            ok(h.r.lifts.ticket(t.person()).isPresent()!=durable,"queue release is atomic");var now=h.r.trips.trip(t.person()).orElseThrow();ok(now.serial()==t.serial()+(durable&&replacement?1:0)&&now.destination().equals(t.destination())&&h.r.people.require(t.person()).anchor().equals(t.current().from()),"same origin/destination, serial atomic");
            if(!durable)h.run(()->h.r.lifts.planRecoverChanged(t,MODES,256,(p,n)->true,OFF));ok(h.r.lifts.ticket(t.person()).isEmpty()&&h.r.trips.trip(t.person()).isPresent(),"exactly one eventual release, obligation retained");
        }pass("lost ACK durable="+durable+" replacement="+replacement);
    }
    private static void abandon()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h,1,Mode.WALK,1);create(h,1,1,true);var b=person(1,1);var cell=new CellKey("world",32+1,65,1);var s=new Section(id(1700000),tower(1),Kind.ROOM,Policy.STRICT,List.of(new Spec(cell,"stone",List.of())));h.run(()->h.r.builds.planRegister(s));
            boolean[] clear={false},safe={false};var loc=new WorksiteBook.SitePort(){public Optional<UUID> candidate(Person p,Task task){return Optional.of(site(1,1));}public boolean clear(Person p,WorksiteBook.Mandate m){return clear[0];}};
            h.run(()->h.r.worksites.planAssign(b,tower(1),s.id(),cell,site(1,1),MODES,256,loc));disable(h,1,1);h.run(()->h.r.builds.planCancelPending(s.id(),tower(1),List.of(cell)));
            var crew=new SimulationDriver.CrewPorts(h.world,(w,o)->CellWorkDriver.Access.ALLOW,(p,t)->true,(p,t)->true,1,1,100,loc);var d=driver(h,(p,n)->safe[0],crew,null);pump(d,20);
            ok(h.r.worksites.busy(b)&&h.r.trips.trip(b).isPresent(),"invalidated assignment retains travel until clearance");clear[0]=true;pump(d,21);ok(h.r.trips.trip(b).isPresent(),"site clearance alone not origin proof");safe[0]=true;pump(d,22);pump(d,23);
            ok(!h.r.worksites.busy(b)&&h.r.trips.trip(b).isEmpty()&&h.r.people.require(b).anchor().equals(node(1,1))&&h.r.people.isBuilder(b,tower(1)),"safe abandoned assignment releases reservation, not identity or employment");ok(d.tripRecoveryMetrics().cancellations()==1,"one cancellation recorded");
        }pass("superseded worksite cancelled only with site and anchor clearance");
    }
    private static void delegatedWakes()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h,1,Mode.LIFT,2);setup(h,2,Mode.WALK,1);
            var stable=new ArrayList<TripCoordinator.Trip>();
            for(int i=1;i<=40;i++){create(h,1,i,false);var t=start(h,1,i,1);queue(h,t,1);stable.add(t);}
            create(h,1,41,false);var changed=start(h,1,41,2);queue(h,changed,1);disable(h,1,2);
            create(h,2,1,false);var walk=start(h,2,1,1);
            // Deny carrier motion while retaining valid admission and allowing
            // safe withdrawal of the now-invalid waiting route.
            var d=driver(h,(p,n)->true,null,(check,a,service,car,affected,custody)->check==Check.CANCEL?Proof.OFFSCREEN:Proof.DENIED);
            pump(d,20);
            ok(d.delegatedLiftWakes()>=40,"bounded skip covers more than one batch");
            ok(d.metrics().tripAttempts()<d.delegatedLiftWakes(),"no separate command per admitted unchanged rider");
            ok(h.r.trips.trip(walk.person()).isEmpty()&&h.r.people.require(walk.person()).anchor().equals(walk.destination()),"unrelated walking trip still completes");
            ok(h.r.lifts.ticket(changed.person()).isEmpty()&&h.r.trips.trip(changed.person()).filter(changed::equals).isPresent(),"changed route still uses ordinary recovery and withdraws");
            for(var t:stable)ok(h.r.lifts.ticket(t.person()).filter(x->x.trip()==t.serial()&&x.leg()==t.index()&&x.state()==TicketState.WAITING).isPresent()&&h.r.trips.trip(t.person()).filter(t::equals).isPresent(),"skip never releases original waiting custody");
            long before=d.delegatedLiftWakes();disable(h,1,1);pump(d,21);
            ok(d.delegatedLiftWakes()==before,"changed routes are not delegated");
            for(var t:stable)ok(h.r.lifts.ticket(t.person()).isEmpty()&&h.r.trips.trip(t.person()).filter(t::equals).isPresent(),"later invalidation is serviced, no stale skip cache");
        }
        // An unchanged lift leg can still be abandoned by its worksite owner.
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h,1,Mode.LIFT,1);create(h,1,1,true);var b=person(1,1);var cell=new CellKey("world",33,69,1);var section=new Section(id(1800000),tower(1),Kind.ROOM,Policy.STRICT,List.of(new Spec(cell,"stone",List.of())));h.run(()->h.r.builds.planRegister(section));
            var loc=new WorksiteBook.SitePort(){public Optional<UUID> candidate(Person p,Task task){return Optional.of(site(1,1));}public boolean clear(Person p,WorksiteBook.Mandate m){return true;}};
            h.run(()->h.r.worksites.planAssign(b,tower(1),section.id(),cell,site(1,1),MODES,256,loc));var t=h.r.trips.trip(b).orElseThrow();queue(h,t,1);h.run(()->h.r.builds.planCancelPending(section.id(),tower(1),List.of(cell)));
            var crew=new SimulationDriver.CrewPorts(h.world,(w,o)->CellWorkDriver.Access.ALLOW,(p,task)->true,(p,task)->true,1,1,100,loc);var d=driver(h,(p,n)->true,crew,(check,a,service,car,affected,custody)->check==Check.CANCEL?Proof.OFFSCREEN:Proof.DENIED);
            pump(d,20);pump(d,21);
            ok(d.delegatedLiftWakes()==0&&d.tripRecoveryMetrics().cancellations()==1,"worksite-owned trip uses abandonment check even when route unchanged");
            ok(h.r.trips.trip(b).isEmpty()&&h.r.lifts.ticket(b).isEmpty()&&!h.r.worksites.busy(b),"original worksite cancellation and clearance complete");
        }
        pass("delegated current lift wakes: bounded scans, 40 original tickets, unrelated walk, later changed routes and unchanged worksite abandonment");
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-transport-recovery-");try{walking();withdrawal(dir);custody(false);custody(true);for(boolean durable:List.of(false,true))for(boolean replacement:List.of(false,true))fault(durable,replacement);abandon();delegatedWakes();}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("TRANSPORT_RECOVERY_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());}
}
