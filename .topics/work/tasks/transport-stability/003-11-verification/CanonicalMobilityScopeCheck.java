package com.simblocktower.foundation;
import com.simblocktower.foundation.business.*;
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
/** Actual journal and existing owner commands. Synthetic construction, cell and passenger proofs only; no native execution or product initializer. */
public final class CanonicalMobilityScopeCheck {
    private static UUID id(long n){return new UUID(2030,n);}
    private static final TowerId TOWER=new TowerId(id(1));
    private static final UUID FIRST=id(10),SECOND=id(11),THIRD=id(12),SERVICE=id(2),CAR=id(3);
    private static final Layout LAYOUT=new Layout("minecraft:overworld",40,0,Axis.Z_POS,4,5,VerticalReference.STANDING_FEET);
    private static final CabinGeometry.Palette PALETTE=new CabinGeometry.Palette("iron","iron","glass");
    private static final Service SPEC=new Service(SERVICE,TOWER,Profile.STANDARD,2,1,100,List.of(new Station(FIRST,65),new Station(SECOND,70),new Station(THIRD,75)));
    private static final Proposal PROPOSAL=new Proposal(SPEC,LAYOUT,CAR,FIRST,PALETTE);
    private static final CellKey MOVING=c(41,65,0),DOOR=c(41,65,12);
    private static final Plan PLAN=InitialShaftGeometry.derive(PROPOSAL);
    private static final Comparator<CellKey> ORDER=Comparator.comparingInt(CellKey::y).thenComparingInt(CellKey::x).thenComparingInt(CellKey::z);
    private static int checks;
    private static CellKey c(int x,int y,int z){return new CellKey("minecraft:overworld",x,y,z);}
    private static void ok(boolean b,String why){if(!b)throw new AssertionError(why);checks++;System.out.println("PASS "+why);}
    private static void setup(BusinessEconomySuite.H h)throws Exception{
        var host=new Actor(id(0),true);var member=new Actor(id(4),false);
        h.run(()->h.r.towers.planIssue(host,TOWER.value(),member.player()));
        h.run(()->h.r.towers.planPlace(member,TOWER.value(),0,"fixture",new Placement(c(40,64,0),Facing.NORTH,new Template(24,24,5,10),new HeightLimits(-64,320))));
        h.run(()->h.r.towers.planStart(host,0));h.run(()->h.r.floors.planRegister(TOWER,1));h.run(()->h.r.floors.planRegister(TOWER,2));
        h.run(()->h.r.routes.planNode(new Node(FIRST,TOWER,c(43,65,13),NodeKind.INTERIOR)));
        h.run(()->h.r.routes.planNode(new Node(SECOND,TOWER,c(43,70,13),NodeKind.INTERIOR)));
        h.run(()->h.r.routes.planNode(new Node(THIRD,TOWER,c(43,75,13),NodeKind.INTERIOR)));
        for(int f=0;f<3;f++){int n=f;h.run(()->h.r.routes.planNode(new Node(corridor(n),TOWER,c(43,y(n),15),NodeKind.INTERIOR)));h.run(()->h.r.routes.planEdge(new Edge(entry(n),corridor(n),stop(n),Mode.WALK,1,1,true)));h.run(()->h.r.routes.planEdge(new Edge(onward(n),stop(n),corridor(n),Mode.WALK,1,1,true)));}

    }
    private static int y(int f){return 65+5*f;}
    private static UUID stop(int f){return List.of(FIRST,SECOND,THIRD).get(f);}
    private static UUID corridor(int f){return id(20+f);}
    private static UUID entry(int f){return id(30+f);}
    private static UUID onward(int f){return id(40+f);}
    private static UUID section(int f){return id(50+f);}
    private static UUID room(int f){return id(60+f);}
    private static void finish(BusinessEconomySuite.H h,Section section,WorldCellsPort p)throws Exception{
        for(var spec:section.specs()){
            if(h.r.builds.task(section.id(),spec.cell()).orElseThrow().state()==State.VERIFIED)continue;
            var t=h.r.buildAssignments.assign(id(999),TOWER,section.id(),spec.cell(),10000).orElseThrow();
            boolean done=false;for(int i=0;i<16;i++){if(h.run(()->h.r.buildExecutor.planStep(t,p,(w,o)->CellWorkDriver.Access.ALLOW)).status()==CellWorkDriver.Status.VERIFIED){done=true;break;}}
            h.r.buildAssignments.release(t);if(!done)throw new AssertionError("unfinished "+spec.cell());
        }
    }
    private static StationAccessProfile.Stop buildRoom(BusinessEconomySuite.H h,int f)throws Exception{
        var specs=new ArrayList<Spec>();var walk=new HashSet<CellKey>();var exit=new ArrayList<CellKey>();var through=new HashSet<CellKey>();
        for(int dy=-1;dy<=1;dy++)for(int x=40;x<=46;x++)for(int z=13;z<=18;z++)specs.add(new Spec(c(x,y(f)+dy,z),dy==-1?"stone":"air",List.of()));
        for(int x=40;x<=46;x++)for(int z=13;z<=18;z++){var k=c(x,y(f),z);walk.add(k);if(z>=16)exit.add(k);if(x>=41&&x<=42&&z<=15)through.add(k);}
        var s=new Section(section(f),TOWER,Kind.ROOM,Policy.STRICT,specs);
        var nodes=List.of(h.r.routes.node(stop(f)).orElseThrow(),h.r.routes.node(corridor(f)).orElseThrow());
        var edges=List.of(h.r.routes.edge(entry(f)).orElseThrow(),h.r.routes.edge(onward(f)).orElseThrow());
        var path=List.of(c(43,y(f),15),c(43,y(f),14),c(43,y(f),13));
        var p=new RoomVolumeReadback(new RoomVolumeReadback.Profile("station-fixture-v1",s,Map.of(c(48,y(f),13),"air"),nodes,edges,Map.of(entry(f),path,onward(f),path.reversed())),h.r.builds,h.r.routes,h.r.world,h.world);
        h.run(()->h.r.builds.planRegister(s));h.run(()->h.r.commissioning.planDeclare(RoomCommissioning.Intent.office(new OfficeBook.Layout(room(f),TOWER,s.id(),corridor(f)))));
        finish(h,s,h.world);if(!h.run(()->h.r.commissioning.planStep(s.id(),h.world,p)).progressed())throw new AssertionError("room commission");
        h.run(()->h.r.roomInputs.planBindProfile(p));
        return new StationAccessProfile.Stop(stop(f),List.of(c(44,y(f),13),c(45,y(f),13),c(46,y(f),13)),exit,through,walk,new Leg(entry(f),1),new Leg(onward(f),1),new StationAccessProfile.RoomBinding(s.id(),room(f),p.profileIdentity(),1));
    }
    private static final WorldCellsPort NO_OBSERVE=new WorldCellsPort(){
        public Observation observe(CellKey c){throw new AssertionError("logical selection observed world");}
        public WriteResult compareWrite(MutationIntent i,Observation o){throw new AssertionError("logical selection wrote world");}
    };
    private static CanonicalMobilityScope qualify(BusinessEconomySuite.H h)throws Exception{
        var p=new InitialDoorConstructionCheck.PairPort(h.world);long seq=h.r.sequence();
        ok(CanonicalMobilityScope.select(h.r,NO_OBSERVE).isEmpty(),"empty save stays lane-only");ok(h.r.sequence()==seq,"selection never creates Start");
        setup(h);ok(CanonicalMobilityScope.select(h.r,NO_OBSERVE).isEmpty(),"started tower without service stays lane-only");
        var sections=InitialShaftConstructionPlan.derive(PROPOSAL).sections();for(var s:sections){h.run(()->h.r.builds.planRegister(s));finish(h,s,p);}
        var commissioning=new InitialShaftCommissioning(h.r);ok(h.run(()->commissioning.planRegisterConstruction(PROPOSAL,p,x->true)),"actual owner-backed shaft transfer");
        ok(CanonicalMobilityScope.select(h.r,NO_OBSERVE).isEmpty(),"shaft alone does not attach station access");
        var stops=new ArrayList<StationAccessProfile.Stop>();for(int f=0;f<3;f++)stops.add(buildRoom(h,f));
        var profile=new StationAccessProfile(SERVICE,PALETTE,stops);h.run(()->h.r.stationAccessCommissioning.planRegister(profile,p));
        seq=h.r.sequence();var selected=CanonicalMobilityScope.select(h.r,NO_OBSERVE).orElseThrow();
        ok(selected.stations().access().equals(profile)&&selected.car().equals(CAR)&&selected.transferred().equals(PLAN.exclusive()),"exact canonical scope from three real reviewed owner records");
        ok(selected.current(h.r,NO_OBSERVE)&&h.r.sequence()==seq&&!h.r.lifts.reconciled(SERVICE),"logical selection is read-only and not cabin proof");
        ok(selected.walkAllows(new Leg(entry(0),1),c(43,y(0),14))&&!selected.walkAllows(new Leg(entry(0),1),c(44,y(0),13)),"entry bounded to reviewed route");
        ok(selected.walkAllows(new Leg(onward(0),1),c(40,y(0),18))&&!selected.walkAllows(new Leg(onward(0),1),c(44,y(0),13)),"onward accepts egress but not reserved queue");
        ok(!selected.walkAllows(new Leg(entry(0),2),c(43,y(0),14))&&selected.anchorAllows(stop(0),c(43,y(0),13))&&!selected.anchorAllows(stop(0),c(44,y(0),13)),"exact revision and anchor required");return selected;
    }
    private static final LiftFleet.EvidencePort PHYSICAL=(check,action,service,car,affected,custody)->Proof.PHYSICAL;
    private static final LiftFleet.AccessPolicy POLICY=new LiftFleet.AccessPolicy(){public boolean allowed(com.simblocktower.foundation.person.PersonRegistry.Person p,Service s){return false;}public boolean allowedPlayer(UUID p,Service s){return true;}};
    private static MutationIntent intent(CellGroup g,CellGroup.Delta d){return new MutationIntent(g.id(),g.tower(),d.key(),d.revision(),d.before(),d.after());}
    private static void permission(BusinessEconomySuite.H h,CanonicalMobilityScope scope)throws Exception{
        var effects=new CanonicalMobilityScope.Effects(h.r,scope);
        h.run(()->h.r.lifts.planReconcile(h.r.lifts.action(CAR).orElseThrow(),PHYSICAL));
        h.run(()->h.r.lifts.planPlayerQueue(id(77),SERVICE,FIRST,SECOND,POLICY,PHYSICAL));
        h.run(()->h.r.lifts.planDispatch(h.r.lifts.action(CAR).orElseThrow(),POLICY,PHYSICAL));
        var g=h.r.stationDoorGroup(h.r.lifts.action(CAR).orElseThrow(),false).orElseThrow();var d=g.cells().stream().filter(CellGroup.Delta::changes).findFirst().orElseThrow();var i=intent(g,d);
        ok(scope.owns(g)&&h.r.fleetProjectionCurrent(g,false),"existing owner derives actual opening group");ok(!effects.permits(i),"no effect authority outside gateway window");
        var forged=new CellGroup(new OperationId(id(9991)),g.tower(),g.subject(),g.revision(),g.session(),g.epoch(),g.command(),g.cells());
        ok(h.run(()->effects.execute(forged,false,NO_OBSERVE,()->{throw new AssertionError("forged group callback");})).code()==WorldMutationGateway.Code.PENDING,"same footprint wrong operation refused");
        var initial=new CellGroup(g.id(),g.tower(),g.subject(),g.revision(),g.session(),g.epoch(),InitialDoorPlacement.COMMAND,g.cells());
        ok(h.run(()->effects.execute(initial,false,NO_OBSERVE,()->{throw new AssertionError("initial construction callback");})).code()==WorldMutationGateway.Code.PENDING,"ordinary scope cannot arm initial door placement");
        h.reject(()->effects.execute(g,false,NO_OBSERVE,()->{if(!effects.permits(i))throw new AssertionError("permission not armed");throw new IllegalArgumentException("injected failure");}));
        ok(!effects.permits(i),"exception clears armed window");
        int[] writes={0};var port=new CellGroup.Port(){
            public Observation observe(CellKey k){return h.world.observe(k);}
            public boolean ready(CellGroup group,Map<CellKey,Observation> samples){
                for(var delta:group.cells()){
                    if(!samples.get(delta.key()).equals(observe(delta.key()))||!delta.before().equals(samples.get(delta.key()).fingerprint()))return false;
                    if(delta.changes()&&!effects.permits(intent(group,delta)))return false;
                }
                return true;
            }
            public WriteResult compareWrite(CellGroup group,Map<CellKey,Observation> samples){
                if(!ready(group,samples))return WriteResult.REFUSED_NO_WRITE;
                ok(effects.permits(i),"exact group mutation permitted only during gateway effect");
                ok(!effects.permits(new MutationIntent(i.id(),i.tower(),i.cell(),i.expectedRevision()+1,i.before(),i.after())),"wrong revision refused");
                ok(!effects.permits(new MutationIntent(i.id(),i.tower(),i.cell(),i.expectedRevision(),i.before(),"glass")),"wrong target refused");
                ok(!effects.permits(new MutationIntent(i.id(),i.tower(),c(48,65,13),i.expectedRevision(),"air","stone")),"foreign cell refused");
                for(var delta:group.cells())if(delta.changes()){h.world.blocks.put(delta.key(),delta.after());writes[0]++;}return WriteResult.APPLIED;
            }
        };
        ok(h.run(()->effects.execute(g,false,NO_OBSERVE,()->h.r.world.planGroupAdvance(g,port))).reason().equals("GROUP_ATTEMPT_DURABLE")&&writes[0]==0,"exact permission preserves durable attempt before effect");
        ok(!effects.permits(i),"attempt ACK cannot retain permission");
        ok(h.run(()->effects.execute(g,false,NO_OBSERVE,()->h.r.world.planGroupAdvance(g,port))).reason().equals("GROUP_PHYSICAL_READBACK_CONFIRMED")&&writes[0]==4,"actual gateway effect confirms four leaves in synthetic world");
        ok(!effects.permits(i)&&scope.current(h.r,NO_OBSERVE),"receipt retains logical scope but never native permission");
        ok(h.run(()->effects.execute(g,false,NO_OBSERVE,()->{throw new AssertionError("old projection callback");})).code()==WorldMutationGateway.Code.PENDING,"old before-state cannot rearm completed group");
    }
    private static void driverFence()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h);var driver=h.r.driver(new SimulationDriver.Ports(s->false,(o,p,t)->CashTypes.RevenueProof.UNKNOWN,(a,n)->false,(p,t)->false),Set.of(Mode.WALK),64);
            var live=new java.util.concurrent.atomic.AtomicBoolean(true);driver.installRunGuard(live::get);
            driver.pump(100,1000);ok(h.lane.metrics().queued()>0,"driver queued owner command");long seq=h.r.sequence();live.set(false);
            var result=driver.pump(100,1000);ok(result.state()==SimulationDriver.State.HALTED&&h.r.sequence()==seq&&h.lane.idle(),"revocation before queued planning prevents durable advance");
        }
    }
    public static void main(String[] args)throws Exception{
        var dir=Path.of(args[0]);Files.createDirectories(dir);var journal=dir.resolve("journal");Map<CellKey,String> blocks;CanonicalMobilityScope original;
        try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){original=qualify(h);permission(h,original);blocks=Map.copyOf(h.world.blocks);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){
            ok(CanonicalMobilityScope.select(h.r,NO_OBSERVE).filter(original::equals).isPresent()&&!h.r.lifts.reconciled(SERVICE),"actual journal replay selects same scope without cabin arming");
            long seq=h.r.sequence();int[] watches={0};h.world.blocks.putAll(blocks);var withheld=c(40,65,18);h.world.unloaded.add(withheld);
            try(var a=StationAccessAttachment.restore(h.r,h.lane,h.world,SERVICE,cells->{watches[0]++;return ()->watches[0]--;},0).orElseThrow()){
                ok(watches[0]==1&&a.currentPlan().isEmpty(),"startup waits for later actual Post");a.post(1);ok(a.currentPlan().isEmpty(),"unloaded room prevents attachment");
                h.world.unloaded.remove(withheld);a.post(2);ok(a.currentPlan().filter(original.stations()::equals).isPresent()&&h.r.sequence()==seq,"fresh full-volume room readback enables exact composition, no write");
                h.run(()->h.r.roomInputs.planSuspendProfile(section(1),1));ok(!original.current(h.r,NO_OBSERVE)&&a.currentPlan().isEmpty()&&watches[0]==0,"review suspension revokes old scope and releases preparation");
                ok(h.r.lifts.service(SERVICE).isPresent()&&!h.r.lifts.reconciled(SERVICE),"revocation retains original durable Fleet state");
            }
        }
        driverFence();System.out.println("CANONICAL_MOBILITY_SCOPE_CHECKS="+checks);
    }
}
