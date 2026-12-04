package com.simblocktower.foundation.scheduler;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import java.util.*;
/** Durable processing leases only. Never represents physical occupancy or a scaffold safety fence. */
public final class DurableScheduler {
    public record Job(OperationId id,TowerId tower,long initialDue,String kind){public Job{Objects.requireNonNull(id);Objects.requireNonNull(tower);com.simblocktower.foundation.core.Ids.text(kind);if(initialDue<0)throw new IllegalArgumentException();}}
    public enum State { READY, CLAIMED, ACKED }
    public record Claim(Job job,long boot,long generation,long expiry){}
    public record Entry(Job job,State state,long due,long generation,long boot,long expiry){}
    private record Due(long tick,OperationId id) implements Comparable<Due>{public int compareTo(Due d){int c=Long.compare(tick,d.tick);return c!=0?c:id.value().compareTo(d.id.value());}}
    private final JournalEngine j;
    private final Map<OperationId,Entry> entries=new HashMap<>();
    private final Map<TowerId,NavigableSet<Due>> ready=new HashMap<>();
    private final NavigableSet<TowerId> towers=new TreeSet<>(Comparator.comparing(TowerId::value));
    private final NavigableSet<Due> expiry=new TreeSet<>();
    // Reserved namespace for contiguous, root-owned job IDs. Old arbitrary UUIDs retain exact history.
    private static final long MANAGED_NAMESPACE = 0x5342544a4f423201L;
    private long admittedThrough;
    private long boot,clock;private TowerId cursor;private boolean started;
    public DurableScheduler(JournalEngine journal){j=journal;j.registerModule(new CheckpointModule("scheduler", Map.of("job.schedule.v1", this::applySchedule,
                "job.managed.schedule.v1", this::applyManagedSchedule, "job.managed.retire.v1", this::applyManagedRetire,
                "job.claim.v1", this::applyClaim, "job.retry.v1", this::applyRetry,
                "job.ack.v1", this::applyAck, "job.boot.v1", this::applyBoot),
                Map.of("snapshot.job.meta.v1", this::restoreMeta, "snapshot.job.entry.v1", this::restoreEntry), this::snapshot));}
    /** Internal producer assigns a stable contiguous serial; never allocate a new serial for a retry. */
    public static OperationId managedId(long serial) {
        if (serial < 1) throw new IllegalArgumentException("managed serial must be positive");
        return new OperationId(new UUID(MANAGED_NAMESPACE, serial));
    }
    private static boolean managedNamespace(OperationId id) { return id.value().getMostSignificantBits() == MANAGED_NAMESPACE; }
    private static long managedSerial(OperationId id) {
        long serial = id.value().getLeastSignificantBits();
        if (!managedNamespace(id) || serial < 1) throw new IllegalArgumentException("not a managed job ID");
        return serial;
    }
    public long admittedThrough() { requireStarted(); return admittedThrough; }
    public boolean retired(OperationId id) {
        requireStarted();
        return managedNamespace(id) && managedSerial(id) <= admittedThrough && !entries.containsKey(id);
    }
    public int retainedEntries() { requireStarted(); return entries.size(); }
    private java.util.stream.Stream<Event> snapshot() {
        return java.util.stream.Stream.concat(java.util.stream.Stream.of(Event.of("snapshot.job.meta.v1",
                boot, clock, admittedThrough, cursor == null ? "" : cursor.value())), entries.values().stream().map(e -> {
            var job = e.job();
            return Event.of("snapshot.job.entry.v1", job.id().value(), job.tower().value(), job.initialDue(), job.kind(),
                    e.state(), e.due(), e.generation(), e.boot(), e.expiry());
        }));
    }
    private void restoreMeta(Event e) {
        var f = e.fields();
        boot = number(f, 0); clock = number(f, 1); admittedThrough = number(f, 2);
        if (boot < 1 || clock < 0 || admittedThrough < 0) throw new IllegalStateException("invalid scheduler checkpoint");
        cursor = f.get(3).isEmpty() ? null : tower(f.get(3));
    }
    private void restoreEntry(Event e) {
        var f = e.fields();
        var job = new Job(id(f.get(0)), tower(f.get(1)), number(f, 2), f.get(3));
        var entry = new Entry(job, State.valueOf(f.get(4)), number(f, 5), number(f, 6), number(f, 7), number(f, 8));
        if (managedNamespace(job.id()) && managedSerial(job.id()) > admittedThrough) throw new IllegalStateException("managed serial not admitted");
        if (entries.putIfAbsent(job.id(), entry) != null) throw new IllegalStateException("duplicate snapshot job");
        if (entry.state() == State.READY) addReady(entry);
        if (entry.state() == State.CLAIMED) expiry.add(new Due(entry.expiry(), job.id()));
    }
    private void applyManagedSchedule(Event e) {
        long serial = managedSerial(id(e.fields().get(0)));
        if (serial != Math.addExact(admittedThrough, 1)) throw new IllegalStateException("managed admission gap");
        installSchedule(e);
        admittedThrough = serial;
    }
    private void applyManagedRetire(Event e) {
        var id = id(e.fields().get(0));
        var entry = entries.get(id);
        if (managedSerial(id) > admittedThrough || entry == null || entry.state() != State.ACKED)
            throw new IllegalStateException("retirement requires durable ACK");
        entries.remove(id);
    }
    /** Same stable producer IDs may be replayed; no new allocation for a retired or existing ID.
     *  Producers must persist their intent/serial before submitting and use a single allocation authority. */
    public int scheduleManagedBatch(List<Job> jobs) { return j.execute(() -> planScheduleManagedBatch(jobs)); }
    public Transition<Integer> planScheduleManagedBatch(List<Job> jobs) {
        j.requirePlanning(); requireStarted(); checkBatchSize(jobs.size());
        long proposed = admittedThrough;
        Set<OperationId> seen = new HashSet<>();
        List<Event> events = new ArrayList<>();
        for (Job job : jobs) {
            long serial = managedSerial(job.id());
            if (!seen.add(job.id())) throw new IllegalArgumentException("duplicate managed job ID");
            if (serial <= admittedThrough) {
                var old = entries.get(job.id());
                if (old != null && !old.job().equals(job)) throw new IllegalArgumentException("managed ID reused");
                // A retired serial is never re-admitted, even with a changed payload.
                continue;
            }
            if (serial != Math.addExact(proposed, 1)) throw new IllegalArgumentException("managed admission gap");
            proposed = serial;
            events.add(Event.of("job.managed.schedule.v1", job.id().value(), job.tower().value(), job.initialDue(), job.kind()));
        }
        return Transition.of(events.size(), events);
    }
    /** Only the scheduler record is retired. Domain effect/inbox/outbox history is not deleted. */
    public int retireManagedBatch(List<OperationId> ids) { return j.execute(() -> planRetireManagedBatch(ids)); }
    public Transition<Integer> planRetireManagedBatch(List<OperationId> ids) {
        j.requirePlanning(); requireStarted(); checkBatchSize(ids.size());
        Set<OperationId> seen = new HashSet<>(); List<Event> events = new ArrayList<>();
        for (var id : ids) {
            long serial = managedSerial(id);
            if (!seen.add(id) || serial > admittedThrough) throw new IllegalArgumentException("unknown or duplicate managed ID");
            var entry = entries.get(id);
            if (entry == null) continue;
            if (entry.state() != State.ACKED) throw new IllegalArgumentException("job is not ACKED");
            events.add(Event.of("job.managed.retire.v1", id.value()));
        }
        return Transition.of(events.size(), events);
    }
    private static OperationId id(String s){return new OperationId(UUID.fromString(s));}
    private static TowerId tower(String s){return new TowerId(UUID.fromString(s));}
    private static long number(List<String> f,int i){return Long.parseLong(f.get(i));}
    private void addReady(Entry e){ready.computeIfAbsent(e.job().tower(),k->new TreeSet<>()).add(new Due(e.due(),e.job().id()));towers.add(e.job().tower());}
    private void removeReady(Entry e){var t=e.job().tower();var q=ready.get(t);q.remove(new Due(e.due(),e.job().id()));if(q.isEmpty()){ready.remove(t);towers.remove(t);}}
    private void applySchedule(Event e) {
        if (managedNamespace(id(e.fields().get(0)))) throw new IllegalStateException("legacy journal uses reserved job namespace");
        installSchedule(e);
    }
    private void installSchedule(Event e){var f=e.fields();var job=new Job(id(f.get(0)),tower(f.get(1)),number(f,2),f.get(3));var entry=new Entry(job,State.READY,job.initialDue(),0,0,0);if(entries.putIfAbsent(job.id(),entry)!=null)throw new IllegalStateException("duplicate job");addReady(entry);}
    private void applyClaim(Event e){var f=e.fields();var old=Objects.requireNonNull(entries.get(id(f.get(0))));if(old.state()!=State.READY)throw new IllegalStateException("job not ready");removeReady(old);var next=new Entry(old.job(),State.CLAIMED,old.due(),number(f,1),number(f,2),number(f,3));entries.put(old.job().id(),next);expiry.add(new Due(next.expiry(),old.job().id()));clock=Math.max(clock,number(f,4));cursor=old.job().tower();}
    private void applyRetry(Event e){var f=e.fields();var old=Objects.requireNonNull(entries.get(id(f.get(0))));if(old.state()!=State.CLAIMED)throw new IllegalStateException("job not claimed");expiry.remove(new Due(old.expiry(),old.job().id()));var next=new Entry(old.job(),State.READY,number(f,1),old.generation(),0,0);entries.put(old.job().id(),next);addReady(next);clock=Math.max(clock,number(f,2));}
    private void applyAck(Event e){var f=e.fields();var old=Objects.requireNonNull(entries.get(id(f.get(0))));if(old.state()!=State.CLAIMED)throw new IllegalStateException("job not claimed");expiry.remove(new Due(old.expiry(),old.job().id()));entries.put(old.job().id(),new Entry(old.job(),State.ACKED,old.due(),old.generation(),old.boot(),old.expiry()));clock=Math.max(clock,number(f,1));}
    private void applyBoot(Event e){boot=number(e.fields(),0); // prior processing permits invalid; physical fences not touched
        for(var d:new ArrayList<>(expiry)){var old=entries.get(d.id());var next=new Entry(old.job(),State.READY,Math.max(old.due(),clock),old.generation(),0,0);entries.put(d.id(),next);addReady(next);}expiry.clear();}
    /** Call once after journal replay; no tick processing before boot fencing. */
    public void startBoot(){j.requireHealthy();if(started)throw new IllegalStateException("already booted");j.commit(Event.of("job.boot.v1",Math.addExact(boot,1)));started=true;}
    private void requireStarted(){j.requireHealthy();if(!started)throw new IllegalStateException("boot required");}
    public long processingTick(){requireStarted();return clock;}
    private void tick(long tick){requireStarted();if(tick<clock)throw new IllegalArgumentException("processing clock backwards");clock=tick;}
    public boolean schedule(Job job){return j.execute(()->planSchedule(job));}
    public Transition<Boolean> planSchedule(Job job){j.requirePlanning();requireStarted();if(managedNamespace(job.id()))throw new IllegalArgumentException("managed job requires managed admission");var old=entries.get(job.id());if(old!=null){if(!old.job().equals(job))throw new IllegalArgumentException("job ID reused");return Transition.done(false);}return Transition.of(true,Event.of("job.schedule.v1",job.id().value(),job.tower().value(),job.initialDue(),job.kind()));}
    /** Bulk admission of independent, already validated jobs; no duplicate IDs in one request. */
    public Transition<Integer> planScheduleBatch(List<Job> jobs) {
        j.requirePlanning();
        requireStarted();
        checkBatchSize(jobs.size());
        Set<OperationId> seen = new HashSet<>();
        List<Event> events = new ArrayList<>();
        for (Job job : jobs) {
            if (managedNamespace(job.id())) throw new IllegalArgumentException("managed job requires managed admission");
            if (!seen.add(job.id())) throw new IllegalArgumentException("duplicate batch job ID");
            var old = entries.get(job.id());
            if (old != null) {
                if (!old.job().equals(job)) throw new IllegalArgumentException("job ID reused");
                continue;
            }
            events.add(Event.of("job.schedule.v1", job.id().value(), job.tower().value(),
                    job.initialDue(), job.kind()));
        }
        return Transition.of(events.size(), events);
    }

