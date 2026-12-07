package com.simblocktower.foundation.construction;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.person.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.resources.ResourceCoordinator;
import com.simblocktower.foundation.world.*;
import com.simblocktower.foundation.world.WorldMutationGateway.*;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Stream;
import static com.simblocktower.foundation.construction.CellWorkDriver.*;

/** LOGICAL_WORK_DONE only. Never grants an OperationalCommissionReceipt or physical VERIFIED by itself. */
public final class LogicalBuildBook {
    public record Key(UUID section,CellKey cell){}
    /** Immutable provenance of already committed domain payment and timed work, not native custody or closure. */
    public record PaidWork(UUID payment,long required,long through){public PaidWork{Objects.requireNonNull(payment);if(required<1||through<0)throw new IllegalArgumentException("timed work evidence");}}
    public record Receipt(long serial,Key key,TowerId tower,UUID builder,long jobGeneration,long worksiteSerial,long baselineRevision,String before,boolean conflict,PaidWork paidWork){
        public Receipt(long serial,Key key,TowerId tower,UUID builder,long jobGeneration,long worksiteSerial,long baselineRevision,String before,boolean conflict){this(serial,key,tower,builder,jobGeneration,worksiteSerial,baselineRevision,before,conflict,null);}
    }
    public interface Proof {
        /** Full authorized unloaded work, current plan, normal work time, body absent, dependencies and known prior world snapshot. */
        boolean work(Person builder,WorksiteBook.Mandate mandate,BuildPlanRegistry.Task task,Cell baseline);
        /** Current full dependency-closure / rejoin safety, not a single loaded cell or cached snapshot. */
        boolean rejoin(Receipt receipt,BuildPlanRegistry.Task task,WorldCellsPort.Observation observation);
        /** Explicit restored-baseline and no residual obligation proof, beyond ordinary rejoin. */
        default boolean restored(Receipt receipt,BuildPlanRegistry.Task task,WorldCellsPort.Observation observation){return false;}
    }
    private final JournalEngine journal;private final BuildPlanRegistry builds;private final WorksiteBook sites;private final PersonRegistry people;private final TripCoordinator trips;private final WorldMutationGateway world;private final CellWorkDriver driver;private final ScaffoldSupportRegistry supports;private final ResourceCoordinator resources;private final Predicate<CellKey> ordinary;
    private final Map<Key,Receipt> receipts=new HashMap<>();private final NavigableMap<Long,Receipt> active=new TreeMap<>();private long admitted;private OperationId projectScope;private BuildPayments payments;
    public LogicalBuildBook(JournalEngine j,BuildPlanRegistry builds,WorksiteBook sites,PersonRegistry people,TripCoordinator trips,WorldMutationGateway world,CellWorkDriver driver,ScaffoldSupportRegistry supports,ResourceCoordinator resources,Predicate<CellKey> ordinary){
        journal=j;this.builds=builds;this.sites=sites;this.people=people;this.trips=trips;this.world=world;this.driver=driver;this.supports=supports;this.resources=resources;this.ordinary=ordinary;
        j.registerModule(new CheckpointModule("logical-build-v1",Map.of("logical.build.v1",this::install,"logical.conflict.v1",this::conflict,"logical.rebase.v1",this::rebase,"logical.close.v1",this::close,"logical.build.v2",this::install,"logical.conflict.v2",this::conflict,"logical.rebase.v2",this::rebase,"logical.close.v2",this::close),Map.of("snapshot.logical.meta.v1",e->admitted=Long.parseLong(e.fields().getFirst()),"snapshot.logical.build.v1",this::restore,"snapshot.logical.build.v2",this::restore),this::snapshot));
    }
    /** Same owner composition before replay. No new module or second payment ledger. */
    public void connectPayments(BuildPayments payments){journal.checkThread();if(this.payments!=null)throw new IllegalStateException("payment provenance already connected");this.payments=Objects.requireNonNull(payments);journal.registerTransactionValidator(this::validatePaidWork);}
    private void validatePaidWork(List<Event> frame){for(var e:frame)if(e.kind().equals("logical.build.v2")){
        var r=decode(e);var w=r.paidWork();
        if(frame.size()!=1||r.serial()!=Math.addExact(admitted,1)||r.conflict()||receipts.containsKey(r.key()))throw new IllegalArgumentException("paid work must be one fresh original receipt");
        var task=builds.pendingForFrame(r.key().section(),r.key().cell(),r.tower()).orElseThrow(()->new IllegalArgumentException("paid work pending task missing"));
        if(!world.unusedBaselineForFrame(r.key().cell(),r.tower(),r.baselineRevision(),r.before(),task.work().operation()))throw new IllegalArgumentException("paid work baseline mismatch");
        var p=sites.completedForFrame(r.builder(),r.worksiteSerial(),r.key().section(),r.key().cell(),r.tower(),r.jobGeneration()).orElseThrow(()->new IllegalArgumentException("missing timed work mandate"));
        if(p.required()!=w.required()||p.through()!=w.through()||!payments.consumedPaymentForFrame(r.key().section(),r.tower()).filter(w.payment()::equals).isPresent())throw new IllegalArgumentException("paid work provenance mismatch");
    }}
    private PaidWork paidWork(WorksiteBook.Mandate m){if(payments==null)return null;var p=sites.progress(m).filter(WorksiteBook.WorkProgress::complete).orElse(null);if(p==null)return null;return payments.consumedPayment(m.section(),m.tower()).map(id->new PaidWork(id,p.required(),p.through())).orElse(null);}
    /** A necessary product admission witness. Legacy, untimed and direct-payment fixtures
     * remain readable but cannot be promoted. This never grants a certificate itself. */
    public Optional<Receipt> paidTimedReceipt(BuildPlanRegistry.Task task){return unmaterializedReceipt(task).filter(r->r.paidWork()!=null&&payments!=null&&payments.consumedPayment(task.section(),task.tower()).filter(r.paidWork().payment()::equals).isPresent());}
    public Optional<Receipt> receipt(UUID section,CellKey cell){journal.requireHealthy();return Optional.ofNullable(receipts.get(new Key(section,cell)));}
    /** Same canonical construction/world owners, not proof of any physical state. */
    public boolean boundTo(BuildPlanRegistry plans,WorldMutationGateway gateway){return builds==plans&&world==gateway;}
    /** Expected CURRENT physical baseline of another pending projection dependency. Never
     * substitute the desired target before its original physical receipt is VERIFIED.
     * Recovery-only reads permit other already restored conflicts to avoid circular waits;
     * the selected conflict still has to reconcile through its original owner without writes. */
    public Optional<String> projectionBaseline(BuildPlanRegistry.Task task,boolean recoveryOnly){
        journal.requireHealthy();var cell=task.spec().cell();var receipt=receipts.get(new Key(task.section(),cell));
        if(task.state()!=BuildPlanRegistry.State.PENDING||receipt==null||!builds.task(task.section(),cell).filter(task::equals).isPresent())return Optional.empty();
        if(!freeCell(cell)||sites.reservedCell(cell)||world.activeOperation(cell).filter(id->!id.equals(task.work().operation())).isPresent())return Optional.empty();
        var baseline=world.cellState(cell).orElse(null);var op=world.operation(task.work().operation()).orElse(null);
        if(receipt.conflict())return recoveryOnly&&world.activeOperation(cell).isEmpty()&&restoredBaseline(receipt,task,baseline,op)?Optional.of(baseline.expected()):Optional.empty();
        return baselineMatches(receipt,task,baseline,op)?Optional.of(baseline.expected()):Optional.empty();
    }
    /** Strict final-stage logical receipt before any physical operation has begun. Unlike
     * projectionBaseline (used during physical recovery), an attempted/verified operation
     * is not a new unmaterialized receipt. This is ledger evidence, not world authority. */
    public Optional<Receipt> unmaterializedReceipt(BuildPlanRegistry.Task task){
        if(world.operation(task.work().operation()).isPresent()||world.activeOperation(task.spec().cell()).isPresent())return Optional.empty();
        return receipt(task.section(),task.spec().cell()).filter(r->!r.conflict()&&projectionBaseline(task,false).filter(r.before()::equals).isPresent());
    }
    /** Replay/plan invariant: every still pending task has its original, non-conflicted receipt.
     * This checks durable identity only, not current adapter closure. */
    public boolean matchesCommissionOriginals(UUID section,TowerId tower,Set<Long> serials){
        journal.requireFrameValidation();var pending=builds.commissionPending(section,tower);if(pending.isEmpty()||pending.size()!=serials.size())return false;
        return pending.stream().allMatch(t->{var r=receipts.get(new Key(section,t.spec().cell()));return r!=null&&!r.conflict()&&r.tower().equals(tower)&&serials.contains(r.serial());});
    }
    public boolean needsWork(UUID section,CellKey cell){return !receipts.containsKey(new Key(section,cell));}
    public boolean workFinished(UUID section){return builds.pending(section).stream().noneMatch(t->needsWork(section,t.spec().cell()));}
    public int activeCount(){journal.requireHealthy();return active.size();}
    public Optional<Receipt> next(long after){journal.requireHealthy();if(active.isEmpty())return Optional.empty();var e=active.higherEntry(after);return Optional.of((e==null?active.firstEntry():e).getValue());}
    public boolean activeWithinForFrame(Predicate<CellKey> volume){journal.requireFrameValidation();return active.values().stream().anyMatch(r->volume.test(r.key().cell()));}
    public boolean hasActiveWithin(Predicate<CellKey> volume){journal.requireHealthy();return active.values().stream().anyMatch(r->volume.test(r.key().cell()));}
    public boolean allowsOrdinaryCell(CellKey cell){var t=builds.claimAt(cell).orElse(null);return t==null||needsWork(t.section(),cell);}
    public boolean allowsWrite(OperationId operation,CellKey cell){
        var task=builds.claimAt(cell).orElse(null);if(task==null||needsWork(task.section(),cell))return true;
        return operation.equals(projectScope)&&task.work().operation().equals(operation);
    }
    private boolean freeCell(CellKey cell){return ordinary.test(cell)&&!supports.hasActive(cell)&&!resources.fenced(cell);}
    public Transition<Step> planWork(WorksiteBook.Mandate m,WorldCellsPort port,Proof proof){
        journal.requirePlanning();if(!sites.mandate(m.builder()).filter(m::equals).isPresent()||!sites.current(m)||!sites.workEarned(m)||trips.trip(m.builder()).isPresent())return done(Status.BLOCKED,"LOGICAL_WORKSITE_STALE");
        var p=people.require(m.builder());var task=builds.task(m.section(),m.cell()).orElseThrow();
        if(p.body().state()!=BodyState.NONE||!p.anchor().equals(m.anchor())||!needsWork(m.section(),m.cell())||!freeCell(m.cell())||!prerequisitesReady(task))return done(Status.BLOCKED,"LOGICAL_WORK_NOT_SAFE");
        return admit(m,p,task,port,proof);
    }
    public boolean prerequisitesReady(BuildPlanRegistry.Task task){
        for(var c:task.spec().prerequisites()){var prior=builds.task(task.section(),c).orElseThrow();var r=receipts.get(new Key(task.section(),c));if(prior.state()!=BuildPlanRegistry.State.VERIFIED&&(r==null||r.conflict()||prior.state()!=BuildPlanRegistry.State.PENDING))return false;}return true;
    }
    private Transition<Step> admit(WorksiteBook.Mandate m,Person p,BuildPlanRegistry.Task task,WorldCellsPort port,Proof proof){
        var observed=port.observe(m.cell());if(observed.availability()!=WorldCellsPort.Availability.UNAVAILABLE)return done(Status.BLOCKED,"NOT_FULLY_UNAVAILABLE");
        var baseline=world.cellState(m.cell()).orElse(null);
        if(baseline==null||baseline.quarantined()||!baseline.owner().equals(m.tower())||world.activeOperation(m.cell()).isPresent()||world.operation(task.work().operation()).isPresent())return done(Status.BLOCKED,"NO_CURRENT_BASELINE");
        if(!proof.work(p,m,task,baseline)||!port.observe(m.cell()).equals(observed))return done(Status.BLOCKED,"LOGICAL_WORK_PROOF_MISSING");
        var r=new Receipt(Math.addExact(admitted,1),new Key(m.section(),m.cell()),m.tower(),m.builder(),m.jobGeneration(),m.serial(),baseline.revision(),baseline.expected(),false,paidWork(m));
        return Transition.of(new Step(Status.PROGRESS,"LOGICAL_WORK_DONE_PENDING_MATERIALIZATION"),event("logical.build.v1",r));
    }
    public Transition<Step> planProject(long serial,WorldCellsPort port,Proof proof){
        journal.requirePlanning();var r=active.get(serial);if(r==null)return done(Status.BLOCKED,"LOGICAL_RECEIPT_CLOSED");
        var task=builds.task(r.key().section(),r.key().cell()).orElseThrow();
        if(task.state()!=BuildPlanRegistry.State.PENDING)return Transition.of(new Step(Status.PROGRESS,"LOGICAL_RECEIPT_CLOSED"),event("logical.close.v1",r));
        if(r.conflict())return recover(r,task,port,proof);
        if(sites.reservedCell(r.key().cell())||!freeCell(r.key().cell())||!builds.physicalPrerequisites(task,port))return done(Status.BLOCKED,"PROJECTION_DEPENDENCIES_OR_OCCUPANCY");
        var o=port.observe(r.key().cell());if(o.availability()!=WorldCellsPort.Availability.ENTITY_TICKING)return done(Status.WAIT_UNLOADED,"PROJECTION_UNAVAILABLE");
        if(!proof.rejoin(r,task,o)||!port.observe(r.key().cell()).equals(o))return done(Status.BLOCKED,"REJOIN_PROOF_MISSING");
        return project(r,task,o,port,proof);
    }
    private Transition<Step> recover(Receipt r,BuildPlanRegistry.Task task,WorldCellsPort port,Proof proof){
        var key=r.key().cell();if(sites.reservedCell(key)||!freeCell(key)||!builds.physicalPrerequisites(task,port)||world.activeOperation(key).isPresent())return done(Status.BLOCKED,"RECOVERY_DEPENDENCIES_OR_OCCUPANCY");
        var c=world.cellState(key).orElse(null);var o=port.observe(key);var op=world.operation(task.work().operation()).orElse(null);
        if(!restoredBaseline(r,task,c,op)||o.availability()!=WorldCellsPort.Availability.ENTITY_TICKING||!c.expected().equals(o.fingerprint()))return done(Status.BLOCKED,"LOGICAL_CONFLICT_RECONCILIATION_REQUIRED");
        if(!proof.rejoin(r,task,o)||!proof.restored(r,task,o)||!port.observe(key).equals(o)||!freeCell(key)||sites.reservedCell(key)||!builds.physicalPrerequisites(task,port))return done(Status.BLOCKED,"RESTORED_LOGICAL_PROOF_MISSING");
        if(c.quarantined())return builds.planRestoreBaseline(task,port,o);
        return rebasePlan(r,task,c,op,port,o);
    }
    private boolean restoredBaseline(Receipt r,BuildPlanRegistry.Task task,Cell c,Entry op){
        if(c==null||!c.owner().equals(r.tower())||c.revision()<r.baselineRevision())return false;
        if(c.expected().equals(r.before()))return true;
        return c.expected().equals(task.spec().target())&&op!=null&&op.phase()==Phase.VERIFIED&&op.intent().expectedRevision()==r.baselineRevision()&&op.intent().before().equals(r.before())&&op.intent().after().equals(c.expected());
    }
    private Transition<Step> rebasePlan(Receipt r,BuildPlanRegistry.Task task,Cell c,Entry op,WorldCellsPort port,WorldCellsPort.Observation o){
        var events=new ArrayList<Event>();if(op!=null){var retry=builds.planRenewAttempt(task,port,o);if(retry.events().isEmpty())return retry;events.addAll(retry.events());}
        var next=new Receipt(r.serial(),r.key(),r.tower(),r.builder(),r.jobGeneration(),r.worksiteSerial(),c.revision(),c.expected(),false,r.paidWork());
        events.add(event("logical.rebase.v1",next));return Transition.of(new Step(Status.PROGRESS,"LOGICAL_BASELINE_RESTORED"),events);
    }
    private boolean baselineMatches(Receipt r,BuildPlanRegistry.Task task,Cell c,Entry op){
        if(c==null||c.quarantined()||!c.owner().equals(r.tower()))return false;
        if(op==null)return c.revision()==r.baselineRevision()&&c.expected().equals(r.before());
        var i=op.intent();if(i.expectedRevision()!=r.baselineRevision()||!i.before().equals(r.before())||!i.after().equals(task.spec().target())||!i.tower().equals(r.tower())||!i.cell().equals(r.key().cell()))return false;
        return switch(op.phase()){case VERIFIED->c.revision()==r.baselineRevision()+1&&c.expected().equals(task.spec().target());case PREPARED,ATTEMPTED->c.revision()==r.baselineRevision()&&c.expected().equals(r.before());default->false;};
    }
    private Transition<Step> project(Receipt r,BuildPlanRegistry.Task task,WorldCellsPort.Observation o,WorldCellsPort port,Proof proof){
        var key=r.key().cell();var baseline=world.cellState(key).orElse(null);var op=world.operation(task.work().operation()).orElse(null);
        if(!baselineMatches(r,task,baseline,op))return markConflict(r,List.of(),"BASELINE_OR_OPERATION_CHANGED");
        if(world.activeOperation(key).filter(id->!id.equals(task.work().operation())).isPresent())return done(Status.BLOCKED,"OTHER_ACTIVE_WORLD_OPERATION");
        // A matching target is not evidence that an unperformed operation was actually performed.
        if((op==null||op.phase()==Phase.VERIFIED)&&!baseline.expected().equals(o.fingerprint()))return markConflict(r,world.planAudit(key,port).events(),"FOREIGN_REJOIN_EDIT");
        return advance(r,task,port,proof);
    }
    private Transition<Step> advance(Receipt r,BuildPlanRegistry.Task task,WorldCellsPort port,Proof proof){
        var guarded=WorldCellsPort.guarded(port,(i,o)->i.id().equals(task.work().operation())&&o.availability()==WorldCellsPort.Availability.ENTITY_TICKING&&freeCell(i.cell())&&!sites.reservedCell(i.cell())&&builds.physicalPrerequisites(task,port)&&proof.rejoin(r,task,o)&&port.observe(i.cell()).equals(o));
        if(projectScope!=null)throw new IllegalStateException("nested projection");Transition<Step> step;
        projectScope=task.work().operation();try{step=driver.planStep(task.work(),guarded,(w,o)->proof.rejoin(r,task,o)?Access.ALLOW:Access.DENY);}finally{projectScope=null;}
        if(step.value().status()!=Status.VERIFIED)return step;
        if(!step.events().isEmpty())throw new IllegalStateException("projection needs fresh no-write confirmation");
        var observed=port.observe(r.key().cell());if(observed.availability()!=WorldCellsPort.Availability.ENTITY_TICKING||!task.spec().target().equals(observed.fingerprint())||!proof.rejoin(r,task,observed)||!port.observe(r.key().cell()).equals(observed))return done(Status.BLOCKED,"FINAL_REJOIN_PROOF_MISSING");
        return Transition.of(step.value(),builds.confirmation(task),event("logical.close.v1",r)).after(step.afterInstall());
    }
    private Transition<Step> markConflict(Receipt r,List<Event> prior,String reason){var events=new ArrayList<>(prior);events.add(event("logical.conflict.v1",r));return Transition.of(new Step(Status.BLOCKED,reason),events);}
    /** Explicit discard only before any projection operation exists, with safe replan proof. No physical rollback. */
    public Transition<Boolean> planDiscard(long serial,WorldCellsPort port,Proof proof){
        journal.requirePlanning();var r=active.get(serial);if(r==null||!r.conflict())return Transition.done(false);var task=builds.task(r.key().section(),r.key().cell()).orElseThrow();var key=r.key().cell();
        if(world.activeOperation(key).isPresent()||world.operation(task.work().operation()).isPresent()||sites.reservedCell(key)||!freeCell(key))return Transition.done(false);
        var o=port.observe(key);if(o.availability()!=WorldCellsPort.Availability.ENTITY_TICKING||!proof.rejoin(r,task,o)||!port.observe(key).equals(o))return Transition.done(false);
        return Transition.of(true,event("logical.close.v1",r));
    }
    private void install(Event e){var r=decode(e);if(r.serial()!=Math.addExact(admitted,1)||r.conflict())throw new IllegalStateException("logical serial");admitted=r.serial();insert(r);}
    private void restore(Event e){var r=decode(e);if(r.serial()>admitted)throw new IllegalStateException("unadmitted logical receipt");insert(r);}
    private void insert(Receipt r){if(receipts.putIfAbsent(r.key(),r)!=null||active.putIfAbsent(r.serial(),r)!=null)throw new IllegalStateException("duplicate logical receipt");}
    private void conflict(Event e){var r=decode(e);if(r.conflict()||!receipts.remove(r.key(),r)||!active.remove(r.serial(),r))throw new IllegalStateException("stale logical conflict");insert(new Receipt(r.serial(),r.key(),r.tower(),r.builder(),r.jobGeneration(),r.worksiteSerial(),r.baselineRevision(),r.before(),true,r.paidWork()));}
    private void rebase(Event e){
        var next=decode(e);var old=receipts.get(next.key());
        if(!validRebase(old,next)||!receipts.remove(old.key(),old)||!active.remove(old.serial(),old))throw new IllegalStateException("stale logical rebase");
        insert(next);
    }
    private static boolean validRebase(Receipt old,Receipt next){return old!=null&&old.conflict()&&!next.conflict()&&old.serial()==next.serial()&&old.tower().equals(next.tower())&&old.builder().equals(next.builder())&&old.jobGeneration()==next.jobGeneration()&&old.worksiteSerial()==next.worksiteSerial()&&next.baselineRevision()>=old.baselineRevision()&&Objects.equals(old.paidWork(),next.paidWork());}
    private void close(Event e){var r=decode(e);if(!receipts.remove(r.key(),r)||!active.remove(r.serial(),r))throw new IllegalStateException("stale logical closure");}
    public void validateRestored(){journal.requireHealthy();for(var r:active.values()){var task=builds.task(r.key().section(),r.key().cell()).orElseThrow();if(r.serial()<1||r.baselineRevision()<0||r.worksiteSerial()<1||r.jobGeneration()<1||!r.tower().equals(task.tower())||people.require(r.builder()).jobGeneration()<r.jobGeneration())throw new IllegalStateException("orphan logical receipt");if(r.paidWork()!=null&&(payments==null||!payments.consumedPayment(r.key().section(),r.tower()).filter(r.paidWork().payment()::equals).isPresent()))throw new IllegalStateException("orphan paid work receipt");}}
    private static Event event(String kind,Receipt r){var c=r.key().cell();var base=Event.of(kind,r.serial(),r.key().section(),c.dimension(),c.x(),c.y(),c.z(),r.tower().value(),r.builder(),r.jobGeneration(),r.worksiteSerial(),r.baselineRevision(),r.before(),r.conflict());if(r.paidWork()==null)return base;var f=new ArrayList<>(base.fields());var w=r.paidWork();f.addAll(List.of(w.payment().toString(),Long.toString(w.required()),Long.toString(w.through())));return new Event(kind.replace(".v1",".v2"),f);}
    private static Receipt decode(Event e){var f=e.fields();if(f.size()!=(e.kind().endsWith(".v2")?16:13))throw new IllegalArgumentException("logical receipt shape");var paid=f.size()==16?new PaidWork(UUID.fromString(f.get(13)),Long.parseLong(f.get(14)),Long.parseLong(f.get(15))):null;return new Receipt(Long.parseLong(f.get(0)),new Key(UUID.fromString(f.get(1)),new CellKey(f.get(2),Integer.parseInt(f.get(3)),Integer.parseInt(f.get(4)),Integer.parseInt(f.get(5)))),new TowerId(UUID.fromString(f.get(6))),UUID.fromString(f.get(7)),Long.parseLong(f.get(8)),Long.parseLong(f.get(9)),Long.parseLong(f.get(10)),f.get(11),Boolean.parseBoolean(f.get(12)),paid);}
    private Stream<Event> snapshot(){return Stream.concat(Stream.of(Event.of("snapshot.logical.meta.v1",admitted)),active.values().stream().map(r->event("snapshot.logical.build.v1",r)));}
}
