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

/** D1 M2 disposable traffic test; not a production traffic or door controller. */
final class A3CrowdSuite {
    private static final int OBSERVE_TICKS=100, MAX_TICKS=500, REST_TICKS=40;
    private static final String[] NAMES={"M4_two_way_two_lanes", "M5_two_way_passing_bay", "M6_four_npcs_one_door"};
    private final ServerPlayer player;
    private final ServerLevel level;
    private final BlockPos anchor;
    private final ArrayList<BlockPos> blocks=new ArrayList<>();
    private final ArrayList<UUID> npcs=new ArrayList<>();
    private final ArrayList<BlockPos> goals=new ArrayList<>();
    private final ArrayList<Boolean> arrived=new ArrayList<>();
    private final ArrayList<Integer> arrivalStreak=new ArrayList<>();
    private final ArrayList<Integer> stationary=new ArrayList<>();
    private final ArrayList<Integer> worstStall=new ArrayList<>();
    private final ArrayList<Double> px=new ArrayList<>();
    private final ArrayList<Double> pz=new ArrayList<>();
    private final String[] outcomes={"NOT_RUN","NOT_RUN","NOT_RUN"};
    private int stage,phaseTick,ticks,rest,overlapTicks,pathRequests,doorOpenTicks,doorClearTicks;
    private boolean finished,armed,everOpen,closedAfter,evidenceFailed,environmentContaminated;
    private double maximumStep;
    private BlockPos door;
    private String runId;

