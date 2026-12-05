package com.simblocktower.foundation.business;

import com.simblocktower.foundation.calendar.CalendarTimeline;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.TreasuryRecord;
import com.simblocktower.foundation.economy.TreasuryRecord.Coins;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.person.PersonRegistry;
import com.simblocktower.foundation.person.TripCoordinator;
import com.simblocktower.foundation.navigation.RouteNetwork;
import java.util.*;
import java.util.stream.Stream;
import static com.simblocktower.foundation.business.CashTypes.*;

/** Office rent -> local receivable -> one live exclusive lot -> FIFO cashier -> atomic treasury credit.
 * A source remains per lease; terminal lot objects are not retained. No physical item side effect in this class. */
public final class ManagerCash {
    public static final int SERVICE_NORMAL_TICKS=70;
    private record Participants(ReceptionBook.Post cashier,PersonRegistry.Body cashierBody,long cashierEpoch,PersonRegistry.Body managerBody,long managerEpoch){}
    private record Window(long serial,long revision,long started,long epoch,Participants participants){}
    private final JournalEngine journal;private final OfficeBook offices;private final ReceptionBook reception;
    private final TreasuryRecord treasury;private final CalendarTimeline calendar;private final PersonRegistry people;private final TripCoordinator trips;
    private final Map<SourceKey,Source> sources=new HashMap<>();private final NavigableMap<Long,Lot> lots=new TreeMap<>();
    private final Map<PendingKey,PendingPeriod> pendingPeriods=new HashMap<>();
    private final Map<SourceKey,Integer> pendingCounts=new HashMap<>();
    private final Map<SourceKey,Long> bySource=new HashMap<>();private final Map<UUID,Long> byManager=new HashMap<>();
    private final Map<TowerId,NavigableMap<Long,Long>> queues=new HashMap<>();
    private final Map<TowerId,Window> windows=new HashMap<>();private final Map<TowerId,Long> epochs=new HashMap<>();
    private long admittedThrough,queueThrough,normalTicks;
    private ServiceBook services;
    public void installServiceBook(ServiceBook book){journal.checkThread();if(services!=null)throw new IllegalStateException("service book already installed");services=Objects.requireNonNull(book);}
    record Pickup(PersonRegistry.Person manager,UUID anchor){}
    Pickup pickup(SourceKey key){
        var service=services==null?Optional.<ServiceBook.Room>empty():services.room(key.room());
        if(service.isPresent()){
            var r=service.get();if(!r.active()||r.generation()!=key.lease()||!services.managerCurrent(r))throw new IllegalArgumentException("inactive service lease");
            return new Pickup(people.require(r.manager()),r.layout().managerAnchor());
        }
        var o=activeOffice(key);return new Pickup(offices.requireManager(o),o.layout().anchor());
    }
    Transition<Source> planServiceEarn(ServiceBook.Room room,long amount){return planServiceEarn(room,amount,"cash.service.earn.v1");}
    Transition<Source> planHotelEarn(ServiceBook.Room room,long amount){return planServiceEarn(room,amount,"cash.hotel.earn.v1");}
    private Transition<Source> planServiceEarn(ServiceBook.Room room,long amount,String kind){
        journal.requirePlanning();if(amount<=0||!room.active()||!services.managerCurrent(room))throw new IllegalArgumentException("service earning unavailable");
        var next=serviceEarn(room,amount);return Transition.of(next,CashCodec.source(kind,next));
    }
    private Source serviceEarn(ServiceBook.Room room,long amount){
        var key=new SourceKey(room.layout().room(),room.generation());var old=sources.get(key);
        return old==null?new Source(key,room.layout().tower(),1,1,amount,amount,0,0,0,Outcome.NONE):earn(old,amount);
    }
    boolean matchesServiceEarn(Event event,ServiceBook.Room room,long amount){return CashCodec.source(event).equals(serviceEarn(room,amount));}
    private List<Event> deathEvents(UUID manager){var events=new ArrayList<>(offices.managerDeathEvents(manager));if(services!=null)events.addAll(services.managerDeathEvents(manager));return events;}

