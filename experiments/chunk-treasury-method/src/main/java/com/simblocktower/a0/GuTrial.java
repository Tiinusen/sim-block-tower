package com.simblocktower.a0;

import java.util.*;

/** Pure frozen workload. Fixture commissioning and revenue are labelled MODEL,
 * not actual room/customer/manager simulation. One reducer is used for both modes. */
final class GuTrial {
    static final int TICKS=80, BUILD_DUE=20;
    private int tick,commission=-1;
    private final Set<String> occurrences=new LinkedHashSet<>();
    int tick(){return tick;}
    int commission(){return commission;}
    int revenue(){return occurrences.size();}
    String digest(){return commission+":"+String.join(",",occurrences);}
    boolean advance(boolean authorizedCommission){
        if(tick>=TICKS)throw new IllegalStateException("TRIAL_ALREADY_COMPLETE");
        tick++;
        if(tick==BUILD_DUE && authorizedCommission)commission=tick;
        if(commission>=0 && (tick==30||tick==50||tick==70))occurrences.add("revenue-"+tick);
        return tick==TICKS;
    }
}
