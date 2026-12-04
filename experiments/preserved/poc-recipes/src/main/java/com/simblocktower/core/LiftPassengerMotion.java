package com.simblocktower.core;

/** One horizontal entity-walk step for the real lift queue. Pure geometry:
 * Minecraft still checks actual floor, body clearance and player occupancy.
 *
 * BOARD: align to the assigned cabin lane in the hallway BEFORE walking
 * through the doors. Walking Z first can route visitor A through visitor B's
 * occupied cabin lane; vanilla entity pushback then jams the entrance.
 * EXIT: leave the cabin in the person's OWN lane first; only after clearing
 * the doors may they move sideways in the hallway.
 * HALL: approach the one-line queue row before lateral queue repositioning.
 */
public final class LiftPassengerMotion {
    private LiftPassengerMotion() {}
    public enum Route { BOARD, EXIT, HALL }
    public record Step(double x,double z) {}
    private static final double EPSILON=.04;
    private static double move(double from,double target,double max){
        return Math.abs(target-from)<=max?target:from+Math.copySign(max,target-from);
    }
    public static Step next(double x,double z,double targetX,double targetZ,
                            double maxPerTick,Route route){
        if(maxPerTick<=0||!Double.isFinite(maxPerTick))
            throw new IllegalArgumentException("invalid walking speed");
        if(route==Route.BOARD){
            if(Math.abs(targetX-x)>EPSILON)x=move(x,targetX,maxPerTick);
            else if(Math.abs(targetZ-z)>EPSILON)z=move(z,targetZ,maxPerTick);
        }else{
            if(Math.abs(targetZ-z)>EPSILON)z=move(z,targetZ,maxPerTick);
            else if(Math.abs(targetX-x)>EPSILON)x=move(x,targetX,maxPerTick);
        }
        return new Step(x,z);
    }
    /** Boarding requires a STRICT final center, not the .16-block hallway
     * arrival tolerance. At the outer tolerance a villager's 0.6-wide body
     * still intersects the iron-door threshold and the motor cannot depart. */
    public static boolean seatedPrecisely(double x,double z,double targetX,double targetZ){
        return Math.abs(x-targetX)<=EPSILON&&Math.abs(z-targetZ)<=EPSILON;
    }
    public static boolean arrived(double x,double z,double targetX,double targetZ){
        return Math.abs(x-targetX)<.16&&Math.abs(z-targetZ)<.16;
    }
}
