package com.simblocktower.foundation;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.person.TripCoordinator.*;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.construction.CellWorkDriver;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/** Production modules and actual FileJournal. Body and offscreen evidence are explicit fixture ports, not real Minecraft. */
public final class PersonTravelSuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(991,n);}
    private static TowerId tower(long n){return new TowerId(id(n));}
    private static final Actor HOST=new Actor(id(0),true);
    private static final Set<Mode> ALL=EnumSet.allOf(Mode.class);
    private static final Set<Mode> WALK=EnumSet.complementOf(EnumSet.of(Mode.LIFT));
    private static final Set<Mode> NO_MODES=Set.of();
    private static CellKey cell(int x,int y){return new CellKey("world",x,y,0);}
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String s){groups++;System.out.println("PASS_JVM_PERSON "+s);}
    private static void drain(AsyncCommandLane l)throws Exception{
        long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
        while(!l.idle()){l.pump();if(System.nanoTime()>until)throw new AssertionError("command timeout");Thread.sleep(1);}
    }
    private static <T>T run(AsyncCommandLane l,Supplier<Transition<T>> c)throws Exception{
        var t=l.submit(c).orElseThrow();drain(l);ok(t.state()==AsyncCommandLane.State.SUCCEEDED,"command "+t.state()+": "+t.reason());return t.value();
    }
    private static void reject(AsyncCommandLane l,Supplier<Transition<?>> c)throws Exception{
        var t=l.submit(c::get).orElseThrow();drain(l);ok(t.state()==AsyncCommandLane.State.REJECTED,"reject: "+t.state()+" "+t.reason());
    }
    private static void setupTower(SimulationRoot r,long t,int x,int y){
        var owner=new Actor(id(10000+t),false);ok(r.towers.issue(HOST,id(t),owner.player()),"issue tower");
        ok(r.towers.place(owner,id(t),0,"T"+t,new Placement(cell(x,y),Facing.NORTH,new Template(12,5,5,10),new HeightLimits(-64,320))),"place tower");
    }
    private static Node node(long id,long tower,int x,int y,NodeKind kind){return new Node(id(id),tower(tower),cell(x,y),kind);}
    private static Edge edge(long id,long from,long to,Mode mode,long duration){return new Edge(id(id),id(from),id(to),mode,duration,1,true);}
    private static final class BodyFixture implements BodyPort {
        boolean spawn=true,unique=true,absent=true;
        public boolean uniqueBodyAt(Person p,UUID e,long g,Node a){return unique;}
        public boolean uniqueCurrentBody(Person p,UUID e,long g){return unique;}
        public boolean safeToUnbind(Person p){return absent;}
        public boolean safeToSpawn(Person p,Node a){return spawn;}
    }
    private static void network(SimulationRoot r,AsyncCommandLane l)throws Exception{
        run(l,()->r.floors.planRegister(tower(100),1));
        for(Node n:List.of(node(1,100,1,64,NodeKind.INTERIOR),node(2,100,2,64,NodeKind.ENTRANCE),node(3,101,41,90,NodeKind.ENTRANCE),node(4,101,42,90,NodeKind.INTERIOR),node(5,100,3,69,NodeKind.INTERIOR),node(6,100,4,64,NodeKind.INTERIOR)))run(l,()->r.routes.planNode(n));
        for(Edge e:List.of(edge(11,1,2,Mode.WALK,10),edge(12,2,3,Mode.OUTDOOR,30),edge(13,3,4,Mode.WALK,10),edge(14,1,5,Mode.LIFT,5),edge(15,1,6,Mode.WALK,15),edge(16,6,2,Mode.WALK,5),edge(17,2,1,Mode.WALK,10),edge(18,5,1,Mode.STAIRS,20),edge(19,1,5,Mode.STAIRS,20),edge(20,4,3,Mode.WALK,10),edge(21,3,2,Mode.OUTDOOR,30)))run(l,()->r.routes.planEdge(e));
    }
    private static void clock(SimulationRoot r,AsyncCommandLane l,long tick)throws Exception{ok(run(l,()->r.calendar.planAdvance(tick,1000000,false))==tick,"clock target "+tick);}
    private static Person create(SimulationRoot r,AsyncCommandLane l,long p,long n)throws Exception{return run(l,()->r.people.planCreate(id(p),"NPC "+p,Depth.VISITOR,id(n)));}
    private static long rev(SimulationRoot r,long p){return r.people.require(id(p)).revision();}
    private static Trip start(SimulationRoot r,AsyncCommandLane l,long p,long destination,Set<Mode> modes)throws Exception{return run(l,()->r.trips.planStart(id(p),rev(r,p),id(destination),modes,4096));}
    private static Person bind(SimulationRoot r,AsyncCommandLane l,long p,long entity,BodyFixture port)throws Exception{
        var reserved=run(l,()->r.people.planReserveBody(id(p),rev(r,p),id(entity),port));
        ok(!r.people.authorizes(id(p),id(entity),reserved.body().generation()),"reservation is not active body");
        return run(l,()->r.people.planConfirmBody(id(p),reserved.body().generation(),id(entity),port));
    }
    private static void routeAndBodies(Path dir)throws Exception{
        Path file=dir.resolve("person-world"),cp=dir.resolve("person-cp");Action oldAction;long bodyGeneration;Trip current;var port=new BodyFixture();
        try(var r=new SimulationRoot(new FileJournal(file))){
            setupTower(r,100,0,64);setupTower(r,101,40,90);r.towers.start(HOST);var l=r.enableRuntime(32);network(r,l);
            reject(l,()->r.routes.planNode(node(99,100,1,200,NodeKind.INTERIOR)));
            reject(l,()->r.routes.planEdge(edge(99,1,4,Mode.WALK,1)));reject(l,()->r.routes.planEdge(edge(99,1,3,Mode.OUTDOOR,1)));
            var p=create(r,l,200,1);var p2=create(r,l,201,1);
            reject(l,()->r.people.planCreate(id(200),"duplicate",Depth.PERSISTENT,id(1)));
            var employed=run(l,()->r.people.planEmployment(p.id(),p.revision(),new Job(Employment.TOWER,tower(100),"BUILDER")));
            ok(employed.depth()==Depth.PERSISTENT&&employed.id().equals(p.id()),"employment promotes without new identity");
            reject(l,()->r.people.planEmployment(p.id(),employed.revision(),new Job(Employment.TOWER,tower(101),"MANAGER")));
            run(l,()->r.people.planRename(p.id(),rev(r,200),"Anna"));
            var active=bind(r,l,200,500,port);long firstGeneration=active.body().generation();ok(r.people.authorizes(p.id(),id(500),firstGeneration),"body active");
            reject(l,()->r.people.planReserveBody(p2.id(),rev(r,201),id(500),port));
            current=start(r,l,200,4,WALK);ok(current.steps().stream().map(Step::mode).toList().equals(List.of(Mode.WALK,Mode.OUTDOOR,Mode.WALK)),"registered entrance bridge across differing F0");
            reject(l,()->r.trips.planStart(p.id(),rev(r,200),id(5),ALL,4096));
            reject(l,()->r.trips.planStart(p2.id(),rev(r,201),id(4),ALL,1));
            var action=r.trips.action(p.id()).orElseThrow();long seq=r.sequence();for(int i=0;i<1000;i++)ok(r.trips.action(p.id()).orElseThrow().equals(action),"stable movement action");ok(r.sequence()==seq,"polling no durable frame");
            ok(run(l,()->r.trips.planPhysicalArrival(action,(a,n)->true)).status()==Status.WAITING,"no early arrival");clock(r,l,10);
            ok(run(l,()->r.trips.planPhysicalArrival(action,(a,n)->false)).status()==Status.BLOCKED,"body proof not inferred");
            ok(run(l,()->r.trips.planOffscreen(p.id(),current.serial(),0,(person,t)->true)).status()==Status.BODY_REQUIRED,"live body cannot virtualize");
            r.people.invalidateBodyObservation(p.id());ok(r.trips.action(p.id()).isEmpty(),"lifecycle invalidates action");
            run(l,()->r.people.planConfirmBody(p.id(),firstGeneration,id(500),port));var refreshed=r.trips.action(p.id()).orElseThrow();ok(!refreshed.equals(action),"rejoin invalidates old action epoch");
            ok(run(l,()->r.trips.planPhysicalArrival(action,(a,n)->true)).status()==Status.STALE,"stale action rejected");
            ok(run(l,()->r.trips.planPhysicalArrival(refreshed,(a,n)->{r.people.invalidateBodyObservation(p.id());return true;})).status()==Status.BLOCKED,"proof invalidated during observation");
            run(l,()->r.people.planConfirmBody(p.id(),firstGeneration,id(500),port));var firstArrival=r.trips.action(p.id()).orElseThrow();
            ok(run(l,()->r.trips.planPhysicalArrival(firstArrival,(a,n)->n.id().equals(id(2)))).status()==Status.WAITING,"arrival first leg");
            ok(r.people.require(p.id()).anchor().equals(id(2)),"source anchor advances only on proof");
            port.absent=false;reject(l,()->r.people.planUnbind(p.id(),firstGeneration,port));port.absent=true;
            run(l,()->r.people.planUnbind(p.id(),firstGeneration,port));ok(!r.people.authorizes(p.id(),id(500),firstGeneration),"old saved entity permanently stale");
            reject(l,()->r.people.planConfirmBody(p.id(),firstGeneration,id(500),port));
            clock(r,l,40);ok(run(l,()->r.trips.planOffscreen(p.id(),current.serial(),1,(person,t)->false)).status()==Status.BLOCKED,"mixed/unknown segment rejected");
            ok(run(l,()->r.trips.planOffscreen(p.id(),current.serial(),1,(person,t)->true)).status()==Status.WAITING,"offscreen leg with certified interval");
            ok(r.people.require(p.id()).anchor().equals(id(3)),"different F0 entrance anchor");
            var rejoin=bind(r,l,200,501,port);bodyGeneration=rejoin.body().generation();oldAction=r.trips.action(p.id()).orElseThrow();l.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.people.require(id(200)).name().equals("Anna")&&r.people.size()==2,"identity and rename restored");ok(r.trips.action(id(200)).isEmpty(),"restart requires actual current body proof");r.exportCheckpoint(cp);}
        try(var r=new SimulationRoot(new FileJournal(cp))){
            var l=r.enableRuntime(16);ok(r.trips.action(id(200)).isEmpty(),"checkpoint has no stale transient authority");
            ok(run(l,()->r.trips.planPhysicalArrival(oldAction,(a,n)->true)).status()==Status.STALE,"old boot action rejected");
            port.unique=false;final long bg=bodyGeneration;reject(l,()->r.people.planConfirmBody(id(200),bg,id(501),port));port.unique=true;
            run(l,()->r.people.planConfirmBody(id(200),bg,id(501),port));clock(r,l,50);
            var a=r.trips.action(id(200)).orElseThrow();ok(run(l,()->r.trips.planPhysicalArrival(a,(x,n)->true)).status()==Status.ARRIVED,"final physical arrival");
            ok(r.people.require(id(200)).anchor().equals(id(4))&&r.people.require(id(200)).job().tower().equals(tower(100)),"same person/job across towers");
            ok(run(l,()->r.trips.planPhysicalArrival(a,(x,n)->true)).status()==Status.STALE,"duplicate final arrival no event");
            var lift=start(r,l,201,5,ALL);ok(lift.steps().getFirst().mode()==Mode.LIFT,"shortest logical lift leg");clock(r,l,55);
            ok(run(l,()->r.trips.planOffscreen(id(201),lift.serial(),0,(person,t)->true)).status()==Status.LIFT_REQUIRED,"lift cannot use walk/offscreen bypass");
            reject(l,()->r.trips.planCancel(id(201),lift.serial(),(p,n)->true));l.stopAccepting();
        }
        pass("stable person, two-stage body generation, lifecycle/restart invalidation, physical proof and offscreen segment, different F0, actual checkpoint suffix, lift blocked without fleet");
    }
    private static void topologyAndCrew()throws Exception{
        var d=new FoundationSuite.Disk();var world=new FoundationSuite.World();var port=new BodyFixture();
        try(var r=new SimulationRoot(d)){
            setupTower(r,100,0,64);setupTower(r,101,40,90);r.towers.start(HOST);var l=r.enableRuntime(32);network(r,l);create(r,l,200,1);
            run(l,()->r.people.planEmployment(id(200),rev(r,200),new Job(Employment.TOWER,tower(100),"FOREMAN")));bind(r,l,200,500,port);
            var section=new Section(id(400),tower(100),BuildPlanRegistry.Kind.RECEPTION,Policy.STRICT,List.of(new Spec(cell(5,64),"stone",List.of())));
            run(l,()->r.builds.planRegister(section));ok(r.crewWork.assign(id(999),tower(100),section.id(),cell(5,64),100).isEmpty(),"unknown worker denied");
            ok(r.crewWork.assign(id(200),tower(101),section.id(),cell(5,64),100).isEmpty(),"wrong tower denied");
            var permit=r.crewWork.assign(id(200),tower(100),section.id(),cell(5,64),100).orElseThrow();
            var access=(CellWorkDriver.AccessPort)(w,o)->CellWorkDriver.Access.ALLOW;var safe=(CrewWork.WorksitePort)(p,t)->true;
            ok(run(l,()->r.crewWork.planStep(permit,world,access,(p,t)->false)).status()==CellWorkDriver.Status.BLOCKED,"no worksite receipt");
            var trip=start(r,l,200,2,WALK);var action=r.trips.action(id(200)).orElseThrow();
            ok(run(l,()->r.crewWork.planStep(permit,world,access,safe)).reason().equals("BUILDER_EN_ROUTE"),"assignment not physical arrival");
            run(l,()->r.routes.planChange(id(11),1,10,false));ok(r.trips.action(id(200)).isEmpty(),"route closed");
            clock(r,l,10);ok(run(l,()->r.trips.planPhysicalArrival(action,(a,n)->true)).status()==Status.ROUTE_CHANGED,"old topology proof fails");
            reject(l,()->r.trips.planReplan(id(200),trip.serial(),WALK,4096,(p,n)->false));
            var replanned=run(l,()->r.trips.planReplan(id(200),trip.serial(),WALK,4096,(p,n)->true));ok(replanned.serial()>trip.serial()&&replanned.steps().size()==2,"replan only at proved anchor");
            ok(run(l,()->r.trips.planPhysicalArrival(action,(a,n)->true)).status()==Status.STALE,"old trip fenced");
            run(l,()->r.trips.planCancel(id(200),replanned.serial(),(p,n)->true));
            run(l,()->r.people.planEmployment(id(200),rev(r,200),new Job(Employment.UNEMPLOYED,null,"")));
            run(l,()->r.people.planEmployment(id(200),rev(r,200),new Job(Employment.TOWER,tower(100),"FOREMAN")));
            ok(run(l,()->r.crewWork.planStep(permit,world,access,safe)).reason().equals("BUILDER_AUTHORITY_LOST"),"rehire does not restore prior job generation");
            var fresh=r.crewWork.assign(id(200),tower(100),section.id(),cell(5,64),100).orElseThrow();
            r.people.invalidateBodyObservation(id(200));ok(run(l,()->r.crewWork.planStep(fresh,world,access,safe)).reason().equals("BODY_UNVERIFIED"),"lost physical body no build");
            var p=r.people.require(id(200));run(l,()->r.people.planConfirmBody(p.id(),p.body().generation(),p.body().entity(),port));
            for(int i=0;i<3;i++)run(l,()->r.crewWork.planStep(fresh,world,access,safe));
            var observations=new java.util.concurrent.atomic.AtomicInteger();
            run(l,()->r.crewWork.planStep(fresh,world,access,(person,task)->observations.incrementAndGet()==1));
            ok(world.writes==0&&r.builds.summary(section.id()).pending()==1,"worksite invalidated immediately before setter; no physical write");
            for(int i=0;i<3;i++)run(l,()->r.crewWork.planStep(fresh,world,access,safe));
            ok(r.builds.summary(section.id()).allSpecifiedCellsVerified()&&world.writes==1,"authorized actual gateway task completes once");l.stopAccepting();
        }
        pass("disabled route, explicit safe-anchor replan/cancel, person-aware build authority and employment-generation fence, real gateway with simulated world");
    }
    private static void agenda(Path dir)throws Exception{
        Path f=dir.resolve("agenda-person"),cp=dir.resolve("agenda-person-cp");
        try(var r=new SimulationRoot(new FileJournal(f))){
            setupTower(r,100,0,64);setupTower(r,101,40,90);r.towers.start(HOST);var l=r.enableRuntime(32);network(r,l);create(r,l,200,1);create(r,l,201,1);
            run(l,()->r.people.planEmployment(id(200),rev(r,200),new Job(Employment.TOWER,tower(101),"CASHIER")));
            var work=new ScheduleBook.Window(10,90,ScheduleBook.Kind.WORK,id(4));var leisure=new ScheduleBook.Window(95,99,ScheduleBook.Kind.OPTIONAL,id(1));
            reject(l,()->r.schedules.planReplace(id(200),0,100,5,List.of(work,new ScheduleBook.Window(20,30,ScheduleBook.Kind.OPTIONAL,id(2)))));
            reject(l,()->r.schedules.planReplace(id(201),0,100,5,List.of(work)));
            var first=run(l,()->r.schedules.planReplace(id(200),0,100,5,List.of(work,leisure)));
            run(l,()->r.schedules.planReplace(id(201),0,100,5,List.of(new ScheduleBook.Window(10,40,ScheduleBook.Kind.NEED,id(2)))));
            var replace=run(l,()->r.schedules.planReplace(id(200),first.revision(),100,5,List.of(work,leisure)));
            ok(replace.agendaGeneration()==1&&replace.revision()==2,"schedule replacement invalidates old wake");clock(r,l,10);
            reject(l,()->r.schedules.planReplace(id(200),replace.revision(),100,5,List.of(work)));
            reject(l,()->r.schedules.planWake(id(200),1,0,WALK,4096));
            var w=run(l,()->r.schedules.planWake(id(200),2,1,NO_MODES,4096));ok(w.outcome()==ScheduleBook.Outcome.NO_ROUTE_RETRY&&r.trips.trip(id(200)).isEmpty(),"no route gets bounded retry");
            ok(run(l,()->r.schedules.planWake(id(201),1,0,WALK,4096)).outcome()==ScheduleBook.Outcome.TRIP_REQUESTED,"same tick independent person");
            clock(r,l,15);ok(run(l,()->r.schedules.planWake(id(200),2,2,WALK,4096)).outcome()==ScheduleBook.Outcome.TRIP_REQUESTED,"next retry dispatches real trip");
            ok(r.people.require(id(200)).anchor().equals(id(1)),"schedule not attendance");
            clock(r,l,20);var t=r.trips.trip(id(201)).orElseThrow();ok(run(l,()->r.trips.planOffscreen(id(201),t.serial(),0,(p,trip)->true)).status()==Status.ARRIVED,"independent visit arrives");
            // Calendar may catch up past physical travel due, without pretending body/arrival success.
            clock(r,l,90);ok(r.trips.trip(id(200)).isPresent()&&r.people.require(id(200)).anchor().equals(id(1)),"late person still travelling");l.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(f))){ok(r.schedules.schedule(id(200)).orElseThrow().outcome()==ScheduleBook.Outcome.TRIP_REQUESTED,"schedule preserved");r.exportCheckpoint(cp);}
        try(var r=new SimulationRoot(new FileJournal(cp))){
            var l=r.enableRuntime(16);var t=r.trips.trip(id(200)).orElseThrow();
            // All three legs are eligible on a certified virtual interval. No new delay from late polling.
            for(int i=0;i<3;i++){int idx=i;run(l,()->r.trips.planOffscreen(id(200),t.serial(),idx,(p,trip)->true));}
            ok(r.people.require(id(200)).anchor().equals(id(4))&&r.trips.trip(id(200)).isEmpty(),"bounded offscreen catchup retains nominal due times");
            clock(r,l,95);var s=run(l,()->r.schedules.planWake(id(200),2,3,WALK,4096));ok(s.outcome()==ScheduleBook.Outcome.TRIP_REQUESTED,"optional window dispatch");
            run(l,()->r.people.planEmployment(id(200),rev(r,200),new Job(Employment.UNEMPLOYED,null,"")));
            clock(r,l,110);ok(run(l,()->r.schedules.planWake(id(200),2,4,WALK,4096)).outcome()==ScheduleBook.Outcome.EMPLOYMENT_CHANGED,"old work schedule does not dispatch after job loss");l.stopAccepting();
        }
        pass("nonoverlapping commitments, revisioned single agenda, retry without calendar deadlock, actual trip dispatch, checkpoint and missed work authority");
    }
    private static void lostAck(boolean ambiguous)throws Exception{
        var d=new FoundationSuite.Disk();Trip t;
        try(var r=new SimulationRoot(d)){
            setupTower(r,100,0,64);setupTower(r,101,40,90);r.towers.start(HOST);var l=r.enableRuntime(32);network(r,l);create(r,l,200,1);t=start(r,l,200,2,WALK);clock(r,l,10);
            d.failOn=d.calls+1;d.ambiguous=ambiguous;var ticket=l.submit(()->r.trips.planOffscreen(id(200),t.serial(),0,(p,trip)->true)).orElseThrow();drain(l);ok(ticket.state()==AsyncCommandLane.State.UNKNOWN&&!r.healthy(),"lost arrival ACK fences");l.stopAccepting();
        }
        try(var r=new SimulationRoot(d)){
            ok(r.people.require(id(200)).anchor().equals(id(ambiguous?2:1))&&r.trips.trip(id(200)).isPresent()!=ambiguous,"person and trip step both or neither");var l=r.enableRuntime(8);
            ok(run(l,()->r.trips.planOffscreen(id(200),t.serial(),0,(p,trip)->true)).status()==(ambiguous?Status.STALE:Status.ARRIVED),"safe retry after unknown");l.stopAccepting();
        }
        pass("atomic person+trip progress, lost ACK durable="+ambiguous);
    }
    private static void dueFairness(Path dir)throws Exception{
        Path f=dir.resolve("person-fairness");int count=160;
        try(var r=new SimulationRoot(new FileJournal(f))){
            setupTower(r,100,0,64);setupTower(r,101,40,90);r.towers.start(HOST);var l=r.enableRuntime(32);network(r,l);
            for(int i=0;i<count;i++){long p=1000+i;create(r,l,p,1);start(r,l,p,2,WALK);}
            clock(r,l,10);Wake after=null;Set<UUID> serviced=new HashSet<>();int pages=0;
            while(true){var page=r.trips.dueAfter(after,17);if(page.isEmpty())break;pages++;ok(page.size()<=17,"bounded wake page");
                for(var wake:page){var t=r.trips.trip(wake.person()).orElseThrow();if(wake.person().equals(id(1000))){ok(run(l,()->r.trips.planOffscreen(t.person(),t.serial(),0,(p,trip)->false)).status()==Status.BLOCKED,"oldest blocked");continue;}
                    ok(run(l,()->r.trips.planOffscreen(t.person(),t.serial(),0,(p,trip)->true)).status()==Status.ARRIVED,"other trip completes");ok(serviced.add(wake.person()),"only once");}
                after=page.getLast();
            }
            ok(serviced.size()==count-1&&pages==10&&r.trips.dueAfter(null,17).size()==1,"blocked oldest does not hold other 159");
            var last=r.trips.trip(id(1000)).orElseThrow();run(l,()->r.trips.planOffscreen(last.person(),last.serial(),0,(p,trip)->true));ok(r.trips.dueAfter(null,17).isEmpty(),"rejoin drains last");l.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(f))){ok(r.people.size()==count&&r.trips.dueAfter(null,128).isEmpty(),"real file replay no remaining work");for(int i=0;i<count;i++)ok(r.people.require(id(1000+i)).anchor().equals(id(2)),"converged persons");}
        pass("160 active person trips in actual file journal, bounded 17-per-page wake selection; blocked oldest, remaining 159 completed, then rejoin");
    }
    private static void visitorRetention(Path dir)throws Exception{
        Path path=dir.resolve("visitors"),cp=dir.resolve("visitors-cp");int count=256;
        try(var r=new SimulationRoot(new FileJournal(path))){
            setupTower(r,100,0,64);setupTower(r,101,40,90);r.towers.start(HOST);var l=r.enableRuntime(32);network(r,l);
            var first=run(l,()->r.people.planCreateManaged(1,"older visitor",Depth.VISITOR,id(1))).orElseThrow();
            reject(l,()->r.people.planCreateManaged(3,"gap",Depth.VISITOR,id(1)));
            reject(l,()->r.people.planCreate(PersonRegistry.managedId(2),"bypass",Depth.VISITOR,id(1)));
            reject(l,()->r.population.planRetireVisitor(first.id(),first.revision(),p->false));
            var trip=run(l,()->r.trips.planStart(first.id(),first.revision(),id(2),WALK,4096));
            reject(l,()->r.population.planRetireVisitor(first.id(),r.people.require(first.id()).revision(),p->true));
            int peak=0;
            for(int i=2;i<=count+1;i++){
                final int serial=i;var p=run(l,()->r.people.planCreateManaged(serial,"visitor",Depth.VISITOR,id(1))).orElseThrow();
                peak=Math.max(peak,r.people.size());ok(run(l,()->r.population.planRetireVisitor(p.id(),p.revision(),v->true)),"closed visitor retired");
                ok(r.people.retired(p.id())&&r.people.size()==1,"bounded visitor records");
            }
            ok(peak==2&&r.people.admittedThrough()==count+1,"watermark bounds visitor state without blocking older trip");
            clock(r,l,10);run(l,()->r.trips.planOffscreen(first.id(),trip.serial(),0,(p,t)->true));
            var visitor=run(l,()->r.people.planCreateManaged(count+2,"persistent",Depth.VISITOR,id(1))).orElseThrow();
            run(l,()->r.people.planPromote(visitor.id(),visitor.revision()));reject(l,()->r.population.planRetireVisitor(visitor.id(),r.people.require(visitor.id()).revision(),p->true));
            run(l,()->r.population.planRetireVisitor(first.id(),r.people.require(first.id()).revision(),p->true));l.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(path))){ok(r.people.size()==1&&r.people.admittedThrough()==count+2,"watermark replay");r.exportCheckpoint(cp);}
        try(var r=new SimulationRoot(new FileJournal(cp))){
            var l=r.enableRuntime(8);for(int i=1;i<=count+1;i++){final int serial=i;ok(r.people.retired(PersonRegistry.managedId(serial)),"retired serial persists");ok(run(l,()->r.people.planCreateManaged(serial,"changed payload",Depth.VISITOR,id(1))).isEmpty(),"old visitor cannot return");}
            ok(!run(l,()->r.population.planRetireVisitor(PersonRegistry.managedId(1),0,p->false)),"idempotent retirement");
            ok(run(l,()->r.people.planCreateManaged(count+3,"next visitor",Depth.VISITOR,id(1))).isPresent(),"next admission after checkpoint");l.stopAccepting();
        }
        pass("256 closed light visitors retired while older trip remains active; peak two records during workload, persistent promotion retained, watermark and rejection survive checkpoint");
    }
    private static void oldCheckpoint(Path dir)throws Exception{
        Path copy=dir.resolve("actual-i04a");Files.copy(Path.of("VERIFIERING/compatibility/i04a-checkpoint.bin"),copy);
        UUID core=new UUID(90,1),section=new UUID(90,4),anchor=new UUID(90,5);
        try(var r=new SimulationRoot(new FileJournal(copy))){
            ok(r.towers.activeTowers().size()==1&&r.builds.summary(section).pending()==1,"old build checkpoint retained");
            ok(r.people.size()==0&&r.routes.node(anchor).isEmpty(),"new modules start empty");var l=r.enableRuntime(8);
            run(l,()->r.routes.planNode(new Node(anchor,new TowerId(core),cell(0,64),NodeKind.INTERIOR)));
            run(l,()->r.people.planCreateManaged(1,"new person",Depth.VISITOR,anchor));l.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(copy))){ok(r.people.size()==1&&r.builds.summary(section).pending()==1,"new module suffix on original I0.4a manifest");}
        pass("actual original I0.4a checkpoint plus person/topology suffix");
    }
    private static final class BlockingDisk implements JournalStore {
        final List<Transaction> frames=new ArrayList<>();
        volatile java.util.concurrent.CountDownLatch entered,release;
        public List<Transaction> readAll(){return List.copyOf(frames);}
        public void append(Transaction t)throws java.io.IOException{
            if(entered!=null){entered.countDown();try{if(!release.await(5,TimeUnit.SECONDS))throw new java.io.IOException("test latch timeout");}catch(InterruptedException e){Thread.currentThread().interrupt();throw new java.io.IOException(e);}}
            frames.add(t);
        }
        public void close(){}
    }
    private static void staleConfirmAck()throws Exception{
        var disk=new BlockingDisk();var port=new BodyFixture();
        try(var r=new SimulationRoot(disk)){
            setupTower(r,100,0,64);setupTower(r,101,40,90);r.towers.start(HOST);var l=r.enableRuntime(32);network(r,l);create(r,l,200,1);
            var p=run(l,()->r.people.planReserveBody(id(200),rev(r,200),id(500),port));
            disk.entered=new java.util.concurrent.CountDownLatch(1);disk.release=new java.util.concurrent.CountDownLatch(1);
            var ticket=l.submit(()->r.people.planConfirmBody(p.id(),p.body().generation(),id(500),port)).orElseThrow();l.pump();
            try{ok(disk.entered.await(3,TimeUnit.SECONDS),"confirm append entered");
                ok(!r.people.observesInstalledBodyForPairPush(p.id(),id(500),p.body().generation()),"uninstalled confirmation has no pair-push observation");
                r.people.invalidateBodyObservation(p.id());
                ok(!r.people.observesInstalledBodyForPairPush(p.id(),id(500),p.body().generation()),"invalidation during stalled append is immediate");}
            finally{disk.release.countDown();}
            drain(l);ok(ticket.state()==AsyncCommandLane.State.SUCCEEDED,"historical confirmation durable");
            ok(!r.people.authorizes(p.id(),id(500),p.body().generation()),"late confirm ACK cannot restore revoked session proof");
            ok(!r.people.observesInstalledBodyForPairPush(p.id(),id(500),p.body().generation()),"late confirm ACK cannot restore revoked pair observation");
            disk.entered=null;run(l,()->r.people.planConfirmBody(p.id(),p.body().generation(),id(500),port));
            ok(r.people.authorizes(p.id(),id(500),p.body().generation()),"fresh rejoin proof");
            ok(r.people.observesInstalledBodyForPairPush(p.id(),id(500),p.body().generation()),"fresh installed body observed");
            ok(!r.people.observesInstalledBodyForPairPush(p.id(),id(501),p.body().generation())&&!r.people.observesInstalledBodyForPairPush(p.id(),id(500),p.body().generation()+1),"wrong entity/generation denied");
            run(l,()->r.people.planUnbind(p.id(),p.body().generation(),port));
            ok(!r.people.observesInstalledBodyForPairPush(p.id(),id(500),p.body().generation()),"installed unbind clears observation");l.stopAccepting();
        }
        pass("body observation invalidated during actual async journal stall; late ACK cannot restore authority");
    }
    private static void pairObservationFenced()throws Exception{
        var d=new FoundationSuite.Disk();var port=new BodyFixture();
        try(var r=new SimulationRoot(d)){
            setupTower(r,100,0,64);setupTower(r,101,40,90);r.towers.start(HOST);var l=r.enableRuntime(32);network(r,l);create(r,l,200,1);var p=bind(r,l,200,500,port);
            ok(r.people.observesInstalledBodyForPairPush(p.id(),id(500),p.body().generation()),"healthy installed pair identity");
            d.failOn=d.calls+1;d.ambiguous=true;var t=l.submit(()->r.people.planRename(p.id(),p.revision(),"fenced")).orElseThrow();drain(l);
            ok(t.state()==AsyncCommandLane.State.UNKNOWN&&!r.healthy(),"actual ambiguous disk failure fences journal");
            ok(!r.people.observesInstalledBodyForPairPush(p.id(),id(500),p.body().generation()),"fenced journal denies even formerly confirmed pair");l.stopAccepting();
        }
        pass("pair-push observation fails closed on unknown journal outcome");
    }
    private record Digest(List<UUID> anchors,List<Long> serials,List<String> outcomes,int activeTrips){}
    private static Digest parityRun(Path file,boolean physical)throws Exception{
        var port=new BodyFixture();int n=24;List<String> outcomes=new ArrayList<>();
        try(var r=new SimulationRoot(new FileJournal(file))){
            setupTower(r,100,0,64);setupTower(r,101,40,90);r.towers.start(HOST);var l=r.enableRuntime(32);network(r,l);
            for(int i=0;i<n;i++){long person=1000+i;create(r,l,person,1);if(physical)bind(r,l,person,2000+i,port);start(r,l,person,4,WALK);}
            long[] ticks={10,40,50};
            for(int leg=0;leg<3;leg++){
                clock(r,l,ticks[leg]);final int index=leg;
                for(int i=0;i<n;i++){
                    UUID person=id(1000+i);var t=r.trips.trip(person).orElseThrow();ok(t.index()==index&&t.due()==ticks[leg],"same nominal due and leg");
                    Result result=physical?run(l,()->r.trips.planPhysicalArrival(r.trips.action(person).orElseThrow(),(a,node)->true)):
                            run(l,()->r.trips.planOffscreen(person,t.serial(),index,(p,trip)->true));
                    outcomes.add(result.status().name());
                }
            }
            var anchors=new ArrayList<UUID>();var serials=new ArrayList<Long>();for(int i=0;i<n;i++){var p=r.people.require(id(1000+i));anchors.add(p.anchor());serials.add(p.tripSerial());}
            int remaining=r.trips.dueAfter(null,128).size();l.stopAccepting();return new Digest(anchors,serials,outcomes,remaining);
        }
    }
    private static void parity(Path dir)throws Exception{
        var a=parityRun(dir.resolve("nominal-loaded"),true);var b=parityRun(dir.resolve("nominal-offscreen"),false);
        ok(a.equals(b)&&a.activeTrips()==0&&a.anchors().stream().allMatch(id(4)::equals),"same logical digest for identical nominal leg evidence and simulated ticks");
        pass("24 cross-tower people / 72 legs per run: equal nominal logical anchors, trip serials, outcomes at ticks 10/40/50; simulated proof ports only");
    }
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("sbt-people-");try{routeAndBodies(dir);topologyAndCrew();agenda(dir);lostAck(false);lostAck(true);dueFairness(dir);visitorRetention(dir);oldCheckpoint(dir);staleConfirmAck();pairObservationFenced();parity(dir);}
        finally{try(var paths=Files.walk(dir)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
        System.out.printf("PERSON_TRAVEL_JVM_PASS %d checks / %d groups%n",checks,groups);
    }
}
