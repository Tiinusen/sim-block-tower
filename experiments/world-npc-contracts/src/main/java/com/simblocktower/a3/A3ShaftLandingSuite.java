package com.simblocktower.a3;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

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
 * D1 shaft-work PRECONDITION laboratory, QP0-QP3. This is explicitly NOT a real
 * lift/car/controller integration and never contributes to user navigation acceptance.
 * Builder uses vanilla PathNavigation on the floor and collision-aware Entity.move
 * only inside an owned, bounded mock shaft work volume. No teleporting NPCs.
 * Scaffold is a tagged, purely visual vanilla block_display, not a placed block.
 */
final class A3ShaftLandingSuite {
    private static final int PAUSE=100, REST=40, MAX_TICKS=350;
    private static final String SUITE="A3_QH0_QH2_SHAFT_LANDING";
    private static final String[] TESTS={
        "QH0_ai_gravity_handoff_normal_work",
        "QH1_collision_contact_handoff_normal_work",
        "QH2_collision_contact_handoff_abort"};
    private final ServerPlayer observer;
    private final ServerLevel level;
    private final BlockPos anchor;
    private final ArrayList<BlockPos> owned=new ArrayList<>();
    private final ArrayList<BlockState> ownedStates=new ArrayList<>();
    private final String[] outcomes={"NOT_RUN","NOT_RUN","NOT_RUN"};
    private final StringBuilder pending=new StringBuilder();
    private String runId, tag;
    private UUID workerId;
    private BlockPos door,inside,outside,scaffoldCell,workCell;
    private int stage=2, caseIndex, phase, pauseTick, restTick, activeTick, lines, grants, doorOpens, doorCloses;
    private int crossings, returnCrossings, maxStall, stuck, foreignTicks, aiErases;
    private int flyUpTicks,flyDownTicks, manualMoves, visualCreated, visualRemoved, placed, landingProbes, groundedTick;
    private int initialItems, afterItems, postInventoryItems;
    private double priorX,priorY,priorZ,maxStep,maximumY;
    private boolean complete,started,errorIo,displaySeen,displayCrossed,abortIssued,workCompleted,entryReached,exitReached;
    private boolean doorOpen,lastPathValid,scaffoldWasAir,scaffoldRemainsAir;
    private boolean wasBeforeDoor,wasInDoor,wasBeyondDoor,wasBeyondReturn,wasInReturnDoor,wasOutsideDoor;

