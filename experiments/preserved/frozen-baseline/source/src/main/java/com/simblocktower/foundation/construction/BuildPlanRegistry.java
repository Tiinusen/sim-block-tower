package com.simblocktower.foundation.construction;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.resources.ResourceCoordinator;
import com.simblocktower.foundation.tower.*;
import com.simblocktower.foundation.world.WorldMutationGateway;
import com.simblocktower.foundation.world.WorldCellsPort;
import static com.simblocktower.foundation.construction.CellWorkDriver.*;
import com.simblocktower.foundation.world.WorldMutationGateway.Phase;
import java.util.*;
import java.util.stream.Stream;

/** Authoritative desired cells, including AIR. One current claim per absolute world cell.
 * Admission is a trusted approved section, not a player purchase, construction quote or room certificate. */
public final class BuildPlanRegistry {
    public static final int MAX_SECTION_CELLS=128;
    public enum Kind { SHELL, ROOM, TRANSIT, RECEPTION }
    public enum Policy { STRICT, SKIP_CLAIMED, TAKE_PLANNED_SHELL }
    public enum State { PENDING, VERIFIED, SUPERSEDED, SKIPPED }
    public record Spec(CellKey cell,String target,List<CellKey> prerequisites){
        public Spec {
            Objects.requireNonNull(cell);com.simblocktower.foundation.core.Ids.text(target);
            if(cell.dimension().length()>256||target.length()>1024)throw new IllegalArgumentException("section field serialization bound");
            prerequisites=List.copyOf(prerequisites);
            if(prerequisites.size()>8||new HashSet<>(prerequisites).size()!=prerequisites.size())throw new IllegalArgumentException("dependency bound or duplicate");
            if(prerequisites.stream().anyMatch(p->!p.dimension().equals(cell.dimension())))throw new IllegalArgumentException("cross-dimension dependency");
        }
    }
    public record Section(UUID id,TowerId tower,Kind kind,Policy policy,List<Spec> specs){
        public Section {
            Objects.requireNonNull(id);Objects.requireNonNull(tower);Objects.requireNonNull(kind);Objects.requireNonNull(policy);
            specs=List.copyOf(specs);if(specs.isEmpty()||specs.size()>MAX_SECTION_CELLS)throw new IllegalArgumentException("section size");
            if(policy==Policy.SKIP_CLAIMED&&kind!=Kind.SHELL||policy==Policy.TAKE_PLANNED_SHELL&&kind!=Kind.ROOM&&kind!=Kind.TRANSIT&&kind!=Kind.RECEPTION)
                throw new IllegalArgumentException("invalid overlap policy");
            validateDependencies(specs);
        }
        private static void validateDependencies(List<Spec> specs){
            Set<CellKey> preceding=new HashSet<>();
            for(Spec s:specs){if(!preceding.containsAll(s.prerequisites())||!preceding.add(s.cell()))throw new IllegalArgumentException("dependency must precede cell; no cycles/duplicates");}
        }
    }
    public record Task(UUID section,TowerId tower,Kind kind,Spec spec,State state,long attempt){
        public Task(UUID section,TowerId tower,Kind kind,Spec spec,State state){this(section,tower,kind,spec,state,0);}
        public Task{if(attempt<0)throw new IllegalArgumentException("negative task attempt");}
        public Work work(){return new Work(Source.CONSTRUCTION,section,tower,spec.cell(),spec.target(),attempt);}
        Task withAttempt(long next){return new Task(section,tower,kind,spec,state,next);}
    }
    public record Summary(int pending,int verified,int superseded,int skipped){
        public boolean returnCrew(){return pending==0;}
        public boolean allSpecifiedCellsVerified(){return pending==0&&superseded==0&&skipped==0;}
    }
    private static final class Record {
        final UUID id;final TowerId tower;final Kind kind;final Policy policy;final int size;
        final Map<CellKey,Task> tasks=new LinkedHashMap<>();final NavigableMap<CellKey,Task> pending=new TreeMap<>(CELL_ORDER);final EnumMap<State,Integer> counts=new EnumMap<>(State.class);
        Record(UUID id,TowerId tower,Kind kind,Policy policy,int size){this.id=id;this.tower=tower;this.kind=kind;this.policy=policy;this.size=size;if(size<1||size>MAX_SECTION_CELLS)throw new IllegalArgumentException("section size");}
        void count(State state,int delta){counts.merge(state,delta,Integer::sum);}
        int count(State s){return counts.getOrDefault(s,0);}
        Summary summary(){return new Summary(count(State.PENDING),count(State.VERIFIED),count(State.SUPERSEDED),count(State.SKIPPED));}
        Section original(){return new Section(id,tower,kind,policy,tasks.values().stream().map(Task::spec).toList());}
    }
    private final JournalEngine journal;
    private final TowerRegistry towers;
    private final FloorRegistry floors;
    private final LandPreparation preparation;
    private final WorldMutationGateway world;
    private final ResourceCoordinator resources;
    private java.util.function.Predicate<UUID> registrationGuard=s->true,cancellationGuard=s->true;
    public void installCancellationGuard(java.util.function.Predicate<UUID> guard){journal.checkThread();cancellationGuard=Objects.requireNonNull(guard);}
    public void installRegistrationGuard(java.util.function.Predicate<UUID> guard){journal.checkThread();registrationGuard=Objects.requireNonNull(guard);}
    private final Map<UUID,Record> sections=new LinkedHashMap<>();
    private final Map<CellKey,Task> claims=new HashMap<>();
    private static final Comparator<CellKey> CELL_ORDER=Comparator.comparing(CellKey::dimension).thenComparingInt(CellKey::y).thenComparingInt(CellKey::x).thenComparingInt(CellKey::z);
    private final Map<TowerId,NavigableMap<CellKey,Task>> pendingByTower=new HashMap<>();

