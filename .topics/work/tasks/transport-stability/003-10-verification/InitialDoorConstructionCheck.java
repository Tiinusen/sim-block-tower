package com.simblocktower.foundation;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.world.WorldCellsPort.*;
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
/** Actual Foundation owners and journal; synthetic pair-only physical port, not a native witness. */
public final class InitialDoorConstructionCheck {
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
    static final class PairPort implements InitialDoorPlacement.Port {
        final FoundationSuite.World w;int groups,halves,ordinaryDoor;boolean wait,partial,exposure=true,confirm=true;CellGroup last;
        PairPort(FoundationSuite.World w){this.w=w;}
        public Observation observe(CellKey c){return w.observe(c);}
        public boolean roomExposureAllowed(Collection<CellKey> cells){return exposure;}
        public WriteResult compareWrite(MutationIntent i,Observation o){if(i.after().startsWith("lift-door:")){ordinaryDoor++;return WriteResult.REFUSED_NO_WRITE;}return w.compareWrite(i,o);}
        boolean matches(CellGroup g,Map<CellKey,Observation> o,boolean after){return InitialDoorPlacement.groupShape(g)&&g.cells().stream().allMatch(d->observe(d.key()).equals(o.get(d.key()))&&o.get(d.key()).availability()==Availability.ENTITY_TICKING&&(after?d.after():d.before()).equals(o.get(d.key()).fingerprint()));}
        public boolean ready(CellGroup g,Map<CellKey,Observation> o){last=g;return exposure&&!wait&&matches(g,o,false);}
        public WriteResult compareWrite(CellGroup g,Map<CellKey,Observation> o){if(!ready(g,o))return WriteResult.REFUSED_NO_WRITE;groups++;for(var d:g.cells())if(d.changes()){w.blocks.put(d.key(),d.after());halves++;if(partial)return WriteResult.UNKNOWN;}return WriteResult.APPLIED;}
        public boolean currentPlaced(CellGroup g,Map<CellKey,Observation> o){return exposure&&confirm&&matches(g,o,true);}
    }
    private static final CellWorkDriver.AccessPort ALLOW=(w,o)->CellWorkDriver.Access.ALLOW;
    private static BuildAssignments.Token token(BusinessEconomySuite.H h,Section s,CellKey c,long builder){return h.r.buildAssignments.assign(id(builder),TOWER,s.id(),c,10000).orElseThrow();}
    private static CellWorkDriver.Step step(BusinessEconomySuite.H h,BuildAssignments.Token t,WorldCellsPort p)throws Exception{return h.run(()->h.r.buildExecutor.planStep(t,p,ALLOW));}
    private static boolean verified(BusinessEconomySuite.H h,Section s,CellKey c){return h.r.builds.task(s.id(),c).orElseThrow().state()==State.VERIFIED;}
    private static void finish(BusinessEconomySuite.H h,Section s,CellKey c,PairPort p)throws Exception{
        if(verified(h,s,c))return;var t=token(h,s,c,999);for(int i=0;i<16;i++)if(step(h,t,p).status()==CellWorkDriver.Status.VERIFIED){h.r.buildAssignments.release(t);return;}throw new AssertionError("unfinished "+c);
    }
    private static Section door(){return InitialShaftConstructionPlan.derive(PROPOSAL).sections().stream().filter(s->InitialDoorPlacement.shape(s).isPresent()).findFirst().orElseThrow();}
    private static InitialDoorPlacement.Shape shape(Section s){return InitialDoorPlacement.shape(s).orElseThrow();}
    private static void seed(BusinessEconomySuite.H h,Section s)throws Exception{setup(h);h.run(()->h.r.builds.planRegister(s));}
    private static void support(BusinessEconomySuite.H h,Section s,PairPort p)throws Exception{finish(h,s,shape(s).support().cell(),p);}
    private static BuildAssignments.Token lower(BusinessEconomySuite.H h,Section s){return token(h,s,shape(s).lower().cell(),999);}
    private static void attempt(BusinessEconomySuite.H h,BuildAssignments.Token t,PairPort p)throws Exception{for(int i=0;i<8;i++){var r=step(h,t,p);if(r.reason().equals("GROUP_ATTEMPT_DURABLE"))return;}throw new AssertionError("attempt not durable");}
    private static Event phase(Section s,CellKey c,State state){return Event.of("build.phase.v1",s.id(),c.dimension(),c.x(),c.y(),c.z(),state);}
    private static void scope()throws Exception{
        var s=door();var shape=shape(s);var l=shape.lower().cell();var u=shape.upper().cell();var b=shape.support().cell();
        ok(InitialDoorPlacement.shape(new Section(s.id(),TOWER,Kind.TRANSIT,Policy.STRICT,s.specs())).isEmpty(),"ordinary section not privileged");
        boolean rejected=false;try{InitialDoorPlacement.section(id(600),TOWER,l,shape.lower().target(),shape.upper().target().replace(":closed",":open"),"stone");}catch(IllegalArgumentException ex){rejected=true;}ok(rejected,"open or mismatched halves rejected");
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){seed(h,s);var p=new PairPort(h.world);var t=lower(h,s);
            ok(step(h,t,p).status()==CellWorkDriver.Status.BLOCKED,"unverified support blocks pair");h.reject(()->h.r.builds.planCancelPending(s.id(),TOWER,List.of(u)));ok(h.r.builds.task(s.id(),u).orElseThrow().state()==State.PENDING,"half cancellation rejected before effect");h.reject(()->Transition.of(true,phase(s,l,State.VERIFIED),phase(s,u,State.VERIFIED)));ok(!verified(h,s,l)&&!verified(h,s,u),"raw pair confirmation without group receipt rejected");h.r.buildAssignments.release(t);support(h,s,p);
            var upper=token(h,s,u,998);ok(step(h,upper,p).status()==CellWorkDriver.Status.BLOCKED,"upper cannot act independently");t=lower(h,s);ok(step(h,t,p).status()==CellWorkDriver.Status.BLOCKED,"competing upper assignment blocks pair");h.r.buildAssignments.release(upper);
            ok(step(h,t,h.world).reason().equals("INITIAL_DOOR_PAIRED_PORT_REQUIRED"),"single-cell port rejected even if permissive");
            h.world.blocks.put(l,shape.lower().target());ok(step(h,t,p).status()==CellWorkDriver.Status.BLOCKED&&h.r.world.cellState(l).isEmpty(),"unproven door never adopted");h.world.blocks.remove(l);
            h.world.unloaded.add(u);ok(step(h,t,p).status()==CellWorkDriver.Status.BLOCKED&&p.groups==0,"unloaded upper blocks initial claim");h.world.unloaded.clear();
            p.exposure=false;ok(step(h,t,p).status()==CellWorkDriver.Status.BLOCKED,"physical exposure gate blocks baseline");p.exposure=true;
            p.wait=true;step(h,t,p);step(h,t,p);ok(step(h,t,p).status()==CellWorkDriver.Status.BLOCKED&&p.groups==0,"body or permission preflight wait causes no effect");
            var state=h.r.world.cellState(l).orElseThrow();var intent=new MutationIntent(new OperationId(id(601)),TOWER,l,state.revision(),"air",shape.lower().target());
            ok(h.run(()->h.r.world.planStage(intent)).code()==WorldMutationGateway.Code.PENDING,"raw single-cell stage cannot bypass pair");
            p.wait=false;attempt(h,t,p);ok(p.groups==0&&!verified(h,s,l)&&!verified(h,s,u),"durable attempt precedes all physical effects");
            var captured=p.last;h.world.generation++;ok(h.run(()->h.r.world.planGroupAdvance(captured,p)).reason().equals("GROUP_STALE_NO_WRITE")&&p.groups==0,"raw group invocation cannot use armed build authority");
            attempt(h,t,p);h.world.unloaded.add(u);ok(step(h,t,p).reason().equals("GROUP_LATE_WAIT_NO_WRITE")&&p.groups==0,"unload after attempt prevents effect");h.world.unloaded.clear();
            attempt(h,t,p);h.r.buildAssignments.release(t);t=lower(h,s);ok(step(h,t,p).reason().equals("GROUP_STALE_NO_WRITE")&&p.groups==0,"new assignment cannot inherit prior attempt");
            attempt(h,t,p);ok(step(h,t,p).reason().equals("GROUP_PHYSICAL_READBACK_CONFIRMED")&&p.groups==1&&p.halves==2,"one group writes both leaves with readback");
            ok(!verified(h,s,l)&&!verified(h,s,u),"group receipt does not yet verify build tasks");h.reject(()->h.r.builds.planCancelPending(s.id(),TOWER,List.of(l,u)));ok(h.r.builds.task(s.id(),l).orElseThrow().state()==State.PENDING&&h.r.builds.task(s.id(),u).orElseThrow().state()==State.PENDING,"post-effect cancellation cannot erase pending confirmation");h.reject(()->Transition.of(true,phase(s,l,State.VERIFIED)));ok(!verified(h,s,l)&&!verified(h,s,u),"raw half confirmation rejected even with group receipt");h.reject(()->Transition.of(true,phase(s,l,State.VERIFIED),phase(s,u,State.VERIFIED),phase(s,u,State.VERIFIED)));ok(!verified(h,s,l)&&!verified(h,s,u),"duplicate half phase rejected before append");p.confirm=false;ok(step(h,t,p).status()==CellWorkDriver.Status.BLOCKED,"fresh physical gate required after receipt");p.confirm=true;
            h.world.unloaded.add(b);ok(step(h,t,p).status()==CellWorkDriver.Status.BLOCKED,"support reload needed after receipt");h.world.unloaded.clear();
            long seq=h.r.sequence();ok(step(h,t,p).status()==CellWorkDriver.Status.VERIFIED&&h.r.sequence()==seq+1&&verified(h,s,l)&&verified(h,s,u),"both build tasks verified in one later frame");
            ok(p.ordinaryDoor==0&&p.groups==1,"no individual leaf writes or duplicate effect");
        }
    }
    private static void restart(boolean complete,boolean partial)throws Exception{
        var disk=new FoundationSuite.Disk();var s=door();var sh=shape(s);Map<CellKey,String> blocks;CellGroup g;
        try(var h=new BusinessEconomySuite.H(disk)){seed(h,s);var p=new PairPort(h.world);support(h,s,p);var t=lower(h,s);attempt(h,t,p);g=p.last;
            if(complete||partial){p.partial=partial;step(h,t,p);}blocks=Map.copyOf(h.world.blocks);}
        try(var h=new BusinessEconomySuite.H(disk)){h.world.blocks.putAll(blocks);var p=new PairPort(h.world);var t=lower(h,s);
            ok(!verified(h,s,sh.lower().cell())&&!verified(h,s,sh.upper().cell()),"restart never invents task confirmation (complete="+complete+",partial="+partial+")");
            if(complete){p.confirm=false;ok(step(h,t,p).status()==CellWorkDriver.Status.BLOCKED,"verified group needs fresh native-like gate on restart");p.confirm=true;ok(step(h,t,p).status()==CellWorkDriver.Status.VERIFIED&&p.groups==0,"completed receipt confirms only after fresh readback, no repeated effect");}
            else {step(h,t,p);ok(h.r.world.group(g.id()).orElseThrow().phase()==WorldMutationGateway.Phase.QUARANTINED,"orphan or partial group is quarantined");for(var d:g.cells())ok(h.r.world.cellState(d.key()).orElseThrow().quarantined(),"whole group fenced "+d.key());h.world.blocks.put(sh.lower().cell(),sh.lower().target());h.world.blocks.put(sh.upper().cell(),sh.upper().target());ok(step(h,t,p).status()==CellWorkDriver.Status.BLOCKED&&p.groups==0,"matching physical state cannot bypass quarantine");}
        }
    }
    private static void replayFrame()throws Exception{
        var disk=new FoundationSuite.Disk();var s=door();var sh=shape(s);int index;
        try(var h=new BusinessEconomySuite.H(disk)){seed(h,s);var p=new PairPort(h.world);support(h,s,p);var t=lower(h,s);attempt(h,t,p);step(h,t,p);index=disk.frames.size();step(h,t,p);}
        var confirm=disk.frames.get(index);ok(confirm.events().size()==2,"persisted pair confirmation frame has two phases");
        var bad=new FoundationSuite.Disk();bad.frames.addAll(disk.frames.subList(0,index));bad.frames.add(new Transaction(confirm.sequence(),List.of(confirm.events().getFirst())));
        boolean rejected=false;try(var r=new SimulationRoot(bad)){}catch(RuntimeException|java.io.IOException e){rejected=true;}ok(rejected,"replay rejects incomplete pair confirmation frame");
    }
    private static void full(Path dir)throws Exception{
        var generated=InitialShaftConstructionPlan.derive(PROPOSAL);var sections=generated.sections();var keys=sections.stream().flatMap(s->s.specs().stream()).map(Spec::cell).toList();
        ok(generated.equals(InitialShaftConstructionPlan.derive(PROPOSAL)),"deterministic reviewed plan identity");
        ok(keys.size()==780&&new HashSet<>(keys).equals(PLAN.cells()),"all 780 cells partitioned without duplicates");
        ok(sections.stream().filter(s->s.kind()==Kind.SHAFT).flatMap(s->s.specs().stream()).map(Spec::cell).collect(java.util.stream.Collectors.toSet()).equals(PLAN.exclusive()),"exact exclusive partition");
        ok(sections.stream().filter(s->InitialDoorPlacement.shape(s).isPresent()).count()==6,"six paired door sections across three stops");
        var journal=dir.resolve("journal");var cp=dir.resolve("checkpoint");
        try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){setup(h);var p=new PairPort(h.world);for(var s:sections)h.run(()->h.r.builds.planRegister(s));for(var s:sections)for(var spec:s.specs())finish(h,s,spec.cell(),p);
            ok(p.groups==6&&p.halves==12&&p.ordinaryDoor==0,"all six paired placements, zero half-block writes");
            ok(sections.stream().allMatch(s->h.r.builds.verifiedOwnershipCurrent(s.id())),"all generated construction tasks physically verified in synthetic world");
            var commissioning=new InitialShaftCommissioning(h.r);ok(commissioning.inspectConstructionHandover(PROPOSAL,p,x->true).status()==InitialShaftCommissioning.Status.READY,"generated and built scope qualifies commissioning");
            ok(h.run(()->commissioning.planRegisterConstruction(PROPOSAL,p,x->true)),"actual one-frame Fleet registration from generated scope");ok(h.r.builds.shaftTransferCells().keySet().equals(PLAN.exclusive()),"exact 378 cells transferred");ok(!h.r.lifts.reconciled(SERVICE),"registration grants no movement authority");}
        try(var r=new SimulationRoot(new FileJournal(journal))){ok(r.lifts.service(SERVICE).isPresent()&&r.builds.shaftTransferCells().keySet().equals(PLAN.exclusive()),"real journal replay preserves transfer");r.exportCheckpoint(cp);}
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.lifts.service(SERVICE).isPresent()&&r.builds.shaftTransferCells().keySet().equals(PLAN.exclusive()),"real checkpoint replay preserves transfer");}
    }
    public static void main(String[] args)throws Exception{scope();restart(false,false);restart(false,true);restart(true,false);replayFrame();var dir=Path.of(args[0]);Files.createDirectories(dir);full(dir);System.out.println("INITIAL_DOOR_CONSTRUCTION_CHECKS="+checks);}
}
