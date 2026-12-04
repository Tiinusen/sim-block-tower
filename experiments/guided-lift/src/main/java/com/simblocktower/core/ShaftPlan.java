package com.simblocktower.core;

/** Immutable, Minecraft-independent physical shaft layout contract from PoC 0.7.79.
 * Shared X columns; 3 four-block-deep Z lanes. A stop is a floor, not a Z lane.
 * These offsets are relative to the FIRST INNER shaft block.
 */
public final class ShaftPlan {
    private ShaftPlan() {}
    public static final int FLOOR_PITCH=5;
    public static final int UP_Z=0,DOWN_Z=4,DOCK_Z=8;
    public static final int CABIN_DEPTH=4,LANE_DEPTH=12;
    public static final int HALL_DOOR_Z=12,THROUGH_Z=13,QUEUE_Z=15;
    public static final int STANDARD_INNER_WIDTH=2,STANDARD_ROOM_WIDTH=4;
    public static int lane(int direction){
        if(direction==0)return DOCK_Z;
        return direction>0?UP_Z:DOWN_Z;
    }
    public static boolean compatibleDirection(int from,int to,int lane){
        return from==to || lane==(to>from?UP_Z:DOWN_Z);
    }
    public static boolean insideFloor(int floor,int floors){return floor>=0&&floor<floors;}
    public static void verify(){
        if(UP_Z+CABIN_DEPTH>DOWN_Z || DOWN_Z+CABIN_DEPTH>DOCK_Z ||
           DOCK_Z+CABIN_DEPTH!=LANE_DEPTH || HALL_DOOR_Z!=LANE_DEPTH ||
           QUEUE_Z-THROUGH_Z!=2 || FLOOR_PITCH!=5 || STANDARD_INNER_WIDTH!=2)
           throw new IllegalStateException("PoC shaft contract violated");
    }
}
