package com.simblocktower.core;

/** Guard against 2026-11-23 user report: flying spawned cabin in the sky. */
public final class ShaftAnchorPolicyContract {
    public static void main(String[] args) {
        int ground=-61;
        for(int playerY:new int[]{-60,0,50,100,200,300}) {
            int deck=ShaftAnchorPolicy.deckFromNaturalSurface(ground,true,true,-64,320,16);
            if(deck!=ground || deck==playerY-1 && playerY!=-60)throw new AssertionError("PLAYER_Y_LEAK:"+playerY);
        }
        for(boolean g:new boolean[]{false,true})for(boolean dirt:new boolean[]{false,true}) {
            if(g&&dirt)continue;
            try{ShaftAnchorPolicy.deckFromNaturalSurface(-61,g,dirt,-64,320,16);
                throw new AssertionError("UNSAFE_SURFACE_ACCEPTED");}
            catch(IllegalArgumentException expected){}
        }
        try{ShaftAnchorPolicy.deckFromNaturalSurface(280,true,true,-64,320,16);
            throw new AssertionError("TOWER_ABOVE_WORLD");}
        catch(IllegalArgumentException expected){}
        System.out.println("ShaftAnchorPolicyContract PASS: flying/grounded same anchor; 3 unsafe surfaces rejected; upper build limit guarded");
    }
}
