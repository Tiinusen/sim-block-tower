package com.simblocktower.transportprobe;

/** Test-only deadlines. No simulated clock or production recovery authority. */
final class TransportDeadline {
    static final long SECOND=1_000_000_000L;
    private long started,progressed;
    private String key;
    void start(long now){started=progressed=now;key=null;}
    void progress(long now,String value){if(!java.util.Objects.equals(key,value)){key=value;progressed=now;}}
    String expired(long now,long limit,long stagnant){
        if(now-started>=limit)return "STEP_DEADLINE";
        if(now-progressed>=stagnant)return "NO_PROGRESS";
        return null;
    }
}
