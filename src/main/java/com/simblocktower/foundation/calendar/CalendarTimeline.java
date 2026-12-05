package com.simblocktower.foundation.calendar;

import com.simblocktower.foundation.journal.*;
import java.util.*;
import java.util.stream.Stream;

/** Persisted calendar anchor and a bounded, chronological agenda. No Minecraft clock writes here.
 * The processed cursor never follows a backward /time jump; display time still uses the actual observation. */
public final class CalendarTimeline {
    public record State(GameCalendar.Anchor anchor,long cursor) {}
    /** One active or retired record per stable rule/owner series, rather than one record per period. */
    public record Series(String id,long generation,OptionalLong due,String lastOutcome) {
        public Series {com.simblocktower.foundation.core.Ids.text(id);Objects.requireNonNull(due);com.simblocktower.foundation.core.Ids.text(lastOutcome);if(generation<0||due.isPresent()&&due.getAsLong()<0)throw new IllegalArgumentException("agenda series");}
    }
    private record Due(long time,String id) implements Comparable<Due>{
        @Override public int compareTo(Due b){int c=Long.compare(time,b.time);return c==0?id.compareTo(b.id):c;}
    }
    private final JournalEngine journal;
    private State state;
    private final Map<String,Series> series=new HashMap<>();
    private final NavigableSet<Due> due=new TreeSet<>();
    public CalendarTimeline(JournalEngine journal){
        this.journal=journal;
        journal.registerModule(new CheckpointModule("calendar-timeline-v1",Map.of("calendar.anchor.v1",this::applyAnchor,"calendar.cursor.v1",this::applyCursor,"calendar.series.v1",this::applySeries,"calendar.series.replan.v1",this::applyReplan),Map.of("snapshot.calendar.state.v1",this::restoreState,"snapshot.calendar.series.v1",this::restoreSeries),this::snapshot));
    }
    /** Appended in the same frame as the first tower.start.v1 event by TowerRegistry. */
    public static Event startAnchor(long observedVanillaTick){return Event.of("calendar.anchor.v1",observedVanillaTick);}
    public long cursorForFrameValidation(){journal.requireFrameValidation();return requireState().cursor();}
    public Optional<State> state(){journal.requireHealthy();return Optional.ofNullable(state);}
    public Optional<Series> next(){journal.requireHealthy();return due.isEmpty()?Optional.empty():Optional.of(series.get(due.first().id()));}
    public Optional<Series> series(String id){journal.requireHealthy();return Optional.ofNullable(series.get(id));}
    private State requireState(){if(state==null)throw new IllegalStateException("calendar anchor absent; legacy migration or Start required");return state;}
    /** Register a new stable series. The adapter/domain must supply a server-owned rule ID, never a client ID. */
    public Transition<Series> planSchedule(String id,long firstDue){
        journal.requirePlanning();var s=requireState();if(firstDue<s.cursor())throw new IllegalArgumentException("past due registration");
        var old=series.get(id);if(old!=null)throw new IllegalArgumentException("series already registered; use current generation");
        var entry=new Series(id,0,OptionalLong.of(firstDue),"SCHEDULED");return Transition.of(entry,seriesEvent("calendar.series.v1",entry));
    }
    /** Replace only an upcoming (not due) wakeup or a retired series at a genuine planning point. */
    public Transition<Series> planReplan(String id,long expectedGeneration,long nextDue,String reason){
        journal.requirePlanning();var state=requireState();var old=series.get(id);
        if(old==null||old.generation()!=expectedGeneration||nextDue<state.cursor()||old.due().isPresent()&&old.due().getAsLong()<=state.cursor())
            throw new IllegalArgumentException("stale or already due series replan");
        com.simblocktower.foundation.core.Ids.text(reason);
        var next=new Series(id,Math.addExact(old.generation(),1),OptionalLong.of(nextDue),"REPLANNED:"+reason);
        return Transition.of(next,seriesEvent("calendar.series.replan.v1",next));
    }
    private void applyReplan(Event e){
        var n=decodeSeries(e);var old=series.get(n.id());var s=requireState();
        if(old==null||n.generation()!=Math.addExact(old.generation(),1)||n.due().isEmpty()||n.due().getAsLong()<s.cursor()||old.due().isPresent()&&old.due().getAsLong()<=s.cursor())
            throw new IllegalStateException("invalid series replan");
        old.due().ifPresent(t->due.remove(new Due(t,old.id())));series.put(n.id(),n);due.add(new Due(n.due().getAsLong(),n.id()));
    }
    private java.util.function.BooleanSupplier accelerationBarrier=()->false;
    public void installAccelerationBarrier(java.util.function.BooleanSupplier barrier){journal.checkThread();accelerationBarrier=Objects.requireNonNull(barrier);}
    /** For sleep acceleration only; ordinary observations still process elapsed game time and deadlines. */
    public Transition<Long> planAcceleratedAdvance(long observedVanillaTick,long maxTicks,boolean otherCriticalBarrier){
        return planAdvance(observedVanillaTick,maxTicks,otherCriticalBarrier||accelerationBarrier.getAsBoolean());
    }
    /** Session-local ingress boundary owned by runtime composition, not a second clock or a
     * durable event source. Every advance (including sleep/admin callers) and agenda completion
     * must respect pending inputs. On restart a fresh producer must re-establish evidence. */
    private java.util.function.Supplier<OptionalLong> inputBoundary=OptionalLong::empty;
    private boolean inputBoundaryBound;
    public void installInputBoundary(java.util.function.Supplier<OptionalLong> boundary){
        if(!journal.idle()||inputBoundaryBound)throw new IllegalStateException("input boundary requires one idle composition");
        inputBoundary=Objects.requireNonNull(boundary);inputBoundaryBound=true;
    }
    private long nextInputBoundary(){return inputBoundary.get().orElse(Long.MAX_VALUE);}
    private void requireInputsSettled(long cursor){var next=inputBoundary.get();if(next.isPresent()&&next.getAsLong()<=cursor)throw new IllegalArgumentException("pending actual input before agenda");}
    /** A forward observation requests catch-up; budget and pending due work bound actual progress. */
    public Transition<Long> planAdvance(long observedVanillaTick,long maxTicks,boolean criticalBarrier){
        journal.requirePlanning();var s=requireState();if(maxTicks<1)throw new IllegalArgumentException("advance budget");
        long target=s.anchor().elapsedTicks(observedVanillaTick),now=s.cursor();
        if(target<=now)return Transition.done(now);
        long nextDue=due.isEmpty()?Long.MAX_VALUE:due.first().time();
        long next=GameCalendar.safeForwardTarget(now,target,Math.min(nextDue,nextInputBoundary()),maxTicks,criticalBarrier);
        return next==now?Transition.done(now):Transition.of(next,Event.of("calendar.cursor.v1",next));
    }
    /** The domain's actual event(s) and advancement of one occurrence share the same durable frame.
     * An intentional no-effect outcome is separately explicit. No callback or physical effect is executed here. */
    public Transition<Series> planComplete(String id,long generation,OptionalLong followingDue,List<Event> domainEvents,String noEffectReason){
        journal.requirePlanning();var s=requireState();var old=series.get(id);
        if(old==null||old.generation()!=generation||old.due().isEmpty()||due.isEmpty()||!due.first().id().equals(id)||old.due().getAsLong()!=s.cursor())throw new IllegalArgumentException("stale or not next due occurrence");
        requireInputsSettled(s.cursor());
        if(followingDue.isPresent()&&followingDue.getAsLong()<=old.due().getAsLong())throw new IllegalArgumentException("non-forward recurrence");
        if(domainEvents.isEmpty())com.simblocktower.foundation.core.Ids.text(noEffectReason);
        else if(noEffectReason!=null&&!noEffectReason.isEmpty())throw new IllegalArgumentException("mixed outcome");
        if(domainEvents.stream().anyMatch(e->e.kind().startsWith("calendar.")||e.kind().startsWith("snapshot.")||e.kind().startsWith("tower.start.")))throw new IllegalArgumentException("agenda cannot mutate own cursor/anchor through effects");
        var next=new Series(id,Math.addExact(generation,1),followingDue,domainEvents.isEmpty()?"NO_EFFECT:"+noEffectReason:"DOMAIN_EVENTS_COMMITTED");var events=new ArrayList<>(domainEvents);
        events.add(seriesEvent("calendar.series.v1",next));return Transition.of(next,events);
    }
    private void applyAnchor(Event e){if(state!=null)throw new IllegalStateException("duplicate calendar anchor");state=new State(new GameCalendar.Anchor(Long.parseLong(e.fields().getFirst())),0);}
    private void applyCursor(Event e){var s=requireState();long next=Long.parseLong(e.fields().getFirst());if(next<=s.cursor()||!due.isEmpty()&&next>due.first().time())throw new IllegalStateException("invalid cursor transition");state=new State(s.anchor(),next);}
    private void applySeries(Event e){
        var entry=decodeSeries(e);var old=series.get(entry.id());var s=requireState();
        if(old==null){if(entry.generation()!=0||entry.due().isEmpty()||entry.due().getAsLong()<s.cursor())throw new IllegalStateException("invalid series admission");}
        else{validateCompletion(old,entry,s);due.remove(new Due(old.due().getAsLong(),old.id()));}
        series.put(entry.id(),entry);entry.due().ifPresent(t->due.add(new Due(t,entry.id())));
    }
    private void validateCompletion(Series old,Series entry,State s){
        if(old.due().isEmpty()||due.isEmpty()||!due.first().id().equals(old.id())||old.due().getAsLong()!=s.cursor()||entry.generation()!=Math.addExact(old.generation(),1)||entry.due().isPresent()&&entry.due().getAsLong()<=old.due().getAsLong())throw new IllegalStateException("invalid series completion");
    }
    private void restoreState(Event e){if(state!=null)throw new IllegalStateException("duplicate timeline snapshot");long cursor=Long.parseLong(e.fields().get(1));if(cursor<0)throw new IllegalStateException("negative cursor");state=new State(new GameCalendar.Anchor(Long.parseLong(e.fields().get(0))),cursor);}
    private void restoreSeries(Event e){var entry=decodeSeries(e);if(entry.due().isPresent()&&entry.due().getAsLong()<requireState().cursor())throw new IllegalStateException("past due snapshot");if(series.putIfAbsent(entry.id(),entry)!=null)throw new IllegalStateException("duplicate series snapshot");entry.due().ifPresent(t->due.add(new Due(t,entry.id())));}
    private static Series decodeSeries(Event e){var f=e.fields();return new Series(f.get(0),Long.parseLong(f.get(1)),f.get(2).isEmpty()?OptionalLong.empty():OptionalLong.of(Long.parseLong(f.get(2))),f.get(3));}
    private static Event seriesEvent(String kind,Series s){return Event.of(kind,s.id(),s.generation(),s.due().isPresent()?Long.toString(s.due().getAsLong()):"",s.lastOutcome());}
    private Stream<Event> snapshot(){if(state==null)return Stream.empty();return Stream.concat(Stream.of(Event.of("snapshot.calendar.state.v1",state.anchor().vanillaTickAtStart(),state.cursor())),series.values().stream().map(s->seriesEvent("snapshot.calendar.series.v1",s)));}
}
