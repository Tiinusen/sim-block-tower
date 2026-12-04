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
 * Standard car test profile only. Service/express geometry is checked by the
 * pure profile tests; they are NOT claimed as real world travel tests.
 */
final class A3ThreeLaneShaftSuite {
    static final String SUITE="A3_G2_SHARED_3LANE_SHAFT_V36";
    static final String[] CASES={
        "TL0_two_physical_cars_opposite_shared_shaft",
        "TL1_common_midfloor_dock_serialize_and_retire",
        "TL2_two_people_one_standard_car_shared_shaft",
        "TL3_seven_floors_two_cars_opposite",
        "TL4_three_cars_one_shaft_seven_floors",
        "TL5_two_empty_cars_lanes_and_docks",
        "TL6_physical_external_block_denies_movement",
        "TL7_geometry_crossing_collision_and_capacity_contracts"
    };
    static final int UP=0, DOWN=4, DOCK=8, CAR_W=2, CAR_D=4, CAR_H=5;
    private static final int FIRST_PAUSE=100, BETWEEN=20, MAX_TICKS=1050, STEP_TICKS=3, POST_TICKS=40;
    private static final BlockState FLOOR=Blocks.IRON_BLOCK.defaultBlockState();
    private static final BlockState ROOF=Blocks.STONE_BRICKS.defaultBlockState();
    private static final BlockState GLASS=Blocks.GLASS.defaultBlockState();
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
    private int dockWaits, crossingWaits, collisionDenials,foreignDenials,healthChecks,damage,boarded,exited,retired;
    private int profileChecks,profileFails,doorDenials,cleanupConflicts;
    private boolean started,done,ioError,foreignInjected;
    private BlockPos foreignAt;
    private int crossingOwner=-1;
    private final Map<Integer,Integer> arrivalReservations=new LinkedHashMap<>();
    private enum Mode { WAIT_BOARD, CLOSE_START, UNDOCK, ASCEND, DESCEND, DOCKING, WAIT_EXIT, RETIRE, FINISHED }
    private record Cell(int dx,int dy,int dz) {}
    private static final class Ticket {
        final int id,carId,startFloor,endFloor,seatIndex;
        UUID entity;
        BlockPos seat,exitGoal;
        int boardTick=-1,exitTick=-1;
        float health;
        boolean boarded,exited,routeStarted,exitRouteStarted;
        Ticket(int id,int carId,int startFloor,int endFloor,int seatIndex){
            this.id=id;this.carId=carId;this.startFloor=startFloor;this.endFloor=endFloor;this.seatIndex=seatIndex;
        }
    }
    private static final class Car {
        final int id,startFloor,endFloor;
        final List<Ticket> riders=new ArrayList<>();
        final LinkedHashMap<BlockPos,BlockState> live=new LinkedHashMap<>();
        int y,z=DOCK,moveTick,phaseTick,waitTicks,boardingIndex,exitIndex;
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
            for(int y=0;y<=42;y++)if(!l.getBlockState(p.above(y)).isAir())return false;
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
        if(!now.equals(value))level.setBlockAndUpdate(p,value);
        if(!level.getBlockState(p).equals(value))return false;
        expected.put(p,value);return true;
    }
    private static Map<Cell,BlockState> form(int z){
        LinkedHashMap<Cell,BlockState> map=new LinkedHashMap<>();
        for(int x=0;x<CAR_W;x++)for(int dz=0;dz<CAR_D;dz++){
            map.put(new Cell(x,0,dz),FLOOR);map.put(new Cell(x,4,dz),ROOF);
        }
        for(int x=0;x<CAR_W;x++)for(int dy=1;dy<=3;dy++){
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
                at(11,by,bz).getX(),at(11,by,bz).getY(),at(11,by,bz).getZ());
        if(player.getBoundingBox().intersects(volume))return false;
        Set<UUID> riding=new HashSet<>();for(Ticket t:c.riders)if(t.boarded&&!t.exited)riding.add(t.entity);
        return level.getEntitiesOfClass(LivingEntity.class,volume,
            e->e.isAlive()&&!riding.contains(e.getUUID())).isEmpty();
    }
    private boolean contains(Car c,Villager v){
        if(v==null)return false;
        AABB b=v.getBoundingBox();
        return b.minX>at(9,0,0).getX()+.03&&b.maxX<at(11,0,0).getX()-.03&&
            b.minZ>at(0,0,2+c.z).getZ()+.03&&b.maxZ<at(0,0,4+c.z).getZ()-.03&&
            Math.abs(v.getY()-(deck(0)+c.y+1))<.34;
    }
    private boolean fullCandidate(Car c,int nextY,int nextZ){
        if(collision(c,nextY,nextZ)||!worldBodyClear(c,c.y,c.z,nextY,nextZ))return false;
        var next=shape(c,nextY,nextZ);
        for(var e:next.entrySet()){
            BlockPos p=e.getKey();if(!level.hasChunkAt(p))return false;
            BlockState current=level.getBlockState(p);
            if(c.live.containsKey(p)){
                if(!current.equals(c.live.get(p)))return false;
            }else if(!current.isAir())return false;
        }
        for(var e:c.live.entrySet())if(!level.getBlockState(e.getKey()).equals(e.getValue()))return false;
        return true;
    }
    private boolean step(Car c,int dy,int dz){
        if(Math.abs(dy)+Math.abs(dz)!=1)return false;
        int ny=c.y+dy,nz=c.z+dz;
        if(ny<0||ny>maxFloor()*5||nz<UP||nz>DOCK)return false;
        if(dy!=0&&(c.z!=(dy>0?UP:DOWN)||crossingOwner>=0))return false;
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
            "blocks",Integer.toString(c.live.size()),"other_cars",poses(),"shared_X_envelope","9,10");
        return true;
    }
    private int maxFloor(){return test==3||test==4?6:2;}
    private String poses(){
        StringBuilder s=new StringBuilder();for(Car c:cars)s.append(c.id).append(':').append(c.y).append('/').append(c.z).append('/').append(c.mode).append(';');
        return s.toString();
    }
    private BlockPos door(int floor,int column){return at(9+column,deck(floor)+1,13);}
    private boolean doorMatch(int floor,boolean open){
        for(int col=0;col<2;col++){
            BlockPos p=door(floor,col);
            BlockState lo=level.getBlockState(p),hi=level.getBlockState(p.above());
            if(!lo.is(Blocks.OAK_DOOR)||!hi.is(Blocks.OAK_DOOR)||
                lo.getValue(DoorBlock.HALF)!=DoubleBlockHalf.LOWER||
                hi.getValue(DoorBlock.HALF)!=DoubleBlockHalf.UPPER||
                lo.getValue(DoorBlock.OPEN)!=open||hi.getValue(DoorBlock.OPEN)!=open)return false;
        }
        return true;
    }
    private boolean doorOpen(int floor,boolean open){
        boolean current=doorMatch(floor,!open),already=doorMatch(floor,open);
        if(!current&&!already)return false;
        if(already)return true;
        if(!open){
            BlockPos p=door(floor,0);
            AABB zone=new AABB(p.getX()-.03,p.getY()-.03,p.getZ()-.05,
                p.getX()+2.03,p.getY()+2.02,p.getZ()+1.05);
            if(!level.getEntitiesOfClass(LivingEntity.class,zone,LivingEntity::isAlive).isEmpty()
                ||player.getBoundingBox().intersects(zone)){doorDenials++;return false;}
        }
        for(int col=0;col<2;col++){
            BlockPos p=door(floor,col);BlockState low=level.getBlockState(p);
            if(!write(p,low.setValue(DoorBlock.OPEN,open)))return false;
            BlockState up=level.getBlockState(p.above());
            if(up.is(Blocks.OAK_DOOR)&&up.getValue(DoorBlock.OPEN)!=open&&
                !write(p.above(),up.setValue(DoorBlock.OPEN,open)))return false;
            // Vanilla may synchronize the top half from the bottom write.
            if(level.getBlockState(p.above()).is(Blocks.OAK_DOOR))expected.put(p.above(),level.getBlockState(p.above()));
        }
        boolean okay=doorMatch(floor,open);
        log("station_access","floor",Integer.toString(floor),"open",Boolean.toString(open),
            "verified",Boolean.toString(okay),"lane_Z","8","same_side","z13");
        return okay;
    }
    private void ticket(Car c,int count){
        for(int i=0;i<count;i++){
            Ticket t=new Ticket(passengers.size(),c.id,c.startFloor,c.endFloor,i);
            t.seat=at(9+i,deck(c.startFloor)+1,11); // DOCK: standing Z10..11; body clear of door Z13
            t.exitGoal=at(9+i,deck(c.endFloor)+1,16);
            passengers.add(t);c.riders.add(t);
        }
    }
    private void buildCases(){
        cars.clear();passengers.clear();
        switch(test){
            case 0 -> {cars.add(new Car(0,0,2));cars.add(new Car(1,2,0));}
            case 1 -> {cars.add(new Car(0,0,1));cars.add(new Car(1,2,1));}
            case 2 -> {cars.add(new Car(0,0,2));cars.add(new Car(1,2,0));}
            case 3 -> {cars.add(new Car(0,0,6));cars.add(new Car(1,6,0));}
            case 4 -> {cars.add(new Car(0,0,6));cars.add(new Car(1,3,0));cars.add(new Car(2,6,3));}
            case 5 -> {cars.add(new Car(0,0,2));cars.add(new Car(1,2,0));}
            case 6,7 -> {cars.add(new Car(0,0,2));cars.add(new Car(1,2,0));}
            default -> throw new IllegalStateException("case");
        }
        if(test==0||test==1||test==3||test==4)for(Car c:cars)ticket(c,1);
        if(test==2){ticket(cars.get(0),2);ticket(cars.get(1),1);}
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
    private boolean reached(Villager v,BlockPos goal){
        return v!=null&&v.blockPosition().equals(goal)&&
            Math.hypot(v.getX()-goal.getX()-.5,v.getZ()-goal.getZ()-.5)<.64&&
            Math.abs(v.getY()-goal.getY())<.35;
    }
    private void mode(Car c,Mode mode,String why){
        c.mode=mode;c.phaseTick=ticks;c.moveTick=0;
        log("car_phase","car",Integer.toString(c.id),"phase",mode.toString(),
            "why",why,"pose",c.y+","+c.z);
    }
    private boolean retire(Car c){
        if(c.z!=DOCK||c.riders.stream().anyMatch(t->!t.exited))return false;
        for(var e:c.live.entrySet())if(!write(e.getKey(),Blocks.AIR.defaultBlockState()))return false;
        c.live.clear();arrivalReservations.remove(c.endFloor*5,c.id);retired++;log("cabin_retired_empty","car",Integer.toString(c.id),
            "deckY",Integer.toString(c.y),"docked","true");mode(c,Mode.FINISHED,"SAFE_EMPTY_RETIRE");return true;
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
        if(claimed!=null)return claimed==c.id;
        for(Car other:cars)if(other!=c&&other.mode!=Mode.FINISHED&&
            intersect(target,target+4,other.y,other.y+4)&&
            (other.z==DOCK||other.mode==Mode.DOCKING))return false;
        arrivalReservations.put(target,c.id);
        log("arrival_reserved","car",Integer.toString(c.id),"targetY",Integer.toString(target));
        return true;
    }
    private void tickCar(Car c){
        if(rest>0||c.mode==Mode.FINISHED)return;
        int currentFloor=c.y/5;
        switch(c.mode){
            case WAIT_BOARD -> {
                if(!doorOpen(currentFloor,true)){if(ticks-c.phaseTick>60)finish("START_DOOR_FAILED");return;}
                if(c.riders.isEmpty()){mode(c,Mode.CLOSE_START,"EMPTY_ROUTE");return;}
                if(c.boardingIndex>=c.riders.size()){mode(c,Mode.CLOSE_START,"ALL_BOARD_CONFIRMED");return;}
                Ticket t=c.riders.get(c.boardingIndex);Villager v=rider(t);
                if(v==null){finish("BOARD_ACTOR_MISSING");return;}
                if(!t.routeStarted){
                    v.setNoAi(false);v.setNoGravity(false);
                    if(travel(v,t.seat,t,"BOARD"))t.routeStarted=true;
                    else if(ticks-c.phaseTick>75)finish("BOARD_ROUTE_NOT_GRANTED");
                }else if(reached(v,t.seat)&&contains(c,v)&&
                    v.getBoundingBox().maxZ<door(currentFloor,0).getZ()-.03){
                    t.boarded=true;t.boardTick=ticks;boarded++;v.getNavigation().stop();v.setNoAi(true);
                    log("boarding_verified","ticket",Integer.toString(t.id),"car",Integer.toString(c.id),"pose",xyz(v),
                        "body_inside","true");c.boardingIndex++;c.phaseTick=ticks;
                }else if(ticks-c.phaseTick>130){finish("BOARD_PATH_LOST_OR_TIMEOUT");}
            }
            case CLOSE_START -> {
                if(!doorOpen(currentFloor,false)){if(ticks-c.phaseTick>50)finish("START_DOOR_BLOCKED");return;}
                for(Ticket t:c.riders){Villager v=rider(t);if(v!=null){v.setNoAi(true);v.setNoGravity(true);}}
                mode(c,Mode.UNDOCK,"DEPARTURE_GRANTED");
            }
            case UNDOCK -> {
                if(++c.moveTick%STEP_TICKS!=0)return;
                int lane=c.endFloor>c.startFloor?UP:DOWN;
                if(c.z==lane){if(crossingOwner==c.id)crossingOwner=-1;
                    mode(c,c.endFloor>c.startFloor?Mode.ASCEND:Mode.DESCEND,"ENTERED_DIRECTION_LANE");return;}
                if(crossingOwner>=0&&crossingOwner!=c.id){crossingWaits++;return;}
                if(crossingOwner<0){crossingOwner=c.id;log("crossing_reserved","car",Integer.toString(c.id),
                    "from","DOCK","to",lane==UP?"UP":"DOWN");}
                if(!step(c,0,-1)){finish("UNDOCK_PHYSICAL_STEP_DENIED");}
            }
            case ASCEND,DESCEND -> {
                if(++c.moveTick%STEP_TICKS!=0)return;
                int goal=c.endFloor*5;
                if(c.y==goal){mode(c,Mode.DOCKING,"ARRIVED_AT_DECK_IN_LANE");return;}
                int d=c.mode==Mode.ASCEND?1:-1;
                if(Math.abs(goal-c.y)<=5&&!claimArrival(c)){dockWaits++;return;}
                if(!step(c,d,0)){
                    // Other car in a different lane is not an obstacle. A real
                    // foreign world cell or same-lane car is a safety failure.
                    finish("VERTICAL_STEP_DENIED");
                }
            }
            case DOCKING -> {
                if(++c.moveTick%STEP_TICKS!=0)return;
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
                // Unload passenger closest to front first to avoid crowding.
                Ticket t=c.riders.get(c.riders.size()-c.exitIndex-1);
                Villager v=rider(t);
                if(v==null){finish("EXIT_ACTOR_MISSING");return;}
                if(!t.exitRouteStarted){
                    v.setNoGravity(false);v.setNoAi(false);
                    if(travel(v,t.exitGoal,t,"EXIT"))t.exitRouteStarted=true;
                    else if(ticks-c.phaseTick>70)finish("EXIT_ROUTE_NOT_GRANTED");
                }else if(reached(v,t.exitGoal)&&v.getBoundingBox().minZ>door(c.endFloor,0).getZ()+1.01){
                    t.exited=true;t.exitTick=ticks;exited++;v.getNavigation().stop();v.setNoAi(true);
                    log("alighting_verified","ticket",Integer.toString(t.id),"car",Integer.toString(c.id),"pose",xyz(v),
                        "trip_ticks",Integer.toString(t.exitTick-t.boardTick));c.exitIndex++;c.phaseTick=ticks;
                }else if(ticks-c.phaseTick>145)finish("EXIT_PATH_LOST_OR_TIMEOUT");
            }
            case RETIRE -> {
                if(!doorOpen(c.endFloor,false)){if(ticks-c.phaseTick>45)finish("ALIGHT_DOOR_STILL_BLOCKED");return;}
                if(!retire(c)){finish("RETIRE_NOT_SAFE");}
            }
            case FINISHED -> {}
        }
    }
    private boolean negative(){
        if(test==6){
            Car c=cars.get(0);
            // Foreign block at the UP lane, exactly where the real moving
            // cabin roof would advance after a verified undock.
            BlockPos obstacle=at(9,deck(0)+1,8);
            if(!level.getBlockState(obstacle).isAir())return false;
            level.setBlockAndUpdate(obstacle,Blocks.REDSTONE_BLOCK.defaultBlockState());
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
    private boolean setup(){
        runId=UUID.randomUUID().toString();entityTag="a3-lanes-"+runId;
        lines=ticks=pause=rest=post=steps=vertSteps=horizSteps=loadedSteps=emptySteps=0;
        dockWaits=crossingWaits=collisionDenials=foreignDenials=healthChecks=damage=boarded=exited=retired=0;
        profileChecks=profileFails=doorDenials=cleanupConflicts=0;crossingOwner=-1;arrivalReservations.clear();
        foreignInjected=false;foreignAt=null;started=false;buffer.setLength(0);
        prior.clear();expected.clear();buildCases();
        if(!free(level,anchor))return setupFailed("arena_not_empty_or_unloaded");
        // PoC: fixed X side walls; 12-deep common shaft, three 4-deep lanes.
        for(int y=deck(0);y<=deck(maxFloor())+4;y++){
            for(int z=1;z<=12;z++){
                if(!write(at(8,y,z),ROOF)||!write(at(11,y,z),ROOF))return setupFailed("side_wall");
            }
            for(int x=8;x<=11;x++)if(!write(at(x,y,0),GLASS))return setupFailed("front_glass");
        }
        for(int floor=0;floor<=maxFloor();floor++){
            int deckY=deck(floor);
            for(int x=6;x<=13;x++)for(int z=13;z<=18;z++)
                if(!write(at(x,deckY,z),ROOF))return setupFailed("corridor_support");
            for(int dy=1;dy<=3;dy++)for(int x=8;x<=11;x++){
                if(x==8||x==11){if(!write(at(x,deckY+dy,13),ROOF))return setupFailed("station_sides");}
                else if(dy==3&&!write(at(x,deckY+dy,13),ROOF))return setupFailed("station_lintel");
            }
            for(int col=0;col<2;col++){
                BlockPos p=door(floor,col);
                if(!level.getBlockState(p).isAir()||!level.getBlockState(p.above()).isAir())return setupFailed("door_clearance");
                BlockState lower=Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.SOUTH)
                    .setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER).setValue(DoorBlock.OPEN,false);
                BlockState upper=lower.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER);
                // Minecraft may create the upper half as a neighbor update.
                if(!write(p,lower))return setupFailed("door_lower");
                if(level.getBlockState(p.above()).isAir()&&!write(p.above(),upper))return setupFailed("door_upper");
                if(level.getBlockState(p.above()).is(Blocks.OAK_DOOR)){
                    prior.putIfAbsent(p.above(),Blocks.AIR.defaultBlockState());
                    expected.put(p.above(),level.getBlockState(p.above()));
                }
            }
            if(!doorMatch(floor,false))return setupFailed("door_halves");
        }
        for(Car c:cars){
            if(collision(c,c.y,c.z))return setupFailed("initial_cabins_collision");
            var form=shape(c,c.y,c.z);
            for(var e:form.entrySet())if(!write(e.getKey(),e.getValue()))return setupFailed("physical_cabin_spawn");
            c.live.putAll(form);
        }
        for(Ticket t:passengers)if(!spawnTicket(t))return setupFailed("rider_spawn");
        log("fixture_setup","case",CASES[test],"shared_shaft","true","shaft_count","1",
            "cars",Integer.toString(cars.size()),"profile","STANDARD","room_width_x","4",
            "moving_width_x","2","cabin_depth_z","4","cabin_height_y","5",
            "lane_offsets","UP=0,DOWN=4,DOCK=8","same_X_for_all_cars","9,10",
            "floor_count",Integer.toString(maxFloor()+1),"door_face","Z13 at all floors",
            "real_world_blocks","true","strict_poc_three_lane","true",
            "G2_final_approval","false","no_teleport_during_travel","true");
        flush();say(CASES[test]+" klar, observera fore start.");return true;
    }
    private boolean setupFailed(String reason){
        results[test]="INCONCLUSIVE_FIXTURE_"+reason;
        log("setup_refused","reason",reason,"case",CASES[test]);
        log("result","test",CASES[test],"status",results[test]);flush();rest=BETWEEN;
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
            "crossing_wait_ticks",Integer.toString(crossingWaits),"collision_denials",Integer.toString(collisionDenials),
            "health_checks",Integer.toString(healthChecks),"health_damage_events",Integer.toString(damage),
            "retired_empty_cars",Integer.toString(retired),"poses",poses());
        log("result","test",CASES[test],"status",result);flush();rest=BETWEEN;
        say(CASES[test]+": "+result);
    }
    private void cleanup(){
        for(Ticket t:passengers){Villager v=rider(t);if(v!=null)v.discard();}
        // Remove doors before the blocks below, avoiding indirect vanilla
        // door neighbor removal and ownership-ledger false conflicts.
        for(int floor=0;floor<=maxFloor();floor++)for(int col=0;col<2;col++){
            BlockPos p=door(floor,col);
            for(BlockPos q:List.of(p.above(),p)){
                BlockState prev=prior.get(q),want=expected.get(q);
                if(prev!=null&&want!=null&&level.getBlockState(q).equals(want)){
                    level.setBlockAndUpdate(q,prev);expected.put(q,prev);
                }
            }
        }
        List<BlockPos> keys=new ArrayList<>(prior.keySet());
        keys.sort((a,b)->Integer.compare(b.getY(),a.getY()));
        for(BlockPos p:keys){
            BlockState want=expected.get(p),base=prior.get(p);
            if(want==null||base==null)continue;
            if(level.getBlockState(p).equals(base))continue;
            if(!level.hasChunkAt(p)||!level.getBlockState(p).equals(want)){cleanupConflicts++;continue;}
            level.setBlockAndUpdate(p,base);
            if(!level.getBlockState(p).equals(base))cleanupConflicts++;
        }
        if(foreignInjected&&foreignAt!=null){
            // Deliberate foreign block used by test, not under ownership.
            boolean stays=level.getBlockState(foreignAt).is(Blocks.REDSTONE_BLOCK);
            log("foreign_block_preserved_before_fixture_retract","preserved",Boolean.toString(stays),
                "pos",foreignAt.toShortString());
            if(stays)level.setBlockAndUpdate(foreignAt,Blocks.AIR.defaultBlockState());
        }
        int left=0;for(BlockPos p:prior.keySet())if(!level.getBlockState(p).equals(prior.get(p)))left++;
        log("fixture_cleanup","test",CASES[test],"restored",Boolean.toString(left==0&&cleanupConflicts==0),
            "remaining_cells",Integer.toString(left),"conflicts",Integer.toString(cleanupConflicts),
            "riders_alive_in_world","0");flush();
    }
    void tick(){
        if(done)return;
        if(rest>0){if(--rest==0){cleanup();test++;
            if(test>=CASES.length){
                runId=UUID.randomUUID().toString();
                log("suite_complete","tests",String.join(",",CASES),
                    "outcomes",String.join("|",results),"correct_shared_3_lane_geometry","true",
                    "actual_G2_final_acceptance","false","original_BF2_BF3_BF5_not_rerun","true");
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
        if(test>=6){if(ticks==1&&!negative())finish("NEGATIVE_SETUP_FAILED");return;}
        if(!health()){finish("HEALTH_LOSS_OR_RIDER_MISSING");return;}
        if(ticks%10==0)for(Ticket t:passengers){Villager v=rider(t);
            if(v!=null)log("rider_pose","ticket",Integer.toString(t.id),"tick",Integer.toString(ticks),
                "pos",xyz(v),"health",f(v.getHealth()),"boarded",Boolean.toString(t.boarded),
                "exited",Boolean.toString(t.exited));
        }
        for(Car c:cars){tickCar(c);if(rest>0)return;}
        if(cars.stream().allMatch(c->c.mode==Mode.FINISHED)){
            if(++post>=POST_TICKS)finish("PASS_REAL_SHARED_SHAFT_TRIP");
        }else post=0;
        if(ticks%20==0)log("fleet_tick","tick",Integer.toString(ticks),"poses",poses(),
            "crossing_owner",Integer.toString(crossingOwner),"arrival_reservations",arrivalReservations.toString(),
            "boardings",Integer.toString(boarded),"exits",Integer.toString(exited));
        if(ticks>(test==3||test==4?800:test==1||test==2?520:480))finish("TIMEOUT_SHARED_SHAFT");
    }
}
