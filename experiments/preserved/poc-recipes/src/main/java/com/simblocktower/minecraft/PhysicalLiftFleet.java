package com.simblocktower.minecraft;

import com.simblocktower.core.*;
import com.simblocktower.core.TowerWorld.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;

/** Shaft-authoritative fleet. The physical single-car bridge is reused for
 * each materialized car; only this dispatcher owns calls and movement permits.
 * The immutable batch timeline includes spawn at home, all actual destinations,
 * return home, and verified empty retirement. The clock advances only once
 * every car has committed its scheduled block/pose transition. */
public final class PhysicalLiftFleet {
    public final Tower tower;
    public final ElevatorSystem.Shaft shaft;
    public final UUID towerId,shaftId;
    public final ServerLevel level;
    public final LiftCabinProfile profile;
    public final int roomLeft;
    private final int firstDoor,baseY;
    private final SortedSet<Integer> service;
    private record FixedCell(BlockPos pos,int floor,RoomTemplate.Material expected){}
    private record RunwayCell(BlockPos pos,int floor,boolean travel){}
    private final List<FixedCell> fixedInspection;
    private final List<RunwayCell> runwayInspection;
    private record Request(UUID rider,int from,int to,long order,Boolean originalAi,boolean player){}
    private final LinkedHashMap<UUID,Request> pending=new LinkedHashMap<>();
    private final Map<UUID,Long> arrivalOrder=new HashMap<>();
    private final Map<UUID,Integer> hallIndexes=new HashMap<>();
    private final LinkedHashMap<UUID,PhysicalLiftRuntime> batch=new LinkedHashMap<>();
    private final Map<UUID,Integer> homeByCar=new HashMap<>();
    private final Set<UUID> stranded=new HashSet<>(), emergencySurvivors=new HashSet<>();
    private boolean evacuating,globalEmergency,exitMode;
    private int rescueTicks,rescueIdle;
    private record Inspection(Set<Integer> badDocks,Set<Integer> damagedFloors,boolean travelBlocked,boolean unloaded,Map<Integer,String> dockReasons,String shaftReason){}
    private FleetTimeline.Schedule schedule;
    private int slot,stallTicks,inspectionTicks,collectTicks;
    private int passengerProgress,insertionCooldown;
    private long sequence;
    private boolean ready,halted,recoveringStartup;
    private String issue="";
    public PhysicalLiftFleet(ServerLevel level,Tower tower,ElevatorSystem.Shaft shaft){
        this.level=level;this.tower=tower;this.shaft=shaft;towerId=tower.id;shaftId=shaft.id;baseY=tower.core.y();
        profile=LiftCabinProfile.of(shaft.kind);
        if(!shaft.kind.fleetElevator())throw new IllegalArgumentException("Retired elevator type");
        service=LiftConstruction.builtFloors(tower,shaft);
        if(service.size()<2)throw new IllegalArgumentException("Build at least two stops");
        roomLeft=tower.rooms.values().stream().filter(r->r.kind==shaft.kind&&r.floor==service.first()
            &&LiftConstruction.anchor(r.kind,r.leftX)==shaft.anchorX&&LiftRoomContext.established(r)).findFirst().orElseThrow().leftX;
        firstDoor=roomLeft+1;
        ArrayList<FixedCell> fixed=new ArrayList<>();ArrayList<RunwayCell> runway=new ArrayList<>();
        for(int floor=service.first();floor<=service.last();floor++){
            int y=Geometry.floorY(baseY,floor);
            for(int x=firstDoor;x<firstDoor+profile.movingFloorWidth();x++)for(int z=1;z<=12;z++)for(int dy=0;dy<=4;dy++)
                runway.add(new RunwayCell(new BlockPos(x,y+dy,tower.frontZ()+z),floor,z<=8||!serves(floor)));
            for(var cell:FleetShaftBlueprint.slice(shaft.kind,roomLeft,tower.frontZ(),y,serves(floor)).entrySet()){
                var m=cell.getValue();if(m!=RoomTemplate.Material.FREE&&m!=RoomTemplate.Material.ELEVATOR_DOOR)
                    fixed.add(new FixedCell(MinecraftWorldView.bp(cell.getKey()),floor,m));
            }
        }
        fixedInspection=List.copyOf(fixed);runwayInspection=List.copyOf(runway);
        // Preserve the explicit stopped-fleet interlock across reload.
        if(!shaft.cars.isEmpty()&&shaft.cars.stream().allMatch(c->c.phase==ElevatorSystem.Phase.OUT_OF_SERVICE)&&shaft.cars.stream().noneMatch(c->c.fleetMaterialized&&c.fleetResumeSafe)){
            halted=true;issue="Saved emergency stop; inspect, repair and recover the fleet";
        }
    }
    public boolean ready(){return ready&&!halted;}
    public boolean needsTick(){return ready()||evacuating;}
    public boolean evacuating(){return evacuating;}
    /** A stopped shaft no longer locks ordinary mining/placement by tower
     * members. It must not silently resume after somebody frees a wreck. */
    public boolean manualRescueAllowed(){return halted&&!evacuating;}
    public boolean independentEmergencySurvivor(UUID id){return !controls(id)&&(emergencySurvivors.contains(id)||stranded.contains(id)||batch.values().stream().anyMatch(c->c.emergencySurvivors().contains(id)||c.strandedRiders().contains(id)));}
    public boolean suspended(){return halted||servedFloors().size()<2;}
    public String issue(){return issue.isEmpty()?"Waiting for commissioned shaft":issue;}
    public GridLiftCabin.State state(){if(halted)return GridLiftCabin.State.BLOCKED;return batch.values().stream().filter(PhysicalLiftRuntime::ready).findFirst().map(c->c.motor.state()).orElse(GridLiftCabin.State.PARKED_CLOSED);}
    public int position(){return batch.values().stream().filter(PhysicalLiftRuntime::ready).findFirst().map(c->c.motor.floor()).orElseGet(()->shaft.cars.isEmpty()?service.first():shaft.cars.getFirst().currentFloor());}
    public List<Integer> serviceFloorGeometry(){return List.copyOf(service);}
    public boolean serves(int f){return service.contains(f);}
    /** Once commissioned, live physical inspection owns service availability.
     * Generic shell/room validation includes shared facade and other cells
     * outside the lift envelope; it cannot revoke a safe dormant car's origin.
     * Explicit disabled stops and physical inspections still fail closed. */
    public List<Integer> servedFloors(){return service.stream().filter(f->!shaft.disabledStops.contains(f)).toList();}
    public boolean stopActive(int f){return servedFloors().contains(f);}
    public List<Integer> destinations(int from){return servedFloors().stream().filter(to->canServe(from,to)).toList();}
    public List<Integer> playerDestinations(int from){return servedFloors().stream().filter(to->canServePlayer(from,to)).toList();}
    public boolean evacuationMode(){return exitMode;}
    public void setEvacuationMode(boolean enabled){
        if(exitMode==enabled)return;exitMode=enabled;
        if(enabled){
            for(Request r:List.copyOf(pending.values()))if(!r.player&&!evacuationLiftDirection(r.from,r.to)){pending.remove(r.rider);release(r);}
            // Do not eject riders in transit. Cancel only hall waiters, never
            // people who have begun crossing the threshold or entered the car.
            for(var car:batch.values())for(int f:service)for(var r:car.queue.waitingAt(f)){
                Entity actor=entity(r.rider());if(actor instanceof Villager&&!evacuationLiftDirection(r.from(),r.to())&&actor.getZ()>=tower.frontZ()+14.8)cancelWaiting(actor);
            }
        }
    }
    public static boolean towardLobby(int from,int to){return from>0?to>=0&&to<from:from<0&&to<=0&&to>from;}
    // Passenger lifts only go down in evacuation, unless called by a player.
    // Basement evacuees can still climb a staircase or upward escalator.
    private static boolean evacuationLiftDirection(int from,int to){return from>0&&to>=0&&to<from;}
    private boolean eligible(ElevatorSystem.Car car,int from,int to,List<Integer> active,boolean player){
        if(car.phase==ElevatorSystem.Phase.OUT_OF_SERVICE||!batch.containsKey(car.id)&&!active.contains(car.currentFloor()))return false;
        if(!exitMode)return car.config.serves(from,to,active);
        return from!=to&&(player||evacuationLiftDirection(from,to))&&car.config.stops(active).contains(from)&&car.config.stops(active).contains(to);
    }
    private boolean canServe(int from,int to,boolean player){List<Integer> active=servedFloors();return ready()&&shaft.cars.stream().anyMatch(c->eligible(c,from,to,active,player));}
    public boolean canServe(int from,int to){return canServe(from,to,false);}
    public boolean canServePlayer(int from,int to){return canServe(from,to,true);}
    public List<String> availabilityReport(){
        List<String> lines=new ArrayList<>();List<Integer> active=servedFloors();
        for(int i=0;i<Math.max(1,active.size());i+=12)lines.add("Active stops: "+active.subList(i,Math.min(i+12,active.size())));
        List<Integer> disabled=shaft.disabledStops.stream().sorted().toList();
        for(int i=0;i<disabled.size();i+=12)lines.add("Disabled stops: "+disabled.subList(i,Math.min(i+12,disabled.size())));
        if(!ready())lines.add("Unavailable: "+issue());
        Inspection inspection=inspectWorld();
        for(var reason:inspection.dockReasons().entrySet())lines.add("Stop "+reason.getKey()+": "+reason.getValue());
        if(!inspection.shaftReason().isEmpty())lines.add(inspection.shaftReason());
        if(inspection.unloaded())lines.add("Some shaft chunks are unloaded");
        for(int i=0;i<shaft.cars.size();i++){
            var c=shaft.cars.get(i);String status=c.phase==ElevatorSystem.Phase.OUT_OF_SERVICE?"out of service":batch.containsKey(c.id)?"assigned":!active.contains(c.currentFloor())?"origin disabled or unbuilt":"available";
            lines.add("Car "+(i+1)+": F"+c.currentFloor()+" "+c.config.direction+" "+status);
            var stops=c.config.stops(active);
            if(stops.size()<2)lines.add("Car "+(i+1)+": fewer than two allowed active stops");
            if(!active.contains(c.currentFloor())&&!c.fleetMaterialized&&ready()&&canEnableStop(c.currentFloor()))lines.add("Car "+(i+1)+": parked stop can be enabled manually");
        }
        return List.copyOf(lines);
    }

