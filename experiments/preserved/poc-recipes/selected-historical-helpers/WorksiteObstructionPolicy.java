package com.simblocktower.core;

import java.util.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.ConstructionOrders.*;
import com.simblocktower.core.RoomTemplate.Material;

/** Pure geometry for unfinished paid construction cells and actor occupancy.
 * Source of truth for worksite selection, pro-active safety and safe recovery.
 * A block-coordinate comparison is NOT sufficient: an entity can straddle the
 * edges of two or four cells even while its feet report a single BlockPos. */
public final class WorksiteObstructionPolicy {
    private WorksiteObstructionPolicy(){}
    public static final double BODY_HALF_WIDTH=.30;
    public static final double BODY_HEIGHT=1.95;
    /** Separate a stalled actor from a future wall by a small margin. It is
     * ONLY an obstruction-recovery trigger, not a ban on routine work nearby. */
    public static final double WORKSITE_MARGIN=.28;

    public static Set<Pos> unfinishedSolidCells(Job job){
        HashSet<Pos> result=new HashSet<>();
        for(Cell cell:job.cells)if(!job.finished.contains(cell.pos())
            &&cell.material()!=Material.AIR&&cell.material()!=Material.FREE
            &&cell.material()!=Material.ELEVATOR_CAR)result.add(cell.pos());
        return result;
    }
    /** AIR removals are planned shaft holes. A worker standing ON the still-
     * solid slab is unsafe even though the opening is below their body. */
    public static Set<Pos> unfinishedRemovals(Job job){
        HashSet<Pos> result=new HashSet<>();
        for(Cell cell:job.cells)if(!job.finished.contains(cell.pos())
            &&cell.material()==Material.AIR)result.add(cell.pos());
        return result;
    }
    public static boolean overFutureHole(Set<Pos> removal,double x,double y,double z){
        int supportY=(int)Math.floor(y-.01);
        double width=BODY_HALF_WIDTH+WORKSITE_MARGIN;
        for(int bx=(int)Math.floor(x-width);bx<=Math.floor(x+width);bx++)
            for(int bz=(int)Math.floor(z-width);bz<=Math.floor(z+width);bz++)
                if(removal.contains(new Pos(bx,supportY,bz)))return true;
        return false;
    }
    /** The support slab under an actor's feet is not an obstruction, but a
     * future solid occupying either their legs or head IS. */
    public static boolean intersects(Set<Pos> cells,double x,double y,double z,double margin){
        double lowX=x-BODY_HALF_WIDTH-margin,highX=x+BODY_HALF_WIDTH+margin;
        double lowZ=z-BODY_HALF_WIDTH-margin,highZ=z+BODY_HALF_WIDTH+margin;
        double lowY=y+.02,highY=y+BODY_HEIGHT;
        // O(1) for a hashed construction snapshot, even for 2600-block
        // express shafts: only the at-most 3x3x4 local cells are examined.
        for(int bx=(int)Math.floor(lowX);bx<=Math.floor(highX);bx++)
            for(int by=(int)Math.floor(lowY);by<=Math.floor(highY);by++)
                for(int bz=(int)Math.floor(lowZ);bz<=Math.floor(highZ);bz++){
                    if(bx+1<=lowX||bx>=highX||by+1<=lowY||by>=highY
                        ||bz+1<=lowZ||bz>=highZ)continue;
                    if(cells.contains(new Pos(bx,by,bz)))return true;
                }
        return false;
    }
    public static boolean overlaps(Set<Pos> cells,double x,double y,double z){
        return intersects(cells,x,y,z,0);
    }
    public static boolean near(Set<Pos> cells,double x,double y,double z){
        return intersects(cells,x,y,z,WORKSITE_MARGIN);
    }
    /** An escape must move at least 2 FULL blocks in X *or* Z; a diagonal
     * one-block shuffle is not a rescue. No more than five blocks away. */
    public static boolean escapeDisplacement(int ax,int az,int bx,int bz){
        int dx=Math.abs(ax-bx),dz=Math.abs(az-bz);
        return (dx==0&&dz>=2&&dz<=5)||(dz==0&&dx>=2&&dx<=5);
    }
}
