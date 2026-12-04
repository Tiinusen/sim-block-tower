package com.simblocktower.core;

/** Discrete, symmetric acceleration in the vertical lanes only. Each speed
 * stage occupies two physical steps on each side; short legs use a lower peak.
 * 8 ticks/block at 1x; nonintegral cadences use cumulative rounding. */
public final class LiftSpeedProfile {
    private LiftSpeedProfile(){}
    public static int speed(int completed,int remaining,int maximum){
        if(completed<0||remaining<1||maximum<1||maximum>6)throw new IllegalArgumentException("invalid speed leg");
        return Math.min(maximum,1+Math.min(completed,remaining-1)/2);
    }
    public static int ticks(int completed,int remaining,int maximum){
        int speed=speed(completed,remaining,maximum);
        int offset=completed; // evenly distribute fractional tick intervals
        return (int)(((long)(offset+1)*GridLiftCabin.STEP_TICKS+speed-1)/speed
            -((long)offset*GridLiftCabin.STEP_TICKS+speed-1)/speed);
    }
}
