package com.simblocktower.core;
/** Deterministic body-correction decision; no Minecraft state or mutation. */
public final class CarrierPosePolicy {
    private CarrierPosePolicy(){}
    public static final double MAX_RECONCILABLE_VERTICAL=2.25;
    public static final double MAX_STEP=0.16;
    public static final double CENTER_TOLERANCE=0.10;
    public static final double VERTICAL_TOLERANCE=0.20;
    public enum Decision { INSIDE, RECOVER_VERTICAL, UNSAFE_HORIZONTAL, UNSAFE_VERTICAL }
    public static Decision inspect(double minX,double maxX,double minZ,double maxZ,
        double playerFeetY,double cabinWallX,double cabinMinZ,double intendedFeetY){
        if(!Double.isFinite(playerFeetY)||!Double.isFinite(minX)||!Double.isFinite(maxX)||
           !Double.isFinite(minZ)||!Double.isFinite(maxZ)||!Double.isFinite(intendedFeetY))
            return Decision.UNSAFE_VERTICAL;
        if(minX<=cabinWallX+.99||maxX>=cabinWallX+3.01||
           minZ<=cabinMinZ+.08||maxZ>=cabinMinZ+3.92)
            return Decision.UNSAFE_HORIZONTAL;
        double dy=playerFeetY-intendedFeetY;
        if(Math.abs(dy)<.25)return Decision.INSIDE;
        if(Math.abs(dy)>MAX_RECONCILABLE_VERTICAL)return Decision.UNSAFE_VERTICAL;
        return Decision.RECOVER_VERTICAL;
    }
    public static double boundedVerticalCorrection(double actualFeetY,double intendedFeetY){
        double diff=intendedFeetY-actualFeetY;
        return Math.copySign(Math.min(Math.abs(diff),MAX_STEP),diff);
    }
}
