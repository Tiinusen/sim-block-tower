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

/**
 * Disposable D1 M1 probe. No production controllers, global mob rules, timeouts that teleport,
 * or fake scaffold-path links. Owns only its small test fixtures and test NPCs.
 * The sweep explicitly INJECTS NPC positions to measure a collision boundary;
 * it must never be used as an NPC movement/route acceptance test.
 */
final class A3WorksiteSuite {
    private static final int OBSERVE_TICKS = 100;
    private static final int MAX_ACTIVE_TICKS = 400;
    private static final int SWEEP_TRIALS_PER_SAMPLE = 8;
    private static final double SWEEP_STEP = 0.05;
    private static final String[] NAMES = {
            "M0_single_door_close", "M1_two_npcs_one_door", "M2_elevated_worksite_released",
            "M3_bounded_collision_sweep"};

    private final ServerPlayer player;
    private final ServerLevel level;
    private final BlockPos anchor;
    private final ArrayList<BlockPos> fixtureBlocks = new ArrayList<>();
    private final ArrayList<UUID> npcIds = new ArrayList<>();
    private final String[] results = {"NOT_RUN", "NOT_RUN", "NOT_RUN", "NOT_RUN"};
    private int stage;
    private int phaseTick;
    private int activeTicks;
    private int restTicks;
    private int openTicks;
    private int doorClearTicks;
    private int maxStationaryTicks;
    private int currentStationaryTicks;
    private int sweepAxis;
    private int sweepStep;
    private int sweepBlocked;
    private int sweepAllowed;
    private int sweepWrong;
    private final double[] firstClear = {Double.NaN, Double.NaN, Double.NaN};
    private boolean done;
    private boolean running;
    private boolean failedSetup;
    private boolean evidenceFailed;
    private boolean doorEverOpen;
    private boolean doorClosedAfter;
    private boolean preWriteDenied;
    private boolean postWriteCommitted;
    private boolean[] arrived = new boolean[2];
    private int[] arrivedStreak = new int[2];
    private double[] lastX = new double[2];
    private BlockPos door;
    private BlockPos workCell;
    private BlockPos[] goals = new BlockPos[2];
    private String runId;

    private A3WorksiteSuite(ServerPlayer player, BlockPos anchor) {
        this.player = player;
        this.level = player.level();
        this.anchor = anchor;
    }

