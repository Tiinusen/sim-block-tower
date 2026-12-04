package com.simblocktower.minecraft;

import com.simblocktower.core.*;
import com.simblocktower.core.TowerWorld.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Experimental R7.10 Minecraft bridge for one 6-wide physical elevator.
 * The 4x2 colliding floor, 4x2 roof and real moving glass panels are REAL
 * world blocks, never boats or block_display visuals. All faces move with
 * the registered passengers in one verified transaction.
 * Registered passengers are moved by the exact same single-block vector.
 *
 * Existing narrow legacy shafts are deliberately NOT upgraded here: they
 * lack four clear inner X columns. This pilot never destroys their walls.
 */
public final class PhysicalLiftRuntime {
    public final UUID towerId,shaftId;
    public final Tower tower;
    public final ElevatorSystem.Shaft shaft;
    public final LiftPassengerQueue queue;
    public final GridLiftCabin motor;
    public final ServerLevel level;
    public final int roomLeft, x0,z0, baseY;
    public final LiftCabinProfile profile;
    private final int width,depth,dockOffset,firstDoor,lastDoor;
    private final boolean fleetMode;
    private final java.util.function.BiPredicate<GridLiftCabin.Pose,GridLiftCabin.Pose> stepPermit;
    private final java.util.function.ToIntBiFunction<UUID,Integer> hallIndex;
    private final Map<UUID,Integer> seat=new LinkedHashMap<>();
    private int passengerProgress;
    public int passengerProgress(){return passengerProgress;}
    private final Set<UUID> strandedRiders=new HashSet<>();
    private final Set<UUID> emergencyRiders=new LinkedHashSet<>();
    private final Set<UUID> emergencySurvivors=new HashSet<>();
    private boolean evacuating, emergencyDoor;
    public boolean evacuating(){return evacuating;}
    public boolean emergencyHasRiders(){return !emergencyRiders.isEmpty();}
    public Set<UUID> emergencySurvivors(){return Set.copyOf(emergencySurvivors);}
    public Set<BlockPos> ownedSurfaces(){return ready?Set.copyOf(surfaces(motor.pose()).keySet()):Set.of();}
    public Set<UUID> strandedRiders(){return Set.copyOf(strandedRiders);}
    private final Map<UUID,Boolean> originalVillagerNoAi=new HashMap<>();
    private final SortedSet<Integer> service;
    private boolean ready;
    /** A complete but undocked cabin found after an unclean server shutdown.
     * Its moving glass is still part of the shaft; NO automatic movement or
     * rider transport is attempted until it has been recovered safely. */
    private GridLiftCabin.Pose strandedCabin;
    private String startupIssue="";
    private String lastStepIssue="";
    private boolean blockedWarningSent;
    /** Last operational floor drains its final riders before shutting down. */
    private Integer pendingFinalShutdown;
    private int inspectionTicks;
    private boolean suspended;
    private final Set<Integer> autoDisabled=new HashSet<>();
    private final Map<Integer,Integer> badDockInspections=new HashMap<>();
    private static final int BAD_DOCK_CONFIRMATIONS=3;

    public PhysicalLiftRuntime(ServerLevel level,Tower tower,ElevatorSystem.Shaft shaft){
        this(level,tower,shaft,null,null,null);
    }
    public PhysicalLiftRuntime(ServerLevel level,Tower tower,ElevatorSystem.Shaft shaft,Integer home,
            java.util.function.BiPredicate<GridLiftCabin.Pose,GridLiftCabin.Pose> stepPermit,
            java.util.function.ToIntBiFunction<UUID,Integer> hallIndex){
        fleetMode=home!=null;this.stepPermit=stepPermit;this.hallIndex=hallIndex;
        if(!shaft.kind.physicalElevator() || (!fleetMode&&shaft.cars.size()!=1))
            throw new IllegalArgumentException("one dedicated physical pilot car only");
        this.level=Objects.requireNonNull(level);
        this.tower=Objects.requireNonNull(tower);
        this.shaft=Objects.requireNonNull(shaft);
        this.towerId=tower.id;this.shaftId=shaft.id;
        this.profile=LiftCabinProfile.of(shaft.kind);
        width=profile.movingFloorWidth();depth=profile.depth();dockOffset=profile.dockOffset();
        this.service=LiftConstruction.builtFloors(tower,shaft);
        if(service.size()<2)throw new IllegalArgumentException("physical pilot requires two built floors");
        for(int floor=service.first();floor<=service.last();floor++)
            if(LiftStopRules.permitted(shaft.kind,floor)&&!service.contains(floor))
                throw new IllegalArgumentException("Every intermediate physical shaft floor must be built: missing "+floor);
        Room sample=tower.rooms.values().stream().filter(r->r.kind==shaft.kind
                &&(r.status==Status.ACTIVE||r.everActive) &&r.floor==service.first()
                &&LiftConstruction.anchor(r.kind,r.leftX)==shaft.anchorX)
                .findFirst().orElseThrow();
        roomLeft=sample.leftX;
        firstDoor=roomLeft+1+profile.standingStartX();lastDoor=firstDoor+profile.doorColumns()-1;
        x0=roomLeft+1; z0=tower.frontZ()+GridLiftCabin.TRAVEL_Z;
        baseY=tower.core.y();
        queue=new LiftPassengerQueue(service.first(),service.last(),fleetMode?profile.passengerCapacity():profile.standingWidth(),
            fleetMode?Integer.MAX_VALUE:Math.max(1,Math.max(tower.maxX-firstDoor,firstDoor-tower.minX)+1));
        motor=new GridLiftCabin(baseY,service.first(),service.last(),home==null?service.first():home,queue,dockOffset,profile.movingSideGlass()?0:ThreeLaneLiftTraffic.DOWN_Z,profile.stepTicks(),fleetMode?profile.maxVerticalSpeed():0);
    }
    /** Reserved by a commissioned physical lift; player block placement and
     * mining must not corrupt a moving cabin or obstruct its next step. */
    public boolean protects(BlockPos p){
        int floorMin=baseY+service.first()*Geometry.FLOOR_PITCH;
        int floorMax=baseY+service.last()*Geometry.FLOOR_PITCH+GridLiftCabin.ROOF_DY;
        boolean shaft=p.getX()>=x0&&p.getX()<x0+width
            &&p.getZ()>=z0&&p.getZ()<=z0+dockOffset+depth-1
            &&p.getY()>=floorMin&&p.getY()<=floorMax;
        int floor=Math.floorDiv(p.getY()-baseY,Geometry.FLOOR_PITCH);
        boolean door=serves(floor)&&p.getX()>=firstDoor&&p.getX()<=lastDoor
            &&p.getZ()==tower.frontZ()+13
            &&(Math.floorMod(p.getY()-baseY,Geometry.FLOOR_PITCH)==1
                ||Math.floorMod(p.getY()-baseY,Geometry.FLOOR_PITCH)==2);
        if(shaft){
            // Release only a disabled and vacant dock, including the full
            // Y4 roof layer needed for a hand-built five-level cabin. Do not
            // release either vertical travel row or a car that is approaching.
            int station=Math.floorDiv(p.getY()-baseY,Geometry.FLOOR_PITCH);
            boolean approaching=ready&&motor.floor()==station&&motor.pose().zOffset()>0;
            if(LiftMaintenanceGeometry.editableDockCell(p.getX(),p.getY(),p.getZ(),
                roomLeft,tower.frontZ(),baseY,station,
                this.shaft.disabledStops.contains(station),approaching,
                Objects.equals(pendingFinalShutdown,station),this.shaft.kind))return false;
        }
        return shaft||door;
    }
    public boolean ready(){return ready;}
    /** A shaft may be extended only after it is empty, stationary and safely
     * closed at a completed stop. The old service list is then discarded and
     * reconstructed from the new, fully committed physical rooms. */
    /** Adding NEW levels above the present top or below the present bottom
     * does not touch a live cabin. Repairing an occupied middle segment may.
     * The motor keeps its OLD service cache until empty and safely parked.
     */
    public boolean canExtendOutsideOldShaft(List<Integer> proposed){
        if(proposed.isEmpty())return false;
        boolean hasNew=proposed.stream().anyMatch(f->!service.contains(f));
        boolean touchesOnlyEnd=proposed.stream().allMatch(f->!service.contains(f)
            ||f==service.first()||f==service.last());
        return hasNew&&touchesOnlyEnd;
    }
    public boolean safeToExtend(){
        return ready && motor.state()==GridLiftCabin.State.PARKED_CLOSED
            && motor.docked() && queue.waitingCount()==0 && queue.riding().isEmpty();
    }
    public String issue(){
        String message=startupIssue.isEmpty()?motor.error():startupIssue;
        return motor.state()==GridLiftCabin.State.BLOCKED&&!lastStepIssue.isEmpty()
            ?message+" – "+lastStepIssue:message;
    }
    public List<Integer> serviceFloorGeometry(){return List.copyOf(service);}
    public boolean serves(int floor){return service.contains(floor);}
    /** Public boarding destinations NEVER include disabled or draining stops. */
    public List<Integer> servedFloors(){
        // Room status snapshots may transiently be INVALID as a moving
        // floor/roof/glass passes through the shaft. Only physically verified
        // faults or explicit maintenance flags may stop a paid landing.
        return service.stream().filter(f->!shaft.disabledStops.contains(f)
            &&!Objects.equals(pendingFinalShutdown,f)).toList();
    }
    public boolean stopActive(int floor){return servedFloors().contains(floor);}
    public boolean suspended(){return suspended;}
    /** Exact in-flight moving surface, never a blanket shaft protection bypass. */
    public boolean movingSurfaceAt(com.simblocktower.core.Geometry.Pos at,
                                   RoomTemplate.Material actual){
        if(suspended)return false;
        GridLiftCabin.Pose observed=ready?motor.pose():strandedCabin;
        if(observed==null)return false;
        BlockState expected=surfaces(observed).get(new BlockPos(at.x(),at.y(),at.z()));
        return expected!=null && switch(actual){
            case FLOOR -> expected.is(Blocks.SMOOTH_STONE);
            case CEILING -> expected.is(Blocks.QUARTZ_BLOCK);
            case ELEVATOR_GLASS -> expected.is(Blocks.GLASS);
            default -> false;
        };
    }
    /** Only a successful door transaction authorizes a normal open landing.
     * Do not infer actual door state from a transient motor enum. */
    private Integer normalOpenFloor;
    public boolean doorOpenAt(com.simblocktower.core.Geometry.Pos at){
        int floor=Geometry.floorAt(baseY,at.y());
        if(!serves(floor)||at.z()!=tower.frontZ()+13||
            (at.x()<firstDoor||at.x()>lastDoor))return false;
        int dy=Math.floorMod(at.y()-baseY,Geometry.FLOOR_PITCH);
        if(dy!=1&&dy!=2)return false;
        return ready && motor.docked() && motor.floor()==floor
            && (Objects.equals(normalOpenFloor,floor)||emergencyDoor);
    }
    public Integer pendingFinalShutdown(){return pendingFinalShutdown;}
    public Set<UUID> controlledIds(){Set<UUID> ids=new HashSet<>();for(int floor:service)for(var t:queue.waitingAt(floor))ids.add(t.rider());for(var t:queue.riding())ids.add(t.rider());ids.addAll(emergencyRiders);return ids;}
    public int waitingCount(int floor){return queue.waitingAt(floor).size();}
    public int safeQueueCapacity(int floor){
        if(!stopActive(floor))return 0;
        List<LiftQueueLayout.Point> points=queueSpots(floor);
        int count=0;
        for(var point:points){
            BlockPos feet=MinecraftWorldView.bp(point.feet());
            if(!loaded(feet)||!walkable(feet)
                ||!walkable(feet.above())
                ||level.getBlockState(feet.below()).isAir())break;
            count++;
        }
        return Math.min(count,queue.maxWaiting());
    }
    /** Never spawn several demonstration villagers in the same block.
     * Each new NPC starts in its own physically checked FIFO hallway slot.
     * If an unqueued player or villager stands there, omit the NPC rather
     * than overlapping its hitbox and jamming the door with entity pushback.
     */
    public BlockPos demoEntry(int floor){
        List<LiftQueueLayout.Point> spots=queueSpots(floor);
        int index=queue.waitingAt(floor).size();
        if(index>=spots.size())return null;
        BlockPos feet=MinecraftWorldView.bp(spots.get(index).feet());
        if(!loaded(feet)||!walkable(feet)
            ||!walkable(feet.above())
            ||level.getBlockState(feet.below()).isAir())return null;
        AABB standing=new AABB(feet.getX()+.15,feet.getY(),feet.getZ()+.15,
            feet.getX()+.85,feet.getY()+2,feet.getZ()+.85);
        if(!level.getEntitiesOfClass(Entity.class,standing, e->e.isAlive()
            &&(e instanceof ServerPlayer||e instanceof Villager)).isEmpty())return null;
        return feet;
    }
    public boolean waiting(UUID id){return queue.ticket(id).filter(t->t.status()==LiftPassengerQueue.Status.WAITING).isPresent();}
    public boolean controls(UUID id){return emergencyRiders.contains(id)||queue.ticket(id).filter(t->t.status()==LiftPassengerQueue.Status.WAITING
        ||t.status()==LiftPassengerQueue.Status.RIDING).isPresent();}

