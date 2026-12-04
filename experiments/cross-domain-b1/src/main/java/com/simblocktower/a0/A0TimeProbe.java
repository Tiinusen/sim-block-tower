package com.simblocktower.a0;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.WorldClocks;

/** Real 26.3 vanilla world clock manipulation + durable occurrence cursor probe.
 *  In Minecraft 26.1+, the old ServerLevel dayTime getters/setters were removed.
 *  The Overworld clock is a registry-backed clock owned by the server.
 */
final class A0TimeProbe {
    static void run(ServerLevel level,A0SavedState state,A0Evidence out){
        var overworldClock=level.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
        var manager=level.clockManager();
        long original=manager.getInstance(overworldClock).totalTicks();
        long game=level.getGameTime();
        long forward=Long.MIN_VALUE, backward=Long.MIN_VALUE;
        try{
            manager.setTotalTicks(overworldClock,original+48000L);
            forward=manager.getInstance(overworldClock).totalTicks();
            // Go BACK one day from the future clock value; avoid negative ticks
            // when a fresh Superflat world starts before its first full day.
            manager.setTotalTicks(overworldClock,original+24000L);
            backward=manager.getInstance(overworldClock).totalTicks();
        }finally{
            // Do not leave a modified vanilla clock even if the probe throws.
            manager.setTotalTicks(overworldClock,original);
        }
        long restored=manager.getInstance(overworldClock).totalTicks();
        boolean clock=forward==original+48000L && backward==original+24000L
            && restored==original && level.getGameTime()==game;
        out.result("VANILLA_TIME_FORWARD_BACK",clock?"PASS":"FAIL",
            "WORLD_CLOCK=overworld;ORIGINAL="+original+";FORWARD="+forward+
            ";BACKWARD_FROM_FORWARD="+backward+";RESTORED="+restored+
            ";GAMETIME="+game+";WORLD_CLOCK_26_3_API");
        // Occurrence ID is durable: adjusting vanilla clocks must not duplicate it.
        if(state.timeOccurrence==0){state.timeOccurrence=1;state.setDirty();}
        out.result("SCHEDULE_OCCURRENCE_ONCE_MODEL",state.timeOccurrence==1?"PASS":"FAIL",
            "EVENT_OCCURRENCE_ID=1;REAL_WORLD_CLOCK;NO_GLOBAL_RENT_ENGINE_YET");
    }
    static void reload(A0SavedState s,A0Evidence out){
        out.result("TIME_OCCURRENCE_RESTART",s.timeOccurrence==1?"PASS":"FAIL",
            "DURABLE_EVENT_CURSOR="+s.timeOccurrence+";MODEL_ONLY_SCHEDULER_EFFECT");
    }
}
