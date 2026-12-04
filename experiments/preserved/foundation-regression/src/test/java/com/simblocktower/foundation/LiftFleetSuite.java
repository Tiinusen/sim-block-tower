package com.simblocktower.foundation;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.lift.LiftFleet;
import com.simblocktower.foundation.lift.LiftFleet.*;
import static com.simblocktower.foundation.lift.LiftTypes.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/** Real fleet/trip modules. All shaft/body observations here are explicit fixtures. */
public final class LiftFleetSuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(501,n);}
    private static final Actor HOST=new Actor(id(0),true);
    private static final AccessPolicy ACCESS=(p,s)->true;
    private static final EvidencePort OFF=(check,action,service,car,affected,custody)->Proof.OFFSCREEN;
    private static final EvidencePort PHYSICAL=(check,action,service,car,affected,custody)->Proof.PHYSICAL;
    private static final EvidencePort DENY=(check,action,service,car,affected,custody)->Proof.DENIED;
    private static void ok(boolean b,String msg){checks++;if(!b)throw new AssertionError(msg);}
    private static void pass(String s){groups++;System.out.println("PASS_JVM_LIFT "+s);}
    private static final class Harness implements AutoCloseable{
        final SimulationRoot r;final AsyncCommandLane lane;
        Harness(JournalStore store)throws Exception{r=new SimulationRoot(store);lane=r.enableRuntime(32);}
        <T>T run(Supplier<Transition<T>> plan)throws Exception{var t=lane.submit(plan).orElseThrow();waitFor(t);ok(t.state()==AsyncCommandLane.State.SUCCEEDED,"command failed: "+t.reason());return t.value();}
        void reject(Supplier<Transition<?>> plan)throws Exception{var t=lane.submit(plan::get).orElseThrow();waitFor(t);ok(t.state()==AsyncCommandLane.State.REJECTED,"must reject: "+t.state()+" "+t.reason());}
        void waitFor(AsyncCommandLane.Ticket<?> t)throws Exception{long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);while(t.state()==AsyncCommandLane.State.QUEUED||t.state()==AsyncCommandLane.State.PERSISTING){lane.pump();if(System.nanoTime()>limit)throw new AssertionError("deadline");Thread.yield();}}
        void clock(long tick)throws Exception{if(tick>r.calendar.state().orElseThrow().cursor())ok(run(()->r.calendar.planAdvance(tick,Long.MAX_VALUE,false))==tick,"clock");}
        void setupTower(int tower,int floors)throws Exception{
            var actor=new Actor(id(1000+tower),false);r.towers.state();run(()->r.towers.planIssue(HOST,id(tower),actor.player()));
            run(()->r.towers.planPlace(actor,id(tower),0,"Tower",new Placement(new CellKey("world",tower*32,64,0),Facing.NORTH,new Template(12,5,5,10),new HeightLimits(-64,320))));
            run(()->r.towers.planStart(HOST,0));for(int f=1;f<floors;f++){final int floor=f;run(()->r.floors.planRegister(new TowerId(id(tower)),floor));}
        }
        Service setupService(int tower,int service,int car,Profile profile,int cap,int... floors)throws Exception{
            var nodes=new ArrayList<Station>();for(int f:floors){UUID node=node(service,f);run(()->r.routes.planNode(new Node(node,new TowerId(id(tower)),new CellKey("world",tower*32+1,64+5*f,service%4),NodeKind.INTERIOR)));nodes.add(new Station(node,64+5*f));}
            var s=new Service(id(service),new TowerId(id(tower)),profile,cap,1,20,nodes);run(()->r.lifts.planRegister(s,id(car),nodes.getFirst().node(),(x,y,z)->true));progressed(run(()->r.lifts.planReconcile(action(car),OFF)));return s;
        }
        Ticket rider(int person,int service,int from,int to,EvidencePort port)throws Exception{
            var edge=new Edge(edge(service,from,to),node(service,from),node(service,to),Mode.LIFT,1,1,true);
            if(r.routes.edge(edge.id()).isEmpty())run(()->r.routes.planEdge(edge));
            var p=run(()->r.people.planCreate(id(person),"P"+person,Depth.VISITOR,edge.from()));
            if(port==PHYSICAL)p=bind(p);
            var personState=p;var t=run(()->r.trips.planStart(personState.id(),personState.revision(),edge.to(),Set.of(Mode.LIFT),4096));
            return run(()->r.lifts.planQueue(personState.id(),t.serial(),t.index(),id(service),ACCESS,port));
        }
        Person bind(Person p)throws Exception{var body=new BodyFixture();var reserved=run(()->r.people.planReserveBody(p.id(),p.revision(),id(500000+p.id().getLeastSignificantBits()),body));return run(()->r.people.planConfirmBody(p.id(),reserved.body().generation(),reserved.body().entity(),body));}
        Car car(int car){return r.lifts.car(id(car)).orElseThrow();}
        Action action(int car){return r.lifts.action(id(car)).orElseThrow();}
        void progressed(Result x){ok(x.outcome()==Outcome.PROGRESSED,x.toString());}
        void open(int car,EvidencePort p)throws Exception{progressed(run(()->r.lifts.planOpened(action(car),p)));progressed(run(()->r.lifts.planExit(action(car),p)));}
        List<Ticket> offer(int car,EvidencePort p)throws Exception{return run(()->r.lifts.planOffer(action(car),ACCESS,p));}
        void board(int car,List<Ticket> t,EvidencePort p)throws Exception{if(!t.isEmpty())progressed(run(()->r.lifts.planBoard(action(car),t.stream().map(Ticket::person).toList(),ACCESS,p)));}
        void closeDoor(int car,EvidencePort p)throws Exception{progressed(run(()->r.lifts.planClose(action(car))));progressed(run(()->r.lifts.planClosed(action(car),p)));}
        void dispatch(int car,EvidencePort p)throws Exception{progressed(run(()->r.lifts.planDispatch(action(car),ACCESS,p)));}
        void arrive(int car,EvidencePort p)throws Exception{clock(car(car).due());progressed(run(()->r.lifts.planArrive(action(car),p)));}
        @Override public void close()throws Exception{lane.stopAccepting();r.close();}
    }
    private static UUID node(int service,int floor){return id(100000L+service*128L+floor);}
    private static UUID edge(int service,int from,int to){return id(10000000L+service*16384L+from*128L+to);}
    private static final class BodyFixture implements BodyPort{
        public boolean safeToSpawn(Person p,Node n){return true;}public boolean uniqueBodyAt(Person p,UUID id,long g,Node n){return true;}public boolean uniqueCurrentBody(Person p,UUID id,long g){return true;}public boolean safeToUnbind(Person p){return true;}
    }
    private static void directional(Path dir)throws Exception{
        Path journal=dir.resolve("directional"),checkpoint=dir.resolve("directional-cp");Action old;
        try(var h=new Harness(new FileJournal(journal))){
            h.setupTower(1,6);h.setupService(1,10,20,Profile.STANDARD,2,0,1,2,3,4,5);
            var a=h.rider(201,10,0,2,OFF);var b=h.rider(202,10,0,5,OFF);var down=h.rider(203,10,2,0,OFF);var up=h.rider(204,10,2,4,OFF);var third=h.rider(205,10,1,3,OFF);
            ok(h.r.lifts.queueHead(id(10),node(10,0),Direction.UP,10).equals(List.of(a,b)),"FIFO");
            h.reject(()->h.r.trips.planLiftArrival(a.person(),a.trip(),a.leg(),a.to(),1));
            h.dispatch(20,OFF);h.open(20,OFF);var offers=h.offer(20,OFF);ok(offers.size()==2,"full concurrent offer");
            ok(h.run(()->h.r.lifts.planClose(h.action(20))).outcome()==Outcome.BLOCKED,"unresolved offers block closure");
            ok(h.run(()->h.r.lifts.planBoard(h.action(20),List.of(a.person()),ACCESS,DENY)).outcome()==Outcome.BLOCKED,"no boarding without proof");
            h.board(20,offers,OFF);h.closeDoor(20,OFF);h.dispatch(20,OFF);
            ok(h.car(20).target().equals(node(10,2))&&h.car(20).direction()==Direction.UP,"full car skips pickup, continues forward");
            ok(h.run(()->h.r.lifts.planArrive(h.action(20),OFF)).outcome()==Outcome.WAITING,"no early arrival");
            h.arrive(20,OFF);h.open(20,OFF);ok(h.r.people.require(a.person()).anchor().equals(a.to()),"only destined rider exits");
            ok(h.r.lifts.ticket(b.person()).orElseThrow().state()==TicketState.RIDING&&h.r.people.require(b.person()).anchor().equals(b.from()),"other rider remains");
            offers=h.offer(20,OFF);ok(offers.size()==1&&offers.getFirst().person().equals(up.person()),"same direction pickup behind opposing queue");
            h.board(20,offers,OFF);h.closeDoor(20,OFF);h.dispatch(20,OFF);old=h.action(20);
            ok(h.car(20).target().equals(node(10,4)),"nearest individual destination");
            ok(h.r.lifts.ticket(down.person()).orElseThrow().state()==TicketState.WAITING,"opposite retains queue");
            ok(h.r.lifts.ticket(third.person()).orElseThrow().state()==TicketState.WAITING,"skipped full pickup retains queue");
        }
        try(var r=new SimulationRoot(new FileJournal(journal))){r.exportCheckpoint(checkpoint);}
        try(var h=new Harness(new FileJournal(checkpoint))){
            ok(h.car(20).phase()==Phase.MOVING&&h.r.lifts.manifest(id(20)).size()==2,"moving manifest restored");
            ok(!h.r.lifts.reconciled(id(10)),"reopened shaft unarmed");
            ok(h.run(()->h.r.lifts.planArrive(h.action(20),OFF)).outcome()==Outcome.STALE,"new session cannot act before rejoin");
            ok(h.run(()->h.r.lifts.planReconcile(h.action(20),DENY)).outcome()==Outcome.BLOCKED,"partial rejoin denied");
            h.progressed(h.run(()->h.r.lifts.planReconcile(h.action(20),OFF)));
            h.clock(h.car(20).due());ok(h.run(()->h.r.lifts.planArrive(old,OFF)).outcome()==Outcome.STALE,"old boot action rejected");
            ok(h.run(()->h.r.lifts.planArrive(h.action(20),DENY)).outcome()==Outcome.BLOCKED,"mixed volume denied");
            var epoch=h.action(20);h.r.lifts.invalidateShaftObservation(id(10));
            ok(h.run(()->h.r.lifts.planReconcile(epoch,OFF)).outcome()==Outcome.STALE,"stale observation epoch rejected");
            ok(h.run(()->h.r.lifts.planReconcile(h.action(20),(check,action,service,car,affected,custody)->{h.r.lifts.invalidateShaftObservation(service.id());return Proof.OFFSCREEN;})).outcome()==Outcome.BLOCKED,"invalidation during proof rejected");
            h.progressed(h.run(()->h.r.lifts.planReconcile(h.action(20),OFF)));
            h.arrive(20,OFF);h.open(20,OFF);ok(h.r.lifts.manifest(id(20)).size()==1,"one rider exits");h.closeDoor(20,OFF);h.dispatch(20,OFF);h.arrive(20,OFF);h.open(20,OFF);h.closeDoor(20,OFF);
            ok(h.r.lifts.manifest(id(20)).isEmpty(),"all initial upward riders complete");
            h.dispatch(20,OFF);ok(h.car(20).target().equals(node(10,2))&&h.car(20).direction()==Direction.DOWN,"oldest opposing request served");
            finish(h,20,OFF,100);
            ok(h.r.lifts.activeTickets()==0,"all five finished");for(int p=201;p<=205;p++)ok(h.r.trips.trip(id(p)).isEmpty(),"trip completed");
        }
        try(var r=new SimulationRoot(new FileJournal(checkpoint))){ok(r.lifts.activeTickets()==0&&r.trips.trip(id(205)).isEmpty(),"no terminal ticket buildup; suffix replay");}
        pass("full cabin, individual destinations, direction-aware pickup, opposite FIFO, real file + moving checkpoint + stale action + completion");
    }
    private static void finish(Harness h,int car,EvidencePort p,int max)throws Exception{
        for(int i=0;i<max;i++){
            var c=h.car(car);switch(c.phase()){
                case IDLE->{var result=h.run(()->h.r.lifts.planDispatch(h.action(car),ACCESS,p));if(result.outcome()==Outcome.NO_DEMAND)return;h.progressed(result);}
                case MOVING->h.arrive(car,p);
                case OPENING->h.progressed(h.run(()->h.r.lifts.planOpened(h.action(car),p)));
                case ALIGHT->h.progressed(h.run(()->h.r.lifts.planExit(h.action(car),p)));
                case BOARD->{h.board(car,h.offer(car,p),p);h.closeDoor(car,p);}
                case CLOSING->h.progressed(h.run(()->h.r.lifts.planClosed(h.action(car),p)));
            }
        }throw new AssertionError("traffic failed to drain in bound");
    }
    private static void physicalAndCancel()throws Exception{
        try(var h=new Harness(new FoundationSuite.Disk())){
            h.setupTower(1,4);h.setupService(1,10,20,Profile.STANDARD,3,0,1,2,3);var a=h.rider(201,10,0,2,PHYSICAL);var b=h.rider(202,10,0,3,PHYSICAL);
            h.dispatch(20,PHYSICAL);h.open(20,PHYSICAL);var offers=h.offer(20,PHYSICAL);ok(offers.size()==2,"two actual body bindings in offer fixture");
            var body=h.r.people.require(a.person()).body();h.reject(()->h.r.people.planUnbind(a.person(),body.generation(),new BodyFixture()));
            ok(h.run(()->h.r.lifts.planCancelWaiting(a.person(),a.trip(),a.leg(),PHYSICAL)).outcome()==Outcome.BLOCKED,"no cancellation while offered");
            var stale=h.action(20);h.r.people.invalidateBodyObservation(a.person());
            ok(h.run(()->h.r.lifts.planBoard(stale,List.of(a.person(),b.person()),ACCESS,PHYSICAL)).outcome()==Outcome.BLOCKED,"stale body proof");
            h.run(()->h.r.people.planConfirmBody(a.person(),body.generation(),body.entity(),new BodyFixture()));
            ok(h.run(()->h.r.lifts.planBoard(stale,List.of(a.person(),b.person()),ACCESS,OFF)).outcome()==Outcome.BLOCKED,"live bodies cannot virtualize");
            h.progressed(h.run(()->h.r.lifts.planReturnOffers(stale,List.of(b.person()),PHYSICAL)));
            ok(h.r.lifts.ticket(b.person()).orElseThrow().order()==b.order(),"safe return retains age");
            ok(h.run(()->h.r.lifts.planBoard(stale,List.of(a.person()),ACCESS,PHYSICAL)).outcome()==Outcome.STALE,"old window revision rejected");
            h.board(20,List.of(a),PHYSICAL);
            h.progressed(h.run(()->h.r.lifts.planCancelWaiting(b.person(),b.trip(),b.leg(),PHYSICAL)));
            ok(h.r.trips.trip(b.person()).isEmpty()&&h.r.people.require(b.person()).anchor().equals(b.from()),"waiting cancel releases trip at anchor");
            h.closeDoor(20,PHYSICAL);h.dispatch(20,PHYSICAL);h.arrive(20,PHYSICAL);h.open(20,PHYSICAL);h.closeDoor(20,PHYSICAL);
            ok(h.r.people.require(a.person()).body().equals(body),"same UUID/generation through logical ride");
        }
        pass("body generation, no virtual live rider, safe return, stale window and waiting cancellation");
    }
    private static void expressAndIsolation()throws Exception{
        try(var h=new Harness(new FoundationSuite.Disk())){
            h.setupTower(1,16);h.setupTower(2,4);h.setupService(1,10,20,Profile.EXPRESS,21,0,15);h.setupService(2,11,21,Profile.SERVICE,3,0,1,2,3);
            var a=h.rider(201,10,0,15,OFF);h.rider(202,11,0,3,OFF);
            ok(h.run(()->h.r.lifts.planDispatch(h.action(20),ACCESS,DENY)).outcome()==Outcome.BLOCKED,"blocked shaft dispatch");finish(h,21,OFF,100);ok(h.r.trips.trip(id(202)).isEmpty()&&h.r.lifts.ticket(a.person()).isPresent(),"unrelated shaft drains");
            h.dispatch(20,OFF);h.open(20,OFF);h.board(20,h.offer(20,OFF),OFF);h.closeDoor(20,OFF);h.dispatch(20,OFF);
            ok(h.car(20).target().equals(node(10,15)),"express sparse stop");h.arrive(20,OFF);h.open(20,OFF);h.closeDoor(20,OFF);ok(h.r.lifts.activeTickets()==0,"express done");
        }pass("express sparse stations and isolated blocked shaft, second tower service traffic");
    }
    private static void faultAndRepair(Path dir)throws Exception{
        Path p=dir.resolve("health"),cp=dir.resolve("health-cp");var verify=(com.simblocktower.foundation.lift.LiftHealth.HealthPort)(old,next,why)->true;
        try(var h=new Harness(new FileJournal(p))){
            h.setupTower(1,5);h.setupService(1,10,20,Profile.STANDARD,2,0,1,2,3,4);
            var blocked=h.rider(201,10,0,4,OFF);var good=h.rider(202,10,1,2,OFF);
            var old=h.action(20);h.run(()->h.r.lifts.planHealth(id(10),node(10,0),0,com.simblocktower.foundation.lift.LiftHealth.Condition.CALL_DISABLED,"button missing",verify));
            ok(h.run(()->h.r.lifts.planDispatch(old,ACCESS,OFF)).outcome()==Outcome.STALE,"damage invalidates session");
            h.progressed(h.run(()->h.r.lifts.planReconcile(h.action(20),OFF)));
            h.dispatch(20,OFF);ok(h.car(20).target().equals(node(10,1)),"disabled call does not block other station");
            h.arrive(20,OFF);h.open(20,OFF);h.board(20,h.offer(20,OFF),OFF);h.closeDoor(20,OFF);h.dispatch(20,OFF);
            h.run(()->h.r.lifts.planHealth(id(10),node(10,2),0,com.simblocktower.foundation.lift.LiftHealth.Condition.DOCK_UNSAFE,"door missing",verify));
            h.progressed(h.run(()->h.r.lifts.planReconcile(h.action(20),OFF)));h.clock(h.car(20).due());
            ok(h.run(()->h.r.lifts.planArrive(h.action(20),OFF)).outcome()==Outcome.BLOCKED,"unsafe dock refuses arrival");
            ok(h.r.lifts.ticket(good.person()).orElseThrow().state()==TicketState.RIDING,"rider custody preserved");
            h.reject(()->h.r.lifts.planHealth(id(10),node(10,2),1,com.simblocktower.foundation.lift.LiftHealth.Condition.READY,"repair",(x,y,z)->false));
        }
        try(var r=new SimulationRoot(new FileJournal(p))){r.exportCheckpoint(cp);}
        try(var h=new Harness(new FileJournal(cp))){
            ok(h.r.lifts.health(id(10),node(10,2)).condition()==com.simblocktower.foundation.lift.LiftHealth.Condition.DOCK_UNSAFE,"fault persists checkpoint");
            h.reject(()->h.r.lifts.planHealth(id(10),node(10,2),0,com.simblocktower.foundation.lift.LiftHealth.Condition.READY,"repair",verify));
            h.run(()->h.r.lifts.planHealth(id(10),node(10,2),1,com.simblocktower.foundation.lift.LiftHealth.Condition.READY,"verified repair",verify));
            h.progressed(h.run(()->h.r.lifts.planReconcile(h.action(20),OFF)));h.arrive(20,OFF);h.open(20,OFF);h.closeDoor(20,OFF);
            ok(h.r.trips.trip(id(202)).isEmpty()&&h.r.lifts.ticket(id(201)).isPresent(),"repair resumes original ride only");
            ok(h.run(()->h.r.lifts.planDispatch(h.action(20),ACCESS,OFF)).outcome()==Outcome.BLOCKED,"disabled pending demand not falsely empty");
            h.run(()->h.r.lifts.planHealth(id(10),node(10,0),1,com.simblocktower.foundation.lift.LiftHealth.Condition.READY,"button repaired",verify));
            h.progressed(h.run(()->h.r.lifts.planReconcile(h.action(20),OFF)));finish(h,20,OFF,100);ok(h.r.lifts.activeTickets()==0,"all waiting traffic resumes after explicit repair");
        }
        pass("durable local button/dock faults, independent station traffic, no premature arrival, checkpoint and verified repair");
    }
    private static void exitFailure(boolean ambiguous)throws Exception{
        var disk=new FoundationSuite.Disk();Ticket t;
        try(var h=new Harness(disk)){
            h.setupTower(1,4);h.setupService(1,10,20,Profile.STANDARD,2,0,1,2,3);t=h.rider(201,10,0,2,OFF);
            h.dispatch(20,OFF);h.open(20,OFF);h.board(20,h.offer(20,OFF),OFF);h.closeDoor(20,OFF);h.dispatch(20,OFF);h.arrive(20,OFF);h.progressed(h.run(()->h.r.lifts.planOpened(h.action(20),OFF)));
            disk.failOn=disk.calls+1;disk.ambiguous=ambiguous;var ticket=h.lane.submit(()->h.r.lifts.planExit(h.action(20),OFF)).orElseThrow();h.waitFor(ticket);
            ok(ticket.state()==AsyncCommandLane.State.UNKNOWN&&!h.r.healthy(),"no success on exit commit failure");
        }
        disk.failOn=-1;
        try(var h=new Harness(disk)){
            ok(h.r.lifts.ticket(t.person()).isEmpty()==ambiguous&&h.r.trips.trip(t.person()).isEmpty()==ambiguous,"ticket and trip both or neither released");
            ok(h.r.people.require(t.person()).anchor().equals(ambiguous?t.to():t.from()),"person anchor atomic");
            h.progressed(h.run(()->h.r.lifts.planReconcile(h.action(20),OFF)));
            if(!ambiguous)h.progressed(h.run(()->h.r.lifts.planExit(h.action(20),OFF)));
            ok(h.r.lifts.activeTickets()==0&&h.r.people.require(t.person()).anchor().equals(t.to()),"recovery once");
        }
        pass("exit lost ACK / append failure, ambiguous="+ambiguous);
    }
    private static void windowAndMigration(Path dir)throws Exception{
        try(var h=new Harness(new FoundationSuite.Disk())){
            h.setupTower(1,4);h.setupService(1,10,20,Profile.STANDARD,2,0,1,2,3);var first=h.rider(201,10,0,2,OFF);
            h.dispatch(20,OFF);h.open(20,OFF);var offers=h.offer(20,OFF);long deadline=h.car(20).due();h.clock(deadline+1);
            h.rider(202,10,0,3,OFF);ok(h.offer(20,OFF).isEmpty(),"expired window does not keep taking new offers");
            ok(h.run(()->h.r.lifts.planClose(h.action(20))).outcome()==Outcome.BLOCKED,"expiry is not physical release");h.board(20,offers,OFF);h.closeDoor(20,OFF);finish(h,20,OFF,100);
        }
        Path old=dir.resolve("old-i04b"),cancel=dir.resolve("old-cancel");Files.copy(Path.of("VERIFIERING/compatibility/i04b-checkpoint.bin"),old);Files.copy(old,cancel);
        try(var h=new Harness(new FileJournal(cancel))){
            var person=new UUID(502,7);var trip=h.r.trips.trip(person).orElseThrow();
            ok(h.run(()->h.r.lifts.planCancelUnqueued(person,trip.serial(),trip.index(),(p,n)->Proof.DENIED)).outcome()==Outcome.BLOCKED,"unverified origin cannot cancel");
            h.progressed(h.run(()->h.r.lifts.planCancelUnqueued(person,trip.serial(),trip.index(),(p,n)->Proof.OFFSCREEN)));
            ok(h.r.trips.trip(person).isEmpty()&&h.r.people.require(person).anchor().equals(trip.current().from()),"safe unqueued lift recovery");
        }
        try(var r=new SimulationRoot(new FileJournal(cancel))){ok(r.trips.trip(new UUID(502,7)).isEmpty(),"unqueued cancel suffix restored");}
        try(var h=new Harness(new FileJournal(old))){
            var person=new UUID(502,7);var trip=h.r.trips.trip(person).orElseThrow();ok(h.r.lifts.activeTickets()==0&&trip.current().mode()==Mode.LIFT,"actual old checkpoint retained existing lift leg");
            var service=new Service(new UUID(502,8),new TowerId(new UUID(502,3)),Profile.STANDARD,21,1,20,List.of(new Station(new UUID(502,4),64),new Station(new UUID(502,5),69)));
            UUID car=new UUID(502,9);h.run(()->h.r.lifts.planRegister(service,car,service.stations().getFirst().node(),(x,y,z)->true));h.run(()->h.r.lifts.planQueue(person,trip.serial(),trip.index(),service.id(),ACCESS,OFF));ok(h.r.lifts.activeTickets()==1,"new fleet suffix on old checkpoint");
        }
        try(var r=new SimulationRoot(new FileJournal(old))){ok(r.lifts.activeTickets()==1,"new suffix reopened");}
        pass("bounded boarding window without timeout release; real I0.4b checkpoint with active lift leg + fleet suffix");
    }
    /** Holds a real file append; invalidation can arrive on the owner thread before the ACK. */
    private static final class HeldFile implements JournalStore {
        private final FileJournal real;
        private volatile java.util.concurrent.CountDownLatch entered,release;
        HeldFile(Path p)throws Exception{real=new FileJournal(p);}
        void hold(){entered=new java.util.concurrent.CountDownLatch(1);release=new java.util.concurrent.CountDownLatch(1);}
        public List<Transaction> readAll()throws java.io.IOException{return real.readAll();}
        public void replayState(java.util.function.LongConsumer base,java.util.function.Consumer<Event> restore,java.util.function.Consumer<Transaction> receiver)throws java.io.IOException{real.replayState(base,restore,receiver);}
        public void append(Transaction t)throws java.io.IOException{
            var e=entered;var r=release;if(e!=null){e.countDown();try{if(!r.await(10,TimeUnit.SECONDS))throw new java.io.IOException("hold deadline");}catch(InterruptedException ex){Thread.currentThread().interrupt();throw new java.io.IOException(ex);}finally{entered=null;release=null;}}real.append(t);
        }
        public void close()throws java.io.IOException{real.close();}
    }
    private static void delayedAck(Path dir)throws Exception{
        Path path=dir.resolve("held-lift");var disk=new HeldFile(path);
        try(var h=new Harness(disk)){
            h.setupTower(1,4);h.setupService(1,10,20,Profile.STANDARD,21,0,1,2,3);h.rider(201,10,0,2,OFF);
            h.dispatch(20,OFF);h.open(20,OFF);h.board(20,h.offer(20,OFF),OFF);h.closeDoor(20,OFF);h.dispatch(20,OFF);h.clock(h.car(20).due());
            var old=h.action(20);disk.hold();var t=h.lane.submit(()->h.r.lifts.planArrive(old,OFF)).orElseThrow();h.lane.pump();
            try{
                ok(disk.entered.await(3,TimeUnit.SECONDS),"actual writer held");
                h.r.lifts.invalidateShaftObservation(id(10));for(int i=0;i<100;i++){h.lane.pump();ok(t.state()==AsyncCommandLane.State.PERSISTING,"no premature receipt while disk held");}
            }finally{disk.release.countDown();}
            h.waitFor(t);ok(t.state()==AsyncCommandLane.State.SUCCEEDED&&h.car(20).phase()==Phase.OPENING,"historical dock receipt installed");
            ok(!h.r.lifts.reconciled(id(10)),"late ACK cannot rearm shaft");
            ok(h.run(()->h.r.lifts.planOpened(h.action(20),OFF)).outcome()==Outcome.STALE,"no door progression without fresh reconcile");
            ok(h.run(()->h.r.lifts.planReconcile(h.action(20),DENY)).outcome()==Outcome.BLOCKED,"partial observation not accepted");
            h.progressed(h.run(()->h.r.lifts.planReconcile(h.action(20),OFF)));h.open(20,OFF);h.closeDoor(20,OFF);ok(h.r.lifts.activeTickets()==0,"exactly one exit after rejoin");
        }
        try(var r=new SimulationRoot(new FileJournal(path))){ok(r.lifts.activeTickets()==0&&!r.lifts.reconciled(id(10))&&r.people.require(id(201)).anchor().equals(node(10,2)),"real replay no duplicate arrival");}
        pass("actual FileJournal held append, shaft invalidation during ACK, no stale rearm, one arrival and replay");
    }
    private record Traffic(long finish,List<Long> arrivals,List<Long> boardTimes,int peak,int stops){}
    private static Traffic traffic(int seed,EvidencePort proof,int count,int floors)throws Exception{
        try(var h=new Harness(new FoundationSuite.Disk())){
            h.setupTower(1,floors);int[] fs=java.util.stream.IntStream.range(0,floors).toArray();h.setupService(1,10,20,Profile.STANDARD,21,fs);
            var random=new Random(seed);Map<UUID,UUID> destinations=new HashMap<>();Map<UUID,Long> arrival=new HashMap<>(),boardTimes=new HashMap<>();
            for(int i=0;i<count;i++){int from=random.nextInt(floors),to=random.nextInt(floors-1);if(to>=from)to++;var t=h.rider(10000+i,10,from,to,proof);destinations.put(t.person(),t.to());}
            int peak=0,stops=0;for(int iterations=0;iterations<4*count+100;iterations++){
                var next=h.run(()->h.r.lifts.planDispatch(h.action(20),ACCESS,proof));if(next.outcome()==Outcome.NO_DEMAND)break;h.progressed(next);
                if(h.car(20).phase()==Phase.MOVING)h.arrive(20,proof);
                var before=h.r.lifts.manifest(id(20));h.open(20,proof);long now=h.r.calendar.state().orElseThrow().cursor();
                for(var t:before)if(h.r.lifts.ticket(t.person()).isEmpty())ok(arrival.put(t.person(),now)==null,"one terminal arrival");
                var offers=h.offer(20,proof);peak=Math.max(peak,h.r.lifts.manifest(id(20)).size());ok(peak<=21,"capacity");h.board(20,offers,proof);for(var t:offers)ok(boardTimes.put(t.person(),now)==null,"boarded once");h.closeDoor(20,proof);stops++;
            }
            ok(arrival.size()==count&&h.r.lifts.activeTickets()==0,"finite demand drained");for(var e:destinations.entrySet())ok(h.r.people.require(e.getKey()).anchor().equals(e.getValue())&&h.r.trips.trip(e.getKey()).isEmpty(),"correct individual destination");
            List<Long> times=arrival.entrySet().stream().sorted(Map.Entry.comparingByKey()).map(Map.Entry::getValue).toList();return new Traffic(h.r.calendar.state().orElseThrow().cursor(),times,boardTimes.entrySet().stream().sorted(Map.Entry.comparingByKey()).map(Map.Entry::getValue).toList(),peak,stops);
        }
    }
    private static long p95(List<Long> values){var sorted=values.stream().sorted().toList();return sorted.get((int)Math.ceil(sorted.size()*0.95)-1);}
    private static void readyPrefix()throws Exception{
        try(var h=new Harness(new FoundationSuite.Disk())){
            h.setupTower(1,2);h.setupService(1,10,20,Profile.STANDARD,2,0,1);
            var first=h.rider(201,10,0,1,OFF);var later=h.rider(202,10,0,1,OFF);
            h.dispatch(20,OFF);h.open(20,OFF);
            EvidencePort readyLaterOnly=(check,a,svc,c,affected,custody)->check==Check.OFFER&&affected.stream().anyMatch(t->t.person().equals(first.person()))?Proof.DENIED:Proof.OFFSCREEN;
            ok(h.offer(20,readyLaterOnly).isEmpty(),"cannot skip blocked FIFO head");
            EvidencePort readyHeadOnly=(check,a,svc,c,affected,custody)->check==Check.OFFER&&affected.stream().anyMatch(t->t.person().equals(later.person()))?Proof.DENIED:Proof.OFFSCREEN;
            var prefix=h.offer(20,readyHeadOnly);ok(prefix.size()==1&&prefix.getFirst().person().equals(first.person()),"ready head served despite later unready caller");
            h.board(20,prefix,OFF);var rest=h.offer(20,OFF);ok(rest.size()==1&&rest.getFirst().person().equals(later.person()),"later caller retains FIFO age");
        }pass("ready FIFO prefix without skipping blocked head");
    }
    private static void trafficSeeds()throws Exception{
        int total=0,stops=0,maxPeak=0;for(int seed=0;seed<6;seed++){int n=80+seed*17,floors=15+seed*3;var result=traffic(seed,OFF,n,floors);total+=n;stops+=result.stops();maxPeak=Math.max(maxPeak,result.peak());System.out.println("TRAFFIC seed="+seed+" persons="+n+" floors="+floors+" finish="+result.finish()+" stops="+result.stops()+" peak="+result.peak()+" p95_wait_fixture="+p95(result.boardTimes())+" worst_wait_fixture="+Collections.max(result.boardTimes()));}
        var a=traffic(71,OFF,84,16);var b=traffic(71,PHYSICAL,84,16);ok(a.equals(b),"nominal matching proof trace yields same arrival times and stops");
        pass(total+" finite-demand passengers in 6 seeded scenarios; stops="+stops+" peak="+maxPeak+"; 84 physical-fixture/offscreen parity passengers each");
    }
    /** New shared custody contract; PHYSICAL is an explicit test fixture, not Minecraft evidence. */
    private static void mixedPlayerCustody(Path dir)throws Exception{
        var player=id(9001);var other=id(9002);var from=node(10,0);var to=node(10,2);
        var access=new AccessPolicy(){public boolean allowed(Person p,Service s){return true;}public boolean allowedPlayer(UUID p,Service s){return true;}};
        Path journal=dir.resolve("mixed-player"),checkpoint=dir.resolve("mixed-player-cp");long serial;
        try(var h=new Harness(new FileJournal(journal))){
            h.setupTower(1,4);h.setupService(1,10,20,Profile.STANDARD,2,0,1,2,3);
            var npc=h.rider(201,10,0,2,PHYSICAL);
            h.reject(()->h.r.lifts.planPlayerQueue(player,id(10),from,to,ACCESS,PHYSICAL));
            h.reject(()->h.r.lifts.planPlayerQueue(player,id(10),from,to,access,OFF));
            h.reject(()->h.r.lifts.planPlayerQueue(npc.person(),id(10),from,to,access,PHYSICAL));
            h.reject(()->h.r.lifts.planPlayerQueue(com.simblocktower.foundation.person.PersonRegistry.managedId(1),id(10),from,to,access,PHYSICAL));
            var t=h.run(()->h.r.lifts.planPlayerQueue(player,id(10),from,to,access,PHYSICAL));serial=t.trip();
            ok(t.player()&&t.trip()==t.order()&&h.r.people.person(player).isEmpty()&&h.r.trips.trip(player).isEmpty(),"player uses original FIFO serial, no NPC");
            ok(h.run(()->h.r.lifts.planPlayerQueue(player,id(10),from,to,access,PHYSICAL)).equals(t),"duplicate request is idempotent");
            h.reject(()->h.r.lifts.planPlayerQueue(player,id(10),from,node(10,3),access,PHYSICAL));
            h.reject(()->h.r.people.planCreate(player,"collision",Depth.VISITOR,from));
            var waiting=h.run(()->h.r.lifts.planPlayerQueue(other,id(10),from,to,access,PHYSICAL));
            ok(h.r.lifts.queueHead(id(10),from,Direction.UP,10).equals(List.of(npc,t,waiting)),"one FIFO for NPC and players");
            ok(h.run(()->h.r.lifts.planCancelPlayerWaiting(other,waiting.trip(),OFF)).outcome()==Outcome.BLOCKED,"offscreen cancellation denied");
            h.progressed(h.run(()->h.r.lifts.planDispatch(h.action(20),access,PHYSICAL)));h.open(20,PHYSICAL);
            var offered=h.run(()->h.r.lifts.planOffer(h.action(20),access,PHYSICAL));
            ok(offered.size()==2&&offered.get(0).person().equals(npc.person())&&offered.get(1).person().equals(player),"one capacity and oldest FIFO prefix");
            ok(h.r.lifts.ticket(other).orElseThrow().state()==TicketState.WAITING,"third passenger remains queued");
            ok(h.run(()->h.r.lifts.planBoard(h.action(20),List.of(player),access,OFF)).outcome()==Outcome.BLOCKED,"player cannot board offscreen");
            ok(h.run(()->h.r.lifts.planCancelPlayerWaiting(player,serial,PHYSICAL)).outcome()==Outcome.BLOCKED,"offered player cannot cancel custody");
            h.progressed(h.run(()->h.r.lifts.planBoard(h.action(20),List.of(npc.person(),player),access,PHYSICAL)));
            h.closeDoor(20,PHYSICAL);h.progressed(h.run(()->h.r.lifts.planDispatch(h.action(20),access,PHYSICAL)));
            ok(h.r.lifts.manifest(id(20)).size()==2&&h.car(20).target().equals(to),"shared moving manifest");
            h.clock(h.car(20).due());ok(h.run(()->h.r.lifts.planArrive(h.action(20),OFF)).outcome()==Outcome.BLOCKED,"moving player prevents offscreen arrival");
            h.progressed(h.run(()->h.r.lifts.planCancelPlayerWaiting(other,waiting.trip(),PHYSICAL)));
        }
        try(var r=new SimulationRoot(new FileJournal(journal))){r.exportCheckpoint(checkpoint);}
        try(var h=new Harness(new FileJournal(checkpoint))){
            ok(h.r.lifts.ticket(player).orElseThrow().player()&&h.r.lifts.ticket(player).orElseThrow().trip()==serial,"player ticket survives checkpoint");
            ok(h.r.people.person(player).isEmpty()&&h.r.trips.trip(player).isEmpty(),"no synthetic person after restore");
            ok(h.run(()->h.r.lifts.planReconcile(h.action(20),OFF)).outcome()==Outcome.BLOCKED,"rejoin cannot virtualize player");
            var restoredBody=h.r.people.require(id(201)).body();
            h.run(()->h.r.people.planConfirmBody(id(201),restoredBody.generation(),restoredBody.entity(),new BodyFixture()));
            h.progressed(h.run(()->h.r.lifts.planReconcile(h.action(20),PHYSICAL)));
            h.arrive(20,PHYSICAL);h.progressed(h.run(()->h.r.lifts.planOpened(h.action(20),PHYSICAL)));
            ok(h.run(()->h.r.lifts.planExit(h.action(20),DENY)).outcome()==Outcome.BLOCKED,"no exit without proof");
            h.progressed(h.run(()->h.r.lifts.planExit(h.action(20),PHYSICAL)));h.closeDoor(20,PHYSICAL);
            ok(h.r.lifts.activeTickets()==0&&h.r.trips.trip(id(201)).isEmpty()&&h.r.people.require(id(201)).anchor().equals(to),"shared exit, NPC trip completed, no player trip");
            var next=h.run(()->h.r.lifts.planPlayerQueue(player,id(10),to,from,access,PHYSICAL));
            ok(next.trip()>serial&&h.run(()->h.r.lifts.planCancelPlayerWaiting(player,serial,PHYSICAL)).outcome()==Outcome.STALE,"old player serial cannot release new request");
            ok(h.run(()->h.r.lifts.planDispatch(h.action(20),access,OFF)).outcome()==Outcome.BLOCKED,"selected live player call cannot dispatch offscreen");
            h.progressed(h.run(()->h.r.lifts.planCancelPlayerWaiting(player,next.trip(),PHYSICAL)));
        }
        try(var r=new SimulationRoot(new FileJournal(checkpoint))){ok(r.lifts.activeTickets()==0,"mixed terminal replay drains tickets");}
        pass("mixed player/NPC FIFO, shared capacity, explicit physical proof, no synthetic NPC, checkpoint and stale cancellation");
    }
    private static void demandDwell()throws Exception{
        try(var h=new Harness(new FoundationSuite.Disk())){
            h.setupTower(1,4);h.setupService(1,10,20,Profile.STANDARD,1,0,1,2,3);
            var one=h.rider(201,10,0,2,OFF);var two=h.rider(202,10,0,3,OFF);var reverse=h.rider(203,10,2,0,OFF);
            var ports=new com.simblocktower.foundation.lift.LiftStepper.Ports((p,t)->Optional.of(id(10)),ACCESS,OFF);
            var denied=new com.simblocktower.foundation.lift.LiftStepper.Ports((p,t)->Optional.of(id(10)),ACCESS,DENY);
            h.dispatch(20,OFF);h.open(20,OFF);long due=h.car(20).due();long seq=h.r.sequence();
            ok(h.run(()->h.r.liftStepper.planCar(id(20),denied)).outcome()==Outcome.WAITING&&h.car(20).phase()==Phase.BOARD&&h.r.sequence()==seq,"compatible unready head retains window, no event");
            var offers=h.offer(20,OFF);ok(offers.size()==1&&offers.getFirst().person().equals(one.person()),"same FIFO head offered");
            ok(h.run(()->h.r.liftStepper.planCar(id(20),denied)).outcome()==Outcome.BLOCKED&&h.car(20).phase()==Phase.BOARD,"unresolved offer cannot early-close");
            h.board(20,offers,OFF);ok(h.r.calendar.state().orElseThrow().cursor()<due,"still before configured deadline");
            h.progressed(h.run(()->h.r.liftStepper.planCar(id(20),ports)));
            ok(h.car(20).phase()==Phase.CLOSING&&h.r.lifts.ticket(two.person()).orElseThrow().state()==TicketState.WAITING,"full car closes before deadline, retains waiting FIFO");
            ok(h.run(()->h.r.liftStepper.planCar(id(20),denied)).outcome()==Outcome.BLOCKED&&h.car(20).phase()==Phase.CLOSING,"early-close still requires actual sweep proof");
            h.progressed(h.run(()->h.r.liftStepper.planCar(id(20),ports)));h.dispatch(20,OFF);h.arrive(20,OFF);h.open(20,OFF);
            ok(h.car(20).station().equals(node(10,2))&&h.r.lifts.ticket(one.person()).isEmpty(),"original arrival");
            ok(h.r.lifts.ticket(reverse.person()).orElseThrow().state()==TicketState.WAITING,"opposite direction remains waiting");
            long reverseDue=h.car(20).due();
            h.progressed(h.run(()->h.r.liftStepper.planCar(id(20),ports)));
            ok(h.car(20).phase()==Phase.CLOSING&&h.r.calendar.state().orElseThrow().cursor()<reverseDue,"opposite-only demand closes settled window");
        }
        pass("demand-settled boarding: unready head, unresolved offer, full capacity, opposite direction, physical close proof");
    }
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("sbt-lift-");try{if(args.length==1&&args[0].equals("demand-dwell")){demandDwell();}else{directional(dir);physicalAndCancel();expressAndIsolation();faultAndRepair(dir);exitFailure(false);exitFailure(true);windowAndMigration(dir);delayedAck(dir);readyPrefix();trafficSeeds();mixedPlayerCustody(dir);demandDwell();}}
        finally{try(var paths=Files.walk(dir)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
        System.out.printf("LIFT_FLEET_JVM_PASS %d checks / %d groups%n",checks,groups);
    }
}
