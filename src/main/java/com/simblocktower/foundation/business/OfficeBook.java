package com.simblocktower.foundation.business;

import com.simblocktower.foundation.calendar.CalendarTimeline;
import com.simblocktower.foundation.construction.BuildPlanRegistry;
import com.simblocktower.foundation.core.Ids.TowerId;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork;
import com.simblocktower.foundation.navigation.RoutePlanner;
import com.simblocktower.foundation.person.*;
import com.simblocktower.foundation.tower.TowerRegistry;
import java.util.*;
import java.util.stream.Stream;

/** Office lease and single key custody. No automatic lease at reception and no income on key transfer. */
public final class OfficeBook {
    public enum Phase { AVAILABLE, LOANED, MOVING_IN, ACTIVE, RETURN_PENDING, KEY_RECOVERY_PENDING, DISABLED }
    public record Layout(UUID room,TowerId tower,UUID section,UUID anchor) {public Layout{Objects.requireNonNull(room);Objects.requireNonNull(tower);Objects.requireNonNull(section);Objects.requireNonNull(anchor);}}
    public record Terms(long rent,long firstDue,long interval,String profile){public Terms{if(rent<=0||firstDue<0||interval<1)throw new IllegalArgumentException("terms");com.simblocktower.foundation.core.Ids.text(profile);}}
    public record Office(Layout layout,Phase phase,long revision,long keyGeneration,UUID holder,Terms terms,long jobGeneration,long activeSince){
        public Office{Objects.requireNonNull(layout);Objects.requireNonNull(phase);if(revision<0||keyGeneration<0||jobGeneration<0||activeSince< -1)throw new IllegalArgumentException("office record");}
    }
    public enum Transfer { CHECKOUT, HANDOVER, RETURN, RECOVERY }
    /** Must represent exclusive key custody at the controlled adapter boundary, not a client claim. */
    @FunctionalInterface public interface KeyProof {boolean exclusive(Transfer transfer,Office office,UUID actor,UUID recipient);}
    /** Server-side negotiated outcome for these exact terms and this applicant, including actual waiting eligibility. */
    @FunctionalInterface public interface AcceptanceProof {boolean accepts(Office office,PersonRegistry.Person applicant,Terms terms);}
    /** Exact native slot endpoint; a null endpoint is the existing office register, not
     * a second key inventory. Player bindings use generation 0, NPC bindings their actual body generation. */
    public record KeySlot(UUID entity,long bodyGeneration,int slot){
        public KeySlot{Objects.requireNonNull(entity);if(bodyGeneration<0||slot<0||slot>255)throw new IllegalArgumentException("key slot");}
    }
    public record KeyAction(UUID room,long revision,long generation,Transfer transfer,UUID actor,UUID recipient,Terms terms,KeySlot from,KeySlot to){
        public KeyAction{Objects.requireNonNull(room);Objects.requireNonNull(transfer);Objects.requireNonNull(actor);if(revision<0||generation<1)throw new IllegalArgumentException("key action revision/generation");
            boolean valid=switch(transfer){
                case CHECKOUT -> checkoutShape(actor,recipient,terms,from,to);
                case HANDOVER -> handoverShape(actor,recipient,terms,from,to);
                case RETURN,RECOVERY -> from!=null&&to==null&&recipient==null&&terms==null;
            };if(!valid)throw new IllegalArgumentException("key action endpoints");}
        private static boolean checkoutShape(UUID actor,UUID recipient,Terms terms,KeySlot from,KeySlot to){return from==null&&to!=null&&actor.equals(recipient)&&terms==null;}
        private static boolean handoverShape(UUID actor,UUID recipient,Terms terms,KeySlot from,KeySlot to){return from!=null&&to!=null&&recipient!=null&&!actor.equals(recipient)&&terms!=null&&!from.equals(to);}
    }
    public enum KeyObservation { BEFORE, AFTER, NO_EFFECT }
    /** Trusted server boundary: exact native source, destination and single key observation.
     * NO_EFFECT must prove the original state, not just missing destination. No side effects in planning. */
    @FunctionalInterface public interface KeyActionProof {boolean current(KeyAction action,KeyObservation observation);}
    private final Map<UUID,KeyAction> keyActions=new HashMap<>();
    private record PhysicalSlot(UUID entity,int slot){}
    private final Map<PhysicalSlot,UUID> pendingKeySlots=new HashMap<>();
    private final Map<UUID,UUID> pendingKeyApplicants=new HashMap<>();
    private static List<PhysicalSlot> physicalSlots(KeyAction a){var result=new ArrayList<PhysicalSlot>(2);if(a.from()!=null)result.add(new PhysicalSlot(a.from().entity(),a.from().slot()));if(a.to()!=null)result.add(new PhysicalSlot(a.to().entity(),a.to().slot()));return result;}
    private void requireFreeKeyEndpoints(KeyAction a){
        var slots=physicalSlots(a);if(new HashSet<>(slots).size()!=slots.size()||slots.stream().anyMatch(pendingKeySlots::containsKey)||a.transfer()==Transfer.HANDOVER&&pendingKeyApplicants.containsKey(a.recipient()))throw new IllegalArgumentException("physical slot or applicant already reserved");
    }
    private void indexKeyAction(KeyAction a){requireFreeKeyEndpoints(a);if(keyActions.putIfAbsent(a.room(),a)!=null)throw new IllegalStateException("duplicate key action");physicalSlots(a).forEach(s->pendingKeySlots.put(s,a.room()));if(a.transfer()==Transfer.HANDOVER)pendingKeyApplicants.put(a.recipient(),a.room());}
    private void unindexKeyAction(KeyAction a){if(!keyActions.remove(a.room(),a))throw new IllegalStateException("unknown key action end");for(var slot:physicalSlots(a))if(!pendingKeySlots.remove(slot,a.room()))throw new IllegalStateException("key slot index mismatch");if(a.transfer()==Transfer.HANDOVER&&!pendingKeyApplicants.remove(a.recipient(),a.room()))throw new IllegalStateException("key applicant index mismatch");}
    private boolean applicantKeyAvailable(UUID applicant,UUID room){var pending=pendingKeyApplicants.get(applicant);return pending==null||pending.equals(room);}
    private boolean preparedKeys;private KeyAction keyScope;
    /** Explicit composition only. Unfinished actions remain fenced even on legacy reopen. */
    public void enablePreparedKeyActions(){journal.checkThread();if(preparedKeys)throw new IllegalStateException("key protocol already enabled");preparedKeys=true;}
    public Optional<KeyAction> keyAction(UUID room){journal.requireHealthy();return Optional.ofNullable(keyActions.get(room));}
    /** Necessary post-ACK pre-effect witness. Adapter also owns the immediate native slot
     * mutation fence and exact readback; this is not permission to move unobserved items. */
    public boolean keyActionReady(KeyAction a,ReceptionBook.Qualification q,ReceptionBook.Presence presence,AcceptanceProof acceptance,KeyActionProof before){return keyActionCurrent(a,q,presence,acceptance,before,KeyObservation.BEFORE);}
    /** Read-only preflight for an already executed native action; it never replays the effect. */
    public boolean keyActionCanComplete(KeyAction a,ReceptionBook.Qualification q,ReceptionBook.Presence presence,AcceptanceProof acceptance,KeyActionProof after){return keyActionCurrent(a,q,presence,acceptance,after,KeyObservation.AFTER);}
    private boolean keyActionCurrent(KeyAction a,ReceptionBook.Qualification q,ReceptionBook.Presence presence,AcceptanceProof acceptance,KeyActionProof proof,KeyObservation stage){journal.requireHealthy();if(!a.equals(keyActions.get(a.room())))return false;var o=offices.get(a.room());
        try{validateKeyEndpoints(o,a);checkKeyDomain(o,a,q,presence,acceptance,keyWitness(a,proof,stage));return true;}catch(IllegalArgumentException ex){return false;}
    }
    private void checkKeyDomain(Office o,KeyAction a,ReceptionBook.Qualification q,ReceptionBook.Presence presence,AcceptanceProof acceptance,KeyProof key){
        var actor=new TowerRegistry.Actor(a.actor(),false);
        switch(a.transfer()){
            case CHECKOUT -> checkCheckout(o,actor,q,presence,key);
            case HANDOVER -> checkAccept(o,a.generation(),actor,a.recipient(),a.terms(),q,presence,acceptance,key);
            case RETURN -> checkReturn(o,a.generation(),a.actor(),key,presence);
            case RECOVERY -> checkRecovery(o,a.generation(),actor,key);
        }
    }
    private static KeyProof keyWitness(KeyAction a,KeyActionProof proof,KeyObservation stage){return (k,o,from,to)->k==a.transfer()&&o.layout().room().equals(a.room())&&a.actor().equals(from)&&Objects.equals(a.recipient(),to)&&proof.current(a,stage);}
    private boolean keyFenced(UUID room){return preparedKeys||keyActions.containsKey(room);}
    private void requireKeyPath(UUID room,Transfer transfer){if(keyFenced(room)&&(keyScope==null||!keyScope.room().equals(room)||keyScope.transfer()!=transfer))throw new IllegalArgumentException("prepared key action required");}
    /** Prepare only, after validating normal domain admission and the exact physical BEFORE witness.
     * The caller may perform the physical effect only after the durable result. */
    public Transition<KeyAction> planPrepareKeyAction(KeyAction action,ReceptionBook.Qualification q,ReceptionBook.Presence presence,AcceptanceProof acceptance,KeyActionProof proof){
        journal.requirePlanning();Objects.requireNonNull(action);var prior=keyActions.get(action.room());
        if(prior!=null){if(!prior.equals(action))throw new IllegalArgumentException("another key action pending");return Transition.done(prior);}
        var o=expected(action.room(),action.revision());validateKeyEndpoints(o,action);requireFreeKeyEndpoints(action);
        checkKeyDomain(o,action,q,presence,acceptance,keyWitness(action,proof,KeyObservation.BEFORE));
        return Transition.of(action,keyEvent("office.key.prepare.v1",action));
    }
    /** The normal key transition and exact intent retirement share one committed frame.
     * A stale revision/actor/body/terms or uncertain effect leaves the original action pending. */
    public Transition<Office> planCompleteKeyAction(KeyAction action,ReceptionBook.Qualification q,ReceptionBook.Presence presence,AcceptanceProof acceptance,KeyActionProof proof){
        journal.requirePlanning();if(!action.equals(keyActions.get(action.room())))throw new IllegalArgumentException("unknown key action");
        validateKeyEndpoints(expected(action.room(),action.revision()),action);
        var planned=planKeyDomain(action,q,presence,acceptance,proof,KeyObservation.AFTER);
        var events=new ArrayList<>(planned.events());events.add(keyEvent("office.key.complete.v1",action));return new Transition<>(events,planned.value(),planned.afterInstall());
    }
    /** A cancellation is not a rollback of a physical effect. It needs an explicit proof that
     * the originally prepared physical effect never happened, even if the room changed meanwhile. */
    public Transition<Boolean> planCancelKeyAction(KeyAction action,KeyActionProof proof){
        journal.requirePlanning();if(!action.equals(keyActions.get(action.room()))||!proof.current(action,KeyObservation.NO_EFFECT))throw new IllegalArgumentException("key effect unresolved");return Transition.of(true,keyEvent("office.key.cancel.v1",action));
    }
    private Transition<Office> planKeyDomain(KeyAction a,ReceptionBook.Qualification q,ReceptionBook.Presence presence,AcceptanceProof acceptance,KeyActionProof proof,KeyObservation stage){
        if(keyScope!=null)throw new IllegalStateException("nested key action");keyScope=a;
        try{var actor=new TowerRegistry.Actor(a.actor(),false);KeyProof key=keyWitness(a,proof,stage);
            return switch(a.transfer()){
                case CHECKOUT -> planCheckout(a.room(),a.revision(),actor,q,presence,key);
                case HANDOVER -> planAcceptCurrent(a.room(),a.revision(),a.generation(),actor,a.recipient(),a.terms(),q,presence,acceptance,key);
                case RETURN -> planReturn(a.room(),a.revision(),a.generation(),a.actor(),key,presence);
                case RECOVERY -> planRecoverKey(a.room(),a.revision(),a.generation(),actor,key);
            };
        }finally{keyScope=null;}
    }
    private static void validateKeyShape(Office o,KeyAction a){
        if(o.revision()!=a.revision()||!o.layout().room().equals(a.room())||a.generation()!=(a.transfer()==Transfer.CHECKOUT?Math.addExact(o.keyGeneration(),1):o.keyGeneration()))throw new IllegalArgumentException("stale key action");
        boolean phase=switch(a.transfer()){case CHECKOUT->o.phase()==Phase.AVAILABLE;case HANDOVER->o.phase()==Phase.LOANED&&a.actor().equals(o.holder());case RETURN->(o.phase()==Phase.LOANED||o.phase()==Phase.RETURN_PENDING)&&a.actor().equals(o.holder());case RECOVERY->o.phase()==Phase.KEY_RECOVERY_PENDING;};
        if(!phase)throw new IllegalArgumentException("key phase changed");
    }
    private void validateKeyEndpoints(Office o,KeyAction a){
        validateKeyShape(o,a);
        switch(a.transfer()){
            case CHECKOUT -> requirePlayerSlot(a.to(),a.actor());
            case HANDOVER -> {requirePlayerSlot(a.from(),a.actor());requireBodySlot(a.to(),a.recipient());}
            case RETURN -> {if(o.terms()==null)requirePlayerSlot(a.from(),a.actor());else requireBodySlot(a.from(),a.actor());}
            case RECOVERY -> requirePlayerSlot(a.from(),a.actor());
        }
    }
    private static void requirePlayerSlot(KeySlot slot,UUID player){if(slot.bodyGeneration()!=0||!slot.entity().equals(player))throw new IllegalArgumentException("foreign player slot");}
    private void requireBodySlot(KeySlot slot,UUID person){var p=people.require(person);requireLogicalBodySlot(slot,p);var b=p.body();if(!people.authorizes(person,b.entity(),b.generation()))throw new IllegalArgumentException("unconfirmed key body slot");}
    private final JournalEngine journal;private final TowerRegistry towers;private final BuildPlanRegistry builds;private final RouteNetwork routes;
    private final PersonRegistry people;private final TripCoordinator trips;private final CalendarTimeline calendar;private final ReceptionBook reception;
    private final Map<UUID,Office> offices=new HashMap<>();private final Map<UUID,UUID> managerRoom=new HashMap<>();
    private final Set<UUID> sections=new HashSet<>();
    private final NavigableSet<UUID> activeRooms=new TreeSet<>(),pendingRooms=new TreeSet<>();
    private java.util.function.Predicate<UUID> otherActivity=id->false,admission=id->true;
    private UUID travelScope;
    public void installActivityGuard(java.util.function.Predicate<UUID> guard){journal.checkThread();otherActivity=Objects.requireNonNull(guard);}
    public void installAdmissionGuard(java.util.function.Predicate<UUID> guard){journal.checkThread();admission=Objects.requireNonNull(guard);}
    private static boolean pending(Office o){return o.terms()!=null&&(o.phase()==Phase.MOVING_IN||o.phase()==Phase.RETURN_PENDING);}
    public boolean moving(UUID person){journal.requireHealthy();var room=managerRoom.get(person);return room!=null&&pendingRooms.contains(room);}
    public boolean permitsTrip(UUID person){return !moving(person)||person.equals(travelScope)||otherActivity.test(person);}
    public int pendingCount(){journal.requireHealthy();return pendingRooms.size();}
    public Optional<UUID> nextPending(UUID after){journal.requireHealthy();return pendingRooms.isEmpty()?Optional.empty():Optional.ofNullable(after==null?pendingRooms.first():pendingRooms.higher(after)).or(()->Optional.of(pendingRooms.first()));}
    public OfficeBook(JournalEngine j,TowerRegistry towers,BuildPlanRegistry builds,RouteNetwork routes,PersonRegistry people,TripCoordinator trips,CalendarTimeline calendar,ReceptionBook reception){
        journal=j;this.towers=towers;this.builds=builds;this.routes=routes;this.people=people;this.trips=trips;this.calendar=calendar;this.reception=reception;
        j.registerModule(new CheckpointModule("office-book-v1",Map.of("office.create.v1",this::restore,"office.update.v1",this::apply,"office.key.prepare.v1",this::applyPrepare,"office.key.complete.v1",this::applyKeyEnd,"office.key.cancel.v1",this::applyKeyEnd),Map.of("snapshot.office.v1",this::restore,"snapshot.office.key.v1",this::restoreKey),this::snapshot));
        j.registerTransactionValidator(this::validateKeyFrame);
    }
    private java.util.function.BiPredicate<UUID,UUID> otherRoomOwner=(r,s)->false;
    public void installOtherRoomGuard(java.util.function.BiPredicate<UUID,UUID> guard){journal.checkThread();otherRoomOwner=Objects.requireNonNull(guard);}
    public boolean ownsSection(UUID section){journal.requireHealthy();return sections.contains(section);}
    public Optional<Office> office(UUID id){journal.requireHealthy();return Optional.ofNullable(offices.get(id));}
    /** Derived index, rebuilt by the same reducers on replay/checkpoint. No historical-room scan. */
    public int activeCount(){journal.requireHealthy();return activeRooms.size();}
    public Optional<CashTypes.SourceKey> nextActive(UUID after){
        journal.requireHealthy();if(activeRooms.isEmpty())return Optional.empty();
        UUID room=after==null?activeRooms.first():activeRooms.higher(after);
        if(room==null)room=activeRooms.first();
        return Optional.of(new CashTypes.SourceKey(room,offices.get(room).keyGeneration()));
    }
    private java.util.function.BiPredicate<UUID,UUID> commissionGuard=(r,s)->true;
    public void installCommissionGuard(java.util.function.BiPredicate<UUID,UUID> guard){journal.checkThread();commissionGuard=Objects.requireNonNull(guard);}
    public Transition<Office> planRegister(Layout layout,ReceptionBook.Qualification proof){
        journal.requirePlanning();if(!commissionGuard.test(layout.room(),layout.section()))throw new IllegalArgumentException("commission coordinator required");var old=offices.get(layout.room());if(old!=null){if(!old.layout().equals(layout))throw new IllegalArgumentException("room ID reuse");return Transition.done(old);}
        if(sections.contains(layout.section())||otherRoomOwner.test(layout.room(),layout.section())||!qualified(layout,proof))throw new IllegalArgumentException("unqualified or occupied room section");
        var o=new Office(layout,Phase.AVAILABLE,0,0,null,null,0,-1);return Transition.of(o,event("office.create.v1",o));
    }
    public Transition<Office> planCheckout(UUID room,long revision,TowerRegistry.Actor actor,ReceptionBook.Qualification proof,ReceptionBook.Presence presence,KeyProof keys){
        var o=expected(room,revision);requireKeyPath(room,Transfer.CHECKOUT);checkCheckout(o,actor,proof,presence,keys);
        return update(o,Phase.LOANED,Math.addExact(o.keyGeneration(),1),actor.player(),null,0,-1);
    }
    private void checkCheckout(Office o,TowerRegistry.Actor actor,ReceptionBook.Qualification proof,ReceptionBook.Presence presence,KeyProof keys){
        member(actor,o);requirePhase(o,Phase.AVAILABLE);
        if(!qualified(o.layout(),proof)||!reception.staffedAt(o.layout().tower(),ReceptionBook.Role.RENTAL,proof,presence)||!keys.exclusive(Transfer.CHECKOUT,o,actor.player(),actor.player()))throw new IllegalArgumentException("key checkout not verified");
    }
    public Transition<Office> planAccept(UUID room,long revision,long keyGeneration,TowerRegistry.Actor actor,UUID applicant,Terms terms,ReceptionBook.Qualification proof,AcceptanceProof acceptance,KeyProof keys){
        // Old trusted fixture entry point cannot establish distinct physical customer/staff presence.
        return planAcceptCurrent(room,revision,keyGeneration,actor,applicant,terms,proof,(p,n)->false,acceptance,keys);
    }
    private Transition<Office> planAcceptCurrent(UUID room,long revision,long keyGeneration,TowerRegistry.Actor actor,UUID applicant,Terms terms,ReceptionBook.Qualification proof,ReceptionBook.Presence presence,AcceptanceProof acceptance,KeyProof keys){
        var o=expected(room,revision);requireKeyPath(room,Transfer.HANDOVER);var p=checkAccept(o,keyGeneration,actor,applicant,terms,proof,presence,acceptance,keys);
        var job=new PersonRegistry.Job(PersonRegistry.Employment.TOWER,o.layout().tower(),"MANAGER");
        var employment=people.planEmployment(applicant,p.revision(),job);
        var change=update(o,Phase.MOVING_IN,keyGeneration,applicant,terms,employment.value().jobGeneration(),-1);
        var events=new ArrayList<>(employment.events());events.addAll(change.events());return Transition.of(change.value(),events);
    }
    private PersonRegistry.Person checkAccept(Office o,long keyGeneration,TowerRegistry.Actor actor,UUID applicant,Terms terms,ReceptionBook.Qualification proof,ReceptionBook.Presence presence,AcceptanceProof acceptance,KeyProof keys){
        member(actor,o);requirePhase(o,Phase.LOANED);Objects.requireNonNull(terms);
        if(o.keyGeneration()!=keyGeneration||!actor.player().equals(o.holder())||managerRoom.containsKey(applicant)||!applicantKeyAvailable(applicant,o.layout().room())||!admission.test(applicant)||!qualified(o.layout(),proof))throw new IllegalArgumentException("stale or unavailable lease");
        var p=people.person(applicant).orElseThrow();if(!acceptance.accepts(o,p,terms))throw new IllegalArgumentException("applicant did not accept exact terms");var layout=reception.layout(o.layout().tower()).orElseThrow();
        if(layout.distinctRentalApplicant()&&(!reception.staffedAt(o.layout().tower(),ReceptionBook.Role.RENTAL,proof,presence)||!at(p,layout.rentalHandover(),presence)))throw new IllegalArgumentException("distinct customer and rental staff presence required");
        if(!p.anchor().equals(layout.rentalHandover())||trips.trip(applicant).isPresent()||!completionCurrent(p,()->keys.exclusive(Transfer.HANDOVER,o,actor.player(),applicant)))throw new IllegalArgumentException("applicant handover not verified");
        var job=new PersonRegistry.Job(PersonRegistry.Employment.TOWER,o.layout().tower(),"MANAGER");
        if(p.job().type()!=PersonRegistry.Employment.UNEMPLOYED&&!p.job().equals(job))throw new IllegalArgumentException("applicant has other employment");return p;
    }
    public Transition<Office> planActivate(UUID room,long revision,ReceptionBook.Qualification qualification,ReceptionBook.Presence presence){
        var o=expected(room,revision);requirePhase(o,Phase.MOVING_IN);var p=requireManager(o);
        if(otherActivity.test(p.id())||!at(p,o.layout().anchor(),presence)||!qualified(o.layout(),qualification))throw new IllegalArgumentException("manager arrival/room not qualified");
        return activate(o);
    }
    private Transition<Office> activate(Office o){
        UUID room=o.layout().room();
        long now=calendar.state().orElseThrow().cursor();var active=update(o,Phase.ACTIVE,o.keyGeneration(),o.holder(),o.terms(),o.jobGeneration(),now);
        long due=dueAt(active.value().terms(),firstEligible(active.value()));String id=rentSeries(room);var old=calendar.series(id);
        var wake=old.isEmpty()?calendar.planSchedule(id,due):calendar.planReplan(id,old.get().generation(),due,"NEW_OFFICE_LEASE");
        var events=new ArrayList<>(active.events());events.addAll(wake.events());return Transition.of(active.value(),events);
    }
    public static String rentSeries(UUID room){return "office-rent:"+room;}
    static long dueAt(Terms t,long period){if(period<0)throw new IllegalArgumentException("period");return Math.addExact(t.firstDue(),Math.multiplyExact(period,t.interval()));}
    static long firstEligible(Office o){var t=o.terms();long diff=Math.max(0,o.activeSince()-t.firstDue());return diff/t.interval()+(diff%t.interval()==0?0:1);}
    /** Shared TripCoordinator, not an alternate movement system. */
    public Transition<TripCoordinator.Trip> planMoveIn(UUID room,long revision,Set<RouteNetwork.Mode> modes,int budget){var o=expected(room,revision);requirePhase(o,Phase.MOVING_IN);var p=requireManager(o);return travel(p,o.layout().anchor(),modes,budget);}
    public Transition<TripCoordinator.Trip> planReturnTrip(UUID room,long revision,Set<RouteNetwork.Mode> modes,int budget){var o=expected(room,revision);requirePhase(o,Phase.RETURN_PENDING);if(o.terms()==null)throw new IllegalArgumentException("player key return uses physical adapter");var p=people.person(o.holder()).orElseThrow();return travel(p,reception.layout(o.layout().tower()).orElseThrow().returns(),modes,budget);}
    /** Called only in an authenticated death/custody operation; key remains held until a real return/recovery. */
    List<Event> managerDeathEvents(UUID manager){journal.requirePlanning();var room=managerRoom.get(manager);if(room==null)return List.of();var o=offices.get(room);if(o.phase()==Phase.KEY_RECOVERY_PENDING)return List.of();return update(o,Phase.KEY_RECOVERY_PENDING,o.keyGeneration(),o.holder(),o.terms(),o.jobGeneration(),o.activeSince()).events();}
    public Transition<Office> planDisable(UUID room,long revision,TowerRegistry.Actor actor){
        var o=expected(room,revision);member(actor,o);
        if(o.phase()==Phase.DISABLED||o.phase()==Phase.RETURN_PENDING||o.phase()==Phase.KEY_RECOVERY_PENDING)return Transition.done(o);
        if(o.phase()==Phase.AVAILABLE)return update(o,Phase.DISABLED,o.keyGeneration(),null,null,0,-1);
        return update(o,Phase.RETURN_PENDING,o.keyGeneration(),o.holder(),o.terms(),o.jobGeneration(),o.activeSince());
    }
    public Transition<Office> planReturn(UUID room,long revision,long keyGeneration,UUID holder,KeyProof proof,ReceptionBook.Presence presence){
        var o=expected(room,revision);requireKeyPath(room,Transfer.RETURN);checkReturn(o,keyGeneration,holder,proof,presence);return returned(o);
    }
    private void checkReturn(Office o,long keyGeneration,UUID holder,KeyProof proof,ReceptionBook.Presence presence){
        if(o.phase()!=Phase.LOANED&&o.phase()!=Phase.RETURN_PENDING||o.keyGeneration()!=keyGeneration||!Objects.equals(o.holder(),holder))throw new IllegalArgumentException("stale key return");
        if(o.terms()!=null){var p=people.person(holder).orElseThrow();var node=reception.layout(o.layout().tower()).orElseThrow().returns();if(otherActivity.test(p.id())||!at(p,node,presence))throw new IllegalArgumentException("holder not at return station");}
        if(o.terms()==null?!proof.exclusive(Transfer.RETURN,o,holder,null):!completionCurrent(people.require(holder),()->proof.exclusive(Transfer.RETURN,o,holder,null)))throw new IllegalArgumentException("key return not verified");
    }
    private Transition<Office> returned(Office o){return update(o,o.phase()==Phase.LOANED?Phase.AVAILABLE:Phase.DISABLED,o.keyGeneration(),null,null,0,-1);}
    private Transition<TripCoordinator.Trip> travel(PersonRegistry.Person p,UUID target,Set<RouteNetwork.Mode> modes,int budget){
        if(otherActivity.test(p.id())||!currentBody(p))throw new IllegalArgumentException("office traveller busy or unverified");
        travelScope=p.id();try{return trips.planStart(p.id(),p.revision(),target,modes,budget);}finally{travelScope=null;}
    }
    private boolean canTravel(UUID person){travelScope=person;try{return trips.canStart(person);}finally{travelScope=null;}}
    public record Step(boolean progressed,String reason){}
    /** Only already accepted NPC leases. Player-held keys and death recovery are explicit commands. */
    public Transition<Step> planLifecycle(UUID room,ReceptionBook.Qualification q,ReceptionBook.Presence presence,KeyProof key,Set<RouteNetwork.Mode> modes,int budget){
        journal.requirePlanning();var o=offices.get(room);if(o==null||!pending(o))return waiting("NO_NPC_LEASE_WORK");
        var p=people.require(o.holder());if(otherActivity.test(p.id())||!currentBody(p)||trips.trip(p.id()).isPresent())return waiting("MANAGER_BUSY_OR_UNVERIFIED");
        if(o.phase()==Phase.MOVING_IN)return moveStep(o,p,q,presence,modes,budget);
        var target=reception.layout(o.layout().tower()).orElseThrow().returns();
        if(!at(p,target,presence))return routeStep(p,target,modes,budget);
        if(keyFenced(room))return waiting("PREPARED_KEY_RETURN_REQUIRED");
        if(!completionCurrent(p,()->key.exclusive(Transfer.RETURN,o,p.id(),null)))return waiting("OFFICE_KEY_RETURN_UNVERIFIED");
        return progressed(returned(o),"OFFICE_KEY_RETURNED");
    }
    private Transition<Step> moveStep(Office o,PersonRegistry.Person p,ReceptionBook.Qualification q,ReceptionBook.Presence presence,Set<RouteNetwork.Mode> modes,int budget){
        if(!managerCurrent(o,p)||!qualified(o.layout(),q))return waiting("OFFICE_MANAGER_OR_ROOM_UNQUALIFIED");
        return at(p,o.layout().anchor(),presence)?progressed(activate(o),"OFFICE_ACTIVATED"):routeStep(p,o.layout().anchor(),modes,budget);
    }
    private Transition<Step> routeStep(PersonRegistry.Person p,UUID target,Set<RouteNetwork.Mode> modes,int budget){
        if(p.anchor().equals(target)||!canTravel(p.id()))return waiting("OFFICE_TRAVEL_OR_PRESENCE_PENDING");
        try{return progressed(travel(p,target,modes,budget),"OFFICE_TRIP_STARTED");}catch(TripCoordinator.NoRoute|RoutePlanner.BudgetExceeded ex){return waiting("OFFICE_ROUTE_UNAVAILABLE");}
    }
    private static Transition<Step> waiting(String reason){return Transition.done(new Step(false,reason));}
    private static <T> Transition<Step> progressed(Transition<T> t,String reason){return new Transition<>(t.events(),new Step(true,reason),t.afterInstall());}
    /** A death is not an arrival. Recovery needs a real recovered key; replacement/reissue is a separate protocol. */
    public Transition<Office> planRecoverKey(UUID room,long revision,long generation,TowerRegistry.Actor actor,KeyProof proof){
        var o=expected(room,revision);requireKeyPath(room,Transfer.RECOVERY);checkRecovery(o,generation,actor,proof);
        return update(o,Phase.DISABLED,o.keyGeneration(),null,null,0,-1);
    }
    private void checkRecovery(Office o,long generation,TowerRegistry.Actor actor,KeyProof proof){member(actor,o);requirePhase(o,Phase.KEY_RECOVERY_PENDING);
        if(o.keyGeneration()!=generation||!proof.exclusive(Transfer.RECOVERY,o,actor.player(),null))throw new IllegalArgumentException("key recovery unverified");
    }
    public Transition<Office> planEnable(UUID room,long revision,TowerRegistry.Actor actor,ReceptionBook.Qualification proof){var o=expected(room,revision);member(actor,o);requirePhase(o,Phase.DISABLED);if(!qualified(o.layout(),proof))throw new IllegalArgumentException("room not qualified");return update(o,Phase.AVAILABLE,o.keyGeneration(),null,null,0,-1);}
    public PersonRegistry.Person requireManager(Office o){
        var p=people.person(o.holder()).orElseThrow();
        if(!managerCurrent(o,p))throw new IllegalArgumentException("manager no longer authorized");return p;
    }
    private static boolean managerCurrent(Office o,PersonRegistry.Person p){var job=p.job();return p.jobGeneration()==o.jobGeneration()&&job.type()==PersonRegistry.Employment.TOWER&&o.layout().tower().equals(job.tower())&&job.role().equals("MANAGER");}
    boolean currentBody(PersonRegistry.Person p){var b=p.body();return b.state()==PersonRegistry.BodyState.NONE||people.authorizes(p.id(),b.entity(),b.generation());}
    private boolean completionCurrent(PersonRegistry.Person p,java.util.function.BooleanSupplier proof){long epoch=people.observationEpoch(p.id());return currentBody(p)&&proof.getAsBoolean()&&epoch==people.observationEpoch(p.id())&&currentBody(p);}
    public boolean at(PersonRegistry.Person p,UUID node,ReceptionBook.Presence proof){return p.anchor().equals(node)&&trips.trip(p.id()).isEmpty()&&completionCurrent(p,()->proof.current(p,node));}
    public boolean qualified(Layout l,ReceptionBook.Qualification proof){var s=validateLayout(l);return RoomCommissioning.qualified(builds,s,proof);}
    private BuildPlanRegistry.Section validateLayout(Layout l){var s=builds.section(l.section()).orElseThrow();if(s.kind()!=BuildPlanRegistry.Kind.ROOM||!s.tower().equals(l.tower())||!routes.node(l.anchor()).orElseThrow().tower().equals(l.tower()))throw new IllegalArgumentException("wrong room section/anchor");return s;}
    private Office expected(UUID id,long rev){journal.requirePlanning();var o=offices.get(id);if(o==null||o.revision()!=rev)throw new IllegalArgumentException("stale office revision");return o;}
    private void member(TowerRegistry.Actor actor,Office o){if(towers.membership(actor.player()).filter(m->m.tower().equals(o.layout().tower())).isEmpty())throw new IllegalArgumentException("tower member required");}
    private static void requirePhase(Office o,Phase phase){if(o.phase()!=phase)throw new IllegalArgumentException("wrong office phase");}
    private Transition<Office> update(Office o,Phase phase,long key,UUID holder,Terms terms,long job,long since){var next=new Office(o.layout(),phase,Math.addExact(o.revision(),1),key,holder,terms,job,since);return Transition.of(next,event("office.update.v1",next));}
    private void restore(Event e){var o=decode(e);validateShape(o);if(offices.putIfAbsent(o.layout().room(),o)!=null||!sections.add(o.layout().section()))throw new IllegalStateException("duplicate office");index(o);}
    private void apply(Event e){var o=decode(e);validateShape(o);var old=offices.get(o.layout().room());if(old==null||!old.layout().equals(o.layout())||o.revision()!=old.revision()+1||o.keyGeneration()<old.keyGeneration()||o.keyGeneration()-old.keyGeneration()>1)throw new IllegalStateException("office revision");if(old.terms()!=null)managerRoom.remove(old.holder(),o.layout().room());activeRooms.remove(o.layout().room());pendingRooms.remove(o.layout().room());index(o);offices.put(o.layout().room(),o);}
    private void index(Office o){if(pending(o))pendingRooms.add(o.layout().room());if(o.phase()==Phase.ACTIVE)activeRooms.add(o.layout().room());if(o.terms()!=null&&managerRoom.putIfAbsent(o.holder(),o.layout().room())!=null)throw new IllegalStateException("duplicate manager lease");}
    private static void validateShape(Office o){
        boolean key=o.phase()!=Phase.AVAILABLE&&o.phase()!=Phase.DISABLED;
        if(key!=(o.holder()!=null)||o.terms()!=null&&(!key||o.jobGeneration()<1)||o.phase()==Phase.ACTIVE&&o.activeSince()<0||o.phase()==Phase.MOVING_IN&&o.activeSince()!=-1)throw new IllegalStateException("invalid office shape");
        if((o.phase()==Phase.ACTIVE||o.phase()==Phase.MOVING_IN||o.phase()==Phase.KEY_RECOVERY_PENDING)&&o.terms()==null||o.phase()==Phase.LOANED&&o.terms()!=null)throw new IllegalStateException("invalid contract shape");
    }
    public void validateRestored(){journal.requireHealthy();for(var o:offices.values()){validateLayout(o.layout());if(o.terms()!=null&&people.person(o.holder()).isEmpty())throw new IllegalStateException("missing office holder");if(o.phase()==Phase.ACTIVE&&calendar.series(rentSeries(o.layout().room())).filter(s->s.due().isPresent()).isEmpty())throw new IllegalStateException("active office missing agenda");}}
    private static Event event(String kind,Office o){var l=o.layout();var t=o.terms();return Event.of(kind,l.room(),l.tower().value(),l.section(),l.anchor(),o.phase(),o.revision(),o.keyGeneration(),o.holder()==null?"":o.holder(),t==null?0:t.rent(),t==null?0:t.firstDue(),t==null?0:t.interval(),t==null?"":t.profile(),o.jobGeneration(),o.activeSince());}
    private static Office decode(Event e){var f=e.fields();var layout=new Layout(uuid(f,0),new TowerId(uuid(f,1)),uuid(f,2),uuid(f,3));return new Office(layout,Phase.valueOf(f.get(4)),num(f,5),num(f,6),f.get(7).isEmpty()?null:uuid(f,7),f.get(11).isEmpty()?null:new Terms(num(f,8),num(f,9),num(f,10),f.get(11)),num(f,12),num(f,13));}
    private static long num(List<String> f,int i){return Long.parseLong(f.get(i));}private static UUID uuid(List<String> f,int i){return UUID.fromString(f.get(i));}
    private static Event keyEvent(String kind,KeyAction a){var t=a.terms();return Event.of(kind,a.room(),a.revision(),a.generation(),a.transfer(),a.actor(),a.recipient()==null?"":a.recipient(),t==null?0:t.rent(),t==null?0:t.firstDue(),t==null?0:t.interval(),t==null?"":t.profile(),slotText(a.from()),slotText(a.to()));}
    private static String slotText(KeySlot s){return s==null?"":s.entity()+":"+s.bodyGeneration()+":"+s.slot();}
    private static KeySlot slot(String s){if(s.isEmpty())return null;var f=s.split(":",-1);if(f.length!=3)throw new IllegalArgumentException("key slot shape");return new KeySlot(UUID.fromString(f[0]),Long.parseLong(f[1]),Integer.parseInt(f[2]));}
    private static KeyAction decodeKey(Event e){var f=e.fields();if(f.size()!=12)throw new IllegalArgumentException("key action shape");return new KeyAction(uuid(f,0),num(f,1),num(f,2),Transfer.valueOf(f.get(3)),uuid(f,4),f.get(5).isEmpty()?null:uuid(f,5),f.get(9).isEmpty()?null:new Terms(num(f,6),num(f,7),num(f,8),f.get(9)),slot(f.get(10)),slot(f.get(11)));}
    private void applyPrepare(Event e){var a=decodeKey(e);validateKeyShape(Objects.requireNonNull(offices.get(a.room())),a);indexKeyAction(a);}
    private void restoreKey(Event e){var a=decodeKey(e);var o=Objects.requireNonNull(offices.get(a.room()));if(a.revision()>o.revision()||a.generation()>Math.addExact(o.keyGeneration(),1))throw new IllegalStateException("invalid restored key action");indexKeyAction(a);}
    private void applyKeyEnd(Event e){unindexKeyAction(decodeKey(e));}
    /** Replay checks the same atomic linkage, independently of runtime proof ports. */
    private void validateKeyFrame(List<Event> frame){
        journal.requireFrameValidation();var controls=frame.stream().filter(e->e.kind().startsWith("office.key.")).toList();if(controls.size()>1)throw new IllegalArgumentException("multiple key actions in one frame");
        Event control=controls.isEmpty()?null:controls.getFirst();KeyAction a=control==null?null:decodeKey(control);
        if(control!=null)validateKeyControl(frame,control,a);
        for(var e:frame)if(e.kind().equals("office.update.v1")){
            var next=decode(e);var pending=keyActions.get(next.layout().room());var old=offices.get(next.layout().room());
            if(pending!=null&&old!=null&&(old.keyGeneration()!=next.keyGeneration()||!Objects.equals(old.holder(),next.holder())||!Objects.equals(old.terms(),next.terms()))&&(control==null||!control.kind().equals("office.key.complete.v1")||!pending.equals(a)))throw new IllegalArgumentException("key change bypasses pending action");
        }
    }
    private void validateKeyControl(List<Event> frame,Event control,KeyAction a){
        var o=Objects.requireNonNull(offices.get(a.room()));var pending=keyActions.get(a.room());
        switch(control.kind()){
            case "office.key.prepare.v1" -> {if(frame.size()!=1||pending!=null)throw new IllegalArgumentException("prepare frame");validateFrameKeyEndpoints(o,a);requireFreeKeyEndpoints(a);}
            case "office.key.cancel.v1" -> {if(frame.size()!=1||!a.equals(pending))throw new IllegalArgumentException("cancel frame");}
            case "office.key.complete.v1" -> {if(!a.equals(pending)||!frame.getLast().equals(control))throw new IllegalArgumentException("complete frame");validateFrameKeyEndpoints(o,a);var updates=frame.stream().filter(e->e.kind().equals("office.update.v1")).toList();if(updates.size()!=1||!matchesKeyResult(o,a,decode(updates.getFirst())))throw new IllegalArgumentException("completion without original office transition");validateKeyEmployment(frame,o,a,decode(updates.getFirst()));}
            default -> throw new IllegalArgumentException("unknown key control");
        }
    }
    private void validateFrameKeyEndpoints(Office o,KeyAction a){
        validateKeyShape(o,a);
        switch(a.transfer()){
            case CHECKOUT -> requirePlayerSlot(a.to(),a.actor());
            case HANDOVER -> {requirePlayerSlot(a.from(),a.actor());requireLogicalBodySlot(a.to(),people.forFrameValidation(a.recipient()));}
            case RETURN -> {if(o.terms()==null)requirePlayerSlot(a.from(),a.actor());else requireLogicalBodySlot(a.from(),people.forFrameValidation(a.actor()));}
            case RECOVERY -> requirePlayerSlot(a.from(),a.actor());
        }
    }
    private static void requireLogicalBodySlot(KeySlot slot,PersonRegistry.Person p){var b=p.body();if(b.state()!=PersonRegistry.BodyState.ACTIVE||b.generation()!=slot.bodyGeneration()||!slot.entity().equals(b.entity()))throw new IllegalArgumentException("wrong logical key body slot");}
    private void validateKeyEmployment(List<Event> frame,Office o,KeyAction a,Office next){
        var updates=frame.stream().filter(e->e.kind().equals("person.update.v1")).toList();
        if(frame.size()!=2+updates.size())throw new IllegalArgumentException("unexpected key completion events");
        if(a.transfer()!=Transfer.HANDOVER){if(!updates.isEmpty())throw new IllegalArgumentException("key completion employment");return;}
        var job=new PersonRegistry.Job(PersonRegistry.Employment.TOWER,o.layout().tower(),"MANAGER");
        if(!people.matchesEmploymentFrame(a.recipient(),job,next.jobGeneration(),updates))throw new IllegalArgumentException("handover employment mismatch");
    }
    private static boolean matchesKeyResult(Office o,KeyAction a,Office next){
        Phase phase=switch(a.transfer()){case CHECKOUT->Phase.LOANED;case HANDOVER->Phase.MOVING_IN;case RETURN->o.phase()==Phase.LOANED?Phase.AVAILABLE:Phase.DISABLED;case RECOVERY->Phase.DISABLED;};
        UUID holder=switch(a.transfer()){case CHECKOUT->a.actor();case HANDOVER->a.recipient();case RETURN,RECOVERY->null;};
        long job=a.transfer()==Transfer.HANDOVER?next.jobGeneration():0;
        return next.equals(new Office(o.layout(),phase,Math.addExact(o.revision(),1),a.generation(),holder,a.terms(),job,-1));
    }
    private Stream<Event> snapshot(){return Stream.concat(offices.values().stream().map(o->event("snapshot.office.v1",o)),keyActions.values().stream().map(a->keyEvent("snapshot.office.key.v1",a)));}
}
