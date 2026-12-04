package com.simblocktower.core;

/**
 * Pure geometric contract for A3-to-I0 handoff. Immutable: source is v57
 * full-body entry, v64.1 soft own-NPC, v65 multi-stop, v69 dock lease.
 * Minecraft adapter sends measured REAL bounding boxes, not target positions.
 */
public final class CabinEntranceGeometry {
    private CabinEntranceGeometry(){}
    public record Body(double minX,double maxX,double minZ,double maxZ,double feetY){}
    public static boolean insideStandard(Body b,double worldX,double feetY,double worldZ){
        return b.minX>worldX+.99 && b.maxX<worldX+3.01 &&
            b.minZ>worldZ+.08 && b.maxZ<worldZ+3.92 &&
            Math.abs(b.feetY-feetY)<.25;
    }
    public static boolean crossesStationDoor(Body b,double worldX,double worldDoorZ,double worldY){
        return b.maxX>worldX+.95&&b.minX<worldX+3.05&&
            b.maxZ>worldDoorZ-.06&&b.minZ<worldDoorZ+1.02&&
            Math.abs(b.feetY-worldY)<2.81;
    }
    /** Two 12-position side-lanes; Z13 is always reserved for through traffic. */
    public static double[] queueSlot(int rank){
        if(rank<0||rank>=24)throw new IllegalArgumentException("queue capacity in fixture");
        return StationLayout.queueSlot(rank);
    }
    public static boolean sameDirectionPickup(int carFloor,int direction,int origin,int target){
        return direction!=0 && Integer.compare(target,origin)==direction &&
            (origin-carFloor)*direction>=0;
    }
}
