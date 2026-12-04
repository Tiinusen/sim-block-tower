package com.simblocktower.a3;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * D1-M3b diagnostic only. No new movement implementation.
 * Separates spawn/ground/path readiness, an accepted target, and default Brain overwrites.
 * Does not treat arrival by unrelated idle wandering as successful trip ownership.
 */
final class A3RouteReadinessSuite {
    private static final int PAUSE=100, MAX_TICKS=360, REST=40;
    private static final String[] STAGES={
        "M17_ready_path_direct", "M18_ready_brain_once", "M19_bounded_owner_reacquire"};
    private final ServerPlayer observer;
    private final ServerLevel level;
    private final BlockPos anchor;
    private final BlockPos spawn;
    private final BlockPos goal;
    private final ArrayList<BlockPos> owned=new ArrayList<>();
    private final String[] outcomes={"NOT_RUN","NOT_RUN","NOT_RUN"};
    private final StringBuilder pending=new StringBuilder();
    private String runId;
    private UUID entityId;
    private int stage,pauseTick,activeTick,restTick,buffered,readyProbes,firstReadyTick;
    private int grantedTick,requests,ownedTicks,stolenTicks,stalledTicks,worstStall,brainMemoryTicks;
    private int arrivalStreak,reacquireCooldown,lossStreak;
    private double lastX,lastZ,maxStep;
    private boolean finished,started,grantAccepted,hasArrived,failedLog,contaminated,stage0Accepted;
    private boolean ownerAtArrival,acceptedReacquire;

