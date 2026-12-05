package com.simblocktower.foundation;

import com.simblocktower.foundation.business.CashTypes.RevenueProof;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.lift.LiftFleet;
import com.simblocktower.foundation.lift.LiftStepper;
import com.simblocktower.foundation.lift.LiftTypes.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Actual routing, lift custody, journal and build reducers; all physical observations are fixtures. */
public final class WorksiteSuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(905,n);}
    private static TowerId tower(int t){return new TowerId(id(t));}
    private static UUID node(int t,int n){return id(10000+t*100+n);}
    private static UUID builder(int t,int n){return id(79000+t*100+n);}
    private static UUID site(int t){return id(81000+t);}
    private static UUID section(int t){return id(82000+t);}
    private static CellKey cell(int t){return new CellKey("world",t*32+1,65,1);}
    private static final Set<Mode> MODES=Set.of(Mode.WALK,Mode.STAIRS,Mode.LIFT);
    private static final BodyPort BODY=new BodyPort(){public boolean uniqueBodyAt(Person p,UUID e,long g,Node a){return true;}public boolean uniqueCurrentBody(Person p,UUID e,long g){return true;}public boolean safeToUnbind(Person p){return true;}public boolean safeToSpawn(Person p,Node a){return true;}};
    private static final LiftFleet.EvidencePort OFF=(check,a,s,c,affected,custody)->Proof.OFFSCREEN;
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_WORKSITE "+why);}
    private static class Locations implements WorksiteBook.SitePort{
        boolean clear=true,abandon=false;
        public Optional<UUID> candidate(Person p,Task task){return Optional.of(site(task.tower().equals(tower(1))?1:2));}
        public boolean clear(Person p,WorksiteBook.Mandate m){return clear;}
        public boolean abandon(Person p,WorksiteBook.Mandate m){return abandon;}
    }
    private static void setup(BusinessEconomySuite.H h,int t,Mode mode,int workers)throws Exception{
        h.setup(t,4,64);
        // Destination anchor at registered F1. The target cell is a fixture at F0; proof supplies a work position.
        h.run(()->h.r.floors.planRegister(tower(t),1));
        h.run(()->h.r.routes.planNode(new Node(site(t),tower(t),new CellKey("world",t*32+1,69,0),NodeKind.INTERIOR)));
        h.run(()->h.r.routes.planEdge(new Edge(id(83000+t),node(t,1),site(t),mode,5,1,true)));
        for(int n=1;n<=workers;n++){
            UUID b=builder(t,n);var p=h.run(()->h.r.people.planCreate(b,"Builder",Depth.PERSISTENT,node(t,0)));
            h.run(()->h.r.people.planEmployment(b,p.revision(),new Job(Employment.TOWER,tower(t),"BUILDER")));
        }
        var s=new Section(section(t),tower(t),Kind.ROOM,Policy.STRICT,List.of(new Spec(cell(t),"stone",List.of())));h.run(()->h.r.builds.planRegister(s));
    }
    private static void bind(BusinessEconomySuite.H h,UUID id)throws Exception{
        var p=h.r.people.require(id);if(p.body().state()==BodyState.NONE){var b=h.run(()->h.r.people.planReserveBody(id,p.revision(),new UUID(919,id.getLeastSignificantBits()),BODY));h.run(()->h.r.people.planConfirmBody(id,b.body().generation(),b.body().entity(),BODY));}
        else h.run(()->h.r.people.planConfirmBody(id,p.body().generation(),p.body().entity(),BODY));
    }
    private static SimulationDriver driver(BusinessEconomySuite.H h,Locations sites,boolean[] blocked){
        return h.r.driver(new SimulationDriver.Ports(s->false,(o,p,d)->RevenueProof.UNKNOWN,(a,n)->!blocked[0]||!a.person().equals(builder(1,1)),(p,t)->!blocked[0]||!p.id().equals(builder(1,1))),MODES,256,null,0,
            new SimulationDriver.CrewPorts(h.world,(w,o)->CellWorkDriver.Access.ALLOW,(p,t)->p.anchor().equals(site(t.tower().equals(tower(1))?1:2)),(p,t)->true,1,1,100,sites));
    }
    private static void pump(SimulationDriver d,long target){long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);for(;;){var r=d.pump(target,100);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>end)throw new AssertionError("driver "+r);Thread.yield();}}
    private static WorksiteBook.Mandate assign(BusinessEconomySuite.H h,int t,int n,Locations locations)throws Exception{return h.run(()->h.r.worksites.planAssign(builder(t,n),tower(t),section(t),cell(t),site(t),MODES,256,locations));}
    private static void routeAndRecovery(Path dir)throws Exception{
        Path file=dir.resolve("worksite"),cp=dir.resolve("worksite-cp");var loc=new Locations();var blocked=new boolean[]{true};WorksiteBook.Mandate held;Map<CellKey,String> world;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h,1,Mode.STAIRS,2);setup(h,2,Mode.STAIRS,1);held=assign(h,1,1,loc);
            ok(h.r.trips.trip(held.builder()).orElseThrow().steps().stream().map(s->s.mode()).toList().equals(List.of(Mode.WALK,Mode.STAIRS)),"mixed route selected");
            h.reject(()->h.r.worksites.planAssign(builder(1,2),tower(1),section(1),cell(1),site(1),MODES,256,loc));
            ok(h.r.crewWork.assign(builder(1,2),tower(1),section(1),cell(1),10).isEmpty(),"cannot borrow travelling reservation");
            ok(h.r.crewWork.assign(held.builder(),tower(1),section(1),cell(1),10).isEmpty(),"travelling cannot acquire write lease");
            ok(!h.run(()->h.r.worksites.planRelease(held,loc)),"cannot release active trip");
            bind(h,builder(2,1));var d=driver(h,loc,blocked);int writes=h.world.writes;
            for(int i=0;i<80;i++)pump(d,h.now()+1);
            ok(h.r.builds.summary(section(2)).verified()==1&&h.r.builds.summary(section(1)).pending()==1,"other tower builds while trip blocked");
            ok(h.world.writes==writes+1&&h.r.worksites.mandate(held.builder()).orElseThrow().equals(held),"no speculative write or mandate loss");
            world=new HashMap<>(h.world.blocks);
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.worksites.mandate(held.builder()).orElseThrow().equals(held)&&r.trips.trip(held.builder()).isPresent(),"atomic travel and worksite survive reopen");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            h.world.blocks.putAll(world);blocked[0]=false;loc.clear=false;var d=driver(h,loc,blocked);
            for(int i=0;i<20;i++)pump(d,h.now()+1);
            ok(h.r.trips.trip(held.builder()).isEmpty()&&h.r.people.require(held.builder()).anchor().equals(site(1)),"offscreen trip reaches intended anchor");
            ok(h.world.writes==0,"logical arrival is not body proof");
            bind(h,held.builder());for(int i=0;i<60;i++)pump(d,h.now()+1);
            ok(h.r.builds.summary(section(1)).verified()==1&&h.world.writes==1,"exactly one write after body proof");
            ok(h.r.worksites.mandate(held.builder()).isPresent(),"finished cell does not clear physical obligation");
            h.reject(()->h.r.trips.planStart(held.builder(),h.r.people.require(held.builder()).revision(),node(1,0),MODES,256));
            var p=h.r.people.require(held.builder());h.run(()->h.r.people.planEmployment(p.id(),p.revision(),new Job(Employment.UNEMPLOYED,null,"")));
            loc.clear=true;for(int i=0;i<15;i++)pump(d,h.now()+1);
            ok(h.r.worksites.activeCount()==0,"former builder still selected for clearance");
            ok(!h.run(()->h.r.worksites.planRelease(held,loc)),"stale release no effect");
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.worksites.activeCount()==0&&r.builds.summary(section(1)).verified()==1,"closure persists");}
        pass("mixed walk/stairs, exclusive travel mandate, blocked tower isolation, journal/checkpoint, physical arrival and former-worker clearance");
    }
    private static void lift(Path dir)throws Exception{
        try(var h=new BusinessEconomySuite.H(new FileJournal(dir.resolve("lift")))){
            setup(h,1,Mode.LIFT,1);var loc=new Locations();UUID service=id(88001),car=id(88002);var b=builder(1,1);
            var s=new Service(service,tower(1),Profile.SERVICE,2,1,10,List.of(new Station(node(1,1),64),new Station(site(1),69)));
            h.run(()->h.r.lifts.planRegister(s,car,node(1,1),(x,y,z)->true));h.run(()->h.r.lifts.planReconcile(h.r.lifts.action(car).orElseThrow(),OFF));
            var m=assign(h,1,1,loc);var d=driver(h,loc,new boolean[]{false});pump(d,h.now()+10);
            var trip=h.r.trips.trip(b).orElseThrow();ok(trip.current().mode()==Mode.LIFT&&h.r.people.require(b).anchor().equals(node(1,1)),"walking cannot complete lift leg");
            ok(h.r.crewWork.assign(b,tower(1),section(1),cell(1),10).isEmpty(),"no construction during lift wait");
            h.run(()->h.r.lifts.planQueue(b,trip.serial(),trip.index(),service,(p,l)->true,OFF));
            h.run(()->h.r.lifts.planDispatch(h.r.lifts.action(car).orElseThrow(),(p,l)->true,OFF));
            h.run(()->h.r.lifts.planOpened(h.r.lifts.action(car).orElseThrow(),OFF));h.run(()->h.r.lifts.planExit(h.r.lifts.action(car).orElseThrow(),OFF));
            var offers=h.run(()->h.r.lifts.planOffer(h.r.lifts.action(car).orElseThrow(),(p,l)->true,OFF));ok(offers.size()==1&&offers.getFirst().person().equals(b),"builder boards common fleet");
            h.run(()->h.r.lifts.planBoard(h.r.lifts.action(car).orElseThrow(),List.of(b),(p,l)->true,OFF));
            ok(!h.run(()->h.r.worksites.planRelease(m,loc)),"cannot release during custody");
            h.run(()->h.r.lifts.planClose(h.r.lifts.action(car).orElseThrow()));h.run(()->h.r.lifts.planClosed(h.r.lifts.action(car).orElseThrow(),OFF));h.run(()->h.r.lifts.planDispatch(h.r.lifts.action(car).orElseThrow(),(p,l)->true,OFF));
            pump(d,h.r.lifts.car(car).orElseThrow().due());h.run(()->h.r.lifts.planArrive(h.r.lifts.action(car).orElseThrow(),OFF));h.run(()->h.r.lifts.planOpened(h.r.lifts.action(car).orElseThrow(),OFF));h.run(()->h.r.lifts.planExit(h.r.lifts.action(car).orElseThrow(),OFF));
            ok(h.r.trips.trip(b).isEmpty()&&h.r.people.require(b).anchor().equals(site(1))&&h.r.lifts.ticket(b).isEmpty(),"actual lift exit receipt releases trip");
            bind(h,b);for(int i=0;i<25;i++)pump(d,h.now()+1);ok(h.r.builds.summary(section(1)).verified()==1&&h.r.worksites.activeCount()==0,"work after lift arrival");
        }pass("shared lift custody and actual fleet exit before construction (explicit fleet commands)");
    }
    private static SimulationDriver autoLiftDriver(BusinessEconomySuite.H h,Locations loc,boolean[] denied,boolean[] boardingDenied,boolean[] returnDenied){
        var liftPorts=new LiftStepper.Ports((person,trip)->Optional.of(id(trip.current().to().equals(site(1))?88001:88011)),(p,s)->true,
            (check,a,s,c,affected,custody)->s.tower().equals(tower(1))&&(denied[0]&&check==LiftFleet.Check.ARRIVE||boardingDenied[0]&&check==LiftFleet.Check.BOARD||returnDenied[0]&&check==LiftFleet.Check.RETURN_TO_QUEUE)?Proof.DENIED:Proof.OFFSCREEN);
        return h.r.driver(new SimulationDriver.Ports(s->false,(o,p,d)->RevenueProof.UNKNOWN,(a,n)->true,(p,t)->true),MODES,256,null,0,
            new SimulationDriver.CrewPorts(h.world,(w,o)->CellWorkDriver.Access.ALLOW,(p,t)->p.anchor().equals(site(t.tower().equals(tower(1))?1:2)),(p,t)->true,1,1,100,loc),null,liftPorts);
    }
    private static void autoLift(Path dir)throws Exception{
        Path file=dir.resolve("auto-lift"),cp=dir.resolve("auto-lift-cp");var denied=new boolean[]{true};var boardingDenied=new boolean[]{true};var returnDenied=new boolean[]{true};var loc=new Locations();Map<CellKey,String> world;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            for(int t=1;t<=2;t++){int i=t;setup(h,i,Mode.LIFT,1);var service=id(i==1?88001:88011);var car=id(i==1?88002:88012);
                var s=new Service(service,tower(i),Profile.SERVICE,2,1,10,List.of(new Station(node(i,1),64),new Station(site(i),69)));
                h.run(()->h.r.lifts.planRegister(s,car,node(i,1),(x,y,z)->true));}
            var d=autoLiftDriver(h,loc,denied,boardingDenied,returnDenied);
            pump(d,200);var one=builder(1,1);var two=builder(2,1);
            ok(h.r.lifts.ticket(one).orElseThrow().state()==TicketState.OFFERED,"expired unproven boarding retains custody");
            ok(h.r.lifts.car(id(88002)).orElseThrow().phase()==Phase.BOARD&&h.r.trips.trip(one).isPresent(),"no close with unresolved offer");
            ok(h.r.lifts.ticket(two).isEmpty()&&h.r.people.require(two).anchor().equals(site(2)),"independent shaft auto arrival");
            bind(h,two);for(int i=0;i<20;i++)pump(d,h.now()+1);ok(h.r.builds.summary(section(2)).verified()==1&&h.r.builds.summary(section(1)).pending()==1,"other tower autonomous build");
            // Return the expired seat safely, then re-admit the same FIFO ticket; original age is retained.
            long age=h.r.lifts.ticket(one).orElseThrow().order();returnDenied[0]=false;pump(d,h.now()+1);
            ok(h.r.lifts.ticket(one).orElseThrow().order()==age,"safe return preserves queue identity");
            boardingDenied[0]=false;pump(d,h.now()+100);
            ok(h.r.lifts.ticket(one).orElseThrow().state()==TicketState.RIDING&&h.r.lifts.car(id(88002)).orElseThrow().phase()==Phase.MOVING,"arrival denial retains riding custody");
            ok(h.r.trips.trip(one).isPresent()&&h.r.worksites.mandate(one).isPresent(),"worksite survives carrier wait");
            ok(d.liftMetrics().progressed()>0&&d.liftMetrics().waiting()>0,"actual driver progress and waits recorded");world=new HashMap<>(h.world.blocks);
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(!r.lifts.reconciled(id(88001))&&r.lifts.ticket(builder(1,1)).orElseThrow().state()==TicketState.RIDING,"reopen requires fresh shaft proof");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            h.world.blocks.putAll(world);var d=autoLiftDriver(h,loc,denied,boardingDenied,returnDenied);pump(d,h.now()+50);
            ok(h.r.lifts.ticket(builder(1,1)).isPresent(),"still no arrival proof");denied[0]=false;pump(d,h.now()+50);
            var b=builder(1,1);ok(h.r.trips.trip(b).isEmpty()&&h.r.lifts.ticket(b).isEmpty()&&h.r.people.require(b).anchor().equals(site(1)),"fresh fleet receipt completes after checkpoint");
            ok(h.world.writes==0,"offscreen arrival not physical construction");bind(h,b);for(int i=0;i<30;i++)pump(d,h.now()+1);
            ok(h.world.writes==1&&h.r.builds.summary(section(1)).verified()==1&&h.r.worksites.activeCount()==0,"one final block write and both mandates released");
        }
        pass("autonomous two-shaft queue/door/board/move/exit, unresolved offer and safe return, local arrival denial, checkpoint and resumed work");
    }
    private static void fault(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();var loc=new Locations();
        try(var h=new BusinessEconomySuite.H(disk)){setup(h,1,Mode.STAIRS,1);disk.ambiguous=durable;disk.failOn=disk.calls+1;
            var ticket=h.lane.submit(()->h.r.worksites.planAssign(builder(1,1),tower(1),section(1),cell(1),site(1),MODES,256,loc)).orElseThrow();h.waitFor(ticket);ok(ticket.state()==AsyncCommandLane.State.UNKNOWN,"no premature success");}
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){ok(h.r.worksites.mandate(builder(1,1)).isPresent()==durable&&h.r.trips.trip(builder(1,1)).isPresent()==durable,"travel and mandate atomic");if(!durable)assign(h,1,1,loc);ok(h.r.worksites.activeCount()==1&&h.r.people.require(builder(1,1)).tripSerial()==1,"no duplicate assignment or trip");}
        pass("worksite and trip lost ACK durable="+durable);
    }
    private static void migration(Path dir)throws Exception{
        Path copy=dir.resolve("legacy");Files.copy(Path.of("VERIFIERING/compatibility/i09a-worksite-checkpoint.bin"),copy);
        var b=builder(1,1);
        try(var h=new BusinessEconomySuite.H(new FileJournal(copy))){
            ok(h.r.worksites.activeCount()==0&&h.r.trips.trip(b).isPresent(),"old active trip remains, no invented reservation");
            var trip=h.r.trips.trip(b).orElseThrow();h.arrive(trip);
            var task=h.r.builds.claimAt(cell(1)).orElseThrow();
            WorksiteBook.SitePort port=new WorksiteBook.SitePort(){public Optional<UUID> candidate(Person p,Task t){return Optional.of(node(1,1));}public boolean clear(Person p,WorksiteBook.Mandate m){return true;}};
            h.run(()->h.r.worksites.planAssign(b,tower(1),task.section(),cell(1),node(1,1),MODES,256,port));
            ok(h.r.worksites.activeCount()==1&&h.r.people.require(b).tripSerial()==1,"new mandate at current anchor without duplicate trip");
        }
        try(var r=new SimulationRoot(new FileJournal(copy))){ok(r.worksites.activeCount()==1&&r.trips.trip(b).isEmpty(),"legacy checkpoint plus new suffix");}
        pass("actual I0.9a checkpoint with active builder trip and additive worksite module");
    }
    private static final class TimedLocations extends Locations{
        long duration=5,grant=0;
        public long workTicks(Person p,Task task){return duration;}
        public long worked(Person p,WorksiteBook.Mandate m,Task task,long after,long through){return m.tower().equals(tower(2))?through-after:grant;}
    }
    private static CrewDispatch.Selection step(BusinessEconomySuite.H h,WorksiteBook.Mandate m,Locations loc)throws Exception{
        return h.run(()->h.r.crewDispatch.planRoutedStep(m.builder(),m.tower(),1,100,h.world,(w,o)->CellWorkDriver.Access.ALLOW,(p,t)->true,(p,t)->true,loc,MODES,256));
    }
    private static void timedWork(Path dir)throws Exception{
        Path file=dir.resolve("timed"),cp=dir.resolve("timed-cp");var loc=new TimedLocations();WorksiteBook.Mandate m;Map<CellKey,String> world;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h,1,Mode.STAIRS,1);setup(h,2,Mode.STAIRS,1);m=assign(h,1,1,loc);assign(h,2,1,loc);
            ok(h.r.worksites.progress(m).orElseThrow().through()==-1,"duration fixed with travelling mandate");
            var d=driver(h,loc,new boolean[]{false});pump(d,50);ok(h.r.worksites.progress(m).orElseThrow().through()==-1,"travel and logical anchor without body not work");
            bind(h,m.builder());bind(h,builder(2,1));int writes=h.world.writes;step(h,m,loc);long start=h.now();
            ok(h.r.worksites.progress(m).orElseThrow().through()==start,"start only after arrival/body proof");
            ok(h.r.worksites.nextFutureWorkDue(start).orElseThrow()==start+5,"earliest finish indexed");
            loc.grant=99;step(h,m,loc);ok(h.r.worksites.progress(m).orElseThrow().earned()==0,"same tick no credit");
            h.advance(start+2);step(h,m,loc);ok(h.r.worksites.progress(m).orElseThrow().earned()==0,"excess proof rejected");
            loc.grant=2;step(h,m,loc);ok(h.r.worksites.progress(m).orElseThrow().earned()==2,"bounded disjoint interval credit");
            step(h,m,loc);ok(h.r.worksites.progress(m).orElseThrow().earned()==2,"duplicate pump no credit");
            ok(h.r.crewWork.assign(m.builder(),m.tower(),m.section(),m.cell(),100).isEmpty(),"direct lease cannot bypass credit");
            ok(h.world.writes==writes,"no physical writes before earned duration");
            h.run(()->h.r.world.planClaim(m.cell(),m.tower(),"air",h.world));
            var task=h.r.builds.task(m.section(),m.cell()).orElseThrow();
            var mutation=new com.simblocktower.foundation.world.MutationIntent(task.work().operation(),m.tower(),m.cell(),0,"air","stone");
            ok(h.run(()->h.r.world.planStage(mutation)).code()!=com.simblocktower.foundation.world.WorldMutationGateway.Code.ACCEPTED,"raw task stage cannot bypass credit");
            loc.grant=0;pump(d,h.now()+100);for(int i=0;i<20;i++)pump(d,h.now()+1);
            ok(h.r.builds.summary(section(2)).verified()==1&&h.r.builds.summary(section(1)).pending()==1,"independent tower progresses while work proof missing");
            ok(h.r.worksites.progress(m).orElseThrow().earned()==2,"large time jump without evidence not work");world=new HashMap<>(h.world.blocks);
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.worksites.progress(m).orElseThrow().earned()==2,"journal restores exact work credit");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            h.world.blocks.putAll(world);bind(h,m.builder());loc.duration=0;loc.grant=0;
            step(h,m,loc);ok(h.r.worksites.progress(m).orElseThrow().required()==5&&h.r.crewWork.assign(m.builder(),m.tower(),m.section(),m.cell(),100).isEmpty(),"legacy port cannot erase durable requirement");
            loc.grant=3;step(h,m,loc);ok(h.r.worksites.progress(m).orElseThrow().complete(),"remaining evidence closes work gate");
            for(int i=0;i<12;i++)step(h,m,loc);ok(h.world.writes==1&&h.r.builds.summary(section(1)).verified()==1,"single physical write after duration");
            ok(h.r.worksites.progress(m).isEmpty()&&h.r.worksites.mandate(m.builder()).isEmpty(),"release prunes active work credit");
        }
        pass("timed work starts after arrival, bounded proof and same-tick replay, no elapsed-only progress, independent tower, journal/checkpoint and exact write");
    }
    private static void timedFault(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();var loc=new TimedLocations();WorksiteBook.Mandate m;
        try(var h=new BusinessEconomySuite.H(disk)){setup(h,1,Mode.STAIRS,1);m=assign(h,1,1,loc);var d=driver(h,loc,new boolean[]{false});pump(d,50);bind(h,m.builder());step(h,m,loc);h.advance(h.now()+2);loc.grant=2;disk.ambiguous=durable;disk.failOn=disk.calls+1;
            var ticket=h.lane.submit(()->h.r.crewDispatch.planRoutedStep(m.builder(),m.tower(),1,100,h.world,(w,o)->CellWorkDriver.Access.ALLOW,(p,t)->true,(p,t)->true,loc,MODES,256)).orElseThrow();h.waitFor(ticket);ok(ticket.state()==AsyncCommandLane.State.UNKNOWN,"work credit ACK unknown");}
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){ok(h.r.worksites.progress(m).orElseThrow().earned()==(durable?2:0),"credit follows durable outcome");bind(h,m.builder());step(h,m,loc);ok(h.r.worksites.progress(m).orElseThrow().earned()==2,"retry cannot double credit");}
        pass("timed work lost ACK durable="+durable);
    }
    private static void timedMigration(Path dir)throws Exception{
        Path copy=dir.resolve("i13a-worksite");Files.copy(Path.of("VERIFIERING/compatibility/i13a-untimed-worksite-checkpoint.bin"),copy);
        var loc=new TimedLocations();var b=builder(1,1);
        try(var h=new BusinessEconomySuite.H(new FileJournal(copy))){
            var m=h.r.worksites.mandate(b).orElseThrow();ok(h.r.worksites.progress(m).isEmpty()&&h.r.trips.trip(b).isPresent(),"predecessor worksite and trip preserved without invented work credit");ok(h.r.schedules.schedule(b).orElseThrow().effectiveFrom()==-1,"v1 schedule migrated with unknown historical revision start");
            var d=driver(h,loc,new boolean[]{false});pump(d,50);bind(h,b);step(h,m,loc);var started=h.r.worksites.progress(m).orElseThrow();
            ok(started.earned()==0&&started.through()==h.now()&&started.required()==5,"old active mandate enrolled only after fresh arrival proof");
            h.advance(h.now()+2);loc.grant=2;step(h,m,loc);ok(h.r.worksites.progress(m).orElseThrow().earned()==2,"new work suffix appended to actual predecessor checkpoint");
        }
        try(var r=new SimulationRoot(new FileJournal(copy))){var m=r.worksites.mandate(b).orElseThrow();ok(r.worksites.progress(m).orElseThrow().earned()==2,"predecessor plus new credit suffix reopens");}
        pass("actual I0.13a untimed worksite checkpoint, no invented credit, timed enrollment and replay");
    }
    private static void timedSchedule(Path dir)throws Exception{
        Path file=dir.resolve("timed-schedule"),cp=dir.resolve("timed-schedule-cp");var loc=new TimedLocations();var b=builder(1,1);
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h,1,Mode.STAIRS,1);var m=assign(h,1,1,loc);var d=driver(h,loc,new boolean[]{false});pump(d,50);bind(h,b);step(h,m,loc);
            var kind=com.simblocktower.foundation.person.ScheduleBook.Kind.WORK;
            var windows=List.of(new com.simblocktower.foundation.person.ScheduleBook.Window(55,58,kind,site(1)),new com.simblocktower.foundation.person.ScheduleBook.Window(60,63,kind,site(1)));
            var schedule=h.run(()->h.r.schedules.planReplace(b,0,100,2,windows));ok(schedule.effectiveFrom()==50,"schedule effective tick persisted");
            pump(d,54);loc.grant=4;ok(step(h,m,loc).step().reason().equals("WORK_TIME_OUTSIDE_SCHEDULE"),"off-shift elapsed work denied");
            loc.grant=0;pump(d,58);ok(h.r.schedules.workCapacity(b,50,58)==3,"half-open window counts only 55,56,57");
            loc.grant=4;ok(step(h,m,loc).step().reason().equals("WORK_TIME_OUTSIDE_SCHEDULE"),"proof larger than work window rejected");
            loc.grant=3;step(h,m,loc);ok(h.r.worksites.progress(m).orElseThrow().earned()==3,"valid scheduled portion credited");
            loc.grant=0;pump(d,59);var changed=h.run(()->h.r.schedules.planReplace(b,schedule.revision(),100,2,List.of(new com.simblocktower.foundation.person.ScheduleBook.Window(0,100,kind,site(1)))));
            ok(changed.effectiveFrom()==59&&h.r.schedules.workCapacity(b,50,59)==0,"new schedule cannot retroactively authorize interval");
            pump(d,62);ok(h.r.schedules.workCapacity(b,58,62)==3,"new revision only contributes after effective tick");
            loc.grant=4;ok(step(h,m,loc).step().reason().equals("WORK_TIME_OUTSIDE_SCHEDULE"),"prior revision time not reclassified");
            loc.grant=2;step(h,m,loc);ok(h.r.worksites.progress(m).orElseThrow().complete(),"valid new revision work completes credit");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.schedules.schedule(b).orElseThrow().effectiveFrom()==59,"schedule revision time replays");r.exportCheckpoint(cp);}
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.schedules.workCapacity(b,50,62)==3&&r.worksites.progress(r.worksites.mandate(b).orElseThrow()).orElseThrow().complete(),"checkpoint keeps exact revision bound and work credit");}
        pass("normal scheduled work capacity, shift boundary, nonretroactive revision and checkpoint");
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-worksite-");try{routeAndRecovery(dir);lift(dir);autoLift(dir);fault(false);fault(true);migration(dir);timedWork(dir);timedFault(false);timedFault(true);timedMigration(dir);timedSchedule(dir);}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("WORKSITE_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());}
}
