package com.simblocktower.core;

import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.Tower;
import com.simblocktower.core.TowerWorld.WorldView;
/** Deterministic placement on a missing floor, independent of physical support. */
public final class ShellMarkerPlacement {
    private ShellMarkerPlacement() {}
    public static Pos snap(Tower t,Pos requested){return snap(t,requested,null);}
    public static Pos snap(Tower t,Pos requested,WorldView world){
        int floor=Geometry.floorAt(t.core.y(),requested.y());
        if(floor<0||floor>=t.maxFloors)
            throw new IllegalArgumentException("Shell floor outside tower");
        if(requested.x()<t.minX||requested.x()>t.maxX
            ||requested.z()<t.frontZ()||requested.z()>=t.frontZ()+Geometry.DEPTH)
            throw new IllegalArgumentException("Shell marker must stay within owned land");
        int x=requested.x();
        int z=requested.z()-t.frontZ();
        // When player clicks ON the end wall edge, keep the wall available
        // and snap the reusable tool inward one X; don't delete their wall.
        if(z>=2&&z<=14){
            // Do not snap through a real room or divider if already beside it.
            if(x==t.minX&&(world==null||!adjacentWall(t,floor,x+1,z,world)))x++;
            else if(x==t.maxX&&(world==null||!adjacentWall(t,floor,x-1,z,world)))x--;
        }
        Pos target=new Pos(x,t.core.y()+floor*Geometry.FLOOR_PITCH+1,requested.z());
        if(RoomMarkerPlacement.reservedLiftApproach(t,target))
            throw new IllegalArgumentException("Reserved lift entrance; place Shell Block beside the shaft, not in its approach");
        return target;
    }
    private static boolean adjacentWall(Tower t,int floor,int x,int z,WorldView world){
        return ShellPlacement.sideWallMatches(t,floor,x,world)>=30&&ShellPlacement.wallAtDepth(t,floor,x,z,world);
    }
}
