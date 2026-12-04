package com.simblocktower.core;

import java.util.*;

/** Two independent, consecutive, fully observed failure inspections are
 * required before ownership is irreversibly dropped from a live server.
 * A healthy station OR an unloaded inspection breaks the failure streak.
 */
public final class LiftFailureDebounce {
    private final Map<UUID,Integer> consecutive=new HashMap<>();
    public boolean confirmed(UUID shaftId,LiftLifecycle.Decision decision){
        Objects.requireNonNull(shaftId);
        Objects.requireNonNull(decision);
        if(decision!=LiftLifecycle.Decision.DETACH){
            consecutive.remove(shaftId);
            return false;
        }
        return consecutive.merge(shaftId,1,(oldOne,ignored)->Math.min(2,oldOne+1))>=2;
    }
    public void forget(UUID shaftId){consecutive.remove(shaftId);}
    public void clear(){consecutive.clear();}
}
