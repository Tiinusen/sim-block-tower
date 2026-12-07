package com.simblocktower.foundation.core;

import java.util.Set;
import java.util.List;

/** Shared exact physical vocabulary for the bounded iron station-door palette.
 * No build, world-write or Fleet authority. */
public final class IronDoorFingerprint {
    private IronDoorFingerprint(){}
    public static String state(String facing,boolean left,boolean upper,boolean open){
        return "lift-door:"+facing+":"+(left?"left":"right")+":"+(upper?"upper":"lower")+":"+(open?"open":"closed");
    }
    public static boolean support(String value){return value!=null&&Set.of("stone","iron","obsidian").contains(value);}
    public static boolean closedPair(String lower,String upper){
        for(var facing:List.of("north","south","west","east"))for(boolean left:new boolean[]{false,true})
            if(state(facing,left,false,false).equals(lower)&&state(facing,left,true,false).equals(upper))return true;
        return false;
    }
}
