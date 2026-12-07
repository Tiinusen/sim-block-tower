package com.simblocktower.foundation.world;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.application.EffectOutbox;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.resources.ResourceCoordinator;
import java.util.function.LongSupplier;
import java.util.*;
/** Single physical cell writer. Receipt and outbox committed together. Historical receipt is not a current-world certificate. */
public final class WorldMutationGateway {
    public enum Phase { PREPARED, ATTEMPTED, VERIFIED, QUARANTINED, SUPERSEDED }
    public enum Code { ACCEPTED, PENDING, COMPLETED, REJECTED, QUARANTINED, UNKNOWN }
    public record Result(Code code,String reason){}
    public record Cell(TowerId owner,long revision,String expected,boolean quarantined){}
    public record Entry(MutationIntent intent,Phase phase,String reason){}
    private final JournalEngine j;
    private final EffectOutbox outbox;
    private final ResourceCoordinator resources;
    private final LongSupplier clock;
    private final CellInputWatch inputWatches;
    private final Map<CellKey,Cell> cells=new HashMap<>();
    private final Map<OperationId,Entry> operations=new HashMap<>();
    private final Map<CellKey,OperationId> active=new HashMap<>();
    // Same cell authority and active index as ordinary operations. A group never grants
    // independent cell execution. Only a known no-write group can be retried automatically.
    public record GroupEntry(CellGroup intent,Phase phase,String reason){}
    private final Map<OperationId,GroupEntry> groups=new HashMap<>();
    private final Map<OperationId,Map<CellKey,WorldCellsPort.Observation>> liveGroups=new HashMap<>();
    private final Map<OperationId,Reconciliation> reconciliations=new HashMap<>();
    public record Reconciliation(OperationId id,CellKey cell,TowerId owner,long revision,String observed){}
    private boolean stepping;
    public WorldMutationGateway(JournalEngine journal,EffectOutbox outbox,ResourceCoordinator resources,LongSupplier clock){
        j=journal;this.outbox=outbox;this.resources=resources;this.clock=clock;inputWatches=new CellInputWatch(j);resources.installFenceObserver(inputWatches::changed);j.registerModule(new CheckpointModule("world-cells", Map.of("cell.claim.v1", this::applyClaim,
                "cell.stage.v1", this::applyStage, "cell.phase.v1", this::applyPhase,
                "cell.auditFence.v1", this::applyAuditFence, "cell.reconcile.v1", this::applyReconcile,
                "cell.manual.v1",this::applyManual,"cell.group.attempt.v1",this::applyGroupAttempt,"cell.group.phase.v1",this::applyGroupPhase,"cell.group.restore.v1",this::applyGroupRestore),
                Map.of("snapshot.cell.v1", this::restoreCell, "snapshot.cell.operation.v1", this::restoreOperation,
                        "snapshot.cell.reconciliation.v1", this::restoreReconciliation,"snapshot.cell.group.v1",this::restoreGroup), this::snapshot));
    }
    private java.util.stream.Stream<Event> snapshot() {
        var cellEvents = cells.entrySet().stream().map(e -> {
            var k = e.getKey(); var c = e.getValue();
            return Event.of("snapshot.cell.v1", k.dimension(), k.x(), k.y(), k.z(), c.owner().value(),
                    c.revision(), c.expected(), c.quarantined());
        });
        var operationEvents = operations.values().stream().map(e -> {
            var i = e.intent(); var k = i.cell();
            return Event.of("snapshot.cell.operation.v1", i.id().value(), i.tower().value(), k.dimension(), k.x(),
                    k.y(), k.z(), i.expectedRevision(), i.before(), i.after(), e.phase(), e.reason());
        });
        var reconciliationEvents = reconciliations.values().stream().map(r -> {
            var k = r.cell();
            return Event.of("snapshot.cell.reconciliation.v1", r.id().value(), k.dimension(), k.x(), k.y(), k.z(),
                    r.owner().value(), r.revision(), r.observed());
        });
        return java.util.stream.Stream.concat(java.util.stream.Stream.concat(cellEvents, java.util.stream.Stream.concat(operationEvents, reconciliationEvents)),groups.values().stream().map(g->groupEvent("snapshot.cell.group.v1",g)));
    }
    private void restoreCell(Event e) {
        var f = e.fields();
        var c = new Cell(tower(f.get(4)), Long.parseLong(f.get(5)), f.get(6), Boolean.parseBoolean(f.get(7)));
        if (c.revision() < 0 || cells.putIfAbsent(cell(f, 0), c) != null) throw new IllegalStateException("invalid snapshot cell");
    }
    private void restoreOperation(Event e) {
        var f = e.fields();
        var i = new MutationIntent(op(f.get(0)), tower(f.get(1)), cell(f, 2), Long.parseLong(f.get(6)), f.get(7), f.get(8));
        var entry = new Entry(i, Phase.valueOf(f.get(9)), f.get(10));
        var c = cells.get(i.cell());
        if (c == null || !c.owner().equals(i.tower()) || operations.putIfAbsent(i.id(), entry) != null)
            throw new IllegalStateException("invalid snapshot operation");
        if (entry.phase() == Phase.PREPARED || entry.phase() == Phase.ATTEMPTED) {
            if (c.quarantined() || c.revision() != i.expectedRevision() || !c.expected().equals(i.before()) ||
                    active.putIfAbsent(i.cell(), i.id()) != null) throw new IllegalStateException("invalid snapshot active operation");
        }
        // Never restore liveAttempts: a former attempt has no same-boot physical mandate.
    }
    private void restoreReconciliation(Event e) {
        var f = e.fields();
        var r = new Reconciliation(op(f.get(0)), cell(f, 1), tower(f.get(5)), Long.parseLong(f.get(6)), f.get(7));
        if (!cells.containsKey(r.cell()) || (operations.containsKey(r.id())||groups.containsKey(r.id())) || reconciliations.putIfAbsent(r.id(), r) != null)
            throw new IllegalStateException("invalid snapshot reconciliation");
    }
    private static CellKey cell(List<String> f,int i){return new CellKey(f.get(i),Integer.parseInt(f.get(i+1)),Integer.parseInt(f.get(i+2)),Integer.parseInt(f.get(i+3)));}
    private static TowerId tower(String s){return new TowerId(UUID.fromString(s));}
    private static OperationId op(String s){return new OperationId(UUID.fromString(s));}
    private void applyClaim(Event e){var f=e.fields();var c=cell(f,0);if(cells.putIfAbsent(c,new Cell(tower(f.get(4)),0,f.get(5),false))!=null)throw new IllegalStateException("duplicate cell");inputWatches.changed(c);}
    private void applyStage(Event e){var f=e.fields();var i=new MutationIntent(op(f.get(0)),tower(f.get(1)),cell(f,2),Long.parseLong(f.get(6)),f.get(7),f.get(8));if(operations.putIfAbsent(i.id(),new Entry(i,Phase.PREPARED,"INTENT_DURABLE"))!=null||active.putIfAbsent(i.cell(),i.id())!=null)throw new IllegalStateException("duplicate stage");inputWatches.changed(i.cell());}
    private void applyPhase(Event e){var f=e.fields();var id=op(f.get(0));var old=Objects.requireNonNull(operations.get(id));var phase=Phase.valueOf(f.get(1));var i=old.intent();var c=Objects.requireNonNull(cells.get(i.cell()));
        operations.put(id,new Entry(i,phase,f.get(2)));
        if(phase==Phase.VERIFIED){cells.put(i.cell(),new Cell(c.owner(),Math.addExact(c.revision(),1),i.after(),false));active.remove(i.cell(),id);}
        if(phase==Phase.SUPERSEDED)active.remove(i.cell(),id);
        if(phase==Phase.QUARANTINED){cells.put(i.cell(),new Cell(c.owner(),c.revision(),c.expected(),true));active.remove(i.cell(),id);}
        inputWatches.changed(i.cell());
    }
    private void applyAuditFence(Event e){var k=cell(e.fields(),0);var c=Objects.requireNonNull(cells.get(k));cells.put(k,new Cell(c.owner(),c.revision(),c.expected(),true));inputWatches.changed(k);}
    private void applyReconcile(Event e){var f=e.fields();var r=new Reconciliation(op(f.get(0)),cell(f,1),tower(f.get(5)),Long.parseLong(f.get(6)),f.get(7));var c=Objects.requireNonNull(cells.get(r.cell()));if(!c.quarantined()||c.revision()!=r.revision()||active.containsKey(r.cell())||!c.owner().equals(r.owner())||reconciliations.putIfAbsent(r.id(),r)!=null)throw new IllegalStateException("reconcile precondition");cells.put(r.cell(),new Cell(c.owner(),Math.addExact(c.revision(),1),r.observed(),false));inputWatches.changed(r.cell());}
    private void applyManual(Event e){
        var f=e.fields();var r=new Reconciliation(op(f.get(0)),cell(f,1),tower(f.get(5)),Long.parseLong(f.get(6)),f.get(7));
        var c=Objects.requireNonNull(cells.get(r.cell()));
        if(c.quarantined()||c.revision()!=r.revision()||active.containsKey(r.cell())||!c.owner().equals(r.owner())||reconciliations.putIfAbsent(r.id(),r)!=null)
            throw new IllegalStateException("manual adoption precondition");
        cells.put(r.cell(),new Cell(c.owner(),Math.addExact(c.revision(),1),r.observed(),false));inputWatches.changed(r.cell());
    }
    private Event phase(OperationId id,Phase p,String reason){return Event.of("cell.phase.v1",id.value(),p,reason);}
    private static Result result(Code c,String s){return new Result(c,s);}
    private void requireIdle(){j.requireHealthy();if(stepping)throw new IllegalStateException("reentrant world mutation forbidden");}
    public Optional<Entry> operation(OperationId id){j.requireHealthy();return Optional.ofNullable(operations.get(id));}
    public boolean hasActiveWithin(java.util.function.Predicate<CellKey> region){j.requireHealthy();return active.keySet().stream().anyMatch(region);}
    public boolean hasPhysicalFence(CellKey cell){j.requireHealthy();return resources.fenced(cell);}
    public Optional<OperationId> activeOperation(CellKey cell){j.requireHealthy();return Optional.ofNullable(active.get(cell));}
    /** Scope-only logical invalidation; neither a lease nor physical observation. */
    public CellInputWatch.Witness watchInputs(Set<CellKey> cells){return inputWatches.open(cells);}
    public CellInputWatch.Metrics inputWatchMetrics(){return inputWatches.metrics();}
    /** Pre-frame identity for a logical receipt before any physical attempt. No native read. */
    public boolean unusedBaselineForFrame(CellKey key,TowerId tower,long revision,String before,OperationId operation){j.requireFrameValidation();var c=cells.get(key);return c!=null&&!c.quarantined()&&c.owner().equals(tower)&&c.revision()==revision&&c.expected().equals(before)&&!active.containsKey(key)&&!operations.containsKey(operation);}
    /** Historical frame validation only; not a loaded-world observation. */
    public boolean verifiedBaselineForFrame(CellKey key,TowerId owner,String expected){
        j.requireFrameValidation();var c=cells.get(key);return c!=null&&!c.quarantined()&&c.owner().equals(owner)&&c.expected().equals(expected)&&!active.containsKey(key)&&!resources.fencedForFrame(key);
    }
    public Optional<Cell> cellState(CellKey key){j.requireHealthy();return Optional.ofNullable(cells.get(key));}
    private static Transition<Result> done(Code c,String s){return Transition.done(result(c,s));}
    private static Transition<Result> change(Code c,String s,Event... events){return Transition.of(result(c,s),events);}
    private final Map<OperationId,WorldCellsPort.Observation> liveAttempts=new HashMap<>();
    public Result claim(CellKey key,TowerId owner,String expected,WorldCellsPort port){return j.execute(()->planClaim(key,owner,expected,port));}
    public Transition<Result> planClaim(CellKey key,TowerId owner,String expected,WorldCellsPort port){
        j.requirePlanning();requireIdle();Objects.requireNonNull(owner);com.simblocktower.foundation.core.Ids.text(expected);var old=cells.get(key);
        if(old!=null)return old.quarantined()?done(Code.QUARANTINED,"CELL_FENCED"):old.owner().equals(owner)&&old.expected().equals(expected)?done(Code.COMPLETED,"CLAIM_EXISTS_NOT_FRESH_PHYSICAL_PROOF"):done(Code.REJECTED,"CELL_ALREADY_OWNED");
        stepping=true;try{var o=port.observe(key);if(o.availability()==WorldCellsPort.Availability.UNAVAILABLE)return done(Code.PENDING,"UNLOADED");if(!expected.equals(o.fingerprint()))return done(Code.REJECTED,"OBSERVED_BLOCK_MISMATCH");return change(Code.ACCEPTED,"CLAIM_RECORDED",Event.of("cell.claim.v1",key.dimension(),key.x(),key.y(),key.z(),owner.value(),expected));}finally{stepping=false;}
    }
    /** Fresh, authorized no-write observation. May be batched for distinct cells with domain confirmations.
     * This is a historical observation receipt, never permission for an offscreen functional room. */
    public Transition<Result> planConfirmUnchanged(CellKey key,TowerId owner,String target,WorldCellsPort.Observation authorized,WorldCellsPort port){
        j.requirePlanning();requireIdle();Objects.requireNonNull(owner);com.simblocktower.foundation.core.Ids.text(target);
        if(resources.fenced(key)||active.containsKey(key))return done(Code.PENDING,"CELL_BUSY_OR_FENCED");
        stepping=true;try{
            var actual=port.observe(key);
            if(actual.availability()!=WorldCellsPort.Availability.ENTITY_TICKING||!actual.equals(authorized)||!target.equals(actual.fingerprint()))return done(Code.PENDING,"NO_FRESH_MATCHING_READBACK");
            var old=cells.get(key);
            if(old==null)return change(Code.COMPLETED,"FRESH_NO_WRITE_TARGET",Event.of("cell.claim.v1",key.dimension(),key.x(),key.y(),key.z(),owner.value(),target));
            if(old.quarantined()||!old.owner().equals(owner)||!old.expected().equals(target))return done(Code.REJECTED,"CELL_CONFLICT");
            return done(Code.COMPLETED,"FRESH_NO_WRITE_TARGET");
        }finally{stepping=false;}
    }
    public Result stage(MutationIntent i){return j.execute(()->planStage(i));}
    public Transition<Result> planStage(MutationIntent i){
        j.requirePlanning();requireIdle();if(reconciliations.containsKey(i.id())||groups.containsKey(i.id()))return done(Code.REJECTED,"ID_REUSE");var old=operations.get(i.id());if(old!=null)return old.intent().equals(i)?Transition.done(status(i.id())):done(Code.REJECTED,"ID_REUSE");
        var c=cells.get(i.cell());if(c==null||!c.owner().equals(i.tower()))return done(Code.REJECTED,"OTHER_OR_UNKNOWN_OWNER");
        if(c.quarantined())return done(Code.QUARANTINED,"CELL_FENCED");if(c.revision()!=i.expectedRevision()||!c.expected().equals(i.before())||c.revision()==Long.MAX_VALUE)return done(Code.REJECTED,"STALE_REVISION");
        if(!stageGuard.test(i)||active.containsKey(i.cell())||resources.blocks(i.id(),i.cell()))return done(Code.PENDING,"CELL_BUSY");var k=i.cell();return change(Code.ACCEPTED,"PREPARED",Event.of("cell.stage.v1",i.id().value(),i.tower().value(),k.dimension(),k.x(),k.y(),k.z(),i.expectedRevision(),i.before(),i.after()));
    }
    public Result status(OperationId id){
        if(!j.healthy())return result(Code.UNKNOWN,"JOURNAL_FENCED");var e=operations.get(id);if(e==null)return result(Code.REJECTED,"UNKNOWN_OPERATION");return switch(e.phase()){case PREPARED,ATTEMPTED->result(Code.PENDING,e.reason());case VERIFIED->result(Code.COMPLETED,e.reason());case QUARANTINED->result(Code.QUARANTINED,e.reason());case SUPERSEDED->result(Code.REJECTED,"SUPERSEDED");};
    }
    private Transition<Result> quarantine(MutationIntent i,String reason){return change(Code.QUARANTINED,reason,phase(i.id(),Phase.QUARANTINED,reason)).after(()->liveAttempts.remove(i.id()));}
    private Transition<Result> noWrite(OperationId id,String reason){return change(Code.PENDING,reason,phase(id,Phase.PREPARED,reason)).after(()->liveAttempts.remove(id));}
    /** JVM-only wrapper around the same two transitions; runtime submits one planAdvance per command. */
    public Result advance(OperationId id,WorldCellsPort port){var r=j.execute(()->planAdvance(id,port));return r.reason().equals("ATTEMPT_DURABLE")?j.execute(()->planAdvance(id,port)):r;}
    private java.util.function.Predicate<MutationIntent> stageGuard=i->true;
    private boolean stageGuardInstalled;
    public void installStageGuard(java.util.function.Predicate<MutationIntent> guard){if(stageGuardInstalled)throw new IllegalStateException("stage guard already installed");stageGuard=Objects.requireNonNull(guard);stageGuardInstalled=true;}
    private java.util.function.Predicate<OperationId> advanceGuard=id->true;
    private boolean advanceGuardInstalled;
    /** Composition-root-only guard for operations requiring additional atomic domain receipts. */
    public void installAdvanceGuard(java.util.function.Predicate<OperationId> guard){
        if(advanceGuardInstalled)throw new IllegalStateException("advance guard already installed");
        advanceGuard=Objects.requireNonNull(guard);advanceGuardInstalled=true;
    }
    public Transition<Result> planAdvance(OperationId id, WorldCellsPort port) {
        j.requirePlanning();
        requireIdle();
        if(!advanceGuard.test(id))return done(Code.REJECTED,"DOMAIN_COORDINATOR_REQUIRED");
        var entry = operations.get(id);
        if (entry == null || terminal(entry.phase())) return Transition.done(status(id));
        var intent = entry.intent();
        if (!hasAuthority(intent)) return quarantine(intent, "AUTHORITY_CHANGED");
        return entry.phase() == Phase.PREPARED ? prepareAttempt(intent, port) : executeAttempt(intent, port);
    }

