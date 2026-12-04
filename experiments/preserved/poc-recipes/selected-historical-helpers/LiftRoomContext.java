package com.simblocktower.core;

import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.RoomTemplate.Kind;
import java.util.*;

/** Pure read-only placement and ownership policy for the Physical Elevator.
 * A marker in an owned shaft's X span ALWAYS addresses that shaft, even when
 * the corresponding floor is damaged, unbuilt or temporarily disabled.
 */
public final class LiftRoomContext {
    private LiftRoomContext(){}
    /** A marker itself OR the room footprint preview anchored to its X
     * coordinate must actually overlap the shaft's reserved X columns.
     * Mere same-tower proximity is not a valid snap. The current side of the
     * core determines the provisional outward-building direction.
     */
    public static boolean markerOrProjectionOverlaps(Tower tower,Kind kind,
                                                      int markerX,int roomLeft){
        int right=roomLeft+kind.width-1;
        if(markerX>=roomLeft&&markerX<=right)return true;
        int proposedLeft=markerX>=tower.core.x()?markerX:markerX-kind.width+1;
        int proposedRight=proposedLeft+kind.width-1;
        return proposedLeft<=right && proposedRight>=roomLeft;
    }
    /** A marker reservation is NOT a purchased station. Builder.validate may
     * set an unpaid blueprint to PARTIAL when neighboring Shell blocks happen
     * to match its material plan. Such a room must still offer Build, never
     * Repair, and must not claim a future shaft's X positions. A genuinely
     * commissioned floor remains owned after later damage via everActive. */
    public static boolean established(Room room){
        return room.everActive||room.status==Status.ACTIVE;
    }
    public static Optional<Room> sameFloor(Tower t,int floor,int x){
        return t.rooms.values().stream().filter(r->r.kind.physicalElevator()
            &&r.floor==floor&&x>=r.leftX&&x<=r.rightX()&&established(r))
            .sorted(Comparator.comparingInt(r->r.leftX)).findFirst();
    }
    public static Optional<Room> reference(Tower t,int floor,int x){
        Optional<Room> current=sameFloor(t,floor,x);
        if(current.isPresent())return current;
        return t.rooms.values().stream().filter(r->r.kind.physicalElevator()
            &&x>=r.leftX&&x<=r.rightX()&&established(r))
            .sorted(Comparator.comparingInt((Room r)->Math.abs(r.floor-floor))
                .thenComparingInt(r->r.leftX)).findFirst();
    }
    public static Optional<ElevatorSystem.Shaft> shaft(Tower t,int floor,int x){
        Optional<Room> anchor=reference(t,floor,x);
        if(anchor.isEmpty())return Optional.empty();
        int at=LiftConstruction.anchor(anchor.get().kind,anchor.get().leftX);
        return t.shafts.values().stream().filter(s->s.kind==anchor.get().kind
            &&s.anchorX==at).findFirst();
    }
    /** A paid/constructed room reserves its X columns at the given floor.
     * A live shaft's continuous travel channel also reserves intermediate
     * floors between the lowest and highest bought/constructed stations.
     */
    public static boolean overlapsStructure(Tower t,int floor,int x){
        for(Room room:t.rooms.values())if(established(room)
            &&room.floor==floor&&x>=room.leftX&&x<=room.rightX())return true;
        for(ElevatorSystem.Shaft shaft:t.shafts.values()){
            if(!shaft.kind.physicalElevator())continue;
            SortedSet<Integer> floors=LiftConstruction.builtFloors(t,shaft);
            if(floors.size()<2||floor<floors.first()||floor>floors.last())continue;
            Optional<Room> ref=t.rooms.values().stream().filter(r->r.kind==shaft.kind
                &&established(r)&&LiftConstruction.anchor(r.kind,r.leftX)==shaft.anchorX)
                .findFirst();
            if(ref.isPresent()&&x>=ref.get().leftX&&x<=ref.get().rightX())return true;
        }
        return false;
    }
    /** Shell floor/roof purchases may build AROUND the paid travel opening,
     * but never fill the 4-wide vertical lane, including an unconnected
     * terminal where the cabin's own Y0 and Y4 still must remain free.
     */
    public static boolean reservedLiftOpening(Tower t,Geometry.Pos at){
        int floor=Math.floorDiv(at.y()-t.core.y(),Geometry.FLOOR_PITCH);
        int dy=Math.floorMod(at.y()-t.core.y(),Geometry.FLOOR_PITCH);
        if(dy!=0&&dy!=GridLiftCabin.ROOF_DY)return false;
        int z=at.z()-t.frontZ();
        if(z<GridLiftCabin.TRAVEL_Z
            ||z>GridLiftCabin.TRAVEL_Z+GridLiftCabin.DOCK_OFFSET+GridLiftCabin.DEPTH-1)return false;
        // Bought endpoints reserve their moving floor/roof, even when there is
        // no neighbouring Shell level. Between two built stops the shaft is
        // CONTINUOUS: an unbuilt intermediate floor cannot be sold a new slab
        // inside the same shaft's vertical flight lane.
        for(Room room:t.rooms.values())if(room.kind.physicalElevator()&&established(room)
            &&room.floor==floor&&at.x()>=room.leftX+1
            &&at.x()<=room.leftX+LiftCabinProfile.of(room.kind).movingFloorWidth())return true;
        for(ElevatorSystem.Shaft shaft:t.shafts.values()){
            if(!shaft.kind.physicalElevator())continue;
            SortedSet<Integer> endpoints=LiftConstruction.builtFloors(t,shaft);
            if(endpoints.size()<2||floor<endpoints.first()||floor>endpoints.last())continue;
            for(Room room:t.rooms.values())if(room.kind==shaft.kind&&established(room)
                &&LiftConstruction.anchor(room.kind,room.leftX)==shaft.anchorX
                &&at.x()>=room.leftX+1&&at.x()<=room.leftX+LiftCabinProfile.of(room.kind).movingFloorWidth())
                return true;
        }
        return false;
    }
    /** Glass front/back facades are compatible with room plans that already
     * require exactly the same glass material at the same world position.
     * Structural side walls remain forbidden through all registered rooms.
     */
    public static boolean facadeConflicts(Tower t,int floor,Map<Geometry.Pos,RoomTemplate.Material> desired){
        for(var e:desired.entrySet()){
            Geometry.Pos at=e.getKey();
            if(reservedLiftOpening(t,at))return true;
            for(Room room:t.rooms.values()){
                if(room.floor!=floor||!established(room)||at.x()<room.leftX||at.x()>room.rightX())continue;
                RoomTemplate.Material exists=t.plan(room).get(at);
                if(exists!=null && exists!=e.getValue())return true;
            }
        }
        return false;
    }
    public static boolean wallConflicts(Tower t,int floor,Collection<Geometry.Pos> cells){
        return cells.stream().anyMatch(c->overlapsStructure(t,floor,c.x()));
    }
}
