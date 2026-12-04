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
    static final String SUITE="A3_G2_SHARED_3LANE_SHAFT_V41";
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
        "PK27_same_empty_car_reused_without_despawn"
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
    /** Distinct parking destinations are assigned per arriving FLOOR, not per
     * cabin. The door corridor (x=9/10,z=14-16) stays free for next alighters. */
    private static final int[][] PARKING={{7,17},{12,17},{9,18},{13,18},{7,18},{10,18}};
    private static final int MAX_VERTICAL_YIELD_TICKS=110;
    private static final int BOARDING_RECOVERY_TICKS=250;
    private static final int EXIT_CLEAR_TICKS=160,EXIT_PARK_TICKS=205;
    /** Fallback uses *vanilla Path nodes*, with small real collision-resolved
     * SELF moves. No setPos, no noclip, no teleport, no damage masking.
     * It is only enabled after several demonstrable Brain-owned route losses. */
    private static final int FALLBACK_AFTER_REASSERTS=3;
    private static final int CONTROLLED_MAX_STALL_TICKS=34;
    private static final double CONTROLLED_WALK_STEP=0.105;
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
    private int test,pause,rest,ticks,post,lines,steps,vertSteps,horizSteps,loadedSteps,emptySteps;
    private int dockWaits, crossingWaits, verticalYieldTicks,collisionDenials,foreignDenials,healthChecks,damage,boarded,exited,retired;
    private int parkedVisibleTicks, parkedVerifiedTicks, demandEvictions, unsolicitedEvictions,
        parkingEvictionDeferrals, parkedReuseCount, parkedCycles;
    private int profileChecks,profileFails,doorDenials,cleanupConflicts;
    private int unexpectedItems,unexpectedItemStacks,scopedItemsCleared,routeReassertions;
    private int controlledFallbacks,controlledFallbackSteps,controlledBlockedTicks,controlledRouteFailures;
    private final Set<UUID> baselineDrops=new HashSet<>();
    private final Set<UUID> seenNewDrops=new HashSet<>();
    private boolean started,done,ioError,foreignInjected;
    private BlockPos foreignAt;
    private int crossingOwner=-1;
    private final Map<Integer,Integer> arrivalReservations=new LinkedHashMap<>();
    private enum Mode { WAIT_BOARD, CLOSE_START, UNDOCK, ASCEND, DESCEND, DOCKING, WAIT_EXIT, RETIRE, PARKED_VISIBLE, FINISHED }
    private record Cell(int dx,int dy,int dz) {}
    private static final class Ticket {
        final int id,carId,startFloor,endFloor,seatIndex;
        UUID entity;
        BlockPos seat,boardingApproach,exitApproach,exitGoal;
        int boardTick=-1,exitTick=-1;
        float health;
        boolean boarded,exited,routeStarted,exitRouteStarted,boardingViaApproach,boardingApproachDone,exitCleared;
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
        int verticalYieldSince=-1, parkedSinceTick=-1,parkCycles;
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
        for(Car c:cars)if(c!=mover&&c.mode!=Mode.FINISHED&&overlaps(y,z,c.y,c.z))return true;
        return false;
    }
    private boolean worldBodyClear(Car c,int fromY,int fromZ,int toY,int toZ){
        int ay=deck(0)+Math.min(fromY,toY)+1;
        int by=deck(0)+Math.max(fromY,toY)+5;
        int az=1+Math.min(fromZ,toZ);int bz=1+Math.max(fromZ,toZ)+4;
        AABB volume=new AABB(at(9,ay,az).getX(),at(9,ay,az).getY(),at(9,ay,az).getZ(),
                at(maxWallX(),by,bz).getX(),at(maxWallX(),by,bz).getY(),at(maxWallX(),by,bz).getZ());
        if(player.getBoundingBox().intersects(volume))return false;
        Set<UUID> riding=new HashSet<>();for(Ticket t:c.riders)if(t.boarded&&!t.exited)riding.add(t.entity);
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
        // Physics transport only for riders physically proven inside.
        for(Ticket t:c.riders)if(t.boarded&&!t.exited){
            Villager v=rider(t);if(!contains(c,v))return false;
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
    private int maxFloor(){return test==17||test==18?15:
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
        cars.clear();passengers.clear();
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
        BlockPos spawn=at(9+t.seatIndex,deck(t.startFloor)+1,16+t.seatIndex);
        if(!level.getBlockState(spawn).isAir())return false;
        AABB occupancy=new AABB(spawn.getX()+.05,spawn.getY(),spawn.getZ()+.05,
            spawn.getX()+.95,spawn.getY()+2,spawn.getZ()+.95);
        if(!level.getEntitiesOfClass(LivingEntity.class,occupancy,LivingEntity::isAlive).isEmpty())return false;
        Villager v=new Villager(EntityTypes.VILLAGER,level);v.setPos(spawn.getX()+.5,spawn.getY(),spawn.getZ()+.5);
        v.setCustomName(Component.literal("Lane rider "+t.id));v.addTag(entityTag);v.setPersistenceRequired();v.setNoAi(true);
        if(!level.addFreshEntity(v))return false;
        // Controlled station doors are operated by the lift, NOT mob AI.
        if(v.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.GroundPathNavigation g)
            g.setCanOpenDoors(false);
        t.entity=v.getUUID();t.health=v.getHealth();
        log("rider_spawn","ticket",Integer.toString(t.id),"pos",xyz(v),"car",Integer.toString(t.carId));return true;
    }
    private Villager rider(Ticket t){
        Entity e=t.entity==null?null:level.getEntity(t.entity);
        return e instanceof Villager v&&v.entityTags().contains(entityTag)?v:null;
    }
    private boolean travel(Villager v,BlockPos p,Ticket ticket,String action){
        if(!v.onGround())return false;
        if(v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent())v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        v.getNavigation().stop();
        Path path=v.getNavigation().createPath(p,0);
        if(path==null||!path.canReach()||path.getNodeCount()<1)return false;
        if(!v.getNavigation().moveTo(path,.48))return false;
        log("route_granted","ticket",Integer.toString(ticket.id),"action",action,
            "target",p.toShortString(),"nodes",Integer.toString(path.getNodeCount()));
        for(int i=0;i<path.getNodeCount();i++){
            var n=path.getNode(i);log("path_node","ticket",Integer.toString(ticket.id),
                "action",action,"index",Integer.toString(i),"pos",n.x+","+n.y+","+n.z);
        }
        return true;
    }
    /** Transfer route authority only after repeated vanilla Brain path loss.
     * Use the FULL path that vanilla has calculated, not a fabricated straight
     * line through walls or across uncommissioned station doors. */
    private boolean startControlledRoute(Ticket t,Villager v,BlockPos target,String action){
        if(t.controlledActive)return true;
        Path path=v.getNavigation().createPath(target,0);
        if(path==null||!path.canReach()||path.getNodeCount()<1){
            log("controlled_route_denied","ticket",Integer.toString(t.id),"action",action,
                "reason","NO_VANILLA_PATH","target",target.toShortString());return false;
        }
        List<Vec3> nodes=new ArrayList<>();
        int maxNodes=160;
        if(path.getNodeCount()>maxNodes){
            log("controlled_route_denied","ticket",Integer.toString(t.id),"action",action,
                "reason","PATH_TOO_LONG","nodes",Integer.toString(path.getNodeCount()));return false;
        }
        for(int i=0;i<path.getNodeCount();i++){
            var n=path.getNode(i);
            // Stay on the *real existing* station/deck, and strictly inside
            // the fixture; a path outside this envelope is not safe to follow.
            if(n.x<at(6,0,0).getX()||n.x>at(14,0,0).getX()||
                n.z<at(0,0,9).getZ()||n.z>at(0,0,18).getZ()||
                n.y!=target.getY()){
                log("controlled_route_denied","ticket",Integer.toString(t.id),"action",action,
                    "reason","PATH_OUT_OF_SAFE_ENVELOPE","index",Integer.toString(i),
                    "node",n.x+","+n.y+","+n.z);return false;
            }
            nodes.add(new Vec3(n.x+.5,n.y,n.z+.5));
        }
        nodes.add(new Vec3(target.getX()+.5,target.getY(),target.getZ()+.5));
        if(nodes.isEmpty())return false;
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
        if(distance<.27){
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
        v.move(MoverType.SELF,new Vec3(dx/distance*amount,0,dz/distance*amount));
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
                       v.getZ()-t.exitGoal.getZ()-.5)<1.13;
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
        return true;
    }
    /** Only a different car's actual landing reservation may evict a parked
     * EMPTY car. Must be door-closed, claim-owned, unoccupied, and intact.
     * Never overwrite an observer, foreign edit or still-alighting passenger. */
    private boolean retireForArrival(Car parked,Car requester){
        if(requester==parked||parked.mode!=Mode.PARKED_VISIBLE||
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
        mode(parked,Mode.FINISHED,"PHYSICAL_DOCK_REQUIRED_BY_OTHER_CAR");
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
            intersect(target,target+4,other.y,other.y+4)&&
            (other.z==DOCK||other.mode==Mode.DOCKING))return false;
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
            intersect(target,target+4,other.y,other.y+4)&&
            (other.z==DOCK||other.mode==Mode.DOCKING)){
            if(other.mode==Mode.PARKED_VISIBLE){
                if(!retireForArrival(other,c))return false;
            }else return false;
        }
        arrivalReservations.put(target,c.id);
        log("arrival_reserved","car",Integer.toString(c.id),"targetY",Integer.toString(target));
        return true;
    }
    private void tickCar(Car c){
        if(rest>0||c.mode==Mode.FINISHED||c.mode==Mode.PARKED_VISIBLE)return;
        int currentFloor=c.y/5;
        switch(c.mode){
            case WAIT_BOARD -> {
                if(!doorOpen(currentFloor,true)){if(ticks-c.phaseTick>60)finish("START_DOOR_FAILED");return;}
                if(c.riders.isEmpty()){mode(c,Mode.CLOSE_START,"EMPTY_ROUTE");return;}
                if(c.boardingIndex>=c.riders.size()){mode(c,Mode.CLOSE_START,"ALL_BOARD_CONFIRMED");return;}
                Ticket t=c.riders.get(c.boardingIndex);Villager v=rider(t);
                if(v==null){finish("BOARD_ACTOR_MISSING");return;}
                if(!t.routeStarted&&!t.controlledActive){
                    v.setNoAi(false);v.setNoGravity(false);
                    BlockPos target=t.boardingViaApproach&&!t.boardingApproachDone?t.boardingApproach:t.seat;
                    if(travel(v,target,t,t.boardingViaApproach&&!t.boardingApproachDone?
                            "BOARD_DOOR_APPROACH":"BOARD"))t.routeStarted=true;
                    else if(!t.boardingViaApproach&&ticks-c.phaseTick>=35){
                        // A fixed seat goal may be unreachable during crowded
                        // boarding. Try the real *front deck* cell, which lies
                        // within the strict whole-body cabin envelope.
                        BlockPos frontDeck=at(9+t.seatIndex,deck(c.startFloor)+1,11);
                        if(travel(v,frontDeck,t,"BOARD_FRONT_DECK_REAL_BLOCK")){
                            t.routeStarted=true;
                            log("board_front_deck_route_used","ticket",Integer.toString(t.id),
                                "goal",frontDeck.toShortString(),"actual_door_collision","enabled");
                        }
                    }
                    if(!t.routeStarted&&ticks%20==0)log("boarding_route_grant_pending",
                        "ticket",Integer.toString(t.id),"pose",xyz(v),
                        "age",Integer.toString(ticks-c.phaseTick),
                        "approach_reached",Boolean.toString(t.boardingApproachDone));
                }else if(t.boardingViaApproach&&!t.boardingApproachDone&&
                        reachedDoorApproach(t,v)){
                    stopControlledRoute(t);
                    t.boardingApproachDone=true;t.routeStarted=false;
                    v.getNavigation().stop();
                    log("boarding_door_approach_verified","ticket",Integer.toString(t.id),
                        "pose",xyz(v),"approach",t.boardingApproach.toShortString());
                }else if((!t.boardingViaApproach||t.boardingApproachDone)&&contains(c,v)&&
                    v.getBoundingBox().maxZ<door(currentFloor,0).getZ()-.03&&
                    Math.hypot(v.getX()-(t.seat.getX()+.5),v.getZ()-(t.seat.getZ()+.5))<1.32){
                    logBoardingClearance(c,t,v,"BOARD_CONFIRMED");
                    stopControlledRoute(t);
                    t.boarded=true;t.boardTick=ticks;boarded++;v.getNavigation().stop();v.setNoAi(true);
                    log("boarding_verified","ticket",Integer.toString(t.id),"car",Integer.toString(c.id),"pose",xyz(v),
                        "body_inside","true","seat_delta",f(Math.hypot(v.getX()-(t.seat.getX()+.5),v.getZ()-(t.seat.getZ()+.5))));
                    c.boardingIndex++;c.phaseTick=ticks;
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
                            t.boardingApproachDone?"BOARD_SEAT":"BOARD_APPROACH"))
                            travel(v,target,t,"BOARD_FALLBACK_DENIED_REASSERT");
                    }else travel(v,target,t,t.boardingViaApproach&&!t.boardingApproachDone?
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
                if(crossingOwner<0){crossingOwner=c.id;log("crossing_reserved","car",Integer.toString(c.id),
                    "from","DOCK","to",lane==UP?"UP":"DOWN");}
                if(!step(c,0,-1)){finish("UNDOCK_PHYSICAL_STEP_DENIED");}
            }
            case ASCEND,DESCEND -> {
                if(++c.moveTick%stepPeriod()!=0)return;
                int goal=c.endFloor*5;
                if(c.y==goal){mode(c,Mode.DOCKING,"ARRIVED_AT_DECK_IN_LANE");return;}
                int d=c.mode==Mode.ASCEND?1:-1;
                if(Math.abs(goal-c.y)<=5&&!claimArrival(c)){dockWaits++;return;}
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
                Villager v=rider(t);
                if(v==null){finish("EXIT_ACTOR_MISSING");return;}
                if(t.exitStageTick<0)t.exitStageTick=ticks;
                // STAGE 1: move straight forward and clear the ENTIRE door
                // before turning sideways. Position only counts after AABB.
                if(!t.exitCleared){
                    if(!t.exitRouteStarted){
                        v.setNoGravity(false);v.setNoAi(false);
                        if(travel(v,t.exitApproach,t,"EXIT_CLEAR_DOOR")){
                            t.exitRouteStarted=true;t.exitLastProgressTick=ticks;
                            t.bestExitDistance=Math.hypot(v.getX()-t.exitApproach.getX()-.5,
                                v.getZ()-t.exitApproach.getZ()-.5);
                        }else if(ticks-t.exitStageTick>60)finish("EXIT_CLEAR_ROUTE_NOT_GRANTED");
                    }else if(reachedExitApproach(c,t,v)){
                        stopControlledRoute(t);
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
                            else if(travel(v,t.exitApproach,t,"EXIT_CLEAR_REASSERT"))t.exitLastProgressTick=ticks;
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
                    // Controlled fallback may have paused Villager Brain during
                    // EXIT_CLEAR. Restore ordinary vanilla movement first.
                    v.setNoAi(false);v.setNoGravity(false);
                    if(travel(v,t.exitGoal,t,"EXIT_PARK")){
                        t.exitRouteStarted=true;t.exitLastProgressTick=ticks;
                        t.bestExitDistance=exitDistance(t,v);
                    }else if(ticks-t.exitStageTick>65)finish("EXIT_PARK_ROUTE_NOT_GRANTED");
                }else if(safelyParked(c,t,v)){
                    stopControlledRoute(t);
                    t.exited=true;t.exitTick=ticks;exited++;v.getNavigation().stop();v.setNoAi(true);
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
                        else if(travel(v,t.exitGoal,t,"EXIT_PARK_REASSERT"))t.exitLastProgressTick=ticks;
                    }
                    if(ticks%20==0)log("exit_clearance_probe","ticket",Integer.toString(t.id),
                        "stage","PARK","pose",xyz(v),"parking",t.exitGoal.toShortString(),
                        "distance",f(dist),"whole_body_parked",Boolean.toString(safelyParked(c,t,v)),
                        "nav_done",Boolean.toString(v.getNavigation().isDone()),
                        "reassertions",Integer.toString(t.exitRouteRetries));
                    if(ticks-t.exitStageTick>EXIT_PARK_TICKS){
                        log("exit_timeout_diagnostic","ticket",Integer.toString(t.id),
                            "stage","PARK","pose",xyz(v),"parking",t.exitGoal.toShortString(),
                            "distance",f(dist),"reassertions",Integer.toString(t.exitRouteRetries),
                            "navigation_done",Boolean.toString(v.getNavigation().isDone()),
                            "door_states",doorStates(c.endFloor));
                        finish("EXIT_PARK_TIMEOUT");
                    }
                }
            }
            case RETIRE -> {
                if(!doorOpen(c.endFloor,false)){if(ticks-c.phaseTick>45)finish("ALIGHT_DOOR_STILL_BLOCKED");return;}
                if(!parkEmpty(c))finish("PARKED_CAR_INTEGRITY_OR_OCCUPANCY_FAILED");
            }
            case PARKED_VISIBLE,FINISHED -> {}
        }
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
        pause=test==0?0:FIRST_PAUSE;
        dockWaits=crossingWaits=verticalYieldTicks=collisionDenials=foreignDenials=healthChecks=damage=boarded=exited=retired=0;
        parkedVisibleTicks=parkedVerifiedTicks=demandEvictions=unsolicitedEvictions=
            parkingEvictionDeferrals=parkedReuseCount=parkedCycles=0;
        profileChecks=profileFails=doorDenials=cleanupConflicts=0;crossingOwner=-1;arrivalReservations.clear();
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
    private boolean health(){
        for(Ticket t:passengers){Villager v=rider(t);
            if(v==null||!v.isAlive())return false;
            healthChecks++;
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
            "vertical_yield_ticks",Integer.toString(verticalYieldTicks),"collision_denials",Integer.toString(collisionDenials),
            "profile",profile.id,"room_width",Integer.toString(profile.roomWidth),
            "moving_width",Integer.toString(profile.movingWidth),
            "nominal_gameplay_capacity_not_physical",Integer.toString(profile.gameplayCapacity),
            "vertical_step_ticks_pilot",Integer.toString(stepPeriod()),
            "health_checks",Integer.toString(healthChecks),"health_damage_events",Integer.toString(damage),
            "retired_empty_cars",Integer.toString(retired),
            "on_demand_evictions",Integer.toString(demandEvictions),
            "unsolicited_evictions",Integer.toString(unsolicitedEvictions),
            "parked_visible_now",Long.toString(cars.stream().filter(c->c.mode==Mode.PARKED_VISIBLE).count()),
            "parked_visible_ticks",Integer.toString(parkedVisibleTicks),
            "parked_integrity_checks",Integer.toString(parkedVerifiedTicks),
            "parking_eviction_deferrals",Integer.toString(parkingEvictionDeferrals),
            "parked_reuse_count",Integer.toString(parkedReuseCount),
            "parked_cycles",Integer.toString(parkedCycles),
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
                log("suite_complete","tests",String.join(",",CASES),
                    "outcomes",String.join("|",results),"correct_shared_3_lane_geometry","true","physical_profile_differential","SERVICE_STANDARD_EXPRESS",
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
        if(!health()){finish("HEALTH_LOSS_OR_RIDER_MISSING");return;}
        if(ticks%10==0)for(Ticket t:passengers){Villager v=rider(t);
            if(v!=null)log("rider_pose","ticket",Integer.toString(t.id),"tick",Integer.toString(ticks),
                "pos",xyz(v),"health",f(v.getHealth()),"boarded",Boolean.toString(t.boarded),
                "exited",Boolean.toString(t.exited));
        }
        for(Ticket t:passengers)if(t.controlledActive){
            if(!tickControlledRoute(t)||rest>0)return;
        }
        for(Car c:cars){tickCar(c);if(rest>0)return;}
        if(!parkedIntegrity()||rest>0)return;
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