    public BuildPlanRegistry(JournalEngine journal,TowerRegistry towers,FloorRegistry floors,LandPreparation preparation,WorldMutationGateway world,ResourceCoordinator resources){
        this.journal=journal;this.towers=towers;this.floors=floors;this.preparation=preparation;this.world=world;this.resources=resources;
        journal.registerModule(new CheckpointModule("build-plan-v1",Map.of("build.section.v1",this::installHeader,"build.task.v1",this::installTask,"build.phase.v1",this::applyPhase,"build.attempt.v1",this::applyAttempt),
                Map.of("snapshot.build.section.v1",this::installHeader,"snapshot.build.task.v1",this::installTask,"snapshot.build.attempt.v1",this::restoreAttempt),this::snapshot));
    }
    public Optional<Task> claimAt(CellKey cell){journal.requireHealthy();return Optional.ofNullable(claims.get(cell));}
    public Optional<Task> task(UUID section,CellKey cell){journal.requireHealthy();var record=sections.get(section);return record==null?Optional.empty():Optional.ofNullable(record.tasks.get(cell));}
    public Optional<Section> section(UUID id){journal.requireHealthy();var r=sections.get(id);return r==null?Optional.empty():Optional.of(r.original());}
    public Summary summary(UUID section){journal.requireHealthy();return requireSection(section).summary();}
    Optional<Task> pendingForFrame(UUID section,CellKey cell,TowerId tower){journal.requireFrameValidation();var task=claims.get(cell);return task!=null&&task.section().equals(section)&&task.tower().equals(tower)&&task.state()==State.PENDING?Optional.of(task):Optional.empty();}
    /** Exact pending tasks at the pre-frame boundary; no physical claim. */
    List<Task> commissionPending(UUID section,TowerId tower){
        journal.requireFrameValidation();var r=requireSection(section);var summary=r.summary();
        if(!r.tower.equals(tower)||summary.superseded()!=0||summary.skipped()!=0)throw new IllegalArgumentException("invalid operational commission plan");return List.copyOf(r.pending.values());
    }
    public List<Task> pending(UUID section){journal.requireHealthy();return requireSection(section).tasks.values().stream().filter(t->t.state()==State.PENDING).toList();}
    /** Bounded circular selection over current pending cells only, derived from journal reducers. */
    public List<Task> pendingAfter(TowerId tower,CellKey after,int budget){
        journal.requireHealthy();if(budget<1||budget>128)throw new IllegalArgumentException("pending budget");
        var tasks=pendingByTower.get(tower);if(tasks==null)return List.of();
        var batch=new ArrayList<Task>();
        appendPending(after==null?tasks.values():tasks.tailMap(after,false).values(),batch,budget);
        if(after!=null&&batch.size()<budget)appendPending(tasks.headMap(after,true).values(),batch,budget);
        return List.copyOf(batch);
    }
    private static void appendPending(Collection<Task> tasks,List<Task> result,int budget){
        for(var t:tasks){if(result.size()>=budget)break;result.add(t);}
    }
    /** A dedicated crew only searches its own bounded section. */
    public List<Task> pendingSectionAfter(UUID section,CellKey after,int budget){
        journal.requireHealthy();if(budget<1||budget>128)throw new IllegalArgumentException("pending budget");
        var tasks=requireSection(section).pending;
        var batch=new ArrayList<Task>();appendPending(after==null?tasks.values():tasks.tailMap(after,false).values(),batch,budget);
        if(after!=null&&batch.size()<budget)appendPending(tasks.headMap(after,true).values(),batch,budget);return List.copyOf(batch);
    }
    /** Historical completion is insufficient: require every current physical cell and no outstanding mutation/fence. */
    public boolean physicallyCurrent(UUID section,com.simblocktower.foundation.world.WorldCellsPort port){
        journal.requireHealthy();var r=requireSection(section);if(!r.summary().allSpecifiedCellsVerified())return false;
        for(var t:r.tasks.values()){
            var key=t.spec().cell();var o=port.observe(key);var c=world.cellState(key).orElse(null);
            if(o.availability()!=com.simblocktower.foundation.world.WorldCellsPort.Availability.ENTITY_TICKING||!t.spec().target().equals(o.fingerprint())||!ownedCurrent(t,c))return false;
        }
        return true;
    }
    public boolean usesGateway(WorldMutationGateway gateway){return world==gateway;}
    /** Ledger/ownership conditions only. NOT a physical or operational receipt. A caller must separately read the real volume. */
    public boolean verifiedOwnershipCurrent(UUID section){
        journal.requireHealthy();var r=requireSection(section);if(!r.summary().allSpecifiedCellsVerified())return false;
        for(var t:r.tasks.values()){
            var key=t.spec().cell();var c=world.cellState(key).orElse(null);
            if(!ownedCurrent(t,c))return false;
        }
        return true;
    }
    /** Current ownership of one canonical, physically VERIFIED task; not a world read. */
    public boolean verifiedTaskOwnershipCurrent(Task task){
        journal.requireHealthy();return task.state()==State.VERIFIED&&task(task.section(),task.spec().cell()).filter(task::equals).isPresent()&&ownedCurrent(task,world.cellState(task.spec().cell()).orElse(null));
    }
    private boolean ownedCurrent(Task t,WorldMutationGateway.Cell c){var key=t.spec().cell();return c!=null&&!c.quarantined()&&c.owner().equals(t.tower())&&c.expected().equals(t.spec().target())&&!resources.fenced(key)&&world.activeOperation(key).isEmpty();}
    boolean physicalPrerequisites(Task task,com.simblocktower.foundation.world.WorldCellsPort world){
        for(var cell:task.spec().prerequisites()){
            var p=task(task.section(),cell).orElseThrow();if(p.state()!=State.VERIFIED)return false;
            var o=world.observe(cell);if(o.availability()!=com.simblocktower.foundation.world.WorldCellsPort.Availability.ENTITY_TICKING||!p.spec().target().equals(o.fingerprint()))return false;
        }return true;
    }
    private Record requireSection(UUID id){var r=sections.get(id);if(r==null)throw new IllegalArgumentException("unknown section");return r;}
    private void requireBuildZone(TowerId tower,CellKey cell){
        if(!towers.ownerAt(cell).filter(tower::equals).isPresent()||!floors.containsHeight(tower,cell.y())||!preparation.readyAt(cell))
            throw new IllegalArgumentException("outside registered/prepared build zone");
    }
    public Transition<Summary> planRegister(Section section){
        journal.requirePlanning();var old=sections.get(section.id());
        if(old!=null){if(!old.original().equals(section))throw new IllegalArgumentException("section ID reuse");return Transition.done(old.summary());}
        if(!registrationGuard.test(section.id()))throw new IllegalArgumentException("section reserved for quoted order");
        List<Event> events=new ArrayList<>();events.add(header("build.section.v1",section));int skipped=0;
        Set<CellKey> omitted=new HashSet<>();
        for(Spec spec:section.specs()){
            requireBuildZone(section.tower(),spec.cell());
            if(spec.prerequisites().stream().anyMatch(omitted::contains))throw new IllegalArgumentException("dependency skipped by overlap policy");
            State state=resolveOverlap(section,spec,events);
            if(state==State.SKIPPED){skipped++;omitted.add(spec.cell());}
            events.add(taskEvent("build.task.v1",new Task(section.id(),section.tower(),section.kind(),spec,state)));
        }
        return Transition.of(new Summary(section.specs().size()-skipped,0,0,skipped),events);
    }
    private State resolveOverlap(Section section,Spec spec,List<Event> events){
        var old=claims.get(spec.cell());if(old==null)return State.PENDING;
        if(!old.tower().equals(section.tower()))throw new IllegalArgumentException("foreign spatial claim");
        if(section.policy()==Policy.SKIP_CLAIMED)return State.SKIPPED;
        if(section.policy()!=Policy.TAKE_PLANNED_SHELL||old.kind()!=Kind.SHELL||old.state()!=State.PENDING)
            throw new IllegalArgumentException("conflicting spatial claim; explicit replan required");
        supersedeUnwritten(old,events);
        events.add(phaseEvent(old,State.SUPERSEDED));return State.PENDING;
    }
    private void supersedeUnwritten(Task old,List<Event> events){
        if(resources.fenced(old.spec().cell()))throw new IllegalArgumentException("physical support/occupancy fence");
        var operation=world.operation(old.work().operation()).orElse(null);
        var active=world.activeOperation(old.spec().cell()).orElse(null);
        if(operation==null&&active==null)return;
        if(operation==null||operation.phase()!=Phase.PREPARED||!old.work().operation().equals(active))
            throw new IllegalArgumentException("attempted or physically changed cell; reconcile before replacing");
        var revoke=world.planSupersedePrepared(old.work().operation(),old.tower());
        if(revoke.value().code()!=WorldMutationGateway.Code.ACCEPTED||revoke.events().isEmpty())throw new IllegalArgumentException("world mandate cannot be revoked");
        events.addAll(revoke.events());
    }
    /** Trusted replan/cancellation of still unwritten tasks; no refund or physical demolition implied. */
    public Transition<Integer> planCancelPending(UUID section,TowerId tower,List<CellKey> cells){
        journal.requirePlanning();if(!cancellationGuard.test(section))throw new IllegalArgumentException("initial reception requires explicit recovery, not cancellation");var r=requireSection(section);cells=List.copyOf(cells);
        if(!r.tower.equals(tower)||cells.size()>MAX_SECTION_CELLS||new HashSet<>(cells).size()!=cells.size())throw new IllegalArgumentException("cancellation authority/bound");
        var events=new ArrayList<Event>();int count=0;
        for(var cell:cells){var old=r.tasks.get(cell);if(old==null)throw new IllegalArgumentException("unknown task");if(old.state()!=State.PENDING)continue;
            supersedeUnwritten(old,events);events.add(phaseEvent(old,State.SUPERSEDED));count++;}
        return Transition.of(count,events);
    }
    /** Internal executor only. Fresh no-write readback must have been checked in this same command. */
    Event confirmation(Task task){
        journal.requirePlanning();if(!task.equals(claims.get(task.spec().cell()))||task.state()!=State.PENDING)throw new IllegalStateException("stale task confirmation");
        return phaseEvent(task,State.VERIFIED);
    }
    private void installHeader(Event e){var f=e.fields();var r=new Record(UUID.fromString(f.get(0)),new TowerId(UUID.fromString(f.get(1))),Kind.valueOf(f.get(2)),Policy.valueOf(f.get(3)),Integer.parseInt(f.get(4)));if(sections.putIfAbsent(r.id,r)!=null)throw new IllegalStateException("duplicate build section");}
    private void installTask(Event e){
        var f=e.fields();var r=requireSection(UUID.fromString(f.get(0)));var spec=decodeSpec(e);CellKey key=spec.cell();
        var t=new Task(r.id,r.tower,r.kind,spec,State.valueOf(f.get(6)));
        if(r.tasks.size()>=r.size||r.tasks.putIfAbsent(key,t)!=null)throw new IllegalStateException("duplicate/extra build task");
        r.count(t.state(),1);
        if(t.state()==State.PENDING){r.pending.put(key,t);pendingByTower.computeIfAbsent(t.tower(),k->new TreeMap<>(CELL_ORDER)).put(key,t);}
        if(t.state()==State.PENDING||t.state()==State.VERIFIED)if(claims.putIfAbsent(key,t)!=null)throw new IllegalStateException("duplicate spatial claim");
    }
    private void applyPhase(Event e){
        var f=e.fields();var r=requireSection(UUID.fromString(f.get(0)));var key=key(f,1);var old=r.tasks.get(key);State next=State.valueOf(f.get(5));
        if(old==null||old.state()!=State.PENDING||!old.equals(claims.get(key))||(next!=State.VERIFIED&&next!=State.SUPERSEDED))throw new IllegalStateException("invalid build phase");
        var t=new Task(old.section(),old.tower(),old.kind(),old.spec(),next,old.attempt());r.tasks.put(key,t);r.count(old.state(),-1);r.count(next,1);
        var pending=pendingByTower.get(old.tower());if(!r.pending.remove(key,old)||!pending.remove(key,old))throw new IllegalStateException("missing pending index");
        if(pending.isEmpty())pendingByTower.remove(old.tower());
        if(next==State.SUPERSEDED)claims.remove(key);else claims.put(key,t);
    }
    WorldMutationGateway.Cell recoveryCell(Task task){
        var c=world.cellState(task.spec().cell()).orElse(null);
        return c!=null&&(c.quarantined()||terminalAttempt(task)&&!c.expected().equals(task.spec().target()))?c:null;
    }
    /** Only an already proven restored baseline may reopen a terminal pending attempt. No write here. */
    Transition<Step> planRestoreBaseline(Task task,WorldCellsPort port,WorldCellsPort.Observation observed){
        journal.requirePlanning();var c=world.cellState(task.spec().cell()).orElse(null);
        if(c==null||!c.quarantined()||!restored(task,c,port,observed))return done(Status.BLOCKED,"RESTORED_BASELINE_NOT_PROVEN");
        var request=new WorldMutationGateway.Reconciliation(task.work().manual(c.revision()),task.spec().cell(),task.tower(),c.revision(),c.expected());
        var recovery=world.planRestoreExpected(request,observed,port);
        return new Transition<>(recovery.events(),new Step(recovery.events().isEmpty()?Status.BLOCKED:Status.PROGRESS,recovery.value().reason()),recovery.afterInstall());
    }
    private boolean restored(Task task,WorldMutationGateway.Cell c,WorldCellsPort port,WorldCellsPort.Observation o){
        var key=task.spec().cell();return task.equals(claims.get(key))&&task.state()==State.PENDING&&c.owner().equals(task.tower())&&!resources.fenced(key)&&world.activeOperation(key).isEmpty()&&o.availability()==WorldCellsPort.Availability.ENTITY_TICKING&&c.expected().equals(o.fingerprint())&&port.observe(key).equals(o);
    }
    private boolean terminalAttempt(Task task){
        var op=world.operation(task.work().operation()).orElse(null);if(op==null)return false;
        var i=op.intent();return i.tower().equals(task.tower())&&i.cell().equals(task.spec().cell())&&i.after().equals(task.spec().target())&&op.phase()!=Phase.PREPARED&&op.phase()!=Phase.ATTEMPTED;
    }
    Transition<Step> planRenewAttempt(Task task,WorldCellsPort port,WorldCellsPort.Observation o){
        journal.requirePlanning();var c=world.cellState(task.spec().cell()).orElse(null);
        if(c==null||c.quarantined()||!terminalAttempt(task)||!restored(task,c,port,o))return done(Status.BLOCKED,"TERMINAL_ATTEMPT_RECOVERY_UNVERIFIED");
        return Transition.of(new Step(Status.PROGRESS,"NEW_BUILD_ATTEMPT"),attemptEvent("build.attempt.v1",task,Math.addExact(task.attempt(),1)));
    }
    private static Event attemptEvent(String kind,Task t,long attempt){var c=t.spec().cell();return Event.of(kind,t.section(),c.dimension(),c.x(),c.y(),c.z(),attempt);}
    private void applyAttempt(Event e){
        var f=e.fields();var r=requireSection(UUID.fromString(f.getFirst()));var old=r.tasks.get(key(f,1));long next=Long.parseLong(f.get(5));
        if(old==null||old.state()!=State.PENDING||next!=Math.addExact(old.attempt(),1))throw new IllegalStateException("stale build attempt");
        replaceAttempt(r,old,next);
    }
    private void restoreAttempt(Event e){
        var f=e.fields();var r=requireSection(UUID.fromString(f.getFirst()));var old=r.tasks.get(key(f,1));long attempt=Long.parseLong(f.get(5));
        if(old==null||old.attempt()!=0||old.state()==State.SKIPPED||attempt<1)throw new IllegalStateException("bad snapshot attempt");
        replaceAttempt(r,old,attempt);
    }
    private void replaceAttempt(Record r,Task old,long next){
        var t=old.withAttempt(next);var key=t.spec().cell();r.tasks.put(key,t);
        if(t.state()==State.PENDING){r.pending.put(key,t);pendingByTower.get(t.tower()).put(key,t);}
        if(t.state()==State.PENDING||t.state()==State.VERIFIED)claims.put(key,t);
    }
    public void validateRestored(){
        journal.requireHealthy();for(var r:sections.values()){
            if(r.tasks.size()!=r.size)throw new IllegalStateException("incomplete build section");r.original();
            for(Task t:r.tasks.values()){
                requireBuildZone(t.tower(),t.spec().cell());
                if(t.attempt()>0&&!terminalAttempt(t.withAttempt(t.attempt()-1)))throw new IllegalStateException("missing retired build attempt");
                if(t.state()==State.SUPERSEDED&&world.activeOperation(t.spec().cell()).filter(t.work().operation()::equals).isPresent())throw new IllegalStateException("superseded live operation");
            }
        }
    }
    private static CellKey key(List<String> f,int i){return new CellKey(f.get(i),Integer.parseInt(f.get(i+1)),Integer.parseInt(f.get(i+2)),Integer.parseInt(f.get(i+3)));}
    private static Event header(String kind,Section s){return Event.of(kind,s.id(),s.tower().value(),s.kind(),s.policy(),s.specs().size());}
    private static Event phaseEvent(Task t,State next){var c=t.spec().cell();return Event.of("build.phase.v1",t.section(),c.dimension(),c.x(),c.y(),c.z(),next);}
    static Spec decodeSpec(Event e){
        var f=e.fields();var key=key(f,1);var deps=new ArrayList<CellKey>();
        for(int i=7;i<f.size();i+=3)deps.add(new CellKey(key.dimension(),Integer.parseInt(f.get(i)),Integer.parseInt(f.get(i+1)),Integer.parseInt(f.get(i+2))));
        return new Spec(key,f.get(5),deps);
    }
    static Event taskEvent(String kind,Task t){
        var c=t.spec().cell();var fields=new ArrayList<>(List.of(t.section().toString(),c.dimension(),Integer.toString(c.x()),Integer.toString(c.y()),Integer.toString(c.z()),t.spec().target(),t.state().name()));
        for(CellKey p:t.spec().prerequisites()){fields.add(Integer.toString(p.x()));fields.add(Integer.toString(p.y()));fields.add(Integer.toString(p.z()));}
        return new Event(kind,fields);
    }
    private Stream<Event> snapshot(){return sections.values().stream().flatMap(r->Stream.concat(Stream.of(header("snapshot.build.section.v1",r.original())),r.tasks.values().stream().flatMap(t->t.attempt()==0?Stream.of(taskEvent("snapshot.build.task.v1",t)):Stream.of(taskEvent("snapshot.build.task.v1",t),attemptEvent("snapshot.build.attempt.v1",t,t.attempt())))));}
}