    static A3WorksiteSuite start(ServerPlayer p) {
        ServerLevel level = p.level();
        BlockPos current = p.blockPosition();
        int[][] offsets = {{8,8}, {24,8}, {-24,8}, {8,-24}, {36,-8}, {-36,-8},
                {24,-24}, {-24,24}, {40,24}, {-40,24}, {8,36}, {-8,-36}};
        for (int[] offset : offsets) {
            BlockPos sample = new BlockPos(current.getX()+offset[0], current.getY(), current.getZ()+offset[1]);
            if (!level.hasChunkAt(sample)) continue;
            BlockPos anchor = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sample);
            if (!available(level, anchor, p, false)) continue;
            A3WorksiteSuite suite = new A3WorksiteSuite(p, anchor);
            if (!suite.beginStage()) return null;
            suite.tell("A3 M1: 4 nya scenarier med ETT kommando. Bana och NPC pa plats i 5 s fore varje start.");
            return suite;
        }
        p.sendSystemMessage(Component.literal("A3 M1: ingen orord, fri yta i laddade chunks. Flytta till superflat, inget har andrats."));
        return null;
    }

    boolean finished() { return done; }

    private static boolean available(ServerLevel level, BlockPos anchor, ServerPlayer player, boolean goldMarker) {
        for (int x=1;x<=13;x++) for (int z=3;z<=8;z++) {
            BlockPos ground = anchor.offset(x,0,z);
            if (!level.hasChunkAt(ground) || !level.getBlockState(ground.below()).isSolid()) return false;
            for (int y=0;y<=8;y++) {
                BlockPos cell = ground.above(y);
                if (!level.getBlockState(cell).isAir()) {
                    if (!(goldMarker && x==3 && z==3 && y==0 && level.getBlockState(cell).is(Blocks.GOLD_BLOCK)))
                        return false;
                }
            }
        }
        AABB area = new AABB(anchor.getX()+1,anchor.getY(),anchor.getZ()+3,
                anchor.getX()+14,anchor.getY()+9,anchor.getZ()+9);
        return level.getEntitiesOfClass(LivingEntity.class,area,e -> e.isAlive()
                && !e.getUUID().equals(player.getUUID())).isEmpty();
    }

    private boolean beginStage() {
        if (!fixtureBlocks.isEmpty() || !npcIds.isEmpty()) eraseOwned();
        this.runId = UUID.randomUUID().toString();
        this.phaseTick = 0; this.activeTicks = 0; this.restTicks = 0;
        this.openTicks=0; this.doorClearTicks=0;
        this.currentStationaryTicks=0; this.maxStationaryTicks=0;
        this.sweepAxis=0; this.sweepStep=0; this.sweepBlocked=0; this.sweepAllowed=0; this.sweepWrong=0;
        for (int i=0;i<3;i++) firstClear[i]=Double.NaN;
        this.evidenceFailed=false;this.failedSetup=false;this.running=false;
        this.doorEverOpen=false;this.doorClosedAfter=false;
        this.preWriteDenied=false;this.postWriteCommitted=false;
        this.arrived=new boolean[2];this.arrivedStreak=new int[2];
        this.goals=new BlockPos[2];this.door=null;this.workCell=null;
        // All stages use the same fixed anchor; no position read from the flying observer.
        if (!available(level,anchor,player,false)) {
            log("setup_refused","reason","fixture_area_not_empty_or_foreign_mob_present");
            tell("A3 M1: testytan upptagen. Avbryter utan att skriva over block.");
            done=true;return false;
        }
        if (!put(anchor.offset(3,0,3),Blocks.GOLD_BLOCK.defaultBlockState())) return setupFail("marker_write");
        boolean ok;
        if(stage<=1) ok=buildDoorCourse();
        else ok=buildRoofCourse();
        if(!ok) return setupFail("fixture_write");
        if(stage<=1) {
            if (!spawn(anchor.offset(stage==1?4:2,0,5),"A3 M1 leading NPC")) return setupFail("npc_spawn_1");
            goals[0]=anchor.offset(stage==1?12:11,0,5);
            if(stage==1) {
                if (!spawn(anchor.offset(2,0,5),"A3 M1 following NPC")) return setupFail("npc_spawn_2");
                goals[1]=anchor.offset(10,0,5);
            }
        } else {
            workCell=anchor.offset(9,5,5);
            if (!spawn(workCell,"A3 M1 roof worksite NPC")) return setupFail("npc_spawn_roof");
            goals[0]=anchor.offset(12,5,5);
            // Before departure the NPC really occupies the target cell.
            preWriteDenied = "occupied".equals(writeDecision(workCell));
            log("worksite_initial","cell",workCell.toShortString(),"blocked",Boolean.toString(preWriteDenied),
                    "npc_bbox",bounds(firstNpc()),"roof_support_real","true");
        }
        log("stage_setup","stage",Integer.toString(stage),"name",NAMES[stage],
                "anchor",anchor.toShortString(),"player_position",player.blockPosition().toShortString(),
                "fixture_blocks",Integer.toString(fixtureBlocks.size()),"npc_count",Integer.toString(npcIds.size()),
                "observation_ticks",Integer.toString(OBSERVE_TICKS),"stage_type",stage==3?"INJECTED_COLLISION_SWEEP":"VANILLA_MOVEMENT");
        tell("A3 " + NAMES[stage] + ": bana + NPC klara. 5 s observationspaus innan start.");
        return true;
    }

    private boolean setupFail(String reason) {
        log("result","status","INCONCLUSIVE_SETUP","reason",reason);
        tell("A3 M1: fixturefel ("+reason+"). Skicka evidens; avbryter for att skydda testvarlden.");
        eraseOwned();
        done=true;return false;
    }

    private boolean put(BlockPos pos,BlockState desired) {
        if(!level.hasChunkAt(pos) || !level.getBlockState(pos).isAir()) return false;
        fixtureBlocks.add(pos); // track before attempting mutation; never overwrite unknown blocks
        return level.setBlockAndUpdate(pos,desired) && level.getBlockState(pos).equals(desired);
    }

    private boolean buildDoorCourse() {
        for(int x=1;x<=13;x++) for(int y=0;y<=2;y++) {
            if(!put(anchor.offset(x,y,4),Blocks.STONE_BRICKS.defaultBlockState())) return false;
            if(!put(anchor.offset(x,y,6),Blocks.STONE_BRICKS.defaultBlockState())) return false;
        }
        for(int y=0;y<=2;y++) {
            if(!put(anchor.offset(1,y,5),Blocks.STONE_BRICKS.defaultBlockState()))return false;
            if(!put(anchor.offset(13,y,5),Blocks.STONE_BRICKS.defaultBlockState()))return false;
        }
        door=anchor.offset(7,0,5);
        BlockState lower=Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING,Direction.EAST)
                .setValue(DoorBlock.HALF,net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER)
                .setValue(DoorBlock.OPEN,false);
        if(!put(door,lower))return false;
        return put(door.above(),lower.setValue(DoorBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
    }

    private boolean buildRoofCourse() {
        // F0's roof is real load-bearing deck at Y+4; F1 has no separate full floor.
        for(int x=7;x<=12;x++) for(int z=4;z<=6;z++)
            if(!put(anchor.offset(x,4,z),Blocks.RAW_COPPER_BLOCK.defaultBlockState()))return false;
        for(int y=0;y<=3;y++) {
            if(!put(anchor.offset(7,y,4),Blocks.STONE_BRICKS.defaultBlockState()))return false;
            if(!put(anchor.offset(12,y,6),Blocks.STONE_BRICKS.defaultBlockState()))return false;
        }
        return true;
    }

    private boolean spawn(BlockPos at,String name) {
        if(!level.getBlockState(at).isAir() || !level.getBlockState(at.above()).isAir()
                || !level.getBlockState(at.below()).isSolid())return false;
        Villager v=new Villager(EntityTypes.VILLAGER,level);
        v.setPos(at.getX()+0.5,at.getY(),at.getZ()+0.5);
        v.setCustomName(Component.literal(name));
        v.setPersistenceRequired();
        v.addTag("sbta3-m1-"+runId);
        if(!level.addFreshEntity(v))return false;
        npcIds.add(v.getUUID());
        v.setNoAi(true);
        log("npc_spawn","uuid",v.getUUID().toString(),"pos",point(v),"bbox",bounds(v),"ai_paused","true");
        return true;
    }

    void tick() {
        if(done)return;
        if(player.level()!=level || !player.isAlive()) {
            finish("INCONCLUSIVE_PLAYER_UNAVAILABLE");return;
        }
        if(restTicks>0) {
            if(--restTicks==0) {
                stage++;
                if(stage>=NAMES.length) {
                    eraseOwned(); // final fixture too; never leave the last course in the test world
                    log("suite_complete","stages",String.join(",",NAMES),
                            "outcomes",String.join(",",results),"all_runtime_verified","false");
                    tell("A3 M1_SUITE KLAR: "+String.join(" / ",results)+". Exportera EN ZIP.");
                    done=true;
                } else beginStage();
            }
            return;
        }
        phaseTick++;
        if(phaseTick<=OBSERVE_TICKS) {
            int remaining=OBSERVE_TICKS-phaseTick;
            if(remaining%20==0)
                player.sendSystemMessage(Component.literal("A3 "+NAMES[stage]+" | START OM "+((remaining+19)/20)+" s"),true);
            return;
        }
        if(!running) {
            running=true;
            activeTicks=0;
            if(stage!=3)for(UUID id:npcIds) {
                Villager v=npc(id);
                if(v!=null){v.setNoAi(false);v.getNavigation().setCanOpenDoors(true);}
            }
            log("observation_ended","stage",NAMES[stage],"start_now","true", "camera_position",player.blockPosition().toShortString());
            player.sendSystemMessage(Component.literal("A3 "+NAMES[stage]+" | START NU!"),true);
            return;
        }
        activeTicks++;
        if(!foreignMobsGone()) {finish("INCONCLUSIVE_ENVIRONMENT");return;}
        if(stage==3) tickSweep(); else tickNavigation();
        if(!done && restTicks==0 && activeTicks>=MAX_ACTIVE_TICKS)finish("TIMEOUT_NOT_VERIFIED");
    }

    private boolean foreignMobsGone() {
        AABB area=new AABB(anchor.getX()+1,anchor.getY(),anchor.getZ()+3,
                anchor.getX()+14,anchor.getY()+9,anchor.getZ()+9);
        List<LivingEntity> aliens=level.getEntitiesOfClass(LivingEntity.class,area,
                e->e.isAlive()&&!e.getUUID().equals(player.getUUID())&&!npcIds.contains(e.getUUID()));
        if(aliens.isEmpty())return true;
        log("environment_interference","mobs",Integer.toString(aliens.size()),
                "first_type",aliens.getFirst().getType().toString());
        return false;
    }

    private void tickNavigation() {
        for(int i=0;i<npcIds.size();i++) {
            Villager v=npc(npcIds.get(i));
            if(v==null){finish("INCONCLUSIVE_NPC_MISSING");return;}
            if(activeTicks==(i==0?2:12)) {
                Path candidate=v.getNavigation().createPath(goals[i],1);
                logPath(i,candidate);
                v.getBrain().setMemory(MemoryModuleType.WALK_TARGET,new WalkTarget(goals[i],0.8F,1));
                log("walk_target_requested","npc",Integer.toString(i),"target",goals[i].toShortString(),
                        "brain_present",Boolean.toString(v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent()));
            }
            double dx=activeTicks<=2?0:Math.abs(v.getX()-lastX[i]);
            if(activeTicks>14 && dx<0.007 && !arrived[i]) {
                currentStationaryTicks++;
                maxStationaryTicks=Math.max(maxStationaryTicks,currentStationaryTicks);
            } else currentStationaryTicks=0;
            lastX[i]=v.getX();
            double dist=Math.hypot(v.getX()-(goals[i].getX()+0.5),v.getZ()-(goals[i].getZ()+0.5));
            if(dist<=1.20 && Math.abs(v.getY()-goals[i].getY())<=0.35)arrivedStreak[i]++;
            else arrivedStreak[i]=0;
            if(arrivedStreak[i]>=2&&!arrived[i]) {
                arrived[i]=true;
                log("npc_arrived","npc",Integer.toString(i),"tick",Integer.toString(activeTicks),"pos",point(v));
                v.setNoAi(true); // stop the FIRST-arrival regression, not a teleport
            }
            Path path=v.getNavigation().getPath();
            if(activeTicks%1==0)log("npc_route_tick","npc",Integer.toString(i),"tick",Integer.toString(activeTicks),
                    "pos",point(v),"x",fmt(v.getX()),"y",fmt(v.getY()),"z",fmt(v.getZ()),
                    "path_node",path==null?"-1":Integer.toString(path.getNextNodeIndex()),
                    "on_ground",Boolean.toString(v.onGround()),"at_goal",Boolean.toString(arrived[i]));
        }
        if(stage<=1) {
            BlockState state=level.getBlockState(door);
            if(state.is(Blocks.OAK_DOOR) && state.getValue(DoorBlock.OPEN)) {
                if(!doorEverOpen)log("door_opened_observed","tick",Integer.toString(activeTicks));
                doorEverOpen=true;openTicks++;
            }
            boolean everyonePassed=true;
            for(UUID id:npcIds) {
                Villager v=npc(id);
                everyonePassed &= v!=null && v.getX()>door.getX()+1.15;
            }
            if(everyonePassed && doorAreaEmpty())doorClearTicks++;
            else doorClearTicks=0;
            if(doorClearTicks>=6&&!doorClosedAfter)closeDoor();
            boolean everyoneArrived=true;
            for(int i=0;i<npcIds.size();i++) everyoneArrived &= arrived[i];
            if(everyoneArrived && doorClosedAfter)finish(!doorEverOpen ? "NO_DOOR_OPEN_OBSERVED"
                    : maxStationaryTicks > 40 ? "ARRIVED_WITH_MOVEMENT_STALL" : "PASS");
        } else if(stage==2) {
            Villager v=firstNpc();
            if(preWriteDenied&&!postWriteCommitted && v!=null && !v.getBoundingBox().intersects(new AABB(workCell))) {
                String decision=writeDecision(workCell);
                if("allowed".equals(decision)) {
                    postWriteCommitted=writeWorkCell();
                    log("worksite_released","tick",Integer.toString(activeTicks),
                            "decision",decision,"physical_write_committed",Boolean.toString(postWriteCommitted),
                            "npc_bbox",bounds(v));
                } else log("worksite_retry_refused","decision",decision);
            }
            if(arrived[0]&&preWriteDenied&&postWriteCommitted)
                finish(maxStationaryTicks > 40 ? "WORKSITE_COMMITTED_WITH_MOVEMENT_STALL" : "PASS");
        }
    }

    private void logPath(int index,Path path) {
        log("route_candidate","npc",Integer.toString(index),"reachable",Boolean.toString(path!=null&&path.canReach()),
                "nodes",Integer.toString(path==null?0:path.getNodeCount()));
        if(path==null)return;
        for(int n=0;n<Math.min(path.getNodeCount(),128);n++)log("planned_route_node",
                "npc",Integer.toString(index),"node",Integer.toString(n),"pos",path.getNodePos(n).toShortString());
    }

    private boolean doorAreaEmpty() {
        AABB doorArea=new AABB(door.getX()-0.05,door.getY(),door.getZ()-0.05,
                door.getX()+1.05,door.getY()+2,door.getZ()+1.05);
        for(UUID id:npcIds) {
            Villager v=npc(id);
            if(v!=null && v.getBoundingBox().intersects(doorArea))return false;
        }
        return !player.getBoundingBox().intersects(doorArea);
    }

    private void closeDoor() {
        BlockState old=level.getBlockState(door);
        if(!old.is(Blocks.OAK_DOOR)) {log("door_close_refused","reason","original_door_missing");return;}
        if(!doorAreaEmpty()) {log("door_close_refused","reason","door_occupied");return;}
        BlockState closed=old.setValue(DoorBlock.OPEN,false);
        boolean updated=level.setBlockAndUpdate(door,closed);
        BlockState low=level.getBlockState(door),up=level.getBlockState(door.above());
        doorClosedAfter=updated && low.is(Blocks.OAK_DOOR) && !low.getValue(DoorBlock.OPEN)
                && up.is(Blocks.OAK_DOOR) && !up.getValue(DoorBlock.OPEN);
        log("door_close_attempt","tick",Integer.toString(activeTicks),"door_free",Boolean.toString(doorAreaEmpty()),
                "bottom_closed",Boolean.toString(low.is(Blocks.OAK_DOOR)&&!low.getValue(DoorBlock.OPEN)),
                "upper_closed",Boolean.toString(up.is(Blocks.OAK_DOOR)&&!up.getValue(DoorBlock.OPEN)),
                "committed",Boolean.toString(doorClosedAfter),"policy","probe_door_access_lease_not_vanilla_autoclose");
    }

    private String writeDecision(BlockPos cell) {
        if(!level.hasChunkAt(cell))return "unloaded";
        if(!level.getBlockState(cell).isAir())return "not_air";
        AABB volume=new AABB(cell);
        if(player.getBoundingBox().intersects(volume))return "observer_in_cell";
        for(UUID id:npcIds) {
            Villager v=npc(id);
            if(v!=null&&v.getBoundingBox().intersects(volume))return "occupied";
        }
        return "allowed";
    }

    private boolean writeWorkCell() {
        if(!"allowed".equals(writeDecision(workCell)))return false;
        if(!fixtureBlocks.contains(workCell)) fixtureBlocks.add(workCell);
        BlockState desired=Blocks.STONE_BRICKS.defaultBlockState();
        return level.setBlockAndUpdate(workCell,desired)&&level.getBlockState(workCell).equals(desired);
    }

    private void tickSweep() {
        Villager v=firstNpc();
        if(v==null){finish("INCONCLUSIVE_NPC_MISSING");return;}
        if(sweepAxis>=3) {
            boolean all=true;
            for(double value:firstClear) all &= !Double.isNaN(value);
            finish(all && sweepWrong==0 && sweepBlocked>0 && sweepAllowed>0 ? "PASS" : "SWEEP_BOUNDARY_NOT_VERIFIED");
            return;
        }
        double distance=sweepStep*SWEEP_STEP;
        double x=workCell.getX()+0.5;
        double z=workCell.getZ()+0.5;
        if(sweepAxis==0)x+=distance;
        if(sweepAxis==1)z+=distance;
        if(sweepAxis==2){x+=distance;z+=distance;}
        v.setPos(x,workCell.getY(),z); // INTENTIONAL controlled injection; never a production movement rule.
        boolean intersects=v.getBoundingBox().intersects(new AABB(workCell));
        String decision=writeDecision(workCell);
        boolean allowed="allowed".equals(decision);
        for(int a=0;a<SWEEP_TRIALS_PER_SAMPLE;a++) {
            if(allowed) sweepAllowed++;else sweepBlocked++;
            if(intersects && allowed)sweepWrong++;
        }
        log("collision_sweep_sample","axis",new String[]{"x","z","diagonal"}[sweepAxis],
                "step",Integer.toString(sweepStep),"offset",fmt(distance),"attempts",Integer.toString(SWEEP_TRIALS_PER_SAMPLE),
                "decision",decision,"intersects_target",Boolean.toString(intersects),"bbox",bounds(v),
                "cell",workCell.toShortString(),"movement_kind","controlled_position_injection_not_pathfinding");
        if(allowed) {
            if(Double.isNaN(firstClear[sweepAxis]))firstClear[sweepAxis]=distance;
            boolean wrote=writeWorkCell();
            log("sweep_first_commit","axis",new String[]{"x","z","diagonal"}[sweepAxis],
                    "first_clear_offset",fmt(distance),"write_committed",Boolean.toString(wrote));
            if(!wrote){sweepWrong++;finish("SWEEP_WRITE_FAILED");return;}
            // Reset only the cell written by this probe between axes.
            boolean erased=level.setBlockAndUpdate(workCell,Blocks.AIR.defaultBlockState());
            if(!erased || !level.getBlockState(workCell).isAir()) {finish("SWEEP_CLEANUP_FAILED");return;}
            sweepAxis++;sweepStep=0;
            v.setPos(workCell.getX()+0.5,workCell.getY(),workCell.getZ()+0.5);
        } else if(++sweepStep>30) {
            log("sweep_no_clearance","axis",Integer.toString(sweepAxis));
            finish("SWEEP_NO_CLEARANCE");
        }
    }

    private Villager npc(UUID id) {
        Entity e=level.getEntity(id);
        return e instanceof Villager v && v.entityTags().contains("sbta3-m1-"+runId) ? v : null;
    }
    private Villager firstNpc(){return npcIds.isEmpty()?null:npc(npcIds.getFirst());}

    private void finish(String status) {
        if(done || restTicks>0)return;
        if(evidenceFailed)status="INCONCLUSIVE_EVIDENCE_IO";
        results[stage]=status;
        log("stage_metrics","stage",NAMES[stage],"status",status,
                "duration_active_ticks",Integer.toString(activeTicks),"door_open_ticks",Integer.toString(openTicks),
                "door_was_open",Boolean.toString(doorEverOpen),"door_closed_after",Boolean.toString(doorClosedAfter),
                "npc_1_arrived",Boolean.toString(arrived[0]),"npc_2_arrived",Boolean.toString(stage==1&&arrived[1]),
                "roof_initial_denied",Boolean.toString(preWriteDenied),"roof_after_commit",Boolean.toString(postWriteCommitted),
                "sweep_refused_attempts",Integer.toString(sweepBlocked),"sweep_allowed_attempts",Integer.toString(sweepAllowed),
                "sweep_inconsistent",Integer.toString(sweepWrong),"sweep_x_first_clear",fmt(firstClear[0]),
                "sweep_z_first_clear",fmt(firstClear[1]),"sweep_diagonal_first_clear",fmt(firstClear[2]),
                "longest_low_x_motion",Integer.toString(maxStationaryTicks));
        log("result","status",status,"test",NAMES[stage],"scope","D1_M1_isolated_probe_not_integrated_builders");
        for(UUID id:npcIds) {
            Villager v=npc(id);
            if(v!=null)v.setNoAi(true);
        }
        tell("A3 "+NAMES[stage]+": "+status+". Nasta bana forbereds automatiskt.");
        restTicks=40; // 2 seconds to inspect result before the next fixture replaces it.
    }

    private void eraseOwned() {
        for(UUID id:npcIds) {
            Villager v=npc(id);
            if(v!=null)v.discard();
        }
        npcIds.clear();
        for(BlockPos pos:fixtureBlocks) {
            if(level.hasChunkAt(pos))level.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState());
        }
        fixtureBlocks.clear();
        log("cleanup_owned_fixture","status","done","inventory_modified","false","world_drops_deleted","false",
                "scope","only_probe_owned_blocks_and_npcs");
    }

    private void tell(String msg){player.sendSystemMessage(Component.literal(msg));}
    private static String fmt(double d){return String.format(Locale.ROOT,"%.3f",d);}
    private static String point(Entity e){return fmt(e.getX())+","+fmt(e.getY())+","+fmt(e.getZ());}
    private static String bounds(Entity e){
        if(e==null)return "missing";
        AABB b=e.getBoundingBox();
        return fmt(b.minX)+","+fmt(b.minY)+","+fmt(b.minZ)+".."+fmt(b.maxX)+","+fmt(b.maxY)+","+fmt(b.maxZ);
    }
    private void log(String event,String... kv) {
        StringBuilder s=new StringBuilder("{\"schema\":2,\"run_id\":\"").append(runId)
                .append("\",\"suite\":\"A3_M1\",\"event\":\"").append(event).append('"')
                .append(",\"time\":\"").append(Instant.now()).append('"');
        for(int i=0;i+1<kv.length;i+=2) {
            String v=kv[i+1].replace("\\","\\\\").replace("\"","\\\"");
            s.append(",\"").append(kv[i]).append("\":\"").append(v).append('"');
        }
        s.append("}\n");
        try {
            java.nio.file.Path out=java.nio.file.Path.of("sbt-a3-evidence");
            Files.createDirectories(out);
            Files.writeString(out.resolve("events-"+runId+".jsonl"),s.toString(),StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,StandardOpenOption.APPEND);
        } catch(IOException ex) {
            evidenceFailed=true;
            player.sendSystemMessage(Component.literal("A3 M1: FEL! Kunde inte spara evidens: "+ex.getMessage()));
        }
    }
}
