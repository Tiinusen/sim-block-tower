package com.simblocktower.core;

import com.simblocktower.core.ConstructionOrders.Job;
import com.simblocktower.core.ConstructionOrders.Cell;
import com.simblocktower.core.ConstructionOrders.Type;
import com.simblocktower.core.RoomTemplate.Kind;
import com.simblocktower.core.RoomTemplate.Material;
import java.util.*;

/** A paid 0->15 Express extension is one continuous 16-slice shaft, not 15
 * independent stations. Construction stays physically anchored bottom-up;
 * only the endpoints may have hall doors. Never manufacture room landings
 * on the 14 intermediate floors. Works with persisted construction Jobs. */
public final class ExpressShaftConstructionPolicy {
    private ExpressShaftConstructionPolicy() {}
    public static boolean tallExpress(Job job){return job!=null&&job.type==Type.ELEVATOR
        &&job.liftKind==Kind.ELEVATOR_EXPRESS;}
    public static int sliceFloor(int towerCoreY,Cell cell){
        return Math.floorDiv(cell.pos().y()-towerCoreY,Geometry.FLOOR_PITCH);
    }
    /** Keep deferred exit doors available only as the very final phase. */
    public static int activeFloor(Job job,int coreY,Set<Geometry.Pos> deferred){
        int min=Integer.MAX_VALUE;boolean structural=false;
        for(Cell cell:job.cells){
            if(job.finished.contains(cell.pos())||deferred.contains(cell.pos()))continue;
            if(cell.material()!=Material.ELEVATOR_DOOR){
                structural=true;min=Math.min(min,sliceFloor(coreY,cell));
            }
        }
        if(structural)return min;
        for(Cell cell:job.cells)if(!job.finished.contains(cell.pos()))
            min=Math.min(min,sliceFloor(coreY,cell));
        return min;
    }
    public static boolean eligible(Job job,int coreY,Cell cell,Set<Geometry.Pos> deferred){
        return !tallExpress(job)||sliceFloor(coreY,cell)==activeFloor(job,coreY,deferred);
    }
    /** Every intermediate Express slice is a structural shaft ONLY. */
    public static boolean correctDoors(Kind kind,int floor,Map<Geometry.Pos,Material> footprint){
        boolean stop=LiftStopRules.permitted(kind,floor);
        for(var e:footprint.entrySet())if(e.getValue()==Material.ELEVATOR_DOOR&&!stop)return false;
        return true;
    }
}
