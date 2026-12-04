package com.simblocktower.foundation;

import com.simblocktower.foundation.business.CashTypes.RevenueProof;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.LiftFleet.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.Depth;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.world.*;
import com.simblocktower.foundation.world.WorldMutationGateway.Code;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Production fleet/queue/geometry, real journals, explicit synthetic physical evidence. */
public final class SharedShaftSuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(1030,n);}
    private static final Actor HOST=new Actor(id(0),true);
    private static final EvidencePort OFF=(check,a,s,c,affected,custody)->Proof.OFFSCREEN;
    private static final EvidencePort DENY=(check,a,s,c,affected,custody)->Proof.DENIED;
    private static final GeometryPort COMMISSION=(s,l,c,i)->true;
    private static final AccessPolicy ACCESS=(p,s)->true;
    private static TowerId tower(int t){return new TowerId(id(t));}
    private static UUID service(int t){return id(100+t);}
    private static UUID car(int t,int c){return id(200+t*10+c);}
    private static UUID node(int t,int f){return id(1000+t*100+f);}
    private static UUID person(int p){return id(10000+p);}
    private static Layout layout(int t){return new Layout("world",t*40,0,Axis.Z_POS,4,5);}
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_SHARED_SHAFT "+why);}
    private static void setupTower(BusinessEconomySuite.H h,int t,int floors)throws Exception{
        var actor=new Actor(id(50+t),false);h.run(()->h.r.towers.planIssue(HOST,id(t),actor.player()));
        h.run(()->h.r.towers.planPlace(actor,id(t),0,"Tower "+t,new Placement(new CellKey("world",t*40,64,0),Facing.NORTH,new Template(24,24,5,10),new HeightLimits(-64,320))));
        h.run(()->h.r.towers.planStart(HOST,0));
        for(int i=1;i<floors;i++){int f=i;h.run(()->h.r.floors.planRegister(tower(t),f));}
    }
    private static Service createService(BusinessEconomySuite.H h,int t,int floors,int cap)throws Exception{
        var stops=new ArrayList<Station>();for(int i=0;i<floors;i++){int f=i;h.run(()->h.r.routes.planNode(new Node(node(t,f),tower(t),new CellKey("world",t*40+2,64+5*f,13),NodeKind.INTERIOR)));stops.add(new Station(node(t,f),64+5*f));}
        return new Service(service(t),tower(t),Profile.STANDARD,cap,1,6,stops);
    }
    private static void setup(BusinessEconomySuite.H h,int t,int floors,int cap,int... initial)throws Exception{
        setupTower(h,t,floors);var s=createService(h,t,floors,cap);h.run(()->h.r.lifts.planRegister(s,car(t,0),node(t,initial[0]),layout(t),COMMISSION));
        for(int i=1;i<initial.length;i++){int j=i;h.run(()->h.r.lifts.planAddCar(s.id(),car(t,j),node(t,initial[j]),COMMISSION));}
    }
    private static Action action(BusinessEconomySuite.H h,int t,int c){return h.r.lifts.action(car(t,c)).orElseThrow();}
    private static Car state(BusinessEconomySuite.H h,int t,int c){return h.r.lifts.car(car(t,c)).orElseThrow();}
    private static void arm(BusinessEconomySuite.H h,int t,int c)throws Exception{progress(h.run(()->h.r.lifts.planReconcile(action(h,t,c),OFF)));}
    private static void progress(Result r){ok(r.outcome()==Outcome.PROGRESSED,r.toString());}
    private static Ticket request(BusinessEconomySuite.H h,int p,int t,int from,int to)throws Exception{
        var edge=new Edge(id(100000+t*10000+from*100+to),node(t,from),node(t,to),Mode.LIFT,1,1,true);
        if(h.r.routes.edge(edge.id()).isEmpty())h.run(()->h.r.routes.planEdge(edge));
        var pp=h.run(()->h.r.people.planCreate(person(p),"P"+p,Depth.PERSISTENT,edge.from()));
        var trip=h.run(()->h.r.trips.planStart(pp.id(),pp.revision(),edge.to(),Set.of(Mode.LIFT),4096));
        return h.run(()->h.r.lifts.planQueue(pp.id(),trip.serial(),trip.index(),service(t),ACCESS,OFF));
    }
    private static void dispatch(BusinessEconomySuite.H h,int t,int c)throws Exception{progress(h.run(()->h.r.lifts.planDispatch(action(h,t,c),ACCESS,OFF)));}
    private static void open(BusinessEconomySuite.H h,int t,int c)throws Exception{progress(h.run(()->h.r.lifts.planOpened(action(h,t,c),OFF)));progress(h.run(()->h.r.lifts.planExit(action(h,t,c),OFF)));}
    private static List<Ticket> offer(BusinessEconomySuite.H h,int t,int c)throws Exception{return h.run(()->h.r.lifts.planOffer(action(h,t,c),ACCESS,OFF));}
    private static void board(BusinessEconomySuite.H h,int t,int c,List<Ticket> offered)throws Exception{progress(h.run(()->h.r.lifts.planBoard(action(h,t,c),offered.stream().map(Ticket::person).toList(),ACCESS,OFF)));}
    private static void close(BusinessEconomySuite.H h,int t,int c)throws Exception{progress(h.run(()->h.r.lifts.planClose(action(h,t,c))));progress(h.run(()->h.r.lifts.planClosed(action(h,t,c),OFF)));}
    private static void arrive(BusinessEconomySuite.H h,int t,int c)throws Exception{h.advance(state(h,t,c).due());progress(h.run(()->h.r.lifts.planArrive(action(h,t,c),OFF)));}
    private static boolean overlaps(BusinessEconomySuite.H h,int t,int a,int b){return h.r.lifts.envelope(car(t,a)).stream().anyMatch(x->h.r.lifts.envelope(car(t,b)).stream().anyMatch(x::overlaps));}
    private static void disjointMotion(Path dir)throws Exception{
        Path file=dir.resolve("disjoint"),cp=dir.resolve("disjoint-cp");
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h,1,8,2,0,7);arm(h,1,0);arm(h,1,1);
            h.reject(()->h.r.lifts.planAddCar(service(1),car(1,2),node(1,0),COMMISSION));
            var s=h.r.lifts.service(service(1)).orElseThrow();var overlap=new Service(id(199),s.tower(),s.profile(),s.capacity(),s.ticksPerBlock(),s.boardingWindowTicks(),s.stations());
            h.reject(()->h.r.lifts.planRegister(overlap,car(1,9),node(1,1),layout(1),COMMISSION));
            var a=request(h,1,1,0,2);var b=request(h,2,1,7,5);
            dispatch(h,1,0);open(h,1,0);var aa=offer(h,1,0);dispatch(h,1,1);open(h,1,1);var bb=offer(h,1,1);
            ok(aa.size()==1&&bb.size()==1&&aa.getFirst().car().equals(car(1,0))&&bb.getFirst().car().equals(car(1,1)),"independent manifests on same service");
            h.reject(()->h.r.lifts.planBoard(action(h,1,0),List.of(b.person()),ACCESS,OFF));
            board(h,1,0,aa);board(h,1,1,bb);close(h,1,0);close(h,1,1);
            dispatch(h,1,0);dispatch(h,1,1);
            ok(state(h,1,0).phase()==Phase.MOVING&&state(h,1,1).phase()==Phase.MOVING&&!overlaps(h,1,0,1),"concurrent disjoint swept volumes");
            ok(h.r.lifts.envelope(car(1,0)).size()==3&&h.r.lifts.envelope(car(1,1)).size()==3,"source dock retained together with travel and destination");
            h.advance(1000);ok(h.run(()->h.r.lifts.planArrive(action(h,1,0),DENY)).outcome()==Outcome.BLOCKED,"timeout cannot release sweep");
            ok(state(h,1,0).phase()==Phase.MOVING&&h.r.lifts.envelope(car(1,0)).size()==3,"sweep retained after denied arrival");
            arrive(h,1,1);open(h,1,1);close(h,1,1);ok(h.r.people.require(b.person()).anchor().equals(b.to())&&h.r.lifts.ticket(a.person()).orElseThrow().car().equals(car(1,0)),"one car completes without affecting other");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.lifts.manifest(car(1,0)).size()==1&&r.lifts.manifest(car(1,1)).isEmpty()&&!r.lifts.reconciled(service(1)),"per-car custody and sweep survive disk reopen");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(state(h,1,0).phase()==Phase.MOVING&&h.r.lifts.envelope(car(1,0)).size()==3,"checkpoint retains full travel envelope");
            ok(h.run(()->h.r.lifts.planArrive(action(h,1,0),OFF)).outcome()==Outcome.STALE,"rejoin mandatory");
            arm(h,1,0);ok(!h.r.lifts.reconciled(service(1)),"one car proof is not whole shaft proof");arm(h,1,1);arrive(h,1,0);open(h,1,0);close(h,1,0);
            ok(h.r.lifts.activeTickets()==0&&h.r.people.require(person(1)).anchor().equals(node(1,2))&&h.r.lifts.activeCarCount()==0,"exactly once independent completion");
        }
        pass("same shaft independent custody, disjoint simultaneous sweeps, duplicate dock/shaft rejection, denied arrival and checkpoint");
    }
    private static void competingSweep(Path dir)throws Exception{
        try(var h=new BusinessEconomySuite.H(new FileJournal(dir.resolve("sweep-conflict")))){
            setup(h,1,8,2,0,2);arm(h,1,0);arm(h,1,1);
            request(h,1,1,0,7);request(h,2,1,2,6);
            dispatch(h,1,0);open(h,1,0);board(h,1,0,offer(h,1,0));close(h,1,0);
            dispatch(h,1,1);open(h,1,1);board(h,1,1,offer(h,1,1));close(h,1,1);
            dispatch(h,1,0);var before=state(h,1,1);
            ok(h.run(()->h.r.lifts.planDispatch(action(h,1,1),ACCESS,OFF)).reason().equals("SHAFT_SWEEP_RESERVED")&&state(h,1,1).equals(before),"overlapping same-direction sweep refused before reservation");
            h.advance(1000);ok(h.run(()->h.r.lifts.planArrive(action(h,1,0),DENY)).outcome()==Outcome.BLOCKED,"first arrival not proven");
            ok(h.run(()->h.r.lifts.planDispatch(action(h,1,1),ACCESS,OFF)).outcome()==Outcome.BLOCKED,"elapsed time cannot steal swept volume");
            arrive(h,1,0);open(h,1,0);close(h,1,0);dispatch(h,1,1);arrive(h,1,1);open(h,1,1);close(h,1,1);
            ok(h.r.lifts.activeTickets()==0&&h.r.people.require(person(1)).anchor().equals(node(1,7))&&h.r.people.require(person(2)).anchor().equals(node(1,6)),"both passengers finish after actual release");
        }
        pass("overlapping same-direction sweep waits for actual receipt, never expires by clock");
    }
    private static void parking(Path dir)throws Exception{
        Path file=dir.resolve("parking"),cp=dir.resolve("parking-cp");
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h,1,6,2,0,5);arm(h,1,0);arm(h,1,1);
            ok(h.run(()->h.r.lifts.planDispatch(action(h,1,1),ACCESS,OFF)).outcome()==Outcome.NO_DEMAND&&state(h,1,1).phase()==Phase.IDLE,"no idle eviction");
            var a=request(h,1,1,0,5);var b=request(h,2,1,5,0);
            dispatch(h,1,0);open(h,1,0);board(h,1,0,offer(h,1,0));close(h,1,0);
            ok(h.run(()->h.r.lifts.planDispatch(action(h,1,1),ACCESS,OFF)).outcome()==Outcome.BLOCKED,"opposite loaded dock exchange cannot be admitted");
            var r=h.run(()->h.r.lifts.planDispatch(action(h,1,0),ACCESS,OFF));progress(r);
            ok(r.reason().equals("DEMAND_PARKING_STARTED")&&state(h,1,1).phase()==Phase.PARKING&&state(h,1,1).parkingFor().equals(car(1,0))&&h.r.lifts.envelope(car(1,1)).size()==1,"actual demand initiates parking but does not release dock");
            ok(h.run(()->h.r.lifts.planParked(action(h,1,1),DENY)).outcome()==Outcome.BLOCKED,"body/foreign/door proof denial");
            ok(h.run(()->h.r.lifts.planDispatch(action(h,1,0),ACCESS,OFF)).outcome()==Outcome.BLOCKED,"cannot enter dock before parking receipt");
            ok(h.r.lifts.ticket(b.person()).orElseThrow().state()==TicketState.WAITING,"waiting opposite retains original identity and age");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.lifts.car(car(1,1)).orElseThrow().phase()==Phase.PARKING,"pending physical parking survives restart");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            arm(h,1,0);arm(h,1,1);progress(h.run(()->h.r.lifts.planParked(action(h,1,1),OFF)));
            ok(state(h,1,1).phase()==Phase.DORMANT&&h.r.lifts.envelope(car(1,1)).isEmpty(),"verified absence releases dock only");
            ok(h.run(()->h.r.lifts.planRestore(action(h,1,1),ACCESS)).outcome()==Outcome.BLOCKED,"dormant cannot reclaim promised dock");
            dispatch(h,1,0);arrive(h,1,0);open(h,1,0);close(h,1,0);
            ok(h.r.lifts.ticket(person(1)).isEmpty()&&h.r.people.require(person(1)).anchor().equals(node(1,5)),"first destination complete");
            // Same car handles return passenger; dormant car remains registered while dock is used.
            dispatch(h,1,0);open(h,1,0);board(h,1,0,offer(h,1,0));close(h,1,0);dispatch(h,1,0);arrive(h,1,0);open(h,1,0);close(h,1,0);
            ok(h.r.lifts.ticket(person(2)).isEmpty()&&h.r.people.require(person(2)).anchor().equals(node(1,0)),"opposing request completes without occupied exchange deadlock");
            request(h,3,1,5,3);progress(h.run(()->h.r.lifts.planRestore(action(h,1,1),ACCESS)));
            ok(state(h,1,1).phase()==Phase.RESTORING&&h.r.lifts.envelope(car(1,1)).size()==1,"restoration reserves dock before physical projection");
            ok(h.run(()->h.r.lifts.planRestored(action(h,1,1),DENY)).outcome()==Outcome.BLOCKED,"unverified restore cannot board");
            progress(h.run(()->h.r.lifts.planRestored(action(h,1,1),OFF)));dispatch(h,1,1);open(h,1,1);board(h,1,1,offer(h,1,1));close(h,1,1);dispatch(h,1,1);arrive(h,1,1);open(h,1,1);close(h,1,1);
            ok(h.r.people.require(person(3)).anchor().equals(node(1,3))&&h.r.lifts.activeTickets()==0&&state(h,1,1).id().equals(car(1,1)),"restored same car ID carries actual next passenger");
        }
        pass("demand-only parking, no early release, opposing dock exchange, checkpoint, same-ID restoration");
    }
    private static void workPermit(Path dir)throws Exception{
        Path file=dir.resolve("work"),cp=dir.resolve("work-cp");var cell=new CellKey("world",41,79,1);var region=new Box("world",40,79,0,44,84,4);var outside=new CellKey("world",50,79,1);var op=new OperationId(id(8000));var foreign=new OperationId(id(8001));WorkPermit permit;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h,1,8,2,0,7);arm(h,1,0);arm(h,1,1);
            h.run(()->h.r.world.planClaim(cell,tower(1),"air",h.world));var intent=new MutationIntent(op,tower(1),cell,0,"air","stone");
            ok(h.run(()->h.r.world.planStage(intent)).code()==Code.PENDING,"raw mutation into commissioned shaft denied");
            ok(h.r.lifts.allowsOrdinaryWrite(outside)&&!h.r.lifts.allowsOrdinaryWrite(cell),"absolute volume, no broad tower lock");
            ok(h.run(()->h.r.lifts.planGrantWork(0,service(1),node(1,3),op,cell,region,p->true)).isEmpty(),"not disabled");
            request(h,1,1,0,6);request(h,2,1,7,5);dispatch(h,1,0);open(h,1,0);board(h,1,0,offer(h,1,0));close(h,1,0);dispatch(h,1,0);
            h.run(()->h.r.lifts.planHealth(service(1),node(1,3),0,LiftHealth.Condition.PLANNED_DISABLED,"work",(a,b,c)->true));
            ok(h.run(()->h.r.lifts.planGrantWork(0,service(1),node(1,3),op,cell,region,p->true)).isEmpty(),"moving reservation excludes worker body volume");
            arm(h,1,0);arm(h,1,1);arrive(h,1,0);open(h,1,0);close(h,1,0);
            ok(h.run(()->h.r.lifts.planGrantWork(0,service(1),node(1,3),op,cell,region,p->false)).isEmpty(),"proof denied");
            ok(h.run(()->h.r.lifts.planGrantWork(0,service(1),node(1,3),op,cell,region,p->{h.r.lifts.invalidateShaftObservation(service(1));return true;})).isEmpty(),"invalidation during proof denies grant");
            permit=h.run(()->h.r.lifts.planGrantWork(0,service(1),node(1,3),op,cell,region,p->true)).orElseThrow();
            ok(h.r.lifts.allowsWrite(op,tower(1),cell)&&!h.r.lifts.allowsWrite(foreign,tower(1),cell)&&!h.r.lifts.allowsWrite(op,tower(2),cell),"exact operation and owner");
            h.reject(()->h.r.lifts.planHealth(service(1),node(1,3),1,LiftHealth.Condition.READY,"early",(a,b,c)->true));
            ok(h.run(()->h.r.world.planStage(intent)).code()==Code.ACCEPTED,"permit allows exact durable world intent");
            ok(!h.run(()->h.r.lifts.planReleaseWork(permit,p->true)),"active world operation prevents release");
            arm(h,1,0);arm(h,1,1);
            dispatch(h,1,1);open(h,1,1);board(h,1,1,offer(h,1,1));close(h,1,1);dispatch(h,1,1);arrive(h,1,1);open(h,1,1);close(h,1,1);
            ok(h.r.people.require(person(2)).anchor().equals(node(1,5)),"disjoint downward trip while disabled station work held");
            request(h,3,1,5,0);dispatch(h,1,1);open(h,1,1);board(h,1,1,offer(h,1,1));close(h,1,1);dispatch(h,1,1);arrive(h,1,1);open(h,1,1);close(h,1,1);
            request(h,4,1,0,4);dispatch(h,1,1);open(h,1,1);board(h,1,1,offer(h,1,1));close(h,1,1);
            ok(h.run(()->h.r.lifts.planDispatch(action(h,1,1),ACCESS,OFF)).reason().equals("SHAFT_WORK_RESERVED")&&h.r.lifts.manifest(car(1,1)).size()==1,"upward traversal waits for intersecting work volume, retains rider");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.lifts.workPermit(op).orElseThrow().equals(permit)&&!r.lifts.allowsWrite(op,tower(1),cell),"work exclusion durable but write proof not restored");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(h.run(()->h.r.world.planAdvance(op,h.world)).code()==Code.REJECTED&&h.world.writes==0,"raw stale write denied");
            ok(!h.run(()->h.r.lifts.planReconcileWork(permit,p->false)),"unproven work rejoin");ok(h.run(()->h.r.lifts.planReconcileWork(permit,p->true)),"fresh work rejoin");
            // First advance makes a durable attempt; second observe invalidates proof just before setter.
            h.run(()->h.r.world.planAdvance(op,h.world));
            var port=new WorldCellsPort(){public Observation observe(CellKey c){h.r.lifts.invalidateShaftObservation(service(1));return h.world.observe(c);}public WriteResult compareWrite(MutationIntent i,Observation o){throw new AssertionError("stale permit reached setter");}};
            ok(h.run(()->h.r.world.planAdvance(op,port)).reason().equals("DOMAIN_AUTHORITY_LOST_NO_WRITE")&&h.world.writes==0,"fresh write guard after observation");
            ok(h.run(()->h.r.lifts.planReconcileWork(permit,p->true)),"rearm after invalidation");h.run(()->h.r.world.planAdvance(op,h.world));ok(h.run(()->h.r.world.planAdvance(op,h.world)).code()==Code.COMPLETED&&h.world.writes==1,"exactly one authorized physical fixture write");
            ok(!h.run(()->h.r.lifts.planReleaseWork(permit,p->false)),"no release without full body clearance");ok(h.run(()->h.r.lifts.planReleaseWork(permit,p->true)),"release after completed write and clearance");
            ok(!h.run(()->h.r.lifts.planReleaseWork(permit,p->true))&&h.run(()->h.r.lifts.planGrantWork(0,service(1),node(1,3),op,cell,region,p->true)).isEmpty(),"stale work commands cannot resurrect old authority");
            h.run(()->h.r.lifts.planHealth(service(1),node(1,3),1,LiftHealth.Condition.READY,"inspected",(a,b,c)->true));
            ok(!h.r.lifts.allowsWrite(op,tower(1),cell)&&h.r.lifts.workWatermark()==1,"protected shaft remains after work release");
            arm(h,1,1);dispatch(h,1,1);arrive(h,1,1);open(h,1,1);close(h,1,1);ok(h.r.people.require(person(4)).anchor().equals(node(1,4))&&h.r.lifts.activeTickets()==0,"blocked rider completes only after permit cleared and shaft rejoined");
        }
        pass("exact shaft-work mandate, collision with active sweep, independent travel, world mutation guard, checkpoint rejoin and clearance");
    }
    private static void managedStationWork(Path dir)throws Exception{
        Path file=dir.resolve("managed"),cp=dir.resolve("managed-cp");var cell=new CellKey("world",41,79,1);var region=new Box("world",40,79,0,44,84,4);var op=new OperationId(id(8100));WorkPermit permit;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h,1,8,2,0,7);arm(h,1,0);arm(h,1,1);
            request(h,1,1,0,6);dispatch(h,1,0);open(h,1,0);board(h,1,0,offer(h,1,0));close(h,1,0);
            long seq=h.r.sequence();
            ok(h.run(()->h.r.lifts.planBeginStationWork(0,service(1),node(1,3),op,cell,region,p->true)).isEmpty(),"cannot close station across already promised ride before departure");
            ok(h.r.sequence()==seq&&h.r.lifts.health(service(1),node(1,3)).condition()==LiftHealth.Condition.READY,"failed access does not disable station or write journal");
            dispatch(h,1,0);arrive(h,1,0);open(h,1,0);close(h,1,0);
            ok(h.r.lifts.ticket(person(1)).isEmpty(),"promised rider drains normally");
            ok(h.run(()->h.r.lifts.planBeginStationWork(0,service(1),node(1,3),op,cell,region,p->false)).isEmpty(),"missing entry evidence");
            long before=h.r.sequence();permit=h.run(()->h.r.lifts.planBeginStationWork(0,service(1),node(1,3),op,cell,region,p->true)).orElseThrow();
            ok(h.r.sequence()==before+1&&permit.stationManaged()&&h.r.lifts.health(service(1),node(1,3)).condition()==LiftHealth.Condition.PLANNED_DISABLED,"one durable frame for disable and exact permit");
            ok(h.r.lifts.allowsWrite(op,tower(1),cell)&&!h.r.lifts.allowsWrite(new OperationId(id(8101)),tower(1),cell),"only original operation allowed");
            ok(!h.run(()->h.r.lifts.planReleaseWork(permit,p->true)),"cannot bypass managed completion");
            h.reject(()->h.r.lifts.planHealth(service(1),node(1,3),1,LiftHealth.Condition.READY,"early",(a,b,c)->true));
            ok(!h.run(()->h.r.lifts.planFinishStationWork(permit,p->false,p->true)),"no release without clearance");
            ok(!h.run(()->h.r.lifts.planFinishStationWork(permit,p->true,p->false)),"no reopen without restored physical proof");
            request(h,2,1,7,5);arm(h,1,1);dispatch(h,1,1);open(h,1,1);board(h,1,1,offer(h,1,1));close(h,1,1);dispatch(h,1,1);arrive(h,1,1);open(h,1,1);close(h,1,1);
            ok(h.r.people.require(person(2)).anchor().equals(node(1,5)),"disjoint trip completes while exact permit held");
            request(h,3,1,0,4);arm(h,1,0);arm(h,1,1);
            ok(h.run(()->h.r.lifts.planDispatch(action(h,1,1),ACCESS,OFF)).outcome()!=Outcome.PROGRESSED&&h.r.lifts.ticket(person(3)).orElseThrow().state()==TicketState.WAITING,"new crossing ticket waits before boarding");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.lifts.workPermit(op).orElseThrow().equals(permit)&&!r.lifts.allowsWrite(op,tower(1),cell),"managed scope persists; physical grant unarmed");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(h.r.lifts.managedWorkAt(cell).orElseThrow().equals(permit),"checkpoint keeps managed origin");
            ok(h.run(()->h.r.lifts.planReconcileWork(permit,p->true)),"fresh work rearm");
            long before=h.r.sequence();ok(h.run(()->h.r.lifts.planFinishStationWork(permit,p->true,p->true)),"verified clearance and restoration release");
            ok(h.r.sequence()==before+1&&h.r.lifts.health(service(1),node(1,3)).condition()==LiftHealth.Condition.READY&&h.r.lifts.managedWorkAt(cell).isEmpty(),"atomic reopen and release");
            arm(h,1,1);dispatch(h,1,1);arrive(h,1,1);open(h,1,1);board(h,1,1,offer(h,1,1));close(h,1,1);dispatch(h,1,1);arrive(h,1,1);open(h,1,1);close(h,1,1);
            ok(h.r.people.require(person(3)).anchor().equals(node(1,4)),"same waiting ticket completes after work release");
        }
        pass("managed station closure: preserve promises, no durable wait, atomic grant/release, disjoint traffic and original rider resumes");
    }
    private static void buildGuard(Path dir)throws Exception{
        try(var h=new BusinessEconomySuite.H(new FileJournal(dir.resolve("build-guard")))){
            setup(h,1,5,2,0);setup(h,2,5,2,0);
            var c=new CellKey("world",41,74,1);var outside=new CellKey("world",50,74,1);var t2=new CellKey("world",90,74,1);
            var section=new Section(id(9201),tower(1),Kind.SHELL,Policy.STRICT,List.of(new Spec(c,"stone",List.of()),new Spec(outside,"stone",List.of())));
            var other=new Section(id(9202),tower(2),Kind.SHELL,Policy.STRICT,List.of(new Spec(t2,"stone",List.of())));
            h.run(()->h.r.builds.planRegister(section));h.run(()->h.r.builds.planRegister(other));
            var mandate=h.r.buildAssignments.assign(id(9901),tower(1),section.id(),c,100).orElseThrow();
            ok(h.run(()->h.r.buildExecutor.planStep(mandate,h.world,(w,o)->CellWorkDriver.Access.ALLOW)).reason().equals("SHAFT_WORK_MANDATE_REQUIRED"),"real BuildExecutor denies protected shaft");
            // A foreign player placed the requested block. A matching fingerprint is not a shaft-work permit.
            h.world.blocks.put(c,"stone");ok(h.run(()->h.r.buildExecutor.planStep(mandate,h.world,(w,o)->CellWorkDriver.Access.ADOPT_MANUAL)).status()==CellWorkDriver.Status.BLOCKED,"manual matching target cannot fake completion");h.world.blocks.remove(c);
            h.r.buildAssignments.release(mandate);
            finishBuild(h,section,outside,id(9902));finishBuild(h,other,t2,id(9903));
            ok(h.r.builds.summary(section.id()).pending()==1&&h.r.builds.summary(other.id()).allSpecifiedCellsVerified(),"outside roof and independent tower build normally");
            var task=h.r.builds.task(section.id(),c).orElseThrow();h.run(()->h.r.lifts.planHealth(service(1),node(1,2),0,LiftHealth.Condition.PLANNED_DISABLED,"planned build",(a,b,d)->true));
            var permit=h.run(()->h.r.lifts.planGrantWork(0,service(1),node(1,2),task.work().operation(),c,new Box("world",40,74,0,44,79,4),p->true)).orElseThrow();
            finishBuild(h,section,c,id(9904));ok(h.r.builds.summary(section.id()).allSpecifiedCellsVerified()&&h.world.writes==3,"normal build executor exact authorized write, no extra mutations");
            ok(h.run(()->h.r.lifts.planReleaseWork(permit,p->true)),"normal build permit release");
            // Whole-shaft geometry cannot be commissioned over a pre-existing active world operation.
            var s=h.r.lifts.service(service(2)).orElseThrow();var newLayout=new Layout("world",80,12,Axis.Z_POS,4,5);var newService=new Service(id(9020),s.tower(),s.profile(),s.capacity(),s.ticksPerBlock(),s.boardingWindowTicks(),s.stations());
            var busyCell=new CellKey("world",81,74,16);var op=new OperationId(id(9021));h.run(()->h.r.world.planClaim(busyCell,tower(2),"air",h.world));h.run(()->h.r.world.planStage(new MutationIntent(op,tower(2),busyCell,0,"air","glass")));
            h.reject(()->h.r.lifts.planRegister(newService,id(9022),node(2,1),newLayout,COMMISSION));
            h.reject(()->h.r.lifts.planRegister(newService,id(9022),node(2,1),layout(1),COMMISSION));
            ok(h.r.world.activeOperation(busyCell).orElseThrow().equals(op),"failed commission preserves previous order");
        }
        pass("actual construction planner guard, same-fingerprint denial, ordinary roof/other tower, exact build mandate, prior write and foreign ownership block commissioning");
    }
    private static void finishBuild(BusinessEconomySuite.H h,Section section,CellKey c,UUID builder)throws Exception{
        var token=h.r.buildAssignments.assign(builder,section.tower(),section.id(),c,100).orElseThrow();
        for(int i=0;i<10;i++){var r=h.run(()->h.r.buildExecutor.planStep(token,h.world,(w,o)->CellWorkDriver.Access.ALLOW));if(r.status()==CellWorkDriver.Status.VERIFIED)return;}
        throw new AssertionError("build did not finish");
    }
    private static void legacy(Path dir)throws Exception{
        var legacyCar=new UUID(1031,2);var legacyService=new UUID(1031,1);var dest=new UUID(1031,10);
        for(var name:List.of("i09b-active-custody.journal","i09b-active-custody-checkpoint.bin")){
            Path copy=dir.resolve("legacy-"+name);Files.copy(Path.of("VERIFIERING/compatibility/"+name),copy);
            try(var h=new BusinessEconomySuite.H(new FileJournal(copy))){
                var manifest=h.r.lifts.manifest(legacyCar);ok(manifest.size()==2&&manifest.stream().allMatch(t->t.car().equals(legacyCar)),"legacy custody bound to sole original car");
                ok(manifest.stream().filter(t->t.state()==TicketState.OFFERED).count()==1&&manifest.stream().filter(t->t.state()==TicketState.RIDING).count()==1,"exact old custody phases");
                ok(!h.r.lifts.reconciledCar(legacyCar)&&h.r.lifts.layout(legacyService).isEmpty(),"no invented current geometry/proof");
                h.reject(()->h.r.lifts.planAddCar(legacyService,id(888),dest,COMMISSION));
                progress(h.run(()->h.r.lifts.planReconcile(h.r.lifts.action(legacyCar).orElseThrow(),OFF)));
                var offered=manifest.stream().filter(t->t.state()==TicketState.OFFERED).map(Ticket::person).toList();progress(h.run(()->h.r.lifts.planBoard(h.r.lifts.action(legacyCar).orElseThrow(),offered,ACCESS,OFF)));
                progress(h.run(()->h.r.lifts.planClose(h.r.lifts.action(legacyCar).orElseThrow())));progress(h.run(()->h.r.lifts.planClosed(h.r.lifts.action(legacyCar).orElseThrow(),OFF)));progress(h.run(()->h.r.lifts.planDispatch(h.r.lifts.action(legacyCar).orElseThrow(),ACCESS,OFF)));
                h.advance(h.r.lifts.car(legacyCar).orElseThrow().due());progress(h.run(()->h.r.lifts.planArrive(h.r.lifts.action(legacyCar).orElseThrow(),OFF)));progress(h.run(()->h.r.lifts.planOpened(h.r.lifts.action(legacyCar).orElseThrow(),OFF)));progress(h.run(()->h.r.lifts.planExit(h.r.lifts.action(legacyCar).orElseThrow(),OFF)));
                ok(h.r.lifts.activeTickets()==0&&manifest.stream().allMatch(t->h.r.people.require(t.person()).anchor().equals(dest)),"all old tickets arrive exactly once");
                progress(h.run(()->h.r.lifts.planClose(h.r.lifts.action(legacyCar).orElseThrow())));progress(h.run(()->h.r.lifts.planClosed(h.r.lifts.action(legacyCar).orElseThrow(),OFF)));
                var geometry=new Layout("world",32,0,Axis.X_POS,4,5);
                ok(h.run(()->h.r.lifts.planAttachLayout(legacyService,geometry,COMMISSION)),"explicit single-legacy-service layout upgrade after drained obligations");
                ok(!h.r.lifts.reconciledCar(legacyCar)&&h.r.lifts.layout(legacyService).orElseThrow().equals(geometry),"upgrade requires fresh observations");
                h.run(()->h.r.lifts.planAddCar(legacyService,id(888),new UUID(905,10100),COMMISSION));
                ok(h.r.lifts.envelope(legacyCar).size()==1&&h.r.lifts.envelope(id(888)).size()==1,"two distinct dock reservations after explicit migration");
            }
            try(var r=new SimulationRoot(new FileJournal(copy))){ok(r.lifts.activeTickets()==0&&r.lifts.manifest(legacyCar).isEmpty()&&r.lifts.layout(legacyService).isPresent(),"new suffix after old format reopens");}
        }
        pass("actual I0.9b journal and checkpoint with OFFERED+RIDING, additive codec and exactly-once suffix");
    }
    private static void parkingLostAck(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();
        try(var h=new BusinessEconomySuite.H(disk)){
            setup(h,1,6,2,0,5);arm(h,1,0);arm(h,1,1);request(h,1,1,0,5);dispatch(h,1,0);open(h,1,0);board(h,1,0,offer(h,1,0));close(h,1,0);
            disk.ambiguous=durable;disk.failOn=disk.calls+1;var ticket=h.lane.submit(()->h.r.lifts.planDispatch(action(h,1,0),ACCESS,OFF)).orElseThrow();h.waitFor(ticket);
            ok(ticket.state()==AsyncCommandLane.State.UNKNOWN,"parking ACK lost cannot report success");
        }
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){
            ok(state(h,1,1).phase()==(durable?Phase.PARKING:Phase.IDLE)&&h.r.lifts.envelope(car(1,1)).size()==1,"both lost-ACK outcomes retain occupied dock");
            arm(h,1,0);arm(h,1,1);if(!durable)dispatch(h,1,0);
            ok(state(h,1,1).parkingFor().equals(car(1,0)),"same demand identity on retry");progress(h.run(()->h.r.lifts.planParked(action(h,1,1),OFF)));
            dispatch(h,1,0);arrive(h,1,0);open(h,1,0);close(h,1,0);ok(h.r.lifts.activeTickets()==0&&h.r.people.require(person(1)).anchor().equals(node(1,5)),"recovery exactly one arrival");
        }
        pass("parking intention lost ACK durable="+durable);
    }
    private static void pump(SimulationDriver d,long target){long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(30);for(;;){var r=d.pump(target,10000);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>limit)throw new AssertionError("driver "+r);Thread.yield();}}
    private static void stress(Path dir,int seed,int cars,int riders)throws Exception{
        try(var h=new BusinessEconomySuite.H(new FileJournal(dir.resolve("stress-"+seed)))){
            int[] initial=cars==2?new int[]{0,11}:new int[]{0,5,11};setup(h,1,12,4,initial);var rng=new Random(seed);var destinations=new ArrayList<UUID>();
            for(int i=0;i<riders;i++){int from=rng.nextInt(12),to=rng.nextInt(11);if(to>=from)to++;request(h,i+1,1,from,to);destinations.add(node(1,to));}
            var boarded=new HashSet<UUID>();var exited=new HashSet<UUID>();int[] parks={0},restores={0},peak={0};
            EvidencePort evidence=(check,a,s,c,affected,custody)->{
                if(custody.size()>s.capacity())throw new AssertionError("overcapacity");peak[0]=Math.max(peak[0],custody.size());
                if(check==Check.BOARD)for(var t:affected){if(!c.id().equals(t.car())||!boarded.add(t.person()))throw new AssertionError("wrong/duplicate boarding");}
                if(check==Check.EXIT)for(var t:affected){if(!c.id().equals(t.car())||!exited.add(t.person()))throw new AssertionError("wrong/duplicate exit");}
                if(check==Check.PARK)parks[0]++;if(check==Check.RESTORE)restores[0]++;
                for(int x=0;x<cars;x++)for(int y=x+1;y<cars;y++)if(overlaps(h,1,x,y))throw new AssertionError("overlapping committed envelopes");return Proof.OFFSCREEN;
            };
            var d=h.r.driver(new SimulationDriver.Ports(s->false,(a,b,c)->RevenueProof.UNKNOWN,(a,b)->false,(a,b)->true),Set.of(Mode.LIFT),4096,null,0,null,null,new LiftStepper.Ports((p,t)->Optional.of(service(1)),ACCESS,evidence));
            pump(d,20000);
            if(h.r.lifts.activeTickets()!=0){System.out.printf("STRESS_BLOCKED seed=%d tickets=%d carStates=%s%n",seed,h.r.lifts.activeTickets(),java.util.stream.IntStream.range(0,cars).mapToObj(c->state(h,1,c)+" manifest="+h.r.lifts.manifest(car(1,c))).toList());}
            ok(h.r.lifts.activeTickets()==0&&h.r.trips.liftLegCount()==0,"all finite demand drained seed="+seed);
            for(int i=0;i<riders;i++)ok(h.r.people.require(person(i+1)).anchor().equals(destinations.get(i)),"individual destination");
            ok(boarded.size()==riders&&exited.size()==riders&&h.r.lifts.activeCarCount()==0,"exact counts and no remaining active car work");
            System.out.printf("SHARED_SHAFT_STRESS seed=%d cars=%d riders=%d board=%d exit=%d peak=%d parks=%d restores=%d steps=%d%n",seed,cars,riders,boarded.size(),exited.size(),peak[0],parks[0],restores[0],d.liftMetrics().carSteps());
        }
        pass("autonomous finite-demand shared-shaft seed "+seed);
    }
    private static void dynamicTraffic(Path dir)throws Exception{
        try(var h=new BusinessEconomySuite.H(new FileJournal(dir.resolve("dynamic")))){
            setup(h,1,12,4,0,5,11);var rng=new Random(104729);var destinations=new ArrayList<UUID>();var boarded=new HashSet<UUID>();var exited=new HashSet<UUID>();var denied=new boolean[]{true};int[] refused={0};
            EvidencePort evidence=(check,a,s,c,affected,custody)->{
                if(check==Check.ARRIVE&&c.id().equals(car(1,0))&&denied[0]){refused[0]++;return Proof.DENIED;}
                if(custody.size()>s.capacity())throw new AssertionError("overcapacity");
                if(check==Check.BOARD)for(var t:affected)if(!c.id().equals(t.car())||!boarded.add(t.person()))throw new AssertionError("duplicate dynamic board");
                if(check==Check.EXIT)for(var t:affected)if(!c.id().equals(t.car())||!exited.add(t.person()))throw new AssertionError("duplicate dynamic exit");
                for(int x=0;x<3;x++)for(int y=x+1;y<3;y++)if(overlaps(h,1,x,y))throw new AssertionError("dynamic sweep conflict");return Proof.OFFSCREEN;
            };
            var d=h.r.driver(new SimulationDriver.Ports(s->false,(a,b,c)->RevenueProof.UNKNOWN,(a,b)->false,(a,b)->true),Set.of(Mode.LIFT),4096,null,0,null,null,new LiftStepper.Ports((p,t)->Optional.of(service(1)),ACCESS,evidence));
            for(int wave=0;wave<8;wave++){
                for(int n=0;n<12;n++){int from=rng.nextInt(12),to=rng.nextInt(11);if(to>=from)to++;int p=wave*12+n+1;request(h,p,1,from,to);destinations.add(node(1,to));}
                if(wave==3){denied[0]=false;h.r.lifts.invalidateShaftObservation(service(1));}
                pump(d,(wave+1)*70L);
            }
            pump(d,20000);
            ok(refused[0]>0,"actual arrival proof denial exercised");ok(h.r.lifts.activeTickets()==0&&h.r.trips.liftLegCount()==0,"dynamic demand fully drained");
            ok(boarded.size()==96&&exited.size()==96&&h.r.lifts.activeCarCount()==0,"dynamic exactly-once counts");
            for(int i=0;i<96;i++)ok(h.r.people.require(person(i+1)).anchor().equals(destinations.get(i)),"dynamic individual destination");
            System.out.printf("SHARED_SHAFT_DYNAMIC seed=104729 waves=8 riders=96 board=%d exit=%d deniedArrivalChecks=%d steps=%d%n",boarded.size(),exited.size(),refused[0],d.liftMetrics().carSteps());
        }
        pass("dynamic shared-shaft demand in eight waves with local arrival denial and observation invalidation");
    }
    private static void physicalGeometry(Path dir)throws Exception{
        var palette=new CabinGeometry.Palette("iron","iron","glass");
        for(var axis:Axis.values())for(var profile:Profile.values()){
            int width=switch(profile){case SERVICE->3;case STANDARD->4;case EXPRESS->5;};
            var s=new Service(id(501),tower(1),profile,4,1,6,List.of(new Station(node(1,0),64),new Station(node(1,1),74)));
            var l=new Layout("world",40,0,axis,width,5,VerticalReference.STANDING_FEET);
            var shape=CabinGeometry.shape(s,l,new CabinGeometry.Pose(64,8),true,palette);
            ok(shape.cells().size()==20*(width-2)&&shape.volume().minY()==63&&shape.volume().maxY()==68,"deck/roof from feet, moving width");
            ok(shape.cells().values().stream().filter("iron"::equals).count()==8L*(width-2)&&shape.cells().values().stream().filter("glass"::equals).count()==3L*(width-2),"deck roof and open dock end");
            ok(shape.cells().keySet().stream().allMatch(l.dock(64)::contains),"dock covers real deck and roof");
            for(boolean up:List.of(true,false)){
                int from=up?64:74,to=up?74:64;
                var c=new Car(car(1,0),s.id(),node(1,up?0:1),node(1,up?1:0),up?Direction.UP:Direction.DOWN,Phase.MOVING,1,0);
                var pose=new CabinGeometry.Pose(from,8);int steps=0;
                var simulated=new HashMap<CellKey,String>(CabinGeometry.shape(s,l,pose,true,palette).cells());
                while(true){var next=CabinGeometry.step(s,l,c,pose,palette);if(next.isEmpty())break;var step=next.orElseThrow();
                    ok(step.expected().keySet().equals(step.target().keySet())&&step.expected().entrySet().stream().allMatch(e->simulated.getOrDefault(e.getKey(),"air").equals(e.getValue())),"exact union with old-only air and overlap");
                    ok(step.expected().keySet().stream().allMatch(l.volume(s)::contains),"full sweep within shaft");
                    var n=step.after().pose();ok(Math.abs(n.feetY()-pose.feetY())+Math.abs(n.offset()-pose.offset())==1,"one block per step");
                    if(n.feetY()!=pose.feetY())ok(n.offset()==(up?0:4),"vertical travel only own lane");
                    simulated.putAll(step.target());pose=n;ok(++steps<=26,"bounded canonical route");
                }
                ok(pose.equals(new CabinGeometry.Pose(to,8))&&steps==(up?26:18),"complete up/down route to dock");
                ok(CabinGeometry.next(s,c,new CabinGeometry.Pose(69,8)).isEmpty(),"no invented mid-shaft dock");
            }
        }
        var file=dir.resolve("physical-layout");var cp=dir.resolve("physical-layout-cp");
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setupTower(h,1,3);var s=createService(h,1,3,2);
            var l=new Layout("world",40,0,Axis.Z_POS,4,5,VerticalReference.STANDING_FEET);
            h.reject(()->h.r.lifts.planRegister(s,car(1,0),node(1,0),new Layout("world",40,0,Axis.Z_POS,3,5,VerticalReference.STANDING_FEET),COMMISSION));
            h.run(()->h.r.lifts.planRegister(s,car(1,0),node(1,0),l,COMMISSION));
            ok(!h.r.lifts.allowsOrdinaryWrite(new CellKey("world",41,63,8)),"physical deck reserved");
            ok(h.r.lifts.allowsOrdinaryWrite(new CellKey("world",41,62,8)),"space below deck not reserved");
            arm(h,1,0);request(h,1,1,0,2);dispatch(h,1,0);open(h,1,0);board(h,1,0,offer(h,1,0));close(h,1,0);dispatch(h,1,0);
            var pose=new CabinGeometry.Pose(64,8);while(true){var st=CabinGeometry.step(s,l,state(h,1,0),pose,palette);if(st.isEmpty())break;var a=st.orElseThrow();
                ok(a.expected().keySet().stream().allMatch(c->h.r.lifts.envelope(car(1,0)).stream().anyMatch(b->b.contains(c))),"actual Fleet envelope includes entire derived next step");pose=a.after().pose();}
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.lifts.layout(service(1)).orElseThrow().verticalReference()==VerticalReference.STANDING_FEET,"journal retains explicit feet convention");r.exportCheckpoint(cp);}
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.lifts.layout(service(1)).orElseThrow().verticalReference()==VerticalReference.STANDING_FEET&&r.lifts.car(car(1,0)).orElseThrow().phase()==Phase.MOVING,"checkpoint retains physical layout and travel");}
        pass("standing deck, all profile/axis geometry, canonical up/down step union, real reservation and journal/checkpoint (local model)");
    }
    /** New group integration, NOT actual native effects. The world model deliberately supplies
     * the compare/write result so the real gateway's durable phases and reservations can be audited. */
    private static final class GroupModel implements CellGroup.Port{
        final FoundationSuite.World world;boolean blocked,refuse,partial;int calls;
        GroupModel(FoundationSuite.World world){this.world=world;}
        public WorldCellsPort.Observation observe(CellKey key){return world.observe(key);}
        public boolean ready(CellGroup group,Map<CellKey,WorldCellsPort.Observation> observed){return !blocked&&observed.size()==group.cells().size();}
        public WorldCellsPort.WriteResult compareWrite(CellGroup group,Map<CellKey,WorldCellsPort.Observation> observed){
            calls++;if(refuse)return WorldCellsPort.WriteResult.REFUSED_NO_WRITE;
            for(var d:group.cells())if(d.changes()){world.blocks.put(d.key(),d.after());world.writes++;if(partial)return WorldCellsPort.WriteResult.UNKNOWN;}
            return WorldCellsPort.WriteResult.APPLIED;
        }
    }
    private static final CabinGeometry.Palette GROUP_PALETTE=new CabinGeometry.Palette("iron","stone","glass");
    private static void movingGroupFixture(BusinessEconomySuite.H h)throws Exception{
        setupTower(h,1,3);var s=createService(h,1,3,2);var l=new Layout("world",40,0,Axis.Z_POS,4,5,VerticalReference.STANDING_FEET);
        h.run(()->h.r.lifts.planRegister(s,car(1,0),node(1,0),l,COMMISSION));arm(h,1,0);request(h,1,1,0,2);dispatch(h,1,0);open(h,1,0);board(h,1,0,offer(h,1,0));close(h,1,0);dispatch(h,1,0);
        var initial=CabinGeometry.shape(s,l,new CabinGeometry.Pose(64,8),true,GROUP_PALETTE);h.world.blocks.putAll(initial.cells());
        var pose=new CabinGeometry.Pose(64,8);var cells=new LinkedHashSet<CellKey>();
        while(true){var st=CabinGeometry.step(s,l,state(h,1,0),pose,GROUP_PALETTE);if(st.isEmpty())break;var a=st.orElseThrow();cells.addAll(a.expected().keySet());pose=a.after().pose();}
        for(var c:cells)h.run(()->h.r.world.planClaim(c,tower(1),h.world.observe(c).fingerprint(),h.world));
    }
    private static CellGroup groupAt(BusinessEconomySuite.H h,int y,int z){return h.r.carrierGroup(action(h,1,0),new CabinGeometry.Pose(y,z),GROUP_PALETTE).orElseThrow();}
    private static void groupedMotion(Path dir)throws Exception{
        var file=dir.resolve("group-motion");var cp=dir.resolve("group-motion-cp");CellGroup first,second,third;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            movingGroupFixture(h);var model=new GroupModel(h.world);first=groupAt(h,64,8);
            ok(h.r.carrierGroup(action(h,1,0),new CabinGeometry.Pose(64,7),GROUP_PALETTE).isEmpty(),"no jump past unverified preceding step");
            var subset=new CellGroup(first.id(),first.tower(),first.subject(),first.revision(),first.session(),first.epoch(),first.command(),first.cells().stream().filter(CellGroup.Delta::changes).toList());
            ok(h.run(()->h.r.world.planGroupAdvance(subset,model)).reason().equals("GROUP_AUTHORITY_OR_CELL_BUSY"),"subset cannot authorize partial cabin");
            long seq=h.r.sequence();model.blocked=true;for(int i=0;i<20;i++)ok(h.run(()->h.r.world.planGroupAdvance(first,model)).reason().equals("GROUP_PREFLIGHT_WAIT"),"blocked group no durable retry");
            ok(h.r.sequence()==seq&&model.calls==0&&h.r.world.group(first.id()).isEmpty(),"no attempt or effect on known wait");
            model.blocked=false;ok(h.run(()->h.r.world.planGroupAdvance(first,model)).reason().equals("GROUP_ATTEMPT_DURABLE")&&model.calls==0,"durable attempt before group effect");
            ok(first.keys().stream().allMatch(c->h.r.world.activeOperation(c).filter(first.id()::equals).isPresent()),"all affected cells reserved even unchanged");
            var changed=first.cells().stream().filter(CellGroup.Delta::changes).findFirst().orElseThrow();
            ok(h.run(()->h.r.world.planAudit(changed.key(),h.world)).reason().equals("GROUP_COORDINATOR_REQUIRED"),"ordinary audit cannot split group");
            h.world.generation++;ok(h.run(()->h.r.world.planGroupAdvance(first,model)).reason().equals("GROUP_LATE_WAIT_NO_WRITE")&&model.calls==0,"changed generation after attempt ACK no write");
            ok(h.run(()->h.r.world.planGroupAdvance(first,model)).reason().equals("GROUP_ATTEMPT_DURABLE"),"same original retry");
            model.refuse=true;ok(h.run(()->h.r.world.planGroupAdvance(first,model)).reason().equals("GROUP_REFUSED_NO_WRITE")&&h.world.writes==0,"late adapter denial no effect");
            ok(h.run(()->h.r.world.planReleaseUnwrittenGroup(first.id())).code()==Code.ACCEPTED&&first.keys().stream().noneMatch(c->h.r.world.activeOperation(c).isPresent()),"proven unwritten group can release without touching Fleet occupancy");
            ok(h.r.lifts.envelope(car(1,0)).size()==3,"release does not surrender Fleet sweep");
            model.refuse=false;h.run(()->h.r.world.planGroupAdvance(first,model));
            ok(h.run(()->h.r.world.planGroupAdvance(first,model)).code()==Code.COMPLETED,"group commits whole actual readback");
            ok(first.cells().stream().allMatch(d->h.r.world.cellState(d.key()).filter(c->c.expected().equals(d.after())&&c.revision()==d.revision()+(d.changes()?1:0)).isPresent()),"exact existing cell revisions updated once");
            int writes=h.world.writes;ok(h.run(()->h.r.world.planGroupAdvance(first,model)).reason().equals("GROUP_HISTORICAL_RECEIPT")&&h.world.writes==writes,"historical receipt no replay");
            ok(first.keys().stream().noneMatch(c->h.r.world.activeOperation(c).isPresent()),"whole group released after readback ACK");
            second=groupAt(h,64,7);h.run(()->h.r.world.planGroupAdvance(second,model));ok(h.run(()->h.r.world.planGroupAdvance(second,model)).code()==Code.COMPLETED,"next exact step allowed");
            third=groupAt(h,64,6);h.run(()->h.r.world.planGroupAdvance(third,model));model.partial=true;
            ok(h.run(()->h.r.world.planGroupAdvance(third,model)).code()==Code.QUARANTINED,"partial effect quarantines whole group");
            ok(third.keys().stream().allMatch(c->h.r.world.cellState(c).orElseThrow().quarantined()&&h.r.world.activeOperation(c).filter(third.id()::equals).isPresent()),"no individual reuse after partial effect");
            ok(h.r.carrierGroup(action(h,1,0),new CabinGeometry.Pose(64,5),GROUP_PALETTE).isEmpty(),"no progress after ambiguous effect");
            var unrelated=new CellKey("world",500,64,500);var op=new OperationId(id(8900));h.run(()->h.r.world.planClaim(unrelated,tower(2),"air",h.world));h.run(()->h.r.world.planStage(new MutationIntent(op,tower(2),unrelated,0,"air","stone")));h.run(()->h.r.world.planAdvance(op,h.world));ok(h.run(()->h.r.world.planAdvance(op,h.world)).code()==Code.COMPLETED,"unrelated cell remains live");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.world.group(first.id()).orElseThrow().phase()==WorldMutationGateway.Phase.VERIFIED&&r.world.group(third.id()).orElseThrow().phase()==WorldMutationGateway.Phase.QUARANTINED,"replay retains group outcomes");r.exportCheckpoint(cp);}
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.world.group(second.id()).orElseThrow().phase()==WorldMutationGateway.Phase.VERIFIED&&third.keys().stream().allMatch(c->r.world.activeOperation(c).filter(third.id()::equals).isPresent()),"checkpoint retains receipts and ambiguous scope");}
        pass("grouped physical cell gateway: exact Fleet mandate, stable no-write waits, late ACK, original receipts, partial quarantine and checkpoint");
    }
    private static void orphanGroup(Path dir)throws Exception{
        var file=dir.resolve("group-orphan");CellGroup g;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){movingGroupFixture(h);g=groupAt(h,64,8);var m=new GroupModel(h.world);h.run(()->h.r.world.planGroupAdvance(g,m));ok(m.calls==0,"attempt is durable but unwritten in fixture");}
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){var m=new GroupModel(h.world);ok(h.run(()->h.r.world.planGroupAdvance(g,m)).reason().equals("GROUP_ORPHAN_ATTEMPT")&&m.calls==0,"never replay orphan group on reboot");}
        pass("orphaned grouped attempt not replayed (local journal)");
    }
    /** Deliberately never-ending physical progress from a test MotionPort. Only
     * the scheduler is under test here, not a physical effect or a fake receipt. */
    private static void physicalRounds(Path dir)throws Exception{
        try(var h=new BusinessEconomySuite.H(new FileJournal(dir.resolve("physical-rounds")))){
            setup(h,1,8,2,0,7);arm(h,1,0);arm(h,1,1);
            request(h,1,1,0,2);request(h,2,1,7,5);
            for(int i=0;i<2;i++){dispatch(h,1,i);open(h,1,i);board(h,1,i,offer(h,1,i));close(h,1,i);}
            dispatch(h,1,0);dispatch(h,1,1);
            var calls=new LinkedHashMap<Long,Map<UUID,Integer>>();var actions=new ArrayList<UUID>();boolean[] waiting={false};
            LiftStepper.MotionPort motion=a->{calls.computeIfAbsent(h.now(),k->new HashMap<>()).merge(a.car(),1,Integer::sum);actions.add(a.car());return Optional.of(com.simblocktower.foundation.journal.Transition.done(new Result(waiting[0]?Outcome.WAITING:Outcome.PHYSICAL_PROGRESS,"SCHEDULER_TEST_SIGNAL")));};
            var d=h.r.driver(new SimulationDriver.Ports(s->false,(a,b,c)->RevenueProof.UNKNOWN,(a,b)->false,(a,b)->true),Set.of(Mode.LIFT),4096,null,0,null,null,new LiftStepper.Ports((p,t)->Optional.of(service(1)),ACCESS,OFF,motion));
            long target=h.now()+1000,deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10);
            while(actions.size()<40){var r=d.pump(target,1);if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>deadline)throw new AssertionError("physical progress scheduler "+r);Thread.yield();}
            ok(calls.size()>=5,"calendar advances despite never-ending physical progress");
            ok(calls.values().stream().flatMap(m->m.values().stream()).allMatch(n->n<=4),"at most four physical-only rounds at one cursor");
            ok(java.util.stream.IntStream.range(1,actions.size()).allMatch(n->!actions.get(n).equals(actions.get(n-1))),"round robin across disjoint active cars");
            ok(state(h,1,0).phase()==Phase.MOVING&&state(h,1,1).phase()==Phase.MOVING&&h.r.lifts.activeTickets()==2,"no inferred arrival or custody release from scheduling signal");
            waiting[0]=true;calls.clear();actions.clear();long now=h.now();deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10);
            while(h.lane.metrics().inFlight()||h.now()<now+5){var r=d.pump(target,1);if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>deadline)throw new AssertionError("physical wait scheduler "+r);Thread.yield();}
            while(!h.lane.idle()){h.lane.pump();if(System.nanoTime()>deadline)throw new AssertionError("lane drain deadline");Thread.yield();}
            ok(calls.values().stream().flatMap(m->m.values().stream()).allMatch(n->n<=1),"real waiting does not repeat rounds at the same cursor");
            ok(h.r.lifts.activeTickets()==2&&state(h,1,0).phase()==Phase.MOVING&&state(h,1,1).phase()==Phase.MOVING,"waiting retains both manifests and envelopes");
        }
        pass("bounded physical-only rounds: continuous progress does not starve calendar, both cars rotate, actual waiting never spins");
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-shared-shaft-");try{if(args.length==1&&args[0].equals("managed-work")){managedStationWork(dir);}else if(args.length==1&&args[0].equals("legacy-work")){workPermit(dir);}else if(args.length==1&&args[0].equals("physical-rounds")){physicalRounds(dir);}else{disjointMotion(dir);competingSweep(dir);parking(dir);workPermit(dir);buildGuard(dir);legacy(dir);parkingLostAck(false);parkingLostAck(true);stress(dir,1,2,60);stress(dir,2,3,80);stress(dir,3,3,100);dynamicTraffic(dir);physicalGeometry(dir);groupedMotion(dir);orphanGroup(dir);managedStationWork(dir);physicalRounds(dir);}}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("SHARED_SHAFT_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());}
}
