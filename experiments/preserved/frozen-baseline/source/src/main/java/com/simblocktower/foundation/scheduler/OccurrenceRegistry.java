package com.simblocktower.foundation.scheduler;

import com.simblocktower.foundation.journal.Event;
import com.simblocktower.foundation.journal.CheckpointModule;
import com.simblocktower.foundation.journal.Transition;
import com.simblocktower.foundation.journal.JournalEngine;
import java.util.*;
import static com.simblocktower.foundation.core.Ids.text;

/** Idempotence for business periods. Observation/adjustment epoch is NOT part of identity. */
public final class OccurrenceRegistry {
    public record Key(String rule,String owner,String period) {
        public Key {text(rule);text(owner);text(period);}
    }
    public record Applied(Key key,String payload) {
        public Applied {Objects.requireNonNull(key);text(payload);}
    }
    private final JournalEngine journal;
    private final Map<Key,Applied> applied=new HashMap<>();
    public OccurrenceRegistry(JournalEngine journal){
        this.journal=journal;
        journal.registerModule(new CheckpointModule("occurrences", Map.of("occurrence.apply.v1", this::replay),
                Map.of("snapshot.occurrence.v1", this::replay), () -> applied.values().stream().map(a ->
                Event.of("snapshot.occurrence.v1", a.key().rule(), a.key().owner(), a.key().period(), a.payload()))));
    }
    private void replay(Event e){
        var f=e.fields();var value=new Applied(new Key(f.get(0),f.get(1),f.get(2)),f.get(3));
        if(applied.putIfAbsent(value.key(),value)!=null)throw new IllegalStateException("duplicate period");
    }
    /** Domain owner supplies already validated business events in the same journal transaction. */
    public boolean applyOnce(Applied occurrence,List<Event> domainEvents){
        return journal.execute(()->planApplyOnce(occurrence,domainEvents));
    }
    public Transition<Boolean> planApplyOnce(Applied occurrence,List<Event> domainEvents){
        journal.requirePlanning();var old=applied.get(occurrence.key());
        if(old!=null){if(!old.equals(occurrence))throw new IllegalArgumentException("period already applied with different payload");return Transition.done(false);}
        var k=occurrence.key();var events=new ArrayList<>(domainEvents);
        events.add(Event.of("occurrence.apply.v1",k.rule(),k.owner(),k.period(),occurrence.payload()));
        return Transition.of(true,events);
    }
    public boolean contains(Key key){journal.requireHealthy();return applied.containsKey(key);}
}
