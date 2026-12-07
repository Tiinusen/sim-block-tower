package com.simblocktower.foundation;

import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.InitialShaftGeometry.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.world.*;
import java.nio.file.*;
import java.util.*;

/** Actual durable owners and lane, synthetic physical input and gateway baselines.
 * Fixture-owned cells are not a production construction or transfer mechanism. */
public final class InitialShaftCheck {
    private static UUID id(long n){return new UUID(2028,n);}
    private static final TowerId TOWER=new TowerId(id(1));
    private static final UUID FIRST=id(10),SECOND=id(11),SERVICE=id(2),CAR=id(3);
    private static final Layout LAYOUT=new Layout("world",40,0,Axis.Z_POS,4,5,VerticalReference.STANDING_FEET);
    private static final CabinGeometry.Palette PALETTE=new CabinGeometry.Palette("iron","iron","glass");
    private static final Service SPEC=new Service(SERVICE,TOWER,Profile.STANDARD,2,1,100,List.of(new Station(FIRST,65),new Station(SECOND,70)));
    private static final Proposal PROPOSAL=new Proposal(SPEC,LAYOUT,CAR,FIRST,PALETTE);
    private static final CellKey MOVING=c(41,65,0),WALL=c(40,65,0),FRONT=c(41,68,12),UPPER=c(41,70,12),DECK=c(41,64,8),SUPPORT=c(41,64,12);
    private static int checks;
    private static CellKey c(int x,int y,int z){return new CellKey("world",x,y,z);}
    private static void ok(boolean b,String why){if(!b)throw new AssertionError(why);checks++;System.out.println("PASS "+why);}
    private static void setup(BusinessEconomySuite.H h)throws Exception{
        var host=new Actor(id(0),true);var member=new Actor(id(4),false);
        h.run(()->h.r.towers.planIssue(host,TOWER.value(),member.player()));
        h.run(()->h.r.towers.planPlace(member,TOWER.value(),0,"fixture",new Placement(c(40,64,0),Facing.NORTH,new Template(24,24,5,10),new HeightLimits(-64,320))));
        h.run(()->h.r.towers.planStart(host,0));h.run(()->h.r.floors.planRegister(TOWER,1));
        h.run(()->h.r.routes.planNode(new Node(FIRST,TOWER,c(42,65,13),NodeKind.INTERIOR)));
        h.run(()->h.r.routes.planNode(new Node(SECOND,TOWER,c(42,70,13),NodeKind.INTERIOR)));
    }
    private static void claim(BusinessEconomySuite.H h,Plan plan,CellKey foreign)throws Exception{
        var cells=new ArrayList<>(plan.cells());
        for(int i=0;i<cells.size();i+=64){var part=cells.subList(i,Math.min(i+64,cells.size()));
            h.run(()->{var events=new ArrayList<Event>();for(var cell:part){var state=plan.supports().contains(cell)?"stone":plan.exact().get(cell);h.world.blocks.put(cell,state);
                var t=h.r.world.planClaim(cell,cell.equals(foreign)?new TowerId(id(999)):TOWER,state,h.world);
                if(t.value().code()!=WorldMutationGateway.Code.ACCEPTED)throw new AssertionError(t.value());events.addAll(t.events());}
                return Transition.of(true,events);});
        }
    }
    private static InitialShaftCommissioning.Status inspect(InitialShaftCommissioning x,WorldCellsPort w){return x.inspect(PROPOSAL,w,p->true).status();}
    private static void geometry(){
        var p=InitialShaftGeometry.derive(PROPOSAL);
        ok(p.cells().size()==520&&p.exclusive().size()==252,"complete volume plus front, exact mutable partition");
        ok(p.exact().get(MOVING).equals("air")&&p.exact().get(DECK).equals("iron"),"empty travel sweep and real starting dock");
        ok(p.exact().get(WALL).equals("stone")&&p.exact().get(FRONT).equals("stone"),"fixed side and unserved frontage");
        ok(p.exact().get(UPPER).startsWith("lift-door:")&&p.exact().get(UPPER).endsWith(":closed")&&p.supports().contains(SUPPORT)&&!p.exact().containsKey(SUPPORT),"closed upper door and observed support");
        for(var axis:Axis.values()){
            var l=new Layout("world",40,0,axis,4,5,VerticalReference.STANDING_FEET);var a=InitialShaftGeometry.derive(new Proposal(SPEC,l,CAR,SECOND,PALETTE));
            ok(a.cells().size()==520&&a.exclusive().size()==252&&a.exact().entrySet().containsAll(CabinGeometry.shape(SPEC,l,new CabinGeometry.Pose(70,8),true,PALETTE).cells().entrySet()),"axis and upper initial pose "+axis);
        }
        boolean denied=false;try{InitialShaftGeometry.derive(new Proposal(SPEC,LAYOUT,CAR,FIRST,new CabinGeometry.Palette("unknown","iron","glass")));}catch(IllegalArgumentException ex){denied=true;}ok(denied,"unsupported material rejected");
    }
    private static void positive(Path dir)throws Exception{
        Files.createDirectories(dir);var journal=dir.resolve("journal");Map<CellKey,String> blocks;
        try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){
            setup(h);var x=new InitialShaftCommissioning(h.r);long seq=h.r.sequence();
            var plan=x.reviewedProposal(PROPOSAL).orElseThrow();
            ok(h.r.sequence()==seq&&h.r.lifts.service(SERVICE).isEmpty(),"logical plan before Fleet without journal or world read");
            ok(inspect(x,h.world)==InitialShaftCommissioning.Status.CELL_UNOWNED,"unowned cells cannot commission");
            claim(h,plan,null);long owned=h.r.sequence();
            ok(inspect(x,h.world)==InitialShaftCommissioning.Status.READY,"full owned readback qualifies proposed initial car");
            h.world.unloaded.add(MOVING);ok(inspect(x,h.world)==InitialShaftCommissioning.Status.UNLOADED,"unloaded moving air rejected");
            h.reject(()->x.planRegister(PROPOSAL,h.world,p->true));h.world.unloaded.clear();
            h.world.blocks.put(FRONT,"air");ok(inspect(x,h.world)==InitialShaftCommissioning.Status.MISMATCH,"missing frontage rejected");h.world.blocks.put(FRONT,"stone");
            h.world.blocks.put(UPPER,"air");ok(inspect(x,h.world)==InitialShaftCommissioning.Status.MISMATCH,"missing upper door rejected");h.world.blocks.put(UPPER,plan.exact().get(UPPER));
            h.world.blocks.put(MOVING,"stone");ok(inspect(x,h.world)==InitialShaftCommissioning.Status.MISMATCH,"solid travel lane obstruction rejected");h.world.blocks.put(MOVING,"air");
            ok(x.inspect(PROPOSAL,h.world,p->false).status()==InitialShaftCommissioning.Status.BODY_OR_BLOCK_ENTITY,"native clearance is independent necessary condition");
            h.reject(()->x.planRegister(PROPOSAL,h.world,p->false));
            WorldCellsPort barrier=new WorldCellsPort(){public Observation observe(CellKey c){return h.world.observe(c);}public boolean roomExposureAllowed(Collection<CellKey> s){return false;}public WriteResult compareWrite(MutationIntent i,Observation o){throw new AssertionError("write");}};
            ok(inspect(x,barrier)==InitialShaftCommissioning.Status.PHYSICAL_FENCE,"native exposure fence rejects");
            var t=h.lane.submit(()->x.planRegister(PROPOSAL,h.world,p->true)).orElseThrow();h.world.unloaded.add(MOVING);h.waitFor(t);
            ok(t.state()==AsyncCommandLane.State.REJECTED&&h.r.sequence()==owned,"queued registration rechecks changed load before planning");h.world.unloaded.clear();
            var bad=new Proposal(SPEC,new Layout("world",80,0,Axis.Z_POS,4,5,VerticalReference.STANDING_FEET),CAR,FIRST,PALETTE);
            ok(x.reviewedProposal(bad).isEmpty(),"foreign or outside estate rejected before observation");
            ok(h.run(()->x.planRegister(PROPOSAL,h.world,p->true)),"actual atomic Fleet registration via owner command");
            ok(h.r.sequence()==owned+1&&h.r.lifts.service(SERVICE).orElseThrow().equals(SPEC)&&h.r.lifts.layout(SERVICE).orElseThrow().equals(LAYOUT)&&h.r.lifts.car(CAR).orElseThrow().station().equals(FIRST),"one durable service layout car frame");
            ok(!h.r.lifts.reconciled(SERVICE)&&h.r.lifts.stationAccess(SERVICE).isEmpty()&&h.world.writes==0,"registration never grants cabin/station movement or writes world");
            ok(x.reviewedProposal(PROPOSAL).isEmpty(),"duplicate proposal refused");blocks=Map.copyOf(h.world.blocks);
        }
        try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){h.world.blocks.putAll(blocks);ok(h.r.lifts.service(SERVICE).orElseThrow().equals(SPEC)&&h.r.lifts.layout(SERVICE).orElseThrow().equals(LAYOUT)&&!h.r.lifts.reconciled(SERVICE),"journal replay preserves registration without physical authority");}
    }
    private static void conflict(Path dir)throws Exception{
        Files.createDirectories(dir);try(var h=new BusinessEconomySuite.H(new FileJournal(dir.resolve("journal")))){
            setup(h);var x=new InitialShaftCommissioning(h.r);var plan=x.reviewedProposal(PROPOSAL).orElseThrow();claim(h,plan,null);
            var fixed=new Section(id(20),TOWER,Kind.TRANSIT,Policy.STRICT,List.of(new Spec(WALL,"stone",List.of())));h.run(()->h.r.builds.planRegister(fixed));h.finish(fixed);
            ok(inspect(x,h.world)==InitialShaftCommissioning.Status.READY,"verified static construction may retain its claim");
            var mutable=new Section(id(21),TOWER,Kind.TRANSIT,Policy.STRICT,List.of(new Spec(MOVING,"air",List.of())));h.run(()->h.r.builds.planRegister(mutable));h.finish(mutable);
            ok(h.r.builds.claimAt(MOVING).orElseThrow().state()==State.VERIFIED,"real construction retains verified mutable claim");
            var result=x.inspect(PROPOSAL,h.world,p->true);ok(result.status()==InitialShaftCommissioning.Status.BUILD_CLAIM&&MOVING.equals(result.cell()),"exact verified mutable claim blocks registration");
            long seq=h.r.sequence();h.reject(()->x.planRegister(PROPOSAL,h.world,p->true));ok(h.r.sequence()==seq&&h.r.lifts.service(SERVICE).isEmpty()&&h.r.builds.claimAt(MOVING).isPresent(),"no ownership bypass or partial Fleet frame");
        }
    }
    private static void foreign(Path dir)throws Exception{
        Files.createDirectories(dir);try(var h=new BusinessEconomySuite.H(new FileJournal(dir.resolve("journal")))){
            setup(h);var x=new InitialShaftCommissioning(h.r);claim(h,x.reviewedProposal(PROPOSAL).orElseThrow(),MOVING);
            ok(inspect(x,h.world)==InitialShaftCommissioning.Status.CELL_CONFLICT,"foreign gateway claim blocks exact estate-owned footprint");
        }
    }
    public static void main(String[] args)throws Exception{var dir=Path.of(args[0]);geometry();positive(dir.resolve("positive"));conflict(dir.resolve("conflict"));foreign(dir.resolve("foreign"));System.out.println("INITIAL_SHAFT_CHECKS="+checks);}
}
