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
 * No fixture NPC, pose, arrival/custody ACK, clock advance or after-setup block mutation. */
@Mod("sbtk3probe")
public final class TransportProbe {
    private static final String DIM="minecraft:overworld";
    private static final int X=1032,Z=1025;
    private static final Path SESSION=Path.of("k3-session.token"),CLAIM=Path.of("k3-session.claimed"),READY=Path.of("k3-auto-exit.ready");
    private static UUID id(long n){return new UUID(0x5342544d3132L,n);}
    private static final TowerId TOWER=new TowerId(id(3));
    private static final UUID SERVICE=id(4),CAR=id(5),PERSON=id(12);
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
        var ports=lift.ports((p,s)->true);
        var observed=new LiftStepper.MotionPort(){
            private Optional<Transition<LiftFleet.Result>> record(Action a,Optional<Transition<LiftFleet.Result>> result){lastMotion=a.phase()+"/"+a.revision()+":"+result.map(t->t.value().toString()).orElse("READY_FOR_DOMAIN_READBACK");return result;}
            public Optional<Transition<LiftFleet.Result>> planMoving(Action a){return record(a,ports.motion().planMoving(a));}
            public Optional<Transition<LiftFleet.Result>> planDock(Action a){return record(a,ports.motion().planDock(a));}
        };
        return new LiftStepper.Ports(ports.service(),ports.access(),ports.evidence(),observed);
    }
    private final Map<Direction,Car> moving=new EnumMap<>(Direction.class);
    private ServerFoundationRuntime rt;private NativeLiftAccess lift;
    private MinecraftServer server;private ServerLevel level;private ServerPlayer player;
    private String session,startupError;private Path trace;private boolean done,configured;
    private int warmup,joinWait,index,age;private final TransportDeadline deadline=new TransportDeadline();private long heartbeatAt,startAt;private String heartbeatLabel="START";private boolean walkObserved;private final EnumSet<Direction> boarded=EnumSet.noneOf(Direction.class);
    private Node origin,a,b;private Service service;private Layout layout;private Palette palette;private UUID entity;private long generation;
    private final Set<String> seen=new HashSet<>();
    public TransportProbe(IEventBus bus,ModContainer ignored){NeoForge.EVENT_BUS.register(this);}
    @SubscribeEvent public void start(ServerStartedEvent e){
        var s=e.getServer();if(!s.isSingleplayer())return;server=s;player=null;rt=null;trace=null;session=null;startupError=null;lift=null;steps.clear();expected.clear();allowedEffects.clear();transportWritesEnabled=false;permittedChecks=deniedChecks=0;lastDenied=lastMotion="NONE";moving.clear();seen.clear();boarded.clear();walkObserved=false;entity=null;generation=0;
        warmup=joinWait=index=age=0;done=configured=false;heartbeatAt=0;startAt=System.nanoTime();heartbeatLabel="START";
        try{
            session=UUID.fromString(Files.readString(SESSION).trim()).toString();Files.writeString(CLAIM,session,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
            var path=s.getWorldPath(LevelResource.ROOT).toRealPath();var saves=Path.of("saves").toRealPath();var dir=Path.of("sbt-k3-evidence");Files.createDirectories(dir);trace=dir.resolve("events-"+session+".tsv");log("SAVE",path.toString());heartbeat();
            require(saves.equals(path.getParent())&&!Files.exists(path.resolve("simblocktower")),"new isolated disposable world required");
            require(s.overworld().getChunkSource().getGenerator().getClass().getSimpleName().toLowerCase(Locale.ROOT).contains("flat"),"Creative Superflat required");
            level=s.overworld();rt=ServerFoundationRuntime.openBound(s,this::permitsTransportMutation,real->real);
            var rules=s.getGameRules();var spawn=net.minecraft.world.level.gamerules.GameRules.SPAWN_MOBS;rules.set(spawn,false,s);require(!rules.get(spawn),"spawn rule");
            log("START","scoped loaded NPC transport; fixture blocks and topology only; no scripted NPC pose; M1.2 not accepted");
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
        require(deck>=level.getMinY()+1&&level.isInWorldBounds(new BlockPos(X,feetY+8,Z)),"fixture outside build height");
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
        var sa=station(a);var sb=station(b);for(var s:List.of(sa,sb)){var d=StationDoor.shape(service,layout,s.station(),false);var opened=StationDoor.shape(service,layout,s.station(),true);allowEffects(d.leaves(),opened.leaves());allowEffects(opened.leaves(),d.leaves());expected.putAll(d.leaves());for(var k:d.supports())expected.put(k,"stone");for(var k:s.walk()){expected.put(dy(k,-1),"stone");expected.put(k,"air");expected.put(dy(k,1),"air");}}
        // Fixed side walls outside moving width, kept out of the managed moving footprint.
        for(int h=y-1;h<=y+8;h++)for(int z=Z;z<=Z+12;z++)for(int x:List.of(X,X+3))expected.put(cell(x,h,z),"stone");
        var support=dy(origin.anchor(),-1);var spec=new Spec(support,"stone",List.of());var section=new Section(id(16),TOWER,Kind.ROOM,Policy.STRICT,List.of(spec));var external=new LinkedHashMap<CellKey,String>();var path=new ArrayList<CellKey>();for(int x=X+5;x>=X+2;x--){var k=cell(x,y,Z+13);path.add(k);for(var c:List.of(k,dy(k,1),dy(k,-1)))if(!c.equals(support))external.put(c,expected.get(c));}
        var profile=new RoomVolumeReadback.Profile("m12-native-transport-v1",section,external,List.of(origin,a),List.of(walk),Map.of(walk.id(),path));rt.port.watchAll(expected.keySet());
        step("fresh arena loaded",()->expected.keySet().stream().allMatch(k->rt.port.observe(k).availability()==WorldCellsPort.Availability.ENTITY_TICKING));
        action("paint initial fixture only",()->paintSurfaceFixture(y));
        step("exact fixture readback",()->expected.entrySet().stream().allMatch(e->e.getValue().equals(rt.port.observe(e.getKey()).fingerprint())));
        var host=new Actor(id(1),true);var member=new Actor(id(2),false);command("fixture issue",()->root.towers.planIssue(host,TOWER.value(),member.player()),TransportProbe::yes);command("fixture place",()->root.towers.planPlace(member,TOWER.value(),0,"M1.2 transport fixture",new Placement(cell(X,y-1,Z),Facing.NORTH,new Template(24,24,5,10),new HeightLimits(level.getMinY(),320)),ServerFoundationRuntime.ordinaryDayTime(level)),TransportProbe::yes);
        command("start ordinary clock",()->root.towers.planStart(host,ServerFoundationRuntime.ordinaryDayTime(level)),TransportProbe::yes);command("register fixture upper floor",()->root.floors.planRegister(TOWER,1),TransportProbe::yes);
        for(var n:List.of(origin,a,b))command("route node "+n.id(),()->root.routes.planNode(n),TransportProbe::yes);for(var e:List.of(walk,up,down))command("route edge "+e.id(),()->root.routes.planEdge(e),TransportProbe::yes);
        command("register initial shaft",()->root.lifts.planRegister(service,CAR,a.id(),layout,(s,l,c,i)->expected.entrySet().stream().allMatch(e->e.getValue().equals(rt.port.observe(e.getKey()).fingerprint()))),TransportProbe::yes);
        command("declare spawn-support section",()->root.builds.planRegister(section),v->require(v.pending()==1,"support plan"));
        step("verify existing spawn support without write",new BooleanSupplier(){BuildAssignments.Token token;AsyncCommandLane.Ticket<CellWorkDriver.Step> ticket;public boolean getAsBoolean(){if(token==null)token=root.buildAssignments.assign(id(8),TOWER,section.id(),support,10000).orElseThrow();if(ticket==null){ticket=rt.lane.submit(()->root.buildExecutor.planStep(token,rt.port,(w,o)->w.cell().equals(support)&&w.target().equals(o.fingerprint())?CellWorkDriver.Access.ALLOW:CellWorkDriver.Access.DENY)).orElseThrow();return false;}if(ticket.state()==AsyncCommandLane.State.QUEUED||ticket.state()==AsyncCommandLane.State.PERSISTING)return false;require(ticket.state()==AsyncCommandLane.State.SUCCEEDED,"support verify "+ticket.state());var result=ticket.value();ticket=null;require(result.status()==CellWorkDriver.Status.PROGRESS||result.status()==CellWorkDriver.Status.VERIFIED,"support "+result);return result.status()==CellWorkDriver.Status.VERIFIED;}});
        // Claim the reviewed fixture cells, including fixed walls. Batch distinct baseline observations.
        var keys=new ArrayList<>(expected.keySet());keys.remove(support);for(int i=0;i<keys.size();i+=32){var batch=List.copyOf(keys.subList(i,Math.min(i+32,keys.size())));command("claim exact initial cells "+i,()->{var events=new ArrayList<Event>();for(var k:batch){var t=root.world.planClaim(k,TOWER,expected.get(k),rt.port);require(t.value().code()==WorldMutationGateway.Code.ACCEPTED,"claim "+k+": "+t.value());events.addAll(t.events());}return Transition.of(true,events);},TransportProbe::yes);}
        command("create logical person",()->root.people.planCreate(PERSON,"Native transport test",Depth.PERSISTENT,origin.id()),v->require(v.id().equals(PERSON),"identity"));
        command("request WALK + LIFT route",()->root.trips.planStart(PERSON,root.people.require(PERSON).revision(),b.id(),Set.of(Mode.WALK,Mode.LIFT),64),v->require(v.current().mode()==Mode.WALK,"first leg WALK"));
        action("compose actual station/movement/lift/driver",()->{var check=new RoomVolumeReadback(profile,root.builds,root.routes,root.world,rt.port);require(check.completeCheck(section).matches(),"spawn profile mismatch");rt.installStationPresence(List.of(profile));var motion=rt.installMovement();lift=rt.openLiftAccess(SERVICE,palette,List.of(sa,sb));root.driver(new SimulationDriver.Ports(s->false,(o,p,t)->CashTypes.RevenueProof.UNKNOWN,motion,(p,t)->false,null,0,null,0,motion),Set.of(Mode.WALK,Mode.LIFT),64,null,0,null,null,observedPorts());transportWritesEnabled=true;log("WRITE_SCOPE","reviewed changing cell transitions="+allowedEffects.size()+"; tower="+TOWER);rt.enableDriverPosts(()->ServerFoundationRuntime.ordinaryDayTime(level),1000);});
        step("actual initial body and upward ride",()->ride(b,Direction.UP));
        command("return LIFT from actual egress",()->root.trips.planStart(PERSON,root.people.require(PERSON).revision(),a.id(),Set.of(Mode.LIFT),64),v->require(v.current().mode()==Mode.LIFT,"return leg"));
        step("actual downward ride with same body",()->ride(a,Direction.DOWN));
        action("terminal evidence",()->{require(moving.size()==2,"two actual car journeys");log("RESULT","person="+PERSON+"; entity="+entity+"; generation="+generation+"; steps=34; actual native pose and journal; writes="+rt.port.writes());finish("PASS_M12_NPC_TRANSPORT_SCOPED","one original NPC WALK and two LIFT journeys; no player/scaffold/multi-car acceptance");});
    }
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
    private String progressKey(){
        var root=rt.root;var p=root.people.person(PERSON).orElse(null);if(p==null)return "NO_PERSON";
        var actual=p.body().entity()==null?null:level.getEntity(p.body().entity());String pose="ABSENT";
        if(actual instanceof Villager v){var b=v.getBoundingBox();pose=Math.round((b.minX+b.maxX)*5)+":"+Math.round(b.minY*10)+":"+Math.round((b.minZ+b.maxZ)*5)+":"+v.onGround();}
        var car=root.lifts.car(CAR).orElseThrow();var ticket=root.lifts.ticket(PERSON).orElse(null);
        return p.body()+":"+p.anchor()+":"+root.trips.trip(PERSON).map(x->x.index()).orElse(-1)+":"+(ticket==null?"NONE":ticket.state())+":"+car.phase()+":"+car.revision()+":"+rt.port.writes()+":"+pose;
    }
    private String diagnostic(){try{if(rt==null||rt.lane.metrics().inFlight())return rt==null?"runtime unavailable":"append pending; post="+rt.posts()+"; lane="+rt.lane.metrics()+"; driver="+rt.lastDriverResult();return "post="+rt.posts()+"; driver="+rt.lastDriverResult()+"; person="+rt.root.people.person(PERSON)+"; trip="+rt.root.trips.trip(PERSON)+"; ticket="+rt.root.lifts.ticket(PERSON)+"; car="+rt.root.lifts.car(CAR)+"; writes="+rt.port.writes()+"; lastRefusal="+rt.port.lastRefusal()+"; motion="+lastMotion+"; policyAllowed="+permittedChecks+"; policyDenied="+deniedChecks+"; lastPolicyDenial="+lastDenied+"; "+actualBody(rt.root.people.person(PERSON).orElse(null));}catch(Exception e){return e.toString();}}
    private void step(String label,BooleanSupplier run){steps.add(new Step(label,run));}
    private void action(String label,Runnable run){step(label,()->{run.run();return true;});}
    private <V> void command(String label,Supplier<Transition<V>> plan,Consumer<V> check){step(label,new BooleanSupplier(){AsyncCommandLane.Ticket<V> ticket;public boolean getAsBoolean(){if(ticket==null){ticket=rt.lane.submit(plan).orElseThrow();return false;}return switch(ticket.state()){case QUEUED,PERSISTING->false;case SUCCEEDED->{check.accept(ticket.value());yield true;}default->throw new IllegalStateException(label+": "+ticket.state()+" "+ticket.reason());};}});}
    private static void require(boolean b,String why){if(!b)throw new IllegalStateException(why);}
    private static void yes(boolean v){require(v,"expected new command");}
    private void say(String text){if(player!=null)player.sendSystemMessage(Component.literal("SBT M1.2: "+text));}
    private void log(String kind,String detail){if(trace==null)return;try{Files.writeString(trace,java.time.Instant.now()+"\t"+session+"\t"+kind+"\t"+detail.replace('\n',' ').replace('\r',' ').replace('\t',' ')+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(java.io.IOException e){throw new IllegalStateException("trace write",e);}}
    private void finish(String status,String detail){if(done)return;done=true;try{heartbeatLabel="TERMINAL "+status;heartbeatAt=0;heartbeat();log("COMPLETE",status+"; "+detail);say(status+". Minecraft stangs och exporteras automatiskt.");System.out.println("SBT M1.2 COMPLETE: "+status+"; "+detail);if(session!=null){var tmp=Path.of("k3-auto-exit.tmp");Files.writeString(tmp,session+"\n"+status+"\n",StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);try{Files.move(tmp,READY,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,READY);}}}catch(Exception ex){ex.printStackTrace(System.err);say("Stang Minecraft normalt sa att felloggen exporteras.");}}
}