    private BlockPos cell(GridLiftCabin.Pose pose,int dx,int dz,boolean roof){
        return new BlockPos(x0+dx,pose.y()+(roof?GridLiftCabin.ROOF_DY:0),z0+pose.zOffset()+dz);
    }
    /** Full moving envelope, including 12 side-glass cells and the front /
     * rear faces when not represented by the closed corridor doors or the
     * permanent rear glazing. A docked cabin has an OPEN front for boarding.
     */
    private LinkedHashMap<BlockPos,BlockState> surfaces(GridLiftCabin.Pose pose){
        LinkedHashMap<BlockPos,BlockState> result=new LinkedHashMap<>();
        for(var e:PhysicalCabinEnvelope.shape(profile,pose.zOffset()).entrySet()){
            PhysicalCabinEnvelope.Cell cell=e.getKey();
            BlockPos at=new BlockPos(x0+cell.dx(),pose.y()+cell.dy(),
                z0+pose.zOffset()+cell.dz());
            BlockState block=switch(e.getValue()){
                case FLOOR -> Blocks.SMOOTH_STONE.defaultBlockState();
                case ROOF -> Blocks.QUARTZ_BLOCK.defaultBlockState();
                case GLASS -> Blocks.GLASS.defaultBlockState();
            };
            result.put(at,block);
        }
        return result;
    }
    /** Exact legacy 16-surface pre-glass cabin used only in safe migration. */
    private LinkedHashMap<BlockPos,BlockState> legacySurfaces(GridLiftCabin.Pose pose){
        LinkedHashMap<BlockPos,BlockState> result=new LinkedHashMap<>();
        for(int x=0;x<width;x++)for(int z=0;z<depth;z++){
            result.put(cell(pose,x,z,false),Blocks.SMOOTH_STONE.defaultBlockState());
            result.put(cell(pose,x,z,true),Blocks.QUARTZ_BLOCK.defaultBlockState());
        }
        return result;
    }
    private boolean loaded(BlockPos p){return level.isInWorldBounds(p)&&level.hasChunkAt(p);}
    private boolean free(BlockPos p){return loaded(p)
        &&(level.getBlockState(p).isAir()||ShaftWeatherSnow.clearLayer(level,p))
        &&level.getBlockEntity(p)==null&&level.getFluidState(p).isEmpty();}
    private boolean bodyFree(GridLiftCabin.Pose p){
        Map<BlockPos,BlockState> own=surfaces(p);
        for(int dx=0;dx<width;dx++)for(int dz=0;dz<depth;dz++)for(int dy=1;dy<GridLiftCabin.ROOF_DY;dy++){
            BlockPos at=cell(p,dx,dz,false).above(dy);
            if(!free(at)&&!Objects.equals(level.getBlockState(at),own.get(at)))return false;
        }
        return true;
    }
    /** One-time compatibility for R7.10-R7.13 cabins that were built with a
     * roof at Y+3 instead of the five-level Y+4 profile. Only a COMPLETE,
     * EMPTY, PARKED cabin on an enabled station can be migrated. We never
     * recover a cabin mid-flight or guess which loose blocks belonged to it.
     */
    private boolean migrateOldThreeHighCabin() {
        for(int floor:service){
            if(!serves(floor)||shaft.disabledStops.contains(floor))continue;
            GridLiftCabin.Pose pose=new GridLiftCabin.Pose(
                baseY+floor*Geometry.FLOOR_PITCH,dockOffset);
            LinkedHashMap<BlockPos,BlockState> before=new LinkedHashMap<>();
            boolean exact=true;
            for(int dx=0;dx<width&&exact;dx++)
                for(int dz=0;dz<depth;dz++){
                    BlockPos deck=cell(pose,dx,dz,false);
                    BlockPos obsoleteRoof=deck.above(3);
                    BlockPos correctRoof=deck.above(GridLiftCabin.ROOF_DY);
                    if(!loaded(deck)||!loaded(obsoleteRoof)||!free(correctRoof)
                        ||!level.getBlockState(deck).is(Blocks.SMOOTH_STONE)
                        ||!level.getBlockState(obsoleteRoof).is(Blocks.QUARTZ_BLOCK)
                        ||level.getBlockEntity(deck)!=null||level.getBlockEntity(obsoleteRoof)!=null
                        ||!free(deck.above())||!free(deck.above(2))){exact=false;break;}
                    before.put(obsoleteRoof,level.getBlockState(obsoleteRoof));
                    before.put(correctRoof,level.getBlockState(correctRoof));
                }
            if(!exact||!noUnregisteredOccupants(pose))continue;
            try{
                // Preflight was complete: never touch a foreign block or rider.
                for(BlockPos cell:before.keySet())if(cell.getY()==pose.y()+3)
                    if(!level.setBlock(cell,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL))
                        throw new IllegalStateException("Legacy roof could not be removed");
                for(BlockPos cell:before.keySet())if(cell.getY()==pose.y()+GridLiftCabin.ROOF_DY)
                    if(!level.setBlock(cell,Blocks.QUARTZ_BLOCK.defaultBlockState(),Block.UPDATE_ALL))
                        throw new IllegalStateException("Five-level roof could not be installed");
            }catch(RuntimeException failure){
                rollback(before);
                startupIssue="Legacy cabin profile upgrade rolled back: "+failure.getMessage();
                return false;
            }
            return true;
        }
        return false;
    }

    /** R7.23 stored only the floor and roof. Upgrade a complete, empty,
     * stationary legacy car instead of mistaking it for shaft debris. This
     * never promotes a partial/orphaned cabin or moves passengers or walls.
     * Glass is added at the exact canonical new faces, without replacing any
     * existing foreign block or the permanent fixed rear shaft glazing.
     */
    private boolean addGlassToParkedLegacyCabin(){
        for(int floor:service){
            GridLiftCabin.Pose dock=new GridLiftCabin.Pose(
                baseY+floor*Geometry.FLOOR_PITCH,dockOffset);
            boolean deckIntact=true;
            for(var e:legacySurfaces(dock).entrySet())if(!loaded(e.getKey())
                ||!level.getBlockState(e.getKey()).equals(e.getValue())){
                deckIntact=false;break;
            }
            if(!deckIntact)continue;
            Map<BlockPos,BlockState> complete=surfaces(dock);
            LinkedHashMap<BlockPos,BlockState> missing=new LinkedHashMap<>();
            for(var e:complete.entrySet())if(e.getValue().is(Blocks.GLASS)){
                if(!loaded(e.getKey())||level.getBlockEntity(e.getKey())!=null
                    ||!level.getFluidState(e.getKey()).isEmpty()){
                    startupIssue="Parked cabin glazing is protected at "+e.getKey();return false;
                }
                if(level.getBlockState(e.getKey()).equals(e.getValue()))continue;
                if(!free(e.getKey())){
                    startupIssue="Foreign block prevents cabin glass at "+e.getKey();return false;
                }
                missing.put(e.getKey(),level.getBlockState(e.getKey()));
            }
            if(missing.isEmpty())return true;
            if(!noUnregisteredOccupants(dock)){
                startupIssue="Empty the old parked cabin before installing its missing glass";
                return false;
            }
            ArrayList<BlockPos> placed=new ArrayList<>();
            try{
                for(BlockPos at:missing.keySet()){
                    if(!level.setBlock(at,Blocks.GLASS.defaultBlockState(),Block.UPDATE_ALL))
                        throw new IllegalStateException("Cannot add cabin glass at "+at);
                    placed.add(at);
                }
            }catch(RuntimeException failure){
                for(int i=placed.size()-1;i>=0;i--){
                    BlockPos at=placed.get(i);
                    level.setBlock(at,missing.get(at),Block.UPDATE_ALL);
                }
                startupIssue="Cabin glass retrofit rolled back: "+failure.getMessage();
                return false;
            }
            return true;
        }
        return true; // New shaft: no previous parked floor/roof to upgrade.
    }

