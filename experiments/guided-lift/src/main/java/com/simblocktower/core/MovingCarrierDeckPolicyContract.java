package com.simblocktower.core;

import java.util.*;
/** Exact 2x4 deck footprint follows horizontal + vertical cab moves. */
public final class MovingCarrierDeckPolicyContract {
    static void check(int dy,int dz,int removed,int retained,int added){
        var oldDeck=MovingCarrierDeckPolicy.footprint(3,-60,7);
        var newDeck=MovingCarrierDeckPolicy.footprint(3,-60+dy,7+dz);
        var plan=MovingCarrierDeckPolicy.plan(oldDeck,newDeck,Set.of());
        if(plan.remove().size()!=removed||plan.retain().size()!=retained||plan.add().size()!=added)
            throw new AssertionError("WRONG_HANDOFF:"+dy+","+dz+" "+plan);
        Set<MovingCarrierDeckPolicy.Cell> resulting=new HashSet<>(oldDeck);
        resulting.removeAll(plan.remove());resulting.addAll(plan.add());
        if(!resulting.equals(newDeck))throw new AssertionError("CARRIER_FLOOR_NOT_RESTORED_AFTER_MOVE");
        try{MovingCarrierDeckPolicy.plan(oldDeck,newDeck,Set.of(plan.add().iterator().next()));
            throw new AssertionError("FOREIGN_SOLID_OVERWRITTEN");}
        catch(IllegalStateException expected){}
    }
    public static void main(String[] args){
        check(0,-1,2,6,2);check(0,1,2,6,2);
        check(1,0,8,0,8);check(-1,0,8,0,8);
        try{MovingCarrierDeckPolicy.plan(Set.of(),MovingCarrierDeckPolicy.footprint(3,-60,7),Set.of());
            throw new AssertionError("MISSING_ORIGINAL_DECK_ACCEPTED");}
        catch(IllegalArgumentException expected){}
        System.out.println("MovingCarrierDeckPolicyContract PASS: 4 axis movements, foreign solids, full 8-cell support, no absent-floor acceptance");
    }
}
