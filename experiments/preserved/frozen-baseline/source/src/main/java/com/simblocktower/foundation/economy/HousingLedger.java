package com.simblocktower.foundation.economy;

import com.simblocktower.foundation.core.Ids.TowerId;
import com.simblocktower.foundation.economy.TreasuryRecord.Coins;
import com.simblocktower.foundation.journal.*;
import java.util.*;
import java.util.stream.Stream;

/** Economic authority for unpaid Condo refunds. One outstanding entry per household, not per departure/payment.
 * The housing process owns the contract/revision that authorizes an adjustment; the frame validator in
 * CondoBook requires an exact reason and matching treasury transfer. No separate spendable balance. */
public final class HousingLedger {
    public record Liability(UUID household,TowerId tower,UUID creditor,long outstanding){
        public Liability{Objects.requireNonNull(household);Objects.requireNonNull(tower);Objects.requireNonNull(creditor);if(outstanding<=0)throw new IllegalArgumentException("positive liability required");}
    }
    public record Adjustment(UUID household,TowerId tower,UUID creditor,long generation,long before,long after){
        public Adjustment{Objects.requireNonNull(household);Objects.requireNonNull(tower);Objects.requireNonNull(creditor);if(generation<1||before<0||after<0||before==after)throw new IllegalArgumentException("liability adjustment");}
        public long delta(){return after-before;}
    }
    private final JournalEngine journal;
    private final TreasuryRecord treasury;
    private final Map<UUID,Liability> unpaid=new HashMap<>();
    private final Map<TowerId,NavigableSet<UUID>> index=new HashMap<>();
    private final NavigableSet<UUID> ordered=new TreeSet<>();
    public HousingLedger(JournalEngine journal,TreasuryRecord treasury){
        this.journal=journal;this.treasury=treasury;
        journal.registerModule(new CheckpointModule("housing-ledger-v1",Map.of("housing.debt.adjust.v1",this::apply),Map.of("snapshot.housing.debt.v1",this::restore),this::snapshot));
        journal.registerTransactionValidator(this::validateFrame);
    }
    public long outstanding(UUID id){journal.requireHealthy();return balance(id);}
    private long balance(UUID id){var l=unpaid.get(id);return l==null?0:l.outstanding();}
    public Optional<Liability> liability(UUID id){journal.requireHealthy();return Optional.ofNullable(unpaid.get(id));}
    /** Only current outstanding accounts are enumerated, with bounded pagination. */
    public List<Liability> debts(TowerId tower,UUID after,int limit){
        journal.requireHealthy();if(limit<1||limit>64)throw new IllegalArgumentException("debt scan budget");var ids=index.get(tower);if(ids==null)return List.of();var view=after==null?ids:ids.tailSet(after,false);return view.stream().limit(limit).map(unpaid::get).toList();
    }
    public Optional<UUID> nextOutstanding(UUID after){journal.requireHealthy();return ordered.isEmpty()?Optional.empty():Optional.ofNullable(after==null?ordered.first():ordered.higher(after)).or(()->Optional.of(ordered.first()));}
    public int outstandingAccounts(){journal.requireHealthy();return unpaid.size();}
    /** Maximum current representable payout, without changing/minting denominations. Marker safety is checked by process. */
    public Coins payable(UUID id){journal.requireHealthy();var l=unpaid.get(id);if(l==null)return new Coins(0,0);var c=treasury.account(l.tower()).orElseThrow().contents();long notes=Math.min(c.notes(),l.outstanding()/100000),coins=Math.min(c.coins(),(l.outstanding()-notes*100000)/1000);return new Coins(coins,notes);}
    public Transition<Adjustment> planAdjust(UUID id,TowerId tower,UUID creditor,long generation,long delta){
        journal.requirePlanning();long before=balance(id);var a=new Adjustment(id,tower,creditor,generation,before,Math.addExact(before,delta));validate(a);return Transition.of(a,event(a));
    }
    private void validate(Adjustment a){
        var old=unpaid.get(a.household());if(balance(a.household())!=a.before())throw new IllegalArgumentException("stale liability balance");
        if(old!=null&&(!old.tower().equals(a.tower())||!old.creditor().equals(a.creditor())))throw new IllegalArgumentException("liability creditor mismatch");
    }
    private void validateFrame(List<Event> events){for(Event e:events)adjustmentFrom(e).ifPresent(this::validate);}
    private void apply(Event e){var a=adjustmentFrom(e).orElseThrow();validate(a);remove(a.household());if(a.after()>0)install(new Liability(a.household(),a.tower(),a.creditor(),a.after()));}
    private void install(Liability l){if(unpaid.putIfAbsent(l.household(),l)!=null)throw new IllegalStateException("duplicate liability");index.computeIfAbsent(l.tower(),t->new TreeSet<>()).add(l.household());ordered.add(l.household());}
    private void remove(UUID id){var old=unpaid.remove(id);if(old==null)return;ordered.remove(id);var ids=index.get(old.tower());ids.remove(id);if(ids.isEmpty())index.remove(old.tower());}
    public static Optional<Adjustment> adjustmentFrom(Event e){if(!e.kind().equals("housing.debt.adjust.v1"))return Optional.empty();var f=e.fields();return Optional.of(new Adjustment(uuid(f,0),new TowerId(uuid(f,1)),uuid(f,2),num(f,3),num(f,4),num(f,5)));}
    private static Event event(Adjustment a){return Event.of("housing.debt.adjust.v1",a.household(),a.tower().value(),a.creditor(),a.generation(),a.before(),a.after());}
    private void restore(Event e){var f=e.fields();install(new Liability(uuid(f,0),new TowerId(uuid(f,1)),uuid(f,2),num(f,3)));}
    private Stream<Event> snapshot(){return unpaid.values().stream().map(l->Event.of("snapshot.housing.debt.v1",l.household(),l.tower().value(),l.creditor(),l.outstanding()));}
    /** Startup-only audit: every unpaid amount has a real creditor/contract identity. */
    public void validateRestored(java.util.function.Predicate<Liability> valid){journal.requireHealthy();for(var l:unpaid.values())if(!valid.test(l))throw new IllegalStateException("orphan liability");}
    private static UUID uuid(List<String> f,int i){return UUID.fromString(f.get(i));}private static long num(List<String> f,int i){return Long.parseLong(f.get(i));}
}
