package com.simblocktower.foundation.application;
import com.simblocktower.foundation.core.Ids.OperationId;
import com.simblocktower.foundation.journal.*;
import java.util.*;
import static com.simblocktower.foundation.core.Ids.text;
/** Durable outbox; one effect identity per receiver, operation and step. */
public final class EffectOutbox {
    public record Key(OperationId operation,String receiver,String step){public Key{Objects.requireNonNull(operation);text(receiver);text(step);}}
    public record Effect(Key key,String kind,String payload){public Effect{Objects.requireNonNull(key);text(kind);text(payload);}}
    private final JournalEngine journal;
    private final Map<Key,Effect> all=new HashMap<>();
    private final LinkedHashMap<Key,Effect> pending=new LinkedHashMap<>();
    public EffectOutbox(JournalEngine j){journal=j;j.registerModule(new CheckpointModule("effect-outbox",
                Map.of("outbox.queue.v1", this::applyQueue, "outbox.ack.v1", this::applyAck),
                Map.of("snapshot.outbox.done.v1", this::restoreDone, "snapshot.outbox.pending.v1", this::applyQueue),
                () -> java.util.stream.Stream.concat(
                        all.values().stream().filter(e -> !pending.containsKey(e.key())).map(e -> snapshot(e, false)),
                        pending.values().stream().map(e -> snapshot(e, true)))));}
    private static Event snapshot(Effect e, boolean pending) {
        var k = e.key();
        return Event.of(pending ? "snapshot.outbox.pending.v1" : "snapshot.outbox.done.v1",
                k.operation().value(), k.receiver(), k.step(), e.kind(), e.payload());
    }
    private void applyAck(Event e) {
        if (pending.remove(key(e)) == null) throw new IllegalStateException("unknown ack");
    }
    private void restoreDone(Event e) { applyQueue(e); applyAck(e); }
    private static Key key(Event e){var f=e.fields();return new Key(new OperationId(UUID.fromString(f.get(0))),f.get(1),f.get(2));}
    private void applyQueue(Event e){var f=e.fields();var effect=new Effect(key(e),f.get(3),f.get(4));if(all.putIfAbsent(effect.key(),effect)!=null)throw new IllegalStateException("duplicate queue");pending.put(effect.key(),effect);}
    /** Compose in the SAME journal transaction as a domain receipt. Only owner may call. */
    public Optional<Event> prepare(Effect e){journal.requireHealthy();var old=all.get(e.key());if(old!=null){if(!old.equals(e))throw new IllegalArgumentException("effect key reuse");return Optional.empty();}var k=e.key();return Optional.of(Event.of("outbox.queue.v1",k.operation().value(),k.receiver(),k.step(),e.kind(),e.payload()));}
    /** Historical identity lookup, including acknowledged effects. */
    public boolean known(Effect e){journal.requireHealthy();return e.equals(all.get(e.key()));}
    public boolean queue(Effect e){return journal.execute(()->planQueue(e));}
    public Transition<Boolean> planQueue(Effect e){journal.requirePlanning();var event=prepare(e);return event.isPresent()?Transition.of(true,event.get()):Transition.done(false);}
    public List<Effect> pending(int budget){journal.requireHealthy();if(budget<0)throw new IllegalArgumentException();var batch=new ArrayList<Effect>(); var it=pending.values().iterator(); while(batch.size()<budget&&it.hasNext()){batch.add(it.next());it.remove();}for(var e:batch)pending.put(e.key(),e);return List.copyOf(batch);}
    /** Called only after the receiving owner has committed its inbox+effect atomically. */
    public boolean acknowledge(EffectInbox inbox,Key k){return journal.execute(()->planAcknowledge(inbox,k));}
    public Transition<Boolean> planAcknowledge(EffectInbox inbox,Key k){journal.requirePlanning();var effect=pending.get(k);if(effect==null||!inbox.accepted(effect))return Transition.done(false);return Transition.of(true,Event.of("outbox.ack.v1",k.operation().value(),k.receiver(),k.step()));}
}