    private static final int MAX_BATCH = 64;
    private static void checkBatchSize(int size) {
        if (size < 0 || size > MAX_BATCH) throw new IllegalArgumentException("batch limit 64");
    }

    /** Round-robin bounded selection, at most one candidate per tower visit.
     *  Only logical job claims are batched; no physical mutations or safety fences. */
    public List<Claim> claimBatch(long tick, int maxClaims, int scanBudget, long ttl) {
        return j.execute(() -> planClaimBatch(tick, maxClaims, scanBudget, ttl));
    }
    public Transition<List<Claim>> planClaimBatch(long tick, int maxClaims, int scanBudget, long ttl) {
        j.requirePlanning();
        checkBatchSize(maxClaims);
        if (scanBudget < 0 || scanBudget > 128 || ttl <= 0) throw new IllegalArgumentException();
        tick(tick);
        if (maxClaims == 0 || scanBudget == 0 || towers.isEmpty()) return Transition.done(List.of());
        long end = Math.addExact(tick, ttl);
        Map<TowerId, Iterator<Due>> iterators = new HashMap<>();
        List<Claim> claims = new ArrayList<>();
        List<Event> events = new ArrayList<>();
        TowerId visited = cursor;
        for (int scanned = 0; scanned < scanBudget && claims.size() < maxClaims; scanned++) {
            TowerId next = visited == null ? towers.first() : towers.higher(visited);
            if (next == null) next = towers.first();
            visited = next;
            Iterator<Due> it = iterators.computeIfAbsent(next, t -> ready.get(t).iterator());
            if (!it.hasNext()) continue;
            Due due = it.next();
            if (due.tick() > tick) continue;
            Entry old = entries.get(due.id());
            long generation = Math.addExact(old.generation(), 1);
            claims.add(new Claim(old.job(), boot, generation, end));
            events.add(Event.of("job.claim.v1", due.id().value(), generation, boot, end, tick));
        }
        final TowerId lastVisited = visited;
        return Transition.of(List.copyOf(claims), events).after(() -> cursor = lastVisited);
    }

