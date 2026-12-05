package com.simblocktower.foundation;

/** Transient owner-thread sweep bookkeeping only. Domain indexes remain authoritative.
 * A round revisits candidates after durable progress, not after mere observation. */
final class WorkRound {
    private int remaining,roundRemaining;
    private boolean progressed,settled;
    void reset(int budget,int active){roundRemaining=active;remaining=Math.min(budget,active);progressed=false;settled=false;}
    boolean available(){return remaining>0;}
    boolean settled(){return settled;}
    void take(){if(remaining<=0||roundRemaining<=0)throw new IllegalStateException("round exhausted");remaining--;roundRemaining--;}
    void empty(boolean settle){remaining=0;roundRemaining=0;if(settle)settled=true;}
    void progress(){progressed=true;}
    void wake(){settled=false;progressed=true;}
    boolean refill(int budget,java.util.function.IntSupplier active){
        if(settled)return false;
        if(roundRemaining<=0){
            if(!progressed){settled=true;return false;}
            progressed=false;roundRemaining=active.getAsInt();
        }
        remaining=Math.min(budget,roundRemaining);return available();
    }
}
