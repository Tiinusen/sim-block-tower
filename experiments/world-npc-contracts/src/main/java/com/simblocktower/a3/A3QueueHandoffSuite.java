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
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * D1 M41-M44, diagnostic queue-to-trip handoff tests (no production code), never production code.
 * Physically persistent people, exact-cell goals, leased physical door, optional five-block ascent.
 * Vanilla PathNavigation; NO teleporting, per-tick reorders, no despawn-on-arrival, no ghost collision.
 */
final class A3QueueHandoffSuite {
    private static final int PAUSE_TICKS=100, REST_TICKS=40, MAX_ACTIVE_TICKS=460;
    private static final String[] NAMES={
        "M41_delayed_wake_no_pregrant_guard", "M42_delayed_wake_pregrant_guard",
        "M43_four_persistent_bays_owned_handoff", "M44_four_F1_stairs_owned_handoff"};
    private final ServerPlayer observer;
    private final ServerLevel level;
    private final BlockPos anchor;
    private final ArrayList<BlockPos> owned=new ArrayList<>();
    private final ArrayList<BlockState> ownedState=new ArrayList<>();
    private final ArrayList<UUID> ids=new ArrayList<>();
    private final ArrayList<BlockPos> starts=new ArrayList<>(), goals=new ArrayList<>();
    private final int[] grantTicks={-1,-1,-1,-1}, arrivalTicks={-1,-1,-1,-1};
    private final int[] probes={0,0,0,0}, ownedTicks={0,0,0,0}, foreignTicks={0,0,0,0};
    private final int[] stallTicks={0,0,0,0}, maxStalls={0,0,0,0};
    private final int[] erasedWalkTargets={0,0,0,0}, foreignReplans={0,0,0,0};
    private final int[] lastReplanTick={-100,-100,-100,-100};
    private final int[] preGrantRivalTicks={0,0,0,0}, preGrantBrainClears={0,0,0,0};
    private final int[] preGrantNavStops={0,0,0,0};
    private final String[] preGrantLastTarget={"null","null","null","null"};
    private final boolean[] enabled={false,false,false,false}, crossed={false,false,false,false};
    private final boolean[] near={false,false,false,false}, cell={false,false,false,false}, far={false,false,false,false};
    private final double[] oldX=new double[4], oldZ=new double[4];
    private final double[] parkedX=new double[4], parkedY=new double[4], parkedZ=new double[4];
    private final String[] outcomes={"NOT_RUN","NOT_RUN","NOT_RUN","NOT_RUN"};
    private final StringBuilder buffer=new StringBuilder();
    private String runId;
    private BlockPos door;
    private int stage, pauseTick, activeTick, restTick, lines, nextPerson, doorClearTicks;
    private int opens, closes, overlaps, waitingDriftTicks, preparingDriftTicks, parkedDriftTicks, mobTicks, proactiveErases;
    private int preGrantRivalTotal, preGrantBrainClearTotal, preGrantNavStopTotal;
    private int lastDoorUser=-1;
    private double maxStep;
    private boolean complete, started, evidenceFailure, lastDoorOpen, firstGrant;

