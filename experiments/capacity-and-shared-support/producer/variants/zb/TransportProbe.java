package com.simblocktower.transportprobe;

import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.*;
import com.simblocktower.foundation.lift.CabinGeometry.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.person.TripCoordinator;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.world.*;
import com.simblocktower.neoforge.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;

/** Disposable setup only. Production Post owns all body, route, ticket, door and carrier effects.
 * No fixture NPC, NPC pose, arrival/custody ACK or clock advance. One exact external FS4 obstruction/clear stimulus is logged separately. */
@Mod("sbtk3probe")
public final class TransportProbe {
    private static final String DIM="minecraft:overworld";
    private static final int X=1032,Z=1025;
    private static final Path SESSION=Path.of("k3-session.token"),CLAIM=Path.of("k3-session.claimed"),READY=Path.of("k3-auto-exit.ready");
    private static UUID id(long n){return new UUID(0x5342544d3132L,n);}
    private static final TowerId TOWER=new TowerId(id(3));
    private static final UUID SERVICE=id(4),CAR=id(5),PERSON=id(12),SECOND=id(6),BUILDER=id(41);
    private static final LiftFleet.AccessPolicy BOTH=new LiftFleet.AccessPolicy(){public boolean allowed(Person p,Service s){return true;}public boolean allowedPlayer(UUID p,Service s){return true;}};
    private record Step(String label,BooleanSupplier run){}
    private final List<Step> steps=new ArrayList<>();
    private final Map<CellKey,String> expected=new LinkedHashMap<>();
    // Test-world access policy only. The gateway still independently proves the exact
    // committed action, cell revisions, ACK, physical clearance and readback.
    private record Effect(CellKey cell,String before,String after){}
    private final Set<Effect> allowedEffects=new HashSet<>();
    private boolean transportWritesEnabled;
    private long permittedChecks,deniedChecks;
    private String lastDenied="NONE",lastMotion="NONE";
    boolean permitsTransportMutation(MutationIntent i){
        boolean allowed=transportWritesEnabled&&TOWER.equals(i.tower())&&allowedEffects.contains(new Effect(i.cell(),i.before(),i.after()));
        if(allowed)permittedChecks++;else{deniedChecks++;lastDenied=i.toString();}
        return allowed;
    }
    private void allowEffects(Map<CellKey,String> before,Map<CellKey,String> after){
        for(var e:before.entrySet()){var target=after.get(e.getKey());if(target==null)throw new IllegalArgumentException("incomplete effect scope");if(!e.getValue().equals(target))allowedEffects.add(new Effect(e.getKey(),e.getValue(),target));}
    }
    private LiftStepper.Ports observedPorts(){
        var ports=lift.ports(BOTH);
        var observed=new LiftStepper.MotionPort(){
            private Optional<Transition<LiftFleet.Result>> record(Action a,Optional<Transition<LiftFleet.Result>> result){lastMotion=a.phase()+"/"+a.revision()+":"+result.map(t->t.value().toString()).orElse("READY_FOR_DOMAIN_READBACK");return result;}
            public Optional<Transition<LiftFleet.Result>> planMoving(Action a){return record(a,ports.motion().planMoving(a));}
            public Optional<Transition<LiftFleet.Result>> planDock(Action a){return record(a,ports.motion().planDock(a));}
            public Optional<Transition<LiftFleet.Result>> planDockLifecycle(Action a){return record(a,ports.motion().planDockLifecycle(a));}
        };
        return new LiftStepper.Ports(ports.service(),ports.access(),ports.evidence(),observed);
    }
    private final Map<Direction,Car> moving=new EnumMap<>(Direction.class);
    private ServerFoundationRuntime rt;private NativeLiftAccess lift;
    private NativePlayerCarrier carrier;private final NativePlayerCarrier.Wire wire;
    private NativeMovementController motion;private NativeScaffoldAccess scaffolds;
    private Node workA,workB,workC;private Edge bridge,back,column;
    private List<CellKey> bridgeSupports=List.of(),columnSupports=List.of();
    private UUID builderBody;private long builderGen;private boolean parkObserved,restoreObserved,playerRiding,retreatProgress;
    private Action parking,restoring;private Car playerMove;
    private final Set<UUID> retiredSupports=new HashSet<>();
    private final Map<CellKey,UUID> bridgeOriginals=new HashMap<>();
    private final Map<CellKey,UUID> columnOriginals=new HashMap<>();
    private final Map<CellKey,UUID> reverseOriginals=new HashMap<>();
    private final WorksiteBook.SitePort fixtureSites=new WorksiteBook.SitePort(){
        public Optional<UUID> candidate(Person p,Task t){return Optional.of(t.spec().cell().equals(workTarget(workB))?workB.id():t.spec().cell().equals(workTarget(workA))?workA.id():workC.id());}
        public boolean clear(Person p,WorksiteBook.Mandate m){return motion.safeAt(p,rt.root.routes.node(p.anchor()).orElseThrow());}
    };
    private CellKey workTarget(Node n){return cell(n.anchor().x(),n.anchor().y()+1,n.anchor().z()+1);}
    private MinecraftServer server;private ServerLevel level;private ServerPlayer player;
    private String session,startupError;private Path trace;private boolean done,configured;
    private int warmup,joinWait,index,age;private final TransportDeadline deadline=new TransportDeadline();private long heartbeatAt,startAt;private String heartbeatLabel="START";private boolean walkObserved;private final EnumSet<Direction> boarded=EnumSet.noneOf(Direction.class);
    private Node origin,a,b;private Service service;private Layout layout;private Palette palette;private UUID entity;private long generation;
    private final Set<String> seen=new HashSet<>();
    public TransportProbe(IEventBus bus,ModContainer ignored){NativeScaffoldBlock.register(bus);wire=PlayerCarrierNetwork.register(bus,()->carrier);NeoForge.EVENT_BUS.register(this);}
    @SubscribeEvent public void start(ServerStartedEvent e){
        var s=e.getServer();if(!s.isSingleplayer())return;server=s;player=null;rt=null;trace=null;session=null;startupError=null;lift=null;carrier=null;motion=null;scaffolds=null;builderBody=null;builderGen=0;parkObserved=restoreObserved=playerRiding=retreatProgress=false;parking=restoring=null;playerMove=null;retiredSupports.clear();bridgeOriginals.clear();columnOriginals.clear();reverseOriginals.clear();steps.clear();expected.clear();allowedEffects.clear();transportWritesEnabled=false;permittedChecks=deniedChecks=0;lastDenied=lastMotion="NONE";moving.clear();seen.clear();boarded.clear();walkObserved=false;entity=null;generation=0;
        warmup=joinWait=index=age=0;done=configured=false;heartbeatAt=0;startAt=System.nanoTime();heartbeatLabel="START";
        try{
            session=UUID.fromString(Files.readString(SESSION).trim()).toString();Files.writeString(CLAIM,session,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
            var path=s.getWorldPath(LevelResource.ROOT).toRealPath();var saves=Path.of("saves").toRealPath();var dir=Path.of("sbt-k3-evidence");Files.createDirectories(dir);trace=dir.resolve("events-"+session+".tsv");log("SAVE",path.toString());heartbeat();
            require(saves.equals(path.getParent())&&!Files.exists(path.resolve("simblocktower")),"new isolated disposable world required");
            require(s.overworld().getChunkSource().getGenerator().getClass().getSimpleName().toLowerCase(Locale.ROOT).contains("flat"),"Creative Superflat required");
            level=s.overworld();rt=ServerFoundationRuntime.openBound(s,this::permitsTransportMutation,real->real);
            var rules=s.getGameRules();var spawn=net.minecraft.world.level.gamerules.GameRules.SPAWN_MOBS;rules.set(spawn,false,s);require(!rules.get(spawn),"spawn rule");
            log("START","loaded park/revive, guided player and scaffold; fixture initial blocks/topology/actor position only; M1.2 not accepted");
        }catch(Exception ex){startupError=ex.toString();ex.printStackTrace(System.err);}
    }
    @SubscribeEvent public void stop(ServerStoppingEvent e){if(server!=e.getServer())return;
        try{if(lift!=null)lift.close();if(rt!=null){rt.stop();log("STOP","journal drained");}}
        catch(Exception ex){log("STOP_FAILED",ex.toString());ex.printStackTrace(System.err);}finally{rt=null;server=null;}
    }
    @SubscribeEvent public void load(ChunkEvent.Load e){signal(e,true);}
    @SubscribeEvent public void unload(ChunkEvent.Unload e){signal(e,false);}
    private void signal(ChunkEvent e,boolean load){var r=rt;if(r!=null&&e.getLevel() instanceof ServerLevel l){var p=e.getChunk().getPos();r.port.signal(l,p.x(),p.z(),load);}}
    @SubscribeEvent public void tick(ServerTickEvent.Post e){if(server!=e.getServer()||done)return;
        try{
            heartbeat();
            var ps=server.getPlayerList().getPlayers();if(ps.isEmpty()){if(++joinWait>2400||System.nanoTime()-startAt>120*TransportDeadline.SECOND)finish("INCOMPLETE_TIMEOUT","no player");return;}
            if(player==null){player=ps.getFirst();startAt=System.nanoTime();}if(startupError!=null){finish("FAIL_START",startupError);return;}
            require(ps.size()==1&&player==ps.getFirst()&&player.isCreative()&&player.level()==level,"one unchanged Creative overworld player required");
            rt.post();
            if(!configured){if(warmup==0)say("Test startar automatiskt om 10 sekunder.");if(++warmup==200)player.teleportTo(X+10.5,player.getY()+1,Z+25.5);
                if(warmup<240||!readyChunks()){if(warmup>1800||System.nanoTime()-startAt>90*TransportDeadline.SECOND)finish("INCOMPLETE_TIMEOUT","arena chunks unavailable");return;}configure();configured=true;}
            require(index<steps.size(),"no terminal step");var s=steps.get(index);if(age++==0){deadline.start(System.nanoTime());heartbeatLabel=(index+1)+"/"+steps.size()+" "+s.label();heartbeatAt=0;heartbeat();log("STEP",s.label());say("["+(index+1)+"/"+steps.size()+"] "+s.label());}
            boolean ride=s.label().startsWith("actual ");long now=System.nanoTime();
            if(ride&&!rt.lane.metrics().inFlight())deadline.progress(now,progressKey());
            String expired=deadline.expired(now,(ride?120:60)*TransportDeadline.SECOND,(ride?25:60)*TransportDeadline.SECOND);
            if(expired!=null){finish("INCOMPLETE_TIMEOUT",expired+"; "+s.label()+"; "+diagnostic());return;}
            if(age%100==0)log("WAIT_SAMPLE",s.label()+"; "+diagnostic());
            if(rt.lane.metrics().inFlight())return;
            if(s.run().getAsBoolean()){if(!done)log("STEP_DONE",s.label());index++;age=0;}
        }catch(Exception ex){ex.printStackTrace(System.err);finish("FAIL","step="+index+"; "+ex+"; "+diagnostic());}
    }
    private boolean readyChunks(){for(int x=X>>4;x<=(X+17)>>4;x++)for(int z=Z>>4;z<=(Z+25)>>4;z++)if(level.getChunkSource().getChunkNow(x,z)==null)return false;return true;}
    private static CellKey cell(int x,int y,int z){return new CellKey(DIM,x,y,z);}
    private static CellKey dy(CellKey c,int delta){return cell(c.x(),c.y()+delta,c.z());}
    private static BlockPos pos(CellKey c){return new BlockPos(c.x(),c.y(),c.z());}
    private NativeLiftAccess.StationAccess station(Node n){int y=n.anchor().y();var walk=new HashSet<CellKey>();var through=new HashSet<CellKey>();for(int x=X;x<=X+5;x++){through.add(cell(x,y,Z+14));through.add(cell(x,y,Z+15));for(int z=Z+13;z<=Z+17;z++)walk.add(cell(x,y,z));}return new NativeLiftAccess.StationAccess(n.id(),List.of(cell(X+3,y,Z+16),cell(X+4,y,Z+16)),List.of(cell(X,y,Z+17),cell(X+1,y,Z+17)),through,walk);}
    private Car itinerary(Node from,Node to){return new Car(CAR,SERVICE,from.id(),to.id(),Direction.between(from.anchor().y(),to.anchor().y()),Phase.MOVING,1,0);}
    private void sweep(Car c){var p=new Pose(service.station(c.station()).height(),8);while(true){var n=CabinGeometry.step(service,layout,c,p,palette);if(n.isEmpty())return;n.get().expected().keySet().forEach(k->expected.putIfAbsent(k,"air"));allowEffects(n.get().expected(),n.get().target());p=n.get().after().pose();}}
    private static BlockState state(String v){return switch(v){case "air"->Blocks.AIR.defaultBlockState();case "stone"->Blocks.STONE_BRICKS.defaultBlockState();case "iron"->Blocks.IRON_BLOCK.defaultBlockState();case "glass"->Blocks.GLASS.defaultBlockState();default->{var f=v.split(":");require(f.length==5&&f[0].equals("lift-door"),"unknown fixture material");yield Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING,net.minecraft.core.Direction.valueOf(f[1].toUpperCase(Locale.ROOT))).setValue(DoorBlock.HALF,f[3].equals("upper")?DoubleBlockHalf.UPPER:DoubleBlockHalf.LOWER).setValue(DoorBlock.HINGE,f[2].equals("left")?DoorHingeSide.LEFT:DoorHingeSide.RIGHT).setValue(DoorBlock.OPEN,f[4].equals("open")).setValue(DoorBlock.POWERED,false);}};}
    /** A3 v75.3.2 natural surface preflight; only disposable fixture cells. */
    private void paintSurfaceFixture(int feetY){
        int deck=feetY-1;
        require(deck>=level.getMinY()+1&&level.isInWorldBounds(new BlockPos(X+17,feetY+12,Z+25)),"fixture outside build height");
        for(var k:expected.keySet()){
            var at=pos(k);require(level.isPositionEntityTicking(at),"fixture chunk not ticking");
            if(k.y()==deck){
                require(level.getBlockState(at).is(Blocks.GRASS_BLOCK)&&level.getBlockState(new BlockPos(k.x(),deck-1,k.z())).is(Blocks.DIRT),"not pristine natural surface "+k);
            }else require(k.y()>deck&&rt.port.observe(k).fingerprint().equals("air"),"nonempty arena "+k);
        }
        var order=new ArrayList<>(expected.entrySet());order.sort(Comparator.comparingInt(e->e.getKey().y()));
        for(var e:order){var k=e.getKey();if(k.y()==deck||!e.getValue().equals("air"))require(level.setBlock(pos(k),state(e.getValue()),2),"fixture write refused "+k);}
        log("FIXTURE","tower="+TOWER+"; surface="+deck+"; coreY="+deck+"; feetY="+feetY+"; expected="+expected.size()+"; player="+player.getUUID());
    }
    private void configure(){
        int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,X,Z);var root=rt.root;
        origin=new Node(id(9),TOWER,cell(X+5,y,Z+13),NodeKind.INTERIOR);a=new Node(id(10),TOWER,cell(X+2,y,Z+13),NodeKind.INTERIOR);b=new Node(id(11),TOWER,cell(X+2,y+5,Z+13),NodeKind.INTERIOR);
        var walk=new Edge(id(13),origin.id(),a.id(),Mode.WALK,1,1,true);var up=new Edge(id(14),a.id(),b.id(),Mode.LIFT,1,1,true);var down=new Edge(id(15),b.id(),a.id(),Mode.LIFT,1,1,true);
        service=new Service(SERVICE,TOWER,Profile.STANDARD,2,1,400,List.of(new Station(a.id(),y),new Station(b.id(),y+5)));layout=new Layout(DIM,X,Z,Axis.Z_POS,4,5,VerticalReference.STANDING_FEET);palette=new Palette("iron","iron","glass");
        sweep(itinerary(a,b));sweep(itinerary(b,a));expected.putAll(CabinGeometry.shape(service,layout,new Pose(y,8),true,palette).cells());
        var upper=CabinGeometry.dockCells(service,layout,b.id(),palette,true);var absent=CabinGeometry.dockCells(service,layout,b.id(),palette,false);
        expected.putAll(upper);allowEffects(upper,absent);allowEffects(absent,upper);
        var lower=CabinGeometry.dockCells(service,layout,a.id(),palette,true);var lowerAbsent=CabinGeometry.dockCells(service,layout,a.id(),palette,false);allowEffects(lower,lowerAbsent);allowEffects(lowerAbsent,lower);
        var sa=station(a);var sb=station(b);for(var s:List.of(sa,sb)){var d=StationDoor.shape(service,layout,s.station(),false);var opened=StationDoor.shape(service,layout,s.station(),true);allowEffects(d.leaves(),opened.leaves());allowEffects(opened.leaves(),d.leaves());expected.putAll(d.leaves());for(var k:d.supports())expected.put(k,"stone");for(var k:s.walk()){expected.put(dy(k,-1),"stone");expected.put(k,"air");expected.put(dy(k,1),"air");}}
        // Fixed side walls outside moving width, kept out of the managed moving footprint.
        for(int h=y-1;h<=y+8;h++)for(int z=Z;z<=Z+12;z++)for(int x:List.of(X,X+3))expected.put(cell(x,h,z),"stone");
        var support=dy(origin.anchor(),-1);var spec=new Spec(support,"stone",List.of());var section=new Section(id(16),TOWER,Kind.ROOM,Policy.STRICT,List.of(spec));var external=new LinkedHashMap<CellKey,String>();var path=new ArrayList<CellKey>();for(int x=X+5;x>=X+2;x--){var k=cell(x,y,Z+13);path.add(k);for(var c:List.of(k,dy(k,1),dy(k,-1)))if(!c.equals(support))external.put(c,expected.get(c));}
        var profile=new RoomVolumeReadback.Profile("m12-native-transport-v1",section,external,List.of(origin,a),List.of(walk),Map.of(walk.id(),path));
        int wy=y+5;workA=new Node(id(42),TOWER,cell(X+8,wy,Z+19),NodeKind.INTERIOR);workB=new Node(id(43),TOWER,cell(X+12,wy,Z+19),NodeKind.INTERIOR);workC=new Node(id(44),TOWER,cell(X+12,wy+3,Z+19),NodeKind.INTERIOR);
        var workStart=new Node(id(45),TOWER,cell(X+7,wy,Z+19),NodeKind.INTERIOR);
        var startEdge=new Edge(id(46),workStart.id(),workA.id(),Mode.WALK,1,1,true);
        bridge=new Edge(id(47),workA.id(),workB.id(),Mode.WALK,1,1,true);back=new Edge(id(48),workB.id(),workA.id(),Mode.WALK,1,1,true);column=new Edge(id(49),workB.id(),workC.id(),Mode.WALK,1,1,true);
        bridgeSupports=List.of(cell(X+9,wy-1,Z+19),cell(X+10,wy-1,Z+19),cell(X+11,wy-1,Z+19));
        columnSupports=List.of(cell(X+13,wy,Z+19),cell(X+13,wy+1,Z+19),cell(X+13,wy+2,Z+19),cell(X+13,wy+3,Z+19));
        for(var n:List.of(workStart,workA,workB,workC)){expected.put(dy(n.anchor(),-1),"stone");expected.put(n.anchor(),"air");expected.put(dy(n.anchor(),1),"air");}
        // Grounded fixture pillars, outside the scaffold gaps and column.
        for(var n:List.of(workStart,workA,workB))for(int h=y-1;h<wy-1;h++)expected.put(cell(n.anchor().x(),h,n.anchor().z()),"stone");
        for(var k:bridgeSupports){expected.put(k,"air");expected.put(dy(k,1),"air");expected.put(dy(k,2),"air");allowEffects(Map.of(k,"air"),Map.of(k,"scaffold"));allowEffects(Map.of(k,"scaffold"),Map.of(k,"air"));}
        for(var k:columnSupports){for(int h=-1;h<=2;h++)expected.putIfAbsent(dy(k,h),"air");allowEffects(Map.of(k,"air"),Map.of(k,"scaffold"));allowEffects(Map.of(k,"scaffold"),Map.of(k,"air"));}
        for(var n:List.of(workA,workB,workC))expected.put(workTarget(n),"air");
        var workSupport=dy(workA.anchor(),-1);var workProfileSection=new Section(id(50),TOWER,Kind.ROOM,Policy.STRICT,List.of(new Spec(workSupport,"stone",List.of())));
        var workExternal=new LinkedHashMap<CellKey,String>();for(var n:List.of(workStart,workA))for(var k:List.of(n.anchor(),dy(n.anchor(),1),dy(n.anchor(),-1)))if(!k.equals(workSupport))workExternal.put(k,expected.get(k));
        var workProfile=new RoomVolumeReadback.Profile("m12-builder-spawn-v1",workProfileSection,workExternal,List.of(workStart,workA),List.of(startEdge),Map.of(startEdge.id(),List.of(workStart.anchor(),workA.anchor())));
        var workOut=new Section(id(51),TOWER,Kind.ROOM,Policy.STRICT,List.of(new Spec(workTarget(workB),"stone",List.of())));var workBack=new Section(id(52),TOWER,Kind.ROOM,Policy.STRICT,List.of(new Spec(workTarget(workA),"stone",List.of())));var workUp=new Section(id(53),TOWER,Kind.ROOM,Policy.STRICT,List.of(new Spec(workTarget(workC),"stone",List.of())));
        rt.port.watchAll(expected.keySet());
        step("fresh arena loaded",()->expected.keySet().stream().allMatch(k->rt.port.observe(k).availability()==WorldCellsPort.Availability.ENTITY_TICKING));
        action("paint initial fixture only",()->{paintSurfaceFixture(y);player.teleportTo(X+17.5,y,Z+22.5);log("PLAYER_STAGING","player="+player.getUUID()+"; outside NPC/lift traffic; "+bodySample(player));});
        step("exact fixture readback",()->expected.entrySet().stream().allMatch(e->e.getValue().equals(rt.port.observe(e.getKey()).fingerprint())));
        var host=new Actor(id(1),true);var member=new Actor(id(2),false);command("fixture issue",()->root.towers.planIssue(host,TOWER.value(),member.player()),TransportProbe::yes);command("fixture place",()->root.towers.planPlace(member,TOWER.value(),0,"M1.2 transport fixture",new Placement(cell(X,y-1,Z),Facing.NORTH,new Template(24,24,5,10),new HeightLimits(level.getMinY(),320)),ServerFoundationRuntime.ordinaryDayTime(level)),TransportProbe::yes);
        command("start ordinary clock",()->root.towers.planStart(host,ServerFoundationRuntime.ordinaryDayTime(level)),TransportProbe::yes);command("register fixture upper floor",()->root.floors.planRegister(TOWER,1),TransportProbe::yes);
        for(var n:List.of(origin,a,b,workStart,workA,workB,workC))command("route node "+n.id(),()->root.routes.planNode(n),TransportProbe::yes);for(var e:List.of(walk,up,down,startEdge,bridge,back,column))command("route edge "+e.id(),()->root.routes.planEdge(e),TransportProbe::yes);
        command("register initial shaft",()->root.lifts.planRegister(service,CAR,a.id(),layout,(s,l,c,i)->expected.entrySet().stream().allMatch(e->e.getValue().equals(rt.port.observe(e.getKey()).fingerprint()))),TransportProbe::yes);
        command("register second parked-at-upper car",()->root.lifts.planAddCar(SERVICE,SECOND,b.id(),(ss,ll,cc,ii)->expected.entrySet().stream().allMatch(e->e.getValue().equals(rt.port.observe(e.getKey()).fingerprint()))),TransportProbe::yes);
        command("declare spawn-support section",()->root.builds.planRegister(section),v->require(v.pending()==1,"support plan"));
        verifySupport(section,support,id(8));
        command("declare builder spawn-support section",()->root.builds.planRegister(workProfileSection),v->require(v.pending()==1,"builder support plan"));verifySupport(workProfileSection,workSupport,id(54));
        for(var sectionWork:List.of(workOut,workBack,workUp))command("declare fixture worksite "+sectionWork.id(),()->root.builds.planRegister(sectionWork),v->require(v.pending()==1,"pending worksite"));
        // Claim the reviewed fixture cells, including fixed walls. Batch distinct baseline observations.
        var keys=new ArrayList<>(expected.keySet());keys.remove(support);keys.remove(workSupport);for(int i=0;i<keys.size();i+=32){var batch=List.copyOf(keys.subList(i,Math.min(i+32,keys.size())));command("claim exact initial cells "+i,()->{var events=new ArrayList<Event>();for(var k:batch){var t=root.world.planClaim(k,TOWER,expected.get(k),rt.port);require(t.value().code()==WorldMutationGateway.Code.ACCEPTED,"claim "+k+": "+t.value());events.addAll(t.events());}return Transition.of(true,events);},TransportProbe::yes);}
        command("create logical person",()->root.people.planCreate(PERSON,"Native transport test",Depth.PERSISTENT,origin.id()),v->require(v.id().equals(PERSON),"identity"));
        command("request WALK + LIFT route",()->root.trips.planStart(PERSON,root.people.require(PERSON).revision(),b.id(),Set.of(Mode.WALK,Mode.LIFT),64),v->require(v.current().mode()==Mode.WALK,"first leg WALK"));
        action("compose actual station/movement/lift/driver",()->{var check=new RoomVolumeReadback(profile,root.builds,root.routes,root.world,rt.port);require(check.completeCheck(section).matches(),"spawn profile mismatch");require(new RoomVolumeReadback(workProfile,root.builds,root.routes,root.world,rt.port).completeCheck(workProfileSection).matches(),"builder spawn profile");rt.installStationPresence(List.of(profile,workProfile));motion=rt.installMovement();carrier=rt.installPlayerCarrier(wire);scaffolds=rt.installScaffoldAccess(NativeScaffoldBlock.state(),List.of(new NativeScaffoldAccess.Span(bridge.id()),new NativeScaffoldAccess.Span(back.id()),new NativeScaffoldAccess.Span(column.id(),columnSupports.getFirst())));lift=rt.openLiftAccess(SERVICE,palette,List.of(sa,sb));root.driver(new SimulationDriver.Ports(s->false,(o,p,t)->CashTypes.RevenueProof.UNKNOWN,motion,(p,t)->false,null,0,null,0,motion),Set.of(Mode.WALK,Mode.LIFT),64,null,0,null,scaffolds.ports(8),observedPorts());transportWritesEnabled=true;log("WRITE_SCOPE","reviewed changing cell transitions="+allowedEffects.size()+"; tower="+TOWER);rt.enableDriverPosts(()->ServerFoundationRuntime.ordinaryDayTime(level),1000);});
        step("actual first car demand parking and upward ride",()->{observeLifecycle();return ride(b,Direction.UP);});
        command("return LIFT from actual egress",()->root.trips.planStart(PERSON,root.people.require(PERSON).revision(),a.id(),Set.of(Mode.LIFT),64),v->require(v.current().mode()==Mode.LIFT,"return leg"));
        step("actual vacate upper dock on downward ride",()->{observeLifecycle();return ride(a,Direction.DOWN);});
        action("verify original upper parking",()->{require(parkObserved&&root.lifts.car(SECOND).orElseThrow().phase()==Phase.DORMANT,"second car did not park");require(root.lifts.envelope(SECOND).isEmpty(),"parked car has dock lease");});
        action("initialize separate player scenario at vacated station",()->initializePlayerScenario(b));
        step("actual player ready at original station",()->{
            if(!player.onGround()||player.isNoGravity()||player.getAbilities().flying||!at(player,b.anchor()))return false;
            require(root.lifts.ticket(player.getUUID()).isEmpty(),"player ticket appeared before scenario start");
            log("PLAYER_READY",bodySample(player)+"; flying=false; ticket=none");return true;
        });
        command("request real player from vacated upper dock",()->root.lifts.planPlayerQueue(player.getUUID(),SERVICE,b.id(),a.id(),BOTH,lift),t->require(t.player()&&t.from().equals(b.id()),"real player ticket"));
        step("actual revive same second car and player descent",()->{observeLifecycle();return playerRide();});
        command("create logical builder at supported work platform",()->root.people.planCreate(BUILDER,"Native scaffold worker",Depth.PERSISTENT,workA.id()),v->require(v.id().equals(BUILDER),"builder identity"));
        step("actual builder body",()->builder()!=null);
        command("builder employment",()->root.people.planEmployment(BUILDER,root.people.require(BUILDER).revision(),new Job(Employment.TOWER,TOWER,"BUILDER")),v->require(root.people.isBuilder(v.id(),TOWER),"builder employment"));
        command("assign horizontal worksite",()->root.worksites.planAssign(BUILDER,TOWER,workOut.id(),workTarget(workB),workB.id(),Set.of(Mode.WALK),32,fixtureSites),m->require(m.anchor().equals(workB.id()),"worksite assignment"));
        step("actual horizontal scaffold crossing and cleanup",()->supportArrival(workB,bridgeSupports,bridgeOriginals));
        releaseWorksite("release first worksite");
        command("assign reverse worksite for FS4",()->root.worksites.planAssign(BUILDER,TOWER,workBack.id(),workTarget(workA),workA.id(),Set.of(Mode.WALK),32,fixtureSites),m->require(m.anchor().equals(workA.id()),"reverse assignment"));
        step("actual FS4 midspan before abort",()->{var v=builder();if(v==null)return false;observeSupports(bridgeSupports,reverseOriginals);if(reverseOriginals.size()==3&&v.isNoGravity()&&v.getBoundingBox().maxX<workA.anchor().x()+1.9){log("FS4_ABORT_POINT",bodySample(v)+"; supports="+reverseOriginals);return true;}return false;});
        action("introduce external FS4 endpoint obstruction",()->{var v=builder();require(v.getBoundingBox().maxX<workB.anchor().x(),"body overlaps endpoint");require(level.setBlock(pos(workB.anchor()),Blocks.STONE_BRICKS.defaultBlockState(),2),"endpoint blocker");log("FS4_BLOCK","cell="+workB.anchor()+"; "+bodySample(v));});
        command("invalidate route while actual worker is on supports",()->root.routes.planChange(back.id(),back.revision(),back.duration(),false),TransportProbe::yes);
        step("actual FS4 safe retreat and progressive cleanup",this::retreat);
        command("cancel changed route after actual safe origin",()->root.trips.planCancel(BUILDER,root.trips.trip(BUILDER).orElseThrow().serial(),motion),TransportProbe::yes);
        releaseWorksite("release aborted worksite");
        command("assign vertical worksite",()->root.worksites.planAssign(BUILDER,TOWER,workUp.id(),workTarget(workC),workC.id(),Set.of(Mode.WALK),32,fixtureSites),m->require(m.anchor().equals(workC.id()),"vertical assignment"));
        step("actual vertical JIT climb and cleanup",()->supportArrival(workC,columnSupports,columnOriginals));
        releaseWorksite("release vertical worksite");
        action("terminal evidence",()->{require(parkObserved&&restoreObserved&&playerRiding&&retreatProgress,"missing required physical scenario");require(root.scaffolds.activeCount()==0&&root.lifts.ticket(player.getUUID()).isEmpty(),"residual custody or scaffold");log("RESULT","npc="+entity+"; player="+player.getUUID()+"; builder="+builderBody+"; writes="+rt.port.writes());finish("PASS_M12_LOADED_INTEGRATION_SCOPED","native park/revive, guided player descent, horizontal/FS4/vertical; full capacity, floor takeover, full shaft work and general recovery not accepted");});
    }
    /** A new independent test scenario, NOT recovery or transport. One initial placement
     * after the NPC round trip has completed. No pose writes once a player ticket exists. */
    private void initializePlayerScenario(Node destination){
        var root=rt.root;var c=destination.anchor();
        require(root.trips.trip(PERSON).isEmpty()&&root.lifts.ticket(PERSON).isEmpty()&&root.lifts.ticket(player.getUUID()).isEmpty(),"active transport at player scenario boundary");
        require(root.lifts.car(CAR).filter(v->v.phase()==Phase.IDLE&&v.station().equals(a.id())).isPresent()&&root.lifts.car(SECOND).filter(v->v.phase()==Phase.DORMANT&&v.station().equals(destination.id())).isPresent(),"upper station not vacated");
        require(rt.port.observe(dy(c,-1)).fingerprint().equals("stone")&&rt.port.observe(c).fingerprint().equals("air")&&rt.port.observe(dy(c,1)).fingerprint().equals("air"),"player start platform not physically clear");
        require(level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,new net.minecraft.world.phys.AABB(c.x(),c.y(),c.z(),c.x()+1,c.y()+2,c.z()+1),v->v!=player).isEmpty(),"player start platform occupied");
        require(!player.getAbilities().flying&&!player.isNoGravity(),"player scenario requires ordinary grounded Creative mode, not flight");
        log("PLAYER_PREPARE",bodySample(player)+"; NPC trip complete; no player ticket");
        player.teleportTo(c.x()+.5,c.y(),c.z()+.5);player.setDeltaMovement(0,0,0);
        log("PLAYER_INITIAL","player="+player.getUUID()+"; station="+destination.id()+"; setup only before ticket; "+bodySample(player));
    }
    private void verifySupport(Section section,CellKey support,UUID builder){var root=rt.root;
        step("verify existing support "+support,new BooleanSupplier(){BuildAssignments.Token token;AsyncCommandLane.Ticket<CellWorkDriver.Step> ticket;public boolean getAsBoolean(){if(token==null)token=root.buildAssignments.assign(builder,TOWER,section.id(),support,10000).orElseThrow();if(ticket==null){ticket=rt.lane.submit(()->root.buildExecutor.planStep(token,rt.port,(w,o)->w.cell().equals(support)&&w.target().equals(o.fingerprint())?CellWorkDriver.Access.ALLOW:CellWorkDriver.Access.DENY)).orElseThrow();return false;}if(ticket.state()==AsyncCommandLane.State.QUEUED||ticket.state()==AsyncCommandLane.State.PERSISTING)return false;require(ticket.state()==AsyncCommandLane.State.SUCCEEDED,"support verify "+ticket.state());var result=ticket.value();ticket=null;require(result.status()==CellWorkDriver.Status.PROGRESS||result.status()==CellWorkDriver.Status.VERIFIED,"support "+result);return result.status()==CellWorkDriver.Status.VERIFIED;}});
    }
    private void releaseWorksite(String name){command(name,()->rt.root.worksites.planRelease(rt.root.worksites.mandate(BUILDER).orElseThrow(),fixtureSites),TransportProbe::yes);}
    private static boolean at(net.minecraft.world.entity.Entity v,CellKey c){var box=v.getBoundingBox();return box.minX>=c.x()&&box.maxX<=c.x()+1&&box.minZ>=c.z()&&box.maxZ<=c.z()+1&&Math.abs(box.minY-c.y())<=.05;}
    private static String bodySample(net.minecraft.world.entity.Entity v){var b=v.getBoundingBox();return "entity="+v.getUUID()+"; aabb="+b.minX+","+b.minY+","+b.minZ+","+b.maxX+","+b.maxY+","+b.maxZ+"; ground="+v.onGround()+"; gravityFence="+v.isNoGravity();}
    private Villager builder(){var p=rt.root.people.person(BUILDER).orElse(null);if(p==null||p.body().state()!=BodyState.ACTIVE)return null;var v=level.getEntity(p.body().entity());require(v instanceof Villager,"missing builder body");require(rt.root.people.authorizes(BUILDER,p.body().entity(),p.body().generation()),"builder not authorized");if(builderBody==null){builderBody=p.body().entity();builderGen=p.body().generation();log("BUILDER_BODY",bodySample(v)+"; generation="+builderGen);}require(builderBody.equals(p.body().entity())&&builderGen==p.body().generation(),"builder body replaced");return (Villager)v;}
    private void observeLifecycle(){var root=rt.root;var c=root.lifts.car(SECOND).orElseThrow();
        if(c.phase()==Phase.PARKING&&parking==null){parking=root.lifts.action(SECOND).orElseThrow();log("PARK_INTENT",c.toString());}
        if(c.phase()==Phase.DORMANT&&!parkObserved){require(parking!=null&&root.lifts.envelope(SECOND).isEmpty(),"parking missing intent/release");var op=CabinGeometry.lifecycleId(parking);require(root.world.group(op).filter(g->g.phase()==WorldMutationGateway.Phase.VERIFIED).isPresent(),"missing park receipt");parkObserved=true;log("PARK_VERIFIED","car="+SECOND+"; op="+op.value());}
        if(c.phase()==Phase.RESTORING&&restoring==null){restoring=root.lifts.action(SECOND).orElseThrow();log("RESTORE_INTENT",c.toString());}
        if(restoring!=null&&!restoreObserved&&c.phase()!=Phase.RESTORING){var op=CabinGeometry.lifecycleId(restoring);require(root.world.group(op).filter(g->g.phase()==WorldMutationGateway.Phase.VERIFIED).isPresent(),"missing restore receipt");restoreObserved=true;log("RESTORE_VERIFIED","car="+SECOND+"; op="+op.value());}
    }
    private boolean playerRide(){var root=rt.root;var c=root.lifts.car(SECOND).orElseThrow();var ticket=root.lifts.ticket(player.getUUID()).orElse(null);
        if(ticket!=null&&ticket.state()==TicketState.RIDING){require(ticket.car().equals(SECOND),"player did not board restored car");if(!playerRiding){playerRiding=true;log("PLAYER_BOARD",bodySample(player)+"; ticket="+ticket);}}
        if(c.phase()==Phase.MOVING&&c.direction()==Direction.DOWN&&playerRiding){if(playerMove==null)playerMove=c;else require(playerMove.equals(c),"player moving revision changed");}
        if(age%40==0){var box=player.getBoundingBox();boolean free=level.noCollision(player,box);boolean belowCollision=!level.noCollision(player,new net.minecraft.world.phys.AABB(box.minX,box.minY-.01,box.minZ,box.maxX,box.maxY-.01,box.maxZ));log("PLAYER_SAMPLE",bodySample(player)+"; clear="+free+"; downwardCollision="+belowCollision+"; ticket="+ticket+"; car="+c);}
        if(ticket!=null||!playerRiding||c.phase()!=Phase.IDLE||player.isNoGravity())return false;
        require(restoreObserved&&playerMove!=null&&player.onGround()&&station(a).egress().stream().anyMatch(k->at(player,k)),"player not physically at destination");
        int count=0;var pose=new Pose(service.station(playerMove.station()).height(),8);while(true){var n=CabinGeometry.next(service,playerMove,pose);if(n.isEmpty())break;var op=CabinGeometry.stepId(SECOND,playerMove.revision(),pose);require(root.world.group(op).filter(g->g.phase()==WorldMutationGateway.Phase.VERIFIED).isPresent(),"missing player original");log("PLAYER_STEP","op="+op.value()+"; from="+pose+"; to="+n.get());count++;pose=n.get();}
        require(count==13,"player downward steps");log("PLAYER_EXIT",bodySample(player)+"; steps="+count+"; npc="+entity);return true;
    }
    private void observeSupports(List<CellKey> cells,Map<CellKey,UUID> originals){for(var k:cells){var s=rt.root.scaffolds.activeAt(k).orElse(null);if(s!=null&&s.users().containsKey(BUILDER)&&rt.port.observe(k).fingerprint().equals("scaffold")){var old=originals.putIfAbsent(k,s.spec().id());require(old==null||old.equals(s.spec().id()),"support replaced within travel");if(old==null)log("SUPPORT_OBSERVED","cell="+k+"; support="+s.spec().id()+"; "+bodySample(builder()));}}}
    private boolean allAir(List<CellKey> cells){return cells.stream().allMatch(k->rt.root.scaffolds.activeAt(k).isEmpty()&&rt.port.observe(k).fingerprint().equals("air"));}
    private boolean supportArrival(Node n,List<CellKey> cells,Map<CellKey,UUID> originals){var v=builder();if(v==null)return false;observeSupports(cells,originals);var p=rt.root.people.require(BUILDER);if(rt.root.trips.trip(BUILDER).isPresent()||!p.anchor().equals(n.id())||!allAir(cells))return false;require(originals.size()==cells.size()&&at(v,n.anchor())&&v.onGround()&&!v.isNoGravity(),"scaffold physical arrival incomplete");log("SCAFFOLD_ARRIVAL",bodySample(v)+"; node="+n.id()+"; supports="+originals);return true;}
    private boolean retreat(){var v=builder();if(v==null)return false;observeSupports(bridgeSupports,reverseOriginals);var trip=rt.root.trips.trip(BUILDER).orElseThrow();boolean safe=rt.root.trips.safeOrigin(trip,motion);for(var e:reverseOriginals.entrySet())if(rt.root.scaffolds.activeAt(e.getKey()).isEmpty()&&rt.port.observe(e.getKey()).fingerprint().equals("air")&&retiredSupports.add(e.getValue())){log("FS4_RETIRE","support="+e.getValue()+"; cell="+e.getKey()+"; safeOrigin="+safe+"; "+bodySample(v));if(!safe)retreatProgress=true;}if(retreatProgress&&rt.port.observe(workB.anchor()).fingerprint().equals("stone")){require(level.setBlock(pos(workB.anchor()),Blocks.AIR.defaultBlockState(),2),"clear external endpoint blocker");log("FS4_UNBLOCK","cell="+workB.anchor()+"; "+bodySample(v));}if(!safe||!allAir(bridgeSupports))return false;require(retreatProgress&&rt.root.people.require(BUILDER).anchor().equals(workB.id())&&at(v,workB.anchor())&&v.onGround()&&!v.isNoGravity(),"FS4 did not prove progressive retirement before safe endpoint");log("FS4_RETREAT",bodySample(v)+"; supports="+reverseOriginals+"; progressive=true");return true;}
    private boolean ride(Node destination,Direction dir){
        var root=rt.root;var p=root.people.require(PERSON);var c=root.lifts.car(CAR).orElseThrow();var ticket=root.lifts.ticket(PERSON).orElse(null);var trip=root.trips.trip(PERSON).orElse(null);
        if(p.body().state()==BodyState.ACTIVE){var actual=level.getEntity(p.body().entity());require(actual instanceof Villager,"active identity missing in loaded arena");var v=(Villager)actual;require(root.people.authorizes(PERSON,v.getUUID(),p.body().generation()),"unconfirmed identity");if(entity==null){entity=v.getUUID();generation=p.body().generation();log("BODY","person="+PERSON+"; entity="+entity+"; generation="+generation+"; marker="+v.getPersistentData().getString(NativeStationPresence.BINDING_KEY));}require(entity.equals(v.getUUID())&&generation==p.body().generation(),"body replaced");
            require(v.getPersistentData().getString(NativeStationPresence.BINDING_KEY).filter(NativeStationPresence.bindingMarker(root.saveIdentity.identity().orElseThrow(),PERSON,generation)::equals).isPresent(),"body marker mismatch");
            if(dir==Direction.UP&&!walkObserved&&p.anchor().equals(a.id())&&trip!=null&&trip.current().mode()==Mode.LIFT){walkObserved=true;log("WALK_ARRIVAL","person="+PERSON+"; entity="+entity+"; logical anchor="+a.id()+"; actual movement witness in SBT_MOVEMENT");}
            if(ticket!=null&&ticket.state()==TicketState.RIDING&&boarded.add(dir))log("BOARDING","direction="+dir+"; person="+PERSON+"; entity="+entity+"; ticket="+ticket);
            String key=dir+":"+c.revision()+":"+(ticket==null?"none":ticket.state())+":"+(trip==null?"done":trip.index());if(seen.add(key)||age%100==0)log("OBSERVE",key+"; "+diagnostic()+"; entity="+entity+"; pos="+(v.getBoundingBox().minX+v.getBoundingBox().maxX)/2+","+v.getY()+","+(v.getBoundingBox().minZ+v.getBoundingBox().maxZ)/2+"; noAI="+v.isNoAi()+"; ground="+v.onGround());
            if(c.phase()==Phase.MOVING&&c.direction()==dir){var old=moving.putIfAbsent(dir,c);require(old==null||old.equals(c),"moving revision changed");}
            if(trip==null&&p.anchor().equals(destination.id())&&ticket==null&&c.phase()==Phase.IDLE&&c.station().equals(destination.id())){var original=moving.get(dir);require(original!=null&&boarded.contains(dir)&&walkObserved,"ride or walk/boarding never observed");int count=0;var pose=new Pose(service.station(original.station()).height(),8);while(true){var next=CabinGeometry.next(service,original,pose);if(next.isEmpty())break;var op=CabinGeometry.stepId(CAR,original.revision(),pose);var g=root.world.group(op).orElseThrow();require(g.phase()==WorldMutationGateway.Phase.VERIFIED,"missing original carrier receipt");log("CARRIER_RECEIPT","direction="+dir+"; op="+op.value()+"; from="+pose+"; to="+next.get());count++;pose=next.get();}require(count==(dir==Direction.UP?21:13),"step count");require(v.onGround()&&v.isNoAi()&&Math.abs(v.getY()-destination.anchor().y())<=.05&&(v.getBoundingBox().minZ+v.getBoundingBox().maxZ)/2>=Z+17&&(v.getBoundingBox().minZ+v.getBoundingBox().maxZ)/2<Z+18,"not physically at egress");log("RIDE","direction="+dir+"; steps="+count+"; person="+PERSON+"; entity="+entity+"; generation="+generation+"; pos="+(v.getBoundingBox().minX+v.getBoundingBox().maxX)/2+","+v.getY()+","+(v.getBoundingBox().minZ+v.getBoundingBox().maxZ)/2);return true;}
        }return false;
    }
    private void heartbeat(){
        long now=System.nanoTime();if(session==null||heartbeatAt!=0&&now-heartbeatAt<TransportDeadline.SECOND)return;
        heartbeatAt=now;try{var tmp=Path.of("k3-heartbeat.tmp");var target=Path.of("k3-heartbeat.txt");
        Files.writeString(tmp,session+"\n"+now+"\n"+heartbeatLabel+"\n");
        try{Files.move(tmp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,target,StandardCopyOption.REPLACE_EXISTING);}
        }catch(java.io.IOException e){System.err.println("SBT heartbeat write: "+e);}
    }
    private String actualBody(Person p){
        if(p==null||p.body().entity()==null)return "body=NONE";
        if(!(level.getEntity(p.body().entity()) instanceof Villager v))return "body=ABSENT; expected="+p.body().entity();
        var b=v.getBoundingBox();return "actualBody="+v.getUUID()+"; box="+b.minX+","+b.minY+","+b.minZ+","+b.maxX+","+b.maxY+","+b.maxZ+"; ground="+v.onGround()+"; noAI="+v.isNoAi()+"; brainFence="+(v.getBrain() instanceof NativeMovementController.BrainFence)+"; marker="+v.getPersistentData().getString(NativeStationPresence.BINDING_KEY);
    }
    private static String roundedPose(net.minecraft.world.entity.Entity v){if(v==null)return "ABSENT";var b=v.getBoundingBox();return Math.round((b.minX+b.maxX)*5)+":"+Math.round(b.minY*10)+":"+Math.round((b.minZ+b.maxZ)*5)+":"+v.onGround()+":"+v.isNoGravity();}
    private String progressKey(){
        var root=rt.root;var p=root.people.person(PERSON).orElse(null);if(p==null)return "NO_PERSON";
        var actual=p.body().entity()==null?null:level.getEntity(p.body().entity());String pose="ABSENT";
        if(actual instanceof Villager v){var b=v.getBoundingBox();pose=Math.round((b.minX+b.maxX)*5)+":"+Math.round(b.minY*10)+":"+Math.round((b.minZ+b.maxZ)*5)+":"+v.onGround();}
        var car=root.lifts.car(CAR).orElseThrow();var ticket=root.lifts.ticket(PERSON).orElse(null);var bp=root.people.person(BUILDER).orElse(null);var bv=bp==null||bp.body().entity()==null?null:level.getEntity(bp.body().entity());
        String extra=root.lifts.car(SECOND)+":"+root.lifts.ticket(player.getUUID())+":"+roundedPose(player)+":"+root.scaffolds.activeCount()+":"+roundedPose(bv)+":"+root.trips.trip(BUILDER);
        return extra+":"+p.body()+":"+p.anchor()+":"+root.trips.trip(PERSON).map(x->x.index()).orElse(-1)+":"+(ticket==null?"NONE":ticket.state())+":"+car.phase()+":"+car.revision()+":"+rt.port.writes()+":"+pose;
    }
    private String supportStates(){var cells=new ArrayList<>(bridgeSupports);cells.addAll(columnSupports);return cells.stream().map(c->c+"="+rt.port.observe(c)+"/"+rt.root.scaffolds.activeAt(c)).toList().toString();}
    private String diagnostic(){try{if(rt==null||rt.lane.metrics().inFlight())return rt==null?"runtime unavailable":"append pending; post="+rt.posts()+"; lane="+rt.lane.metrics()+"; driver="+rt.lastDriverResult();return "post="+rt.posts()+"; driver="+rt.lastDriverResult()+"; person="+rt.root.people.person(PERSON)+"; trip="+rt.root.trips.trip(PERSON)+"; ticket="+rt.root.lifts.ticket(PERSON)+"; car="+rt.root.lifts.car(CAR)+"; writes="+rt.port.writes()+"; lastRefusal="+rt.port.lastRefusal()+"; motion="+lastMotion+"; second="+rt.root.lifts.car(SECOND)+"; player="+bodySample(player)+"; playerFlying="+player.getAbilities().flying+"; playerTicket="+rt.root.lifts.ticket(player.getUUID())+"; builder="+rt.root.people.person(BUILDER)+"; builderTrip="+rt.root.trips.trip(BUILDER)+"; supports="+rt.root.scaffolds.activeCount()+"; supportStates="+supportStates()+"; policyAllowed="+permittedChecks+"; policyDenied="+deniedChecks+"; lastPolicyDenial="+lastDenied+"; "+actualBody(rt.root.people.person(PERSON).orElse(null));}catch(Exception e){return e.toString();}}
    private void step(String label,BooleanSupplier run){steps.add(new Step(label,run));}
    private void action(String label,Runnable run){step(label,()->{run.run();return true;});}
    private <V> void command(String label,Supplier<Transition<V>> plan,Consumer<V> check){step(label,new BooleanSupplier(){AsyncCommandLane.Ticket<V> ticket;public boolean getAsBoolean(){if(ticket==null){ticket=rt.lane.submit(plan).orElseThrow();return false;}return switch(ticket.state()){case QUEUED,PERSISTING->false;case SUCCEEDED->{check.accept(ticket.value());yield true;}default->throw new IllegalStateException(label+": "+ticket.state()+" "+ticket.reason());};}});}
    private static void require(boolean b,String why){if(!b)throw new IllegalStateException(why);}
    private static void yes(boolean v){require(v,"expected new command");}
    private void say(String text){if(player!=null)player.sendSystemMessage(Component.literal("SBT M1.2: "+text));}
    private void log(String kind,String detail){if(trace==null)return;try{Files.writeString(trace,java.time.Instant.now()+"\t"+session+"\t"+kind+"\t"+detail.replace('\n',' ').replace('\r',' ').replace('\t',' ')+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(java.io.IOException e){throw new IllegalStateException("trace write",e);}}
    private void finish(String status,String detail){if(done)return;done=true;try{heartbeatLabel="TERMINAL "+status;heartbeatAt=0;heartbeat();log("COMPLETE",status+"; "+detail);say(status+". Minecraft stangs och exporteras automatiskt.");System.out.println("SBT M1.2 COMPLETE: "+status+"; "+detail);if(session!=null){var tmp=Path.of("k3-auto-exit.tmp");Files.writeString(tmp,session+"\n"+status+"\n",StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);try{Files.move(tmp,READY,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,READY);}}}catch(Exception ex){ex.printStackTrace(System.err);say("Stang Minecraft normalt sa att felloggen exporteras.");}}
}
