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
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Locale;
import java.util.UUID;

/**
 * D1 M27-M29: exact-cell reachRange=0 versus v18 reachRange=1 evidence.
 * This is disposable evidence code, NOT production door/Movement/Queue policy.
 * Vanilla PathNavigation supplies all walking; no own pathfinder/teleports.
 */
final class A3DoorArrivalPrecisionSuite {
    private static final int PAUSE_TICKS=100, MAX_ACTIVE_TICKS=350, REST_TICKS=40;
    private static final String[] TESTS={
        "M27_open_exact_cell",
        "M28_dynamic_open_exact_cell",
        "M29_dynamic_open_replan_exact_cell"
    };
    private static final int ORIGIN_X=3, GOAL_X=11, CORRIDOR_Z=6, DOOR_X=7;
    private final ServerPlayer player;
    private final ServerLevel level;
    private final BlockPos anchor;
    private final ArrayList<BlockPos> owned=new ArrayList<>();
    private final String[] results={"NOT_RUN","NOT_RUN","NOT_RUN"};
    private final StringBuilder buffer=new StringBuilder();
    private BlockPos door, goal;
    private UUID npcId;
    private String runId;
    private int stage, pauseTick, activeTick, restTick, lines;
    private int grantTick=-1, readyProbes, replanTick=-1, openTick=-1, arrivedTick=-1;
    private int navigationFinishedTick=-1, shortOfCellTicks=0;
    private String plannedLastNode="none";
    private double minDistanceToGoal=Double.POSITIVE_INFINITY;
    private int foreignTicks, ownedTicks, stillTicks, maxStillTicks, clearTicks, laneViolations;
    private boolean complete, started, enabled, granted, openVerified, crossed, nearSide, inDoorCell,
        farSide, restored, replanAccepted, contaminated, evidenceFailure;
    private double prevX,prevZ,maxStep;

