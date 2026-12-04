package com.simblocktower.neoforge;

import com.simblocktower.foundation.business.RoomInputInbox;
import com.simblocktower.foundation.business.RoomVolumeReadback;
import com.simblocktower.foundation.journal.SaveIdentity;
import java.util.*;

/** Opt-in bounded physical Post producer for explicitly reviewed, commissioned room profiles.
 * Uses the existing no-load world port, inbox and driver. Optional explicit experimental coverage,
 * reviewed profiles only, no physical writes. A missed input quarantines this resolver, not other towers.
 * The per-Post cell bound is a diagnostic/composition limit, NOT a measured production TPS budget. */
public final class RoomInputProducer {
    /** Explicitly bound, session-local observation adapter; no default offline grant. */
    public interface CoverageObserver extends RoomInputInbox.Continuity {
        boolean boundTo(RoomVolumeReadback profile);
        void sample(long post,long raw);
        default boolean supportsStoredInput(){return false;}
        default void acceptStored(StoredRoomReader.Sample sample,SaveIdentity.WorldBoundary boundary){throw new IllegalStateException("stored observation not reviewed");}
        default void reset(){}
    }
    /** Fresh, resource-free observer per attachment; never reuse an old session or a different
     * profile. No world reads, leases or callback registrations in the factory. */
    @FunctionalInterface public interface CoverageFactory {CoverageObserver create(RoomVolumeReadback profile);}
    private static final int MAX_CELLS=4096;
    private static final class Scope {
        final RoomVolumeReadback profile;final RoomInputInbox.Source source;final CoverageObserver coverage;final NeoForgeCellPort.WatchLease watch;long queued,unchanged,incomplete,refused,unreadableSkips,recoveries;
        Scope(RoomVolumeReadback p,RoomInputInbox.Source s,CoverageObserver c,NeoForgeCellPort.WatchLease w){profile=p;source=s;coverage=c;watch=w;}
    }
    public record Metrics(int cells,boolean gap,long queued,long unchanged,long incomplete,long refused,long unreadableSkips){}
    private final ServerFoundationRuntime runtime;private final RoomInputInbox inbox;private final Thread owner=Thread.currentThread();
    private final NavigableMap<UUID,Scope> scopes=new TreeMap<>();private int cells;private boolean closed;private final CoverageFactory factory;
    private StoredStartup storedStartup;
    RoomInputProducer(ServerFoundationRuntime runtime,RoomInputInbox inbox,CoverageFactory factory){this.runtime=Objects.requireNonNull(runtime);this.inbox=Objects.requireNonNull(inbox);this.factory=factory;}
    public void register(UUID room,RoomVolumeReadback profile){
        idle();CoverageObserver coverage=factory==null?null:factory.create(profile);
        if(factory!=null&&coverage==null)throw new IllegalStateException("coverage factory refused");
        register(room,profile,coverage);
    }
    public void register(UUID room,RoomVolumeReadback profile,CoverageObserver coverage){
        idle();Objects.requireNonNull(room);Objects.requireNonNull(profile);int n=profile.expected().size();
        if(scopes.containsKey(room)||n>MAX_CELLS-cells)throw new IllegalArgumentException("producer profile budget/duplicate");
        var intent=runtime.root.commissioning.view(profile.profile().section().id()).orElseThrow().intent();
        if(!intent.room().equals(room)||!profile.boundToWorld(runtime.port)||coverage!=null&&!coverage.boundTo(profile))throw new IllegalArgumentException("foreign room/physical port/coverage observer");
        // All-or-nothing physical lease; undo it if the canonical logical binding refuses.
        var watch=runtime.port.retainAll(profile.expected().keySet());RoomInputInbox.Source source;
        try{source=coverage==null?inbox.register(profile):inbox.register(profile,coverage);}catch(RuntimeException ex){try{if(coverage!=null)coverage.reset();}finally{watch.close();}throw ex;}
        scopes.put(room,new Scope(profile,source,coverage,watch));cells+=n;
    }
    /** Optional live attachment of newly committed reviews. Does not recreate an explicitly
     * detached unchanged generation, and never creates coverage or historical input. */
    private final Map<UUID,Long> attemptedGenerations=new HashMap<>();
    // Only the bounded reviewed profiles that have an operational receipt but not yet
    // a physical one. Retry once after the canonical build owner reports completion.
    private record DeferredProjection(com.simblocktower.foundation.business.RoomInputBook.BoundProfile binding,long generation){}
    private final Map<UUID,DeferredProjection> deferredProjections=new HashMap<>();
    private long catalogRevision=-1,catalogPasses;
    private List<Restore> lastLiveRestore=List.of();
    void enableLiveAttachment(){idle();if(catalogRevision>=0)throw new IllegalStateException("live attachment already enabled");
        catalogRevision=runtime.root.roomInputs.profileCatalogRevision();
        for(var b:runtime.root.roomInputs.boundProfiles())attemptedGenerations.put(b.section(),runtime.root.roomInputs.profileState(b.section()).orElseThrow().generation());
    }
    void reconcileCommittedProfiles(){
        owner();if(catalogRevision<0||!runtime.lane.idle()||!runtime.root.healthy())return;
        long revision=runtime.root.roomInputs.profileCatalogRevision();if(revision==catalogRevision)return;
        var active=new HashSet<UUID>();var results=new ArrayList<Restore>();
        for(var b:runtime.root.roomInputs.boundProfiles()){
            active.add(b.section());long generation=runtime.root.roomInputs.profileState(b.section()).orElseThrow().generation();
            if(Objects.equals(attemptedGenerations.get(b.section()),generation))continue;
            results.add(new Restore(b.section(),b.room(),restoreOne(b)));attemptedGenerations.put(b.section(),generation);
        }
        attemptedGenerations.keySet().retainAll(active);deferredProjections.keySet().retainAll(active);lastLiveRestore=List.copyOf(results);catalogRevision=revision;catalogPasses++;
    }
    /** Called at the driver's committed boundary as well as ordinary idle Posts. The normal
     * advancing clock may never present an idle lane at the beginning of a Post. */
    void committedMaintenance(){
        reconcileCommittedProfiles();if(catalogRevision<0)return;
        attachCompletedProjections();
        for(var s:scopes.values()){
            if(!s.source.needsRecovery()||!s.watch.allMayReadEntityCells())continue;
            if(s.source.refreshForFutureInput())s.recoveries++;
        }
    }
    public long recoveries(UUID room){owner();return Objects.requireNonNull(scopes.get(room)).recoveries;}
    public record LiveAttachmentMetrics(long catalogPasses,List<Restore> lastResults,int rememberedGenerations){}
    public LiveAttachmentMetrics liveAttachmentMetrics(){owner();return new LiveAttachmentMetrics(catalogPasses,lastLiveRestore,attemptedGenerations.size());}
    public enum RestoreStatus { BOUND, ALREADY_BOUND, MATERIALIZATION_PENDING, LOGICAL_DEPENDENCY_CHANGED, ADMISSION_REFUSED }
    public record Restore(UUID section,UUID room,RestoreStatus status){}
    /** Restore only durable reviewed recipes, never inferred profiles or old coverage objects.
     * A stale scope remains guarded by RoomInputBook even when no adapter source can be attached.
     * Called once at startup and optionally at an explicit idle recovery boundary, never each tick. */
    public List<Restore> restoreBoundProfiles(){
        idle();var results=new ArrayList<Restore>();for(var b:runtime.root.roomInputs.boundProfiles())results.add(new Restore(b.section(),b.room(),restoreOne(b)));return List.copyOf(results);
    }
    private RestoreStatus restoreOne(com.simblocktower.foundation.business.RoomInputBook.BoundProfile b){
        var existing=scopes.get(b.room());if(existing!=null)return existing.profile.profileIdentity().equals(b.identity())?RestoreStatus.ALREADY_BOUND:RestoreStatus.ADMISSION_REFUSED;
        var p=runtime.root.roomInputs.resolveBoundProfile(b.section(),runtime.port);
        if(p.isEmpty()&&runtime.root.commissioning.operationalReceipt(b.section()).isPresent()&&!runtime.root.builds.summary(b.section()).allSpecifiedCellsVerified()){
            long generation=runtime.root.roomInputs.profileState(b.section()).orElseThrow().generation();deferredProjections.put(b.section(),new DeferredProjection(b,generation));return RestoreStatus.MATERIALIZATION_PENDING;
        }
        deferredProjections.remove(b.section());if(p.isEmpty())return RestoreStatus.LOGICAL_DEPENDENCY_CHANGED;
        try{register(b.room(),p.get());return RestoreStatus.BOUND;}catch(IllegalArgumentException|IllegalStateException ex){return RestoreStatus.ADMISSION_REFUSED;}
    }
    private void attachCompletedProjections(){
        var ready=new ArrayList<com.simblocktower.foundation.business.RoomInputBook.BoundProfile>();
        for(var it=deferredProjections.entrySet().iterator();it.hasNext();){var entry=it.next();var deferred=entry.getValue();var state=runtime.root.roomInputs.profileState(entry.getKey()).orElse(null);
            if(state==null||!state.active()||state.generation()!=deferred.generation()||!state.identity().equals(deferred.binding().identity())){it.remove();continue;}
            if(runtime.root.builds.summary(entry.getKey()).allSpecifiedCellsVerified()){ready.add(deferred.binding());it.remove();}
        }
        for(var b:ready)restoreOne(b);
    }
    /** One bounded startup acquisition queue, using the existing producer's leases and input
     * sources. Exact reviewed scope identities only. Admission is an explicit test/composition
     * decision; it does not establish full vanilla/BE/body/service closure by itself. */
    void enableStoredStartup(Set<String> reviewedScopes){
        idle();if(storedStartup!=null)throw new IllegalStateException("stored startup already configured");
        storedStartup=new StoredStartup(Set.copyOf(reviewedScopes));
    }
    public record StoredStartupMetrics(int queued,boolean reading,long handedOff,long refused,boolean matchedBoundary){}
    public Optional<StoredStartupMetrics> storedStartupMetrics(){owner();return Optional.ofNullable(storedStartup).map(StoredStartup::metrics);}
    private record StartupRequest(UUID room,Scope scope,String digest){}
    private final class StoredStartup implements AutoCloseable {
        final ArrayDeque<StartupRequest> queue=new ArrayDeque<>();final SaveIdentity.WorldBoundary boundary;final StoredRoomReader reader;final Set<String> reviewed;
        StartupRequest reading;long handedOff,refused;
        StoredStartup(Set<String> reviewed){
            this.reviewed=reviewed;boundary=runtime.root.saveIdentity.matchedStartupBoundary().orElse(null);reader=new StoredRoomReader(runtime.level(),runtime.port);
            var manifest=runtime.matchedStoredEvidence();
            if(boundary!=null)for(var e:scopes.entrySet())if(approved(e.getValue())){
                var digest=manifest.get(scopeKey(e.getValue()));if(digest==null)refused++;else queue.add(new StartupRequest(e.getKey(),e.getValue(),digest));}
        }
        boolean approved(Scope s){return reviewed.contains(s.profile.profileIdentity())&&s.coverage!=null&&s.coverage.supportsStoredInput();}
        void post(long raw){
            if(reading==null){if(queue.isEmpty()||reader.busy())return;reading=queue.removeFirst();
                if(!currentRequest()||!reader.begin(reading.scope().profile)){refused++;reading=null;return;}}
            var status=reader.poll();if(status==StoredRoomReader.Status.READING)return;
            if(status==StoredRoomReader.Status.COMPLETE){
                var scope=reading.scope();if(currentRequest()&&!scope.source.inputGap()&&!scope.source.freshInputTime(raw))return;
                var sample=reader.takeSample();if(currentRequest()&&!scope.source.inputGap()&&sample.filter(this::matchesRequest).isPresent()){
                    scope.coverage.acceptStored(sample.orElseThrow(),boundary);handedOff++;
                }else refused++;
            }else refused++;
            reading=null;
        }
        private boolean currentRequest(){return scopes.get(reading.room())==reading.scope();}
        private boolean matchesRequest(StoredRoomReader.Sample s){return s.current(runtime.port)&&s.blockEntities().isEmpty()&&!s.embeddedEntities()&&StoredRoomReader.fingerprintDigest(s.fingerprints()).equals(reading.digest());}
        StoredStartupMetrics metrics(){return new StoredStartupMetrics(queue.size(),reading!=null,handedOff,refused,boundary!=null);}
        /** Lifecycle stop only. Drop unfinished startup work, then acquire fresh evidence for
         * this exact final journal boundary. No force-load, new room fact or physical write. */
        Map<String,String> evidence(long deadline){
            queue.clear();reading=null;var evidence=new TreeMap<String,String>();
            if(!settleReader(deadline))return evidence;
            for(var s:scopes.values()){
                if(System.nanoTime()>=deadline||Thread.currentThread().isInterrupted())break;
                if(!approved(s))continue;var condition=s.source.sealCondition();if(condition.isEmpty())continue;
                var values=shutdownRead(s,deadline);if(values.isEmpty())continue;
                var observed=s.profile.inspectFingerprints(values.orElseThrow()).status();
                if(condition.filter(c->c==storedCondition(observed)).isPresent()&&s.source.sealCondition().equals(condition))evidence.put(scopeKey(s),StoredRoomReader.fingerprintDigest(values.orElseThrow()));
            }
            return Map.copyOf(evidence);
        }
        private Optional<Map<com.simblocktower.foundation.core.Ids.CellKey,String>> shutdownRead(Scope s,long deadline){
            if(s.watch.allMayReadEntityCells())return runtime.port.noBlockEntities(s.profile.expected().keySet())?StoredRoomReader.loadedFingerprints(runtime.port,s.profile):Optional.empty();
            if(reader.busy()||!reader.begin(s.profile))return Optional.empty();
            while(reader.status()==StoredRoomReader.Status.READING){if(!awaitPoll(deadline))return Optional.empty();}
            return reader.takeSample().filter(v->v.current(runtime.port)&&v.blockEntities().isEmpty()&&!v.embeddedEntities()).map(StoredRoomReader.Sample::fingerprints);
        }
        private boolean settleReader(long deadline){while(reader.busy()){
            if(reader.status()==StoredRoomReader.Status.COMPLETE){reader.takeSample();continue;}
            if(!awaitPoll(deadline))return false;
        }return true;}
        private boolean awaitPoll(long deadline){
            if(System.nanoTime()>=deadline||Thread.currentThread().isInterrupted())return false;reader.poll();
            if(reader.status()==StoredRoomReader.Status.READING||reader.busy()&&reader.status()!=StoredRoomReader.Status.COMPLETE)try{Thread.sleep(1);}catch(InterruptedException ex){Thread.currentThread().interrupt();return false;}
            return true;
        }
        @Override public void close(){queue.clear();reader.close();reading=null;}
    }
    private String scopeKey(Scope s){var generation=runtime.root.roomInputs.profileState(s.profile.profile().section().id()).orElseThrow().generation();return WorldSaveMarker.scopeKey(s.profile.profileIdentity(),generation);}
    private static com.simblocktower.foundation.business.RoomInputBook.Condition storedCondition(RoomVolumeReadback.Status status){return switch(status){case MATCH->com.simblocktower.foundation.business.RoomInputBook.Condition.FUNCTIONAL;case FINGERPRINT_CHANGED->com.simblocktower.foundation.business.RoomInputBook.Condition.BLOCKED;default->null;};}
    Map<String,String> collectSealEvidence(long deadline){idle();return storedStartup==null?Map.of():storedStartup.evidence(deadline);}
    /** Fresh current profile available to the existing driver; unresolved observation loss is
     * not equivalent to an untracked legacy room. Inbox still owns the original section scope. */
    public Optional<RoomVolumeReadback> profile(UUID room){owner();var s=scopes.get(room);return s==null||s.source.inputGap()?Optional.empty():Optional.of(s.profile);}
    void post(long raw){
        owner();if(closed)throw new IllegalStateException("producer closed");
        if(storedStartup!=null)storedStartup.post(raw);
        for(var s:scopes.values()){
            if(s.coverage!=null)s.coverage.sample(runtime.posts(),raw);
            var result=capture(s,raw);
            if(result==RoomInputInbox.Offer.INCOMPLETE&&s.coverage!=null&&s.coverage.at(raw).filter(c->c.presence()==RoomInputInbox.CoveragePresence.LIVE).isPresent())s.coverage.reset();
            switch(result){
                case QUEUED -> s.queued++;
                case UNCHANGED -> s.unchanged++;
                case INCOMPLETE -> s.incomplete++;
                default -> s.refused++;
            }
        }
    }
    private RoomInputInbox.Offer capture(Scope s,long raw){
        if(s.watch.mayReadEntityCells())return s.source.captureChanged(raw);
        s.unreadableSkips++;return s.source.captureStored(raw);
    }
    /** Explicit new binding at a committed idle boundary, after old captures are consumed.
     * No retroactive repair of missed input, no automatic reprofile. */
    public boolean rebind(UUID room){
        idle();var s=Objects.requireNonNull(scopes.get(room),"unknown room");

        return completeReadback(s)&&s.source.refresh();
    }
    private static boolean completeReadback(Scope s){var status=s.profile.completeCheck(s.profile.profile().section()).status();return status==RoomVolumeReadback.Status.MATCH||status==RoomVolumeReadback.Status.FINGERPRINT_CHANGED;}
    /** Stop observing this room at a committed idle boundary, never discard pending input.
     * Known facts stay durable; pre-fact scopes keep a bounded fail-closed marker in the inbox.
     * Registration can later establish a fresh logical and physical binding. */
    public boolean unregister(UUID room){
        idle();var s=scopes.get(room);if(s==null){deferredProjections.values().removeIf(d->d.binding().room().equals(room));return true;}if(s.source.pendingSamples()!=0)return false;
        s.source.close();s.watch.close();scopes.remove(room);cells-=s.profile.expected().size();return true;
    }
    public record Budget(int scopes,int cellReferences,NeoForgeCellPort.WatchMetrics watches){}
    public Budget budget(){owner();return new Budget(scopes.size(),cells,runtime.port.watchMetrics());}
    public Metrics metrics(UUID room){owner();var s=Objects.requireNonNull(scopes.get(room));return new Metrics(s.profile.expected().size(),s.source.inputGap(),s.queued,s.unchanged,s.incomplete,s.refused,s.unreadableSkips);}
    private void owner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("producer owner only");}
    private void idle(){owner();if(closed||!runtime.lane.idle()||!runtime.root.healthy())throw new IllegalStateException("producer requires idle runtime");}
    void close(){owner();if(closed)return;idle();if(storedStartup!=null)storedStartup.close();inbox.close();deferredProjections.clear();for(var s:scopes.values())s.watch.close();scopes.clear();cells=0;closed=true;}
}
