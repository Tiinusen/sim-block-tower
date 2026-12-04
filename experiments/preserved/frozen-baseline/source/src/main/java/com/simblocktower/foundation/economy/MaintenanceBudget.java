package com.simblocktower.foundation.economy;

import com.simblocktower.foundation.core.Ids.TowerId;
import com.simblocktower.foundation.journal.*;
import java.util.*;
import java.util.stream.Stream;

/** Separate signed maintenance balance. Reservations are not yet expenditure. */
public final class MaintenanceBudget {
    public record Account(long balance,long reserved,long fundingSerial) {
        public Account { if(reserved<0||fundingSerial<0)throw new IllegalArgumentException("maintenance account"); }
        public long available(){return Math.subtractExact(balance,reserved);}
    }
    private final JournalEngine journal;
    private final Map<TowerId,Account> accounts=new HashMap<>();
    public MaintenanceBudget(JournalEngine journal){
        this.journal=journal;
        journal.registerModule(new CheckpointModule("maintenance-budget-v1",Map.of("maintenance.fund.v1",this::applyFunding,"maintenance.reserve.v1",this::applyReserve,"maintenance.charge.v1",this::applyCharge,"maintenance.release.v1",this::applyRelease),Map.of("snapshot.maintenance.budget.v1",this::restore),this::snapshot));
    }
    public Account account(TowerId tower){journal.requireHealthy();return lookup(tower);}
    private Account lookup(TowerId tower){return accounts.getOrDefault(tower,new Account(0,0,0));}
    /** A stable, contiguous serial from an exclusive server-owned funding producer. */
    public Transition<Boolean> planFund(TowerId tower,long serial,long coins){
        journal.requirePlanning();var old=lookup(tower);
        if(serial<1||coins<1)throw new IllegalArgumentException("funding shape");
        if(serial<=old.fundingSerial())return Transition.done(false);
        if(serial!=Math.addExact(old.fundingSerial(),1))throw new IllegalArgumentException("funding serial gap");
        Math.subtractExact(Math.addExact(old.balance(),Math.multiplyExact(coins,1000)),old.reserved());
        return Transition.of(true,Event.of("maintenance.fund.v1",tower.value(),serial,coins));
    }
    public Transition<Boolean> planReserve(TowerId tower,long cost,boolean credit){
        journal.requirePlanning();var old=lookup(tower);positive(cost);
        if(!credit&&old.available()<cost)return Transition.done(false);
        var next=new Account(old.balance(),Math.addExact(old.reserved(),cost),old.fundingSerial());next.available();
        return Transition.of(true,Event.of("maintenance.reserve.v1",tower.value(),cost,credit));
    }
    public Transition<Boolean> planCharge(TowerId tower,long cost){
        journal.requirePlanning();var old=lookup(tower);positive(cost);
        if(old.reserved()<cost)throw new IllegalStateException("missing reservation");
        Math.subtractExact(old.balance(),cost);
        return Transition.of(true,Event.of("maintenance.charge.v1",tower.value(),cost));
    }
    public Transition<Boolean> planRelease(TowerId tower,long cost){
        journal.requirePlanning();positive(cost);if(lookup(tower).reserved()<cost)throw new IllegalArgumentException("missing reservation");
        return Transition.of(true,Event.of("maintenance.release.v1",tower.value(),cost));
    }
    private void applyRelease(Event e){var t=tower(e);var a=lookup(t);long cost=Long.parseLong(e.fields().get(1));positive(cost);if(a.reserved()<cost)throw new IllegalStateException("unreserved release");put(t,new Account(a.balance(),a.reserved()-cost,a.fundingSerial()));}
    private static void positive(long cost){if(cost<=0)throw new IllegalArgumentException("repair cost");}
    private static Event event(String kind,TowerId tower,Account a){return Event.of(kind,tower.value(),a.balance(),a.reserved(),a.fundingSerial());}
    private static TowerId tower(Event e){return new TowerId(UUID.fromString(e.fields().getFirst()));}
    private static Account decode(Event e){var f=e.fields();return new Account(Long.parseLong(f.get(1)),Long.parseLong(f.get(2)),Long.parseLong(f.get(3)));}
    private void put(TowerId tower,Account a){a.available();accounts.put(tower,a);}
    private void applyFunding(Event e){var t=tower(e);var a=lookup(t);long serial=Long.parseLong(e.fields().get(1)),coins=Long.parseLong(e.fields().get(2));positive(coins);if(serial!=Math.addExact(a.fundingSerial(),1))throw new IllegalStateException("funding sequence");put(t,new Account(Math.addExact(a.balance(),Math.multiplyExact(coins,1000)),a.reserved(),serial));}
    private void applyReserve(Event e){var t=tower(e);var a=lookup(t);long cost=Long.parseLong(e.fields().get(1));positive(cost);boolean credit=Boolean.parseBoolean(e.fields().get(2));if(!credit&&a.available()<cost)throw new IllegalStateException("unfunded reserve");put(t,new Account(a.balance(),Math.addExact(a.reserved(),cost),a.fundingSerial()));}
    private void applyCharge(Event e){var t=tower(e);var a=lookup(t);long cost=Long.parseLong(e.fields().get(1));positive(cost);if(a.reserved()<cost)throw new IllegalStateException("unreserved charge");put(t,new Account(Math.subtractExact(a.balance(),cost),a.reserved()-cost,a.fundingSerial()));}
    private void restore(Event e){if(accounts.containsKey(tower(e)))throw new IllegalStateException("duplicate maintenance account");put(tower(e),decode(e));}
    public void validateReservations(Map<TowerId,Long> expected){journal.requireHealthy();for(var t:accounts.keySet())if(lookup(t).reserved()!=expected.getOrDefault(t,0L))throw new IllegalStateException("maintenance reservation mismatch");for(var e:expected.entrySet())if(lookup(e.getKey()).reserved()!=e.getValue())throw new IllegalStateException("missing maintenance account");}
    private Stream<Event> snapshot(){return accounts.entrySet().stream().map(e->event("snapshot.maintenance.budget.v1",e.getKey(),e.getValue()));}
}
