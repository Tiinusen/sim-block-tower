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
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * D1 M20-M23 disposable diagnostics. NOT a production movement/queue controller.
 * Reuses the empirically accepted M17 precondition (grounded + reachable path).
 * No custom pathfinder, collision bypass, teleport, or periodic target spam.
 */
final class A3RouteIntegrationSuite {
    private static final int PAUSE=100, MAX_ACTIVE=500, REST=40;
    private static final String[] NAMES={
        "M20_forced_route_interrupt_recovery",
        "M21_ready_single_closed_door",
        "M22_ready_two_lane_simultaneous",
        "M23_ready_four_serial_door"};
    private final ServerPlayer observer;
    private final ServerLevel level;
    private final BlockPos anchor;
    private final ArrayList<BlockPos> owned=new ArrayList<>();
    private final ArrayList<UUID> ids=new ArrayList<>();
    private final ArrayList<BlockPos> goals=new ArrayList<>();
    private final ArrayList<Integer> grants=new ArrayList<>(), readiness=new ArrayList<>();
    private final ArrayList<Integer> arrivals=new ArrayList<>(), stall=new ArrayList<>(), maxStall=new ArrayList<>();
    private final ArrayList<Integer> ownedTicks=new ArrayList<>(), foreignTicks=new ArrayList<>();
    private final ArrayList<Double> prevX=new ArrayList<>(), prevZ=new ArrayList<>();
    private final ArrayList<Boolean> accepted=new ArrayList<>(), finishedNpc=new ArrayList<>(), activated=new ArrayList<>();
    private final String[] outcomes={"NOT_RUN","NOT_RUN","NOT_RUN","NOT_RUN"};
    private final StringBuilder buffered=new StringBuilder();
    private String runId;
    private BlockPos door;
    private int stage, pauseTick, activeTick, restTick, bufferedLines;
    private int forcedTick=-1, recoveryTick=-1, pathAttempts, overlapTicks, doorClearTicks;
    private boolean complete, started, contaminated, evidenceFailed, forceTriggered, recoveryAccepted;
    private boolean doorOpened, doorPassed, doorRestored, testDoorOpened;
    private double maxStep;