    private static boolean terminal(Phase phase) {
        return phase == Phase.VERIFIED || phase == Phase.QUARANTINED || phase == Phase.SUPERSEDED;
    }

    private boolean hasAuthority(MutationIntent intent) {
        var cell = cells.get(intent.cell());
        return cell != null && !cell.quarantined() && cell.owner().equals(intent.tower())
                && cell.revision() == intent.expectedRevision();
    }

    private Transition<Result> prepareAttempt(MutationIntent intent, WorldCellsPort port) {
        stepping = true;
        try {
            var before = port.observe(intent.cell());
            if (before.availability() == WorldCellsPort.Availability.UNAVAILABLE) return done(Code.PENDING, "UNLOADED");
            if (!intent.before().equals(before.fingerprint())) return quarantine(intent, "FOREIGN_WORLD_EDIT");
            // A stable native obstacle is not an attempted effect. Do not spend journal frames
            // on a known no-write condition. Keep PREPARED and the same original OperationId.
            var readiness=Objects.requireNonNull(port.preflight(intent,before));
            if(readiness!=WorldCellsPort.WriteReadiness.READY&&readiness!=WorldCellsPort.WriteReadiness.UNCHECKED)return done(Code.PENDING,readiness.name());
            // No physical lease or world write before this commit. The marker is never replayed from disk.
            var id = intent.id();
            return change(Code.PENDING, "ATTEMPT_DURABLE", phase(id, Phase.ATTEMPTED, "ATTEMPT_DURABLE"))
                    .after(() -> liveAttempts.put(id, before));
        } finally {
            stepping = false;
        }
    }

