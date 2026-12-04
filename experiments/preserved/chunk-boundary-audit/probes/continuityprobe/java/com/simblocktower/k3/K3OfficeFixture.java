package com.simblocktower.k3;

import com.simblocktower.foundation.OfficeProbeLayout;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.person.TripCoordinator;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.world.WorldCellsPort;
import com.simblocktower.neoforge.ServerFoundationRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import java.util.*;
import java.util.function.*;

/** Test-only paired office fixture. Real room/section/lease/trip reducers and real current
 * room geometry. Reception is a one-block fixture and key/acceptance/body/travel evidence is
 * explicitly synthetic; neither physical NPC work nor an operational certificate is claimed. */
final class K3OfficeFixture {
    static final String DIM="minecraft:overworld";
    static final long FIRST_DUE=1000, RENT=1000;
    final long interval;
    final ServerFoundationRuntime rt;final ServerLevel level;final CellKey origin;final TowerId tower;
    final OfficeProbeLayout layout;final RoomVolumeReadback readback;final BlockState lower,upper;
    private final List<CellKey> chunkAnchors;
    final Section receptionSection;final ReceptionBook.Layout reception;final List<Node> extraNodes;
    private final long base;private final Actor host,member;private final UUID staff,manager;
    private static UUID id(long n){return new UUID(0x5342544b33L,n);}
    K3OfficeFixture(ServerFoundationRuntime rt,ServerLevel level,int x,int y,int z,long base){
        this(rt,level,x,y,z,base,FIRST_DUE);
    }
    K3OfficeFixture(ServerFoundationRuntime rt,ServerLevel level,int x,int y,int z,long base,long interval){
        if(interval<1000)throw new IllegalArgumentException("fixture interval");this.interval=interval;
        this.rt=rt;this.level=level;this.base=base;origin=new CellKey(DIM,x,y,z);tower=new TowerId(id(base+1));host=new Actor(id(2),true);member=new Actor(id(base+3),false);staff=id(base+31);manager=id(base+33);
        lower=Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.WEST).setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER);upper=lower.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER);
        layout=OfficeProbeLayout.create(tower,id(base+4),id(base+5),origin,"foreign:"+lower,"foreign:"+upper);
        var profile=layout.functionalDoor("foreign:"+lower.setValue(DoorBlock.OPEN,true),"foreign:"+upper.setValue(DoorBlock.OPEN,true));
        readback=new RoomVolumeReadback(profile,rt.root.builds,rt.root.routes,rt.root.world,rt.port);
        readback.expected().keySet().forEach(rt.port::watch);
        var anchors=new HashMap<com.simblocktower.foundation.world.ChunkObservationGate.Key,CellKey>();
        for(var c:readback.expected().keySet())anchors.putIfAbsent(new com.simblocktower.foundation.world.ChunkObservationGate.Key(c.dimension(),c.x()>>4,c.z()>>4),c);
        chunkAnchors=List.copyOf(anchors.values());
        // Rental station shares the corridor; other station anchors and the reception proof cell are outside the profile.
        var nodes=new ArrayList<Node>();var ids=new ArrayList<UUID>();ids.add(profile.nodes().getFirst().id());
        for(int i=0;i<5;i++){var n=new Node(id(base+20+i),tower,new CellKey(DIM,x+7+i,y+1,z+5),NodeKind.INTERIOR);nodes.add(n);ids.add(n.id());}
        extraNodes=List.copyOf(nodes);var recCell=new CellKey(DIM,x+7,y,z+5);rt.port.watch(recCell);
        receptionSection=new Section(id(base+30),tower,Kind.RECEPTION,Policy.STRICT,List.of(new Spec(recCell,"stone",List.of())));
        reception=new ReceptionBook.Layout(tower,receptionSection.id(),ids.subList(0,4),ids.get(4),ids.get(5));
    }
    boolean fixtureManager(UUID person){return manager.equals(person);}
    UUID room(){return layout.office().room();}
    CashTypes.SourceKey key(){return new CashTypes.SourceKey(room(),1);}
    OfficeBook.Office office(){return rt.root.offices.office(room()).orElseThrow();}
    private boolean matches(CellKey c,String f){var o=rt.port.observe(c);return o.availability()==WorldCellsPort.Availability.ENTITY_TICKING&&f.equals(o.fingerprint());}
    private static BlockPos pos(CellKey c){return new BlockPos(c.x(),c.y(),c.z());}
    boolean ready(){return readback.expected().keySet().stream().allMatch(c->rt.port.observe(c).availability()==WorldCellsPort.Availability.ENTITY_TICKING)&&rt.port.observe(receptionSection.specs().getFirst().cell()).availability()==WorldCellsPort.Availability.ENTITY_TICKING;}
    boolean absent(){return chunkAnchors.stream().allMatch(rt.port::actuallyAbsent);}
    private void set(CellKey c,BlockState b,int flags){var p=pos(c);require(level.getChunkSource().getChunkNow(c.x()>>4,c.z()>>4)!=null&&level.isPositionEntityTicking(p),"fixture write outside ticking chunk");
        if(!level.getBlockState(p).equals(b))require(level.setBlock(p,b,flags),"fixture write refused: "+c);}
    void create(){create(Set.of());}
    void create(Set<CellKey> missing){
        for(var c:readback.expected().keySet())require(matches(c,"air"),"fixture not empty "+c);
        var rec=receptionSection.specs().getFirst().cell();require(matches(rec,"air"),"reception fixture not empty");
        for(var e:readback.expected().entrySet())if(e.getValue().equals("stone")&&!missing.contains(e.getKey()))set(e.getKey(),Blocks.STONE_BRICKS.defaultBlockState(),3);
        set(layout.desk(),Blocks.IRON_BLOCK.defaultBlockState(),3);set(layout.doorLower(),lower,2);set(layout.doorUpper(),upper,3);set(rec,Blocks.STONE_BRICKS.defaultBlockState(),3);
    }
    boolean exact(){return exact(Set.of());}
    boolean exact(Set<CellKey> missing){return readback.expected().entrySet().stream().allMatch(e->matches(e.getKey(),missing.contains(e.getKey())?"air":e.getValue()))&&matches(receptionSection.specs().getFirst().cell(),"stone");}
    void door(boolean open){set(layout.doorLower(),lower.setValue(DoorBlock.OPEN,open),2);set(layout.doorUpper(),upper.setValue(DoorBlock.OPEN,open),3);}
    void foreignEdit(){set(layout.corridor(),Blocks.OBSIDIAN.defaultBlockState(),3);}
    void restoreFixtureCorridor(){require(foreignPreserved(),"refuse to restore anything but explicit fixture obsidian");set(layout.corridor(),Blocks.AIR.defaultBlockState(),3);}
    boolean foreignPreserved(){return matches(layout.corridor(),"obsidian");}
    private boolean qualification(Section s){return s.equals(receptionSection)?rt.root.builds.physicallyCurrent(s.id(),rt.port):readback.current(s);}
    private static void require(boolean b,String why){if(!b)throw new IllegalStateException(why);}
    void enqueue(K3RoomProbe run,boolean first){
        enqueueBuild(run,first,Set.of());enqueueCommission(run,first);enqueueLease(run,first,false);
    }
    void enqueueBuild(K3RoomProbe run,boolean first,Set<CellKey> missing){
        var r=rt.root;var section=layout.profile().section();String prefix=first?"A ":"B ";
        run.step(prefix+"world observation ready",this::ready);run.action(prefix+"fresh fixture construction",()->create(missing));run.step(prefix+"exact fixture readback",()->exact(missing));
        run.command(prefix+"issue Core",()->r.towers.planIssue(host,tower.value(),member.player()),v->require(v,"issue"));
        var placement=new Placement(new CellKey(DIM,origin.x()-1,origin.y(),origin.z()-1),Facing.NORTH,new Template(20,10,5,10),new HeightLimits(level.getMinY(),320));
        run.command(prefix+"place Core",()->r.towers.planPlace(member,tower.value(),0,"K3 office "+prefix.trim(),placement),v->require(v,"place"));
        // Explicit fixture clock origin, common across both towers. Advance only through ordinary reducer.
        if(first)run.command("start common logical fixture clock",()->r.towers.planStart(host,0),v->require(v,"start"));
        for(var n:layout.profile().nodes())run.command(prefix+"route node "+n.id(),()->r.routes.planNode(n),v->require(v,"node"));
        for(var n:extraNodes)run.command(prefix+"route node "+n.id(),()->r.routes.planNode(n),v->require(v,"node"));
        for(var e:layout.profile().edges())run.command(prefix+"route edge "+e.id(),()->r.routes.planEdge(e),v->require(v,"edge"));
        for(var s:List.of(section,receptionSection)){
            run.command(prefix+"declare build plan "+s.id(),()->r.builds.planRegister(s),v->require(v.pending()==s.specs().size(),"plan count"));
            for(var spec:s.specs())if(!missing.contains(spec.cell()))run.step(prefix+"verify cell "+spec.cell(),verifyCell(s,spec));
        }
        run.command(prefix+"declare office commission",()->r.commissioning.planDeclare(RoomCommissioning.Intent.office(layout.office())),v->require(v.phase()==RoomCommissioning.Phase.WAITING,"intent"));
    }
    void enqueueCommission(K3RoomProbe run,boolean first){
        var r=rt.root;var section=layout.profile().section();String prefix=first?"A ":"B ";
        run.action(prefix+"loaded closed door qualified",()->require(readback.current(section),"closed room unqualified"));
        run.action(prefix+"loaded open door qualified",()->{door(true);require(readback.current(section),"normal open door unqualified");door(false);});
        run.command(prefix+"ordinary office commission",()->r.commissioning.planStep(section.id(),rt.port,readback),v->require(v.progressed()&&office().phase()==OfficeBook.Phase.AVAILABLE,"room not commissioned"));
    }
    void enqueueLease(K3RoomProbe run,boolean first,boolean driverActive){
        enqueueReception(run,first);enqueueOfficeLease(run,first,driverActive,this::qualification);
    }
    void enqueueReception(K3RoomProbe run,boolean first){
        var r=rt.root;String prefix=first?"A ":"B ";
        run.command(prefix+"register fixture reception",()->r.reception.planRegister(reception,this::qualification),v->require(v,"reception registration"));
        UUID rental=reception.station(ReceptionBook.Role.RENTAL);
        run.command(prefix+"fixture rental identity",()->r.people.planCreate(staff,"K3 rental fixture",Depth.PERSISTENT,rental),v->require(v.id().equals(staff),"staff"));
        run.command(prefix+"fixture rental employment",()->r.people.planEmployment(staff,r.people.require(staff).revision(),new Job(Employment.TOWER,tower,ReceptionBook.Role.RENTAL.name())),v->require(v.job().tower().equals(tower),"employment"));
        run.command(prefix+"fixture rental post",()->r.reception.planAssign(tower,ReceptionBook.Role.RENTAL,staff,0),v->require(v.person().equals(staff),"post"));
        run.command(prefix+"fixture manager identity",()->r.people.planCreate(manager,"K3 manager fixture",Depth.VISITOR,rental),v->require(v.id().equals(manager),"manager"));
    }
    void enqueueOfficeLease(K3RoomProbe run,boolean first,boolean driverActive,ReceptionBook.Qualification qualification){
        var r=rt.root;String prefix=first?"A ":"B ";
        run.command(prefix+"fixture logical key checkout",()->r.offices.planCheckout(room(),office().revision(),member,qualification,(p,n)->true,(a,b,c,d)->true),v->require(v.phase()==OfficeBook.Phase.LOANED,"checkout"));
        run.command(prefix+"fixture logical key acceptance",()->r.offices.planAccept(room(),office().revision(),office().keyGeneration(),member,manager,new OfficeBook.Terms(RENT,interval,interval,"k3-fixture-only"),qualification,(a,b,c)->true,(a,b,c,d)->true),v->require(v.phase()==OfficeBook.Phase.MOVING_IN,"lease"));
        run.command(prefix+"fixture route to office",()->r.offices.planMoveIn(room(),office().revision(),Set.of(Mode.WALK),128),v->require(v.person().equals(manager),"move"));
        // Rental is the declared corridor, so this profile has exactly one route leg.
        if(driverActive)run.step(prefix+"ordinary driver fixture arrival",()->r.trips.trip(manager).isEmpty()&&r.people.require(manager).anchor().equals(layout.office().anchor()));
        else{run.command(prefix+"advance to logical arrival",()->r.calendar.planAdvance(r.trips.trip(manager).orElseThrow().due(),10000,false),v->require(v<interval,"arrival before rent"));
        run.command(prefix+"fixture logical arrival",()->{var t=r.trips.trip(manager).orElseThrow();return r.trips.planOffscreen(manager,t.serial(),t.index(),(a,b)->true);},v->require(v.status()==TripCoordinator.Status.ARRIVED&&r.trips.trip(manager).isEmpty(),"logical arrival"));}
        run.command(prefix+"activate fixture lease",()->r.offices.planActivate(room(),office().revision(),qualification,(p,n)->true),v->require(v.phase()==OfficeBook.Phase.ACTIVE&&r.calendar.series(OfficeBook.rentSeries(room())).orElseThrow().due().orElseThrow()==(driverActive?2*interval:interval),"active lease"));
    }
    private BooleanSupplier verifyCell(Section s,Spec spec){return new BooleanSupplier(){BuildAssignments.Token token;AsyncCommandLane.Ticket<CellWorkDriver.Step> ticket;
        public boolean getAsBoolean(){var root=rt.root;if(token==null)token=root.buildAssignments.assign(id(base+8),tower,s.id(),spec.cell(),10000).orElseThrow();
            if(ticket==null){ticket=rt.lane.submit(()->root.buildExecutor.planStep(token,rt.port,(w,o)->w.cell().equals(spec.cell())&&w.target().equals(o.fingerprint())?CellWorkDriver.Access.ALLOW:CellWorkDriver.Access.DENY)).orElseThrow();return false;}
            if(ticket.state()==AsyncCommandLane.State.QUEUED||ticket.state()==AsyncCommandLane.State.PERSISTING)return false;
            require(ticket.state()==AsyncCommandLane.State.SUCCEEDED,"cell verification "+ticket.state());var result=ticket.value();ticket=null;
            require(result.status()==CellWorkDriver.Status.PROGRESS||result.status()==CellWorkDriver.Status.VERIFIED,"cell proof "+result);return result.status()==CellWorkDriver.Status.VERIFIED;
        }};}
}
