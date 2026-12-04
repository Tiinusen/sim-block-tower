package com.simblocktower.core;

import java.util.*;

/** Pure, testable rules for keeping maintenance separate from passenger service.
 * A disabled floor is not removed from the structure or the purchased shaft.
 * Shutdown during an occupied trip must first drain riders to an enabled stop.
 */
public final class LiftStationPolicy {
    private LiftStationPolicy() {}
    public enum Disposition { DISABLE_NOW, DRAIN_THEN_DISABLE }
    /** Stable nearest floor; ties choose lower floor to avoid oscillating. */
    public static OptionalInt nearest(Collection<Integer> active,int intended){
        return active.stream().min(Comparator.comparingInt((Integer f)->Math.abs(f-intended))
            .thenComparingInt(f->f)).map(OptionalInt::of).orElseGet(OptionalInt::empty);
    }
    public static Disposition disposition(Collection<Integer> active,int closing,boolean passengersInside){
        if(!active.contains(closing))throw new IllegalArgumentException("not an active stop");
        return active.stream().anyMatch(f->f!=closing)||!passengersInside
            ?Disposition.DISABLE_NOW:Disposition.DRAIN_THEN_DISABLE;
    }
    /** The controls never allow the caller to hand-open an ACTIVE shaft. */
    public static boolean maintenanceDoorAllowed(Collection<Integer> active,int floor,
                                                   boolean carDockedHere,boolean occupied){
        return !active.contains(floor)&&!carDockedHere&&!occupied;
    }
    public static boolean allDisabled(Collection<Integer> active){return active.isEmpty();}
}
