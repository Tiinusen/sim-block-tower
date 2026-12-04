package com.simblocktower.a3;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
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

/** Disposable D1 experiment comparing route ownership mechanisms. Not production Movement.
 * No teleport, no ghost collision, and NO per-tick destination spam. */
final class A3RouteAuthoritySuite {
    private static final int OBSERVE_TICKS=100, MAX_TICKS=420, REST_TICKS=40;
    private static final String[] NAMES={
        "M12_direct_once", "M13_brain_once_observed", "M14_direct_bounded_recovery",
        "M15_direct_door_close", "M16_four_door_serial_direct"};
    private final ServerPlayer player;
    private final ServerLevel level;
    private final BlockPos anchor;
    private final ArrayList<BlockPos> owned=new ArrayList<>();
    private final ArrayList<UUID> entities=new ArrayList<>();
    private final ArrayList<BlockPos> goals=new ArrayList<>();
    private final ArrayList<Boolean> arrived=new ArrayList<>();
    private final ArrayList<Integer> arrivedStreak=new ArrayList<>();
    private final ArrayList<Integer> releasedAt=new ArrayList<>();
    private final ArrayList<Integer> stalled=new ArrayList<>();
    private final ArrayList<Integer> worstStall=new ArrayList<>();
    private final ArrayList<Integer> directAttempts=new ArrayList<>();
    private final ArrayList<Boolean> directAccepted=new ArrayList<>();
    private final ArrayList<Integer> missingRouteTicks=new ArrayList<>();
    private final ArrayList<Double> lastX=new ArrayList<>(), lastZ=new ArrayList<>();
    private final ArrayList<Boolean> activePathSeen=new ArrayList<>();
    private final ArrayList<String> lastPathSignature=new ArrayList<>();
    private final String[] outcomes={"NOT_RUN","NOT_RUN","NOT_RUN","NOT_RUN","NOT_RUN"};
    private String runId;
    private int stage, observationTicks, activeTicks, rest, overlapTicks, doorClearTicks;
    private boolean finished, started, contaminated, evidenceFailed, everDoorOpen, doorClosed;
    private BlockPos door;
    private double maxStep;
    // Batch per-tick evidence to avoid doing filesystem I/O in every NPC server tick.
    private final StringBuilder evidenceBuffer=new StringBuilder();
    private int bufferedLines;

