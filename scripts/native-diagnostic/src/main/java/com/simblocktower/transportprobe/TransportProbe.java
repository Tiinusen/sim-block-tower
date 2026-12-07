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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
 * No fixture NPC, NPC pose, arrival/custody ACK or arbitrary clock jump. Capacity setup catches up through the ordinary observed-clock transition before dispatch. Exact external obstruction/clear stimuli are logged separately. */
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
    // Server and physical client must select exactly the same scenario.
    private final TransportScenario scenario=TransportScenario.current();
    private final boolean transportScenario=scenario==TransportScenario.TRANSPORT;
    private final boolean playtestScenario=scenario==TransportScenario.PLAYTEST;
    private final boolean capacityScenario=scenario==TransportScenario.CAPACITY||playtestScenario;
    private CapacityScenario capacity;
    private final String RECOVERY_ARM=System.getProperty("sbt.diagnostic.arm","");
    private final boolean RECOVERY_CHECKPOINT=RECOVERY_ARM.equals("capacity-recovery-checkpoint");
    private final boolean RECOVERY_RESUME=RECOVERY_ARM.equals("capacity-recovery-resume");
    private static final Path RECOVERY_INPUT=Path.of("board-recovery.checkpoint");
    private Properties recovery;
    private boolean recoveryComposed,recoveryArmed;
    private long recoveryWrites;
    private final TransportDeadline recoveryDeadline=new TransportDeadline();
    private boolean recoveryDeadlineStarted;
    private String recoveryLastStatus="";
    private int recoveryStatusSamples;
    /** Test-only reader; ordinary diagnostic builds still compile against canonical
     * classes without the experimental observation method. Never grants authority. */
    private String recoveryObservation() throws ReflectiveOperationException{
        return (String)NativeLiftAccess.class.getMethod("rejoinDiagnostic").invoke(lift);
    }
    private boolean recoveryProgress(String status){
        long now=System.nanoTime();
        if(!recoveryDeadlineStarted){recoveryDeadline.start(now);recoveryDeadlineStarted=true;}
        // Deadline key excludes moving AABB/ACK UUID detail; reason changes and
        // actual durable phase/ticket progress matter, not tick or calendar noise.
        String key=status.split(" ",2)[0];
        recoveryDeadline.progress(now,key);
        if(!key.equals(recoveryLastStatus)){
            recoveryLastStatus=key;
            if(recoveryStatusSamples++<64)log("RECOVERY_OBSERVATION",status);
        }
        String expired=recoveryDeadline.expired(now,60*TransportDeadline.SECOND,20*TransportDeadline.SECOND);
        if(expired==null)return true;
        finish("INCOMPLETE_TIMEOUT",expired+"; BOARD recovery; last="+status+"; "+diagnostic());return false;
    }
    private Car recoveryCar;
    private List<Ticket> recoveryManifest=List.of();
    private final Map<UUID,Body> recoveryBodies=new LinkedHashMap<>();
    private Ticket recoveryOverflow;
    private record ExitObservation(long ticket,long revision,CellKey cell,String body){}
    private ExitObservation playerExit;
    private long playerOrder;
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
        // Observe the exact successful production EXIT proof, while its ticket still
        // exists. The later committed terminal event is required as well. A freely
        // moving player must not be forced to remain at a historical landing point.
        LiftFleet.EvidencePort proof=(check,action,service,car,affected,custody)->{
            var result=ports.evidence().prove(check,action,service,car,affected,custody);
            if(check==LiftFleet.Check.EXIT&&result==Proof.PHYSICAL&&car.id().equals(SECOND)&&car.station().equals(a.id())){
                for(var t:affected)if(t.player()&&t.person().equals(player.getUUID())&&t.order()==playerOrder&&t.state()==TicketState.RIDING){
                    var cell=station(a).egress().stream().filter(k->at(player,k)).findFirst().orElseThrow(()->new IllegalStateException("positive EXIT proof without full body on egress"));
                    playerExit=new ExitObservation(t.order(),action.revision(),cell,bodySample(player));
                    log("PLAYER_EXIT_PROOF",playerExit.body()+"; ticket="+t.order()+"; revision="+action.revision()+"; cell="+cell);
                }
            }
            return result;
        };
        return new LiftStepper.Ports(ports.service(),ports.access(),proof,observed);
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
    private String diagnosticDepartureFailure;private Car diagnosticDepartureCar;private long diagnosticDeparturePost,diagnosticDepartureNanos;
    private int warmup,joinWait,index,age;private final TransportDeadline deadline=new TransportDeadline();private long heartbeatAt,startAt;private String heartbeatLabel="START";private boolean walkObserved;private final EnumSet<Direction> boarded=EnumSet.noneOf(Direction.class);
    private Node origin,a,b;private Service service;private Layout layout;private Palette palette;private UUID entity;private long generation;
    private final Set<String> seen=new HashSet<>();
    public TransportProbe(IEventBus bus,ModContainer ignored){NativeScaffoldBlock.register(bus);wire=PlayerCarrierNetwork.register(bus,()->carrier);NeoForge.EVENT_BUS.register(this);NeoForge.EVENT_BUS.register(new DiagnosticSession());}
    @SubscribeEvent public void start(ServerStartedEvent e){
        var s=e.getServer();if(!s.isSingleplayer()||DiagnosticSession.seed())return;server=s;capacity=null;player=null;rt=null;trace=null;session=null;startupError=null;lift=null;carrier=null;motion=null;scaffolds=null;builderBody=null;builderGen=0;parkObserved=restoreObserved=playerRiding=retreatProgress=false;parking=restoring=null;playerMove=null;playerExit=null;playerOrder=0;retiredSupports.clear();bridgeOriginals.clear();columnOriginals.clear();reverseOriginals.clear();steps.clear();expected.clear();allowedEffects.clear();transportWritesEnabled=false;permittedChecks=deniedChecks=0;lastDenied=lastMotion="NONE";moving.clear();seen.clear();boarded.clear();walkObserved=false;entity=null;generation=0;
        warmup=joinWait=index=age=0;done=configured=false;diagnosticDepartureFailure=null;diagnosticDepartureCar=null;heartbeatAt=0;startAt=System.nanoTime();heartbeatLabel="START";
        try{
            session=UUID.fromString(Files.readString(SESSION).trim()).toString();Files.writeString(CLAIM,session,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
            var path=s.getWorldPath(LevelResource.ROOT).toRealPath();var saves=Path.of("saves").toRealPath();var dir=Path.of("sbt-k3-evidence");Files.createDirectories(dir);trace=dir.resolve("events-"+session+".tsv");log("SAVE",path.toString());heartbeat();
            require(saves.equals(path.getParent()),"isolated disposable world required");
            require(Files.exists(path.resolve("simblocktower"))==RECOVERY_RESUME,"wrong fresh/reopen save state");
            if(RECOVERY_RESUME){
                require(ActivationSignals.request().phase()==2&&Files.isRegularFile(RECOVERY_INPUT),"missing recovery continuation");
                recovery=new Properties();try(var in=Files.newInputStream(RECOVERY_INPUT)){recovery.load(in);}
            }else require(!Files.exists(RECOVERY_INPUT),"unexpected recovery continuation");
            recoveryComposed=recoveryArmed=false;recoveryBodies.clear();
            require(s.overworld().getChunkSource().getGenerator().getClass().getSimpleName().toLowerCase(Locale.ROOT).contains("flat"),"Creative Superflat required");
            level=s.overworld();rt=ServerFoundationRuntime.openBound(s,this::permitsTransportMutation,real->real);
            var rules=s.getGameRules();var spawn=net.minecraft.world.level.gamerules.GameRules.SPAWN_MOBS;rules.set(spawn,false,s);require(!rules.get(spawn),"spawn rule");
            log("START",capacityScenario?"full STANDARD mixed capacity; no repeated scoped NPC/park/scaffold tests":transportScenario?"full local regression composition":"scaffold-only native candidate; previously accepted transport not repeated; M1.2 not accepted");
        }catch(Exception ex){startupError=ex.toString();ex.printStackTrace(System.err);}
    }
    @SubscribeEvent public void stop(ServerStoppingEvent e){if(server!=e.getServer())return;
        try{try{if(rt!=null&&!RECOVERY_RESUME)BoardingNativeObservation.finish();}catch(Exception diagnosticFailure){log("DIAG_OBSERVATION_FAILED",diagnosticFailure.toString());diagnosticFailure.printStackTrace(System.err);}if(lift!=null)lift.close();if(rt!=null){rt.stop();log("STOP","journal drained");}}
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
            if(RECOVERY_RESUME){resumeBoard();return;}
            BoardingNativeObservation.before(level,rt,this);
            rt.post();
            BoardingNativeObservation.after(level,rt,this);
            if(diagnosticDepartureFailure!=null){observeFailedDeparture();return;}
            if(!configured){if(warmup==0)say("Test startar automatiskt om 10 sekunder.");if(++warmup==200)player.teleportTo(X+10.5,player.getY()+1,Z+25.5);
                if(warmup<240||!readyChunks()){if(warmup>1800||System.nanoTime()-startAt>90*TransportDeadline.SECOND)finish("INCOMPLETE_TIMEOUT","arena chunks unavailable");return;}configure();configured=true;}
            if(playtestScenario&&capacity!=null&&capacity.playtestStarted){capacity.playtestTick();return;}
            require(index<steps.size(),"no terminal step");var s=steps.get(index);if(age++==0){deadline.start(System.nanoTime());heartbeatLabel=(index+1)+"/"+steps.size()+" "+s.label();heartbeatAt=0;heartbeat();log("STEP",s.label());say("["+(index+1)+"/"+steps.size()+"] "+s.label());}
            boolean ride=s.label().startsWith("actual ");long now=System.nanoTime();
            if(ride&&!rt.lane.metrics().inFlight())deadline.progress(now,progressKey());
            String expired=deadline.expired(now,(ride?120:60)*TransportDeadline.SECOND,(ride?25:60)*TransportDeadline.SECOND);
            if(expired!=null){finish("INCOMPLETE_TIMEOUT",expired+"; "+s.label()+"; "+diagnostic());return;}
            if(age%100==0)log("WAIT_SAMPLE",s.label()+"; "+diagnostic());
            if(rt.lane.metrics().inFlight())return;
            if(s.run().getAsBoolean()){if(!done)log("STEP_DONE",s.label());index++;age=0;}
        }catch(Exception ex){
            ex.printStackTrace(System.err);
            if(capacityScenario&&diagnosticDepartureFailure==null&&"departure without full mixed occupancy".equals(ex.getMessage())&&rt!=null&&!rt.lane.metrics().inFlight()){
                diagnosticDepartureFailure="step="+index+"; "+ex;
                diagnosticDepartureCar=rt.root.lifts.car(CAR).orElseThrow();
                diagnosticDeparturePost=rt.posts();diagnosticDepartureNanos=System.nanoTime();
                log("DIAG_ORIGINAL_ORACLE_FAIL",diagnosticDepartureFailure);
                return;
            }
            finish("FAIL","step="+index+"; "+ex+"; "+diagnostic());
        }
    }
    /** Checkpoint a real mixed BOARD before ordinary client exit. No next driver
     * Post is allowed after this observation; normal seal and vanilla save follow.
     * The external properties file describes expected identities, never grants them. */
    private boolean checkpointBoard(){
        var c=rt.root.lifts.car(CAR).orElseThrow();var held=rt.root.lifts.manifest(CAR);
        if(c.phase()!=Phase.BOARD){
            require(c.phase()!=Phase.CLOSING&&c.phase()!=Phase.MOVING,"mixed BOARD checkpoint missed");
            return false;
        }
        if(held.stream().noneMatch(t->t.player()&&t.state()==TicketState.RIDING)||held.stream().noneMatch(t->t.state()==TicketState.OFFERED))return false;
        require(held.size()==21&&rt.root.lifts.reconciledCar(CAR),"checkpoint requires full original mixed manifest");
        var data=new Properties();
        data.setProperty("car",c.toString());data.setProperty("actionSession",rt.root.lifts.action(CAR).orElseThrow().session().toString());
        data.setProperty("sequence",Long.toString(rt.root.sequence()));data.setProperty("player",player.getUUID().toString());
        data.setProperty("checkpointToken",session);
        for(var t:held){
            data.setProperty("ticket."+t.person(),t.toString());
            if(!t.player()){
                var person=rt.root.people.require(t.person());var v=capacity.npc(t.person());
                require(v!=null&&v.isNoAi(),"missing original checkpoint body");
                data.setProperty("body."+t.person(),person.body().toString());data.setProperty("pose."+t.person(),bodySample(v));
            }
        }
        var overflow=rt.root.lifts.ticket(capacity.npcIds.getLast()).orElseThrow();
        require(overflow.order()==22&&overflow.state()==TicketState.WAITING,"checkpoint overflow");
        data.setProperty("overflow",overflow.toString());
        data.setProperty("body."+overflow.person(),rt.root.people.require(overflow.person()).body().toString());
        data.setProperty("playerPose",bodySample(player));
        try(var out=Files.newOutputStream(Path.of("sbt-k3-evidence/recovery-checkpoint.properties"),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)){data.store(out,"Observed native checkpoint; not authorization");}
        catch(java.io.IOException ex){throw new IllegalStateException(ex);}
        log("RECOVERY_CHECKPOINT","sequence="+rt.root.sequence()+"; car="+c+"; manifest="+held+"; overflow="+overflow);
        // Freeze at the observed durable boundary, not after another gameplay tick.
        try{BoardingNativeObservation.finish();lift.close();lift=null;rt.stop();rt=null;log("STOP","journal drained at checkpoint");}
        catch(Exception ex){throw new IllegalStateException("checkpoint seal",ex);}
        finish("RECOVERY_CHECKPOINT_READY","actual mixed BOARD; normal client save required");
        return true;
    }
    private void verifyOriginalBoard(){
        var root=rt.root;
        recoveryCar=root.lifts.car(CAR).orElseThrow();recoveryManifest=List.copyOf(root.lifts.manifest(CAR));
        require(recoveryCar.phase()==Phase.BOARD&&recoveryCar.toString().equals(recovery.getProperty("car"))&&recoveryManifest.size()==21,"replayed car or manifest differs");
        require(!root.lifts.reconciledCar(CAR)&&!root.lifts.action(CAR).orElseThrow().session().toString().equals(recovery.getProperty("actionSession")),"old car authority survived");
        require(root.sequence()==Long.parseLong(recovery.getProperty("sequence"))+3,"unexpected durable stop/open/boot boundary");
        require(player.getUUID().toString().equals(recovery.getProperty("player")),"different actual player");
        require(!session.equals(recovery.getProperty("checkpointToken")),"old diagnostic session reused");
        for(var t:recoveryManifest){
            require(t.toString().equals(recovery.getProperty("ticket."+t.person())),"replayed ticket differs "+t.person());
            if(!t.player()){
                var b=root.people.require(t.person()).body();
                require(b.toString().equals(recovery.getProperty("body."+t.person()))&&!root.people.authorizes(t.person(),b.entity(),b.generation()),"replayed NPC identity/authority differs");
                recoveryBodies.put(t.person(),b);
            }
        }
        recoveryOverflow=root.lifts.ticket(id(120)).orElseThrow();
        require(recoveryOverflow.toString().equals(recovery.getProperty("overflow")),"replayed overflow differs");
        var b=root.people.require(recoveryOverflow.person()).body();
        require(b.toString().equals(recovery.getProperty("body."+recoveryOverflow.person())),"overflow body differs");
        recoveryBodies.put(recoveryOverflow.person(),b);
        log("RECOVERY_REPLAY","sequence="+root.sequence()+"; car="+recoveryCar+"; originalTickets="+recoveryManifest.size()+"; bodies="+recoveryBodies.size()+"; unarmed=true; player="+bodySample(player));
    }
    /** Recompose only session-local ports from persisted identity and reviewed
     * arena configuration. No setup, paint, new tickets, spawning or teleport. */
    private void resumeBoard(){
        try{
            if(++warmup>1200||System.nanoTime()-startAt>65*TransportDeadline.SECOND){finish("INCOMPLETE_TIMEOUT","BOARD recovery absolute deadline; last="+recoveryLastStatus+"; "+diagnostic());return;}
            if(!recoveryComposed){
                if(!recoveryProgress("WAIT_RESTORED_CHUNKS"))return;
                rt.post();if(rt.lane.metrics().inFlight()||!readyChunks())return;
                verifyOriginalBoard();capacity=new CapacityScenario();capacity.configure();
                recoveryComposed=true;log("RECOVERY_REATTACHED","no setup steps; writes="+rt.port.writes());return;
            }
            if(!recoveryArmed){
                // Entity load and the real brain/identity fences are part of the proof.
                for(var entry:recoveryBodies.entrySet()){
                    var b=entry.getValue();var v=level.getEntity(b.entity());
                    if(!(v instanceof Villager npc)||!npc.isAlive()||!NativeStationPresence.marked(npc)||!npc.isNoAi()){
                        recoveryProgress("WAIT_ORIGINAL_NPC person="+entry.getKey()+" entity="+b.entity()+" actual="+(v==null?"missing":v.getClass().getSimpleName()));return;
                    }
                }
                if(!rt.root.hasRuntimeDriver()){
                    rt.root.driver(new SimulationDriver.Ports(s->false,(o,p,t)->CashTypes.RevenueProof.UNKNOWN,motion,(p,t)->false,null,0,null,0,motion),Set.of(Mode.LIFT),64,null,0,null,null,capacity.ports);
                    rt.enableDriverPosts(()->ServerFoundationRuntime.ordinaryDayTime(level),1000);
                }
            }
            rt.post();if(rt.lane.metrics().inFlight())return;
            var root=rt.root;var c=root.lifts.car(CAR).orElseThrow();
            for(var entry:recoveryBodies.entrySet())require(root.people.require(entry.getKey()).body().equals(entry.getValue())&&level.getEntity(entry.getValue().entity()) instanceof Villager,"original NPC lost/replaced");
            require(root.lifts.ticket(recoveryOverflow.person()).filter(recoveryOverflow::equals).isPresent(),"overflow request changed");
            if(!recoveryArmed){
                if(!root.lifts.reconciledCar(CAR)){
                    require(c.equals(recoveryCar)&&root.lifts.manifest(CAR).equals(recoveryManifest)&&rt.port.writes()==recoveryWrites,"unarmed car advanced or wrote");
                    recoveryProgress(recoveryObservation());
                    return;
                }
                recoveryArmed=true;log("RECOVERY_REJOIN","post="+rt.posts()+"; sequence="+root.sequence()+"; car="+c);
            }
            if(!recoveryProgress("ARMED_"+c.phase()+"_"+c.revision()+"_"+root.lifts.manifest(CAR).stream().mapToLong(Ticket::order).sum()+" physicalWrites="+rt.port.writes()))return;
            if(c.phase()!=Phase.MOVING)return;
            int returned=0,retained=0;
            for(var old:recoveryManifest){
                var t=root.lifts.ticket(old.person()).orElseThrow();
                require(t.equals(old.withState(t.state())),"original ticket identity changed");
                if(t.state()==TicketState.WAITING){require(old.state()==TicketState.OFFERED,"old rider returned");returned++;}
                else {require(t.state()==TicketState.RIDING,"unsettled offer at departure");retained++;}
            }
            require(returned>0&&retained>0&&returned+retained==21,"non-discriminating recovery departure");
            var close=StationDoor.id(new Action(CAR,c.revision()-2,root.lifts.action(CAR).orElseThrow().session(),root.lifts.action(CAR).orElseThrow().observationEpoch(),Phase.CLOSING));
            require(root.world.group(close).filter(g->g.phase()==WorldMutationGateway.Phase.VERIFIED).isPresent(),"missing verified original close");
            var first=CabinGeometry.stepId(CAR,c.revision(),new Pose(service.station(c.station()).height(),8));
            if(root.world.group(first).filter(g->g.phase()==WorldMutationGateway.Phase.VERIFIED).isEmpty())return;
            log("RECOVERY_RESULT","returned="+returned+"; retained="+retained+"; originalBodies="+recoveryBodies.size()+"; close="+close+"; firstMotion="+first);
            finish("PASS_LOADED_BOARD_RECOVERY_SCOPED","same original mixed BOARD; verified close and first motion after fresh rejoin");
        }catch(Exception ex){ex.printStackTrace(System.err);finish("FAIL_RECOVERY",ex+"; "+diagnostic());}
    }
    /** The original occupancy assertion already failed. Continue ordinary Posts
     * only to see whether its first carrier step really becomes VERIFIED and
     * physically matches its target; no fixture writes or acceptance override. */
    private void observeFailedDeparture(){
        var expired=rt.posts()-diagnosticDeparturePost>=160||System.nanoTime()-diagnosticDepartureNanos>20*TransportDeadline.SECOND;
        if(!rt.lane.metrics().inFlight()){
            var c=diagnosticDepartureCar;
            var pose=new Pose(service.station(c.station()).height(),8);
            var next=CabinGeometry.step(service,layout,c,pose,palette);
            if(next.isPresent()){
                var op=CabinGeometry.stepId(CAR,c.revision(),pose);
                var group=rt.root.world.group(op).orElse(null);
                if(group!=null&&group.phase()==WorldMutationGateway.Phase.VERIFIED){
                    boolean readback=next.get().target().entrySet().stream().allMatch(v->rt.port.observe(v.getKey()).fingerprint().equals(v.getValue()));
                    log("DIAG_FAILED_DEPARTURE_FIRST_STEP","op="+op.value()+"; verified=true; liveReadback="+readback+"; post="+rt.posts()+"; manifest="+rt.root.lifts.manifest(CAR));
                    finish("FAIL",diagnosticDepartureFailure+"; first physical step readback="+readback);return;
                }
            }
        }
        if(expired){log("DIAG_FAILED_DEPARTURE_FIRST_STEP","not observed within bound");finish("FAIL",diagnosticDepartureFailure+"; physical step not established");}
    }
    private boolean readyChunks(){for(int x=(capacityScenario?X-4:X)>>4;x<=(X+(capacityScenario?29:17))>>4;x++)for(int z=Z>>4;z<=(Z+25)>>4;z++)if(level.getChunkSource().getChunkNow(x,z)==null)return false;return true;}
    private static CellKey cell(int x,int y,int z){return new CellKey(DIM,x,y,z);}
    private static CellKey dy(CellKey c,int delta){return cell(c.x(),c.y()+delta,c.z());}
    private static BlockPos pos(CellKey c){return new BlockPos(c.x(),c.y(),c.z());}
    private NativeLiftAccess.StationAccess station(Node n){int y=n.anchor().y();var walk=new HashSet<CellKey>();var through=new HashSet<CellKey>();for(int x=X;x<=X+5;x++){through.add(cell(x,y,Z+14));through.add(cell(x,y,Z+15));for(int z=Z+13;z<=Z+17;z++)walk.add(cell(x,y,z));}return new NativeLiftAccess.StationAccess(n.id(),List.of(cell(X+3,y,Z+16),cell(X+4,y,Z+16)),List.of(cell(X,y,Z+17),cell(X+1,y,Z+17)),through,walk);}
    private Car itinerary(Node from,Node to){return new Car(CAR,SERVICE,from.id(),to.id(),Direction.between(from.anchor().y(),to.anchor().y()),Phase.MOVING,1,0);}
    private void sweep(Car c){var p=new Pose(service.station(c.station()).height(),8);while(true){var n=CabinGeometry.step(service,layout,c,p,palette);if(n.isEmpty())return;n.get().expected().keySet().forEach(k->expected.putIfAbsent(k,"air"));allowEffects(n.get().expected(),n.get().target());p=n.get().after().pose();}}
    private static BlockState state(String v){return switch(v){case "air"->Blocks.AIR.defaultBlockState();case "stone"->Blocks.STONE_BRICKS.defaultBlockState();case "obsidian"->Blocks.OBSIDIAN.defaultBlockState();case "iron"->Blocks.IRON_BLOCK.defaultBlockState();case "glass"->Blocks.GLASS.defaultBlockState();default->{var f=v.split(":");require(f.length==5&&f[0].equals("lift-door"),"unknown fixture material");yield Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING,net.minecraft.core.Direction.valueOf(f[1].toUpperCase(Locale.ROOT))).setValue(DoorBlock.HALF,f[3].equals("upper")?DoubleBlockHalf.UPPER:DoubleBlockHalf.LOWER).setValue(DoorBlock.HINGE,f[2].equals("left")?DoorHingeSide.LEFT:DoorHingeSide.RIGHT).setValue(DoorBlock.OPEN,f[4].equals("open")).setValue(DoorBlock.POWERED,false);}};}
    /** A3 v75.3.2 natural surface preflight; only disposable fixture cells. */
    private void paintSurfaceFixture(int feetY){
        int deck=feetY-1;
        require(deck>=level.getMinY()+1&&level.isInWorldBounds(new BlockPos(X+17,feetY+12,Z+25)),"fixture outside build height");
        for(var k:expected.keySet()){
            var at=pos(k);require(level.isInWorldBounds(at)&&level.isPositionEntityTicking(at),"fixture chunk not ticking");
            if(k.y()==deck){
                require(level.getBlockState(at).is(Blocks.GRASS_BLOCK)&&level.getBlockState(new BlockPos(k.x(),deck-1,k.z())).is(Blocks.DIRT),"not pristine natural surface "+k);
            }else require(k.y()>deck&&rt.port.observe(k).fingerprint().equals("air"),"nonempty arena "+k);
        }
        var order=new ArrayList<>(expected.entrySet());order.sort(Comparator.comparingInt(e->e.getKey().y()));
        for(var e:order){var k=e.getKey();if(k.y()==deck||!e.getValue().equals("air"))require(level.setBlock(pos(k),state(e.getValue()),2),"fixture write refused "+k);}
        log("FIXTURE","tower="+TOWER+"; surface="+deck+"; coreY="+deck+"; feetY="+feetY+"; expected="+expected.size()+"; player="+player.getUUID());
    }
    private void configure(){
        if(capacityScenario){capacity=new CapacityScenario();capacity.configure();return;}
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
        if(!transportScenario){expected.clear();allowedEffects.clear();expected.put(cell(X,y-1,Z),"stone");}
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
        for(var n:transportScenario?List.of(origin,a,b,workStart,workA,workB,workC):List.of(workStart,workA,workB,workC))command("route node "+n.id(),()->root.routes.planNode(n),TransportProbe::yes);for(var e:transportScenario?List.of(walk,up,down,startEdge,bridge,back,column):List.of(startEdge,bridge,back,column))command("route edge "+e.id(),()->root.routes.planEdge(e),TransportProbe::yes);
        if(transportScenario){
        command("register initial shaft",()->root.lifts.planRegister(service,CAR,a.id(),layout,(s,l,c,i)->expected.entrySet().stream().allMatch(e->e.getValue().equals(rt.port.observe(e.getKey()).fingerprint()))),TransportProbe::yes);
        command("register second parked-at-upper car",()->root.lifts.planAddCar(SERVICE,SECOND,b.id(),(ss,ll,cc,ii)->expected.entrySet().stream().allMatch(e->e.getValue().equals(rt.port.observe(e.getKey()).fingerprint()))),TransportProbe::yes);
        command("declare spawn-support section",()->root.builds.planRegister(section),v->require(v.pending()==1,"support plan"));
        verifySupport(section,support,id(8));
        }
        command("declare builder spawn-support section",()->root.builds.planRegister(workProfileSection),v->require(v.pending()==1,"builder support plan"));verifySupport(workProfileSection,workSupport,id(54));
        for(var sectionWork:List.of(workOut,workBack,workUp))command("declare fixture worksite "+sectionWork.id(),()->root.builds.planRegister(sectionWork),v->require(v.pending()==1,"pending worksite"));
        // Claim the reviewed fixture cells, including fixed walls. Batch distinct baseline observations.
        var keys=new ArrayList<>(expected.keySet());keys.remove(support);keys.remove(workSupport);for(int i=0;i<keys.size();i+=32){var batch=List.copyOf(keys.subList(i,Math.min(i+32,keys.size())));command("claim exact initial cells "+i,()->{var events=new ArrayList<Event>();for(var k:batch){var t=root.world.planClaim(k,TOWER,expected.get(k),rt.port);require(t.value().code()==WorldMutationGateway.Code.ACCEPTED,"claim "+k+": "+t.value());events.addAll(t.events());}return Transition.of(true,events);},TransportProbe::yes);}
        if(transportScenario){
        command("create logical person",()->root.people.planCreate(PERSON,"Native transport test",Depth.PERSISTENT,origin.id()),v->require(v.id().equals(PERSON),"identity"));
        command("request WALK + LIFT route",()->root.trips.planStart(PERSON,root.people.require(PERSON).revision(),b.id(),Set.of(Mode.WALK,Mode.LIFT),64),v->require(v.current().mode()==Mode.WALK,"first leg WALK"));
        }
        action("compose actual station/movement/driver",()->{
            if(transportScenario){var check=new RoomVolumeReadback(profile,root.builds,root.routes,root.world,rt.port);require(check.completeCheck(section).matches(),"spawn profile mismatch");}
            require(new RoomVolumeReadback(workProfile,root.builds,root.routes,root.world,rt.port).completeCheck(workProfileSection).matches(),"builder spawn profile");rt.installStationPresence(transportScenario?List.of(profile,workProfile):List.of(workProfile));motion=rt.installMovement();if(transportScenario)carrier=rt.installPlayerCarrier(wire);scaffolds=rt.installScaffoldAccess(NativeScaffoldBlock.state(),List.of(new NativeScaffoldAccess.Span(bridge.id()),new NativeScaffoldAccess.Span(back.id()),new NativeScaffoldAccess.Span(column.id(),columnSupports.getFirst())));if(transportScenario)lift=rt.openLiftAccess(SERVICE,palette,List.of(sa,sb));root.driver(new SimulationDriver.Ports(s->false,(o,p,t)->CashTypes.RevenueProof.UNKNOWN,motion,(p,t)->false,null,0,null,0,motion),Set.of(Mode.WALK,Mode.LIFT),64,null,0,null,scaffolds.ports(8),transportScenario?observedPorts():null);transportWritesEnabled=true;log("WRITE_SCOPE","reviewed changing cell transitions="+allowedEffects.size()+"; tower="+TOWER);rt.enableDriverPosts(()->ServerFoundationRuntime.ordinaryDayTime(level),1000);});
        if(transportScenario){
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
        command("request real player from vacated upper dock",()->root.lifts.planPlayerQueue(player.getUUID(),SERVICE,b.id(),a.id(),BOTH,lift),t->{require(t.player()&&t.from().equals(b.id()),"real player ticket");playerOrder=t.order();});
        step("actual revive same second car and player descent",()->{observeLifecycle();return playerRide();});
        }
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
        action("terminal evidence",()->{verifyTerminal();log("RESULT",transportScenario?"npc="+entity+"; player="+player.getUUID()+"; builder="+builderBody+"; writes="+rt.port.writes():"builder="+builderBody+"; generation="+builderGen+"; supports=10; writes="+rt.port.writes()+"; noTransport=true");finish(transportScenario?"PASS_M12_LOADED_INTEGRATION_SCOPED":"PASS_M12_SCAFFOLD_SCOPED",transportScenario?"combined regression; full capacity, floor takeover and general recovery not accepted":"horizontal JIT, FS4 progressive retreat, vertical JIT and cleanup; transport not rerun; floor takeover and general recovery not accepted");});
    }
    private void verifyTerminal(){
        var root=rt.root;require(retreatProgress&&(!transportScenario||parkObserved&&restoreObserved&&playerRiding&&playerExit!=null),"missing required physical scenario");
        require(root.scaffolds.activeCount()==0&&root.lifts.ticket(player.getUUID()).isEmpty()&&root.trips.trip(BUILDER).isEmpty()&&root.worksites.mandate(BUILDER).isEmpty(),"residual custody, worksite or scaffold");
        var ids=new HashSet<UUID>();ids.addAll(bridgeOriginals.values());ids.addAll(reverseOriginals.values());ids.addAll(columnOriginals.values());
        require(bridgeOriginals.size()==3&&reverseOriginals.size()==3&&columnOriginals.size()==4&&ids.size()==10&&retiredSupports.equals(new HashSet<>(reverseOriginals.values()))&&allAir(bridgeSupports)&&allAir(columnSupports),"incomplete original scaffold cleanup");
        var v=builder();require(v!=null&&at(v,workC.anchor())&&v.onGround()&&!v.isNoGravity()&&root.people.require(BUILDER).anchor().equals(workC.id()),"builder not at verified final platform");
        if(!transportScenario)require(root.lifts.activeCarCount()==0&&root.people.person(PERSON).isEmpty()&&rt.port.writes()==20,"scaffold-only scope violated");
    }
    /** A new independent test scenario, NOT recovery or transport. One initial placement
     * after the NPC round trip has completed. No pose writes once a player ticket exists. */
    private void initializePlayerScenario(Node destination){
        var root=rt.root;var c=destination.anchor();
        require(root.trips.trip(PERSON).isEmpty()&&root.lifts.ticket(PERSON).isEmpty()&&root.lifts.ticket(player.getUUID()).isEmpty(),"active transport at player scenario boundary");
        require(root.lifts.car(CAR).filter(v->v.phase()==Phase.IDLE&&v.station().equals(a.id())).isPresent()&&root.lifts.car(SECOND).filter(v->v.phase()==Phase.DORMANT&&v.station().equals(destination.id())).isPresent(),"upper station not vacated");
        require(rt.port.observe(dy(c,-1)).fingerprint().equals("stone")&&rt.port.observe(c).fingerprint().equals("air")&&rt.port.observe(dy(c,1)).fingerprint().equals("air"),"player start platform not physically clear");
        require(level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,new net.minecraft.world.phys.AABB(c.x(),c.y(),c.z(),c.x()+1,c.y()+2,c.z()+1),v->v!=player).isEmpty(),"player start platform occupied");
        log("PLAYER_PREPARE",bodySample(player)+"; NPC trip complete; no player ticket");
        prepareGroundedPlayer(c);
        log("PLAYER_INITIAL","player="+player.getUUID()+"; station="+destination.id()+"; setup only before ticket; "+bodySample(player));
    }
    /** Fixture placement only, before a ticket. Vanilla flight sync, followed by
     * normal physics. Never write onGround, bypass collision or grant a transport ACK. */
    private void prepareGroundedPlayer(CellKey c){
        require(player.isCreative()&&player.level()==level&&rt.root.lifts.ticket(player.getUUID()).isEmpty(),"grounded setup requires a fresh Creative player without ticket");
        require(!player.isNoGravity(),"unexpected gravity fence before player setup");
        var floor=dy(c,-1);
        require(rt.port.observe(floor).fingerprint().equals("stone")&&rt.port.observe(c).fingerprint().equals("air")&&rt.port.observe(dy(c,1)).fingerprint().equals("air"),"player setup platform not physically clear");
        require(level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,new net.minecraft.world.phys.AABB(c.x(),c.y(),c.z(),c.x()+1,c.y()+2,c.z()+1),v->v!=player).isEmpty(),"player setup platform occupied");
        boolean wasFlying=player.getAbilities().flying;
        player.getAbilities().flying=false;
        player.onUpdateAbilities();
        player.teleportTo(c.x()+.5,c.y(),c.z()+.5);
        player.setDeltaMovement(0,0,0);
        require(!player.getAbilities().flying&&!player.isNoGravity(),"grounded player setup did not disable flight");
        log("DIAG_GROUNDED_SETUP",bodySample(player)+"; wasFlying="+wasFlying+"; flying=false; ticket=none");
    }
    /** New physical acceptance candidate. Initial topology and demand are staged;
     * native first-body, path and carrier ports perform all motion. No NPC fixture
     * pose, synthetic arrival, logical clock advance or client ACK in this class. */
    private final class CapacityScenario {
        private final int cx=X+8,cz=Z;
        private final List<UUID> npcIds=java.util.stream.LongStream.range(100,playtestScenario?106:121).mapToObj(TransportProbe::id).toList();
        private final Map<UUID,UUID> bodies=new LinkedHashMap<>();
        private final Map<UUID,Long> orders=new LinkedHashMap<>();
        private final Map<UUID,CellKey> exits=new LinkedHashMap<>();
        private final Map<UUID,String> exitSamples=new LinkedHashMap<>();
        private final Set<UUID> arrived=new LinkedHashSet<>(),queueObserved=new HashSet<>();
        private CellKey obstruction;private int obstructionIndex;private long blockedAt=-1,blockedWrites;private boolean obstacleCleared;private OperationId obstructedOriginal;
        private NativeLiftAccess.StationAccess lower,upper;
        private LiftStepper.Ports ports;private Car ride;private boolean fullyBoarded;
        private long firstStepPost=-1,lastStepPost=-1;private int receiptCount;
        private final Set<OperationId> receipts=new HashSet<>();
        private final List<Long> receiptPosts=new ArrayList<>();
        private NativeLiftAccess.StationAccess stationAt(Node n){
            int y=n.anchor().y();var walk=new HashSet<CellKey>();var through=new HashSet<CellKey>();var queue=new ArrayList<CellKey>();var egress=new ArrayList<CellKey>();
            for(int x=cx-11;x<=cx+20;x++)for(int z=cz+13;z<=cz+18;z++){var c=cell(x,y,z);walk.add(c);if(z==cz+14||z==cz+15)through.add(c);}
            for(int x=cx+3;x<=cx+14;x++)queue.add(cell(x,y,cz+16));for(int x=cx+14;x>=cx+3;x--)queue.add(cell(x,y,cz+17));
            for(int x=cx-11;x<=cx-1;x++)egress.add(cell(x,y,cz+16));for(int x=cx-11;x<=cx-2;x++)egress.add(cell(x,y,cz+17));
            if(playtestScenario||Boolean.getBoolean("sbt.diagnostic.compactEgress")){
                // Separate, near-first NPC parking columns, deeper slot before the
                // nearer one in the same column. The through rows stay unreserved.
                egress.clear();for(int x=cx+1;x>=cx-9;x--){egress.add(cell(x,y,cz+17));egress.add(cell(x,y,cz+16));}
                egress.add(cell(cx+2,y,cz+16)); // separate player-side landing
            }
            return new NativeLiftAccess.StationAccess(n.id(),queue,egress,through,walk);
        }
        private void configure(){
            var root=rt.root;
            int y=RECOVERY_RESUME?root.routes.node(id(10)).orElseThrow().anchor().y():level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,cx,cz);
            a=new Node(id(10),TOWER,cell(cx+2,y,cz+13),NodeKind.INTERIOR);b=new Node(id(11),TOWER,cell(cx+2,y+5,cz+13),NodeKind.INTERIOR);
            origin=new Node(id(9),TOWER,cell(cx+3,y,cz+13),NodeKind.INTERIOR);
            var review=new Edge(id(13),origin.id(),a.id(),Mode.WALK,1,1,true);var up=new Edge(id(14),a.id(),b.id(),Mode.LIFT,1,1,true);var down=new Edge(id(15),b.id(),a.id(),Mode.LIFT,1,1,true);
            service=new Service(SERVICE,TOWER,Profile.STANDARD,21,1,400,List.of(new Station(a.id(),y),new Station(b.id(),y+5)));layout=new Layout(DIM,cx,cz,Axis.Z_POS,4,5,VerticalReference.STANDING_FEET);palette=new Palette("iron","iron","glass");
            sweep(itinerary(a,b));sweep(itinerary(b,a));expected.putAll(CabinGeometry.shape(service,layout,new Pose(y,8),true,palette).cells());
            lower=stationAt(a);upper=stationAt(b);
            for(var s:List.of(lower,upper)){var d=StationDoor.shape(service,layout,s.station(),false);var opened=StationDoor.shape(service,layout,s.station(),true);allowEffects(d.leaves(),opened.leaves());allowEffects(opened.leaves(),d.leaves());expected.putAll(d.leaves());for(var k:d.supports())expected.put(k,"stone");for(var k:s.walk()){expected.put(dy(k,-1),"stone");expected.put(k,"air");expected.put(dy(k,1),"air");}}
            for(int h=y-1;h<=y+8;h++)for(int z=cz;z<=cz+12;z++)for(int x:List.of(cx,cx+3))expected.put(cell(x,h,z),"stone");
            // Connect upper platform to natural F0 at its outer corners, away from doors.
            for(int x:List.of(cx-11,cx+20))for(int z:List.of(cz+13,cz+18))for(int h=y+2;h<y+4;h++)expected.put(cell(x,h,z),"stone");
            var core=cell(cx-12,y-1,cz);expected.put(core,"stone");
            if(playtestScenario)for(var n:List.of(a,b)){expected.put(dy(n.anchor(),-1),"iron");expected.put(dy(finishPad(n),-1),"obsidian");}
            var support=dy(a.anchor(),-1);var section=new Section(id(16),TOWER,Kind.ROOM,Policy.STRICT,List.of(new Spec(support,playtestScenario?"iron":"stone",List.of())));
            var external=new LinkedHashMap<CellKey,String>();for(var n:List.of(origin,a))for(var k:List.of(n.anchor(),dy(n.anchor(),-1),dy(n.anchor(),1)))if(!k.equals(support))external.put(k,expected.get(k));
            var profile=new RoomVolumeReadback.Profile("m12-capacity-spawn-v1",section,external,List.of(origin,a),List.of(review),Map.of(review.id(),List.of(origin.anchor(),a.anchor())));
            rt.port.watchAll(expected.keySet());
            if(RECOVERY_RESUME){
                require(root.routes.node(a.id()).filter(a::equals).isPresent()&&root.routes.node(b.id()).filter(b::equals).isPresent()&&root.routes.node(origin.id()).filter(origin::equals).isPresent(),"restored route geometry mismatch");
                require(root.routes.edge(review.id()).filter(review::equals).isPresent()&&root.routes.edge(up.id()).filter(up::equals).isPresent(),"restored edge mismatch");
                require(root.lifts.service(SERVICE).filter(service::equals).isPresent()&&root.lifts.layout(SERVICE).filter(layout::equals).isPresent()&&root.builds.section(section.id()).filter(section::equals).isPresent(),"restored composition mismatch");
                require(steps.isEmpty(),"resume must not schedule fixture setup");
                rt.installStationPresence(List.of(profile));motion=rt.installMovement();carrier=rt.installPlayerCarrier(wire);
                lift=rt.openLiftAccess(SERVICE,palette,List.of(lower,upper));ports=lift.ports(BOTH);
                transportWritesEnabled=true;recoveryWrites=rt.port.writes();
                return;
            }
            step("fresh arena loaded",()->expected.keySet().stream().allMatch(k->rt.port.observe(k).availability()==WorldCellsPort.Availability.ENTITY_TICKING));
            action("paint initial capacity fixture only",()->{paintSurfaceFixture(y);prepareGroundedPlayer(playtestScenario?idlePad(a):a.anchor());log("CAPACITY_PLAYER_INITIAL",bodySample(player));});
            step("exact fixture readback",()->expected.entrySet().stream().allMatch(e->e.getValue().equals(rt.port.observe(e.getKey()).fingerprint())));
            var host=new Actor(id(1),true);var member=new Actor(id(2),false);command("fixture issue",()->root.towers.planIssue(host,TOWER.value(),member.player()),TransportProbe::yes);command("fixture place",()->root.towers.planPlace(member,TOWER.value(),0,"M1.2 capacity fixture",new Placement(core,Facing.NORTH,new Template(40,24,5,10),new HeightLimits(level.getMinY(),320)),ServerFoundationRuntime.ordinaryDayTime(level)),TransportProbe::yes);
            command("start ordinary clock",()->root.towers.planStart(host,ServerFoundationRuntime.ordinaryDayTime(level)),TransportProbe::yes);command("register fixture upper floor",()->root.floors.planRegister(TOWER,1),TransportProbe::yes);
            for(var n:List.of(origin,a,b))command("route node "+n.id(),()->root.routes.planNode(n),TransportProbe::yes);for(var e:playtestScenario?List.of(review,up,down):List.of(review,up))command("route edge "+e.id(),()->root.routes.planEdge(e),TransportProbe::yes);
            command("register initial capacity shaft",()->root.lifts.planRegister(service,CAR,a.id(),layout,(ss,ll,cc,ii)->expected.entrySet().stream().allMatch(e->e.getValue().equals(rt.port.observe(e.getKey()).fingerprint()))),TransportProbe::yes);
            command("declare spawn-support section",()->root.builds.planRegister(section),v->require(v.pending()==1,"support plan"));verifySupport(section,support,id(8));
            var keys=new ArrayList<>(expected.keySet());keys.remove(support);for(int i=0;i<keys.size();i+=32){var batch=List.copyOf(keys.subList(i,Math.min(i+32,keys.size())));command("claim exact initial cells "+i,()->{var events=new ArrayList<Event>();for(var k:batch){var t=root.world.planClaim(k,TOWER,expected.get(k),rt.port);require(t.value().code()==WorldMutationGateway.Code.ACCEPTED,"claim "+k+": "+t.value());events.addAll(t.events());}return Transition.of(true,events);},TransportProbe::yes);}
            action("compose actual capacity station/movement",()->{require(new RoomVolumeReadback(profile,root.builds,root.routes,root.world,rt.port).completeCheck(section).matches(),"spawn profile mismatch");rt.installStationPresence(List.of(profile));motion=rt.installMovement();carrier=rt.installPlayerCarrier(wire);lift=rt.openLiftAccess(SERVICE,palette,List.of(lower,upper));ports=observed();transportWritesEnabled=true;require(rt.port.writes()==0,"fixture must not contain product writes");});
            step("actual player ready at origin",()->{
                if(!player.onGround()||player.isNoGravity()||player.getAbilities().flying||!at(player,playtestScenario?idlePad(a):a.anchor()))return false;
                require(root.lifts.ticket(player.getUUID()).isEmpty(),"player ticket appeared before capacity setup complete");
                log("DIAG_GROUNDED_READY",bodySample(player)+"; flying=false; ticket=none");return true;
            });
            if(!playtestScenario){
            command("request real leading player",()->root.lifts.planPlayerQueue(player.getUUID(),SERVICE,a.id(),b.id(),BOTH,lift),t->{require(t.player(),"player ticket");orders.put(t.person(),t.order());});
            step("actual player at first queue cell",()->queued(player.getUUID(),player,0));
            }
            // Staging exactly 22 calls before opening the normal dispatch driver.
            // Each NPC leaves the same legitimate initial spawn anchor under its own ticket;
            // the next logical person is not created until that spawn volume is free again.
            for(int i=0;i<npcIds.size();i++){var person=npcIds.get(i);int rank=i+1;
                command("create logical capacity NPC "+rank,()->root.people.planCreate(person,"Capacity NPC "+rank,Depth.PERSISTENT,a.id()),p->require(p.id().equals(person),"person identity"));
                step("actual initial NPC body "+rank,()->npc(person)!=null);
                command("request lift trip "+rank,()->root.trips.planStart(person,root.people.require(person).revision(),b.id(),Set.of(Mode.LIFT),32),t->require(t.current().mode()==Mode.LIFT,"lift trip"));
                command("admit actual capacity ticket "+rank,()->root.liftStepper.planAdmission(person,ports),r->{require(r.outcome()==LiftFleet.Outcome.PROGRESSED,"queue: "+r);orders.put(person,root.lifts.ticket(person).orElseThrow().order());});
                step("actual spawn cleared for next NPC "+rank,()->npc(person)!=null&&spawnClear());
            }
            step(playtestScenario?"actual six NPC queue positions":"actual all 22 queue positions",()->{boolean ready=playtestScenario||queued(player.getUUID(),player,0);for(int i=0;i<npcIds.size();i++){var v=npc(npcIds.get(i));ready=(v!=null&&queued(npcIds.get(i),v,i+(playtestScenario?0:1)))&&ready;}return ready;});
            if(!RECOVERY_CHECKPOINT&&!playtestScenario)action("introduce external future carrier obstruction",this::blockFutureStep);
            // The staged queue is prepared with ordinary dispatch disabled. Do not
            // start the first boarding window at the stale initial calendar cursor.
            // Catch up through the existing observed-world-clock transition before
            // enabling the driver; never inject arbitrary time or extend a deadline.
            command("align staged calendar to observed world clock",()->root.calendar.planAdvance(ServerFoundationRuntime.ordinaryDayTime(level),10000,false),cursor->{var state=root.calendar.state().orElseThrow();long observed=state.anchor().elapsedTicks(ServerFoundationRuntime.ordinaryDayTime(level));require(cursor==state.cursor()&&observed>=cursor&&observed-cursor<=40,"calendar not aligned before dispatch: "+cursor+" vs "+observed);log("CAPACITY_CLOCK_ALIGNED","cursor="+cursor+"; observed="+observed);});
            action(playtestScenario?"start ordinary dispatch for interactive traffic":"start ordinary dispatch with full demand",()->{int demand=playtestScenario?npcIds.size():22;require(orders.size()==demand&&root.lifts.queueHead(SERVICE,a.id(),Direction.UP,24).size()==demand&&root.lifts.manifest(CAR).isEmpty(),"expected original queued requests");log("CAPACITY_QUEUE","orders="+orders+"; originalBodies="+bodies);root.driver(new SimulationDriver.Ports(s->false,(o,p,t)->CashTypes.RevenueProof.UNKNOWN,motion,(p,t)->false,null,0,null,0,motion),Set.of(Mode.LIFT),64,null,0,null,null,ports);rt.enableDriverPosts(()->ServerFoundationRuntime.ordinaryDayTime(level),1000);});
            if(playtestScenario){action("interactive control available",this::startPlaytest);return;}
            if(RECOVERY_CHECKPOINT){step("actual mixed BOARD checkpoint",TransportProbe.this::checkpointBoard);return;}
            step("actual full mixed ride and distinct arrivals",this::observeRide);
            action("terminal capacity evidence",()->{verifyTerminal();finish("PASS_M12_SHARED_CAPACITY_SCOPED","full STANDARD one player and 20 NPCs, overflow retains original request; no full multi-player or general recovery acceptance");});
        }
        // The pad is an explicit test-fixture request, not a new game feature.
        // Every ride enters the ordinary command lane and needs original admission,
        // board, movement, exit and client release receipts. Never teleport after setup.
        private boolean playtestStarted,callLatched,finishRequested;
        private long playtestStart,finishAt,rideStart;
        private AsyncCommandLane.Ticket<Ticket> playtestCall;
        private AsyncCommandLane.Ticket<TripCoordinator.Trip> shuttle;
        private UUID shuttlePerson;
        private Ticket activeRide;
        private final Map<Long,ExitObservation> playtestProofs=new HashMap<>();
        private final Set<Direction> playtestDirections=EnumSet.noneOf(Direction.class);
        private final Set<UUID> shuttleStarted=new HashSet<>();
        private final Map<UUID,Long> npcIdleSince=new HashMap<>();
        private int rideCount,finishHold;
        private CellKey idlePad(Node n){return cell(cx+19,n.anchor().y(),cz+18);}
        private CellKey finishPad(Node n){return cell(cx+20,n.anchor().y(),cz+18);}
        private void startPlaytest(){
            playtestStarted=true;playtestStart=System.nanoTime();heartbeatLabel="PLAYTEST: walk onto the iron call pad; obsidian finish pad";
            log("PLAYTEST_READY","player="+player.getUUID()+"; lower="+a.anchor()+"; upper="+b.anchor()+"; finishLower="+finishPad(a)+"; finishUpper="+finishPad(b)+"; bodies="+bodies);
            say("PLAYTEST: Ga till jarnplattan vid hissdorren for att bestalla resa till andra vaningen. Hissen guidar dig.");
            say("Efter avstigning: ga tillbaka till jarnplattan for en ny resa. Sta kvar pa obsidianplattan vid korridorens hogra ande for att avsluta.");
            say("Du har 6 minuter fri provning. Flyg inte och bygg inte om testarenan. NPC:er gor en tur och en retur.");
        }
        private void observePlaytestExit(Action action,Car car,List<Ticket> affected){
            for(var t:affected){var v=t.player()?player:npc(t.person());var station=car.station().equals(a.id())?lower:upper;
                require(v!=null,"playtest EXIT body unavailable");var k=station.egress().stream().filter(c->at(v,c)).findFirst().orElseThrow();
                var observation=new ExitObservation(t.order(),action.revision(),k,bodySample(v));var previous=playtestProofs.put(t.order(),observation);
                if(previous==null||previous.revision()!=observation.revision()||!previous.cell().equals(k))
                    log("PLAYTEST_EXIT_PROOF","order="+t.order()+"; revision="+action.revision()+"; post="+rt.posts()+"; person="+t.person()+"; station="+car.station()+"; player="+t.player()+"; cell="+k+"; "+bodySample(v));
            }
        }
        private void playtestTick(){
            var root=rt.root;long now=System.nanoTime();
            if(now-playtestStart>=360*TransportDeadline.SECOND&&!finishRequested){finishRequested=true;finishAt=now;}
            if(finishRequested&&now-finishAt>=90*TransportDeadline.SECOND){finish("PLAYTEST_INCOMPLETE","finish bound expired; "+diagnostic());return;}
            if(activeRide!=null&&now-rideStart>=120*TransportDeadline.SECOND){finish("PLAYTEST_INCOMPLETE","player ride bound expired; "+diagnostic());return;}
            boolean grounded=player.onGround()&&!player.isNoGravity()&&!player.getAbilities().flying;
            boolean onFinish=activeRide==null&&playtestCall==null&&grounded&&(at(player,finishPad(a))||at(player,finishPad(b)));
            finishHold=onFinish?finishHold+1:0;
            if(finishHold>=40&&!finishRequested){finishRequested=true;finishAt=now;}
            if(rt.lane.metrics().inFlight())return;
            if(playtestCall!=null){switch(playtestCall.state()){
                case QUEUED,PERSISTING->{return;}
                case UNKNOWN->throw new IllegalStateException("playtest call uncertain: "+playtestCall.reason());
                case REJECTED->{require(playtestCall.reason().contains("QueueUnavailable"),"unexpected call rejection: "+playtestCall.reason());log("PLAYTEST_CALL_REJECTED",playtestCall.reason());say("Bestallningen kunde inte tas emot. Kliv av jarnplattan och forsok igen.");playtestCall=null;}
                case SUCCEEDED->{activeRide=playtestCall.value();rideStart=now;log("PLAYTEST_CALL","order="+activeRide.order()+"; player="+activeRide.person()+"; trip="+activeRide.trip()+"; leg="+activeRide.leg()+"; from="+activeRide.from()+"; to="+activeRide.to());playtestCall=null;}
            }}
            var ticket=root.lifts.ticket(player.getUUID());
            if(activeRide!=null){
                if(ticket.isPresent()){require(ticket.get().order()==activeRide.order(),"original player ticket changed");return;}
                if(player.isNoGravity())return;
                var proof=playtestProofs.get(activeRide.order());require(proof!=null,"player ticket disappeared without EXIT proof");
                var car=root.lifts.car(CAR).orElseThrow();require(car.revision()>proof.revision(),"EXIT not committed");
                playtestDirections.add(activeRide.from().equals(a.id())?Direction.UP:Direction.DOWN);rideCount++;
                log("PLAYTEST_RIDE","order="+activeRide.order()+"; from="+activeRide.from()+"; to="+activeRide.to()+"; released=true; revision="+proof.revision()+"; cell="+proof.cell());
                activeRide=null;say("Resa klar. Du styr sjalv igen. Antal resor: "+rideCount);
            }else require(ticket.isEmpty(),"untracked player ticket");
            if(finishRequested){finish(playtestDirections.size()==2?"PLAYTEST_ROUND_TRIP_COLLECTED":"PLAYTEST_PARTIAL_COLLECTED","rides="+rideCount+"; directions="+playtestDirections+"; no product acceptance");return;}
            Node from=grounded&&at(player,a.anchor())?a:grounded&&at(player,b.anchor())?b:null;
            if(from==null)callLatched=false;
            if(from!=null&&!callLatched){var to=from==a?b:a;
                var queued=rt.lane.submit(()->root.lifts.planPlayerQueue(player.getUUID(),SERVICE,from.id(),to.id(),BOTH,lift));
                if(queued.isPresent()){playtestCall=queued.get();callLatched=true;return;}
            }
            // Return each original NPC once after a short dwell. The normal driver
            // admits the new lift leg from the already observed landing; no body recreation.
            if(shuttle!=null){switch(shuttle.state()){
                case QUEUED,PERSISTING->{return;}
                case SUCCEEDED->{shuttleStarted.add(shuttlePerson);log("PLAYTEST_NPC_RETURN","person="+shuttlePerson+"; serial="+shuttle.value().serial());shuttle=null;shuttlePerson=null;}
                default->throw new IllegalStateException("NPC return failed: "+shuttle.reason());
            }}
            for(var who:npcIds){if(shuttleStarted.contains(who)||root.trips.trip(who).isPresent()||root.lifts.ticket(who).isPresent())continue;
                var p=root.people.require(who);var v=npc(who);if(v==null||!p.anchor().equals(b.id())||!root.trips.canStart(who)||upper.egress().stream().noneMatch(k->at(v,k)))continue;
                long since=npcIdleSince.computeIfAbsent(who,k->rt.posts());if(rt.posts()-since<100)continue;
                var next=rt.lane.submit(()->root.trips.planStart(who,p.revision(),a.id(),Set.of(Mode.LIFT),32));
                if(next.isPresent()){shuttle=next.get();shuttlePerson=who;return;}
            }
        }
        private void verifyTerminal(){var root=rt.root;require(fullyBoarded&&receipts.size()==21&&arrived.size()==21&&bodies.size()==21&&exits.size()==21&&new HashSet<>(exits.values()).size()==21&&obstacleCleared&&receipts.contains(obstructedOriginal),"missing full mixed capacity/recovery proof");require(root.lifts.ticket(npcIds.getLast()).filter(t->t.state()==TicketState.WAITING&&t.order()==orders.get(npcIds.getLast())).isPresent(),"overflow ticket changed");log("CAPACITY_RESULT","npc=20; player=1; overflow=1; steps=21; originalBodies="+bodies+"; receiptPosts="+receiptPosts+"; spanPosts="+(lastStepPost-firstStepPost)+"; resumed="+obstructedOriginal.value());}

        private Villager npc(UUID who){var p=rt.root.people.person(who).orElse(null);if(p==null||p.body().state()!=BodyState.ACTIVE)return null;var e=level.getEntity(p.body().entity());require(e instanceof Villager&&rt.root.people.authorizes(who,p.body().entity(),p.body().generation()),"missing or unauthorized original NPC "+who);var v=(Villager)e;var before=bodies.putIfAbsent(who,v.getUUID());require(before==null||before.equals(v.getUUID()),"NPC body replaced "+who);if(before==null)log("CAPACITY_BODY","person="+who+"; generation="+p.body().generation()+"; "+bodySample(v));return v;}
        private boolean queued(UUID who,net.minecraft.world.entity.Entity v,int rank){var t=rt.root.lifts.ticket(who).orElse(null);if(t==null||t.state()!=TicketState.WAITING||!at(v,lower.queue().get(rank))||v instanceof Villager n&&(!n.onGround()||!n.isNoAi()))return false;if(queueObserved.add(who))log("CAPACITY_READY","person="+who+"; order="+t.order()+"; rank="+rank+"; "+bodySample(v));return true;}
        private boolean spawnClear(){var k=a.anchor();return level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,new net.minecraft.world.phys.AABB(k.x(),k.y(),k.z(),k.x()+1,k.y()+2,k.z()+1),e->true).isEmpty();}
        /** A future newly occupied air cell, not a rider's current support or any
         * earlier group's readback. External damage stimulus; never a product write. */
        private void blockFutureStep(){var pose=new Pose(a.anchor().y(),8);var itinerary=itinerary(a,b);var earlier=new HashSet<CellKey>();int index=0;
            while(true){var n=CabinGeometry.step(service,layout,itinerary,pose,palette);if(n.isEmpty())throw new IllegalStateException("no future carrier obstruction cell");var step=n.get();
                if(index>=9){var candidate=step.expected().entrySet().stream().filter(e->e.getValue().equals("air")&&!step.target().get(e.getKey()).equals("air")&&!earlier.contains(e.getKey())&&e.getKey().y()>a.anchor().y()+2).map(Map.Entry::getKey).sorted(Comparator.comparingInt(CellKey::y).thenComparingInt(CellKey::x).thenComparingInt(CellKey::z)).findFirst().orElse(null);
                    if(candidate!=null){obstruction=candidate;obstructionIndex=index;break;}}
                earlier.addAll(step.expected().keySet());pose=step.after().pose();index++;
            }
            require(rt.port.observe(obstruction).fingerprint().equals("air")&&level.setBlock(pos(obstruction),Blocks.STONE_BRICKS.defaultBlockState(),2),"could not place external future blocker");log("CAPACITY_BLOCK","cell="+obstruction+"; before=air; stimulus=stone; priorSteps="+obstructionIndex);
        }
        private void recoverObstruction(Car current,List<Ticket> held){
            if(obstacleCleared||ride==null||receiptCount<obstructionIndex)return;
            require(receiptCount==obstructionIndex&&current.revision()==ride.revision()&&current.phase()==Phase.MOVING&&held.size()==21&&held.stream().allMatch(t->t.state()==TicketState.RIDING),"obstruction did not retain full original custody");
            require(rt.port.observe(obstruction).fingerprint().equals("stone"),"external blocker was overwritten");
            if(!lastMotion.contains("GROUP_PREFLIGHT_WAIT"))return;
            var pose=new Pose(a.anchor().y(),8);for(int i=0;i<obstructionIndex;i++)pose=CabinGeometry.next(service,ride,pose).orElseThrow();
            var op=CabinGeometry.stepId(CAR,ride.revision(),pose);require(rt.root.world.group(op).isEmpty(),"known obstacle should not mint attempt/receipt");
            if(blockedAt<0){blockedAt=rt.posts();blockedWrites=rt.port.writes();obstructedOriginal=op;log("CAPACITY_WAIT","op="+op.value()+"; post="+blockedAt+"; writes="+blockedWrites+"; riders=21");return;}
            require(blockedWrites==rt.port.writes()&&obstructedOriginal.equals(op),"world writes or original changed during obstructed wait");
            if(rt.posts()-blockedAt<20)return;
            require(level.setBlock(pos(obstruction),Blocks.AIR.defaultBlockState(),2),"external baseline restore refused");obstacleCleared=true;log("CAPACITY_UNBLOCK","op="+op.value()+"; post="+rt.posts()+"; waitPosts="+(rt.posts()-blockedAt)+"; writes="+blockedWrites);
        }
        private LiftStepper.Ports observed(){var p=lift.ports(BOTH);LiftFleet.EvidencePort proof=(check,action,s,car,affected,custody)->{
                var result=p.evidence().prove(check,action,s,car,affected,custody);
                if(playtestScenario&&check==LiftFleet.Check.EXIT&&result==Proof.PHYSICAL&&car.id().equals(CAR)){observePlaytestExit(action,car,affected);return result;}
                if(check==LiftFleet.Check.EXIT&&result==Proof.PHYSICAL&&car.id().equals(CAR)&&car.station().equals(b.id()))for(var t:affected){var v=t.player()?player:npc(t.person());var cell=upper.egress().stream().filter(k->at(v,k)).findFirst().orElseThrow();require(t.order()==orders.get(t.person()),"exit original order");exits.put(t.person(),cell);exitSamples.put(t.person(),bodySample(v));}
                return result;
            };var observed=new LiftStepper.MotionPort(){
                public Optional<Transition<LiftFleet.Result>> planMoving(Action a){var t=p.motion().planMoving(a);lastMotion=t.map(x->x.value().reason()).orElse("READY_FOR_DOMAIN_READBACK");return t;}
                public Optional<Transition<LiftFleet.Result>> planDock(Action a){return p.motion().planDock(a);}
                public Optional<Transition<LiftFleet.Result>> planDockLifecycle(Action a){return p.motion().planDockLifecycle(a);}
            };return new LiftStepper.Ports(p.service(),p.access(),proof,observed);}
        private boolean observeRide(){var root=rt.root;var c=root.lifts.car(CAR).orElseThrow();var held=root.lifts.manifest(CAR);var overflow=root.lifts.ticket(npcIds.getLast()).orElseThrow();require(overflow.state()==TicketState.WAITING&&overflow.order()==orders.get(overflow.person()),"overflow admitted before original full ride");
            if(c.phase()==Phase.MOVING&&(ride==null||ride.revision()==c.revision())){if(ride==null)log("DIAG_DEPARTURE_MANIFEST","car="+c.id()+"; revision="+c.revision()+"; manifest="+held);require(held.size()==21&&held.stream().allMatch(t->t.state()==TicketState.RIDING)&&held.stream().filter(Ticket::player).count()==1,"departure without full mixed occupancy");if(ride==null){ride=c;fullyBoarded=true;log("CAPACITY_DEPARTURE","car="+c.id()+"; revision="+c.revision()+"; manifest="+held);}}
            if(ride!=null){var pose=new Pose(service.station(ride.station()).height(),8);while(true){var n=CabinGeometry.next(service,ride,pose);if(n.isEmpty())break;var op=CabinGeometry.stepId(CAR,ride.revision(),pose);if(root.world.group(op).filter(g->g.phase()==WorldMutationGateway.Phase.VERIFIED).isEmpty())break;if(receipts.add(op)){receiptCount++;lastStepPost=rt.posts();if(firstStepPost<0)firstStepPost=lastStepPost;receiptPosts.add(lastStepPost);log("CAPACITY_STEP","op="+op.value()+"; from="+pose+"; to="+n.get()+"; post="+lastStepPost); }pose=n.get();}}
            recoverObstruction(c,held);
            for(var who:orders.keySet()){if(who.equals(npcIds.getLast())||root.lifts.ticket(who).isPresent()||arrived.contains(who))continue;
                require(exits.containsKey(who),"ticket disappeared without native physical exit proof "+who);if(!who.equals(player.getUUID()))require(root.people.require(who).anchor().equals(b.id())&&root.trips.trip(who).isEmpty()&&npc(who)!=null,"wrong NPC arrival");else if(player.isNoGravity())continue;
                arrived.add(who);log("CAPACITY_EXIT","person="+who+"; order="+orders.get(who)+"; cell="+exits.get(who)+"; "+exitSamples.get(who));
            }
            return fullyBoarded&&receiptCount==21&&arrived.size()==21&&root.lifts.manifest(CAR).isEmpty();
        }
        private String progress(){var root=rt.root;var poses=new ArrayList<String>();for(var who:npcIds){var p=root.people.person(who).orElse(null);var v=p==null||p.body().entity()==null?null:level.getEntity(p.body().entity());poses.add(who+":"+root.lifts.ticket(who)+":"+roundedPose(v));}return "capacity car="+root.lifts.car(CAR)+"; player="+roundedPose(player)+"; playerTicket="+root.lifts.ticket(player.getUUID())+"; writes="+rt.port.writes()+"; arrived="+arrived.size()+"; receipts="+receiptCount+"; obstructionCleared="+obstacleCleared+"; motion="+lastMotion+"; npc="+poses;}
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
        if(ticket!=null||!playerRiding||player.isNoGravity())return false;
        require(restoreObserved&&playerMove!=null&&playerExit!=null&&playerExit.ticket()==playerOrder&&c.revision()>playerExit.revision()&&c.station().equals(a.id()),"missing committed physical player exit");
        // Current pose is intentionally not an arrival condition after release.
        // Door closing and the next boarding window are independent of this trip.
        int count=0;var pose=new Pose(service.station(playerMove.station()).height(),8);while(true){var n=CabinGeometry.next(service,playerMove,pose);if(n.isEmpty())break;var op=CabinGeometry.stepId(SECOND,playerMove.revision(),pose);require(root.world.group(op).filter(g->g.phase()==WorldMutationGateway.Phase.VERIFIED).isPresent(),"missing player original");log("PLAYER_STEP","op="+op.value()+"; from="+pose+"; to="+n.get());count++;pose=n.get();}
        require(count==13,"player downward steps");log("PLAYER_EXIT",playerExit.body()+"; steps="+count+"; ticket="+playerOrder+"; committedRevision="+c.revision()+"; released=true; current="+bodySample(player));return true;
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
        var root=rt.root;
        if(capacityScenario&&capacity!=null)return capacity.progress();
        if(!transportScenario){var p=root.people.person(BUILDER).orElse(null);var v=p==null||p.body().entity()==null?null:level.getEntity(p.body().entity());return (p==null?"NO_BUILDER":p.body()+":"+p.anchor())+":"+roundedPose(v)+":"+root.trips.trip(BUILDER)+":"+supportStates()+":"+rt.port.writes();}
        var p=root.people.person(PERSON).orElse(null);if(p==null)return "NO_PERSON";
        var actual=p.body().entity()==null?null:level.getEntity(p.body().entity());String pose="ABSENT";
        if(actual instanceof Villager v){var b=v.getBoundingBox();pose=Math.round((b.minX+b.maxX)*5)+":"+Math.round(b.minY*10)+":"+Math.round((b.minZ+b.maxZ)*5)+":"+v.onGround();}
        var car=root.lifts.car(CAR).orElseThrow();var ticket=root.lifts.ticket(PERSON).orElse(null);var bp=root.people.person(BUILDER).orElse(null);var bv=bp==null||bp.body().entity()==null?null:level.getEntity(bp.body().entity());
        String extra=root.lifts.car(SECOND)+":"+root.lifts.ticket(player.getUUID())+":"+roundedPose(player)+":"+root.scaffolds.activeCount()+":"+roundedPose(bv)+":"+root.trips.trip(BUILDER);
        return extra+":"+p.body()+":"+p.anchor()+":"+root.trips.trip(PERSON).map(x->x.index()).orElse(-1)+":"+(ticket==null?"NONE":ticket.state())+":"+car.phase()+":"+car.revision()+":"+rt.port.writes()+":"+pose;
    }
    private String supportStates(){var cells=new ArrayList<>(bridgeSupports);cells.addAll(columnSupports);return cells.stream().map(c->c+"="+rt.port.observe(c)+"/"+rt.root.scaffolds.activeAt(c)).toList().toString();}
    private String diagnostic(){try{if(rt==null||rt.lane.metrics().inFlight())return rt==null?"runtime unavailable":"append pending; post="+rt.posts()+"; lane="+rt.lane.metrics()+"; driver="+rt.lastDriverResult();if(capacityScenario&&capacity!=null)return capacity.progress()+"; policyDenied="+deniedChecks+"; lastPolicyDenial="+lastDenied+"; lastRefusal="+rt.port.lastRefusal()+"; driver="+rt.lastDriverResult();return "post="+rt.posts()+"; driver="+rt.lastDriverResult()+"; person="+rt.root.people.person(PERSON)+"; trip="+rt.root.trips.trip(PERSON)+"; ticket="+rt.root.lifts.ticket(PERSON)+"; car="+rt.root.lifts.car(CAR)+"; writes="+rt.port.writes()+"; lastRefusal="+rt.port.lastRefusal()+"; motion="+lastMotion+"; second="+rt.root.lifts.car(SECOND)+"; player="+bodySample(player)+"; playerFlying="+player.getAbilities().flying+"; playerTicket="+rt.root.lifts.ticket(player.getUUID())+"; builder="+rt.root.people.person(BUILDER)+"; builderTrip="+rt.root.trips.trip(BUILDER)+"; supports="+rt.root.scaffolds.activeCount()+"; supportStates="+supportStates()+"; policyAllowed="+permittedChecks+"; policyDenied="+deniedChecks+"; lastPolicyDenial="+lastDenied+"; "+actualBody(rt.root.people.person(PERSON).orElse(null));}catch(Exception e){return e.toString();}}
    private void step(String label,BooleanSupplier run){steps.add(new Step(label,run));}
    private void action(String label,Runnable run){step(label,()->{run.run();return true;});}
    private <V> void command(String label,Supplier<Transition<V>> plan,Consumer<V> check){step(label,new BooleanSupplier(){AsyncCommandLane.Ticket<V> ticket;public boolean getAsBoolean(){if(ticket==null){ticket=rt.lane.submit(plan).orElseThrow();return false;}return switch(ticket.state()){case QUEUED,PERSISTING->false;case SUCCEEDED->{check.accept(ticket.value());yield true;}default->throw new IllegalStateException(label+": "+ticket.state()+" "+ticket.reason());};}});}
    private static void require(boolean b,String why){if(!b)throw new IllegalStateException(why);}
    private static void yes(boolean v){require(v,"expected new command");}
    private void say(String text){if(player!=null)player.sendSystemMessage(Component.literal("SBT M1.2: "+text));}
    private void log(String kind,String detail){if(trace==null)return;try{Files.writeString(trace,java.time.Instant.now()+"\t"+session+"\t"+kind+"\t"+detail.replace('\n',' ').replace('\r',' ').replace('\t',' ')+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(java.io.IOException e){throw new IllegalStateException("trace write",e);}}
    private void finish(String status,String detail){if(done)return;done=true;try{heartbeatLabel="TERMINAL "+status;heartbeatAt=0;heartbeat();log("COMPLETE",status+"; "+detail);say(status+". Minecraft stangs och exporteras automatiskt.");System.out.println("SBT M1.2 COMPLETE: "+status+"; "+detail);if(session!=null){var tmp=Path.of("k3-auto-exit.tmp");Files.writeString(tmp,session+"\n"+status+"\n",StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);try{Files.move(tmp,READY,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,READY);}}}catch(Exception ex){ex.printStackTrace(System.err);say("Stang Minecraft normalt sa att felloggen exporteras.");}}
}
