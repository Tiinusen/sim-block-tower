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
        boolean work=true,rejoin=true,restored=false;int workCalls,rejoinCalls;
        public boolean work(Person p,WorksiteBook.Mandate m,Task task,Cell baseline){workCalls++;return work;}
        public boolean rejoin(LogicalBuildBook.Receipt r,Task t,WorldCellsPort.Observation o){rejoinCalls++;return rejoin;}
        public boolean restored(LogicalBuildBook.Receipt r,Task t,WorldCellsPort.Observation o){return restored;}
    }
    private static class Ports implements CrewOrders.Ports,WorksiteBook.SitePort{
        final BusinessEconomySuite.H h;Ports(BusinessEconomySuite.H h){this.h=h;}
        public Optional<UUID> applicant(CrewOrders.Order o){var b=builder(o.tower().equals(tower(1))?1:2);return h.r.people.require(b).job().type()==Employment.UNEMPLOYED?Optional.of(b):Optional.empty();}
        public boolean canRecruit(CrewOrders.Order o,Person p){return true;}
        public boolean safeReturn(CrewOrders.Order o,Person p){return true;}
        public boolean departed(CrewOrders.Order o,Person p){return true;}
        public Optional<UUID> candidate(Person p,Task task){return Optional.of(node(task.tower().equals(tower(1))?1:2,6));}
        public boolean clear(Person p,WorksiteBook.Mandate m){return true;}
    }
    private static void setup(BusinessEconomySuite.H h,int t)throws Exception{setup(h,t,false);}
    private static void setup(BusinessEconomySuite.H h,int t,boolean paid)throws Exception{
        h.setup(t,4,64);h.run(()->h.r.people.planCreate(builder(t),"Worker",Depth.VISITOR,node(t,4)));var s=section(t);
        var order=new CrewOrders.Order(s.id(),s.tower(),actor(t).player(),h.r.towers.membership(actor(t).player()).orElseThrow().generation(),id(98200+t),1000,1,node(t,4));
        if(paid){var q=new BuildPayments.Quote(order,s,cell(t,7),new com.simblocktower.foundation.economy.TreasuryRecord.Coins(1,0),"paid-work-test");
            h.run(()->h.r.buildPayments.planQuote(actor(t),q,x->true));h.run(()->h.r.buildPayments.planArm(actor(t),order.payment(),x->true));
            h.run(()->h.r.buildPayments.planObserve(order.payment(),x->BuildPayments.Outcome.EXCLUSIVE_DEBIT));h.run(()->h.r.buildPayments.planConsume(order.payment()));
        }else h.run(()->h.r.crewOrders.planPurchase(actor(t),order,s,(o,plan)->true));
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
    private static void recoverProjection(Path dir,int mode)throws Exception{
        Path file=dir.resolve("recover-"+mode),cp=dir.resolve("recover-cp-"+mode);var proof=new Proof();Map<CellKey,String> world;long serial;OperationId old;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h,1);h.world.unloaded.addAll(List.of(cell(1,1),cell(1,2)));rounds(h,driver(h,proof),80);h.world.unloaded.clear();
            var task=h.r.builds.task(section(1).id(),cell(1,1)).orElseThrow();old=task.work().operation();serial=h.r.logicalBuilds.receipt(section(1).id(),cell(1,1)).orElseThrow().serial();
            if(mode>0){for(int i=0;i<2;i++)h.run(()->h.r.logicalBuilds.planProject(serial,h.world,proof));ok(h.r.world.operation(old).orElseThrow().phase()==Phase.ATTEMPTED,"old prepared operation");}
            if(mode==2){h.run(()->h.r.logicalBuilds.planProject(serial,h.world,proof));ok(h.r.world.operation(old).orElseThrow().phase()==Phase.VERIFIED,"old verified receipt");}
            int writes=h.world.writes;h.world.blocks.put(cell(1,1),"falling-sand");for(int i=0;i<3;i++)h.run(()->h.r.logicalBuilds.planProject(serial,h.world,proof));
            ok(h.r.logicalBuilds.receipt(section(1).id(),cell(1,1)).orElseThrow().conflict(),"foreign conflict");
            proof.restored=true;h.run(()->h.r.logicalBuilds.planProject(serial,h.world,proof));ok(h.world.blocks.get(cell(1,1)).equals("falling-sand"),"foreign never adopted or written");
            proof.restored=false;h.world.blocks.put(cell(1,1),mode==2?"stone":"air");h.run(()->h.r.logicalBuilds.planProject(serial,h.world,proof));ok(h.r.logicalBuilds.receipt(section(1).id(),cell(1,1)).orElseThrow().conflict(),"explicit restoration proof required");
            proof.restored=true;for(int i=0;i<2;i++)h.run(()->h.r.logicalBuilds.planProject(serial,h.world,proof));
            var rebased=h.r.logicalBuilds.receipt(section(1).id(),cell(1,1)).orElseThrow();var newTask=h.r.builds.task(section(1).id(),cell(1,1)).orElseThrow();
            ok(!rebased.conflict()&&rebased.serial()==serial&&rebased.builder().equals(builder(1)),"same logical obligation rebased");
            ok(newTask.work().operation().equals(old)==(mode==0)&&h.world.writes==writes,"new attempt only for prior operation and no reconciliation write");
            if(mode>0)ok(h.r.world.operation(old).orElseThrow().phase()==(mode==2?Phase.VERIFIED:Phase.QUARANTINED),"terminal operation retained");
            world=new HashMap<>(h.world.blocks);
        }
        try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){h.world.blocks.putAll(world);rounds(h,driver(h,proof),100);
            ok(h.r.logicalBuilds.activeCount()==0&&h.r.builds.summary(section(1).id()).allSpecifiedCellsVerified(),"both cells complete after restart");
            ok(h.world.writes==(mode==2?1:2)&&h.r.crewOrders.view(section(1).id()).orElseThrow().closed()&&h.r.people.require(builder(1)).job().type()==Employment.OUT_OF_TOWN,"no duplicate writes or crew recruitment");
        }
        pass("restored logical baseline mode="+mode+", original receipt, no foreign adoption, checkpoint and exactly-once projection");
    }
    private static void timedOffscreen(Path dir)throws Exception{
        try(var h=new BusinessEconomySuite.H(new FileJournal(dir.resolve("timed-offscreen")))){
            setup(h,1);var proof=new Proof();var grant=new long[]{0};var p=new Ports(h){
                public long workTicks(Person a,Task task){return 4;}
                public long worked(Person a,WorksiteBook.Mandate m,Task task,long after,long through){return Math.min(grant[0],through-after);}
            };
            int writes=h.world.writes;h.world.unloaded.addAll(List.of(cell(1,1),cell(1,2)));var d=h.r.driver(new SimulationDriver.Ports(s->true,(a,b,c)->RevenueProof.UNKNOWN,(a,b)->true,(a,b)->true,h.world,1),WALK,256,null,0,new SimulationDriver.CrewPorts(h.world,(w,o)->CellWorkDriver.Access.ALLOW,(a,b)->true,(a,b)->true,1,1,100,p,p,1,proof,1));
            rounds(h,d,30);var m=h.r.worksites.mandate(builder(1)).orElseThrow();ok(h.r.worksites.progress(m).orElseThrow().earned()==0,"offscreen time does not imply work");
            ok(h.run(()->h.r.logicalBuilds.planWork(m,h.world,proof)).status()==CellWorkDriver.Status.BLOCKED,"raw logical command cannot bypass work gate");
            grant[0]=1;rounds(h,d,2);ok(h.r.logicalBuilds.activeCount()==0&&h.r.worksites.progress(m).orElseThrow().earned()>0,"partial offscreen work not completion");
            rounds(h,d,80);ok(h.r.logicalBuilds.activeCount()==2&&h.r.builds.summary(section(1).id()).verified()==0&&h.world.writes==writes,"timed logical dependencies without physical completion");
            h.world.unloaded.clear();rounds(h,d,60);ok(h.r.builds.summary(section(1).id()).verified()==2&&h.world.writes==writes+2,"physical projection uses earned logical work without second work charge");
        }
        pass("timed offscreen work, direct bypass denied, dependency and exact materialization");
    }
    /** Ledger provenance only: the debit and authorized work observations remain fixture ports.
     * Prove that a paid timed receipt survives release/replay, and never manufacture it from legacy work. */
    private static void paidProvenance(Path dir)throws Exception{
        Path f=dir.resolve("paid-timed"),cp=dir.resolve("paid-timed-cp");var proof=new Proof();Map<CellKey,String> blocks;Map<CellKey,LogicalBuildBook.Receipt> originals=new HashMap<>();
        try(var h=new BusinessEconomySuite.H(new FileJournal(f))){setup(h,1,true);setup(h,2,false);int initialWrites=h.world.writes;
            var s=section(1);var c=cell(1,1);var payment=id(98201);
            ok(h.r.buildPayments.consumedPayment(s.id(),s.tower()).orElseThrow().equals(payment)&&h.r.buildPayments.consumedPayment(section(2).id(),tower(2)).isEmpty(),"exact consumed order, not legacy purchase");
            h.reject(()->Transition.of(true,Event.of("logical.build.v2",1,s.id(),c.dimension(),c.x(),c.y(),c.z(),s.tower().value(),builder(1),1,1,0,"air",false,payment,4,4)));
            h.reject(()->Transition.of(true,Event.of("logical.build.v2",1,s.id(),c.dimension(),c.x(),c.y(),c.z(),s.tower().value(),builder(1),1,1,0,"air",false,payment,4,4,99)));
            var p=new Ports(h){public long workTicks(Person a,Task task){return 4;}public long worked(Person a,WorksiteBook.Mandate m,Task task,long after,long through){return through-after;}};
            h.world.unloaded.addAll(List.of(cell(1,1),cell(1,2),cell(2,1),cell(2,2)));
            var d=h.r.driver(new SimulationDriver.Ports(sx->false,(a,b,cx)->RevenueProof.UNKNOWN,(a,b)->true,(a,b)->true,h.world,2),WALK,256,null,0,new SimulationDriver.CrewPorts(h.world,(w,o)->CellWorkDriver.Access.ALLOW,(a,b)->true,(a,b)->true,2,2,100,p,p,2,proof,2));
            rounds(h,d,120);ok(h.r.logicalBuilds.activeCount()==4,"both paid and legacy complete ordinary logical work");
            ok(h.r.worksites.activeCount()==0,"worksite credit reclaimed");
            for(var spec:s.specs()){var t=h.r.builds.task(s.id(),spec.cell()).orElseThrow();var r=h.r.logicalBuilds.paidTimedReceipt(t).orElseThrow();ok(r.paidWork().payment().equals(payment)&&r.paidWork().required()==4&&r.paidWork().through()>=4,"paid evidence retained after mandate release");originals.put(spec.cell(),r);}
            for(var spec:section(2).specs()){var t=h.r.builds.task(section(2).id(),spec.cell()).orElseThrow();ok(h.r.logicalBuilds.unmaterializedReceipt(t).isPresent()&&h.r.logicalBuilds.paidTimedReceipt(t).isEmpty(),"timed work without consumed payment not upgraded");}
            blocks=Map.copyOf(h.world.blocks);ok(h.world.writes==initialWrites,"no new physical effect");
        }
        try(var r=new SimulationRoot(new FileJournal(f))){for(var e:originals.entrySet())ok(r.logicalBuilds.paidTimedReceipt(r.builds.task(section(1).id(),e.getKey()).orElseThrow()).orElseThrow().equals(e.getValue()),"full journal proof replay");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){h.world.blocks.putAll(blocks);for(var e:originals.entrySet())ok(h.r.logicalBuilds.paidTimedReceipt(h.r.builds.task(section(1).id(),e.getKey()).orElseThrow()).orElseThrow().equals(e.getValue()),"checkpoint proof replay");rounds(h,driver(h,proof),80);ok(h.r.logicalBuilds.activeCount()==0&&h.world.writes==4,"same four original effects close once");}
        try(var h=new BusinessEconomySuite.H(new FileJournal(dir.resolve("paid-untimed")))){setup(h,1,true);h.world.unloaded.addAll(List.of(cell(1,1),cell(1,2)));rounds(h,driver(h,proof),80);for(var spec:section(1).specs()){var t=h.r.builds.task(section(1).id(),spec.cell()).orElseThrow();ok(h.r.logicalBuilds.unmaterializedReceipt(t).isPresent()&&h.r.logicalBuilds.paidTimedReceipt(t).isEmpty(),"paid untimed work is not upgraded");}}
        pass("paid and timed provenance after mandate release, forged receipt refusal, replay/checkpoint and original projection; fixture custody only");
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-logical-build-");try{logicalAndPhysical(dir);materializeOnce(dir);timedOffscreen(dir);paidProvenance(dir);for(int mode=0;mode<3;mode++)recoverProjection(dir,mode);}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("LOGICAL_BUILD_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());}
}