    private Transition<Result> executeAttempt(MutationIntent intent, WorldCellsPort port) {
        var id = intent.id();
        var prior = liveAttempts.remove(id);
        if (prior == null) return quarantine(intent, "UNRESOLVED_PRIOR_ATTEMPT");
        var reservation = resources.tryAcquire(id, Set.of(intent.cell()), clock.getAsLong(), 1);
        if (reservation.isEmpty()) return noWrite(id, "PHYSICAL_RESOURCE_BLOCKED_NO_WRITE");
        var lease = reservation.get();
        stepping = true;
        boolean writeInvoked = false;
        try {
            // Fresh read after durable attempt ACK. Old generation never authorizes a physical step.
            var before = port.observe(intent.cell());
            if (before.availability() == WorldCellsPort.Availability.UNAVAILABLE || before.generation() != prior.generation())
                return noWrite(id, "STALE_OR_UNLOADED_NO_WRITE");
            if (!intent.before().equals(before.fingerprint())) return quarantine(intent, "FOREIGN_WORLD_EDIT_AFTER_ATTEMPT");
            if (!resources.valid(lease, clock.getAsLong())) return noWrite(id, "STEP_LEASE_LOST_NO_WRITE");
            if (!advanceGuard.test(id)) return noWrite(id, "DOMAIN_AUTHORITY_LOST_NO_WRITE");
            writeInvoked = true;
            return writeAndVerify(intent, port, before);
        } catch (RuntimeException ex) {
            if (writeInvoked) { j.fence(); throw ex; }
            return noWrite(id, "PREFLIGHT_EXCEPTION_NO_WRITE");
        } finally {
            stepping = false;
            if (j.healthy()) resources.release(lease);
        }
    }

