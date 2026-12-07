package com.simblocktower.foundation.maintenance;

import com.simblocktower.foundation.business.ReceptionBook;
import com.simblocktower.foundation.construction.BuildPlanRegistry;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.MaintenanceBudget;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.person.PersonRegistry;
import com.simblocktower.foundation.person.TripCoordinator;
import com.simblocktower.foundation.resources.ResourceCoordinator;
import com.simblocktower.foundation.world.*;
import com.simblocktower.foundation.world.WorldMutationGateway.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Stream;

/** A damage reference is not a new design. Only the common gateway can perform the repair. */
public final class RepairBook {
    public enum Phase { REPORTED, RESERVED, ADOPTED, STAGED }
    public enum Outcome { PROGRESS, WAIT_BUDGET, WAIT_ACCESS, WAIT_UNLOADED, BLOCKED, REPAIRED, ABSENT }
    public record Damage(OperationId id,TowerId tower,UUID section,CellKey cell,long baseRevision,String observed,String target,long cost,boolean credit,Phase phase,long reservationGeneration){
        public Damage{Objects.requireNonNull(id);Objects.requireNonNull(tower);Objects.requireNonNull(section);Objects.requireNonNull(cell);Objects.requireNonNull(phase);com.simblocktower.foundation.core.Ids.text(observed);com.simblocktower.foundation.core.Ids.text(target);if(baseRevision<0||reservationGeneration<0||cost<=0||observed.equals(target))throw new IllegalArgumentException("damage state");}
        Damage with(Phase p){return new Damage(id,tower,section,cell,baseRevision,observed,target,cost,credit,p,reservationGeneration);}
        OperationId adoption(){return new OperationId(UUID.nameUUIDFromBytes(("maintenance-adopt:"+id.value()).getBytes(StandardCharsets.UTF_8)));}
    }
    /** Trusted server authority: classification/provenance, approved cost, no protected inventory or allowed edit. */
    @FunctionalInterface public interface DamageProof {boolean verified(Damage damage,WorldCellsPort.Observation observation);}
    /** Must prove current worker arrival, exclusive work mandate, safety and normal work duration as applicable. */
    @FunctionalInterface public interface WorkProof {boolean current(PersonRegistry.Person worker,Damage damage);}
    @FunctionalInterface public interface FundingProof {boolean exclusive(TowerId tower,long serial,long coins);}
    /** Current observations for the already assigned maintenance post. No implicit travel or work. */
    public record Ports(WorldCellsPort world,DamageProof damage,WorkProof work){public Ports{Objects.requireNonNull(world);Objects.requireNonNull(damage);Objects.requireNonNull(work);}}
    public record WorkKey(int priority,CellKey cell) implements Comparable<WorkKey>{
        public int compareTo(WorkKey other){int c=Integer.compare(priority,other.priority);return c==0?CELL_ORDER.compare(cell,other.cell):c;}
    }
    private static final Comparator<CellKey> CELL_ORDER=Comparator.comparing(CellKey::dimension).thenComparingInt(CellKey::y).thenComparingInt(CellKey::x).thenComparingInt(CellKey::z);
    private final NavigableSet<WorkKey> active=new TreeSet<>();
    private final Map<CellKey,WorkKey> workKeys=new HashMap<>();
    private final JournalEngine journal;private final BuildPlanRegistry builds;private final ReceptionBook reception;
    private final WorldMutationGateway world;private final ResourceCoordinator resources;private final MaintenanceBudget budget;
    private final PersonRegistry people;private final TripCoordinator trips;
    private final Map<CellKey,Damage> damages=new HashMap<>();
    private final Map<OperationId,CellKey> activeIds=new HashMap<>();
    private OperationId authorizedAdvance;
    public RepairBook(JournalEngine j,BuildPlanRegistry builds,ReceptionBook reception,WorldMutationGateway world,ResourceCoordinator resources,MaintenanceBudget budget,PersonRegistry people,TripCoordinator trips){
        journal=j;this.builds=builds;this.reception=reception;this.world=world;this.resources=resources;this.budget=budget;this.people=people;this.trips=trips;
        j.registerModule(new CheckpointModule("repair-book-v1",Map.of("repair.damage.v1",this::apply,"repair.done.v1",this::finish,"repair.release.v1",this::release),Map.of("snapshot.repair.damage.v1",this::restore),this::snapshot));
        j.registerTransactionValidator(RepairBook::validateFrame);
    }
    public boolean damageForFrame(CellKey cell){journal.requireFrameValidation();return damages.containsKey(cell);}
    public Optional<Damage> damage(CellKey cell){journal.requireHealthy();return Optional.ofNullable(damages.get(cell));}
    public int activeCount(){journal.requireHealthy();return damages.size();}
    /** Scoped priority: registered AIR clearance candidates. Exact corridor classification requires spatial templates. */
    private void index(Damage d){int priority=d.target().equals("air")?0:1;var key=new WorkKey(priority,d.cell());if(workKeys.putIfAbsent(d.cell(),key)!=null||!active.add(key))throw new IllegalStateException("duplicate repair index");}
    private void unindex(CellKey cell){if(!active.remove(workKeys.remove(cell)))throw new IllegalStateException("missing repair index");}
    public Optional<WorkKey> nextActive(WorkKey after){journal.requireHealthy();if(active.isEmpty())return Optional.empty();var next=after==null?active.first():active.higher(after);return Optional.of(next==null?active.first():next);}
    public Transition<Outcome> planAutonomousStep(WorkKey key,Ports ports){
        journal.requirePlanning();var d=damages.get(key.cell());if(d==null)return Transition.done(Outcome.ABSENT);
        var post=reception.post(d.tower(),ReceptionBook.Role.MAINTENANCE).orElse(null);
        if(post==null)return Transition.done(Outcome.WAIT_ACCESS);
        return planStep(d.cell(),d.id(),post.person(),post.jobGeneration(),ports.world(),ports.damage(),ports.work());
    }
    /** A repair intent may only advance through the coordinated financial receipt path. */
    public boolean allowsGatewayAdvance(OperationId id){return !activeIds.containsKey(id)||id.equals(authorizedAdvance); }
    public Transition<Boolean> planFund(TowerId tower,long serial,long coins,FundingProof proof){
        journal.requirePlanning();if(reception.layout(tower).isEmpty())throw new IllegalArgumentException("registered reception required");
        if(serial<=budget.account(tower).fundingSerial())return budget.planFund(tower,serial,coins);
        if(!proof.exclusive(tower,serial,coins))throw new IllegalArgumentException("funding custody not proven");
        return budget.planFund(tower,serial,coins);
    }
    public Transition<Damage> planReport(OperationId id,CellKey cell,long cost,WorldCellsPort port,DamageProof proof){
        journal.requirePlanning();var prior=damages.get(cell);if(prior!=null){if(!prior.id().equals(id)||prior.cost()!=cost)throw new IllegalArgumentException("damage already registered");return Transition.done(prior);}
        var task=builds.claimAt(cell).orElseThrow(()->new IllegalArgumentException("unregistered cell"));
        var state=world.cellState(cell).orElseThrow();
        requireDamageAuthority(id,cell,task,state);
        var obs=port.observe(cell);if(obs.availability()!=WorldCellsPort.Availability.ENTITY_TICKING||state.expected().equals(obs.fingerprint()))throw new IllegalArgumentException("no current damage observation");
        boolean credit=task.kind()==BuildPlanRegistry.Kind.RECEPTION&&reception.layout(task.tower()).filter(l->l.section().equals(task.section())&&reception.includesCell(l,cell)).isPresent();
        var d=new Damage(id,task.tower(),task.section(),cell,state.revision(),obs.fingerprint(),state.expected(),cost,credit,Phase.REPORTED,0);
        if(!proof.verified(d,obs))throw new IllegalArgumentException("damage/cost not authorized");
        var audit=world.planAudit(cell,port);if(audit.value().code()!=Code.QUARANTINED||audit.events().isEmpty())throw new IllegalArgumentException("damage observation changed");
        return append(audit,d,event("repair.damage.v1",d));
    }
    private void requireDamageAuthority(OperationId id,CellKey cell,BuildPlanRegistry.Task task,Cell state){
        if(task.state()!=BuildPlanRegistry.State.VERIFIED||!task.tower().equals(state.owner())||!task.spec().target().equals(state.expected())||state.quarantined()||world.activeOperation(cell).isPresent()||resources.fenced(cell)||world.operation(id).isPresent()||activeIds.containsKey(id))throw new IllegalArgumentException("unsafe damage authority");
    }
    public Transition<Outcome> planStep(CellKey cell,OperationId id,UUID worker,long jobGeneration,WorldCellsPort port,DamageProof damageProof,WorkProof workProof){
        journal.requirePlanning();var d=damages.get(cell);if(d==null)return Transition.done(Outcome.ABSENT);
        if(!d.id().equals(id)||!designCurrent(d))return Transition.done(Outcome.BLOCKED);
        if(!workerCurrent(d,worker,jobGeneration,workProof))return Transition.done(Outcome.WAIT_ACCESS);
        return switch(d.phase()){
            case REPORTED -> reserve(d);
            case RESERVED -> adopt(d,port,damageProof);
            case ADOPTED -> stage(d,port,damageProof);
            case STAGED -> execute(d,worker,jobGeneration,port,damageProof,workProof);
        };
    }
    /** Release only before adoption/staging. Damage and quarantine remain; no physical action is claimed. */
    public Transition<Boolean> planReleaseUnstarted(CellKey cell,OperationId id,long generation){
        journal.requirePlanning();var d=damages.get(cell);
        if(d==null||!d.id().equals(id)||d.phase()!=Phase.RESERVED||d.reservationGeneration()!=generation||world.operation(id).isPresent()||world.activeOperation(cell).isPresent())return Transition.done(false);
        var release=budget.planRelease(d.tower(),d.cost());return append(release,true,event("repair.release.v1",d));
    }
    private void release(Event e){var d=decode(e);if(d.phase()!=Phase.RESERVED||!d.equals(damages.get(d.cell())))throw new IllegalStateException("stale repair release");damages.put(d.cell(),new Damage(d.id(),d.tower(),d.section(),d.cell(),d.baseRevision(),d.observed(),d.target(),d.cost(),d.credit(),Phase.REPORTED,Math.addExact(d.reservationGeneration(),1)));}
    private boolean designCurrent(Damage d){return builds.claimAt(d.cell()).filter(t->t.state()==BuildPlanRegistry.State.VERIFIED&&t.tower().equals(d.tower())&&t.section().equals(d.section())&&t.spec().target().equals(d.target())).isPresent();}
    private boolean workerCurrent(Damage d,UUID worker,long gen,WorkProof proof){
        var p=people.person(worker).orElse(null);
        return p!=null&&(p.body().state()==PersonRegistry.BodyState.NONE||people.authorizes(p.id(),p.body().entity(),p.body().generation()))&&p.jobGeneration()==gen&&p.job().type()==PersonRegistry.Employment.TOWER&&d.tower().equals(p.job().tower())&&p.job().role().equals("MAINTENANCE")&&trips.trip(worker).isEmpty()&&proof.current(p,d);
    }
    private Transition<Outcome> reserve(Damage d){
        var p=budget.planReserve(d.tower(),d.cost(),d.credit());if(!p.value())return Transition.done(Outcome.WAIT_BUDGET);
        return append(p,Outcome.PROGRESS,event("repair.damage.v1",d.with(Phase.RESERVED)));
    }
    private Transition<Outcome> adopt(Damage d,WorldCellsPort port,DamageProof proof){
        var obs=port.observe(d.cell());if(obs.availability()!=WorldCellsPort.Availability.ENTITY_TICKING)return Transition.done(Outcome.WAIT_UNLOADED);
        if(!d.observed().equals(obs.fingerprint())||!proof.verified(d,obs)||resources.fenced(d.cell()))return Transition.done(Outcome.BLOCKED);
        var p=world.planAdoptObserved(new Reconciliation(d.adoption(),d.cell(),d.tower(),d.baseRevision(),d.observed()),port);
        if(p.value().code()!=Code.ACCEPTED)return map(p);
        return append(p,Outcome.PROGRESS,event("repair.damage.v1",d.with(Phase.ADOPTED)));
    }
    private Transition<Outcome> stage(Damage d,WorldCellsPort port,DamageProof proof){
        var obs=port.observe(d.cell());if(obs.availability()!=WorldCellsPort.Availability.ENTITY_TICKING)return Transition.done(Outcome.WAIT_UNLOADED);
        if(!d.observed().equals(obs.fingerprint())||!proof.verified(d,obs)||resources.fenced(d.cell()))return Transition.done(Outcome.BLOCKED);
        var p=world.planStage(new MutationIntent(d.id(),d.tower(),d.cell(),Math.addExact(d.baseRevision(),1),d.observed(),d.target()));
        if(p.value().code()!=Code.ACCEPTED)return map(p);
        return append(p,Outcome.PROGRESS,event("repair.damage.v1",d.with(Phase.STAGED)));
    }
    private Transition<Outcome> execute(Damage d,UUID worker,long gen,WorldCellsPort port,DamageProof damageProof,WorkProof proof){
        // Precompute the financial transition before any physical write.
        var payment=budget.planCharge(d.tower(),d.cost());
        var settlement=event("repair.done.v1",d);
        // Pre-write authorization is checked again inside compareWrite; no independent block mutation.
        WorldCellsPort guarded=WorldCellsPort.guarded(port,(i,expected)->designCurrent(d)&&workerCurrent(d,worker,gen,proof)&&damageProof.verified(d,expected));
        Transition<Result> p;
        authorizedAdvance=d.id();
        try{p=world.planAdvance(d.id(),guarded);}finally{authorizedAdvance=null;}
        if(p.value().code()!=Code.COMPLETED)return map(p);
        // Only a new, actual gateway receipt can settle. A historical receipt alone cannot do so.
        if(p.events().isEmpty())return Transition.done(Outcome.BLOCKED);
        var events=new ArrayList<>(p.events());events.addAll(payment.events());events.add(settlement);
        return new Transition<>(events,Outcome.REPAIRED,p.afterInstall());
    }
    private static Transition<Outcome> map(Transition<Result> p){var r=p.value();Outcome o=r.reason().contains("UNLOADED")?Outcome.WAIT_UNLOADED:p.events().isEmpty()?Outcome.BLOCKED:Outcome.PROGRESS;return new Transition<>(p.events(),o,p.afterInstall());}
    private static <T> Transition<T> append(Transition<?> p,T value,Event e){var events=new ArrayList<>(p.events());events.add(e);return new Transition<>(events,value,p.afterInstall());}
    private void apply(Event e){var d=decode(e);var old=damages.get(d.cell());if(old==null?d.phase()!=Phase.REPORTED:!old.with(d.phase()).equals(d)||d.phase().ordinal()!=old.phase().ordinal()+1)throw new IllegalStateException("damage transition");if(old==null&&activeIds.putIfAbsent(d.id(),d.cell())!=null)throw new IllegalStateException("duplicate repair operation");damages.put(d.cell(),d);if(old==null)index(d);}
    private void finish(Event e){var d=decode(e);if(d.phase()!=Phase.STAGED||!d.equals(damages.remove(d.cell())))throw new IllegalStateException("repair settlement mismatch");activeIds.remove(d.id(),d.cell());unindex(d.cell());}
    private void restore(Event e){var d=decode(e);if(damages.putIfAbsent(d.cell(),d)!=null||activeIds.putIfAbsent(d.id(),d.cell())!=null)throw new IllegalStateException("duplicate damage");index(d);}
    public void validateRestored(){journal.requireHealthy();var reserved=new HashMap<TowerId,Long>();for(var d:damages.values()){if(!designCurrent(d))throw new IllegalStateException("orphan damage design");if(d.phase()!=Phase.REPORTED)reserved.merge(d.tower(),d.cost(),Math::addExact);}budget.validateReservations(reserved);}
    private static void validateFrame(List<Event> frame){
        var relevant=frame.stream().filter(e->e.kind().startsWith("repair.")||e.kind().equals("maintenance.reserve.v1")||e.kind().equals("maintenance.charge.v1")||e.kind().equals("maintenance.release.v1")).toList();
        if(relevant.isEmpty())return;
        var expected=new ArrayList<Event>();var actual=new ArrayList<Event>();
        for(Event e:relevant){
            switch(e.kind()){
                case "maintenance.reserve.v1","maintenance.charge.v1","maintenance.release.v1" -> actual.add(e);
                case "repair.damage.v1" -> {var d=decode(e);if(d.phase()==Phase.RESERVED)expected.add(Event.of("maintenance.reserve.v1",d.tower().value(),d.cost(),d.credit()));}
                case "repair.release.v1" -> {var d=decode(e);if(d.phase()!=Phase.RESERVED)throw new IllegalArgumentException("not reserved");expected.add(Event.of("maintenance.release.v1",d.tower().value(),d.cost()));}
                case "repair.done.v1" -> {var d=decode(e);expected.add(Event.of("maintenance.charge.v1",d.tower().value(),d.cost()));if(!frame.contains(Event.of("cell.phase.v1",d.id().value(),WorldMutationGateway.Phase.VERIFIED,"PHYSICAL_READBACK_CONFIRMED")))throw new IllegalArgumentException("repair requires fresh physical receipt");}
                default -> throw new IllegalArgumentException("unknown repair event");
            }
        }
        if(!expected.equals(actual))throw new IllegalArgumentException("repair budget transition must share frame");
    }
    private static Event event(String kind,Damage d){var c=d.cell();return Event.of(kind,d.id().value(),d.tower().value(),d.section(),c.dimension(),c.x(),c.y(),c.z(),d.baseRevision(),d.observed(),d.target(),d.cost(),d.credit(),d.phase(),d.reservationGeneration());}
    private static Damage decode(Event e){var f=e.fields();return new Damage(new OperationId(UUID.fromString(f.get(0))),new TowerId(UUID.fromString(f.get(1))),UUID.fromString(f.get(2)),new CellKey(f.get(3),Integer.parseInt(f.get(4)),Integer.parseInt(f.get(5)),Integer.parseInt(f.get(6))),Long.parseLong(f.get(7)),f.get(8),f.get(9),Long.parseLong(f.get(10)),Boolean.parseBoolean(f.get(11)),Phase.valueOf(f.get(12)),f.size()==13?0:Long.parseLong(f.get(13)));}
    private Stream<Event> snapshot(){return damages.values().stream().map(d->event("snapshot.repair.damage.v1",d));}
}
