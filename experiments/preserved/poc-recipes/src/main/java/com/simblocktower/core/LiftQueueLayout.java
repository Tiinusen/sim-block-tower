package com.simblocktower.core;

import java.util.*;
import com.simblocktower.core.Geometry.Pos;

/** Visible standing places on the REAL corridor, not merely GUI positions.
 * Every slot is on one corridor row; logical layers may share a physical cell. The Minecraft adapter must validate
 * solid floor and headroom before taking control of a player or villager.
 */
public final class LiftQueueLayout {
    private LiftQueueLayout() {}
    public record Point(int x,int floorY,int z) {
        public Pos feet(){return new Pos(x,floorY+1,z);}
    }
    /** A queue starts beside the doorway and runs towards purchased space.
     * One empty corridor row is retained for through traffic. The physical line is finite; foldedSlot maps arbitrary logical positions onto it.
     */
    /** Walk a one-block-wide strip back and forth. Do not duplicate a turn
     * endpoint: 0,1,2,3,2,1,0,1,... . The order of tickets never changes. */
    public static Point foldedSlot(List<Point> span,int index){
        if(index<0||span.isEmpty())throw new IllegalArgumentException("queue slot");
        if(span.size()==1)return span.getFirst();
        long period=2L*(span.size()-1),phase=index%period;
        return span.get((int)(phase<span.size()?phase:period-phase));
    }
    public static List<Point> slots(int doorX,int minX,int maxX,int floorY,int corridorZ){
        if(minX>maxX||doorX<minX||doorX>maxX)throw new IllegalArgumentException("queue limits");
        ArrayList<Point> points=new ArrayList<>();
        // The finite physical span; logical overflow folds over it.
        // The other corridor row stays usable by through traffic.
        int direction=(maxX-doorX>=doorX-minX)?1:-1;
        for(int x=doorX;x>=minX&&x<=maxX;x+=direction)
            points.add(new Point(x,floorY,corridorZ));
        return List.copyOf(points);
    }
}