    public ManagerCash(JournalEngine j,OfficeBook offices,ReceptionBook reception,TreasuryRecord treasury,CalendarTimeline calendar,PersonRegistry people,TripCoordinator trips){
        journal=j;this.offices=offices;this.reception=reception;this.treasury=treasury;this.calendar=calendar;this.people=people;this.trips=trips;
        j.registerModule(new CheckpointModule("manager-cash-v1",Map.of("cash.hotel.earn.v1",this::applyEarn,"cash.service.earn.v1",this::applyEarn,"cash.earn.v1",this::applyEarn,"cash.assign.v1",this::applyAssignment,"cash.phase.v1",this::applyPhase,"cash.close.v1",this::applyClose,"cash.retire.v1",this::applyRetire,"cash.pending.v1",this::installPending,"cash.resolve.v1",this::applyResolution),
                Map.of("snapshot.cash.meta.v1",this::restoreMeta,"snapshot.cash.source.v1",this::restoreSource,"snapshot.cash.lot.v1",this::restoreLot,"snapshot.cash.pending.v1",this::installPending),this::snapshot));
        j.registerTransactionValidator(ManagerCash::validateCredits);
        j.registerTransactionValidator(ManagerCash::validateEarnFrame);
    }
    public Optional<Source> source(SourceKey key){journal.requireHealthy();return Optional.ofNullable(sources.get(key));}
    public Optional<Lot> lot(long serial){journal.requireHealthy();return Optional.ofNullable(lots.get(serial));}
    public Optional<PendingPeriod> pending(PendingKey key){journal.requireHealthy();return Optional.ofNullable(pendingPeriods.get(key));}
    public int pendingPeriods(){journal.requireHealthy();return pendingPeriods.size();}
    private Lot lotBySource(SourceKey key){Long serial=bySource.get(key);return serial==null?null:lots.get(serial);}
    public Optional<Lot> lotForSource(SourceKey key){journal.requireHealthy();return Optional.ofNullable(lotBySource(key));}
    public boolean busyManager(UUID person){journal.requireHealthy();return byManager.containsKey(person);}
    public enum WindowState { MISSING, IN_PROGRESS, ELAPSED }
    /** A service timer is only a readiness hint. planDeposit still validates participants and custody. */
    public WindowState serviceWindow(Lot lot){
        journal.requireHealthy();var w=windows.get(lot.tower());
        if(w==null||w.serial()!=lot.serial()||w.revision()!=lot.revision()||w.epoch()!=epochs.getOrDefault(lot.tower(),0L))return WindowState.MISSING;
        return normalTicks-w.started()>=SERVICE_NORMAL_TICKS?WindowState.ELAPSED:WindowState.IN_PROGRESS;
    }
    public Optional<Lot> nextActiveLot(long after){journal.requireHealthy();if(lots.isEmpty())return Optional.empty();var e=lots.higherEntry(after);return Optional.of((e==null?lots.firstEntry():e).getValue());}
    PersonRegistry.Person carrier(Lot lot){return people.person(lot.manager()).orElse(null);}
    boolean sourceOperating(SourceKey key){
        var service=services==null?Optional.<ServiceBook.Room>empty():services.room(key.room());
        if(service.isPresent()){var r=service.get();return r.active()&&r.generation()==key.lease();}
        var o=offices.office(key.room()).orElseThrow();return o.phase()==OfficeBook.Phase.ACTIVE&&o.keyGeneration()==key.lease();
    }
    public int activeLots(){journal.requireHealthy();return lots.size();}
    public int retainedSources(){journal.requireHealthy();return sources.size();}
    public boolean retired(long serial){journal.requireHealthy();return serial>0&&serial<=admittedThrough&&!lots.containsKey(serial);}
    public Optional<Lot> head(TowerId tower){journal.requireHealthy();var q=queues.get(tower);return q==null||q.isEmpty()?Optional.empty():Optional.of(lots.get(q.firstEntry().getValue()));}
    public long nextPeriod(SourceKey key){journal.requireHealthy();var o=activeOffice(key);var s=sources.get(key);return s==null?OfficeBook.firstEligible(o):s.nextPeriod();}
    public long dueAt(SourceKey key,long period){journal.requireHealthy();return OfficeBook.dueAt(activeOffice(key).terms(),period);}
    /** One reusable agenda series per room; an ended lease cannot create new revenue. */
    public Transition<CalendarTimeline.Series> planDue(UUID room,long generation,ReceptionBook.Qualification qualification,PeriodProof proof){
        journal.requirePlanning();var o=offices.office(room).orElseThrow();String id=OfficeBook.rentSeries(room);
        if(o.phase()!=OfficeBook.Phase.ACTIVE)return calendar.planComplete(id,generation,OptionalLong.empty(),List.of(),"OFFICE_LEASE_ENDED");
        var key=new SourceKey(room,o.keyGeneration());long period=nextPeriod(key);var earned=planPeriod(key,period,qualification,proof);
        return calendar.planComplete(id,generation,OptionalLong.of(OfficeBook.dueAt(o.terms(),Math.addExact(period,1))),earned.events(),null);
    }
    /** Only a currently due, not-yet-handled contract period may earn. Unknown qualification does not silently skip. */
    private Transition<Source> planPeriod(SourceKey key,long period,ReceptionBook.Qualification qualification,PeriodProof proof){
        journal.requirePlanning();var o=activeOffice(key);var old=sources.get(key);long next=old==null?OfficeBook.firstEligible(o):old.nextPeriod();
        if(period!=next||OfficeBook.dueAt(o.terms(),period)!=calendar.state().orElseThrow().cursor())throw new IllegalArgumentException("stale or not current due period");
        long due=OfficeBook.dueAt(o.terms(),period);var status=Objects.requireNonNull(proof.status(o,period,due));
        if(status==RevenueProof.QUALIFIED){
            try{offices.requireManager(o);}catch(IllegalArgumentException|NoSuchElementException ex){status=RevenueProof.NOT_OPERATING;}
            if(status==RevenueProof.QUALIFIED&&!offices.qualified(o.layout(),qualification))status=RevenueProof.UNKNOWN;
        }
        long amount=status==RevenueProof.QUALIFIED?o.terms().rent():0;
        Source s=old==null?new Source(key,o.layout().tower(),1,Math.addExact(period,1),amount,amount,0,0,0,Outcome.NONE):earn(old,amount);
        var events=new ArrayList<Event>();events.add(CashCodec.earned(s,status,due,o.revision()));
        if(status==RevenueProof.UNKNOWN)events.add(CashCodec.pending("cash.pending.v1",new PendingPeriod(new PendingKey(key,period),due,o.terms().rent(),o.holder(),o.revision())));
        return Transition.of(s,events);
    }
    /** Resolve only with evidence about the original due occurrence, never today's block state alone. */
    public Transition<Boolean> planResolvePending(PendingKey key,HistoricalProof proof){
        journal.requirePlanning();var p=pendingPeriods.get(key);if(p==null)return Transition.done(false);
        var status=Objects.requireNonNull(proof.status(p));if(status==RevenueProof.UNKNOWN)throw new IllegalArgumentException("historical qualification unresolved");
        long value=status==RevenueProof.QUALIFIED?p.amount():0;
        // Preflight overflow before commit; reducer derives the exact amount from the pending record.
        resolveEarn(requireSource(key.source()),value);
        return Transition.of(true,Event.of("cash.resolve.v1",key.source().room(),key.source().lease(),key.period(),status));
    }
    private static Source resolveEarn(Source s,long amount){return new Source(s.key(),s.tower(),Math.addExact(s.revision(),1),s.nextPeriod(),Math.addExact(s.earned(),amount),Math.addExact(s.local(),amount),s.deposited(),s.released(),s.lastClosed(),s.lastOutcome());}
    private static Source earn(Source old,long amount){return new Source(old.key(),old.tower(),Math.addExact(old.revision(),1),Math.addExact(old.nextPeriod(),1),Math.addExact(old.earned(),amount),Math.addExact(old.local(),amount),old.deposited(),old.released(),old.lastClosed(),old.lastOutcome());}
    /** 1..999 remains in the same local source. The approved materializer supplies the exact denomination proof. */
    private java.util.function.Predicate<UUID> housingGuard=id->false;
    public void installHousingGuard(java.util.function.Predicate<UUID> guard){journal.checkThread();housingGuard=Objects.requireNonNull(guard);}
    public Transition<Lot> planAssignLot(SourceKey key,long expectedSourceRevision,ReceptionBook.Presence presence){
        journal.requirePlanning();var pickup=pickup(key);var s=requireSource(key);var p=pickup.manager();
        if(housingGuard.test(p.id())||s.revision()!=expectedSourceRevision||bySource.containsKey(key)||byManager.containsKey(p.id())||!offices.at(p,pickup.anchor(),presence))throw new IllegalArgumentException("pickup not available");
        long notes=s.local()/100000,coins=(s.local()%100000)/1000;
        if(notes==0&&coins==0)throw new IllegalArgumentException("only nonspendable rest remains");
        var l=new Lot(Math.addExact(admittedThrough,1),key,s.tower(),p.id(),p.jobGeneration(),new Coins(coins,notes),1,Phase.ASSIGNED,0,null);
        return Transition.of(l,CashCodec.lot("cash.assign.v1",l));
    }
    /** Durable assignment is installed before any materializer may use its serial. */
    public Transition<Lot> planConfirmPickup(long serial,long revision,ReceptionBook.Presence presence,CustodyProof proof){
        var l=expected(serial,revision,Phase.ASSIGNED);var pickup=pickup(l.source());var p=pickup.manager();
        if(!p.id().equals(l.manager())||p.jobGeneration()!=l.jobGeneration()||!offices.at(p,pickup.anchor(),presence))throw new IllegalArgumentException("pickup authority changed");
        requireProof(proof,ProofKind.PICKUP,l,null);return phase(l,Phase.CARRIED,0,null);
    }
    public Transition<Outcome> planCancelAssignment(long serial,long revision,CustodyProof proof){var l=expected(serial,revision,Phase.ASSIGNED);requireProof(proof,ProofKind.NO_TRANSFER,l,null);return Transition.of(Outcome.RETURNED_LOCAL,CashCodec.settlement(l,Outcome.RETURNED_LOCAL));}
    public Transition<Outcome> planAssignmentDeath(long serial,long revision,CellKey position,CustodyProof proof){
        var l=expected(serial,revision,Phase.ASSIGNED);Objects.requireNonNull(position);requireProof(proof,ProofKind.NO_TRANSFER,l,null);requireProof(proof,ProofKind.DEATH,l,position);
        var events=new ArrayList<Event>();events.add(CashCodec.settlement(l,Outcome.RETURNED_LOCAL));events.addAll(deathEvents(l.manager()));return Transition.of(Outcome.RETURNED_LOCAL,events);
    }
    public Transition<Outcome> planResolveLocal(long serial,long revision,CustodyProof proof){var l=expected(serial,revision,Phase.RECONCILIATION);requireProof(proof,ProofKind.RETURN_LOCAL,l,null);return Transition.of(Outcome.RETURNED_LOCAL,CashCodec.settlement(l,Outcome.RETURNED_LOCAL));}
    public Transition<TripCoordinator.Trip> planTravelToQueue(long serial,long revision,Set<RouteNetwork.Mode> modes,int budget){var l=expected(serial,revision,Phase.CARRIED);return travel(l,reception.layout(l.tower()).orElseThrow().queue(),modes,budget);}
    public Transition<TripCoordinator.Trip> planTravelToService(long serial,long revision,Set<RouteNetwork.Mode> modes,int budget){var l=expected(serial,revision,Phase.QUEUED);requireHead(l);return travel(l,reception.layout(l.tower()).orElseThrow().station(ReceptionBook.Role.CASHIER),modes,budget);}
    private Transition<TripCoordinator.Trip> travel(Lot l,UUID node,Set<RouteNetwork.Mode> modes,int budget){var p=people.person(l.manager()).orElseThrow();return trips.planStart(p.id(),p.revision(),node,modes,budget);}
    public Transition<Lot> planQueue(long serial,long revision,ReceptionBook.Qualification qualification,ReceptionBook.Presence presence,CustodyProof proof){
        var l=expected(serial,revision,Phase.CARRIED);var layout=reception.layout(l.tower()).orElseThrow();
        if(!reception.qualified(layout,qualification)||!managerAt(l,layout.queue(),presence))throw new IllegalArgumentException("not at cashier queue");
        requireProof(proof,ProofKind.QUEUE,l,null);return phase(l,Phase.QUEUED,Math.addExact(queueThrough,1),null);
    }
    public Transition<Lot> planStartService(long serial,long revision,ReceptionBook.Qualification qualification,ReceptionBook.Presence presence,CustodyProof proof){
        var l=expected(serial,revision,Phase.QUEUED);requireHead(l);var participants=requireService(l,qualification,presence);requireProof(proof,ProofKind.SERVICE_START,l,null);
        long epoch=epochs.getOrDefault(l.tower(),0L);var next=phase(l,Phase.PROCESSING,l.queueOrder(),null);
        // Service time starts only AFTER durable ACK, and a stale observation cannot restore a window.
        return next.after(()->{if(epochs.getOrDefault(l.tower(),0L)==epoch)windows.put(l.tower(),new Window(serial,next.value().revision(),normalTicks,epoch,participants));});
    }
    /** Driver must call exactly once per eligible normal server Post, never for calendar fast-forward steps. */
    public void normalPost(){journal.checkThread();normalTicks=Math.addExact(normalTicks,1);}
    /** Called when station/body/custody observation is invalidated, even during in-flight append. */
    public void invalidateService(TowerId tower){journal.checkThread();windows.remove(tower);epochs.merge(tower,1L,Math::addExact);}
    public Transition<Lot> planRequeue(long serial,long revision,CustodyProof proof){
        var l=expected(serial,revision,Phase.PROCESSING);requireHead(l);requireProof(proof,ProofKind.NO_TRANSFER,l,null);
        return phase(l,Phase.QUEUED,l.queueOrder(),null).after(()->windows.remove(l.tower()));
    }
    public Transition<Outcome> planDeposit(long serial,long revision,ReceptionBook.Qualification qualification,ReceptionBook.Presence presence,CustodyProof proof){
        var l=expected(serial,revision,Phase.PROCESSING);requireHead(l);var participants=requireService(l,qualification,presence);requireWindow(l,participants);
        // Capacity is validated before the terminal plan. Exclusive custody proof must survive delayed ACK.
        var credit=treasury.planLotCredit(l.serial(),l.tower(),l.amount());requireProof(proof,ProofKind.EXCLUSIVE_DEPOSIT,l,null);
        var events=new ArrayList<>(credit.events());events.add(CashCodec.settlement(l,Outcome.DEPOSITED));
        return Transition.of(Outcome.DEPOSITED,events).after(()->windows.remove(l.tower()));
    }
    public Transition<Lot> planDeath(long serial,long revision,CellKey position,CustodyProof proof){
        var l=expected(serial,revision);if(l.phase()==Phase.ASSIGNED||l.phase()==Phase.DROP_PENDING||l.phase()==Phase.RECONCILIATION)throw new IllegalArgumentException("unresolved drop/custody");
        Objects.requireNonNull(position);requireProof(proof,ProofKind.DEATH,l,position);
        // Proof includes absence of an already consumed deposit escrow. Unknown -> explicit reconciliation instead.
        return dropWithOfficeClosure(l,position);
    }
    public Transition<Lot> planReconcile(long serial,long revision){
        var l=expected(serial,revision);if(l.phase()==Phase.RECONCILIATION)return Transition.done(l);
        return phase(l,Phase.RECONCILIATION,l.queueOrder(),l.deathPosition()).after(()->removeOwnWindow(l));
    }
    public Transition<Lot> planRecoverCarrier(long serial,long revision,CustodyProof proof){
        var l=expected(serial,revision,Phase.RECONCILIATION);if(l.deathPosition()!=null)throw new IllegalArgumentException("confirmed death cannot restore carrier");requireProof(proof,ProofKind.RECOVER_CARRIER,l,null);
        return phase(l,Phase.CARRIED,0,null);
    }
    public Transition<Lot> planRecoverDrop(long serial,long revision,CellKey position,CustodyProof proof){
        var l=expected(serial,revision,Phase.RECONCILIATION);Objects.requireNonNull(position);requireProof(proof,ProofKind.DEATH,l,position);return dropWithOfficeClosure(l,position);
    }
    private Transition<Lot> dropWithOfficeClosure(Lot l,CellKey pos){var next=phase(l,Phase.DROP_PENDING,0,pos);var events=new ArrayList<>(next.events());events.addAll(deathEvents(l.manager()));return Transition.of(next.value(),events).after(()->removeOwnWindow(l));}
    public Transition<Boolean> planDeathWithoutLot(UUID manager,CellKey position,java.util.function.BiPredicate<UUID,CellKey> proof){journal.requirePlanning();Objects.requireNonNull(position);if(byManager.containsKey(manager)||!proof.test(manager,position))throw new IllegalArgumentException("death not established or lot must be handled");var events=deathEvents(manager);return Transition.of(!events.isEmpty(),events);}
    public Transition<Outcome> planReleaseDrop(long serial,long revision,CustodyProof proof){
        var l=expected(serial,revision,Phase.DROP_PENDING);requireProof(proof,ProofKind.DROP_RELEASE,l,l.deathPosition());
        return Transition.of(Outcome.RELEASED_DROP,CashCodec.settlement(l,Outcome.RELEASED_DROP));
    }
    /** A finished lease with no remaining value can forget its source; the Office key generation prevents resurrection. */
    public Transition<Boolean> planRetireSource(SourceKey key,long revision){
        journal.requirePlanning();var s=sources.get(key);if(s==null)return Transition.done(false);
        boolean ended=sourceEnded(key);
        if(!ended||s.revision()!=revision||s.local()!=0||s.outstanding()!=0||bySource.containsKey(key)||pendingCounts.containsKey(key))throw new IllegalArgumentException("source not closed");
        return Transition.of(true,Event.of("cash.retire.v1",key.room(),key.lease(),revision));
    }
    private void requireWindow(Lot l,Participants participants){var w=windows.get(l.tower());if(w==null||w.serial()!=l.serial()||w.revision()!=l.revision()||w.epoch()!=epochs.getOrDefault(l.tower(),0L)||!w.participants().equals(participants)||normalTicks-w.started()<SERVICE_NORMAL_TICKS)throw new IllegalArgumentException("service interval not observed");}
    private Participants requireService(Lot l,ReceptionBook.Qualification q,ReceptionBook.Presence p){
        var layout=reception.layout(l.tower()).orElseThrow();
        if(!reception.staffedAt(l.tower(),ReceptionBook.Role.CASHIER,q,p)||!managerAt(l,layout.station(ReceptionBook.Role.CASHIER),p))throw new IllegalArgumentException("cashier/manager not available");
        var post=reception.post(l.tower(),ReceptionBook.Role.CASHIER).orElseThrow();
        var cashier=people.person(post.person()).orElseThrow();var manager=people.person(l.manager()).orElseThrow();
        return new Participants(post,cashier.body(),people.observationEpoch(cashier.id()),manager.body(),people.observationEpoch(manager.id()));
    }
    private boolean sourceEnded(SourceKey key){
        var service=services==null?Optional.<ServiceBook.Room>empty():services.room(key.room());
        if(service.isPresent()){var r=service.get();return r.generation()>key.lease()||r.generation()==key.lease()&&!r.active();}
        var o=offices.office(key.room()).orElseThrow();return o.keyGeneration()>key.lease()||o.keyGeneration()==key.lease()&&o.terms()==null;
    }
    private boolean validSource(Source s){
        var service=services==null?Optional.<ServiceBook.Room>empty():services.room(s.key().room());
        if(service.isPresent()){var r=service.get();return r.generation()>=s.key().lease()&&r.layout().tower().equals(s.tower());}
        var o=offices.office(s.key().room()).orElseThrow();return o.keyGeneration()>=s.key().lease()&&o.layout().tower().equals(s.tower());
    }
    private boolean managerAt(Lot l,UUID node,ReceptionBook.Presence p){var person=people.person(l.manager()).orElse(null);return person!=null&&offices.at(person,node,p);}
    private void requireHead(Lot l){if(head(l.tower()).map(Lot::serial).orElse(-1L)!=l.serial())throw new IllegalArgumentException("not FIFO head");}
    private static void requireProof(CustodyProof proof,ProofKind kind,Lot l,CellKey pos){if(!proof.proves(new Witness(kind,l,pos)))throw new IllegalArgumentException("custody proof denied: "+kind);}
    private OfficeBook.Office activeOffice(SourceKey key){var o=offices.office(key.room()).orElseThrow();if(o.phase()!=OfficeBook.Phase.ACTIVE||o.keyGeneration()!=key.lease())throw new IllegalArgumentException("inactive or stale lease");return o;}
    private Source requireSource(SourceKey key){return Objects.requireNonNull(sources.get(key),"unknown revenue source");}
    private Lot expected(long serial,long revision,Phase... phases){journal.requirePlanning();var l=lots.get(serial);if(l==null||l.revision()!=revision||phases.length>0&&!List.of(phases).contains(l.phase()))throw new IllegalArgumentException("stale lot or phase");return l;}
    private static Transition<Lot> phase(Lot old,Phase phase,long queue,CellKey pos){var l=new Lot(old.serial(),old.source(),old.tower(),old.manager(),old.jobGeneration(),old.amount(),Math.addExact(old.revision(),1),phase,queue,pos);return Transition.of(l,CashCodec.lot("cash.phase.v1",l));}
    private void removeOwnWindow(Lot l){var w=windows.get(l.tower());if(w!=null&&w.serial()==l.serial())windows.remove(l.tower());}
    private void installPending(Event event){var p=CashCodec.pending(event);var source=requireSource(p.key().source());if(p.key().period()>=source.nextPeriod()||pendingPeriods.putIfAbsent(p.key(),p)!=null)throw new IllegalStateException("invalid pending rent");pendingCounts.merge(p.key().source(),1,Math::addExact);}
    private void applyResolution(Event event){var f=event.fields();var key=new PendingKey(new SourceKey(UUID.fromString(f.get(0)),Long.parseLong(f.get(1))),Long.parseLong(f.get(2)));var p=Objects.requireNonNull(pendingPeriods.get(key));var status=RevenueProof.valueOf(f.get(3));if(status==RevenueProof.UNKNOWN)throw new IllegalStateException("unresolved period");sources.put(key.source(),resolveEarn(requireSource(key.source()),status==RevenueProof.QUALIFIED?p.amount():0));pendingPeriods.remove(key);pendingCounts.compute(key.source(),(k,v)->v==1?null:v-1);}
    private void applyEarn(Event event){var s=CashCodec.source(event);var old=sources.get(s.key());if(old==null){if(s.revision()!=1||s.earned()!=s.local()||s.outstanding()!=0||s.lastClosed()!=0)throw new IllegalStateException("invalid initial source");}else if(s.earned()<old.earned()||!earn(old,s.earned()-old.earned()).equals(s))throw new IllegalStateException("invalid period update");sources.put(s.key(),s);}
    private void applyAssignment(Event event){var l=CashCodec.lot(event);var s=requireSource(l.source());if(l.serial()!=Math.addExact(admittedThrough,1)||l.phase()!=Phase.ASSIGNED||l.revision()!=1||s.outstanding()!=0||!s.tower().equals(l.tower()))throw new IllegalStateException("invalid pickup");long local=Math.subtractExact(s.local(),l.amount().value());if(local<0||local>=1000)throw new IllegalStateException("invalid denomination materialization");sources.put(s.key(),new Source(s.key(),s.tower(),Math.addExact(s.revision(),1),s.nextPeriod(),s.earned(),local,s.deposited(),s.released(),s.lastClosed(),s.lastOutcome()));admittedThrough=l.serial();insertLot(l);}
    private void applyPhase(Event event){var l=CashCodec.lot(event);var old=Objects.requireNonNull(lots.get(l.serial()));validatePhase(old,l);removeQueue(old);if(l.queueOrder()>queueThrough){if(l.queueOrder()!=Math.addExact(queueThrough,1))throw new IllegalStateException("queue order gap");queueThrough=l.queueOrder();}lots.put(l.serial(),l);addQueue(l);}
    private static final Map<Phase,Set<Phase>> TRANSITIONS=Map.of(
            Phase.ASSIGNED,Set.of(Phase.CARRIED,Phase.RECONCILIATION),
            Phase.CARRIED,Set.of(Phase.QUEUED,Phase.DROP_PENDING,Phase.RECONCILIATION),
            Phase.QUEUED,Set.of(Phase.PROCESSING,Phase.DROP_PENDING,Phase.RECONCILIATION),
            Phase.PROCESSING,Set.of(Phase.QUEUED,Phase.DROP_PENDING,Phase.RECONCILIATION),
            Phase.DROP_PENDING,Set.of(Phase.RECONCILIATION),
            Phase.RECONCILIATION,Set.of(Phase.CARRIED,Phase.DROP_PENDING));
    private static void validatePhase(Lot a,Lot b){
        if(!a.source().equals(b.source())||!a.manager().equals(b.manager())||!a.tower().equals(b.tower())||a.jobGeneration()!=b.jobGeneration()||!a.amount().equals(b.amount())||b.revision()!=Math.addExact(a.revision(),1))throw new IllegalStateException("lot identity changed");
        if(!TRANSITIONS.get(a.phase()).contains(b.phase())||b.queueOrder()!=0&&a.queueOrder()!=0&&b.queueOrder()!=a.queueOrder())throw new IllegalStateException("invalid lot phase");
    }
    private void applyClose(Event event){
        var end=CashCodec.settlement(event);var l=end.lot();if(!l.equals(lots.get(l.serial())))throw new IllegalStateException("stale settlement");
        if(!settlementAllowed(l.phase(),end.outcome()))throw new IllegalStateException("wrong settlement");
        var s=requireSource(l.source());long value=l.amount().value();if(s.outstanding()!=value)throw new IllegalStateException("settlement conservation");
        sources.put(s.key(),settledSource(s,l,end.outcome()));removeQueue(l);lots.remove(l.serial());bySource.remove(l.source());byManager.remove(l.manager());
    }
    private static boolean settlementAllowed(Phase phase,Outcome outcome){return switch(outcome){case DEPOSITED->phase==Phase.PROCESSING;case RELEASED_DROP->phase==Phase.DROP_PENDING;case RETURNED_LOCAL->phase==Phase.ASSIGNED||phase==Phase.RECONCILIATION;case NONE->false;};}
    private static Source settledSource(Source s,Lot l,Outcome outcome){
        long value=l.amount().value();
        long local=outcome==Outcome.RETURNED_LOCAL?Math.addExact(s.local(),value):s.local();
        long deposited=outcome==Outcome.DEPOSITED?Math.addExact(s.deposited(),value):s.deposited();
        long released=outcome==Outcome.RELEASED_DROP?Math.addExact(s.released(),value):s.released();
        return new Source(s.key(),s.tower(),Math.addExact(s.revision(),1),s.nextPeriod(),s.earned(),local,deposited,released,l.serial(),outcome);
    }
    private void insertLot(Lot l){if(lots.putIfAbsent(l.serial(),l)!=null||bySource.putIfAbsent(l.source(),l.serial())!=null||byManager.putIfAbsent(l.manager(),l.serial())!=null)throw new IllegalStateException("duplicate cash custody");addQueue(l);}
    private void addQueue(Lot l){if(l.queueOrder()!=0&&queues.computeIfAbsent(l.tower(),t->new TreeMap<>()).putIfAbsent(l.queueOrder(),l.serial())!=null)throw new IllegalStateException("duplicate queue position");}
    private void removeQueue(Lot l){if(l.queueOrder()!=0){var q=queues.get(l.tower());q.remove(l.queueOrder());if(q.isEmpty())queues.remove(l.tower());}}
    private void applyRetire(Event e){var f=e.fields();var key=new SourceKey(UUID.fromString(f.get(0)),Long.parseLong(f.get(1)));var s=requireSource(key);if(s.revision()!=Long.parseLong(f.get(2))||s.local()!=0||s.outstanding()!=0||bySource.containsKey(key)||pendingCounts.containsKey(key))throw new IllegalStateException("unsafe source retirement");sources.remove(key);}
    private void restoreMeta(Event e){admittedThrough=CashCodec.n(e.fields(),0);queueThrough=CashCodec.n(e.fields(),1);if(admittedThrough<0||queueThrough<0)throw new IllegalStateException("cash watermark");}
    private void restoreSource(Event e){var s=CashCodec.source(e);if(sources.putIfAbsent(s.key(),s)!=null)throw new IllegalStateException("duplicate source");}
    private void restoreLot(Event e){var l=CashCodec.lot(e);if(l.serial()>admittedThrough||l.queueOrder()>queueThrough)throw new IllegalStateException("unadmitted lot");insertLot(l);}
    private Stream<Event> snapshot(){return Stream.of(Stream.of(Event.of("snapshot.cash.meta.v1",admittedThrough,queueThrough)),sources.values().stream().map(s->CashCodec.source("snapshot.cash.source.v1",s)),lots.values().stream().map(l->CashCodec.lot("snapshot.cash.lot.v1",l)),pendingPeriods.values().stream().map(p->CashCodec.pending("snapshot.cash.pending.v1",p))).flatMap(s->s);}
    public void validateRestored(){journal.requireHealthy();for(var s:sources.values()){if(!validSource(s))throw new IllegalStateException("orphan source");var l=lotBySource(s.key());if(s.outstanding()!=(l==null?0:l.amount().value())||s.lastClosed()>admittedThrough)throw new IllegalStateException("source conservation mismatch");}for(var l:lots.values())if(!sources.containsKey(l.source())||people.person(l.manager()).isEmpty())throw new IllegalStateException("orphan cash lot");}
    private static void validateEarnFrame(List<Event> frame){
        var earned=frame.stream().filter(e->e.kind().equals("cash.earn.v1")).toList();if(earned.isEmpty()){if(frame.stream().anyMatch(e->e.kind().equals("cash.pending.v1")))throw new IllegalArgumentException("pending period requires due frame");return;}
        if(earned.size()!=1)throw new IllegalArgumentException("one rent occurrence per frame");
        var event=earned.getFirst();var source=CashCodec.source(event);var status=RevenueProof.valueOf(event.fields().get(11));String id=OfficeBook.rentSeries(source.key().room());
        long matched=frame.stream().filter(e->e.kind().equals("calendar.series.v1")&&e.fields().getFirst().equals(id)&&!e.fields().get(2).isEmpty()).count();
        if(matched!=1)throw new IllegalArgumentException("rent and agenda advance must share frame");
        var pending=frame.stream().filter(e->e.kind().equals("cash.pending.v1")).toList();
        if(pending.size()!=(status==RevenueProof.UNKNOWN?1:0))throw new IllegalArgumentException("unresolved period receipt mismatch");
        if(!pending.isEmpty()){var p=CashCodec.pending(pending.getFirst());if(!p.key().source().equals(source.key())||p.key().period()!=source.nextPeriod()-1||p.due()!=CashCodec.n(event.fields(),12)||p.officeRevision()!=CashCodec.n(event.fields(),13))throw new IllegalArgumentException("pending period identity mismatch");}
    }
    private static void validateCredits(List<Event> frame){
        if(frame.stream().noneMatch(e->e.kind().equals("treasury.cash.deposit.v1")||e.kind().equals("cash.close.v1")))return;
        var credits=new HashMap<Long,TreasuryRecord.LotCredit>();var deposits=new HashMap<Long,Lot>();
        for(var e:frame){TreasuryRecord.lotCreditFrom(e).ifPresent(c->{if(credits.putIfAbsent(c.serial(),c)!=null)throw new IllegalArgumentException("duplicate lot credit");});if(e.kind().equals("cash.close.v1")){var s=CashCodec.settlement(e);if(s.outcome()==Outcome.DEPOSITED&&deposits.putIfAbsent(s.lot().serial(),s.lot())!=null)throw new IllegalArgumentException("duplicate deposit");}}
        if(!credits.keySet().equals(deposits.keySet()))throw new IllegalArgumentException("lot settlement and treasury credit must share frame");
        for(var c:credits.values()){var l=deposits.get(c.serial());if(!l.tower().equals(c.tower())||!l.amount().equals(c.amount()))throw new IllegalArgumentException("lot credit mismatch");}
    }
}
