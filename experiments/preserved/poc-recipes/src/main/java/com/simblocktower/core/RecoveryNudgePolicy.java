package com.simblocktower.core;

/** Hard minimum spatial extent of a soft recovery: the worker must move at
 * least two FULL Minecraft blocks along ONE axis (never diagonal jitter).
 * Route and destination collision checks remain the responsibility of the
 * server-side pathfinder and are performed before starting the walk. */
public final class RecoveryNudgePolicy {
    private RecoveryNudgePolicy() {}
    public static boolean cardinalDisplacement(int x0,int z0,int x1,int z1){
        int dx=Math.abs(x1-x0),dz=Math.abs(z1-z0);
        return (dx>=2&&dz==0)||(dz>=2&&dx==0);
    }
}