    private A3RouteAuthoritySuite(ServerPlayer p,BlockPos a){player=p;level=p.level();anchor=a;}
    static A3RouteAuthoritySuite start(ServerPlayer p){
        ServerLevel l=p.level();BlockPos h=p.blockPosition();
        int[][] offsets={{8,8},{24,8},{-24,8},{8,-24},{36,-8},{-36,-8},
            {24,-24},{-24,24},{40,24},{-40,24},{8,36},{-8,-36}};
        for(int[] offset:offsets){
            BlockPos sample=new BlockPos(h.getX()+offset[0],h.getY(),h.getZ()+offset[1]);
            if(!l.hasChunkAt(sample))continue;
            BlockPos ground=l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,sample);
            if(!available(l,ground,p))continue;
            A3RouteAuthoritySuite suite=new A3RouteAuthoritySuite(p,ground);
            if(!suite.setup())return null;
            suite.say("A3 M3: M12-M16. Jämför reseorder, inte NPC-fysik. Ett kommando, fem nya prov.");
            return suite;
        }
        p.sendSystemMessage(Component.literal("A3 M3: Ingen säker ledig testyta. Världen lämnades orörd."));
        return null;
    }
    boolean finished(){return finished;}
    private static AABB area(BlockPos a){
        return new AABB(a.getX()+1,a.getY(),a.getZ()+3,a.getX()+14,a.getY()+5,a.getZ()+9);
    }
    private static boolean available(ServerLevel l,BlockPos a,ServerPlayer observer){
        for(int x=1;x<=13;x++)for(int z=3;z<=8;z++){
            BlockPos p=a.offset(x,0,z);
            if(!l.hasChunkAt(p)||!l.getBlockState(p.below()).isSolid())return false;
            for(int y=0;y<=4;y++)if(!l.getBlockState(p.above(y)).isAir())return false;
        }
        return l.getEntitiesOfClass(LivingEntity.class,area(a),
            e->e.isAlive()&&!e.getUUID().equals(observer.getUUID())).isEmpty();
    }
    private boolean put(BlockPos p,BlockState s){
        if(!level.hasChunkAt(p)||!level.getBlockState(p).isAir())return false;
        if(!level.setBlockAndUpdate(p,s))return false;
        owned.add(p);return level.getBlockState(p).equals(s);
    }
    private boolean setup(){
        if(!owned.isEmpty()||!entities.isEmpty()){cleanup();flushLog();}
        runId=UUID.randomUUID().toString();observationTicks=0;activeTicks=0;rest=0;
        started=false;contaminated=false;evidenceFailed=false;everDoorOpen=false;
        doorClosed=false;door=null;doorClearTicks=0;overlapTicks=0;maxStep=0;
        goals.clear();arrived.clear();arrivedStreak.clear();releasedAt.clear();
        stalled.clear();worstStall.clear();directAttempts.clear();directAccepted.clear();
        missingRouteTicks.clear();lastX.clear();lastZ.clear();activePathSeen.clear();lastPathSignature.clear();
        if(stage==4 && !outcomes[0].startsWith("PASS") && !outcomes[2].startsWith("PASS")
                && !outcomes[2].startsWith("ARRIVED")){
            outcomes[stage]="SKIPPED_NO_SOLO_ROUTE_BASELINE";
            log("result","test",NAMES[stage],"status",outcomes[stage],
                "reason","serial_queue_not_informative_without_solo_success");
            say("A3 M16 hoppas över: ingen verifierad fungerande ensamnavigation.");
            rest=REST_TICKS;return true;
        }
        if(!available(level,anchor,player))return failSetup("area_occupied_or_unloaded");
        if(!put(anchor.offset(3,0,3),Blocks.GOLD_BLOCK.defaultBlockState()))return failSetup("gold_marker");
        for(int x=1;x<=13;x++)for(int y=0;y<=2;y++){
            if(!put(anchor.offset(x,y,4),Blocks.STONE_BRICKS.defaultBlockState()))return failSetup("north_wall");
            if(!put(anchor.offset(x,y,7),Blocks.STONE_BRICKS.defaultBlockState()))return failSetup("south_wall");
        }
        for(int z=5;z<=6;z++)for(int y=0;y<=2;y++){
            if(!put(anchor.offset(1,y,z),Blocks.STONE_BRICKS.defaultBlockState()))return failSetup("west_cap");
            if(!put(anchor.offset(13,y,z),Blocks.STONE_BRICKS.defaultBlockState()))return failSetup("east_cap");
        }
        if(stage>=3){
            for(int x=2;x<=8;x++)for(int y=0;y<=2;y++)
                if(!put(anchor.offset(x,y,6),Blocks.STONE_BRICKS.defaultBlockState()))return failSetup("partition");
            door=anchor.offset(7,0,5);
            BlockState bottom=Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.EAST)
                .setValue(DoorBlock.HALF,net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER)
                .setValue(DoorBlock.OPEN,false);
            if(!put(door,bottom)||!put(door.above(),bottom.setValue(DoorBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER)))return failSetup("door");
        }
        if(stage<3){
            if(!spawn(anchor.offset(3,0,5),anchor.offset(11,0,5)))return failSetup("solo");
        }else if(stage==3){
            if(!spawn(anchor.offset(3,0,5),anchor.offset(11,0,6)))return failSetup("solo_door");
        }else{
            if(!spawn(anchor.offset(5,0,5),anchor.offset(9,0,6))
                ||!spawn(anchor.offset(4,0,5),anchor.offset(10,0,6))
                ||!spawn(anchor.offset(3,0,5),anchor.offset(11,0,6))
                ||!spawn(anchor.offset(2,0,5),anchor.offset(12,0,6)))return failSetup("queue");
        }
        log("stage_setup","stage",NAMES[stage],"origin",anchor.toShortString(),
            "fixture_blocks",Integer.toString(owned.size()),"npc_count",Integer.toString(entities.size()),
            "observation_pause_ticks",Integer.toString(OBSERVE_TICKS),"controller",
            stage==1?"single_brain_memory":"vanilla_navigation_direct",
            "max_bounded_retries",stage==2?"2":"0","camera",player.blockPosition().toShortString());
        say("A3 "+NAMES[stage]+": fixtur + NPC klara. 5 sekunders observationspaus.");return true;
    }
    private boolean failSetup(String reason){
        log("setup_refused","reason",reason);cleanup();flushLog();finished=true;
        say("A3 M3 SETUP FEL: "+reason+". Skicka evidens.");return false;
    }
    private boolean spawn(BlockPos at,BlockPos goal){
        if(!level.getBlockState(at).isAir()||!level.getBlockState(at.above()).isAir()
                ||!level.getBlockState(at.below()).isSolid())return false;
        Villager v=new Villager(EntityTypes.VILLAGER,level);
        v.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
        v.setCustomName(Component.literal("A3 M3 NPC "+entities.size()));
        v.setPersistenceRequired();v.addTag("sbta3-m3-"+runId);
        if(!level.addFreshEntity(v))return false;
        v.setNoAi(true);
        entities.add(v.getUUID());goals.add(goal);arrived.add(false);arrivedStreak.add(0);
        releasedAt.add(-1);stalled.add(0);worstStall.add(0);
        directAttempts.add(0);directAccepted.add(false);missingRouteTicks.add(0);
        lastX.add(v.getX());lastZ.add(v.getZ());activePathSeen.add(false);lastPathSignature.add("");
        log("npc_spawn","npc",Integer.toString(entities.size()-1),"uuid",v.getUUID().toString(),
            "pos",xyz(v),"goal",goal.toShortString(),"bbox",bbox(v));return true;
    }
    private Villager npc(UUID id){Entity e=level.getEntity(id);
        return e instanceof Villager v&&v.entityTags().contains("sbta3-m3-"+runId)?v:null;
    }
    void tick(){
        if(finished)return;
        if(player.level()!=level||!player.isAlive()){finishStage("INCONCLUSIVE_OBSERVER_UNAVAILABLE");return;}
        if(rest>0){
            if(--rest==0){
                stage++;
                if(stage>=NAMES.length){
                    cleanup();log("suite_complete","stages",String.join(",",NAMES),
                        "outcomes",String.join(",",outcomes),"all_stages_reported","true",
                        "queue_policy_selected","false","ghost_collision_enabled","false");
                    say("A3 ROUTE_AUTHORITY KLAR: "+String.join(" / ",outcomes)+". Exportera EN ZIP.");finished=true;
                }else setup();
            }return;
        }
        if(++observationTicks<=OBSERVE_TICKS){
            int remaining=OBSERVE_TICKS-observationTicks;
            if(remaining%20==0)player.sendSystemMessage(Component.literal(
                "A3 "+NAMES[stage]+" | START OM "+((remaining+19)/20)+" s"),true);
            return;
        }
        if(!started){started=true;log("observation_ended","camera",player.blockPosition().toShortString());
            player.sendSystemMessage(Component.literal("A3 "+NAMES[stage]+" | START NU!"),true);return;
        }
        activeTicks++;
        if(!cleanEnvironment()){contaminated=true;finishStage("INCONCLUSIVE_ENVIRONMENT");return;}
        if(stage==4&&activeTicks==1){
            if(!setDoorOpen(true)){finishStage("INCONCLUSIVE_DOOR_OPEN_FAILED");return;}
            log("controlled_door_open","tick","1");
        }
        if(activeTicks==2)release(0);
        if(stage==4)for(int i=1;i<entities.size();i++)
            if(releasedAt.get(i)<0&&arrived.get(i-1)&&activeTicks>releasedAt.get(i-1)+8){release(i);break;}
        int count=0;
        for(int i=0;i<entities.size();i++){
            Villager v=npc(entities.get(i));if(v==null){finishStage("INCONCLUSIVE_NPC_MISSING");return;}
            Path current=v.getNavigation().getPath();
            if(current!=null&&current.getNodeCount()>0){
                activePathSeen.set(i,true);
                // Revisions are emitted only when path shape/reachability changes, not each node step.
                String shape=current.getNodeCount()+":"+current.canReach();
                if(!shape.equals(lastPathSignature.get(i))){
                    log("active_path_revision","npc",Integer.toString(i),"tick",Integer.toString(activeTicks),
                        "nodes",Integer.toString(current.getNodeCount()),"reachable",Boolean.toString(current.canReach()));
                    for(int k=0;k<Math.min(64,current.getNodeCount());k++)log("planned_route_node",
                        "npc",Integer.toString(i),"tick",Integer.toString(activeTicks),
                        "index",Integer.toString(k),"pos",current.getNodePos(k).toShortString());
                    lastPathSignature.set(i,shape);
                }
            }
            double dx=v.getX()-lastX.get(i),dz=v.getZ()-lastZ.get(i),step=Math.hypot(dx,dz);
            maxStep=Math.max(maxStep,step);
            if(releasedAt.get(i)>=0&&activeTicks>releasedAt.get(i)+4&&!arrived.get(i)){
                int s=step<0.007?stalled.get(i)+1:0;
                stalled.set(i,s);worstStall.set(i,Math.max(worstStall.get(i),s));
            }
            lastX.set(i,v.getX());lastZ.set(i,v.getZ());
            double distance=Math.hypot(v.getX()-goals.get(i).getX()-.5,v.getZ()-goals.get(i).getZ()-.5);
            int streak=releasedAt.get(i)>=0&&distance<=1.05&&Math.abs(v.getY()-goals.get(i).getY())<=.35?
                arrivedStreak.get(i)+1:0;
            arrivedStreak.set(i,streak);
            if(streak>=2&&!arrived.get(i)){
                arrived.set(i,true);v.setNoAi(true);
                log("npc_arrived","npc",Integer.toString(i),"tick",Integer.toString(activeTicks),"pos",xyz(v));
            }
            if(arrived.get(i))count++;
            if(releasedAt.get(i)>=0&&!arrived.get(i) && stage==2){
                boolean absent=current==null||v.getNavigation().isDone();
                int n=absent?missingRouteTicks.get(i)+1:0;
                missingRouteTicks.set(i,n);
                // Probe only: max two retries, no per-tick route spam, only after actual missing path.
                if(n>=50&&activeTicks-releasedAt.get(i)>=60&&directAttempts.get(i)<3){
                    attemptDirect(i,"path_missing_after_50_ticks");missingRouteTicks.set(i,0);
                }
            }
            if(activeTicks%10==0)log("owner_diagnostics","npc",Integer.toString(i),
                "tick",Integer.toString(activeTicks),"brain_target_present",Boolean.toString(
                    v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent()),
                "navigation_done",Boolean.toString(v.getNavigation().isDone()),
                "navigation_target",v.getNavigation().getTargetPos()==null?"null":v.getNavigation().getTargetPos().toShortString(),
                "active_path_can_reach",current==null?"no_path":Boolean.toString(current.canReach()),
                "goal_distance",fmt(distance));
            log("npc_route_tick","npc",Integer.toString(i),"tick",Integer.toString(activeTicks),
                "x",fmt(v.getX()),"y",fmt(v.getY()),"z",fmt(v.getZ()),
                "released",Boolean.toString(releasedAt.get(i)>=0),"arrived",Boolean.toString(arrived.get(i)),
                "path_node",current==null?"-1":Integer.toString(current.getNextNodeIndex()),
                "on_ground",Boolean.toString(v.onGround()));
        }
        for(int i=0;i<entities.size();i++)for(int j=i+1;j<entities.size();j++){
            Villager a=npc(entities.get(i)),b=npc(entities.get(j));
            if(a!=null&&b!=null&&a.getBoundingBox().intersects(b.getBoundingBox())){
                overlapTicks++;
                if(overlapTicks<=8)log("npc_overlap","tick",Integer.toString(activeTicks),
                    "a",Integer.toString(i),"b",Integer.toString(j),"a_bbox",bbox(a),"b_bbox",bbox(b));
            }
        }
        if(door!=null){
            BlockState d=level.getBlockState(door);
            if(d.is(Blocks.OAK_DOOR)&&d.getValue(DoorBlock.OPEN)){
                if(!everDoorOpen)log("door_open_observed","tick",Integer.toString(activeTicks));
                everDoorOpen=true;
            }
            if(count==entities.size()){
                if(doorClear())doorClearTicks++;else doorClearTicks=0;
                if(doorClearTicks>=6&&!doorClosed){
                    if(activeTicks%20==0||doorClearTicks==6)closeDoor();
                }
            }
        }
        if(count==entities.size()&&(door==null||doorClosed)){
            boolean pathProof=true;for(boolean b:activePathSeen)pathProof &=b;
            boolean directOk=stage==1||directAccepted.get(0);
            String result=!pathProof?"ARRIVED_WITHOUT_ACTIVE_PATH_PROOF":
                !directOk?"ARRIVED_WITH_UNACCEPTED_ROUTE":
                overlapTicks>0?"ARRIVED_WITH_OVERLAP":worst()>40?"ARRIVED_WITH_LONG_STALL":
                maxStep>1.2?"UNEXPECTED_MOVEMENT_STEP":
                stage==2&&directAttempts.get(0)>1?"ARRIVED_AFTER_BOUNDED_RETRY":"PASS";
            finishStage(result);return;
        }
        if(activeTicks>=MAX_TICKS){
            String status=door!=null&&count==entities.size()?"NEEDS_DOOR_CLOSE_DIAGNOSIS":
                stage==4?"NEEDS_SERIAL_QUEUE_DIAGNOSIS":"NEEDS_ROUTE_AUTHORITY_DIAGNOSIS";
            finishStage(status);
        }
    }
    private void release(int i){
        if(releasedAt.get(i)>=0)return;
        Villager v=npc(entities.get(i));if(v==null)return;
        v.setNoAi(false);v.getNavigation().setCanOpenDoors(true);releasedAt.set(i,activeTicks);
        if(stage==1){
            Path candidate=v.getNavigation().createPath(goals.get(i),1);
            log("brain_initial_candidate","npc",Integer.toString(i),"tick",Integer.toString(activeTicks),
                "nodes",Integer.toString(candidate==null?0:candidate.getNodeCount()),
                "reachable",Boolean.toString(candidate!=null&&candidate.canReach()));
            v.getBrain().setMemory(MemoryModuleType.WALK_TARGET,new WalkTarget(goals.get(i),0.8F,1));
            log("brain_walk_target_once","npc",Integer.toString(i),"present",Boolean.toString(
                v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent()));
        }else attemptDirect(i,"initial_request");
    }
    private void attemptDirect(int i,String reason){
        Villager v=npc(entities.get(i));if(v==null)return;
        int attempts=directAttempts.get(i)+1;directAttempts.set(i,attempts);
        BlockPos g=goals.get(i);
        boolean ok=v.getNavigation().moveTo(g.getX()+.5,g.getY(),g.getZ()+.5,.8);
        directAccepted.set(i,directAccepted.get(i)||ok);
        Path path=v.getNavigation().getPath();
        log("direct_navigation_request","npc",Integer.toString(i),"tick",Integer.toString(activeTicks),
            "attempt",Integer.toString(attempts),"accepted",Boolean.toString(ok),"reason",reason,
            "path_nodes",Integer.toString(path==null?0:path.getNodeCount()),
            "path_reachable",Boolean.toString(path!=null&&path.canReach()));
    }
    private boolean setDoorOpen(boolean open){
        if(door==null)return false;
        BlockState low=level.getBlockState(door),up=level.getBlockState(door.above());
        if(!low.is(Blocks.OAK_DOOR)||!up.is(Blocks.OAK_DOOR))return false;
        boolean lowerWritten=level.setBlockAndUpdate(door,low.setValue(DoorBlock.OPEN,open));
        BlockState afterUp=level.getBlockState(door.above());
        boolean upperWritten=afterUp.is(Blocks.OAK_DOOR)&&level.setBlockAndUpdate(door.above(),
            afterUp.setValue(DoorBlock.OPEN,open));
        BlockState finalLow=level.getBlockState(door),finalUp=level.getBlockState(door.above());
        boolean correct=finalLow.is(Blocks.OAK_DOOR)&&finalUp.is(Blocks.OAK_DOOR)
            &&finalLow.getValue(DoorBlock.OPEN)==open&&finalUp.getValue(DoorBlock.OPEN)==open;
        log("door_state_write","tick",Integer.toString(activeTicks),"target_open",Boolean.toString(open),
            "lower_write",Boolean.toString(lowerWritten),"upper_write",Boolean.toString(upperWritten),
            "bottom_open",finalLow.is(Blocks.OAK_DOOR)?Boolean.toString(finalLow.getValue(DoorBlock.OPEN)):"missing",
            "top_open",finalUp.is(Blocks.OAK_DOOR)?Boolean.toString(finalUp.getValue(DoorBlock.OPEN)):"missing",
            "correct",Boolean.toString(correct));
        return correct;
    }
    private boolean doorClear(){
        if(door==null)return true;
        AABB box=new AABB(door.getX()-.05,door.getY(),door.getZ()-.05,
            door.getX()+1.05,door.getY()+2,door.getZ()+1.05);
        if(player.getBoundingBox().intersects(box))return false;
        for(UUID id:entities){Villager v=npc(id);if(v!=null&&v.getBoundingBox().intersects(box))return false;}
        return true;
    }
    private void closeDoor(){
        if(!doorClear())return;
        doorClosed=setDoorOpen(false);
        log("door_close_verified","tick",Integer.toString(activeTicks),
            "committed",Boolean.toString(doorClosed),"owner","test_access_lease_not_vanilla_auto_close");
    }
    private int worst(){int w=0;for(int x:worstStall)w=Math.max(w,x);return w;}
    private boolean cleanEnvironment(){
        List<LivingEntity> outside=level.getEntitiesOfClass(LivingEntity.class,area(anchor),
            e->e.isAlive()&&!e.getUUID().equals(player.getUUID())&&!entities.contains(e.getUUID()));
        if(outside.isEmpty())return true;
        log("environment_interference","count",Integer.toString(outside.size()),
            "first_type",outside.getFirst().getType().toString());return false;
    }
    private void finishStage(String result){
        if(finished||rest>0)return;
        if(evidenceFailed)result="INCONCLUSIVE_EVIDENCE_IO";
        outcomes[stage]=result;
        int count=0;for(boolean a:arrived)if(a)count++;
        StringBuilder paths=new StringBuilder();
        for(int i=0;i<entities.size();i++){
            if(i>0)paths.append(',');paths.append(activePathSeen.get(i));
        }
        log("stage_metrics","stage",NAMES[stage],"status",result,
            "active_ticks",Integer.toString(activeTicks),"arrivals",Integer.toString(count),
            "npc_count",Integer.toString(entities.size()),"worst_stall_ticks",Integer.toString(worst()),
            "overlap_ticks",Integer.toString(overlapTicks),"max_horizontal_step",fmt(maxStep),
            "door_opened",Boolean.toString(everDoorOpen),"door_closed_after",Boolean.toString(doorClosed),
            "active_paths_seen",paths.toString(),"direct_attempts",directAttempts.toString(),
            "environment_contaminated",Boolean.toString(contaminated));
        log("result","test",NAMES[stage],"status",result,
            "scope","D1_route_authority_diagnostic_not_production_traffic_policy");
        for(UUID id:entities){Villager v=npc(id);if(v!=null)v.setNoAi(true);}
        say("A3 "+NAMES[stage]+": "+result+". Nästa prov startar automatiskt.");rest=REST_TICKS;
    }
    private void cleanup(){
        for(UUID id:entities){Villager v=npc(id);if(v!=null)v.discard();}
        entities.clear();int removed=0;
        for(BlockPos p:owned)if(level.hasChunkAt(p)){
            level.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());removed++;
        }
        owned.clear();log("cleanup_owned_fixture","removed_fixture_cells",Integer.toString(removed),
            "external_mobs_modified","false","player_inventory_modified","false");
    }
    private void say(String s){player.sendSystemMessage(Component.literal(s));}
    private static String fmt(double x){return String.format(Locale.ROOT,"%.3f",x);}
    private static String xyz(Entity e){return fmt(e.getX())+","+fmt(e.getY())+","+fmt(e.getZ());}
    private static String bbox(Entity e){AABB a=e.getBoundingBox();
        return fmt(a.minX)+","+fmt(a.minY)+","+fmt(a.minZ)+".."+fmt(a.maxX)+","+fmt(a.maxY)+","+fmt(a.maxZ);}
    private void log(String event,String... kv){
        StringBuilder b=new StringBuilder("{\"schema\":4,\"run_id\":\"").append(runId)
            .append("\",\"suite\":\"A3_M3_ROUTE_AUTH\",\"event\":\"").append(event).append('"')
            .append(",\"time\":\"").append(Instant.now()).append('"');
        for(int i=0;i+1<kv.length;i+=2){
            String value=kv[i+1].replace("\\","\\\\").replace("\"","\\\"");
            b.append(",\"").append(kv[i]).append("\":\"").append(value).append('"');
        }
        b.append("}\n");
        evidenceBuffer.append(b);bufferedLines++;
        if(bufferedLines>=128 || event.equals("result") || event.equals("stage_setup")
                || event.equals("suite_complete") || event.equals("setup_refused"))flushLog();
    }
    private void flushLog(){
        if(bufferedLines<=0)return;
        try{
            java.nio.file.Path dir=java.nio.file.Path.of("sbt-a3-evidence");Files.createDirectories(dir);
            Files.writeString(dir.resolve("events-"+runId+".jsonl"),evidenceBuffer.toString(),
                StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.APPEND);
            evidenceBuffer.setLength(0);bufferedLines=0;
        }catch(IOException e){
            evidenceFailed=true;
            player.sendSystemMessage(Component.literal("A3 M3 evidensfel: "+e.getMessage()));
        }
    }
}
