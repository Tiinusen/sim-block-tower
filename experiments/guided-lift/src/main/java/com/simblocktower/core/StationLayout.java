package com.simblocktower.core;

/** PoC-facing station layout. One shaft, shared X, door at Z12, walk lane
 * Z13, lateral egress Z14 and side queue Z15. All coordinates are relative
 * to the first outer shaft wall; Minecraft owns actual block placement.
 */
public final class StationLayout {
    public static final int DOOR_Z=12;
    public static final int THROUGH_Z=13;
    public static final int LANDING_Z=14;
    public static final int QUEUE_Z=15;
    public static final int FACADE_Z=16;
    public static final int CALL_BUTTON_X=0;
    public static final int CALL_BUTTON_Z=13;
    public static final int PUBLIC_MIN_X=-10;
    public static final int PUBLIC_MAX_X=17;
    public static final int NPC_QUEUE_LIMIT=24;
    private StationLayout(){}

    /** FIFO physical lane toward the lift, not a line facing the far facade.
     * R0 nearest entrance, R1..11 trailing toward +X, R12..23 return lane.
     * Free through lane Z13 is never claimed by a waiting ticket.
     */
    public static double[] queueSlot(int rank){
        if(rank<0||rank>=NPC_QUEUE_LIMIT)throw new IllegalArgumentException("fixture queue rank");
        if(rank<12)return new double[]{2.55 + rank*.86,15.47};
        return new double[]{12.35 - (rank-12)*.86,14.51};
    }
    /** Next spatial waypoint an idle person should look at. For head rank
     * zero, aim between the two real door columns rather than the facade.
     * Reused by players and NPCs so their queue orientations never drift.
     */
    public static double[] queueForward(int rank){
        if(rank<0||rank>=NPC_QUEUE_LIMIT)throw new IllegalArgumentException("queue rank");
        return rank==0?new double[]{1.75,12.72}:queueSlot(rank-1);
    }
    public static float queueYaw(int rank){
        double[] here=queueSlot(rank),to=queueForward(rank);
        return (float)(Math.atan2(-(to[0]-here[0]),to[1]-here[1])*180.0/Math.PI);
    }
    /** 21 available physical landing positions on the *opposite* wing.
     * Their x coordinates never intersect the queue (X >= 2.55).
     */
    public static double[] exitPark(int rank){
        if(rank<0||rank>=21)throw new IllegalArgumentException("exit parking rank");
        int lane=rank/11;
        int index=rank%11;
        return new double[]{-.15-index*.86,lane==0?14.40:15.43};
    }
    public static void verify(){
        if(DOOR_Z!=ShaftPlan.HALL_DOOR_Z||THROUGH_Z!=ShaftPlan.THROUGH_Z||
          QUEUE_Z!=ShaftPlan.QUEUE_Z||FACADE_Z!=QUEUE_Z+1||CALL_BUTTON_X!=0||
          CALL_BUTTON_Z!=THROUGH_Z)throw new IllegalStateException("station geometry drift");
    }
}