    private A3ShaftLandingSuite(ServerPlayer p,BlockPos a){observer=p;level=p.level();anchor=a;}
    static A3ShaftLandingSuite start(ServerPlayer p){
        ServerLevel l=p.level();BlockPos at=p.blockPosition();
        int[][] offsets={{8,8},{36,8},{-36,8},{8,-36},{36,-36},{-36,-36},{8,36},{-8,-36}};
        for(int[] o:offsets){
            BlockPos probe=new BlockPos(at.getX()+o[0],at.getY(),at.getZ()+o[1]);
            if(!l.hasChunkAt(probe))continue;
            BlockPos a=l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,probe);
            if(!available(l,a,p))continue;
            A3ShaftLandingSuite q=new A3ShaftLandingSuite(p,a);
            if(q.setup())return q;
            return null;
        }
        p.sendSystemMessage(Component.literal("A3 SHAFT: Ingen ledig laddad superflat-yta; ingen fixture skapad."));
        return null;
    }
    boolean finished(){return complete;}
    private static AABB area(BlockPos a){return new AABB(a.getX()+1,a.getY()-1,a.getZ()+2,a.getX()+21,a.getY()+9,a.getZ()+9);}
    private static boolean available(ServerLevel l,BlockPos a,ServerPlayer p){
        for(int x=1;x<=20;x++)for(int z=2;z<=8;z++){
            BlockPos b=a.offset(x,0,z);
            if(!l.hasChunkAt(b)||!l.getBlockState(b.below()).isSolid())return false;
            for(int y=0;y<=8;y++)if(!l.getBlockState(b.above(y)).isAir())return false;
        }
        return l.getEntitiesOfClass(LivingEntity.class,area(a),
            e->e.isAlive()&&!e.getUUID().equals(p.getUUID())).isEmpty();
    }
    private static boolean put(Map<BlockPos,BlockState> map,BlockPos b,BlockState s){
        BlockState old=map.putIfAbsent(b,s);return old==null||old.equals(s);
    }
    private boolean setup(){
        runId=UUID.randomUUID().toString();tag="sbta3-qp-"+runId;
        workerId=null;phase=0;pauseTick=0;activeTick=0;restTick=0;lines=0;started=false;
        grants=doorOpens=doorCloses=crossings=returnCrossings=maxStall=stuck=foreignTicks=aiErases=0;
        flyUpTicks=flyDownTicks=manualMoves=visualCreated=visualRemoved=placed=landingProbes=groundedTick=0;
        priorX=priorY=priorZ=0;maxStep=0;maximumY=-9999;
        displaySeen=displayCrossed=abortIssued=workCompleted=entryReached=exitReached=lastPathValid=false;
        wasBeforeDoor=wasInDoor=wasBeyondDoor=wasBeyondReturn=wasInReturnDoor=wasOutsideDoor=false;
        doorOpen=false;owned.clear();ownedStates.clear();pending.setLength(0);
        door=anchor.offset(10,0,5);outside=anchor.offset(5,0,5);
        inside=anchor.offset(13,0,5);scaffoldCell=anchor.offset(12,0,5);
        workCell=anchor.offset(16,3,5);
        if(!available(level,anchor,observer))return setupFailure("fixture_area_changed");
        LinkedHashMap<BlockPos,BlockState> plan=new LinkedHashMap<>();
        if(!put(plan,anchor.offset(2,0,2),Blocks.GOLD_BLOCK.defaultBlockState()))return setupFailure("marker_conflict");
        // A 1-block-wide physical corridor into a roofless mock shaft.
        for(int x=3;x<=16;x++)for(int z:new int[]{4,6})for(int y=0;y<=4;y++)
            if(!put(plan,anchor.offset(x,y,z),x>=11?Blocks.GLASS.defaultBlockState():Blocks.STONE_BRICKS.defaultBlockState()))
                return setupFailure("sidewall_conflict");
        for(int y=0;y<=4;y++){
            if(!put(plan,anchor.offset(3,y,5),Blocks.STONE_BRICKS.defaultBlockState()))return setupFailure("west_end_conflict");
            if(!put(plan,anchor.offset(17,y,5),Blocks.GLASS.defaultBlockState()))return setupFailure("east_shaft_wall_conflict");
        }
        if(!put(plan,door.above(2),Blocks.STONE_BRICKS.defaultBlockState()))return setupFailure("lintel_conflict");
        BlockState b=Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.EAST)
            .setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER).setValue(DoorBlock.OPEN,false);
        if(!put(plan,door,b)||!put(plan,door.above(),b.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER)))
            return setupFailure("door_conflict");
        for(Map.Entry<BlockPos,BlockState> e:plan.entrySet())
            if(!level.hasChunkAt(e.getKey())||!level.getBlockState(e.getKey()).isAir())
                return setupFailure("occupied_cell_"+e.getKey().toShortString());
        for(Map.Entry<BlockPos,BlockState> e:plan.entrySet()){
            owned.add(e.getKey());ownedStates.add(e.getValue());
            if(!level.setBlockAndUpdate(e.getKey(),e.getValue())||!level.getBlockState(e.getKey()).equals(e.getValue()))
                return setupFailure("fixture_write_failed_"+e.getKey().toShortString());
        }
        scaffoldWasAir=level.getBlockState(scaffoldCell).isAir();
        scaffoldRemainsAir=scaffoldWasAir;
        Villager v=new Villager(EntityTypes.VILLAGER,level);
        v.setPos(outside.getX()+.5,outside.getY(),outside.getZ()+.5);
        v.setCustomName(Component.literal("A3 Shaft Builder"));v.setPersistenceRequired();v.addTag(tag);
        if(!level.addFreshEntity(v))return setupFailure("builder_spawn_failed");
        workerId=v.getUUID();v.setNoAi(true);
        priorX=v.getX();priorY=v.getY();priorZ=v.getZ();
        log("fixture_setup","test",TESTS[caseIndex],"mock_shaft","true",
            "real_lift_controller","false","real_cabin","false",
            "origin",anchor.toShortString(),"door",door.toShortString(),
            "work_cell",workCell.toShortString(),"scaffold_cell",scaffoldCell.toShortString(),
            "floor_F0_support","true","unsafe_cabin_policy",stage==0?"DENY":"SAFE_MOCK",
            "five_second_observation","true");
        flush();say(TESTS[caseIndex]+" uppsatt. Observera fem sekunder innan start.");
        return true;
    }
    private boolean setupFailure(String reason){
        log("setup_refused","reason",reason);cleanup();flush();complete=true;
        say("A3 SHAFT: Setup misslyckades: "+reason+". Exportera ra-loggen.");return false;
    }
    private Villager worker(){
        Entity e=workerId==null?null:level.getEntity(workerId);
        return e instanceof Villager v&&v.entityTags().contains(tag)?v:null;
    }
    private boolean doorMatches(boolean open){
        BlockState b=level.getBlockState(door),u=level.getBlockState(door.above());
        return b.is(Blocks.OAK_DOOR)&&u.is(Blocks.OAK_DOOR)&&
            b.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER&&
            u.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER&&
            b.getValue(DoorBlock.OPEN)==open&&u.getValue(DoorBlock.OPEN)==open;
    }
    private boolean setDoor(boolean open,String reason){
        if(!level.hasChunkAt(door)||!doorMatches(doorOpen))return false;
        if(!open&&worker()!=null){
            AABB doorVolume=new AABB(door.getX()-.02,door.getY()-.02,door.getZ()-.02,
                door.getX()+1.02,door.getY()+2.02,door.getZ()+1.02);
            if(worker().getBoundingBox().intersects(doorVolume)){
                log("unsafe_door_close_refused","tick",Integer.toString(activeTick),"cause","worker_in_door");
                return false;
            }
        }
        BlockState b=level.getBlockState(door);
        boolean ok=level.setBlockAndUpdate(door,b.setValue(DoorBlock.OPEN,open))&&doorMatches(open);
        log("door_access_action","tick",Integer.toString(activeTick),"action",open?"OPEN":"CLOSE",
            "cause",reason,"confirmed_both_halves",Boolean.toString(ok));
        if(ok){doorOpen=open;if(open)doorOpens++;else doorCloses++;}
        return ok;
    }
    private void cancelExternalBrain(Villager v){
        if(v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent()){
            v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);aiErases++;
            if(aiErases<=18)log("diagnostic_brain_guard","tick",Integer.toString(activeTick),
                "count",Integer.toString(aiErases));
        }
    }
    private boolean request(Villager v,BlockPos dest,String step){
        // One grant after a grounded and loaded check, never every-tick reorders.
        if(!v.onGround())return false;
        cancelExternalBrain(v);
        if(v.getNavigation().getPath()!=null&&!v.getNavigation().isDone())v.getNavigation().stop();
        Path path=v.getNavigation().createPath(dest,0);
        if(path==null||!path.canReach()){
            if(activeTick%10==0)log("path_probe_failed","tick",Integer.toString(activeTick),
                "segment",step,"target",dest.toShortString());return false;
        }
        for(int k=0;k<path.getNodeCount();k++){
            var node=path.getNode(k);
            log("planned_path_node","segment",step,"index",Integer.toString(k),
                "x",Integer.toString(node.x),"y",Integer.toString(node.y),"z",Integer.toString(node.z));
        }
        if(!v.getNavigation().moveTo(path,.48))return false;
        lastPathValid=true;grants++;
        log("route_granted","tick",Integer.toString(activeTick),"segment",step,
            "target",dest.toShortString(),"nodes",Integer.toString(path.getNodeCount()));
        return true;
    }
    private boolean sameCell(Villager v,BlockPos p){
        return v.blockPosition().equals(p)&&Math.hypot(v.getX()-p.getX()-.5,v.getZ()-p.getZ()-.5)<=.56
            &&Math.abs(v.getY()-p.getY())<=.35;
    }
    private boolean doorClear(){
        Villager v=worker();if(v==null)return false;
        AABB volume=new AABB(door.getX()-.02,door.getY()-.02,door.getZ()-.02,
            door.getX()+1.02,door.getY()+2.02,door.getZ()+1.02);
        return !v.getBoundingBox().intersects(volume)&&!observer.getBoundingBox().intersects(volume);
    }
    private List<Display.BlockDisplay> displays(){
        return level.getEntitiesOfClass(Display.BlockDisplay.class,area(anchor),
            e->e.entityTags().contains(tag));
    }
    private boolean createScaffold(){
        if(!level.getBlockState(scaffoldCell).isAir())return false;
        // Minecraft 26.3 block-state NBT uses `id` (not legacy `Name`).
        String command="summon minecraft:block_display "+scaffoldCell.getX()+" "+scaffoldCell.getY()+" "+scaffoldCell.getZ()
            +" {block_state:{id:\"minecraft:scaffolding\"},Tags:[\""+tag+"\"]}";
        level.getServer().getCommands().performPrefixedCommand(
            level.getServer().createCommandSourceStack().withLevel(level),command);
        List<Display.BlockDisplay> list=displays();
        if(list.size()!=1)return false;
        visualCreated++;displaySeen=true;
        log("scaffold_display_spawned","tick",Integer.toString(activeTick),
            "entity_uuid",list.get(0).getUUID().toString(),"display_count",Integer.toString(list.size()),
            "world_block_still_air",Boolean.toString(level.getBlockState(scaffoldCell).isAir()));
        return level.getBlockState(scaffoldCell).isAir();
    }
    private boolean removeScaffold(String reason){
        int count=0;for(Display.BlockDisplay e:displays()){e.discard();count++;}
        visualRemoved+=count;
        log("scaffold_removed","reason",reason,"count",Integer.toString(count),
            "air_after",Boolean.toString(level.getBlockState(scaffoldCell).isAir()));
        return count>0&&displays().isEmpty()&&level.getBlockState(scaffoldCell).isAir();
    }
    private void moveVertical(Villager v,double desired){
        double before=v.getY();double d=Math.max(-.12,Math.min(.12,desired-before));
        v.move(MoverType.SELF,new Vec3(0,d,0));
        manualMoves++;
        log("collision_aware_flight_tick","tick",Integer.toString(activeTick),
            "requested_dy",fmt(d),"moved_dy",fmt(v.getY()-before),"y",fmt(v.getY()),
            "block_collision_or_clamp",Boolean.toString(Math.abs((v.getY()-before)-d)>.025));
    }
    private boolean collisionFreeWorkCell(Villager v){
        AABB area=new AABB(workCell);
        return level.getBlockState(workCell).isAir()&&!v.getBoundingBox().intersects(area);
    }
    private void freeze(Villager v){
        v.getNavigation().stop();v.setNoAi(true);v.setDeltaMovement(Vec3.ZERO);
    }
    private void beginExit(Villager v){
        v.setNoGravity(false);v.setNoAi(true);v.setDeltaMovement(Vec3.ZERO);
        phase=6;log("exit_requested","tick",Integer.toString(activeTick),
            "worker_y",fmt(v.getY()),"scaffold_still_present",Boolean.toString(!displays().isEmpty()));
    }
    void tick(){
        if(complete)return;
        if(restTick>0){
            if(--restTick==0){
                cleanup();caseIndex++;stage=caseIndex==2?3:2;
                if(caseIndex>=TESTS.length){
                    runId=UUID.randomUUID().toString();
                    log("suite_complete","tests",String.join(",",TESTS),
                        "outcomes",String.join(",",outcomes),
                        "scope","shaft_preconditions_only_not_real_lift_integration",
                        "previous_tests_rerun","false");flush();complete=true;
                    say("A3 SHAFT_LANDING KLAR. Stang Minecraft for autoexport.");
                }else setup();
            }return;
        }
        if(pauseTick<PAUSE){pauseTick++;return;}
        if(!started){started=true;log("observation_finished","tick","0");say(TESTS[caseIndex]+" startar.");return;}
        activeTick++;
        if(observer.level()!=level||!observer.isAlive()) {finish("INCONCLUSIVE_OBSERVER_GONE");return;}
        if(!level.hasChunkAt(door)||!level.hasChunkAt(inside)||!level.hasChunkAt(workCell)){
            finish("INCONCLUSIVE_CHUNK_UNLOADED");return;
        }
        Villager v=worker();if(v==null){finish("INCONCLUSIVE_WORKER_MISSING");return;}
        if(!doorMatches(doorOpen)){finish("INCONCLUSIVE_DOOR_CHANGED_EXTERNALLY");return;}
        if(level.getEntitiesOfClass(LivingEntity.class,area(anchor),
            e->e.isAlive()&&!e.getUUID().equals(observer.getUUID())&&!e.getUUID().equals(workerId)).size()>0){
            foreignTicks++;finish("INCONCLUSIVE_FOREIGN_MOB");return;
        }
        double step=Math.sqrt(Math.pow(v.getX()-priorX,2)+Math.pow(v.getY()-priorY,2)+
            Math.pow(v.getZ()-priorZ,2));
        maxStep=Math.max(maxStep,step);maximumY=Math.max(maximumY,v.getY());
        if(v.getNavigation().getPath()!=null&&!v.getNavigation().isDone())cancelExternalBrain(v);
        // Record both directions of actual traversal through the door volume.
        if(v.getX()<door.getX()-.15)wasBeforeDoor=true;
        if(v.getBoundingBox().intersects(new AABB(door)))wasInDoor=true;
        if(v.getX()>door.getX()+1.2)wasBeyondDoor=true;
        if(wasBeforeDoor&&wasInDoor&&wasBeyondDoor&&crossings==0){
            crossings++;log("shaft_entry_confirmed","tick",Integer.toString(activeTick),
                "pos",xyz(v),"door_open",Boolean.toString(doorMatches(true)));
        }
        if(stage>=2&&!displayCrossed&&displaySeen&&v.getX()>scaffoldCell.getX()+1.05&&
           !displays().isEmpty()&&level.getBlockState(scaffoldCell).isAir()){
            displayCrossed=true;
            log("visual_scaffold_physically_traversed","tick",Integer.toString(activeTick),
                "builder_pos",xyz(v),"world_scaffold_block_air","true",
                "visible_display_entity_count",Integer.toString(displays().size()));
        }
        if(entryReached&&v.getX()>door.getX()+1.2)wasBeyondReturn=true;
        if(entryReached&&v.getBoundingBox().intersects(new AABB(door)))wasInReturnDoor=true;
        if(entryReached&&v.getX()<door.getX()-.15)wasOutsideDoor=true;
        if(wasBeyondReturn&&wasInReturnDoor&&wasOutsideDoor&&returnCrossings==0){
            returnCrossings++;log("shaft_exit_confirmed","tick",Integer.toString(activeTick),
                "pos",xyz(v),"door_open",Boolean.toString(doorMatches(true)));
        }
        if(stage==0){
            // Deliberately model an unsafe elevator-cabin lease. No door opening or grant.
            if(activeTick==1)log("mock_lift_access_decision","status","DENIED",
                "reason","cabin_not_isolated_or_stationary","door_locked","true");
            if(activeTick>=45){
                if(doorMatches(false)&&grants==0&&crossings==0&&sameCell(v,outside))
                    finish("PASS_MOCK_UNSAFE_SHAFT_ACCESS_DENIED");
                else finish("FAIL_UNSAFE_SHAFT_ACCESS_ALLOWED");
            }
        }else if(phase==0){
            // Open the controlled door before the route is calculated.
            if(!setDoor(true,"owned_shaft_access_before_entry")){
                finish("DOOR_OPEN_FAILED");return;
            }
            if(stage>=2&&!createScaffold()){
                finish("SCAFFOLD_DISPLAY_SPAWN_OR_NOCOLLISION_FAILED");return;
            }
            v.setNoAi(false);phase=1;
            log("access_lease_granted","tick",Integer.toString(activeTick),
                "mock_cabin_isolated","true","door_open","true","scaffold_visual_only",Boolean.toString(stage>=2));
        }else if(phase==1){
            if(request(v,inside,"shaft_entry")){phase=2;stuck=0;}
        }else if(phase==2){
            if(sameCell(v,inside)&&crossings==1){
                entryReached=true;freeze(v);phase=3;stuck=0;
                log("worker_entered_work_volume","tick",Integer.toString(activeTick),"pos",xyz(v));
            }else if(v.getNavigation().isDone()){
                stuck++;if(stuck>=22){finish("ENTRY_PATH_FINISHED_BEFORE_WORK_VOLUME");return;}
            }else stuck=0;
        }else if(phase==3){
            if(stage==1){
                if(++stuck>=15){workCompleted=true;beginExit(v);}
            }else{
                v.setNoGravity(true);phase=4;stuck=0;
                log("bounded_flight_begin","tick",Integer.toString(activeTick),
                    "from",xyz(v),"collision_enforced","true","teleport_used","false");
            }
        }else if(phase==4){
            // Keep movement in the 1-block shaft lane and move at <= 0.12 block/tick.
            double target=inside.getY()+(stage==2?2.4:1.32);
            moveVertical(v,target);flyUpTicks++;
            if(Math.abs(v.getX()-(inside.getX()+.5))>.66||Math.abs(v.getZ()-(inside.getZ()+.5))>.66){
                finish("FLIGHT_LEFT_WORK_VOLUME");return;
            }
            if(v.getY()>=target-.02){
                if(stage==3){
                    abortIssued=true;log("work_abort_injected","tick",Integer.toString(activeTick),
                        "pos",xyz(v),"before_block_placement","true");
                }else{
                    double reach=v.position().distanceTo(Vec3.atCenterOf(workCell));
                    if(!collisionFreeWorkCell(v)||reach>4.5){
                        log("unsafe_work_volume_refused","distance",fmt(reach),
                            "work_cell",workCell.toShortString());
                        finish("WORK_TARGET_OCCUPIED_TOO_FAR_OR_CHANGED");return;
                    }
                    // The only material construction in the test is an explicitly owned work cell.
                    owned.add(workCell);ownedStates.add(Blocks.GLASS.defaultBlockState());
                    if(!level.setBlockAndUpdate(workCell,Blocks.GLASS.defaultBlockState())||
                        !level.getBlockState(workCell).is(Blocks.GLASS)){
                        finish("PHYSICAL_WORK_BLOCK_WRITE_FAILED");return;
                    }
                    placed++;workCompleted=true;
                    log("elevated_work_placed","tick",Integer.toString(activeTick),
                        "work_cell",workCell.toShortString(),"builder_pos",xyz(v),
                        "builder_box_outside_work_cell","true","scaffold_collisionless","true",
                        "reach_distance",fmt(reach));
                }
                phase=5;
            }
        }else if(phase==5){
            moveVertical(v,inside.getY());flyDownTicks++;
            if(v.getY()<=inside.getY()+.02){
                // Differential: QH0 restarts the vanilla entity tick/AI first;
                // QH1/QH2 keep AI frozen while contact is acquired by Entity.move.
                // Neither mode teleports or writes a fake onGround flag.
                v.setNoGravity(false);
                v.setDeltaMovement(Vec3.ZERO);
                if(caseIndex==0)v.setNoAi(false);
                else v.setNoAi(true);
                phase=6;stuck=0;
                log("worker_returned_to_floor","tick",Integer.toString(activeTick),"pos",xyz(v),
                    "aborted",Boolean.toString(abortIssued),"scaffold_present",Boolean.toString(!displays().isEmpty()),
                    "landing_mode",caseIndex==0?"AI_GRAVITY":"COLLISION_CONTACT",
                    "on_ground",Boolean.toString(v.onGround()),"no_ai",Boolean.toString(v.isNoAi()));
            }
        }else if(phase==6){
            // v24 failed here with the worker at floor Y but AI disabled and
            // onGround=false for 29 consecutive ticks. Probe two independent
            // legal contact handoffs; do not force the ground flag or teleport.
            if(caseIndex>0&&!v.onGround()){
                double previous=v.getY();
                v.move(MoverType.SELF,new Vec3(0,-.08,0));
                landingProbes++;
                if(landingProbes<=12||v.onGround()){
                    log("landing_contact_probe","tick",Integer.toString(activeTick),
                        "requested_dy","-0.080","actual_dy",fmt(v.getY()-previous),
                        "on_ground_after",Boolean.toString(v.onGround()),
                        "floor_solid",Boolean.toString(level.getBlockState(v.blockPosition().below()).isSolid()),
                        "no_ai",Boolean.toString(v.isNoAi()));
                }
                if(v.getY()<inside.getY()-.025){
                    finish("LANDING_PROBE_DROPPED_BELOW_FLOOR");return;
                }
            }
            if(!v.onGround()){
                stuck++;
                if(stuck>28){finish("WORKER_NOT_GROUNDED_FOR_EXIT");return;}
            }else{
                groundedTick=activeTick;
                v.setNoAi(false);phase=7;stuck=0;
                log("grounded_handoff_confirmed","tick",Integer.toString(activeTick),
                    "pos",xyz(v),"contact_probes",Integer.toString(landingProbes),
                    "landing_mode",caseIndex==0?"AI_GRAVITY":"COLLISION_CONTACT");
            }
        }else if(phase==7){
            if(request(v,outside,"shaft_exit")){phase=8;stuck=0;}
        }else if(phase==8){
            if(sameCell(v,outside)&&returnCrossings==1){
                exitReached=true;freeze(v);phase=9;stuck=0;
                log("worker_exited_safely","tick",Integer.toString(activeTick),"pos",xyz(v));
            }else if(v.getNavigation().isDone()){
                stuck++;if(stuck>=22){finish("EXIT_PATH_FINISHED_BEFORE_SAFE_RETURN");return;}
            }else stuck=0;
        }else if(phase==9){
            if(!doorClear()){stuck++;if(stuck>45){finish("DOOR_VOLUME_NOT_CLEAR");return;}}
            else if(stuck++>=6){
                if(stage>=2&&!removeScaffold("worker_safely_outside")){
                    finish("SCAFFOLD_CLEANUP_FAILED");return;
                }
                if(!setDoor(false,"safe_egress_confirmed")){finish("DOOR_CLOSE_FAILED");return;}
                finish(verdict());return;
            }
        }
        if(stage>=2){
            scaffoldRemainsAir &=level.getBlockState(scaffoldCell).isAir();
            if(!scaffoldRemainsAir){finish("SCAFFOLD_VISUAL_WROTE_REAL_BLOCK");return;}
        }
        if(step>1.2){finish("UNEXPECTED_POSITION_JUMP");return;}
        priorX=v.getX();priorY=v.getY();priorZ=v.getZ();
        Path p=v.getNavigation().getPath();
        log("worker_tick","tick",Integer.toString(activeTick),"phase",Integer.toString(phase),
            "pos",xyz(v),"path_target",v.getNavigation().getTargetPos()==null?"null":v.getNavigation().getTargetPos().toShortString(),
            "path_node",p==null?"-1":Integer.toString(p.getNextNodeIndex()),
            "path_done",Boolean.toString(v.getNavigation().isDone()),
            "on_ground",Boolean.toString(v.onGround()),"door_open",Boolean.toString(doorOpen),
            "scaffold_display_count",Integer.toString(displays().size()));
        if(activeTick>=MAX_TICKS)finish("TIMEOUT_SHAFT_CYCLE");
    }
    private String verdict(){
        Villager v=worker();
        if(v==null)return "WORKER_MISSING_AT_COMPLETION";
        if(!entryReached||crossings!=1||!exitReached||returnCrossings!=1)return "MISSING_PHYSICAL_ENTRY_OR_EGRESS";
        if(!doorMatches(false)||doorOpens!=1||doorCloses!=1)return "ACCESS_DOOR_NOT_RESTORED";
        if(!sameCell(v,outside)||grants!=2)return "INVALID_EXACT_EXIT_OR_MOVEMENT_GRANT";
        if(maxStep>1.2)return "UNEXPECTED_POSITION_JUMP";
        if(stage>=2){
            if(!displaySeen||!displayCrossed||visualCreated!=1||visualRemoved!=1||!displays().isEmpty()||!scaffoldRemainsAir)
                return "SCAFFOLD_VISUAL_LIFECYCLE_UNVERIFIED";
            if(flyUpTicks<8||flyDownTicks<8||manualMoves<16||maximumY<inside.getY()+1.15)
                return "CONTROLLED_FLIGHT_NOT_EXERCISED";
            if(stage==2&&(!workCompleted||placed!=1||!level.getBlockState(workCell).is(Blocks.GLASS)))
                return "ELEVATED_WORK_NOT_COMMITTED";
            if(stage==3&&(!abortIssued||placed!=0||!level.getBlockState(workCell).isAir()))
                return "ABORT_DID_NOT_CANCEL_WORK";
        }
        if(groundedTick<=0)return "GROUNDING_NOT_VERIFIED";
        if(caseIndex>0&&landingProbes==0)return "CONTACT_PROBE_NOT_EXERCISED";
        return caseIndex==0?"PASS_AI_GRAVITY_HANDOFF_WORK_EXIT":
            caseIndex==1?"PASS_COLLISION_CONTACT_HANDOFF_WORK_EXIT":
            "PASS_COLLISION_CONTACT_ABORT_EGRESS";
    }
    private void finish(String status){
        if(complete||restTick>0)return;
        if(errorIo)status="INCONCLUSIVE_EVIDENCE_IO";
        outcomes[caseIndex]=status;
        log("stage_metrics","test",TESTS[caseIndex],"status",status,
            "ticks",Integer.toString(activeTick),"mock_lift_only","true",
            "entry_crossings",Integer.toString(crossings),"exit_crossings",Integer.toString(returnCrossings),
            "granted_routes",Integer.toString(grants),"door_opens",Integer.toString(doorOpens),
            "door_closes",Integer.toString(doorCloses),"door_halves_closed",Boolean.toString(doorMatches(false)),
            "visual_scaffolds_created",Integer.toString(visualCreated),
            "visual_scaffolds_removed",Integer.toString(visualRemoved),
            "scaffold_world_cell_never_solid",Boolean.toString(scaffoldRemainsAir),
            "visual_scaffold_physically_traversed",Boolean.toString(displayCrossed),
            "manual_collision_aware_moves",Integer.toString(manualMoves),
            "flight_up_ticks",Integer.toString(flyUpTicks),"flight_down_ticks",Integer.toString(flyDownTicks),
            "max_worker_y",fmt(maximumY),"max_step",fmt(maxStep),
            "work_block_placements",Integer.toString(placed),"abort_injected",Boolean.toString(abortIssued),
            "landing_mode",caseIndex==0?"AI_GRAVITY":"COLLISION_CONTACT",
            "landing_contact_probes",Integer.toString(landingProbes),
            "grounded_handoff_tick",Integer.toString(groundedTick),
            "brain_memory_erases",Integer.toString(aiErases),"foreign_mob_ticks",Integer.toString(foreignTicks),
            "no_teleport_used","true","real_lift_integration_verified","false");
        log("result","test",TESTS[caseIndex],"status",status,
            "scope","D1_shaft_preconditions_not_real_lift_or_final_acceptance");
        flush();Villager v=worker();if(v!=null)freeze(v);
        say(TESTS[caseIndex]+": "+status);
        restTick=REST;
    }
    private void cleanup(){
        Villager v=worker();if(v!=null)v.discard();workerId=null;
        int visuals=0;for(Display.BlockDisplay d:displays()){d.discard();visuals++;}
        int cleared=0,alreadyAir=0,conflict=0;
        for(int i=0;i<owned.size();i++){
            BlockPos p=owned.get(i);
            if(!level.hasChunkAt(p)){conflict++;continue;}
            BlockState state=level.getBlockState(p);
            if(state.isAir()){alreadyAir++;continue;}
            if(state.is(ownedStates.get(i).getBlock())){
                if(level.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState()))cleared++;else conflict++;
            }else conflict++;
        }
        owned.clear();ownedStates.clear();
        // Cleanup is site-scoped; never kill unrelated mobs, never erase other structures.
        int dropsBefore=0,dropsAfter=0;
        for(ItemEntity drop:level.getEntitiesOfClass(ItemEntity.class,area(anchor))){
            dropsBefore+=drop.getItem().getCount();drop.discard();
        }
        dropsAfter=level.getEntitiesOfClass(ItemEntity.class,area(anchor)).size();
        int invBefore=0,invAfter=0;
        for(int i=0;i<observer.getInventory().getContainerSize();i++)
            invBefore+=observer.getInventory().getItem(i).getCount();
        observer.getInventory().clearContent();observer.containerMenu.setCarried(ItemStack.EMPTY);
        for(int i=0;i<observer.getInventory().getContainerSize();i++)
            invAfter+=observer.getInventory().getItem(i).getCount();
        log("fixture_cleanup","blocks_removed",Integer.toString(cleared),"already_air",Integer.toString(alreadyAir),
            "unrecognized_or_unloaded",Integer.toString(conflict),"remaining_visuals",Integer.toString(displays().size()),
            "display_forced_cleanup_count",Integer.toString(visuals),"dropped_items_before",Integer.toString(dropsBefore),
            "dropped_items_after",Integer.toString(dropsAfter),"inventory_before",Integer.toString(invBefore),
            "inventory_after",Integer.toString(invAfter));flush();
    }
    private static String fmt(double v){return String.format(Locale.ROOT,"%.3f",v);}
    private static String xyz(Entity e){return fmt(e.getX())+","+fmt(e.getY())+","+fmt(e.getZ());}
    private void say(String message){observer.sendSystemMessage(Component.literal("A3 SHAFT: "+message));}
    private void log(String event,String...kv){
        if(runId==null)return;
        StringBuilder b=new StringBuilder("{\"schema\":12,\"suite\":\""+SUITE+"\",\"run_id\":\""+runId+
            "\",\"event\":\""+event+"\",\"time\":\""+Instant.now()+"\"");
        for(int i=0;i+1<kv.length;i+=2)b.append(",\"").append(kv[i]).append("\":\"")
            .append(kv[i+1].replace("\\","\\\\").replace("\"","\\\"")).append('"');
        pending.append(b).append("}\n");lines++;
        if(lines>=100||event.equals("result")||event.equals("suite_complete")||event.equals("setup_refused"))flush();
    }
    private void flush(){
        if(lines==0)return;
        try{
            java.nio.file.Path folder=java.nio.file.Path.of("sbt-a3-evidence");Files.createDirectories(folder);
            Files.writeString(folder.resolve("events-"+runId+".jsonl"),pending.toString(),
                StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.APPEND);
            pending.setLength(0);lines=0;
        }catch(IOException ex){errorIo=true;say("Evidensskrivning misslyckades: "+ex.getMessage());}
    }
}
