package com.simblocktower.core;

import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.Tower;
import com.simblocktower.core.RoomTemplate.Kind;
import java.util.*;

/** Converts a player's approximate block placement into a canonical corridor anchor.
 * Placement never purchases land, places a room or searches another floor. All X
 * candidates lie inside the currently purchased tower footprint; an actual room
 * may later propose additional land beyond that boundary.
 */
public final class RoomMarkerPlacement {
    private RoomMarkerPlacement() {}
    public static final int MAX_APPROACH_DISTANCE = 32;
    public record Result(Pos pos, int floor, boolean moved) {}
    public static boolean nearby(Tower tower, Pos requested) {
        long dx=Math.max(0L,Math.max((long)tower.minX-requested.x(),(long)requested.x()-tower.maxX));
        long dz=Math.max(0L,Math.max((long)tower.frontZ()-requested.z(),(long)requested.z()-(tower.frontZ()+Geometry.DEPTH-1)));
        return dx<=PlacementSearch.SEARCH_RADIUS && dz<=MAX_APPROACH_DISTANCE
                && requested.y()>=tower.core.y() && requested.y()<tower.core.y()+tower.maxFloors*Geometry.FLOOR_PITCH;
    }
    /** Two corridor rows used by actual boarding and exiting paths. A full
     * Room Block is not a harmless GUI marker inside this space. */
    public static boolean liftApproach(Tower tower,Kind kind,int left,int floor,Pos at){
        if(!kind.fleetElevator()||!LiftStopRules.permitted(kind,floor))return false;
        int y=Geometry.floorY(tower.core.y(),floor),z=at.z()-tower.frontZ();
        return at.x()>left&&at.x()<left+kind.width-1&&at.y()>=y+1&&at.y()<=y+2&&z>=14&&z<=15;
    }
    public static boolean reservedLiftApproach(Tower tower,Pos at){
        int floor=Geometry.floorAt(tower.core.y(),at.y());
        return tower.rooms.values().stream().anyMatch(r->r.floor==floor&&LiftRoomContext.established(r)
            &&liftApproach(tower,r.kind,r.leftX,r.floor,at));
    }
    /** Preserve the identity of a shaft the player clicked, preferring its
     * fixed side columns instead of snapping into a neighboring elevator. */
    public static Optional<Result> liftSideAnchor(Tower tower,Kind kind,Pos requested,Set<Pos> occupied){
        if(!kind.fleetElevator())return Optional.empty();
        int floor=Geometry.floorAt(tower.core.y(),requested.y());
        var room=LiftRoomContext.reference(tower,floor,requested.x()).filter(r->r.kind==kind).orElse(null);
        if(room==null)return Optional.empty();
        int y=Geometry.floorY(tower.core.y(),floor)+1,z=tower.frontZ()+Geometry.CORRIDOR_START_Z;
        List<Integer> sides=new ArrayList<>(List.of(room.leftX,room.rightX()));
        sides.sort(Comparator.comparingInt(x->Math.abs(x-requested.x())));
        for(int x:sides){Pos p=new Pos(x,y,z);if(x>=tower.minX&&x<=tower.maxX&&!occupied.contains(p)&&!reservedLiftApproach(tower,p))return Optional.of(new Result(p,floor,!p.equals(requested)));}
        throw new IllegalStateException("No free side position by this elevator. Remove an existing Room Block first.");
    }
    public static Result snap(Tower tower, Pos requested, Set<Pos> occupied) {
        if(!nearby(tower,requested))throw new IllegalArgumentException("Place near a tower, on the desired floor");
        int floor=Geometry.floorAt(tower.core.y(),requested.y());
        int anchorY=Geometry.floorY(tower.core.y(),floor)+1;
        int anchorZ=tower.frontZ()+Geometry.CORRIDOR_START_Z;
        int clampedX=Math.max(tower.minX,Math.min(tower.maxX,requested.x()));
        // Search first outward away from the tower core; only then look inward.
        int side=requested.x()<tower.core.x()?-1:1;
        for(int pass=0;pass<2;pass++) {
            int direction=pass==0?side:-side;
            for(int d=0;d<=tower.maxX-tower.minX;d++) {
                int x=clampedX+direction*d;
                if(x<tower.minX||x>tower.maxX)break;
                Pos target=new Pos(x,anchorY,anchorZ);
                if(!occupied.contains(target)&&!reservedLiftApproach(tower,target))return new Result(target,floor,!requested.equals(target));
            }
        }
        throw new IllegalStateException("No free Room Block anchor in the bought X range");
    }
}
