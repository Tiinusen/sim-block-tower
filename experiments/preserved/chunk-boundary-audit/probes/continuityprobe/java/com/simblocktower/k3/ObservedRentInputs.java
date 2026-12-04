package com.simblocktower.k3;

import com.simblocktower.foundation.journal.*;
import java.io.IOException;
import java.util.*;
import java.util.function.*;

/** Probe-only journal instrumentation: an exact sequence window for a deliberately narrow
 * experiment containing ONLY ordinary calendar progression and office rent settlement.
 * Any other event invalidates the interval even if the final projection looks identical.
 * Does not classify arbitrary gameplay as safe; no production wiring, writes or replay changes.
 * A disk append is not a commit: the reader must compare to the healthy installed root sequence.
 * O(1) retained evidence, no per-tick storage, no I/O while holding the observation lock. */
public final class ObservedRentInputs implements JournalStore {
    private static final Set<String> REVIEWED=Set.of("calendar.cursor.v1","calendar.series.v1","cash.earn.v1","cash.pending.v1");
    private final JournalStore delegate;
    private long observedThrough=-1,generation;
    private String invalid;
    public ObservedRentInputs(JournalStore delegate){this.delegate=Objects.requireNonNull(delegate);}
    public synchronized long begin(long committedSequence){
        if(committedSequence<1)throw new IllegalArgumentException("committed sequence required");
        generation=Math.addExact(generation,1);observedThrough=committedSequence;invalid=null;return generation;
    }
    public synchronized boolean matches(long token,long committedSequence){return token==generation&&observedThrough>=0&&observedThrough==committedSequence&&invalid==null;}
    public synchronized Optional<String> invalidReason(){return Optional.ofNullable(invalid);}
    private synchronized void appended(Transaction frame){
        if(observedThrough<0)return;
        if(frame.sequence()!=observedThrough+1)invalidate("sequence gap");
        for(var e:frame.events())if(!REVIEWED.contains(e.kind()))invalidate(e.kind());
        observedThrough=frame.sequence();
    }
    private synchronized void invalidate(String reason){if(observedThrough>=0&&invalid==null)invalid=reason;}
    @Override public List<Transaction> readAll()throws IOException{return delegate.readAll();}
    @Override public void replay(Consumer<Transaction> r)throws IOException{delegate.replay(r);}
    @Override public void replayState(LongConsumer b,Consumer<Event> s,Consumer<Transaction> r)throws IOException{delegate.replayState(b,s,r);}
    @Override public void append(Transaction tx)throws IOException{try{delegate.append(tx);}catch(IOException|RuntimeException ex){invalidate("append outcome unknown");throw ex;}appended(tx);}
    @Override public void close()throws IOException{delegate.close();}
}
