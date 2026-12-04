package com.simblocktower.core;

/** One deterministic preflight classification for a proposed room blueprint.
 *  A correctly installed block must never be mistaken for a new obstruction.
 */
public final class RoomSitePolicy {
    private RoomSitePolicy(){}
    public enum Condition { CORRECT, MISSING, DEBRIS, PROTECTED }
    public static Condition classify(boolean isAir,boolean compatible,boolean ownTool,boolean protectedBlock){
        if(ownTool || compatible)return Condition.CORRECT;
        if(isAir)return Condition.MISSING;
        if(protectedBlock)return Condition.PROTECTED;
        return Condition.DEBRIS;
    }
}
