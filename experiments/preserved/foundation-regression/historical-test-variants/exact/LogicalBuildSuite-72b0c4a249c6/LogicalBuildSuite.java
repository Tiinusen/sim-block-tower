package com.simblocktower.foundation;

import com.simblocktower.foundation.business.OfficeBook;
import com.simblocktower.foundation.business.CashTypes.RevenueProof;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.world.*;
import com.simblocktower.foundation.world.WorldMutationGateway.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Logical work and physical projection are distinct. No operational certification from fixtures. */
public final class LogicalBuildSuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(905,n);}
    private static TowerId tower(int t){return new TowerId(id(t));}
    private static Actor actor(int t){return new Actor(id(100+t),false);}
    private static UUID node(int t,int n){return id(10000+t*100+n);}
    private static UUID builder(int t){return id(98000+t);}
    private static CellKey cell(int t,int n){return new CellKey("world",t*32+n,65,1);}
    private static Section section(int t){return new Section(id(98100+t),tower(t),Kind.ROOM,Policy.STRICT,List.of(new Spec(cell(t,1),"stone",List.of()),new Spec(cell(t,2),"glass",List.of(cell(t,1)))));}
    private static final Set<Mode> WALK=Set.of(Mode.WALK);
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_LOGICAL_BUILD "+why);}
    private static final class Proof implements LogicalBuildBook.Proof{
        boolean work=true,rejoin=true;int workCalls,rejoinCalls;
        public boolean work(Person p,WorksiteBook.Mandate m,Task task,Cell baseline){workCalls++;return work;}
        public boolean rejoin(LogicalBuildBook.Receipt r,Task t,WorldCellsPort.Observation o){rejoinCalls++;return rejoin;}
    }
    private static final class Ports implements CrewOrders.Ports,WorksiteBook.SitePort{
        final BusinessEconomySuite.H h;Ports(BusinessEconomySuite.H h){this.h=h;}
        public Optional<UUID> applicant(CrewOrders.Order o){var b=builder(o.tower().equals(tower(1))?1:2);return h.r.people.require(b).job().type()==Employment.UNEMPLOYED?Optional.of(b):Optional.empty();}
        public boolean canRecruit(CrewOrders.Order o,Person p){return true;}
        public boolean safeReturn(CrewOrders.Order o,Person p){return true;}
        public boolean departed(CrewOrders.Order o,Person p){return true;}
        public Optional<UUID> candidate(Person p,Task task){return Optional.of(node(task.tower().equals(tower(1))?1:2,6));}
        public boolean clear(Person p,WorksiteBook.Mandate m){return true;}
    }
    private static void setup(BusinessEconomySuite.H h,int t)throws Exception{
        h.setup(t,4,64);h.run(()->h.r.people.planCreate(builder(t),"Worker",Depth.VISITOR,node(t,4)));var s=section(t);
        var order=new CrewOrders.Order(s.id(),s.tower(),actor(t).player(),h.r.towers.membership(actor(t).player()).orElseThrow().generation(),id(98200+t),1000,1,node(t,4));
        h.run(()->h.r.crewOrders.planPurchase(actor(t),order,s,(o,plan)->true));
        for(var spec:s.specs())h.run(()->h.r.world.planClaim(spec.cell(),s.tower(),"air",h.world));
    }
    private static SimulationDriver driver(BusinessEconomySuite.H h,Proof proof){var p=new Ports(h);return h.r.driver(new SimulationDriver.Ports(s->true,(a,b,c)->RevenueProof.UNKNOWN,(a,b)->true,(a,b)->true,h.world,1),WALK,256,null,0,new SimulationDriver.CrewPorts(h.world,(w,o)->CellWorkDriver.Access.ALLOW,(a,b)->true,(a,b)->true,1,1,100,p,p,1,proof,1));}
    private static void pump(SimulationDriver d,long target){long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);for(;;){var r=d.pump(target,100);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>limit)throw new AssertionError("driver "+r);Thread.yield();}}
    private static void rounds(BusinessEconomySuite.H h,SimulationDriver d,int n){for(int i=0;i<n;i++)pump(d,h.now()+1);}
    private static OfficeBook.Layout layout(int t){return new OfficeBook.Layout(id(98300+t),tower(t),section(t).id(),node(t,6));}
    private static void logicalAndPhysical(Path dir)throws Exception{
        Path file=dir.resolve("logical"),cp=dir.resolve("logical-cp");var proof=new Proof();Map<CellKey,String> world;long held;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h,1);setup(h,2);h.run(()->h.r.commissioning.planDeclare(com.simblocktower.foundation.business.RoomCommissioning.Intent.office(layout(1))));h.run(()->h.r.commissioning.planDeclare(com.simblocktower.foundation.business.RoomCommissioning.Intent.office(layout(2))));int base=h.world.writes;
            h.world.unloaded.addAll(List.of(cell(1,1),cell(1,2),cell(2,1),cell(2,2)));proof.work=false;var d=driver(h,proof);rounds(h,d,40);
            ok(h.r.logicalBuilds.activeCount()==0&&h.r.builds.summary(section(1).id()).pending()==2,"no logical progress from availability alone");
            proof.work=true;rounds(h,d,100);ok(h.r.logicalBuilds.activeCount()==4&&h.r.logicalBuilds.workFinished(section(1).id())&&h.r.logicalBuilds.workFinished(section(2).id()),"two ordered logical cells per tower");
            ok(h.world.writes==base&&h.r.builds.summary(section(1).id()).verified()==0,"zero physical writes or verified cells while unloaded");
            ok(h.r.people.require(builder(1)).job().type()==Employment.OUT_OF_TOWN&&h.r.people.require(builder(2)).job().type()==Employment.OUT_OF_TOWN,"crew logical return and departure do not wait for world projection");
            ok(h.r.crewOrders.activeCount()==2,"orders remain open until physical completion");
            h.reject(()->h.r.offices.planRegister(layout(1),s->true));ok(h.r.offices.office(layout(1).room()).isEmpty(),"no premature room registration");
            var task=h.r.builds.task(section(1).id(),cell(1,1)).orElseThrow();var op=task.work().operation();
            ok(h.run(()->h.r.world.planStage(new MutationIntent(op,tower(1),cell(1,1),0,"air","stone"))).code()!=Code.ACCEPTED,"raw gateway cannot borrow materialization mandate");
            var rec=h.r.logicalBuilds.receipt(section(1).id(),cell(1,1)).orElseThrow();held=rec.serial();
            h.world.unloaded.remove(cell(1,2));rounds(h,d,10);ok(h.world.writes==base,"dependent cell cannot project before prerequisite");
            world=new HashMap<>(h.world.blocks);
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.logicalBuilds.activeCount()==4&&r.crewOrders.activeCount()==2,"pending materialization and orders survive restart");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            h.world.blocks.putAll(world);h.world.unloaded.add(cell(1,2));proof.rejoin=false;var d=driver(h,proof);rounds(h,d,20);
            ok(h.world.writes==0&&h.r.logicalBuilds.activeCount()==4,"rejoin requires fresh full-volume proof");proof.rejoin=true;
            h.world.blocks.put(cell(1,1),"falling-sand");rounds(h,d,100);
            var blocked=h.r.logicalBuilds.receipt(section(1).id(),cell(1,1)).orElseThrow();ok(blocked.serial()==held&&blocked.conflict()&&h.r.world.cellState(cell(1,1)).orElseThrow().quarantined(),"unexpected ingress recorded as conflict, no adoption");
            ok(h.world.blocks.get(cell(1,1)).equals("falling-sand")&&h.r.builds.summary(section(1).id()).pending()==2&&h.world.writes==2,"foreign preserved, only independent tower materialized");
            ok(h.r.builds.summary(section(2).id()).allSpecifiedCellsVerified()&&h.r.crewOrders.view(section(2).id()).orElseThrow().closed(),"independent tower verified and closed after materialization");
            ok(h.r.offices.office(layout(2).room()).isPresent()&&h.r.commissioning.activeCount()==1,"autonomous room commission only after physical materialization");h.reject(()->h.r.offices.planRegister(layout(1),s->true));
            h.world.unloaded.clear();rounds(h,d,20);ok(h.world.writes==2&&h.r.logicalBuilds.activeCount()==2,"conflict and dependent cell remain local");
            ok(d.projectionMetrics().verified()==2,"exactly two physical receipts");
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.logicalBuilds.receipt(section(1).id(),cell(1,1)).orElseThrow().conflict()&&r.logicalBuilds.activeCount()==2&&r.offices.office(layout(2).room()).isPresent(),"conflict and independent commission persist");}
        pass("logical work with unavailable worlds, dependency order, no operational commission, full rejoin proof, foreign ingress quarantine, unrelated tower completion and checkpoint");
    }
    private static void materializeOnce(Path dir)throws Exception{
        Path file=dir.resolve("once"),cp=dir.resolve("once-cp");var proof=new Proof();Map<CellKey,String> world;long serial;OperationId op;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){setup(h,1);h.world.unloaded.addAll(List.of(cell(1,1),cell(1,2)));var d=driver(h,proof);rounds(h,d,70);
            serial=h.r.logicalBuilds.receipt(section(1).id(),cell(1,1)).orElseThrow().serial();op=h.r.builds.task(section(1).id(),cell(1,1)).orElseThrow().work().operation();h.world.unloaded.clear();
            int before=h.world.writes;h.run(()->h.r.logicalBuilds.planProject(serial,h.world,proof));h.run(()->h.r.logicalBuilds.planProject(serial,h.world,proof));
            ok(h.r.world.operation(op).orElseThrow().phase()==Phase.ATTEMPTED,"durable pre-write marker");
            var calls=new int[]{0};var denyAtWrite=new LogicalBuildBook.Proof(){public boolean work(Person p,WorksiteBook.Mandate m,Task t,Cell c){return true;}public boolean rejoin(LogicalBuildBook.Receipt r,Task t,WorldCellsPort.Observation o){return ++calls[0]<=2;}};
            h.run(()->h.r.logicalBuilds.planProject(serial,h.world,denyAtWrite));ok(h.world.writes==before&&h.r.world.operation(op).orElseThrow().phase()==Phase.PREPARED,"rejoin proof lost before compareWrite");
            h.run(()->h.r.logicalBuilds.planProject(serial,h.world,proof));h.run(()->h.r.logicalBuilds.planProject(serial,h.world,proof));ok(h.world.writes==before+1&&h.r.world.operation(op).orElseThrow().phase()==Phase.VERIFIED,"physical readback durable, domain still pending");
            ok(h.r.builds.summary(section(1).id()).verified()==0,"physical receipt distinct from build confirmation");world=new HashMap<>(h.world.blocks);
        }
        try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){h.world.blocks.putAll(world);var d=driver(h,proof);rounds(h,d,80);
            ok(h.r.builds.summary(section(1).id()).allSpecifiedCellsVerified()&&h.r.logicalBuilds.activeCount()==0&&h.world.writes==1,"only dependent cell needs physical write, old receipt completes without rewrite");
            ok(h.run(()->h.r.logicalBuilds.planProject(serial,h.world,proof)).status()==CellWorkDriver.Status.BLOCKED,"retired serial never projects again");
            h.world.blocks.put(cell(1,1),"player-edit");rounds(h,d,20);ok(h.world.blocks.get(cell(1,1)).equals("player-edit")&&h.world.writes==1,"no replay after legitimate later edit");
        }
        pass("pre-write proof recheck, durable physical receipt checkpoint, exactly-once projection and no replay after later edit");
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-logical-build-");try{logicalAndPhysical(dir);materializeOnce(dir);}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("LOGICAL_BUILD_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());}
}
