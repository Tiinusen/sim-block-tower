package com.simblocktower.foundation.security;

import com.simblocktower.foundation.calendar.CalendarTimeline;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.tower.TowerRegistry;
import java.util.*;
import java.util.stream.Stream;

/** Logical incident deadlines and verified outcomes. No direct world write, detonation, or rescue simulation. */
public final class HazardBook {
    public enum Kind { FIRE, BOMB }
    public enum Phase { ACTIVE, CLEARED_AWAITING_DUE, CONSEQUENCE_PENDING }
    public record Key(TowerId tower,long serial){public Key{Objects.requireNonNull(tower);if(serial<1)throw new IllegalArgumentException("hazard serial");}}
    public record Hazard(Key key,Kind kind,CellKey cell,long deadline,long revision,boolean discovered,Phase phase){
        public Hazard{Objects.requireNonNull(key);Objects.requireNonNull(kind);Objects.requireNonNull(cell);Objects.requireNonNull(phase);if(revision<1||(kind==Kind.FIRE?deadline!=-1:deadline<0)||kind==Kind.FIRE&&phase!=Phase.ACTIVE)throw new IllegalArgumentException("hazard shape");}
    }
    @FunctionalInterface public interface Proof {boolean current(Hazard hazard);}
    /** Observations only. These callbacks must not perform world actions or manufacture receipts. */
    public record Ports(Proof discovery,Proof removal,Proof consequence){public Ports{Objects.requireNonNull(discovery);Objects.requireNonNull(removal);Objects.requireNonNull(consequence);}}
    public record Step(boolean progressed,String reason){}
    private final JournalEngine journal;
    private final CalendarTimeline calendar;
    private final TowerRegistry towers;
    private final Map<TowerId,Long> admitted=new HashMap<>();
    private final Map<Key,Hazard> hazards=new HashMap<>();
    private static final Comparator<Key> KEY_ORDER=Comparator.comparing((Key k)->k.tower().value()).thenComparingLong(Key::serial);
    private final NavigableSet<Key> active=new TreeSet<>(KEY_ORDER);
    private final Map<CellKey,Key> occupied=new HashMap<>();
    private final Map<TowerId,Integer> criticalByTower=new HashMap<>();
    public HazardBook(JournalEngine j,CalendarTimeline calendar,TowerRegistry towers){
        journal=j;this.calendar=calendar;this.towers=towers;
        j.registerModule(new CheckpointModule("security-hazards-v1",Map.of("hazard.open.v1",this::open,"hazard.change.v1",this::change,"hazard.close.v1",this::close),Map.of("snapshot.hazard.serial.v1",this::restoreSerial,"snapshot.hazard.active.v1",this::restoreHazard),this::snapshot));
    }
    public Optional<Hazard> hazard(Key key){journal.requireHealthy();return Optional.ofNullable(hazards.get(key));}
    public int activeCount(){journal.requireHealthy();return active.size();}
    public Optional<Key> nextActive(Key after){journal.requireHealthy();if(active.isEmpty())return Optional.empty();var next=after==null?active.first():active.higher(after);return Optional.of(next==null?active.first():next);}
    /** Resolve at most one lifecycle transition, using current state and existing owner methods. */
    public Transition<Step> planStep(Key key,long observedThrough,Ports ports){
        journal.requirePlanning();var h=hazards.get(key);
        if(h==null||!critical(h))return Transition.done(new Step(false,"ABSENT_OR_CLEARED"));
        if(h.phase()==Phase.CONSEQUENCE_PENDING)return step(planConsequenceComplete(h,ports.consequence()),"CONSEQUENCE_CONFIRMED");
        if(h.kind()==Kind.BOMB&&Math.max(now(),observedThrough)>=h.deadline())return Transition.done(new Step(false,"DEADLINE_DUE"));
        var cleared=planClear(h,ports.removal());if(cleared.value())return step(cleared,"REMOVAL_CONFIRMED");
        return step(planDiscover(h,ports.discovery()),"DISCOVERY_CONFIRMED");
    }
    private static Transition<Step> step(Transition<Boolean> p,String reason){return new Transition<>(p.events(),new Step(p.value(),p.value()?reason:"AWAITING_EVIDENCE"),p.afterInstall());}
    public boolean critical(TowerId tower){journal.requireHealthy();return criticalByTower.containsKey(tower);}
    public boolean critical(){journal.requireHealthy();return !criticalByTower.isEmpty();}
    public static String seriesId(Key k){return "hazard/"+k.tower().value()+"/"+k.serial();}
    private long now(){return calendar.state().orElseThrow().cursor();}
    /** Producer observes actual incident creation, not merely a guard's later discovery. */
    public Transition<Boolean> planOpen(Key key,Kind kind,CellKey cell,long deadline,Proof origin){
        journal.requirePlanning();long last=admitted.getOrDefault(key.tower(),0L);
        if(key.serial()<=last)return Transition.done(false);
        if(key.serial()!=Math.addExact(last,1)||occupied.containsKey(cell)||towers.ownerAt(cell).filter(key.tower()::equals).isEmpty())throw new IllegalArgumentException("incident admission");
        var h=new Hazard(key,kind,cell,deadline,1,false,Phase.ACTIVE);
        if(kind==Kind.BOMB&&deadline<now()||!origin.current(h))throw new IllegalArgumentException("unverified incident origin/deadline");
        var events=new ArrayList<Event>();if(kind==Kind.BOMB)events.addAll(calendar.planSchedule(seriesId(key),deadline).events());events.add(event("hazard.open.v1",h));return Transition.of(true,events);
    }
    private Hazard require(Hazard expected){var old=hazards.get(expected.key());if(!expected.equals(old))throw new IllegalArgumentException("stale hazard");return old;}
    public Transition<Boolean> planDiscover(Hazard expected,Proof observation){
        journal.requirePlanning();var h=require(expected);if(h.phase()!=Phase.ACTIVE||h.discovered()||!observation.current(h))return Transition.done(false);
        return Transition.of(true,event("hazard.change.v1",next(h,true,h.phase())));
    }
    /** Only actual removal/neutralization proof may stop an active incident. Reports do not change deadline. */
    public Transition<Boolean> planClear(Hazard expected,Proof removal){
        journal.requirePlanning();var h=require(expected);
        if(h.phase()!=Phase.ACTIVE||h.kind()==Kind.BOMB&&now()>=h.deadline()||!removal.current(h))return Transition.done(false);
        return h.kind()==Kind.FIRE?Transition.of(true,event("hazard.close.v1",h)):Transition.of(true,event("hazard.change.v1",next(h,h.discovered(),Phase.CLEARED_AWAITING_DUE)));
    }
    /** Calendar processes the original deadline. An expired incident stays pending until the real outcome is proven. */
    public Transition<CalendarTimeline.Series> planDue(Key key,long generation){
        journal.requirePlanning();var h=hazards.get(key);if(h==null||h.kind()!=Kind.BOMB||h.phase()==Phase.CONSEQUENCE_PENDING||now()!=h.deadline())throw new IllegalArgumentException("not due hazard");
        Event effect=h.phase()==Phase.CLEARED_AWAITING_DUE?event("hazard.close.v1",h):event("hazard.change.v1",next(h,h.discovered(),Phase.CONSEQUENCE_PENDING));
        return calendar.planComplete(seriesId(key),generation,OptionalLong.empty(),List.of(effect),null);
    }
    public Transition<Boolean> planConsequenceComplete(Hazard expected,Proof actualOutcome){
        journal.requirePlanning();var h=require(expected);if(h.phase()!=Phase.CONSEQUENCE_PENDING||!actualOutcome.current(h))return Transition.done(false);
        return Transition.of(true,event("hazard.close.v1",h));
    }
    private static Hazard next(Hazard h,boolean discovered,Phase phase){return new Hazard(h.key(),h.kind(),h.cell(),h.deadline(),Math.addExact(h.revision(),1),discovered,phase);}
    private static boolean critical(Hazard h){return h.phase()!=Phase.CLEARED_AWAITING_DUE;}
    private void index(Hazard h){if(critical(h)){active.add(h.key());if(occupied.putIfAbsent(h.cell(),h.key())!=null)throw new IllegalStateException("duplicate hazard cell");criticalByTower.merge(h.key().tower(),1,Math::addExact);}}
    private void unindex(Hazard h){if(critical(h)){active.remove(h.key());occupied.remove(h.cell(),h.key());criticalByTower.compute(h.key().tower(),(k,n)->n==1?null:n-1);}}
    private void open(Event e){var h=decode(e);if(h.key().serial()!=Math.addExact(admitted.getOrDefault(h.key().tower(),0L),1)||h.revision()!=1||h.phase()!=Phase.ACTIVE)throw new IllegalStateException("hazard admission");admitted.put(h.key().tower(),h.key().serial());restoreHazard(e);}
    private void change(Event e){var h=decode(e);var old=hazards.get(h.key());if(old==null||!next(old,h.discovered(),h.phase()).equals(h)||old.phase()!=Phase.ACTIVE)throw new IllegalStateException("invalid hazard transition");unindex(old);hazards.put(h.key(),h);index(h);}
    private void close(Event e){var h=decode(e);if(!hazards.remove(h.key(),h))throw new IllegalStateException("stale hazard closure");unindex(h);}
    private void restoreHazard(Event e){var h=decode(e);if(h.key().serial()>admitted.getOrDefault(h.key().tower(),0L)||hazards.putIfAbsent(h.key(),h)!=null)throw new IllegalStateException("hazard snapshot");index(h);}
    private void restoreSerial(Event e){var f=e.fields();if(admitted.putIfAbsent(new TowerId(UUID.fromString(f.get(0))),Long.parseLong(f.get(1)))!=null)throw new IllegalStateException("duplicate incident serial");}
    public void validateRestored(){journal.requireHealthy();for(var h:hazards.values()){if(towers.ownerAt(h.cell()).filter(h.key().tower()::equals).isEmpty())throw new IllegalStateException("hazard outside tower");if(h.kind()==Kind.BOMB){var s=calendar.series(seriesId(h.key())).orElseThrow();if(h.phase()==Phase.CONSEQUENCE_PENDING?s.due().isPresent():s.due().orElse(-1)!=h.deadline())throw new IllegalStateException("hazard deadline mismatch");}}}
    private static Event event(String k,Hazard h){var c=h.cell();return Event.of(k,h.key().tower().value(),h.key().serial(),h.kind(),c.dimension(),c.x(),c.y(),c.z(),h.deadline(),h.revision(),h.discovered(),h.phase());}
    private static Hazard decode(Event e){var f=e.fields();return new Hazard(new Key(new TowerId(UUID.fromString(f.get(0))),Long.parseLong(f.get(1))),Kind.valueOf(f.get(2)),new CellKey(f.get(3),Integer.parseInt(f.get(4)),Integer.parseInt(f.get(5)),Integer.parseInt(f.get(6))),Long.parseLong(f.get(7)),Long.parseLong(f.get(8)),Boolean.parseBoolean(f.get(9)),Phase.valueOf(f.get(10)));}
    private Stream<Event> snapshot(){return Stream.concat(admitted.entrySet().stream().map(e->Event.of("snapshot.hazard.serial.v1",e.getKey().value(),e.getValue())),hazards.values().stream().map(h->event("snapshot.hazard.active.v1",h)));}
}
