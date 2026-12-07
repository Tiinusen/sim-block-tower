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
/** Actual existing transit/build/route/commission/profile/Fleet owners; synthetic physical port, no native witness. */
public final class TransitCommissioningCheck {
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
    private static final WorldCellsPort NO_OBSERVE=new WorldCellsPort(){
        public Observation observe(CellKey c){throw new AssertionError("logical selection observed world");}
        public WriteResult compareWrite(MutationIntent i,Observation o){throw new AssertionError("logical selection wrote world");}
    };
    private static RoomVolumeReadback readback(BusinessEconomySuite.H h,Section s,int f){
        var nodes=List.of(h.r.routes.node(stop(f)).orElseThrow(),h.r.routes.node(corridor(f)).orElseThrow());
        var edges=List.of(h.r.routes.edge(entry(f)).orElseThrow(),h.r.routes.edge(onward(f)).orElseThrow());
        var path=List.of(c(43,y(f),15),c(43,y(f),14),c(43,y(f),13));
        return new RoomVolumeReadback(new RoomVolumeReadback.Profile("station-transit-v1",s,Map.of(c(48,y(f),13),"air"),nodes,edges,Map.of(entry(f),path,onward(f),path.reversed())),h.r.builds,h.r.routes,h.r.world,h.world);
    }
    private static StationAccessProfile.Stop buildRoom(BusinessEconomySuite.H h,int f)throws Exception{
        var specs=new ArrayList<Spec>();var walk=new HashSet<CellKey>();var exit=new ArrayList<CellKey>();var through=new HashSet<CellKey>();
        for(int dy=-1;dy<=1;dy++)for(int x=40;x<=46;x++)for(int z=13;z<=18;z++)specs.add(new Spec(c(x,y(f)+dy,z),dy==-1?"stone":"air",List.of()));
        for(int x=40;x<=46;x++)for(int z=13;z<=18;z++){var k=c(x,y(f),z);walk.add(k);if(z>=16)exit.add(k);if(x>=41&&x<=42&&z<=15)through.add(k);}
        var s=new Section(section(f),TOWER,Kind.TRANSIT,Policy.STRICT,specs);var external=new Section(id(80+f),TOWER,Kind.TRANSIT,Policy.STRICT,List.of(new Spec(c(48,y(f),13),"air",List.of())));
        var i=RoomCommissioning.Intent.transit(s.id(),TOWER,room(f),List.of(stop(f),corridor(f)));var p=readback(h,s,f);
        h.run(()->h.r.builds.planRegister(s));h.run(()->h.r.commissioning.planDeclare(i));
        ok(!h.run(()->h.r.commissioning.planStep(s.id(),h.world,x->true)).progressed(),"generic positive qualification cannot commission transit floor "+f);
        ok(!h.run(()->h.r.roomInputs.planCommissionTransit(p,h.world)).progressed(),"pending section cannot commission floor "+f);
        h.reject(()->Transition.of(true,Event.of("commission.phase.v1",s.id(),RoomCommissioning.Phase.COMMISSIONED)));
        ok(h.r.commissioning.view(s.id()).orElseThrow().phase()==RoomCommissioning.Phase.WAITING,"phase-only frame rejected floor "+f);
        finish(h,s,h.world);ok(!h.run(()->h.r.roomInputs.planCommissionTransit(p,h.world)).progressed(),"unmanaged external dependency denied floor "+f);
        h.run(()->h.r.builds.planRegister(external));finish(h,external,h.world);
        var foot=c(43,y(f),14);h.world.unloaded.add(foot);ok(!h.run(()->h.r.roomInputs.planCommissionTransit(p,h.world)).progressed(),"unloaded walk denied floor "+f);h.world.unloaded.remove(foot);
        h.world.blocks.put(foot,"stone");ok(!h.run(()->h.r.roomInputs.planCommissionTransit(p,h.world)).progressed(),"blocked walk denied floor "+f);h.world.blocks.put(foot,"air");
        ok(!h.run(()->h.r.roomInputs.planCommissionTransit(p,NO_OBSERVE)).progressed(),"foreign observation port denied floor "+f);
        long seq=h.r.sequence();ok(h.run(()->h.r.roomInputs.planCommissionTransit(p,h.world)).progressed()&&h.r.sequence()==seq+1,"actual reviewed transit commission and binding one frame floor "+f);
        ok(h.r.roomInputs.profileState(s.id()).filter(v->v.active()&&v.generation()==1&&v.identity().equals(p.profileIdentity())).isPresent(),"durable exact profile floor "+f);
        ok(h.r.offices.office(room(f)).isEmpty()&&h.r.services.room(room(f)).isEmpty()&&h.r.hotels.room(room(f)).isEmpty()&&h.r.condos.unit(room(f)).isEmpty()&&h.r.roomInputs.lastFact(s.id()).isEmpty(),"no invented business or observation fact floor "+f);
        return new StationAccessProfile.Stop(stop(f),List.of(c(44,y(f),13),c(45,y(f),13),c(46,y(f),13)),exit,through,walk,new Leg(entry(f),1),new Leg(onward(f),1),new StationAccessProfile.RoomBinding(s.id(),room(f),p.profileIdentity(),1));
    }
    private static CanonicalMobilityScope qualify(BusinessEconomySuite.H h)throws Exception{
        setup(h);var p=new InitialDoorConstructionCheck.PairPort(h.world);for(var s:InitialShaftConstructionPlan.derive(PROPOSAL).sections()){h.run(()->h.r.builds.planRegister(s));finish(h,s,p);}
        var commissioning=new InitialShaftCommissioning(h.r);ok(h.run(()->commissioning.planRegisterConstruction(PROPOSAL,p,x->true)),"actual canonical shaft construction handover");
        var stops=new ArrayList<StationAccessProfile.Stop>();for(int f=0;f<3;f++)stops.add(buildRoom(h,f));
        ok(CanonicalMobilityScope.select(h.r,NO_OBSERVE).isEmpty(),"commissions alone do not grant Fleet station access");
        var profile=new StationAccessProfile(SERVICE,PALETTE,stops);h.run(()->h.r.stationAccessCommissioning.planRegister(profile,p));
        var scope=CanonicalMobilityScope.select(h.r,NO_OBSERVE).orElseThrow();ok(scope.stations().access().equals(profile)&&!h.r.lifts.reconciled(SERVICE),"exact ordinary mobility scope from three actual transit commissions, no cabin proof");
        ok(h.r.stationAccessCommissioning.currentPlan(SERVICE,h.world).filter(scope.stations()::equals).isPresent(),"all three current volumes qualify existing station owner");
        return scope;
    }
    private static void replayFailures(Path journal)throws Exception{
        List<Transaction> frames;try(var f=new FileJournal(journal)){frames=f.readAll();}
        int index=0;while(!frames.get(index).events().stream().anyMatch(e->e.kind().equals("room.input.bind-commission.v1")))index++;
        var valid=frames.get(index);ok(valid.events().size()==2&&valid.events().stream().anyMatch(e->e.kind().equals("commission.phase.v1")),"persisted exact two-event transit commission");
        for(boolean remove:List.of(false,true)){
            var events=new ArrayList<Event>();for(var e:valid.events()){if(!e.kind().equals("room.input.bind-commission.v1")){events.add(e);continue;}if(!remove){var fields=new ArrayList<>(e.fields());fields.set(3,"0".repeat(64));events.add(new Event(e.kind(),fields));}}
            var disk=new FoundationSuite.Disk();disk.frames.addAll(frames.subList(0,index));disk.frames.add(new Transaction(valid.sequence(),events));boolean rejected=false;try(var r=new SimulationRoot(disk)){}catch(RuntimeException|java.io.IOException ex){rejected=true;}
            ok(rejected,remove?"replay rejects phase without reviewed transit binding":"replay rejects forged reviewed route digest");
        }
    }
    public static void main(String[] args)throws Exception{
        var dir=Path.of(args[0]);Files.createDirectories(dir);var journal=dir.resolve("journal");var cp=dir.resolve("checkpoint");Map<CellKey,String> blocks;CanonicalMobilityScope original;
        try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){original=qualify(h);blocks=Map.copyOf(h.world.blocks);}
        replayFailures(journal);
        try(var r=new SimulationRoot(new FileJournal(journal))){ok(CanonicalMobilityScope.select(r,NO_OBSERVE).filter(original::equals).isPresent()&&!r.lifts.reconciled(SERVICE),"journal restores exact scope without movement authority");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){h.world.blocks.putAll(blocks);ok(CanonicalMobilityScope.select(h.r,NO_OBSERVE).filter(original::equals).isPresent(),"checkpoint restores transit commission and reviewed guard");
            h.world.unloaded.add(c(48,65,13));ok(h.r.stationAccessCommissioning.currentPlan(SERVICE,h.world).isEmpty(),"external observation loss blocks station current plan");h.world.unloaded.clear();
            h.run(()->h.r.routes.planChange(entry(0),1,2,true));ok(!original.current(h.r,NO_OBSERVE)&&h.r.roomInputs.resolveBoundProfile(section(0),NO_OBSERVE).isEmpty(),"route revision invalidates exact transit scope without automatic reprofile");
            var updated=readback(h,h.r.builds.section(section(0)).orElseThrow(),0);h.run(()->h.r.roomInputs.planSuspendProfile(section(0),1));
            h.run(()->h.r.roomInputs.planReviewProfile(updated,2));ok(h.r.roomInputs.profileState(section(0)).filter(s->s.active()&&s.identity().equals(updated.profileIdentity())).isPresent(),"explicit review updates transit recipe under existing lifecycle");
            ok(CanonicalMobilityScope.select(h.r,NO_OBSERVE).isEmpty(),"old Fleet binding cannot inherit reviewed transit generation");}
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(CanonicalMobilityScope.select(r,NO_OBSERVE).isEmpty()&&r.lifts.service(SERVICE).isPresent(),"replay retains stale Fleet identity and no automatic access");}
        System.out.println("TRANSIT_COMMISSIONING_CHECKS="+checks);
    }
}
