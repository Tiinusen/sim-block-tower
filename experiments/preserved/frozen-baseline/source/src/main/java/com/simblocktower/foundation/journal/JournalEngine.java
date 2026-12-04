package com.simblocktower.foundation.journal;
import java.io.IOException;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;
import java.nio.file.Path;
/** Single reducer owner. In async mode only the disk worker calls append; install occurs on owner tick. */
public final class JournalEngine implements AutoCloseable {
    private final JournalStore store;
    private final Thread owner=Thread.currentThread();
    private final Map<String,Consumer<Event>> reducers=new HashMap<>();
    private final Map<String, Consumer<Event>> checkpointReducers = new HashMap<>();
    private final Map<String, CheckpointModule> modules = new LinkedHashMap<>();
    private final Set<List<String>> emptyExtensionPredecessors = new HashSet<>();
    private final List<Consumer<List<Event>>> transactionValidators = new ArrayList<>();
    private static final String MANIFEST = "snapshot.modules.v1";
    private boolean opened,faulted,busy,closed,planning,async,validating;
    private long sequence;
    public JournalEngine(JournalStore store){this.store=Objects.requireNonNull(store);}
    public void register(String kind,Consumer<Event> reducer){checkThread();if(opened||MANIFEST.equals(kind)||checkpointReducers.containsKey(kind)||reducers.putIfAbsent(kind,Objects.requireNonNull(reducer))!=null)throw new IllegalStateException("duplicate/late reducer");}
    public void registerModule(CheckpointModule module) {
        checkThread();
        if (opened || modules.containsKey(module.name()) || module.events().containsKey(MANIFEST) || module.restore().containsKey(MANIFEST)) throw new IllegalStateException("duplicate/late module");
        for (String kind : module.events().keySet())
            if (reducers.containsKey(kind) || checkpointReducers.containsKey(kind) || module.restore().containsKey(kind))
                throw new IllegalStateException("duplicate event kind: " + kind);
        for (String kind : module.restore().keySet())
            if (reducers.containsKey(kind) || checkpointReducers.containsKey(kind))
                throw new IllegalStateException("duplicate checkpoint kind: " + kind);
        reducers.putAll(module.events());
        checkpointReducers.putAll(module.restore());
        modules.put(module.name(), module);
    }
    /** Cross-module invariants are checked on planned frames and on ordinary replay, before any reducer runs. */
    public void registerTransactionValidator(Consumer<List<Event>> validator) {
        checkThread();if(opened||closed)throw new IllegalStateException("late transaction validator");
        transactionValidators.add(Objects.requireNonNull(validator));
    }
    private void validateTransaction(List<Event> events){if(validating)throw new IllegalStateException("nested validation");validating=true;try{for(var validator:transactionValidators)validator.accept(events);}finally{validating=false;}}
    /** Read-only pre-frame state access, including during replay before the root is healthy. */
    public void requireFrameValidation(){checkThread();if(!validating||faulted||closed)throw new IllegalStateException("frame validation only");}
    /** Check the frozen composition contract before opening or registering migrations. */
    public void requireModuleManifest(List<String> expected){
        checkThread();
        if(opened||closed||!List.copyOf(modules.keySet()).equals(expected))throw new IllegalStateException("module registration differs from reviewed manifest");
    }
    /** Explicit compatibility for a known, unchanged prefix whose newly added modules start empty.
     * Not a generic schema migration. Register only reviewed predecessor manifests. */
    public void allowEmptyExtension(List<String> predecessor) {
        checkThread();
        List<String> current = List.copyOf(modules.keySet());
        if (opened || predecessor.isEmpty() || predecessor.size() >= current.size()
                || !current.subList(0, predecessor.size()).equals(predecessor))
            throw new IllegalArgumentException("invalid additive predecessor manifest");
        emptyExtensionPredecessors.add(List.copyOf(predecessor));
    }
    private Set<String> restoreKinds(List<String> manifest) {
        if (!manifest.equals(List.copyOf(modules.keySet())) && !emptyExtensionPredecessors.contains(manifest))
            throw new IllegalStateException("checkpoint module manifest mismatch; migration required");
        var kinds = new HashSet<String>();
        for (String name : manifest) kinds.addAll(modules.get(name).restore().keySet());
        return kinds;
    }
    private void requireCheckpointCoverage() {
        long covered = modules.values().stream().mapToLong(m -> m.events().size()).sum();
        if (covered != reducers.size() || modules.isEmpty())
            throw new IllegalStateException("checkpoint coverage incomplete");
    }
    /** Lifecycle/headless only. Exports a new independent file; never overwrites live history. */
    public void exportCheckpoint(Path target) throws IOException {
        requireHealthy();
        if (async || planning) throw new IllegalStateException("checkpoint export requires synchronous maintenance root");
        requireCheckpointCoverage();
        try (Stream<Event> events = Stream.concat(Stream.of(new Event(MANIFEST, List.copyOf(modules.keySet()))), modules.values().stream().flatMap(m -> m.snapshot().get().map(e -> {
            if (!m.restore().containsKey(e.kind())) throw new IllegalStateException("foreign snapshot event: " + e.kind());
            return e;
        })))) {
            FileJournal.writeCheckpoint(target, sequence, events.iterator());
        }
    }
    public void open() throws IOException {
        checkThread();if(opened||closed)throw new IllegalStateException("already open");
        try {
            boolean[] snapshotStarted = {false}, manifestSeen = {false};
            Set<String> allowedRestore = new HashSet<>();
            store.replayState(base -> {
                requireCheckpointCoverage();
                if (sequence != 0 || base < 1) throw new IllegalStateException("invalid checkpoint base");
                sequence = base;
                snapshotStarted[0] = true;
            }, event -> {
                if (MANIFEST.equals(event.kind())) {
                    if (manifestSeen[0]) throw new IllegalStateException("duplicate checkpoint manifest");
                    allowedRestore.addAll(restoreKinds(event.fields()));
                    manifestSeen[0] = true;
                    return;
                }
                if (!manifestSeen[0]) throw new IllegalStateException("checkpoint manifest missing");
                var restore = checkpointReducers.get(event.kind());
                if (restore == null || !allowedRestore.contains(event.kind())) throw new IllegalStateException("unknown checkpoint schema: " + event.kind());
                restore.accept(event);
            }, tx -> {
                if (snapshotStarted[0] && !manifestSeen[0]) throw new IllegalStateException("checkpoint manifest missing");
                if (tx.sequence() != Math.addExact(sequence, 1)) {
                    throw new IllegalStateException("sequence gap");
                }
                validateTransaction(tx.events());
                for (Event event : tx.events()) apply(event);
                sequence = tx.sequence();
            });
            if (snapshotStarted[0] && !manifestSeen[0]) throw new IllegalStateException("checkpoint manifest missing");
            opened = true;
        }
        catch(IOException|RuntimeException e){faulted=true;throw e;}
    }
    private void apply(Event event){var r=reducers.get(event.kind());if(r==null)throw new IllegalStateException("unknown schema: "+event.kind());r.accept(event);}
    public void checkThread(){if(Thread.currentThread()!=owner)throw new IllegalStateException("server-thread only");}
    public boolean healthy(){checkThread();return opened&&!faulted&&!closed;}
    public boolean idle(){return healthy()&&!busy&&!planning;}
    public void requireHealthy(){if(!healthy()||busy)throw new IllegalStateException("journal unavailable or commit pending");}
    public void requirePlanning(){requireHealthy();if(!planning)throw new IllegalStateException("transition must run inside command lane");}
    public long sequence(){checkThread();return sequence;}
    <T> Transition<T> plan(Supplier<Transition<T>> command){requireHealthy();if(planning)throw new IllegalStateException("nested planning");planning=true;try{var result=Objects.requireNonNull(command.get());validateTransaction(result.events());return result;}finally{planning=false;}}
    JournalStore.Transaction begin(Transition<?> p){requireHealthy();if(planning||p.events().isEmpty()||p.events().size()>1024)throw new IllegalArgumentException("transaction size/state");for(Event e:p.events())if(!reducers.containsKey(e.kind()))throw new IllegalArgumentException("unknown event");var tx=new JournalStore.Transaction(Math.addExact(sequence,1),p.events());busy=true;return tx;}
    void appendOnDisk(JournalStore.Transaction tx)throws IOException{store.append(tx);}
    void install(JournalStore.Transaction tx,Transition<?> p){checkThread();if(!busy||!healthy()||tx.sequence()!=Math.addExact(sequence,1))throw new IllegalStateException("invalid completion");try{for(Event e:tx.events())apply(e);sequence=tx.sequence();busy=false;p.afterInstall().run();}catch(RuntimeException e){fence();throw e;}}
    void finishNoWrite(Transition<?> p){requireHealthy();p.afterInstall().run();}
    public void fence(){checkThread();faulted=true;busy=false;}
    public <T> T execute(Supplier<Transition<T>> command){checkThread();if(async||planning)throw new IllegalStateException("sync execution disabled in runtime");var p=plan(command);if(p.events().isEmpty()){finishNoWrite(p);return p.value();}var tx=begin(p);try{appendOnDisk(tx);install(tx,p);return p.value();}catch(IOException|RuntimeException e){fence();throw new IllegalStateException("COMMIT_UNKNOWN; journal fenced",e);}}
    public void commit(Event... events){commit(List.of(events));}
    public void commit(List<Event> events){execute(()->Transition.of(null,events));}
    public AsyncCommandLane enableAsync(int capacity){return enableAsync(capacity,180_000);}
    public AsyncCommandLane enableAsync(int capacity,long timeoutMillis){requireHealthy();if(async||planning)throw new IllegalStateException("already async");var lane=new AsyncCommandLane(this,capacity,timeoutMillis);async=true;return lane;}
    void abandonAsync(){checkThread();fence();closed=true;}
    void closeAbandonedDisk()throws IOException{store.close();}
    @Override public void close() throws IOException{checkThread();if(async||busy)throw new IllegalStateException("close through async lane after drain");closeStore();}
    void closeAsyncStore()throws IOException{checkThread();if(busy)throw new IllegalStateException("pending commit");closeStore();}
    private void closeStore()throws IOException{if(!closed){closed=true;store.close();}}
}
