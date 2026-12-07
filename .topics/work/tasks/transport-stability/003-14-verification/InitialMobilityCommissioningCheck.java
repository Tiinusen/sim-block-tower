package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.TreasuryRecord.Coins;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.world.*;
import com.simblocktower.foundation.world.WorldCellsPort.*;
import java.nio.file.*;
import java.util.*;

/** Actual existing owner commands, payment receipts, paid crew, worksite, gateway,
 * and initial commissioning sequence. Synthetic tender, reception, body, worksite and
 * physical ports are NOT a native product-start or payment/crew acceptance witness. */
public final class InitialMobilityCommissioningCheck {
    private static UUID id(long n){return new UUID(2031,n);}
    private static final TowerId TOWER=new TowerId(id(1));
    private static final Actor ADMIN=new Actor(id(2),false),HOST=new Actor(id(3),true);
    private static final UUID SERVICE=id(4),RECEPTION=id(104);
    private static final String ARGS=SERVICE+" 40 0 Z_POS 65 70 75 2 1 100";
    private static final InitialMobilityPlan PLAN=InitialMobilityPlan.parse(TOWER,ARGS);
    private static final Set<Mode> WALK=Set.of(Mode.WALK);
    private static final CellWorkDriver.AccessPort ALLOW=(w,o)->CellWorkDriver.Access.ALLOW;
    private static final BodyPort BODY=new BodyPort(){public boolean uniqueBodyAt(Person p,UUID e,long g,Node n){return true;}public boolean uniqueCurrentBody(Person p,UUID e,long g){return true;}public boolean safeToUnbind(Person p){return true;}public boolean safeToSpawn(Person p,Node a){return true;}};
    private static int checks;
    private static void ok(boolean b,String why){if(!b)throw new AssertionError(why);checks++;System.out.println("PASS "+why);}
    private static CellKey c(int x,int y,int z){return new CellKey("minecraft:overworld",x,y,z);}
    private static void geometry(){
        ok(PLAN.equals(InitialMobilityPlan.parse(TOWER,ARGS)),"deterministic exact declaration");
        ok(PLAN.cells().size()==1158&&PLAN.rooms().size()==3&&PLAN.lifts().size()==6,"780 shaft plus 378 station cells and six directed lift legs");
        for(var axis:Axis.values()){
            var p=InitialMobilityPlan.derive(TOWER,SERVICE,40,0,axis,List.of(65,70,75),21,1,100);
            ok(p.cells().size()==1158&&p.sections().stream().mapToInt(s->s.specs().size()).sum()==1158,"exact non-overlapping plan "+axis);
            for(var room:p.rooms())for(var foot:CabinGeometry.dockFeet(p.shaft().service(),p.shaft().layout(),room.station().id(),true))for(boolean exiting:List.of(false,true))if(!room.through().contains(CabinGeometry.doorApproach(p.shaft().layout(),foot,exiting)))throw new AssertionError("missing door approach "+axis);
        }
        for(var invalid:List.of(ARGS+" extra",ARGS.replace("65 70 75","65 69 75"),ARGS.replace(" 2 1 100"," 22 1 100"),ARGS.replace("Z_POS","INVALID"))){boolean denied=false;try{InitialMobilityPlan.parse(TOWER,invalid);}catch(IllegalArgumentException e){denied=true;}ok(denied,"invalid declaration rejected");}
    }
    private static void setup(BusinessEconomySuite.H h)throws Exception{
        h.run(()->h.r.towers.planIssue(HOST,TOWER.value(),ADMIN.player()));
        h.run(()->h.r.towers.planPlace(ADMIN,TOWER.value(),0,"fixture",new Placement(c(40,64,0),Facing.NORTH,new Template(24,24,5,10),new HeightLimits(-64,320))));
        h.run(()->h.r.towers.planStart(HOST,0));h.run(()->h.r.floors.planRegister(TOWER,1));h.run(()->h.r.floors.planRegister(TOWER,2));
        var nodes=new ArrayList<UUID>();for(int i=0;i<6;i++){int n=i;var node=new Node(id(100+n),TOWER,c(50+n,65,1),NodeKind.INTERIOR);h.run(()->h.r.routes.planNode(node));nodes.add(node.id());}
        var rec=new Section(id(110),TOWER,Kind.RECEPTION,Policy.STRICT,List.of(new Spec(c(50,64,1),"stone",List.of())));
        h.run(()->h.r.builds.planRegister(rec));h.finish(rec);h.run(()->h.r.reception.planRegister(new ReceptionBook.Layout(TOWER,rec.id(),nodes.subList(0,4),RECEPTION,nodes.getLast()),s->h.r.builds.physicallyCurrent(s.id(),h.world)));
    }
    private static final class Site implements CrewOrders.Ports,WorksiteBook.SitePort,CrewWork.WorksitePort{
        final UUID worker;Site(UUID worker){this.worker=worker;}
        public Optional<UUID> applicant(CrewOrders.Order o){return Optional.of(worker);}
        public boolean canRecruit(CrewOrders.Order o,Person p){return true;}
        public boolean safeReturn(CrewOrders.Order o,Person p){return true;}
        public boolean departed(CrewOrders.Order o,Person p){return true;}
        public Optional<UUID> candidate(Person p,Task task){return Optional.of(RECEPTION);}
        public boolean clear(Person p,WorksiteBook.Mandate m){return true;}
        public long workTicks(Person p,Task task){return task.spec().target().startsWith("lift-door:")?1:0;}
        public long worked(Person p,WorksiteBook.Mandate m,Task task,long after,long through){return through-after;}
        public boolean safeWorksite(Person p,BuildAssignments.Token t){return p.anchor().equals(RECEPTION);}
    }
    private static boolean verified(BusinessEconomySuite.H h,Section section,CellKey cell){return h.r.builds.task(section.id(),cell).orElseThrow().state()==State.VERIFIED;}
    private static void quote(BusinessEconomySuite.H h,Section s,long n)throws Exception{
        var tender=new Coins(10,0);var payment=id(1000+n);var order=new CrewOrders.Order(s.id(),TOWER,ADMIN.player(),h.r.towers.membership(ADMIN.player()).orElseThrow().generation(),payment,tender.value(),1,RECEPTION);
        var q=new BuildPayments.Quote(order,s,c(55,65,1),tender,"fixture-price-v1");
        h.run(()->h.r.buildPayments.planQuote(ADMIN,q,x->true));h.run(()->h.r.buildPayments.planArm(ADMIN,payment,x->true));h.run(()->h.r.buildPayments.planObserve(payment,x->BuildPayments.Outcome.EXCLUSIVE_DEBIT));h.run(()->h.r.buildPayments.planConsume(payment));
    }
    private static void build(BusinessEconomySuite.H h,Section s,InitialDoorConstructionCheck.PairPort port,long n)throws Exception{
        var worker=id(2000+n);var site=new Site(worker);h.run(()->h.r.people.planCreate(worker,"Paid crew",Depth.VISITOR,RECEPTION));
        if(!h.run(()->h.r.crewOrders.planStep(s.id(),site,WALK,256)).progressed())throw new AssertionError("crew recruitment");
        var p=h.r.people.require(worker);var reserved=h.run(()->h.r.people.planReserveBody(worker,p.revision(),id(3000+n),BODY));h.run(()->h.r.people.planConfirmBody(worker,reserved.body().generation(),reserved.body().entity(),BODY));
        for(var spec:s.specs()){
            var cell=spec.cell();if(verified(h,s,cell))continue;
            var mandate=h.run(()->h.r.worksites.planAssign(worker,TOWER,s.id(),cell,RECEPTION,WALK,256,site));
            for(int i=0;i<20&&!verified(h,s,cell);i++){
                var result=h.run(()->h.r.crewDispatch.planRoutedStep(worker,TOWER,128,1000,port,ALLOW,site,(person,task)->true,site,WALK,256));
                if(result.step().reason().equals("WORK_TIME_STARTED"))h.advance(h.now()+1);
                if(i==19)throw new AssertionError("paid construction wait "+cell+" "+result);
            }
            if(!h.run(()->h.r.worksites.planRelease(mandate,site)))throw new AssertionError("worksite release");
        }
        var body=h.r.people.require(worker).body();h.run(()->h.r.people.planUnbind(worker,body.generation(),BODY));
        for(int i=0;i<3&&!h.r.crewOrders.view(s.id()).orElseThrow().closed();i++)h.run(()->h.r.crewOrders.planStep(s.id(),site,WALK,256));
        if(!h.r.crewOrders.view(s.id()).orElseThrow().closed()||!h.r.builds.verifiedOwnershipCurrent(s.id()))throw new AssertionError("paid section not closed/current");
    }
    private static InitialMobilityCommissioning.Step step(BusinessEconomySuite.H h,InitialMobilityCommissioning x,UUID actor,boolean clear)throws Exception{return h.run(()->x.planStep(actor,h.world,p->clear));}
    private static void negative()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            var x=new InitialMobilityCommissioning(h.r,PLAN);long seq=h.r.sequence();ok(step(h,x,ADMIN.player(),true).state()==InitialMobilityCommissioning.State.REFUSED&&h.r.sequence()==seq,"empty world never starts or writes");
            setup(h);seq=h.r.sequence();ok(step(h,x,HOST.player(),true).state()==InitialMobilityCommissioning.State.REFUSED&&h.r.sequence()==seq,"host not automatically tower administrator");
            ok(step(h,x,ADMIN.player(),true).reason().equals("EXACT_PAID_CLOSED_SECTIONS_REQUIRED")&&h.r.sequence()==seq,"administrator alone cannot admit unpaid construction");
            var s=PLAN.rooms().getFirst().section();h.run(()->h.r.builds.planRegister(s));ok(!x.paidSection(s),"direct trusted build registration cannot masquerade as paid order");
            var r=PLAN.rooms().getLast();h.run(()->h.r.routes.planNode(new Node(r.station().id(),TOWER,c(55,75,1),NodeKind.INTERIOR)));seq=h.r.sequence();ok(step(h,x,ADMIN.player(),true).reason().equals("EXISTING_DECLARATION_CHANGED")&&h.r.sequence()==seq,"conflict detected before other commands");
        }
    }
    private static void buildAll(Path dir)throws Exception{
        var disk=new FoundationSuite.Disk();var cp=dir.resolve("built");Map<CellKey,String> blocks;
        try(var h=new BusinessEconomySuite.H(disk)){
            setup(h);var x=new InitialMobilityCommissioning(h.r,PLAN);var port=new InitialDoorConstructionCheck.PairPort(h.world);long n=0;
            for(var s:PLAN.sections()){
                quote(h,s,n);if(n==0){ok(!x.paidSection(s),"consumed payment alone cannot qualify open crew order");}
                build(h,s,port,n++);
                System.out.println("BUILT_SECTION "+n+"/"+PLAN.sections().size());
            }
            ok(PLAN.sections().stream().allMatch(x::paidSection)&&port.groups==6&&port.halves==12&&port.ordinaryDoor==0,"all exact sections paid and completed through existing crew, six grouped doors");
            ok(h.r.crewOrders.activeCount()==0&&h.r.worksites.activeCount()==0&&h.r.lifts.serviceCount()==0,"all paid obligations drained before commissioning");
            blocks=Map.copyOf(h.world.blocks);
        }
        try(var r=new SimulationRoot(disk)){r.exportCheckpoint(cp);}
        var partial=dir.resolve("partial");
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            h.world.blocks.putAll(blocks);var x=new InitialMobilityCommissioning(h.r,PLAN);long seq=h.r.sequence();var foot=PLAN.rooms().getFirst().station().anchor();h.world.unloaded.add(foot);
            ok(step(h,x,ADMIN.player(),true).state()==InitialMobilityCommissioning.State.WAIT&&h.r.sequence()==seq,"loaded readback required before first route");h.world.unloaded.clear();
            for(int i=0;i<8;i++){var r=step(h,x,ADMIN.player(),true);if(r.state()!=InitialMobilityCommissioning.State.PROGRESS)throw new AssertionError(r);}
            ok(h.r.lifts.serviceCount()==0&&CanonicalMobilityScope.select(h.r,h.world).isEmpty(),"partial station route/commission journal cannot activate ordinary runtime");
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){r.exportCheckpoint(partial);}
        var registered=dir.resolve("registered");
        try(var h=new BusinessEconomySuite.H(new FileJournal(partial))){
            h.world.blocks.putAll(blocks);var x=new InitialMobilityCommissioning(h.r,PLAN);boolean reached=false;
            for(int i=0;i<24;i++){
                var r=step(h,x,ADMIN.player(),false);
                if(r.reason().equals("SHAFT_BODY_OR_BLOCK_ENTITY")){reached=true;break;}
                if(r.state()!=InitialMobilityCommissioning.State.PROGRESS)throw new AssertionError("resume "+r);
            }
            ok(reached&&h.r.lifts.serviceCount()==0,"all rooms commissioned after restart but independent shaft clearance denies registration");
            ok(step(h,x,ADMIN.player(),true).reason().equals("SHAFT_REGISTERED")&&!h.r.lifts.reconciled(SERVICE),"same initial commissioning registers actual Fleet transfer");
            ok(CanonicalMobilityScope.select(h.r,h.world).isEmpty()&&h.r.lifts.stationAccess(SERVICE).isEmpty(),"shaft alone does not attach ordinary runtime");
            for(int i=0;i<3;i++)ok(step(h,x,ADMIN.player(),true).reason().equals("LIFT_ROUTE_REGISTERED"),"lift route staged before station commit "+i);

        }
        try(var r=new SimulationRoot(new FileJournal(partial))){r.exportCheckpoint(registered);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(registered))){
            h.world.blocks.putAll(blocks);var x=new InitialMobilityCommissioning(h.r,PLAN);long seq=h.r.sequence();var foot=PLAN.rooms().getLast().station().anchor();h.world.blocks.put(foot,"stone");ok(step(h,x,ADMIN.player(),true).state()==InitialMobilityCommissioning.State.WAIT&&h.r.sequence()==seq,"changed station physical state pauses partial resume");h.world.blocks.put(foot,"air");
            for(int i=0;i<4;i++){var r=step(h,x,ADMIN.player(),true);ok(r.state()==InitialMobilityCommissioning.State.PROGRESS,"remaining route/profile commit "+r.reason());}
            ok(PLAN.lifts().stream().allMatch(e->h.r.routes.edge(e.id()).filter(e::equals).isPresent()),"all six directed lift routes before ordinary profile selection");
            ok(step(h,x,ADMIN.player(),true).state()==InitialMobilityCommissioning.State.COMPLETE&&h.r.sequence()==seq+4,"completion is derived idempotently; no extra owner/cursor");
            ok(CanonicalMobilityScope.select(h.r,h.world).isPresent()&&!h.r.lifts.reconciled(SERVICE)&&h.world.writes==0,"ordinary scope ready for live attachment, no physical write or movement granted during commissioning");

        }
        try(var r=new SimulationRoot(new FileJournal(registered))){r.exportCheckpoint(dir.resolve("complete"));}
        try(var h=new BusinessEconomySuite.H(new FileJournal(dir.resolve("complete")))){var x=new InitialMobilityCommissioning(h.r,PLAN);long seq=h.r.sequence();ok(CanonicalMobilityScope.select(h.r,h.world).isPresent()&&step(h,x,ADMIN.player(),true).state()==InitialMobilityCommissioning.State.WAIT&&h.r.sequence()==seq,"checkpoint is logical scope, no new physical proof");h.world.blocks.putAll(blocks);ok(step(h,x,ADMIN.player(),true).state()==InitialMobilityCommissioning.State.COMPLETE&&h.r.sequence()==seq,"exact completed declaration retries without mutation");}
    }
    public static void main(String[] args)throws Exception{geometry();negative();var d=Path.of(args[0]);Files.createDirectories(d);buildAll(d);System.out.println("INITIAL_MOBILITY_COMMISSIONING_CHECKS="+checks);}
}