    private Transition<Result> writeAndVerify(MutationIntent intent, WorldCellsPort port, WorldCellsPort.Observation before) {
        WorldCellsPort.WriteResult write;
        try { write = port.compareWrite(intent, before); }
        catch (RuntimeException ex) { return quarantine(intent, "ADAPTER_WRITE_EXCEPTION_UNKNOWN"); }
        if (write == WorldCellsPort.WriteResult.REFUSED_NO_WRITE) return noWrite(intent.id(), "REFUSED_NO_WRITE");
        if (write != WorldCellsPort.WriteResult.APPLIED) return quarantine(intent, "AMBIGUOUS_WRITE");
        WorldCellsPort.Observation after;
        try { after = port.observe(intent.cell()); }
        catch (RuntimeException ex) { return quarantine(intent, "ADAPTER_READBACK_EXCEPTION"); }
        if (after.availability() == WorldCellsPort.Availability.UNAVAILABLE || after.generation() != before.generation()
                || !intent.after().equals(after.fingerprint())) return quarantine(intent, "READBACK_UNVERIFIED");
        var id = intent.id();
        var cell = intent.cell();
        var effect = new EffectOutbox.Effect(new EffectOutbox.Key(id, "world-receipt", "cell"), "CELL_VERIFIED",
                cell.dimension() + ":" + cell.x() + ":" + cell.y() + ":" + cell.z() + ":" + (intent.expectedRevision() + 1));
        return Transition.of(result(Code.COMPLETED, "PHYSICAL_READBACK_CONFIRMED"),
                List.of(phase(id, Phase.VERIFIED, "PHYSICAL_READBACK_CONFIRMED"), outbox.prepare(effect).orElseThrow()));
    }
    private java.util.function.Predicate<CellGroup> groupGuard=g->false;
    private boolean groupGuardInstalled;
    private java.util.function.Predicate<CellGroup> groupRecoveryGuard=g->false;
    private boolean groupRecoveryGuardInstalled;
    /** Composition root alone installs the committed domain-action guard. */
    public void installGroupGuard(java.util.function.Predicate<CellGroup> guard){if(groupGuardInstalled)throw new IllegalStateException("group guard already installed");groupGuard=Objects.requireNonNull(guard);groupGuardInstalled=true;}
    /** Same composition root, recovery-only authorization for this original group. */
    public void installGroupRecoveryGuard(java.util.function.Predicate<CellGroup> guard){if(groupRecoveryGuardInstalled)throw new IllegalStateException("group recovery guard already installed");groupRecoveryGuard=Objects.requireNonNull(guard);groupRecoveryGuardInstalled=true;}
    public Optional<GroupEntry> group(OperationId id){j.requireHealthy();return Optional.ofNullable(groups.get(id));}
    /** Historical pre-frame reads for paired construction validation; no physical proof. */
    public Optional<GroupEntry> groupForFrame(OperationId id){j.requireFrameValidation();return Optional.ofNullable(groups.get(id));}
    public CellGroup groupAttemptForFrame(Event e){j.requireFrameValidation();if(!e.kind().equals("cell.group.attempt.v1"))throw new IllegalArgumentException("group attempt event required");return decodeGroup(e).intent();}
    private static Event groupEvent(String kind,GroupEntry entry){
        var g=entry.intent();var data=new StringJoiner("\n");
        for(var d:g.cells()){var k=d.key();data.add(String.join("\t",k.dimension(),""+k.x(),""+k.y(),""+k.z(),""+d.revision(),d.before(),d.after()));}
        return Event.of(kind,g.id().value(),g.tower().value(),g.subject(),g.revision(),g.session(),g.epoch(),g.command(),entry.phase(),entry.reason(),data.toString());
    }
    private static GroupEntry decodeGroup(Event event){
        var f=event.fields();var deltas=new ArrayList<CellGroup.Delta>();
        for(String row:f.get(9).split("\n",-1)){var d=row.split("\t",-1);if(d.length!=7)throw new IllegalArgumentException("group delta schema");deltas.add(new CellGroup.Delta(new CellKey(d[0],Integer.parseInt(d[1]),Integer.parseInt(d[2]),Integer.parseInt(d[3])),Long.parseLong(d[4]),d[5],d[6]));}
        var g=new CellGroup(op(f.get(0)),tower(f.get(1)),UUID.fromString(f.get(2)),Long.parseLong(f.get(3)),UUID.fromString(f.get(4)),Long.parseLong(f.get(5)),f.get(6),deltas);
        return new GroupEntry(g,Phase.valueOf(f.get(7)),f.get(8));
    }
    private boolean groupCellAuthority(CellGroup g,CellGroup.Delta d){
        var c=cells.get(d.key());var busy=active.get(d.key());
        return c!=null&&!c.quarantined()&&c.owner().equals(g.tower())&&c.revision()==d.revision()&&c.expected().equals(d.before())&&(busy==null||busy.equals(g.id()));
    }
    private void reserveGroup(CellGroup g){
        for(var d:g.cells()){if(!groupCellAuthority(g,d))throw new IllegalStateException("group cell authority");active.put(d.key(),g.id());inputWatches.changed(d.key());}
    }
    private void applyGroupAttempt(Event e){
        var entry=decodeGroup(e);var g=entry.intent();var old=groups.get(g.id());
        if(entry.phase()!=Phase.ATTEMPTED||operations.containsKey(g.id())||reconciliations.containsKey(g.id())||old!=null&&((old.phase()!=Phase.PREPARED&&old.phase()!=Phase.SUPERSEDED)||!old.intent().sameOriginal(g)))throw new IllegalStateException("group attempt precondition");
        reserveGroup(g);groups.put(g.id(),entry);
    }
    private void restoreGroup(Event e){
        var entry=decodeGroup(e);var g=entry.intent();if(operations.containsKey(g.id())||reconciliations.containsKey(g.id())||groups.putIfAbsent(g.id(),entry)!=null)throw new IllegalStateException("duplicate group");
        if(entry.phase()==Phase.ATTEMPTED||entry.phase()==Phase.PREPARED)reserveGroup(g);
        if(entry.phase()==Phase.QUARANTINED)for(var d:g.cells()){var c=cells.get(d.key());if(c==null||!c.quarantined()||!c.owner().equals(g.tower())||active.putIfAbsent(d.key(),g.id())!=null)throw new IllegalStateException("group quarantine restore");}
    }
    private void applyGroupPhase(Event e){
        var f=e.fields();var id=op(f.get(0));var old=Objects.requireNonNull(groups.get(id));var g=old.intent();var p=Phase.valueOf(f.get(1));
        if(p==Phase.SUPERSEDED?old.phase()!=Phase.PREPARED:old.phase()!=Phase.ATTEMPTED||p==Phase.ATTEMPTED)throw new IllegalStateException("group phase");
        for(var d:g.cells()){
            var c=cells.get(d.key());if(!g.id().equals(active.get(d.key()))||!groupCellAuthority(g,d))throw new IllegalStateException("group reservation lost");
            if(p==Phase.VERIFIED){if(d.changes())cells.put(d.key(),new Cell(c.owner(),Math.addExact(c.revision(),1),d.after(),false));active.remove(d.key(),id);}
            if(p==Phase.QUARANTINED)cells.put(d.key(),new Cell(c.owner(),c.revision(),c.expected(),true));
            if(p==Phase.SUPERSEDED)active.remove(d.key(),id);
            inputWatches.changed(d.key());
        }
        groups.put(id,new GroupEntry(g,p,f.get(2)));
    }
    private boolean quarantinedGroupCell(CellGroup g,CellGroup.Delta d){
        var c=cells.get(d.key());return c!=null&&c.quarantined()&&c.owner().equals(g.tower())&&c.revision()==d.revision()&&c.expected().equals(d.before())&&g.id().equals(active.get(d.key()));
    }
    private void applyGroupRestore(Event e){
        var id=op(e.fields().getFirst());var old=Objects.requireNonNull(groups.get(id));var g=old.intent();
        if(old.phase()!=Phase.QUARANTINED||!g.cells().stream().allMatch(d->quarantinedGroupCell(g,d)))throw new IllegalStateException("group restore precondition");
        for(var d:g.cells()){var c=cells.get(d.key());cells.put(d.key(),new Cell(c.owner(),c.revision(),c.expected(),false));inputWatches.changed(d.key());}
        groups.put(id,new GroupEntry(g,Phase.PREPARED,"GROUP_RESTORED_BASELINE_NO_RECEIPT"));
    }
    /** Current entire original projection and body custody have been restored. Do not
     * infer old effect or mint a receipt. Keep the same original and all reservation
     * claims; a later attempt still needs fresh authority and a new durable ACK. */
    public Transition<Result> planReopenRestoredGroup(CellGroup g,CellGroup.Port port){
        j.requirePlanning();requireIdle();var old=groups.get(g.id());
        if(old==null||old.phase()!=Phase.QUARANTINED||!old.intent().sameOriginal(g)||!groupRecoveryGuard.test(g))return done(Code.QUARANTINED,"GROUP_RECOVERY_AUTHORITY_WAIT");
        if(!g.cells().stream().allMatch(d->quarantinedGroupCell(g,d)&&!resources.blocks(g.id(),d.key())))return done(Code.QUARANTINED,"GROUP_RECOVERY_FENCE_WAIT");
        stepping=true;try{
            var seen=groupSample(g,port,false);if(seen.isEmpty()||!port.ready(g,seen))return done(Code.QUARANTINED,"GROUP_RESTORED_BASELINE_WAIT");
            return change(Code.ACCEPTED,"GROUP_RESTORED_BASELINE_NO_RECEIPT",Event.of("cell.group.restore.v1",g.id().value()));
        }finally{stepping=false;}
    }
    private Transition<Result> groupPhase(CellGroup g,Phase p,String reason){
        var code=p==Phase.VERIFIED?Code.COMPLETED:p==Phase.QUARANTINED?Code.QUARANTINED:Code.PENDING;
        return change(code,reason,Event.of("cell.group.phase.v1",g.id().value(),p,reason)).after(()->liveGroups.remove(g.id()));
    }
    /** PREPARED proves no physical effect. Release only this gateway's unused attempt locks;
     * neither Fleet occupancy nor any durable safety fence is released. Same original may rearm. */
    public Transition<Result> planReleaseUnwrittenGroup(OperationId id){
        j.requirePlanning();requireIdle();var old=groups.get(id);
        if(old==null||old.phase()!=Phase.PREPARED)return done(Code.REJECTED,"GROUP_NOT_PROVEN_UNWRITTEN");
        return change(Code.ACCEPTED,"GROUP_UNWRITTEN_RELEASED",Event.of("cell.group.phase.v1",id.value(),Phase.SUPERSEDED,"GROUP_UNWRITTEN_RELEASED"));
    }
    private boolean groupAuthority(CellGroup g){return groupGuard.test(g)&&g.cells().stream().allMatch(d->groupCellAuthority(g,d)&&!resources.blocks(g.id(),d.key()));}
    private Map<CellKey,WorldCellsPort.Observation> groupSample(CellGroup g,CellGroup.Port port,boolean after){
        var seen=new LinkedHashMap<CellKey,WorldCellsPort.Observation>();
        for(var d:g.cells()){
            var o=port.observe(d.key());if(o.availability()!=WorldCellsPort.Availability.ENTITY_TICKING||!o.fingerprint().equals(after?d.after():d.before()))return Map.of();seen.put(d.key(),o);
        }
        return Map.copyOf(seen);
    }
    /** Only full committed domain mandate, exact existing cell claims and actual preflight.
     * This is the same journal/active index/physical resource coordinator as cell operations. */
    public Transition<Result> planGroupAdvance(CellGroup g,CellGroup.Port port){
        j.requirePlanning();requireIdle();Objects.requireNonNull(port);var old=groups.get(g.id());
        if(operations.containsKey(g.id())||reconciliations.containsKey(g.id())||old!=null&&!old.intent().sameOriginal(g))return done(Code.REJECTED,"GROUP_ID_REUSE");
        if(old!=null&&old.phase()==Phase.VERIFIED)return done(Code.COMPLETED,"GROUP_HISTORICAL_RECEIPT");
        if(old!=null&&old.phase()==Phase.QUARANTINED)return done(Code.QUARANTINED,old.reason());
        if(old!=null&&old.phase()==Phase.ATTEMPTED)return executeGroup(old.intent(),g,port);
        if(!groupAuthority(g))return done(Code.PENDING,"GROUP_AUTHORITY_OR_CELL_BUSY");
        stepping=true;try{
            var seen=groupSample(g,port,false);if(seen.isEmpty()||!port.ready(g,seen))return done(Code.PENDING,"GROUP_PREFLIGHT_WAIT");
            return change(Code.PENDING,"GROUP_ATTEMPT_DURABLE",groupEvent("cell.group.attempt.v1",new GroupEntry(g,Phase.ATTEMPTED,"ATTEMPT_DURABLE"))).after(()->liveGroups.put(g.id(),seen));
        }finally{stepping=false;}
    }
    private Transition<Result> executeGroup(CellGroup original,CellGroup requested,CellGroup.Port port){
        var prior=liveGroups.remove(original.id());if(prior==null)return groupPhase(original,Phase.QUARANTINED,"GROUP_ORPHAN_ATTEMPT");
        if(!original.equals(requested)||!groupAuthority(original))return groupPhase(original,Phase.PREPARED,"GROUP_STALE_NO_WRITE");
        var lease=resources.tryAcquire(original.id(),original.keys(),clock.getAsLong(),1);if(lease.isEmpty())return groupPhase(original,Phase.PREPARED,"GROUP_RESOURCE_WAIT_NO_WRITE");
        stepping=true;boolean writing=false;try{
            var before=groupSample(original,port,false);
            if(!prior.equals(before)||!port.ready(original,before)||!resources.valid(lease.get(),clock.getAsLong())||!groupAuthority(original))return groupPhase(original,Phase.PREPARED,"GROUP_LATE_WAIT_NO_WRITE");
            writing=true;return writeGroup(original,port,before);
        }catch(RuntimeException ex){return writing?groupPhase(original,Phase.QUARANTINED,"GROUP_ADAPTER_EXCEPTION_UNKNOWN"):groupPhase(original,Phase.PREPARED,"GROUP_PREFLIGHT_EXCEPTION_NO_WRITE");}
        finally{stepping=false;if(j.healthy())resources.release(lease.get());}
    }
    private Transition<Result> writeGroup(CellGroup g,CellGroup.Port port,Map<CellKey,WorldCellsPort.Observation> before){
        var effect=port.compareWrite(g,before);
        if(effect==WorldCellsPort.WriteResult.REFUSED_NO_WRITE)return groupPhase(g,Phase.PREPARED,"GROUP_REFUSED_NO_WRITE");
        if(effect!=WorldCellsPort.WriteResult.APPLIED)return groupPhase(g,Phase.QUARANTINED,"GROUP_PARTIAL_OR_UNKNOWN");
        var after=groupSample(g,port,true);
        if(after.isEmpty()||g.keys().stream().anyMatch(k->after.get(k).generation()!=before.get(k).generation()))return groupPhase(g,Phase.QUARANTINED,"GROUP_READBACK_UNVERIFIED");
        var receipt=new EffectOutbox.Effect(new EffectOutbox.Key(g.id(),"world-receipt","group"),"CELL_GROUP_VERIFIED",g.subject()+":"+g.revision()+":"+g.command());
        return Transition.of(result(Code.COMPLETED,"GROUP_PHYSICAL_READBACK_CONFIRMED"),List.of(Event.of("cell.group.phase.v1",g.id().value(),Phase.VERIFIED,"GROUP_PHYSICAL_READBACK_CONFIRMED"),outbox.prepare(receipt).orElseThrow()));
    }
    /** Historical ACK never proves current block. Live attempts may not be audited as if orphaned. */
    public Result audit(CellKey key,WorldCellsPort port){return j.execute(()->planAudit(key,port));}
    public Transition<Result> planAudit(CellKey key,WorldCellsPort port){
        j.requirePlanning();requireIdle();var c=cells.get(key);if(c==null)return done(Code.REJECTED,"UNCLAIMED");if(c.quarantined())return done(Code.QUARANTINED,"CELL_FENCED");
        var prior=active.get(key);if(groups.containsKey(prior))return done(Code.PENDING,"GROUP_COORDINATOR_REQUIRED");if(prior!=null&&operations.get(prior).phase()==Phase.ATTEMPTED){if(liveAttempts.containsKey(prior))return done(Code.PENDING,"LIVE_ATTEMPT");return quarantine(operations.get(prior).intent(),"UNRESOLVED_PRIOR_ATTEMPT");}
        stepping=true;try{var o=port.observe(key);if(o.availability()==WorldCellsPort.Availability.UNAVAILABLE)return done(Code.PENDING,"UNLOADED");if(c.expected().equals(o.fingerprint()))return done(Code.COMPLETED,"CURRENT_READBACK_MATCHES");
            var id=active.get(key);if(id!=null)return quarantine(operations.get(id).intent(),"RECONCILE_MISMATCH");return change(Code.QUARANTINED,"RECONCILE_MISMATCH",Event.of("cell.auditFence.v1",key.dimension(),key.x(),key.y(),key.z()));}finally{stepping=false;}
    }
    public Result supersedePrepared(OperationId id,TowerId owner){return j.execute(()->planSupersedePrepared(id,owner));}
    public Transition<Result> planSupersedePrepared(OperationId id,TowerId owner){j.requirePlanning();requireIdle();var e=operations.get(id);if(e==null||!e.intent().tower().equals(owner))return done(Code.REJECTED,"OWNER_OR_ID");if(e.phase()!=Phase.PREPARED)return done(Code.REJECTED,"NOT_PREPARED");return change(Code.ACCEPTED,"SUPERSEDED_NO_WORLD_WRITE",phase(id,Phase.SUPERSEDED,"PLAN_SUPERSEDED"));}
    /** Cancel a same-boot durable attempt only while its transient pre-write mandate is still present.
     * The caller must have verified cancellation is physically safe. Never cancels an orphan attempt. */
    public Transition<Result> planCancelLiveUnwritten(OperationId id,TowerId owner){
        j.requirePlanning();requireIdle();var e=operations.get(id);
        if(e==null||!e.intent().tower().equals(owner)||e.phase()!=Phase.ATTEMPTED||!liveAttempts.containsKey(id))return done(Code.REJECTED,"NO_LIVE_PREWRITE_MANDATE");
        return change(Code.ACCEPTED,"LIVE_UNWRITTEN_ATTEMPT_CANCELLED",phase(id,Phase.SUPERSEDED,"SAFE_CANCEL_BEFORE_WRITE")).after(()->liveAttempts.remove(id));
    }
    /** Trusted server path for a verified legitimate manual edit. No block write, no old operation receipt.
     * Caller must validate edit provenance and scope, not just that the fingerprint happens to match.
     * Only its own still-PREPARED operation may be superseded; ATTEMPTED/foreign/fenced states require reconciliation. */
    private boolean effectIdUsed(OperationId id){return operations.containsKey(id)||groups.containsKey(id)||reconciliations.containsKey(id);}
    public Transition<Result> planAcceptManual(Reconciliation request,OperationId supersede,WorldCellsPort.Observation authorizedObservation,WorldCellsPort port){
        j.requirePlanning();requireIdle();var c=cells.get(request.cell());
        if(c==null||c.quarantined()||resources.fenced(request.cell())||!c.owner().equals(request.owner())||c.revision()!=request.revision()||c.revision()==Long.MAX_VALUE)
            return done(Code.REJECTED,"MANUAL_AUTHORITY");
        if(effectIdUsed(request.id())||c.expected().equals(request.observed()))return done(Code.REJECTED,"MANUAL_ID_OR_NO_CHANGE");
        var events=new ArrayList<Event>();var id=active.get(request.cell());
        if(id!=null){
            if(groups.containsKey(id)||!id.equals(supersede)||operations.get(id).phase()!=Phase.PREPARED)return done(Code.PENDING,"MANUAL_ACTIVE_ATTEMPT");
            events.add(phase(id,Phase.SUPERSEDED,"AUTHORIZED_MANUAL_TARGET"));
        }
        stepping=true;try{
            var o=port.observe(request.cell());
            if(o.availability()!=WorldCellsPort.Availability.ENTITY_TICKING||!o.equals(authorizedObservation)||!request.observed().equals(o.fingerprint()))return done(Code.PENDING,"MANUAL_READBACK_UNAVAILABLE_OR_CHANGED");
            var k=request.cell();events.add(Event.of("cell.manual.v1",request.id().value(),k.dimension(),k.x(),k.y(),k.z(),request.owner().value(),request.revision(),request.observed()));
            return Transition.of(result(Code.ACCEPTED,"MANUAL_OBSERVATION_ADOPTED"),events);
        }finally{stepping=false;}
    }
    public Result adoptObserved(Reconciliation request,WorldCellsPort port){return j.execute(()->planAdoptObserved(request,port));}
    /** Narrow, no-write reconciliation of a restored recorded baseline. Not adoption of a foreign edit. */
    public Transition<Result> planRestoreExpected(Reconciliation request,WorldCellsPort.Observation authorized,WorldCellsPort port){
        j.requirePlanning();requireIdle();var c=cells.get(request.cell());
        if(c==null||!c.expected().equals(request.observed())||resources.fenced(request.cell())||authorized.availability()!=WorldCellsPort.Availability.ENTITY_TICKING||!authorized.fingerprint().equals(request.observed()))return done(Code.REJECTED,"RESTORED_BASELINE_REQUIRED");
        return planAdopt(request,port,authorized);
    }
    public Transition<Result> planAdoptObserved(Reconciliation request,WorldCellsPort port){return planAdopt(request,port,null);}
    private Transition<Result> planAdopt(Reconciliation request,WorldCellsPort port,WorldCellsPort.Observation authorized){
        j.requirePlanning();requireIdle();Objects.requireNonNull(request);var old=reconciliations.get(request.id());if(old!=null)return old.equals(request)?done(Code.ACCEPTED,"ALREADY_RECONCILED"):done(Code.REJECTED,"ID_REUSE");
        if(operations.containsKey(request.id())||groups.containsKey(request.id()))return done(Code.REJECTED,"ID_REUSE");var c=cells.get(request.cell());if(c==null||!c.quarantined()||!c.owner().equals(request.owner())||c.revision()!=request.revision()||c.revision()==Long.MAX_VALUE||active.containsKey(request.cell()))return done(Code.REJECTED,"RECONCILIATION_AUTHORITY");
        stepping=true;try{var o=port.observe(request.cell());if(o.availability()==WorldCellsPort.Availability.UNAVAILABLE)return done(Code.PENDING,"UNLOADED");if(!o.fingerprint().equals(request.observed())||authorized!=null&&!o.equals(authorized))return done(Code.REJECTED,"OBSERVED_CHANGED");var k=request.cell();return change(Code.ACCEPTED,"OBSERVED_ADOPTED_NO_OLD_RECEIPT",Event.of("cell.reconcile.v1",request.id().value(),k.dimension(),k.x(),k.y(),k.z(),request.owner().value(),request.revision(),request.observed()));}finally{stepping=false;}
    }
}
