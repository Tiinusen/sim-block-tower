package com.simblocktower.foundation.person;

import com.simblocktower.foundation.calendar.CalendarTimeline;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import java.util.*;
import java.util.stream.Stream;

/** Recurring planning windows on the one calendar agenda. A wakeup requests a trip; it never records work/service attendance. */
public final class ScheduleBook {
    public enum Kind { WORK, NEED, OPTIONAL, HOME, SERVICE_NEED, SERVICE_OPTIONAL }
    private static boolean service(Kind kind){return kind==Kind.SERVICE_NEED||kind==Kind.SERVICE_OPTIONAL;}
    /** Root composes domain admission into the very same agenda occurrence. No second agenda or callback side effects. */
    @FunctionalInterface public interface ActivityPlanner {Optional<List<Event>> plan(Person person,Window window,long until,Set<RouteNetwork.Mode> modes,int budget);}
    /** Called only when the final retry of a real need window cannot be admitted; optional leisure is not a need failure. */
    @FunctionalInterface public interface MissedNeedPlanner {List<Event> plan(Person person,Window window);}
    private java.util.function.Predicate<UUID> serviceResolver=id->false;
    public void installServiceResolver(java.util.function.Predicate<UUID> resolver){journal.checkThread();serviceResolver=Objects.requireNonNull(resolver);}
    public enum Outcome { PLANNED, TRIP_REQUESTED, AT_LOGICAL_ANCHOR, BUSY_RETRY, NO_ROUTE_RETRY, BUDGET_RETRY, MISSED_WINDOW, EMPLOYMENT_CHANGED, HOME_UNAVAILABLE, ACTIVITY_ADMITTED, ACTIVITY_UNAVAILABLE }
    public record Window(long from,long until,Kind kind,UUID destination){
        public Window{Objects.requireNonNull(kind);if((kind==Kind.HOME)!=(destination==null)||from<0||until<=from)throw new IllegalArgumentException("schedule window");}
    }
    public record Schedule(UUID person,long revision,long jobGeneration,long period,long retry,List<Window> windows,long agendaGeneration,Outcome outcome,long effectiveFrom){
        public Schedule{
            Objects.requireNonNull(person);Objects.requireNonNull(outcome);windows=List.copyOf(windows);
            if(revision<1||jobGeneration<0||period<1||retry<1||agendaGeneration<0||effectiveFrom< -1||windows.isEmpty()||windows.size()>64)throw new IllegalArgumentException("schedule shape");
            long last=0;for(Window w:windows){if(w.from()<last||w.until()>period)throw new IllegalArgumentException("overlapping/out-of-period commitments");last=w.until();}
        }
    }
    private final JournalEngine journal;
    private final CalendarTimeline calendar;
    private final PersonRegistry people;
    private final TripCoordinator trips;
    private final RouteNetwork network;
    private final Map<UUID,Schedule> schedules=new HashMap<>();
    private java.util.function.Function<UUID,Optional<UUID>> homeResolver=id->Optional.empty();
    private java.util.function.Predicate<UUID> busyGuard=id->false;
    public void installBusyGuard(java.util.function.Predicate<UUID> guard){journal.checkThread();busyGuard=Objects.requireNonNull(guard);}
    public void installHomeResolver(java.util.function.Function<UUID,Optional<UUID>> resolver){journal.checkThread();homeResolver=Objects.requireNonNull(resolver);}
    public ScheduleBook(JournalEngine journal,CalendarTimeline calendar,PersonRegistry people,TripCoordinator trips,RouteNetwork network){
        this.journal=journal;this.calendar=calendar;this.people=people;this.trips=trips;this.network=network;
        journal.registerModule(new CheckpointModule("person-schedule-v1",Map.of("schedule.plan.v1",this::install,"schedule.plan.v2",this::install,"schedule.wake.v1",this::wake),Map.of("snapshot.schedule.v1",this::restore,"snapshot.schedule.v2",this::restore),this::snapshot));
    }
    public Optional<Schedule> schedule(UUID person){journal.requireHealthy();return Optional.ofNullable(schedules.get(person));}
    public static String seriesId(UUID person){return "person-schedule/"+person;}
    private long now(){return calendar.state().orElseThrow(()->new IllegalStateException("calendar not anchored")).cursor();}
    public Transition<Schedule> planReplace(UUID person,long expectedRevision,long period,long retry,List<Window> windows){
        journal.requirePlanning();var p=people.require(person);var old=schedules.get(person);
        if(expectedRevision!=(old==null?0:old.revision()))throw new IllegalArgumentException("stale schedule revision");
        if(windows.isEmpty()||windows.size()>64)throw new IllegalArgumentException("schedule window budget");
        var sorted=windows.stream().sorted(Comparator.comparingLong(Window::from)).toList();
        for(Window w:sorted)validateWindow(p,w);
        var draft=new Schedule(person,Math.addExact(expectedRevision,1),p.jobGeneration(),period,retry,sorted,0,Outcome.PLANNED,now());
        long due=nextWake(draft,now(),true);
        var agenda=old==null?calendar.planSchedule(seriesId(person),due):calendar.planReplan(seriesId(person),old.agendaGeneration(),due,"schedule revision "+draft.revision());
        var next=withOutcome(draft,agenda.value().generation(),Outcome.PLANNED);
        var events=new ArrayList<>(agenda.events());events.add(event("schedule.plan.v2",next));return Transition.of(next,events);
    }
    private void validateWindow(Person p,Window w){
        if(w.kind()==Kind.HOME)return;
        if(service(w.kind())){if(p.depth()!=Depth.PERSISTENT||!serviceResolver.test(w.destination()))throw new IllegalArgumentException("unknown service room or transient scheduled customer");return;}
        var n=network.node(w.destination()).orElseThrow(()->new IllegalArgumentException("unknown schedule destination"));
        if(w.kind()==Kind.WORK&&(p.job().type()!=Employment.TOWER||!n.tower().equals(p.job().tower())))throw new IllegalArgumentException("work window not current employer");
    }
    private static long nextWake(Schedule s,long tick,boolean includeCurrent){
        long offset=tick%s.period(),base=tick-offset;
        for(Window w:s.windows()){
            if(includeCurrent&&offset>=w.from()&&offset<w.until())return tick;
            if(w.from()>offset||includeCurrent&&w.from()==offset)return Math.addExact(base,w.from());
        }
        return Math.addExact(Math.addExact(base,s.period()),s.windows().getFirst().from());
    }
    private static Optional<Window> currentWindow(Schedule s,long now){long offset=now%s.period();return s.windows().stream().filter(w->offset>=w.from()&&offset<w.until()).findFirst();}
    /** Upper bound on actually provable work in (after,through]. This is capacity, never attendance.
     * A new plan may not authorize an old interval. No per-tick iteration or second calendar. */
    public long workCapacity(UUID person,long after,long through){
        journal.requireHealthy();if(after<0||through<after||through>now())throw new IllegalArgumentException("work interval");
        var p=people.require(person);if(p.job().type()!=Employment.TOWER)return 0;
        var s=schedules.get(person);if(s==null)return through-after;
        if(s.jobGeneration()!=p.jobGeneration())return 0;
        long start=Math.max(after,s.effectiveFrom());return start>=through?0:workBetween(s,start,through);
    }
    private static long workBetween(Schedule s,long after,long through){
        long startCycle=after/s.period(),endCycle=through/s.period();
        long startPrefix=workPrefix(s,after%s.period()+1),endPrefix=workPrefix(s,through%s.period()+1);
        if(startCycle==endCycle)return endPrefix-startPrefix;
        long cycle=workPrefix(s,s.period());
        // Every term is nonnegative, their sum is bounded by the requested interval length.
        return cycle-startPrefix+(endCycle-startCycle-1)*cycle+endPrefix;
    }
    private static long workPrefix(Schedule s,long until){long count=0;for(var w:s.windows())if(w.kind()==Kind.WORK&&until>w.from())count+=Math.min(until,w.until())-w.from();return count;}
    /** Called by the agenda dispatcher, never once per person per tick. Retry does not hold up another person's work. */
    public Transition<Schedule> planWake(UUID person,long revision,long agendaGeneration,Set<RouteNetwork.Mode> modes,int routeBudget){
        return planWake(person,revision,agendaGeneration,modes,routeBudget,(p,w,u,m,b)->Optional.empty());
    }
    public Transition<Schedule> planWake(UUID person,long revision,long agendaGeneration,Set<RouteNetwork.Mode> modes,int routeBudget,ActivityPlanner activities){
        return planWake(person,revision,agendaGeneration,modes,routeBudget,activities,(p,w)->List.of());
    }
    public Transition<Schedule> planWake(UUID person,long revision,long agendaGeneration,Set<RouteNetwork.Mode> modes,int routeBudget,ActivityPlanner activities,MissedNeedPlanner missed){
        journal.requirePlanning();Objects.requireNonNull(activities);Objects.requireNonNull(missed);var s=schedules.get(person);
        if(s==null||s.revision()!=revision||s.agendaGeneration()!=agendaGeneration)throw new IllegalArgumentException("stale schedule wake");
        long now=now();var window=currentWindow(s,now);var p=people.require(person);
        Decision decision=window.map(w->decide(p,s,w,modes,routeBudget,activities)).orElse(new Decision(Outcome.MISSED_WINDOW,List.of(),false));
        long next=nextWake(s,now,false);
        if(decision.retry()&&window.isPresent()){
            long remaining=window.get().until()-now%s.period();
            if(s.retry()<remaining)next=Math.addExact(now,s.retry());
            else decision=missedWindow(p,window.get(),missed);
        }
        var updated=withOutcome(s,Math.addExact(agendaGeneration,1),decision.outcome());
        var effects=new ArrayList<>(decision.events());effects.add(Event.of("schedule.wake.v1",person,revision,updated.agendaGeneration(),updated.outcome()));
        var agenda=calendar.planComplete(seriesId(person),agendaGeneration,OptionalLong.of(next),effects,null);
        return Transition.of(updated,agenda.events());
    }
    private static Decision missedWindow(Person p,Window w,MissedNeedPlanner missed){
        return new Decision(Outcome.MISSED_WINDOW,w.kind()==Kind.SERVICE_NEED?List.copyOf(missed.plan(p,w)):List.of(),false);
    }
    private record Decision(Outcome outcome,List<Event> events,boolean retry){}
    private Decision decide(Person p,Schedule s,Window w,Set<RouteNetwork.Mode> modes,int budget,ActivityPlanner activities){
        if(w.kind()==Kind.WORK&&p.jobGeneration()!=s.jobGeneration())return new Decision(Outcome.EMPLOYMENT_CHANGED,List.of(),false);
        if(busyGuard.test(p.id())||trips.trip(p.id()).isPresent())return new Decision(Outcome.BUSY_RETRY,List.of(),true);
        if(service(w.kind()))return decideActivity(p,s,w,modes,budget,activities);
        UUID destination=w.kind()==Kind.HOME?homeResolver.apply(p.id()).orElse(null):w.destination();
        if(destination==null)return new Decision(Outcome.HOME_UNAVAILABLE,List.of(),true);
        if(p.anchor().equals(destination))return new Decision(Outcome.AT_LOGICAL_ANCHOR,List.of(),false);
        try{var trip=trips.planStart(p.id(),p.revision(),destination,modes,budget);return new Decision(Outcome.TRIP_REQUESTED,trip.events(),false);}
        catch(TripCoordinator.NoRoute e){return new Decision(Outcome.NO_ROUTE_RETRY,List.of(),true);}
        catch(RoutePlanner.BudgetExceeded e){return new Decision(Outcome.BUDGET_RETRY,List.of(),true);}
    }
    private Decision decideActivity(Person p,Schedule s,Window w,Set<RouteNetwork.Mode> modes,int budget,ActivityPlanner activities){
        long until=Math.addExact(now()-now()%s.period(),w.until());
        var events=activities.plan(p,w,until,modes,budget);
        return events.filter(es->!es.isEmpty()).map(es->new Decision(Outcome.ACTIVITY_ADMITTED,List.copyOf(es),false)).orElse(new Decision(Outcome.ACTIVITY_UNAVAILABLE,List.of(),true));
    }
    /** Transaction validators may compare the actual due window during replay, without reading a healthy runtime projection. */
    public boolean matchesServiceWake(UUID person,UUID room,Kind kind,long until,Outcome outcome,List<Event> frame){
        journal.requireFrameValidation();var s=schedules.get(person);if(s==null||!service(kind))return false;
        long now=calendar.cursorForFrameValidation();var w=currentWindow(s,now).orElse(null);
        if(w==null||w.kind()!=kind||!w.destination().equals(room))return false;
        long end=Math.addExact(now-now%s.period(),w.until());
        if(outcome==Outcome.ACTIVITY_ADMITTED?until!=end:outcome!=Outcome.MISSED_WINDOW||kind!=Kind.SERVICE_NEED||s.retry()<end-now)return false;
        long generation=Math.addExact(s.agendaGeneration(),1);
        return frame.contains(Event.of("schedule.wake.v1",person,s.revision(),generation,outcome))&&frame.stream().anyMatch(e->e.kind().equals("calendar.series.v1")&&e.fields().get(0).equals(seriesId(person))&&e.fields().get(1).equals(Long.toString(generation)));
    }
    private static Schedule withOutcome(Schedule s,long generation,Outcome outcome){return new Schedule(s.person(),s.revision(),s.jobGeneration(),s.period(),s.retry(),s.windows(),generation,outcome,s.effectiveFrom());}
    private void restore(Event e){var s=decode(e);if(schedules.putIfAbsent(s.person(),s)!=null)throw new IllegalStateException("duplicate schedule");}
    private void install(Event e){var s=decode(e);var old=schedules.get(s.person());if(s.revision()!=(old==null?1:Math.addExact(old.revision(),1)))throw new IllegalStateException("invalid schedule revision");schedules.put(s.person(),s);}
    private void wake(Event e){var f=e.fields();var id=UUID.fromString(f.get(0));var old=Objects.requireNonNull(schedules.get(id));long generation=Long.parseLong(f.get(2));if(old.revision()!=Long.parseLong(f.get(1))||generation!=Math.addExact(old.agendaGeneration(),1))throw new IllegalStateException("stale schedule wake");schedules.put(id,withOutcome(old,generation,Outcome.valueOf(f.get(3))));}
    public void validateRestored(){
        journal.requireHealthy();for(Schedule s:schedules.values()){
            people.require(s.person());if(s.effectiveFrom()>now())throw new IllegalStateException("future schedule revision");for(Window w:s.windows())if(service(w.kind())?!serviceResolver.test(w.destination()):w.kind()!=Kind.HOME&&network.node(w.destination()).isEmpty())throw new IllegalStateException("missing schedule target");
            var agenda=calendar.series(seriesId(s.person())).orElseThrow();if(agenda.generation()!=s.agendaGeneration()||agenda.due().isEmpty())throw new IllegalStateException("schedule/calendar mismatch");
        }
    }
    private static Event event(String kind,Schedule s){String windows=s.windows().stream().map(w->w.from()+","+w.until()+","+w.kind()+","+(w.destination()==null?"":w.destination())).collect(java.util.stream.Collectors.joining(";"));return Event.of(kind,s.person(),s.revision(),s.jobGeneration(),s.period(),s.retry(),windows,s.agendaGeneration(),s.outcome(),s.effectiveFrom());}
    private static Schedule decode(Event e){var f=e.fields();var windows=Arrays.stream(f.get(5).split(";",-1)).map(w->{var a=w.split(",",-1);return new Window(Long.parseLong(a[0]),Long.parseLong(a[1]),Kind.valueOf(a[2]),a[3].isEmpty()?null:UUID.fromString(a[3]));}).toList();return new Schedule(UUID.fromString(f.get(0)),Long.parseLong(f.get(1)),Long.parseLong(f.get(2)),Long.parseLong(f.get(3)),Long.parseLong(f.get(4)),windows,Long.parseLong(f.get(6)),Outcome.valueOf(f.get(7)),f.size()==8?-1:Long.parseLong(f.get(8)));}
    private Stream<Event> snapshot(){return schedules.values().stream().map(s->event("snapshot.schedule.v2",s));}
}
