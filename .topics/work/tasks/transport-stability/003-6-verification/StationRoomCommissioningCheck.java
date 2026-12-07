package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.world.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Supplier;

/** Real canonical owners and journal; synthetic block observation and initial shaft proof only. */
public final class StationRoomCommissioningCheck {
    private static UUID id(long n){return new UUID(2027,n);}
    private static final UUID SERVICE=id(2), CAR=id(3);
    private static final TowerId TOWER=new TowerId(id(1));
    private static final Layout LAYOUT=new Layout("world",40,0,Axis.Z_POS,4,5,VerticalReference.STANDING_FEET);
    private static final CabinGeometry.Palette PALETTE=new CabinGeometry.Palette("iron","iron","glass");
    private static int checks;
    private static int y(int f){return 65+5*f;}
    private static CellKey c(int x,int y,int z){return new CellKey("world",x,y,z);}
    private static UUID stop(int f){return id(10+f);}
    private static UUID corridor(int f){return id(20+f);}
    private static UUID entry(int f){return id(30+f);}
    private static UUID onward(int f){return id(40+f);}
    private static UUID section(int f){return id(50+f);}
    private static UUID room(int f){return id(60+f);}
    private static final CellKey UNOWNED=c(40,64,18);
    private static void ok(boolean b,String why){if(!b)throw new AssertionError(why);checks++;System.out.println("PASS "+why);}
    private static StationAccessProfile.Stop access(int f,StationAccessProfile.RoomBinding binding){
        var queue=List.of(c(44,y(f),13),c(45,y(f),13),c(46,y(f),13));
        var exit=new ArrayList<CellKey>();for(int x=40;x<=46;x++)for(int z=16;z<=18;z++)exit.add(c(x,y(f),z));
        var through=new HashSet<CellKey>();for(int x=41;x<=42;x++)for(int z=13;z<=15;z++)through.add(c(x,y(f),z));
        var walk=new HashSet<CellKey>();for(int x=40;x<=46;x++)for(int z=13;z<=18;z++)walk.add(c(x,y(f),z));
        return new StationAccessProfile.Stop(stop(f),queue,exit,through,walk,new Leg(entry(f),1),new Leg(onward(f),1),binding);
    }
    private static StationAccessProfile profile(StationAccessProfile.RoomBinding a,StationAccessProfile.RoomBinding b){return new StationAccessProfile(SERVICE,PALETTE,List.of(access(0,a),access(1,b)));}
    private static void setup(BusinessEconomySuite.H h)throws Exception{
        var host=new Actor(id(0),true);var member=new Actor(id(4),false);
        h.run(()->h.r.towers.planIssue(host,TOWER.value(),member.player()));
        h.run(()->h.r.towers.planPlace(member,TOWER.value(),0,"fixture",new Placement(c(40,64,0),Facing.NORTH,new Template(24,24,5,10),new HeightLimits(-64,320))));
        h.run(()->h.r.towers.planStart(host,0));h.run(()->h.r.floors.planRegister(TOWER,1));
        for(int f=0;f<2;f++){int n=f;
            h.run(()->h.r.routes.planNode(new Node(stop(n),TOWER,c(43,y(n),13),NodeKind.INTERIOR)));
            h.run(()->h.r.routes.planNode(new Node(corridor(n),TOWER,c(43,y(n),15),NodeKind.INTERIOR)));
            h.run(()->h.r.routes.planEdge(new Edge(entry(n),corridor(n),stop(n),Mode.WALK,1,1,true)));
            h.run(()->h.r.routes.planEdge(new Edge(onward(n),stop(n),corridor(n),Mode.WALK,1,1,true)));
        }
        var s=new Service(SERVICE,TOWER,Profile.STANDARD,2,1,10,List.of(new Station(stop(0),y(0)),new Station(stop(1),y(1))));
        h.run(()->h.r.lifts.planRegister(s,CAR,stop(0),LAYOUT,(a,b,c,d)->true));
    }
    private static RoomVolumeReadback buildRoom(BusinessEconomySuite.H h,int f)throws Exception{
        var specs=new ArrayList<Spec>();var external=new HashMap<CellKey,String>();
        for(int dy=-1;dy<=1;dy++)for(int x=40;x<=46;x++)for(int z=13;z<=18;z++){
            var cell=c(x,y(f)+dy,z);String state=dy==-1?"stone":"air";
            if(cell.equals(UNOWNED))external.put(cell,state);else specs.add(new Spec(cell,state,List.of()));
        }
        external.put(c(48,y(f),13),"air");
        var s=new Section(section(f),TOWER,Kind.ROOM,Policy.STRICT,specs);
        var nodes=List.of(h.r.routes.node(stop(f)).orElseThrow(),h.r.routes.node(corridor(f)).orElseThrow());
        var edges=List.of(h.r.routes.edge(entry(f)).orElseThrow(),h.r.routes.edge(onward(f)).orElseThrow());
        var path=List.of(c(43,y(f),15),c(43,y(f),14),c(43,y(f),13));
        var p=new RoomVolumeReadback(new RoomVolumeReadback.Profile("station-fixture-v1",s,external,nodes,edges,Map.of(entry(f),path,onward(f),path.reversed())),h.r.builds,h.r.routes,h.r.world,h.world);
        h.run(()->h.r.builds.planRegister(s));h.run(()->h.r.commissioning.planDeclare(RoomCommissioning.Intent.office(new OfficeBook.Layout(room(f),TOWER,section(f),corridor(f)))));
        h.world.blocks.putAll(p.expected());finish(h,s);
        if(!h.run(()->h.r.commissioning.planStep(s.id(),h.world,p)).progressed())throw new AssertionError("actual room commission");
        return p;
    }
    private static void finish(BusinessEconomySuite.H h,Section section)throws Exception{
        for(var spec:section.specs()){
            var token=h.r.buildAssignments.assign(id(99),section.tower(),section.id(),spec.cell(),1000).orElseThrow();
            for(int i=0;i<8;i++){var r=h.run(()->h.r.buildExecutor.planStep(token,h.world,(w,o)->CellWorkDriver.Access.ALLOW));if(r.status()==CellWorkDriver.Status.VERIFIED)break;if(i==7)throw new AssertionError("fixture build confirmation "+r);}
        }
    }
    private static StationAccessProfile.RoomBinding binding(RoomVolumeReadback p,int f,long generation){return new StationAccessProfile.RoomBinding(section(f),room(f),p.profileIdentity(),generation);}
    private static void reject(BusinessEconomySuite.H h,Supplier<Transition<?>> p,String why)throws Exception{
        long seq=h.r.sequence();h.reject(p);ok(h.r.sequence()==seq&&h.r.lifts.stationAccess(SERVICE).isEmpty(),why);
    }
    private static WorldCellsPort blockDataOnly(FoundationSuite.World world){return new WorldCellsPort(){
        public Observation observe(CellKey c){var o=world.observe(c);return new Observation(Availability.BLOCK_DATA,o.fingerprint(),o.generation());}
        public WriteResult compareWrite(MutationIntent i,Observation o){throw new AssertionError("read-only station proof attempted write");}
    };}
    private static WorldCellsPort noObservation(){return new WorldCellsPort(){
        public Observation observe(CellKey c){throw new AssertionError("logical plan attempted physical observation");}
        public WriteResult compareWrite(MutationIntent i,Observation o){throw new AssertionError("logical plan attempted write");}
    };}
    public static void main(String[] args)throws Exception{
        var dir=Path.of(args[0]);Files.createDirectories(dir);var journal=dir.resolve("journal");var cp=dir.resolve("checkpoint");
        StationAccessProfile expected;Map<CellKey,String> blocks;
        try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){
            setup(h);ok(h.r.stationAccessCommissioning.currentRooms(SERVICE,h.world).isEmpty(),"no profile no attachment");
            reject(h,()->h.r.stationAccessCommissioning.planRegister(profile(null,null),h.world),"legacy unbound registration refused by canonical coordinator");
            var first=buildRoom(h,0);var second=buildRoom(h,1);var a=binding(first,0,1);var b=binding(second,1,1);expected=profile(a,b);
            reject(h,()->h.r.stationAccessCommissioning.planRegister(expected,h.world),"commissioned but unreviewed rooms not station authority");
            ok(h.r.stationAccessCommissioning.reviewedProposal(expected,noObservation()).isEmpty(),"proposal without reviewed rooms denied");
            h.run(()->h.r.roomInputs.planBindProfile(first));h.run(()->h.r.roomInputs.planBindProfile(second));
            reject(h,()->h.r.stationAccessCommissioning.planRegister(expected,h.world),"observed unmanaged support cannot commission station");
            var support=new Section(id(70),TOWER,Kind.TRANSIT,Policy.STRICT,List.of(new Spec(UNOWNED,"stone",List.of())));
            h.run(()->h.r.builds.planRegister(support));finish(h,support);
            var proposalSeq=h.r.sequence();
            var proposal=h.r.stationAccessCommissioning.reviewedProposal(expected,noObservation()).orElseThrow();
            ok(proposal.access().equals(expected)&&h.r.sequence()==proposalSeq&&h.r.lifts.stationAccess(SERVICE).isEmpty(),"first proposal plans watches without observations or durable registration");
            var wrongGeneration=profile(binding(first,0,2),b);
            reject(h,()->h.r.stationAccessCommissioning.planRegister(wrongGeneration,h.world),"wrong room generation refused");
            ok(h.r.stationAccessCommissioning.reviewedProposal(wrongGeneration,noObservation()).isEmpty(),"wrong generation cannot plan initial watches");
            var wrongIdentity=profile(new StationAccessProfile.RoomBinding(section(0),room(0),"0".repeat(64),1),b);
            reject(h,()->h.r.stationAccessCommissioning.planRegister(wrongIdentity,h.world),"wrong room digest refused");
            var wrongRoom=profile(new StationAccessProfile.RoomBinding(section(0),id(80),a.identity(),1),b);
            reject(h,()->h.r.stationAccessCommissioning.planRegister(wrongRoom,h.world),"wrong room identity refused");
            var original=access(0,a);var queue=List.of(c(43,y(0),14),c(44,y(0),14),c(45,y(0),14));
            var conflict=new StationAccessProfile.Stop(original.station(),queue,original.egress(),original.through(),original.walk(),original.entry(),original.onward(),a);
            reject(h,()->h.r.stationAccessCommissioning.planRegister(new StationAccessProfile(SERVICE,PALETTE,List.of(conflict,access(1,b))),h.world),"reviewed route cannot cross reserved queue");
            reject(h,()->h.r.stationAccessCommissioning.planRegister(expected,blockDataOnly(h.world)),"block data is not loaded physical readback");
            h.world.unloaded.add(UNOWNED);reject(h,()->h.r.stationAccessCommissioning.planRegister(expected,h.world),"unloaded support refused");h.world.unloaded.clear();
            h.world.blocks.put(UNOWNED,"glass");reject(h,()->h.r.stationAccessCommissioning.planRegister(expected,h.world),"changed support refused without repair");h.world.blocks.put(UNOWNED,"stone");
            var events=h.run(()->Transition.done(h.r.stationAccessCommissioning.planRegister(expected,h.world).events()));
            ok(events.size()==2&&events.stream().allMatch(e->e.kind().equals("lift.station.access.v2")&&e.fields().size()==17),"explicit v2 complete room-bound frame");
            reject(h,()->Transition.of(true,List.of(events.getFirst())),"partial v2 frame rejected");
            var v1=new Event("lift.station.access.v1",events.getLast().fields().subList(0,13));
            reject(h,()->Transition.of(true,List.of(events.getFirst(),v1)),"mixed v1 and v2 frame rejected");
            var bad=dir.resolve("partial-journal");Files.copy(journal,bad);
            try(var store=new FileJournal(bad)){store.readAll();store.append(new JournalStore.Transaction(h.r.sequence()+1,List.of(events.getFirst())));}
            boolean failed=false;try(var r=new SimulationRoot(new FileJournal(bad))){throw new AssertionError("partial persisted v2 frame accepted");}catch(IllegalArgumentException ex){failed=true;}
            ok(failed,"physical journal replay rejects partial v2 frame");
            ok(h.run(()->h.r.stationAccessCommissioning.planRegister(expected,h.world)),"room-bound station registered through actual owners");
            ok(h.r.stationAccessCommissioning.currentRooms(SERVICE,h.world).orElseThrow().equals(List.of(first.profile(),second.profile())),"exact current reviewed room profiles resolve");
            var watch=h.r.stationAccessCommissioning.reviewedPlan(SERVICE,noObservation()).orElseThrow();
            var cells=new HashSet<CellKey>(first.expected().keySet());cells.addAll(second.expected().keySet());
            ok(watch.equals(proposal)&&watch.cells().equals(cells)&&watch.access().equals(expected),"logical watch plan exact complete footprint without observation");
            ok(h.r.stationAccessCommissioning.currentPlan(SERVICE,h.world).orElseThrow().equals(watch),"fresh physical plan matches reviewed watch plan");
            h.world.unloaded.add(UNOWNED);ok(h.r.stationAccessCommissioning.reviewedPlan(SERVICE,noObservation()).orElseThrow().equals(watch)&&h.r.stationAccessCommissioning.currentPlan(SERVICE,h.world).isEmpty(),"logical plan does not grant unloaded physical authority");h.world.unloaded.clear();
            long registeredSeq=h.r.sequence();
            ok(!h.run(()->h.r.stationAccessCommissioning.planRegister(expected,noObservation()))&&h.r.sequence()==registeredSeq,"exact registered retry has no new write or physical grant");
            ok(!h.r.lifts.reconciled(SERVICE)&&h.world.writes==0,"registration never reconciles cabin or writes world");
            blocks=Map.copyOf(h.world.blocks);
        }
        try(var r=new SimulationRoot(new FileJournal(journal))){
            ok(r.lifts.stationAccess(SERVICE).orElseThrow().equals(expected),"v2 exact journal replay");
            ok(r.stationAccessCommissioning.reviewedPlan(SERVICE,noObservation()).orElseThrow().access().equals(expected),"journal replay restores logical watch plan without observation");
            ok(r.stationAccessCommissioning.currentRooms(SERVICE,new FoundationSuite.World()).isEmpty()&&!r.lifts.reconciled(SERVICE),"replay creates no physical authority");r.exportCheckpoint(cp);
        }
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(h.r.lifts.stationAccess(SERVICE).orElseThrow().equals(expected),"v2 exact checkpoint replay");
            ok(h.r.stationAccessCommissioning.reviewedPlan(SERVICE,noObservation()).isPresent()&&h.r.stationAccessCommissioning.currentRooms(SERVICE,h.world).isEmpty(),"checkpoint logical plan without current loaded proof");
            h.world.blocks.putAll(blocks);ok(h.r.stationAccessCommissioning.currentRooms(SERVICE,h.world).isPresent(),"fresh current profile read after checkpoint");
            var old=h.r.roomInputs.resolveBoundProfile(section(0),h.world).orElseThrow();
            h.run(()->h.r.roomInputs.planSuspendProfile(section(0),1));
            ok(h.r.stationAccessCommissioning.reviewedPlan(SERVICE,noObservation()).isEmpty()&&h.r.stationAccessCommissioning.currentRooms(SERVICE,h.world).isEmpty()&&h.r.lifts.stationAccess(SERVICE).orElseThrow().equals(expected),"suspension blocks attachment not durable lift service");
            h.run(()->h.r.roomInputs.planReviewProfile(old,2));
            ok(h.r.roomInputs.profileState(section(0)).orElseThrow().generation()==3&&h.r.stationAccessCommissioning.reviewedPlan(SERVICE,noObservation()).isEmpty()&&h.r.stationAccessCommissioning.currentRooms(SERVICE,h.world).isEmpty(),"same digest later generation cannot silently replace bound room");
        }
        try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){
            h.world.blocks.putAll(blocks);h.run(()->h.r.routes.planChange(entry(0),1,2,true));
            ok(h.r.stationAccessCommissioning.reviewedPlan(SERVICE,noObservation()).isEmpty()&&h.r.stationAccessCommissioning.currentRooms(SERVICE,h.world).isEmpty()&&h.r.lifts.service(SERVICE).isPresent(),"route revision blocks attachment but keeps service");
        }
        System.out.println("STATION_ROOM_COMMISSIONING_CHECKS="+checks);
    }
}
