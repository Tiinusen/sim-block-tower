package com.simblocktower.foundation.application;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.core.Ids.OperationId;
import java.util.*;
/** A receiving owner's durable dedupe, committed with its own domain events. */
public final class EffectInbox {
    private final JournalEngine journal;
    private final Map<EffectOutbox.Key,EffectOutbox.Effect> applied=new HashMap<>();
    public EffectInbox(JournalEngine j){journal=j;j.registerModule(new CheckpointModule("effect-inbox", Map.of("inbox.accept.v1", this::apply),
                Map.of("snapshot.inbox.v1", this::apply), () -> applied.values().stream().map(e ->
                Event.of("snapshot.inbox.v1", e.key().operation().value(), e.key().receiver(), e.key().step(), e.kind(), e.payload()))));}
    private void apply(Event e){var f=e.fields();var k=new EffectOutbox.Key(new OperationId(UUID.fromString(f.get(0))),f.get(1),f.get(2));var v=new EffectOutbox.Effect(k,f.get(3),f.get(4));if(applied.putIfAbsent(k,v)!=null)throw new IllegalStateException("duplicate inbox event");}
    public boolean accept(EffectOutbox.Effect e,List<Event> validatedDomainEvents){
        return journal.execute(()->planAccept(e,validatedDomainEvents));
    }
    public Transition<Boolean> planAccept(EffectOutbox.Effect e,List<Event> validatedDomainEvents){
        journal.requirePlanning();var old=applied.get(e.key());if(old!=null){if(!old.equals(e))throw new IllegalArgumentException("inbox identity reused");return Transition.done(false);}
        var k=e.key();var events=new ArrayList<Event>(validatedDomainEvents);events.add(Event.of("inbox.accept.v1",k.operation().value(),k.receiver(),k.step(),e.kind(),e.payload()));return Transition.of(true,events);
    }
    public boolean accepted(EffectOutbox.Effect effect){journal.requireHealthy();return effect.equals(applied.get(effect.key()));}
    public boolean contains(EffectOutbox.Key key){journal.requireHealthy();return applied.containsKey(key);}
}
