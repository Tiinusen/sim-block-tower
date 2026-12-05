package com.simblocktower.foundation.calendar;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

/** Mapping from observed Minecraft day time. A processing cursor is deliberately separate from display time. */
public final class GameCalendar {
    private GameCalendar() {}
    public static final long DAY_TICKS=24_000, HOUR_TICKS=1_000;
    public static final LocalDateTime START=LocalDate.of(1994,1,1).atTime(6,0);
    public record Anchor(long vanillaTickAtStart) {
        public long elapsedTicks(long observedVanillaTick){return Math.subtractExact(observedVanillaTick,vanillaTickAtStart);}
        public LocalDateTime display(long observedVanillaTick){long elapsed=elapsedTicks(observedVanillaTick);return START.plusDays(Math.floorDiv(elapsed,DAY_TICKS)).plusNanos(Math.floorMod(elapsed,DAY_TICKS)*3_600_000_000L);}
    }
    public record Participant(boolean online,boolean active,boolean sleeping) {}
    /** Non-participants and offline players do not decide speed-up. Empty group never initiates it. */
    public static boolean allParticipantsSleeping(Iterable<Participant> participants){
        boolean any=false;
        for(Participant p:participants){Objects.requireNonNull(p);if(p.online()&&p.active()){any=true;if(!p.sleeping())return false;}}
        return any;
    }
    /** Calculate a bounded forward target, not a clock write or receipt. A caller must stop at a due event. */
    public static long safeForwardTarget(long now,long desired,long nextDue,long maxAdvance,boolean criticalBarrier){
        if(maxAdvance<1||desired<now)throw new IllegalArgumentException("forward interval");
        if(criticalBarrier||nextDue<=now)return now;
        long step=now>Long.MAX_VALUE-maxAdvance?Long.MAX_VALUE:now+maxAdvance;
        return Math.min(Math.min(step,desired),nextDue);
    }
}