    private A3DoorArrivalPrecisionSuite(ServerPlayer p,BlockPos a){player=p;level=p.level();anchor=a;}
    static A3DoorArrivalPrecisionSuite start(ServerPlayer p){
        ServerLevel l=p.level();BlockPos at=p.blockPosition();
        int[][] offsets={{8,8},{24,8},{-24,8},{8,-24},{36,-8},{-36,-8},{24,-24},{-24,24},{8,36},{-8,-36}};
        for(int[] offset:offsets){
            BlockPos sample=new BlockPos(at.getX()+offset[0],at.getY(),at.getZ()+offset[1]);
            if(!l.hasChunkAt(sample))continue;
            BlockPos surface=l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,sample);
            if(!available(l,surface,p))continue;
            A3DoorArrivalPrecisionSuite suite=new A3DoorArrivalPrecisionSuite(p,surface);
            if(suite.setup())return suite;
            return null;
        }
        p.sendSystemMessage(Component.literal("A3 EXACT: Ingen ledig, laddad superflat-testyta. Inga block andrades."));
        return null;
    }
    boolean finished(){return complete;}
    private static AABB area(BlockPos a){
        return new AABB(a.getX()+1,a.getY(),a.getZ()+2,a.getX()+14,a.getY()+5,a.getZ()+10);
    }
    private static boolean available(ServerLevel l,BlockPos a,ServerPlayer p){
        for(int x=1;x<=13;x++)for(int z=2;z<=9;z++){
            BlockPos b=a.offset(x,0,z);
            if(!l.hasChunkAt(b)||!l.getBlockState(b.below()).isSolid())return false;
            for(int y=0;y<4;y++)if(!l.getBlockState(b.above(y)).isAir())return false;
        }
        return l.getEntitiesOfClass(LivingEntity.class,area(a),
            e->e.isAlive()&&!e.getUUID().equals(p.getUUID())).isEmpty();
    }
    private boolean put(BlockPos p,BlockState state){
        if(!level.hasChunkAt(p)||!level.getBlockState(p).isAir())return false;
        if(!level.setBlockAndUpdate(p,state))return false;
        if(!level.getBlockState(p).equals(state))return false;
        owned.add(p);return true;
    }
    private boolean setup(){
        cleanup();
        runId=UUID.randomUUID().toString();door=anchor.offset(DOOR_X,0,CORRIDOR_Z);
        goal=anchor.offset(GOAL_X,0,CORRIDOR_Z);
        npcId=null;pauseTick=0;activeTick=0;restTick=0;started=false;enabled=false;granted=false;
        grantTick=-1;readyProbes=0;replanTick=-1;openTick=-1;arrivedTick=-1;
        navigationFinishedTick=-1;shortOfCellTicks=0;plannedLastNode="none";
        minDistanceToGoal=Double.POSITIVE_INFINITY;
        foreignTicks=0;ownedTicks=0;stillTicks=0;maxStillTicks=0;clearTicks=0;laneViolations=0;
        openVerified=false;crossed=false;nearSide=false;inDoorCell=false;farSide=false;
        restored=false;replanAccepted=false;contaminated=false;evidenceFailure=false;maxStep=0;
        if(!available(level,anchor,player))return failSetup("area_changed_or_chunk_unloaded");
        if(!put(anchor.offset(2,0,2),Blocks.GOLD_BLOCK.defaultBlockState()))return failSetup("marker_write");
        for(int x=2;x<=12;x++)for(int y=0;y<=2;y++){
            if(!put(anchor.offset(x,y,5),Blocks.STONE_BRICKS.defaultBlockState())||
               !put(anchor.offset(x,y,7),Blocks.STONE_BRICKS.defaultBlockState()))return failSetup("corridor_wall");
        }
        if(!put(door.above(2),Blocks.STONE_BRICKS.defaultBlockState()))return failSetup("door_lintel");
        boolean initiallyOpen=stage==0;
        BlockState lower=Blocks.OAK_DOOR.defaultBlockState()
            .setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER)
            .setValue(DoorBlock.FACING,Direction.EAST).setValue(DoorBlock.OPEN,initiallyOpen);
        if(!put(door,lower)||!put(door.above(),lower.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER)))
            return failSetup("door_setup");
        if(!doorMatches(initiallyOpen))return failSetup("door_halves_not_consistent");
        if(initiallyOpen){openVerified=true;openTick=0;}
        BlockPos spawn=anchor.offset(ORIGIN_X,0,CORRIDOR_Z);
        Villager v=new Villager(EntityTypes.VILLAGER,level);
        v.setPos(spawn.getX()+.5,spawn.getY(),spawn.getZ()+.5);
        v.setCustomName(Component.literal("A3 Exact-Cell Probe"));
        v.setPersistenceRequired();v.addTag("sbta3-m4-"+runId);
        if(!level.addFreshEntity(v))return failSetup("npc_spawn");
        v.setNoAi(true);npcId=v.getUUID();prevX=v.getX();prevZ=v.getZ();
        log("stage_setup","test",TESTS[stage],"origin",anchor.toShortString(),
            "spawn",spawn.toShortString(),"goal",goal.toShortString(),
            "door",door.toShortString(),"door_initially_open",Boolean.toString(initiallyOpen),
            "reach_range","0","goal_cell_required","true",
            "fixture_blocks",Integer.toString(owned.size()),"observer",player.blockPosition().toShortString());
        flush();say(TESTS[stage]+": Banan + NPC klara. Fem sekunder att flyga till observationsplats.");
        return true;
    }
    private boolean failSetup(String why){
        log("setup_refused","reason",why);cleanup();flush();complete=true;
        say("A3 EXACT: Kunde inte skapa testbanan: "+why+". Exportera loggen.");return false;
    }
    private Villager npc(){
        Entity e=npcId==null?null:level.getEntity(npcId);
        return e instanceof Villager v&&v.entityTags().contains("sbta3-m4-"+runId)?v:null;
    }
    private boolean doorMatches(boolean opened){
        BlockState lower=level.getBlockState(door), upper=level.getBlockState(door.above());
        return lower.is(Blocks.OAK_DOOR)&&upper.is(Blocks.OAK_DOOR)&&
            lower.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER&&
            upper.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER&&
            lower.getValue(DoorBlock.OPEN)==opened&&upper.getValue(DoorBlock.OPEN)==opened;
    }
    private boolean changeDoor(boolean open,String cause){
        if(!level.hasChunkAt(door)||!level.hasChunkAt(door.above()))return false;
        BlockState lower=level.getBlockState(door);
        if(!lower.is(Blocks.OAK_DOOR))return false;
        boolean updated=level.setBlockAndUpdate(door,lower.setValue(DoorBlock.OPEN,open));
        boolean correct=updated&&doorMatches(open);
        log("door_state_change","tick",Integer.toString(activeTick),"action",open?"OPEN":"CLOSE",
            "cause",cause,"confirmed_both_halves",Boolean.toString(correct));
        if(open&&correct){openVerified=true;openTick=activeTick;
            player.sendSystemMessage(Component.literal("A3 "+TESTS[stage]+": DORREN OPPNAS NU"),true);
        }
        return correct;
    }
    private double distanceToDoor(Villager v){
        return Math.hypot(v.getX()-(door.getX()+.5),v.getZ()-(door.getZ()+.5));
    }
    private double distanceToGoal(Villager v){
        return Math.hypot(v.getX()-(goal.getX()+.5),v.getZ()-(goal.getZ()+.5));
    }
    private static String fmt(double d){return String.format(Locale.ROOT,"%.3f",d);}
    private static String xyz(Entity e){return fmt(e.getX())+","+fmt(e.getY())+","+fmt(e.getZ());}
    private static String target(Villager v){
        BlockPos b=v.getNavigation().getTargetPos();return b==null?"null":b.toShortString();
    }
    void tick(){
        if(complete)return;
        if(player.level()!=level||!player.isAlive()){
            finishStage("INCONCLUSIVE_OBSERVER_UNAVAILABLE");return;
        }
        if(restTick>0){
            if(--restTick==0){
                stage++;
                if(stage==TESTS.length){
                    cleanup();log("suite_complete","tests",String.join(",",TESTS),
                        "outcomes",String.join(",",results),"already_passed_tests_rerun","false");flush();
                    say("A3 EXACT_ARRIVAL KLAR: "+String.join(" / ",results)+". Exportera en ZIP.");
                    complete=true;
                }else setup();
            }
            return;
        }
        if(++pauseTick<=PAUSE_TICKS){
            int left=PAUSE_TICKS-pauseTick;
            if(left%20==0)player.sendSystemMessage(Component.literal(
                "A3 "+TESTS[stage]+" | START OM "+((left+19)/20)+" s"),true);
            return;
        }
        if(!started){
            started=true;log("observation_finished","camera",player.blockPosition().toShortString());
            player.sendSystemMessage(Component.literal("A3 "+TESTS[stage]+" | START NU!"),true);return;
        }
        activeTick++;
        if(!availableTraffic()){
            contaminated=true;finishStage("INCONCLUSIVE_MOB_INTERFERENCE");return;
        }
        Villager v=npc();if(v==null){finishStage("INCONCLUSIVE_NPC_MISSING");return;}
        if(!enabled){v.setNoAi(false);enabled=true;log("npc_ai_enabled","tick",Integer.toString(activeTick));}
        if(!granted&&activeTick%4==0){
            readyProbes++;
            v.getNavigation().setCanOpenDoors(true);
            Path candidate=v.getNavigation().createPath(goal,0);
            boolean ready=v.onGround()&&candidate!=null&&candidate.canReach();
            log("path_ready_probe","tick",Integer.toString(activeTick),
                "grounded",Boolean.toString(v.onGround()),"reachable",Boolean.toString(ready),
                "nodes",Integer.toString(candidate==null?0:candidate.getNodeCount()));
            if(ready){
                boolean ok=v.getNavigation().moveTo(candidate,.8);
                if(!ok){finishStage("READY_PATH_REJECTED");return;}
                granted=true;grantTick=activeTick;
                plannedLastNode=candidate.getNodeCount()>0?
                    candidate.getNodePos(candidate.getNodeCount()-1).toShortString():"none";
                log("planned_endpoint","tick",Integer.toString(activeTick),
                    "path_last_node",plannedLastNode,"goal",goal.toShortString(),
                    "reach_range","0","nodes",Integer.toString(candidate.getNodeCount()));
                log("route_granted","tick",Integer.toString(activeTick),"goal",goal.toShortString(),
                    "actual",target(v),"nodes",Integer.toString(candidate.getNodeCount()));
                for(int i=0;i<candidate.getNodeCount();i++)log("planned_path_node",
                    "tick",Integer.toString(activeTick),"index",Integer.toString(i),
                    "node",candidate.getNodePos(i).toShortString());
            }
        }
        if(!granted&&readyProbes>=20){
            finishStage("NO_COMPLETE_PATH_WITH_INITIAL_DOOR_STATE");return;
        }
        double step=Math.hypot(v.getX()-prevX,v.getZ()-prevZ);
        maxStep=Math.max(maxStep,step);
        if(granted&&openTick<0){
            // Same opening condition for M28 and M29. One-time intervention, never every tick.
            // The deadline is a diagnostic fallback, not a teleport or movement command.
            double dist=distanceToDoor(v);
            boolean approached=activeTick>=grantTick+6&&dist<=2.35&&v.getX()<door.getX()+.5;
            boolean deadline=activeTick>=grantTick+22;
            if(approached||deadline){
                log("door_open_trigger","tick",Integer.toString(activeTick),
                    "reason",approached?"NEAR_SIDE_APPROACH":"BOUNDED_OPEN_DEADLINE",
                    "moving_this_tick",Boolean.toString(step>.02),
                    "npc_pos",xyz(v),"distance_to_door",fmt(dist),
                    "target_before_open",target(v));
                if(!changeDoor(true,"test_access_when_approaching")){
                    finishStage("INCONCLUSIVE_DOOR_OPEN_WRITE_FAILED");return;
                }
                if(stage==2){
                    Path next=v.getNavigation().createPath(goal,0);
                    boolean canReach=next!=null&&next.canReach();
                    replanAccepted=canReach&&v.getNavigation().moveTo(next,.8);
                    replanTick=activeTick;
                    log("single_explicit_replan","tick",Integer.toString(activeTick),
                        "reachable",Boolean.toString(canReach),
                        "accepted",Boolean.toString(replanAccepted),
                        "nodes",Integer.toString(next==null?0:next.getNodeCount()),
                        "reach_range","0",
                        "replan_last_node",next!=null&&next.getNodeCount()>0?
                            next.getNodePos(next.getNodeCount()-1).toShortString():"none",
                        "target_after",target(v));
                    if(!replanAccepted){finishStage("REPLAN_REJECTED_AFTER_OPEN");return;}
                    if(next!=null)for(int i=0;i<next.getNodeCount();i++)log("replanned_path_node",
                        "tick",Integer.toString(activeTick),"index",Integer.toString(i),
                        "node",next.getNodePos(i).toShortString());
                }
            }
        }
        Path active=v.getNavigation().getPath();String actual=target(v);
        if(granted){
            minDistanceToGoal=Math.min(minDistanceToGoal,distanceToGoal(v));
            if(navigationFinishedTick<0&&v.getNavigation().isDone()){
                navigationFinishedTick=activeTick;
                log("navigation_finished","tick",Integer.toString(activeTick),
                    "pos",xyz(v),"goal",goal.toShortString(),
                    "distance_to_goal_center",fmt(distanceToGoal(v)),
                    "in_exact_goal_cell",Boolean.toString(v.blockPosition().equals(goal)),
                    "path_last_node",plannedLastNode,
                    "door_crossed",Boolean.toString(crossed));
            }
        }
        boolean owns=granted&&actual.equals(goal.toShortString())&&active!=null&&!v.getNavigation().isDone();
        if(granted){
            if(owns)ownedTicks++;
            else if(activeTick>grantTick+2&&distanceToGoal(v)>1.1&&
                !actual.equals(goal.toShortString()))foreignTicks++;
            if(activeTick>grantTick+5){
                stillTicks=step<.007?stillTicks+1:0;
                maxStillTicks=Math.max(maxStillTicks,stillTicks);
            }
            if(Math.abs(v.getZ()-(door.getZ()+.5))>.55)laneViolations++;
            // Three separate, physical passage observations in the correct corridor.
            double laneDist=Math.abs(v.getZ()-(door.getZ()+.5));
            if(laneDist<.50&&v.getY()>=door.getY()-.15&&v.getY()<=door.getY()+.35){
                if(v.getX()<door.getX()-.05)nearSide=true;
                if(doorMatches(true)&&Math.abs(v.getX()-(door.getX()+.5))<=.42&&
                    v.getBoundingBox().intersects(new AABB(door.getX(),door.getY(),door.getZ(),
                        door.getX()+1,door.getY()+2,door.getZ()+1))){
                    if(!inDoorCell)log("npc_entered_door_volume","tick",Integer.toString(activeTick),
                        "pos",xyz(v),"open",Boolean.toString(doorMatches(true)));
                    inDoorCell=true;
                }
                if(v.getX()>door.getX()+1.05)farSide=true;
            }
            if(!crossed&&nearSide&&inDoorCell&&farSide&&openVerified){
                crossed=true;
                log("door_physically_crossed","tick",Integer.toString(activeTick),
                    "pos",xyz(v),"door_open",Boolean.toString(doorMatches(true)));
            }
            if(crossed&&arrivedTick<0&&v.blockPosition().equals(goal)&&
                distanceToGoal(v)<=.55&&Math.abs(v.getY()-goal.getY())<=.35){
                arrivedTick=activeTick;v.setNoAi(true);
                log("arrival_verified","tick",Integer.toString(activeTick),"pos",xyz(v),
                    "crossed_door",Boolean.toString(crossed),"in_exact_goal_cell","true",
                    "goal_center_distance",fmt(distanceToGoal(v)),
                    "owned_ticks",Integer.toString(ownedTicks),
                    "foreign_ticks",Integer.toString(foreignTicks));
            }
        }
        prevX=v.getX();prevZ=v.getZ();
        log("npc_tick","tick",Integer.toString(activeTick),"pos",xyz(v),
            "actual_target",actual,"goal",goal.toShortString(),
            "path_index",Integer.toString(active==null?-1:active.getNextNodeIndex()),
            "path_done",Boolean.toString(v.getNavigation().isDone()),
            "brain_walk_target",Boolean.toString(v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent()),
            "door_open",Boolean.toString(doorMatches(true)),"owner",Boolean.toString(owns),
            "on_ground",Boolean.toString(v.onGround()),"crossed",Boolean.toString(crossed),
            "goal_center_distance",fmt(distanceToGoal(v)),
            "in_exact_goal_cell",Boolean.toString(v.blockPosition().equals(goal)));
        if(arrivedTick>=0){
            AABB doorBox=new AABB(door.getX()-.05,door.getY(),door.getZ()-.05,
                door.getX()+1.05,door.getY()+2.05,door.getZ()+1.05);
            if(!v.getBoundingBox().intersects(doorBox)&&!player.getBoundingBox().intersects(doorBox))
                clearTicks++;else clearTicks=0;
            if(clearTicks>=6&&!restored){
                restored=changeDoor(false,"test_access_passage_complete_and_clear");
                if(!restored){finishStage("DOOR_CLOSE_VERIFICATION_FAILED");return;}
                log("door_restore_verified","tick",Integer.toString(activeTick),
                    "safe_clear_ticks",Integer.toString(clearTicks),"both_halves_closed","true");
            }
            if(restored){finishStage(finalStatus());return;}
        }
        if(granted&&crossed&&arrivedTick<0&&navigationFinishedTick>=0){
            shortOfCellTicks++;
            if(shortOfCellTicks>=24){
                log("terminal_short_of_goal_cell","tick",Integer.toString(activeTick),
                    "nav_finished_tick",Integer.toString(navigationFinishedTick),
                    "pos",xyz(v),"distance_to_center",fmt(distanceToGoal(v)),
                    "last_path_node",plannedLastNode);
                finishStage("PATH_FINISHED_SHORT_OF_EXACT_CELL");return;
            }
        }
        if(activeTick>=MAX_ACTIVE_TICKS)finishStage("TIMEOUT_OR_NO_EXACT_CELL_ARRIVAL");
    }
    private String finalStatus(){
        if(!granted||!crossed||arrivedTick<0||!restored)return "MISSING_PHYSICAL_PASSAGE_PROOF";
        if(stage==2&&!replanAccepted)return "REPLAN_NOT_ACCEPTED";
        if(stage>0&&openTick<0)return "TEST_DOOR_NEVER_OPENED";
        if(foreignTicks>10)return "ARRIVED_WITH_COMPETING_BRAIN_GOAL";
        if(laneViolations>0)return "ARRIVED_OUTSIDE_CORRIDOR";
        if(maxStillTicks>40)return "ARRIVED_WITH_LONG_STALL";
        if(maxStep>1.2)return "UNEXPECTED_LARGE_STEP";
        return stage==0?"PASS_ALREADY_OPEN_BASELINE":stage==1?
            "PASS_OPEN_DURING_TRAVEL":"PASS_OPEN_PLUS_SINGLE_REPLAN";
    }
    private boolean availableTraffic(){
        return level.getEntitiesOfClass(LivingEntity.class,area(anchor),
            e->e.isAlive()&&!e.getUUID().equals(player.getUUID())&&!e.getUUID().equals(npcId)).isEmpty();
    }
    private void finishStage(String status){
        if(complete||restTick>0)return;
        if(evidenceFailure)status="INCONCLUSIVE_EVIDENCE_IO";
        results[stage]=status;
        log("stage_metrics","test",TESTS[stage],"status",status,
            "ticks",Integer.toString(activeTick),"route_granted",Boolean.toString(granted),
            "grant_tick",Integer.toString(grantTick),"ready_probes",Integer.toString(readyProbes),
            "opened_tick",Integer.toString(openTick),"replan_tick",Integer.toString(replanTick),
            "replan_accepted",Boolean.toString(replanAccepted),"door_crossed",Boolean.toString(crossed),
            "near_side",Boolean.toString(nearSide),"intersected_door_cell",Boolean.toString(inDoorCell),
            "far_side",Boolean.toString(farSide),"arrival_tick",Integer.toString(arrivedTick),
            "door_restored",Boolean.toString(restored),"navigation_finished_tick",Integer.toString(navigationFinishedTick),
            "path_last_node",plannedLastNode,"reach_range","0",
            "goal_center_min_distance",fmt(minDistanceToGoal),
            "exact_goal_cell_reached",Boolean.toString(arrivedTick>=0),
            "owned_ticks",Integer.toString(ownedTicks),
            "foreign_ticks",Integer.toString(foreignTicks),"max_stall_ticks",Integer.toString(maxStillTicks),
            "lane_outlier_ticks",Integer.toString(laneViolations),"max_step",fmt(maxStep),
            "mob_contamination",Boolean.toString(contaminated));
        log("result","test",TESTS[stage],"status",status,
            "scope","D1_exact_cell_navigation_not_full_trip_or_lift_acceptance");flush();
        Villager v=npc();if(v!=null)v.setNoAi(true);
        say("A3 "+TESTS[stage]+": "+status+". Nasta prov automatiskt.");restTick=REST_TICKS;
    }
    private void cleanup(){
        Villager v=npc();if(v!=null)v.discard();npcId=null;
        int removed=0,alreadyAir=0,skipped=0;
        for(BlockPos p:owned){
            if(!level.hasChunkAt(p)){skipped++;continue;}
            BlockState s=level.getBlockState(p);
            if(s.isAir()){alreadyAir++;continue;}
            if(s.is(Blocks.GOLD_BLOCK)||s.is(Blocks.STONE_BRICKS)||s.is(Blocks.OAK_DOOR)){
                level.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());removed++;
            }else skipped++;
        }
        owned.clear();log("fixture_cleanup","removed",Integer.toString(removed),
            "already_air",Integer.toString(alreadyAir),
            "not_ours_or_unloaded",Integer.toString(skipped));flush();
    }
    private void say(String s){player.sendSystemMessage(Component.literal(s));}
    private void log(String name,String...fields){
        if(runId==null)return;
        StringBuilder out=new StringBuilder("{\"schema\":8,\"suite\":\"A3_M27_M29_ARRIVAL_PRECISION\",\"run_id\":\"")
            .append(runId).append("\",\"event\":\"").append(name)
            .append("\",\"time\":\"").append(Instant.now()).append('"');
        for(int i=0;i+1<fields.length;i+=2){
            out.append(",\"").append(fields[i]).append("\":\"").append(fields[i+1]
                .replace("\\","\\\\").replace("\"","\\\"")).append('"');
        }
        buffer.append(out).append("}\n");lines++;
        if(lines>=128||name.equals("result")||name.equals("suite_complete")||name.equals("setup_refused"))flush();
    }
    private void flush(){
        if(lines==0)return;
        try{
            java.nio.file.Path dir=java.nio.file.Path.of("sbt-a3-evidence");Files.createDirectories(dir);
            Files.writeString(dir.resolve("events-"+runId+".jsonl"),buffer.toString(),
                StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.APPEND);
            buffer.setLength(0);lines=0;
        }catch(IOException e){evidenceFailure=true;say("A3 EXACT: Evidensloggfel: "+e.getMessage());}
    }
}
