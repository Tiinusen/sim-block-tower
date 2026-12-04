package com.simblocktower.fnd;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.application.EffectOutbox;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.scheduler.*;
import com.simblocktower.foundation.world.*;
import com.simblocktower.foundation.world.WorldMutationGateway.Code;
import com.simblocktower.neoforge.ServerFoundationRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.*;
import java.util.function.*;

/** ONLY test launcher. Real product foundation and ports; test actions never installed in the product. */
@Mod(FndProbe.MOD_ID)
public final class FndProbe {
    static final String MOD_ID="sbtfoundationprobe",SUITE="SBT_I02B_FOUNDATION_RUNTIME_20261129";
    private static final int HOME_X=1032,REMOTE_X=3080,Z=1032;
    private static final TowerId T1=tower(1),T2=tower(2);
    private static final OperationId FENCE=op(80);
    private static final DurableScheduler.Job RESTART=new DurableScheduler.Job(op(90),T1,0,"restart-witness");
    private static final DurableScheduler.Job RETRY=new DurableScheduler.Job(op(91),T2,0,"retry-witness");
    private static final OccurrenceRegistry.Key READY=new OccurrenceRegistry.Key("fnd","test-world","phase-one-ready");
    private static final OccurrenceRegistry.Key FINISHED=new OccurrenceRegistry.Key("fnd","test-world","phase-two-started");
    private record Step(String test,String label,BooleanSupplier run){}
    private static final class WitnessVillager extends Villager {WitnessVillager(ServerLevel level){super(EntityTypes.VILLAGER,level);}}
    private final List<Step> steps=new ArrayList<>();private final Map<CellKey,TowerId> permits=new HashMap<>();
    private volatile ServerFoundationRuntime rt;private ProbeStore disk;private FndEvidence log;private ServerPlayer player;private ServerLevel level;
    private int stepIndex,stepAge,warmup;private boolean configured,done,phaseTwo,exclusive;private long bootSequence;
    private CellKey first,foreign,offscreen,support,remote,denied,failCell;private MutationIntent firstI,conflictI,offI,supportI,removeSupport,remoteI,deniedI,failI;
    private ChunkObservationGate.Ticket oldChunk;private ProbeStore.Hold hold;private AsyncCommandLane.Ticket<WorldMutationGateway.Result> heldTicket;
    private long holdStart,holdWrites,holdSequence,awayWrites;private DurableScheduler.Claim retryClaim;private EffectOutbox.Effect delivery;
    private Villager body;private String currentTest="FND-01";
    public FndProbe(IEventBus bus,ModContainer ignored){NeoForge.EVENT_BUS.register(this);}
    private static OperationId op(long n){return new OperationId(new UUID(0x534254,n));}private static TowerId tower(long n){return new TowerId(new UUID(0x53425401,n));}
    private static CellKey c(int x,int y,int z){return new CellKey("minecraft:overworld",x,y,z);}private static BlockPos pos(CellKey c){return new BlockPos(c.x(),c.y(),c.z());}
    private static MutationIntent intent(long n,TowerId t,CellKey c,long rev,String before,String after){return new MutationIntent(op(n),t,c,rev,before,after);}
    private static boolean flat(MinecraftServer s){return s.isSingleplayer()&&s.overworld().getChunkSource().getGenerator().getClass().getSimpleName().toLowerCase(Locale.ROOT).contains("flat");}
    @SubscribeEvent public void start(ServerStartedEvent event){var s=event.getServer();if(!flat(s))return;
        steps.clear();permits.clear();stepIndex=stepAge=warmup=0;configured=done=false;player=null;body=null;hold=null;heldTicket=null;currentTest="FND-01";level=s.overworld();
        try{rt=new ServerFoundationRuntime(s,i->i.tower().equals(permits.get(i.cell())),real->disk=new ProbeStore(real));log=new FndEvidence(rt.saveRoot);bootSequence=rt.root.sequence();
            exclusive=false;try(var second=new FileJournal(rt.saveRoot.resolve("simblocktower/foundation-v1.journal"))){/* unexpected successful second open */}catch(java.io.IOException|java.nio.channels.OverlappingFileLockException ex){exclusive=true;}
            phaseTwo=rt.root.occurrences.contains(READY);if(rt.root.occurrences.contains(FINISHED)){done=true;return;}
            if(!phaseTwo&&bootSequence!=1){log.event("partial_run_refused","sequence",Long.toString(bootSequence));log.finish("PARTIAL_WORLD; CREATE_NEW_DISPOSABLE_WORLD");done=true;return;}
            log.event("server_started","phase",phaseTwo?"2":"1","save_root",rt.saveRoot.toString(),"sequence",Long.toString(bootSequence),"exclusive_writer",Boolean.toString(exclusive));
        }catch(Exception e){System.err.println("SBT FND startup failed: "+e);done=true;}
    }
    @SubscribeEvent public void stop(ServerStoppingEvent event){var r=rt;if(r==null||!r.belongsTo(event.getServer()))return;try{disk.release();r.stop();if(log!=null)log.event("server_stopped","sequence",Long.toString(r.root.sequence()),"phase",phaseTwo?"2":"1");}catch(Exception e){System.err.println("SBT FND shutdown failure: "+e);if(log!=null)log.event("shutdown_error","detail",e.toString());}finally{rt=null;}}
    @SubscribeEvent public void load(ChunkEvent.Load e){var r=rt;if(r!=null&&e.getLevel() instanceof ServerLevel l){var p=e.getChunk().getPos();r.port.signal(l,p.x(),p.z());}}
    @SubscribeEvent public void unload(ChunkEvent.Unload e){var r=rt;if(r!=null&&e.getLevel() instanceof ServerLevel l){var p=e.getChunk().getPos();r.port.signal(l,p.x(),p.z());}}
    private void say(String s){if(player!=null)player.sendSystemMessage(Component.literal("SBT FND: "+s));}
    private void check(boolean value,String message){if(!value)throw new IllegalStateException(message);}
    private void result(String id,String detail){log.result(id,"PASS",detail);say(id+" PASS");}
    private boolean ready(CellKey p){return rt.port.observe(p).availability()==WorldCellsPort.Availability.ENTITY_TICKING;}
    private boolean block(CellKey p,String fingerprint){var o=rt.port.observe(p);return o.availability()!=WorldCellsPort.Availability.UNAVAILABLE&&fingerprint.equals(o.fingerprint());}
    private void move(int x,int y){player.teleportTo(x-3+.5,y+1,Z-3+.5);}
    @SubscribeEvent public void tick(ServerTickEvent.Post event){var r=rt;if(r==null||!r.belongsTo(event.getServer())||done)return;
        try{r.post();var players=event.getServer().getPlayerList().getPlayers();if(players.size()!=1)return;var p=players.getFirst();if(!p.isCreative()||p.level()!=level)return;
            if(player==null)player=p;if(p!=player){abort("PLAYER_IDENTITY_CHANGED",false);return;}
            if(!configured){if(++warmup==200){say("Automatisk fas "+(phaseTwo?2:1)+"; ror inte testomradet. Vi flyttar testspelaren.");move(HOME_X,(int)Math.floor(player.getY()));}if(warmup<240)return;
                var ground=new BlockPos(HOME_X+3,level.getMinY(),Z+3);if(level.getChunkSource().getChunkNow(HOME_X>>4,Z>>4)==null)return;
                int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,ground.getX(),ground.getZ());configure(y);configured=true;if(phaseTwo)buildPhaseTwo();else buildPhaseOne();}
            if(stepIndex>=steps.size()){done=true;return;}
            var step=steps.get(stepIndex);currentTest=step.test();if(stepAge++==0)log.event("step_start","test",step.test(),"label",step.label(),"post",Long.toString(r.posts()));
            if(step.run().getAsBoolean()){stepIndex++;stepAge=0;}else if(stepAge>1800)abort("TIMEOUT_NO_OBSERVATION: "+step.label(),true);
        }catch(Exception e){abort(e.toString(),false);}
    }
    private void abort(String why,boolean timeout){if(done)return;done=true;if(disk!=null)disk.release();if(log!=null){log.result(currentTest,timeout?"NOT_RUN":"FAIL",why);log.finish("DEPENDENT_STEP_NOT_RUN");}say("Stopp: "+why+". Stang Minecraft och skicka exporten.");}
    private void configure(int y){first=c(HOME_X,y,Z);foreign=c(HOME_X,y,Z+2);offscreen=c(HOME_X,y,Z+4);support=c(HOME_X+2,y,Z);denied=c(HOME_X+2,y,Z+2);failCell=c(HOME_X+2,y,Z+4);remote=c(REMOTE_X,y,Z);
        for(var p:List.of(first,foreign,offscreen,support,denied,failCell,remote))rt.port.watch(p);for(var p:List.of(first,foreign,offscreen,support,failCell))permits.put(p,T1);permits.put(remote,T2);
        firstI=intent(1,T1,first,0,"air","iron");conflictI=intent(2,T1,foreign,0,"air","glass");offI=intent(3,T1,offscreen,0,"air","glass");supportI=intent(4,T1,support,0,"air","iron");removeSupport=intent(5,T1,support,1,"iron","air");remoteI=intent(6,T2,remote,0,"air","stone");deniedI=intent(7,T1,denied,0,"air","glass");failI=intent(8,T1,failCell,0,"air","glass");
    }
    private void step(String id,String label,BooleanSupplier run){steps.add(new Step(id,label,run));}
    private void action(String id,String label,Runnable run){step(id,label,()->{run.run();return true;});}
    private <T> void cmd(String id,String label,Supplier<Transition<T>> plan,Consumer<T> verify){steps.add(new Step(id,label,new BooleanSupplier(){AsyncCommandLane.Ticket<T> ticket;public boolean getAsBoolean(){if(ticket==null){ticket=rt.lane.submit(plan).orElseThrow();return false;}return switch(ticket.state()){case QUEUED,PERSISTING->false;case SUCCEEDED->{verify.accept(ticket.value());yield true;}default->throw new IllegalStateException(label+": "+ticket.state()+" "+ticket.reason());};}}));}
    private void expect(WorldMutationGateway.Result r,Code code){check(r.code()==code,"expected "+code+" got "+r);}
    private void claim(String id,MutationIntent i){cmd(id,"claim "+i.id(),()->rt.root.world.planClaim(i.cell(),i.tower(),i.before(),rt.port),r->expect(r,Code.ACCEPTED));}
    private void stage(String id,MutationIntent i){cmd(id,"stage "+i.id(),()->rt.root.world.planStage(i),r->expect(r,Code.ACCEPTED));}
    private void attempt(String id,MutationIntent i){cmd(id,"durable attempt "+i.id(),()->rt.root.world.planAdvance(i.id(),rt.port),r->{expect(r,Code.PENDING);check(r.reason().equals("ATTEMPT_DURABLE"),r.toString());});}
    private void finishWrite(String id,MutationIntent i){cmd(id,"physical step "+i.id(),()->rt.root.world.planAdvance(i.id(),rt.port),r->{expect(r,Code.COMPLETED);check(block(i.cell(),i.after()),"fresh world readback missing");});}
    private void write(String id,MutationIntent i){claim(id,i);stage(id,i);attempt(id,i);finishWrite(id,i);}
    private void buildPhaseOne(){
        step("FND-01","stable initial home data",()->ready(first)&&ready(foreign)&&ready(support));
        action("FND-01","exclusive real journal",()->{check(exclusive&&bootSequence==1,"writer or root bootstrap");for(var p:List.of(first,foreign,offscreen,support,denied,failCell))check(block(p,"air"),"fixture not empty");});
        write("FND-02",firstI);
        cmd("FND-02","idempotent repeat",()->rt.root.world.planAdvance(firstI.id(),rt.port),r->{expect(r,Code.COMPLETED);check(rt.port.writes()==1,"repeat wrote again");var state=rt.root.world.cellState(first).orElseThrow();check(state.revision()==1&&state.expected().equals("iron"),"revision");check(rt.root.outbox.pending(10).stream().anyMatch(e->e.key().operation().equals(firstI.id())),"durable outbox missing");result("FND-02","ACTUAL_IRON_READBACK;ONE_WRITE;REVISION_1;DURABLE_RECEIPT_OUTBOX");});
        cmd("FND-03","other tower same absolute cell",()->rt.root.world.planStage(intent(11,T2,first,1,"iron","glass")),r->expect(r,Code.REJECTED));
        cmd("FND-03","stale revision",()->rt.root.world.planStage(intent(12,T1,first,0,"air","glass")),r->expect(r,Code.REJECTED));
        claim("FND-03",conflictI);stage("FND-03",conflictI);
        action("FND-03","inject real external block",()->check(level.setBlock(pos(foreign),Blocks.OBSIDIAN.defaultBlockState(),3)&&level.getBlockState(pos(foreign)).is(Blocks.OBSIDIAN),"foreign fixture injection"));
        cmd("FND-03","quarantine foreign edit",()->rt.root.world.planAdvance(conflictI.id(),rt.port),r->{expect(r,Code.QUARANTINED);check(block(foreign,"obsidian"),"foreign destroyed");});
        claim("FND-03",deniedI);stage("FND-03",deniedI);attempt("FND-03",deniedI);
        cmd("FND-03","adapter permission refusal",()->rt.root.world.planAdvance(deniedI.id(),rt.port),r->{expect(r,Code.PENDING);check(r.reason().equals("REFUSED_NO_WRITE")&&block(denied,"air"),"permission bypass");result("FND-03","OTHER_TOWER_AND_STALE_REJECTED;REAL_FOREIGN_OBSIDIAN_PRESERVED;ADAPTER_DENIED_NO_WRITE;FIXTURE_SCOPE");});
        claim("FND-06",offI);stage("FND-06",offI);
        action("FND-06","hold next real journal append",()->{oldChunk=rt.port.currentTicket(offscreen);check(oldChunk!=null,"missing old chunk generation");hold=disk.holdNext();holdStart=rt.posts();holdWrites=rt.port.writes();holdSequence=rt.root.sequence();heldTicket=rt.lane.submit(()->rt.root.world.planAdvance(offI.id(),rt.port)).orElseThrow();});
        step("FND-09","disk worker entered hold",()->heldTicket.state()==AsyncCommandLane.State.PERSISTING&&hold.entered.getCount()==0);
        action("FND-06","test-only travel away",()->{check(disk.writer!=Thread.currentThread(),"disk on tick thread");move(REMOTE_X,offscreen.y());});
        step("FND-06","actual home absence during disk hold",()->{check(rt.root.sequence()==holdSequence&&rt.port.writes()==holdWrites&&heldTicket.state()==AsyncCommandLane.State.PERSISTING,"write/ACK before durable attempt");return rt.posts()-holdStart>=40&&rt.port.actuallyAbsent(offscreen)&&ready(remote);});
        action("FND-09","release real journal append",()->{log.event("held_disk_observed","posts",Long.toString(rt.posts()-holdStart),"writes_unchanged","true","home_absent","true","max_pump_ns",Long.toString(rt.maxPumpNanos()));disk.release();});
        step("FND-06","durable attempt completed while home absent",()->{if(heldTicket.state()==AsyncCommandLane.State.PERSISTING)return false;check(heldTicket.state()==AsyncCommandLane.State.SUCCEEDED&&heldTicket.value().reason().equals("ATTEMPT_DURABLE"),"attempt ACK failed");return true;});
        cmd("FND-06","deny stale generation after attempt",()->rt.root.world.planAdvance(offI.id(),rt.port),r->{expect(r,Code.PENDING);check(r.reason().equals("STALE_OR_UNLOADED_NO_WRITE")&&rt.port.actuallyAbsent(offscreen)&&rt.port.writes()==holdWrites,"unloaded attempt wrote");result("FND-06","REAL_ABSENT_AFTER_ATTEMPT_ACK;NO_WORLD_WRITE;DURABLE_NO_WRITE_RETURN_TO_PREPARED");});
        action("FND-04","before remote work",()->{awayWrites=rt.port.writes();check(rt.port.actuallyAbsent(offscreen)&&block(remote,"air"),"remote fixture or home present");});
        write("FND-04",remoteI);
        action("FND-04","independent world readback",()->{check(rt.port.actuallyAbsent(offscreen)&&rt.port.writes()==awayWrites+1&&rt.root.world.status(offI.id()).code()==Code.PENDING&&block(remote,"stone"),"independent write/absence");result("FND-04","TOWER2_REAL_WRITE_AND_DURABLE_ACK_WHILE_TOWER1_CHUNK_ACTUALLY_ABSENT;NO_FORCED_TICKETS");move(HOME_X,first.y());});
        step("FND-05","stable actual home rejoin",()->ready(offscreen));
        action("FND-05","old token and callbacks",()->{check(rt.port.staleRejected(oldChunk)&&rt.port.lifecycleSignals()>0&&block(offscreen,"air"),"old generation/rejoin");result("FND-05","OLD_GENERATION_REJECTED;ACTUAL_CHUNK_REJOIN;DEFERRED_CALLBACK_SAMPLE;signals="+rt.port.lifecycleSignals());});
        attempt("FND-06",offI);finishWrite("FND-06",offI);
        write("FND-08",supportI);
        action("FND-08","actual stationary body above support",()->{body=new WitnessVillager(level);body.setNoAi(true);body.setPersistenceRequired();body.setPos(support.x()+.5,support.y()+1,support.z()+.5);check(level.addFreshEntity(body),"body spawn");});
        step("FND-08","body resting on actual iron",()->body!=null&&Math.abs(body.getY()-(support.y()+1))<.15&&block(support,"iron")&&stepAge>=10);
        stage("FND-08",removeSupport);attempt("FND-08",removeSupport);
        cmd("FND-08","physical body refusal before durable fence",()->rt.root.world.planAdvance(removeSupport.id(),rt.port),r->{expect(r,Code.PENDING);check(r.reason().equals("REFUSED_NO_WRITE")&&block(support,"iron"),"body support unsafe");});
        action("FND-08","short lease test",()->{var l=rt.root.resources.tryAcquire(FENCE,Set.of(support),0,1);check(l.isPresent(),"short lease fixture");});
        cmd("FND-08","persistent fence",()->rt.root.resources.planMarkPhysicalFence(support,FENCE),ignored->{});
        action("FND-08","expired short lease not safety release",()->{check(rt.root.resources.tryAcquire(op(81),Set.of(support),2,1).isEmpty()&&rt.root.resources.fenced(support),"TTL released safety fence");});
        // Move scheduler high-water forward before subsequent physical calls; do not confuse with Minecraft day time.
        cmd("FND-10","schedule retry job",()->rt.root.scheduler.planSchedule(RETRY),v->check(v,"retry schedule"));
        cmd("FND-10","claim retry job",()->rt.root.scheduler.planClaimDue(2,4,20),v->{retryClaim=v.orElseThrow();check(retryClaim.job().equals(RETRY),"wrong claim");});
        cmd("FND-10","retry future",()->rt.root.scheduler.planRetry(retryClaim,2,5),v->check(v,"retry refused"));
        cmd("FND-10","no premature claim",()->rt.root.scheduler.planClaimDue(3,4,20),v->check(v.isEmpty(),"early claim"));
        cmd("FND-10","reclaim due retry",()->rt.root.scheduler.planClaimDue(5,4,20),v->{var next=v.orElseThrow();check(next.job().equals(RETRY)&&next.generation()>retryClaim.generation(),"retry generation");retryClaim=next;});
        cmd("FND-10","ACK retry",()->rt.root.scheduler.planAcknowledge(retryClaim,5),v->check(v,"retry ACK"));
        attempt("FND-08",removeSupport);
        cmd("FND-08","persistent support fence blocks world write",()->rt.root.world.planAdvance(removeSupport.id(),rt.port),r->{expect(r,Code.PENDING);check(r.reason().equals("PHYSICAL_RESOURCE_BLOCKED_NO_WRITE")&&block(support,"iron"),"physical fence bypass");result("FND-08","REAL_BODY_SUPPORT_REFUSAL;EXPIRED_SHORT_LEASE_NOT_RELEASE;DURABLE_CELL_FENCE;BODY_FOOTPRINT_STATIC_SCOPE");});
        action("FND-10","pick receipt delivery",()->delivery=rt.root.outbox.pending(32).stream().filter(e->e.key().operation().equals(firstI.id())).findFirst().orElseThrow());
        cmd("FND-10","receiver accepts receipt",()->rt.root.inbox.planAccept(delivery,List.of()),v->check(v,"inbox accept"));
        cmd("FND-10","duplicate receipt",()->rt.root.inbox.planAccept(delivery,List.of()),v->check(!v,"duplicate inbox accepted"));
        cmd("FND-10","outbox ACK",()->rt.root.outbox.planAcknowledge(rt.root.inbox,delivery.key()),v->check(v,"outbox ack"));
        cmd("FND-10","same job cannot reschedule",()->rt.root.scheduler.planSchedule(RETRY),v->check(!v,"replay scheduled again"));
        cmd("FND-07","schedule restart witness",()->rt.root.scheduler.planSchedule(RESTART),v->check(v,"restart job schedule"));
        cmd("FND-07","claim restart witness",()->rt.root.scheduler.planClaimDue(5,4,100000),v->{var cl=v.orElseThrow();check(cl.job().equals(RESTART)&&cl.boot()==1&&cl.generation()==1&&cl.expiry()==100005,"unexpected initial claim token");log.event("restart_claim","boot","1","generation","1","expiry","100005");});
        cmd("FND-07","phase one durable marker",()->rt.root.occurrences.planApplyOnce(new OccurrenceRegistry.Applied(READY,"ready"),List.of()),v->check(v,"phase marker"));
        action("FND-07","request normal save/reopen",()->{log.event("phase_one_ready","sequence",Long.toString(rt.root.sequence()),"max_pump_ns",Long.toString(rt.maxPumpNanos()),"posts",Long.toString(rt.posts()));say("FAS 1 KLAR. Spara och ga till huvudmenyn, oppna SAMMA varld igen. Fas 2 startar automatiskt.");done=true;});
    }
    private void buildPhaseTwo(){
        step("FND-07","stable home after normal reload",()->ready(first)&&ready(support));
        action("FND-01","same journal replay and new root",()->{check(exclusive&&bootSequence>1&&rt.root.occurrences.contains(READY),"replay/lock");check(rt.root.world.status(firstI.id()).code()==Code.COMPLETED&&block(first,"iron")&&block(offscreen,"glass")&&block(foreign,"obsidian"),"durable receipt/real saved blocks");result("FND-01","CANONICAL_SAVE_ROOT;REAL_EXCLUSIVE_JOURNAL;NORMAL_REOPEN_REPLAY;sequence="+bootSequence);});
        action("FND-07","recovered job and physical fence",()->{check(rt.root.scheduler.entry(RESTART.id()).orElseThrow().state()==DurableScheduler.State.READY&&rt.root.resources.fenced(support)&&block(support,"iron"),"restart lost job/fence");});
        cmd("FND-07","reject pre-restart token",()->rt.root.scheduler.planAcknowledge(new DurableScheduler.Claim(RESTART,1,1,100005),5),v->check(!v,"old boot ACK accepted"));
        cmd("FND-07","claim recovered job",()->rt.root.scheduler.planClaimDue(5,4,100),v->{retryClaim=v.orElseThrow();check(retryClaim.job().equals(RESTART)&&retryClaim.boot()>1&&retryClaim.generation()>1,"new token");});
        cmd("FND-07","ACK recovered job",()->rt.root.scheduler.planAcknowledge(retryClaim,5),v->{check(v,"recovered ACK");result("FND-07","ACTUAL_SAVE_EXIT_REOPEN;OLD_CLAIM_REJECTED;SAME_JOB_ID_RECLAIMED;SAFETY_FENCE_PERSISTED");});
        action("FND-10","durable dedupe across actual reopen",()->{check(rt.root.scheduler.entry(RETRY.id()).orElseThrow().state()==DurableScheduler.State.ACKED,"retry state lost");check(rt.root.inbox.contains(new EffectOutbox.Key(firstI.id(),"world-receipt","cell")),"inbox lost");check(rt.root.outbox.pending(32).stream().noneMatch(e->e.key().operation().equals(firstI.id())),"ACKed outbox replayed");result("FND-10","REAL_FILE_RETRY_GENERATION;DURABLE_INBOX_DEDUPE;OUTBOX_ACK_SURVIVED_NORMAL_REOPEN;BOUNDED_LANE_METRICS="+rt.lane.metrics());});
        claim("FND-09",failI);stage("FND-09",failI);
        cmd("FND-09","phase two marker",()->rt.root.occurrences.planApplyOnce(new OccurrenceRegistry.Applied(FINISHED,"started"),List.of()),v->check(v,"phase 2 marker"));
        step("FND-09","fault before durable attempt",new BooleanSupplier(){AsyncCommandLane.Ticket<WorldMutationGateway.Result> t;long writes;public boolean getAsBoolean(){if(t==null){writes=rt.port.writes();disk.failNext();t=rt.lane.submit(()->rt.root.world.planAdvance(failI.id(),rt.port)).orElseThrow();return false;}if(t.state()==AsyncCommandLane.State.QUEUED||t.state()==AsyncCommandLane.State.PERSISTING)return false;check(t.state()==AsyncCommandLane.State.UNKNOWN&&!rt.root.healthy()&&rt.root.world.status(failI.id()).code()==Code.UNKNOWN&&rt.port.writes()==writes&&block(failCell,"air"),"fault did not fence/no-write");result("FND-09","PHASE1_REAL_DISK_HOLD_WITH_CONTINUED_SERVER_POSTS;PHASE2_INJECTED_APPEND_FAILURE;UNKNOWN_NO_WRITE;NO_RAM_ONLY_RECEIPT");return true;}});
        action("FND-09","final evidence",()->{log.event("runtime_metrics","posts",Long.toString(rt.posts()),"max_pump_ns",Long.toString(rt.maxPumpNanos()),"lane",rt.lane.metrics().toString(),"writes",Long.toString(rt.port.writes()));log.finish("END");say("FAS 2 KLAR. Stang Minecraft. A0-evidence-export.zip skapas automatiskt.");done=true;});
    }
}
