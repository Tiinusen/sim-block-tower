package com.simblocktower.foundation.construction;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork;
import com.simblocktower.foundation.person.*;
import java.util.*;
import java.util.stream.Stream;

/** Durable intended workplace, not a physical lease or proof of a safe body/support volume. */
public final class WorksiteBook {
    public static final class Unavailable extends IllegalArgumentException {public Unavailable(String reason){super(reason);}}
    public record Mandate(long serial,UUID builder,long jobGeneration,TowerId tower,UUID section,CellKey cell,UUID anchor){
        public Mandate{Objects.requireNonNull(builder);Objects.requireNonNull(tower);Objects.requireNonNull(section);Objects.requireNonNull(cell);Objects.requireNonNull(anchor);if(serial<1||jobGeneration<1)throw new IllegalArgumentException("worksite generation");}
    }
    /** Work evidence is a server-side policy, not a price or a client claim. Zero duration is legacy untimed mode. */
    public record WorkProgress(long mandate,long required,long earned,long through){
        public WorkProgress{if(mandate<1||required<1||earned<0||earned>required||through< -1||through== -1&&earned!=0)throw new IllegalArgumentException("work progress");}
        public boolean complete(){return earned==required;}
    }
    /** Native observation of the exact protected shaft work envelope. No permit,
     * mutation or work time is created by this description. Fleet remains owner. */
    public record ShaftSite(UUID service,UUID station,CellKey lower,CellKey upperExclusive,java.util.function.BooleanSupplier entry,java.util.function.BooleanSupplier clearance,java.util.function.BooleanSupplier restored){
        public ShaftSite{Objects.requireNonNull(service);Objects.requireNonNull(station);Objects.requireNonNull(lower);Objects.requireNonNull(upperExclusive);if(!lower.dimension().equals(upperExclusive.dimension()))throw new IllegalArgumentException("shaft scope dimension");Objects.requireNonNull(entry);Objects.requireNonNull(clearance);Objects.requireNonNull(restored);}
    }
    public interface SitePort {
        /** Candidate must be a registered reachable work position, not a teleport or placement proof. */
        Optional<UUID> candidate(PersonRegistry.Person builder,BuildPlanRegistry.Task task);
        /** Current body/return-path/support obligations allow leaving this mandate. */
        boolean clear(PersonRegistry.Person builder,Mandate mandate);
        default boolean abandon(PersonRegistry.Person builder,Mandate mandate){return false;}
        default Optional<ShaftSite> shaftSite(PersonRegistry.Person builder,Mandate mandate,BuildPlanRegistry.Task task){return Optional.empty();}
        /** Configured work duration; no implicit gameplay balance. */
        default long workTicks(PersonRegistry.Person builder,BuildPlanRegistry.Task task){return 0;}
        /** Proven authorized work ticks in (after,through], not simply elapsed calendar time.
         * Must account for shift, body/worksite, prerequisites and interruptions, including unload/rejoin. */
        default long worked(PersonRegistry.Person builder,Mandate mandate,BuildPlanRegistry.Task task,long after,long through){return 0;}
    }
    private final JournalEngine journal;private final BuildPlanRegistry builds;private final BuildAssignments leases;
    private final PersonRegistry people;private final TripCoordinator trips;private final RouteNetwork routes;
    private final Map<UUID,Mandate> byBuilder=new HashMap<>();private final Map<CellKey,Mandate> byCell=new HashMap<>();
    private final NavigableSet<UUID> builders=new TreeSet<>();
    private long admitted;
    private final java.util.function.LongSupplier clock;
    @FunctionalInterface public interface WorkCapacity {long available(UUID builder,long after,long through);}
    private WorkCapacity workCapacity=(b,a,t)->t-a;
    public void installWorkCapacity(WorkCapacity capacity){journal.checkThread();workCapacity=Objects.requireNonNull(capacity);}
    private final Map<Long,WorkProgress> progress=new HashMap<>();
    private final Set<Long> activeSerials=new HashSet<>();
    private final NavigableMap<Long,Integer> workDeadlines=new TreeMap<>();
    private java.util.function.BiPredicate<UUID,UUID> crewGuard=(b,s)->true;
    private UUID tripScope;
    private java.util.function.BiPredicate<UUID,CellKey> needsWork=(s,c)->true;
    private java.util.function.Predicate<BuildPlanRegistry.Task> eligible=t->true;
    private java.util.function.Predicate<Mandate> releaseGuard=m->true;
    public void installReleaseGuard(java.util.function.Predicate<Mandate> guard){journal.checkThread();releaseGuard=Objects.requireNonNull(guard);}
    public void installSiteEligibility(java.util.function.Predicate<BuildPlanRegistry.Task> guard){journal.checkThread();eligible=Objects.requireNonNull(guard);}
    public void installWorkNeeded(java.util.function.BiPredicate<UUID,CellKey> guard){journal.checkThread();needsWork=Objects.requireNonNull(guard);}
    public boolean reservedForFrame(CellKey cell){journal.requireFrameValidation();return byCell.containsKey(cell);}
    public boolean reservedCell(CellKey cell){journal.requireHealthy();return byCell.containsKey(cell);}
    private java.util.function.Predicate<UUID> requiresMandate=b->false;
    public void installMandateRequirement(java.util.function.Predicate<UUID> requirement){journal.checkThread();requiresMandate=Objects.requireNonNull(requirement);}
    public void installCrewGuard(java.util.function.BiPredicate<UUID,UUID> guard){journal.checkThread();crewGuard=Objects.requireNonNull(guard);}
    public boolean startingTrip(UUID id){return id.equals(tripScope);}
    public WorksiteBook(JournalEngine j,BuildPlanRegistry builds,BuildAssignments leases,PersonRegistry people,TripCoordinator trips,RouteNetwork routes,java.util.function.LongSupplier clock){
        journal=j;this.builds=builds;this.leases=leases;this.people=people;this.trips=trips;this.routes=routes;this.clock=Objects.requireNonNull(clock);
        j.registerModule(new CheckpointModule("worksite-book-v1",Map.of("worksite.assign.v1",this::apply,"worksite.release.v1",this::release,"worksite.work.v1",this::installProgress),Map.of("snapshot.worksite.meta.v1",e->admitted=Long.parseLong(e.fields().getFirst()),"snapshot.worksite.v1",this::restore,"snapshot.worksite.work.v1",this::restoreProgress),this::snapshot));
    }
    public Optional<Mandate> mandate(UUID builder){journal.requireHealthy();return Optional.ofNullable(byBuilder.get(builder));}
    public Optional<Mandate> mandateAt(CellKey cell){journal.requireHealthy();return Optional.ofNullable(byCell.get(cell));}
    public int activeCount(){journal.requireHealthy();return byBuilder.size();}
    public Optional<Mandate> next(UUID after){journal.requireHealthy();if(builders.isEmpty())return Optional.empty();UUID id=after==null?builders.first():builders.higher(after);return Optional.of(byBuilder.get(id==null?builders.first():id));}
    public boolean busy(UUID builder){return byBuilder.containsKey(builder);}
    public boolean available(UUID builder,CellKey cell){
        if(byBuilder.containsKey(builder)||byCell.containsKey(cell)||!leases.free(builder,cell))return false;
        var task=builds.claimAt(cell).orElse(null);
        if(task==null)return true;
        return builds.selectableWorksite(task)&&builds.worksiteCells(task.section(),cell).stream().allMatch(c->!byCell.containsKey(c)&&leases.free(builder,c));
    }
    /** Raw future-work leases cannot circumvent an existing workplace reservation. */
    public boolean permitsLease(UUID builder,UUID section,CellKey cell){
        var own=byBuilder.get(builder);var other=byCell.get(cell);
        if(!crewGuard.test(builder,section)||!needsWork.test(section,cell))return false;
        return own==null?other==null&&!requiresMandate.test(builder):own.equals(other)&&own.cell().equals(cell)&&own.section().equals(section)&&current(own)&&workEarned(own)&&people.require(builder).anchor().equals(own.anchor())&&trips.trip(builder).isEmpty();
    }
    public boolean current(Mandate m){return needsWork.test(m.section(),m.cell())&&crewGuard.test(m.builder(),m.section())&&people.isBuilder(m.builder(),m.tower())&&people.require(m.builder()).jobGeneration()==m.jobGeneration()&&builds.task(m.section(),m.cell()).filter(t->t.state()==BuildPlanRegistry.State.PENDING&&t.tower().equals(m.tower())&&eligible.test(t)&&builds.selectableWorksite(t)).isPresent();}
    public Transition<Mandate> planAssign(UUID builder,TowerId tower,UUID section,CellKey cell,UUID anchor,Set<RouteNetwork.Mode> modes,int budget,SitePort proof){
        journal.requirePlanning();var p=people.require(builder);var t=builds.task(section,cell).orElseThrow();
        if(!needsWork.test(section,cell)||!crewGuard.test(builder,section)||!people.isBuilder(builder,tower)||t.state()!=BuildPlanRegistry.State.PENDING||!eligible.test(t)||!builds.selectableWorksite(t)||!t.tower().equals(tower)||!available(builder,cell)||trips.trip(builder).isPresent())throw new Unavailable("worksite unavailable");
        var n=routes.node(anchor).orElseThrow(()->new Unavailable("unknown worksite anchor"));if(!n.tower().equals(tower)||!n.anchor().dimension().equals(cell.dimension())||!proof.candidate(p,t).filter(anchor::equals).isPresent())throw new Unavailable("worksite anchor not verified");
        var m=new Mandate(Math.addExact(admitted,1),builder,p.jobGeneration(),tower,section,cell,anchor);
        var events=new ArrayList<Event>();if(!p.anchor().equals(anchor)){tripScope=builder;try{events.addAll(trips.planStart(builder,p.revision(),anchor,modes,budget).events());}finally{tripScope=null;}}events.add(event("worksite.assign.v1",m));
        long required=requiredDuration(m,p,t,proof);if(required>0)events.add(progressEvent("worksite.work.v1",new WorkProgress(m.serial(),required,0,-1)));
        return Transition.of(m,events);
    }
    private long requiredDuration(Mandate m,PersonRegistry.Person p,BuildPlanRegistry.Task task,SitePort proof){
        long required=duration(p,task,proof);
        if(requiresMandate.test(m.builder())&&builds.worksiteCells(m.section(),m.cell()).size()>1&&required==0)throw new Unavailable("paid door requires configured work time");
        return required;
    }
    public Optional<WorkProgress> progress(Mandate m){journal.requireHealthy();return Optional.ofNullable(progress.get(m.serial()));}
    /** Pre-frame witness of the exact completed, still-held timed mandate. No legacy untimed credit. */
    Optional<WorkProgress> completedForFrame(UUID builder,long serial,UUID section,CellKey cell,TowerId tower,long jobGeneration){
        journal.requireFrameValidation();var m=byBuilder.get(builder);if(m==null||m.serial()!=serial||!m.section().equals(section)||!m.cell().equals(cell)||!m.tower().equals(tower)||m.jobGeneration()!=jobGeneration)return Optional.empty();
        var p=people.forFrameValidation(builder);if(p.body().state()!=PersonRegistry.BodyState.NONE||p.jobGeneration()!=jobGeneration||!p.anchor().equals(m.anchor())||p.job().type()!=PersonRegistry.Employment.TOWER||!tower.equals(p.job().tower())||!Set.of("BUILDER","FOREMAN").contains(p.job().role())||trips.hasTripForFrameValidation(builder))return Optional.empty();
        return Optional.ofNullable(progress.get(serial)).filter(WorkProgress::complete);
    }
    /** Durable paid-pair obligation for replay validation. Live body/worksite observations
     * remain separate and must be obtained by CrewWork at execution. */
    public Optional<Mandate> paidDoorForFrame(UUID section,CellKey lower){
        journal.requireFrameValidation();var m=byCell.get(lower);
        if(m==null||!m.section().equals(section)||!m.cell().equals(lower)||!builds.worksiteCells(section,lower).stream().allMatch(c->m.equals(byCell.get(c))))return Optional.empty();
        var credit=progress.get(m.serial());var p=people.forFrameValidation(m.builder());
        if(credit==null||!credit.complete()||!p.anchor().equals(m.anchor())||p.jobGeneration()!=m.jobGeneration()||trips.hasTripForFrameValidation(m.builder()))return Optional.empty();
        return p.body().state()==PersonRegistry.BodyState.ACTIVE&&p.job().type()==PersonRegistry.Employment.TOWER&&m.tower().equals(p.job().tower())&&Set.of("BUILDER","FOREMAN").contains(p.job().role())?Optional.of(m):Optional.empty();
    }
    public boolean workEarned(Mandate m){var p=progress.get(m.serial());return p==null||p.complete();}
    public OptionalLong nextFutureWorkDue(long now){journal.requireHealthy();var due=workDeadlines.higherKey(now);return due==null?OptionalLong.empty():OptionalLong.of(due);}
    public boolean permitsTaskMutation(OperationId id,CellKey cell){
        var m=byCell.get(cell);if(m==null||workEarned(m))return true;
        return builds.task(m.section(),cell).filter(t->t.work().operation().equals(id)).isEmpty();
    }
    private static long duration(PersonRegistry.Person p,BuildPlanRegistry.Task task,SitePort proof){long ticks=proof.workTicks(p,task);if(ticks<0)throw new IllegalArgumentException("negative work duration");return ticks;}
    boolean needsTimedWork(Mandate m,PersonRegistry.Person p,BuildPlanRegistry.Task task,SitePort proof){var old=progress.get(m.serial());return old==null?duration(p,task,proof)>0:!old.complete();}
    /** Null means the existing work gate is open. No mutation or new lease is issued by this method. */
    Transition<CellWorkDriver.Step> planEarn(Mandate m,PersonRegistry.Person p,BuildPlanRegistry.Task task,SitePort proof){
        journal.requirePlanning();if(!current(m)||!m.equals(byBuilder.get(p.id()))||!p.anchor().equals(m.anchor())||trips.trip(p.id()).isPresent())return CellWorkDriver.done(CellWorkDriver.Status.BLOCKED,"WORK_TIME_SITE_STALE");
        var old=progress.get(m.serial());long now=clock.getAsLong();
        if(old==null){long required=duration(p,task,proof);return required==0?null:recordProgress(new WorkProgress(m.serial(),required,0,now),"WORK_TIME_STARTED");}
        if(old.complete())return null;
        if(old.through()<0)return recordProgress(new WorkProgress(m.serial(),old.required(),0,now),"WORK_TIME_STARTED");
        if(now<=old.through())return CellWorkDriver.done(CellWorkDriver.Status.BLOCKED,"WORK_TIME_ALREADY_OBSERVED");
        long earned=proof.worked(p,m,task,old.through(),now);
        if(earned<0||earned>now-old.through())return CellWorkDriver.done(CellWorkDriver.Status.BLOCKED,"WORK_TIME_INVALID_PROOF");
        if(earned>workCapacity.available(p.id(),old.through(),now))return CellWorkDriver.done(CellWorkDriver.Status.BLOCKED,"WORK_TIME_OUTSIDE_SCHEDULE");
        if(earned==0)return CellWorkDriver.done(CellWorkDriver.Status.BLOCKED,"WORK_TIME_PROOF_MISSING");
        long total=old.earned()+Math.min(earned,old.required()-old.earned());
        return recordProgress(new WorkProgress(m.serial(),old.required(),total,now),"WORK_TIME_CREDITED");
    }
    private static Transition<CellWorkDriver.Step> recordProgress(WorkProgress p,String reason){return Transition.of(new CellWorkDriver.Step(CellWorkDriver.Status.PROGRESS,reason),progressEvent("worksite.work.v1",p));}
    /** Only the existing worksite owner decides whether its trip is no longer needed.
     * Clearance here includes remaining leases/support obligations at the actual origin. */
    public boolean shouldAbandon(TripCoordinator.Trip trip,SitePort proof){
        journal.requireHealthy();var m=byBuilder.get(trip.person());if(m==null||!m.anchor().equals(trip.destination())||!leases.free(m.builder(),m.cell()))return false;
        var p=people.require(m.builder());return (!current(m)||proof.abandon(p,m))&&releaseGuard.test(m)&&proof.clear(p,m);
    }
    /** If a trip was safely cancelled or replanned, it must be handled by its original owner first.
     * Release does not remove a scaffold, cancel a mutation, or move a body. */
    public Transition<Boolean> planRelease(Mandate expected,SitePort proof){
        journal.requirePlanning();if(!expected.equals(byBuilder.get(expected.builder()))||trips.trip(expected.builder()).isPresent()||!leases.free(expected.builder(),expected.cell()))return Transition.done(false);
        var p=people.require(expected.builder());if(!releaseGuard.test(expected)||!proof.clear(p,expected))return Transition.done(false);
        return Transition.of(true,event("worksite.release.v1",expected));
    }
    private void apply(Event e){var m=decode(e);if(m.serial()!=Math.addExact(admitted,1))throw new IllegalStateException("worksite serial");admitted=m.serial();install(m);}
    private void restore(Event e){var m=decode(e);if(m.serial()>admitted)throw new IllegalStateException("worksite beyond watermark");install(m);}
    private void install(Mandate m){
        var cells=builds.worksiteCells(m.section(),m.cell());
        if(byBuilder.containsKey(m.builder())||cells.stream().anyMatch(byCell::containsKey))throw new IllegalStateException("duplicate worksite reservation");
        byBuilder.put(m.builder(),m);cells.forEach(c->byCell.put(c,m));builders.add(m.builder());if(!activeSerials.add(m.serial()))throw new IllegalStateException("duplicate worksite serial");
    }
    private void release(Event e){var m=decode(e);if(!byBuilder.remove(m.builder(),m))throw new IllegalStateException("stale worksite release");for(var cell:builds.worksiteCells(m.section(),m.cell()))if(!byCell.remove(cell,m))throw new IllegalStateException("stale worksite cell release");builders.remove(m.builder());activeSerials.remove(m.serial());updateDeadline(progress.remove(m.serial()),-1); }
    private static Event progressEvent(String kind,WorkProgress p){return Event.of(kind,p.mandate(),p.required(),p.earned(),p.through());}
    private static WorkProgress decodeProgress(Event e){var f=e.fields();return new WorkProgress(Long.parseLong(f.get(0)),Long.parseLong(f.get(1)),Long.parseLong(f.get(2)),Long.parseLong(f.get(3)));}
    private void installProgress(Event e){var next=decodeProgress(e);var old=progress.get(next.mandate());
        if(old==null){if(next.earned()!=0)throw new IllegalStateException("work credit without start");}
        else if(!validProgress(old,next))throw new IllegalStateException("invalid work credit transition");
        if(!activeSerials.contains(next.mandate()))throw new IllegalStateException("orphan work credit");
        updateDeadline(old,-1);progress.put(next.mandate(),next);updateDeadline(next,1);
    }
    private static boolean validProgress(WorkProgress old,WorkProgress next){
        if(old.complete()||old.required()!=next.required()||next.through()<=old.through())return false;
        if(old.through()<0)return next.earned()==0;
        return next.earned()>old.earned()&&next.earned()-old.earned()<=next.through()-old.through();
    }
    private void restoreProgress(Event e){var p=decodeProgress(e);if(!activeSerials.contains(p.mandate())||progress.putIfAbsent(p.mandate(),p)!=null)throw new IllegalStateException("orphan or duplicate work credit");updateDeadline(p,1);}
    private void updateDeadline(WorkProgress p,int delta){
        if(p==null||p.complete()||p.through()<0)return;
        long left=p.required()-p.earned(),due=p.through()>Long.MAX_VALUE-left?Long.MAX_VALUE:p.through()+left;
        int count=workDeadlines.getOrDefault(due,0)+delta;if(count<0)throw new IllegalStateException("work deadline index");if(count==0)workDeadlines.remove(due);else workDeadlines.put(due,count);
    }
    public void validateRestored(){journal.requireHealthy();for(var m:byBuilder.values()){
        var p=people.require(m.builder());var task=builds.task(m.section(),m.cell()).orElseThrow();var n=routes.node(m.anchor()).orElseThrow();
        if(!task.tower().equals(m.tower())||!n.tower().equals(m.tower())||p.jobGeneration()<m.jobGeneration())throw new IllegalStateException("orphan worksite");
    }
        for(var p:progress.values())if(!activeSerials.contains(p.mandate())||p.through()>clock.getAsLong())throw new IllegalStateException("orphan or future work credit");
    }
    private static Event event(String kind,Mandate m){var c=m.cell();return Event.of(kind,m.serial(),m.builder(),m.jobGeneration(),m.tower().value(),m.section(),c.dimension(),c.x(),c.y(),c.z(),m.anchor());}
    private static Mandate decode(Event e){var f=e.fields();return new Mandate(Long.parseLong(f.get(0)),UUID.fromString(f.get(1)),Long.parseLong(f.get(2)),new TowerId(UUID.fromString(f.get(3))),UUID.fromString(f.get(4)),new CellKey(f.get(5),Integer.parseInt(f.get(6)),Integer.parseInt(f.get(7)),Integer.parseInt(f.get(8))),UUID.fromString(f.get(9)));}
    private Stream<Event> snapshot(){return Stream.concat(Stream.of(Event.of("snapshot.worksite.meta.v1",admitted)),Stream.concat(byBuilder.values().stream().map(m->event("snapshot.worksite.v1",m)),progress.values().stream().map(p->progressEvent("snapshot.worksite.work.v1",p))));}
}
