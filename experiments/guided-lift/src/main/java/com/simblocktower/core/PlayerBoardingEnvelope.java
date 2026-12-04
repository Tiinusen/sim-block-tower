package com.simblocktower.core;

/** Strict real-body boarding terminal gate for a PLAYER in a moving cab.
 * Being barely inside the door is NOT a safe departure position.  This
 * contract is independent of Minecraft rendering, navigation and ticketing.
 * Coordinates are world-space; it never invents or moves a position.
 */
public final class PlayerBoardingEnvelope {
    private PlayerBoardingEnvelope() {}
    public static final double X_TARGET_TOLERANCE=0.16;
    public static final double Z_TARGET_TOLERANCE=0.12;
    public static final double MIN_INTERIOR_FRONT_CLEARANCE=0.65;
    public static final double MIN_INTERIOR_REAR_CLEARANCE=0.35;
    /** The cabin Z origin is the first of four real deck columns. */
    public static boolean secure(double playerX,double playerZ,
            double minX,double maxX,double minZ,double maxZ,
            double shaftX,double cabinMinZ,double destinationX,double destinationZ){
        if(!Double.isFinite(playerX)||!Double.isFinite(playerZ)||
            !Double.isFinite(minX)||!Double.isFinite(maxX)||
            !Double.isFinite(minZ)||!Double.isFinite(maxZ))return false;
        // No widening of insideStandard. This is deliberately STRICTER.
        return minX>shaftX+.99 && maxX<shaftX+3.01 &&
            minZ>cabinMinZ+MIN_INTERIOR_REAR_CLEARANCE && maxZ<cabinMinZ+4-MIN_INTERIOR_FRONT_CLEARANCE &&
            Math.abs(playerX-destinationX)<X_TARGET_TOLERANCE &&
            Math.abs(playerZ-destinationZ)<Z_TARGET_TOLERANCE;
    }
}