    private A3RouteIntegrationSuite(ServerPlayer p,BlockPos site){observer=p;level=p.level();anchor=site;}
    static A3RouteIntegrationSuite start(ServerPlayer p){
        ServerLevel l=p.level();BlockPos at=p.blockPosition();
        int[][] offsets={{8,8},{24,8},{-24,8},{8,-24},{36,-8},{-36,-8},{24,-24},{-24,24},{8,36},{-8,-36}};
        for(int[] v:offsets){
            BlockPos sample=new BlockPos(at.getX()+v[0],at.getY(),at.getZ()+v[1]);
            if(!l.hasChunkAt(sample))continue;
            BlockPos site=l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,sample);
            if(!available(l,site,p))continue;
            A3RouteIntegrationSuite s=new A3RouteIntegrationSuite(p,site);
            if(!s.setup())return null;
            s.say("A3 M3c: nya M20-M23. Redan verifierade tester omkörs inte.");
            return s;
        }
        p.sendSystemMessage(Component.literal("A3 M3c: Ingen ledig laddad markyta. Testvarlden oforandrad."));
        return null;
    }
    boolean finished(){return complete;}
    private static AABB area(BlockPos a){
        return new AABB(a.getX()+1,a.getY(),a.getZ()+2,a.getX()+14,a.getY()+5,a.getZ()+10);
    }
    private static boolean available(ServerLevel l,BlockPos a,ServerPlayer observer){
        for(int x=1;x<=13;x++)for(int z=2;z<=9;z++){
            BlockPos b=a.offset(x,0,z);
            if(!l.hasChunkAt(b)||!l.getBlockState(b.below()).isSolid())return false;
            for(int y=0;y<4;y++)if(!l.getBlockState(b.above(y)).isAir())return false;
        }
        return l.getEntitiesOfClass(LivingEntity.class,area(a),
            e->e.isAlive()&&!e.getUUID().equals(observer.getUUID())).isEmpty();
    }
    private boolean put(BlockPos p,BlockState s){
        if(!level.hasChunkAt(p)||!level.getBlockState(p).isAir())return false;
        if(!level.setBlockAndUpdate(p,s))return false;
        owned.add(p);
        return level.getBlockState(p).equals(s);
    }
    private boolean wall(int x,int z){
        for(int y=0;y<=2;y++)if(!put(anchor.offset(x,y,z),Blocks.STONE_BRICKS.defaultBlockState()))return false;
        return true;
    }
    private boolean installDoor(){
        door=anchor.offset(7,0,6);
        BlockState lower=Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.EAST)
            .setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER).setValue(DoorBlock.OPEN,false);
        if(!put(door,lower))return false;
        return put(door.above(),lower.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
    }
    private boolean setup(){
        if(!ids.isEmpty()||!owned.isEmpty())cleanup();
        runId=UUID.randomUUID().toString();pauseTick=0;activeTick=0;restTick=0;started=false;
        forcedTick=-1;recoveryTick=-1;pathAttempts=0;overlapTicks=0;doorClearTicks=0;
        contaminated=false;evidenceFailed=false;forceTriggered=false;recoveryAccepted=false;
        door=null;doorOpened=false;doorPassed=false;doorRestored=false;testDoorOpened=false;maxStep=0;
        ids.clear();goals.clear();grants.clear();readiness.clear();arrivals.clear();stall.clear();maxStall.clear();
        ownedTicks.clear();foreignTicks.clear();prevX.clear();prevZ.clear();accepted.clear();finishedNpc.clear();activated.clear();
        if(!available(level,anchor,observer))return failedSetup("fixture_area_changed_or_unloaded");
        if(!put(anchor.offset(2,0,2),Blocks.GOLD_BLOCK.defaultBlockState()))return failedSetup("marker_write");
        if(stage==1||stage==2||stage==3){
            int north=5,south=stage==2?8:7;
            for(int x=2;x<=12;x++){
                if(!wall(x,north)||!wall(x,south))return failedSetup("corridor_walls");
            }
            if(stage==1||stage==3){
                // A physical closed-door barrier spanning the entire 1-wide corridor.
                for(int y=0;y<=2;y++){
                    if(y<=1)continue; // door itself occupies y=0,1
                    if(!put(anchor.offset(7,y,6),Blocks.STONE_BRICKS.defaultBlockState()))return failedSetup("door_lintel");
                }
                if(!installDoor())return failedSetup("door_fixture");
            }
        }
        if(stage==0){
            if(!spawn(3,6,11,6))return failedSetup("npc_m20");
        }else if(stage==1){
            if(!spawn(3,6,11,6))return failedSetup("npc_m21");
        }else if(stage==2){
            if(!spawn(3,6,11,6)||!spawn(11,7,3,7))return failedSetup("npc_m22");
        }else{
            // Deliberately separate start cells; only the front NPC initially moves.
            if(!spawn(6,6,11,6)||!spawn(5,6,11,6)||!spawn(4,6,11,6)||!spawn(3,6,11,6))
                return failedSetup("npc_m23");
        }
        log("stage_setup","test",NAMES[stage],"origin",anchor.toShortString(),
            "npc_count",Integer.toString(ids.size()),"fixture_blocks",Integer.toString(owned.size()),
            "pause_ticks",Integer.toString(PAUSE),"observer",observer.blockPosition().toShortString());
        flush();say("A3 "+NAMES[stage]+": NPC + bana klar. 5 sekunder for kameran.");return true;
    }
    private boolean failedSetup(String reason){
        log("setup_refused","reason",reason);cleanup();flush();complete=true;
        say("A3 M3c: Fixtureskapande avbrutet ("+reason+"). Exportera logg.");return false;
    }
    private boolean spawn(int sx,int sz,int gx,int gz){
        BlockPos s=anchor.offset(sx,0,sz),g=anchor.offset(gx,0,gz);
        if(!level.getBlockState(s).isAir()||!level.getBlockState(s.above()).isAir()||
            !level.getBlockState(s.below()).isSolid())return false;
        Villager v=new Villager(EntityTypes.VILLAGER,level);
        v.setPos(s.getX()+.5,s.getY(),s.getZ()+.5);
        v.setCustomName(Component.literal("A3 M3c NPC "+ids.size()));
        v.setPersistenceRequired();v.addTag("sbta3-m3c-"+runId);
        if(!level.addFreshEntity(v))return false;
        v.setNoAi(true);ids.add(v.getUUID());goals.add(g);grants.add(-1);readiness.add(0);
        arrivals.add(0);stall.add(0);maxStall.add(0);ownedTicks.add(0);foreignTicks.add(0);
        prevX.add(v.getX());prevZ.add(v.getZ());accepted.add(false);finishedNpc.add(false);activated.add(false);
        log("npc_spawn","index",Integer.toString(ids.size()-1),"uuid",v.getUUID().toString(),
            "start",s.toShortString(),"goal",g.toShortString());
        return true;
    }
    private Villager npc(int i){
        Entity e=level.getEntity(ids.get(i));
        return e instanceof Villager v&&v.entityTags().contains("sbta3-m3c-"+runId)?v:null;
    }
    void tick(){
        if(complete)return;
        if(observer.level()!=level||!observer.isAlive()){
            finishStage("INCONCLUSIVE_OBSERVER_UNAVAILABLE");return;
        }
        if(restTick>0){
            if(--restTick==0){
                stage++;
                if(stage==NAMES.length){
                    cleanup();log("suite_complete","tests",String.join(",",NAMES),
                        "outcomes",String.join(",",outcomes),"all_stages_reported","true",
                        "production_policy_selected","false");flush();
                    say("A3 ROUTE_INTEGRATION KLAR: "+String.join(" / ",outcomes)+". Exportera EN ZIP.");
                    complete=true;
                }else setup();
            }
            return;
        }
        if(++pauseTick<=PAUSE){
            int left=PAUSE-pauseTick;
            if(left%20==0)observer.sendSystemMessage(Component.literal(
                "A3 "+NAMES[stage]+" | START OM "+((left+19)/20)+" s"),true);
            return;
        }
        if(!started){started=true;log("observation_ended","camera",observer.blockPosition().toShortString());
            observer.sendSystemMessage(Component.literal("A3 "+NAMES[stage]+" | START NU!"),true);return;
        }
        activeTick++;
        if(!environmentClean()){
            contaminated=true;finishStage("INCONCLUSIVE_ENVIRONMENT");return;
        }
        // Controlled-open door only in the SERIAL traffic experiment. M21 tests vanilla opening.
        if(stage==3&&!testDoorOpened){
            BlockState d=level.getBlockState(door);
            if(!d.is(Blocks.OAK_DOOR)||!level.setBlockAndUpdate(door,d.setValue(DoorBlock.OPEN,true))){
                finishStage("INCONCLUSIVE_DOOR_OPEN_FAILED");return;
            }
            testDoorOpened=true;doorOpened=true;
            log("test_door_open","tick",Integer.toString(activeTick),"owner","test_access_policy");
        }
        // Start the intended travelers; leave the queue intentionally stationary until its turn.
        for(int i=0;i<ids.size();i++){
            if(grants.get(i)<0){
                boolean eligible=stage!=3||i==0||finishedNpc.get(i-1);
                if(!eligible)continue;
                Villager v=npc(i);
                if(v==null){finishStage("INCONCLUSIVE_NPC_MISSING");return;}
                if(!activated.get(i)){
                    v.setNoAi(false);activated.set(i,true);
                    log("npc_ai_enabled","npc",Integer.toString(i),"tick",Integer.toString(activeTick));
                }
                if(activeTick%4==0){
                    readiness.set(i,readiness.get(i)+1);
                    // Set door capability *before* the readiness probe; otherwise a closed
                    // door can make readiness permanently false without ever testing opening.
                    v.getNavigation().setCanOpenDoors(true);
                    Path c=v.getNavigation().createPath(goals.get(i),1);
                    boolean ready=v.onGround()&&c!=null&&c.canReach();
                    log("path_readiness_probe","npc",Integer.toString(i),"tick",Integer.toString(activeTick),
                        "grounded",Boolean.toString(v.onGround()),"nodes",Integer.toString(c==null?0:c.getNodeCount()),
                        "reachable",Boolean.toString(c!=null&&c.canReach()));
                    if(ready){
                        v.getNavigation().setCanOpenDoors(true);
                        c=v.getNavigation().createPath(goals.get(i),1);
                        boolean ok=c!=null&&c.canReach()&&v.getNavigation().moveTo(c,.8);
                        accepted.set(i,ok);grants.set(i,activeTick);pathAttempts++;
                        log("direct_goal_grant","npc",Integer.toString(i),"tick",Integer.toString(activeTick),
                            "accepted",Boolean.toString(ok),"goal",goals.get(i).toShortString(),
                            "actual",target(v),"nodes",Integer.toString(c==null?0:c.getNodeCount()));
                        if(!ok){finishStage("READY_BUT_MOVE_REJECTED_NPC_"+i);return;}
                        if(c!=null)for(int j=0;j<Math.min(100,c.getNodeCount());j++)
                            log("planned_path_node","npc",Integer.toString(i),"node",Integer.toString(j),
                                "pos",c.getNodePos(j).toShortString());
                    }
                }
            }
        }
        if(stage==0&&grants.get(0)>0&&!forceTriggered){
            Villager v=npc(0);
            if(v!=null&&activeTick>=grants.get(0)+8&&
                distance(v,goals.get(0))>2.5&&target(v).equals(goals.get(0).toShortString())){
                // TEST ONLY: inject a real navigation interruption, no entity teleport.
                v.getNavigation().stop();forceTriggered=true;forcedTick=activeTick;
                log("injected_navigation_stop","tick",Integer.toString(activeTick),
                    "distance_to_goal",fmt(distance(v,goals.get(0))),"new_target",target(v));
            }
        }
        if(stage==0&&forceTriggered&&recoveryTick<0&&activeTick>=forcedTick+8){
            Villager v=npc(0);
            if(v==null){finishStage("INCONCLUSIVE_NPC_MISSING");return;}
            Path c=v.getNavigation().createPath(goals.get(0),1);
            boolean ready=v.onGround()&&c!=null&&c.canReach();
            recoveryAccepted=ready&&v.getNavigation().moveTo(c,.8);
            recoveryTick=activeTick;pathAttempts++;
            log("bounded_recovery_attempt","tick",Integer.toString(activeTick),
                "path_reachable",Boolean.toString(ready),"accepted",Boolean.toString(recoveryAccepted),
                "nav_target",target(v),"nodes",Integer.toString(c==null?0:c.getNodeCount()));
        }
        int done=0;
        for(int i=0;i<ids.size();i++){
            Villager v=npc(i);
            if(v==null){
                // Previously arrived M23 travelers have been removed from the finished queue.
                if(stage==3&&finishedNpc.get(i)){done++;continue;}
                finishStage("INCONCLUSIVE_NPC_MISSING");return;
            }
            Path path=v.getNavigation().getPath();String actual=target(v);
            boolean owner=actual.equals(goals.get(i).toShortString())&&path!=null&&!v.getNavigation().isDone();
            if(grants.get(i)>=0&&!finishedNpc.get(i)){
                if(owner)ownedTicks.set(i,ownedTicks.get(i)+1);
                else if(activeTick>grants.get(i)+2&&!actual.equals(goals.get(i).toShortString()))
                    foreignTicks.set(i,foreignTicks.get(i)+1);
                double step=Math.hypot(v.getX()-prevX.get(i),v.getZ()-prevZ.get(i));
                maxStep=Math.max(maxStep,step);
                if(activeTick>grants.get(i)+5){
                    int current=step<.007?stall.get(i)+1:0;
                    stall.set(i,current);maxStall.set(i,Math.max(maxStall.get(i),current));
                }
                int streak=distance(v,goals.get(i))<=1.05&&
                    Math.abs(v.getY()-goals.get(i).getY())<=.35?arrivals.get(i)+1:0;
                arrivals.set(i,streak);
                if(streak>=2){
                    finishedNpc.set(i,true);log("npc_arrived","npc",Integer.toString(i),
                        "tick",Integer.toString(activeTick),"pos",xyz(v),"owned_ticks",Integer.toString(ownedTicks.get(i)),
                        "foreign_ticks",Integer.toString(foreignTicks.get(i)));
                    v.setNoAi(true);
                    if(stage==3){
                        v.discard(); // Clean up *after* verified physical exit, free terminal cell for next person.
                        log("queue_npc_released_from_fixture","npc",Integer.toString(i),
                            "reason","arrived_and_physically_exited_door_corridor");
                    }
                }
            }
            prevX.set(i,v.getX());prevZ.set(i,v.getZ());
            log("npc_route_tick","npc",Integer.toString(i),"tick",Integer.toString(activeTick),
                "pos",xyz(v),"released",Boolean.toString(grants.get(i)>=0),
                "nav_target",actual,"path_node",path==null?"-1":Integer.toString(path.getNextNodeIndex()),
                "brain_walk_target",Boolean.toString(v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent()),
                "grounded",Boolean.toString(v.onGround()),"owner",Boolean.toString(owner));
            if(finishedNpc.get(i))done++;
        }
        for(int i=0;i<ids.size();i++)for(int j=i+1;j<ids.size();j++){
            Villager a=npc(i),b=npc(j);
            if(a!=null&&b!=null&&a.getBoundingBox().intersects(b.getBoundingBox())){
                overlapTicks++;
                if(overlapTicks<=15)log("npc_overlap","tick",Integer.toString(activeTick),
                    "a",Integer.toString(i),"b",Integer.toString(j));
            }
        }
        if(door!=null){
            BlockState state=level.getBlockState(door);
            if(state.is(Blocks.OAK_DOOR)&&state.getValue(DoorBlock.OPEN)){
                if(!doorOpened)log("door_open_observed","tick",Integer.toString(activeTick));
                doorOpened=true;
            }
            // Must physically cross the door, not merely approach it.
            for(int i=0;i<ids.size();i++){
                Villager v=npc(i);
                if(v!=null&&v.getX()>door.getX()+1.0&&grants.get(i)>=0)doorPassed=true;
            }
            if(done==ids.size()){
                if(doorClear())doorClearTicks++;else doorClearTicks=0;
                if(doorClearTicks>=6&&!doorRestored)closeDoor();
            }
        }
        if(done==ids.size()&&(door==null||doorRestored)){
            finishStage(resultForDone());return;
        }
        if(activeTick>=MAX_ACTIVE)finishStage("TIMEOUT_"+NAMES[stage]);
        else if(activeTick>80){
            for(int i=0;i<ids.size();i++)if(grants.get(i)<0&&readiness.get(i)>16){
                finishStage("NO_COMPLETE_PATH_FOR_NPC_"+i);return;
            }
        }
    }
    private String resultForDone(){
        if(stage==0){
            if(!forceTriggered)return "ARRIVED_WITHOUT_FORCED_INTERRUPTION";
            if(!recoveryAccepted)return "ARRIVED_WITHOUT_ACCEPTED_RECOVERY";
        }
        if(door!=null&&!doorOpened)return "ARRIVED_WITHOUT_DOOR_OPEN_PROOF";
        if(door!=null&&!doorPassed)return "ARRIVED_WITHOUT_DOOR_CROSSING_PROOF";
        for(int i=0;i<ids.size();i++){
            if(!accepted.get(i)||ownedTicks.get(i)<5)return "ARRIVED_WITHOUT_OWNED_PATH_NPC_"+i;
            if(foreignTicks.get(i)>5)return "ARRIVED_WITH_FOREIGN_GOAL_NPC_"+i;
            if(maxStall.get(i)>40)return "ARRIVED_WITH_LONG_STALL_NPC_"+i;
        }
        if(maxStep>1.2)return "UNEXPECTED_POSITION_STEP";
        if(overlapTicks>0)return "ARRIVED_WITH_ENTITY_OVERLAP";
        return stage==0?"PASS_FORCED_STOP_RECOVERED":
            stage==1?"PASS_READY_DOOR":stage==2?"PASS_TWO_LANE":"PASS_FOUR_SERIAL_DOOR";
    }
    private boolean environmentClean(){
        return level.getEntitiesOfClass(LivingEntity.class,area(anchor),
            e->e.isAlive()&&!e.getUUID().equals(observer.getUUID())&&!ids.contains(e.getUUID())).isEmpty();
    }
    private boolean doorClear(){
        if(door==null)return true;
        AABB a=new AABB(door.getX()-.05,door.getY(),door.getZ()-.05,
            door.getX()+1.05,door.getY()+2.1,door.getZ()+1.05);
        if(observer.getBoundingBox().intersects(a))return false;
        for(int i=0;i<ids.size();i++){
            Villager v=npc(i);if(v!=null&&v.getBoundingBox().intersects(a))return false;
        }
        return true;
    }
    private void closeDoor(){
        BlockState d=level.getBlockState(door);
        if(!d.is(Blocks.OAK_DOOR)||!doorClear())return;
        boolean wrote=level.setBlockAndUpdate(door,d.setValue(DoorBlock.OPEN,false));
        BlockState lower=level.getBlockState(door),upper=level.getBlockState(door.above());
        doorRestored=wrote&&lower.is(Blocks.OAK_DOOR)&&upper.is(Blocks.OAK_DOOR)
            &&!lower.getValue(DoorBlock.OPEN)&&!upper.getValue(DoorBlock.OPEN);
        log("door_close_verified","tick",Integer.toString(activeTick),"success",Boolean.toString(doorRestored),
            "owner","test_access_lifecycle_not_vanilla_autoclose");
    }
    private void finishStage(String status){
        if(complete||restTick>0)return;
        if(evidenceFailed)status="INCONCLUSIVE_EVIDENCE_IO";
        outcomes[stage]=status;
        log("stage_metrics","test",NAMES[stage],"status",status,
            "active_ticks",Integer.toString(activeTick),"npc_count",Integer.toString(ids.size()),
            "attempts",Integer.toString(pathAttempts),"forced_stop",Boolean.toString(forceTriggered),
            "forced_tick",Integer.toString(forcedTick),"recovery_tick",Integer.toString(recoveryTick),
            "recovery_accepted",Boolean.toString(recoveryAccepted),"door_opened",Boolean.toString(doorOpened),
            "door_passed",Boolean.toString(doorPassed),"door_closed",Boolean.toString(doorRestored),
            "overlap_ticks",Integer.toString(overlapTicks),"max_step",fmt(maxStep),
            "environment_contaminated",Boolean.toString(contaminated));
        for(int i=0;i<ids.size();i++)log("npc_metrics","npc",Integer.toString(i),
            "accepted_initial",Boolean.toString(accepted.get(i)),
            "first_granted_tick",Integer.toString(grants.get(i)),
            "ready_probes",Integer.toString(readiness.get(i)),
            "arrived",Boolean.toString(finishedNpc.get(i)),"owned_ticks",Integer.toString(ownedTicks.get(i)),
            "foreign_ticks",Integer.toString(foreignTicks.get(i)),"max_stall_ticks",Integer.toString(maxStall.get(i)));
        log("result","test",NAMES[stage],"status",status,
            "scope","D1_disposable_diagnostics_not_production_acceptance");
        flush();for(int i=0;i<ids.size();i++){Villager v=npc(i);if(v!=null)v.setNoAi(true);}
        say("A3 "+NAMES[stage]+": "+status+". Nasta prov automatiskt.");restTick=REST;
    }
    private void cleanup(){
        for(int i=0;i<ids.size();i++){Villager v=npc(i);if(v!=null)v.discard();}
        ids.clear();int n=0,conflicts=0;
        for(BlockPos p:owned){
            if(!level.hasChunkAt(p)){conflicts++;continue;}
            BlockState s=level.getBlockState(p);
            // Do not remove an unknown replacement introduced by a player or another mod.
            if(s.is(Blocks.STONE_BRICKS)||s.is(Blocks.GOLD_BLOCK)||s.is(Blocks.OAK_DOOR)){
                level.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());n++;
            }else conflicts++;
        }
        owned.clear();log("cleanup_owned_fixture","removed_cells",Integer.toString(n),
            "unrecognized_or_unloaded",Integer.toString(conflicts),"other_mobs_modified","false");flush();
    }
    private static double distance(Entity v,BlockPos b){
        return Math.hypot(v.getX()-b.getX()-.5,v.getZ()-b.getZ()-.5);
    }
    private static String target(Villager v){
        BlockPos b=v.getNavigation().getTargetPos();return b==null?"null":b.toShortString();
    }
    private static String fmt(double n){return String.format(Locale.ROOT,"%.3f",n);}
    private static String xyz(Entity v){return fmt(v.getX())+","+fmt(v.getY())+","+fmt(v.getZ());}
    private void say(String message){observer.sendSystemMessage(Component.literal(message));}
    private void log(String type,String...values){
        if(runId==null)return;
        StringBuilder s=new StringBuilder("{\"schema\":6,\"suite\":\"A3_M3C_ROUTE_INTEGRATION\",\"run_id\":\"")
            .append(runId).append("\",\"event\":\"").append(type)
            .append("\",\"time\":\"").append(Instant.now()).append('"');
        for(int i=0;i+1<values.length;i+=2){
            s.append(",\"").append(values[i]).append("\":\"").append(values[i+1]
                .replace("\\","\\\\").replace("\"","\\\"")).append('"');
        }
        buffered.append(s).append("}\n");bufferedLines++;
        if(bufferedLines>=128||type.equals("result")||type.equals("suite_complete")||type.equals("setup_refused"))flush();
    }
    private void flush(){
        if(bufferedLines==0)return;
        try{
            java.nio.file.Path dir=java.nio.file.Path.of("sbt-a3-evidence");Files.createDirectories(dir);
            Files.writeString(dir.resolve("events-"+runId+".jsonl"),buffered.toString(),
                StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.APPEND);
            buffered.setLength(0);bufferedLines=0;
        }catch(IOException ex){evidenceFailed=true;say("A3 M3c: Loggskrivning misslyckades: "+ex.getMessage());}
    }
}
