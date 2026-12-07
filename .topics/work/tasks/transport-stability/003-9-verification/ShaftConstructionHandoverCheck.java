package com.simblocktower.foundation;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.construction.CellWorkDriver;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.journal.JournalStore.Transaction;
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
/** Real construction, Fleet and journal owners. Synthetic permissive cell port,
 * including door fingerprints; not a native door placement or movement witness. */
public final class ShaftConstructionHandoverCheck {
    private static UUID id(long n){return new UUID(2029,n);}
    private static final TowerId TOWER=new TowerId(id(1));
    private static final UUID FIRST=id(10),SECOND=id(11),THIRD=id(12),SERVICE=id(2),CAR=id(3);
    private static final Layout LAYOUT=new Layout("world",40,0,Axis.Z_POS,4,5,VerticalReference.STANDING_FEET);
    private static final CabinGeometry.Palette PALETTE=new CabinGeometry.Palette("iron","iron","glass");
    private static final Service SPEC=new Service(SERVICE,TOWER,Profile.STANDARD,2,1,100,List.of(new Station(FIRST,65),new Station(SECOND,70),new Station(THIRD,75)));
    private static final Proposal PROPOSAL=new Proposal(SPEC,LAYOUT,CAR,FIRST,PALETTE);
    private static final CellKey MOVING=c(41,65,0),DOOR=c(41,65,12);
    private static final Plan PLAN=InitialShaftGeometry.derive(PROPOSAL);
    private static final Comparator<CellKey> ORDER=Comparator.comparingInt(CellKey::y).thenComparingInt(CellKey::x).thenComparingInt(CellKey::z);
    private static int checks;
    private static CellKey c(int x,int y,int z){return new CellKey("world",x,y,z);}
    private static void ok(boolean b,String why){if(!b)throw new AssertionError(why);checks++;System.out.println("PASS "+why);}
    private static void setup(BusinessEconomySuite.H h)throws Exception{
        var host=new Actor(id(0),true);var member=new Actor(id(4),false);
        h.run(()->h.r.towers.planIssue(host,TOWER.value(),member.player()));
        h.run(()->h.r.towers.planPlace(member,TOWER.value(),0,"fixture",new Placement(c(40,64,0),Facing.NORTH,new Template(24,24,5,10),new HeightLimits(-64,320))));
        h.run(()->h.r.towers.planStart(host,0));h.run(()->h.r.floors.planRegister(TOWER,1));h.run(()->h.r.floors.planRegister(TOWER,2));
        h.run(()->h.r.routes.planNode(new Node(FIRST,TOWER,c(42,65,13),NodeKind.INTERIOR)));
        h.run(()->h.r.routes.planNode(new Node(SECOND,TOWER,c(42,70,13),NodeKind.INTERIOR)));
        h.run(()->h.r.routes.planNode(new Node(THIRD,TOWER,c(42,75,13),NodeKind.INTERIOR)));
    }
    private static List<Section> sections(Collection<CellKey> keys,Kind kind,long start){
        var cells=keys.stream().sorted(ORDER).toList();var result=new ArrayList<Section>();
        for(int i=0;i<cells.size();i+=128){var specs=cells.subList(i,Math.min(i+128,cells.size())).stream().map(c->new Spec(c,PLAN.supports().contains(c)?"stone":PLAN.exact().get(c),List.of())).toList();result.add(new Section(id(start++),TOWER,kind,Policy.STRICT,specs));}
        return result;
    }
    private static void finish(BusinessEconomySuite.H h,Section section)throws Exception{
        for(var spec:section.specs()){
            var token=h.r.buildAssignments.assign(id(999),TOWER,section.id(),spec.cell(),1000).orElseThrow();boolean done=false;
            for(int i=0;i<10;i++){var r=h.run(()->h.r.buildExecutor.planStep(token,h.world,(w,o)->CellWorkDriver.Access.ALLOW));if(r.status()==CellWorkDriver.Status.VERIFIED){done=true;break;}}
            if(!done)throw new AssertionError("construction unfinished "+spec.cell());h.r.buildAssignments.release(token);
        }
    }
    private static List<Event> frame(BusinessEconomySuite.H h,List<Section> sections,UUID station,UUID receiver){
        var events=new ArrayList<>(h.r.lifts.planRegister(SPEC,CAR,station,LAYOUT,(s,l,c,i)->true).events());
        for(var section:sections)events.add(h.r.builds.shaftTransferEvent(section.id(),receiver));return events;
    }
    private static boolean transferred(SimulationRoot root){return root.lifts.service(SERVICE).isPresent()&&root.builds.shaftTransferCells().size()==PLAN.exclusive().size()&&PLAN.exclusive().stream().allMatch(c->root.builds.claimAt(c).isEmpty()&&root.builds.transferredServiceAt(c).filter(SERVICE::equals).isPresent());}
    private static boolean untransferred(SimulationRoot root){return root.lifts.service(SERVICE).isEmpty()&&root.builds.shaftTransferCells().isEmpty()&&PLAN.exclusive().stream().allMatch(c->root.builds.claimAt(c).isPresent());}
    private static InitialShaftCommissioning.Status inspect(InitialShaftCommissioning x,WorldCellsPort w){return x.inspectConstructionHandover(PROPOSAL,w,p->true).status();}
    private static void negativeFrames(BusinessEconomySuite.H h,List<Section> moving)throws Exception{
        long seq=h.r.sequence();
        h.reject(()->Transition.of(true,List.of(h.r.builds.shaftTransferEvent(moving.getFirst().id(),SERVICE))));ok(h.r.sequence()==seq,"naked release rejected");
        h.reject(()->Transition.of(true,frame(h,moving.subList(1,moving.size()),FIRST,SERVICE)));ok(h.r.sequence()==seq,"partial scope rejected");
        h.reject(()->Transition.of(true,frame(h,moving,FIRST,id(42))));ok(h.r.sequence()==seq,"wrong recipient rejected");
        h.reject(()->{var events=frame(h,moving,FIRST,SERVICE);events.add(events.getLast());return Transition.of(true,events);});ok(h.r.sequence()==seq,"duplicate release rejected");
        h.reject(()->Transition.of(true,frame(h,moving,SECOND,SERVICE)));ok(h.r.sequence()==seq,"wrong initial car station rejected by target geometry");
        ok(untransferred(h.r),"all construction claims retained after negative frames");
    }
    private static void after(SimulationRoot r,List<Section> moving,List<Section> fixed){
        ok(transferred(r),"all and only exclusive cells transferred to registered service");
        ok(moving.stream().allMatch(s->r.builds.summary(s.id()).allSpecifiedCellsVerified()&&!r.builds.verifiedOwnershipCurrent(s.id())&&s.specs().stream().allMatch(spec->r.builds.task(s.id(),spec.cell()).orElseThrow().state()==State.VERIFIED)),"historical completion preserved, current construction ownership relinquished");
        ok(fixed.stream().allMatch(s->r.builds.verifiedOwnershipCurrent(s.id())),"static construction claims preserved");
        ok(!r.lifts.reconciled(SERVICE)&&r.lifts.stationAccess(SERVICE).isEmpty(),"no physical movement or station access authority");
    }
    private static void admission(BusinessEconomySuite.H h,List<Section> moving)throws Exception{
        for(var kind:List.of(Kind.ROOM,Kind.SHELL,Kind.SHAFT)){
            var section=new Section(id(700+kind.ordinal()),TOWER,kind,kind==Kind.SHELL?Policy.SKIP_CLAIMED:Policy.STRICT,List.of(new Spec(DOOR,"stone",List.of())));
            h.reject(()->h.r.builds.planRegister(section));
        }
        ok(h.r.builds.claimAt(DOOR).isEmpty(),"new ordinary admission cannot reclaim external transferred door cell");
        var state=h.r.world.cellState(DOOR).orElseThrow();var intent=new MutationIntent(new OperationId(id(900)),TOWER,DOOR,state.revision(),state.expected(),"stone");
        ok(h.run(()->h.r.world.planStage(intent)).code()==WorldMutationGateway.Code.PENDING,"ordinary gateway stage on transferred external door blocked");
        ok(h.run(()->h.r.builds.planRegister(moving.getFirst())).allSpecifiedCellsVerified()&&transferred(h.r),"historical registration retry does not reacquire ownership");
        ok(!h.r.builds.physicallyCurrent(moving.getFirst().id(),h.world),"unchanged blocks cannot impersonate current construction receipt");
    }
    private static FoundationSuite.Disk fork(List<Transaction> frames){var d=new FoundationSuite.Disk();d.frames.addAll(frames);return d;}
    private static void additionalScopeControls(List<Transaction> before,List<Section> moving,Map<CellKey,String> blocks)throws Exception{
        var ordinary=new ArrayList<Transaction>();
        for(var tx:before){var events=tx.events().stream().map(e->{if(!e.kind().equals("build.section.v1")||!e.fields().getFirst().equals(moving.getFirst().id().toString()))return e;var f=new ArrayList<>(e.fields());f.set(2,"TRANSIT");return new Event(e.kind(),f);}).toList();ordinary.add(new Transaction(tx.sequence(),events));}
        try(var h=new BusinessEconomySuite.H(fork(ordinary))){h.world.blocks.putAll(blocks);var x=new InitialShaftCommissioning(h.r);
            ok(h.r.builds.verifiedOwnershipCurrent(moving.getFirst().id()),"ordinary section variant retains complete verified targets");
            ok(inspect(x,h.world)==InitialShaftCommissioning.Status.HANDOVER_SCOPE,"ordinary verified construction not transferable as dedicated shaft");
        }
        try(var h=new BusinessEconomySuite.H(fork(before))){h.world.blocks.putAll(blocks);var x=new InitialShaftCommissioning(h.r);
            var extra=new Section(id(801),TOWER,Kind.SHAFT,Policy.STRICT,List.of(new Spec(c(43,65,14),"stone",List.of())));h.run(()->h.r.builds.planRegister(extra));finish(h,extra);
            long seq=h.r.sequence();h.reject(()->{var events=frame(h,moving,FIRST,SERVICE);events.add(h.r.builds.shaftTransferEvent(extra.id(),SERVICE));return Transition.of(true,events);});
            ok(h.r.sequence()==seq&&h.r.builds.claimAt(extra.specs().getFirst().cell()).isPresent()&&untransferred(h.r),"additional unrelated verified dedicated cell cannot be released in shaft frame");
            h.world.blocks.put(MOVING,"stone");h.run(()->h.r.repairs.planReport(new OperationId(id(802)),MOVING,1,h.world,(d,o)->true));
            ok(inspect(x,h.world)==InitialShaftCommissioning.Status.HANDOVER_SCOPE,"outstanding maintenance claim refuses transfer");
            h.reject(()->Transition.of(true,frame(h,moving,FIRST,SERVICE)));ok(untransferred(h.r),"raw frame cannot discard active repair/quarantined baseline");
        }
    }
    private static void replayFailures(List<Transaction> before,Transaction valid,Map<CellKey,String> blocks)throws Exception{
        var bad=new FoundationSuite.Disk();bad.frames.addAll(before);bad.frames.add(new Transaction(valid.sequence(),valid.events().subList(0,valid.events().size()-1)));
        boolean rejected=false;try(var r=new SimulationRoot(bad)){}catch(RuntimeException|java.io.IOException e){rejected=true;}ok(rejected,"replay rejects incomplete transfer frame");
        for(boolean persisted:List.of(false,true)){
            var disk=new FoundationSuite.Disk();disk.frames.addAll(before);
            try(var h=new BusinessEconomySuite.H(disk)){h.world.blocks.putAll(blocks);disk.failOn=disk.calls+1;disk.ambiguous=persisted;
                var t=h.lane.submit(()->new InitialShaftCommissioning(h.r).planRegisterConstruction(PROPOSAL,h.world,p->true)).orElseThrow();h.waitFor(t);
                ok(!h.r.healthy()&&h.world.writes==0,"unknown journal result fences runtime, no physical write (persisted="+persisted+")");
            }
            disk.failOn=-1;try(var r=new SimulationRoot(disk)){ok(persisted?transferred(r):untransferred(r),"reopen resolves whole ownership frame or none (persisted="+persisted+")");}
        }
    }
    public static void main(String[] args)throws Exception{
        var dir=Path.of(args[0]);Files.createDirectories(dir);var journal=dir.resolve("journal");var cp=dir.resolve("checkpoint");
        var fixedCells=new HashSet<>(PLAN.cells());fixedCells.removeAll(PLAN.exclusive());var fixed=sections(fixedCells,Kind.TRANSIT,100);var moving=sections(PLAN.exclusive(),Kind.SHAFT,200);
        Map<CellKey,String> blocks;
        ok(PLAN.cells().size()==780&&PLAN.exclusive().size()==378,"three stops, exact 780-cell footprint and 378-cell mutable partition");
        try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){
            setup(h);var x=new InitialShaftCommissioning(h.r);
            ok(inspect(x,h.world)==InitialShaftCommissioning.Status.HANDOVER_SCOPE,"missing construction scope rejected");
            for(var s:fixed)h.run(()->h.r.builds.planRegister(s));for(var s:moving)h.run(()->h.r.builds.planRegister(s));
            ok(inspect(x,h.world)==InitialShaftCommissioning.Status.HANDOVER_SCOPE,"pending dedicated sections rejected");
            for(var s:fixed)finish(h,s);for(var s:moving)finish(h,s);
            ok(h.world.writes>0&&moving.stream().allMatch(s->h.r.builds.verifiedOwnershipCurrent(s.id())),"all targets verified via actual ordinary construction/gateway commands in permissive test world");
            ok(x.inspect(PROPOSAL,h.world,p->true).status()==InitialShaftCommissioning.Status.BUILD_CLAIM,"legacy readback cannot erase claims");
            ok(inspect(x,h.world)==InitialShaftCommissioning.Status.READY,"full dedicated verified scope qualifies live readback");
            h.world.unloaded.add(MOVING);ok(inspect(x,h.world)==InitialShaftCommissioning.Status.UNLOADED,"unload refuses handover");h.world.unloaded.clear();
            h.world.blocks.put(MOVING,"stone");ok(inspect(x,h.world)==InitialShaftCommissioning.Status.MISMATCH,"changed moving cell refuses handover");h.world.blocks.put(MOVING,"air");
            ok(x.inspectConstructionHandover(PROPOSAL,h.world,p->false).status()==InitialShaftCommissioning.Status.BODY_OR_BLOCK_ENTITY,"clearance independently required");
            var fence=new OperationId(id(803));h.run(()->h.r.resources.planMarkPhysicalFence(MOVING,fence));
            ok(inspect(x,h.world)!=InitialShaftCommissioning.Status.READY,"durable physical fence refuses handover");
            h.reject(()->Transition.of(true,frame(h,moving,FIRST,SERVICE)));ok(untransferred(h.r),"raw frame cannot clear durable physical fence");
            h.run(()->h.r.resources.planReleaseVerifiedFence(MOVING,fence));
            long seq=h.r.sequence();var ticket=h.lane.submit(()->x.planRegisterConstruction(PROPOSAL,h.world,p->true)).orElseThrow();h.world.unloaded.add(MOVING);h.waitFor(ticket);h.world.unloaded.clear();
            ok(ticket.state()==AsyncCommandLane.State.REJECTED&&h.r.sequence()==seq&&untransferred(h.r),"queued handover rechecks availability before planning");
            negativeFrames(h,moving);
            int writes=h.world.writes;ok(h.run(()->x.planRegisterConstruction(PROPOSAL,h.world,p->true)),"actual cross-owner registration committed");
            ok(h.r.sequence()==seq+1&&h.world.writes==writes,"one journal transaction and no physical write during handover");
            after(h.r,moving,fixed);admission(h,moving);blocks=Map.copyOf(h.world.blocks);
        }
        try(var r=new SimulationRoot(new FileJournal(journal))){after(r,moving,fixed);r.exportCheckpoint(cp);}
        try(var r=new SimulationRoot(new FileJournal(cp))){after(r,moving,fixed);}
        List<Transaction> frames;try(var f=new FileJournal(journal)){frames=f.readAll();}
        int index=0;while(!frames.get(index).events().stream().anyMatch(e->e.kind().equals(com.simblocktower.foundation.construction.BuildPlanRegistry.SHAFT_TRANSFER)))index++;
        additionalScopeControls(frames.subList(0,index),moving,blocks);
        replayFailures(frames.subList(0,index),frames.get(index),blocks);
        System.out.println("SHAFT_CONSTRUCTION_HANDOVER_CHECKS="+checks);
    }
}
