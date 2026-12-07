package com.simblocktower.foundation;

import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.TreasuryRecord.Coins;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.journal.JournalStore.Transaction;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.world.*;
import com.simblocktower.foundation.world.WorldCellsPort.*;
import java.nio.file.*;
import java.util.*;

/** Actual BuildPayments/CrewOrders/WorksiteBook/CrewDispatch/Gateway owners; synthetic
 * payment custody, arrival, body, work time and physical port, never a native witness. */
public final class PaidDoorCrewCheck {
    private static UUID id(long n){return new UUID(905,n);}
    private static final TowerId TOWER=new TowerId(id(1));
    private static final Actor BUYER=new Actor(id(101),false);
    private static final UUID WORKER=id(97001),OTHER=id(97002),PAYMENT=id(97003),RECEPTION=id(10104),ANCHOR=id(10106);
    private static final CellKey LOWER=new CellKey("world",38,65,2),UPPER=new CellKey("world",38,66,2),SUPPORT=new CellKey("world",38,64,2);
    private static final Section SECTION=InitialDoorPlacement.section(id(97004),TOWER,LOWER,"lift-door:north:left:lower:closed","lift-door:north:left:upper:closed","stone");
    private static final Set<Mode> WALK=Set.of(Mode.WALK);
    private static final CellWorkDriver.AccessPort ALLOW=(w,o)->CellWorkDriver.Access.ALLOW;
    private static final BodyPort BODY=new BodyPort(){public boolean uniqueBodyAt(Person p,UUID e,long g,Node n){return true;}public boolean uniqueCurrentBody(Person p,UUID e,long g){return true;}public boolean safeToUnbind(Person p){return true;}public boolean safeToSpawn(Person p,Node a){return true;}};
    private static int checks;
    private static void ok(boolean b,String why){if(!b)throw new AssertionError(why);checks++;System.out.println("PASS "+why);}
    private static final class Site implements CrewOrders.Ports,WorksiteBook.SitePort,CrewWork.WorksitePort {
        final BusinessEconomySuite.H h;boolean safe=true,clear=true;long duration=3;boolean time=true;
        Site(BusinessEconomySuite.H h){this.h=h;}
        public Optional<UUID> applicant(CrewOrders.Order o){return List.of(WORKER,OTHER).stream().filter(i->h.r.people.require(i).job().type()==Employment.UNEMPLOYED).findFirst();}
        public boolean canRecruit(CrewOrders.Order o,Person p){return true;}
        public boolean safeReturn(CrewOrders.Order o,Person p){return clear;}
        public boolean departed(CrewOrders.Order o,Person p){return true;}
        public Optional<UUID> candidate(Person p,Task task){return Optional.of(ANCHOR);}
        public boolean clear(Person p,WorksiteBook.Mandate m){return clear;}
        public long workTicks(Person p,Task task){return task.spec().cell().equals(LOWER)?duration:0;}
        public long worked(Person p,WorksiteBook.Mandate m,Task task,long after,long through){return time?through-after:0;}
        public boolean safeWorksite(Person p,BuildAssignments.Token t){return safe&&p.anchor().equals(ANCHOR);}
    }
    private static void bind(BusinessEconomySuite.H h,UUID worker)throws Exception{
        var p=h.r.people.require(worker);
        if(p.body().state()==BodyState.NONE){var b=h.run(()->h.r.people.planReserveBody(worker,p.revision(),new UUID(970,worker.getLeastSignificantBits()),BODY));h.run(()->h.r.people.planConfirmBody(worker,b.body().generation(),b.body().entity(),BODY));}
        else h.run(()->h.r.people.planConfirmBody(worker,p.body().generation(),p.body().entity(),BODY));
    }
    private static boolean verified(BusinessEconomySuite.H h,CellKey c){return h.r.builds.task(SECTION.id(),c).orElseThrow().state()==State.VERIFIED;}
    private static CrewDispatch.Selection step(BusinessEconomySuite.H h,Site s,WorldCellsPort p)throws Exception{return h.run(()->h.r.crewDispatch.planRoutedStep(WORKER,TOWER,128,100,p,ALLOW,s,(person,task)->true,s,WALK,256));}
    private static void setup(BusinessEconomySuite.H h,Site s)throws Exception{
        h.setup(1,4,64);for(var id:List.of(WORKER,OTHER))h.run(()->h.r.people.planCreate(id,"Door crew",Depth.VISITOR,RECEPTION));
        var tender=new Coins(10,0);var order=new CrewOrders.Order(SECTION.id(),TOWER,BUYER.player(),h.r.towers.membership(BUYER.player()).orElseThrow().generation(),PAYMENT,tender.value(),2,RECEPTION);
        h.reject(()->h.r.crewOrders.planPurchase(BUYER,order,SECTION,(a,b)->true));ok(h.r.builds.section(SECTION.id()).isEmpty(),"legacy direct payment proof cannot admit paid pair");
        var q=new BuildPayments.Quote(order,SECTION,new CellKey("world",39,65,1),tender,"fixture-price-v1");
        h.run(()->h.r.buildPayments.planQuote(BUYER,q,x->true));h.run(()->h.r.buildPayments.planArm(BUYER,PAYMENT,x->true));
        h.run(()->h.r.buildPayments.planObserve(PAYMENT,x->BuildPayments.Outcome.UNKNOWN));h.reject(()->h.r.buildPayments.planConsume(PAYMENT));ok(h.r.crewOrders.view(SECTION.id()).isEmpty(),"unknown debit cannot admit paid pair");
        h.run(()->h.r.buildPayments.planObserve(PAYMENT,x->BuildPayments.Outcome.EXCLUSIVE_DEBIT));h.run(()->h.r.buildPayments.planConsume(PAYMENT));
        ok(h.r.buildPayments.consumedPayment(SECTION.id(),TOWER).filter(PAYMENT::equals).isPresent(),"durable payment and exact order admitted");
        for(int i=0;i<2;i++)h.run(()->h.r.crewOrders.planStep(SECTION.id(),s,WALK,256));
        ok(h.r.crewOrders.member(WORKER).isPresent()&&h.r.crewOrders.member(OTHER).isPresent(),"two actual paid crew memberships");
        ok(h.r.buildAssignments.assign(WORKER,TOWER,SECTION.id(),LOWER,100).isEmpty(),"no lease without workplace");
    }
    private static WorksiteBook.Mandate support(BusinessEconomySuite.H h,Site s,InitialDoorConstructionCheck.PairPort p)throws Exception{
        h.reject(()->h.r.worksites.planAssign(WORKER,TOWER,SECTION.id(),UPPER,ANCHOR,WALK,256,s));
        h.reject(()->h.r.worksites.planAssign(WORKER,TOWER,SECTION.id(),LOWER,ANCHOR,WALK,256,s));
        ok(step(h,s,p).cell().filter(SUPPORT::equals).isPresent(),"dispatch selects support before door leaves");
        var m=h.r.worksites.mandate(WORKER).orElseThrow();ok(h.r.trips.trip(WORKER).isPresent(),"real route reserved to support workplace");
        h.arrive(h.r.trips.trip(WORKER).orElseThrow());ok(step(h,s,p).step().status()==CellWorkDriver.Status.BLOCKED,"logical arrival without body cannot build");
        bind(h,WORKER);for(int i=0;i<12&&!verified(h,SUPPORT);i++)step(h,s,p);
        ok(verified(h,SUPPORT)&&p.groups==0,"ordinary paid support built through crew commands");
        h.run(()->h.r.worksites.planRelease(m,s));s.duration=0;h.reject(()->h.r.worksites.planAssign(WORKER,TOWER,SECTION.id(),LOWER,ANCHOR,WALK,256,s));s.duration=3;
        ok(h.r.worksites.mandate(WORKER).isEmpty(),"zero-duration paid pair admission denied");
        for(int i=0;i<4&&h.r.worksites.mandate(WORKER).isEmpty();i++)step(h,s,p);
        var pair=h.r.worksites.mandate(WORKER).orElseThrow();ok(pair.cell().equals(LOWER),"dispatch selects lower as one grouped task");
        ok(List.of(SUPPORT,LOWER,UPPER).stream().allMatch(c->h.r.worksites.mandateAt(c).filter(pair::equals).isPresent()),"whole column reserved by one durable workplace");
        h.reject(()->h.r.worksites.planAssign(OTHER,TOWER,SECTION.id(),UPPER,ANCHOR,WALK,256,s));
        ok(h.r.buildAssignments.assign(OTHER,TOWER,SECTION.id(),UPPER,100).isEmpty()&&h.r.buildAssignments.assign(WORKER,TOWER,SECTION.id(),UPPER,100).isEmpty(),"no competing or same-worker independent upper lease");return pair;
    }
    private static void earn(BusinessEconomySuite.H h,Site s,InitialDoorConstructionCheck.PairPort p,WorksiteBook.Mandate m)throws Exception{
        h.world.unloaded.add(UPPER);step(h,s,p);ok(h.r.worksites.progress(m).orElseThrow().through()==-1,"unloaded companion prevents timed start");h.world.unloaded.clear();
        h.r.people.invalidateBodyObservation(WORKER);step(h,s,p);ok(h.r.worksites.progress(m).orElseThrow().through()==-1,"unconfirmed body prevents timed start");bind(h,WORKER);
        step(h,s,p);long start=h.now();ok(h.r.worksites.progress(m).orElseThrow().through()==start,"timed pair work starts only after body/site proof");
        h.advance(start+1);s.time=false;step(h,s,p);ok(h.r.worksites.progress(m).orElseThrow().earned()==0,"no elapsed-time-only credit");s.time=true;
        h.advance(start+3);step(h,s,p);ok(h.r.worksites.progress(m).orElseThrow().complete(),"configured paid duration earned");
    }
    private static void attempt(BusinessEconomySuite.H h,Site s,InitialDoorConstructionCheck.PairPort p)throws Exception{
        for(int i=0;i<8;i++){var r=step(h,s,p);if(r.step().reason().equals("GROUP_ATTEMPT_DURABLE"))return;}throw new AssertionError("paid group attempt did not progress");
    }
    private static void lifecycle(Path dir)throws Exception{
        var file=dir.resolve("journal");var cp=dir.resolve("checkpoint");Map<CellKey,String> blocks;WorksiteBook.Mandate m;CellGroup group;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){var s=new Site(h);var p=new InitialDoorConstructionCheck.PairPort(h.world);setup(h,s);m=support(h,s,p);earn(h,s,p,m);
            var t=h.r.buildAssignments.assign(WORKER,TOWER,SECTION.id(),LOWER,100).orElseThrow();ok(h.run(()->h.r.buildExecutor.planStep(t,p,ALLOW)).status()==CellWorkDriver.Status.BLOCKED,"raw build executor cannot bypass paid CrewWork");h.r.buildAssignments.release(t);
            attempt(h,s,p);group=p.last;ok(p.groups==0&&h.r.buildAssignments.builderFree(WORKER)&&group.epoch()==m.serial(),"attempt uses durable workplace epoch, transient lease released");
            h.r.people.invalidateBodyObservation(WORKER);ok(step(h,s,p).step().status()==CellWorkDriver.Status.BLOCKED&&p.groups==0,"body observation loss after ACK prevents effect");bind(h,WORKER);
            ok(step(h,s,p).step().reason().equals("GROUP_STALE_NO_WRITE")&&p.groups==0,"reconfirmed body cannot inherit old observation epoch");
            attempt(h,s,p);s.safe=false;ok(step(h,s,p).step().status()==CellWorkDriver.Status.BLOCKED&&p.groups==0,"site loss after ACK prevents effect");s.safe=true;
            h.world.unloaded.add(UPPER);ok(step(h,s,p).step().reason().equals("GROUP_LATE_WAIT_NO_WRITE")&&p.groups==0,"companion unload after ACK prevents effect");h.world.unloaded.clear();
            attempt(h,s,p);group=p.last;ok(step(h,s,p).step().reason().equals("GROUP_PHYSICAL_READBACK_CONFIRMED")&&p.groups==1&&p.halves==2,"fresh microstep lease under same paid mandate completes one paired effect");
            ok(!verified(h,LOWER)&&!verified(h,UPPER)&&p.ordinaryDoor==0,"no premature confirmation or half writes");
            blocks=Map.copyOf(h.world.blocks);}
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.worksites.mandateAt(UPPER).filter(m::equals).isPresent(),"journal restore reconstructs whole column reservation");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){h.world.blocks.putAll(blocks);var p=new InitialDoorConstructionCheck.PairPort(h.world);var s=new Site(h);
            ok(h.r.worksites.mandateAt(SUPPORT).filter(m::equals).isPresent()&&h.r.worksites.progress(m).orElseThrow().complete(),"checkpoint retains paid scope and earned time");
            ok(step(h,s,p).step().status()==CellWorkDriver.Status.BLOCKED,"restart does not invent body proof");bind(h,WORKER);p.confirm=false;ok(step(h,s,p).step().status()==CellWorkDriver.Status.BLOCKED,"restart requires fresh paired after-readback");p.confirm=true;
            ok(step(h,s,p).step().status()==CellWorkDriver.Status.VERIFIED&&verified(h,LOWER)&&verified(h,UPPER)&&p.groups==0,"verified pair receipt confirms both tasks after restart without duplicate effect");
            ok(h.r.worksites.mandateAt(UPPER).isPresent(),"completed pair keeps workplace until clearance");s.clear=false;step(h,s,p);ok(h.r.worksites.mandateAt(UPPER).isPresent(),"unsafe clearance keeps entire reservation");s.clear=true;step(h,s,p);ok(List.of(SUPPORT,LOWER,UPPER).stream().noneMatch(h.r.worksites::reservedCell),"whole reservation released after clearance");
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.builds.summary(SECTION.id()).allSpecifiedCellsVerified()&&r.worksites.activeCount()==0&&r.buildPayments.consumedPayment(SECTION.id(),TOWER).isPresent(),"replay preserves paid completion and release");}
    }
    private static void malformedEpoch(Path path)throws Exception{
        List<Transaction> frames;try(var journal=new FileJournal(path)){frames=journal.readAll();}
        var disk=new FoundationSuite.Disk();boolean changed=false;
        for(var tx:frames){
            var events=new ArrayList<>(tx.events());
            for(int i=0;i<events.size();i++){var e=events.get(i);if(!e.kind().equals("cell.group.attempt.v1")||!e.fields().get(6).equals(InitialDoorPlacement.COMMAND))continue;
                var f=new ArrayList<>(e.fields());f.set(5,Long.toString(Math.addExact(Long.parseLong(f.get(5)),1)));events.set(i,new Event(e.kind(),f));changed=true;break;}
            disk.frames.add(new Transaction(tx.sequence(),events));if(changed)break;
        }
        ok(changed,"captured actual paid attempt frame");boolean rejected=false;try(var r=new SimulationRoot(disk)){}catch(RuntimeException|java.io.IOException e){rejected=true;}
        ok(rejected,"replay rejects wrong paid workplace epoch");
    }
    public static void main(String[] args)throws Exception{var dir=Path.of(args[0]);Files.createDirectories(dir);lifecycle(dir);malformedEpoch(dir.resolve("journal"));System.out.println("PAID_DOOR_CREW_CHECKS="+checks);}
}