    private A3QueueHandoffSuite(ServerPlayer p,BlockPos a){observer=p;level=p.level();anchor=a;}
    static A3QueueHandoffSuite start(ServerPlayer p){
        ServerLevel l=p.level();BlockPos at=p.blockPosition();
        int[][] offsets={{8,8},{36,8},{-36,8},{8,-36},{36,-36},{-36,-36},{8,36},{-8,-36}};
        for(int[] o:offsets){
            BlockPos sample=new BlockPos(at.getX()+o[0],at.getY(),at.getZ()+o[1]);
            if(!l.hasChunkAt(sample))continue;
            BlockPos anchor=l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,sample);
            if(!available(l,anchor,p))continue;
            A3QueueHandoffSuite suite=new A3QueueHandoffSuite(p,anchor);
            return suite.setup()?suite:null;
        }
        p.sendSystemMessage(Component.literal("A3 QUEUE_HANDOFF: Ingen fri/laddad superflat-yta, ingenting andrat."));
        return null;
    }
    boolean finished(){return complete;}
    private int count(){return stage<=1?1:4;}
    private boolean stairs(){return stage==3;}
    private boolean initialDoorOpen(){return stage!=3;}
    private boolean leasedDoor(){return stage==3;}
    private boolean guardPolicy(){return stage!=0;}
    private boolean delayedWake(){return stage<=1;}
    private int wakeAfter(){return delayedWake()?80:1;}
    private static AABB area(BlockPos a){
        return new AABB(a.getX()+1,a.getY(),a.getZ()+2,a.getX()+31,a.getY()+11,a.getZ()+10);
    }
    private static boolean available(ServerLevel l,BlockPos a,ServerPlayer p){
        for(int x=1;x<=30;x++)for(int z=2;z<=9;z++){
            BlockPos b=a.offset(x,0,z);
            if(!l.hasChunkAt(b)||!l.getBlockState(b.below()).isSolid())return false;
            for(int y=0;y<=10;y++)if(!l.getBlockState(b.above(y)).isAir())return false;
        }
        return l.getEntitiesOfClass(LivingEntity.class,area(a),
            e->e.isAlive()&&!e.getUUID().equals(p.getUUID())).isEmpty();
    }
    private static boolean plan(Map<BlockPos,BlockState> map,BlockPos b,BlockState s){
        BlockState previous=map.putIfAbsent(b,s);
        return previous==null||previous.equals(s);
    }
    private boolean setup(){
        if(!owned.isEmpty()||!ids.isEmpty())cleanup();
        runId=UUID.randomUUID().toString();pauseTick=0;activeTick=0;restTick=0;started=false;
        doorClearTicks=0;nextPerson=0;opens=0;closes=0;overlaps=0;
        waitingDriftTicks=0;preparingDriftTicks=0;parkedDriftTicks=0;mobTicks=0;lastDoorUser=-1;
        proactiveErases=0;preGrantRivalTotal=0;preGrantBrainClearTotal=0;preGrantNavStopTotal=0;
        maxStep=0;evidenceFailure=false;firstGrant=false;
        owned.clear();ownedState.clear();ids.clear();starts.clear();goals.clear();
        for(int i=0;i<count();i++){
            grantTicks[i]=-1;arrivalTicks[i]=-1;probes[i]=ownedTicks[i]=foreignTicks[i]=0;
            stallTicks[i]=maxStalls[i]=erasedWalkTargets[i]=foreignReplans[i]=0;
            lastReplanTick[i]=-100;preGrantRivalTicks[i]=preGrantBrainClears[i]=preGrantNavStops[i]=0;preGrantLastTarget[i]="null";
            enabled[i]=crossed[i]=near[i]=cell[i]=far[i]=false;
        }
        if(!available(level,anchor,observer))return failedSetup("fixture_area_changed");
        door=anchor.offset(9,0,5);
        LinkedHashMap<BlockPos,BlockState> map=new LinkedHashMap<>();
        if(!plan(map,anchor.offset(2,0,2),Blocks.GOLD_BLOCK.defaultBlockState()))return failedSetup("marker_plan");
        // Flat path leads to side-bay parking beyond the narrow corridor;
        // stair stages have forced one-cell landing-to-stair access after the door.
        for(int x=3;x<=21;x++){
            if(!stairs()||x<=10){
                for(int z:new int[]{4,6})for(int y=0;y<=2;y++)
                    if(!plan(map,anchor.offset(x,y,z),Blocks.STONE_BRICKS.defaultBlockState()))return failedSetup("flat_wall_plan");
            }
        }
        for(int y=0;y<=2;y++){
            if(!plan(map,anchor.offset(3,y,5),Blocks.STONE_BRICKS.defaultBlockState()))return failedSetup("west_cap");
            if(!stairs()&&!plan(map,anchor.offset(29,y,5),Blocks.STONE_BRICKS.defaultBlockState()))return failedSetup("east_cap");
        }
        if(!plan(map,door.above(2),Blocks.STONE_BRICKS.defaultBlockState()))return failedSetup("door_lintel");
        BlockState bottom=Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.EAST)
            .setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER).setValue(DoorBlock.OPEN,initialDoorOpen());
        if(!plan(map,door,bottom)||!plan(map,door.above(),bottom.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER)))
            return failedSetup("door_plan");
        if(stairs()){
            // Diagnostic landing one full cell AFTER door, then five climbing stairs;
            // their solid sidewalls run from ground to 3 above each step, disallowing
            // a hidden low-level bypass. Upper walk surface is Y+5 (test geometry only).
            for(int x=11;x<=15;x++){
                int top=x-11;
                for(int y=0;y<top;y++)if(!plan(map,anchor.offset(x,y,5),Blocks.STONE_BRICKS.defaultBlockState()))
                    return failedSetup("stair_support_plan");
                BlockState stair=Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING,Direction.EAST).setValue(StairBlock.HALF,Half.BOTTOM);
                if(!plan(map,anchor.offset(x,top,5),stair))return failedSetup("stairs_plan");
                for(int z:new int[]{4,6})for(int y=0;y<=top+3;y++)
                    if(!plan(map,anchor.offset(x,y,z),Blocks.STONE_BRICKS.defaultBlockState()))
                        return failedSetup("stairs_rail_plan");
            }
            for(int x=16;x<=27;x++)for(int z=4;z<=6;z++){
                if(!plan(map,anchor.offset(x,4,z),Blocks.RAW_COPPER_BLOCK.defaultBlockState()))
                    return failedSetup("roof_deck_plan");
                if(z!=5)for(int y=5;y<=7;y++)
                    if(!plan(map,anchor.offset(x,y,z),Blocks.GLASS.defaultBlockState()))return failedSetup("upper_wall_plan");
            }
            for(int y=5;y<=7;y++)if(!plan(map,anchor.offset(28,y,5),Blocks.GLASS.defaultBlockState()))
                return failedSetup("upper_east_cap");
        }
        for(Map.Entry<BlockPos,BlockState> e:map.entrySet()){
            if(!level.hasChunkAt(e.getKey())||!level.getBlockState(e.getKey()).isAir())
                return failedSetup("plan_cell_occupied_"+e.getKey().toShortString());
        }
        for(Map.Entry<BlockPos,BlockState> e:map.entrySet()){
            BlockPos b=e.getKey();BlockState s=e.getValue();
            // Track before writing, including partial writes, and only remove tracked materials.
            owned.add(b);ownedState.add(s);
            if(!level.setBlockAndUpdate(b,s)||!level.getBlockState(b).equals(s))
                return failedSetup("fixture_write_failed_"+b.toShortString());
        }
        if(!doorMatches(initialDoorOpen()))return failedSetup("door_halves_invalid");
        if(stairs())for(int x=10;x<=17;x++){
            int top=x>=11&&x<=15?x-11:4;
            BlockPos foot=anchor.offset(x,Math.max(0,top),5);
            log("stair_geometry","x",Integer.toString(x),"surface",level.getBlockState(foot).getBlock().toString(),
                "head_1_air",Boolean.toString(level.getBlockState(foot.above()).isAir()),
                "head_2_air",Boolean.toString(level.getBlockState(foot.above(2)).isAir()),
                "at",foot.toShortString());
        }
        for(int i=0;i<count();i++){
            BlockPos start=anchor.offset(delayedWake()?5:7-i,0,5);
            // Flat case uses four side-bay destinations beyond the narrow lane end;
            // the stair cases use four independent F1 cells on a supported physical deck.
            int[] bayX={25,24,23,22}, bayZ={5,7,3,7};
            BlockPos goal=anchor.offset(stairs()?25-i:(delayedWake()?23:bayX[i]),stairs()?5:0,stairs()?5:(delayedWake()?3:bayZ[i]));
            if(!level.getBlockState(start).isAir()||!level.getBlockState(start.above()).isAir()||
               !level.getBlockState(start.below()).isSolid()||!level.getBlockState(goal).isAir()||
               !level.getBlockState(goal.below()).isSolid())return failedSetup("spawn_or_goal_not_supported_"+i);
            Villager v=new Villager(EntityTypes.VILLAGER,level);
            v.setPos(start.getX()+.5,start.getY(),start.getZ()+.5);
            v.setCustomName(Component.literal("A3 Queue "+(i+1)));
            v.setPersistenceRequired();v.addTag("sbta3-m8-"+runId);
            if(!level.addFreshEntity(v))return failedSetup("spawn_failed_"+i);
            v.setNoAi(true);ids.add(v.getUUID());starts.add(start);goals.add(goal);
            oldX[i]=v.getX();oldZ[i]=v.getZ();
            log("spawn","index",Integer.toString(i),"uuid",v.getUUID().toString(),
                "start",start.toShortString(),"goal",goal.toShortString());
        }
        lastDoorOpen=initialDoorOpen();opens=initialDoorOpen()?1:0;
        log("stage_setup","test",NAMES[stage],"origin",anchor.toShortString(),
            "door",door.toShortString(),"stage",Integer.toString(stage),
            "door_initially_open",Boolean.toString(initialDoorOpen()),
            "npc_count",Integer.toString(count()),"fixture_cells",Integer.toString(owned.size()),
            "floor_transition",stairs()?"F0_to_F1_plus5_via_stairs":"F0_flat_side_bays",
            "wake_policy",delayedWake()?"80_tick_delayed_release":"after_prior_arrival",
            "pre_grant_guard",Boolean.toString(guardPolicy()),
            "synthetic_interference","false", "five_second_pause","true",
            "camera",observer.blockPosition().toShortString());
        flush();say("A3 "+NAMES[stage]+": "+count()+" riktiga NPC:er synliga. Fem sekunder for observation.");
        return true;
    }
    private boolean failedSetup(String reason){
        log("setup_refused","reason",reason);cleanup();flush();complete=true;
        say("A3 QUEUE_HANDOFF: Fixture/setup misslyckades ("+reason+"). Exportera loggen.");return false;
    }
    private Villager npc(int i){
        if(i<0||i>=ids.size())return null;
        Entity e=level.getEntity(ids.get(i));
        return e instanceof Villager v&&v.entityTags().contains("sbta3-m8-"+runId)?v:null;
    }
    private boolean doorMatches(boolean open){
        BlockState b=level.getBlockState(door),u=level.getBlockState(door.above());
        return b.is(Blocks.OAK_DOOR)&&u.is(Blocks.OAK_DOOR)&&
            b.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER&&
            u.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER&&
            b.getValue(DoorBlock.OPEN)==open&&u.getValue(DoorBlock.OPEN)==open;
    }
    private boolean setDoor(boolean open,String cause){
        if(!level.hasChunkAt(door)||!level.hasChunkAt(door.above()))return false;
        BlockState b=level.getBlockState(door);
        if(!b.is(Blocks.OAK_DOOR))return false;
        boolean ok=level.setBlockAndUpdate(door,b.setValue(DoorBlock.OPEN,open))&&doorMatches(open);
        log("door_access_action","tick",Integer.toString(activeTick),"action",open?"OPEN":"CLOSE",
            "cause",cause,"both_halves_confirmed",Boolean.toString(ok));
        if(ok){if(open)opens++;else closes++;lastDoorOpen=open;}
        return ok;
    }
    private boolean doorClear(){
        AABB box=new AABB(door.getX()-.05,door.getY()-.05,door.getZ()-.05,
            door.getX()+1.05,door.getY()+2.05,door.getZ()+1.05);
        if(observer.getBoundingBox().intersects(box))return false;
        for(int i=0;i<ids.size();i++){
            Villager v=npc(i);if(v!=null&&v.getBoundingBox().intersects(box))return false;
        }
        return true;
    }
    void tick(){
        if(complete)return;
        if(observer.level()!=level||!observer.isAlive()){
            finish("INCONCLUSIVE_OBSERVER_UNAVAILABLE");return;
        }
        if(restTick>0){
            if(--restTick==0){
                stage++;
                if(stage>=NAMES.length){
                    cleanup();log("suite_complete","tests",String.join(",",NAMES),
                        "outcomes",String.join(",",outcomes),"previous_tests_rerun","false");
                    flush();complete=true;say("A3 QUEUE_HANDOFF KLAR. Stang spelet och exportera ett ZIP.");
                }else if(stage==3&&(!outcomes[1].startsWith("PASS")||!outcomes[2].startsWith("PASS"))){
                    cleanup();runId=UUID.randomUUID().toString();
                    outcomes[3]="NOT_RUN_QUEUE_HANDOFF_PREREQUISITE";
                    log("result","test",NAMES[3],"status",outcomes[3],
                        "reason","M42_or_M43_not_verified");
                    log("suite_complete","tests",String.join(",",NAMES),
                        "outcomes",String.join(",",outcomes),"previous_tests_rerun","false");
                    flush();complete=true;say("A3 QUEUE_HANDOFF KLAR. M44 skippad: M42 eller M43 saknar PASS.");
                }else setup();
            }
            return;
        }
        if(pauseTick<PAUSE_TICKS){pauseTick++;return;}
        if(!started){
            started=true;log("observation_finished","camera",observer.blockPosition().toShortString());
            observer.sendSystemMessage(Component.literal("A3 "+NAMES[stage]+" START!"),true);return;
        }
        activeTick++;
        if(!level.hasChunkAt(door)||!level.hasChunkAt(goals.get(0))){
            finish("INCONCLUSIVE_CHUNK_UNLOADED");return;
        }
        boolean contam=level.getEntitiesOfClass(LivingEntity.class,area(anchor),
            e->e.isAlive()&&!e.getUUID().equals(observer.getUUID())&&!ids.contains(e.getUUID())).size()>0;
        if(contam){mobTicks++;finish("INCONCLUSIVE_FOREIGN_ENTITY");return;}
        for(int i=0;i<count();i++)if(npc(i)==null){finish("INCONCLUSIVE_OWN_NPC_MISSING_"+i);return;}
        if(!doorMatches(lastDoorOpen)){
            log("unexpected_door_state","tick",Integer.toString(activeTick),
                "expected_open",Boolean.toString(lastDoorOpen));
            finish("INCONCLUSIVE_DOOR_MUTATED_EXTERNALLY");return;
        }
        if(nextPerson<count()){
            Villager front=npc(nextPerson);
            // Release only once predecessor has physically arrived. No entity is discarded.
            if(!enabled[nextPerson]&&activeTick>=wakeAfter()){
                front.setNoAi(false);enabled[nextPerson]=true;
                log("queue_turn_started","tick",Integer.toString(activeTick),
                    "npc",Integer.toString(nextPerson),"prior_parked",Integer.toString(nextPerson),
                    "wake_delay_ticks",Integer.toString(wakeAfter()));
            }
            // M39 showed that a Villager can start its own route while PREPARING, even
            // before our exact route is granted. Record this separately from post-grant loss.
            if(enabled[nextPerson]&&grantTicks[nextPerson]<0){
                Path pre=front.getNavigation().getPath();
                boolean navActive=pre!=null&&!front.getNavigation().isDone();
                boolean brainActive=front.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent();
                if(navActive||brainActive){
                    preGrantRivalTicks[nextPerson]++;preGrantRivalTotal++;
                    String preTarget=target(front);
                    if(preGrantRivalTicks[nextPerson]<=12||!preTarget.equals(preGrantLastTarget[nextPerson]))
                        log("pre_grant_competing_activity","tick",Integer.toString(activeTick),
                            "npc",Integer.toString(nextPerson),"target",preTarget,
                            "brain_target_present",Boolean.toString(brainActive),
                            "path_active",Boolean.toString(navActive),
                            "on_ground",Boolean.toString(front.onGround()),
                            "preparing_pos",xyz(front));
                    preGrantLastTarget[nextPerson]=preTarget;
                    if(guardPolicy()){
                        if(brainActive){
                            front.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
                            preGrantBrainClears[nextPerson]++;preGrantBrainClearTotal++;
                            log("pre_grant_brain_cleared","tick",Integer.toString(activeTick),
                                "npc",Integer.toString(nextPerson));
                        }
                        if(navActive){
                            front.getNavigation().stop();
                            preGrantNavStops[nextPerson]++;preGrantNavStopTotal++;
                            log("pre_grant_foreign_navigation_stopped","tick",Integer.toString(activeTick),
                                "npc",Integer.toString(nextPerson),"old_target",preTarget);
                        }
                    }
                }
            }
            // Probe at the first grounded tick instead of waiting for tick % 4; compare
            // both policies on identical delayed-wake geometry and initial conditions.
            if(enabled[nextPerson]&&grantTicks[nextPerson]<0&&
                    (front.onGround()||activeTick%4==0)){
                probes[nextPerson]++;
                front.getNavigation().setCanOpenDoors(true);
                Path candidate=front.getNavigation().createPath(goals.get(nextPerson),0);
                boolean reach=front.onGround()&&candidate!=null&&candidate.canReach()&&candidate.getNodeCount()>0;
                log("path_probe","tick",Integer.toString(activeTick),"npc",Integer.toString(nextPerson),
                    "grounded",Boolean.toString(front.onGround()),"reachable",Boolean.toString(reach),
                    "nodes",Integer.toString(candidate==null?0:candidate.getNodeCount()),
                    "goal",goals.get(nextPerson).toShortString(),"reach_range","0",
                    "path_can_reach",Boolean.toString(candidate!=null&&candidate.canReach()),
                    "last_node",candidate==null||candidate.getNodeCount()==0?"none":
                        candidate.getNodePos(candidate.getNodeCount()-1).toShortString());
                if(candidate!=null&&candidate.getNodeCount()>0&&(probes[nextPerson]==1||reach)){
                    for(int j=0;j<candidate.getNodeCount();j++)log("probe_path_node",
                        "tick",Integer.toString(activeTick),"npc",Integer.toString(nextPerson),
                        "index",Integer.toString(j),"node",candidate.getNodePos(j).toShortString());
                }
                if(reach){
                    boolean accepted=front.getNavigation().moveTo(candidate,.8);
                    if(!accepted){finish("VALID_PATH_REJECTED_NPC_"+nextPerson);return;}
                    grantTicks[nextPerson]=activeTick;firstGrant=true;
                    log("route_granted","tick",Integer.toString(activeTick),"npc",Integer.toString(nextPerson),
                        "target",target(front),"goal",goals.get(nextPerson).toShortString(),
                        "last_node",candidate.getNodePos(candidate.getNodeCount()-1).toShortString(),
                        "node_count",Integer.toString(candidate.getNodeCount()));
                    for(int j=0;j<candidate.getNodeCount();j++)log("planned_path_node",
                        "tick",Integer.toString(activeTick),"npc",Integer.toString(nextPerson),
                        "index",Integer.toString(j),"node",candidate.getNodePos(j).toShortString());
                }
                if(grantTicks[nextPerson]<0&&probes[nextPerson]>=25){
                    finish("NO_COMPLETE_EXACT_PATH_NPC_"+nextPerson);return;
                }
            }
            if(grantTicks[nextPerson]>=0&&!lastDoorOpen){
                double dx=front.getX()-(door.getX()+.5);
                boolean closeEnough=dx<0&&dx>=-2.45;
                boolean deadline=activeTick>=grantTicks[nextPerson]+25;
                if(closeEnough||deadline){
                    if(!setDoor(true,closeEnough?"front_approached":"bounded_access_deadline")){
                        finish("INCONCLUSIVE_OPEN_FAILED");return;
                    }
                    lastDoorUser=nextPerson;
                }
            }
        }

        // Handoff experiment: no synthetic competitors, no movement resends.
        // The existing M37/M38 evidence already demonstrated each mechanism in isolation.
        for(int i=0;i<count();i++){
            Villager v=npc(i);
            if(v==null||grantTicks[i]<0||arrivalTicks[i]>=0||!guardPolicy())continue;
            if(v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent()){
                v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
                erasedWalkTargets[i]++;proactiveErases++;
                if(erasedWalkTargets[i]<=20)log("brain_walk_target_erased",
                    "tick",Integer.toString(activeTick),"npc",Integer.toString(i),
                    "current_navigation",target(v),
                    "erasure_count",Integer.toString(erasedWalkTargets[i]));
            }
        }
        for(int i=0;i<count();i++){
            Villager v=npc(i);double dx=v.getX()-oldX[i],dz=v.getZ()-oldZ[i];
            double step=Math.hypot(dx,dz);maxStep=Math.max(maxStep,step);
            Path path=v.getNavigation().getPath();String actual=target(v);
            if(grantTicks[i]>=0&&arrivalTicks[i]<0){
                boolean owns=actual.equals(goals.get(i).toShortString())&&path!=null&&!v.getNavigation().isDone();
                if(owns)ownedTicks[i]++;
                else if(activeTick<=grantTicks[i]+3&&dist(v,goals.get(i))>1.1)
                    log("post_grant_authority_loss","tick",Integer.toString(activeTick),
                        "npc",Integer.toString(i),"first_grant",Integer.toString(grantTicks[i]),
                        "actual_target",actual,"expected_target",goals.get(i).toShortString(),
                        "path_done",Boolean.toString(v.getNavigation().isDone()),
                        "has_path",Boolean.toString(path!=null),"on_ground",Boolean.toString(v.onGround()),
                        "pos",xyz(v));
                if(!owns&&activeTick>grantTicks[i]+2&&dist(v,goals.get(i))>1.1&&
                        !actual.equals(goals.get(i).toShortString()))foreignTicks[i]++;
                if(activeTick>grantTicks[i]+5){
                    stallTicks[i]=step<.007?stallTicks[i]+1:0;
                    maxStalls[i]=Math.max(maxStalls[i],stallTicks[i]);
                }
                double lane=Math.abs(v.getZ()-(door.getZ()+.5));
                if(lane<=.48){
                    boolean doorLevel=v.getY()>=door.getY()-.15&&v.getY()<=door.getY()+.4;
                    if(doorLevel&&v.getX()<door.getX()-.1)near[i]=true;
                    if(doorLevel&&doorMatches(true)&&Math.abs(v.getX()-door.getX()-.5)<=.42&&
                        v.getBoundingBox().intersects(new AABB(door.getX(),door.getY(),door.getZ(),
                            door.getX()+1,door.getY()+2,door.getZ()+1)))cell[i]=true;
                    // On the stair flight the first step legitimately raises the body immediately
                    // AFTER the doorway. Do not confuse this height change with missing passage.
                    if(v.getX()>door.getX()+1.05&&
                        v.getY()>=door.getY()-.15&&v.getY()<=door.getY()+1.3)far[i]=true;
                }
                if(!crossed[i]&&near[i]&&cell[i]&&far[i]){
                    crossed[i]=true;log("door_physically_crossed","tick",Integer.toString(activeTick),
                        "npc",Integer.toString(i),"pos",xyz(v),"door_open",Boolean.toString(doorMatches(true)));
                }
                BlockPos goal=goals.get(i);
                boolean exact=v.blockPosition().equals(goal)&&dist(v,goal)<=.55&&Math.abs(v.getY()-goal.getY())<=.4;
                if(exact&&crossed[i]){
                    arrivalTicks[i]=activeTick;
                    parkedX[i]=v.getX();parkedY[i]=v.getY();parkedZ[i]=v.getZ();
                    v.setNoAi(true); // Remains physical and attackable; not discarded.
                    log("arrival_parked","tick",Integer.toString(activeTick),"npc",Integer.toString(i),
                        "pos",xyz(v),"goal",goal.toShortString(),"body_persists","true",
                        "foreign_ticks",Integer.toString(foreignTicks[i]),"max_stall",Integer.toString(maxStalls[i]));
                }
                if(v.getNavigation().isDone()&&!exact&&activeTick>grantTicks[i]+16&&stallTicks[i]>=18){
                    log("premature_path_finish","npc",Integer.toString(i),"tick",Integer.toString(activeTick),
                        "pos",xyz(v),"goal",goal.toShortString(),"path_target",target(v),
                        "distance_to_center",fmt(dist(v,goal)));
                    finish("PATH_FINISHED_SHORT_OF_GOAL_NPC_"+i);return;
                }
            }else if(grantTicks[i]<0&&Math.hypot(v.getX()-starts.get(i).getX()-.5,
                v.getZ()-starts.get(i).getZ()-.5)>.04){
                if(enabled[i]){
                    preparingDriftTicks++;
                    if(preparingDriftTicks<=8)log("preparing_body_motion","npc",Integer.toString(i),
                        "tick",Integer.toString(activeTick),"pos",xyz(v),
                        "reason","AI_released_before_route_accepted");
                }else{
                    waitingDriftTicks++;
                    if(waitingDriftTicks<=8)log("waiting_body_motion","npc",Integer.toString(i),
                        "tick",Integer.toString(activeTick),"pos",xyz(v));
                }
            }
            else if(arrivalTicks[i]>=0&&Math.sqrt(
                Math.pow(v.getX()-parkedX[i],2)+Math.pow(v.getY()-parkedY[i],2)+
                Math.pow(v.getZ()-parkedZ[i],2))>.04){
                parkedDriftTicks++;
                if(parkedDriftTicks<10)log("parked_body_displaced","npc",Integer.toString(i),
                    "tick",Integer.toString(activeTick),"pos",xyz(v));
            }
            oldX[i]=v.getX();oldZ[i]=v.getZ();
            log("npc_tick","tick",Integer.toString(activeTick),"npc",Integer.toString(i),
                "pos",xyz(v),"mode",arrivalTicks[i]>=0?"PARKED":grantTicks[i]>=0?"WALKING":enabled[i]?"PREPARING":"WAITING",
                "goal",goals.get(i).toShortString(),"actual_target",actual,
                "path_index",path==null?"-1":Integer.toString(path.getNextNodeIndex()),
                "path_done",Boolean.toString(v.getNavigation().isDone()),
                "node_count",path==null?"0":Integer.toString(path.getNodeCount()),
                "brain_walk_target",Boolean.toString(v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent()),
                "on_ground",Boolean.toString(v.onGround()),"door_open",Boolean.toString(doorMatches(true)),
                "brain_erases",Integer.toString(erasedWalkTargets[i]),
                "owned_replans",Integer.toString(foreignReplans[i]));
        }
        for(int i=0;i<count();i++)for(int j=i+1;j<count();j++){
            Villager a=npc(i),b=npc(j);
            if(a.getBoundingBox().intersects(b.getBoundingBox())){
                overlaps++;if(overlaps<=16)log("physical_entity_overlap","tick",Integer.toString(activeTick),
                    "a",Integer.toString(i),"b",Integer.toString(j));
            }
        }
        boolean cleared=doorClear();doorClearTicks=cleared?doorClearTicks+1:0;
        if(nextPerson<count()&&arrivalTicks[nextPerson]>=0){
            // M31: repeat the real door lease cycle between travelers.
            if(leasedDoor()&&lastDoorOpen){
                if(doorClearTicks>=6){
                    if(!setDoor(false,"person_parked_and_door_volume_clear")){
                        finish("DOOR_CLOSE_FAILED_BETWEEN_TRAVELERS");return;
                    }
                }
            }
            if(!leasedDoor()||!lastDoorOpen){
                log("queue_advance","tick",Integer.toString(activeTick),
                    "completed_person",Integer.toString(nextPerson),
                    "next_person",Integer.toString(nextPerson+1),
                    "completed_body_still_present",Boolean.toString(npc(nextPerson)!=null));
                nextPerson++;doorClearTicks=0;
            }
        }
        if(nextPerson==count()){
            if(lastDoorOpen&&doorClearTicks>=6){
                if(!setDoor(false,"all_people_parked_door_volume_clear")){
                    finish("DOOR_CLOSE_FAILED_AT_END");return;
                }
            }
            if(!lastDoorOpen){finish(result());return;}
        }
        if(activeTick>=MAX_ACTIVE_TICKS){finish("TIMEOUT_QUEUE_OR_PATH");return;}
    }
    private String result(){
        if(!firstGrant)return "NO_ACCEPTED_ROUTE";
        if(presentCount()!=count())return "MISSING_PERSISTENT_BODIES";
        if(opens<(leasedDoor()?count():1))return "DOOR_NOT_OPENED_FOR_EACH_PASSAGE";
        if(closes<(leasedDoor()?count():1))return "DOOR_NOT_CLOSED_AS_REQUIRED";
        if(!doorMatches(false))return "DOOR_HALVES_NOT_CLOSED";
        if(overlaps>0)return "NPC_BODIES_OVERLAPPED";
        if(waitingDriftTicks>0||parkedDriftTicks>0)return "WAITING_OR_PARKED_BODY_DRIFT";
        if(maxStep>1.2)return "UNEXPECTED_LARGE_STEP";
        // A natural run is a legitimate PASS. Synthetic interference was covered in v22.
        // Handoff diagnostics are reported even when the competing AI remains quiet.
        for(int i=0;i<count();i++){
            Villager v=npc(i);
            if(v==null||arrivalTicks[i]<0||!crossed[i]||!v.blockPosition().equals(goals.get(i)))
                return "MISSING_PERSISTENT_ARRIVAL_NPC_"+i;
            if(foreignTicks[i]>8)return "COMPETING_BRAIN_TARGET_NPC_"+i;
            if(maxStalls[i]>40)return "LONG_STALL_NPC_"+i;
        }
        return stage==0?"PASS_UNGUARDED_DELAYED_WAKE_SINGLE":
            stage==1?"PASS_GUARDED_DELAYED_WAKE_SINGLE":
            stage==2?"PASS_OWNED_HANDOFF_FOUR_SIDE_BAYS":"PASS_OWNED_HANDOFF_FOUR_F1_STAIRS";
    }
    private void finish(String status){
        if(complete||restTick>0)return;
        if(evidenceFailure)status="INCONCLUSIVE_EVIDENCE_IO";
        outcomes[stage]=status;
        log("stage_metrics","test",NAMES[stage],"status",status,
            "ticks",Integer.toString(activeTick),"arrived_count",Integer.toString(arrivedCount()),
            "retained_body_count",Integer.toString(presentCount()),
            "expected_body_count",Integer.toString(count()),
            "door_opens",Integer.toString(opens),"door_closes",Integer.toString(closes),
            "door_halves_closed",Boolean.toString(doorMatches(false)),
            "overlap_ticks",Integer.toString(overlaps),"waiting_drift_ticks",Integer.toString(waitingDriftTicks),
            "preparing_drift_ticks",Integer.toString(preparingDriftTicks),
            "parked_drift_ticks",Integer.toString(parkedDriftTicks),"max_step",fmt(maxStep),
            "foreign_entity_ticks",Integer.toString(mobTicks),
            "brain_memory_erases",Integer.toString(proactiveErases),
            "pre_grant_rival_ticks",Integer.toString(preGrantRivalTotal),
            "pre_grant_brain_clears",Integer.toString(preGrantBrainClearTotal),
            "pre_grant_nav_stops",Integer.toString(preGrantNavStopTotal),
            "observer",observer.blockPosition().toShortString());
        for(int i=0;i<count();i++)log("npc_metrics","npc",Integer.toString(i),
            "grant_tick",Integer.toString(grantTicks[i]),"arrival_tick",Integer.toString(arrivalTicks[i]),
            "path_probes",Integer.toString(probes[i]),"crossed",Boolean.toString(crossed[i]),
            "owned_ticks",Integer.toString(ownedTicks[i]),"foreign_ticks",Integer.toString(foreignTicks[i]),
            "max_stall",Integer.toString(maxStalls[i]),
            "brain_erases",Integer.toString(erasedWalkTargets[i]),
            "pregrant_rival_ticks",Integer.toString(preGrantRivalTicks[i]),
            "pregrant_brain_clears",Integer.toString(preGrantBrainClears[i]),
            "pregrant_nav_stops",Integer.toString(preGrantNavStops[i]),
            "goal",goals.get(i).toShortString());
        log("result","test",NAMES[stage],"status",status,
            "scope","D1_queue_to_trip_handoff_diagnostic_not_final_acceptance");
        flush();for(int i=0;i<count();i++){Villager v=npc(i);if(v!=null)v.setNoAi(true);}
        say("A3 "+NAMES[stage]+": "+status+" ("+arrivedCount()+"/"+count()+" kvarvarande personer).");
        restTick=REST_TICKS;
    }
    private int arrivedCount(){int n=0;for(int i=0;i<count();i++)if(arrivalTicks[i]>=0)n++;return n;}
    private int presentCount(){int n=0;for(int i=0;i<count();i++)if(npc(i)!=null)n++;return n;}
    private void cleanup(){
        for(int i=0;i<ids.size();i++){Villager v=npc(i);if(v!=null)v.discard();}
        ids.clear();
        int removed=0,alreadyAir=0,conflict=0;
        for(int i=0;i<owned.size();i++){
            BlockPos p=owned.get(i);if(!level.hasChunkAt(p)){conflict++;continue;}
            BlockState current=level.getBlockState(p), expected=ownedState.get(i);
            if(current.isAir()){alreadyAir++;continue;}
            if(current.is(expected.getBlock())){level.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());removed++;}
            else conflict++;
        }
        owned.clear();ownedState.clear();
        log("fixture_cleanup","removed",Integer.toString(removed),"already_air",Integer.toString(alreadyAir),
            "unrecognized_or_unloaded",Integer.toString(conflict));flush();
    }
    private static String target(Villager v){BlockPos b=v.getNavigation().getTargetPos();return b==null?"null":b.toShortString();}
    private static double dist(Entity e,BlockPos b){return Math.hypot(e.getX()-b.getX()-.5,e.getZ()-b.getZ()-.5);}
    private static String fmt(double v){return String.format(Locale.ROOT,"%.3f",v);}
    private static String xyz(Entity e){return fmt(e.getX())+","+fmt(e.getY())+","+fmt(e.getZ());}
    private void say(String s){observer.sendSystemMessage(Component.literal(s));}
    private void log(String type,String...kv){
        if(runId==null)return;
        StringBuilder b=new StringBuilder("{\"schema\":10,\"suite\":\"A3_M41_M44_QUEUE_HANDOFF\",\"run_id\":\"")
            .append(runId).append("\",\"event\":\"").append(type).append("\",\"time\":\"").append(Instant.now()).append('"');
        for(int i=0;i+1<kv.length;i+=2)b.append(",\"").append(kv[i]).append("\":\"")
            .append(kv[i+1].replace("\\","\\\\").replace("\"","\\\"")).append('"');
        buffer.append(b).append("}\n");lines++;
        if(lines>=120||type.equals("result")||type.equals("suite_complete")||type.equals("setup_refused"))flush();
    }
    private void flush(){
        if(lines==0)return;
        try{
            java.nio.file.Path dir=java.nio.file.Path.of("sbt-a3-evidence");Files.createDirectories(dir);
            Files.writeString(dir.resolve("events-"+runId+".jsonl"),buffer.toString(),
                StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.APPEND);
            buffer.setLength(0);lines=0;
        }catch(IOException ex){evidenceFailure=true;say("A3 QUEUE_HANDOFF: Kan inte skriva logg: "+ex.getMessage());}
    }
}
