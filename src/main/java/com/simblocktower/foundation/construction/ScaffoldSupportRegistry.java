package com.simblocktower.foundation.construction;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.resources.ResourceCoordinator;
import com.simblocktower.foundation.tower.*;
import com.simblocktower.foundation.world.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;
import static com.simblocktower.foundation.construction.CellWorkDriver.*;

/** Durable, shared support obligations. A timeout is never physical clearance.
 * Native Minecraft support profile, JIT reach and actual body/return-route evidence belong to trusted ports. */
public final class ScaffoldSupportRegistry {
    public enum State { REQUESTED, SUPPORTED, RETIRING, CLOSED, HANDOFF, PERMANENT }
    public record Spec(UUID id,TowerId tower,CellKey cell,String air,String support){
        public Spec {Objects.requireNonNull(id);Objects.requireNonNull(tower);Objects.requireNonNull(cell);com.simblocktower.foundation.core.Ids.text(air);com.simblocktower.foundation.core.Ids.text(support);if(air.equals(support))throw new IllegalArgumentException("support profile");}
        Work create(){return new Work(Source.SCAFFOLD,id,tower,cell,support);}
        Work retire(){return new Work(Source.SCAFFOLD_RETIREMENT,id,tower,cell,air);}
        OperationId fence(){return create().operation();}
    }
    public record Use(UUID support,UUID builder,long generation){}
    public record View(Spec spec,State state,long revision,Map<UUID,Use> users,long handoffEpoch){public View{users=Map.copyOf(users);}}
    @FunctionalInterface public interface NeedPort {boolean neededNow(Spec spec,UUID builder);}
    /** Empty builder means all actual bodies and reserved return routes, not just registered users. */
    @FunctionalInterface public interface ClearancePort {boolean clearNow(Spec spec,Optional<UUID> builder);}
    /** Must prove continuous load-bearing geometry, actual users/bodies/return routes, and approved floor type.
     * A fingerprint or ordinary worksite proof alone is not sufficient. Rechecked at physical compareWrite. */
    @FunctionalInterface public interface FloorProof {boolean safeReplacement(View support,BuildPlanRegistry.Task floor,WorldCellsPort.Observation observation);}
    @FunctionalInterface public interface FloorRecoveryProof {boolean verified(View support,BuildPlanRegistry.Task floor,WorldCellsPort.Observation observation);}
    private record FloorScope(OperationId operation,CellKey cell,OperationId fence) {}
    private FloorScope floorScope;
    private OperationId supportScope;
    private final BuildPlanRegistry builds;
    private static final class Record {
        final Spec spec;State state;long revision,handoffEpoch;final Map<UUID,Use> users=new HashMap<>();
        Record(Spec spec,State state,long revision){this.spec=spec;this.state=state;this.revision=revision;}
        View view(){return new View(spec,state,revision,users,handoffEpoch);}
    }
    private final JournalEngine journal;private final TowerRegistry towers;private final FloorRegistry floors;
    private final LandPreparation preparation;private final WorldMutationGateway world;private final ResourceCoordinator resources;private final CellWorkDriver driver;
    private final Map<UUID,Record> records=new LinkedHashMap<>();private final Map<CellKey,UUID> active=new HashMap<>();private final NavigableSet<UUID> activeIds=new TreeSet<>();
    public ScaffoldSupportRegistry(JournalEngine journal,TowerRegistry towers,FloorRegistry floors,LandPreparation preparation,WorldMutationGateway world,ResourceCoordinator resources,CellWorkDriver driver,BuildPlanRegistry builds){
        this.journal=journal;this.towers=towers;this.floors=floors;this.preparation=preparation;this.world=world;this.resources=resources;this.driver=driver;this.builds=builds;
        journal.registerModule(new CheckpointModule("scaffold-support-v1",Map.of("scaffold.register.v1",this::installHeader,"scaffold.join.v1",this::join,"scaffold.release.v1",this::release,"scaffold.phase.v1",this::phase),
                Map.of("snapshot.scaffold.v1",this::installHeader,"snapshot.scaffold.use.v1",this::restoreUse),this::snapshot));
        journal.registerTransactionValidator(this::validateFrame);
    }
    public int activeCount(){journal.requireHealthy();return activeIds.size();}
    public Optional<UUID> nextActive(UUID after){journal.requireHealthy();if(activeIds.isEmpty())return Optional.empty();var next=after==null?activeIds.first():activeIds.higher(after);return Optional.of(next==null?activeIds.first():next);}
    private java.util.function.Predicate<CellKey> admission=c->true;
    public void installAdmissionGuard(java.util.function.Predicate<CellKey> guard){journal.checkThread();admission=Objects.requireNonNull(guard);}
    public boolean activeForFrame(CellKey cell){journal.requireFrameValidation();return active.containsKey(cell);}
    public boolean hasActiveWithin(java.util.function.Predicate<CellKey> region){journal.requireHealthy();return active.keySet().stream().anyMatch(region);}
    public boolean hasActive(CellKey cell){journal.requireHealthy();return active.containsKey(cell);}
    public Optional<View> activeAt(CellKey cell){journal.requireHealthy();var id=active.get(cell);return id==null?Optional.empty():Optional.of(record(id).view());}
    public Optional<View> view(UUID id){journal.requireHealthy();var r=records.get(id);return r==null?Optional.empty():Optional.of(r.view());}
    private Record record(UUID id){var r=records.get(id);if(r==null)throw new IllegalArgumentException("unknown support");return r;}
    private void requireZone(Spec s){if(towers.ownerAt(s.cell()).filter(s.tower()::equals).isEmpty()||!floors.containsHeight(s.tower(),s.cell().y())||!preparation.readyAt(s.cell()))throw new IllegalArgumentException("support outside build zone");}
    public Transition<Use> planRequest(Spec spec,UUID builder,NeedPort need){
        journal.requirePlanning();Objects.requireNonNull(builder);var old=records.get(spec.id());
        if(old!=null){if(!old.spec.equals(spec)||(old.state!=State.REQUESTED&&old.state!=State.SUPPORTED)||!old.users.containsKey(builder))throw new IllegalArgumentException("stale/reused support request");return Transition.done(old.users.get(builder));}
        requireZone(spec);if(!admission.test(spec.cell()))throw new IllegalArgumentException("shaft scaffold mandate required");if(builds.claimAt(spec.cell()).filter(t->t.state()==BuildPlanRegistry.State.VERIFIED).isPresent())throw new IllegalArgumentException("commissioned cell cannot become temporary support");if(active.containsKey(spec.cell())||world.activeOperation(spec.cell()).isPresent()||resources.fenced(spec.cell()))throw new IllegalArgumentException("support cell busy");
        if(!need.neededNow(spec,builder))throw new IllegalArgumentException("no JIT reach/route need");
        var use=new Use(spec.id(),builder,1);return Transition.of(use,header("scaffold.register.v1",spec,State.REQUESTED,0),useEvent("scaffold.join.v1",use));
    }
    public Transition<Use> planJoin(UUID id,long expectedRevision,UUID builder,NeedPort need){
        journal.requirePlanning();Objects.requireNonNull(builder);var r=record(id);
        if(r.state!=State.REQUESTED&&r.state!=State.SUPPORTED)throw new IllegalArgumentException("support not joinable");
        if(r.revision!=expectedRevision)throw new IllegalArgumentException("stale support generation");
        var old=r.users.get(builder);if(old!=null)return Transition.done(old);
        if(r.users.size()>=128||!need.neededNow(r.spec,builder))throw new IllegalArgumentException("support users or JIT need");
        var use=new Use(id,builder,Math.addExact(r.revision,1));return Transition.of(use,useEvent("scaffold.join.v1",use));
    }
    public Transition<Boolean> planRelease(Use token,WorldCellsPort port,ClearancePort clearance){
        journal.requirePlanning();var r=record(token.support());if(!token.equals(r.users.get(token.builder())))return Transition.done(false);
        if(port.observe(r.spec.cell()).availability()!=WorldCellsPort.Availability.ENTITY_TICKING||!clearance.clearNow(r.spec,Optional.of(token.builder())))return Transition.done(false);
        return Transition.of(true,useEvent("scaffold.release.v1",token));
    }
    public Transition<Step> planCreateStep(UUID id,WorldCellsPort port,AccessPort access){
        journal.requirePlanning();var r=record(id);
        if(r.state!=State.REQUESTED)return done(Status.BLOCKED,"SUPPORT_NOT_REQUESTED");
        var observation=port.observe(r.spec.cell());
        if(observation.availability()!=WorldCellsPort.Availability.ENTITY_TICKING)return done(Status.WAIT_UNLOADED,"SUPPORT_UNAVAILABLE");
        boolean alreadySupport=r.spec.support().equals(observation.fingerprint());
        if(r.users.isEmpty()&&!alreadySupport)return done(Status.BLOCKED,"NO_REMAINING_SUPPORT_NEED");
        if(alreadySupport&&world.operation(r.spec.create().operation()).isEmpty())return done(Status.BLOCKED,"UNOWNED_MATCHING_SUPPORT");
        if(!alreadySupport&&!r.spec.air().equals(observation.fingerprint()))return done(Status.BLOCKED,"FOREIGN_SUPPORT_BLOCK");
        var guarded=WorldCellsPort.guarded(port,(i,o)->o.availability()==WorldCellsPort.Availability.ENTITY_TICKING&&r.spec.air().equals(o.fingerprint())&&!r.users.isEmpty()&&access.check(r.spec.create(),o)==Access.ALLOW);
        var step=scopedSupportStep(r.spec.create(),guarded,access);
        if(step.value().status()!=Status.VERIFIED)return step;
        var fence=resources.planMarkPhysicalFence(r.spec.cell(),r.spec.fence());
        var events=new ArrayList<>(fence.events());events.add(phaseEvent(r,State.SUPPORTED));
        return Transition.of(step.value(),events);
    }
    /** Narrow, transient authorization; the physical fence is never removed during replacement. */
    public boolean permitsFloorWrite(OperationId operation,CellKey cell,OperationId fence){return new FloorScope(operation,cell,fence).equals(floorScope);}
    /** Native floor replacement can borrow only the currently executing, exact fenced
     * floor operation. No new native permit or permanent capability is created. */
    public boolean permitsFloorWrite(MutationIntent intent){
        var id=active.get(intent.cell());if(id==null)return false;var r=record(id);
        var task=builds.claimAt(intent.cell()).orElse(null);
        return r.state==State.HANDOFF&&task!=null&&floorTask(r,task)&&task.state()==BuildPlanRegistry.State.PENDING
            &&ownsFence(r)&&permitsFloorWrite(intent.id(),intent.cell(),r.spec.fence())
            &&floorWork(r,task,r.handoffEpoch).operation().equals(intent.id())&&intent.tower().equals(r.spec.tower())
            &&intent.before().equals(r.spec.support())&&intent.after().equals(task.spec().target());
    }
    private Transition<Step> scopedSupportStep(Work work,WorldCellsPort port,AccessPort access){
        if(supportScope!=null||floorScope!=null)throw new IllegalStateException("nested support authority");
        supportScope=work.operation();try{return driver.planStep(work,port,access);}finally{supportScope=null;}
    }
    public boolean allowsGatewayStage(MutationIntent intent){return allowsMutation(intent.id(),intent.cell());}
    private boolean allowsMutation(OperationId operation,CellKey cell){
        var id=active.get(cell);if(id==null)return true;var r=record(id);
        return switch(r.state){
            case REQUESTED -> r.spec.create().operation().equals(operation)&&operation.equals(supportScope);
            case RETIRING -> r.spec.retire().operation().equals(operation)&&operation.equals(supportScope);
            case HANDOFF -> permitsFloorWrite(operation,cell,r.spec.fence());
            default -> false;
        };
    }
    /** Raw gateway calls must not borrow a scaffold's authority, even just to prepare an attempt. */
    public boolean allowsGatewayAdvance(OperationId operation){
        var entry=world.operation(operation).orElse(null);if(entry==null)return true;
        return allowsMutation(operation,entry.intent().cell());
    }
    private Work floorWork(Record r,BuildPlanRegistry.Task task,long epoch){
        var project=UUID.nameUUIDFromBytes(("floor-handoff/"+r.spec.id()+"/"+task.section()+"/"+epoch).getBytes(StandardCharsets.UTF_8));
        return new Work(Source.SCAFFOLD_FLOOR_HANDOFF,project,task.tower(),task.spec().cell(),task.spec().target());
    }
    private boolean floorTask(Record r,BuildPlanRegistry.Task task){
        return task.tower().equals(r.spec.tower())&&task.spec().cell().equals(r.spec.cell())&&!task.spec().target().equals(r.spec.air())&&!task.spec().target().equals(r.spec.support())&&builds.claimAt(r.spec.cell()).filter(task::equals).isPresent();
    }
    private boolean ownsFence(Record r){return resources.fenceAuthority(r.spec.cell()).filter(r.spec.fence()::equals).isPresent();}
    /** Called only by the assigned build executor. Staging and replacement never create an air gap. */
    Transition<Step> planFloorStep(BuildPlanRegistry.Task task,WorldCellsPort port,AccessPort access,FloorProof proof){
        journal.requirePlanning();var id=active.get(task.spec().cell());if(id==null)return done(Status.BLOCKED,"NO_ACTIVE_SUPPORT");var r=record(id);
        if(!floorTask(r,task)||task.state()!=BuildPlanRegistry.State.PENDING||!ownsFence(r))return done(Status.BLOCKED,"FLOOR_AUTHORITY_MISMATCH");
        var observed=port.observe(r.spec.cell());
        if(observed.availability()!=WorldCellsPort.Availability.ENTITY_TICKING)return done(Status.WAIT_UNLOADED,"FLOOR_UNAVAILABLE");
        if(!proof.safeReplacement(r.view(),task,observed)||access.check(floorWork(r,task,r.state==State.SUPPORTED?Math.addExact(r.handoffEpoch,1):r.handoffEpoch),observed)!=Access.ALLOW)return done(Status.BLOCKED,"FLOOR_REPLACEMENT_NOT_PROVEN");
        if(r.state==State.SUPPORTED)return beginFloor(r,task,observed);
        if(r.state!=State.HANDOFF)return done(Status.BLOCKED,"SUPPORT_NOT_REPLACEABLE");
        return advanceFloor(r,task,port,access,proof);
    }
    private Transition<Step> beginFloor(Record r,BuildPlanRegistry.Task task,WorldCellsPort.Observation observed){
        if(!r.spec.support().equals(observed.fingerprint())||world.activeOperation(r.spec.cell()).isPresent()||world.operation(floorWork(r,task,Math.addExact(r.handoffEpoch,1)).operation()).isPresent()||!world.cellState(r.spec.cell()).filter(c->!c.quarantined()&&c.owner().equals(r.spec.tower())&&c.expected().equals(r.spec.support())).isPresent())return done(Status.BLOCKED,"SUPPORT_NOT_CURRENT");
        return Transition.of(new Step(Status.PROGRESS,"FLOOR_HANDOFF_STARTED"),phaseEvent(r,State.HANDOFF));
    }
    private Transition<Step> advanceFloor(Record r,BuildPlanRegistry.Task task,WorldCellsPort port,AccessPort access,FloorProof proof){
        var work=floorWork(r,task,r.handoffEpoch);
        var guarded=WorldCellsPort.guarded(port,(intent,expected)->expected.availability()==WorldCellsPort.Availability.ENTITY_TICKING&&intent.id().equals(work.operation())&&r.spec.support().equals(expected.fingerprint())&&ownsFence(r)&&floorTask(r,task)&&proof.safeReplacement(r.view(),task,expected)&&access.check(work,expected)==Access.ALLOW);
        if(floorScope!=null)throw new IllegalStateException("nested floor authority");
        Transition<Step> step;
        floorScope=new FloorScope(work.operation(),r.spec.cell(),r.spec.fence());
        try{step=driver.planStep(work,guarded,(w,o)->access.check(w,o)==Access.ALLOW?Access.ALLOW:Access.DENY);}finally{floorScope=null;}
        if(step.value().status()!=Status.VERIFIED)return step;
        if(!step.events().isEmpty()||!world.operation(work.operation()).filter(e->e.phase()==WorldMutationGateway.Phase.VERIFIED).isPresent())return done(Status.BLOCKED,"FLOOR_RECEIPT_REQUIRED");
        return Transition.of(step.value(),phaseEvent(r,State.PERMANENT),builds.confirmation(task));
    }
    /** Reconcile an unknown/terminal replacement without manufacturing a write receipt.
     * Trusted recovery must establish provenance and continuous safety of the observed support or floor. */
    Transition<Boolean> planRecoverFloor(BuildPlanRegistry.Task task,long expectedEpoch,WorldCellsPort port,FloorRecoveryProof proof){
        journal.requirePlanning();var id=active.get(task.spec().cell());if(id==null)return Transition.done(false);var r=record(id);
        if(r.state!=State.HANDOFF||r.handoffEpoch!=expectedEpoch||!floorTask(r,task)||task.state()!=BuildPlanRegistry.State.PENDING||!ownsFence(r)||world.activeOperation(r.spec.cell()).isPresent())return Transition.done(false);
        var cell=world.cellState(r.spec.cell()).orElse(null);if(cell==null||!cell.quarantined()||!cell.owner().equals(r.spec.tower()))return Transition.done(false);
        var observation=port.observe(r.spec.cell());if(observation.availability()!=WorldCellsPort.Availability.ENTITY_TICKING)return Transition.done(false);
        boolean floor=task.spec().target().equals(observation.fingerprint());if(!floor&&!r.spec.support().equals(observation.fingerprint()))return Transition.done(false);
        if(!proof.verified(r.view(),task,observation))return Transition.done(false);
        return reconcileFloor(r,task,cell,observation,floor,port);
    }
    private Transition<Boolean> reconcileFloor(Record r,BuildPlanRegistry.Task task,WorldMutationGateway.Cell cell,WorldCellsPort.Observation observation,boolean floor,WorldCellsPort port){
        var work=floorWork(r,task,r.handoffEpoch);
        var observed=new WorldCellsPort(){
            public Observation observe(CellKey c){var o=port.observe(c);return o.equals(observation)?o:new Observation(Availability.UNAVAILABLE,null,o.generation());}
            public WriteResult compareWrite(MutationIntent i,Observation o){return WriteResult.REFUSED_NO_WRITE;}
        };
        var adoption=world.planAdoptObserved(new WorldMutationGateway.Reconciliation(work.manual(cell.revision()),r.spec.cell(),r.spec.tower(),cell.revision(),observation.fingerprint()),observed);
        if(adoption.value().code()!=WorldMutationGateway.Code.ACCEPTED||adoption.events().isEmpty())return Transition.done(false);
        var events=new ArrayList<>(adoption.events());events.add(phaseEvent(r,floor?State.PERMANENT:State.SUPPORTED));if(floor)events.add(builds.confirmation(task));
        return Transition.of(true,events).after(adoption.afterInstall());
    }
    /** Only clear the old support obligation after all bodies/return routes are clear. Never remove the new floor. */
    public Transition<Boolean> planClosePermanent(UUID id,WorldCellsPort port,ClearancePort clearance){
        journal.requirePlanning();var r=record(id);if(r.state!=State.PERMANENT||!r.users.isEmpty()||!ownsFence(r))return Transition.done(false);
        var task=builds.claimAt(r.spec.cell()).orElse(null);
        if(task==null||!floorTask(r,task)||task.state()!=BuildPlanRegistry.State.VERIFIED||!clearance.clearNow(r.spec,Optional.empty())||!matches(r.spec.cell(),task.spec().target(),port))return Transition.done(false);
        if(world.activeOperation(r.spec.cell()).isPresent()||!world.cellState(r.spec.cell()).filter(c->!c.quarantined()&&c.owner().equals(r.spec.tower())&&c.expected().equals(task.spec().target())).isPresent())return Transition.done(false);
        var release=resources.planReleaseVerifiedFence(r.spec.cell(),r.spec.fence());if(!release.value())throw new IllegalStateException("floor fence missing");
        var events=new ArrayList<>(release.events());events.add(phaseEvent(r,State.CLOSED));return Transition.of(true,events);
    }
    /** Damage after successful handoff is not a reason to keep an empty support obligation forever.
     * Preserve the design and actual block; the maintenance/audit owner handles the mismatch afterwards. */
    public Transition<Boolean> planCloseDamagedPermanent(UUID id,WorldCellsPort port,ClearancePort clearance){
        journal.requirePlanning();var r=record(id);if(r.state!=State.PERMANENT||!r.users.isEmpty()||!ownsFence(r))return Transition.done(false);
        var task=builds.claimAt(r.spec.cell()).orElse(null);if(task==null||!floorTask(r,task)||task.state()!=BuildPlanRegistry.State.VERIFIED||world.activeOperation(r.spec.cell()).isPresent())return Transition.done(false);
        var obs=port.observe(r.spec.cell());if(obs.availability()!=WorldCellsPort.Availability.ENTITY_TICKING||task.spec().target().equals(obs.fingerprint())||!clearance.clearNow(r.spec,Optional.empty())||!port.observe(r.spec.cell()).equals(obs))return Transition.done(false);
        var release=resources.planReleaseVerifiedFence(r.spec.cell(),r.spec.fence());if(!release.value())throw new IllegalStateException("floor fence missing");
        var events=new ArrayList<>(release.events());events.add(phaseEvent(r,State.CLOSED));return Transition.of(true,events);
    }
    /** Last route must be truly clear. Removing a reservation alone never removes the support fence. */
    public Transition<Boolean> planBeginRetirement(UUID id,WorldCellsPort port,ClearancePort clearance){
        journal.requirePlanning();var r=record(id);
        if(r.state!=State.SUPPORTED||!r.users.isEmpty()||!clearance.clearNow(r.spec,Optional.empty())||!matches(r.spec.cell(),r.spec.support(),port))return Transition.done(false);
        var release=resources.planReleaseVerifiedFence(r.spec.cell(),r.spec.fence());if(!release.value())throw new IllegalStateException("support fence missing");
        var events=new ArrayList<>(release.events());events.add(phaseEvent(r,State.RETIRING));return Transition.of(true,events);
    }
    /** Clearance rechecked every microstep, and compareWrite must separately check current body/route safety. */
    public Transition<Step> planRetireStep(UUID id,WorldCellsPort port,AccessPort access,ClearancePort clearance){
        journal.requirePlanning();var r=record(id);
        if(r.state!=State.RETIRING||!r.users.isEmpty()||!clearance.clearNow(r.spec,Optional.empty()))return done(Status.BLOCKED,"RETIREMENT_NOT_CLEAR");
        if(!allowedFingerprint(r.spec,port))return done(Status.BLOCKED,"SUPPORT_FOREIGN_OR_UNAVAILABLE");
        var guarded=WorldCellsPort.guarded(port,(i,o)->o.availability()==WorldCellsPort.Availability.ENTITY_TICKING&&r.spec.support().equals(o.fingerprint())&&clearance.clearNow(r.spec,Optional.empty())&&access.check(r.spec.retire(),o)==Access.ALLOW);
        var step=scopedSupportStep(r.spec.retire(),guarded,access);
        if(step.value().status()!=Status.VERIFIED)return step;
        return Transition.of(step.value(),phaseEvent(r,State.CLOSED));
    }
    /** Cancel before physical placement only; an unresolved attempt or actual support is not cancellation. */
    public Transition<Boolean> planCancelUnplaced(UUID id,WorldCellsPort port,ClearancePort clearance){
        journal.requirePlanning();var r=record(id);
        if(r.state!=State.REQUESTED||!r.users.isEmpty()||!clearance.clearNow(r.spec,Optional.empty())||!matches(r.spec.cell(),r.spec.air(),port))return Transition.done(false);
        var op=world.operation(r.spec.create().operation()).orElse(null);
        var live=world.activeOperation(r.spec.cell()).orElse(null);
        if(live==null){
            if(op!=null&&!cancelledOrReconciledToAir(r,op))return Transition.done(false);
            return Transition.of(true,phaseEvent(r,State.CLOSED));
        }
        if(op==null||!r.spec.create().operation().equals(live))return Transition.done(false);
        var revoke=op.phase()==WorldMutationGateway.Phase.PREPARED?world.planSupersedePrepared(live,r.spec.tower()):world.planCancelLiveUnwritten(live,r.spec.tower());
        if(revoke.value().code()!=WorldMutationGateway.Code.ACCEPTED){
            // An old-boot attempt must be quarantined, not treated as unplaced. After explicit
            // authorized reconciliation to air, the ordinary no-active branch can close it.
            if(op.phase()!=WorldMutationGateway.Phase.ATTEMPTED)return Transition.done(false);
            var audit=world.planAudit(r.spec.cell(),port);
            return new Transition<>(audit.events(),false,audit.afterInstall());
        }
        var events=new ArrayList<>(revoke.events());events.add(phaseEvent(r,State.CLOSED));
        return Transition.of(true,events).after(revoke.afterInstall());
    }
    private boolean cancelledOrReconciledToAir(Record r,WorldMutationGateway.Entry op){
        if(op.phase()==WorldMutationGateway.Phase.ATTEMPTED||op.phase()==WorldMutationGateway.Phase.PREPARED)return false;
        return world.cellState(r.spec.cell()).filter(c->!c.quarantined()&&c.owner().equals(r.spec.tower())&&c.expected().equals(r.spec.air())).isPresent();
    }
    private static boolean matches(CellKey c,String expected,WorldCellsPort port){var o=port.observe(c);return o.availability()==WorldCellsPort.Availability.ENTITY_TICKING&&expected.equals(o.fingerprint());}
    private static boolean allowedFingerprint(Spec s,WorldCellsPort port){var o=port.observe(s.cell());return o.availability()==WorldCellsPort.Availability.ENTITY_TICKING&&(s.air().equals(o.fingerprint())||s.support().equals(o.fingerprint()));}
    /** A raw fence release cannot sever an active scaffold's durable obligation. Legacy retirement frames already satisfy this. */
    private void validateFrame(List<Event> frame){
        for(var e:frame){
            if(e.kind().equals("safety.release.v1"))validateFenceRelease(e,frame);
            else if(e.kind().equals("scaffold.phase.v1"))validateHandoffPhase(e,frame);
        }
    }
    private void validateFenceRelease(Event e,List<Event> frame){
        var f=e.fields();var cell=new CellKey(f.get(0),Integer.parseInt(f.get(1)),Integer.parseInt(f.get(2)),Integer.parseInt(f.get(3)));
        var id=active.get(cell);if(id==null)return;var r=record(id);
        if(!r.spec.fence().value().toString().equals(f.get(4)))return;
        State next=switch(r.state){case SUPPORTED->State.RETIRING;case PERMANENT->State.CLOSED;default->null;};
        if(next==null||!frame.contains(phaseEvent(r,next)))throw new IllegalArgumentException("scaffold fence requires same-frame lifecycle release");
    }
    private void validateHandoffPhase(Event e,List<Event> frame){
        var r=records.get(UUID.fromString(e.fields().get(0)));if(r==null||r.state!=State.HANDOFF)return;
        var next=State.valueOf(e.fields().get(1));var cell=r.spec.cell();
        if(next==State.PERMANENT&&!frame.stream().anyMatch(v->v.kind().equals("build.phase.v1")&&sameCell(v.fields(),1,cell)&&v.fields().get(5).equals("VERIFIED")))throw new IllegalArgumentException("floor handoff requires same-frame build confirmation");
        if(next==State.SUPPORTED&&!frame.stream().anyMatch(v->v.kind().equals("cell.reconcile.v1")&&sameCell(v.fields(),1,cell)&&v.fields().get(7).equals(r.spec.support())))throw new IllegalArgumentException("floor retry requires same-frame support reconciliation");
    }
    private static boolean sameCell(List<String> f,int i,CellKey c){return f.get(i).equals(c.dimension())&&Integer.parseInt(f.get(i+1))==c.x()&&Integer.parseInt(f.get(i+2))==c.y()&&Integer.parseInt(f.get(i+3))==c.z();}
    private void installHeader(Event e){
        var f=e.fields();var spec=new Spec(UUID.fromString(f.get(0)),new TowerId(UUID.fromString(f.get(1))),new CellKey(f.get(2),Integer.parseInt(f.get(3)),Integer.parseInt(f.get(4)),Integer.parseInt(f.get(5))),f.get(6),f.get(7));
        var r=new Record(spec,State.valueOf(f.get(8)),Long.parseLong(f.get(9)));r.handoffEpoch=f.size()>10?Long.parseLong(f.get(10)):0;if(r.handoffEpoch<0)throw new IllegalStateException("invalid handoff epoch");if(r.revision<0||records.putIfAbsent(spec.id(),r)!=null)throw new IllegalStateException("duplicate support");
        if(r.state!=State.CLOSED){if(active.putIfAbsent(spec.cell(),spec.id())!=null||!activeIds.add(spec.id()))throw new IllegalStateException("duplicate active support");}
    }
    private void join(Event e){var use=decodeUse(e);var r=record(use.support());if((r.state!=State.REQUESTED&&r.state!=State.SUPPORTED)||use.generation()!=Math.addExact(r.revision,1)||r.users.putIfAbsent(use.builder(),use)!=null)throw new IllegalStateException("invalid support join");r.revision=use.generation();}
    private void release(Event e){var use=decodeUse(e);var r=record(use.support());if(!r.users.remove(use.builder(),use))throw new IllegalStateException("invalid support release");r.revision=Math.addExact(r.revision,1);}
    private void phase(Event e){
        var f=e.fields();var r=record(UUID.fromString(f.get(0)));var next=State.valueOf(f.get(1));long rev=Long.parseLong(f.get(2));
        if(rev!=Math.addExact(r.revision,1)||!validPhase(r,next))throw new IllegalStateException("invalid support phase");
        if(next==State.HANDOFF)r.handoffEpoch=Math.addExact(r.handoffEpoch,1);r.state=next;r.revision=rev;if(next==State.CLOSED){if(!active.remove(r.spec.cell(),r.spec.id())||!activeIds.remove(r.spec.id()))throw new IllegalStateException("missing active support");}
    }
    private static boolean validPhase(Record r,State next){return switch(r.state){case REQUESTED->next==State.SUPPORTED||next==State.CLOSED&&r.users.isEmpty();case SUPPORTED->next==State.HANDOFF||next==State.RETIRING&&r.users.isEmpty();case HANDOFF->next==State.PERMANENT||next==State.SUPPORTED;case PERMANENT->next==State.CLOSED&&r.users.isEmpty();case RETIRING->next==State.CLOSED&&r.users.isEmpty();case CLOSED->false;};}
    private void restoreUse(Event e){var use=decodeUse(e);var r=record(use.support());if(use.generation()<1||use.generation()>r.revision||r.users.putIfAbsent(use.builder(),use)!=null)throw new IllegalStateException("invalid snapshot use");}
    public void validateRestored(){
        journal.requireHealthy();for(var r:records.values()){
            requireZone(r.spec);
            if((r.state==State.CLOSED||r.state==State.RETIRING)&&!r.users.isEmpty())throw new IllegalStateException("retiring support has users");
            if((r.state==State.SUPPORTED||r.state==State.HANDOFF||r.state==State.PERMANENT)&&!ownsFence(r))throw new IllegalStateException("supported scaffold without fence");
            if(r.state==State.HANDOFF||r.state==State.PERMANENT){var task=builds.claimAt(r.spec.cell()).orElseThrow();if(r.handoffEpoch<1||!floorTask(r,task)||task.state()!=(r.state==State.HANDOFF?BuildPlanRegistry.State.PENDING:BuildPlanRegistry.State.VERIFIED))throw new IllegalStateException("orphan floor handoff");}
        }
    }
    private static Event header(String kind,Spec s,State state,long revision){return header(kind,s,state,revision,0);}
    private static Event header(String kind,Spec s,State state,long revision,long epoch){var c=s.cell();return Event.of(kind,s.id(),s.tower().value(),c.dimension(),c.x(),c.y(),c.z(),s.air(),s.support(),state,revision,epoch);}
    private static Event useEvent(String kind,Use u){return Event.of(kind,u.support(),u.builder(),u.generation());}
    private static Use decodeUse(Event e){var f=e.fields();return new Use(UUID.fromString(f.get(0)),UUID.fromString(f.get(1)),Long.parseLong(f.get(2)));}
    private static Event phaseEvent(Record r,State s){return Event.of("scaffold.phase.v1",r.spec.id(),s,Math.addExact(r.revision,1));}
    private Stream<Event> snapshot(){return records.values().stream().flatMap(r->Stream.concat(Stream.of(header("snapshot.scaffold.v1",r.spec,r.state,r.revision,r.handoffEpoch)),r.users.values().stream().map(u->useEvent("snapshot.scaffold.use.v1",u))));}
}
