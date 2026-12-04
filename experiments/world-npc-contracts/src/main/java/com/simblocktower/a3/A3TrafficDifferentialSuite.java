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

/** Disposable diagnostic: isolate bad fixture/path requests from genuine NPC congestion.
 *  No production collision changes, ghost mode, special pathfinder, or teleport fallback. */
final class A3TrafficDifferentialSuite {
    private static final int OBSERVE_TICKS=100, MAX_TICKS=600, REST_TICKS=40;
    private static final String[] NAMES={
        "M7_single_two_lanes", "M8_single_passing_bay", "M9_single_closed_door",
        "M10_two_way_clear_goals", "M11_four_door_serialized"};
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
    private final ArrayList<Double> lastX=new ArrayList<>(), lastZ=new ArrayList<>();
    private final ArrayList<Boolean> initialReachable=new ArrayList<>(), activePathSeen=new ArrayList<>();
    private final String[] outcomes={"NOT_RUN","NOT_RUN","NOT_RUN","NOT_RUN","NOT_RUN"};
    private String runId;
    private int stage, observationTicks, activeTicks, rest, overlapTicks, maxPathNodes, doorClearTicks;
    private boolean finished, started, contaminated, evidenceFailed, everDoorOpen, doorClosed, controlledDoorOpen;
    private BlockPos door;
    private double maxStep;

