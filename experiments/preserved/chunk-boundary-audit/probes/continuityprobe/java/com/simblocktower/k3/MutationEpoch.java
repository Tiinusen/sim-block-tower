package com.simblocktower.k3;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/** Candidate instrumentation only. Counts attempted storage changes, not gameplay changes.
 * No palette/chunk/world reference, no I/O, no access grant. Unbalanced or off-owner mutation
 * invalidates the witness, even if the final block fingerprints happen to match again. */
public final class MutationEpoch {
    public record Mark(long started,long finished,boolean tainted) {
        public boolean quiescent(){return !tainted&&started>=0&&started==finished;}
    }
    private final Thread owner;
    private final AtomicLong started=new AtomicLong(),finished=new AtomicLong();
    private final AtomicBoolean tainted=new AtomicBoolean();
    public MutationEpoch(Thread owner){this.owner=Objects.requireNonNull(owner);}
    public void begin(){if(Thread.currentThread()!=owner)tainted.set(true);started.incrementAndGet();}
    public void end(){if(Thread.currentThread()!=owner)tainted.set(true);finished.incrementAndGet();}
    public Mark mark(){long a=started.get(),b=finished.get(),c=started.get();return new Mark(c,b,tainted.get()||a!=c);}
}
