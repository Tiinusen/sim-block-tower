package com.simblocktower.foundation.business;

import com.simblocktower.foundation.calendar.CalendarTimeline;
import com.simblocktower.foundation.calendar.GameCalendar;
import com.simblocktower.foundation.journal.JournalEngine;
import com.simblocktower.foundation.journal.SaveIdentity;
import com.simblocktower.foundation.journal.Event;
import com.simblocktower.foundation.journal.Transition;
import com.simblocktower.foundation.world.CellInputWatch;
import java.util.*;

/** Bounded owner-thread Post ingress, not a second world model or journal. A trusted adapter
 * registers reviewed profiles while idle, samples dirty scopes after actual vanilla changes and
 * before the driver seals that Post's observed day time. A sample may be captured during disk IO;
 * no ledger read is made until the ordinary command lane plans at the original cursor.
 * Session loss, invalidation, backpressure, late input and rewind cannot grant authority. */
public final class RoomInputInbox implements AutoCloseable {
    /** Reviewed server observer, scoped at composition time to one immutable profile. A window
     * attests continuous actual-input coverage, NOT counterfactual vanilla physics or world-write permission.
     * Default registration has no interval authority. The current K3 observer is experimental only. */
    @FunctionalInterface public interface Continuity {
        Optional<Coverage> at(long observedRaw);
        /** Explicit reviewed adapter only. Fresh saved-world observation with current absent
         * interval; not a replay of an old fact or a physical world receipt. */
        default Optional<StoredInput> storedAt(long observedRaw){return Optional.empty();}
        default void reset(){}
    }
    public record StoredInput(SaveIdentity.WorldBoundary boundary,String profileIdentity,RoomVolumeReadback.Status status){
        public StoredInput{Objects.requireNonNull(boundary);Objects.requireNonNull(profileIdentity);if(status!=RoomVolumeReadback.Status.MATCH&&status!=RoomVolumeReadback.Status.FINGERPRINT_CHANGED)throw new IllegalArgumentException("incomplete stored observation");}
    }
    public enum CoveragePresence { LIVE, ABSENT }
    public enum CoverageBasis { LIVE_OBSERVATION, STORED_STARTUP }
    public record Coverage(long fromRaw,long throughRaw,RoomInputBook.Condition condition,CoveragePresence presence,CoverageBasis basis){
        public Coverage(long fromRaw,long throughRaw,RoomInputBook.Condition condition,CoveragePresence presence){this(fromRaw,throughRaw,condition,presence,CoverageBasis.LIVE_OBSERVATION);}
        public Coverage(long fromRaw,long throughRaw,RoomInputBook.Condition condition){this(fromRaw,throughRaw,condition,CoveragePresence.ABSENT);}
        public Coverage{Objects.requireNonNull(condition);Objects.requireNonNull(presence);Objects.requireNonNull(basis);if(throughRaw<fromRaw)throw new IllegalArgumentException("inverted coverage");}
    }
    public enum Offer { QUEUED, UNCHANGED, INCOMPLETE, AWAIT_FRESH_TICK, FULL, LATE_OR_REWOUND, DUPLICATE, CLOSED }
    public enum Outcome { APPLIED, STALE_CURSOR, INVALID_SCOPE, NEWER_FACT, DUPLICATE_SAMPLE }
    public record Metrics(int scopes,int queued,long accepted,long applied,long discarded,long refused){}
    private static final class Entry {
        final Source source;final long rawTick,tick;final RoomVolumeReadback.Status status;final StoredInput stored;boolean duplicate;
        Entry(Source source,long rawTick,long tick,RoomVolumeReadback.Status status,StoredInput stored){this.source=source;this.rawTick=rawTick;this.tick=tick;this.status=status;this.stored=stored;}
    }
    private record Prepared(Entry entry,Outcome outcome,Transition<RoomInputBook.Observation> plan){}
    public record Receipt(UUID section,long rawTick,Outcome outcome){}
    public record Batch(int applied,int discarded,List<Receipt> receipts){public Batch{receipts=List.copyOf(receipts);}}
    private final RoomInputBook book;
    private final JournalEngine journal;
    private final GameCalendar.Anchor anchor;
    private final CalendarTimeline calendar;
    private final int capacity;
    private static final int MAX_SCOPES=256;
    private final Map<UUID,Source> sources=new HashMap<>();
    // Bounded fail-closed markers only until the first durable fact or explicit re-registration.
    private final Set<UUID> retiredBeforeFact=new HashSet<>();
    private final ArrayDeque<Entry> queue=new ArrayDeque<>();
    private long sealedRaw,lastOffered,accepted,applied,discarded,refused;
    private boolean closed;private Batch lastBatch;
    RoomInputInbox(RoomInputBook book,JournalEngine journal,CalendarTimeline calendar,int capacity){
        if(capacity<1||capacity>4096)throw new IllegalArgumentException("input inbox capacity");
        this.book=book;this.journal=journal;this.calendar=calendar;var state=calendar.state().orElseThrow();this.anchor=state.anchor();this.capacity=capacity;
        sealedRaw=Math.addExact(anchor.vanillaTickAtStart(),state.cursor());lastOffered=sealedRaw;
    }
    /** One live scope per canonical section; close/re-register on logical dependency changes. */
    public Source register(RoomVolumeReadback readback){
        return register(readback,raw->Optional.empty());
    }
    public Source register(RoomVolumeReadback readback,Continuity continuity){
        requireIdle();var section=readback.profile().section().id();
        Objects.requireNonNull(continuity);
        if(sources.containsKey(section))throw new IllegalStateException("capture scope duplicate");
        if(!retiredBeforeFact.contains(section)&&sources.size()+retiredBeforeFact.size()>=MAX_SCOPES){
            // Bounded admission-time cleanup only: a subsequently committed fact now supplies the guard.
            retiredBeforeFact.removeIf(id->book.tracksSection(id));
            if(sources.size()+retiredBeforeFact.size()>=MAX_SCOPES)throw new IllegalStateException("capture scope budget");
        }
        var source=new Source(readback,book.captureScope(readback),continuity);sources.put(section,source);retiredBeforeFact.remove(section);return source;
    }
    public final class Source implements AutoCloseable {
        private final RoomVolumeReadback readback;private final Continuity continuity;private CellInputWatch.Witness witness;
        private RoomVolumeReadback.Status lastCaptured;private StoredInput lastCapturedStored;
        private long lastRaw=Long.MIN_VALUE,coverageAfter=sealedRaw,firstAppliedRaw=Long.MAX_VALUE;private Entry lastApplied,lastQueued;private RoomInputBook.Fact lastAppliedFact;private boolean released,inputGap,awaitingRecoveryFact;private int pending;
        private Source(RoomVolumeReadback readback,CellInputWatch.Witness witness,Continuity continuity){this.readback=readback;this.witness=witness;this.continuity=continuity;}
        public Offer capture(long rawTick){journal.checkThread();return offer(this,rawTick);}
        /** Complete functional or stable negative-only partial capture. Deduplicate consecutive
         * observed conditions; a gap in availability forces a fresh capture on rejoin. */
        public Offer captureChanged(long rawTick){
            journal.checkThread();return track(offerChanged(this,rawTick));
        }
        private Offer track(Offer outcome){if(outcome!=Offer.QUEUED&&outcome!=Offer.UNCHANGED&&outcome!=Offer.INCOMPLETE&&outcome!=Offer.AWAIT_FRESH_TICK)inputGap=true;return outcome;}
        /** Only the producer's fully absent branch may call this. No ledger read while IO is
         * pending; normal ordered planning independently validates the logical witness. */
        public Offer captureStored(long rawTick){
            journal.checkThread();if(closed||released||!journal.healthy())return captureUnavailable();
            var stored=continuity.storedAt(rawTick).orElse(null);if(stored==null||!book.matchesStoredBoundary(stored.boundary())||!readback.profileIdentity().equals(stored.profileIdentity()))return captureUnavailable();
            var coverage=continuity.at(rawTick).orElse(null);var condition=stored.status()==RoomVolumeReadback.Status.MATCH?RoomInputBook.Condition.FUNCTIONAL:RoomInputBook.Condition.BLOCKED;
            if(coverage==null||coverage.throughRaw()!=rawTick||coverage.presence()!=CoveragePresence.ABSENT||coverage.basis()!=CoverageBasis.STORED_STARTUP||coverage.condition()!=condition)return captureUnavailable();
            return track(offerChangedCondition(this,rawTick,stored.status(),stored));
        }
        /** Shutdown evidence only: current bound logical scope, no discarded/pending input,
         * and a fact applied in this session. A seal never itself creates a room fact. */
        public Optional<RoomInputBook.Condition> sealCondition(){
            requireIdle();if(inputGap()||pending!=0||lastAppliedFact==null||!current())return Optional.empty();
            return book.lastFact(readback.profile().section().id()).filter(lastAppliedFact::equals).map(RoomInputBook.Fact::condition);
        }
        public boolean freshInputTime(long rawTick){journal.checkThread();return !released&&!closed&&!inputGap&&rawTick>sealedRaw&&rawTick>=lastOffered;}
        /** Negative readability filter only. Caller has proved that its port cannot provide ANY
         * entity-ticking cell read for this scope at this Post. Exactly the incomplete-read path:
         * forget dedup baseline, retain facts, never enqueue or grant a condition. */
        public Offer captureUnavailable(){
            journal.checkThread();if(closed||released||!journal.healthy()){inputGap=true;return refuse(Offer.CLOSED);}
            lastCaptured=null;return refuse(Offer.INCOMPLETE);
        }
        public boolean inputGap(){journal.checkThread();return inputGap||awaitingRecoveryFact;}
        /** Committed boundary only. An invalidated witness is sticky until a new full
         * physical baseline is reviewed; no route/profile substitution or past authority. */
        public boolean needsRecovery(){requireIdle();return !released&&pending==0&&(inputGap||!witness.unchanged());}
        /** Automatic recovery is stricter than manual refresh: until a fresh input at a
         * later unsealed tick is committed, the resolver MUST remain fenced. */
        public boolean refreshForFutureInput(){
            if(!needsRecovery())return false;
            var status=readback.completeCheck(readback.profile().section()).status();
            if(status!=RoomVolumeReadback.Status.MATCH&&status!=RoomVolumeReadback.Status.FINGERPRINT_CHANGED)return false;
            if(!refresh())return false;
            awaitingRecoveryFact=true;return true;
        }
        public int pendingSamples(){journal.checkThread();return pending;}
        /** Replace only this logical witness, atomically at idle; never deregister the scope.
         * Historical facts survive. No queued sample may cross the old/new binding. */
        public boolean refresh(){
            requireIdle();if(released||pending!=0)return false;
            CellInputWatch.Witness fresh;try{fresh=book.captureScope(readback);}catch(IllegalArgumentException ex){return false;}
            witness.close();witness=fresh;continuity.reset();coverageAfter=sealedRaw;lastCaptured=null;lastApplied=null;lastAppliedFact=null;lastQueued=null;lastRaw=Long.MIN_VALUE;firstAppliedRaw=Long.MAX_VALUE;inputGap=false;awaitingRecoveryFact=false;return true;
        }
        private boolean current(){return !released&&book.captureScopeCurrent(readback,witness);}
        /** Runtime release may never discard an already captured input or downgrade to legacy
         * qualification before the first durable fact. A new registration consumes the marker. */
        @Override public void close(){
            journal.checkThread();if(released)return;requireIdle();if(pending!=0)throw new IllegalStateException("capture scope has pending inputs");
            continuity.reset();witness.close();released=true;var section=readback.profile().section().id();
            sources.remove(section,this);if(!book.tracksSection(section))retiredBeforeFact.add(section);
            lastApplied=null;lastAppliedFact=null;lastQueued=null;
        }
    }
    private Offer offer(Source source,long rawTick){
        if(closed||source.released||!journal.healthy())return refuse(Offer.CLOSED);
        if(rawTick<=sealedRaw||rawTick<lastOffered)return refuse(Offer.LATE_OR_REWOUND);
        if(rawTick==source.lastRaw){if(source.lastQueued!=null)source.lastQueued.duplicate=true;return refuse(Offer.DUPLICATE);}
        lastOffered=rawTick;
        if(queue.size()>=capacity)return refuse(Offer.FULL);
        var status=source.readback.capturePhysical().status();
        if(status!=RoomVolumeReadback.Status.MATCH&&status!=RoomVolumeReadback.Status.FINGERPRINT_CHANGED)return refuse(Offer.INCOMPLETE);
        return enqueue(source,rawTick,status,null);
    }
    private Offer offerChanged(Source source,long rawTick){
        if(closed||source.released||!journal.healthy())return refuse(Offer.CLOSED);
        var status=source.readback.capturePhysicalChange().status();
        if(status!=RoomVolumeReadback.Status.MATCH&&status!=RoomVolumeReadback.Status.FINGERPRINT_CHANGED){source.lastCaptured=null;return refuse(Offer.INCOMPLETE);}
        return offerChangedCondition(source,rawTick,status,null);
    }
    private Offer offerChangedCondition(Source source,long rawTick,RoomVolumeReadback.Status status,StoredInput stored){
        if(rawTick<sealedRaw||rawTick<lastOffered)return refuse(Offer.LATE_OR_REWOUND);
        if(status==source.lastCaptured&&Objects.equals(stored,source.lastCapturedStored))return Offer.UNCHANGED;
        if(rawTick<=sealedRaw)return firstBaselineAtSealedTick(source,rawTick);
        if(rawTick==source.lastRaw){if(source.lastQueued!=null)source.lastQueued.duplicate=true;source.lastCaptured=null;return refuse(Offer.DUPLICATE);}
        lastOffered=rawTick;if(queue.size()>=capacity)return refuse(Offer.FULL);
        var result=enqueue(source,rawTick,status,stored);source.lastCaptured=status;source.lastCapturedStored=stored;return result;
    }
    /** A newly registered source can become readable only after the first Post has sealed that
     * time. Defer its very first sample to a new tick; do not make a late established change safe.
     * Drop any coverage from the deferred time and require a committed sample in this session. */
    private Offer firstBaselineAtSealedTick(Source source,long rawTick){
        if(rawTick!=sealedRaw||source.lastRaw!=Long.MIN_VALUE||source.inputGap)return refuse(Offer.LATE_OR_REWOUND);
        source.continuity.reset();source.coverageAfter=Math.max(source.coverageAfter,rawTick);return refuse(Offer.AWAIT_FRESH_TICK);
    }
    private Offer enqueue(Source source,long rawTick,RoomVolumeReadback.Status status,StoredInput stored){
        source.lastRaw=rawTick;source.lastQueued=new Entry(source,rawTick,anchor.elapsedTicks(rawTick),status,stored);queue.addLast(source.lastQueued);source.pending++;accepted++;return Offer.QUEUED;
    }
    private Offer refuse(Offer reason){refused++;return reason;}
    /** Called before the lane is pumped. No later observation can be inserted into a sealed time. */
    public void seal(long rawTick){journal.checkThread();sealedRaw=Math.max(sealedRaw,rawTick);}
    public boolean rewound(long rawTick){journal.checkThread();return rawTick<sealedRaw;}
    public OptionalLong pendingTick(){journal.checkThread();var head=queue.peekFirst();return head==null?OptionalLong.empty():OptionalLong.of(head.tick);}
    public boolean ready(long cursor){journal.checkThread();var e=queue.peekFirst();return e!=null&&e.rawTick<=sealedRaw&&e.tick<=cursor;}
    public boolean awaitingSeal(long cursor){var next=pendingTick();return next.isPresent()&&next.getAsLong()<=cursor&&!ready(cursor);}
    boolean hasLiveScope(UUID section){journal.requireHealthy();return sources.containsKey(section);}
    boolean matchesRegisteredProfile(UUID section,String digest){journal.requireHealthy();var s=sources.get(section);return s==null||s.readback.profileIdentity().equals(digest);}
    public boolean tracks(UUID section){journal.checkThread();return sources.containsKey(section)||retiredBeforeFact.contains(section);}
    /** Batch independent sections at one cursor in the existing journal transaction. Stale and
     * invalid samples are explicitly discarded after install/no-write completion, never before ACK. */
    public Transition<Batch> planBatch(int budget){
        journal.requirePlanning();long cursor=calendar.state().orElseThrow().cursor();if(budget<1||budget>32||!ready(cursor))throw new IllegalArgumentException("input batch not ready/budget");
        var plans=new ArrayList<Prepared>();var events=new ArrayList<Event>();int count=0;
        for(var e:queue){if(plans.size()==budget||e.tick>cursor||e.rawTick>sealedRaw)break;
            var p=prepare(e,cursor);plans.add(p);if(p.outcome()==Outcome.APPLIED){count++;events.addAll(p.plan().events());}}
        var result=new Batch(count,plans.size()-count,plans.stream().map(p->new Receipt(p.entry().source.readback.profile().section().id(),p.entry().rawTick,p.outcome())).toList());
        return new Transition<>(events,result,()->{plans.forEach(this::install);lastBatch=result;});
    }
    private Prepared prepare(Entry e,long cursor){
        if(e.tick<cursor)return new Prepared(e,Outcome.STALE_CURSOR,null);
        if(e.duplicate)return new Prepared(e,Outcome.DUPLICATE_SAMPLE,null);
        if(!e.source.current())return new Prepared(e,Outcome.INVALID_SCOPE,null);
        var p=e.source.readback;var f=book.lastFact(p.profile().section().id());
        if(f.isPresent()&&f.get().observedVanillaTick()>e.rawTick)return new Prepared(e,Outcome.NEWER_FACT,null);
        return new Prepared(e,Outcome.APPLIED,book.planCaptured(p,e.rawTick,e.status));
    }
    private void install(Prepared p){
        var e=p.entry();if(queue.removeFirst()!=e)throw new IllegalStateException("input queue order");
        if(--e.source.pending<0)throw new IllegalStateException("scope queue accounting");
        if(e.source.lastQueued==e)e.source.lastQueued=null;
        if(p.outcome()!=Outcome.APPLIED){e.source.inputGap=true;e.source.lastCaptured=null;discarded++;return;}
        var planned=p.plan();planned.afterInstall().run();e.source.lastApplied=e;e.source.lastAppliedFact=planned.value().lastFact().orElseThrow();e.source.firstAppliedRaw=Math.min(e.source.firstAppliedRaw,e.rawTick);e.source.awaitingRecoveryFact=false;applied++;
    }
    /** Exact negative occurrence proof only. No positive historical revenue, no interval inference
     * from a last fact. A later fresh current readback uses the existing normal path instead. */
    boolean blockedAt(RoomVolumeReadback p,long cursor){
        journal.requirePlanning();var source=sources.get(p.profile().section().id());
        if(source==null||source.readback!=p||!source.current())return false;
        var e=source.lastApplied;return e!=null&&e.tick==cursor&&e.status==RoomVolumeReadback.Status.FINGERPRINT_CHANGED&&book.lastFact(p.profile().section().id()).filter(source.lastAppliedFact::equals).isPresent();
    }
    /** Exact due inside a continuous same-condition interval, bound to a committed fact and
     * current logical witness. Never uses the last fact on its own. No persistence of session proof. */
    Optional<RoomInputBook.Condition> coveredAt(RoomVolumeReadback p,long cursor,long observedRaw){
        journal.requirePlanning();var source=sources.get(p.profile().section().id());
        if(source==null||source.readback!=p||source.inputGap()||!source.current()||observedRaw!=sealedRaw||pendingTick().orElse(Long.MAX_VALUE)<=cursor)return Optional.empty();
        long dueRaw=Math.addExact(anchor.vanillaTickAtStart(),cursor);
        if(source.firstAppliedRaw>dueRaw)return Optional.empty();
        var c=source.continuity.at(observedRaw).orElse(null);if(!coversDue(c,source.coverageAfter,dueRaw,observedRaw))return Optional.empty();
        if(c.basis()==CoverageBasis.STORED_STARTUP&&!storedCoverageCurrent(source,c,dueRaw,observedRaw))return Optional.empty();
        return book.lastFact(p.profile().section().id()).filter(f->f.condition()==c.condition()&&f.acceptedAt()<=cursor&&f.observedVanillaTick()<=dueRaw).map(RoomInputBook.Fact::condition);
    }
    private boolean storedCoverageCurrent(Source source,Coverage coverage,long due,long raw){
        var entry=source.lastApplied;var input=source.continuity.storedAt(raw).orElse(null);
        return coverage.presence()==CoveragePresence.ABSENT&&input!=null&&entry!=null&&input.equals(entry.stored)
            &&book.matchesStoredBoundary(input.boundary())&&source.readback.profileIdentity().equals(input.profileIdentity())
            &&entry.rawTick>=coverage.fromRaw()&&entry.rawTick<=due;
    }
    private static boolean coversDue(Coverage c,long binding,long due,long raw){
        return c!=null&&c.throughRaw()==raw&&c.fromRaw()>binding&&due>=c.fromRaw()&&due<=raw
            &&(c.presence()==CoveragePresence.ABSENT||due<raw); // live current due always uses ordinary complete readback
    }
    public Transition<CalendarTimeline.Series> planOfficeDue(UUID room,long generation,RoomVolumeReadback p,long rawTick,CashTypes.PeriodProof other){
        return book.planOrderedOfficeDue(room,generation,p,rawTick,other,this);
    }
    public Optional<Batch> lastBatch(){journal.checkThread();return Optional.ofNullable(lastBatch);}
    public int retiredBeforeFactCount(){journal.checkThread();return retiredBeforeFact.size();}
    public Metrics metrics(){journal.checkThread();return new Metrics(sources.size(),queue.size(),accepted,applied,discarded,refused);}
    private void requireIdle(){if(closed||!journal.idle())throw new IllegalStateException("capture scope requires idle open owner");}
    /** Shutdown/recomposition only. Uncommitted samples are explicitly discarded, never proof. */
    @Override public void close(){journal.checkThread();if(closed)return;requireIdle();discarded+=queue.size();queue.clear();for(var s:List.copyOf(sources.values())){s.pending=0;s.close();}retiredBeforeFact.clear();closed=true;}
}