    /** When the shaft grows, a saved car can already occupy its old lower dock.
     * Unlike initial commissioning, the old code resumed such a car WITHOUT
     * examining newly purchased stops. That left terminal smooth-stone/quartz
     * caps in its vertical route, blocking the first ride. We first inspect
     * every reserved cell, ignoring EXACTLY our verified moving 4x2 surfaces;
     * then remove only known shell caps, atomically with rollback. Never
     * delete player blocks, inventories, fluids, or another cabin.
     */
    private boolean openPurchasedTravelLane(GridLiftCabin.Pose parked){
        Set<BlockPos> owned=surfaces(parked).keySet();
        LinkedHashMap<BlockPos,BlockState> caps=new LinkedHashMap<>();
        int bottom=baseY+service.first()*Geometry.FLOOR_PITCH;
        int top=baseY+service.last()*Geometry.FLOOR_PITCH+GridLiftCabin.ROOF_DY;
        for(int y=bottom;y<=top;y++)
            for(int x=x0;x<x0+width;x++)
                for(int z=z0;z<=z0+dockOffset+depth-1;z++){
                    BlockPos at=new BlockPos(x,y,z);
                    if(!loaded(at)){
                        startupIssue="Lift travel route has an unloaded chunk at "+at;
                        return false;
                    }
                    if(owned.contains(at))continue;
                    if(free(at))continue;
                    BlockState current=level.getBlockState(at);
                    if(level.getBlockEntity(at)!=null||!level.getFluidState(at).isEmpty()){
                        startupIssue="Lift travel route has a protected block at "+at;
                        return false;
                    }
                    boolean boughtCap=false;
                    for(int floor:service){
                        int sy=baseY+floor*Geometry.FLOOR_PITCH;
                        if((y==sy&&current.is(Blocks.SMOOTH_STONE))
                            ||(y==sy+GridLiftCabin.ROOF_DY&&current.is(Blocks.QUARTZ_BLOCK)))
                            boughtCap=true;
                    }
                    if(!boughtCap){
                        startupIssue="Lift travel route obstructed at "+at+" ("+current.getBlock()+")";
                        return false;
                    }
                    caps.put(at,current);
                }
        // Never excavate a paid cap beneath a person who could fall into
        // the resulting shaft. Refuse the initialization until the area clears.
        for(BlockPos cap:caps.keySet()){
            AABB occupied=new AABB(cap.getX(),cap.getY(),cap.getZ(),
                cap.getX()+1,cap.getY()+2,cap.getZ()+1);
            if(!level.getEntitiesOfClass(Entity.class,occupied,Entity::isAlive).isEmpty()){
                startupIssue="Clear passengers from the shaft cap at "+cap;
                return false;
            }
        }
        ArrayList<BlockPos> changed=new ArrayList<>();
        try{
            for(var item:caps.entrySet()){
                if(!level.getBlockState(item.getKey()).equals(item.getValue())
                    ||!level.setBlock(item.getKey(),Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL))
                    throw new IllegalStateException("Could not open shaft at "+item.getKey());
                changed.add(item.getKey());
            }
        }catch(RuntimeException error){
            for(int i=changed.size()-1;i>=0;i--){
                BlockPos at=changed.get(i);
                level.setBlock(at,caps.get(at),Block.UPDATE_ALL);
            }
            startupIssue="Lift extension preflight rolled back: "+error.getMessage();
            return false;
        }
        return true;
    }