    private List<Request> dispatchOrder(){return pending.values().stream().sorted(Comparator.comparing((Request r)->exitMode&&!r.player).thenComparingLong(Request::order)).toList();}
    public boolean maintenanceSafe(){return (schedule==null||halted)&&!hasRiders()&&shaft.cars.stream().noneMatch(c->c.fleetMaterialized);}
    /** No new travel while a maintenance entrance is physically open, damaged or unloaded. */
    private boolean allDoorsClosed(){for(int floor:service){
        if(LiftIronDoorActuator.mode(level,roomLeft,Geometry.floorY(baseY,floor),tower.frontZ(),shaft.kind)!=LiftIronDoorActuator.Mode.CLOSED)return false;
    }return true;}
    /** Stopped wrecks allow inspection, not building or movement. */
    public boolean maintenanceAccessSafe(){return manualRescueAllowed()||maintenanceSafe()&&pending.isEmpty()&&!evacuating;}
    public boolean safeToExtend(){return !halted&&maintenanceSafe()&&pending.isEmpty()&&!hasRelocation();}
    /** The last actual docking floor is persisted in Car.floor; config.home
     * is a target, not a pose. A disabled origin cannot spawn or teleport away. */
    private boolean needsRelocation(ElevatorSystem.Car c,List<Integer> active){
        return !batch.containsKey(c.id)&&!c.fleetMaterialized&&c.phase!=ElevatorSystem.Phase.OUT_OF_SERVICE
            &&active.contains(c.currentFloor())&&!c.config.stops(active).isEmpty()&&c.currentFloor()!=c.config.home(active);
    }
    private boolean hasRelocation(){List<Integer> active=servedFloors();return shaft.cars.stream().anyMatch(c->needsRelocation(c,active));}
    public boolean canExtendOutsideOldShaft(List<Integer> proposed){return !halted&&!proposed.isEmpty()&&proposed.stream().allMatch(f->f<service.first()||f>service.last());}
    public boolean hasRiders(){return batch.values().stream().anyMatch(c->!c.queue.riding().isEmpty()||!c.strandedRiders().isEmpty()||c.emergencyHasRiders())||!stranded.isEmpty();}
    public boolean savedPassenger(UUID id){return shaft.cars.stream().anyMatch(c->c.fleetMaterialized&&c.fleetRiders.contains(id));}
    public boolean preserves(UUID id){return stranded.contains(id)||emergencySurvivors.contains(id)||batch.values().stream().anyMatch(c->c.strandedRiders().contains(id)||c.emergencySurvivors().contains(id)||c.emergencyHasRiders()&&c.controls(id)||c.queue.riding().stream().anyMatch(t->t.rider().equals(id)));}
    public boolean movingSurfaceAt(Geometry.Pos at,RoomTemplate.Material material){return batch.values().stream().anyMatch(c->c.movingSurfaceAt(at,material));}
    public boolean doorOpenAt(Geometry.Pos at){return batch.values().stream().anyMatch(c->c.doorOpenAt(at));}
    public boolean protects(BlockPos p){
        if(manualRescueAllowed())return false;
        int floor=Geometry.floorAt(baseY,p.getY()),dy=Math.floorMod(p.getY()-baseY,Geometry.FLOOR_PITCH);
        if(floor<service.first()||floor>service.last()||p.getX()<firstDoor||p.getX()>=firstDoor+profile.movingFloorWidth())return false;
        int z=p.getZ()-tower.frontZ();
        if(z==13&&serves(floor)&&dy>=1&&dy<=2)return !mayOpenMaintenanceDoor(floor);
        if(z<1||z>12)return false;
        return !(maintenanceSafe()&&pending.isEmpty()&&z>=9&&shaft.disabledStops.contains(floor));
    }
    private boolean loaded(BlockPos p){return level.isInWorldBounds(p)&&level.hasChunkAt(p);}
    private boolean free(BlockPos p){return loaded(p)&&level.getBlockState(p).isAir()&&level.getBlockEntity(p)==null&&level.getFluidState(p).isEmpty();}
    private boolean hallFree(BlockPos p){return loaded(p)&&(level.getBlockState(p).isAir()||p.getZ()>=tower.frontZ()+14&&p.getZ()<=tower.frontZ()+15&&MinecraftWorldView.isDebugMarker(level.getBlockState(p)))&&level.getBlockEntity(p)==null&&level.getFluidState(p).isEmpty();}
    private Entity entity(UUID id){ServerPlayer p=level.getServer().getPlayerList().getPlayer(id);return p!=null?p:level.getEntity(id);}
    /** Startup is fail-closed. Unknown blocks (including pre-migration narrow
     * shafts or an uncleanly interrupted cabin) are never mined automatically. */
    public boolean initialize(){
        if(halted)return false;if(ready)return true;
        if(service.size()>0&&!LiftStopRules.spanAllowed(shaft.kind,service.first(),service.last())){issue="Shaft exceeds allowable span";return false;}
        for(int floor=service.first();floor<=service.last();floor++){
            final int f=floor;
            if(tower.rooms.values().stream().noneMatch(r->r.kind==shaft.kind&&r.floor==f&&r.leftX==roomLeft&&LiftRoomContext.established(r))){issue="Incomplete continuous shaft at floor "+f;return false;}
        }
        if(shaft.cars.stream().anyMatch(c->c.fleetMaterialized))return recoverCheckpoint();
        Inspection inspection=inspectWorld();
        if(inspection.travelBlocked()||!inspection.damagedFloors().isEmpty()){
            halted=true;shaft.cars.forEach(c->c.phase=ElevatorSystem.Phase.OUT_OF_SERVICE);
            issue="Shaft travel path or structure damaged; repair before commissioning";return false;
        }
        if(inspection.unloaded()){issue="Shaft not fully loaded; waiting for chunks";return false;}
        shaft.disabledStops.addAll(inspection.badDocks());
        LiftConstruction.repairUnplacedFleetCars(tower,shaft,servedFloors());
        ready=true;shaft.cars.forEach(c->c.phase=ElevatorSystem.Phase.IDLE);issue="";return true;
    }
    private boolean checkpointFailure(String reason){
        batch.clear();ready=false;halted=true;recoveringStartup=false;
        shaft.cars.forEach(c->{c.phase=ElevatorSystem.Phase.OUT_OF_SERVICE;c.fleetResumeSafe=false;});
        issue=reason;return false;
    }
    /** Recover a normal interruption by physically unloading at a safe dock.
     * The old timetable is not resumed: pending trips were session-local. */
    private boolean recoverCheckpoint(){
        var saved=shaft.cars.stream().filter(c->c.fleetMaterialized).toList();
        if(saved.stream().anyMatch(c->!c.fleetResumeSafe))return checkpointFailure("Saved wreck or legacy active cabin; inspect manually");
        if(runwayInspection.stream().anyMatch(c->!loaded(c.pos()))||fixedInspection.stream().anyMatch(c->!loaded(c.pos()))){issue="Saved cabins waiting for loaded shaft chunks";return false;}
        Set<BlockPos> envelope=new HashSet<>();
        Map<UUID,PhysicalLiftRuntime> adopted=new LinkedHashMap<>();
        for(var owner:saved){
            for(UUID rider:owner.fleetRiders)if(entity(rider)==null){issue="Saved cabin waiting for passenger to load/login: "+rider;return false;}
            try{
                var car=new PhysicalLiftRuntime(level,tower,shaft,service.first(),(a,b)->false,this::hallIndex);
                if(!car.adoptSavedPose(new GridLiftCabin.Pose(owner.fleetDeckY,owner.fleetZ)))return checkpointFailure("Saved cabin blocks do not match checkpoint; inspect manually");
                for(int x=firstDoor;x<firstDoor+profile.movingFloorWidth();x++)for(int dy=0;dy<profile.height();dy++)for(int dz=0;dz<profile.depth();dz++){
                    if(!envelope.add(new BlockPos(x,owner.fleetDeckY+dy,tower.frontZ()+1+owner.fleetZ+dz)))return checkpointFailure("Saved cabin envelopes overlap; inspect manually");
                }
                for(UUID rider:owner.fleetRiders)if(!car.savedRiderSafe(entity(rider)))return checkpointFailure("Saved passenger position does not match cabin or landing; inspect manually");
                adopted.put(owner.id,car);
            }catch(RuntimeException ex){return checkpointFailure("Invalid saved cabin pose: "+ex.getMessage());}
        }
        batch.putAll(adopted);ready=true;halted=true;recoveringStartup=true;globalEmergency=false;
        issue="Recovering saved cabins at verified physical positions";
        for(var car:batch.values())car.beginEmergency(level.getServer(),"World reloaded; returning to a safe landing");
        evacuating=true;rescueTicks=rescueIdle=0;return false;
    }
    public void checkpoint(){
        for(var entry:batch.entrySet())if(entry.getValue().ready()){
            var car=entry.getValue();var owner=owned(entry.getKey());recordPose(entry.getKey(),car);
            owner.fleetResumeSafe=(!halted||recoveringStartup&&!globalEmergency)&&(!car.envelopeLoaded()||car.intact());
            if(!halted||recoveringStartup&&!globalEmergency)owner.fleetRiders.clear();
            else owner.fleetRiders.removeIf(rider->entity(rider)!=null);
            owner.fleetRiders.addAll(car.snapshotRiders());
        }
    }
    private List<LiftQueueLayout.Point> queueSpots(int floor){return GuidedWalk.queueSpan(level,firstDoor,tower.minX,tower.maxX,Geometry.floorY(baseY,floor),tower.frontZ()+15);}
    private List<UUID> waitingAt(int floor){
        List<UUID> ids=new ArrayList<>();for(Request r:pending.values())if(r.from==floor)ids.add(r.rider);
        for(PhysicalLiftRuntime c:batch.values())for(var t:c.queue.waitingAt(floor))ids.add(t.rider());
        ids.sort(Comparator.comparingLong(id->arrivalOrder.getOrDefault(id,Long.MAX_VALUE)));return ids;
    }
    /** One consistent visual snapshot per tick. Commands still inspect the
     * live queue, while arbitrarily long logical queues avoid sorting it once per rider. */
    private void refreshHallIndexes(){
        hallIndexes.clear();Map<Integer,List<UUID>> byFloor=new HashMap<>();
        for(Request r:pending.values())byFloor.computeIfAbsent(r.from,k->new ArrayList<>()).add(r.rider);
        for(var car:batch.values())for(int f:service)for(var t:car.queue.waitingAt(f))
            byFloor.computeIfAbsent(f,k->new ArrayList<>()).add(t.rider());
        for(List<UUID> ids:byFloor.values()){
            ids.sort(Comparator.comparingLong(id->arrivalOrder.getOrDefault(id,Long.MAX_VALUE)));
            for(int i=0;i<ids.size();i++)hallIndexes.put(ids.get(i),i);
        }
        arrivalOrder.keySet().retainAll(hallIndexes.keySet());
    }
    private int hallIndex(UUID rider,Integer floor){return hallIndexes.getOrDefault(rider,-1);}
    public int waitingCount(int floor){return waitingAt(floor).size();}
    public boolean pendingWaiting(UUID id){return pending.containsKey(id);}
    public boolean waiting(UUID id){return pending.containsKey(id)||batch.values().stream().anyMatch(c->c.waiting(id));}
    public boolean controls(UUID id){return pending.containsKey(id)||batch.values().stream().anyMatch(c->c.controls(id));}
    /** Unlimited logical positions, provided there is at least one safe cell. */
    public int safeQueueCapacity(int floor){return stopActive(floor)&&!queueSpots(floor).isEmpty()?Integer.MAX_VALUE:0;}
    public BlockPos demoEntry(int floor){
        if(!stopActive(floor))return null;var points=queueSpots(floor);if(points.isEmpty())return null;
        return MinecraftWorldView.bp(LiftQueueLayout.foldedSlot(points,waitingCount(floor)).feet());
    }
    public Set<UUID> controlledIds(){Set<UUID> ids=new HashSet<>(pending.keySet());for(var car:batch.values())ids.addAll(car.controlledIds());return ids;}
    public int activeCarCount(){return (int)shaft.cars.stream().filter(c->c.fleetMaterialized).count();}
    public int assignedCarCount(){return batch.size();}
    public int totalWaiting(){return pending.size()+batch.values().stream().mapToInt(c->c.queue.waitingCount()).sum();}
    public int ridingCount(){return batch.values().stream().mapToInt(c->c.queue.riding().size()).sum();}
    public int join(Entity actor,int from,int to){
        if(!ready()||!canServe(from,to,actor instanceof ServerPlayer))throw new IllegalStateException("No configured car serves that journey");
        if(schedule==null&&!allDoorsClosed())throw new IllegalStateException("Close and repair all shaft doors before starting traffic");
        if(controls(actor.getUUID())||actor.level()!=level)throw new IllegalStateException("Already queued or wrong dimension");
        int index=waitingCount(from);
        if(actor instanceof ServerPlayer&&actor.distanceToSqr(firstDoor+.5,Geometry.floorY(baseY,from)+1,tower.frontZ()+14.5)>49)throw new IllegalStateException("Join near the hall button");
        if(safeQueueCapacity(from)==0)throw new IllegalStateException("No safe physical queue row");
        Boolean ai=null;if(actor instanceof Villager v){ai=v.isNoAi();v.setNoAi(true);}
        Request r=new Request(actor.getUUID(),from,to,++sequence,ai,actor instanceof ServerPlayer);pending.put(r.rider,r);arrivalOrder.put(r.rider,r.order);
        if(exitMode&&r.player)for(Request request:dispatchOrder()){
            if(!request.player)break;prioritizePlayer(request);if(pending.containsKey(request.rider))break;
        }
        return index+1;
    }
    private void prioritizePlayer(Request player){
        List<Integer> active=servedFloors();Entity actor=entity(player.rider);if(actor==null)return;
        for(var e:batch.entrySet()){
            var car=e.getValue();if(!eligible(owned(e.getKey()),player.from,player.to,active,true)||!car.motor.acceptsReservedRide(player.from,player.to))continue;
            // Keep all onboard riders and actors crossing the doorway. Only
            // requeue NPCs still safely outside, preserving arrival order.
            for(var ticket:car.queue.waitingAt(player.from).reversed()){
                Entity other=entity(ticket.rider());if(!(other instanceof Villager)||other.getZ()<tower.frontZ()+14.8)continue;
                long order=arrivalOrder.getOrDefault(ticket.rider(),++sequence);
                if(car.cancelWaiting(other)){Boolean ai=((Villager)other).isNoAi();((Villager)other).setNoAi(true);pending.put(ticket.rider(),new Request(ticket.rider(),ticket.from(),ticket.to(),order,ai,false));}
            }
            if(manifestFits(car,player)){car.assign(actor,player.from,player.to,player.originalAi);pending.remove(player.rider);return;}
        }
    }
    private void release(Request r){Entity e=entity(r.rider);if(e!=null&&e.level()==level){if(e instanceof Villager v&&r.originalAi!=null)v.setNoAi(r.originalAi);e.setDeltaMovement(Vec3.ZERO);}arrivalOrder.remove(r.rider);}
    public boolean cancelWaiting(Entity actor){Request r=pending.remove(actor.getUUID());if(r!=null){release(r);return true;}for(var c:batch.values())if(c.cancelWaiting(actor)){arrivalOrder.remove(actor.getUUID());return true;}return false;}
    private void guidePending(){
        Map<Integer,List<LiftQueueLayout.Point>> spots=new HashMap<>();
        for(Request r:List.copyOf(pending.values())){
            Entity e=entity(r.rider);if(e==null||!e.isAlive()||e.level()!=level||!canServe(r.from,r.to,r.player)){pending.remove(r.rider);release(r);if(e instanceof ServerPlayer p)p.sendOverlayMessage(Component.literal("Lift request no longer serviceable"));continue;}
            int i=hallIndex(r.rider,r.from);List<LiftQueueLayout.Point> points=spots.computeIfAbsent(r.from,this::queueSpots);
            if(i<0||points.isEmpty()||Math.abs(e.getY()-(Geometry.floorY(baseY,r.from)+1))>.6)continue;
            var point=LiftQueueLayout.foldedSlot(points,i);var step=LiftPassengerMotion.next(e.getX(),e.getZ(),point.x()+.5,point.z()+.5,.19,LiftPassengerMotion.Route.HALL);
            BlockPos feet=BlockPos.containing(step.x(),point.floorY()+1,step.z());
            boolean moved=hallFree(feet)&&hallFree(feet.above())&&GuidedWalk.supported(level,feet)
                &&GuidedWalk.step(level,e,step.x(),point.floorY()+1,step.z(),.19);
            if(!moved)GuidedWalk.detour(level,e,point.x()+.5,point.floorY()+1,point.z()+.5,tower.minX,tower.maxX,tower.frontZ());
        }
    }
    /** Capacity-aware directional ETA including calls walking towards the hall. */
    public long estimateTicks(int from,int to,int approaching){
        List<Integer> active=servedFloors();long best=Long.MAX_VALUE;int eligible=0,immediate=0;
        int trip=Math.abs(from-to),vertical=shaft.kind==RoomTemplate.Kind.ELEVATOR_EXPRESS?10:24;
        long cycle=360L+2L*trip*vertical;
        for(var c:shaft.cars)if(eligible(c,from,to,active,false)){
            eligible++;PhysicalLiftRuntime r=batch.get(c.id);int pos=r==null?c.currentFloor():r.motor.floor();
            boolean free=r==null||r.motor.acceptsReservedRide(from,to)&&r.queue.riding().size()+r.queue.waitingAt(from).size()<profile.passengerCapacity();
            long cost=100L+Math.abs(pos-from)*vertical;
            if(!free)cost+=cycle/2+Math.abs(pos-from)*8L;else immediate++;
            best=Math.min(best,cost);
        }
        if(eligible==0)return Long.MAX_VALUE/4;
        long queued=Math.max(0,approaching),other=0;boolean up=to>from;
        for(Request r:pending.values())if(r.from==from&&(r.to>r.from)==up)queued++;else other++;
        for(var car:batch.values())for(int f:service)for(var r:car.queue.waitingAt(f)){
            if(r.from()==from&&(r.to()>r.from())==up)queued++;else other++;
        }
        long capacity=(long)eligible*profile.passengerCapacity();
        long load=(queued*cycle+other*cycle/4)/capacity;
        if(immediate==0)load+=cycle/4;
        return best+load+trip*vertical;
    }
    private static boolean fits(List<Request> group,Request candidate,int capacity){
        for(int floor=Math.min(candidate.from,candidate.to);floor<Math.max(candidate.from,candidate.to);floor++){
            int load=1;for(Request r:group)if(Math.min(r.from,r.to)<=floor&&floor<Math.max(r.from,r.to))load++;
            if(load>capacity)return false;
        }
        return true;
    }
    private boolean manifestFits(PhysicalLiftRuntime car,Request r){
        List<Request> assigned=new ArrayList<>();
        for(int floor:service)for(var t:car.queue.waitingAt(floor)){
            if((floor==r.from||floor==r.to)&&(t.to()>t.from())!=(r.to>r.from))return false;
            assigned.add(new Request(t.rider(),t.from(),t.to(),0,null,entity(t.rider()) instanceof ServerPlayer));
        }
        for(var t:car.queue.riding())assigned.add(new Request(t.rider(),t.from(),t.to(),0,null,entity(t.rider()) instanceof ServerPlayer));
        return fits(assigned,r,profile.passengerCapacity());
    }
    private boolean preferDormant(Request r,int distance,List<Integer> active){return shaft.cars.stream().anyMatch(c->!batch.containsKey(c.id)&&eligible(c,r.from,r.to,active,r.player)&&Math.abs(c.currentFloor()-r.from)+shaft.waitingCarResponseFloors<=distance);}
    private void fillReservedRides(){
        List<Integer> active=servedFloors();
        for(Request r:dispatchOrder()){
            if(exitMode&&!r.player&&pending.values().stream().anyMatch(p->p.player))continue;
            var eligible=batch.entrySet().stream().filter(e->eligible(owned(e.getKey()),r.from,r.to,active,r.player)&&e.getValue().motor.acceptsReservedRide(r.from,r.to))
                .sorted(Comparator.comparingInt(e->Math.abs(e.getValue().motor.floor()-r.from))).toList();
            for(var e:eligible){var car=e.getValue();int distance=Math.abs(car.motor.floor()-r.from);
                if((!exitMode||!r.player)&&preferDormant(r,distance,active)||!manifestFits(car,r))continue;
                Entity actor=entity(r.rider);if(actor==null||!actor.isAlive()||actor.level()!=level)break;
                car.assign(actor,r.from,r.to,r.originalAi);pending.remove(r.rider);break;
            }
        }
    }
    /** At a fully committed slot only: insert a late pickup on the same
     * vertical sweep if all other cars can keep their original reservations. */
    private void tryTravelInsertion(){
        if(pending.isEmpty()||schedule==null||insertionCooldown>0)return;
        List<Integer> active=servedFloors();
        for(Request r:dispatchOrder())for(var e:batch.entrySet()){
            if(exitMode&&!r.player&&pending.values().stream().anyMatch(p->p.player))continue;
            var car=e.getValue();if(!car.ready()||!eligible(owned(e.getKey()),r.from,r.to,active,r.player))continue;
            if((!exitMode||!r.player)&&preferDormant(r,Math.abs(car.motor.floor()-r.from),active)||!manifestFits(car,r))continue;
            List<Integer> route=car.motor.previewTravelInsertion(r.from,r.to);if(route.isEmpty())continue;
            Entity actor=entity(r.rider);if(actor==null||!actor.isAlive()||actor.level()!=level)continue;
            insertionCooldown=10;
            FleetTimeline.Schedule changed=FleetTimeline.replaceTravel(schedule,slot-1,e.getKey(),pose(car),route,baseY);
            if(changed==null)return; // old reservations remain intact
            car.motor.installTravelInsertion(r.from,r.to,route);car.assign(actor,r.from,r.to,r.originalAi);pending.remove(r.rider);
            schedule=changed;slot=1;return;
        }
    }
    private record Sweep(List<Request> riders,List<Integer> stops,int home){}
    private Sweep sweep(ElevatorSystem.Car car,Request head,Set<UUID> chosen,List<Integer> active){
        int home=car.config.home(active);boolean up=head.to>head.from;
        SortedSet<Integer> permitted=car.config.stops(active);
        int scanStart=exitMode||car.config.direction==FleetCarConfig.Direction.BOTH?head.from:up?permitted.first():permitted.last();
        List<Request> group=new ArrayList<>();group.add(head);
        for(Request r:dispatchOrder())if(!r.rider.equals(head.rider)&&!chosen.contains(r.rider)&&(up?r.from>=scanStart&&r.to>r.from:r.from<=scanStart&&r.to<r.from)&&eligible(car,r.from,r.to,active,r.player)&&fits(group,r,profile.passengerCapacity()))group.add(r);
        SortedSet<Integer> scan=new TreeSet<>(up?Comparator.<Integer>naturalOrder():Comparator.<Integer>reverseOrder());
        for(Request r:group){scan.add(r.from);scan.add(r.to);}
        List<Integer> stops=new ArrayList<>();
        if(!exitMode&&car.config.direction!=FleetCarConfig.Direction.BOTH&&scanStart!=scan.first())stops.add(scanStart);
        stops.addAll(scan);
        if(!exitMode&&car.config.direction!=FleetCarConfig.Direction.BOTH){int terminal=up?permitted.last():permitted.first();if(terminal!=stops.getLast())stops.add(terminal);}
        return new Sweep(List.copyOf(group),List.copyOf(stops),home);
    }
    private void assignSweep(PhysicalLiftRuntime car,List<Request> group){
        for(Request r:group){Entity actor=entity(r.rider);
            if(actor!=null&&actor.isAlive()&&actor.level()==level)car.assign(actor,r.from,r.to,r.originalAi);else release(r);
            pending.remove(r.rider);
        }
    }
    /** Reuse a just-emptied car without despawning it. No partially committed
     * global slot may be rewritten, and no other car's reservation changes. */
    private void tryDockContinuation(){
        if(schedule==null||insertionCooldown>0)return;
        for(var e:batch.entrySet())if(!Objects.equals(pose(e.getValue()),schedule.at(e.getKey(),slot-1)))return;
        List<Integer> active=servedFloors();
        for(var e:batch.entrySet()){
            var car=e.getValue();UUID id=e.getKey();Integer oldHome=homeByCar.get(id);
            if(!car.ready()||oldHome==null||!car.motor.canRenewAtDock(oldHome)||LiftIronDoorActuator.mode(level,roomLeft,car.motor.pose().y(),tower.frontZ(),shaft.kind)!=LiftIronDoorActuator.Mode.CLOSED)continue;
            var owner=owned(id);Request head=dispatchOrder().stream().filter(r->eligible(owner,r.from,r.to,active,r.player)&&((exitMode&&r.player)||!preferDormant(r,Math.abs(car.motor.floor()-r.from),active))).findFirst().orElse(null);
            if(head==null){
                // A home change during a trip takes effect at the first safe empty dock.
                if(owner.config.stops(active).isEmpty())continue;
                int target=owner.config.home(active);if(target==oldHome)continue;
                List<Integer> route=List.of(target);
                FleetTimeline.Schedule changed=FleetTimeline.replaceTravel(schedule,slot-1,id,pose(car),route,baseY);
                if(changed==null)continue;
                car.motor.installDockContinuation(oldHome,route);homeByCar.put(id,target);schedule=changed;slot=1;return;
            }
            if(exitMode&&!head.player&&pending.values().stream().anyMatch(r->r.player))continue;
            Sweep sweep=sweep(owner,head,Set.of(),active);List<Integer> route=new ArrayList<>(sweep.stops());route.add(sweep.home());
            insertionCooldown=10;
            FleetTimeline.Schedule changed=FleetTimeline.replaceTravel(schedule,slot-1,id,pose(car),route,baseY);if(changed==null)return;
            car.motor.installDockContinuation(oldHome,route);car.motor.setDepartureDelaySeconds(shaft.departureDelaySeconds);assignSweep(car,sweep.riders());homeByCar.put(id,sweep.home());
            schedule=changed;slot=1;return;
        }
    }
    /** Shared-direction pickup sweep, with per-segment capacity reservations. */
    private void dispatch(){
        if(halted||schedule==null&&!allDoorsClosed())return;
        boolean extending=schedule!=null;
        List<Integer> active=servedFloors();List<FleetTimeline.Route> routes=new ArrayList<>();Map<UUID,UUID> previousAtOrigin=new HashMap<>();Map<Integer,UUID> lastAtOrigin=new HashMap<>();
        Set<UUID> usedCars=new HashSet<>(batch.keySet()),chosen=new HashSet<>();Map<UUID,List<Request>> assignments=new LinkedHashMap<>();
        for(Request head:dispatchOrder()){
            if(chosen.contains(head.rider))continue;
            if(exitMode&&!head.player&&pending.values().stream().anyMatch(r->r.player&&!chosen.contains(r.rider)))continue;
            ElevatorSystem.Car car=shaft.cars.stream().filter(c->!usedCars.contains(c.id)&&eligible(c,head.from,head.to,active,head.player))
                .min(Comparator.comparingInt(c->Math.abs(c.currentFloor()-head.from))).orElse(null);
            if(car==null)continue;
            Sweep sweep=sweep(car,head,chosen,active);
            routes.add(new FleetTimeline.Route(car.id,sweep.stops(),car.currentFloor(),sweep.home()));assignments.put(car.id,sweep.riders());usedCars.add(car.id);for(Request r:sweep.riders())chosen.add(r.rider);
            UUID prior=lastAtOrigin.put(head.from,car.id);if(prior!=null)previousAtOrigin.put(car.id,prior);
        }
        // Calls have first claim on idle cars. Other cars may travel empty to
        // changed homes using exactly the same collision reservation as calls.
        for(var car:shaft.cars)if(!usedCars.contains(car.id)&&needsRelocation(car,active)){
            int target=car.config.home(active);
            routes.add(new FleetTimeline.Route(car.id,List.of(target),car.currentFloor(),target));
            assignments.put(car.id,List.of());usedCars.add(car.id);
        }
        if(routes.isEmpty())return;
        FleetTimeline.Schedule planned=extending?FleetTimeline.extend(schedule,slot-1,routes,baseY):FleetTimeline.plan(routes,baseY,previousAtOrigin);
        for(FleetTimeline.Route route:routes){
            UUID id=route.car();homeByCar.put(id,route.home());
            PhysicalLiftRuntime car=new PhysicalLiftRuntime(level,tower,shaft,route.origin(),(from,to)->permittedStep(id,from,to),this::hallIndex);
            car.motor.setDepartureDelaySeconds(shaft.departureDelaySeconds);
            List<Integer> stops=new ArrayList<>(route.stops());stops.add(route.home());car.motor.scheduleRoute(stops);
            batch.put(id,car);
            assignSweep(car,assignments.get(id));
        }
        schedule=planned;slot=1;stallTicks=0;passengerProgress=0;
    }
    private static FleetTimeline.Pose pose(PhysicalLiftRuntime runtime){if(!runtime.ready())return null;var p=runtime.motor.pose();return new FleetTimeline.Pose(p.y(),p.zOffset());}
    private boolean permittedStep(UUID id,GridLiftCabin.Pose from,GridLiftCabin.Pose to){
        if(halted||schedule==null)return false;
        return Objects.equals(schedule.at(id,slot-1),new FleetTimeline.Pose(from.y(),from.zOffset()))&&Objects.equals(schedule.at(id,slot),new FleetTimeline.Pose(to.y(),to.zOffset()));
    }
    private ElevatorSystem.Car owned(UUID id){return shaft.cars.stream().filter(c->c.id.equals(id)).findFirst().orElseThrow();}
    public void tick(MinecraftServer server){
        if(evacuating){tickEmergency(server);return;}
        if(!ready())return;
        if(insertionCooldown>0)insertionCooldown--;
        // Cabin damage is urgent, even during a parked/boarding dwell.
        for(var car:batch.values())if(car.ready()&&car.envelopeLoaded()&&!car.intact()){
            halt(server,"Physical cabin damaged",true);return;
        }
        if(++inspectionTicks%(schedule==null?40:10)==0 || schedule==null&&(!pending.isEmpty()||hasRelocation())&&collectTicks==11){
            Inspection inspection=inspectWorld();
            Set<Integer> newlyBad=new HashSet<>(inspection.badDocks());newlyBad.removeAll(shaft.disabledStops);
            shaft.disabledStops.addAll(inspection.badDocks());
            for(int f:newlyBad)for(ServerPlayer p:server.getPlayerList().getPlayers())if(tower.isMember(p.getUUID()))
                p.sendSystemMessage(Component.literal("[SimBlockTower] "+shaft.kind+" X"+roomLeft+" stop "+f+" disabled: "+inspection.dockReasons().get(f)));
            if(inspection.travelBlocked()||!inspection.damagedFloors().isEmpty()){
                halt(server,"Travel lane or fixed shaft structure damaged: "+inspection.shaftReason(),true);return;
            }
            if(!newlyBad.isEmpty()&&schedule!=null){halt(server,"Dock obstructed at "+newlyBad.stream().sorted().map(f->f+" ("+inspection.dockReasons().get(f)+")").toList(),false);return;}
            if(inspection.unloaded()&&schedule==null)return;
        }
        if(batch.values().stream().anyMatch(c->c.ready()&&c.hasMissingRider(server))){issue="Paused: onboard passenger not loaded; waiting for reconnect";return;}
        if(issue.startsWith("Paused: onboard passenger"))issue="";
        refreshHallIndexes();guidePending();if(schedule!=null){if(!pending.isEmpty()&&inspectionTicks%4==0)fillReservedRides();try{tryDockContinuation();}catch(RuntimeException failure){halt(server,"Fleet continuation rejected: "+failure.getMessage());return;}}
        if(schedule==null){
            if(!pending.isEmpty()&&!allDoorsClosed()){
                for(Request r:pending.values()){release(r);Entity actor=entity(r.rider);if(actor instanceof ServerPlayer p)p.sendOverlayMessage(Component.literal("Lift request cancelled: unsafe shaft door."));}
                pending.clear();collectTicks=0;return;
            }
            // Give same-tick / nearby calls a short batching opportunity.
            if(pending.isEmpty()&&!hasRelocation())collectTicks=0;else if(++collectTicks>=12){
                try{dispatch();}catch(RuntimeException failure){halt(server,"Fleet dispatch rejected: "+failure.getMessage());return;}
                collectTicks=0;
            }
        }
        if(schedule==null)return;
        boolean complete=true;List<UUID> retired=new ArrayList<>();
        for(var entry:batch.entrySet()){
            UUID id=entry.getKey();PhysicalLiftRuntime car=entry.getValue();var before=schedule.at(id,slot-1);var next=schedule.at(id,slot);
            if(car.motor.state()==GridLiftCabin.State.BLOCKED){stranded.addAll(car.strandedRiders());handleMotorFault(server,car);return;}
            if(before==null&&next!=null&&!car.ready()){
                if(car.spawnPlanned()){owned(id).fleetMaterialized=true;recordPose(id,car);}
            }
            if(car.ready()){car.tick(server);recordPose(id,car);}else car.guideDormant(server);
            if(car.motor.state()==GridLiftCabin.State.BLOCKED){stranded.addAll(car.strandedRiders());handleMotorFault(server,car);return;}
            if(before!=null&&next==null&&car.ready()&&car.retirePlanned())clearCheckpoint(owned(id));
            if(before!=null&&next==null&&!car.ready()&&car.motor.routeComplete())retired.add(id);
            if(car.motor.state()==GridLiftCabin.State.BLOCKED){stranded.addAll(car.strandedRiders());handleMotorFault(server,car);return;}
            if(!Objects.equals(pose(car),next))complete=false;
            if(car.ready())recordPose(id,car);
        }
        int progress=batch.values().stream().mapToInt(PhysicalLiftRuntime::passengerProgress).sum();
        if(progress!=passengerProgress){passengerProgress=progress;stallTicks=0;}
        if(complete){stallTicks=0;
            for(UUID id:retired){var car=batch.remove(id);if(car!=null)car.shutdown(server);homeByCar.remove(id);}
            if(++slot>schedule.slots()){for(var car:batch.values())car.shutdown(server);batch.clear();homeByCar.clear();schedule=null;arrivalOrder.keySet().removeIf(id->!pending.containsKey(id));}
            else if(!pending.isEmpty()||hasRelocation()){
                try{tryTravelInsertion();if(batch.size()<shaft.cars.size())dispatch();}catch(RuntimeException failure){halt(server,"Fleet extension rejected: "+failure.getMessage());return;}
            }
        }
        else if(++stallTicks>1200)halt(server,"Physical timetable could not advance; emergency evacuation requested");
    }
    private void clearCheckpoint(ElevatorSystem.Car owner){owner.fleetMaterialized=false;owner.fleetResumeSafe=false;owner.fleetRiders.clear();}
    private void recordPose(UUID id,PhysicalLiftRuntime car){var owner=owned(id);owner.floor=car.motor.floor();owner.fleetDeckY=car.motor.pose().y();owner.fleetZ=car.motor.pose().zOffset();}
    /** A car's exact owned cells are exempt from debris detection. The
     * remaining space is classified as vertical travel or local dock. Also
     * inspect fixed structure, including express non-stopping slices. */
    private Inspection inspectWorld(){
        Set<BlockPos> own=new HashSet<>();for(var car:batch.values())own.addAll(car.ownedSurfaces());
        Set<Integer> bad=new HashSet<>(),damaged=new HashSet<>();boolean travel=false,unloaded=false;
        Map<Integer,String> reasons=new HashMap<>();String shaftReason="";
        for(RunwayCell cell:runwayInspection){
            BlockPos p=cell.pos();if(!loaded(p)){unloaded=true;continue;}
            if(own.contains(p)||level.getBlockState(p).isAir()&&level.getBlockEntity(p)==null&&level.getFluidState(p).isEmpty())continue;
            // Only the superficial weather layer is harmless. Remove it
            // physically before inspecting/moving the cabin, not merely by
            // teaching this scanner to ignore it while the motor still stops.
            if(ShaftWeatherSnow.clearLayer(level,p))continue;
            String why="foreign block/fluid at "+p+" ("+level.getBlockState(p).getBlock()+")";
            if(cell.travel()){travel=true;if(shaftReason.isEmpty())shaftReason=why;}
            else{bad.add(cell.floor());reasons.putIfAbsent(cell.floor(),why);}
        }
        for(FixedCell cell:fixedInspection){
            BlockPos p=cell.pos();if(!loaded(p)){unloaded=true;continue;}
            var state=level.getBlockState(p);var m=cell.expected();
            // Lobby floor can use the mod's custom ground marker; detect
            // actual missing structure without mistaking those cells for air.
            if(state.isAir()||m==RoomTemplate.Material.WALL&&!state.is(net.minecraft.world.level.block.Blocks.STONE_BRICKS)
                ||m==RoomTemplate.Material.CEILING&&!state.is(net.minecraft.world.level.block.Blocks.QUARTZ_BLOCK)){
                damaged.add(cell.floor());if(shaftReason.isEmpty())shaftReason="fixed "+m+" at "+p+" ("+state.getBlock()+")";
            }
        }
        for(int floor:service){
            int y=Geometry.floorY(baseY,floor);
            {
                var mode=LiftIronDoorActuator.mode(level,roomLeft,y,tower.frontZ(),shaft.kind);
                boolean liveOpen=batch.values().stream().anyMatch(c->c.doorOpenAt(new Geometry.Pos(firstDoor,y+1,tower.frontZ()+13)));
                if(mode==LiftIronDoorActuator.Mode.UNLOADED)unloaded=true;
                else if(mode!=LiftIronDoorActuator.Mode.CLOSED&&!(mode==LiftIronDoorActuator.Mode.OPEN&&liveOpen)){
                    if(!(mode==LiftIronDoorActuator.Mode.OPEN&&shaft.disabledStops.contains(floor)&&schedule==null&&!evacuating)){
                        bad.add(floor);reasons.putIfAbsent(floor,"door "+mode+" at "+new BlockPos(firstDoor,y+1,tower.frontZ()+13));
                    }
                }
                if(!hallSafe(floor)){
                    boolean aboveLoaded=true;for(int x=firstDoor;x<firstDoor+profile.movingFloorWidth();x++)for(int z=14;z<=15;z++)for(int dy=0;dy<=2;dy++)aboveLoaded&=loaded(new BlockPos(x,y+dy,tower.frontZ()+z));
                    if(aboveLoaded){bad.add(floor);reasons.putIfAbsent(floor,hallIssue(floor));}else unloaded=true;
                }
            }
        }
        return new Inspection(bad,damaged,travel,unloaded,Map.copyOf(reasons),shaftReason);
    }
    private boolean hallSafe(int floor){return hallIssue(floor)==null;}
    private String hallIssue(int floor){int y=Geometry.floorY(baseY,floor);
        for(int x=firstDoor;x<firstDoor+profile.movingFloorWidth();x++)for(int z=14;z<=15;z++){
            BlockPos p=new BlockPos(x,y,tower.frontZ()+z);
            if(!loaded(p))return "unloaded corridor at "+p;
            if(level.getBlockState(p).isAir())return "missing corridor floor at "+p;
            for(int dy=1;dy<=2;dy++){BlockPos at=p.above(dy);if(!hallFree(at))return "blocked corridor at "+at+" ("+level.getBlockState(at).getBlock()+")";}
        }return null;
    }
    private void tickEmergency(MinecraftServer server){
        // A fault can happen during evacuation too. Release newly damaged
        // occupants immediately, independently of the rescue movement cadence.
        for(var e:batch.entrySet()){var c=e.getValue();if(c.evacuating()&&c.envelopeLoaded()&&!c.intact())c.releaseEmergency(server,"Cabin damaged during evacuation; controls returned.");}
        if(recoveringStartup&&(batch.values().stream().anyMatch(c->c.evacuating()&&c.hasMissingRider(server))||runwayInspection.stream().anyMatch(c->!loaded(c.pos()))))return;
        if(++rescueTicks%GridLiftCabin.STEP_TICKS!=0)return;
        Inspection inspection=inspectWorld();globalEmergency|=inspection.travelBlocked()||!inspection.damagedFloors().isEmpty();shaft.disabledStops.addAll(inspection.badDocks());
        Set<Integer> safe=new TreeSet<>(service);safe.removeAll(inspection.damagedFloors());safe.removeAll(inspection.badDocks());
        // A dock with a normally disabled stop is still a possible emergency
        // exit when its actual door, floor, hall and body clearance are sound.
        if(recoveringStartup){Set<Integer> active=new TreeSet<>(safe);active.removeAll(shaft.disabledStops);if(!active.isEmpty())safe=active;}
        boolean progress=false,waiting=false;
        for(var e:batch.entrySet()){
            var c=e.getValue();if(!c.evacuating())continue;
            var outcome=c.rescueTick(server,safe,inspection.damagedFloors());
            progress|=outcome==PhysicalLiftRuntime.Rescue.PROGRESS||outcome==PhysicalLiftRuntime.Rescue.RETIRED;
            waiting|=c.evacuating();
            var owner=owned(e.getKey());if(c.ready())recordPose(e.getKey(),c);else{owner.floor=c.motor.floor();owner.fleetDeckY=c.motor.pose().y();owner.fleetZ=c.motor.pose().zOffset();clearCheckpoint(owner);}
        }
        if(progress)rescueIdle=0;else rescueIdle++;
        // Other cars may temporarily obstruct a path; give them a chance to
        // retire. If no progress is possible, relinquish all controls rather
        // than dragging a person through damaged or unloaded blocks.
        int maxRescueTicks=Math.max(1600,(service.last()-service.first()+1)*Geometry.FLOOR_PITCH*GridLiftCabin.STEP_TICKS*2+800);
        if(waiting&&rescueIdle<30&&rescueTicks<maxRescueTicks)return;
        if(waiting)for(var c:batch.values())if(c.evacuating())c.releaseEmergency(server,"No verified evacuation path. Controls returned; manual rescue required.");
        for(var c:batch.values()){stranded.addAll(c.strandedRiders());emergencySurvivors.addAll(c.emergencySurvivors());}
        evacuating=false;recoveringStartup=false;homeByCar.clear();schedule=null;arrivalOrder.clear();
        boolean wreck=shaft.cars.stream().anyMatch(c->c.fleetMaterialized);
        if(!wreck&&!globalEmergency){batch.clear();halted=false;shaft.cars.forEach(c->c.phase=ElevatorSystem.Phase.IDLE);issue="";}
        else{halted=true;shaft.cars.forEach(c->{c.fleetResumeSafe=false;c.phase=ElevatorSystem.Phase.OUT_OF_SERVICE;});issue=wreck?"Emergency stopped: physical cabin requires inspection/recovery":"Emergency evacuation completed; repair shaft before restarting";}
    }
    /** Inspection and service work are independent of permission to drive. */
    public boolean hasStoppedWrecks(){return manualRescueAllowed()&&shaft.cars.stream().anyMatch(c->c.fleetMaterialized);}
    public boolean repairAccessSafe(){return manualRescueAllowed()&&!hasStoppedWrecks()||maintenanceAccessSafe()&&!hasRiders()&&shaft.cars.stream().noneMatch(c->c.fleetMaterialized);}
    private String wreckIssue(ElevatorSystem.Car car){
        for(UUID rider:car.fleetRiders)if(entity(rider)==null)return "Saved rider not loaded; cannot remove cabin safely: "+rider;
        int y=car.fleetDeckY,z=car.fleetZ;
        if(y<Geometry.floorY(baseY,service.first())||y>Geometry.floorY(baseY,service.last())||z<0||z>profile.dockOffset())return "Invalid saved wreck position; inspect the reported coordinates";
        for(int x=firstDoor;x<firstDoor+profile.movingFloorWidth();x++)for(int dz=0;dz<profile.depth();dz++)for(int dy=0;dy<profile.height();dy++){
            BlockPos p=new BlockPos(x,y+dy,tower.frontZ()+1+z+dz);
            if(!loaded(p))return "Wreck chunk not loaded at "+p;
        }
        // Include the roof top: removing a deck from under a person standing
        // on the wreck is just as unsafe as deleting it around a passenger.
        AABB hull=new AABB(firstDoor,y,tower.frontZ()+1+z,firstDoor+profile.movingFloorWidth(),y+profile.height()+1,tower.frontZ()+1+z+profile.depth());
        if(!level.getEntitiesOfClass(Entity.class,hull,Entity::isAlive).isEmpty())return "Wreck occupied at deck Y "+y+", Z "+(tower.frontZ()+1+z)+"; rescue or move occupants away first";
        return null;
    }
    /** Explicit salvage: only the expected parts at the persisted cabin pose
     * are removed. Foreign debris, fluid, block entities and fixed shaft
     * structure are left for ordinary inspection/repair. All cars are
     * preflighted before the first write; no rider is moved or despawned. */
    public int removeStoppedWrecks(MinecraftServer server){
        if(!manualRescueAllowed())throw new IllegalStateException("Wait for emergency evacuation to finish before removing wrecks");
        LinkedHashMap<BlockPos,BlockState> remove=new LinkedHashMap<>();
        for(var car:shaft.cars)if(car.fleetMaterialized){
            String problem=wreckIssue(car);if(problem!=null)throw new IllegalStateException(problem);
            for(var e:PhysicalCabinEnvelope.shape(profile,car.fleetZ).entrySet()){
                var cell=e.getKey();BlockPos p=new BlockPos(firstDoor+cell.dx(),car.fleetDeckY+cell.dy(),tower.frontZ()+1+car.fleetZ+cell.dz());
                BlockState expected=switch(e.getValue()){
                    case FLOOR -> Blocks.SMOOTH_STONE.defaultBlockState();
                    case ROOF -> Blocks.QUARTZ_BLOCK.defaultBlockState();
                    case GLASS -> Blocks.GLASS.defaultBlockState();
                };
                if(!loaded(p))throw new IllegalStateException("Wreck chunk not loaded at "+p);
                if(level.getBlockEntity(p)==null&&level.getFluidState(p).isEmpty()&&level.getBlockState(p).equals(expected))remove.put(p,expected);
            }
        }
        List<BlockPos> written=new ArrayList<>();
        try{
            for(var e:remove.entrySet()){
                if(!level.getBlockState(e.getKey()).equals(e.getValue()))throw new IllegalStateException("Wreck changed at "+e.getKey());
                if(!level.setBlock(e.getKey(),Blocks.AIR.defaultBlockState(),3))throw new IllegalStateException("Cannot remove wreck block at "+e.getKey());
                written.add(e.getKey());
            }
            for(BlockPos p:written)if(!free(p))throw new IllegalStateException("Wreck removal readback failed at "+p);
        }catch(RuntimeException failure){
            Collections.reverse(written);for(BlockPos p:written)level.setBlock(p,remove.get(p),3);throw failure;
        }
        for(var car:batch.values())car.shutdown(server);
        emergencySurvivors.addAll(stranded);stranded.clear();batch.clear();homeByCar.clear();arrivalOrder.clear();schedule=null;
        for(var car:shaft.cars)if(car.fleetMaterialized){
            clearCheckpoint(car);
            // Damaged physical hull has been dismantled; keep owned ID and
            // config, recommission only at a real built dock near its last pose.
            car.floor=service.stream().min(Comparator.comparingInt(f->Math.abs(Geometry.floorY(baseY,f)-car.fleetDeckY))).orElseThrow();
        }
        ready=false;halted=true;issue="Stopped wrecks cleared. Repair shaft and close maintenance doors, then recover.";
        return written.size();
    }
    /** Compatibility check for an already manually emptied hull. */
    public boolean canRecoverStopped(){
        if(!manualRescueAllowed())return false;
        for(var c:shaft.cars)if(c.fleetMaterialized){
            if(wreckIssue(c)!=null)return false;
            for(int x=firstDoor;x<firstDoor+profile.movingFloorWidth();x++)for(int dz=0;dz<profile.depth();dz++)for(int dy=0;dy<profile.height();dy++)
                if(!free(new BlockPos(x,c.fleetDeckY+dy,tower.frontZ()+1+c.fleetZ+dz)))return false;
        }
        return true;
    }
    public boolean recoverStopped(MinecraftServer server){
        if(!manualRescueAllowed())throw new IllegalStateException("Wait for emergency evacuation to finish");
        if(!allDoorsClosed())throw new IllegalStateException("Close and repair all maintenance doors before recovering. Use Remove empty wrecks to clear cabin blocks first.");
        removeStoppedWrecks(server);
        Inspection inspection=inspectWorld();
        if(inspection.unloaded()||inspection.travelBlocked()||!inspection.damagedFloors().isEmpty()||!inspection.badDocks().isEmpty()){
            shaft.disabledStops.addAll(inspection.badDocks());
            issue=inspection.unloaded()?"Shaft has unloaded chunks":!inspection.shaftReason().isEmpty()?inspection.shaftReason():"Blocked dock: "+inspection.dockReasons();
            return false;
        }
        halted=false;shaft.cars.forEach(c->c.phase=ElevatorSystem.Phase.IDLE);
        if(initialize())return true;
        halted=true;shaft.cars.forEach(c->c.phase=ElevatorSystem.Phase.OUT_OF_SERVICE);return false;
    }
    public boolean disableStop(int floor,MinecraftServer server){
        if(!maintenanceAccessSafe())throw new IllegalStateException("Wait for active cars or evacuation before maintenance");
        if(!serves(floor))throw new IllegalArgumentException("No built stop");boolean changed=shaft.disabledStops.add(floor);
        for(Request r:List.copyOf(pending.values()))if(r.from==floor||r.to==floor){pending.remove(r.rider);release(r);}return changed;
    }
    public boolean canEnableStop(int floor){
        if(!serves(floor)||halted||!maintenanceSafe()||LiftIronDoorActuator.mode(level,roomLeft,Geometry.floorY(baseY,floor),tower.frontZ(),shaft.kind)!=LiftIronDoorActuator.Mode.CLOSED)return false;
        Inspection i=inspectWorld();return !i.unloaded()&&!i.badDocks().contains(floor)&&i.damagedFloors().isEmpty()&&!i.travelBlocked();
    }
    public boolean enableStop(int floor){if(!canEnableStop(floor))throw new IllegalStateException("Repair and clear the stop before enabling it");return shaft.disabledStops.remove(floor);}
    public boolean mayOpenMaintenanceDoor(int floor){return maintenanceAccessSafe()&&shaft.disabledStops.contains(floor);}
    public List<String> stoppedCarReport(){
        List<String> report=new ArrayList<>();report.add(issue());
        for(int i=0;i<shaft.cars.size();i++){var car=shaft.cars.get(i);
            if(car.fleetMaterialized)report.add("Car "+(i+1)+": stopped at X "+firstDoor+", deck Y "+car.fleetDeckY+", Z "+(tower.frontZ()+1+car.fleetZ)+"; inspect hull and rescue occupants.");
        }
        for(var car:shaft.cars)if(car.fleetMaterialized){String problem=wreckIssue(car);if(problem!=null)report.add(problem);}
        Inspection i=inspectWorld();if(!i.shaftReason().isEmpty())report.add(i.shaftReason());
        for(var e:i.dockReasons().entrySet())report.add("Floor "+e.getKey()+": "+e.getValue());
        report.add(hasStoppedWrecks()?"Rescue occupants, then Remove empty wrecks. Repair damaged floors, close doors, then Recover stopped cars.":"Repair damaged floors, clear debris, close doors and Recover stopped cars.");
        return List.copyOf(report);
    }
    public void passengerDied(UUID id){pending.remove(id);arrivalOrder.remove(id);stranded.remove(id);emergencySurvivors.remove(id);for(var car:batch.values())car.passengerDied(id);for(var owner:shaft.cars)owner.fleetRiders.remove(id);}
    public void shutdown(MinecraftServer server){for(Request r:pending.values())release(r);pending.clear();for(var c:batch.values())c.shutdown(server);}
    public Set<UUID> abandon(MinecraftServer server){Set<UUID> ids=new HashSet<>(pending.keySet());for(var c:batch.values())ids.addAll(c.abandon(server));ids.addAll(stranded);ids.addAll(emergencySurvivors);shutdown(server);ready=false;halted=true;return ids;}
    private void handleMotorFault(MinecraftServer server,PhysicalLiftRuntime car){
        Inspection i=inspectWorld();shaft.disabledStops.addAll(i.badDocks());
        boolean local=car.ready()&&car.intact()&&!i.unloaded()&&!i.travelBlocked()&&i.damagedFloors().isEmpty()&&!i.badDocks().isEmpty();
        halt(server,car.issue(),!local);
    }
    private void halt(MinecraftServer server,String message){halt(server,message,true);}
    private void halt(MinecraftServer server,String message,boolean global){
        if(evacuating)return;checkpoint();halted=true;issue=message;globalEmergency=global;
        shaft.cars.forEach(c->{c.phase=ElevatorSystem.Phase.OUT_OF_SERVICE;c.fleetResumeSafe=false;});
        for(Request r:pending.values())release(r);pending.clear();
        for(var c:batch.values()){c.beginEmergency(server,message);stranded.addAll(c.strandedRiders());emergencySurvivors.addAll(c.emergencySurvivors());}
        evacuating=batch.values().stream().anyMatch(PhysicalLiftRuntime::evacuating);rescueTicks=rescueIdle=0;
        if(!evacuating){schedule=null;homeByCar.clear();
            if(!global&&shaft.cars.stream().noneMatch(c->c.fleetMaterialized)){
                batch.clear();halted=false;shaft.cars.forEach(c->c.phase=ElevatorSystem.Phase.IDLE);
            }
        }
        for(ServerPlayer p:server.getPlayerList().getPlayers())if(tower.isMember(p.getUUID()))p.sendSystemMessage(Component.literal("[SimBlockTower] Fleet emergency stop: "+message));
    }
}
