package com.simblocktower.core;

/** Active-work clock for one PAID construction order. World time spent
 * travelling to the floor, waiting in an operating lift or gathering a crew
 * is explicitly excluded. Only active construction drought counts towards
 * the 15/30-second corridor nudges and 60-second last-resort recovery threshold.
 * Every successfully installed piece restarts the full grace period. */
public final class CrewRecoveryClock {
    public enum Step { NONE, NUDGE, LAST_RESORT }
    public static final long NUDGE_INTERVAL=300L; // 15 seconds at 20 TPS
    public static final long REMOTE_DELAY=1200L; // at least 60 seconds
    private static final int MAX_NUDGES=2;
    private static final long FINAL_GRACE=80L;
    private boolean started;
    private long lastTick;
    private long idleActiveTicks;
    private long lastNudgeAt;
    private int nudges;

    public boolean started(){return started;}
    public long idleActiveTicks(){return idleActiveTicks;}
    public int nudges(){return nudges;}
    public void startAtWorksite(long tick){
        if(!started){started=true;lastTick=tick;}
    }
    public void blockPlaced(long tick){
        started=true;lastTick=tick;idleActiveTicks=0;lastNudgeAt=0;nudges=0;
    }
    /** @param active all members are actually on the same accessible work
     * floor, have finished any vertical journey, and can start local work. */
    public Step advance(long tick,boolean active){
        if(!started)return Step.NONE;
        if(tick<lastTick){lastTick=tick;return Step.NONE;}
        long elapsed=tick-lastTick;lastTick=tick;
        if(!active)return Step.NONE; // pause (do not reset) during travel
        idleActiveTicks+=elapsed;
        if(nudges<MAX_NUDGES&&idleActiveTicks>=NUDGE_INTERVAL*(nudges+1)){
            nudges++;
            lastNudgeAt=idleActiveTicks;
            return Step.NUDGE;
        }
        if(nudges>=MAX_NUDGES&&idleActiveTicks>=REMOTE_DELAY
            &&idleActiveTicks-lastNudgeAt>=FINAL_GRACE)
            return Step.LAST_RESORT;
        return Step.NONE;
    }
}
