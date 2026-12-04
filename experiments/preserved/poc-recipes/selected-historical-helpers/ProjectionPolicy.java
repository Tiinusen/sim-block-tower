package com.simblocktower.core;
/** Rendering permissions are tied to construction tools, not persistent rooms. */
public final class ProjectionPolicy {
    private ProjectionPolicy(){}
    /** Actual marker block must still exist and the room must need work. */
    public static boolean roomGhostAllowed(boolean physicalMarkerPresent,boolean roomActive){
        return physicalMarkerPresent && !roomActive;
    }
    /** A selected Shell Block must remain physically present and near the viewer. */
    public static boolean shellGhostAllowed(boolean physicalShellMarkerPresent,boolean viewerNearby){
        return physicalShellMarkerPresent && viewerNearby;
    }
}
