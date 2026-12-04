package com.simblocktower.foundation.lift;

import com.simblocktower.foundation.journal.*;
import java.util.*;
import java.util.stream.Stream;

/** Persistent local availability, separate from transient chunk observations.
 * Recovery requires trusted physical inspection, not elapsed time or automatic recreation. */
public final class LiftHealth {
    public enum Condition { READY, CALL_DISABLED, DOCK_UNSAFE, PLANNED_DISABLED, SHAFT_UNSAFE }
    public record Key(UUID service,UUID station){public Key{Objects.requireNonNull(service);}}
    public record State(Key key,long revision,Condition condition,String reason){
        public State{Objects.requireNonNull(key);Objects.requireNonNull(condition);com.simblocktower.foundation.core.Ids.text(reason);if(revision<0)throw new IllegalArgumentException("health revision");}
    }
    @FunctionalInterface public interface HealthPort {boolean verified(State current,Condition next,String reason);}
    private final JournalEngine journal;
    private final Map<Key,State> entries=new HashMap<>();
    LiftHealth(JournalEngine journal){this.journal=journal;journal.registerModule(new CheckpointModule("lift-health-v1",Map.of("lift.health.v1",this::apply),Map.of("snapshot.lift.health.v1",this::restore),this::snapshot));}
    public State state(UUID service,UUID station){journal.requireHealthy();return lookup(new Key(service,station));}
    private State lookup(Key key){return entries.getOrDefault(key,new State(key,0,Condition.READY,"COMMISSIONED_BASELINE"));}
    boolean shaftReady(UUID service){return state(service,null).condition()==Condition.READY;}
    boolean callReady(UUID service,UUID station){return state(service,station).condition()==Condition.READY;}
    boolean dockReady(UUID service,UUID station){var c=state(service,station).condition();return c==Condition.READY||c==Condition.CALL_DISABLED;}
    Transition<State> planChange(Key key,long expected,Condition condition,String reason,HealthPort port){
        journal.requirePlanning();var old=lookup(key);validateScope(key,condition);
        if(old.revision()!=expected)throw new IllegalArgumentException("stale health revision");
        if(old.condition()==condition&&old.reason().equals(reason))return Transition.done(old);
        if(!port.verified(old,condition,reason))throw new IllegalArgumentException("health transition not verified");
        var next=new State(key,Math.addExact(expected,1),condition,reason);return Transition.of(next,event("lift.health.v1",next));
    }
    private static void validateScope(Key key,Condition c){if(key.station()==null?c!=Condition.READY&&c!=Condition.SHAFT_UNSAFE&&c!=Condition.PLANNED_DISABLED:c==Condition.SHAFT_UNSAFE)throw new IllegalArgumentException("health scope");}
    private void apply(Event e){var next=decode(e);if(next.revision()!=Math.addExact(lookup(next.key()).revision(),1))throw new IllegalStateException("health sequence");validateScope(next.key(),next.condition());entries.put(next.key(),next);}
    private void restore(Event e){var state=decode(e);validateScope(state.key(),state.condition());if(state.revision()<1||entries.putIfAbsent(state.key(),state)!=null)throw new IllegalStateException("health snapshot");}
    void validateRestored(java.util.function.Predicate<Key> known){journal.requireHealthy();for(Key k:entries.keySet())if(!known.test(k))throw new IllegalStateException("unknown health scope");}
    private static Event event(String kind,State s){return Event.of(kind,s.key().service(),s.key().station()==null?"":s.key().station(),s.revision(),s.condition(),s.reason());}
    private static State decode(Event e){var f=e.fields();return new State(new Key(UUID.fromString(f.get(0)),f.get(1).isEmpty()?null:UUID.fromString(f.get(1))),Long.parseLong(f.get(2)),Condition.valueOf(f.get(3)),f.get(4));}
    private Stream<Event> snapshot(){return entries.values().stream().map(s->event("snapshot.lift.health.v1",s));}
}