    private A3CrowdSuite(ServerPlayer p,BlockPos pos){this.player=p;this.level=p.level();this.anchor=pos;}
    static A3CrowdSuite start(ServerPlayer p){
        ServerLevel level=p.level(); BlockPos here=p.blockPosition();
        int[][] offsets={{8,8},{24,8},{-24,8},{8,-24},{36,-8},{-36,-8},{24,-24},{-24,24},{40,24},{-40,24},{8,36},{-8,-36}};
        for(int[] o:offsets){
            BlockPos sample=new BlockPos(here.getX()+o[0],here.getY(),here.getZ()+o[1]);
            if(!level.hasChunkAt(sample))continue;
            BlockPos candidate=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,sample);
            if(!available(level,candidate,p))continue;
            A3CrowdSuite suite=new A3CrowdSuite(p,candidate);
            if(!suite.setup())return null;
            suite.say("A3 M2: 3 nya traffikprov. Fem sekunders observationspaus; fast origo.");
            return suite;
        }
        p.sendSystemMessage(Component.literal("A3 M2: ingen fri, laddad testyta. Testvarlden orord."));return null;
    }
    boolean finished(){return finished;}
    private static AABB area(BlockPos a){return new AABB(a.getX()+1,a.getY(),a.getZ()+3,a.getX()+14,a.getY()+5,a.getZ()+9);}
    private static boolean available(ServerLevel l,BlockPos a,ServerPlayer player){
        for(int x=1;x<=13;x++)for(int z=3;z<=8;z++){
            BlockPos p=a.offset(x,0,z);
            if(!l.hasChunkAt(p)||!l.getBlockState(p.below()).isSolid())return false;
            for(int y=0;y<=4;y++)if(!l.getBlockState(p.above(y)).isAir())return false;
        }
        return l.getEntitiesOfClass(LivingEntity.class,area(a),e->e.isAlive()&&!e.getUUID().equals(player.getUUID())).isEmpty();
    }
    private boolean place(BlockPos p,BlockState b){
        if(!level.hasChunkAt(p)||!level.getBlockState(p).isAir())return false;
        blocks.add(p);return level.setBlockAndUpdate(p,b)&&level.getBlockState(p).equals(b);
    }
    private boolean setup(){
        if(!blocks.isEmpty()||!npcs.isEmpty())cleanup();
        this.runId=UUID.randomUUID().toString();this.phaseTick=0;this.ticks=0;this.rest=0;
        this.armed=false;this.everOpen=false;this.closedAfter=false;this.evidenceFailed=false;
        this.environmentContaminated=false;this.overlapTicks=0;this.pathRequests=0;
        this.doorOpenTicks=0;this.doorClearTicks=0;this.maximumStep=0;
        this.door=null; goals.clear();arrived.clear();arrivalStreak.clear();stationary.clear();worstStall.clear();px.clear();pz.clear();
        if(!available(level,anchor,player))return setupError("area_occupied_or_chunk_unloaded");
        if(!place(anchor.offset(3,0,3),Blocks.GOLD_BLOCK.defaultBlockState()))return setupError("gold_marker");
        // Two-wide corridor on M4. One-wide with a real passing bay on M5.
        // M6 has a one-wide entry + door, opening into a two-wide receiving bay for four users.
        for(int x=1;x<=13;x++)for(int y=0;y<=2;y++){
            if(!place(anchor.offset(x,y,4),Blocks.STONE_BRICKS.defaultBlockState()))return setupError("north_wall");
            if(!place(anchor.offset(x,y,7),Blocks.STONE_BRICKS.defaultBlockState()))return setupError("south_wall");
        }
        for(int z=5;z<=6;z++)for(int y=0;y<=2;y++){
            if(!place(anchor.offset(1,y,z),Blocks.STONE_BRICKS.defaultBlockState()))return setupError("west_cap");
            if(!place(anchor.offset(13,y,z),Blocks.STONE_BRICKS.defaultBlockState()))return setupError("east_cap");
        }
        if(stage>0)for(int x=2;x<=12;x++){
            if(stage==1&&(x==6||x==7||x==8))continue; // 3-cell bay allows a physical overtaking attempt
            if(stage==2&&x>=9)continue; // open receiving bay AFTER doorway so arrivals do not plug the only lane
            for(int y=0;y<=2;y++)if(!place(anchor.offset(x,y,6),Blocks.STONE_BRICKS.defaultBlockState()))return setupError("lane_wall");
        }
        if(stage==2){
            door=anchor.offset(7,0,5);
            BlockState lower=Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.EAST)
                .setValue(DoorBlock.HALF,net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER)
                .setValue(DoorBlock.OPEN,false);
            if(!place(door,lower)||!place(door.above(),lower.setValue(DoorBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER)))return setupError("door_build");
        }
        if(stage==0){
            if(!spawn(anchor.offset(3,0,5),anchor.offset(11,0,5))||
               !spawn(anchor.offset(11,0,6),anchor.offset(3,0,6)))return setupError("npc_spawn");
        } else if(stage==1){
            if(!spawn(anchor.offset(3,0,5),anchor.offset(11,0,5))||
               !spawn(anchor.offset(11,0,5),anchor.offset(3,0,5)))return setupError("npc_spawn");
        } else {
            if(!spawn(anchor.offset(2,0,5),anchor.offset(9,0,6))||
               !spawn(anchor.offset(3,0,5),anchor.offset(10,0,6))||
               !spawn(anchor.offset(4,0,5),anchor.offset(11,0,6))||
               !spawn(anchor.offset(5,0,5),anchor.offset(12,0,6)))return setupError("npc_spawn");
        }
        log("stage_setup","stage",NAMES[stage],"anchor",anchor.toShortString(),"npc_count",Integer.toString(npcs.size()),
            "fixture_blocks",Integer.toString(blocks.size()),"test_type",stage==2?"door_shared":"two_way_walk",
            "five_second_pause","true","camera",player.blockPosition().toShortString());
        say("A3 "+NAMES[stage]+": bana och "+npcs.size()+" NPC pa plats. 5 sek att flyga till observationsplats.");
        return true;
    }
    private boolean setupError(String why){
        log("setup_refused","reason",why);cleanup();say("A3 M2 SETUP FEL: "+why+" (skicka evidens)");finished=true;return false;
    }
    private boolean spawn(BlockPos pos,BlockPos goal){
        if(!level.getBlockState(pos).isAir()||!level.getBlockState(pos.above()).isAir()||!level.getBlockState(pos.below()).isSolid())return false;
        Villager v=new Villager(EntityTypes.VILLAGER,level);
        v.setPos(pos.getX()+0.5,pos.getY(),pos.getZ()+0.5);
        v.setCustomName(Component.literal("A3 M2 NPC "+npcs.size()));v.setPersistenceRequired();v.addTag("sbta3-m2-"+runId);
        if(!level.addFreshEntity(v))return false;
        v.setNoAi(true);
        npcs.add(v.getUUID());goals.add(goal);arrived.add(false);arrivalStreak.add(0);stationary.add(0);worstStall.add(0);
        px.add(v.getX());pz.add(v.getZ());
        log("npc_spawn","npc",Integer.toString(npcs.size()-1),"uuid",v.getUUID().toString(),
            "pos",xyz(v),"bbox",bbox(v),"goal",goal.toShortString());
        return true;
    }
    void tick(){
        if(finished)return;
        if(player.level()!=level||!player.isAlive()){finishStage("INCONCLUSIVE_OBSERVER_UNAVAILABLE");return;}
        if(rest>0){
            if(--rest==0){stage++;if(stage==NAMES.length){
                cleanup(); // final stage must also remove its own fixture and NPCs
                log("suite_complete","stages",String.join(",",NAMES),"outcomes",String.join(",",outcomes),
                    "all_stages_reported","true","integrated_lift_or_builder_verified","false");
                say("A3 M2_SUITE KLAR: "+String.join(" / ",outcomes)+". Exportera EN ZIP.");finished=true;
            }else setup();}
            return;
        }
        if(++phaseTick<=OBSERVE_TICKS){
            int remaining=OBSERVE_TICKS-phaseTick;
            if(remaining%20==0)player.sendSystemMessage(Component.literal("A3 "+NAMES[stage]+" | START OM "+((remaining+19)/20)+" s"),true);
            return;
        }
        if(!armed){
            armed=true;
            // Keep each villager AI-paused until its own measured departure tick.
            // This prevents vanilla idle wandering during staggered queue departure.
            log("observation_ended","camera",player.blockPosition().toShortString());
            player.sendSystemMessage(Component.literal("A3 "+NAMES[stage]+" | START NU!"),true);
            return;
        }
        ticks++;
        if(!checkEnvironment()){
            environmentContaminated=true;finishStage("INCONCLUSIVE_ENVIRONMENT");return;
        }
        int arrivedCount=0;
        for(int i=0;i<npcs.size();i++){
            Villager v=npc(npcs.get(i));
            if(v==null){finishStage("INCONCLUSIVE_NPC_MISSING");return;}
            int commandTick=2+i*8; // stagger orders; intentional, logged
            if(ticks==commandTick){
                v.setNoAi(false);v.getNavigation().setCanOpenDoors(true);
                Path path=v.getNavigation().createPath(goals.get(i),1);
                log("route_candidate","npc",Integer.toString(i),"reachable",Boolean.toString(path!=null&&path.canReach()),
                    "nodes",Integer.toString(path==null?0:path.getNodeCount()));
                if(path!=null)for(int n=0;n<Math.min(path.getNodeCount(),128);n++)
                    log("planned_route_node","npc",Integer.toString(i),"index",Integer.toString(n),"pos",path.getNodePos(n).toShortString());
                v.getBrain().setMemory(MemoryModuleType.WALK_TARGET,new WalkTarget(goals.get(i),0.8F,1));
                pathRequests++;
                log("walk_target_requested","npc",Integer.toString(i),"tick",Integer.toString(ticks),
                    "target",goals.get(i).toShortString());
            }
            double delta=Math.hypot(v.getX()-px.get(i),v.getZ()-pz.get(i));
            maximumStep=Math.max(maximumStep,delta);
            if(ticks>commandTick+4 && !arrived.get(i)){
                int s=delta<0.007?stationary.get(i)+1:0;
                stationary.set(i,s);worstStall.set(i,Math.max(worstStall.get(i),s));
            }
            px.set(i,v.getX());pz.set(i,v.getZ());
            double distance=Math.hypot(v.getX()-(goals.get(i).getX()+0.5),v.getZ()-(goals.get(i).getZ()+0.5));
            int streak=(distance<=1.15&&Math.abs(v.getY()-goals.get(i).getY())<=0.35)?arrivalStreak.get(i)+1:0;
            arrivalStreak.set(i,streak);
            if(streak>=2&&!arrived.get(i)){
                arrived.set(i,true);v.setNoAi(true);
                log("npc_arrived","npc",Integer.toString(i),"tick",Integer.toString(ticks),"pos",xyz(v));
            }
            if(arrived.get(i))arrivedCount++;
            Path current=v.getNavigation().getPath();
            log("npc_route_tick","tick",Integer.toString(ticks),"npc",Integer.toString(i),
                "x",fmt(v.getX()),"y",fmt(v.getY()),"z",fmt(v.getZ()),
                "path_node",current==null?"-1":Integer.toString(current.getNextNodeIndex()),
                "on_ground",Boolean.toString(v.onGround()),"arrived",Boolean.toString(arrived.get(i)));
        }
        for(int i=0;i<npcs.size();i++)for(int j=i+1;j<npcs.size();j++){
            Villager a=npc(npcs.get(i)),b=npc(npcs.get(j));
            if(a!=null&&b!=null&&a.getBoundingBox().intersects(b.getBoundingBox())){
                overlapTicks++;
                if(overlapTicks<=8)log("npc_overlap","tick",Integer.toString(ticks),"a",Integer.toString(i),"b",Integer.toString(j),
                    "a_bbox",bbox(a),"b_bbox",bbox(b));
            }
        }
        if(door!=null){
            BlockState state=level.getBlockState(door);
            if(state.is(Blocks.OAK_DOOR)&&state.getValue(DoorBlock.OPEN)){
                if(!everOpen)log("door_opened_observed","tick",Integer.toString(ticks));
                everOpen=true;doorOpenTicks++;
            }
            boolean everyoneBeyond=true;
            for(UUID id:npcs){Villager v=npc(id);everyoneBeyond &= v!=null && v.getX()>door.getX()+1.2;}
            if(everyoneBeyond&&doorAreaEmpty())doorClearTicks++;else doorClearTicks=0;
            if(doorClearTicks>=6&&!closedAfter)closeDoor();
        }
        if(arrivedCount==npcs.size()&&(door==null||closedAfter)){
            String outcome=maximumStep>1.2?"UNEXPECTED_STEP_JUMP":overlapTicks>0?"ARRIVED_WITH_ENTITY_OVERLAP":
                maxStall()>40?"ARRIVED_WITH_LONG_STALL":"PASS";
            finishStage(outcome);return;
        }
        if(ticks>=MAX_TICKS){
            finishStage(stage==1?"NEEDS_PASSING_POLICY":stage==2?"NEEDS_DOOR_QUEUE_POLICY":"NEEDS_TRAFFIC_POLICY");
        }
    }
    private int maxStall(){int r=0;for(int x:worstStall)r=Math.max(r,x);return r;}
    private boolean doorAreaEmpty(){
        AABB b=new AABB(door.getX()-0.05,door.getY(),door.getZ()-0.05,door.getX()+1.05,door.getY()+2,door.getZ()+1.05);
        if(player.getBoundingBox().intersects(b))return false;
        for(UUID id:npcs){Villager v=npc(id);if(v!=null&&v.getBoundingBox().intersects(b))return false;}
        return true;
    }
    private void closeDoor(){
        if(!doorAreaEmpty()){log("door_close_blocked","reason","occupancy");return;}
        BlockState before=level.getBlockState(door);
        if(!before.is(Blocks.OAK_DOOR)){log("door_close_blocked","reason","door_missing");return;}
        boolean wrote=level.setBlockAndUpdate(door,before.setValue(DoorBlock.OPEN,false));
        BlockState lower=level.getBlockState(door), upper=level.getBlockState(door.above());
        closedAfter=wrote&&lower.is(Blocks.OAK_DOOR)&&!lower.getValue(DoorBlock.OPEN)
            && upper.is(Blocks.OAK_DOOR)&&!upper.getValue(DoorBlock.OPEN);
        log("door_close_attempt","committed",Boolean.toString(closedAfter),"tick",Integer.toString(ticks),
            "policy","probe_safety_close_after_all_users_not_a_vanilla_autoclose_guarantee");
    }
    private boolean checkEnvironment(){
        List<LivingEntity> foreign=level.getEntitiesOfClass(LivingEntity.class,area(anchor),
            e->e.isAlive()&&!e.getUUID().equals(player.getUUID())&&!npcs.contains(e.getUUID()));
        if(foreign.isEmpty())return true;
        log("environment_interference","count",Integer.toString(foreign.size()),"type",foreign.getFirst().getType().toString());
        return false;
    }
    private Villager npc(UUID id){Entity e=level.getEntity(id);
        return e instanceof Villager v && v.entityTags().contains("sbta3-m2-"+runId)?v:null;}
    private void finishStage(String outcome){
        if(finished||rest>0)return;
        if(evidenceFailed)outcome="INCONCLUSIVE_EVIDENCE_IO";
        outcomes[stage]=outcome;
        log("stage_metrics","stage",NAMES[stage],"status",outcome,
            "active_ticks",Integer.toString(ticks),"arrivals",Integer.toString(arrived.stream().filter(Boolean::booleanValue).toList().size()),
            "npc_count",Integer.toString(npcs.size()),"worst_stall_ticks",Integer.toString(maxStall()),
            "overlap_ticks",Integer.toString(overlapTicks),"max_horizontal_step",fmt(maximumStep),
            "door_opened",Boolean.toString(everOpen),"door_closed_after",Boolean.toString(closedAfter),
            "door_open_ticks",Integer.toString(doorOpenTicks),"path_requests",Integer.toString(pathRequests),
            "environment_contaminated",Boolean.toString(environmentContaminated));
        log("result","test",NAMES[stage],"status",outcome,"scope","D1_M2_vanilla_traffic_probe_not_production_traffic_controller");
        for(UUID id:npcs){Villager v=npc(id);if(v!=null)v.setNoAi(true);}
        say("A3 "+NAMES[stage]+": "+outcome+". Nasta bana startar automatiskt.");
        rest=REST_TICKS;
    }
    private void cleanup(){
        for(UUID id:npcs){Villager v=npc(id);if(v!=null)v.discard();}
        npcs.clear();
        for(BlockPos p:blocks)if(level.hasChunkAt(p))level.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());
        blocks.clear();
        log("cleanup_owned_fixture","status","done","inventory_modified","false","external_mobs_modified","false");
    }
    private void say(String s){player.sendSystemMessage(Component.literal(s));}
    private static String fmt(double d){return String.format(Locale.ROOT,"%.3f",d);}
    private static String xyz(Entity e){return fmt(e.getX())+","+fmt(e.getY())+","+fmt(e.getZ());}
    private static String bbox(Entity e){AABB a=e.getBoundingBox();return fmt(a.minX)+","+fmt(a.minY)+","+fmt(a.minZ)+".."+fmt(a.maxX)+","+fmt(a.maxY)+","+fmt(a.maxZ);}
    private void log(String event,String...kv){
        StringBuilder sb=new StringBuilder("{\"schema\":2,\"run_id\":\"").append(runId)
            .append("\",\"suite\":\"A3_M2\",\"event\":\"").append(event).append('"')
            .append(",\"time\":\"").append(Instant.now()).append('"');
        for(int i=0;i+1<kv.length;i+=2){String val=kv[i+1].replace("\\","\\\\").replace("\"","\\\"");
            sb.append(",\"").append(kv[i]).append("\":\"").append(val).append('"');}
        sb.append("}\n");
        try{java.nio.file.Path out=java.nio.file.Path.of("sbt-a3-evidence");Files.createDirectories(out);
            Files.writeString(out.resolve("events-"+runId+".jsonl"),sb.toString(),StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,StandardOpenOption.APPEND);
        }catch(IOException e){evidenceFailed=true;player.sendSystemMessage(Component.literal("A3 M2 evidensfel: "+e.getMessage()));}
    }
}
