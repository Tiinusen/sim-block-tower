package com.simblocktower.core;

import java.util.*;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.RoomTemplate.Kind;

/** Pure geometric rules, reused by both the Minecraft menu and server-side
 * construction. Never charge coins or mutate terrain while choosing a shaft. */
public final class LiftConstruction {
    private LiftConstruction(){}
    public static final int MAX_PER_SERVICE_FLOOR=2, MAX_CARS=8;
    /** Per-type shaft budgets. Existing registered shafts may always be
     * repaired/extended, even when a previous version allowed a larger count. */
    public static int shaftLimit(Kind kind){return switch(kind){
        case ELEVATOR_SERVICE -> 16;
        case ELEVATOR_STANDARD,ELEVATOR_EXPRESS -> 8;
        default -> 0;
    };}
    public static boolean shaftSlotAvailable(Tower t,Kind kind,int left){
        if(!kind.fleetElevator())return true;
        int anchor=anchor(kind,left);
        if(t.shafts.values().stream().anyMatch(s->s.kind==kind&&s.anchorX==anchor))return true;
        return t.shafts.values().stream().filter(s->s.kind==kind).count()<shaftLimit(kind);
    }
    public static String shaftLimitMessage(Kind kind){
        return "Maximum "+shaftLimit(kind)+" "+kind.name().replace("ELEVATOR_", "")+" elevator shafts per tower";
    }
    /** Historical abstract transport model; keep old saves compatible. */
    public static int maxCars(int serviceFloorCount){
        if(serviceFloorCount<0)throw new IllegalArgumentException("floors");
        return Math.min(MAX_CARS,Math.multiplyExact(MAX_PER_SERVICE_FLOOR,serviceFloorCount));
    }
    /** Physical fleet budget. Regular shafts count commissioned landings;
     * Express counts the continuous physical span between commissioned landings.
     * Maintenance does not confiscate cars; an unbuilt endpoint grants no capacity. */
    public static int fleetMaxCars(Kind kind,int commissionedStops,int physicalFloors){
        if(commissionedStops<0||physicalFloors<commissionedStops)throw new IllegalArgumentException("floors");
        if(commissionedStops==0)return 0;
        return Math.min(MAX_CARS,kind==Kind.ELEVATOR_EXPRESS?physicalFloors:commissionedStops);
    }
    public static int fleetMaxCars(Tower tower,ElevatorSystem.Shaft shaft){
        SortedSet<Integer> built=builtFloors(tower,shaft);
        return fleetMaxCars(shaft.kind,built.size(),built.isEmpty()?0:built.last()-built.first()+1);
    }
    /** Initial placement of a NEW owned cabin is at a commissioned, enabled
     * landing. Shaft.minFloor is a registration bound, not a parking location. */
    public static ElevatorSystem.Car purchaseFleetCar(Tower tower,ElevatorSystem.Shaft shaft){
        if(!shaft.kind.fleetElevator())throw new IllegalArgumentException("Not a physical fleet");
        return purchaseFleetCar(tower,shaft,serviceFloors(tower,shaft));
    }
    public static ElevatorSystem.Car purchaseFleetCar(Tower tower,ElevatorSystem.Shaft shaft,Collection<Integer> verifiedStops){
        if(!shaft.kind.fleetElevator())throw new IllegalArgumentException("Not a physical fleet");
        var active=new TreeSet<>(verifiedStops);active.retainAll(builtFloors(tower,shaft));active.removeAll(shaft.disabledStops);
        if(active.isEmpty())throw new IllegalStateException("Build at least one enabled lift floor before buying a cabin");
        if(shaft.cars.size()>=fleetMaxCars(tower,shaft))throw new IllegalStateException("Owned cabin limit reached");
        int initial=active.first();
        var car=shaft.addCarAt(initial);car.config.home=initial;return car;
    }
    /** R7.38/39 purchases could give never-materialized upper-shaft cars a
     * phantom origin at minFloor (usually LOB). Correct ONLY that initial
     * registration error. Real parked/disabled landings, wrecks, manifests and
     * cars with evidence of physical motion are never moved by this repair. */
    public static int repairUnplacedFleetCars(Tower tower,ElevatorSystem.Shaft shaft){
        if(!shaft.kind.fleetElevator())return 0;
        return repairUnplacedFleetCars(tower,shaft,serviceFloors(tower,shaft));
    }
    public static int repairUnplacedFleetCars(Tower tower,ElevatorSystem.Shaft shaft,Collection<Integer> verifiedStops){
        if(!shaft.kind.fleetElevator())return 0;
        var built=builtFloors(tower,shaft);var active=new TreeSet<>(verifiedStops);active.retainAll(built);active.removeAll(shaft.disabledStops);
        if(active.isEmpty())return 0;
        int repaired=0;
        for(var car:shaft.cars){
            int f=car.currentFloor();
            if(car.floor!=f||built.contains(f)||(f!=shaft.minFloor&&f!=0)
                ||car.fleetMaterialized||car.fleetDeckY!=0||car.fleetZ!=0||!car.parked()||car.target!=null
                ||shaft.trips.values().stream().anyMatch(t->car.id.equals(t.carId)))continue;
            car.floor=active.first();repaired++;
        }
        return repaired;
    }
    public static int anchor(Kind kind,int left){
        return Math.addExact(left,Math.max(1,kind.width/2-1));
    }
    /** Number of truly operational elevator rooms, not the tower's maximum height.
     * A single shaft's stops remain available only on built and active floors. */
    public static SortedSet<Integer> serviceFloors(Tower t,ElevatorSystem.Shaft shaft){
        SortedSet<Integer> floors=builtFloors(t,shaft);
        floors.removeAll(shaft.disabledStops);
        floors.removeIf(f->!LiftStopRules.permitted(shaft.kind,f));
        floors.removeIf(floor->t.rooms.values().stream().noneMatch(r->r.floor==floor
            &&r.kind==shaft.kind&&r.status==Status.ACTIVE
            &&anchor(r.kind,r.leftX)==shaft.anchorX));
        return floors;
    }
    /** Purchased, structurally complete stations remain present when disabled.
     * This list controls shaft geometry and physical runtime bounds, NOT calls.
     */
    public static SortedSet<Integer> builtFloors(Tower t,ElevatorSystem.Shaft shaft){
        SortedSet<Integer> floors=new TreeSet<>();
        for(Room r:t.rooms.values())if(r.kind.isElevator()
            &&(r.status==Status.ACTIVE||(r.kind.physicalElevator()&&r.everActive))
            &&r.kind==shaft.kind && anchor(r.kind,r.leftX)==shaft.anchorX
            &&r.floor>=shaft.minFloor&&r.floor<=shaft.maxFloor&&LiftStopRules.permitted(shaft.kind,r.floor))floors.add(r.floor);
        return floors;
    }
    /** Exact 2 x 2 shaft opening from the elevator blueprint. Its lower and
     * upper slabs may be removed ONLY where a neighboring built lift is served.
     * Terminal ends stay capped by their existing shell floor/ceiling instead.
     */
    public static boolean hatch(Tower t,Room room,com.simblocktower.core.Geometry.Pos at){
        if(!room.kind.isElevator()||room.kind.legacyDoubleElevator())return false;
        int y0=t.core.y()+room.floor*Geometry.FLOOR_PITCH;
        if(room.kind.physicalElevator()){
            return (at.y()==y0||at.y()==y0+4)
                &&at.x()>=room.leftX+1&&at.x()<=room.leftX+LiftCabinProfile.of(room.kind).movingFloorWidth()
                &&at.z()>=t.frontZ()+GridLiftCabin.TRAVEL_Z
                &&at.z()<=t.frontZ()+12;
        }
        return (at.y()==y0||at.y()==y0+4)
            &&t.plan(room).get(at)==RoomTemplate.Material.FREE
            &&(at.z()==t.frontZ()+6||at.z()==t.frontZ()+7);
    }
    /** All floors that actually own a room in the same shaft. Room reservations
     * do not bridge a shaft or permit destructive changes to another floor.
     */
    public static boolean linkedNeighbor(Tower t,Room room,boolean upper){
        int target=room.floor+(upper?1:-1);
        return t.rooms.values().stream().anyMatch(other->other.floor==target
            &&other.kind==room.kind &&other.leftX==room.leftX
            &&(other.everActive||other.status==Status.ACTIVE||other.status==Status.PARTIAL));
    }
    /** Is a shared shell slab intentionally absent at a *connected* hatch?
     * Used for Shell Block floor/roof quotes as well as shell inspection.
     */
    public static boolean connectedHatch(Tower t,com.simblocktower.core.Geometry.Pos at){
        for(Room room:t.rooms.values()){
            if(!hatch(t,room,at))continue;
            int y0=t.core.y()+room.floor*Geometry.FLOOR_PITCH;
            if(linkedNeighbor(t,room,at.y()==y0+4))return true;
        }
        return false;
    }
    /** Approved lift hatch, 2 Z cells, no adjacent rooms or floors touched. */
    public static boolean approvedShaftOpening(Tower t,com.simblocktower.core.Geometry.Pos p,
                                                RoomTemplate.Material required,
                                                RoomTemplate.Material found){
        if(found!=RoomTemplate.Material.AIR||
            (required!=RoomTemplate.Material.FLOOR&&required!=RoomTemplate.Material.CEILING))return false;
        if(connectedHatch(t,p))return true;
        // A physical cabin must be able to occupy its bottom-floor slab even
        // at the low terminal. This exception is ONLY inside commissioned
        // physical rooms, never a generic right to remove shell floors.
        for(Room room:t.rooms.values())if(room.kind.physicalElevator()
            &&(room.everActive||room.status==Status.ACTIVE||room.status==Status.PARTIAL)
            &&hatch(t,room,p))return true;
        return false;
    }
    /** A physical car is recognized only as a COMPLETE 4x2 deck and roof
     * separated by four blocks (three free standing levels), not as an arbitrary smooth-stone obstacle.
     * Used when a routine room validation happens to run while the car is in
     * that floor's reserved motion lane. This prevents false INVALID states.
     */
    public static boolean recognizedMovingSurface(Tower t,Room room,
                com.simblocktower.core.Geometry.Pos p,RoomTemplate.Material found,WorldView w){
        if(!room.kind.physicalElevator()
            ||(found!=RoomTemplate.Material.FLOOR&&found!=RoomTemplate.Material.CEILING)
            ||p.x()<room.leftX+1||p.x()>room.leftX+LiftCabinProfile.of(room.kind).movingFloorWidth()
            ||p.z()<t.frontZ()+GridLiftCabin.TRAVEL_Z
            ||p.z()>t.frontZ()+12)return false;
        int deckY=p.y()-(found==RoomTemplate.Material.CEILING?GridLiftCabin.ROOF_DY:0);
        int low=t.core.y()+room.floor*Geometry.FLOOR_PITCH-4;
        int high=low+Geometry.FLOOR_PITCH*3;
        if(deckY<low||deckY>high)return false;
        LiftCabinProfile profile=LiftCabinProfile.of(room.kind);
        for(int offset=0;offset<=profile.dockOffset();offset++){
            int z=t.frontZ()+GridLiftCabin.TRAVEL_Z+offset;
            if(p.z()<z||p.z()>=z+profile.depth())continue;
            boolean all=true;
            for(int dx=1;dx<=profile.movingFloorWidth()&&all;dx++)for(int dz=0;dz<profile.depth();dz++){
                if(w.read(new com.simblocktower.core.Geometry.Pos(room.leftX+dx,deckY,z+dz))
                    !=RoomTemplate.Material.FLOOR
                    ||w.read(new com.simblocktower.core.Geometry.Pos(room.leftX+dx,deckY+GridLiftCabin.ROOF_DY,z+dz))
                    !=RoomTemplate.Material.CEILING){all=false;break;}
            }
            if(all)return true;
        }
        return false;
    }
    public static boolean canServe(Tower tower,ElevatorSystem.Shaft shaft,int floor){
        return serviceFloors(tower,shaft).contains(floor);
    }
    /** Snap to the same single-shaft X axis whenever an existing elevator
     * of the same type is directly adjacent and its span is available. */
    public static Optional<PlacementSearch.Plan> aligned(Universe world,Tower tower,Kind kind,
                                                          int floor,int markerX){
        if(!kind.isElevator()||kind.legacyDoubleElevator())return Optional.empty();
        // In earlier builds the NEAREST commissioned lift on an adjacent
        // floor won even hundreds of blocks away. Only a physically overlapping
        // current marker or its actual provisional projection may snap.
        return tower.rooms.values().stream()
            .filter(r->r.kind==kind&&r.status==Status.ACTIVE&&Math.abs(r.floor-floor)==1)
            .filter(r->LiftRoomContext.markerOrProjectionOverlaps(tower,kind,markerX,r.leftX))
            .sorted(Comparator.<Room>comparingInt(r->Math.abs(anchor(kind,r.leftX)-markerX))
                .thenComparingInt(r->r.floor).thenComparingInt(r->r.leftX))
            .map(r->PlacementSearch.inspect(world,tower,kind,floor,r.leftX,1))
            .filter(PlacementSearch.Plan::possible).findFirst();
    }
    /** A new physical lift stop is supported by the ACTUAL commissioned lift
     * directly below, even when that landing has not been shell-certified.
     * Never grant the same exception to ordinary rooms or to unconnected X.
     */
    public static boolean supportedByLift(Tower tower,Kind kind,int floor,int left){
        if(!kind.physicalElevator()||floor<Geometry.MIN_BASEMENT_FLOOR)return false;
        int neighbor=floor==Geometry.MIN_BASEMENT_FLOOR?0:floor-1;
        return tower.rooms.values().stream().anyMatch(r->r.kind==kind
            &&r.floor==neighbor &&r.leftX==left &&r.status==Status.ACTIVE);
    }
    /** A linked batch may supply the supporting lift at the same time.
     * PlacementSearch deliberately rejects an unbuilt upper floor when no
     * supporting shell or previously ACTIVE lift exists. Only this narrow
     * NO_SUPPORT case can be promoted during a single atomic physical-lift
     * purchase; all ownership, collision and land checks already happened.
     */
    public static boolean plannedBatchSupport(PlacementSearch.Plan candidate, Set<Integer> purchasedStops) {
        return candidate.kind().physicalElevator()
            && candidate.floor()>0 && candidate.extraColumns()==0
            && purchasedStops.contains(candidate.floor()-1)
            && candidate.verdict()==PlacementSearch.Verdict.NO_SUPPORT
            && candidate.reason().startsWith("Supporting floor shell missing at X=");
    }
    /** Strict all-or-nothing 1- or 2-floor construction target. */
    public static List<Integer> selectedFloors(int atFloor,int delta,int maxFloors){
        if(delta<-1||delta>1||atFloor<Geometry.MIN_BASEMENT_FLOOR||atFloor>=maxFloors)throw new IllegalArgumentException("floor selector");
        if(delta==0)return List.of(atFloor);
        int other=atFloor+delta;
        if(other<Geometry.MIN_BASEMENT_FLOOR||other>=maxFloors)throw new IllegalArgumentException("Selected neighboring floor does not exist");
        return List.of(atFloor,other);
    }
}
