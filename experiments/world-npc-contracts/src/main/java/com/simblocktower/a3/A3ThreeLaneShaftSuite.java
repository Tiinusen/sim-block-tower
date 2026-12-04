package com.simblocktower.a3;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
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
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Disposable physical three-lane shaft experiment. Source geometry audited
 * against PoC LiftCabinProfile, FleetShaftBlueprint, PhysicalCabinEnvelope,
 * ThreeLaneLiftTraffic and FleetTimeline. NO PoC runtime code is ported.
 *
 * This is one 4-X room-wide, 12-Z deep shaft with two/three 2x4x5 cabins
 * sharing the SAME X occupancy. Vertical lanes are UP(z=0), DOWN(z=4),
 * and station DOCK(z=8), each four cells deep. Each cabin must cross Z
 * horizontally at a serviced deck before moving Y. A cabin may not move Y
 * from the station DOCK lane. All actual cabins consist of world blocks.
 *
 * Service/Standard/Express are physical test profiles, but neither the
 * pilot's visual doors nor its passenger gameplay capacities are final.
 * Express service decks are separately commissioned; the entire intervening
 * shaft remains physically continuous and intermediate floors are sealed.
 */
final class A3ThreeLaneShaftSuite {
    static final String SUITE="A3_G2_NEW_TRAFFIC_COVERAGE_V53";
    static final String[] CASES={
        "TL0_two_physical_cars_opposite_shared_shaft",
        "TL1_common_midfloor_dock_serialize_and_retire",
        "TL2_two_people_one_standard_car_shared_shaft",
        "TL3_seven_floors_two_cars_opposite",
        "TL4_three_cars_one_shaft_seven_floors",
        "TL5_two_empty_cars_lanes_and_docks",
        "TL6_physical_external_block_denies_movement",
        "TL7_geometry_crossing_collision_and_capacity_contracts",
        "TL8_four_riders_two_cars_one_shaft_three_floors",
        "TL9_six_riders_three_cars_one_shaft_seven_floors",
        "PX10_service_single_rider_three_floors",
        "PX11_standard_single_rider_three_floors_baseline",
        "PX12_express_single_rider_three_floors",
        "PX13_express_three_riders_one_car",
        "PX14_express_three_cars_seven_floors",
        "PX15_express_two_empty_cars_seven_floors",
        "PX16_express_foreign_block_denial",
        "PX17_express_real_f0_f15_two_loaded_cars_no_mid_stops",
        "PX18_express_uncommissioned_f1_door_denial",
        "PX19_service_one_rider_staged_exit_validation",
        "PX20_express_three_riders_staged_exit_validation",
        "PX21_express_three_riders_downstairs_staged_exit",
        "PX22_standard_two_riders_one_car_outbound_exit",
        "PX23_express_six_riders_three_cars_seven_floors",
        "PK24_single_idle_car_remains_visible_without_pressure",
        "PK25_two_empty_cars_one_dock_demand_driven_eviction",
        "PK26_three_empty_cars_different_docks_remain_visible",
        "PK27_same_empty_car_reused_without_despawn",
        "Q28_one_car_two_real_requests_parked_reuse",
        "Q29_two_cars_opposite_requests_same_tick",
        "Q30_three_cars_multiwave_seven_floors",
        "Q31_remote_pickup_empty_reposition_then_loaded_trip",
        "Q32_two_loaded_arrivals_same_dock_one_parked_eviction",
        "Q33_one_car_four_wave_wait_baseline",
        "Q34_two_car_four_wave_wait_comparison",
        "Q35_evicted_cabin_rematerializes_for_new_request",
        "Q36_Q30_three_car_seven_floor_crossover_regression",
        "Q37_three_cars_six_requests_opposing_arrivals",
        "Q38_three_cars_staggered_multiwave_crossover",
        "Q39_two_cars_alternating_remote_pickups",
        "Q40_one_car_three_long_floor_cycles",
        "Q41_three_cars_six_ticket_busy_lane",
        "Q42_two_cars_five_tickets_multi_rider_fairness",
        "Q43_Q30_regression_any_proven_safe_3D_contention",
        "Q44_Q39_four_requests_atomic_completion_eviction",
        "Q45_Q42_ten_riders_progress_aware_parking",
        "Q46_three_cars_seven_multiwave_ticket_stress",
        "Q47_two_cars_eight_riders_bidirectional_stress",
        "Q48_three_cars_seven_ticket_crossing_pressure",
        "Q49_one_car_five_wave_wait_baseline",
        "Q50_two_cars_matching_five_wave_comparison",
        "Q51_Q45_exact_ten_riders_early_arrival_lease",
        "Q52_Q46_exact_rematerialized_waiting_ticket_replay",
        "Q53_three_cars_ten_riders_mixed_approaches",
        "Q54_two_cars_ten_riders_shared_F3_arrival",
        "Q55_three_cars_eight_tickets_ten_riders",
        "Q56_Q35_same_car_id_eviction_and_rematerialization",
        "Q57_one_car_seven_ticket_wait_baseline",
        "Q58_two_cars_matching_seven_ticket_comparison",
        "Q59_Q54_exact_health_escape_replay",
        "Q60_two_cars_shared_f3_alternate_wave",
        "Q61_Q51_ten_rider_safety_regression",
        "Q62_Q52_rematerialization_safety_regression",
        "Q63_Q55_three_car_ten_riders_busy_regression",
        "Q64_one_car_seven_ticket_control_baseline",
        "Q65_two_car_matching_seven_ticket_control",
        "Q66_Q53_three_car_mixed_directions_regression",
        "Q67_Q59_exact_no_board_replay_single_owner",
        "Q68_Q60_alternative_F3_safety_replay",
        "Q69_Q61_ten_rider_lease_regression",
        "Q70_Q62_three_car_rematerialization_regression",
        "Q71_Q63_ten_rider_three_car_stress",
        "Q72_Q64_one_car_seven_ticket_reference",
        "Q73_Q65_two_car_seven_ticket_reference",
        "Q74_eight_riders_one_real_serpentine_FIFO",
        "Q75_Q67_exact_second_rider_door_block_replay",
        "Q76_Q68_exact_alternative_F3_multirider_replay",
        "Q77_Q69_exact_ten_rider_bidirectional_replay",
        "Q78_Q71_exact_three_car_multirider_replay",
        "Q79_Q74_exact_eight_rider_FIFO_replay",
        "Q80_Q70_seven_single_riders_regression",
        "Q81_Q72_one_car_seven_single_riders_baseline",
        "Q82_Q73_two_car_matching_seven_single_riders",
        "Q83_eight_rider_staggered_serpentine_F0",
        "Q84_two_person_seats_F3_F0_F6_dense_regression",
        "Q85_Q75_visible_riders_and_exit_parking_replay",
        "Q86_Q76_alternate_F3_visible_multirider_replay",
        "Q87_Q77_ten_rider_visible_bidirectional_replay",
        "Q88_Q78_three_car_visible_multirider_replay",
        "Q89_Q79_eight_rider_fifo_replay",
        "Q90_Q83_staggered_serpentine_replay",
        "Q91_Q84_dense_F3_exit_replay",
        "Q92_Q80_single_rider_three_car_control",
        "Q93_Q81_one_car_seven_ticket_control",
        "Q94_Q82_two_car_seven_ticket_control",
        "Q95_six_visible_npcs_one_cabin_overlapping",
        "Q96_four_visible_npcs_two_cars_exiting_same_floor",
        "Q97_Q85_exact_visible_multi_rider_replay",
        "Q98_Q86_exact_alternate_F3_replay",
        "Q99_Q87_exact_ten_rider_bidirectional_replay",
        "Q100_Q88_exact_three_car_multi_rider_replay",
        "Q101_Q89_exact_eight_fifo_replay",
        "Q102_Q90_exact_staggered_fifo_replay",
        "Q103_Q91_exact_dense_F3_exit_replay",
        "Q104_Q92_exact_single_rider_control_replay",
        "Q105_Q93_exact_one_car_seven_ticket_replay",
        "Q106_Q94_exact_two_car_seven_ticket_replay",
        "Q107_Q95_exact_six_visible_one_cabin_replay",
        "Q108_Q96_exact_two_car_visible_exit_replay",
        "Q109_six_visible_npcs_staged_intake_and_two_active_paths",
        "Q110_eight_fifo_riders_parallel_intake_and_egress",
        "Q111_Q109_exact_six_visible_cabin_boundary_failure",
        "Q112_Q108_exact_two_car_six_rider_doorway_failure",
        "Q113_Q104_exact_three_car_exit_park_congestion",
        "Q114_Q100_exact_three_car_multi_rider_exit_congestion",
        "Q115_Q111_six_visible_riders_reverse_slot_aisle_replay",
        "Q116_Q112_two_car_same_floor_slot_aisle_replay",
        "Q117_Q114_three_car_multi_rider_slot_aisle_replay",
        "Q118_one_car_four_riders_then_remote_return_and_third_wave",
        "Q119_two_car_six_riders_same_F3_plus_four_outbound",
        "Q120_three_car_twelve_riders_bidirectional_six_requests",
        "Q121_two_car_six_requests_opposed_F3_waiting_directions",
        "Q122_three_car_fourteen_riders_mixed_group_sizes"
    };
    static final int UP=0, DOWN=4, DOCK=8, CAR_D=4, CAR_H=5;
    /** Strict PoC LiftCabinProfile geometry; never infer gameplay seats from physical hitbox cells. */
    private enum Profile {
        SERVICE("SERVICE",3,1,11,4,1),
        STANDARD("STANDARD",4,2,21,4,2),
        EXPRESS("EXPRESS",5,3,42,2,3);
        final String id;
        final int roomWidth,movingWidth,gameplayCapacity,verticalStepTicks,stationLeaves;
        Profile(String id,int roomWidth,int movingWidth,int gameplayCapacity,int verticalStepTicks,int stationLeaves){
            this.id=id;this.roomWidth=roomWidth;this.movingWidth=movingWidth;
            this.gameplayCapacity=gameplayCapacity;this.verticalStepTicks=verticalStepTicks;
            this.stationLeaves=stationLeaves;
        }
    }
    private Profile profile=Profile.STANDARD;
    private Profile selectedProfile(){return test>=24?Profile.STANDARD:
        test==10||test==19?Profile.SERVICE:
        test==22?Profile.STANDARD:test>=12?Profile.EXPRESS:Profile.STANDARD;}
    private int carWidth(){return profile.movingWidth;}
    private int doorCount(){return profile.stationLeaves;}
    private int maxWallX(){return 9+carWidth();}
    private int stepPeriod(){return profile.verticalStepTicks;}
    private static final int FIRST_PAUSE=100, BETWEEN=20, MAX_TICKS=1050, POST_TICKS=40;
    /** V53: five NEW physical traffic stress probes. Preserves all three
     * v52 PASS evidences Q115-117 without rerunning identical schedules.
     * This is neither a production fleet scheduler nor a player co-ride test.
     * Local/Express direction-specific bypass is still an open G2 gate. */
    private static final int FIRST_CASE=118;
    /** Final boarding body cannot count before the last door lip is clear.
     * 0.27 block generic waypoint tolerance proved too loose in v50 Q109. */
    private static final double FINAL_BOARDING_CENTER_TOLERANCE=.055;
    private static final double CABIN_SETTLE_SPEED=.135;
    private static final int MAX_CABIN_SETTLE_STALL_TICKS=60;
    /** Cabin riders remain REAL, visible entities and preserve their exact
     * UUID/health/identity throughout the trip. NPC-to-NPC overlap allowed
     * only when full-body inside this specific cabin; no physics bypass for
     * doors, floor, corridor, exterior queues, or other elevator cabins. */
    /** Prevent the old Q59/Q60 fixture-oracle mistake: six requests, not five. */
    private static final int QUEUE_LOCAL_MOTION_STALL_LIMIT=55;
    private static final double QUEUE_WALK_STEP=.145;
    /** Any pedestrian walking more than this in one server tick is an
     * unsafe movement-authority escape, NOT valid NavPath progress. Real
     * cabin block steps remain legal (1.0 block, up to 1.0 vertically). */
    private static final double MAX_RIDER_TICK_DISPLACEMENT=1.35;
    private static final double MAX_PLATFORM_HEIGHT_ERROR=.48;
    /** Claim the landing while still a full cabin + one block away.
     * At 6 blocks from target, an approaching Y=9 cabin cannot intrude
     * into a car that may need to undock at target Y=15. The next Y step
     * would otherwise cause unavoidable mutually blocking crossovers. */
    private static final int ARRIVAL_APPROACH_LEASE_DISTANCE=CAR_H+1;
    /** One physical queue (rank 0 at the head) that first runs directly
     * AWAY from the landing door along Z, then snakes left. Every pair
     * of successive slots shares a face: no diagonal/cluster layout.
     * Reserve x9/10,z14-16 for unimpeded passenger alighting. */
    private static final int[][] QUEUE_WAITING={{8,15},{8,16},{8,17},{8,18},
                                                {7,18},{6,18},{6,17},{6,16}};
    /** Arrival parking is on the OPPOSITE side of that corridor, far to
     * near, so a delivered passenger cannot occupy a waiting queue tile. */
    // Destinations are ordered FAR->NEAR in each row (X13 then X12).
    // The car releases riders in reverse membership order. A group's slot
    // assignment MUST be reversed to match that actual physical departure
    // order. V51 reversed only the cell list but NOT who owned each slot,
    // causing the first alighter to stand in the next alighter's path.
    // Keep X10/X11 as a RESERVED pedestrian egress aisle: route sideways
    // only after reaching the chosen Z row, never through prior parked NPCs.
    private static final int[][] PARKING={{13,18},{12,18},{13,17},{12,17},{13,16},{12,16}};
    private static final int MAX_VERTICAL_YIELD_TICKS=110;
    /** Horizontal DOCK->DOWN->UP motion can cross a car already moving
     * vertically in the UP lane. We must yield without bypassing AABB. */
    private static final int MAX_UNDOCK_SPATIAL_YIELD_TICKS=150;
    private static final int BOARDING_RECOVERY_TICKS=250;
    private static final int EXIT_CLEAR_TICKS=160,EXIT_PARK_TICKS=205;
    /** A passenger making REAL progress gets additional time to finish its
     * physical landing; no-progress and hard deadlines remain fail-closed. */
    private static final int EXIT_PARK_STALL_TICKS=85,EXIT_PARK_HARD_TICKS=360;
    /** Fallback uses *vanilla Path nodes*, with small real collision-resolved
     * SELF moves. No setPos, no noclip, no teleport, no damage masking.
     * It is only enabled after several demonstrable Brain-owned route losses. */
    private static final int FALLBACK_AFTER_REASSERTS=3;
    private static final int CONTROLLED_MAX_STALL_TICKS=34;
    private static final double CONTROLLED_WALK_STEP=0.135;
    /** The disposable fixture writes ONLY its own ledger cells. No indirect
     * neighbor destruction/drops when cabin bricks move or doors change.
     * Normal production block updates are a separate future design question. */
    private static final int FIXTURE_FLAGS=Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS |
        Block.UPDATE_KNOWN_SHAPE; // All three: isolate owned shape writes from updateShape/drop cascades.
    private static final BlockState FLOOR=Blocks.IRON_BLOCK.defaultBlockState();
    private static final BlockState ROOF=Blocks.STONE_BRICKS.defaultBlockState();
    private static final BlockState GLASS=Blocks.GLASS.defaultBlockState();
    // Lift-owned doors must not be manipulated by Villager InteractWithDoor AI.
    // Iron is a fixture choice, not a final art/material approval.
    private static final Block DOOR_MATERIAL=Blocks.IRON_DOOR;
    private final ServerPlayer player;
    private final ServerLevel level;
    private final BlockPos anchor;
    private final LinkedHashMap<BlockPos,BlockState> prior=new LinkedHashMap<>();
    private final LinkedHashMap<BlockPos,BlockState> expected=new LinkedHashMap<>();
    private final List<Car> cars=new ArrayList<>();
    private final List<Ticket> passengers=new ArrayList<>();
    private final String[] results=new String[CASES.length];
    private final StringBuilder buffer=new StringBuilder();
    private String runId,entityTag;
    private int test=FIRST_CASE,pause,rest,ticks,post,lines,steps,vertSteps,horizSteps,loadedSteps,emptySteps;
    private int dockWaits, crossingWaits, verticalYieldTicks,
        arrivalApproachWaitTicks,arrivalApproachHoldEpisodes,
        undockSpatialYieldTicks,undockSpatialYieldEpisodes,
        collisionDenials,foreignDenials,healthChecks,damage,boarded,exited,retired;
    private int parkedVisibleTicks, parkedVerifiedTicks, demandEvictions, unsolicitedEvictions,
        parkingEvictionDeferrals, parkedReuseCount, parkedCycles;
    private int queueReleased,queueAssigned,queueCompleted,queueRepositions,queueRematerializations,
        queueRepeatPhysicalCarUses,queueMaxWait,queueMaxCompletion,queueWaitSum,queueMaxUnassignedAge;
    /** Observation only: same-origin opposite sign requests, including ones
     * already in service. NOT a claim that a direction-aware bypass exists. */
    private int opposingDirectionPendingTicks,opposingDirectionPendingPeakPairs;
    private final List<Integer> queueWaitSamples=new ArrayList<>();
    private final List<QueueRequest> queueRequests=new ArrayList<>();
    private final Map<Integer,Integer> queueWaitingSlots=new LinkedHashMap<>();
    private final Map<Integer,Integer> queueLandingSlots=new LinkedHashMap<>();
    private int profileChecks,profileFails,doorDenials,cleanupConflicts;
    private int routeGrantsBeforeWake,routeDeniedWhileFrozen,motionEnvelopeChecks,motionEnvelopeViolations;
    private int exitSlotsGrantedByEgressRank,exitAisleRoutesGranted,
        exitAisleStepChecks,exitAisleDenials;
    private int queueAdvancesStarted,queueAdvancesCompleted,queueAdvancePhysicalTicks,
        queueAdvanceBlockedTicks,fixtureRoutesGranted,fixturePathsDerivedFromSafeGrid;
    private int cabinEntryBodyVerified,seatApproachesVerified,
        visibleCabinEntries,visibleCabinStepChecks,unchangedUuidExitChecks,
        cabinInternalOverlapChecks,maxVisibleCabinOccupancy,
        exitExactParkingVerifications,exitParkingOwnerConflicts;
    private int boardingDoorWindowGrants,boardingConcurrentRouteTicks,
        onboardInteriorStagingTicks,onboardInteriorStagingConfirmed,
        physicalQueueHeadVacatedEarly,interiorStagingBlockDenials;
    private int unexpectedItems,unexpectedItemStacks,scopedItemsCleared,routeReassertions;
    private int controlledFallbacks,controlledFallbackSteps,controlledBlockedTicks,controlledRouteFailures;
    private final Set<UUID> baselineDrops=new HashSet<>();
    private final Set<UUID> seenNewDrops=new HashSet<>();
    private boolean started,done,ioError,foreignInjected;
    private BlockPos foreignAt;
    private int crossingOwner=-1;
    private final Map<Integer,Integer> arrivalReservations=new LinkedHashMap<>();
    private enum Mode { WAIT_BOARD, CLOSE_START, UNDOCK, ASCEND, DESCEND, DOCKING, WAIT_EXIT, RETIRE, PARKED_VISIBLE, TEMPORARILY_UNMATERIALIZED, FINISHED }
    private enum QueueState { NOT_RELEASED, WAITING, REPOSITIONING, BOARDING_OR_RIDING, COMPLETE }
    private static final class QueueRequest {
        final int id,releaseTick,origin,destination,riderCount;
        final List<Ticket> riders=new ArrayList<>();
        QueueState state=QueueState.NOT_RELEASED;
        int carId=-1,assignmentTick=-1,completeTick=-1;
        QueueRequest(int id,int releaseTick,int origin,int destination,int riderCount){
            this.id=id;this.releaseTick=releaseTick;this.origin=origin;
            this.destination=destination;this.riderCount=riderCount;
        }
    }
    private record Cell(int dx,int dy,int dz) {}
    /** A3 LAB actor only. The entity is still visible/attackable with a real
     * AABB and standard block collision. Disabling its entity pushability
     * ONLY while fully inside a cabin avoids pushing co-riders/players. This
     * is NOT a final persisted production entity type or player solution. */
    private static final class A3LiftVillager extends Villager {
        private boolean cabinOverlapAllowed;
        A3LiftVillager(ServerLevel world){super(EntityTypes.VILLAGER,world);}
        void setCabinOverlapAllowed(boolean allow){cabinOverlapAllowed=allow;}
        @Override public boolean isPushable(){
            return !cabinOverlapAllowed&&super.isPushable();
        }
    }
    private static final class Ticket {
        final int id,startFloor,endFloor,seatIndex;
        int carId,waitingSlot=-1;
        UUID entity;
        BlockPos seat,boardingApproach,exitApproach,exitGoal;
        double lastMotionX,lastMotionY,lastMotionZ;
        boolean motionBaselineInitialized;
        int queueMoveTarget=-1,queueMoveStallTicks;
        int interiorStagingBlockedTicks;
        boolean interiorStagingConfirmed;
        int boardTick=-1,exitTick=-1;
        float health;
        boolean boarded,exited,routeStarted,exitRouteStarted,
            boardingViaApproach,boardingApproachDone,exitCleared;
        UUID sourceEntityUuid; // must be EXACT SAME real entity from spawn to exit
        int routeRetries,exitRouteRetries,exitLastProgressTick,exitStageTick=-1;
        double bestExitDistance=Double.POSITIVE_INFINITY;
        final List<Vec3> controlledNodes=new ArrayList<>();
        int controlledNodeIndex,controlledStallTicks;
        boolean controlledActive;
        String controlledAction="none";
        double controlledPreviousDistance=Double.POSITIVE_INFINITY;
        Ticket(int id,int carId,int startFloor,int endFloor,int seatIndex){
            this.id=id;this.carId=carId;this.startFloor=startFloor;this.endFloor=endFloor;this.seatIndex=seatIndex;
        }
    }
    private static final class Car {
        final int id;
        int startFloor,endFloor;
        final List<Ticket> riders=new ArrayList<>();
        final LinkedHashMap<BlockPos,BlockState> live=new LinkedHashMap<>();
        int y,z=DOCK,moveTick,phaseTick,waitTicks,boardingIndex,exitIndex;
        int verticalYieldSince=-1,undockSpatialYieldSince=-1,
            arrivalApproachSince=-1,parkedSinceTick=-1,parkCycles,assignedQueueRequest=-1;
        Mode mode=Mode.WAIT_BOARD;
        boolean allOnboard,arrived;
        Car(int id,int from,int to){this.id=id;startFloor=from;endFloor=to;y=from*5;}
    }
    private A3ThreeLaneShaftSuite(ServerPlayer p,BlockPos a){
        player=p;level=p.level();anchor=a;Arrays.fill(results,"NOT_RUN");
    }
    static A3ThreeLaneShaftSuite start(ServerPlayer p){
        ServerLevel l=p.level();
        if(!p.isCreative()||!l.getChunkSource().getGenerator().getClass().getSimpleName()
            .toLowerCase(Locale.ROOT).contains("flat")){
            p.sendSystemMessage(Component.literal("A3 LANES: endast isolerad Creative Superflat."));return null;
        }
        int[][] offsets={{20,16},{-30,16},{20,-35},{-35,-35},{40,40},{-45,45}};
        for(int[] o:offsets){
            BlockPos probe=p.blockPosition().offset(o[0],0,o[1]);
            if(!l.hasChunkAt(probe))continue;
            BlockPos base=l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,probe);
            if(!free(l,base))continue;
            A3ThreeLaneShaftSuite rig=new A3ThreeLaneShaftSuite(p,base);
            if(rig.setup())return rig;
        }
        p.sendSystemMessage(Component.literal("A3 LANES: ingen ledig laddad arena, ingenting rivet."));
        return null;
    }
    boolean finished(){return done;}
    private BlockPos at(int x,int y,int z){return anchor.offset(x,y,z);}
    // y 3 is floor F0 (the local grass top is y0); y 3+5*f is floor Ff.
    private int deck(int floor){return 3+5*floor;}
    private static boolean free(ServerLevel l,BlockPos b){
        // Larger than actual fixture so no foreign cell is silently overwritten.
        for(int x=5;x<=17;x++)for(int z=0;z<=19;z++){
            BlockPos p=b.offset(x,0,z);
            if(!l.hasChunkAt(p)||!l.getBlockState(p.below()).isSolid())return false;
            for(int y=0;y<=87;y++)if(!l.getBlockState(p.above(y)).isAir())return false;
        }
        return true;
    }
    private void say(String m){player.sendSystemMessage(Component.literal("A3 LANES: "+m));}
    private static String f(double x){return String.format(Locale.ROOT,"%.3f",x);}
    private static String xyz(Entity e){return f(e.getX())+","+f(e.getY())+","+f(e.getZ());}
    private void log(String type,String...data){
        if(runId==null)return;
        StringBuilder s=new StringBuilder("{\"schema\":22,\"suite\":\""+SUITE+"\",\"run_id\":\""+runId+
            "\",\"event\":\""+type+"\",\"time\":\""+Instant.now()+"\"");
        for(int i=0;i+1<data.length;i+=2)s.append(",\"").append(data[i]).append("\":\"")
            .append(data[i+1].replace("\\","\\\\").replace("\"","\\\"")).append('"');
        buffer.append(s).append("}\n");lines++;
        if(lines>95||type.equals("result")||type.equals("suite_complete"))flush();
    }
    private void flush(){
        if(lines==0)return;
        try{
            java.nio.file.Path dir=java.nio.file.Path.of("sbt-a3-evidence");Files.createDirectories(dir);
            Files.writeString(dir.resolve("events-"+runId+".jsonl"),buffer.toString(),StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,StandardOpenOption.APPEND);
            buffer.setLength(0);lines=0;
        }catch(IOException e){ioError=true;say("Loggfel "+e.getMessage());}
    }
    private boolean write(BlockPos p,BlockState value){
        if(!level.hasChunkAt(p))return false;
        BlockState now=level.getBlockState(p);
        BlockState want=expected.get(p);
        if(want==null){if(!now.isAir())return false;prior.put(p,now);}
        else if(!now.equals(want))return false;
        if(!now.equals(value))level.setBlock(p,value,FIXTURE_FLAGS);
        if(!level.getBlockState(p).equals(value))return false;
        expected.put(p,value);return true;
    }
    private Map<Cell,BlockState> form(int z){
        LinkedHashMap<Cell,BlockState> map=new LinkedHashMap<>();
        for(int x=0;x<carWidth();x++)for(int dz=0;dz<CAR_D;dz++){
            map.put(new Cell(x,0,dz),FLOOR);map.put(new Cell(x,4,dz),ROOF);
        }
        for(int x=0;x<carWidth();x++)for(int dy=1;dy<=3;dy++){
            map.put(new Cell(x,dy,0),GLASS);
            if(z!=DOCK)map.put(new Cell(x,dy,3),GLASS);
        }
        return map;
    }
    private LinkedHashMap<BlockPos,BlockState> shape(Car c,int y,int z){
        LinkedHashMap<BlockPos,BlockState> map=new LinkedHashMap<>();
        for(var e:form(z).entrySet()){
            Cell k=e.getKey();map.put(at(9+k.dx(),deck(0)+y+k.dy(),1+z+k.dz()),e.getValue());
        }
        return map;
    }
    private static boolean intersect(int a,int b,int c,int d){return a<=d&&c<=b;}
    private boolean overlaps(int y1,int z1,int y2,int z2){
        return intersect(y1,y1+4,y2,y2+4)&&intersect(z1,z1+3,z2,z2+3);
    }
    private boolean collision(Car mover,int y,int z){
        for(Car c:cars)if(c!=mover&&c.mode!=Mode.FINISHED&&c.mode!=Mode.TEMPORARILY_UNMATERIALIZED&&
            overlaps(y,z,c.y,c.z))return true;
        return false;
    }
    private boolean worldBodyClear(Car c,int fromY,int fromZ,int toY,int toZ){
        int ay=deck(0)+Math.min(fromY,toY)+1;
        int by=deck(0)+Math.max(fromY,toY)+5;
        int az=1+Math.min(fromZ,toZ);int bz=1+Math.max(fromZ,toZ)+4;
        AABB volume=new AABB(at(9,ay,az).getX(),at(9,ay,az).getY(),at(9,ay,az).getZ(),
                at(maxWallX(),by,bz).getX(),at(maxWallX(),by,bz).getY(),at(maxWallX(),by,bz).getZ());
        if(player.getBoundingBox().intersects(volume)){
            // A3 is an automated NPC-only fixture. Do NOT silently
            // remove, virtualize or teleport a real player to bypass this.
            // PlayerCarrier integration is a separate, mandatory G2 gate.
            if(ticks%20==0)log("player_carrier_not_implemented_in_npc_lab",
                "car",Integer.toString(c.id),"player_uuid",player.getUUID().toString(),
                "never_virtualize_player","true","production_mixed_riders_open","true");
            return false;
        }
        Set<UUID> riding=new HashSet<>();
        for(Ticket t:c.riders)if(t.boarded&&!t.exited&&t.entity!=null)riding.add(t.entity);
        return level.getEntitiesOfClass(LivingEntity.class,volume,
            e->e.isAlive()&&!riding.contains(e.getUUID())).isEmpty();
    }
    /**
     * Cabin geometry lives in shaft-local X/Y/Z; entity poses and hitboxes
     * always live in absolute WORLD coordinates. Converting Y with at(...) is
     * essential: v36.2 compared v.getY()=-56 with local expected Y=4,
     * rejecting physically boarded passengers on every non-zero world origin.
     *
     * This is the ONLY place that defines the strict whole-body boarding
     * envelope, shared by navigation confirmation and step preflight.
     */
    private double worldFeetY(Car c){return at(0,deck(0)+c.y+1,0).getY();}
    private boolean bodyWithinCabin(Car c,AABB b,double feetY){
        return b.minX>at(9,0,0).getX()+.03&&b.maxX<at(maxWallX(),0,0).getX()-.03&&
            b.minZ>at(0,0,1+c.z).getZ()+.03&&b.maxZ<at(0,0,4+c.z).getZ()-.03&&
            Math.abs(feetY-worldFeetY(c))<.34;
    }
    private boolean contains(Car c,Villager v){
        return v!=null&&bodyWithinCabin(c,v.getBoundingBox(),v.getY());
    }
    private void logBoardingClearance(Car c,Ticket t,Villager v,String reason){
        AABB b=v.getBoundingBox();
        log("boarding_clearance_probe",
            "ticket",Integer.toString(t.id),"reason",reason,
            "anchor_y",Integer.toString(anchor.getY()),
            "car_local_y",Integer.toString(c.y),"world_feet_expected",f(worldFeetY(c)),
            "world_feet_actual",f(v.getY()),"delta_feet",f(v.getY()-worldFeetY(c)),
            "x_margin_left",f(b.minX-at(9,0,0).getX()-.03),
            "x_margin_right",f(at(maxWallX(),0,0).getX()-.03-b.maxX),
            "z_margin_back",f(b.minZ-at(0,0,1+c.z).getZ()-.03),
            "z_margin_front",f(at(0,0,4+c.z).getZ()-.03-b.maxZ),
            "door_margin",f(door(c.y/5,0).getZ()-.03-b.maxZ),
            "full_body_inside",Boolean.toString(contains(c,v)),
            "nav_done",Boolean.toString(v.getNavigation().isDone()));
    }
    /** Canary: a standard-width Villager-sized body centered on every seat
     * must be inside the true world-space cabin at any anchor Y. */
    private boolean boardingGeometrySelfCheck(){
        for(Car c:cars)for(Ticket t:c.riders){
            double x=t.seat.getX()+.5,z=t.seat.getZ()+.5,y=t.seat.getY();
            AABB nominal=new AABB(x-.3,y,z-.3,x+.3,y+1.95,z+.3);
            boolean okay=bodyWithinCabin(c,nominal,y);
            log("seat_geometry_selfcheck","ticket",Integer.toString(t.id),
                "anchor_y",Integer.toString(anchor.getY()),
                "seat_world_y",f(y),"cabin_feet_world_y",f(worldFeetY(c)),
                "nominal_inside",Boolean.toString(okay));
            if(!okay)return false;
        }
        return true;
    }
    private boolean fullCandidate(Car c,int nextY,int nextZ){
        if(collision(c,nextY,nextZ)){
            log("move_preflight_denied","car",Integer.toString(c.id),"reason","car_volume_intersects","other",poses());return false;
        }
        if(!worldBodyClear(c,c.y,c.z,nextY,nextZ)){
            log("move_preflight_denied","car",Integer.toString(c.id),"reason","nonrider_entity_in_swept_volume");return false;
        }
        var next=shape(c,nextY,nextZ);
        for(var e:next.entrySet()){
            BlockPos p=e.getKey();if(!level.hasChunkAt(p)){
                log("move_preflight_denied","car",Integer.toString(c.id),"reason","unloaded_target","cell",p.toShortString());return false;
            }
            BlockState current=level.getBlockState(p);
            if(c.live.containsKey(p)){
                if(!current.equals(c.live.get(p))){
                    log("move_preflight_denied","car",Integer.toString(c.id),"reason","live_cell_changed","cell",p.toShortString(),"actual",current.toString());return false;
                }
            }else if(!current.isAir()){
                log("move_preflight_denied","car",Integer.toString(c.id),"reason","target_not_air","cell",p.toShortString(),"actual",current.toString());return false;
            }
        }
        for(var e:c.live.entrySet())if(!level.getBlockState(e.getKey()).equals(e.getValue())){
            log("move_preflight_denied","car",Integer.toString(c.id),"reason","source_changed","cell",e.getKey().toShortString());return false;
        }
        return true;
    }
    private boolean step(Car c,int dy,int dz){
        if(Math.abs(dy)+Math.abs(dz)!=1)return false;
        int ny=c.y+dy,nz=c.z+dz;
        if(ny<0||ny>maxFloor()*5||nz<UP||nz>DOCK)return false;
        // The crossover token protects horizontal DOCK/UP/DOWN changes only.
        // A car already vertical in UP or DOWN must not be blocked simply
        // because another car is crossing at a different station.
        if(dy!=0&&c.z!=(dy>0?UP:DOWN))return false;
        if(dz!=0&&crossingOwner!=c.id)return false;
        if(!fullCandidate(c,ny,nz)){
            collisionDenials++;log("physical_step_denied","car",Integer.toString(c.id),"fromY",Integer.toString(c.y),
                "fromZ",Integer.toString(c.z),"toY",Integer.toString(ny),"toZ",Integer.toString(nz));return false;
        }
        var old=new LinkedHashMap<>(c.live);
        var to=shape(c,ny,nz);
        // Preflight was complete. A failed source/target verification will be
        // reported and the experiment stops rather than guessing a rollback.
        for(var e:old.entrySet())if(!to.containsKey(e.getKey())&&!write(e.getKey(),Blocks.AIR.defaultBlockState()))return false;
        // Every boarded NPC remains the SAME visible world entity; never
        // discard/recreate it, even when nominal cabin capacity exceeds
        // the cosmetic floor layout. Real world block collision remains.
        for(Ticket t:c.riders)if(t.boarded&&!t.exited){
            Villager v=rider(t);
            if(v==null||!v.isAlive()||!contains(c,v)||
                t.sourceEntityUuid==null||!v.getUUID().equals(t.sourceEntityUuid)){
                log("visible_cabin_identity_denied","ticket",Integer.toString(t.id),
                    "car",Integer.toString(c.id),"pose",v==null?"MISSING":xyz(v));
                return false;
            }
            visibleCabinStepChecks++;
            double beforeY=v.getY(),beforeZ=v.getZ();
            v.move(MoverType.SELF,new Vec3(0,dy,dz));
            if(Math.abs(v.getY()-beforeY-dy)>.05||Math.abs(v.getZ()-beforeZ-dz)>.05){
                log("rider_physics_failed","ticket",Integer.toString(t.id),"pos",xyz(v));return false;
            }
            v.resetFallDistance();
            log("rider_physical_delta","ticket",Integer.toString(t.id),"deltaY",Integer.toString(dy),
                "deltaZ",Integer.toString(dz),"pose",xyz(v));
        }
        for(var e:to.entrySet())if(!write(e.getKey(),e.getValue()))return false;
        c.live.clear();c.live.putAll(to);c.y=ny;c.z=nz;steps++;
        if(dy!=0)vertSteps++;else horizSteps++;
        if(c.riders.stream().anyMatch(t->t.boarded&&!t.exited))loadedSteps++;else emptySteps++;
        log("physical_shared_shaft_step","car",Integer.toString(c.id),"deckY",Integer.toString(c.y),
            "laneZ",Integer.toString(c.z),"deltaY",Integer.toString(dy),"deltaZ",Integer.toString(dz),
            "tick",Integer.toString(ticks),
            "blocks",Integer.toString(c.live.size()),"other_cars",poses(),"shared_X_envelope","x9.."+(maxWallX()-1),"profile",profile.id);
        return true;
    }
    private int maxFloor(){return test>=FIRST_CASE?6:test==17||test==18?15:
        test==3||test==4||test==9||test==14||test==15||test==23||test==26?6:2;}
    /** Physical span != serviceable landings. The small EXPRESS rigs use
     * 0/2 or 0/3/6 only to regression-test navigation on a compact fixture.
     * PX17/PX18 separately use the historical SimTower reference F0/F15,
     * WITHOUT licensing product stop spacing as a fixed design decision. */
    private Set<Integer> commissionedStops(){
        if(profile!=Profile.EXPRESS){
            Set<Integer> all=new LinkedHashSet<>();
            for(int f=0;f<=maxFloor();f++)all.add(f);
            return all;
        }
        if(test==14||test==15||test==23)return Set.of(0,3,6);
        if(test==17||test==18)return Set.of(0,15);
        return Set.of(0,2);
    }
    private boolean commissioned(int floor){return floor>=0&&floor<=maxFloor()&&commissionedStops().contains(floor);}
    /** Return false, with zero writes, whenever a rider or controller tries
     * to open an uncommissioned shaft wall. */
    private boolean stopPermission(int floor){
        if(commissioned(floor))return true;
        log("station_not_commissioned","floor",Integer.toString(floor),
            "policy",commissionedStops().toString(),"profile",profile.id);
        return false;
    }
    private boolean stopFacesConsistent(){
        for(int floor=0;floor<=maxFloor();floor++)for(int col=0;col<doorCount();col++){
            BlockPos p=door(floor,col);
            if(commissioned(floor)){
                if(!level.getBlockState(p).is(DOOR_MATERIAL)||!level.getBlockState(p.above()).is(DOOR_MATERIAL))return false;
            }else if(!level.getBlockState(p).is(Blocks.STONE_BRICKS)||
                      !level.getBlockState(p.above()).is(Blocks.STONE_BRICKS))return false;
        }
        return true;
    }
    private String poses(){
        StringBuilder s=new StringBuilder();for(Car c:cars)s.append(c.id).append(':').append(c.y).append('/').append(c.z).append('/').append(c.mode).append(';');
        return s.toString();
    }
    private BlockPos door(int floor,int column){return at(9+column,deck(floor)+1,13);}
    private boolean doorMatch(int floor,boolean open){
        if(!commissioned(floor))return false;
        for(int col=0;col<doorCount();col++){
            BlockPos p=door(floor,col);
            BlockState lo=level.getBlockState(p),hi=level.getBlockState(p.above());
            // Three-leaf iron setup is a temporary collision fixture; visual design is separate.
            DoorHingeSide hinge=col==0?DoorHingeSide.LEFT:col==doorCount()-1?DoorHingeSide.RIGHT:DoorHingeSide.LEFT;
            if(!lo.is(DOOR_MATERIAL)||!hi.is(DOOR_MATERIAL)||
                lo.getValue(DoorBlock.HALF)!=DoubleBlockHalf.LOWER||
                hi.getValue(DoorBlock.HALF)!=DoubleBlockHalf.UPPER||
                lo.getValue(DoorBlock.FACING)!=Direction.NORTH||hi.getValue(DoorBlock.FACING)!=Direction.NORTH||
                lo.getValue(DoorBlock.HINGE)!=hinge||hi.getValue(DoorBlock.HINGE)!=hinge||
                lo.getValue(DoorBlock.OPEN)!=open||hi.getValue(DoorBlock.OPEN)!=open)return false;
        }
        return true;
    }
    private String doorStates(int floor){
        StringBuilder b=new StringBuilder();
        for(int col=0;col<doorCount();col++){
            BlockPos p=door(floor,col);
            b.append(col).append(':').append(level.getBlockState(p)).append('|')
                .append(level.getBlockState(p.above())).append('|')
                .append("support=").append(level.getBlockState(p.below())).append(';');
        }
        return b.toString();
    }
    private boolean doorOpen(int floor,boolean open){
        if(!stopPermission(floor))return false;
        boolean current=doorMatch(floor,!open),already=doorMatch(floor,open);
        if(!current&&!already){
            log("door_state_mismatch","floor",Integer.toString(floor),"requested_open",Boolean.toString(open),
                "door_states",doorStates(floor));return false;
        }
        if(already)return true;
        if(!open){
            BlockPos p=door(floor,0);
            AABB zone=new AABB(p.getX()-.03,p.getY()-.03,p.getZ()-.05,
                p.getX()+doorCount()+.03,p.getY()+2.02,p.getZ()+1.05);
            if(!level.getEntitiesOfClass(LivingEntity.class,zone,LivingEntity::isAlive).isEmpty()
                ||player.getBoundingBox().intersects(zone)){doorDenials++;return false;}
        }
        for(int col=0;col<doorCount();col++){
            BlockPos p=door(floor,col);BlockState low=level.getBlockState(p);
            if(!write(p,low.setValue(DoorBlock.OPEN,open)))return false;
            BlockState up=level.getBlockState(p.above());
            if(up.is(DOOR_MATERIAL)&&up.getValue(DoorBlock.OPEN)!=open&&
                !write(p.above(),up.setValue(DoorBlock.OPEN,open)))return false;
            // Vanilla may synchronize the top half from the bottom write.
            if(level.getBlockState(p.above()).is(DOOR_MATERIAL))expected.put(p.above(),level.getBlockState(p.above()));
        }
        boolean okay=doorMatch(floor,open);
        log("station_access","floor",Integer.toString(floor),"open",Boolean.toString(open),
            "verified",Boolean.toString(okay),"lane_Z","8","same_side","z13");
        return okay;
    }
    private void ticket(Car c,int count){
        for(int i=0;i<count;i++){
            Ticket t=new Ticket(passengers.size(),c.id,c.startFloor,c.endFloor,i);
            t.seat=at(9+i,deck(c.startFloor)+1,10); // whole hitbox, no teleport
            t.boardingApproach=at(9+i,deck(c.startFloor)+1,15); // same physical door column
            t.exitApproach=at(9+i,deck(c.endFloor)+1,16); // straight through door before lateral parking
            // Final landing parking position is allocated across ALL cars
            // after buildCases(), preventing same-floor passenger congestion.
            t.exitGoal=null;
            passengers.add(t);c.riders.add(t);
        }
    }
    private void buildCases(){
        cars.clear();passengers.clear();queueRequests.clear();queueWaitingSlots.clear();queueLandingSlots.clear();
        profile=selectedProfile();
        switch(test){
            case 0 -> {cars.add(new Car(0,0,2));cars.add(new Car(1,2,0));}
            case 1 -> {cars.add(new Car(0,0,1));cars.add(new Car(1,2,1));}
            case 2 -> {cars.add(new Car(0,0,2));cars.add(new Car(1,2,0));}
            case 3 -> {cars.add(new Car(0,0,6));cars.add(new Car(1,6,0));}
            case 4 -> {cars.add(new Car(0,0,6));cars.add(new Car(1,3,0));cars.add(new Car(2,6,3));}
            case 5 -> {cars.add(new Car(0,0,2));cars.add(new Car(1,2,0));}
            case 6,7 -> {cars.add(new Car(0,0,2));cars.add(new Car(1,2,0));}
            case 8 -> {cars.add(new Car(0,0,2));cars.add(new Car(1,2,0));}
            case 9 -> {cars.add(new Car(0,0,6));cars.add(new Car(1,3,0));cars.add(new Car(2,6,3));}
            case 10,11,12,13 -> cars.add(new Car(0,0,2));
            case 14 -> {cars.add(new Car(0,0,6));cars.add(new Car(1,3,0));cars.add(new Car(2,6,3));}
            case 15 -> {cars.add(new Car(0,0,6));cars.add(new Car(1,6,0));}
            case 16 -> {cars.add(new Car(0,0,2));cars.add(new Car(1,2,0));}
            case 17 -> {cars.add(new Car(0,0,15));cars.add(new Car(1,15,0));}
            case 18 -> cars.add(new Car(0,0,15));
            case 19,20 -> cars.add(new Car(0,0,2));
            case 21 -> cars.add(new Car(0,2,0));
            case 22 -> cars.add(new Car(0,0,2));
            case 23 -> {cars.add(new Car(0,0,6));cars.add(new Car(1,3,0));cars.add(new Car(2,6,3));}
            // Idle-car lifecycle proofs, deliberately no passengers. In real
            // gameplay only traffic policy may request retirement/reuse.
            case 24 -> cars.add(new Car(0,0,2));
            case 25 -> {cars.add(new Car(0,0,1));cars.add(new Car(1,2,1));}
            case 26 -> {cars.add(new Car(0,0,6));cars.add(new Car(1,3,0));cars.add(new Car(2,6,3));}
            case 27 -> cars.add(new Car(0,0,2));
            case 28,33 -> cars.add(new Car(0,0,0));
            case 29,32,34,35 -> {cars.add(new Car(0,0,0));cars.add(new Car(1,2,2));}
            case 30,36,37,38,41 -> {cars.add(new Car(0,0,0));cars.add(new Car(1,3,3));cars.add(new Car(2,6,6));}
            case 39,42,44,45,47,50,51,54,58,59,60,61,65,67,68,69,73,74,75,76,77,79,82,83,84,
                 85,86,87,89,90,91,94,96,
                 97,98,99,101,102,103,106,108,110,112,116,119,121 -> {cars.add(new Car(0,0,0));cars.add(new Car(1,6,6));}
            case 31,40,49,57,64,72,81,93,95,105,107,109,111,115,118 -> cars.add(new Car(0,0,0));
            case 43,46,48,52,53,55,62,63,66,70,71,78,80,88,92,100,104,113,114,117,120,122 -> {cars.add(new Car(0,0,0));cars.add(new Car(1,3,3));cars.add(new Car(2,6,6));}
            case 56 -> {cars.add(new Car(0,0,0));cars.add(new Car(1,2,2));}
            default -> throw new IllegalStateException("case");
        }
        if(test==0||test==1||test==3||test==4)for(Car c:cars)ticket(c,1);
        if(test==2){ticket(cars.get(0),2);ticket(cars.get(1),1);}
        if(test==8||test==9)for(Car c:cars)ticket(c,2);
        if(test==10||test==11||test==12)ticket(cars.get(0),1);
        if(test==13||test==20||test==21)ticket(cars.get(0),3);
        if(test==22)ticket(cars.get(0),2);
        if(test==23)for(Car c:cars)ticket(c,2);
        if(test==19)ticket(cars.get(0),1);
        if(test==14||test==17)for(Car c:cars)ticket(c,1);
        if(test>=FIRST_CASE)seedDynamicQueue();
        // Reject invalid stop assignments BEFORE any test blocks are written.
        for(Car c:cars)if(!commissioned(c.startFloor)||!commissioned(c.endFloor))
            throw new IllegalStateException("uncommissioned_trip_target");
        Map<Integer,Integer> arrivingPerFloor=new LinkedHashMap<>();
        for(Ticket t:passengers){
            int slot=arrivingPerFloor.getOrDefault(t.endFloor,0);
            // Setup fails closed rather than silently assigning overlapping goals.
            if(slot>=PARKING.length)throw new IllegalStateException("landing_parking_capacity_exceeded");
            arrivingPerFloor.put(t.endFloor,slot+1);
            t.exitGoal=at(PARKING[slot][0],deck(t.endFloor)+1,PARKING[slot][1]);
        }
    }
    private boolean spawnTicket(Ticket t){
        BlockPos spawn=t.waitingSlot<0?
            at(9+t.seatIndex,deck(t.startFloor)+1,16+t.seatIndex):
            at(QUEUE_WAITING[t.waitingSlot][0],deck(t.startFloor)+1,QUEUE_WAITING[t.waitingSlot][1]);
        if(!level.getBlockState(spawn).isAir())return false;
        AABB occupancy=new AABB(spawn.getX()+.05,spawn.getY(),spawn.getZ()+.05,
            spawn.getX()+.95,spawn.getY()+2,spawn.getZ()+.95);
        if(!level.getEntitiesOfClass(LivingEntity.class,occupancy,LivingEntity::isAlive).isEmpty())return false;
        A3LiftVillager v=new A3LiftVillager(level);v.setPos(spawn.getX()+.5,spawn.getY(),spawn.getZ()+.5);
        v.setCustomName(Component.literal("Lane rider "+t.id));v.addTag(entityTag);v.setPersistenceRequired();v.setNoAi(true);
        if(!level.addFreshEntity(v))return false;
        // Controlled station doors are operated by the lift, NOT mob AI.
        if(v.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.GroundPathNavigation g)
            g.setCanOpenDoors(false);
        t.entity=v.getUUID();t.health=v.getHealth();
        t.lastMotionX=v.getX();t.lastMotionY=v.getY();t.lastMotionZ=v.getZ();
        t.motionBaselineInitialized=true;
        log("rider_spawn","ticket",Integer.toString(t.id),"pos",xyz(v),"car",Integer.toString(t.carId));return true;
    }
    /** The full body already passed the real door. Keep the SAME rider
     * visible and physically carried. Overlap only becomes legal HERE.
     * A stable unique UUID is the proof; no despawn, cloning or teleport. */
    private boolean retainVisibleNpcAfterEntry(Car c,Ticket t,Villager v){
        if(t.boarded||t.exited||!contains(c,v)||
            v.getBoundingBox().maxZ>=door(c.startFloor,0).getZ()-.03||
            c.riders.stream().filter(r->r.boarded&&!r.exited).count()>=profile.gameplayCapacity){
            finish("VISIBLE_NPC_ENTRY_PREFLIGHT_DENIED");return false;
        }
        stopControlledRoute(t);
        v.getNavigation().stop();v.setNoAi(true);v.setNoGravity(true);
        t.sourceEntityUuid=v.getUUID();t.health=v.getHealth();
        if(v instanceof A3LiftVillager special)special.setCabinOverlapAllowed(true);
        visibleCabinEntries++;
        maxVisibleCabinOccupancy=Math.max(maxVisibleCabinOccupancy,
            (int)c.riders.stream().filter(r->r.boarded&&!r.exited).count()+1);
        log("npc_visible_cabin_entry_verified","ticket",Integer.toString(t.id),
            "car",Integer.toString(c.id),"entity_uuid",v.getUUID().toString(),
            "whole_body_inside","true","entity_still_in_world","true",
            "attackable","true","no_despawn_or_respawn","true",
            "player_co_ride_not_yet_implemented","true");
        return true;
    }
    /** After a rider clears the actual cabin threshold, move the SAME real
     * entity towards the back of the cabin (one small Minecraft movement
     * per tick), leaving the two door throats physically usable. This
     * repairs v49's all-12 early collisions: rider 0 stayed at the front
     * (Z32.6), blocking rider 1's final approach to Z33.294. It does NOT
     * teleport, despawn, make the corridor pass-through, or waive block
     * collisions. Within this single car co-riders may overlap.
     */
    private boolean stageVisibleCabinRiders(Car c){
        if(c.mode!=Mode.WAIT_BOARD)return true;
        for(Ticket t:c.riders)if(t.boarded&&!t.exited&&!t.interiorStagingConfirmed){
            Villager v=rider(t);
            if(v==null||!v.isAlive()||!contains(c,v)){
                log("cabin_staging_denied","ticket",Integer.toString(t.id),
                    "reason","IDENTITY_OR_CABIN_BODY_MISSING");
                finish("CABIN_STAGING_BODY_LOST");return false;
            }
            BlockPos back=at(9+t.seatIndex%carWidth(),deck(c.startFloor)+1,10);
            double goalZ=back.getZ()+.5;
            double dz=goalZ-v.getZ();
            if(Math.abs(dz)<.17){
                t.interiorStagingConfirmed=true;onboardInteriorStagingConfirmed++;
                log("visible_onboard_interior_staging_verified",
                    "ticket",Integer.toString(t.id),"car",Integer.toString(c.id),
                    "same_uuid",v.getUUID().toString(),"pose",xyz(v),
                    "door_column_left_clear","true","only_real_entity_moves","true");
                continue;
            }
            Vec3 delta=new Vec3(0,0,Math.copySign(Math.min(CABIN_SETTLE_SPEED,Math.abs(dz)),dz));
            AABB next=v.getBoundingBox().move(delta);
            if(!bodyWithinCabin(c,next,v.getY())){
                finish("CABIN_STAGING_EXCEEDS_OWN_PHYSICAL_BODY");return false;
            }
            if(!level.getEntitiesOfClass(LivingEntity.class,next.inflate(.012),
                e->e.isAlive()&&e.getUUID()!=v.getUUID()&&
                  !permittedCabinBodyOverlap(t,next,e)).isEmpty()){
                t.interiorStagingBlockedTicks++;interiorStagingBlockDenials++;
                if(t.interiorStagingBlockedTicks>MAX_CABIN_SETTLE_STALL_TICKS){
                    log("cabin_staging_denied","ticket",Integer.toString(t.id),
                        "reason","FOREIGN_BODY_ON_STAGING_ROUTE","pose",xyz(v));
                    finish("CABIN_INTERIOR_PHYSICAL_STAGING_BLOCKED");return false;
                }
                continue;
            }
            double before=v.getZ();v.move(MoverType.SELF,delta);
            double actual=Math.abs(v.getZ()-before);
            if(actual<.01){
                t.interiorStagingBlockedTicks++;interiorStagingBlockDenials++;
            }else{
                t.interiorStagingBlockedTicks=0;onboardInteriorStagingTicks++;
            }
            if(t.interiorStagingBlockedTicks>MAX_CABIN_SETTLE_STALL_TICKS){
                finish("CABIN_STAGING_WORLD_BLOCKED");return false;
            }
        }
        return true;
    }
    /** FIFO remains real: rank zero's slot becomes vacant only when the
     * body's position has ACTUALLY left it. We may then let the next FIFO
     * rider begin the approach while the predecessor is still in the door
     * passage. This enables overlapping movement without allowing bodies
     * to overlap in the hallway. */
    private void releaseVacatedQueueHead(){
        for(Ticket t:passengers)if(!t.boarded&&t.waitingSlot==0&&
            (t.controlledActive||t.routeStarted)){
            Villager v=rider(t);if(v==null)continue;
            BlockPos head=at(QUEUE_WAITING[0][0],deck(t.startFloor)+1,QUEUE_WAITING[0][1]);
            double distance=Math.hypot(v.getX()-(head.getX()+.5),
                                       v.getZ()-(head.getZ()+.5));
            if(distance>.85){
                t.waitingSlot=-1;physicalQueueHeadVacatedEarly++;
                log("queue_head_physically_vacated_for_next_boarder",
                    "ticket",Integer.toString(t.id),"actual_body_pose",xyz(v),
                    "distance_from_head",f(distance),"no_teleport","true");
            }
        }
    }
    /** Grant independent REAL boarding paths to each physically arrived
     * queue head, before the previously granted actor has finished boarding.
     * The two door columns share a single protected open door session.
     * This is NOT logical out-of-order boarding: only the physically vacant
     * FIFO head can advance. */
    private void admitQueueHeadDuringOpenDoor(Car c){
        if(c.mode!=Mode.WAIT_BOARD||!doorOpen(c.y/5,true))return;
        for(Ticket t:c.riders)if(!t.boarded&&!t.exited&&t.waitingSlot==0&&
            !t.routeStarted&&!t.controlledActive){
            Villager v=rider(t);
            if(v==null||!v.isAlive())continue;
            BlockPos target=t.boardingViaApproach&&!t.boardingApproachDone?
                t.boardingApproach:t.seat;
            if(startControlledRoute(t,v,target,"BOARD_PARALLEL_FIFO_DOOR_WINDOW")){
                t.routeStarted=true;boardingDoorWindowGrants++;
                log("boarding_window_real_path_granted","ticket",Integer.toString(t.id),
                    "car",Integer.toString(c.id),"floor",Integer.toString(c.startFloor),
                    "slot",Integer.toString(t.waitingSlot),
                    "not_waiting_for_previous_rider_completion","true");
            }
        }
        int concurrent=0;
        for(Ticket t:c.riders)if(!t.boarded&&!t.exited&&t.controlledActive)concurrent++;
        if(concurrent>=2){
            boardingConcurrentRouteTicks++;
            if(ticks%10==0)log("boarding_multiple_riders_moving_same_door_opening",
                "car",Integer.toString(c.id),"active_rider_paths",Integer.toString(concurrent),
                "floor",Integer.toString(c.startFloor),"tick",Integer.toString(ticks),
                "real_entity_paths","true");
        }
    }
    private boolean verifyVisibleNpcAtDestination(Car c,Ticket t){
        Villager v=rider(t);
        if(!t.boarded||t.exited||t.carId!=c.id||c.mode!=Mode.WAIT_EXIT||
            c.y/5!=t.endFloor||c.z!=DOCK||!doorMatch(t.endFloor,true)||
            v==null||!v.isAlive()||t.sourceEntityUuid==null||
            !t.sourceEntityUuid.equals(v.getUUID())||!contains(c,v)){
            log("visible_cabin_destination_integrity_denied",
                "ticket",Integer.toString(t.id),"car",Integer.toString(c.id),
                "entity_uuid",v==null?"MISSING":v.getUUID().toString());
            finish("VISIBLE_CABIN_DESTINATION_IDENTITY_OR_BODY_LOST");return false;
        }
        unchangedUuidExitChecks++;
        log("npc_same_uuid_at_destination_before_exit","ticket",Integer.toString(t.id),
            "car",Integer.toString(c.id),"entity_uuid",v.getUUID().toString(),
            "no_respawn","true","still_visible","true","world_feet_y",f(v.getY()));
        return true;
    }
    private Villager rider(Ticket t){
        Entity e=t.entity==null?null:level.getEntity(t.entity);
        return e instanceof Villager v&&v.entityTags().contains(entityTag)?v:null;
    }
    /** One owner for on-foot movement. The Villager Brain remains frozen
     * while the navigation service is unable to grant a real route.
     * In v45 Q54 we enabled default AI FIRST; with no accepted route the
     * villager escaped the platform and fell (20 -> 4 health). This method
     * is the sole authority switch for a vanilla navigation leg. */
    private boolean travel(Villager v,BlockPos p,Ticket ticket,String action){
        v.getNavigation().stop();
        v.setNoAi(true);
        if(!v.onGround()){
            routeDeniedWhileFrozen++;
            log("route_grant_denied_actor_frozen","ticket",Integer.toString(ticket.id),
                "action",action,"reason","NOT_ON_GROUND","pose",xyz(v));
            return false;
        }
        if(v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent())
            v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        Path path=v.getNavigation().createPath(p,0);
        if(path==null||!path.canReach()||path.getNodeCount()<1){
            routeDeniedWhileFrozen++;
            if(ticks%20==0)log("route_grant_denied_actor_frozen",
                "ticket",Integer.toString(ticket.id),"action",action,
                "reason","NO_REACHABLE_VANILLA_PATH","pose",xyz(v));
            return false;
        }
        if(!v.getNavigation().moveTo(path,.48)){
            routeDeniedWhileFrozen++;
            if(ticks%20==0)log("route_grant_denied_actor_frozen",
                "ticket",Integer.toString(ticket.id),"action",action,
                "reason","NAV_MOVE_DENIED","pose",xyz(v));
            return false;
        }
        // Wake the Brain only AFTER the accepted, concrete Path exists.
        v.setNoAi(false);routeGrantsBeforeWake++;
        log("route_granted","ticket",Integer.toString(ticket.id),"action",action,
            "target",p.toShortString(),"nodes",Integer.toString(path.getNodeCount()),
            "brain_woken_only_after_grant","true");
        for(int i=0;i<path.getNodeCount();i++){
            var n=path.getNode(i);log("path_node","ticket",Integer.toString(ticket.id),
                "action",action,"index",Integer.toString(i),"pos",n.x+","+n.y+","+n.z);
        }
        return true;
    }
    /** Physically validated planar BFS solely for the disposable A3 fixture.
     * This is not a game routing system; production must use registered
     * PathNavigation/MovementController contracts. Only supported REAL floors,
     * open door cells and two blocks of headroom qualify. */
    private boolean safeFixtureFoot(BlockPos foot){
        int lx=foot.getX()-anchor.getX(),lz=foot.getZ()-anchor.getZ();
        if(lx<6||lx>14||lz<10||lz>18||!level.hasChunkAt(foot))return false;
        BlockState below=level.getBlockState(foot.below());
        if(!below.isSolid())return false;
        for(int dy=0;dy<=1;dy++){
            BlockPos cell=foot.above(dy);BlockState block=level.getBlockState(cell);
            if(block.is(DOOR_MATERIAL)&&block.getValue(DoorBlock.OPEN))continue;
            if(!block.getCollisionShape(level,cell).isEmpty())return false;
        }
        return true;
    }
    private List<Vec3> safeFixtureRoute(Villager v,BlockPos target){
        List<Vec3> result=new ArrayList<>();
        int y=target.getY();
        int sx=(int)Math.floor(v.getX())-anchor.getX(),
            sz=(int)Math.floor(v.getZ())-anchor.getZ();
        int gx=target.getX()-anchor.getX(),gz=target.getZ()-anchor.getZ();
        if(sx<6||sx>14||sz<10||sz>18||gx<6||gx>14||gz<10||gz>18||
            Math.abs(v.getY()-y)>.34||!safeFixtureFoot(target))return result;
        boolean[][] seen=new boolean[9][9];
        int[][] from=new int[81][2];
        for(int[] row:from){row[0]=-1;row[1]=-1;}
        java.util.ArrayDeque<int[]> todo=new java.util.ArrayDeque<>();
        todo.add(new int[]{sx,sz});seen[sx-6][sz-10]=true;
        int[] stepX={0,0,-1,1},stepZ={-1,1,0,0};
        while(!todo.isEmpty()){
            int[] cur=todo.removeFirst();
            if(cur[0]==gx&&cur[1]==gz)break;
            for(int i=0;i<4;i++){
                int nx=cur[0]+stepX[i],nz=cur[1]+stepZ[i];
                if(nx<6||nx>14||nz<10||nz>18||seen[nx-6][nz-10])continue;
                if(!safeFixtureFoot(at(nx,y-anchor.getY(),nz)))continue;
                seen[nx-6][nz-10]=true;
                from[(nx-6)*9+nz-10]=cur;
                todo.addLast(new int[]{nx,nz});
            }
        }
        if(!seen[gx-6][gz-10])return result;
        int cx=gx,cz=gz;
        while(cx!=sx||cz!=sz){
            result.add(new Vec3(at(cx,0,0).getX()+.5,y,at(0,0,cz).getZ()+.5));
            int[] prev=from[(cx-6)*9+cz-10];
            if(prev[0]<0||result.size()>81)return List.of();
            cx=prev[0];cz=prev[1];
        }
        java.util.Collections.reverse(result);
        return result;
    }
    /** A2-sized fixture-only EXIT_PARK aisle. The origin is the verified
     * landing-side door approach at X9 or X10 / Z16. Go to X10, advance
     * ALONG the reserved free X10 corridor to the exact destination Z row,
     * and only THEN step into X11->X12->X13. Existing parked people live
     * exclusively in X12/X13; a route which travels inside those columns
     * along Z would block against them and cause the v51 congestion.
     * Every emitted node must be a REAL safe floor cell; the standard
     * movement owner validates actual FULL AABB entity collision each tick.
     * This deliberately does not teach production pathfinding new rules. */
    private List<Vec3> physicalExitAisleRoute(Villager v,BlockPos goal){
        List<Vec3> nodes=new ArrayList<>();
        int currentX=(int)Math.floor(v.getX())-anchor.getX();
        int currentZ=(int)Math.floor(v.getZ())-anchor.getZ();
        int goalX=goal.getX()-anchor.getX();
        int goalZ=goal.getZ()-anchor.getZ();
        int floorDelta=goal.getY()-anchor.getY();
        if(currentX<9||currentX>10||currentZ<15||currentZ>17||
            goalX<12||goalX>13||goalZ<16||goalZ>18||
            Math.abs(goal.getY()-v.getY())>.34)return List.of();
        // First move to the safe aisle, not toward previously parked bodies.
        int x=10,z=currentZ;
        List<BlockPos> cells=new ArrayList<>();
        cells.add(at(x,floorDelta,z));
        while(z!=goalZ){z+=Integer.signum(goalZ-z);cells.add(at(x,floorDelta,z));}
        for(x=11;x<=goalX;x++)cells.add(at(x,floorDelta,goalZ));
        for(BlockPos cell:cells){
            exitAisleStepChecks++;
            if(!safeFixtureFoot(cell)){
                exitAisleDenials++;
                log("exit_aisle_preflight_denied","cell",cell.toShortString(),
                    "target",goal.toShortString(),"actual_pose",xyz(v));
                return List.of();
            }
            nodes.add(new Vec3(cell.getX()+.5,cell.getY(),cell.getZ()+.5));
        }
        return nodes;
    }
    /** Transfer route authority only after repeated vanilla Brain path loss.
     * Use the FULL path that vanilla has calculated, not a fabricated straight
     * line through walls or across uncommissioned station doors. */
    private boolean startControlledRoute(Ticket t,Villager v,BlockPos target,String action){
        if(t.controlledActive)return true;
        // A noAI villager cannot be trusted to progress on a running Brain
        // navigation path. Path calculation is a synchronous request only:
        // enable AI briefly to let vanilla plan, then freeze BEFORE next tick.
        v.getNavigation().stop();
        v.setNoAi(false);
        if(v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent())
            v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        Path path=v.getNavigation().createPath(target,0);
        v.setNoAi(true);
        List<Vec3> nodes=new ArrayList<>();
        boolean safeVanilla=path!=null&&path.canReach()&&
            path.getNodeCount()>0&&path.getNodeCount()<=160;
        boolean exitAisleRequired=test>=FIRST_CASE&&action.startsWith("EXIT_PARK");
        if(exitAisleRequired){
            nodes.addAll(physicalExitAisleRoute(v,target));
            if(nodes.isEmpty()){
                exitAisleDenials++;
                log("exit_aisle_route_denied","ticket",Integer.toString(t.id),
                    "action",action,"target",target.toShortString(),
                    "actual_pose",xyz(v),"no_world_bypass","true");
                return false;
            }
            exitAisleRoutesGranted++;
            log("exit_aisle_route_granted","ticket",Integer.toString(t.id),
                "action",action,"row_z",Integer.toString(target.getZ()-anchor.getZ()),
                "corridor_x","10","row_turn_x","11","parking_x",
                Integer.toString(target.getX()-anchor.getX()),
                "waypoints",Integer.toString(nodes.size()),
                "real_blocks_only","true","entity_aabb_check_each_tick","true");
        }else{
        if(safeVanilla){
            for(int i=0;i<path.getNodeCount();i++){
                var n=path.getNode(i);
                if(n.x<at(6,0,0).getX()||n.x>at(14,0,0).getX()||
                    n.z<at(0,0,10).getZ()||n.z>at(0,0,18).getZ()||
                    n.y!=target.getY()){
                    safeVanilla=false;break;
                }
                nodes.add(new Vec3(n.x+.5,n.y,n.z+.5));
            }
        }
        if(!safeVanilla){
            nodes.clear();
            // Lab-only deterministic, real-block safety reference. NOT a
            // second production AI: BFS is confined to this tiny TEST floor,
            // checks physical support, door state and collision passability.
            nodes.addAll(safeFixtureRoute(v,target));
            // A route can terminate in the SAME valid floor tile after the
            // general .27-waypoint tolerance stopped ~.07 block outside the
            // cabin lip. This is NOT a teleport or special walk through a
            // blocker: same physical tile, two blocks of headroom, ground
            // support, and the later real Entity.move collision still apply.
            if(nodes.isEmpty()&&Math.floor(v.getX())==target.getX()&&
                Math.floor(v.getZ())==target.getZ()&&
                Math.abs(v.getY()-target.getY())<.34&&safeFixtureFoot(target)){
                nodes.add(new Vec3(target.getX()+.5,target.getY(),target.getZ()+.5));
                log("same_tile_exact_center_alignment_granted",
                    "ticket",Integer.toString(t.id),"action",action,
                    "target",target.toShortString(),"pose",xyz(v),
                    "real_body_collision_enforced","true");
            }
            if(nodes.isEmpty()){
                log("controlled_route_denied","ticket",Integer.toString(t.id),
                    "action",action,"reason","NO_SAFE_REAL_BLOCK_ROUTE",
                    "target",target.toShortString(),"pose",xyz(v));return false;
            }
            fixturePathsDerivedFromSafeGrid++;
            log("fixture_path_safe_grid_used","ticket",Integer.toString(t.id),
                "action",action,"nodes",Integer.toString(nodes.size()),
                "real_block_validation","true","no_noclip_or_teleport","true");
        }else fixtureRoutesGranted++;
        }
        nodes.add(new Vec3(target.getX()+.5,target.getY(),target.getZ()+.5));
        // Brain AI was competing with externally issued PathNavigation.moveTo.
        // Keep the villager as a real vulnerable, colliding entity.
        v.getNavigation().stop();v.setNoAi(true);v.setNoGravity(false);
        t.controlledNodes.clear();t.controlledNodes.addAll(nodes);
        t.controlledNodeIndex=0;t.controlledStallTicks=0;t.controlledActive=true;
        t.controlledAction=action;t.controlledPreviousDistance=Double.POSITIVE_INFINITY;
        controlledFallbacks++;
        log("controlled_route_started","ticket",Integer.toString(t.id),"action",action,
            "target",target.toShortString(),"nodes",Integer.toString(nodes.size()),
            "start_pose",xyz(v),"movement","VANILLA_PATH_PHYSICAL_MOVE_NO_TELEPORT");
        return true;
    }
    /** Called before the cabin controller each tick. Collisions are resolved
     * by the actual Entity.move engine; a blocked segment fails closed. */
    /** Ignore another body only when BOTH are confirmed co-riders in the
     * SAME cabin, the next attempted body is fully inside its cabin, and
     * no one is leaving through the doorway. Off-cabin collisions remain. */
    private boolean permittedCabinBodyOverlap(Ticket moving,AABB candidate,LivingEntity other){
        if(moving.carId<0||moving.exited)return false;
        // An entering rider can join other occupants after its ENTIRE
        // candidate AABB crosses the open threshold. Not before.
        if(!moving.boarded&&lookupCar(moving.carId).mode!=Mode.WAIT_BOARD)return false;
        Car c=lookupCar(moving.carId);
        if(c==null||!bodyWithinCabin(c,candidate,candidate.minY))return false;
        if(other instanceof ServerPlayer){
            // Mixed real player transportation still needs a separate test.
            // The stationary player may physically overlap while both are
            // within the cabin; it is NEVER removed or moved by this rule.
            return bodyWithinCabin(c,other.getBoundingBox(),other.getY());
        }
        for(Ticket peer:c.riders)if(peer!=moving&&peer.boarded&&!peer.exited&&
            peer.entity!=null&&peer.entity.equals(other.getUUID())&&
            bodyWithinCabin(c,other.getBoundingBox(),other.getY())){
            cabinInternalOverlapChecks++;return true;
        }
        return false;
    }
    private boolean tickControlledRoute(Ticket t){
        if(!t.controlledActive)return true;
        Villager v=rider(t);
        if(v==null||!v.isAlive()){
            log("controlled_route_failed","ticket",Integer.toString(t.id),"reason","ENTITY_MISSING");
            controlledRouteFailures++;finish("CONTROLLED_ROUTE_ENTITY_MISSING");return false;
        }
        if(t.controlledNodeIndex>=t.controlledNodes.size()){
            t.controlledActive=false;
            log("controlled_route_waypoints_complete","ticket",Integer.toString(t.id),
                "action",t.controlledAction,"pose",xyz(v));return true;
        }
        Vec3 target=t.controlledNodes.get(t.controlledNodeIndex);
        double dx=target.x()-v.getX(),dz=target.z()-v.getZ();
        double distance=Math.hypot(dx,dz);
        if(Math.abs(target.y()-v.getY())>.35){
            log("controlled_route_failed","ticket",Integer.toString(t.id),"reason","HEIGHT_MISMATCH",
                "target_y",f(target.y()),"feet_y",f(v.getY()));
            controlledRouteFailures++;finish("CONTROLLED_ROUTE_UNSAFE_HEIGHT");return false;
        }
        // A3 v50 failure: Q109 ticket #2 stopped at Z23.735 while its
        // target was Z23.500. The center was "close" (<.27) but the last
        // .065 of the Villager AABB still stuck through the cabin edge.
        // Final boarding SEAT goals must be physically centered before the
        // whole-body admission check, while intermediary path nodes retain
        // normal leniency. No weakened AABB or pre-emptive boarding proof.
        boolean finalCabinBoardingGoal=t.controlledNodeIndex==t.controlledNodes.size()-1&&
            t.controlledAction.startsWith("BOARD")&&t.boardingApproachDone&&
            target.z()<door(t.startFloor,0).getZ();
        double reachedTolerance=finalCabinBoardingGoal?
            FINAL_BOARDING_CENTER_TOLERANCE:.27;
        if(distance<reachedTolerance){
            if(finalCabinBoardingGoal)log("final_boarding_center_reached_exactly",
                "ticket",Integer.toString(t.id),"distance",f(distance),
                "actual_pose",xyz(v),"no_teleport","true");
            t.controlledNodeIndex++;t.controlledStallTicks=0;
            if(t.controlledNodeIndex>=t.controlledNodes.size()){
                t.controlledActive=false;
                log("controlled_route_waypoints_complete","ticket",Integer.toString(t.id),
                    "action",t.controlledAction,"pose",xyz(v));
            }
            return true;
        }
        double amount=Math.min(CONTROLLED_WALK_STEP,distance);
        double beforeX=v.getX(),beforeY=v.getY(),beforeZ=v.getZ();
        // The physical entity remains attackable/colliding; only Brain route
        // takeover is disabled. No teleport and no forced block alteration.
        // Entity.move resolves WORLD-BLOCK collision, but passive Villagers
        // can still push each other. Reserve the next full-body AABB so
        // a guided route cannot shove queue members or alighters aside.
        Vec3 delta=new Vec3(dx/distance*amount,0,dz/distance*amount);
        AABB nextBody=v.getBoundingBox().move(delta).inflate(.012);
        List<LivingEntity> blockers=level.getEntitiesOfClass(LivingEntity.class,nextBody,
            e->e.isAlive()&&e.getUUID()!=v.getUUID()&&
                !permittedCabinBodyOverlap(t,nextBody,e));
        if(!blockers.isEmpty()){
            t.controlledStallTicks++;controlledBlockedTicks++;
            if(t.controlledStallTicks>CONTROLLED_MAX_STALL_TICKS){
                LivingEntity b=blockers.get(0);
                String peerTicket="UNKNOWN";
                for(Ticket peer:passengers)if(peer.entity!=null&&
                    peer.entity.equals(b.getUUID())){
                    peerTicket=Integer.toString(peer.id)+"/"+
                        (peer.exited?"ALREADY_PARKED":peer.boarded?"IN_TRIP":"IN_QUEUE");
                    break;
                }
                log("controlled_route_failed","ticket",Integer.toString(t.id),
                    "reason","OTHER_LIVING_BODY_BLOCKED","pose",xyz(v),
                    "blocked_action",t.controlledAction,
                    "blocker_uuid",b.getUUID().toString(),
                    "blocker_pose",xyz(b),"blocker_ticket_and_state",peerTicket,
                    "target",f(target.x())+","+f(target.y())+","+f(target.z()));
                controlledRouteFailures++;finish("CONTROLLED_ROUTE_ENTITY_CONGESTION");return false;
            }
            return true;
        }
        v.setYRot((float)(Math.toDegrees(Math.atan2(dz,dx))-90.0));
        v.move(MoverType.SELF,delta);
        double moved=Math.hypot(v.getX()-beforeX,v.getZ()-beforeZ);
        double vertical=Math.abs(v.getY()-beforeY);
        if(vertical>.2){
            log("controlled_route_failed","ticket",Integer.toString(t.id),"reason","UNEXPECTED_VERTICAL_MOVE",
                "delta_y",f(v.getY()-beforeY));
            controlledRouteFailures++;finish("CONTROLLED_ROUTE_UNSAFE_VERTICAL_MOVE");return false;
        }
        if(moved<.015){t.controlledStallTicks++;controlledBlockedTicks++;}
        else {t.controlledStallTicks=0;controlledFallbackSteps++;}
        if(ticks%10==0)log("controlled_route_tick","ticket",Integer.toString(t.id),
            "action",t.controlledAction,"waypoint",Integer.toString(t.controlledNodeIndex),
            "distance",f(distance),"moved",f(moved),"pose",xyz(v),
            "stalled",Integer.toString(t.controlledStallTicks));
        if(t.controlledStallTicks>CONTROLLED_MAX_STALL_TICKS){
            log("controlled_route_failed","ticket",Integer.toString(t.id),
                "reason","PHYSICAL_COLLISION_OR_NO_PROGRESS","pose",xyz(v),
                "target",f(target.x())+","+f(target.y())+","+f(target.z()));
            controlledRouteFailures++;finish("CONTROLLED_ROUTE_PHYSICAL_BLOCKED");return false;
        }
        return true;
    }
    private void stopControlledRoute(Ticket t){
        t.controlledActive=false;t.controlledNodes.clear();
        t.controlledNodeIndex=0;t.controlledStallTicks=0;
    }
    /** A verified exit means that the villager's WHOLE BODY has crossed the
     * door plane onto the fixed landing, and is parked near its UNIQUE slot.
     * A vanilla path may stop slightly short of a block center; requiring the
     * exact BlockPos would falsely fail physically safe alighting. */
    private boolean safelyParked(Car c,Ticket t,Villager v){
        if(v==null||t.exitGoal==null)return false;
        AABB b=v.getBoundingBox();
        return Math.abs(v.getY()-worldFeetY(c))<.34&&
            b.minX>at(6,0,0).getX()+.03&&b.maxX<at(14,0,0).getX()-.03&&
            b.minZ>at(0,0,15).getZ()+.12&&b.maxZ<at(0,0,19).getZ()-.04&&
            Math.hypot(v.getX()-t.exitGoal.getX()-.5,
                       v.getZ()-t.exitGoal.getZ()-.5)<.30;
    }
    /** Full-body clearance beyond the doorway, independent of parking. */
    private boolean bodyPastDoor(Car c,Villager v){
        if(v==null)return false;
        AABB b=v.getBoundingBox();
        return Math.abs(v.getY()-worldFeetY(c))<.34&&
            b.minX>at(6,0,0).getX()+.03&&b.maxX<at(14,0,0).getX()-.03&&
            b.minZ>at(0,0,15).getZ()+.12&&b.maxZ<at(0,0,19).getZ()-.04;
    }
    private boolean reachedDoorApproach(Ticket t,Villager v){
        return v!=null&&Math.abs(v.getY()-t.boardingApproach.getY())<.34&&
            Math.hypot(v.getX()-t.boardingApproach.getX()-.5,
                       v.getZ()-t.boardingApproach.getZ()-.5)<.90;
    }
    private boolean reachedExitApproach(Car c,Ticket t,Villager v){
        return bodyPastDoor(c,v)&&
            Math.hypot(v.getX()-t.exitApproach.getX()-.5,
                       v.getZ()-t.exitApproach.getZ()-.5)<.98;
    }
    private double exitDistance(Ticket t,Villager v){
        return Math.hypot(v.getX()-t.exitGoal.getX()-.5,
                          v.getZ()-t.exitGoal.getZ()-.5);
    }
    private void mode(Car c,Mode mode,String why){
        c.mode=mode;c.phaseTick=ticks;c.moveTick=0;
        log("car_phase","car",Integer.toString(c.id),"phase",mode.toString(),
            "why",why,"pose",c.y+","+c.z);
    }
    /** Gameplay contract: an empty cabin remains REAL and visible in DOCK.
     * There is no timeout-based despawn. The lab's final arena cleanup is a
     * separate concern and must not be confused with fleet retirement. */
    private boolean parkEmpty(Car c){
        if(c.z!=DOCK||c.mode!=Mode.RETIRE||
            c.riders.stream().anyMatch(t->!t.exited)||!doorMatch(c.endFloor,false))return false;
        if(c.live.isEmpty()||c.live.entrySet().stream().anyMatch(e->
            !level.hasChunkAt(e.getKey())||!level.getBlockState(e.getKey()).equals(e.getValue())))return false;
        // Retain the arrival reservation while this real body occupies DOCK.
        c.parkedSinceTick=ticks;c.parkCycles++;parkedCycles++;
        mode(c,Mode.PARKED_VISIBLE,"IDLE_VISIBLE_UNTIL_REAL_DOCK_DEMAND");
        log("cabin_parked_visible","car",Integer.toString(c.id),
            "floor",Integer.toString(c.endFloor),"tick",Integer.toString(ticks),
            "blocks_retained",Integer.toString(c.live.size()),
            "arrival_claim_owner",Integer.toString(arrivalReservations.getOrDefault(c.y,-1)),
            "not_retired_without_demand","true");
        // Completion belongs to PHYSICAL RIDER ALIGHTING, not to an empty
        // cabin becoming visible. Q46/v44 exposed that a REMATERIALIZED
        // cabin can carry an allocated-but-WAITING request ID while it is
        // temporarily parked at pickup; that cannot be a completed trip.
        if(c.assignedQueueRequest<0)return true; // initial idle body
        QueueRequest active=null;
        for(QueueRequest q:queueRequests)if(q.id==c.assignedQueueRequest){active=q;break;}
        if(active==null||active.carId!=c.id){
            finish("PARKING_ASSIGNED_QUEUE_ID_INVALID");return false;
        }
        if(active.state==QueueState.WAITING||active.state==QueueState.REPOSITIONING){
            // A reused parked cabin may still retain references to its
            // PREVIOUS physically alighted riders for evidence purposes.
            // No *unexited* passenger or living occupant is allowed.
            if(c.riders.stream().anyMatch(t->!t.exited)||
                !worldBodyClear(c,c.y,c.z,c.y,c.z)){
                log("empty_pickup_park_denied","car",Integer.toString(c.id),
                    "request",Integer.toString(active.id),"still_occupied","true");
                finish("EMPTY_PICKUP_STILL_HAS_OCCUPANT");return false;
            }
            log("empty_pickup_parked_without_trip_completion",
                "car",Integer.toString(c.id),"request",Integer.toString(active.id),
                "queue_state",active.state.toString(),"same_cabin_id","true",
                "trip_completion_counter_unchanged","true");
            return true;
        }
        if(active.state!=QueueState.BOARDING_OR_RIDING){
            finish("PARKING_UNEXPECTED_QUEUE_STATE");return false;
        }
        // v43 Q39: commit delivery ATOMICALLY before another cabin can evict
        // this parked body. This still requires every rider's physical proof.
        return commitCompletedQueueTrip(c,"ATOMIC_CABIN_PARKED_HANDOFF");
    }
    private boolean commitCompletedQueueTrip(Car c,String cause){
        if(c.assignedQueueRequest<0)return true; // initial idle / manual rigs
        QueueRequest r=null;
        for(QueueRequest q:queueRequests)if(q.id==c.assignedQueueRequest){r=q;break;}
        if(r==null){finish("QUEUE_ASSIGNED_REQUEST_NOT_FOUND");return false;}
        if(r.state==QueueState.COMPLETE){
            log("queue_completion_duplicate_denied","request",Integer.toString(r.id),
                "car",Integer.toString(c.id),"cause",cause);
            finish("QUEUE_DUPLICATE_COMPLETION");return false;
        }
        // An empty pickup/reposition also parks physically at the origin;
        // it must NOT be misreported as a delivered passenger journey.
        if(r.state==QueueState.REPOSITIONING)return true;
        if(r.state!=QueueState.BOARDING_OR_RIDING||r.carId!=c.id||
            c.mode!=Mode.PARKED_VISIBLE||c.y/5!=r.destination||
            !r.riders.stream().allMatch(t->t.boarded&&t.exited)){
            log("queue_completion_preflight_denied","request",Integer.toString(r.id),
                "car",Integer.toString(c.id),"cause",cause,
                "state",r.state.toString(),"pose",c.y+","+c.z+","+c.mode);
            finish("QUEUE_COMPLETION_PHYSICAL_PROOF_MISSING");return false;
        }
        r.state=QueueState.COMPLETE;r.completeTick=ticks;
        c.assignedQueueRequest=-1;queueCompleted++;
        queueMaxCompletion=Math.max(queueMaxCompletion,ticks-r.releaseTick);
        log("queue_ticket_completed","request",Integer.toString(r.id),
            "car",Integer.toString(c.id),"total_ticks",Integer.toString(ticks-r.releaseTick),
            "all_riders_physically_alighted","true","car_still_visible","true",
            "commit_cause",cause,"atomic_with_park","true");
        return true;
    }
    /** Only a different car's actual landing reservation may evict a parked
     * EMPTY car. Must be door-closed, claim-owned, unoccupied, and intact.
     * Never overwrite an observer, foreign edit or still-alighting passenger. */
    private boolean retireForArrival(Car parked,Car requester){
        if(requester==parked||parked.mode!=Mode.PARKED_VISIBLE||
            // A parked cabin can be retired only after its previous real
            // passenger contract has committed. This excludes pending pickup.
            parked.assignedQueueRequest>=0||
            parked.z!=DOCK||requester.endFloor*5!=parked.y||
            parked.riders.stream().anyMatch(t->!t.exited)||
            !doorMatch(parked.y/5,false)||
            !java.util.Objects.equals(arrivalReservations.get(parked.y),parked.id)||
            !worldBodyClear(parked,parked.y,parked.z,parked.y,parked.z)){
            parkingEvictionDeferrals++;
            log("parking_eviction_denied","requester",Integer.toString(requester.id),
                "parked_car",Integer.toString(parked.id),"state",parked.mode.toString(),
                "door_closed",Boolean.toString(doorMatch(parked.y/5,false)),
                "passengers_cleared",Boolean.toString(parked.riders.stream().allMatch(t->t.exited)));
            return false;
        }
        for(var e:parked.live.entrySet())if(!level.hasChunkAt(e.getKey())||
            !level.getBlockState(e.getKey()).equals(e.getValue())){
            log("parking_eviction_denied","requester",Integer.toString(requester.id),
                "parked_car",Integer.toString(parked.id),"reason","owned_world_cell_changed");
            finish("PARKING_EVICTION_WORLD_CONFLICT");return false;
        }
        log("parking_eviction_requested","parked_car",Integer.toString(parked.id),
            "requesting_car",Integer.toString(requester.id),
            "floor",Integer.toString(parked.y/5),
            "parked_visible_ticks",Integer.toString(ticks-parked.parkedSinceTick),
            "reason","REAL_LANDING_CONTENTION");
        for(var e:parked.live.entrySet())if(!write(e.getKey(),Blocks.AIR.defaultBlockState())){
            finish("PARKING_EVICTION_COMMIT_FAILED");return false;
        }
        parked.live.clear();arrivalReservations.remove(parked.y,parked.id);
        retired++;demandEvictions++;
        log("cabin_retired_on_demand","car",Integer.toString(parked.id),
            "requesting_car",Integer.toString(requester.id),
            "floor",Integer.toString(parked.y/5),
            "no_passenger_teleport","true","all_blocks_removed_and_verified","true");
        mode(parked,Mode.TEMPORARILY_UNMATERIALIZED,"PHYSICAL_DOCK_REQUIRED_BY_OTHER_CAR");
        return true;
    }
    /** Empty, parked cabin can take a new order using its EXISTING real
     * blocks and identity, without despawn + rematerialization. */
    private boolean reuseParkedCar(Car c,int destination){
        if(c.mode!=Mode.PARKED_VISIBLE||c.z!=DOCK||
            !commissioned(destination)||destination==c.y/5||
            !doorMatch(c.y/5,false)||c.riders.stream().anyMatch(t->!t.exited)||
            c.live.isEmpty()||c.live.entrySet().stream().anyMatch(e->
                !level.hasChunkAt(e.getKey())||!level.getBlockState(e.getKey()).equals(e.getValue())))return false;
        if(!java.util.Objects.equals(arrivalReservations.get(c.y),c.id))return false;
        int origin=c.y/5;
        arrivalReservations.remove(c.y,c.id);
        c.startFloor=origin;c.endFloor=destination;c.parkedSinceTick=-1;
        parkedReuseCount++;
        log("parked_car_reused_without_despawn","car",Integer.toString(c.id),
            "from",Integer.toString(origin),"to",Integer.toString(destination),
            "existing_blocks",Integer.toString(c.live.size()),
            "zero_recreated_blocks","true","ticket_source","TEST_ONLY_SCRIPTED_REQUEST");
        mode(c,Mode.UNDOCK,"NEW_REQUEST_REUSES_REAL_PARKED_CAR");
        return true;
    }
    private boolean parkedIntegrity(){
        for(Car c:cars)if(c.mode==Mode.PARKED_VISIBLE){
            parkedVisibleTicks++;
            if(!doorMatch(c.y/5,false)||c.live.isEmpty()||
                c.live.entrySet().stream().anyMatch(e->
                    !level.hasChunkAt(e.getKey())||!level.getBlockState(e.getKey()).equals(e.getValue()))){
                log("parked_car_integrity_failed","car",Integer.toString(c.id),
                    "floor",Integer.toString(c.y/5),"blocks",Integer.toString(c.live.size()));
                finish("PARKED_VISIBLE_WORLD_OR_DOOR_CHANGED");return false;
            }
            parkedVerifiedTicks++;
            if(ticks%20==0)log("parked_car_still_visible",
                "car",Integer.toString(c.id),"floor",Integer.toString(c.y/5),
                "age_ticks",Integer.toString(ticks-c.parkedSinceTick),
                "real_blocks",Integer.toString(c.live.size()),
                "other_car_request_absent_means_retained","true");
        }
        return true;
    }
    private int blockedFor(){return Math.max(0,ticks-100);}
    private boolean arrivalProtected(Car c){
        int target=c.endFloor*5;
        if(!java.util.Objects.equals(arrivalReservations.get(target),c.id))return false;
        for(Car other:cars)if(other!=c&&other.mode!=Mode.FINISHED&&
            other.mode!=Mode.TEMPORARILY_UNMATERIALIZED&&
            intersect(target,target+4,other.y,other.y+4)&&
            (other.z==DOCK||other.mode==Mode.DOCKING||other.mode==Mode.UNDOCK))return false;
        return true;
    }
    /** Claim a landing BEFORE entering its five-high row. One destination
     * may have only one arrival claim, but different floors can be reserved
     * concurrently, as in PoC ThreeLaneLiftTraffic.Registry. */
    private boolean claimArrival(Car c){
        int target=c.endFloor*5;
        Integer claimed=arrivalReservations.get(target);
        if(claimed!=null&&claimed==c.id)return true;
        if(claimed!=null){
            Car owner=null;for(Car candidate:cars)if(candidate.id==claimed)owner=candidate;
            if(owner==null||owner.mode!=Mode.PARKED_VISIBLE||
                !retireForArrival(owner,c))return false;
        }
        for(Car other:cars)if(other!=c&&other.mode!=Mode.FINISHED&&
            other.mode!=Mode.TEMPORARILY_UNMATERIALIZED&&
            intersect(target,target+4,other.y,other.y+4)&&
            (other.z==DOCK||other.mode==Mode.DOCKING||other.mode==Mode.UNDOCK)){
            if(other.mode==Mode.PARKED_VISIBLE){
                if(!retireForArrival(other,c))return false;
            }else return false;
        }
        arrivalReservations.put(target,c.id);
        log("arrival_reserved","car",Integer.toString(c.id),"targetY",Integer.toString(target));
        return true;
    }
    private void tickCar(Car c){
        if(rest>0||c.mode==Mode.FINISHED||c.mode==Mode.PARKED_VISIBLE||
            c.mode==Mode.TEMPORARILY_UNMATERIALIZED)return;
        int currentFloor=c.y/5;
        switch(c.mode){
            case WAIT_BOARD -> {
                if(!doorOpen(currentFloor,true)){if(ticks-c.phaseTick>60)finish("START_DOOR_FAILED");return;}
                if(c.riders.isEmpty()){mode(c,Mode.CLOSE_START,"EMPTY_ROUTE");return;}
                if(c.boardingIndex>=c.riders.size()){mode(c,Mode.CLOSE_START,"ALL_BOARD_CONFIRMED");return;}
                Ticket t=c.riders.get(c.boardingIndex);Villager v=rider(t);
                if(v==null){finish("BOARD_ACTOR_MISSING");return;}
                if(test>=FIRST_CASE&&t.waitingSlot>0){
                    if(ticks%20==0)log("boarding_waits_for_physical_queue_head",
                        "ticket",Integer.toString(t.id),"slot",Integer.toString(t.waitingSlot),
                        "floor",Integer.toString(t.startFloor));
                    return;
                }
                if(!t.routeStarted&&!t.controlledActive){
                    v.setNoGravity(false);
                    BlockPos target=t.boardingViaApproach&&!t.boardingApproachDone?t.boardingApproach:t.seat;
                    if((test>=FIRST_CASE?
                        startControlledRoute(t,v,target,"BOARD_SINGLE_OWNER"):
                        travel(v,target,t,t.boardingViaApproach&&!t.boardingApproachDone?
                            "BOARD_DOOR_APPROACH":"BOARD")))t.routeStarted=true;
                    else if(!t.boardingViaApproach&&ticks-c.phaseTick>=35){
                        // A fixed seat goal may be unreachable during crowded
                        // boarding. Try the real *front deck* cell, which lies
                        // within the strict whole-body cabin envelope.
                        BlockPos frontDeck=at(9+t.seatIndex,deck(c.startFloor)+1,11);
                        if((test>=FIRST_CASE?startControlledRoute(t,v,frontDeck,"BOARD_FRONT_DECK"):
                            travel(v,frontDeck,t,"BOARD_FRONT_DECK_REAL_BLOCK"))){
                            t.routeStarted=true;
                            log("board_front_deck_route_used","ticket",Integer.toString(t.id),
                                "goal",frontDeck.toShortString(),"actual_door_collision","enabled");
                        }
                    }
                    if(test>=FIRST_CASE&&!t.routeStarted&&ticks-c.phaseTick>75){
                        log("boarding_path_failure_fast","ticket",Integer.toString(t.id),
                            "seat",t.seat.toShortString(),"actor",xyz(v),
                            "door_states",doorStates(currentFloor),
                            "no_unverified_travel_allowed","true");
                        finish("BOARD_ROUTE_UNAVAILABLE_75_TICKS");return;
                    }
                    if(!t.routeStarted&&ticks%20==0)log("boarding_route_grant_pending",
                        "ticket",Integer.toString(t.id),"pose",xyz(v),
                        "age",Integer.toString(ticks-c.phaseTick),
                        "approach_reached",Boolean.toString(t.boardingApproachDone));
                }else if(t.boardingViaApproach&&!t.boardingApproachDone&&
                        reachedDoorApproach(t,v)){
                    stopControlledRoute(t);
                    t.boardingApproachDone=true;t.routeStarted=false;
                    v.getNavigation().stop();seatApproachesVerified++;
                    log("boarding_door_approach_verified","ticket",Integer.toString(t.id),
                        "pose",xyz(v),"approach",t.boardingApproach.toShortString(),
                        "seat_column",Integer.toString(t.seatIndex));
                }else if((!t.boardingViaApproach||t.boardingApproachDone)&&contains(c,v)&&
                    v.getBoundingBox().maxZ<door(currentFloor,0).getZ()-.03){
                    // Full-body door clearance is the physical acceptance
                    // point. DO NOT require a seat or separate NPC bodies
                    // once INSIDE: the game can have 21 logical occupants
                    // even when only two bodies fit on the floor.
                    logBoardingClearance(c,t,v,"WHOLE_BODY_INSIDE_DOOR");
                    if(!retainVisibleNpcAfterEntry(c,t,v))return;
                    t.boarded=true;t.boardTick=ticks;boarded++;
                    cabinEntryBodyVerified++;
                    log("boarding_verified","ticket",Integer.toString(t.id),
                        "car",Integer.toString(c.id),"body_inside","true",
                        "logical_cabin_occupant","true","npc_stays_visible","true",
                        "same_entity_uuid",v.getUUID().toString(),
                        "player_entities_untouched","true");
                    c.boardingIndex++;c.phaseTick=ticks;
                }else if(ticks%12==0&&contains(c,v)){
                    log("boarding_body_not_yet_clear_of_door","ticket",Integer.toString(t.id),
                        "car",Integer.toString(c.id),"pose",xyz(v),
                        "whole_body_required","true","next_rider_must_wait","true");
                }else if(ticks-c.phaseTick>BOARDING_RECOVERY_TICKS){
                    logBoardingClearance(c,t,v,"TIMEOUT");
                    log("boarding_timeout_diagnostic","ticket",Integer.toString(t.id),"body_inside",Boolean.toString(contains(c,v)),
                        "pose",xyz(v),"seat",t.seat.toShortString(),"navigation_done",Boolean.toString(v.getNavigation().isDone()),
                        "door_states",doorStates(currentFloor),"retries",Integer.toString(t.routeRetries),
                        "approach_enabled",Boolean.toString(t.boardingViaApproach),
                        "approach_reached",Boolean.toString(t.boardingApproachDone));
                    finish("BOARD_PATH_LOST_OR_TIMEOUT");
                }else if(ticks%30==0&&Math.hypot(v.getX()-(t.seat.getX()+.5),
                    v.getZ()-(t.seat.getZ()+.5))<1.5){
                    logBoardingClearance(c,t,v,"NEAR_SEAT");
                }else if(!t.controlledActive&&ticks%18==0&&t.routeRetries<8&&
                        (v.getNavigation().isDone()||Math.hypot(v.getX()-(t.seat.getX()+.5),v.getZ()-(t.seat.getZ()+.5))>3.4)){
                    t.routeRetries++;routeReassertions++;
                    // Villager brain can replace external path. If repeated
                    // attempts fail, approach through the correct door column
                    // and then resume the seat route; no teleportation.
                    if(t.routeRetries==3&&!t.boardingApproachDone){
                        t.boardingViaApproach=true;
                        log("boarding_approach_recovery_enabled","ticket",Integer.toString(t.id),
                            "pose",xyz(v),"waypoint",t.boardingApproach.toShortString());
                    }
                    BlockPos target=t.boardingViaApproach&&!t.boardingApproachDone?t.boardingApproach:t.seat;
                    log("route_authority_reassert","ticket",Integer.toString(t.id),
                        "attempt",Integer.toString(t.routeRetries),"pose",xyz(v),
                        "action",t.boardingViaApproach&&!t.boardingApproachDone?"DOOR_APPROACH":"SEAT");
                    if(t.routeRetries>=FALLBACK_AFTER_REASSERTS&&
                        (t.boardingApproachDone||t.boardingViaApproach)){
                        if(!startControlledRoute(t,v,target,
                            t.boardingApproachDone?"BOARD_SEAT":"BOARD_APPROACH")&&
                            test<FIRST_CASE)
                            travel(v,target,t,"BOARD_FALLBACK_DENIED_REASSERT");
                    }else if(test>=FIRST_CASE)
                        startControlledRoute(t,v,target,"BOARD_RETRY_SINGLE_OWNER");
                    else travel(v,target,t,t.boardingViaApproach&&!t.boardingApproachDone?
                        "BOARD_APPROACH_REASSERT":"BOARD_REASSERT");
                }
            }
            case CLOSE_START -> {
                if(!doorOpen(currentFloor,false)){if(ticks-c.phaseTick>50)finish("START_DOOR_BLOCKED");return;}
                for(Ticket t:c.riders){Villager v=rider(t);if(v!=null){v.setNoAi(true);v.setNoGravity(true);}}
                mode(c,Mode.UNDOCK,"DEPARTURE_GRANTED");
            }
            case UNDOCK -> {
                if(++c.moveTick%stepPeriod()!=0)return;
                int lane=c.endFloor>c.startFloor?UP:DOWN;
                if(c.z==lane){if(crossingOwner==c.id)crossingOwner=-1;
                    mode(c,c.endFloor>c.startFloor?Mode.ASCEND:Mode.DESCEND,"ENTERED_DIRECTION_LANE");return;}
                if(crossingOwner>=0&&crossingOwner!=c.id){crossingWaits++;return;}
                // v42 Q30: at F3, Car2's DOWN->UP crossover attempted to
                // intersect Car1's occupied UP-lane Y volume. This is
                // temporary traffic contention. Check BEFORE writing any
                // world blocks, never treat car-vs-car as foreign damage.
                if(collision(c,c.y,c.z-1)){
                    undockSpatialYieldTicks++;
                    if(c.undockSpatialYieldSince<0){
                        c.undockSpatialYieldSince=ticks;undockSpatialYieldEpisodes++;
                        log("undock_spatial_yield_started","car",Integer.toString(c.id),
                            "fromY",Integer.toString(c.y),"fromZ",Integer.toString(c.z),
                            "toZ",Integer.toString(c.z-1),"other_cars",poses());
                    }
                    // If we're STILL docked, release an unneeded crossover
                    // token so that other cars cannot be starved by an idle
                    // reservation. Mid-crossing retains the exclusive token.
                    if(c.z==DOCK&&crossingOwner==c.id)crossingOwner=-1;
                    if(ticks%20==0)log("undock_spatial_yield_progress",
                        "car",Integer.toString(c.id),"wait_ticks",
                        Integer.toString(ticks-c.undockSpatialYieldSince),"other_cars",poses());
                    if(ticks-c.undockSpatialYieldSince>MAX_UNDOCK_SPATIAL_YIELD_TICKS)
                        finish("UNDOCK_SPATIAL_CONTENTION_STALL");
                    return;
                }
                if(c.undockSpatialYieldSince>=0){
                    log("undock_spatial_yield_released","car",Integer.toString(c.id),
                        "wait_ticks",Integer.toString(ticks-c.undockSpatialYieldSince),
                        "other_cars",poses());
                    c.undockSpatialYieldSince=-1;
                }
                if(crossingOwner<0){crossingOwner=c.id;log("crossing_reserved","car",Integer.toString(c.id),
                    "from","DOCK","to",lane==UP?"UP":"DOWN");}
                if(!step(c,0,-1)){
                    // Source/block/unknown entity still aborts. The cabin
                    // collision has been handled above as bounded yield.
                    finish("UNDOCK_PHYSICAL_STEP_DENIED");
                }
            }
            case ASCEND,DESCEND -> {
                if(++c.moveTick%stepPeriod()!=0)return;
                int goal=c.endFloor*5;
                if(c.y==goal){mode(c,Mode.DOCKING,"ARRIVED_AT_DECK_IN_LANE");return;}
                int d=c.mode==Mode.ASCEND?1:-1;
                // Q45/v44: claiming at <=5 was one block TOO LATE. An
                // inbound UP car could be at Y14 beside a loaded DOCK->UP
                // departure at Y15. The two then formed a true spatial
                // dependency cycle: neither could legally clear the other.
                // Stop at Y9 (a 6-block approach) BEFORE overlap can start.
                if(Math.abs(goal-c.y)<=ARRIVAL_APPROACH_LEASE_DISTANCE){
                    if(!claimArrival(c)){
                        dockWaits++;arrivalApproachWaitTicks++;
                        if(c.arrivalApproachSince<0){
                            c.arrivalApproachSince=ticks;arrivalApproachHoldEpisodes++;
                            log("arrival_approach_held","car",Integer.toString(c.id),
                                "targetY",Integer.toString(goal),"currentY",Integer.toString(c.y),
                                "distance",Integer.toString(Math.abs(goal-c.y)),
                                "other_cars",poses(),"no_unsafe_lane_entry","true");
                        }
                        return;
                    }
                    if(c.arrivalApproachSince>=0){
                        log("arrival_approach_released","car",Integer.toString(c.id),
                            "wait_ticks",Integer.toString(ticks-c.arrivalApproachSince),
                            "targetY",Integer.toString(goal),"currentY",Integer.toString(c.y));
                        c.arrivalApproachSince=-1;
                    }
                }
                // A car crossing out of the dock at the adjacent floor can
                // temporarily occupy the next 3D volume. This is NORMAL
                // scheduling contention, not permission to override safety.
                if(collision(c,c.y+d,c.z)){
                    verticalYieldTicks++;
                    if(c.verticalYieldSince<0)c.verticalYieldSince=ticks;
                    if(ticks%10==0)log("vertical_yield_to_other_car",
                        "car",Integer.toString(c.id),"candidateY",Integer.toString(c.y+d),
                        "laneZ",Integer.toString(c.z),"waiting_since",Integer.toString(c.verticalYieldSince),
                        "other_cars",poses());
                    if(ticks-c.verticalYieldSince>MAX_VERTICAL_YIELD_TICKS)
                        finish("VERTICAL_YIELD_STALL");
                    return;
                }
                c.verticalYieldSince=-1;
                if(!step(c,d,0)){
                    // Non-owned cells, entity bodies and inconsistent cabin
                    // blocks MUST still fail rather than silently be erased.
                    finish("VERTICAL_STEP_DENIED");
                }
            }
            case DOCKING -> {
                if(++c.moveTick%stepPeriod()!=0)return;
                if(c.z==DOCK){if(crossingOwner==c.id)crossingOwner=-1;
                    mode(c,Mode.WAIT_EXIT,"DOCKED_FOR_ALIGHT");return;}
                if(!arrivalProtected(c)){dockWaits++;return;}
                if(crossingOwner>=0&&crossingOwner!=c.id){crossingWaits++;return;}
                if(crossingOwner<0){crossingOwner=c.id;
                    log("arrival_and_crossing_reserved","car",Integer.toString(c.id),
                        "floor",Integer.toString(c.endFloor),"lane",c.z==UP?"UP":"DOWN");}
                if(collision(c,c.y,c.z+1)){dockWaits++;return;}
                if(!step(c,0,1)){finish("DOCK_PHYSICAL_STEP_DENIED");}
            }
            case WAIT_EXIT -> {
                if(!doorOpen(c.endFloor,true)){if(ticks-c.phaseTick>50)finish("DEST_DOOR_FAILED");return;}
                if(c.exitIndex>=c.riders.size()){mode(c,Mode.RETIRE,"ALL_ALIGHT_CONFIRMED");return;}
                Ticket t=c.riders.get(c.riders.size()-c.exitIndex-1);
                if(t.exitStageTick<0&&!verifyVisibleNpcAtDestination(c,t))return;
                Villager v=rider(t);
                if(v==null){finish("EXIT_ACTOR_MISSING");return;}
                if(t.exitStageTick<0)t.exitStageTick=ticks;
                // STAGE 1: move straight forward and clear the ENTIRE door
                // before turning sideways. Position only counts after AABB.
                if(!t.exitCleared){
                    if(!t.exitRouteStarted){
                        v.setNoGravity(false);
                        if((test>=FIRST_CASE?startControlledRoute(t,v,t.exitApproach,"EXIT_CLEAR_SINGLE_OWNER"):
                            travel(v,t.exitApproach,t,"EXIT_CLEAR_DOOR"))){
                            t.exitRouteStarted=true;t.exitLastProgressTick=ticks;
                            t.bestExitDistance=Math.hypot(v.getX()-t.exitApproach.getX()-.5,
                                v.getZ()-t.exitApproach.getZ()-.5);
                        }else if(ticks-t.exitStageTick>60)finish("EXIT_CLEAR_ROUTE_NOT_GRANTED");
                    }else if(reachedExitApproach(c,t,v)){
                        stopControlledRoute(t);
                        if(v instanceof A3LiftVillager special)
                            special.setCabinOverlapAllowed(false);
                        t.exitCleared=true;t.exitRouteStarted=false;
                        v.getNavigation().stop();t.exitRouteRetries=0;t.exitStageTick=ticks;
                        t.bestExitDistance=Double.POSITIVE_INFINITY;
                        log("physical_door_clearance_verified","ticket",Integer.toString(t.id),
                            "pose",xyz(v),"approach",t.exitApproach.toShortString(),
                            "whole_body_past_door","true");
                    }else{
                        double dist=Math.hypot(v.getX()-t.exitApproach.getX()-.5,
                            v.getZ()-t.exitApproach.getZ()-.5);
                        if(dist<t.bestExitDistance-.12){t.bestExitDistance=dist;t.exitLastProgressTick=ticks;}
                        if(!t.controlledActive&&ticks%18==0&&t.exitRouteRetries<6&&
                            (v.getNavigation().isDone()||ticks-t.exitLastProgressTick>25)){
                            t.exitRouteRetries++;routeReassertions++;
                            log("exit_clear_route_reassert","ticket",Integer.toString(t.id),
                                "attempt",Integer.toString(t.exitRouteRetries),"distance",f(dist),
                                "pose",xyz(v));
                            if(t.exitRouteRetries>=FALLBACK_AFTER_REASSERTS&&
                                startControlledRoute(t,v,t.exitApproach,"EXIT_CLEAR"))t.exitLastProgressTick=ticks;
                            else if((test>=FIRST_CASE?
                                startControlledRoute(t,v,t.exitApproach,"EXIT_CLEAR_RETRY"):
                                travel(v,t.exitApproach,t,"EXIT_CLEAR_REASSERT")))t.exitLastProgressTick=ticks;
                        }
                        if(ticks%20==0)log("exit_clearance_probe","ticket",Integer.toString(t.id),
                            "stage","CLEAR_DOOR","pose",xyz(v),
                            "approach",t.exitApproach.toShortString(),"distance",f(dist),
                            "whole_body_past_door",Boolean.toString(bodyPastDoor(c,v)),
                            "reassertions",Integer.toString(t.exitRouteRetries));
                        if(ticks-t.exitStageTick>EXIT_CLEAR_TICKS){
                            log("exit_timeout_diagnostic","ticket",Integer.toString(t.id),
                                "stage","CLEAR_DOOR","pose",xyz(v),
                                "approach",t.exitApproach.toShortString(),"distance",f(dist),
                                "reassertions",Integer.toString(t.exitRouteRetries));
                            finish("EXIT_CLEAR_DOOR_TIMEOUT");
                        }
                    }
                    return;
                }
                // STAGE 2: walk laterally to this passenger's globally unique
                // floor parking reservation; finish only with physical proof.
                if(!t.exitRouteStarted){
                    // Controlled fallback may have frozen the Brain. Do NOT
                    // re-enable it until travel() has accepted a fresh path.
                    v.setNoGravity(false);
                    if((test>=FIRST_CASE?startControlledRoute(t,v,t.exitGoal,"EXIT_PARK_SINGLE_OWNER"):
                        travel(v,t.exitGoal,t,"EXIT_PARK"))){
                        t.exitRouteStarted=true;t.exitLastProgressTick=ticks;
                        t.bestExitDistance=exitDistance(t,v);
                    }else if(ticks-t.exitStageTick>65)finish("EXIT_PARK_ROUTE_NOT_GRANTED");
                }else if(safelyParked(c,t,v)){
                    stopControlledRoute(t);
                    t.exited=true;t.exitTick=ticks;exited++;v.getNavigation().stop();v.setNoAi(true);
                    exitExactParkingVerifications++;
                    if(v instanceof A3LiftVillager special)special.setCabinOverlapAllowed(false);
                    log("alighting_verified","ticket",Integer.toString(t.id),"car",Integer.toString(c.id),
                        "pose",xyz(v),"parking",t.exitGoal.toShortString(),
                        "staged_clearance","true","whole_body_clear","true",
                        "trip_ticks",Integer.toString(t.exitTick-t.boardTick));
                    c.exitIndex++;c.phaseTick=ticks;
                }else{
                    double dist=exitDistance(t,v);
                    if(dist<t.bestExitDistance-.12){t.bestExitDistance=dist;t.exitLastProgressTick=ticks;}
                    if(!t.controlledActive&&ticks%18==0&&t.exitRouteRetries<8&&
                        (v.getNavigation().isDone()||ticks-t.exitLastProgressTick>24)){
                        t.exitRouteRetries++;routeReassertions++;
                        log("exit_route_reassert","ticket",Integer.toString(t.id),
                            "stage","PARK","attempt",Integer.toString(t.exitRouteRetries),
                            "distance",f(dist),"nav_done",Boolean.toString(v.getNavigation().isDone()),
                            "pose",xyz(v));
                        if(t.exitRouteRetries>=FALLBACK_AFTER_REASSERTS&&
                            startControlledRoute(t,v,t.exitGoal,"EXIT_PARK"))t.exitLastProgressTick=ticks;
                        else if((test>=FIRST_CASE?
                            startControlledRoute(t,v,t.exitGoal,"EXIT_PARK_RETRY"):
                            travel(v,t.exitGoal,t,"EXIT_PARK_REASSERT")))t.exitLastProgressTick=ticks;
                    }
                    if(ticks%20==0)log("exit_clearance_probe","ticket",Integer.toString(t.id),
                        "stage","PARK","pose",xyz(v),"parking",t.exitGoal.toShortString(),
                        "distance",f(dist),"whole_body_parked",Boolean.toString(safelyParked(c,t,v)),
                        "nav_done",Boolean.toString(v.getNavigation().isDone()),
                        "reassertions",Integer.toString(t.exitRouteRetries));
                    int stageAge=ticks-t.exitStageTick;
                    int progressAge=ticks-t.exitLastProgressTick;
                    // V43 Q42: after 205 ticks the actor was still making
                    // collision-resolved progress (1.226 blocks from slot).
                    // Do not grant PASS early or relax the whole-body zone.
                    if(stageAge>EXIT_PARK_TICKS&&
                        (progressAge>EXIT_PARK_STALL_TICKS||stageAge>EXIT_PARK_HARD_TICKS)){
                        log("exit_timeout_diagnostic","ticket",Integer.toString(t.id),
                            "stage","PARK","pose",xyz(v),"parking",t.exitGoal.toShortString(),
                            "distance",f(dist),"progress_age",Integer.toString(progressAge),
                            "stage_age",Integer.toString(stageAge),
                            "reassertions",Integer.toString(t.exitRouteRetries),
                            "navigation_done",Boolean.toString(v.getNavigation().isDone()),
                            "door_states",doorStates(c.endFloor));
                        finish(progressAge>EXIT_PARK_STALL_TICKS?
                            "EXIT_PARK_NO_PROGRESS_TIMEOUT":"EXIT_PARK_HARD_DEADLINE");
                    }else if(stageAge>EXIT_PARK_TICKS&&ticks%20==0){
                        log("exit_park_progress_grace","ticket",Integer.toString(t.id),
                            "stage_age",Integer.toString(stageAge),
                            "last_progress_age",Integer.toString(progressAge),
                            "distance",f(dist),"whole_body_parked",Boolean.toString(safelyParked(c,t,v)));
                    }
                }
            }
            case RETIRE -> {
                if(!doorOpen(c.endFloor,false)){if(ticks-c.phaseTick>45)finish("ALIGHT_DOOR_STILL_BLOCKED");return;}
                if(!parkEmpty(c))finish("PARKED_CAR_INTEGRITY_OR_OCCUPANCY_FAILED");
            }
            case PARKED_VISIBLE,TEMPORARILY_UNMATERIALIZED,FINISHED -> {}
        }
    }
    private void addRequest(int tick,int origin,int destination,int count){
        queueRequests.add(new QueueRequest(queueRequests.size(),tick,origin,destination,count));
    }
    private void seedDynamicQueue(){
        switch(test){
            case 28 -> {addRequest(1,0,2,1);addRequest(50,2,0,1);}
            case 29 -> {addRequest(1,0,2,1);addRequest(1,2,0,1);addRequest(170,2,0,1);}
            case 30 -> {addRequest(1,0,6,1);addRequest(1,3,0,1);addRequest(1,6,3,1);
                        addRequest(90,6,0,1);addRequest(110,3,6,1);}
            case 31 -> {addRequest(1,2,0,1);addRequest(110,0,2,1);}
            case 32 -> {addRequest(1,0,1,1);addRequest(1,2,1,1);}
            case 33,34 -> {addRequest(1,0,2,1);addRequest(40,2,0,1);
                           addRequest(80,0,2,1);addRequest(120,2,0,1);}
            case 35 -> {addRequest(1,0,1,1);addRequest(1,2,1,1);addRequest(450,0,2,1);}
            // Q36 is EXACTLY the known v42 Q30 failure sequence to test
            // the horizontal car-vs-car crossover yield without cherry-pick.
            case 36 -> {addRequest(1,0,6,1);addRequest(1,3,0,1);addRequest(1,6,3,1);
                        addRequest(90,6,0,1);addRequest(110,3,6,1);}
            case 37 -> {addRequest(1,0,3,1);addRequest(1,3,6,1);addRequest(1,6,0,1);
                        addRequest(75,3,0,1);addRequest(105,6,3,1);addRequest(135,0,6,1);}
            case 38 -> {addRequest(1,0,6,1);addRequest(1,3,0,1);addRequest(1,6,3,1);
                        addRequest(60,3,6,1);addRequest(130,6,0,1);addRequest(210,0,3,1);}
            case 39 -> {addRequest(1,3,0,1);addRequest(1,6,3,1);addRequest(90,0,6,1);
                        addRequest(150,3,6,1);}
            case 40 -> {addRequest(1,0,6,1);addRequest(50,6,0,1);addRequest(120,0,3,1);}
            case 41 -> {addRequest(1,0,6,1);addRequest(35,3,0,1);addRequest(80,6,3,1);
                        addRequest(120,3,6,1);addRequest(165,0,3,1);addRequest(220,6,0,1);}
            case 42,45 -> {addRequest(1,0,6,2);addRequest(20,6,0,2);addRequest(90,0,3,2);
                        addRequest(130,3,6,2);addRequest(180,6,3,2);}
            // Q43, Q44 and Q45 replay the unchanged schedules which exposed
            // three separate defects in v43. NO random cherry-picked cases.
            case 43 -> {addRequest(1,0,6,1);addRequest(1,3,0,1);addRequest(1,6,3,1);
                        addRequest(90,6,0,1);addRequest(110,3,6,1);}
            case 44 -> {addRequest(1,3,0,1);addRequest(1,6,3,1);addRequest(90,0,6,1);
                        addRequest(150,3,6,1);}
            case 46 -> {addRequest(1,0,6,1);addRequest(1,3,0,1);addRequest(1,6,3,1);
                        addRequest(90,6,0,1);addRequest(110,3,6,1);
                        addRequest(180,0,3,1);addRequest(240,6,3,1);}
            case 47 -> {addRequest(1,0,6,2);addRequest(1,6,0,2);
                        addRequest(120,3,6,2);addRequest(160,6,3,2);}
            case 48 -> {addRequest(1,0,3,1);addRequest(1,3,6,1);addRequest(1,6,0,1);
                        addRequest(70,3,0,1);addRequest(95,6,3,1);
                        addRequest(115,0,6,1);addRequest(190,3,6,1);}
            case 49,50 -> {addRequest(1,0,6,1);addRequest(40,6,0,1);
                           addRequest(80,0,3,1);addRequest(120,3,6,1);addRequest(160,6,3,1);}
            // EXACT Q45 & Q46 frozen regression sequences from real v44.
            case 51 -> {addRequest(1,0,6,2);addRequest(20,6,0,2);addRequest(90,0,3,2);
                        addRequest(130,3,6,2);addRequest(180,6,3,2);}
            case 52 -> {addRequest(1,0,6,1);addRequest(1,3,0,1);addRequest(1,6,3,1);
                        addRequest(90,6,0,1);addRequest(110,3,6,1);
                        addRequest(180,0,3,1);addRequest(240,6,3,1);}
            case 53 -> {addRequest(1,0,6,2);addRequest(1,3,0,1);addRequest(1,6,3,1);
                        addRequest(80,6,0,2);addRequest(120,3,6,1);
                        addRequest(160,0,3,1);addRequest(220,6,3,2);}
            case 54 -> {addRequest(1,0,3,2);addRequest(1,6,3,2);addRequest(70,3,6,2);
                        addRequest(130,3,0,2);addRequest(210,0,6,1);addRequest(260,6,0,1);}
            case 55 -> {addRequest(1,0,6,1);addRequest(1,3,0,1);addRequest(1,6,3,2);
                        addRequest(60,6,0,1);addRequest(90,0,3,1);addRequest(125,3,6,2);
                        addRequest(170,6,3,1);addRequest(215,0,6,1);}
            // Exact v42 Q35 physical same CabinId after real eviction.
            case 56 -> {addRequest(1,0,1,1);addRequest(1,2,1,1);
                        addRequest(450,0,2,1);}
            case 57,58,64,65 -> {addRequest(1,0,6,1);addRequest(40,6,0,1);
                           addRequest(80,0,3,1);addRequest(120,3,6,1);
                           addRequest(160,6,3,1);addRequest(200,3,0,1);
                           addRequest(240,0,6,1);}
            // Q59 EXACT Q54 frozen schedule: raw v45 HEALTH_LOSS_OR_RIDER_MISSING.
            // Q60 uses a distinct F3 contention cadence, without modifying Q59.
            case 59 -> {addRequest(1,0,3,2);addRequest(1,6,3,2);addRequest(70,3,6,2);
                        addRequest(130,3,0,2);addRequest(210,0,6,1);addRequest(260,6,0,1);}
            case 60 -> {addRequest(1,0,3,2);addRequest(1,6,3,2);addRequest(110,3,0,2);
                        addRequest(170,3,6,2);addRequest(270,0,6,1);addRequest(320,6,0,1);}
            case 61 -> {addRequest(1,0,6,2);addRequest(20,6,0,2);addRequest(90,0,3,2);
                        addRequest(130,3,6,2);addRequest(180,6,3,2);}
            case 62 -> {addRequest(1,0,6,1);addRequest(1,3,0,1);addRequest(1,6,3,1);
                        addRequest(90,6,0,1);addRequest(110,3,6,1);
                        addRequest(180,0,3,1);addRequest(240,6,3,1);}
            case 63 -> {addRequest(1,0,6,1);addRequest(1,3,0,1);addRequest(1,6,3,2);
                        addRequest(60,6,0,1);addRequest(90,0,3,1);addRequest(125,3,6,2);
                        addRequest(170,6,3,1);addRequest(215,0,6,1);}
            case 66 -> {addRequest(1,0,6,2);addRequest(1,3,0,1);addRequest(1,6,3,1);
                        addRequest(80,6,0,2);addRequest(120,3,6,1);
                        addRequest(160,0,3,1);addRequest(220,6,3,2);}
            case 67 -> {addRequest(1,0,3,2);addRequest(1,6,3,2);addRequest(70,3,6,2);
                        addRequest(130,3,0,2);addRequest(210,0,6,1);addRequest(260,6,0,1);}
            case 68 -> {addRequest(1,0,3,2);addRequest(1,6,3,2);addRequest(110,3,0,2);
                        addRequest(170,3,6,2);addRequest(270,0,6,1);addRequest(320,6,0,1);}
            case 69 -> {addRequest(1,0,6,2);addRequest(20,6,0,2);addRequest(90,0,3,2);
                        addRequest(130,3,6,2);addRequest(180,6,3,2);}
            case 70 -> {addRequest(1,0,6,1);addRequest(1,3,0,1);addRequest(1,6,3,1);
                        addRequest(90,6,0,1);addRequest(110,3,6,1);
                        addRequest(180,0,3,1);addRequest(240,6,3,1);}
            case 71 -> {addRequest(1,0,6,1);addRequest(1,3,0,1);addRequest(1,6,3,2);
                        addRequest(60,6,0,1);addRequest(90,0,3,1);addRequest(125,3,6,2);
                        addRequest(170,6,3,1);addRequest(215,0,6,1);}
            case 72,73 -> {addRequest(1,0,6,1);addRequest(40,6,0,1);
                           addRequest(80,0,3,1);addRequest(120,3,6,1);
                           addRequest(160,6,3,1);addRequest(200,3,0,1);
                           addRequest(240,0,6,1);}
            // Eight real Villagers start in one visual serpentine on F0.
            // F3/F6 destination parking has four reserved places each.
            case 74,79 -> {addRequest(1,0,3,2);addRequest(1,0,6,2);
                        addRequest(1,0,3,2);addRequest(1,0,6,2);}
            // The five previously failed v47 sequences are unmodified.
            case 75 -> {addRequest(1,0,3,2);addRequest(1,6,3,2);addRequest(70,3,6,2);
                        addRequest(130,3,0,2);addRequest(210,0,6,1);addRequest(260,6,0,1);}
            case 76 -> {addRequest(1,0,3,2);addRequest(1,6,3,2);addRequest(110,3,0,2);
                        addRequest(170,3,6,2);addRequest(270,0,6,1);addRequest(320,6,0,1);}
            case 77 -> {addRequest(1,0,6,2);addRequest(20,6,0,2);addRequest(90,0,3,2);
                        addRequest(130,3,6,2);addRequest(180,6,3,2);}
            case 78 -> {addRequest(1,0,6,1);addRequest(1,3,0,1);addRequest(1,6,3,2);
                        addRequest(60,6,0,1);addRequest(90,0,3,1);addRequest(125,3,6,2);
                        addRequest(170,6,3,1);addRequest(215,0,6,1);}
            case 80 -> {addRequest(1,0,6,1);addRequest(1,3,0,1);addRequest(1,6,3,1);
                        addRequest(90,6,0,1);addRequest(110,3,6,1);
                        addRequest(180,0,3,1);addRequest(240,6,3,1);}
            case 81,82 -> {addRequest(1,0,6,1);addRequest(40,6,0,1);
                           addRequest(80,0,3,1);addRequest(120,3,6,1);
                           addRequest(160,6,3,1);addRequest(200,3,0,1);
                           addRequest(240,0,6,1);}
            // Eight riders join F0 over time, testing real vacancy/advancement.
            case 83 -> {addRequest(1,0,3,2);addRequest(45,0,6,2);
                        addRequest(90,0,3,2);addRequest(135,0,6,2);}
            // Eight riders on F3 (+ a separate F0 pair) cannot steal seats.
            // Six arrive from F3 and two from F0; no destination has >6 parks.
            case 84,91 -> {addRequest(1,3,0,2);addRequest(1,3,6,2);
                        addRequest(75,3,0,2);addRequest(150,0,6,2);}
            case 85 -> {addRequest(1,0,3,2);addRequest(1,6,3,2);addRequest(70,3,6,2);
                        addRequest(130,3,0,2);addRequest(210,0,6,1);addRequest(260,6,0,1);}
            case 86 -> {addRequest(1,0,3,2);addRequest(1,6,3,2);addRequest(110,3,0,2);
                        addRequest(170,3,6,2);addRequest(270,0,6,1);addRequest(320,6,0,1);}
            case 87 -> {addRequest(1,0,6,2);addRequest(20,6,0,2);addRequest(90,0,3,2);
                        addRequest(130,3,6,2);addRequest(180,6,3,2);}
            case 88 -> {addRequest(1,0,6,1);addRequest(1,3,0,1);addRequest(1,6,3,2);
                        addRequest(60,6,0,1);addRequest(90,0,3,1);addRequest(125,3,6,2);
                        addRequest(170,6,3,1);addRequest(215,0,6,1);}
            case 89 -> {addRequest(1,0,3,2);addRequest(1,0,6,2);
                        addRequest(1,0,3,2);addRequest(1,0,6,2);}
            case 90 -> {addRequest(1,0,3,2);addRequest(45,0,6,2);
                        addRequest(90,0,3,2);addRequest(135,0,6,2);}
            case 92 -> {addRequest(1,0,6,1);addRequest(1,3,0,1);addRequest(1,6,3,1);
                        addRequest(90,6,0,1);addRequest(110,3,6,1);
                        addRequest(180,0,3,1);addRequest(240,6,3,1);}
            case 93,94 -> {addRequest(1,0,6,1);addRequest(40,6,0,1);
                           addRequest(80,0,3,1);addRequest(120,3,6,1);
                           addRequest(160,6,3,1);addRequest(200,3,0,1);
                           addRequest(240,0,6,1);}
            // One physical 6-person cabin: visible overlapping bodies, no despawns.
            case 95 -> addRequest(1,0,6,6);
            // Same F3 landing, one 4-person cabin and a second 2-person car.
            case 96 -> {addRequest(1,0,3,4);addRequest(1,6,3,2);}
            case 97 -> {addRequest(1,0,3,2);addRequest(1,6,3,2);addRequest(70,3,6,2);
                        addRequest(130,3,0,2);addRequest(210,0,6,1);addRequest(260,6,0,1);}
            case 98 -> {addRequest(1,0,3,2);addRequest(1,6,3,2);addRequest(110,3,0,2);
                        addRequest(170,3,6,2);addRequest(270,0,6,1);addRequest(320,6,0,1);}
            case 99 -> {addRequest(1,0,6,2);addRequest(20,6,0,2);addRequest(90,0,3,2);
                        addRequest(130,3,6,2);addRequest(180,6,3,2);}
            case 100 -> {addRequest(1,0,6,1);addRequest(1,3,0,1);addRequest(1,6,3,2);
                        addRequest(60,6,0,1);addRequest(90,0,3,1);addRequest(125,3,6,2);
                        addRequest(170,6,3,1);addRequest(215,0,6,1);}
            case 101 -> {addRequest(1,0,3,2);addRequest(1,0,6,2);
                        addRequest(1,0,3,2);addRequest(1,0,6,2);}
            case 102 -> {addRequest(1,0,3,2);addRequest(45,0,6,2);
                        addRequest(90,0,3,2);addRequest(135,0,6,2);}
            case 103 -> {addRequest(1,3,0,2);addRequest(1,3,6,2);
                        addRequest(75,3,0,2);addRequest(150,0,6,2);}
            case 104 -> {addRequest(1,0,6,1);addRequest(1,3,0,1);addRequest(1,6,3,1);
                        addRequest(90,6,0,1);addRequest(110,3,6,1);
                        addRequest(180,0,3,1);addRequest(240,6,3,1);}
            case 105 -> {addRequest(1,0,6,1);addRequest(40,6,0,1);
                           addRequest(80,0,3,1);addRequest(120,3,6,1);
                           addRequest(160,6,3,1);addRequest(200,3,0,1);
                           addRequest(240,0,6,1);}
            case 106 -> {addRequest(1,0,6,1);addRequest(40,6,0,1);
                           addRequest(80,0,3,1);addRequest(120,3,6,1);
                           addRequest(160,6,3,1);addRequest(200,3,0,1);
                           addRequest(240,0,6,1);}
            case 107 -> addRequest(1,0,6,6);
            case 108 -> {addRequest(1,0,3,4);addRequest(1,6,3,2);}
            // v50 new heavier cases; all boarding is REAL and visibly staged.
            case 109 -> addRequest(1,0,6,6);
            case 110 -> {addRequest(1,0,3,2);addRequest(1,0,6,2);
                         addRequest(1,0,3,2);addRequest(1,0,6,2);}
            case 111 -> addRequest(1,0,6,6); // exact Q109, no fresh PASS replays
            case 112 -> {addRequest(1,0,3,4);addRequest(1,6,3,2);} // exact Q108
            case 113 -> {addRequest(1,0,6,1);addRequest(1,3,0,1);addRequest(1,6,3,1);
                         addRequest(90,6,0,1);addRequest(110,3,6,1);
                         addRequest(180,0,3,1);addRequest(240,6,3,1);} // exact Q104
            case 114,117 -> {addRequest(1,0,6,1);addRequest(1,3,0,1);addRequest(1,6,3,2);
                         addRequest(60,6,0,1);addRequest(90,0,3,1);addRequest(125,3,6,2);
                         addRequest(170,6,3,1);addRequest(215,0,6,1);} // exact Q100/Q114
            // v52: Q111/Q112 original failure tickets & release times intact.
            case 115 -> addRequest(1,0,6,6); // exact Q111, not the PASS Q113
            case 116 -> {addRequest(1,0,3,4);addRequest(1,6,3,2);} // exact Q112
            // Five never-before-run real group/traffic combinations.
            // Static per-fixture limits: 8 origin queue slots, 6 destination
            // parking slots, 7 floors with service on F0/F3/F6.
            case 118 -> {addRequest(1,0,6,4);addRequest(110,6,0,2);
                         addRequest(260,0,3,2);}
            case 119 -> {addRequest(1,0,3,4);addRequest(1,6,3,2);
                         addRequest(130,3,0,2);addRequest(180,3,6,2);}
            case 120 -> {addRequest(1,0,3,2);addRequest(1,3,6,2);addRequest(1,6,0,2);
                         addRequest(90,0,6,2);addRequest(140,6,3,2);addRequest(180,3,0,2);}
            case 121 -> {addRequest(1,3,0,2);addRequest(1,3,6,2);addRequest(1,0,6,2);
                         addRequest(150,6,0,2);addRequest(200,3,6,2);addRequest(240,0,3,2);}
            case 122 -> {addRequest(1,0,6,3);addRequest(1,6,3,2);addRequest(1,3,0,2);
                         addRequest(70,0,3,3);addRequest(120,3,6,2);addRequest(220,6,0,2);}
            default -> throw new IllegalStateException("queue_case_missing");
        }
        for(QueueRequest r:queueRequests)if(!commissioned(r.origin)||
            !commissioned(r.destination)||r.origin==r.destination||r.riderCount>profile.gameplayCapacity)
            throw new IllegalStateException("queue_request_invalid");
    }
    /** Full FIFO request publication. Real waiting Villagers are spawned when
     * a logical ticket is released, not when a cabin becomes available. */
    private boolean releaseQueueRequest(QueueRequest r){
        // Own a CONTIGUOUS destination slot span for this request. The car
        // exits LAST ticket FIRST, so ticket i receives the slot at offset
        // count-1-i. The first physical alighter therefore takes the FAR
        // slot (X13), the next the NEAR slot (X12) on each row.
        // V51's source assigned slot i directly, which silently reversed
        // that intended physical ordering. The manifest reservation remains
        // floor-global and unique across all different cars/requests.
        int parkingBase=queueLandingSlots.getOrDefault(r.destination,0);
        if(parkingBase+r.riderCount>PARKING.length){
            log("queue_capacity_refused","request",Integer.toString(r.id),
                "destination",Integer.toString(r.destination),
                "reason","NO_CONTIGUOUS_LANDING_SPAN");
            finish("QUEUE_OR_LANDING_SLOT_EXHAUSTED");return false;
        }
        for(int i=0;i<r.riderCount;i++){
            int slot=queueWaitingSlots.getOrDefault(r.origin,0);
            int park=parkingBase+(r.riderCount-1-i);
            if(slot>=QUEUE_WAITING.length||park>=PARKING.length){
                log("queue_capacity_refused","request",Integer.toString(r.id),
                    "origin",Integer.toString(r.origin),"destination",Integer.toString(r.destination));
                finish("QUEUE_OR_LANDING_SLOT_EXHAUSTED");return false;
            }
            queueWaitingSlots.put(r.origin,slot+1);
            // The reserved landing slots are committed as a block after
            // this request was fully published, not incremented in ticket
            // creation order (which is opposite the actual exit order).
            Ticket t=new Ticket(passengers.size(),-1,r.origin,r.destination,i);
            t.waitingSlot=slot;
            t.seat=at(9+i%carWidth(),deck(r.origin)+1,10+(i/carWidth())%2);
            t.boardingApproach=at(9+i%carWidth(),deck(r.origin)+1,15);
            // Route each body to the landing-side door column corresponding
            // to its reserved cabin seat BEFORE approaching the threshold.
            // For seat 1 that is X10, not X9 through the previous rider.
            // Only after this real physical waypoint is verified is the
            // second leg through the open door to the seat authorized.
            t.boardingViaApproach=test>=FIRST_CASE;
            t.exitApproach=at(9+i%carWidth(),deck(r.destination)+1,16);
            t.exitGoal=at(PARKING[park][0],deck(r.destination)+1,PARKING[park][1]);
            exitSlotsGrantedByEgressRank++;
            log("exit_slot_reserved_in_physical_egress_order",
                "ticket",Integer.toString(t.id),"request",Integer.toString(r.id),
                "request_index",Integer.toString(i),
                "egress_order_rank",Integer.toString(r.riderCount-i-1),
                "landing_slot",Integer.toString(park),
                "target",t.exitGoal.toShortString(),"unique_floor_span","true");
            passengers.add(t);r.riders.add(t);
            if(!spawnTicket(t)){finish("QUEUE_VISIBLE_RIDER_SPAWN_FAILED");return false;}
        }
        queueLandingSlots.put(r.destination,parkingBase+r.riderCount);
        r.state=QueueState.WAITING;queueReleased++;
        log("queue_ticket_released","request",Integer.toString(r.id),
            "source","NPC_WORLD_QUEUE","floor",Integer.toString(r.origin),
            "destination",Integer.toString(r.destination),"riders",Integer.toString(r.riderCount),
            "tick",Integer.toString(ticks),"assigned_car","NONE");
        return true;
    }
    /** Physical FIFO formation: front occupied rank zero must leave before
     * rank one walks forward. Each movement is exactly one adjacent real floor
     * cell, with real Entity.move collision and no teleport/AI wandering. */
    private boolean tickPhysicalQueue(){
        for(int floor=0;floor<=maxFloor();floor++){
            int desired=0;
            Ticket candidate=null;
            for(Ticket t:passengers)if(t.startFloor==floor&&!t.boarded){
                if(t.waitingSlot<0)continue;
                if(t.waitingSlot>desired&&candidate==null)candidate=t;
                desired++;
            }
            if(candidate==null)continue;
            Ticket t=candidate;
            Villager v=rider(t);
            if(v==null){finish("FIFO_PHYSICAL_ACTOR_MISSING");return false;}
            if(t.controlledActive||t.routeStarted)continue;
            if(t.queueMoveTarget<0){
                int next=t.waitingSlot-1;
                if(next<0){finish("FIFO_NEGATIVE_SLOT");return false;}
                boolean targetOccupied=false;
                for(Ticket other:passengers)if(other!=t&&other.startFloor==floor&&
                    !other.boarded&&other.waitingSlot==next)targetOccupied=true;
                if(targetOccupied)continue; // predecessor must truly depart first
                t.queueMoveTarget=next;t.queueMoveStallTicks=0;
                v.getNavigation().stop();v.setNoAi(true);
                queueAdvancesStarted++;
                log("queue_advance_started","ticket",Integer.toString(t.id),
                    "from_rank",Integer.toString(t.waitingSlot),"to_rank",Integer.toString(next),
                    "floor",Integer.toString(floor),"physical","true");
            }
            int next=t.queueMoveTarget;
            BlockPos dest=at(QUEUE_WAITING[next][0],deck(floor)+1,QUEUE_WAITING[next][1]);
            double dx=dest.getX()+.5-v.getX(),dz=dest.getZ()+.5-v.getZ();
            double d=Math.hypot(dx,dz);
            if(d<.15){
                t.waitingSlot=next;t.queueMoveTarget=-1;t.queueMoveStallTicks=0;
                queueAdvancesCompleted++;
                log("queue_advance_body_verified","ticket",Integer.toString(t.id),
                    "rank",Integer.toString(t.waitingSlot),"floor",Integer.toString(floor),
                    "position",xyz(v),"collision_resolved","true");
                continue;
            }
            if(Math.abs(v.getY()-dest.getY())>.3){
                finish("FIFO_HEIGHT_MISMATCH");return false;
            }
            double move=Math.min(QUEUE_WALK_STEP,d);
            Vec3 delta=new Vec3(dx/d*move,0,dz/d*move);
            AABB nextBody=v.getBoundingBox().move(delta).inflate(.012);
            if(!level.getEntitiesOfClass(LivingEntity.class,nextBody,
                    e->e.isAlive()&&e.getUUID()!=v.getUUID()).isEmpty()){
                queueAdvanceBlockedTicks++;t.queueMoveStallTicks++;
                if(t.queueMoveStallTicks>QUEUE_LOCAL_MOTION_STALL_LIMIT){
                    log("queue_advance_stall","ticket",Integer.toString(t.id),
                        "reason","OTHER_BODY_OCCUPIES_NEXT_STEP","pose",xyz(v));
                    finish("FIFO_PHYSICAL_BODY_CONGESTION");return false;
                }
                continue;
            }
            double beforeX=v.getX(),beforeZ=v.getZ();
            v.setYRot((float)(Math.toDegrees(Math.atan2(dz,dx))-90.0));
            v.move(MoverType.SELF,delta);
            double actual=Math.hypot(v.getX()-beforeX,v.getZ()-beforeZ);
            if(actual<.012){queueAdvanceBlockedTicks++;t.queueMoveStallTicks++;}
            else {t.queueMoveStallTicks=0;queueAdvancePhysicalTicks++;}
            if(t.queueMoveStallTicks>QUEUE_LOCAL_MOTION_STALL_LIMIT){
                log("queue_advance_stall","ticket",Integer.toString(t.id),
                    "rank",Integer.toString(t.waitingSlot),"next",Integer.toString(next),
                    "position",xyz(v),"other_entities_not_bypassed","true");
                finish("FIFO_PHYSICAL_BLOCKED");return false;
            }
        }
        return true;
    }
    private Car lookupCar(int id){for(Car c:cars)if(c.id==id)return c;return null;}
    /** No artificial path to the origin: if the best idle car is elsewhere,
     * its real cabin first travels empty to pick up waiting Villagers. */
    private Car bestAvailableCar(int origin){
        Car nearest=null;int score=Integer.MAX_VALUE;
        for(Car c:cars)if(c.assignedQueueRequest<0&&c.mode==Mode.PARKED_VISIBLE&&
            c.riders.stream().allMatch(t->t.exited)){
            int d=Math.abs(c.y/5-origin);
            if(d<score){nearest=c;score=d;}
        }
        if(score==0)return nearest;
        for(Car c:cars)if(c.assignedQueueRequest<0&&c.mode==Mode.TEMPORARILY_UNMATERIALIZED){
            // Recover an already displaced car at a free origin, preserving
            // CabinId, only after strict physical preflight (no rider TP).
            if(canMaterialize(c,origin))return c;
        }
        return nearest;
    }
    private boolean canMaterialize(Car c,int floor){
        if(c.mode!=Mode.TEMPORARILY_UNMATERIALIZED||!commissioned(floor)||
            !doorMatch(floor,false)||arrivalReservations.containsKey(floor*5)||
            c.riders.stream().anyMatch(t->!t.exited)||!c.live.isEmpty()||
            collision(c,floor*5,DOCK)||
            !worldBodyClear(c,floor*5,DOCK,floor*5,DOCK))return false;
        for(BlockPos p:shape(c,floor*5,DOCK).keySet())
            if(!level.hasChunkAt(p)||!level.getBlockState(p).isAir())return false;
        return true;
    }
    private boolean materializeAtFreeDock(Car c,int floor){
        if(!canMaterialize(c,floor))return false;
        var blocks=shape(c,floor*5,DOCK);
        for(var e:blocks.entrySet())if(!write(e.getKey(),e.getValue())){
            finish("REMATERIALIZATION_WORLD_COMMIT_FAILED");return false;
        }
        c.y=floor*5;c.z=DOCK;c.startFloor=floor;c.endFloor=floor;
        c.live.putAll(blocks);
        arrivalReservations.put(c.y,c.id);
        c.riders.clear();c.boardingIndex=0;c.exitIndex=0;
        mode(c,Mode.RETIRE,"REAUTHORIZE_OWN_CAR_AT_EMPTY_DOCK");
        if(!parkEmpty(c)){finish("REMATERIALIZATION_NOT_SAFELY_PARKED");return false;}
        queueRematerializations++;
        log("cabin_rematerialized_on_demand","car",Integer.toString(c.id),
            "floor",Integer.toString(floor),"preserved_car_id","true",
            "unloaded_passengers_only","true","block_count",Integer.toString(c.live.size()),
            "no_passenger_teleport","true");
        return true;
    }
    private boolean beginQueueBoarding(QueueRequest r,Car c){
        if(c.mode!=Mode.PARKED_VISIBLE||c.y/5!=r.origin||
            c.assignedQueueRequest!=r.id||!doorMatch(r.origin,false)||
            r.riders.size()!=r.riderCount)return false;
        if(!c.riders.stream().allMatch(t->t.exited))return false;
        for(Ticket t:r.riders){
            double yy=t.seat.getY(),xx=t.seat.getX()+.5,zz=t.seat.getZ()+.5;
            if(!bodyWithinCabin(c,new AABB(xx-.3,yy,zz-.3,xx+.3,yy+1.95,zz+.3),yy)){
                log("queue_seat_world_geometry_denied","request",Integer.toString(r.id),
                    "ticket",Integer.toString(t.id),"car",Integer.toString(c.id));return false;
            }
        }
        if(c.parkCycles>=2)queueRepeatPhysicalCarUses++;
        c.riders.clear();c.riders.addAll(r.riders);
        for(Ticket t:r.riders)t.carId=c.id;
        c.boardingIndex=0;c.exitIndex=0;c.startFloor=r.origin;c.endFloor=r.destination;
        c.parkedSinceTick=-1;
        arrivalReservations.remove(c.y,c.id);
        r.state=QueueState.BOARDING_OR_RIDING;r.assignmentTick=ticks;
        queueAssigned++;
        queueMaxWait=Math.max(queueMaxWait,ticks-r.releaseTick);
        queueWaitSum+=ticks-r.releaseTick;
        queueWaitSamples.add(ticks-r.releaseTick);
        log("queue_ticket_assigned","request",Integer.toString(r.id),
            "car",Integer.toString(c.id),"origin",Integer.toString(r.origin),
            "destination",Integer.toString(r.destination),"queue_wait_ticks",Integer.toString(ticks-r.releaseTick),
            "physical_riders",Integer.toString(r.riderCount),"reused_parked_body","true");
        mode(c,Mode.WAIT_BOARD,"DISPATCH_FROM_LOGICAL_QUEUE_WITH_REAL_RIDERS");
        return true;
    }
    /** Diagnostic-only metric for an unresolved design decision: this pilot
     * has FIFO queue tickets but does not yet implement directional elevator
     * lookahead/skip-pass or compatible-behind-head boarding. Observing
     * mixed demand is NOT equivalent to proving that optimization. */
    private void observeOpposingFloorDemand(){
        int pairs=0;
        for(int i=0;i<queueRequests.size();i++){
            QueueRequest a=queueRequests.get(i);
            if(a.releaseTick>ticks||a.state==QueueState.COMPLETE)continue;
            for(int j=i+1;j<queueRequests.size();j++){
                QueueRequest b=queueRequests.get(j);
                if(b.releaseTick>ticks||b.state==QueueState.COMPLETE)continue;
                if(a.origin==b.origin&&
                    Integer.signum(a.destination-a.origin)!=
                    Integer.signum(b.destination-b.origin))pairs++;
            }
        }
        if(pairs>0){
            opposingDirectionPendingTicks++;
            opposingDirectionPendingPeakPairs=Math.max(opposingDirectionPendingPeakPairs,pairs);
            if(ticks==1||ticks%100==0)log("opposing_direction_requests_observed",
                "tick",Integer.toString(ticks),"uncompleted_pairs",Integer.toString(pairs),
                "directional_bypass_implemented","false",
                "metric_diagnostic_only","true");
        }
    }
    private boolean progressQueue(){
        for(QueueRequest r:queueRequests)if(r.state==QueueState.NOT_RELEASED&&ticks>=r.releaseTick)
            if(!releaseQueueRequest(r))return false;
        for(QueueRequest r:queueRequests){
            if(r.state==QueueState.BOARDING_OR_RIDING){
                Car c=lookupCar(r.carId);
                if(c==null){finish("QUEUE_ASSIGNED_CAR_LOST");return false;}
                // Completion belongs atomically to parkEmpty(), not to
                // a later global poll that may miss a same-tick eviction.
                if(c.mode==Mode.PARKED_VISIBLE&&c.y/5==r.destination&&
                    r.riders.stream().allMatch(t->t.boarded&&t.exited)){
                    if(!commitCompletedQueueTrip(c,"QUEUE_POLL_IDEMPOTENT_RECOVERY"))return false;
                }
            }
            if(r.state==QueueState.REPOSITIONING){
                Car c=lookupCar(r.carId);
                if(c==null){finish("QUEUE_REPOSITION_CAR_LOST");return false;}
                if(c.mode==Mode.PARKED_VISIBLE&&c.y/5==r.origin){
                    if(!beginQueueBoarding(r,c)){finish("QUEUE_PICKUP_BOARDING_DENIED");return false;}
                }
            }
        }
        for(QueueRequest r:queueRequests)if(r.state==QueueState.WAITING){
            queueMaxUnassignedAge=Math.max(queueMaxUnassignedAge,ticks-r.releaseTick);
            Car c=bestAvailableCar(r.origin);
            if(c==null)continue;
            c.assignedQueueRequest=r.id;
            r.carId=c.id;
            if(c.mode==Mode.TEMPORARILY_UNMATERIALIZED){
                if(!materializeAtFreeDock(c,r.origin)){
                    c.assignedQueueRequest=-1;r.carId=-1;continue;
                }
            }
            if(c.y/5==r.origin){
                if(!beginQueueBoarding(r,c)){
                    finish("QUEUE_ASSIGN_TO_VISIBLE_CABIN_DENIED");return false;
                }
            }else{
                if(!reuseParkedCar(c,r.origin)){
                    finish("QUEUE_EMPTY_PICKUP_REPOSITION_DENIED");return false;
                }
                queueRepositions++;r.state=QueueState.REPOSITIONING;
                log("queue_empty_pickup_reposition","request",Integer.toString(r.id),
                    "car",Integer.toString(c.id),"from",Integer.toString(c.startFloor),
                    "target",Integer.toString(r.origin),"physical_cabin_moves_required","true");
            }
        }
        return true;
    }
    private String queueP95(){
        if(queueWaitSamples.isEmpty())return "0";
        var sorted=new ArrayList<>(queueWaitSamples);
        sorted.sort(Integer::compare);
        int index=(int)Math.ceil(.95*sorted.size())-1;
        return Integer.toString(sorted.get(Math.max(0,Math.min(index,sorted.size()-1))));
    }
    private boolean allQueueTripsComplete(){
        return !queueRequests.isEmpty()&&queueCompleted==queueRequests.size()&&
            queueRequests.stream().allMatch(r->r.state==QueueState.COMPLETE);
    }
    private boolean negative(){
        if(test==18){
            BlockPos sealed=door(1,0);
            boolean before=stopFacesConsistent();
            boolean denied=!doorOpen(1,true)&&!doorOpen(1,false);
            boolean preserved=level.getBlockState(sealed).is(Blocks.STONE_BRICKS)&&
                              level.getBlockState(sealed.above()).is(Blocks.STONE_BRICKS)&&
                              stopFacesConsistent();
            log("express_uncommissioned_stop_denial","floor","1",
                "before_valid",Boolean.toString(before),"denied",Boolean.toString(denied),
                "sealed_face_preserved",Boolean.toString(preserved));
            finish(before&&denied&&preserved?"PASS_UNCOMMISSIONED_STOP_DENIAL":"FAIL_UNCOMMISSIONED_STOP_DENIAL");
            return true;
        }
        if(test==6||test==16){
            Car c=cars.get(0);
            // Foreign block at the UP lane, exactly where the real moving
            // cabin roof would advance after a verified undock.
            BlockPos obstacle=at(9,deck(0)+1,8);
            if(!level.getBlockState(obstacle).isAir())return false;
            level.setBlock(obstacle,Blocks.REDSTONE_BLOCK.defaultBlockState(),FIXTURE_FLAGS);
            foreignAt=obstacle;foreignInjected=true;
            // No world mutation by a failed horizontal step.
            crossingOwner=c.id;
            boolean denied=!step(c,0,-1);
            boolean preserved=level.getBlockState(obstacle).is(Blocks.REDSTONE_BLOCK);
            log("foreign_block_denial","cell",obstacle.toShortString(),"step_denied",Boolean.toString(denied),
                "foreign_preserved",Boolean.toString(preserved));
            finish(denied&&preserved?"PASS_FOREIGN_BLOCK_DENIAL":"FAIL_FOREIGN_BLOCK_DENIAL");return true;
        }
        if(test==7){
            // Contract values are drawn from LiftCabinProfile and
            // ThreeLaneLiftTraffic; this is a geometry/model case.
            int[][] width={{3,1},{4,2},{5,3}};
            for(int[] row:width){profileChecks++;
                if(row[0]!=row[1]+2||CAR_D!=4||CAR_H!=5)profileFails++;
            }
            profileChecks++;if(!overlaps(0,8,0,8))profileFails++;
            profileChecks++;if(overlaps(0,0,0,4))profileFails++;
            profileChecks++;if(!overlaps(0,0,0,3))profileFails++;
            profileChecks++;if(overlaps(0,8,5,8))profileFails++;
            profileChecks++;if(!overlaps(0,8,4,8))profileFails++;
            profileChecks++;if(!form(DOCK).containsValue(FLOOR)||form(DOCK).size()!=22||form(UP).size()!=28)profileFails++;
            // Two real cabins initially have identical X footprints but
            // different Y: direct proof the fixture isn't a side-by-side bank.
            profileChecks++;if(cars.size()<2||collision(cars.get(0),cars.get(0).y,cars.get(0).z))profileFails++;
            log("lane_geometry_contract","case",CASES[test],"checks",Integer.toString(profileChecks),
                "failures",Integer.toString(profileFails),"room_widths","3/4/5", "moving_widths","1/2/3",
                "depth","4","height","5","lane_offsets","0/4/8","shaft_z_depth","12");
            finish(profileFails==0?"PASS_POC_GEOMETRY_CONTRACT":"FAIL_POC_GEOMETRY_CONTRACT");return true;
        }
        return false;
    }
    /** Dedicated creative fixture. Any new item is a failure, including
     * items generated indirectly by vanilla neighbor physics. Never hide it
     * behind a successful cleanup. The audit records every new entity first. */
    private AABB itemArea(){
        BlockPos min=at(5,0,0),max=at(18,deck(maxFloor())+CAR_H+5,20);
        return new AABB(min.getX(),min.getY(),min.getZ(),max.getX(),max.getY(),max.getZ());
    }
    private void auditItems(String phase,boolean clearAfterLogging){
        for(ItemEntity entity:level.getEntitiesOfClass(ItemEntity.class,itemArea())){
            if(baselineDrops.contains(entity.getUUID()))continue;
            if(seenNewDrops.add(entity.getUUID())){
                unexpectedItems++;unexpectedItemStacks+=entity.getItem().getCount();
                log("unexpected_item_spawn","phase",phase,"item",entity.getItem().toString(),
                    "count",Integer.toString(entity.getItem().getCount()),"pos",xyz(entity));
            }
            if(clearAfterLogging){entity.discard();scopedItemsCleared++;}
        }
    }
    private boolean setup(){
        runId=UUID.randomUUID().toString();entityTag="a3-lanes-"+runId;
        lines=ticks=rest=post=steps=vertSteps=horizSteps=loadedSteps=emptySteps=0;
        // Only the FIRST case gets the five-second pre-observation delay.
        // Each subsequent case begins after the configured 20-tick intercase gap.
        pause=test==FIRST_CASE?0:FIRST_PAUSE;
        dockWaits=crossingWaits=verticalYieldTicks=arrivalApproachWaitTicks=
            arrivalApproachHoldEpisodes=undockSpatialYieldTicks=
            undockSpatialYieldEpisodes=collisionDenials=foreignDenials=healthChecks=damage=boarded=exited=retired=0;
        parkedVisibleTicks=parkedVerifiedTicks=demandEvictions=unsolicitedEvictions=
            parkingEvictionDeferrals=parkedReuseCount=parkedCycles=0;
        queueReleased=queueAssigned=queueCompleted=queueRepositions=queueRematerializations=
            queueMaxWait=queueMaxCompletion=queueWaitSum=queueMaxUnassignedAge=queueRepeatPhysicalCarUses=0;
        opposingDirectionPendingTicks=opposingDirectionPendingPeakPairs=0;
        queueWaitSamples.clear();
        profileChecks=profileFails=doorDenials=cleanupConflicts=0;
        exitSlotsGrantedByEgressRank=exitAisleRoutesGranted=exitAisleStepChecks=exitAisleDenials=0;
        routeGrantsBeforeWake=routeDeniedWhileFrozen=motionEnvelopeChecks=motionEnvelopeViolations=0;
        queueAdvancesStarted=queueAdvancesCompleted=queueAdvancePhysicalTicks=
            queueAdvanceBlockedTicks=fixtureRoutesGranted=fixturePathsDerivedFromSafeGrid=0;
        boardingDoorWindowGrants=boardingConcurrentRouteTicks=onboardInteriorStagingTicks=
            onboardInteriorStagingConfirmed=physicalQueueHeadVacatedEarly=interiorStagingBlockDenials=0;
        cabinEntryBodyVerified=seatApproachesVerified=visibleCabinEntries=
            visibleCabinStepChecks=unchangedUuidExitChecks=cabinInternalOverlapChecks=
            maxVisibleCabinOccupancy=exitExactParkingVerifications=exitParkingOwnerConflicts=0;
        crossingOwner=-1;arrivalReservations.clear();
        unexpectedItems=unexpectedItemStacks=scopedItemsCleared=routeReassertions=0;
        controlledFallbacks=controlledFallbackSteps=controlledBlockedTicks=controlledRouteFailures=0;
        baselineDrops.clear();seenNewDrops.clear();
        for(ItemEntity item:level.getEntitiesOfClass(ItemEntity.class,itemArea()))baselineDrops.add(item.getUUID());
        foreignInjected=false;foreignAt=null;started=false;buffer.setLength(0);
        prior.clear();expected.clear();buildCases();
        if(!free(level,anchor))return setupFailed("arena_not_empty_or_unloaded");
        if(!baselineDrops.isEmpty())return setupFailed("preexisting_items_in_arena");
        // PoC: fixed X side walls; 12-deep common shaft, three 4-deep lanes.
        for(int y=deck(0);y<=deck(maxFloor())+4;y++){
            for(int z=1;z<=12;z++){
                if(!write(at(8,y,z),ROOF)||!write(at(maxWallX(),y,z),ROOF))return setupFailed("side_wall");
            }
            for(int x=8;x<=maxWallX();x++)if(!write(at(x,y,0),GLASS))return setupFailed("front_glass");
        }
        for(int floor=0;floor<=maxFloor();floor++){
            int deckY=deck(floor);
            for(int x=6;x<=14;x++)for(int z=13;z<=18;z++)
                if(!write(at(x,deckY,z),ROOF))return setupFailed("corridor_support");
            for(int dy=1;dy<=3;dy++)for(int x=8;x<=maxWallX();x++){
                if(x==8||x==maxWallX()){if(!write(at(x,deckY+dy,13),ROOF))return setupFailed("station_sides");}
                else if(dy==3&&!write(at(x,deckY+dy,13),ROOF))return setupFailed("station_lintel");
            }
            if(!commissioned(floor)){
                for(int col=0;col<doorCount();col++)for(int dy=1;dy<=2;dy++)
                    if(!write(at(9+col,deckY+dy,13),ROOF))return setupFailed("sealed_nonstop_face");
                log("express_sealed_nonstop_floor","floor",Integer.toString(floor),
                    "door_columns",Integer.toString(doorCount()));
                continue; // No doors, no entry, no docking at a through-only level.
            }
            for(int col=0;col<doorCount();col++){
                BlockPos p=door(floor,col);
                if(!level.getBlockState(p).isAir()||!level.getBlockState(p.above()).isAir())return setupFailed("door_clearance");
                BlockState lower=DOOR_MATERIAL.defaultBlockState().setValue(DoorBlock.FACING,Direction.NORTH)
                    .setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER)
                    .setValue(DoorBlock.HINGE,col==0?DoorHingeSide.LEFT:col==doorCount()-1?DoorHingeSide.RIGHT:DoorHingeSide.LEFT)
                    .setValue(DoorBlock.OPEN,false);
                BlockState upper=lower.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER);
                // Minecraft may create the upper half as a neighbor update.
                if(!write(p,lower))return setupFailed("door_lower");
                if(level.getBlockState(p.above()).isAir()&&!write(p.above(),upper))return setupFailed("door_upper");
                if(level.getBlockState(p.above()).is(DOOR_MATERIAL)){
                    prior.putIfAbsent(p.above(),Blocks.AIR.defaultBlockState());
                    expected.put(p.above(),level.getBlockState(p.above()));
                }
            }
            if(!doorMatch(floor,false))return setupFailed("door_halves");
        }
        if(!stopFacesConsistent())return setupFailed("commissioned_stop_faces_inconsistent");
        log("express_stop_topology","profile",profile.id,"service_floors",commissionedStops().toString(),
            "through_floors",Integer.toString(maxFloor()+1-commissionedStops().size()),
            "station_columns",Integer.toString(doorCount()),"all_faces_verified","true");
        for(Car c:cars){
            if(collision(c,c.y,c.z))return setupFailed("initial_cabins_collision");
            var form=shape(c,c.y,c.z);
            for(var e:form.entrySet())if(!write(e.getKey(),e.getValue()))return setupFailed("physical_cabin_spawn");
            c.live.putAll(form);
        }
        if(test>=FIRST_CASE){
            for(Car c:cars){
                arrivalReservations.put(c.y,c.id);
                mode(c,Mode.RETIRE,"INITIAL_PHYSICAL_IDLE_CAR_NO_ORDERS");
                if(!parkEmpty(c))return setupFailed("initial_parked_car_integrity");
            }
            log("queue_fixture_ready","physical_parked_cars",Integer.toString(cars.size()),
                "future_real_requests",Integer.toString(queueRequests.size()),
                "scripted_trips_preassigned","false","ticket_release_after_world_start","true");
            log("fleet_policy_scope","directional_lookahead","NOT_IMPLEMENTED",
                "compatible_riders_behind_incompatible_queue_head","NOT_IMPLEMENTED",
                "npc_player_shared_carrier","NOT_IMPLEMENTED",
                "what_this_suite_tests","PHYSICAL_FIFO_CAR_DISPATCH_MULTI_REQUEST_STRESS",
                "policy_not_claimed","true");
        }
        if(!boardingGeometrySelfCheck())return setupFailed("world_space_cabin_seat_geometry");
        for(Ticket t:passengers)if(!spawnTicket(t))return setupFailed("rider_spawn");
        log("fixture_setup","case",CASES[test],"shared_shaft","true","shaft_count","1",
            "cars",Integer.toString(cars.size()),"profile",profile.id,"room_width_x",Integer.toString(profile.roomWidth),
            "moving_width_x",Integer.toString(profile.movingWidth),"gameplay_capacity_unverified_physical",Integer.toString(profile.gameplayCapacity),
            "station_door_leaves",Integer.toString(doorCount()),"physical_rider_count",Integer.toString(passengers.size()),
            "vertical_step_ticks_pilot",Integer.toString(stepPeriod()),"cabin_depth_z","4","cabin_height_y","5",
            "lane_offsets","UP=0,DOWN=4,DOCK=8","same_X_for_all_cars","9.."+(maxWallX()-1),"physical_profile_same_type_per_shaft","true",
            "floor_count",Integer.toString(maxFloor()+1),
            "commissioned_stops",commissionedStops().toString(),
            "uncommissioned_through_floors",Integer.toString(maxFloor()+1-commissionedStops().size()),
            "origin_world",anchor.toShortString(),"first_cabin_feet_world_y",f(worldFeetY(cars.get(0))),
            "door_face","Z13 only at commissioned stops; nonstops sealed",
            "door_pair_hinges",doorCount()==2?"LEFT|RIGHT":doorCount()==1?"LEFT":"LEFT|LEFT|RIGHT",
            "door_pair_face",doorCount()==3?"NORTH|THREE_LEAF_FIXTURE_NOT_ART_APPROVED":
                "NORTH|SERVICE_OR_DOUBLE_DOOR_FIXTURE_NOT_FINAL_ART",
            "door_control","IRON_FIXTURE_ONLY","boarding_seat_local_z","10",
            "body_y_comparison","ABSOLUTE_WORLD_TO_WORLD",
            "real_world_blocks","true","strict_poc_three_lane","true",
            "nav_fallback","VANILLA_PATH_NODES_PLUS_COLLISION_RESOLVED_ENTITY_MOVE_AFTER_REPEATED_AI_OVERRIDE",
            "parking_policy","RETAIN_EMPTY_VISIBLE_EVICT_ONLY_FOR_REAL_DOCK_CONTENTION",
            "demand_eviction_allowed_only_on_empty_closed_parked_car","true",
            "fixture_cleanup_distinct_from_gameplay_retirement","true",
            "G2_final_approval","false","no_teleport_during_travel","true");
        flush();say(CASES[test]+" klar, observera fore start.");return true;
    }
    private boolean setupFailed(String reason){
        results[test]="INCONCLUSIVE_FIXTURE_"+reason;
        log("setup_refused","reason",reason,"case",CASES[test]);
        log("provisional_result","test",CASES[test],"status",results[test]);flush();rest=BETWEEN;
        say("Fixture nekad: "+reason);return true;
    }
    /** Fails the test at FIRST abnormal physical step, before fall damage can
     * accumulate. Never teleports/heals a rider or reports a successful trip.
     * Until physically boarded, a queued villager must stay on the real
     * origin landing. An exited villager must remain on the end landing.
     * Moving cabin occupants are checked by the regular cabin-body proof. */
    private boolean riderMotionAuthority(){
        for(Ticket t:passengers){
            Villager v=rider(t);
            if(v==null)continue; // health() reports absence with correct cause
            double x=v.getX(),y=v.getY(),z=v.getZ();
            if(!t.motionBaselineInitialized){
                t.motionBaselineInitialized=true;
                t.lastMotionX=x;t.lastMotionY=y;t.lastMotionZ=z;continue;
            }
            motionEnvelopeChecks++;
            double dx=x-t.lastMotionX,dy=y-t.lastMotionY,dz=z-t.lastMotionZ;
            double step=Math.sqrt(dx*dx+dy*dy+dz*dz);
            boolean walkingOnLanding=!t.boarded||t.exited;
            int expectedFloor=t.exited?t.endFloor:t.startFloor;
            double platformFeet=at(0,deck(expectedFloor)+1,0).getY();
            boolean floorLost=walkingOnLanding&&Math.abs(y-platformFeet)>MAX_PLATFORM_HEIGHT_ERROR;
            boolean platformEscaped=walkingOnLanding&&
                (x<at(6,0,0).getX()-.25||x>at(15,0,0).getX()+.25||
                 z<at(0,0,9).getZ()-.25||z>at(0,0,19).getZ()+.25);
            t.lastMotionX=x;t.lastMotionY=y;t.lastMotionZ=z;
            if(step>MAX_RIDER_TICK_DISPLACEMENT||floorLost||platformEscaped){
                motionEnvelopeViolations++;
                v.getNavigation().stop();v.setNoAi(true);
                v.setDeltaMovement(Vec3.ZERO);
                log("rider_motion_authority_violation","ticket",Integer.toString(t.id),
                    "boarded",Boolean.toString(t.boarded),"exited",Boolean.toString(t.exited),
                    "step_3d",f(step),"delta_x",f(dx),"delta_y",f(dy),"delta_z",f(dz),
                    "platform_floor",Integer.toString(expectedFloor),
                    "expected_y",f(platformFeet),"actual_pose",xyz(v),
                    "brain_frozen_fail_closed","true","damage_not_masked","true");
                finish("RIDER_UNSAFE_MOVEMENT_AUTHORITY");return false;
            }
        }
        return true;
    }
    private boolean health(){
        for(Ticket t:passengers){
            Villager v=rider(t);
            if(v==null||!v.isAlive())return false;
            healthChecks++;
            if(t.sourceEntityUuid!=null&&!t.sourceEntityUuid.equals(v.getUUID())){
                log("npc_uuid_changed_during_lift_trip","ticket",Integer.toString(t.id),
                    "before",t.sourceEntityUuid.toString(),"current",v.getUUID().toString());
                return false;
            }
            if(v.getHealth()+.001<t.health){damage++;
                log("rider_health_drop","ticket",Integer.toString(t.id),"initial",f(t.health),
                    "current",f(v.getHealth()),"pos",xyz(v));return false;}
        }
        return true;
    }
    private void finish(String result){
        if(rest>0||done)return;
        if(ioError)result="INCONCLUSIVE_EVIDENCE_IO";
        results[test]=result;
        log("stage_metrics","case",CASES[test],"status",result,
            "ticks",Integer.toString(ticks),"car_count",Integer.toString(cars.size()),
            "real_block_steps",Integer.toString(steps),"horizontal_steps",Integer.toString(horizSteps),
            "vertical_steps",Integer.toString(vertSteps),"loaded_steps",Integer.toString(loadedSteps),
            "empty_steps",Integer.toString(emptySteps),"boarded",Integer.toString(boarded),
            "alighted",Integer.toString(exited),"docking_wait_ticks",Integer.toString(dockWaits),
            "crossing_wait_ticks",Integer.toString(crossingWaits),
            "vertical_yield_ticks",Integer.toString(verticalYieldTicks),
            "arrival_approach_wait_ticks",Integer.toString(arrivalApproachWaitTicks),
            "arrival_approach_hold_episodes",Integer.toString(arrivalApproachHoldEpisodes),
            "undock_spatial_yield_ticks",Integer.toString(undockSpatialYieldTicks),
            "undock_spatial_yield_episodes",Integer.toString(undockSpatialYieldEpisodes),
            "collision_denials",Integer.toString(collisionDenials),
            "profile",profile.id,"room_width",Integer.toString(profile.roomWidth),
            "moving_width",Integer.toString(profile.movingWidth),
            "nominal_gameplay_capacity_not_physical",Integer.toString(profile.gameplayCapacity),
            "vertical_step_ticks_pilot",Integer.toString(stepPeriod()),
            "health_checks",Integer.toString(healthChecks),"health_damage_events",Integer.toString(damage),
            "boarding_entry_body_verified",Integer.toString(cabinEntryBodyVerified),
            "boarding_approach_body_verified",Integer.toString(seatApproachesVerified),
            "npc_visible_cabin_entries",Integer.toString(visibleCabinEntries),
            "npc_visible_cabin_step_checks",Integer.toString(visibleCabinStepChecks),
            "npc_same_uuid_at_destination",Integer.toString(unchangedUuidExitChecks),
            "npc_internal_overlap_permissions",Integer.toString(cabinInternalOverlapChecks),
            "max_visible_cabin_occupancy",Integer.toString(maxVisibleCabinOccupancy),
            "exit_exact_parking_verifications",Integer.toString(exitExactParkingVerifications),
            "exit_egress_order_slot_reservations",Integer.toString(exitSlotsGrantedByEgressRank),
            "exit_aisle_routes_granted",Integer.toString(exitAisleRoutesGranted),
            "exit_aisle_waypoints_preflight_checked",Integer.toString(exitAisleStepChecks),
            "exit_aisle_preflight_denials",Integer.toString(exitAisleDenials),
            "queue_advance_started",Integer.toString(queueAdvancesStarted),
            "queue_advance_body_verified",Integer.toString(queueAdvancesCompleted),
            "queue_advance_real_move_ticks",Integer.toString(queueAdvancePhysicalTicks),
            "boarding_window_real_path_grants",Integer.toString(boardingDoorWindowGrants),
            "boarding_concurrent_route_ticks",Integer.toString(boardingConcurrentRouteTicks),
            "queue_head_physically_vacated_early",Integer.toString(physicalQueueHeadVacatedEarly),
            "onboard_interior_staging_move_ticks",Integer.toString(onboardInteriorStagingTicks),
            "onboard_interior_staging_confirmed",Integer.toString(onboardInteriorStagingConfirmed),
            "interior_staging_block_denials",Integer.toString(interiorStagingBlockDenials),
            "queue_advance_blocked_ticks",Integer.toString(queueAdvanceBlockedTicks),
            "fixture_vanilla_paths_validated",Integer.toString(fixtureRoutesGranted),
            "fixture_safe_grid_paths",Integer.toString(fixturePathsDerivedFromSafeGrid),
            "route_grants_before_ai_wake",Integer.toString(routeGrantsBeforeWake),
            "route_denials_while_actor_frozen",Integer.toString(routeDeniedWhileFrozen),
            "rider_motion_envelope_checks",Integer.toString(motionEnvelopeChecks),
            "rider_motion_envelope_violations",Integer.toString(motionEnvelopeViolations),
            "retired_empty_cars",Integer.toString(retired),
            "on_demand_evictions",Integer.toString(demandEvictions),
            "unsolicited_evictions",Integer.toString(unsolicitedEvictions),
            "parked_visible_now",Long.toString(cars.stream().filter(c->c.mode==Mode.PARKED_VISIBLE).count()),
            "parked_visible_ticks",Integer.toString(parkedVisibleTicks),
            "parked_integrity_checks",Integer.toString(parkedVerifiedTicks),
            "parking_eviction_deferrals",Integer.toString(parkingEvictionDeferrals),
            "parked_reuse_count",Integer.toString(parkedReuseCount),
            "parked_cycles",Integer.toString(parkedCycles),
            "queue_requests_released",Integer.toString(queueReleased),
            "queue_requests_assigned",Integer.toString(queueAssigned),
            "queue_requests_completed",Integer.toString(queueCompleted),
            "queue_max_wait_ticks",Integer.toString(queueMaxWait),
            "queue_p95_wait_ticks",queueP95(),
            "queue_mean_wait_ticks",queueAssigned==0?"0":f((double)queueWaitSum/queueAssigned),
            "queue_repeated_physical_car_uses",Integer.toString(queueRepeatPhysicalCarUses),
            "queue_max_unassigned_age_ticks",Integer.toString(queueMaxUnassignedAge),
            "opposing_direction_pending_ticks_diagnostic",Integer.toString(opposingDirectionPendingTicks),
            "opposing_direction_peak_uncompleted_pairs",Integer.toString(opposingDirectionPendingPeakPairs),
            "directional_bypass_implemented","false",
            "queue_max_end_to_end_ticks",Integer.toString(queueMaxCompletion),
            "queue_empty_reposition_dispatches",Integer.toString(queueRepositions),
            "queue_rematerializations",Integer.toString(queueRematerializations),
            "route_reassertions",Integer.toString(routeReassertions),
            "controlled_fallbacks",Integer.toString(controlledFallbacks),
            "controlled_fallback_steps",Integer.toString(controlledFallbackSteps),
            "controlled_blocked_ticks",Integer.toString(controlledBlockedTicks),
            "controlled_route_failures",Integer.toString(controlledRouteFailures),
            "unexpected_item_entities_so_far",Integer.toString(unexpectedItems),"poses",poses());
        log("provisional_result","test",CASES[test],"status",result);flush();rest=BETWEEN;
        say(CASES[test]+": "+result);
    }
    private int remainingDoors(){
        int n=0;
        for(int floor=0;floor<=maxFloor();floor++)for(int col=0;col<doorCount();col++){
            BlockPos p=door(floor,col);
            if(level.getBlockState(p).is(DOOR_MATERIAL))n++;
            if(level.getBlockState(p.above()).is(DOOR_MATERIAL))n++;
        }
        return n;
    }
    private void cleanup(){
        for(Ticket t:passengers){Villager v=rider(t);if(v!=null)v.discard();}
        auditItems("before_door_restore",false);
        // Remove both controlled door halves with UPDATE_KNOWN_SHAPE before support
        // is removed: avoid updateShape->AIR breaking the other half and spawning items.
        // The ownership ledger is still checked for every individual cell.
        for(int floor=0;floor<=maxFloor();floor++)for(int col=0;col<doorCount();col++){
            BlockPos p=door(floor,col);
            for(BlockPos q:List.of(p.above(),p)){
                BlockState prev=prior.get(q),want=expected.get(q);
                if(prev!=null&&want!=null&&level.getBlockState(q).equals(want)){
                    level.setBlock(q,prev,FIXTURE_FLAGS);expected.put(q,prev);
                }
            }
        }
        auditItems("after_door_restore",false);
        log("door_retire_audit","case",CASES[test],"new_items",Integer.toString(unexpectedItems),
            "doors_remaining",Integer.toString(remainingDoors()));
        List<BlockPos> keys=new ArrayList<>(prior.keySet());
        keys.sort((a,b)->Integer.compare(b.getY(),a.getY()));
        for(BlockPos p:keys){
            BlockState want=expected.get(p),base=prior.get(p);
            if(want==null||base==null)continue;
            if(level.getBlockState(p).equals(base))continue;
            if(!level.hasChunkAt(p)||!level.getBlockState(p).equals(want)){cleanupConflicts++;continue;}
            level.setBlock(p,base,FIXTURE_FLAGS);
            if(!level.getBlockState(p).equals(base))cleanupConflicts++;
        }
        if(foreignInjected&&foreignAt!=null){
            // Deliberate foreign block used by test, not under ownership.
            boolean stays=level.getBlockState(foreignAt).is(Blocks.REDSTONE_BLOCK);
            log("foreign_block_preserved_before_fixture_retract","preserved",Boolean.toString(stays),
                "pos",foreignAt.toShortString());
            if(stays)level.setBlock(foreignAt,Blocks.AIR.defaultBlockState(),FIXTURE_FLAGS);
        }
        auditItems("after_support_restore",false);
        auditItems("after_fixture_restore",true);
        int left=0;for(BlockPos p:prior.keySet())if(!level.getBlockState(p).equals(prior.get(p)))left++;
        if(unexpectedItems>0){
            log("item_safety_failure","test",CASES[test],"provisional",results[test],
                "unexpected_entities",Integer.toString(unexpectedItems),"stacks",Integer.toString(unexpectedItemStacks));
            results[test]="FAIL_UNEXPECTED_ITEM_DROP";
        }else if(cleanupConflicts>0||left>0){
            log("world_restore_failure","test",CASES[test],"provisional",results[test],
                "conflicts",Integer.toString(cleanupConflicts),"remaining_cells",Integer.toString(left));
            results[test]="FAIL_UNRESTORED_FIXTURE_CELLS";
        }
        log("fixture_cleanup","test",CASES[test],"restored",Boolean.toString(left==0&&cleanupConflicts==0),
            "remaining_cells",Integer.toString(left),"conflicts",Integer.toString(cleanupConflicts),
            "riders_alive_in_world","0","unexpected_item_entities",Integer.toString(unexpectedItems),
            "item_stacks",Integer.toString(unexpectedItemStacks),"scoped_new_items_removed_after_logging",Integer.toString(scopedItemsCleared));
        log("result","test",CASES[test],"status",results[test]);flush();
    }
    void tick(){
        if(done)return;
        if(rest>0){if(--rest==0){cleanup();test++;
            if(test>=CASES.length){
                runId=UUID.randomUUID().toString();
                log("suite_complete","tests",String.join(",",Arrays.copyOfRange(CASES,FIRST_CASE,CASES.length)),
                    "outcomes",String.join("|",Arrays.copyOfRange(results,FIRST_CASE,results.length)),
                    "historical_prior_cases_skipped_not_retested",Integer.toString(FIRST_CASE),"correct_shared_3_lane_geometry","true","physical_profile_differential","SERVICE_STANDARD_EXPRESS",
                    "actual_G2_final_acceptance","false","doors_generate_no_items_required","true",
                    "result_written_after_cleanup","true","original_BF2_BF3_BF5_not_rerun","true");
                flush();done=true;
                if(!ioError)try{
                    java.nio.file.Path file=java.nio.file.Path.of("sbt-a3-evidence","events-"+runId+".jsonl");
                    if(Files.exists(file)&&Files.readString(file,StandardCharsets.UTF_8)
                        .contains("\"event\":\"suite_complete\"")){
                        Files.writeString(java.nio.file.Path.of("a3-auto-exit.ready"),SUITE+"\n"+runId+"\n",
                            StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING);
                        say("SHARED 3-LANE KLAR. Klient stangs om 1 sekund.");
                    }
                }catch(IOException e){say("Autoavslut kunde inte kvitteras: "+e.getMessage());}
            }else setup();
        }return;}
        if(pause++<FIRST_PAUSE)return;
        if(!started){started=true;log("observation_finished","tick","0");say(CASES[test]+" startar.");return;}
        ticks++;
        if(player.level()!=level||!player.isAlive()){finish("INCONCLUSIVE_PLAYER_LEFT");return;}
        if(test==6||test==7||test==16||test==18){if(ticks==1&&!negative())finish("NEGATIVE_SETUP_FAILED");return;}
        auditItems("during_scenario",false);
        if(unexpectedItems>0){finish("FAIL_UNEXPECTED_ITEM_ENTITY");return;}
        if(!riderMotionAuthority())return;
        if(!health()){finish("HEALTH_LOSS_OR_RIDER_MISSING");return;}
        if(ticks%10==0)for(Ticket t:passengers){Villager v=rider(t);
            if(v!=null)log("rider_pose","ticket",Integer.toString(t.id),"tick",Integer.toString(ticks),
                "pos",xyz(v),"health",f(v.getHealth()),"boarded",Boolean.toString(t.boarded),
                "exited",Boolean.toString(t.exited));
        }
        for(Car c:cars)if(c.mode==Mode.WAIT_BOARD){
            if(!stageVisibleCabinRiders(c)||rest>0)return;
        }
        for(Ticket t:passengers)if(t.controlledActive){
            if(!tickControlledRoute(t)||rest>0)return;
        }
        if(test>=FIRST_CASE)releaseVacatedQueueHead();
        if(test>=FIRST_CASE)observeOpposingFloorDemand();
        if(test>=FIRST_CASE&&!progressQueue())return;
        if(test>=FIRST_CASE&&!tickPhysicalQueue())return;
        for(Car c:cars){
            if(test>=FIRST_CASE&&c.mode==Mode.WAIT_BOARD)admitQueueHeadDuringOpenDoor(c);
            tickCar(c);if(rest>0)return;
        }
        if(!parkedIntegrity()||rest>0)return;
        if(test>=FIRST_CASE){
            if(allQueueTripsComplete()){
                if(++post>=POST_TICKS){
                    boolean stable=cars.stream().allMatch(c->c.mode==Mode.PARKED_VISIBLE||
                        c.mode==Mode.TEMPORARILY_UNMATERIALIZED);
                    boolean allProven=queueRequests.stream().allMatch(r->r.riders.stream()
                        .allMatch(t->t.boarded&&t.exited&&t.boardTick>=r.releaseTick));
                    boolean recoveryNeeded=test==35||test==56;
                    boolean recoveryOk=!recoveryNeeded||
                        (demandEvictions>=1&&queueRematerializations>=1);
                    boolean caseContract=switch(test){
                        case 28 -> queueRepeatPhysicalCarUses>=1;
                        case 29 -> queueAssigned>=3;
                        case 30 -> queueAssigned>=5;
                        case 31 -> queueRepositions>=1;
                        case 32 -> demandEvictions>=1;
                        case 33,34 -> queueAssigned==4;
                        case 35 -> queueRematerializations>=1;
                        case 36 -> queueAssigned==5&&undockSpatialYieldEpisodes>=1;
                        case 37,38,41 -> queueAssigned==6;
                        case 39 -> queueAssigned==4&&queueRepositions>=1;
                        case 40 -> queueAssigned==3&&queueRepeatPhysicalCarUses>=1;
                        case 42,45 -> queueAssigned==5&&boarded==10&&exited==10;
                        // Traffic safety can resolve through CROSSING/DOCK,
                        // vertical yield or horizontal yield depending on the
                        // *actual* movement order. Q43 still requires observed
                        // traffic contention, a full physically proven trip,
                        // and no collision/world-ownership bypass.
                        case 43 -> queueAssigned==5&&
                            (undockSpatialYieldEpisodes>0||verticalYieldTicks>0||
                             crossingWaits>0||dockWaits>0);
                        case 44 -> queueAssigned==4&&queueRepositions>=1&&demandEvictions>=1;
                        case 46,48 -> queueAssigned==7;
                        case 47 -> queueAssigned==4&&boarded==8&&exited==8;
                        case 49,50 -> queueAssigned==5;
                        case 51 -> queueAssigned==5&&boarded==10&&exited==10;
                        case 52,53 -> queueAssigned==7;
                        case 54 -> queueAssigned==6&&boarded==10&&exited==10;
                        case 55 -> queueAssigned==8&&boarded==10&&exited==10;
                        case 56 -> queueAssigned==3&&queueRematerializations>=1&&demandEvictions>=1;
                        case 57,58,64,65 -> queueAssigned==7;
                        case 59,60 -> queueAssigned==6&&boarded==10&&exited==10;
                        case 61 -> queueAssigned==5&&boarded==10&&exited==10;
                        case 62,66 -> queueAssigned==7;
                        case 63 -> queueAssigned==8&&boarded==10&&exited==10;
                        case 67,68 -> queueAssigned==6&&boarded==10&&exited==10;
                        case 69 -> queueAssigned==5&&boarded==10&&exited==10;
                        case 70 -> queueAssigned==7;
                        case 71 -> queueAssigned==8&&boarded==10&&exited==10;
                        case 72,73 -> queueAssigned==7;
                        case 74,79 -> queueAssigned==4&&boarded==8&&exited==8&&
                            queueAdvancesCompleted>=8;
                        case 75,76 -> queueAssigned==6&&boarded==10&&exited==10;
                        case 77 -> queueAssigned==5&&boarded==10&&exited==10;
                        case 78 -> queueAssigned==8&&boarded==10&&exited==10;
                        case 80,81,82 -> queueAssigned==7&&boarded==7&&exited==7;
                        case 83,84,90,91,102,103 -> queueAssigned==4&&boarded==8&&exited==8&&
                            queueAdvancesCompleted>=4;
                        case 85,86,97,98 -> queueAssigned==6&&boarded==10&&exited==10;
                        case 87,99 -> queueAssigned==5&&boarded==10&&exited==10;
                        case 88,100 -> queueAssigned==8&&boarded==10&&exited==10;
                        case 89,101 -> queueAssigned==4&&boarded==8&&exited==8&&queueAdvancesCompleted>=8;
                        case 92,93,94,104,105,106 -> queueAssigned==7&&boarded==7&&exited==7;
                        case 95,107 -> queueAssigned==1&&boarded==6&&exited==6&&
                            maxVisibleCabinOccupancy>=6;
                        case 109 -> queueAssigned==1&&boarded==6&&exited==6&&
                            maxVisibleCabinOccupancy>=6&&boardingConcurrentRouteTicks>0&&
                            onboardInteriorStagingConfirmed>=5;
                        case 110 -> queueAssigned==4&&boarded==8&&exited==8&&
                            queueAdvancesCompleted>=8&&boardingConcurrentRouteTicks>0;
                        case 96,108,112 -> queueAssigned==2&&boarded==6&&exited==6;
                        case 111,115 -> queueAssigned==1&&boarded==6&&exited==6&&
                            maxVisibleCabinOccupancy>=6&&boardingConcurrentRouteTicks>0;
                        case 113 -> queueAssigned==7&&boarded==7&&exited==7;
                        case 114,117 -> queueAssigned==8&&boarded==10&&exited==10;
                        case 116 -> queueAssigned==2&&boarded==6&&exited==6;
                        // Scenarios are NEW real-world combinations, not a
                        // replay of the already green Q115-Q117 schedules.
                        case 118 -> queueAssigned==3&&boarded==8&&exited==8&&
                            maxVisibleCabinOccupancy>=4&&queueRepeatPhysicalCarUses>=1;
                        case 119 -> queueAssigned==4&&boarded==10&&exited==10&&
                            maxVisibleCabinOccupancy>=4;
                        case 120 -> queueAssigned==6&&boarded==12&&exited==12&&
                            boardingConcurrentRouteTicks>0;
                        case 121 -> queueAssigned==6&&boarded==12&&exited==12&&
                            opposingDirectionPendingTicks>0&&opposingDirectionPendingPeakPairs>=1;
                        case 122 -> queueAssigned==6&&boarded==14&&exited==14&&
                            maxVisibleCabinOccupancy>=3&&boardingConcurrentRouteTicks>0;
                        default -> false;
                    };
                    log("queue_final_oracle_probe","case",CASES[test],
                        "stable",Boolean.toString(stable),
                        "all_riders_proven",Boolean.toString(allProven),
                        "recovery_contract",Boolean.toString(recoveryOk),
                        "case_contract",Boolean.toString(caseContract),
                        "entry_body_verified_count",Integer.toString(cabinEntryBodyVerified),
                        "all_boardings_physically_entered",Boolean.toString(cabinEntryBodyVerified==boarded),
                        "all_npcs_remained_visible_inside_cabin",
                            Boolean.toString(visibleCabinEntries==boarded&&
                                unchangedUuidExitChecks==boarded),
                        "all_parked_at_exact_reserved_body_slots",
                            Boolean.toString(exitExactParkingVerifications==exited),
                        "unsolicited_evictions",Integer.toString(unsolicitedEvictions),
                        "vertical_yield_ticks",Integer.toString(verticalYieldTicks),
                        "undock_yield_episodes",Integer.toString(undockSpatialYieldEpisodes),
                        "crossing_wait_ticks",Integer.toString(crossingWaits),
                        "dock_wait_ticks",Integer.toString(dockWaits));
                    finish(stable&&allProven&&recoveryOk&&caseContract&&
                        cabinEntryBodyVerified==boarded&&
                        visibleCabinEntries==boarded&&
                        unchangedUuidExitChecks==boarded&&
                        exitExactParkingVerifications==exited&&unsolicitedEvictions==0?
                        "PASS_REAL_DYNAMIC_QUEUE_DISPATCH":"FAIL_DYNAMIC_QUEUE_FINAL_ORACLE");
                }
            }else post=0;
            if(ticks%20==0)log("queue_service_progress","tick",Integer.toString(ticks),
                "released",Integer.toString(queueReleased),"assigned",Integer.toString(queueAssigned),
                "completed",Integer.toString(queueCompleted),"car_poses",poses());
            if(ticks>((test>=FIRST_CASE||test==74||test==79||test==83||test==84||test==89||test==90||test==91||test==95||test==96||test==107||test==108||test==109||test==110)?4150:3400))finish("QUEUE_SERVICE_TIMEOUT");
            return;
        }
        // PK27: a later request reuses the same visible car without teardown.
        if(test==27&&parkedReuseCount==0&&!cars.isEmpty()&&
            cars.get(0).mode==Mode.PARKED_VISIBLE&&
            ticks-cars.get(0).parkedSinceTick>=20){
            if(!reuseParkedCar(cars.get(0),0))finish("PARKED_REUSE_REQUEST_REFUSED");
            post=0;return;
        }
        if(cars.stream().allMatch(c->c.mode==Mode.PARKED_VISIBLE||c.mode==Mode.FINISHED)){
            if(++post>=POST_TICKS){
                int visiblyParked=(int)cars.stream().filter(c->c.mode==Mode.PARKED_VISIBLE).count();
                String verdict="PASS_REAL_SHARED_SHAFT_TRIP";
                if(test==24)verdict=visiblyParked==1&&demandEvictions==0&&parkedVerifiedTicks>=POST_TICKS?
                    "PASS_IDLE_CABIN_STAYS_VISIBLE":"FAIL_IDLE_CABIN_PARKING";
                if(test==25)verdict=visiblyParked==1&&demandEvictions==1&&unsolicitedEvictions==0?
                    "PASS_ON_DEMAND_DOCK_EVICTION":"FAIL_ON_DEMAND_DOCK_EVICTION";
                if(test==26)verdict=visiblyParked==3&&demandEvictions==0&&parkedVerifiedTicks>=POST_TICKS*3?
                    "PASS_THREE_IDLE_CARS_REMAIN_VISIBLE":"FAIL_MULTI_FLOOR_PARKING";
                if(test==27)verdict=visiblyParked==1&&parkedReuseCount==1&&demandEvictions==0&&cars.get(0).parkCycles==2?
                    "PASS_PARKED_CABIN_REUSED_WITHOUT_DESPAWN":"FAIL_PARKED_CABIN_REUSE";
                finish(verdict);
            }
        }else post=0;
        if(ticks%20==0)log("fleet_tick","tick",Integer.toString(ticks),"poses",poses(),
            "crossing_owner",Integer.toString(crossingOwner),"arrival_reservations",arrivalReservations.toString(),
            "boardings",Integer.toString(boarded),"exits",Integer.toString(exited));
        if(ticks>(test==17?1400:
            test==3||test==4||test==9||test==14||test==15||test==23||test==26?1220:
            test==1||test==2||test==8||test==13||test==20||test==21||test==22?1050:
            test==10||test==19||test==24||test==25||test==27?680:620))finish("TIMEOUT_SHARED_SHAFT");
    }
}
