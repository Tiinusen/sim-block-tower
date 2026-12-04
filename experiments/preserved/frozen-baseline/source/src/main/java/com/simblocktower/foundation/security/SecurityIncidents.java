package com.simblocktower.foundation.security;

import com.simblocktower.foundation.application.*;
import com.simblocktower.foundation.business.TreasuryAccess;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import java.util.*;
import java.util.stream.Stream;

/** Targeted Yellow cases from actual committed withdrawal receipts. No combat or teleport authority. */
public final class SecurityIncidents {
    public record Key(TowerId tower,UUID suspect){public Key{Objects.requireNonNull(tower);Objects.requireNonNull(suspect);}}
    public record Case(Key key,UUID incident,long revision,long amount,long lastAccountRevision,CellKey lastPosition){
        public Case{Objects.requireNonNull(key);Objects.requireNonNull(incident);Objects.requireNonNull(lastPosition);if(revision<1||amount<=0||lastAccountRevision<0)throw new IllegalArgumentException("incident state");}
    }
    private final JournalEngine journal;private final TreasuryAccess treasury;private final EffectOutbox outbox;private final EffectInbox inbox;
    private static final Comparator<Key> ORDER=Comparator.comparing((Key k)->k.tower().value()).thenComparing(Key::suspect);
    private final NavigableMap<Key,Case> cases=new TreeMap<>(ORDER);
    private final Map<TowerId,Integer> counts=new HashMap<>();
    public SecurityIncidents(JournalEngine j,TreasuryAccess treasury,EffectOutbox outbox,EffectInbox inbox){
        journal=j;this.treasury=treasury;this.outbox=outbox;this.inbox=inbox;
        j.registerModule(new CheckpointModule("security-incidents-v1",Map.of("security.yellow.v1",this::apply,"security.resolve.v1",this::resolve),Map.of("snapshot.security.yellow.v1",this::restore),this::snapshot));
    }
    public Optional<Case> active(Key key){journal.requireHealthy();return Optional.ofNullable(cases.get(key));}
    public int activeCount(){journal.requireHealthy();return cases.size();}
    public boolean activeFor(TowerId tower){journal.requireHealthy();return counts.containsKey(tower);}
    public Optional<Key> nextActive(Key after){journal.requireHealthy();if(cases.isEmpty())return Optional.empty();var next=after==null?cases.firstKey():cases.higherKey(after);return Optional.of(next==null?cases.firstKey():next);}
    public Transition<Boolean> planStep(Key key,java.util.function.Predicate<Case> proof){journal.requirePlanning();var c=cases.get(key);return c==null?Transition.done(false):planResolve(c,proof);}
    /** Trusted proof of resolved pursuit/custody outcome, not a payment or debt waiver. */
    public Transition<Boolean> planResolve(Case expected,java.util.function.Predicate<Case> proof){
        journal.requirePlanning();if(!expected.equals(cases.get(expected.key()))||!proof.test(expected))return Transition.done(false);
        return Transition.of(true,event("security.resolve.v1",expected));
    }
    private void resolve(Event e){var c=decode(e);if(!cases.remove(c.key(),c))throw new IllegalStateException("stale incident resolution");counts.compute(c.key().tower(),(k,n)->n==1?null:n-1);}
    /** Receive only an exact, real, committed theft; incident update and inbox receipt share the frame. */
    public Transition<Boolean> planReceive(EffectOutbox.Effect effect){
        journal.requirePlanning();var t=treasury.transfer(effect.key().operation().value()).orElseThrow(()->new IllegalArgumentException("no committed withdrawal"));
        if(!t.theft()||!TreasuryAccess.alarm(t).equals(effect)||!outbox.known(effect))throw new IllegalArgumentException("untrusted theft notification");
        if(inbox.accepted(effect))return Transition.done(false);
        var next=merge(t);return inbox.planAccept(effect,List.of(event("security.yellow.v1",next)));
    }
    /** Acknowledge only after the receiver's durable commit. */
    public Transition<Boolean> planAcknowledge(EffectOutbox.Effect effect){journal.requirePlanning();if(!effect.key().receiver().equals("security")||!effect.kind().equals("TREASURY_THEFT")||!outbox.known(effect)||!inbox.accepted(effect))return Transition.done(false);return outbox.planAcknowledge(inbox,effect.key());}
    private Case merge(TreasuryAccess.Transfer t){
        var r=t.request();var key=new Key(r.tower(),r.player());var old=cases.get(key);
        if(old==null)return new Case(key,r.id(),1,t.amount().value(),r.accountRevision(),r.lastPosition());
        boolean newer=r.accountRevision()>old.lastAccountRevision();
        return new Case(key,old.incident(),Math.addExact(old.revision(),1),Math.addExact(old.amount(),t.amount().value()),Math.max(old.lastAccountRevision(),r.accountRevision()),newer?r.lastPosition():old.lastPosition());
    }
    private void apply(Event e){var c=decode(e);var old=cases.get(c.key());if(old==null?c.revision()!=1:!old.incident().equals(c.incident())||c.revision()!=Math.addExact(old.revision(),1)||c.amount()<=old.amount()||c.lastAccountRevision()<old.lastAccountRevision())throw new IllegalStateException("incident transition");cases.put(c.key(),c);if(old==null)counts.merge(c.key().tower(),1,Math::addExact);}
    private void restore(Event e){var c=decode(e);if(cases.putIfAbsent(c.key(),c)!=null)throw new IllegalStateException("duplicate incident");counts.merge(c.key().tower(),1,Math::addExact);}
    private static Event event(String kind,Case c){var p=c.lastPosition();return Event.of(kind,c.key().tower().value(),c.key().suspect(),c.incident(),c.revision(),c.amount(),c.lastAccountRevision(),p.dimension(),p.x(),p.y(),p.z());}
    private static Case decode(Event e){var f=e.fields();return new Case(new Key(new TowerId(UUID.fromString(f.get(0))),UUID.fromString(f.get(1))),UUID.fromString(f.get(2)),Long.parseLong(f.get(3)),Long.parseLong(f.get(4)),Long.parseLong(f.get(5)),new CellKey(f.get(6),Integer.parseInt(f.get(7)),Integer.parseInt(f.get(8)),Integer.parseInt(f.get(9))));}
    private Stream<Event> snapshot(){return cases.values().stream().map(c->event("snapshot.security.yellow.v1",c));}
}