    /** Only one complete moving cabin shape may exist; partial/orphaned cells
     * never get overwritten or silently replaced on server restart. */
    public boolean initialize(){
        if(ready)return true;
        if(LiftConstruction.serviceFloors(tower,shaft).isEmpty()){
            startupIssue="All elevator stops are disabled";
            return false;
        }
        // A parked R7.13 cabin may still have its obsolete Y+3 roof. Upgrade
        // only a verified empty dock before scanning for the new Y+4 shape.
        if(profile.movingSideGlass()){
            migrateOldThreeHighCabin();
            if(startupIssue.startsWith("Legacy cabin profile upgrade rolled back"))return false;
            if(!addGlassToParkedLegacyCabin())return false;
        }
        ArrayList<GridLiftCabin.Pose> discovered=new ArrayList<>();
        for(int y=baseY+service.first()*Geometry.FLOOR_PITCH;
            y<=baseY+service.last()*Geometry.FLOOR_PITCH;y++)for(int z=0;z<=dockOffset;z++){
            GridLiftCabin.Pose p=new GridLiftCabin.Pose(y,z);
            boolean match=true;
            for(var surface:surfaces(p).entrySet()){
                if(!loaded(surface.getKey())||!level.getBlockState(surface.getKey()).equals(surface.getValue())){
                    match=false;break;
                }
            }
            if(match)discovered.add(p);
        }
        if(discovered.size()>1){startupIssue="Several possible cabin surfaces; refusing repair";return false;}
        if(discovered.size()==1){
            GridLiftCabin.Pose found=discovered.getFirst();
            if(found.zOffset()==dockOffset
                &&Math.floorMod(found.y()-baseY,Geometry.FLOOR_PITCH)==0
                &&serves(Math.floorDiv(found.y()-baseY,Geometry.FLOOR_PITCH))){
                // Empty parked cars can be resumed at any commissioned stop.
                // A moving cabin cannot safely recover a lost passenger roster.
                if(!bodyFree(found)||!noUnregisteredOccupants(found)){
                    startupIssue="Saved elevator contains unregistered passengers or debris; manual inspection required";
                    return false;
                }
                if(!openPurchasedTravelLane(found))return false;
                motor.restoreParkedFloor(Math.floorDiv(found.y()-baseY,Geometry.FLOOR_PITCH));
                if(shaft.disabledStops.contains(motor.floor())
                    &&LiftIronDoorActuator.mode(level,roomLeft,found.y(),tower.frontZ(),shaft.kind)
                        ==LiftIronDoorActuator.Mode.OPEN){
                    startupIssue="Close maintenance doors before commissioning this cabin";
                    return false;
                }
                if(!setDoors(motor.floor(),false)){
                    startupIssue="Could not safely close parked elevator doors";return false;
                }
                startupIssue="";
                ready=true;strandedCabin=null;
                if(shaft.disabledStops.contains(motor.floor())&& !servedFloors().isEmpty())
                    motor.parkAt(LiftStationPolicy.nearest(servedFloors(),motor.floor()).orElseThrow());
                return true;
            }
            strandedCabin=found; // Preserve valid moving blocks as owned, never call them debris.
            startupIssue="Cabin at unsafe unfinished pose (Y="+found.y()+", dock="+found.zOffset()+"). Manual inspection required";
            return false;
        }
        // Preflight the COMPLETE shaft volume, not just the floor planes.
        // Previously the detector classified any vanilla smooth stone as an
        // orphaned elevator cabin. A purchased shell can legitimately leave a
        // floor/roof CAP at exactly an authorized elevator hatch. Those caps
        // may be removed only here, at a commissioned hatch, after examining
        // every lane cell and confirming no orphaned moving roof elsewhere.
        // This never grants permission to clear an arbitrary player build.
        LinkedHashMap<BlockPos,BlockState> obsoleteCaps=new LinkedHashMap<>();
        for(int y=baseY+service.first()*Geometry.FLOOR_PITCH;
            y<=baseY+service.last()*Geometry.FLOOR_PITCH+GridLiftCabin.ROOF_DY;y++)
            for(int x=x0;x<x0+width;x++)for(int z=z0;z<=z0+dockOffset+depth-1;z++){
                BlockPos p=new BlockPos(x,y,z);
                if(!loaded(p)){startupIssue="Shaft chunk missing at "+p;return false;}
                BlockState state=level.getBlockState(p);
                if(state.isAir())continue;
                if(level.getBlockEntity(p)!=null||!level.getFluidState(p).isEmpty()){
                    startupIssue="Protected shaft cell at "+p;return false;
                }
                boolean authorizedCap=false;
                for(int floor:service){
                    int floorY=baseY+floor*Geometry.FLOOR_PITCH;
                    // The lowest hatch is also free for the moving floor.
                    if(y==floorY&&state.is(Blocks.SMOOTH_STONE))authorizedCap=true;
                    // A purchased top terminal may have a fixed roof cap
                    // even when there is NO station above. The moving cabin's
                    // Y4 roof MUST occupy this position when it reaches the
                    // top floor. It is safe to clear ONLY an exact quartz cap
                    // inside the already purchased 4x2 travel footprint.
                    if(y==floorY+GridLiftCabin.ROOF_DY
                        &&state.is(Blocks.QUARTZ_BLOCK))authorizedCap=true;
                }
                if(authorizedCap)obsoleteCaps.put(p,state);
                else {
                    startupIssue="Untracked or obstructing shaft block at "+p+
                        " ("+state.getBlock()+"). No automatic excavation";
                    return false;
                }
            }
        GridLiftCabin.Pose initial=motor.pose();
        if(!bodyFree(initial)||!noUnregisteredOccupants(initial)){
            startupIssue="Docking volume occupied or obstructed";return false;
        }
        Map<BlockPos,BlockState> deck=surfaces(initial);
        for(BlockPos p:deck.keySet())if(!free(p)&&!obsoleteCaps.containsKey(p)){
            startupIssue="New 4x2 cabin footprint blocked at "+p;return false;
        }
        LinkedHashMap<BlockPos,BlockState> prior=new LinkedHashMap<>(obsoleteCaps);
        for(var e:deck.entrySet())prior.putIfAbsent(e.getKey(),level.getBlockState(e.getKey()));
        try{
            for(BlockPos cap:obsoleteCaps.keySet())
                if(!level.setBlock(cap,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL))
                    throw new IllegalStateException("Cannot clear verified shell hatch "+cap);
            for(var e:deck.entrySet())if(!level.setBlock(e.getKey(),e.getValue(),Block.UPDATE_ALL))
                throw new IllegalStateException("SetBlock rejected "+e.getKey());
        }catch(RuntimeException ex){rollback(prior);startupIssue="Cabin initialization rolled back: "+ex.getMessage();return false;}
        if(!setDoors(motor.floor(),false)){
            rollback(prior);startupIssue="Could not initialize safe automatic door state";return false;
        }
        startupIssue="";
        ready=true;strandedCabin=null;return true;
    }
    /** A planned car is dormant until its scheduled spawn at a closed home dock.
     * No scan/clear of another car's surfaces is allowed here. */
    public boolean spawnPlanned(){
        if(!fleetMode||ready||suspended)return false;
        GridLiftCabin.Pose p=motor.pose();
        if(!motor.docked()||!bodyFree(p)||!noUnregisteredOccupants(p)
            ||LiftIronDoorActuator.mode(level,roomLeft,p.y(),tower.frontZ(),shaft.kind)!=LiftIronDoorActuator.Mode.CLOSED)return false;
        var target=surfaces(p);LinkedHashMap<BlockPos,BlockState> before=new LinkedHashMap<>();
        for(BlockPos at:target.keySet()){if(!free(at))return false;before.put(at,level.getBlockState(at));}
        try{for(var e:target.entrySet())if(!level.setBlock(e.getKey(),e.getValue(),Block.UPDATE_ALL))throw new IllegalStateException("Spawn write rejected");
            for(var e:target.entrySet())if(!level.getBlockState(e.getKey()).equals(e.getValue()))throw new IllegalStateException("Spawn readback failed");
        }catch(RuntimeException ex){rollback(before);motor.emergencyStop("Spawn rolled back: "+ex.getMessage());return false;}
        ready=true;startupIssue="";return true;
    }
    public boolean retirePlanned(){
        if(!fleetMode||!ready||!motor.routeComplete()||!queue.riding().isEmpty()||queue.waitingCount()!=0||!noUnregisteredOccupants(motor.pose()))return false;
        if(LiftIronDoorActuator.mode(level,roomLeft,motor.pose().y(),tower.frontZ(),shaft.kind)!=LiftIronDoorActuator.Mode.CLOSED)return false;
        var deck=surfaces(motor.pose());for(var e:deck.entrySet())if(!loaded(e.getKey())||!level.getBlockState(e.getKey()).equals(e.getValue())){motor.emergencyStop("Retire ownership mismatch");return false;}
        try{for(BlockPos at:deck.keySet())if(!level.setBlock(at,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL))throw new IllegalStateException("Retire write rejected");
            for(BlockPos at:deck.keySet())if(!level.getBlockState(at).isAir())throw new IllegalStateException("Retire readback failed");
        }catch(RuntimeException ex){rollback(deck);motor.emergencyStop("Retire rolled back: "+ex.getMessage());return false;}
        ready=false;suspended=true;return true;
    }
    public void assign(Entity actor,int from,int destination,Boolean originalAi){
        queue.enqueue(actor.getUUID(),from,destination);
        if(motor.floor()==from&&motor.state()==GridLiftCabin.State.BOARDING)motor.boardingActivity();
        if(actor instanceof Villager v){originalVillagerNoAi.put(v.getUUID(),originalAi==null?v.isNoAi():originalAi);v.setNoAi(true);}
    }
    public void guideDormant(MinecraftServer server){if(!ready&&!suspended)updateTravellers(server);}
    public enum Rescue { PROGRESS, WAIT, RETIRED, STRANDED }
    /** Integrity distinguishes an intact cabin from destroyed blocks. Do not
     * move, remove, or rebuild a partially damaged envelope. */
    public boolean intact(){
        if(!ready)return false;
        for(var e:surfaces(motor.pose()).entrySet())if(!loaded(e.getKey())||!level.getBlockState(e.getKey()).equals(e.getValue()))return false;
        return bodyFree(motor.pose());
    }
    public boolean envelopeLoaded(){return !ready||surfaces(motor.pose()).keySet().stream().allMatch(this::loaded);}
    private List<Entity> occupants(){
        var p=motor.pose();AABB volume=new AABB(x0,p.y()+.5,z0+p.zOffset(),x0+width,p.y()+GridLiftCabin.ROOF_DY,z0+p.zOffset()+depth);
        return level.getEntitiesOfClass(Entity.class,volume,e->e.isAlive()&&(e instanceof ServerPlayer||e instanceof Villager));
    }
    private List<Entity> thresholdOccupants(){
        if(!ready||!motor.docked()||LiftIronDoorActuator.mode(level,roomLeft,motor.pose().y(),tower.frontZ(),shaft.kind)!=LiftIronDoorActuator.Mode.OPEN)return List.of();
        return level.getEntitiesOfClass(Entity.class,LiftIronDoorActuator.doorway(roomLeft,motor.pose().y(),tower.frontZ(),shaft.kind),e->e.isAlive()&&(e instanceof ServerPlayer||e instanceof Villager));
    }
    /** Confirmed onboard IDs, including disconnected riders, and actual occupants. */
    public Set<UUID> snapshotRiders(){
        Set<UUID> ids=new LinkedHashSet<>(emergencyRiders);
        for(var ticket:queue.riding())ids.add(ticket.rider());
        if(ready){for(Entity actor:occupants())ids.add(actor.getUUID());for(Entity actor:thresholdOccupants())ids.add(actor.getUUID());}
        return ids;
    }
    public void passengerDied(UUID id){queue.removeDead(id);emergencyRiders.remove(id);seat.remove(id);originalVillagerNoAi.remove(id);strandedRiders.remove(id);}
    public boolean hasMissingRider(MinecraftServer server){
        for(var ticket:queue.riding())if(entity(server,ticket.rider())==null)return true;
        for(UUID id:emergencyRiders)if(entity(server,id)==null)return true;
        return false;
    }
    /** Read-only adoption of an existing, intact physical envelope. */
    public boolean adoptSavedPose(GridLiftCabin.Pose pose){
        motor.restoreForRecovery(pose);ready=true;
        if(!envelopeLoaded()||!intact()){ready=false;return false;}
        return true;
    }
    /** A saved rider must still be at the car or a real landing. A mismatched
     * player/chunk save must not cause a second cabin to move away from them. */
    public boolean savedRiderSafe(Entity actor){
        if(!actor.isAlive()||actor.level()!=level)return true;
        if(occupants().contains(actor)||thresholdOccupants().contains(actor))return true;
        BlockPos feet=actor.blockPosition();
        return feet.getZ()>=tower.frontZ()+14&&feet.getZ()<=tower.frontZ()+15
            &&loaded(feet)&&walkable(feet)&&walkable(feet.above())&&!level.getBlockState(feet.below()).isAir();
    }
    public void beginEmergency(MinecraftServer server,String message){
        motor.emergencyStop(message);
        if(!ready){queue.abandonAll();shutdown(server);suspended=true;return;}
        // Include physically present boarders, not only tickets that completed
        // boarding. A damaged car immediately relinquishes their control.
        for(var t:queue.riding())emergencyRiders.add(t.rider());
        for(Entity e:occupants())emergencyRiders.add(e.getUUID());
        for(Entity e:thresholdOccupants())emergencyRiders.add(e.getUUID());
        for(UUID id:emergencyRiders){Entity actor=entity(server,id);if(actor instanceof Villager npc){originalVillagerNoAi.putIfAbsent(id,npc.isNoAi());npc.setNoAi(true);}}
        for(UUID id:queue.abandonAll())if(!emergencyRiders.contains(id)){
            Entity e=entity(server,id);if(e!=null){restoreVillager(e);e.setDeltaMovement(Vec3.ZERO);}
        }
        seat.clear();evacuating=true;
        emergencyDoor=motor.docked()&&LiftIronDoorActuator.mode(level,roomLeft,motor.pose().y(),tower.frontZ(),shaft.kind)==LiftIronDoorActuator.Mode.OPEN;
        if(envelopeLoaded()&&!intact())releaseEmergency(server,"Cabin damaged; controls returned. Physical rescue may be required.");
        else for(UUID id:emergencyRiders){Entity e=entity(server,id);if(e instanceof ServerPlayer player)player.sendSystemMessage(Component.literal("[SimBlockTower] Emergency evacuation: "+message));}
    }
    public void releaseEmergency(MinecraftServer server,String message){
        for(UUID id:emergencyRiders){strandedRiders.add(id);emergencySurvivors.add(id);Entity e=entity(server,id);
            if(e!=null){restoreVillager(e);e.setDeltaMovement(Vec3.ZERO);if(e instanceof ServerPlayer player)player.sendSystemMessage(Component.literal("[SimBlockTower] "+message));}}
        emergencyRiders.clear();queue.abandonAll();shutdown(server);evacuating=false;
        // Retain ownership of the physical wreck; never declare its blocks free.
    }
    private boolean rescuePoseFree(GridLiftCabin.Pose p,Set<BlockPos> own){
        for(int x=0;x<width;x++)for(int z=0;z<depth;z++)for(int dy=0;dy<=4;dy++){
            BlockPos at=cell(p,x,z,false).above(dy);if(!loaded(at)||(!own.contains(at)&&!free(at)))return false;
        }return true;
    }
    private boolean touchesFloor(GridLiftCabin.Pose p,int floor){int y=Geometry.floorY(baseY,floor);return p.y()<=y+4&&p.y()+4>=y;}
    /** Search actual world cells, not the cancelled timetable. Other cars are
     * obstacles (their complete deck/roof is solid). Only one actual step is
     * committed at a time; every search is revalidated against live blocks. */
    private GridLiftCabin.Pose rescueNext(Set<Integer> safeDocks,Set<Integer> damagedFloors){
        var start=motor.pose();Set<BlockPos> own=surfaces(start).keySet();
        Map<GridLiftCabin.Pose,GridLiftCabin.Pose> parent=new HashMap<>();ArrayDeque<GridLiftCabin.Pose> todo=new ArrayDeque<>();
        parent.put(start,start);todo.add(start);
        int lo=Geometry.floorY(baseY,service.first()),hi=Geometry.floorY(baseY,service.last());
        while(!todo.isEmpty()){
            var p=todo.remove();int floor=Geometry.floorAt(baseY,p.y());boolean aligned=Math.floorMod(p.y()-baseY,Geometry.FLOOR_PITCH)==0;
            if(p.zOffset()==dockOffset&&aligned&&safeDocks.contains(floor)){
                while(!parent.get(p).equals(start))p=parent.get(p);return p;
            }
            for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                int y=p.y()+d[0],z=p.zOffset()+d[1];
                if(y<lo||y>hi||z<0||z>dockOffset)continue;
                if(d[0]!=0&&z!=0&&z!=ThreeLaneLiftTraffic.DOWN_Z)continue;
                if(d[1]!=0&&(!aligned||(z>ThreeLaneLiftTraffic.DOWN_Z&&!service.contains(floor))))continue;
                var n=new GridLiftCabin.Pose(y,z);
                if(parent.containsKey(n)||damagedFloors.stream().anyMatch(f->touchesFloor(n,f)&&!touchesFloor(start,f))||!rescuePoseFree(n,own))continue;
                parent.put(n,p);todo.add(n);
            }
        }return null;
    }
    /** Evacuate at a physically sound dock even if its normal service is off.
     * No teleport to an invented floor, no removal of foreign blocks. */
    public Rescue rescueTick(MinecraftServer server,Set<Integer> safeDocks,Set<Integer> damagedFloors){
        if(!evacuating)return ready?Rescue.STRANDED:Rescue.RETIRED;
        if(!envelopeLoaded()||hasMissingRider(server))return Rescue.WAIT;
        var savedPose=motor.pose();
        AABB roof=new AABB(x0,savedPose.y()+GridLiftCabin.ROOF_DY,z0+savedPose.zOffset(),x0+width,savedPose.y()+GridLiftCabin.ROOF_DY+1,z0+savedPose.zOffset()+depth);
        if(!level.getEntitiesOfClass(Entity.class,roof,Entity::isAlive).isEmpty())return Rescue.WAIT;
        if(!intact()){releaseEmergency(server,"Cabin damaged; controls returned.");return Rescue.STRANDED;}
        for(UUID id:List.copyOf(emergencyRiders)){Entity e=entity(server,id);if(e==null||!e.isAlive()||e.level()!=level){emergencyRiders.remove(id);emergencySurvivors.add(id);if(e!=null)restoreVillager(e);}}
        var pose=motor.pose();int floor=motor.floor();
        if(motor.docked()&&safeDocks.contains(floor)){
            if(!setDoors(floor,true))return Rescue.WAIT;emergencyDoor=true;
            for(Entity e:occupants())emergencyRiders.add(e.getUUID());
            boolean progress=false;
            for(UUID id:List.copyOf(emergencyRiders)){
                Entity e=entity(server,id);if(e==null)continue;
                double before=e.getZ();BlockPos exit=landing(floor);
                if(routeEntity(e,Math.max(firstDoor+.5,Math.min(lastDoor+.5,e.getX())),exit.getY(),exit.getZ()+.5,LiftPassengerMotion.Route.EXIT)){
                    emergencyRiders.remove(id);emergencySurvivors.add(id);restoreVillager(e);e.setDeltaMovement(Vec3.ZERO);
                    if(e instanceof ServerPlayer player)player.sendSystemMessage(Component.literal("[SimBlockTower] Evacuated at floor "+LiftStopRules.label(floor)+". Controls returned."));progress=true;
                }else if(Math.abs(e.getZ()-before)>.001)progress=true;
            }
            clearStrayVillagersFromDoorway();
            if(!emergencyRiders.isEmpty()||!noUnregisteredOccupants(pose)||!port(server).doorwayClear(floor))return progress?Rescue.PROGRESS:Rescue.WAIT;
            if(!setDoors(floor,false))return Rescue.WAIT;emergencyDoor=false;
            var deck=surfaces(pose);try{
                for(BlockPos at:deck.keySet())if(!level.setBlock(at,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL))throw new IllegalStateException("Emergency retirement write rejected");
                for(BlockPos at:deck.keySet())if(!level.getBlockState(at).isAir())throw new IllegalStateException("Emergency retirement readback failed");
            }catch(RuntimeException ex){rollback(deck);return Rescue.WAIT;}
            ready=false;suspended=true;evacuating=false;shutdown(server);return Rescue.RETIRED;
        }
        if(emergencyDoor){if(!port(server).doorwayClear(floor)||!setDoors(floor,false))return Rescue.WAIT;emergencyDoor=false;}
        // A passenger who partially boarded must first move inside the real
        // standing volume. Never move a cabin with somebody in the threshold.
        for(UUID id:emergencyRiders){Entity e=entity(server,id);if(e!=null&&!seatInside(e,pose))return Rescue.WAIT;}
        GridLiftCabin.Pose next=rescueNext(safeDocks,damagedFloors);
        if(next==null||next.equals(pose))return Rescue.WAIT;
        if(!physicalStep(server,pose,next,Set.copyOf(emergencyRiders)))return Rescue.WAIT;
        motor.commitEmergencyStep(pose,next);return Rescue.PROGRESS;
    }
    /** No passenger may be silently trapped inside a newly spawned or restored cabin. */
    private boolean noUnregisteredOccupants(GridLiftCabin.Pose p){
        AABB volume=new AABB(x0,p.y()+.5,z0+p.zOffset(),
            x0+width,p.y()+GridLiftCabin.ROOF_DY,z0+p.zOffset()+depth);
        return level.getEntitiesOfClass(Entity.class,volume,e->e.isAlive()
            &&(e instanceof ServerPlayer||e instanceof Villager)).isEmpty();
    }
    /** On shutdown, release villager AI and passenger control without moving riders. */
    public void shutdown(MinecraftServer server){
        for(UUID id:new ArrayList<>(originalVillagerNoAi.keySet())){
            Entity entity=entity(server,id);
            if(entity!=null)restoreVillager(entity);
        }
        originalVillagerNoAi.clear();
    }
    /** Permanently abandon a destroyed shaft without deleting or shifting a
     * single world block. Real villagers and players become independent again.
     * The returned IDs let the outer adapter preserve stranded demo villagers
     * rather than despawning them during ordinary demo-queue cleanup.
     */
    public Set<UUID> abandon(MinecraftServer server){
        Set<UUID> passengers=new HashSet<>(queue.abandonAll());
        passengers.addAll(strandedRiders);
        passengers.addAll(emergencyRiders);passengers.addAll(emergencySurvivors);emergencyRiders.clear();evacuating=false;
        shutdown(server);
        seat.clear();
        ready=false;strandedCabin=null;
        startupIssue="Elevator no longer registered; all physical blocks left in place";
        return passengers;
    }
    private void rollback(Map<BlockPos,BlockState> before){
        ArrayList<Map.Entry<BlockPos,BlockState>> revert=new ArrayList<>(before.entrySet());
        Collections.reverse(revert);
        for(var e:revert)level.setBlock(e.getKey(),e.getValue(),Block.UPDATE_ALL);
    }
    private BlockPos landing(int floor){
        return new BlockPos(firstDoor,baseY+floor*Geometry.FLOOR_PITCH+1,tower.frontZ()+15);
    }
    private boolean validHallway(int floor,int needed){
        List<LiftQueueLayout.Point> spots=queueSpots(floor);
        for(LiftQueueLayout.Point point:spots.subList(0,needed)){
            BlockPos feet=MinecraftWorldView.bp(point.feet());
            if(!loaded(feet)||!walkable(feet)
                ||!walkable(feet.above())
                ||level.getBlockState(feet.below()).isAir())return false;
        }
        return true;
    }
    private List<LiftQueueLayout.Point> queueSpots(int floor){
        return fleetMode?GuidedWalk.queueSpan(level,firstDoor,tower.minX,tower.maxX,baseY+floor*Geometry.FLOOR_PITCH,tower.frontZ()+15):LiftQueueLayout.slots(firstDoor,tower.minX,tower.maxX,
            baseY+floor*Geometry.FLOOR_PITCH,tower.frontZ()+15);
    }
    /** Admin disables a stop without uninstalling the physical room.
     * Travellers already aboard are reassigned to a real alternative stop;
     * those waiting at the closed stop lose control immediately.
     * If this is the final station, its shutdown is deferred until every
     * boarded traveller is actually outside the cabin, not merely at Y.
     */
    public boolean disableStop(int floor,MinecraftServer server){
        if(!service.contains(floor))throw new IllegalStateException("No built lift stop on this floor");
        if(shaft.disabledStops.contains(floor)||Objects.equals(pendingFinalShutdown,floor))return false;
        List<Integer> alternatives=servedFloors().stream().filter(f->f!=floor).toList();
        for(UUID id:queue.cancelAffectedWaiting(floor)){
            Entity actor=entity(server,id);
            seat.remove(id);
            if(actor!=null){restoreVillager(actor);actor.setDeltaMovement(Vec3.ZERO);}
        }
        if(alternatives.isEmpty()&&!queue.riding().isEmpty()){
            // A final cabin cannot evaporate below an occupied traveller.
            pendingFinalShutdown=floor;
            return true;
        }
        shaft.disabledStops.add(floor);
        Map<UUID,Integer> redirected=queue.divertRiders(floor,alternatives);
        for(var entry:redirected.entrySet()){
            Entity actor=entity(server,entry.getKey());
            if(actor instanceof ServerPlayer player)
                player.sendSystemMessage(Component.literal("Lift stop disabled; diverted to floor "+entry.getValue()));
        }
        if(!alternatives.isEmpty()){
            int nearest=LiftStationPolicy.nearest(alternatives,motor.floor()).orElseThrow();
            motor.parkAt(nearest);
        }else{
            // No passengers, no active stops: finish a genuine parking move,
            // then remove only the known 4x2 cabin surfaces when empty.
            motor.parkAt(floor);
        }
        return true;
    }
    /** Enable a previously disabled built station, no gratis construction. */
    public boolean enableStop(int floor){
        if(!service.contains(floor))throw new IllegalStateException("Build this lift floor first");
        if(Objects.equals(pendingFinalShutdown,floor))pendingFinalShutdown=null;
        boolean changed=shaft.disabledStops.remove(floor);
        // A manually re-enabled but still obstructed station must be eligible
        // for another automatic safety shutdown on the next inspection.
        autoDisabled.remove(floor);
        badDockInspections.remove(floor);
        if(suspended){
            motor.restoreParkedFloor(floor); // an EMPTY, stopped cabin only
            suspended=false;ready=false;
        }
        if(changed && ready && !shaft.disabledStops.contains(motor.floor()))
            motor.parkAt(LiftStationPolicy.nearest(servedFloors(),motor.floor()).orElse(floor));
        return changed;
    }
    public boolean mayOpenMaintenanceDoor(int floor){
        if(!service.contains(floor))return false;
        GridLiftCabin.Pose dock=new GridLiftCabin.Pose(
            baseY+floor*Geometry.FLOOR_PITCH,dockOffset);
        boolean physicalDocked=surfaces(dock).entrySet().stream().allMatch(e->
            loaded(e.getKey())&&level.getBlockState(e.getKey()).equals(e.getValue()));
        boolean parkedHere=physicalDocked||(ready&&motor.docked()&&motor.floor()==floor);
        boolean peopleHere=queue.waitingAt(floor).size()>0 ||
            (parkedHere&&!queue.riding().isEmpty());
        return LiftStationPolicy.maintenanceDoorAllowed(servedFloors(),floor,parkedHere,peopleHere)
            &&!Objects.equals(pendingFinalShutdown,floor);
    }
    /** Called after a final stop drains. No live rider or visible queue may
     * be erased, and the last cabin is physically vacated before suspension.
     */
    private void finishFinalShutdown(){
        if(pendingFinalShutdown==null||!queue.riding().isEmpty()
            ||motor.state()!=GridLiftCabin.State.PARKED_CLOSED||!motor.docked())return;
        shaft.disabledStops.add(pendingFinalShutdown);
        pendingFinalShutdown=null;
        motor.parkAt(motor.floor());
    }
    /** Despawn is allowed ONLY for an empty closed parked cabin with no active
     * stops and a complete verified block pattern. Unknown blocks are never
     * cleared and no passenger is teleported to an invented parking floor.
     */
    private void suspendEmptyCar(){
        if(suspended||!ready||!servedFloors().isEmpty()||!queue.riding().isEmpty()
            ||queue.waitingCount()>0||motor.state()!=GridLiftCabin.State.PARKED_CLOSED
            ||!motor.docked()||!noUnregisteredOccupants(motor.pose()))return;
        LinkedHashMap<BlockPos,BlockState> deck=surfaces(motor.pose());
        for(var e:deck.entrySet())if(!loaded(e.getKey())
            ||!level.getBlockState(e.getKey()).equals(e.getValue())){
            motor.emergencyStop("Cannot despawn untracked physical cabin");return;
        }
        LinkedHashMap<BlockPos,BlockState> prior=new LinkedHashMap<>(deck);
        for(BlockPos p:deck.keySet())if(!level.setBlock(p,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL)){
            rollback(prior);motor.emergencyStop("Cannot safely suspend lift cabin");return;
        }
        suspended=true;ready=false;
        startupIssue="All stops disabled: empty cabin safely despawned";
    }
    public int join(Entity actor,int from,int destination){
        if(!ready||suspended||motor.state()==GridLiftCabin.State.BLOCKED)
            throw new IllegalStateException("Physical cabin is unavailable: "+issue());
        if(!stopActive(from)||!stopActive(destination)||from==destination)
            throw new IllegalStateException("Build both elevator stops before choosing a destination");
        if(!actor.level().dimension().equals(level.dimension()))
            throw new IllegalStateException("Not in the lift's dimension");
        List<LiftQueueLayout.Point> spots=queueSpots(from);
        int next=queue.waitingAt(from).size();
        if(next>=spots.size())throw new IllegalStateException("No free physical standing place in this corridor");
        if(!validHallway(from,next+1))throw new IllegalStateException("Clear the queue corridor before boarding");
        if(actor.distanceToSqr(firstDoor+.5,baseY+from*Geometry.FLOOR_PITCH+1.0,
                tower.frontZ()+14.5)>7*7)
            throw new IllegalStateException("Walk up to the hallway button to join the queue");
        queue.enqueue(actor.getUUID(),from,destination);
        if(motor.floor()==from&&motor.state()==GridLiftCabin.State.BOARDING)motor.boardingActivity();
        if(actor instanceof Villager v){originalVillagerNoAi.put(v.getUUID(),v.isNoAi());v.setNoAi(true);}
        return next+1;
    }
    public boolean cancelWaiting(Entity actor){
        boolean cancelled=queue.cancelWaiting(actor.getUUID());
        if(cancelled){
            // The passenger is only walking in the hall / approach. Restore
            // independent control; do not forcibly move them to another floor.
            restoreVillager(actor);
            actor.setDeltaMovement(Vec3.ZERO);
            seat.remove(actor.getUUID());
        }
        return cancelled;
    }
    private void restoreVillager(Entity actor){
        if(actor instanceof Villager v){Boolean before=originalVillagerNoAi.remove(v.getUUID());
            if(before!=null)v.setNoAi(before);}
    }
    private boolean walkable(BlockPos p){
        BlockState state=level.getBlockState(p);
        // A door leaf is non-air even while OPEN; only the actually open,
        // registered elevator door may be crossed by a scripted passenger.
        return state.isAir()||p.getZ()>=tower.frontZ()+14&&p.getZ()<=tower.frontZ()+15&&MinecraftWorldView.isDebugMarker(state); // Dock doors are actual AIR while open, never swung leaves.
    }
    private boolean routeEntity(Entity actor,double targetX,double targetY,double targetZ,
                                LiftPassengerMotion.Route route){
        double dy=targetY-actor.getY();
        if(Math.abs(dy)>0.6||actor.level()!=level)return false;
        // Important: boarders align to their OWN X seat in the corridor
        // before entering the narrow two-lane lift doorway. Exiters and
        // waiting people move Z first, to avoid crossing fixed shaft walls.
        LiftPassengerMotion.Step step=LiftPassengerMotion.next(actor.getX(),actor.getZ(),
            targetX,targetZ,.19,route);
        double x=step.x(),z=step.z();
        BlockPos feet=BlockPos.containing(x,targetY,z);
        boolean clear=loaded(feet)&&walkable(feet)&&walkable(feet.above())
            &&(!fleetMode||walkableFootprint(x,targetY,z));
        boolean walked=clear&&GuidedWalk.step(level,actor,x,targetY,z,.19);
        if(!walked&&route==LiftPassengerMotion.Route.HALL)
            GuidedWalk.detour(level,actor,targetX,targetY,targetZ,tower.minX,tower.maxX,tower.frontZ());
        return route==LiftPassengerMotion.Route.BOARD
            ?LiftPassengerMotion.seatedPrecisely(actor.getX(),actor.getZ(),targetX,targetZ)
            :LiftPassengerMotion.arrived(actor.getX(),actor.getZ(),targetX,targetZ);
    }
    /** Check the full typical 0.6-wide player/villager body, not only its
     * center cell. A passing rider must not clip a side marker or shaft wall. */
    private boolean walkableFootprint(double x,double y,double z){
        for(double dx:new double[]{-.30,.30})for(double dz:new double[]{-.30,.30}){
            BlockPos p=BlockPos.containing(x+dx,y,z+dz);
            if(!loaded(p)||!loaded(p.above())||!loaded(p.below())
                ||!walkable(p)||!walkable(p.above())||level.getBlockState(p.below()).isAir())return false;
        }
        return true;
    }
    /** Pass the existing queue using Z14 instead of reordering its Z15 slots.
     * A side marker may occupy part of Z14: use the clear queue row locally,
     * then resume the passing row. Never cross a solid block. */
    private boolean approachBoard(Entity actor,Vec3 target){
        double pass=tower.frontZ()+14.65,line=tower.frontZ()+15.5;
        if(!fleetMode||actor.getZ()<tower.frontZ()+14.35||Math.abs(actor.getX()-target.x)<.04)
            return routeEntity(actor,target.x,target.y,target.z,LiftPassengerMotion.Route.BOARD);
        double dx=Math.copySign(Math.min(.19,Math.abs(target.x-actor.getX())),target.x-actor.getX());
        if(walkableFootprint(actor.getX(),target.y,pass)&&walkableFootprint(actor.getX()+dx,target.y,pass)){
            if(Math.abs(actor.getZ()-pass)>.04)return routeEntity(actor,actor.getX(),target.y,pass,LiftPassengerMotion.Route.HALL);
            return routeEntity(actor,target.x,target.y,pass,LiftPassengerMotion.Route.BOARD);
        }
        if(Math.abs(actor.getZ()-line)>.04)return routeEntity(actor,actor.getX(),target.y,line,LiftPassengerMotion.Route.HALL);
        return routeEntity(actor,actor.getX()+dx,target.y,line,LiftPassengerMotion.Route.BOARD);
    }
    private boolean seatInside(Entity actor,GridLiftCabin.Pose pose){
        return actor.getX()>=firstDoor+.15&&actor.getX()<lastDoor+.85
            &&actor.getZ()>=z0+pose.zOffset()+profile.standingStartZ()+.01&&actor.getZ()<z0+pose.zOffset()+profile.standingStartZ()+profile.standingDepth()
            &&Math.abs(actor.getY()-(pose.y()+1))<.65;
    }
    private int allocateSeat(UUID id){
        Integer s=seat.get(id);if(s!=null)return s;
        int capacity=queue.capacity();
        int chosen=fleetMode?Math.floorMod(id.hashCode(),capacity):0;
        int attempts=0;
        while(attempts<capacity&&seat.containsValue(chosen)){chosen=(chosen+1)%capacity;attempts++;}
        if(attempts>=capacity)throw new IllegalStateException("No passenger seat");
        seat.put(id,chosen);return chosen;
    }
    private Vec3 seatPosition(UUID id,GridLiftCabin.Pose p){
        int seatIndex=allocateSeat(id);
        if(!fleetMode)return new Vec3(firstDoor+seatIndex+.5,p.y()+1,z0+p.zOffset()+profile.standingStartZ()+1.5);
        // Stable while aboard, distributed between all real standing cells.
        // Keep the passenger center >= .35 from the door/glass and side walls.
        int column=seatIndex%profile.standingWidth();
        int row=(seatIndex/profile.standingWidth())%2;
        Random spread=new Random(id.getMostSignificantBits()^id.getLeastSignificantBits());
        double x=firstDoor+column+.35+spread.nextDouble()*.30;
        double z=z0+p.zOffset()+profile.standingStartZ()+row+.35+spread.nextDouble()*.15;
        return new Vec3(x,p.y()+1,z);
    }
    /** A timed-out demo NPC can have its ticket cancelled while standing in
     * the threshold. Its original AI has been disabled by our queue, so
     * releasing AI in place could hold the doors open indefinitely. Escort
     * only unregistered villagers gradually back into the real corridor.
     * NEVER drag an unregistered player through the doorway.
     */
    private void clearStrayVillagersFromDoorway(){
        if((!motor.doorsOpen()&&!emergencyDoor)||!motor.docked())return;
        int floor=motor.floor();double y=baseY+floor*Geometry.FLOOR_PITCH+1;
        AABB threshold=LiftIronDoorActuator.doorway(roomLeft,(int)y-1,tower.frontZ(),shaft.kind);
        BlockPos exit=landing(floor);
        for(Villager npc:level.getEntitiesOfClass(Villager.class,threshold,Entity::isAlive)){
            if(emergencyRiders.contains(npc.getUUID()))continue;
            var ticket=queue.ticket(npc.getUUID());
            if(ticket.isPresent()&&(ticket.get().status()==LiftPassengerQueue.Status.RIDING
                ||ticket.get().status()==LiftPassengerQueue.Status.WAITING))continue;
            routeEntity(npc,Math.max(firstDoor+.35,Math.min(lastDoor+.65,npc.getX())),exit.getY(),exit.getZ()+.5,LiftPassengerMotion.Route.EXIT);
        }
    }
    /** Move an unregistered rider OUT before departure rather than treating
     * them as cargo. Never throw a player into a closed door or moving shaft. */
    private void ejectUnregistered(){
        if(!motor.doorsOpen()||!motor.docked())return;
        GridLiftCabin.Pose pose=motor.pose();
        AABB cabin=new AABB(x0,pose.y()+.8,z0+pose.zOffset(),
            x0+width,pose.y()+GridLiftCabin.ROOF_DY-.2,z0+pose.zOffset()+depth);
        BlockPos exit=landing(motor.floor());
        for(Entity actor:level.getEntitiesOfClass(Entity.class,cabin,e->e.isAlive()
                &&(e instanceof ServerPlayer||e instanceof Villager))){
            var ticket=queue.ticket(actor.getUUID());
            if(ticket.isPresent()&&(ticket.get().status()==LiftPassengerQueue.Status.RIDING
                ||ticket.get().status()==LiftPassengerQueue.Status.WAITING))continue;
            routeEntity(actor,exit.getX()+.5,exit.getY(),exit.getZ()+.5,LiftPassengerMotion.Route.EXIT);
        }
    }
    /** All scripted players/villagers move visually through the same corridor.
     * A passenger is added to the car ONLY when their actual location enters
     * the real platform's standing volume at an open station. */
    private void updateTravellers(MinecraftServer server){
        ejectUnregistered();
        clearStrayVillagersFromDoorway();
        for(int floor:service){
            List<LiftPassengerQueue.Ticket> line=queue.waitingAt(floor);
            if(line.isEmpty())continue;
            List<LiftQueueLayout.Point> slots=queueSpots(floor);
            // Assigned riders that fit may approach together. Admission remains FIFO.
            int approachLimit=queue.capacity()-queue.riding().size();
            for(int index=0;index<line.size();index++){
                LiftPassengerQueue.Ticket ticket=line.get(index);
                Entity actor=entity(server,ticket.rider());
                if(actor==null){queue.cancelWaiting(ticket.rider());seat.remove(ticket.rider());continue;}
                int actualIndex=hallIndex==null?index:hallIndex.applyAsInt(ticket.rider(),floor);
                if(actualIndex<0||slots.isEmpty()||!fleetMode&&actualIndex>=slots.size()){cancelWaiting(actor);continue;}
                boolean boardNow=(fleetMode?index<approachLimit:actualIndex==0)&&motor.state()==GridLiftCabin.State.BOARDING
                    &&motor.floor()==floor&&queue.riding().size()<queue.capacity();
                if(boardNow){
                    Vec3 target=seatPosition(actor.getUUID(),motor.pose());
                    Vec3 before=actor.position();
                    boolean reached=approachBoard(actor,target);
                    if(fleetMode&&actor.position().distanceToSqr(before)>.0016){motor.boardingWalkProgress();passengerProgress++;}
                    if(reached&&seatInside(actor,motor.pose())
                        &&queue.confirmBoarding(actor.getUUID(),floor,true,motor.doorsOpen())){
                        passengerProgress++;motor.boardingActivity();
                    }
                }else{
                    // First align to the clear corridor row (Z15), then move
                    // along the actual line. Nobody teleports past the queue.
                    LiftQueueLayout.Point s=fleetMode?LiftQueueLayout.foldedSlot(slots,actualIndex):slots.get(actualIndex);
                    routeEntity(actor,s.x()+.5,s.floorY()+1,s.z()+.5,LiftPassengerMotion.Route.HALL);
                }
            }
        }
        for(LiftPassengerQueue.Ticket ticket:new ArrayList<>(queue.riding())){
            Entity actor=entity(server,ticket.rider());
            if(actor==null)continue; // next physical step fails closed
            if(motor.state()==GridLiftCabin.State.BOARDING&&motor.floor()==ticket.to()){
                BlockPos exit=landing(ticket.to());
                double ownLaneX=seatPosition(actor.getUUID(),motor.pose()).x;
                if(routeEntity(actor,ownLaneX,exit.getY(),exit.getZ()+.5,
                        LiftPassengerMotion.Route.EXIT)
                    &&actor.getZ()>tower.frontZ()+14.8
                    &&queue.confirmExit(actor.getUUID(),ticket.to(),true,motor.doorsOpen())){
                    seat.remove(actor.getUUID());restoreVillager(actor);
                    if(actor instanceof ServerPlayer player)
                        player.sendOverlayMessage(Component.literal("Arrived at floor "+ticket.to()));
                    passengerProgress++;motor.boardingActivity();
                }
            }else{
                // A boarded NPC/player may be INSIDE the deck but still a few
                // centimeters too close to the doorway. This was the R7.24
                // deadlock: confirmed RIDING at Z 12.65, entity AABB reached
                // beyond door threshold Z 12.9, and the 0.2-block correction
                // tolerance never finished guiding them into the cabin.
                Vec3 intended=seatPosition(actor.getUUID(),motor.pose());
                if(motor.doorsOpen()&&motor.docked()){
                    if(fleetMode&&seatInside(actor,motor.pose())&&walkableFootprint(intended.x,intended.y,intended.z)){
                        // Crowd pushes are not evidence of a missing rider. Keep
                        // verified onboard people centered in their own safe spots.
                        actor.setDeltaMovement(Vec3.ZERO);
                        if(actor.position().distanceToSqr(intended)>.0016)GuidedWalk.step(level,actor,intended.x,intended.y,intended.z,.19);
                    }else if(actor.position().distanceToSqr(intended)>.0016)
                        routeEntity(actor,intended.x,intended.y,intended.z,
                            LiftPassengerMotion.Route.BOARD);
                }else if(actor.distanceToSqr(intended)>.0016){
                    actor.setDeltaMovement(Vec3.ZERO);
                    actor.teleportTo(intended.x,intended.y,intended.z);
                }
            }
        }
    }
    private Entity entity(MinecraftServer server,UUID id){
        ServerPlayer player=server.getPlayerList().getPlayer(id);
        if(player!=null)return player;
        return level.getEntity(id);
    }
    public void tick(MinecraftServer server){
        if(!ready||suspended)return;
        if(!fleetMode&&++inspectionTicks%100==0)inspectShaftAndStations(server);
        if(motor.state()==GridLiftCabin.State.BLOCKED){
            if(!fleetMode)warnBlockedPassengers(server);
            return;
        }
        updateTravellers(server);
        // A player may cancel the FINAL hallway call while the car is already
        // travelling to pick them up. Never leave an in-flight GridLiftCabin
        // without a destination; return normally to a commissioned stop.
        if(!fleetMode&&queue.requestedStops().isEmpty()
            &&(motor.state()==GridLiftCabin.State.UNDOCKING
                ||motor.state()==GridLiftCabin.State.TRAVELING
                ||motor.state()==GridLiftCabin.State.DOCKING)){
            List<Integer> alternatives=servedFloors();
            if(alternatives.isEmpty()&&pendingFinalShutdown!=null)
                alternatives=List.of(pendingFinalShutdown);
            if(!alternatives.isEmpty())
                motor.parkIfUnassigned(LiftStationPolicy.nearest(alternatives,motor.floor()).orElseThrow());
        }
        List<LiftPassengerQueue.Ticket> before=new ArrayList<>();
        for(int floor:service)before.addAll(queue.waitingAt(floor));
        motor.tick(port(server));
        if(motor.state()==GridLiftCabin.State.BLOCKED){
            if(!fleetMode)warnBlockedPassengers(server);
            return;
        }
        for(var ticket:before){
            if(queue.ticket(ticket.rider()).filter(t->t.status()==LiftPassengerQueue.Status.CANCELLED).isPresent()){
                seat.remove(ticket.rider()); // timed-out boarding must not reserve a cabin lane
                Entity actor=entity(server,ticket.rider());
                if(actor!=null){
                    restoreVillager(actor);
                    if(actor instanceof ServerPlayer player)
                        player.sendOverlayMessage(Component.literal("Lift queue cancelled: entrance blocked. Controls returned."));
                }
            }
        }
        updateTravellers(server);
        queue.compact();
        if(!fleetMode){finishFinalShutdown();suspendEmptyCar();}
        if(!fleetMode&&motor.state()==GridLiftCabin.State.BLOCKED)warnBlockedPassengers(server);
    }
    /** A blocked cabin must not keep villagers or players in a DEAD hallway
     * queue. Release WAITING control exactly once, but leave actual riders
     * physically in place inside the stopped cabin, with one chat warning.
     * Never reopen a door or teleport riders in this handler.
     */
    private void warnBlockedPassengers(MinecraftServer server){
        if(blockedWarningSent)return;
        blockedWarningSent=true;
        Set<UUID> notified=new HashSet<>();
        for(int floor:service)for(LiftPassengerQueue.Ticket ticket:List.copyOf(queue.waitingAt(floor))){
            if(!queue.cancelWaiting(ticket.rider()))continue;
            Entity actor=entity(server,ticket.rider());
            seat.remove(ticket.rider());
            if(actor!=null){
                restoreVillager(actor);
                actor.setDeltaMovement(Vec3.ZERO);
                if(actor instanceof ServerPlayer player && notified.add(player.getUUID()))
                    player.sendSystemMessage(Component.literal(
                        "[SimBlockTower] WARNING: Elevator halted; your hallway queue was cancelled. "+motor.error()));
            }
        }
        for(LiftPassengerQueue.Ticket ticket:queue.riding()){
            strandedRiders.add(ticket.rider());
            Entity actor=entity(server,ticket.rider());
            if(actor!=null){
                restoreVillager(actor);
                actor.setDeltaMovement(Vec3.ZERO);
            }
            if(actor instanceof ServerPlayer player && notified.add(player.getUUID()))
                player.sendSystemMessage(Component.literal(
                    "[SimBlockTower] WARNING: Elevator stopped. You can move freely, "
                    +"but may be stranded until the shaft is repaired. "+issue()));
        }
        // A permanently blocked motor has no guaranteed safe passenger route.
        // Retire tickets/control without deleting the physical blocks or
        // teleporting any passenger to an invented floor.
        queue.abandonAll();
        seat.clear();
        originalVillagerNoAi.clear();
    }
    /** The two rear travel rows have absolute priority: one foreign block
     * halts the entire shaft. A blockage only in one station's dock entrance
     * instead disables that particular stop and reroutes travellers.
     */
    private void inspectShaftAndStations(MinecraftServer server){
        Set<BlockPos> own=surfaces(motor.pose()).keySet();
        int bottom=baseY+service.first()*Geometry.FLOOR_PITCH;
        int top=baseY+service.last()*Geometry.FLOOR_PITCH+GridLiftCabin.ROOF_DY;
        for(int y=bottom;y<=top;y++)for(int x=x0;x<x0+width;x++)
            for(int z=z0;z<z0+(profile.movingSideGlass()?depth:2*depth);z++){
                BlockPos at=new BlockPos(x,y,z);
                if(!loaded(at)||(!own.contains(at)&&!free(at))){
                    motor.emergencyStop("Rear travel lane blocked at "+at);
                    startupIssue="Protected shaft obstruction at "+at;
                    return;
                }
            }
        Set<BlockPos> ownSurface=surfaces(motor.pose()).keySet();
        for(int floor:List.copyOf(service)){
            if(shaft.disabledStops.contains(floor)||Objects.equals(pendingFinalShutdown,floor))continue;
            int y=baseY+floor*Geometry.FLOOR_PITCH;
            boolean obstructed=false;
            boolean fullyLoaded=true;
            // A single docking bay is limited to this floor; it does not
            // require stopping the entire rear vertical travel lane.
            for(int x=x0;x<x0+width && !obstructed;x++)for(int z=z0+(profile.movingSideGlass()?depth:2*depth);z<=z0+dockOffset+depth-1 && !obstructed;z++)
                for(int dy=0;dy<=GridLiftCabin.ROOF_DY;dy++){
                    BlockPos at=new BlockPos(x,y+dy,z);
                    if(!loaded(at)){fullyLoaded=false;break;}
                    if(!ownSurface.contains(at)&&!free(at)){
                        obstructed=true;break;
                    }
                }
            for(int x=firstDoor;x<=lastDoor&&!obstructed;x++){
                BlockPos at=new BlockPos(x,y+1,tower.frontZ()+14);
                if(!loaded(at)||!loaded(at.above())){fullyLoaded=false;break;}
                if(!free(at)||!free(at.above()))obstructed=true;
            }
            if(!fullyLoaded){badDockInspections.remove(floor);continue;}
            if(!obstructed){badDockInspections.remove(floor);continue;}
            if(badDockInspections.merge(floor,1,Integer::sum)>=BAD_DOCK_CONFIRMATIONS
                &&autoDisabled.add(floor))disableStop(floor,server);
        }
    }
    private GridLiftCabin.WorldPort port(MinecraftServer server){
        return new GridLiftCabin.WorldPort(){
            public boolean doorwayClear(int floor){
                return LiftIronDoorActuator.doorwayClear(level,roomLeft,baseY+floor*Geometry.FLOOR_PITCH,tower.frontZ(),shaft.kind);
            }
            public boolean doors(int floor,boolean open){
                if(open && !stopActive(floor) && !Objects.equals(pendingFinalShutdown,floor))return false;
                return setDoors(floor,open);
            }
            public boolean canStep(GridLiftCabin.Pose from,GridLiftCabin.Pose to){return stepPermit==null||stepPermit.test(from,to);}
            public boolean step(GridLiftCabin.Pose from,GridLiftCabin.Pose to,Set<UUID> riders){
                return physicalStep(server,from,to,riders);
            }
        };
    }
    /** Two metal door columns appear/disappear as the motor docks. A physical
     * cabin never relies on redstone, door swings or hinged collision models.
     * Manual maintenance uses a separate strictly disabled-stop command.
     */
    private boolean setDoors(int floor,boolean open){
        if(!serves(floor))return false;
        boolean changed=LiftIronDoorActuator.apply(level,roomLeft,
            baseY+floor*Geometry.FLOOR_PITCH,tower.frontZ(),open,shaft.kind);
        if(changed){if(open)normalOpenFloor=floor;else if(Objects.equals(normalOpenFloor,floor))normalOpenFloor=null;}
        return changed;
    }
    private boolean failStep(String reason){lastStepIssue=reason;return false;}
    /** One block-sized atomic transaction; never mutate a foreign block or
     * advance the motor after only part of the real cabin moved. */
    private boolean physicalStep(MinecraftServer server,GridLiftCabin.Pose from,
                                 GridLiftCabin.Pose to,Set<UUID> ids){
        lastStepIssue="";
        if(Math.abs(from.y()-to.y())+Math.abs(from.zOffset()-to.zOffset())!=1)
            return failStep("Invalid motor displacement from "+from+" to "+to);
        if(from.y()!=to.y() && (from.zOffset()!=to.zOffset() || (from.zOffset()!=0&&(!shaft.kind.fleetElevator()||from.zOffset()!=ThreeLaneLiftTraffic.DOWN_Z))))
            return failStep("Vertical movement attempted outside rear travel lane");
        if(!bodyFree(from))return failStep("Foreign block inside existing cabin");
        LinkedHashMap<BlockPos,BlockState> old=surfaces(from),future=surfaces(to);
        LinkedHashMap<BlockPos,BlockState> before=new LinkedHashMap<>();
        for(BlockPos p:old.keySet()){
            if(!loaded(p)||!level.getBlockState(p).equals(old.get(p)))
                return failStep("Cabin moving block missing at "+p);
            before.put(p,level.getBlockState(p));
        }
        for(BlockPos p:future.keySet()){
            if(!loaded(p)||level.getBlockEntity(p)!=null||!level.getFluidState(p).isEmpty())
                return failStep("Unloaded or protected destination block at "+p);
            if(!old.containsKey(p)&&!free(p))
                return failStep("Foreign block ahead of moving cabin at "+p+" ("+level.getBlockState(p).getBlock()+")");
            before.putIfAbsent(p,level.getBlockState(p));
        }
        // Free headroom around the displaced real floor. No foreign player,
        // villager or other colliding entity may be overwritten by this step.
        for(int dx=0;dx<width;dx++)for(int dz=0;dz<depth;dz++)for(int dy=1;dy<GridLiftCabin.ROOF_DY;dy++){
            BlockPos body=cell(to,dx,dz,false).above(dy);
            // Side glazing is a REAL block in the body envelope. Only glass
            // belonging to this exact current/future cabin is permitted.
            if(!free(body)&&!old.containsKey(body))
                return failStep("Insufficient cabin clearance at "+body);
        }
        LinkedHashMap<Entity,Vec3> riders=new LinkedHashMap<>();
        for(UUID id:ids){
            Entity e=entity(server,id);
            if(e==null||!e.isAlive()||!seatInside(e,from))
                return failStep("Registered rider missing from cabin at "+from);
            riders.put(e,e.position());
        }
        AABB sweep=new AABB(x0,Math.min(from.y(),to.y())+.5,z0+Math.min(from.zOffset(),to.zOffset()),
            x0+width,Math.max(from.y(),to.y())+GridLiftCabin.ROOF_DY,z0+Math.max(from.zOffset(),to.zOffset())+depth);
        for(Entity e:level.getEntitiesOfClass(Entity.class,sweep,Entity::isAlive)){
            if(!(e instanceof ServerPlayer||e instanceof Villager))continue;
            if(!riders.containsKey(e))
                return failStep("Unregistered person in moving cabin at "+e.blockPosition());
        }
        try{
            // Glass, deck and roof can exchange MATERIAL at an overlapping
            // coordinate on vertical steps. A key-only set-difference would
            // leave an old roof where the NEW side glass belongs.
            for(BlockPos p:old.keySet())if(!future.containsKey(p))
                if(!level.setBlock(p,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL))
                    throw new IllegalStateException("Cannot clear cabin cell "+p);
            for(var e:future.entrySet())if(!Objects.equals(old.get(e.getKey()),e.getValue()))
                if(!level.setBlock(e.getKey(),e.getValue(),Block.UPDATE_ALL))
                    throw new IllegalStateException("Cannot install moving cabin cell "+e.getKey());
            for(var e:future.entrySet())if(!level.getBlockState(e.getKey()).equals(e.getValue()))throw new IllegalStateException("Moving surface readback failed");
            for(BlockPos b:old.keySet())if(!future.containsKey(b)&&!level.getBlockState(b).isAir())throw new IllegalStateException("Cleared surface readback failed");
            int dy=to.y()-from.y(),dz=to.zOffset()-from.zOffset();
            for(var e:riders.entrySet()){
                Entity person=e.getKey();Vec3 pos=e.getValue();
                person.setDeltaMovement(Vec3.ZERO);
                person.teleportTo(pos.x,pos.y+dy,pos.z+dz);
                if(person.position().distanceToSqr(new Vec3(pos.x,pos.y+dy,pos.z+dz))>.04)
                    throw new IllegalStateException("Passenger did not follow platform");
            }
            return true;
        }catch(RuntimeException failed){
            lastStepIssue="Motor step rolled back: "+failed.getMessage();
            rollback(before);
            for(var rider:riders.entrySet()){
                Vec3 prior=rider.getValue();
                rider.getKey().teleportTo(prior.x,prior.y,prior.z);
            }
            return false;
        }
    }
}
