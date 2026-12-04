package com.simblocktower.core;

import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.Tower;
import java.util.Objects;
import java.util.function.Predicate;

/** A NON-PHYSICAL, per-player survey selection. Never calls setBlock or
 * reserves land. Shared by the room and construction tablets; a purchase
 * later hands the selected coordinate to the existing ConstructionOrders.
 * Inset boundaries prevent the crosshair from selecting the actual Shell
 * border, including the shared front/rear facades and purchased X edges.
 */
public final class TabletMarkerPlacement {
    private TabletMarkerPlacement() {}
    public static final int MAX_RANGE=24;
    public static final int NEARBY_SEARCH=Geometry.DEPTH;
    public enum Tool { ROOM, CONSTRUCTION }
    public record Selection(Pos marker,int floor,boolean clamped,boolean nudged,Tool tool) {}
    /** A physical air check is mandatory for a marker's visual anchor, even
     * though the overlay itself is virtual. The resolver NEVER replaces a block.
     * The predicate must be server-authoritative, loaded and safe for preview.
     */
    /** Protected lobby and entrance volumes are never virtual construction
     * sites, even when an opening happens to be AIR at inspection time. */
    public static boolean reserved(Tower t,int floor,int x,int z){
        if(floor!=0)return false;
        if(Math.abs(x-t.core.x())<=2&&Math.abs(z-t.core.z())<=2)return true;
        return Math.abs(x-t.core.x())<=t.entranceHalfWidth
            &&(z<=t.frontZ()+2||z>=t.frontZ()+Geometry.DEPTH-1);
    }
    public static Selection resolve(Tower t,Pos aimed,Tool tool,Predicate<Pos> safeAir) {
        Objects.requireNonNull(t);Objects.requireNonNull(aimed);
        Objects.requireNonNull(tool);Objects.requireNonNull(safeAir);
        int lowX=t.minX+1,highX=t.maxX-1;
        int lowZ=t.frontZ()+1,highZ=t.frontZ()+Geometry.DEPTH-2;
        if(lowX>highX||lowZ>highZ)
            throw new IllegalArgumentException("Build area has no interior marker cells");
        int floor=Geometry.floorAt(t.core.y(),aimed.y());
        if(floor<0||floor>=t.maxFloors)
            throw new IllegalArgumentException("Aim at an existing above-ground tower floor");
        int y=Geometry.floorY(t.core.y(),floor)+1;
        int x=Math.max(lowX,Math.min(highX,aimed.x()));
        int z=Math.max(lowZ,Math.min(highZ,aimed.z()));
        Pos start=new Pos(x,y,z);
        boolean clamped=aimed.x()!=x||aimed.z()!=z;
        // Room Tablet always lives on the shared corridor, regardless of
        // whether the aimed room interior is empty. The X coordinate remains
        // stable so a selection can identify a room by its column. Never put
        // a temporary survey instrument inside a future or existing room.
        if(tool==Tool.CONSTRUCTION&&!reserved(t,floor,x,z)&&safeAir.test(start))
            return new Selection(start,floor,clamped,!start.equals(aimed)&&!clamped,tool);
        // Invalid positions never wander along X into another room or the
        // lobby. Prefer the shared corridor at the SAME X; if unavailable,
        // remove the marker instead of changing the planned room horizontally.
        int corridorA=t.frontZ()+Geometry.CORRIDOR_START_Z;
        int corridorB=t.frontZ()+Geometry.CORRIDOR_END_Z;
        for(int targetZ:Math.abs(z-corridorA)<=Math.abs(z-corridorB)
            ?new int[]{corridorA,corridorB}:new int[]{corridorB,corridorA}){
            Pos target=new Pos(x,y,targetZ);
            if(targetZ>=lowZ&&targetZ<=highZ&&!reserved(t,floor,x,targetZ)&&safeAir.test(target))
                return new Selection(target,floor,clamped,!target.equals(aimed)&&!clamped,tool);
        }
        throw new IllegalStateException("No safe survey position on this X corridor; no blocks changed");
    }
}
