package com.simblocktower.foundation.person;

import com.simblocktower.foundation.calendar.CalendarTimeline;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import java.util.*;
import java.util.stream.Stream;

/** One active trip per person. Stable action keys; vanilla never chooses the next leg.
 * Loaded proof and offscreen proof are mutually exclusive; lift legs cannot use the walking path. */
public final class TripCoordinator {
    public static final class NoRoute extends IllegalArgumentException {public NoRoute(){super("NO_ROUTE");}}
    public enum Status { WAITING, ARRIVED, STALE, ROUTE_CHANGED, REPLANNED, CANCELLED, BODY_REQUIRED, LIFT_REQUIRED, BLOCKED }
    public record Result(Status status,String reason) {}
    public record Step(UUID edge,long revision,UUID from,UUID to,Mode mode,long duration) {
        public Step {Objects.requireNonNull(edge);Objects.requireNonNull(from);Objects.requireNonNull(to);Objects.requireNonNull(mode);if(revision<1||duration<1||from.equals(to))throw new IllegalArgumentException("invalid step");}
        Leg leg(){return new Leg(edge,revision);}
    }
    public record Trip(UUID person,long serial,UUID destination,List<Step> steps,int index,long due) {
        public Trip {Objects.requireNonNull(person);Objects.requireNonNull(destination);steps=List.copyOf(steps);if(serial<1||steps.isEmpty()||steps.size()>RoutePlanner.MAX_LEGS||index<0||index>=steps.size()||due<0)throw new IllegalArgumentException("invalid trip");}
        public Step current(){return steps.get(index);}
    }
    public record Action(UUID person,long trip,int leg,long binding,UUID entity,UUID session,long observationEpoch) {}
    /** Physical proof must validate actual unique body, current chunk generation and whole-body arrival. */
    @FunctionalInterface public interface ArrivalPort {boolean arrived(Action action,Node target);}
    /** True only for a certified whole unobserved segment, no live body/observer, no known obstruction.
     * BLOCK_DATA, unknown status or mixed visible/unloaded route are not sufficient. No force-load. */
    @FunctionalInterface public interface OffscreenPort {boolean permits(Person person,Trip trip);}
    /** Recovery can only start from the recorded safe anchor, never from an inferred position. */
    @FunctionalInterface public interface RecoveryPort {boolean safeAt(Person person,Node anchor);}
    private final JournalEngine journal;
    private final PersonRegistry people;
    private final RouteNetwork network;
    private final RoutePlanner planner;
    private final CalendarTimeline calendar;
    private final UUID session=UUID.randomUUID();
    private final Map<UUID,Trip> trips=new HashMap<>();
    public record Wake(long due,UUID person) implements Comparable<Wake>{
        public int compareTo(Wake other){int c=Long.compare(due,other.due);return c==0?person.compareTo(other.person):c;}
    }
    private final NavigableSet<Wake> wakeups=new TreeSet<>();
    private final NavigableSet<UUID> liftLegs=new TreeSet<>();
    /** Live lift legs, including those not yet due for arrival. No terminal history. */
    public int liftLegCount(){journal.requireHealthy();return liftLegs.size();}
    public Optional<Trip> nextLiftLeg(UUID after){journal.requireHealthy();if(liftLegs.isEmpty())return Optional.empty();UUID id=after==null?liftLegs.first():liftLegs.higher(after);return Optional.of(trips.get(id==null?liftLegs.first():id));}
    private void index(Trip t){wakeups.add(new Wake(t.due(),t.person()));if(t.current().mode()==Mode.LIFT)liftLegs.add(t.person());}
    private void unindex(Trip t){wakeups.remove(new Wake(t.due(),t.person()));liftLegs.remove(t.person());}
    /** Bounded rotating due selection. A caller advances the cursor even when a trip is blocked. */
    public List<Wake> dueAfter(Wake after,int budget){
        journal.requireHealthy();if(budget<1||budget>128)throw new IllegalArgumentException("trip wake budget");
        long tick=now();var result=new ArrayList<Wake>();
        var iter=(after==null?wakeups:wakeups.tailSet(after,false)).iterator();
        while(iter.hasNext()&&result.size()<budget){var wake=iter.next();if(wake.due()>tick)break;result.add(wake);}
        return List.copyOf(result);
    }
    /** First future deadline, even when older due trips remain blocked. O(log active trips). */
    public OptionalLong nextFutureDue(){
        journal.requireHealthy();
        var next=wakeups.higher(new Wake(now(),new UUID(Long.MAX_VALUE,Long.MAX_VALUE)));
        return next==null?OptionalLong.empty():OptionalLong.of(next.due());
    }
    public TripCoordinator(JournalEngine journal,PersonRegistry people,RouteNetwork network,CalendarTimeline calendar){
        this.journal=journal;this.people=people;this.network=network;this.planner=new RoutePlanner(network);this.calendar=calendar;
        journal.registerTransactionValidator(this::validateLiftFrame);
        journal.registerModule(new CheckpointModule("trip-coordinator-v1",Map.of("trip.start.v1",this::install,"trip.step.v1",this::advance,"trip.cancel.v1",this::cancel),Map.of("snapshot.trip.v1",this::install),this::snapshot));
    }
    public boolean hasTripForFrameValidation(UUID person){journal.requireFrameValidation();return trips.containsKey(person);}
    public boolean activeForFrameValidation(UUID person){journal.requireFrameValidation();return trips.containsKey(person);}
    public Optional<Trip> trip(UUID person){journal.requireHealthy();return Optional.ofNullable(trips.get(person));}
    private long now(){return calendar.state().orElseThrow(()->new IllegalStateException("calendar not anchored")).cursor();}
    private java.util.function.Predicate<UUID> startGuard=id->true,replacementGuard=id->true;
    public void installReplacementGuard(java.util.function.Predicate<UUID> guard){journal.checkThread();replacementGuard=Objects.requireNonNull(guard);}
    public void installStartGuard(java.util.function.Predicate<UUID> guard){journal.checkThread();startGuard=Objects.requireNonNull(guard);}
    public boolean canStart(UUID person){journal.requireHealthy();return !trips.containsKey(person)&&startGuard.test(person);}
    public Transition<Trip> planStart(UUID person,long personRevision,UUID destination,Set<Mode> modes,int searchBudget){
        var p=people.expected(person,personRevision);
        if(trips.containsKey(person)||!startGuard.test(person))throw new IllegalArgumentException("person already travelling or assigned");
        var trip=makeTrip(p,destination,modes,searchBudget);
        return Transition.of(trip,people.tripUpdate(p,p.anchor(),trip.serial()),event("trip.start.v1",trip));
    }
    /** Registered topology only; never a physical clearance or chunk certificate. */
    public void requireRoute(UUID from,UUID to,Set<Mode> modes,int budget){journal.requirePlanning();if(planner.plan(from,to,modes,budget).isEmpty())throw new NoRoute();}
    /** Package-local composition with the managed creation event in the same frame. */
    Transition<Trip> planInitialManagedTrip(Person p,UUID destination,Set<Mode> modes,int searchBudget){
        journal.requirePlanning();if(p.revision()!=0||p.tripSerial()!=0||people.person(p.id()).isPresent())throw new IllegalArgumentException("initial trip requires new person");
        var trip=makeTrip(p,destination,modes,searchBudget);
        return Transition.of(trip,people.tripUpdate(p,p.anchor(),trip.serial()),event("trip.start.v1",trip));
    }
    private Trip makeTrip(Person p,UUID destination,Set<Mode> modes,int searchBudget){
        var path=planner.plan(p.anchor(),destination,modes,searchBudget).orElseThrow(NoRoute::new);
        if(path.isEmpty())throw new IllegalArgumentException("already at destination");
        List<Step> steps=path.stream().map(l->{var e=network.current(l).orElseThrow();return new Step(e.id(),e.revision(),e.from(),e.to(),e.mode(),e.duration());}).toList();
        long serial=Math.addExact(p.tripSerial(),1);
        return new Trip(p.id(),serial,destination,steps,0,Math.addExact(now(),steps.getFirst().duration()));
    }
    public Transition<Trip> planReplan(UUID person,long serial,Set<Mode> modes,int budget,RecoveryPort port){
        journal.requirePlanning();var old=trips.get(person);var p=people.require(person);
        requireRecovery(old,p,serial,port);
        if(!replacementGuard.test(person))throw new IllegalArgumentException("route owner must reapprove");
        return replacement(old,p,modes,budget);
    }
    private Transition<Trip> replacement(Trip old,Person p,Set<Mode> modes,int budget){
        var next=makeTrip(p,old.destination(),modes,budget);
        return Transition.of(next,Event.of("trip.cancel.v1",p.id(),old.serial()),people.tripUpdate(p,p.anchor(),next.serial()),event("trip.start.v1",next));
    }
    public boolean routeChanged(Trip t){journal.requireHealthy();return network.current(t.current().leg()).isEmpty();}
    /** Recovery proof is current anchor/body authority, not elapsed time or a cached location. */
    public boolean safeOrigin(Trip t,RecoveryPort port){
        journal.requireHealthy();if(!t.equals(trips.get(t.person())))return false;
        var p=people.require(t.person());var b=p.body();long epoch=people.observationEpoch(p.id());
        if(!p.anchor().equals(t.current().from())||!recoveryBinding(p))return false;
        return port.safeAt(p,network.node(p.anchor()).orElseThrow())&&epoch==people.observationEpoch(p.id())&&recoveryBinding(p);
    }
    private boolean recoveryBinding(Person p){var b=p.body();return b.state()==BodyState.NONE||b.state()==BodyState.ACTIVE&&people.authorizes(p.id(),b.entity(),b.generation());}
    /** A changed route retains its original destination even when there is currently no path. */
    public Transition<Result> planRecoverChanged(Trip t,Set<Mode> modes,int budget,RecoveryPort port){
        journal.requirePlanning();if(!t.equals(trips.get(t.person()))||!routeChanged(t)||t.current().mode()==Mode.LIFT)return result(Status.STALE,"NOT_CHANGED_WALK_LEG");
        if(!safeOrigin(t,port))return result(Status.BLOCKED,"RECOVERY_ORIGIN_UNVERIFIED");
        return tryReplacement(t,modes,budget);
    }
    /** Fleet must supply a same-frame release and fresh origin evidence. Never callable alone. */
    public Transition<Result> planLiftReplacement(UUID person,long serial,int leg,Set<Mode> modes,int budget){
        journal.requirePlanning();var t=requiredLift(person,serial,leg);
        if(!routeChanged(t))return result(Status.STALE,"LIFT_ROUTE_CURRENT");
        return tryReplacement(t,modes,budget);
    }
    private Transition<Result> tryReplacement(Trip t,Set<Mode> modes,int budget){
        if(!replacementGuard.test(t.person()))return result(Status.ROUTE_CHANGED,"ROUTE_OWNER_REAPPROVAL_REQUIRED");
        try{var next=replacement(t,people.require(t.person()),modes,budget);return new Transition<>(next.events(),new Result(Status.REPLANNED,"ROUTE_REPLANNED"),next.afterInstall());}
        catch(NoRoute|RoutePlanner.BudgetExceeded ex){return result(Status.ROUTE_CHANGED,ex.getMessage());}
    }
    public Transition<Boolean> planCancel(UUID person,long serial,RecoveryPort port){
        journal.requirePlanning();var old=trips.get(person);var p=people.require(person);
        requireRecovery(old,p,serial,port);
        return Transition.of(true,Event.of("trip.cancel.v1",person,serial));
    }
    /** Local denial is a waiting outcome for the autonomous worksite owner, not a lane rejection. */
    public Transition<Result> planCancelIfSafe(Trip t,RecoveryPort port){
        journal.requirePlanning();if(t.current().mode()==Mode.LIFT||!safeOrigin(t,port))return result(Status.BLOCKED,"RECOVERY_ORIGIN_UNVERIFIED");
        return Transition.of(new Result(Status.CANCELLED,"WORKSITE_TRIP_CANCELLED"),Event.of("trip.cancel.v1",t.person(),t.serial()));
    }
    private void requireRecovery(Trip old,Person p,long serial,RecoveryPort port){
        if(old==null||old.serial()!=serial||old.current().mode()==Mode.LIFT||!safeOrigin(old,port))
            throw new IllegalArgumentException("safe anchor/fleet recovery required");
    }
    /** Stable until a leg, binding or session changes; no movement retry spam or second movement owner. */
    public Optional<Action> action(UUID id){
        journal.requireHealthy();var t=trips.get(id);var p=people.require(id);var b=p.body();
        if(t==null||b.state()!=BodyState.ACTIVE||!people.authorizes(id,b.entity(),b.generation())||network.current(t.current().leg()).isEmpty()||t.current().mode()==Mode.LIFT)return Optional.empty();
        return Optional.of(new Action(id,t.serial(),t.index(),b.generation(),b.entity(),session,people.observationEpoch(id)));
    }
    public Transition<Result> planPhysicalArrival(Action action,ArrivalPort port){
        journal.requirePlanning();var t=trips.get(action.person());
        if(t==null||t.serial()!=action.trip()||t.index()!=action.leg()||!session.equals(action.session()))return result(Status.STALE,"STALE_ACTION");
        if(network.current(t.current().leg()).isEmpty())return result(Status.ROUTE_CHANGED,"ROUTE_REVISION_CHANGED");
        if(t.current().mode()==Mode.LIFT)return result(Status.LIFT_REQUIRED,"FLEET_RECEIPT_REQUIRED");
        if(!action(action.person()).filter(action::equals).isPresent())return result(Status.STALE,"STALE_BINDING");
        if(now()<t.due())return result(Status.WAITING,"LOGICAL_DURATION_NOT_ELAPSED");
        if(!port.arrived(action,network.node(t.current().to()).orElseThrow())||!action(action.person()).filter(action::equals).isPresent())return result(Status.BLOCKED,"BODY_ARRIVAL_UNVERIFIED");
        return complete(t,now());
    }
    public Transition<Result> planOffscreen(UUID person,long serial,int leg,OffscreenPort port){
        journal.requirePlanning();var t=trips.get(person);
        if(t==null||t.serial()!=serial||t.index()!=leg)return result(Status.STALE,"STALE_LEG");
        if(network.current(t.current().leg()).isEmpty())return result(Status.ROUTE_CHANGED,"ROUTE_REVISION_CHANGED");
        if(t.current().mode()==Mode.LIFT)return result(Status.LIFT_REQUIRED,"FLEET_RECEIPT_REQUIRED");
        var p=people.require(person);if(p.body().state()!=BodyState.NONE)return result(Status.BODY_REQUIRED,"BODY_AUTHORITY_MUST_BE_RECONCILED");
        if(now()<t.due())return result(Status.WAITING,"LOGICAL_DURATION_NOT_ELAPSED");
        long epoch=people.observationEpoch(person);
        if(!port.permits(p,t)||epoch!=people.observationEpoch(person))return result(Status.BLOCKED,"OFFSCREEN_SEGMENT_UNVERIFIED");
        return complete(t,t.due());
    }
    /** Trusted fleet only; a matching terminal ticket event is required in the same frame. */
    public Transition<Result> planLiftArrival(UUID person,long serial,int leg,UUID station,long completedAt){
        journal.requirePlanning();var t=requiredLift(person,serial,leg);
        if(!t.current().to().equals(station)||completedAt<t.due()||completedAt>now())throw new IllegalArgumentException("invalid lift arrival");
        return complete(t,completedAt);
    }
    public Transition<Boolean> planLiftCancel(UUID person,long serial,int leg){
        journal.requirePlanning();requiredLift(person,serial,leg);
        return Transition.of(true,Event.of("trip.cancel.v1",person,serial));
    }
    private Trip requiredLift(UUID person,long serial,int leg){
        var t=trips.get(person);if(t==null||t.serial()!=serial||t.index()!=leg||t.current().mode()!=Mode.LIFT)throw new IllegalArgumentException("stale lift leg");return t;
    }
    /** Validate the coupled frame before persistence and before replay; ordinary walking cannot release lift custody. */
    private final class LiftFrame {
        final Map<UUID,Event> releases=new HashMap<>(),transitions=new HashMap<>(),withdrawals=new HashMap<>();
        final Map<UUID,List<Event>> updates=new HashMap<>(),starts=new HashMap<>();
        void index(Event e){
            switch(e.kind()){
                case "lift.ticket.exit.v1","lift.ticket.cancel.v1","lift.leg.cancel.v1" -> unique(releases,e);
                case "lift.ticket.withdraw.v1" -> unique(withdrawals,e);
                case "trip.start.v1" -> append(starts,e);
                case "person.update.v1" -> append(updates,e);
                case "trip.step.v1","trip.cancel.v1" -> {var trip=trips.get(person(e));if(trip!=null&&trip.current().mode()==Mode.LIFT)unique(transitions,e);}
                default -> {}
            }
        }
        private UUID person(Event e){return UUID.fromString(e.fields().getFirst());}
        private void unique(Map<UUID,Event> index,Event e){if(index.putIfAbsent(person(e),e)!=null)throw new IllegalArgumentException("duplicate lift frame event");}
        private void append(Map<UUID,List<Event>> index,Event e){index.computeIfAbsent(person(e),k->new ArrayList<>()).add(e);}
        private boolean changesTrip(UUID id){return releases.containsKey(id)||transitions.containsKey(id)||updates.containsKey(id)||starts.containsKey(id);}
        void validate(){
            for(var e:withdrawals.entrySet())validateWithdrawal(e.getValue(),changesTrip(e.getKey()));
            if(!releases.keySet().equals(transitions.keySet()))throw new IllegalArgumentException("lift release and trip transition must share frame");
            for(var e:releases.entrySet())validateLiftPair(e.getValue(),transitions.get(e.getKey()),updates.getOrDefault(e.getKey(),List.of()),starts.getOrDefault(e.getKey(),List.of()));
        }
    }
    private void validateLiftFrame(List<Event> events){var frame=new LiftFrame();events.forEach(frame::index);frame.validate();}
    private void validateWithdrawal(Event e,boolean otherTransition){
        var f=e.fields();var t=requiredLift(UUID.fromString(f.get(0)),Long.parseLong(f.get(1)),Integer.parseInt(f.get(2)));
        if(otherTransition||!t.current().to().toString().equals(f.get(3)))throw new IllegalArgumentException("ticket withdrawal must retain its trip");
    }
    private void validateLiftPair(Event release,Event step,List<Event> updates,List<Event> starts){
        var f=release.fields();var g=step.fields();var t=requiredLift(UUID.fromString(f.get(0)),Long.parseLong(f.get(1)),Integer.parseInt(f.get(2)));
        if(!f.get(1).equals(g.get(1))||!f.get(3).equals(t.current().to().toString()))throw new IllegalArgumentException("lift serial/destination mismatch");
        boolean exit=release.kind().equals("lift.ticket.exit.v1");
        if(exit!=step.kind().equals("trip.step.v1")||exit&&(!f.get(2).equals(g.get(2))||!f.get(3).equals(t.current().to().toString())))throw new IllegalArgumentException("lift terminal mismatch");
        if(exit&&(updates.size()!=1||!people.matchesLiftArrival(updates.getFirst(),t.person(),t.current().to(),t.serial())))throw new IllegalArgumentException("lift arrival requires exact person update");
        if(exit&&!starts.isEmpty())throw new IllegalArgumentException("lift exit cannot replace trip");
        if(!exit)validateLiftReplacement(t,updates,starts);
    }
    private void validateLiftReplacement(Trip old,List<Event> updates,List<Event> starts){
        if(starts.isEmpty()){if(!updates.isEmpty())throw new IllegalArgumentException("lift cancellation cannot move person");return;}
        if(starts.size()!=1||updates.size()!=1)throw new IllegalArgumentException("lift replacement frame");
        var next=decode(starts.getFirst());long serial=Math.addExact(old.serial(),1);
        if(next.serial()!=serial||next.index()!=0||!next.destination().equals(old.destination())||!next.current().from().equals(old.current().from())||!people.matchesLiftArrival(updates.getFirst(),old.person(),old.current().from(),serial))throw new IllegalArgumentException("lift replacement must retain origin and destination");
    }
    private Transition<Result> complete(Trip trip,long completedAt){
        var p=people.require(trip.person());int index=trip.index()+1;boolean end=index==trip.steps().size();
        long due=end?0:Math.addExact(completedAt,trip.steps().get(index).duration());
        return Transition.of(new Result(end?Status.ARRIVED:Status.WAITING,end?"DESTINATION_REACHED":"NEXT_LEG"),people.tripUpdate(p,trip.current().to(),trip.serial()),Event.of("trip.step.v1",p.id(),trip.serial(),trip.index(),due));
    }
    private static Transition<Result> result(Status s,String reason){return Transition.done(new Result(s,reason));}
    private void install(Event e){var t=decode(e);if(trips.putIfAbsent(t.person(),t)!=null)throw new IllegalStateException("duplicate active trip");index(t);}
    private void cancel(Event e){var f=e.fields();var id=UUID.fromString(f.get(0));var t=trips.get(id);if(t==null||t.serial()!=Long.parseLong(f.get(1)))throw new IllegalStateException("stale trip cancel");trips.remove(id);unindex(t);}
    private void advance(Event e){
        var f=e.fields();UUID id=UUID.fromString(f.get(0));var t=Objects.requireNonNull(trips.get(id));
        if(t.serial()!=Long.parseLong(f.get(1))||t.index()!=Integer.parseInt(f.get(2)))throw new IllegalStateException("stale trip event");
        int index=t.index()+1;unindex(t);
        if(index==t.steps().size()){trips.remove(id);return;}
        var next=new Trip(id,t.serial(),t.destination(),t.steps(),index,Long.parseLong(f.get(3)));
        trips.put(id,next);index(next);
    }
    public void validateRestored(){
        journal.requireHealthy();for(Trip t:trips.values())validateTrip(t);
    }
    private void validateTrip(Trip t){
        var p=people.require(t.person());if(p.tripSerial()!=t.serial()||!p.anchor().equals(t.current().from())||!t.destination().equals(t.steps().getLast().to()))throw new IllegalStateException("trip/person mismatch");
        UUID next=t.steps().getFirst().from();for(Step s:t.steps()){
            var e=network.edge(s.edge()).orElseThrow();if(!next.equals(s.from())||!e.from().equals(s.from())||!e.to().equals(s.to())||e.mode()!=s.mode()||e.revision()<s.revision()||e.revision()==s.revision()&&e.duration()!=s.duration())throw new IllegalStateException("trip topology mismatch");next=s.to();
        }
    }
    private static Event event(String kind,Trip t){String encoded=t.steps().stream().map(s->String.join(",",s.edge().toString(),Long.toString(s.revision()),s.from().toString(),s.to().toString(),s.mode().name(),Long.toString(s.duration()))).collect(java.util.stream.Collectors.joining(";"));return Event.of(kind,t.person(),t.serial(),t.destination(),t.index(),t.due(),encoded);}
    private static Trip decode(Event e){var f=e.fields();var steps=Arrays.stream(f.get(5).split(";",-1)).map(s->{var a=s.split(",",-1);return new Step(UUID.fromString(a[0]),Long.parseLong(a[1]),UUID.fromString(a[2]),UUID.fromString(a[3]),Mode.valueOf(a[4]),Long.parseLong(a[5]));}).toList();return new Trip(UUID.fromString(f.get(0)),Long.parseLong(f.get(1)),UUID.fromString(f.get(2)),steps,Integer.parseInt(f.get(3)),Long.parseLong(f.get(4)));}
    private Stream<Event> snapshot(){return trips.values().stream().map(t->event("snapshot.trip.v1",t));}
}