    /** Acknowledge only current, unexpired claims. Stale claims never create events.
     *  Callers must already have committed the job's required effects; ACK is not an effect receipt. */
    public int acknowledgeBatch(List<Claim> claims, long tick) { return j.execute(() -> planAcknowledgeBatch(claims, tick)); }
    public Transition<Integer> planAcknowledgeBatch(List<Claim> claims, long tick) {
        j.requirePlanning();
        checkBatchSize(claims.size());
        tick(tick);
        Set<OperationId> seen = new HashSet<>();
        List<Event> events = new ArrayList<>();
        for (Claim claim : claims) {
            if (!seen.add(claim.job().id())) throw new IllegalArgumentException("duplicate batch claim ID");
            if (valid(claim, tick)) events.add(Event.of("job.ack.v1", claim.job().id().value(), tick));
        }
        return Transition.of(events.size(), events);
    }

    public Optional<Entry> entry(OperationId id){requireStarted();return Optional.ofNullable(entries.get(id));}
    /** A single planned durable claim; bounded tower-head scans. */
    public Transition<Optional<Claim>> planClaimDue(long tick,int scanBudget,long ttl){
        j.requirePlanning();if(scanBudget<0||scanBudget>128||ttl<=0)throw new IllegalArgumentException();tick(tick);
        for(int scanned=0;scanned<scanBudget&&!towers.isEmpty();scanned++){
            TowerId t=cursor==null?towers.first():towers.higher(cursor);if(t==null)t=towers.first();cursor=t;var head=ready.get(t).first();if(head.tick()>tick)continue;
            var old=entries.get(head.id());long gen=Math.addExact(old.generation(),1),end=Math.addExact(tick,ttl);
            return Transition.of(Optional.of(new Claim(old.job(),boot,gen,end)),Event.of("job.claim.v1",head.id().value(),gen,boot,end,tick));
        }return Transition.done(Optional.empty());
    }
    /** JVM wrapper preserves total scan budget; one runtime plan per durable claim. */
    public List<Claim> claimDue(long tick,int budget,int scanBudget,long ttl){
        if(budget<0||scanBudget<0||ttl<=0)throw new IllegalArgumentException();var claimed=new ArrayList<Claim>();
        for(int scanned=0;scanned<scanBudget&&claimed.size()<budget;scanned++){var next=j.execute(()->planClaimDue(tick,1,ttl));next.ifPresent(claimed::add);}
        return List.copyOf(claimed);
    }
    private boolean valid(Claim c,long tick){var e=entries.get(c.job().id());return e!=null&&e.state()==State.CLAIMED&&e.job().equals(c.job())&&e.boot()==boot&&c.boot()==boot&&c.generation()==e.generation()&&c.expiry()==e.expiry()&&tick<e.expiry();}
    public boolean acknowledge(Claim c,long tick){return j.execute(()->planAcknowledge(c,tick));}
    public Transition<Boolean> planAcknowledge(Claim c,long tick){j.requirePlanning();tick(tick);if(!valid(c,tick))return Transition.done(false);return Transition.of(true,Event.of("job.ack.v1",c.job().id().value(),tick));}
    public boolean retry(Claim c,long tick,long nextDue){return j.execute(()->planRetry(c,tick,nextDue));}
    public Transition<Boolean> planRetry(Claim c,long tick,long nextDue){j.requirePlanning();if(nextDue<=tick)throw new IllegalArgumentException("retry needs future wakeup");tick(tick);if(!valid(c,tick))return Transition.done(false);return Transition.of(true,Event.of("job.retry.v1",c.job().id().value(),nextDue,tick));}
    public Transition<Boolean> planReclaimExpired(long tick){j.requirePlanning();tick(tick);if(expiry.isEmpty()||expiry.first().tick()>tick)return Transition.done(false);var d=expiry.first();return Transition.of(true,Event.of("job.retry.v1",d.id().value(),tick,tick));}
    public int reclaimExpired(long tick,int budget){if(budget<0)throw new IllegalArgumentException();int n=0;while(n<budget&&j.execute(()->planReclaimExpired(tick)))n++;return n;}
}