    private A3RouteReadinessSuite(ServerPlayer p,BlockPos a){
        observer=p;level=p.level();anchor=a;spawn=a.offset(3,0,5);goal=a.offset(11,0,5);
    }
    static A3RouteReadinessSuite start(ServerPlayer p){
        ServerLevel world=p.level();BlockPos at=p.blockPosition();
        int[][] offsets={{8,8},{24,8},{-24,8},{8,-24},{36,-8},{-36,-8},{24,-24},{-24,24},{8,36},{-8,-36}};
        for(int[] offset:offsets){
            BlockPos sample=new BlockPos(at.getX()+offset[0],at.getY(),at.getZ()+offset[1]);
            if(!world.hasChunkAt(sample))continue;
            BlockPos ground=world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,sample);
            if(!available(world,ground,p))continue;
            A3RouteReadinessSuite s=new A3RouteReadinessSuite(p,ground);
            if(!s.setup())return null;
            s.say("A3 M3b: endast M17-M19. Först path-readiness, sedan riktig reseauktoritet.");
            return s;
        }
        p.sendSystemMessage(Component.literal("A3 M3b: Ingen orörd, laddad testyta hittades."));
        return null;
    }
    boolean finished(){return finished;}
    private static AABB area(BlockPos a){
        return new AABB(a.getX()+1,a.getY(),a.getZ()+2,a.getX()+14,a.getY()+5,a.getZ()+9);
    }
    private static boolean available(ServerLevel l,BlockPos a,ServerPlayer p){
        for(int x=1;x<=13;x++)for(int z=2;z<=8;z++){
            BlockPos b=a.offset(x,0,z);
            if(!l.hasChunkAt(b)||!l.getBlockState(b.below()).isSolid())return false;
            for(int y=0;y<5;y++)if(!l.getBlockState(b.above(y)).isAir())return false;
        }
        return l.getEntitiesOfClass(LivingEntity.class,area(a),
            e->e.isAlive()&&!e.getUUID().equals(p.getUUID())).isEmpty();
    }
    private boolean setup(){
        if(entityId!=null||!owned.isEmpty())cleanup();
        runId=UUID.randomUUID().toString();pauseTick=0;activeTick=0;restTick=0;
        readyProbes=0;firstReadyTick=-1;grantedTick=-1;requests=0;ownedTicks=0;
        stolenTicks=0;stalledTicks=0;worstStall=0;brainMemoryTicks=0;
        arrivalStreak=0;reacquireCooldown=0;lossStreak=0;
        maxStep=0;started=false;grantAccepted=false;hasArrived=false;failedLog=false;contaminated=false;
        ownerAtArrival=false;acceptedReacquire=false;
        if(stage==2&&!stage0Accepted){
            outcomes[stage]="SKIPPED_NO_ACCEPTED_ROUTE_BASELINE";
            log("result","test",STAGES[stage],"status",outcomes[stage],
                "reason","bounded_reacquire_has_no_valid_initial_owner_to_reacquire");
            restTick=REST;return true;
        }
        if(!available(level,anchor,observer))return fail("test_area_not_clear_or_unloaded");
        BlockPos marker=anchor.offset(3,0,3);
        if(!level.setBlockAndUpdate(marker,Blocks.GOLD_BLOCK.defaultBlockState()))return fail("marker_write_failed");
        owned.add(marker);
        Villager villager=new Villager(EntityTypes.VILLAGER,level);
        villager.setPos(spawn.getX()+.5,spawn.getY(),spawn.getZ()+.5);
        villager.setCustomName(Component.literal("A3 D1 M3b"));
        villager.setPersistenceRequired();villager.addTag("sbta3-m3b-"+runId);
        if(!level.addFreshEntity(villager))return fail("villager_spawn_failed");
        villager.setNoAi(true);entityId=villager.getUUID();lastX=villager.getX();lastZ=villager.getZ();
        log("stage_setup","test",STAGES[stage],"origin",anchor.toShortString(),
            "start",spawn.toShortString(),"goal",goal.toShortString(),
            "observation_pause_ticks",Integer.toString(PAUSE),"npc_uuid",entityId.toString(),
            "mode",stage==1?"brain_once_after_ground_ready":"path_navigation_after_ground_ready",
            "camera",observer.blockPosition().toShortString());
        flush();
        say("A3 "+STAGES[stage]+": bana + NPC klara. 5 s observationspaus.");
        return true;
    }
    private boolean fail(String reason){
        log("setup_refused","reason",reason);cleanup();flush();finished=true;
        say("A3 M3b: Setup-fel: "+reason+". Exportera loggar.");return false;
    }
    private Villager npc(){
        if(entityId==null)return null;
        Entity e=level.getEntity(entityId);
        return e instanceof Villager v&&v.entityTags().contains("sbta3-m3b-"+runId)?v:null;
    }
    void tick(){
        if(finished)return;
        if(observer.level()!=level||!observer.isAlive()){
            if(outcomes[stage].equals("NOT_RUN")){
                outcomes[stage]="INCONCLUSIVE_OBSERVER_UNAVAILABLE";
                log("result","test",STAGES[stage],"status",outcomes[stage]);
            }
            cleanup();log("suite_aborted","reason","observer_unavailable");flush();finished=true;
            return;
        }
        if(restTick>0){
            if(--restTick==0){
                stage++;
                if(stage==STAGES.length){
                    cleanup();log("suite_complete","tests",String.join(",",STAGES),
                        "outcomes",String.join(",",outcomes),"all_stages_reported","true",
                        "production_movement_selected","false");
                    flush();say("A3 ROUTE_READY KLAR: "+String.join(" / ",outcomes)+". Exportera EN ZIP.");
                    finished=true;
                }else setup();
            }return;
        }
        if(++pauseTick<=PAUSE){
            int left=PAUSE-pauseTick;
            if(left%20==0)observer.sendSystemMessage(Component.literal(
                "A3 "+STAGES[stage]+" | START OM "+((left+19)/20)+" s"),true);
            return;
        }
        if(!started){started=true;log("observation_ended","camera",observer.blockPosition().toShortString());
            observer.sendSystemMessage(Component.literal("A3 "+STAGES[stage]+" | START NU!"),true);return;
        }
        activeTick++;
        Villager v=npc();
        if(v==null){complete("INCONCLUSIVE_NPC_MISSING");return;}
        List<LivingEntity> outsiders=level.getEntitiesOfClass(LivingEntity.class,area(anchor),
            e->e.isAlive()&&!e.getUUID().equals(observer.getUUID())&&!e.getUUID().equals(entityId));
        if(!outsiders.isEmpty()){
            contaminated=true;log("environment_interference","count",Integer.toString(outsiders.size()));
            complete("INCONCLUSIVE_ENVIRONMENT");return;
        }
        if(activeTick==1){v.setNoAi(false);log("ai_enabled","on_ground",Boolean.toString(v.onGround()));}
        if(grantedTick<0){
            // Deliberate bounded readiness probes, NOT navigation request spam.
            if(activeTick>=4&&activeTick<=42&&activeTick%4==0){
                Path candidate=v.getNavigation().createPath(goal,1);readyProbes++;
                boolean ready=v.onGround()&&candidate!=null&&candidate.canReach();
                log("path_readiness_probe","tick",Integer.toString(activeTick),
                    "on_ground",Boolean.toString(v.onGround()),
                    "node_count",Integer.toString(candidate==null?0:candidate.getNodeCount()),
                    "can_reach",Boolean.toString(candidate!=null&&candidate.canReach()),
                    "nav_target",target(v),"brain_memory",Boolean.toString(
                        v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent()));
                if(ready){
                    firstReadyTick=activeTick;grantedTick=activeTick;
                    if(stage==1){
                        v.getBrain().setMemory(MemoryModuleType.WALK_TARGET,new WalkTarget(goal,.8F,1));
                        grantAccepted=v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent();
                        log("brain_goal_grant","tick",Integer.toString(activeTick),
                            "memory_present",Boolean.toString(grantAccepted));
                    }else{
                        requests++;grantAccepted=v.getNavigation().moveTo(candidate,.8);
                        if(stage==0)stage0Accepted=grantAccepted;
                        log("direct_goal_grant","tick",Integer.toString(activeTick),
                            "accepted",Boolean.toString(grantAccepted),"goal",goal.toShortString(),
                            "nav_target",target(v),"path_reachable",Boolean.toString(candidate.canReach()));
                    }
                }
            }
            if(activeTick>=42&&grantedTick<0){complete("NO_REACHABLE_PATH_AFTER_GROUND_WARMUP");return;}
        }else{
            String actual=target(v);boolean memory=v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent();
            if(memory)brainMemoryTicks++;
            Path current=v.getNavigation().getPath();
            boolean owner=actual.equals(goal.toShortString())
                &&current!=null&&!v.getNavigation().isDone();
            if(owner)ownedTicks++;
            else if(activeTick>grantedTick+2&&!actual.equals(goal.toShortString()))stolenTicks++;
            double dx=v.getX()-lastX,dz=v.getZ()-lastZ,step=Math.hypot(dx,dz);
            maxStep=Math.max(maxStep,step);
            if(activeTick>grantedTick+4&&!hasArrived){
                stalledTicks=step<.007?stalledTicks+1:0;worstStall=Math.max(worstStall,stalledTicks);
            }
            double distance=Math.hypot(v.getX()-goal.getX()-.5,v.getZ()-goal.getZ()-.5);
            if(distance<=1.05&&Math.abs(v.getY()-goal.getY())<=.35)arrivalStreak++;
            else arrivalStreak=0;
            if(arrivalStreak>=2){hasArrived=true;ownerAtArrival=owner;v.setNoAi(true);log("npc_arrived",
                "tick",Integer.toString(activeTick),"pos",xyz(v),"owned_ticks",Integer.toString(ownedTicks),
                "stolen_ticks",Integer.toString(stolenTicks));}
            // A bounded owner-reacquisition experiment; no repeated target writes without a proven loss.
            if(stage==2&&!hasArrived){
                if(!owner&&v.getNavigation().isDone()&&activeTick>grantedTick+15)lossStreak++;
                else lossStreak=0;
                if(reacquireCooldown>0)reacquireCooldown--;
                if(lossStreak>=35&&requests<3&&reacquireCooldown==0){
                    Path c=v.getNavigation().createPath(goal,1);
                    boolean good=c!=null&&c.canReach()&&v.onGround();
                    boolean accepted=good&&v.getNavigation().moveTo(c,.8);
                    requests++;grantAccepted|=accepted;acceptedReacquire|=accepted;
                    lossStreak=0;reacquireCooldown=60;
                    log("bounded_reacquire","tick",Integer.toString(activeTick),
                        "attempt",Integer.toString(requests),"candidate_reachable",Boolean.toString(good),
                        "accepted",Boolean.toString(accepted),"nav_target",target(v));
                }
            }
            if(activeTick%10==0)log("owner_diagnostics","tick",Integer.toString(activeTick),
                "nav_target",actual,"goal_owned",Boolean.toString(owner),
                "brain_walk_target_present",Boolean.toString(memory),
                "navigation_done",Boolean.toString(v.getNavigation().isDone()),
                "distance",fmt(distance));
        }
        Path navPath=v.getNavigation().getPath();
        log("npc_route_tick","tick",Integer.toString(activeTick),
            "pos",xyz(v),"on_ground",Boolean.toString(v.onGround()),
            "nav_target",target(v),"brain_memory_present",Boolean.toString(
                v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent()),
            "path_node",navPath==null?"-1":Integer.toString(navPath.getNextNodeIndex()));
        lastX=v.getX();lastZ=v.getZ();
        if(hasArrived){complete(resolve(true));return;}
        if(activeTick>=MAX_TICKS)complete(resolve(false));
    }
    private String resolve(boolean reached){
        if(grantedTick<0)return "NO_REACHABLE_PATH_AFTER_GROUND_WARMUP";
        if(!grantAccepted)return reached?"ARRIVED_WITH_UNACCEPTED_ROUTE":"NAV_REQUEST_REJECTED_AFTER_READY";
        if(stage==2&&requests>1&&reached){
            if(!acceptedReacquire||!ownerAtArrival||ownedTicks<5)
                return "ARRIVED_AFTER_RETRY_WITHOUT_OWNED_ROUTE_PROOF";
            if(worstStall>40)return "ARRIVED_AFTER_RETRY_WITH_LONG_STALL";
            if(maxStep>1.2)return "UNEXPECTED_STEP";
            return "PASS_AFTER_BOUNDED_RECOVERY";
        }
        if(stolenTicks>5)return reached?"ARRIVED_WITH_OWNER_STOLEN":"OWNER_STOLEN_BEFORE_ARRIVAL";
        if(reached&&ownedTicks<5)return "ARRIVED_WITHOUT_OWNED_ROUTE_PROOF";
        if(reached&&worstStall>40)return "ARRIVED_WITH_LONG_STALL";
        if(reached&&maxStep>1.2)return "UNEXPECTED_STEP";
        if(reached)return "PASS_OWNED_ROUTE";
        return worstStall>40?"STALLED_OWNED_ROUTE":"TIMEOUT_NO_ARRIVAL";
    }
    private static String target(Villager v){
        BlockPos b=v.getNavigation().getTargetPos();return b==null?"null":b.toShortString();
    }
    private void complete(String result){
        if(finished||restTick>0)return;
        if(failedLog)result="INCONCLUSIVE_EVIDENCE_IO";
        outcomes[stage]=result;
        log("stage_metrics","test",STAGES[stage],"status",result,
            "active_ticks",Integer.toString(activeTick),"first_path_ready_tick",Integer.toString(firstReadyTick),
            "readiness_probes",Integer.toString(readyProbes),"grant_accepted",Boolean.toString(grantAccepted),
            "granted_tick",Integer.toString(grantedTick),"attempts",Integer.toString(requests),
            "arrived",Boolean.toString(hasArrived),"owner_at_arrival",Boolean.toString(ownerAtArrival),
            "accepted_reacquire",Boolean.toString(acceptedReacquire),
            "owned_ticks",Integer.toString(ownedTicks),
            "stolen_ticks",Integer.toString(stolenTicks),"brain_memory_ticks",Integer.toString(brainMemoryTicks),
            "max_stall_ticks",Integer.toString(worstStall),"max_horizontal_step",fmt(maxStep),
            "environment_contaminated",Boolean.toString(contaminated));
        log("result","test",STAGES[stage],"status",result,
            "scope","D1_experiment_never_production_movement_acceptance");
        Villager v=npc();if(v!=null)v.setNoAi(true);
        say("A3 "+STAGES[stage]+": "+result+". Nästa prov automatiskt.");restTick=REST;
    }
    private void cleanup(){
        Villager v=npc();if(v!=null)v.discard();entityId=null;
        int n=0;
        for(BlockPos b:owned)if(level.hasChunkAt(b)){
            level.setBlockAndUpdate(b,Blocks.AIR.defaultBlockState());n++;
        }
        owned.clear();log("cleanup_owned_fixture","removed_cells",Integer.toString(n),
            "other_mobs_modified","false","player_inventory_modified","false");
        flush();
    }
    private void say(String msg){observer.sendSystemMessage(Component.literal(msg));}
    private static String fmt(double v){return String.format(Locale.ROOT,"%.3f",v);}
    private static String xyz(Entity e){return fmt(e.getX())+","+fmt(e.getY())+","+fmt(e.getZ());}
    private void log(String event,String... kv){
        if(runId==null)return;
        StringBuilder s=new StringBuilder("{\"schema\":5,\"suite\":\"A3_M3B_ROUTE_READINESS\",\"run_id\":\"")
            .append(runId).append("\",\"event\":\"").append(event)
            .append("\",\"time\":\"").append(Instant.now()).append('"');
        for(int i=0;i+1<kv.length;i+=2){
            String value=kv[i+1].replace("\\","\\\\").replace("\"","\\\"");
            s.append(",\"").append(kv[i]).append("\":\"").append(value).append('"');
        }
        pending.append(s).append("}\n");buffered++;
        if(buffered>=128||event.equals("result")||event.equals("suite_complete")||event.equals("setup_refused"))flush();
    }
    private void flush(){
        if(buffered==0)return;
        try{
            java.nio.file.Path path=java.nio.file.Path.of("sbt-a3-evidence");Files.createDirectories(path);
            Files.writeString(path.resolve("events-"+runId+".jsonl"),pending.toString(),
                StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.APPEND);
            pending.setLength(0);buffered=0;
        }catch(IOException ex){failedLog=true;say("A3 M3b: evidensfel: "+ex.getMessage());}
    }
}