    private A3TrafficDifferentialSuite(ServerPlayer p,BlockPos at){player=p;level=p.level();anchor=at;}
    static A3TrafficDifferentialSuite start(ServerPlayer p){
        ServerLevel l=p.level();BlockPos h=p.blockPosition();
        int[][] offsets={{8,8},{24,8},{-24,8},{8,-24},{36,-8},{-36,-8},{24,-24},{-24,24},{40,24},{-40,24},{8,36},{-8,-36}};
        for(int[] offset:offsets){
            BlockPos sample=new BlockPos(h.getX()+offset[0],h.getY(),h.getZ()+offset[1]);
            if(!l.hasChunkAt(sample))continue;
            BlockPos at=l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,sample);
            if(!available(l,at,p))continue;
            A3TrafficDifferentialSuite t=new A3TrafficDifferentialSuite(p,at);
            if(!t.setup())return null;
            t.say("A3 M2B: fem nya DIFFERENTIAL-prov. Ett kommando, ingen omkorning av M4-M6.");
            return t;
        }
        p.sendSystemMessage(Component.literal("A3 M2B: ingen ledig markyta. Testvarlden orord."));
        return null;
    }
    boolean finished(){return finished;}
    private static AABB testArea(BlockPos a){
        return new AABB(a.getX()+1,a.getY(),a.getZ()+3,a.getX()+14,a.getY()+5,a.getZ()+9);
    }
    private static boolean available(ServerLevel l,BlockPos a,ServerPlayer observer){
        for(int x=1;x<=13;x++)for(int z=3;z<=8;z++){
            BlockPos p=a.offset(x,0,z);
            if(!l.hasChunkAt(p)||!l.getBlockState(p.below()).isSolid())return false;
            for(int y=0;y<=4;y++)if(!l.getBlockState(p.above(y)).isAir())return false;
        }
        return l.getEntitiesOfClass(LivingEntity.class,testArea(a),e->e.isAlive()&&!e.getUUID().equals(observer.getUUID())).isEmpty();
    }
    private boolean put(BlockPos p,BlockState s){
        if(!level.hasChunkAt(p)||!level.getBlockState(p).isAir())return false;
        if(!level.setBlockAndUpdate(p,s))return false;
        owned.add(p);
        return level.getBlockState(p).equals(s);
    }
    private boolean setup(){
        if(!owned.isEmpty()||!entities.isEmpty())cleanup();
        runId=UUID.randomUUID().toString();observationTicks=0;activeTicks=0;rest=0;
        started=false;contaminated=false;evidenceFailed=false;everDoorOpen=false;
        doorClosed=false;controlledDoorOpen=false;door=null;doorClearTicks=0;
        overlapTicks=0;maxPathNodes=0;maxStep=0;
        goals.clear();arrived.clear();arrivedStreak.clear();releasedAt.clear();
        stalled.clear();worstStall.clear();lastX.clear();lastZ.clear();initialReachable.clear();activePathSeen.clear();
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
        // Stage 1 is the solo control of the original passing-bay geometry.
        // Stage 2 is the solo control of the original closed-door geometry.
        // Stage 4 adds a controlled door OPEN + serialized authorization for four NPCs.
        if(stage==1||stage==2||stage==4)for(int x=2;x<=12;x++){
            if(stage==1&&(x>=6&&x<=8))continue;
            if((stage==2||stage==4)&&x>=9)continue;
            for(int y=0;y<=2;y++)if(!put(anchor.offset(x,y,6),Blocks.STONE_BRICKS.defaultBlockState()))return failSetup("partition");
        }
        if(stage==2||stage==4){
            door=anchor.offset(7,0,5);
            BlockState bottom=Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.EAST)
                .setValue(DoorBlock.HALF,net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER)
                .setValue(DoorBlock.OPEN,false);
            if(!put(door,bottom)||!put(door.above(),bottom.setValue(DoorBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER)))return failSetup("door");
        }
        if(stage==0||stage==1){
            if(!spawn(anchor.offset(3,0,5),anchor.offset(11,0,5)))return failSetup("npc_0");
        } else if(stage==2){
            if(!spawn(anchor.offset(3,0,5),anchor.offset(11,0,6)))return failSetup("npc_door");
        } else if(stage==3){
            if(!spawn(anchor.offset(3,0,5),anchor.offset(10,0,5))||
               !spawn(anchor.offset(11,0,6),anchor.offset(4,0,6)))return failSetup("npc_two_lanes");
        } else {
            // First in queue starts next to door; no forced shared spawn cell.
            if(!spawn(anchor.offset(5,0,5),anchor.offset(9,0,6))||
               !spawn(anchor.offset(4,0,5),anchor.offset(10,0,6))||
               !spawn(anchor.offset(3,0,5),anchor.offset(11,0,6))||
               !spawn(anchor.offset(2,0,5),anchor.offset(12,0,6)))return failSetup("npc_queue");
        }
        log("stage_setup","stage",NAMES[stage],"origin",anchor.toShortString(),"fixture_blocks",Integer.toString(owned.size()),
            "npc_count",Integer.toString(entities.size()),"observation_pause_ticks",Integer.toString(OBSERVE_TICKS),
            "door_control",stage==4?"test_open_and_safe_close":"vanilla_open_test_close", "camera",player.blockPosition().toShortString());
        say("A3 "+NAMES[stage]+": bana + "+entities.size()+" NPC klara. 5 s att observera.");
        return true;
    }
    private boolean failSetup(String why){
        log("setup_refused","reason",why);cleanup();finished=true;say("A3 M2B SETUP FEL: "+why+". Exportera evidens.");return false;
    }
    private boolean spawn(BlockPos at,BlockPos goal){
        if(!level.getBlockState(at).isAir()||!level.getBlockState(at.above()).isAir()||!level.getBlockState(at.below()).isSolid())return false;
        Villager v=new Villager(EntityTypes.VILLAGER,level);
        v.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
        v.setCustomName(Component.literal("A3 M2B NPC "+entities.size()));
        v.setPersistenceRequired();v.addTag("sbta3-m2b-"+runId);
        if(!level.addFreshEntity(v))return false;
        v.setNoAi(true);
        entities.add(v.getUUID());goals.add(goal);arrived.add(false);arrivedStreak.add(0);
        releasedAt.add(-1);stalled.add(0);worstStall.add(0);
        lastX.add(v.getX());lastZ.add(v.getZ());initialReachable.add(false);activePathSeen.add(false);
        log("npc_spawn","npc",Integer.toString(entities.size()-1),"uuid",v.getUUID().toString(),
            "pos",xyz(v),"bbox",bbox(v),"goal",goal.toShortString());return true;
    }
    private Villager npc(UUID id){Entity e=level.getEntity(id);
        return e instanceof Villager v&&v.entityTags().contains("sbta3-m2b-"+runId)?v:null;
    }
    void tick(){
        if(finished)return;
        if(player.level()!=level||!player.isAlive()){finishStage("INCONCLUSIVE_OBSERVER_UNAVAILABLE");return;}
        if(rest>0){
            if(--rest==0){stage++;
                if(stage>=NAMES.length){
                    cleanup();log("suite_complete","stages",String.join(",",NAMES),"outcomes",String.join(",",outcomes),
                        "all_stages_reported","true","crowd_collision_policy_selected","false");
                    say("A3 M2B KLAR: "+String.join(" / ",outcomes)+". Exportera EN ZIP.");finished=true;
                }else setup();
            }return;
        }
        if(++observationTicks<=OBSERVE_TICKS){
            int remaining=OBSERVE_TICKS-observationTicks;
            if(remaining%20==0)player.sendSystemMessage(Component.literal("A3 "+NAMES[stage]+" | START OM "+((remaining+19)/20)+" s"),true);
            return;
        }
        if(!started){started=true;log("observation_ended","camera",player.blockPosition().toShortString());
            player.sendSystemMessage(Component.literal("A3 "+NAMES[stage]+" | START NU!"),true);
            return;
        }
        activeTicks++;
        if(!cleanEnvironment()){contaminated=true;finishStage("INCONCLUSIVE_ENVIRONMENT");return;}
        if(stage==4&&!controlledDoorOpen){
            BlockState d=level.getBlockState(door);
            if(!d.is(Blocks.OAK_DOOR)||!level.setBlockAndUpdate(door,d.setValue(DoorBlock.OPEN,true))){
                finishStage("INCONCLUSIVE_DOOR_OPEN_FAILED");return;
            }
            controlledDoorOpen=true;log("controlled_door_open","tick",Integer.toString(activeTicks),"purpose","separate_queue_from_vanilla_door_discovery");
        }
        // One traveler initially in each control. In M10, both start independently.
        if(stage!=4){
            if(activeTicks==2)release(0);
            if(stage==3&&activeTicks==2)release(1);
        } else {
            if(activeTicks==2)release(0);
            for(int i=1;i<entities.size();i++)if(releasedAt.get(i)<0&&arrived.get(i-1)&&activeTicks>releasedAt.get(i-1)+8){
                release(i);break;
            }
        }
        int count=0;
        for(int i=0;i<entities.size();i++){
            Villager v=npc(entities.get(i));if(v==null){finishStage("INCONCLUSIVE_MISSING_NPC");return;}
            Path current=v.getNavigation().getPath();
            if(current!=null&&current.getNodeCount()>0){
                if(!activePathSeen.get(i)){log("active_path_first_seen","npc",Integer.toString(i),"tick",Integer.toString(activeTicks),
                    "reachable",Boolean.toString(current.canReach()),"nodes",Integer.toString(current.getNodeCount()));}
                activePathSeen.set(i,true);
            }
            double dx=v.getX()-lastX.get(i),dz=v.getZ()-lastZ.get(i);
            double step=Math.hypot(dx,dz);maxStep=Math.max(maxStep,step);
            if(releasedAt.get(i)>=0&&activeTicks>releasedAt.get(i)+4&&!arrived.get(i)){
                int s=step<0.007?stalled.get(i)+1:0;
                stalled.set(i,s);worstStall.set(i,Math.max(worstStall.get(i),s));
            }
            lastX.set(i,v.getX());lastZ.set(i,v.getZ());
            double dist=Math.hypot(v.getX()-goals.get(i).getX()-.5,v.getZ()-goals.get(i).getZ()-.5);
            int streak=releasedAt.get(i)>=0&&dist<=1.15&&Math.abs(v.getY()-goals.get(i).getY())<=.35?
                arrivedStreak.get(i)+1:0;
            arrivedStreak.set(i,streak);
            if(streak>=2&&!arrived.get(i)){
                arrived.set(i,true);v.setNoAi(true);
                log("npc_arrived","npc",Integer.toString(i),"tick",Integer.toString(activeTicks),"pos",xyz(v));
            }
            if(arrived.get(i))count++;
            log("npc_route_tick","npc",Integer.toString(i),"tick",Integer.toString(activeTicks),
                "x",fmt(v.getX()),"y",fmt(v.getY()),"z",fmt(v.getZ()),
                "released",Boolean.toString(releasedAt.get(i)>=0),"arrived",Boolean.toString(arrived.get(i)),
                "path_node",current==null?"-1":Integer.toString(current.getNextNodeIndex()),"on_ground",Boolean.toString(v.onGround()));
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
                if(doorClearTicks>=6&&!doorClosed)closeDoor();
            }
        }
        if(count==entities.size()&&(door==null||doorClosed)){
            boolean allHaveActivePaths=true;
            for(boolean hasPath:activePathSeen)allHaveActivePaths &= hasPath;
            String result=!allHaveActivePaths?"ARRIVED_WITHOUT_ACTIVE_PATH_PROOF":
                overlapTicks>0?"ARRIVED_WITH_OVERLAP":worst()>40?"ARRIVED_WITH_LONG_STALL":
                maxStep>1.2?"UNEXPECTED_MOVEMENT_STEP":"PASS";
            finishStage(result);return;
        }
        if(activeTicks>=MAX_TICKS)finishStage(stage==4?"NEEDS_SERIAL_DOOR_DIAGNOSIS":
            stage==3?"NEEDS_TWO_LANE_DIAGNOSIS":stage==2?"NEEDS_SINGLE_DOOR_DIAGNOSIS":"NEEDS_SINGLE_ROUTE_DIAGNOSIS");
    }
    private void release(int i){
        if(releasedAt.get(i)>=0)return;
        Villager v=npc(entities.get(i));if(v==null)return;
        v.setNoAi(false);v.getNavigation().setCanOpenDoors(true);
        Path candidate=v.getNavigation().createPath(goals.get(i),1);
        boolean found=candidate!=null&&candidate.canReach();initialReachable.set(i,found);
        int nodes=candidate==null?0:candidate.getNodeCount();maxPathNodes=Math.max(maxPathNodes,nodes);
        log("first_candidate","npc",Integer.toString(i),"tick",Integer.toString(activeTicks),
            "reachable",Boolean.toString(found),"nodes",Integer.toString(nodes),"note","single immediate probe is not definitive");
        if(candidate!=null)for(int n=0;n<Math.min(candidate.getNodeCount(),128);n++)
            log("planned_route_node","npc",Integer.toString(i),"index",Integer.toString(n),
                "pos",candidate.getNodePos(n).toShortString());
        v.getBrain().setMemory(MemoryModuleType.WALK_TARGET,new WalkTarget(goals.get(i),0.8F,1));
        releasedAt.set(i,activeTicks);
        log("walk_target_requested","npc",Integer.toString(i),"tick",Integer.toString(activeTicks),
            "target",goals.get(i).toShortString());
    }
    private boolean doorClear(){
        if(door==null)return true;
        AABB b=new AABB(door.getX()-.05,door.getY(),door.getZ()-.05,door.getX()+1.05,door.getY()+2,door.getZ()+1.05);
        if(player.getBoundingBox().intersects(b))return false;
        for(UUID id:entities){Villager v=npc(id);if(v!=null&&v.getBoundingBox().intersects(b))return false;}
        return true;
    }
    private void closeDoor(){
        BlockState d=level.getBlockState(door);
        if(!d.is(Blocks.OAK_DOOR)||!doorClear())return;
        boolean wrote=level.setBlockAndUpdate(door,d.setValue(DoorBlock.OPEN,false));
        BlockState l=level.getBlockState(door),u=level.getBlockState(door.above());
        doorClosed=wrote&&l.is(Blocks.OAK_DOOR)&&u.is(Blocks.OAK_DOOR)
            &&!l.getValue(DoorBlock.OPEN)&&!u.getValue(DoorBlock.OPEN);
        log("door_close_verified","tick",Integer.toString(activeTicks),"committed",Boolean.toString(doorClosed),
            "owner","test_lifecycle_adapter_not_vanilla_auto_close");
    }
    private int worst(){int w=0;for(int s:worstStall)w=Math.max(w,s);return w;}
    private boolean cleanEnvironment(){
        List<LivingEntity> foreign=level.getEntitiesOfClass(LivingEntity.class,testArea(anchor),
            e->e.isAlive()&&!e.getUUID().equals(player.getUUID())&&!entities.contains(e.getUUID()));
        if(foreign.isEmpty())return true;
        log("environment_interference","count",Integer.toString(foreign.size()),"type",foreign.getFirst().getType().toString());
        return false;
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
            "active_paths_seen",paths.toString(),"max_first_candidate_nodes",Integer.toString(maxPathNodes),
            "environment_contaminated",Boolean.toString(contaminated));
        log("result","test",NAMES[stage],"status",result,"scope","differential_control_not_production_collision_policy");
        for(UUID id:entities){Villager v=npc(id);if(v!=null)v.setNoAi(true);}
        say("A3 "+NAMES[stage]+": "+result+". Nasta prov startar automatiskt.");rest=REST_TICKS;
    }
    private void cleanup(){
        for(UUID id:entities){Villager v=npc(id);if(v!=null)v.discard();}
        entities.clear();
        int restored=0;
        for(BlockPos p:owned)if(level.hasChunkAt(p)){
            level.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());restored++;
        }
        owned.clear();log("cleanup_owned_fixture","status","done","removed_fixture_cells",Integer.toString(restored),
            "external_mobs_modified","false","player_inventory_modified","false");
    }
    private void say(String msg){player.sendSystemMessage(Component.literal(msg));}
    private static String fmt(double d){return String.format(Locale.ROOT,"%.3f",d);}
    private static String xyz(Entity e){return fmt(e.getX())+","+fmt(e.getY())+","+fmt(e.getZ());}
    private static String bbox(Entity e){AABB a=e.getBoundingBox();
        return fmt(a.minX)+","+fmt(a.minY)+","+fmt(a.minZ)+".."+fmt(a.maxX)+","+fmt(a.maxY)+","+fmt(a.maxZ);}
    private void log(String event,String...kv){
        StringBuilder b=new StringBuilder("{\"schema\":3,\"run_id\":\"").append(runId)
            .append("\",\"suite\":\"A3_M2B\",\"event\":\"").append(event).append('"')
            .append(",\"time\":\"").append(Instant.now()).append('"');
        for(int i=0;i+1<kv.length;i+=2){String val=kv[i+1].replace("\\","\\\\").replace("\"","\\\"");
            b.append(",\"").append(kv[i]).append("\":\"").append(val).append('"');}
        b.append("}\n");
        try{java.nio.file.Path out=java.nio.file.Path.of("sbt-a3-evidence");Files.createDirectories(out);
            Files.writeString(out.resolve("events-"+runId+".jsonl"),b.toString(),StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,StandardOpenOption.APPEND);
        }catch(IOException e){evidenceFailed=true;player.sendSystemMessage(Component.literal("A3 M2B evidensfel: "+e.getMessage()));}
    }
}
