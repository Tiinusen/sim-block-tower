package com.simblocktower.foundation.business;

import com.simblocktower.foundation.construction.BuildPlanRegistry;
import com.simblocktower.foundation.core.Ids.TowerId;
import com.simblocktower.foundation.economy.TreasuryRecord;
import com.simblocktower.foundation.economy.HousingLedger;
import com.simblocktower.foundation.economy.TreasuryRecord.Coins;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork;
import com.simblocktower.foundation.navigation.RoutePlanner;
import com.simblocktower.foundation.person.*;
import com.simblocktower.foundation.tower.TowerRegistry;
import java.util.*;
import java.util.stream.Stream;

/** Household identity, one current home, explicit old-key return and durable refund liability.
 * Proofs are trusted server boundaries, not permission to mutate inventories while planning. */
public final class CondoBook {
    public enum Phase { HOMELESS, MOVING_IN, ACTIVE, LEAVING }
    public enum RoomState { AVAILABLE, RESERVED, OCCUPIED, RETURN_PENDING, DISABLED }
    public enum Action { BUY, MOVE, ACTIVATE, DISABLE, LEAVE, RETURN, PAY_DEBT }
    public enum KeyAction { ISSUE, EXCHANGE, RETURN }
    public record Layout(UUID room,TowerId tower,UUID section,UUID anchor,UUID exit){
        public Layout{Objects.requireNonNull(room);Objects.requireNonNull(tower);Objects.requireNonNull(section);Objects.requireNonNull(anchor);Objects.requireNonNull(exit);if(anchor.equals(exit))throw new IllegalArgumentException("condo layout");}
    }
    /** Room generation is key identity; no key from a previous generation is valid for a new buyer. */
    public record Unit(Layout layout,long generation,boolean disabled){
        public Unit{Objects.requireNonNull(layout);if(generation<0)throw new IllegalArgumentException("key generation");}
    }
    public record Household(UUID id,TowerId tower,List<UUID> members,UUID holder,long revision,Phase phase,UUID home,UUID returning,long price,String profile){
        public Household{
            Objects.requireNonNull(id);Objects.requireNonNull(tower);Objects.requireNonNull(holder);Objects.requireNonNull(phase);Objects.requireNonNull(profile);
            members=List.copyOf(members);
            if(members.isEmpty()||members.size()>16||new HashSet<>(members).size()!=members.size()||!members.contains(holder)||revision<0||price<0)throw new IllegalArgumentException("household shape");
            validateAddress(phase,home,returning,price,profile);
        }
    }
    private static void validateAddress(Phase phase,UUID home,UUID returning,long price,String profile){
        boolean hasHome=home!=null;
        if(hasHome!=(phase==Phase.MOVING_IN||phase==Phase.ACTIVE)||hasHome!=(price>0)||hasHome==profile.isBlank())throw new IllegalArgumentException("household address shape");
        if((phase==Phase.LEAVING&&returning==null)||(phase==Phase.HOMELESS&&returning!=null)||(phase==Phase.ACTIVE&&returning!=null)||(hasHome&&home.equals(returning)))throw new IllegalArgumentException("household return shape");
    }
    public record Offer(UUID room,long keyGeneration,long price,String profile){
        public Offer{Objects.requireNonNull(room);com.simblocktower.foundation.core.Ids.text(profile);if(keyGeneration<0||price<=0)throw new IllegalArgumentException("offer");}
    }
    @FunctionalInterface public interface KeyProof {boolean exclusive(KeyAction action,Household household,Unit previous,Unit next);}
    @FunctionalInterface public interface MoneyProof {boolean exclusive(Household household,TreasuryAccess.Marker marker,TreasuryRecord.HousingSettlement settlement);}
    private record Change(UUID id,long revision,Action action,UUID target,long generation,long amount,String profile){}
    private final JournalEngine journal;
    private final TowerRegistry towers;
    private final BuildPlanRegistry builds;
    private final RouteNetwork routes;
    private final PersonRegistry people;
    private final TripCoordinator trips;
    private final ReceptionBook reception;
    private final TreasuryRecord treasury;
    private final TreasuryAccess access;
    private final Map<UUID,Unit> units=new HashMap<>();
    private final Set<UUID> sections=new HashSet<>();
    private final Map<UUID,Household> households=new HashMap<>();
    private final NavigableSet<UUID> moving=new TreeSet<>();
    private java.util.function.Predicate<UUID> otherActivity=id->false;
    private UUID travelScope;
    private final Map<UUID,UUID> personHouse=new HashMap<>(),roomHouse=new HashMap<>();
    private final HousingLedger ledger;
    private java.util.function.BiPredicate<UUID,UUID> otherRoom=(r,s)->false;
    public CondoBook(JournalEngine j,TowerRegistry towers,BuildPlanRegistry builds,RouteNetwork routes,PersonRegistry people,TripCoordinator trips,ReceptionBook reception,TreasuryRecord treasury,TreasuryAccess access,HousingLedger ledger){
        this.journal=j;this.towers=towers;this.builds=builds;this.routes=routes;this.people=people;this.trips=trips;this.reception=reception;this.treasury=treasury;this.access=access;this.ledger=ledger;
        j.registerModule(new CheckpointModule("condo-book-v1",Map.of("condo.unit.v1",this::restoreUnit,"condo.house.v1",this::restoreHouse,"condo.change.v1",this::applyChange,"condo.enable.v1",this::applyEnable),Map.of("snapshot.condo.unit.v1",this::restoreUnit,"snapshot.condo.house.v1",this::restoreHouse),this::snapshot));
        j.registerTransactionValidator(this::validateFrame);
    }
    public void installOtherRoomGuard(java.util.function.BiPredicate<UUID,UUID> guard){journal.checkThread();otherRoom=Objects.requireNonNull(guard);}
    public Optional<Unit> unit(UUID room){journal.requireHealthy();return Optional.ofNullable(units.get(room));}
    public boolean ownsSection(UUID section){journal.requireHealthy();return sections.contains(section);}
    public Optional<Household> household(UUID id){journal.requireHealthy();return Optional.ofNullable(households.get(id));}
    public Optional<Household> forPerson(UUID person){journal.requireHealthy();return Optional.ofNullable(personHouse.get(person)).map(households::get);}
    public void installActivityGuard(java.util.function.Predicate<UUID> guard){journal.checkThread();otherActivity=Objects.requireNonNull(guard);}
    public boolean moving(UUID person){return forPerson(person).map(CondoBook::pendingMove).orElse(false);}
    private static boolean pendingMove(Household h){return h.phase()==Phase.MOVING_IN||h.phase()==Phase.LEAVING;}
    public int activeCount(){journal.requireHealthy();return moving.size();}
    public Optional<UUID> nextActive(UUID after){journal.requireHealthy();return moving.isEmpty()?Optional.empty():Optional.ofNullable(after==null?moving.first():moving.higher(after)).or(()->Optional.of(moving.first()));}
    /** Existing work may finish; do not start an unrelated trip during an otherwise free move. */
    public boolean permitsTrip(UUID person){return !moving(person)||person.equals(travelScope)||otherActivity.test(person);}
    public boolean obligated(UUID person){return forPerson(person).isPresent();}
    public Optional<UUID> homeAnchor(UUID person){return forPerson(person).filter(h->h.phase()==Phase.ACTIVE).map(h->requireUnit(h.home()).layout().anchor());}
    public RoomState state(UUID room){journal.requireHealthy();return stateOf(room);}
    private RoomState stateOf(UUID room){var u=requireUnit(room);var h=households.get(roomHouse.get(room));if(h==null)return u.disabled()?RoomState.DISABLED:RoomState.AVAILABLE;if(room.equals(h.returning()))return RoomState.RETURN_PENDING;return h.phase()==Phase.ACTIVE?RoomState.OCCUPIED:RoomState.RESERVED;}
    private Unit requireUnit(UUID room){var u=units.get(room);if(u==null)throw new IllegalArgumentException("unknown condo");return u;}
    private Household expected(UUID id,long revision){journal.requirePlanning();var h=households.get(id);if(h==null||h.revision()!=revision)throw new IllegalArgumentException("stale household revision");return h;}
    private void member(TowerRegistry.Actor actor,TowerId tower){if(towers.membership(actor.player()).filter(m->m.tower().equals(tower)).isEmpty())throw new IllegalArgumentException("tower member required");}
    private BuildPlanRegistry.Section validateLayout(Layout l){var s=builds.section(l.section()).orElseThrow();if(s.kind()!=BuildPlanRegistry.Kind.ROOM||!s.tower().equals(l.tower())||!routes.node(l.anchor()).orElseThrow().tower().equals(l.tower())||!routes.node(l.exit()).orElseThrow().tower().equals(l.tower()))throw new IllegalArgumentException("condo layout");return s;}
    private boolean qualified(Unit u,ReceptionBook.Qualification q){var s=validateLayout(u.layout());return builds.summary(s.id()).allSpecifiedCellsVerified()&&q.current(s);}
    private java.util.function.BiPredicate<UUID,UUID> commissionGuard=(r,s)->true;
    public void installCommissionGuard(java.util.function.BiPredicate<UUID,UUID> guard){journal.checkThread();commissionGuard=Objects.requireNonNull(guard);}
    public Transition<Unit> planRegister(Layout layout,ReceptionBook.Qualification q){
        journal.requirePlanning();if(!commissionGuard.test(layout.room(),layout.section()))throw new IllegalArgumentException("commission coordinator required");var u=new Unit(layout,0,false);if(units.containsKey(layout.room())||sections.contains(layout.section())||otherRoom.test(layout.room(),layout.section())||!qualified(u,q))throw new IllegalArgumentException("condo unavailable or not qualified");return Transition.of(u,unitEvent("condo.unit.v1",u));
    }
    /** Form a household from existing durable people; no duplicate identities, no new jobs. */
    public Transition<Household> planForm(UUID id,TowerId tower,List<UUID> members,UUID holder){
        journal.requirePlanning();var h=new Household(id,tower,members,holder,0,Phase.HOMELESS,null,null,0,"");
        if(households.containsKey(id)||towers.status(tower.value())!=TowerRegistry.CoreStatus.ACTIVE)throw new IllegalArgumentException("household identity");
        for(UUID p:members)if(personHouse.containsKey(p)||people.require(p).depth()!=PersonRegistry.Depth.PERSISTENT)throw new IllegalArgumentException("household member must be distinct and persistent");return Transition.of(h,houseEvent("condo.house.v1",h));
    }
    private boolean at(UUID person,UUID node,ReceptionBook.Presence proof){var p=people.require(person);return p.anchor().equals(node)&&trips.trip(person).isEmpty()&&completionCurrent(person,()->proof.current(p,node));}
    private boolean currentBody(PersonRegistry.Person p){var b=p.body();return b.state()==PersonRegistry.BodyState.NONE||people.authorizes(p.id(),b.entity(),b.generation());}
    private boolean completionCurrent(UUID person,java.util.function.BooleanSupplier proof){var p=people.require(person);long epoch=people.observationEpoch(person);return currentBody(p)&&proof.getAsBoolean()&&epoch==people.observationEpoch(person)&&currentBody(p);}
    private void requireRental(Household h,ReceptionBook.Qualification q,ReceptionBook.Presence p){var l=reception.layout(h.tower()).orElseThrow();if(!reception.staffedAt(h.tower(),ReceptionBook.Role.RENTAL,q,p)||!at(h.holder(),l.rentalHandover(),p))throw new IllegalArgumentException("rental handover requires presence");}
    public Transition<Household> planAcquire(UUID id,long revision,TowerRegistry.Actor actor,Offer offer,Coins payment,ReceptionBook.Qualification q,ReceptionBook.Presence p,KeyProof key,MoneyProof money){
        var h=expected(id,revision);member(actor,h.tower());var u=requireUnit(offer.room());requireRental(h,q,p);
        if(!qualified(u,q))throw new IllegalArgumentException("destination not qualified");
        var action=h.phase()==Phase.ACTIVE?Action.MOVE:Action.BUY;var c=new Change(id,revision,action,offer.room(),offer.keyGeneration(),offer.price(),offer.profile());var next=derive(h,c);
        var old=h.home()==null?null:requireUnit(h.home());var nextKey=new Unit(u.layout(),Math.addExact(u.generation(),1),false);
        if(!completionCurrent(h.holder(),()->key.exclusive(action==Action.BUY?KeyAction.ISSUE:KeyAction.EXCHANGE,h,old,nextKey)))throw new IllegalArgumentException("exclusive key transfer not proved");
        long due=offer.price()-h.price();if(payment.value()!=Math.max(0,due))throw new IllegalArgumentException("wrong net payment");
        return compose(h,c,next,payment,true,money).orElseThrow(()->new IllegalArgumentException("money transfer not proved"));
    }
    public Transition<Household> planActivate(UUID id,long revision,ReceptionBook.Qualification q,ReceptionBook.Presence p){
        var h=expected(id,revision);if(h.phase()!=Phase.MOVING_IN||h.returning()!=null||h.home()==null||!qualified(requireUnit(h.home()),q))throw new IllegalArgumentException("home not qualified");var node=requireUnit(h.home()).layout().anchor();for(UUID person:h.members())if(otherActivity.test(person)||!at(person,node,p))throw new IllegalArgumentException("household not arrived");return change(h,new Change(id,revision,Action.ACTIVATE,null,0,0,""));
    }
    public Transition<Household> planDisable(UUID id,long revision,TowerRegistry.Actor actor){var h=expected(id,revision);member(actor,h.tower());return change(h,new Change(id,revision,Action.DISABLE,null,0,0,""));}
    /** Voluntary exit uses the same full refund, without disabling the unit. The holder must consent. */
    public Transition<Household> planLeave(UUID id,long revision,java.util.function.Predicate<Household> consent){
        var h=expected(id,revision);if(!consent.test(h))throw new IllegalArgumentException("no voluntary consent");return change(h,new Change(id,revision,Action.LEAVE,null,0,0,""));
    }
    /** Old key and departure proof are separate from the new home's reservation. */
    public Transition<Household> planReturn(UUID id,long revision,ReceptionBook.Presence p,KeyProof proof){
        var h=expected(id,revision);if(h.returning()==null)throw new IllegalArgumentException("no pending key");var old=requireUnit(h.returning());var ret=reception.layout(h.tower()).orElseThrow().returns();
        if(otherActivity.test(h.holder())||!at(h.holder(),ret,p))throw new IllegalArgumentException("holder not at return station");
        for(UUID person:h.members())if(!person.equals(h.holder())&&(otherActivity.test(person)||!at(person,old.layout().exit(),p)))throw new IllegalArgumentException("household not departed");
        if(!completionCurrent(h.holder(),()->proof.exclusive(KeyAction.RETURN,h,old,null)))throw new IllegalArgumentException("key return not proved");return change(h,new Change(id,revision,Action.RETURN,null,old.generation(),0,""));
    }
    public Transition<TripCoordinator.Trip> planJourney(UUID id,long revision,UUID person,UUID target,Set<RouteNetwork.Mode> modes,int budget){
        var h=expected(id,revision);if(!h.members().contains(person))throw new IllegalArgumentException("not household member");
        UUID allowed=destination(h,person);
        if(!Objects.equals(allowed,target)||target==null)throw new IllegalArgumentException("wrong housing destination");
        if(otherActivity.test(person)||!currentBody(people.require(person)))throw new IllegalArgumentException("housing traveller busy or unverified");
        return travel(person,target,modes,budget);
    }
    private UUID destination(Household h,UUID person){
        if(h.returning()!=null)return h.holder().equals(person)?reception.layout(h.tower()).orElseThrow().returns():requireUnit(h.returning()).layout().exit();
        return h.home()==null?null:requireUnit(h.home()).layout().anchor();
    }
    private Transition<TripCoordinator.Trip> travel(UUID person,UUID target,Set<RouteNetwork.Mode> modes,int budget){
        var p=people.require(person);travelScope=person;try{return trips.planStart(person,p.revision(),target,modes,budget);}finally{travelScope=null;}
    }
    private boolean canTravel(UUID person){travelScope=person;try{return trips.canStart(person);}finally{travelScope=null;}
    }
    /** Proof callbacks are observations only; never perform inventory transfer inside a planner. */
    public record Ports(ReceptionBook.Presence presence,KeyProof key,MoneyProof payout){
        public Ports{Objects.requireNonNull(presence);Objects.requireNonNull(key);Objects.requireNonNull(payout);}
    }
    public record Step(boolean progressed,String reason){}
    /** One move microstep. A blocked member does not prevent other members travelling. */
    public Transition<Step> planStep(UUID id,ReceptionBook.Qualification q,Ports p,Set<RouteNetwork.Mode> modes,int budget){
        journal.requirePlanning();var h=households.get(id);if(h==null||!pendingMove(h))return waiting("NO_HOUSING_MOVE");
        if(h.returning()==null&&!qualified(requireUnit(h.home()),q))return waiting("HOME_UNQUALIFIED");
        boolean ready=true;
        for(UUID person:h.members()){
            UUID target=destination(h,person);
            if(!otherActivity.test(person)&&at(person,target,p.presence()))continue;
            ready=false;
            var trip=tryJourney(person,target,modes,budget);if(trip.isPresent())return progressed(trip.get(),"HOUSING_TRIP_STARTED");
        }
        if(!ready)return waiting("HOUSEHOLD_ARRIVAL_PENDING");
        return h.returning()!=null?returnStep(h,p):progressed(change(h,new Change(h.id(),h.revision(),Action.ACTIVATE,null,0,0,"")),"HOME_ACTIVATED");
    }
    private Optional<Transition<TripCoordinator.Trip>> tryJourney(UUID person,UUID target,Set<RouteNetwork.Mode> modes,int budget){
        var p=people.require(person);
        if(otherActivity.test(person)||p.anchor().equals(target)||!currentBody(p)||!canTravel(person))return Optional.empty();
        try{return Optional.of(travel(person,target,modes,budget));}catch(TripCoordinator.NoRoute|RoutePlanner.BudgetExceeded ex){return Optional.empty();}
    }
    private Transition<Step> returnStep(Household h,Ports p){
        var old=requireUnit(h.returning());
        if(!completionCurrent(h.holder(),()->p.key().exclusive(KeyAction.RETURN,h,old,null)))return waiting("KEY_RETURN_UNVERIFIED");
        return progressed(change(h,new Change(h.id(),h.revision(),Action.RETURN,null,old.generation(),0,"")),"OLD_KEY_RETURNED");
    }
    public Transition<Step> planDebtStep(UUID id,MoneyProof proof){
        journal.requirePlanning();var h=households.get(id);if(h==null||ledger.outstanding(id)==0)return waiting("NO_HOUSING_DEBT");
        var payment=payable(id);if(payment.value()==0)return waiting("NO_AVAILABLE_DENOMINATIONS");
        var c=new Change(id,h.revision(),Action.PAY_DEBT,null,0,payment.value(),"");
        return compose(h,c,derive(h,c),payment,false,proof).map(t->progressed(t,"HOUSING_DEBT_PAID")).orElseGet(()->waiting("PAYOUT_UNVERIFIED"));
    }
    private static Transition<Step> waiting(String reason){return Transition.done(new Step(false,reason));}
    private static <T> Transition<Step> progressed(Transition<T> t,String reason){return new Transition<>(t.events(),new Step(true,reason),t.afterInstall());
    }
    /** Partial debt payment from actual treasury denominations, only against a verified exclusive payout. */
    public Transition<Household> planPayDebt(UUID id,long revision,Coins payment,MoneyProof proof){var h=expected(id,revision);var c=new Change(id,revision,Action.PAY_DEBT,null,0,payment.value(),"");return compose(h,c,derive(h,c),payment,false,proof).orElseThrow(()->new IllegalArgumentException("money transfer not proved"));}
    public Transition<Unit> planEnable(UUID room,long generation,TowerRegistry.Actor actor,ReceptionBook.Qualification q){journal.requirePlanning();var u=requireUnit(room);member(actor,u.layout().tower());if(u.generation()!=generation||state(room)!=RoomState.DISABLED||!qualified(u,q))throw new IllegalArgumentException("cannot enable condo");var next=new Unit(u.layout(),Math.addExact(generation,1),false);return Transition.of(next,unitEvent("condo.enable.v1",next));}
    private Optional<Transition<Household>> compose(Household h,Change c,Household next,Coins payment,boolean inbound,MoneyProof proof){
        var events=new ArrayList<Event>();
        appendDebtChange(h,c,next,events);
        if(payment.value()>0){var marker=access.marker(h.tower()).filter(m->m.state()==TreasuryAccess.MarkerState.ACTIVE).orElseThrow(()->new IllegalArgumentException("active treasury marker required"));
            var settlement=treasury.planHousingSettlement(h.id(),next.revision(),h.tower(),payment,inbound);
            if(!completionCurrent(h.holder(),()->proof.exclusive(h,marker,settlement.value())))return Optional.empty();events.addAll(settlement.events());}
        events.add(changeEvent(c));return Optional.of(Transition.of(next,events));
    }
    private Transition<Household> change(Household h,Change c){var n=derive(h,c);var events=new ArrayList<Event>();appendDebtChange(h,c,n,events);events.add(changeEvent(c));return Transition.of(n,events);}
    private void appendDebtChange(Household h,Change c,Household n,List<Event> events){long delta=debtDelta(h,n,c);if(delta!=0)events.addAll(ledger.planAdjust(h.id(),h.tower(),h.holder(),n.revision(),delta).events());}
    private static long debtDelta(Household h,Household n,Change c){return switch(c.action()){case MOVE->Math.max(0,h.price()-n.price());case DISABLE,LEAVE->h.price();case PAY_DEBT->-c.amount();default->0;};}
    private Household derive(Household h,Change c){
        if(h.revision()!=c.revision())throw new IllegalArgumentException("stale housing change");
        return switch(c.action()){
            case BUY,MOVE -> acquire(h,c);
            case ACTIVATE -> {if(h.phase()!=Phase.MOVING_IN||h.returning()!=null)throw new IllegalArgumentException("activation requires resolved old key");yield next(h,Phase.ACTIVE,h.home(),null,h.price(),h.profile());}
            case DISABLE,LEAVE -> {if(h.phase()!=Phase.ACTIVE&&h.phase()!=Phase.MOVING_IN||h.returning()!=null)throw new IllegalArgumentException("no independently disableable home");yield next(h,Phase.LEAVING,null,h.home(),0,"");}
            case RETURN -> {if(h.returning()==null||requireUnit(h.returning()).generation()!=c.generation())throw new IllegalArgumentException("old key generation");yield next(h,h.home()==null?Phase.HOMELESS:Phase.MOVING_IN,h.home(),null,h.price(),h.profile());}
            case PAY_DEBT -> {if(c.amount()<=0)throw new IllegalArgumentException("invalid debt payment");yield next(h,h.phase(),h.home(),h.returning(),h.price(),h.profile());}
        };
    }
    private Household acquire(Household h,Change c){
        if(c.action()==Action.BUY&&h.phase()!=Phase.HOMELESS||c.action()==Action.MOVE&&h.phase()!=Phase.ACTIVE||h.returning()!=null||c.amount()<=0)throw new IllegalArgumentException("invalid purchase phase");
        var u=requireUnit(c.target());if(!u.layout().tower().equals(h.tower())||u.generation()!=c.generation()||stateOf(c.target())!=RoomState.AVAILABLE)throw new IllegalArgumentException("destination unavailable");
        return next(h,Phase.MOVING_IN,c.target(),h.home(),c.amount(),c.profile());
    }
    private static Household next(Household h,Phase phase,UUID home,UUID returning,long price,String profile){return new Household(h.id(),h.tower(),h.members(),h.holder(),Math.addExact(h.revision(),1),phase,home,returning,price,profile);}
    private static boolean related(Event e){return switch(e.kind()){case "condo.change.v1","treasury.condo.settle.v1","housing.debt.adjust.v1"->true;default->false;};}
    private void validateFrame(List<Event> events){
        if(events.stream().noneMatch(CondoBook::related))return;
        var changes=events.stream().filter(e->e.kind().equals("condo.change.v1")).toList();
        var payments=events.stream().map(TreasuryRecord::housingFrom).flatMap(Optional::stream).toList();
        var adjustments=events.stream().map(HousingLedger::adjustmentFrom).flatMap(Optional::stream).toList();
        if(changes.size()!=1||payments.size()>1||adjustments.size()>1||events.size()!=changes.size()+payments.size()+adjustments.size())throw new IllegalArgumentException("housing frame cardinality");
        var c=decodeChange(changes.getFirst());var h=households.get(c.id());if(h==null)throw new IllegalArgumentException("unknown household");var n=derive(h,c);
        if(!events.getLast().equals(changes.getFirst()))throw new IllegalArgumentException("housing change must be final event");
        long value=switch(c.action()){case BUY,MOVE->Math.max(0,n.price()-h.price());case PAY_DEBT->c.amount();default->0;};
        validatePayment(h,n,c,value,payments);
        validateAdjustment(h,n,debtDelta(h,n,c),adjustments);
    }
    private static void validatePayment(Household h,Household n,Change c,long value,List<TreasuryRecord.HousingSettlement> payments){
        if(value==0){if(!payments.isEmpty())throw new IllegalArgumentException("unexpected housing payment");return;}
        if(payments.size()!=1)throw new IllegalArgumentException("missing housing payment");var p=payments.getFirst();
        if(!p.household().equals(h.id())||p.generation()!=n.revision()||!p.tower().equals(h.tower())||p.amount().value()!=value||p.inbound()!=(c.action()!=Action.PAY_DEBT))throw new IllegalArgumentException("housing payment mismatch");
    }
    private static void validateAdjustment(Household h,Household n,long delta,List<HousingLedger.Adjustment> adjustments){
        if(delta==0){if(!adjustments.isEmpty())throw new IllegalArgumentException("unexpected housing debt adjustment");return;}
        if(adjustments.size()!=1)throw new IllegalArgumentException("missing housing debt adjustment");var a=adjustments.getFirst();
        if(!a.household().equals(h.id())||!a.tower().equals(h.tower())||!a.creditor().equals(h.holder())||a.generation()!=n.revision()||a.delta()!=delta)throw new IllegalArgumentException("housing adjustment mismatch");
    }
    private void applyChange(Event e){var c=decodeChange(e);var old=households.get(c.id());var n=derive(old,c);
        if(c.action()==Action.BUY||c.action()==Action.MOVE){var u=requireUnit(n.home());units.put(n.home(),new Unit(u.layout(),Math.addExact(u.generation(),1),false));}
        if(c.action()==Action.DISABLE){var u=requireUnit(n.returning());units.put(n.returning(),new Unit(u.layout(),u.generation(),true));}
        unindex(old);index(n);households.put(n.id(),n);
    }
    /** Convenience projection; the economic ledger remains the only debt authority. */
    public Coins payable(UUID id){journal.requireHealthy();var h=households.get(id);if(h==null)throw new IllegalArgumentException("household");return access.available(h.tower())==0?new Coins(0,0):ledger.payable(id);}
    private void index(Household h){if(pendingMove(h))moving.add(h.id());for(UUID room:new UUID[]{h.home(),h.returning()})if(room!=null&&roomHouse.putIfAbsent(room,h.id())!=null)throw new IllegalStateException("duplicate condo owner");}
    private void unindex(Household h){moving.remove(h.id());if(h.home()!=null)roomHouse.remove(h.home(),h.id());if(h.returning()!=null)roomHouse.remove(h.returning(),h.id());}
    private void restoreHouse(Event e){var h=decodeHouse(e);if(households.putIfAbsent(h.id(),h)!=null)throw new IllegalStateException("duplicate household");for(UUID p:h.members())if(personHouse.putIfAbsent(p,h.id())!=null)throw new IllegalStateException("duplicate household member");index(h);}
    private void restoreUnit(Event e){var u=decodeUnit(e);if(units.putIfAbsent(u.layout().room(),u)!=null||!sections.add(u.layout().section()))throw new IllegalStateException("duplicate condo");}
    private void applyEnable(Event e){var u=decodeUnit(e);var old=requireUnit(u.layout().room());if(!old.layout().equals(u.layout())||stateOf(u.layout().room())!=RoomState.DISABLED||u.disabled()||u.generation()!=old.generation()+1)throw new IllegalStateException("invalid condo enable");units.put(u.layout().room(),u);}
    public void validateRestored(){
        journal.requireHealthy();
        for(var u:units.values()){validateLayout(u.layout());if(otherRoom.test(u.layout().room(),u.layout().section()))throw new IllegalStateException("duplicate room ownership");}
        for(var h:households.values())validateHouse(h);
    }
    private void validateHouse(Household h){
        for(UUID p:h.members())if(people.require(p).depth()!=PersonRegistry.Depth.PERSISTENT)throw new IllegalStateException("nonpersistent household");
        for(UUID r:new UUID[]{h.home(),h.returning()})if(r!=null){var u=requireUnit(r);if(!u.layout().tower().equals(h.tower())||u.generation()<1)throw new IllegalStateException("invalid housing unit");}
        if(h.home()!=null&&requireUnit(h.home()).disabled())throw new IllegalStateException("current home disabled");
    }
    public boolean ownsLiability(HousingLedger.Liability l){journal.requireHealthy();var h=households.get(l.household());return h!=null&&h.tower().equals(l.tower())&&h.holder().equals(l.creditor());}
    private static Event unitEvent(String kind,Unit u){var l=u.layout();return Event.of(kind,l.room(),l.tower().value(),l.section(),l.anchor(),l.exit(),u.generation(),u.disabled());}
    private static Unit decodeUnit(Event e){var f=e.fields();return new Unit(new Layout(uuid(f,0),new TowerId(uuid(f,1)),uuid(f,2),uuid(f,3),uuid(f,4)),num(f,5),Boolean.parseBoolean(f.get(6)));}
    private static Event houseEvent(String kind,Household h){return Event.of(kind,h.id(),h.tower().value(),h.members().stream().map(UUID::toString).collect(java.util.stream.Collectors.joining(",")),h.holder(),h.revision(),h.phase(),str(h.home()),str(h.returning()),h.price(),h.profile());}
    private static Household decodeHouse(Event e){var f=e.fields();return new Household(uuid(f,0),new TowerId(uuid(f,1)),Arrays.stream(f.get(2).split(",")).map(UUID::fromString).toList(),uuid(f,3),num(f,4),Phase.valueOf(f.get(5)),nullable(f,6),nullable(f,7),num(f,8),f.get(9));}
    private static Event changeEvent(Change c){return Event.of("condo.change.v1",c.id(),c.revision(),c.action(),str(c.target()),c.generation(),c.amount(),c.profile());}
    private static Change decodeChange(Event e){var f=e.fields();return new Change(uuid(f,0),num(f,1),Action.valueOf(f.get(2)),nullable(f,3),num(f,4),num(f,5),f.get(6));}
    private static String str(UUID id){return id==null?"":id.toString();}private static UUID nullable(List<String> f,int i){return f.get(i).isEmpty()?null:uuid(f,i);}private static UUID uuid(List<String> f,int i){return UUID.fromString(f.get(i));}private static long num(List<String> f,int i){return Long.parseLong(f.get(i));}
    private Stream<Event> snapshot(){return Stream.concat(units.values().stream().map(u->unitEvent("snapshot.condo.unit.v1",u)),households.values().stream().map(h->houseEvent("snapshot.condo.house.v1",h)));}
}
