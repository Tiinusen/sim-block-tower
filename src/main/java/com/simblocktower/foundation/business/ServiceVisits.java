package com.simblocktower.foundation.business;

import com.simblocktower.foundation.calendar.CalendarTimeline;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork;
import com.simblocktower.foundation.navigation.RoutePlanner;
import com.simblocktower.foundation.person.*;
import java.util.*;
import java.util.stream.Stream;
import static com.simblocktower.foundation.business.CashTypes.*;

/** Durable visit lifecycle, corridor FIFO and station-local queues. No independent movement or balance. */
public final class ServiceVisits {
    public enum Phase { APPROACH, CORRIDOR, INTERNAL, SERVING, EXITING }
    public enum Outcome { NONE, SERVED, ABANDONED }
    public enum Purpose { GENERAL, NEED, OPTIONAL }
    /** Bounded evidence per persistent person and service family. No invented evaluation weights or penalties. */
    public record NeedStats(long fulfilled,long abandoned,long unadmitted){
        public NeedStats{if(fulfilled<0||abandoned<0||unadmitted<0)throw new IllegalArgumentException("need stats");}
    }
    public record Visit(long serial,UUID person,UUID room,long lease,long activity,long revision,Phase phase,long order,long deadline,int station,long due,UUID worker,long workerJob,Outcome outcome,long activityUntil,Purpose purpose){
        public Visit{
            Objects.requireNonNull(person);Objects.requireNonNull(room);Objects.requireNonNull(phase);Objects.requireNonNull(outcome);Objects.requireNonNull(purpose);
            if(serial<1||lease<1||activity<1||revision<1||order<0||deadline<0||station< -1||due<0||workerJob<0)throw new IllegalArgumentException("visit shape");
            validatePurpose(activityUntil,purpose);
            if((phase==Phase.EXITING)!=(outcome!=Outcome.NONE)||(phase==Phase.SERVING)!=(worker!=null)||worker==null&&workerJob!=0||worker!=null&&workerJob<1)throw new IllegalArgumentException("visit phase");
        }
    }
    private static void validatePurpose(long until,Purpose purpose){if(until<1||(until==Long.MAX_VALUE)!=(purpose==Purpose.GENERAL))throw new IllegalArgumentException("visit purpose/window");}
    public record Stats(long served,long abandoned,long earned){
        public Stats{if(served<0||abandoned<0||earned<0)throw new IllegalArgumentException("stats");}
    }
    public record Completion(Visit visit,long fee){}
    /** Witness covers the actual service interval, qualified station, participant identity, and exclusive economic outcome.
     * No actual world transfer occurs here; loaded vs offscreen proof is the future adapter's responsibility. */
    @FunctionalInterface public interface CompletionProof {boolean completed(Visit visit,ServiceBook.Room room,ServiceBook.Staff staff,long now);}
    private record Station(UUID room,int station){}
    private WasteBook waste;
    public void installWaste(WasteBook owner){journal.checkThread();waste=Objects.requireNonNull(owner);}
    private final JournalEngine journal;private final ServiceBook rooms;private final PersonRegistry people;private final TripCoordinator trips;
    private final CalendarTimeline calendar;private final ManagerCash cash;private final ScheduleBook schedules;
    private final NavigableMap<Long,Visit> visits=new TreeMap<>();
    private final NavigableMap<Long,Integer> wakeups=new TreeMap<>(),closingTimes=new TreeMap<>();
    private final Set<Long> interrupted=new HashSet<>();
    private UUID travelScope;
    public boolean permitsTrip(UUID person){return !hasVisit(person)||person.equals(travelScope);}private final Map<UUID,Long> byPerson=new HashMap<>();
    private final Map<UUID,Long> activityThrough=new HashMap<>();
    private final Map<UUID,Integer> activeByRoom=new HashMap<>();private final Map<UUID,NavigableMap<Long,Long>> corridor=new HashMap<>();
    private final Map<Station,NavigableMap<Long,Long>> inside=new HashMap<>();private final Map<UUID,Stats> stats=new HashMap<>();
    private long admittedThrough,queueThrough;
    private final Map<UUID,EnumMap<ServiceBook.Kind,NeedStats>> needs=new HashMap<>();
    private java.util.function.Predicate<UUID> otherActivity=id->false;
    public void installOtherActivityGuard(java.util.function.Predicate<UUID> guard){journal.checkThread();otherActivity=Objects.requireNonNull(guard);}
    public ServiceVisits(JournalEngine j,ServiceBook rooms,PersonRegistry people,TripCoordinator trips,CalendarTimeline calendar,ManagerCash cash,ScheduleBook schedules){
        journal=j;this.rooms=rooms;this.people=people;this.trips=trips;this.calendar=calendar;this.cash=cash;this.schedules=schedules;
        j.registerModule(new CheckpointModule("service-visits-v1",Map.of("service.visit.begin.v1",this::admit,"service.visit.update.v1",this::applyUpdate,"service.visit.complete.v1",this::complete,"service.visit.close.v1",this::close,"service.visit.forget.v1",this::forget,"service.visit.interrupt.v1",this::interrupt,"service.need.missed.v1",this::missedNeed),Map.of("snapshot.service.visit.meta.v1",this::restoreMeta,"snapshot.service.visit.v1",this::restoreVisit,"snapshot.service.stats.v1",this::restoreStats,"snapshot.service.activity.v1",this::restoreActivity,"snapshot.service.interrupt.v1",this::interrupt,"snapshot.service.need.v1",this::restoreNeed),this::snapshot));
        j.registerTransactionValidator(this::validateFrame);
    }
    public Optional<Visit> visit(long serial){journal.requireHealthy();return Optional.ofNullable(visits.get(serial));}
    public boolean hasVisit(UUID person){journal.requireHealthy();return byPerson.containsKey(person);}
    public long admittedThrough(){journal.requireHealthy();return admittedThrough;}
    public int activeCount(){journal.requireHealthy();return visits.size();}
    public Optional<Visit> next(long after){journal.requireHealthy();if(visits.isEmpty())return Optional.empty();var e=visits.higherEntry(after);return Optional.of((e==null?visits.firstEntry():e).getValue());}
    public OptionalLong nextFutureDue(){
        journal.requireHealthy();long tick=now();var due=wakeups.higherKey(tick);long next=due==null?Long.MAX_VALUE:due;
        if(!closingTimes.isEmpty()){
            long day=Math.floorMod(tick,24000);var close=closingTimes.higherKey(day);
            long delta=close==null?24000-day+closingTimes.firstKey():close-day;
            next=Math.min(next,Math.addExact(tick,delta));
        }
        return next==Long.MAX_VALUE?OptionalLong.empty():OptionalLong.of(next);
    }
    public record Ports(ReceptionBook.Presence presence,CompletionProof completion,java.util.function.Predicate<Visit> noPurchase,ServiceDemand.Ports demand,int demandBudget){
        public Ports(ReceptionBook.Presence presence,CompletionProof completion,java.util.function.Predicate<Visit> noPurchase){this(presence,completion,noPurchase,null,0);}
        public Ports{Objects.requireNonNull(presence);Objects.requireNonNull(completion);Objects.requireNonNull(noPurchase);if(demand==null?demandBudget!=0:demandBudget<1||demandBudget>128)throw new IllegalArgumentException("demand budget");}
    }
    public record Step(boolean progressed,String reason){}
    /** Autonomous progression of an admitted visit; selection owns no parallel state. */
    public Transition<Step> planStep(long serial,ReceptionBook.Qualification q,Ports ports,Set<RouteNetwork.Mode> modes,int budget){
        journal.requirePlanning();var v=visits.get(serial);if(v==null)return waitFor("VISIT_CLOSED");
        var r=rooms.require(v.room());var p=people.require(v.person());
        if(v.phase()==Phase.EXITING)return travelOrExit(v,r,p,ports,modes,budget);
        if(interrupted.contains(serial)||r.generation()!=v.lease()||!r.active()||!r.profile().openAt(now())||!rooms.managerCurrent(r)||waitExpired(v))return interruptOrAbandon(v,q,ports,false);
        if(!rooms.qualified(r.layout(),q))return serviceCutoff(v)?interruptOrAbandon(v,q,ports,true):waitFor("QUALIFICATION_UNVERIFIED");
        if(trips.trip(v.person()).isPresent())return waitFor("TRAVELLING");
        return switch(v.phase()){
            case APPROACH -> approach(v,r,p,q,ports,modes,budget);
            case CORRIDOR -> admitHead(v,r,p,q,ports);
            case INTERNAL -> internal(v,r,p,q,ports,modes,budget);
            case SERVING -> serve(v,r,p,q,ports);
            case EXITING -> throw new IllegalStateException("exit handled");
        };
    }
    private boolean waitExpired(Visit v){return v.phase()==Phase.CORRIDOR&&now()>=v.deadline()||beforeService(v)&&now()>=v.activityUntil();}
    private static boolean beforeService(Visit v){return v.phase()==Phase.APPROACH||v.phase()==Phase.CORRIDOR||v.phase()==Phase.INTERNAL;}
    private boolean serviceCutoff(Visit v){return v.phase()==Phase.SERVING&&v.purpose()!=Purpose.GENERAL&&now()>=v.activityUntil();}
    private boolean fits(Visit v,ServiceBook.Room r){return r.profile().serviceTicks()<=v.activityUntil()-now();}
    private Transition<Step> approach(Visit v,ServiceBook.Room r,PersonRegistry.Person p,ReceptionBook.Qualification q,Ports ports,Set<RouteNetwork.Mode> modes,int budget){
        if(!p.anchor().equals(r.layout().corridor()))return travel(v,modes,budget);
        if(!rooms.at(p,r.layout().corridor(),ports.presence())||size(corridor.get(v.room()))>=r.profile().corridorCapacity())return waitFor("CORRIDOR_WAIT");
        return progress(planQueue(v.serial(),v.revision(),q,ports.presence()),"QUEUED");
    }
    private Transition<Step> admitHead(Visit v,ServiceBook.Room r,PersonRegistry.Person p,ReceptionBook.Qualification q,Ports ports){
        if(!rooms.at(p,r.layout().corridor(),ports.presence())||corridorHead(v.room()).orElseThrow().serial()!=v.serial())return waitFor("CORRIDOR_FIFO_WAIT");
        for(int i=0;i<r.layout().stations().size();i++)if(rooms.staffed(r,i,ports.presence())&&size(inside.get(new Station(v.room(),i)))<r.profile().internalCapacity()&&!rooms.staff(v.room(),i).orElseThrow().person().equals(v.person()))return progress(planAdmit(v.serial(),v.revision(),i,q,ports.presence()),"ADMITTED");
        return waitFor("STATION_WAIT");
    }
    private Transition<Step> internal(Visit v,ServiceBook.Room r,PersonRegistry.Person p,ReceptionBook.Qualification q,Ports ports,Set<RouteNetwork.Mode> modes,int budget){
        var node=ServiceBook.stationNode(r,v.station());if(!fits(v,r))return interruptOrAbandon(v,q,ports,true);if(!p.anchor().equals(node))return travel(v,modes,budget);
        if(!staffReady(v,r,p,ports)||stationHead(v.room(),v.station()).orElseThrow().serial()!=v.serial())return waitFor("INTERNAL_FIFO_WAIT");
        return progress(planStart(v.serial(),v.revision(),q,ports.presence()),"SERVICE_STARTED");
    }
    private boolean staffReady(Visit v,ServiceBook.Room r,PersonRegistry.Person p,Ports ports){return rooms.at(p,ServiceBook.stationNode(r,v.station()),ports.presence())&&rooms.staffed(r,v.station(),ports.presence())&&!rooms.staff(v.room(),v.station()).orElseThrow().person().equals(v.person());}
    private Transition<Step> serve(Visit v,ServiceBook.Room r,PersonRegistry.Person p,ReceptionBook.Qualification q,Ports ports){
        var s=rooms.staff(v.room(),v.station()).orElse(null);
        if(s==null||!s.person().equals(v.worker())||s.jobGeneration()!=v.workerJob()||people.require(s.person()).jobGeneration()!=s.jobGeneration())return interruptOrAbandon(v,q,ports,true);
        if(now()>v.activityUntil())return interruptOrAbandon(v,q,ports,true);
        if(now()<v.due()||!staffReady(v,r,p,ports))return serviceCutoff(v)?interruptOrAbandon(v,q,ports,true):waitFor("SERVICE_WAIT");
        long tick=now();if(!ports.completion().completed(v,r,s,tick))return serviceCutoff(v)?interruptOrAbandon(v,q,ports,true):waitFor("COMPLETION_UNVERIFIED");
        return progress(planComplete(v.serial(),v.revision(),q,ports.presence(),(a,b,c,n)->a.equals(v)&&b.equals(r)&&c.equals(s)&&n==tick),"SERVED");
    }
    private Transition<Step> interruptOrAbandon(Visit v,ReceptionBook.Qualification q,Ports ports,boolean workerChanged){
        if(ports.noPurchase().test(v))return progress(planAbandon(v.serial(),v.revision(),workerChanged,q,v::equals),"ABANDONED");
        if(interrupted.contains(v.serial()))return waitFor("PURCHASE_UNRESOLVED");
        return Transition.of(new Step(true,"INTERRUPTED_PURCHASE_UNRESOLVED"),Event.of("service.visit.interrupt.v1",v.serial(),v.revision()));
    }
    public boolean interrupted(long serial){journal.requireHealthy();return interrupted.contains(serial);}
    private void interrupt(Event event){long serial=n(event.fields(),0);var v=visits.get(serial);if(v==null||v.phase()==Phase.EXITING||v.revision()!=n(event.fields(),1)||!interrupted.add(serial))throw new IllegalStateException("invalid service interruption");}
    private void requireUninterrupted(Visit v){if(interrupted.contains(v.serial()))throw new IllegalArgumentException("interrupted visit requires custody resolution");}
    private Transition<Step> travelOrExit(Visit v,ServiceBook.Room r,PersonRegistry.Person p,Ports ports,Set<RouteNetwork.Mode> modes,int budget){
        if(trips.trip(v.person()).isPresent())return waitFor("TRAVELLING");
        if(!p.anchor().equals(r.layout().exit()))return travel(v,modes,budget);
        if(!rooms.at(p,r.layout().exit(),ports.presence()))return waitFor("EXIT_UNVERIFIED");
        return progress(planExit(v.serial(),v.revision(),ports.presence()),"EXITED");
    }
    private Transition<Step> travel(Visit v,Set<RouteNetwork.Mode> modes,int budget){
        travelScope=v.person();try{
            if(!trips.canStart(v.person()))return waitFor("OTHER_TRAVEL_MANDATE");
            return progress(planTravel(v.serial(),v.revision(),modes,budget),"TRAVEL_STARTED");
        }catch(TripCoordinator.NoRoute|RoutePlanner.BudgetExceeded ex){return waitFor("ROUTE_UNAVAILABLE");}finally{travelScope=null;}
    }
    private static Transition<Step> waitFor(String why){return Transition.done(new Step(false,why));}
    private static Transition<Step> progress(Transition<?> t,String why){return new Transition<>(t.events(),new Step(true,why),t.afterInstall());}
    public boolean retired(long serial){journal.requireHealthy();return serial>0&&serial<=admittedThrough&&!visits.containsKey(serial);}
    public Stats stats(UUID room){journal.requireHealthy();return stats.getOrDefault(room,new Stats(0,0,0));}
    public Optional<Visit> corridorHead(UUID room){journal.requireHealthy();return head(corridor.get(room));}
    public Optional<Visit> stationHead(UUID room,int station){journal.requireHealthy();return head(inside.get(new Station(room,station)));}
    private Optional<Visit> head(NavigableMap<Long,Long> q){return q==null||q.isEmpty()?Optional.empty():Optional.of(visits.get(q.firstEntry().getValue()));}
    public boolean admissionAvailable(UUID room,ReceptionBook.Qualification q){
        journal.requireHealthy();var r=rooms.require(room);int capacity=r.profile().corridorCapacity()+r.profile().internalCapacity()*r.layout().stations().size();
        return r.profile().kind()!=ServiceBook.Kind.HOTEL_OPERATOR&&rooms.operating(r,now(),q)&&activeByRoom.getOrDefault(room,0)<capacity;
    }
    public Transition<Visit> planBegin(long serial,UUID room,UUID person,long activity,ReceptionBook.Qualification q){
        journal.requirePlanning();people.require(person);
        if(serial!=Math.addExact(admittedThrough,1)||activity!=Math.addExact(activityThrough.getOrDefault(person,0L),1)||hasVisit(person)||otherActivity.test(person)||!admissionAvailable(room,q))throw new IllegalArgumentException("visit admission unavailable/stale");
        return begin(serial,room,person,activity,Long.MAX_VALUE,Purpose.GENERAL);
    }
    /** Only ServiceDemand composes this with new managed identity and first trip in the same frame. */
    Transition<Visit> planBeginNew(UUID room,UUID person,ReceptionBook.Qualification q){
        journal.requirePlanning();if(!person.equals(PersonRegistry.managedId(Math.addExact(people.admittedThrough(),1)))||people.person(person).isPresent()||!admissionAvailable(room,q))throw new IllegalArgumentException("external visit admission unavailable");
        return begin(Math.addExact(admittedThrough,1),room,person,1,Long.MAX_VALUE,Purpose.GENERAL);
    }
    /** Local persistent resident/worker, scheduled by the calendar. No synthetic visitor or cash is created. */
    public Optional<List<Event>> planScheduled(UUID room,UUID person,long until,Purpose purpose,ReceptionBook.Qualification q,Set<RouteNetwork.Mode> modes,int budget){
        journal.requirePlanning();var p=people.require(person);var r=rooms.require(room);
        if(purpose==Purpose.GENERAL||until==Long.MAX_VALUE)throw new IllegalArgumentException("scheduled purpose/window");
        if(!scheduledAvailable(p,r,until,q))return Optional.empty();
        try{
            trips.requireRoute(r.layout().corridor(),r.layout().exit(),modes,budget);
            var events=new ArrayList<Event>();
            if(!p.anchor().equals(r.layout().corridor()))events.addAll(trips.planStart(person,p.revision(),r.layout().corridor(),modes,budget).events());
            events.addAll(begin(Math.addExact(admittedThrough,1),room,person,Math.addExact(activityThrough.getOrDefault(person,0L),1),until,purpose).events());
            return Optional.of(List.copyOf(events));
        }catch(TripCoordinator.NoRoute|RoutePlanner.BudgetExceeded ex){return Optional.empty();}
    }
    private boolean scheduledAvailable(PersonRegistry.Person p,ServiceBook.Room r,long until,ReceptionBook.Qualification q){
        return p.depth()==PersonRegistry.Depth.PERSISTENT&&trips.canStart(p.id())&&!hasVisit(p.id())&&!otherActivity.test(p.id())&&until>now()&&r.profile().serviceTicks()<=until-now()&&admissionAvailable(r.layout().room(),q);
    }
    private Transition<Visit> begin(long serial,UUID room,UUID person,long activity,long until,Purpose purpose){
        var r=rooms.require(room);var v=new Visit(serial,person,room,r.generation(),activity,1,Phase.APPROACH,0,0,-1,0,null,0,Outcome.NONE,until,purpose);return Transition.of(v,event("service.visit.begin.v1",v));
    }
    public Transition<TripCoordinator.Trip> planTravel(long serial,long revision,Set<RouteNetwork.Mode> modes,int budget){
        var v=expected(serial,revision);requireUninterrupted(v);var r=rooms.require(v.room());var p=people.require(v.person());
        UUID destination=switch(v.phase()){case APPROACH->r.layout().corridor();case INTERNAL->ServiceBook.stationNode(r,v.station());case EXITING->r.layout().exit();default->throw new IllegalArgumentException("not a travel phase");};
        travelScope=p.id();try{return trips.planStart(p.id(),p.revision(),destination,modes,budget);}finally{travelScope=null;}
    }
    public Transition<Visit> planQueue(long serial,long revision,ReceptionBook.Qualification q,ReceptionBook.Presence presence){
        var v=expected(serial,revision,Phase.APPROACH);var r=operating(v,q);requireAt(v,r.layout().corridor(),presence);
        if(waitExpired(v)||size(corridor.get(v.room()))>=r.profile().corridorCapacity())throw new IllegalArgumentException("corridor full or activity expired");
        return update(v,Phase.CORRIDOR,Math.addExact(queueThrough,1),Math.addExact(now(),r.profile().patience()),-1,0,null,0,Outcome.NONE);
    }
    /** Reserve an internal place only for FIFO head and currently staffed station. */
    public Transition<Visit> planAdmit(long serial,long revision,int station,ReceptionBook.Qualification q,ReceptionBook.Presence presence){
        var v=expected(serial,revision,Phase.CORRIDOR);var r=operating(v,q);requireAt(v,r.layout().corridor(),presence);
        if(waitExpired(v)||corridorHead(v.room()).orElseThrow().serial()!=serial||!rooms.staffed(r,station,presence)||size(inside.get(new Station(v.room(),station)))>=r.profile().internalCapacity())throw new IllegalArgumentException("station admission unavailable");
        return update(v,Phase.INTERNAL,v.order(),0,station,0,null,0,Outcome.NONE);
    }
    public Transition<Visit> planStart(long serial,long revision,ReceptionBook.Qualification q,ReceptionBook.Presence presence){
        var v=expected(serial,revision,Phase.INTERNAL);var r=operating(v,q);var s=requireStaff(v,r,presence);
        if(waitExpired(v)||!fits(v,r)||stationHead(v.room(),v.station()).orElseThrow().serial()!=serial)throw new IllegalArgumentException("not internal FIFO head or outside activity window");
        return update(v,Phase.SERVING,v.order(),0,v.station(),Math.addExact(now(),r.profile().serviceTicks()),s.person(),s.jobGeneration(),Outcome.NONE);
    }
    public Transition<Visit> planComplete(long serial,long revision,ReceptionBook.Qualification q,ReceptionBook.Presence presence,CompletionProof proof){
        var v=expected(serial,revision,Phase.SERVING);var r=operating(v,q);var s=requireStaff(v,r,presence);
        if(now()<v.due()||now()>v.activityUntil()||!v.worker().equals(s.person())||v.workerJob()!=s.jobGeneration()||!proof.completed(v,r,s,now()))throw new IllegalArgumentException("service not verified");
        var next=next(v,Phase.EXITING,0,0,-1,0,null,0,Outcome.SERVED);
        // Cash is local receivable until the shared manager/cashier lifecycle settles it. Free service does not create money.
        long fee=r.profile().fee();nextStats(v.room(),true,fee);preflightNeed(v,true);var events=new ArrayList<Event>();events.add(completionEvent(next,fee));
        if(fee>0)events.addAll(cash.planServiceEarn(r,fee).events());
        if(waste!=null)events.addAll(waste.production(r.layout().tower(),WasteBook.Source.SERVICE));
        return Transition.of(next,events);
    }
    /** No corridor stress while inside; abandoning an active service needs a verified no-purchase outcome. */
    public Transition<Visit> planAbandon(long serial,long revision,boolean voluntary,ReceptionBook.Qualification q,java.util.function.Predicate<Visit> noPurchase){
        var v=expected(serial,revision);var r=rooms.require(v.room());
        if(v.phase()==Phase.EXITING||!interrupted.contains(serial)&&!voluntary&&r.generation()==v.lease()&&rooms.operating(r,now(),q)&&!waitExpired(v))throw new IllegalArgumentException("no abandonment condition");
        if(!noPurchase.test(v))throw new IllegalArgumentException("unresolved purchase custody");
        // Trip remains authoritative. It must finish or be safely cancelled before the exit trip starts.
        nextStats(v.room(),false,0);preflightNeed(v,false);return update(v,Phase.EXITING,0,0,-1,0,null,0,Outcome.ABANDONED);
    }
    public Transition<Boolean> planExit(long serial,long revision,ReceptionBook.Presence presence){
        var v=expected(serial,revision,Phase.EXITING);requireAt(v,rooms.require(v.room()).layout().exit(),presence);
        return Transition.of(true,Event.of("service.visit.close.v1",serial,revision));
    }
    private ServiceBook.Staff requireStaff(Visit v,ServiceBook.Room r,ReceptionBook.Presence presence){
        requireAt(v,ServiceBook.stationNode(r,v.station()),presence);
        if(!rooms.staffed(r,v.station(),presence))throw new IllegalArgumentException("staff not present");var staff=rooms.staff(v.room(),v.station()).orElseThrow();if(staff.person().equals(v.person()))throw new IllegalArgumentException("customer cannot be own worker");return staff;
    }
    private void requireAt(Visit v,UUID node,ReceptionBook.Presence presence){if(!rooms.at(people.require(v.person()),node,presence))throw new IllegalArgumentException("customer not at required anchor");}
    private ServiceBook.Room operating(Visit v,ReceptionBook.Qualification q){requireUninterrupted(v);var r=rooms.require(v.room());if(r.generation()!=v.lease()||!rooms.operating(r,now(),q))throw new IllegalArgumentException("room closed/unqualified");return r;}
    private long now(){return calendar.state().orElseThrow().cursor();}
    private Visit expected(long serial,long revision,Phase... phases){journal.requirePlanning();var v=visits.get(serial);if(v==null||v.revision()!=revision||phases.length>0&&!List.of(phases).contains(v.phase()))throw new IllegalArgumentException("stale visit/phase");return v;}
    private static int size(Map<?,?> map){return map==null?0:map.size();}
    private static Visit next(Visit v,Phase p,long order,long deadline,int station,long due,UUID worker,long job,Outcome o){return new Visit(v.serial(),v.person(),v.room(),v.lease(),v.activity(),Math.addExact(v.revision(),1),p,order,deadline,station,due,worker,job,o,v.activityUntil(),v.purpose());}
    private static Transition<Visit> update(Visit v,Phase p,long order,long deadline,int station,long due,UUID worker,long job,Outcome o){var n=next(v,p,order,deadline,station,due,worker,job,o);return Transition.of(n,event("service.visit.update.v1",n));}
    private void admit(Event e){var v=decode(e);if(v.serial()!=Math.addExact(admittedThrough,1)||v.revision()!=1||v.phase()!=Phase.APPROACH)throw new IllegalStateException("visit serial gap");if(v.activity()!=Math.addExact(activityThrough.getOrDefault(v.person(),0L),1))throw new IllegalStateException("activity serial gap");activityThrough.put(v.person(),v.activity());admittedThrough=v.serial();restore(v);}
    private void restore(Visit v){if(visits.putIfAbsent(v.serial(),v)!=null||byPerson.putIfAbsent(v.person(),v.serial())!=null)throw new IllegalStateException("duplicate visit");activeByRoom.merge(v.room(),1,Math::addExact);index(v);}
    private void restoreVisit(Event e){var v=decode(e);if(v.serial()>admittedThrough||v.order()>queueThrough||activityThrough.getOrDefault(v.person(),0L)!=v.activity())throw new IllegalStateException("unadmitted visit");restore(v);}
    private void applyUpdate(Event e){var v=decode(e);var old=validateUpdate(v);if(v.outcome()==Outcome.SERVED)throw new IllegalStateException("served requires completion event");installUpdate(old,v);if(v.outcome()==Outcome.ABANDONED){addStats(v.room(),false,0);recordNeed(v,false);}}
    private void complete(Event e){var c=decodeCompletion(e);var v=c.visit();var old=validateUpdate(v);if(old.phase()!=Phase.SERVING||v.phase()!=Phase.EXITING||v.outcome()!=Outcome.SERVED||c.fee()!=rooms.stored(v.room()).profile().fee())throw new IllegalStateException("invalid service completion");installUpdate(old,v);addStats(v.room(),true,c.fee());recordNeed(v,true);}
    private Visit validateUpdate(Visit v){var old=visits.get(v.serial());if(old==null||interrupted.contains(v.serial())&&v.outcome()!=Outcome.ABANDONED||!old.person().equals(v.person())||!old.room().equals(v.room())||old.lease()!=v.lease()||old.activity()!=v.activity()||old.activityUntil()!=v.activityUntil()||old.purpose()!=v.purpose()||v.revision()!=old.revision()+1||!allowed(old.phase(),v.phase()))throw new IllegalStateException("invalid visit transition");return old;}
    private static boolean allowed(Phase a,Phase b){return a!=Phase.EXITING&&(b==Phase.EXITING||switch(a){case APPROACH->b==Phase.CORRIDOR;case CORRIDOR->b==Phase.INTERNAL;case INTERNAL->b==Phase.SERVING;default->false;});}
    private void installUpdate(Visit old,Visit v){unindex(old);if(v.phase()==Phase.EXITING)interrupted.remove(v.serial());if(v.order()>queueThrough){if(v.order()!=queueThrough+1)throw new IllegalStateException("queue order gap");queueThrough=v.order();}visits.put(v.serial(),v);index(v);}
    private void index(Visit v){indexClose(v,true);indexWake(v,true);if(v.phase()==Phase.CORRIDOR)put(corridor,v.room(),v);if(v.phase()==Phase.INTERNAL||v.phase()==Phase.SERVING)put(inside,new Station(v.room(),v.station()),v);}
    private void unindex(Visit v){indexClose(v,false);indexWake(v,false);if(v.phase()==Phase.CORRIDOR)remove(corridor,v.room(),v);if(v.phase()==Phase.INTERNAL||v.phase()==Phase.SERVING)remove(inside,new Station(v.room(),v.station()),v);}
    private void indexClose(Visit v,boolean add){
        if(v.phase()==Phase.EXITING)return;var p=rooms.stored(v.room()).profile();if(p.open()==p.close())return;
        if(add)closingTimes.merge(p.close(),1,Math::addExact);else closingTimes.compute(p.close(),(k,n)->n==1?null:n-1);
    }
    private void indexWake(Visit v,boolean add){
        long due=wake(v);changeWake(due,add);
        if(v.phase()==Phase.SERVING&&v.purpose()!=Purpose.GENERAL&&v.activityUntil()!=due)changeWake(v.activityUntil(),add);
    }
    private void changeWake(long tick,boolean add){if(tick<=0)return;if(add)wakeups.merge(tick,1,Math::addExact);else wakeups.compute(tick,(k,n)->n==1?null:n-1);}
    private static long wake(Visit v){
        if(v.phase()==Phase.SERVING)return v.due();
        if(v.phase()==Phase.CORRIDOR)return Math.min(v.deadline(),v.activityUntil());
        return beforeService(v)&&v.activityUntil()!=Long.MAX_VALUE?v.activityUntil():0;
    }
    private static <K> void put(Map<K,NavigableMap<Long,Long>> map,K key,Visit v){if(map.computeIfAbsent(key,k->new TreeMap<>()).putIfAbsent(v.order(),v.serial())!=null)throw new IllegalStateException("duplicate queue order");}
    private static <K> void remove(Map<K,NavigableMap<Long,Long>> map,K key,Visit v){var q=map.get(key);if(!q.remove(v.order(),v.serial()))throw new IllegalStateException("queue membership");if(q.isEmpty())map.remove(key);}
    private void close(Event e){long serial=n(e.fields(),0);var v=visits.get(serial);if(v==null||v.revision()!=n(e.fields(),1)||v.phase()!=Phase.EXITING)throw new IllegalStateException("invalid visit close");visits.remove(serial);byPerson.remove(v.person(),serial);activeByRoom.compute(v.room(),(k,c)->c==1?null:c-1);}
    private Stats nextStats(UUID room,boolean served,long fee){var old=stats.getOrDefault(room,new Stats(0,0,0));return new Stats(Math.addExact(old.served(),served?1:0),Math.addExact(old.abandoned(),served?0:1),Math.addExact(old.earned(),fee));}
    private void addStats(UUID room,boolean served,long fee){stats.put(room,nextStats(room,served,fee));}
    public NeedStats needStats(UUID person,ServiceBook.Kind kind){journal.requireHealthy();return storedNeed(person,kind);}
    private NeedStats storedNeed(UUID person,ServiceBook.Kind kind){var byKind=needs.get(person);return byKind==null?new NeedStats(0,0,0):byKind.getOrDefault(kind,new NeedStats(0,0,0));}
    private NeedStats nextNeed(UUID person,ServiceBook.Kind kind,long fulfilled,long abandoned,long unadmitted){
        var old=storedNeed(person,kind);return new NeedStats(Math.addExact(old.fulfilled(),fulfilled),Math.addExact(old.abandoned(),abandoned),Math.addExact(old.unadmitted(),unadmitted));
    }
    private void updateNeed(UUID person,ServiceBook.Kind kind,long fulfilled,long abandoned,long unadmitted){putNeed(person,kind,nextNeed(person,kind,fulfilled,abandoned,unadmitted));}
    private void preflightNeed(Visit v,boolean fulfilled){if(v.purpose()==Purpose.NEED)nextNeed(v.person(),rooms.stored(v.room()).profile().kind(),fulfilled?1:0,fulfilled?0:1,0);}
    private NeedStats putNeed(UUID person,ServiceBook.Kind kind,NeedStats s){return needs.computeIfAbsent(person,id->new EnumMap<>(ServiceBook.Kind.class)).put(kind,s);}
    private void recordNeed(Visit v,boolean fulfilled){if(v.purpose()==Purpose.NEED)updateNeed(v.person(),rooms.stored(v.room()).profile().kind(),fulfilled?1:0,fulfilled?0:1,0);}
    /** No admission means no room visit, no revenue and no invented direct negative room outcome. */
    public List<Event> planMissedNeed(UUID person,UUID room){
        journal.requirePlanning();var p=people.require(person);var r=rooms.require(room);
        if(p.depth()!=PersonRegistry.Depth.PERSISTENT||r.profile().kind()==ServiceBook.Kind.HOTEL_OPERATOR)throw new IllegalArgumentException("scheduled need target");
        nextNeed(person,r.profile().kind(),0,0,1);return List.of(Event.of("service.need.missed.v1",person,room));
    }
    private void missedNeed(Event e){var f=e.fields();updateNeed(id(f,0),rooms.stored(id(f,1)).profile().kind(),0,0,1);}
    private void restoreNeed(Event e){var f=e.fields();if(putNeed(id(f,0),ServiceBook.Kind.valueOf(f.get(1)),new NeedStats(n(f,2),n(f,3),n(f,4)))!=null)throw new IllegalStateException("duplicate need stats");}
    /** Explicit owner closure paired with actual visitor retirement; no growing history for transient identities. */
    public List<Event> retirementEvents(UUID person){journal.requirePlanning();if(hasVisit(person))throw new IllegalArgumentException("open visit");Long last=activityThrough.get(person);return last==null?List.of():List.of(Event.of("service.visit.forget.v1",person,last));}
    private void forget(Event e){var f=e.fields();UUID p=id(f,0);if(byPerson.containsKey(p)||!activityThrough.remove(p,n(f,1)))throw new IllegalStateException("invalid activity retirement");}
    private void restoreActivity(Event e){var f=e.fields();long gen=n(f,1);if(gen<1||activityThrough.putIfAbsent(id(f,0),gen)!=null)throw new IllegalStateException("duplicate activity generation");}
    public int retainedActivityOwners(){journal.requireHealthy();return activityThrough.size();}
    private void restoreMeta(Event e){admittedThrough=n(e.fields(),0);queueThrough=n(e.fields(),1);if(admittedThrough<0||queueThrough<0)throw new IllegalStateException("visit watermark");}
    private void restoreStats(Event e){var f=e.fields();if(stats.putIfAbsent(id(f,0),new Stats(n(f,1),n(f,2),n(f,3)))!=null)throw new IllegalStateException("duplicate stats");}
    public void validateRestored(){journal.requireHealthy();for(var v:visits.values()){people.require(v.person());var r=rooms.require(v.room());if(v.lease()!=r.generation()||v.station()>=r.layout().stations().size())throw new IllegalStateException("orphan visit");}for(var e:stats.entrySet())rooms.require(e.getKey());for(UUID id:activityThrough.keySet())people.require(id);for(UUID id:needs.keySet())if(people.require(id).depth()!=PersonRegistry.Depth.PERSISTENT)throw new IllegalStateException("nonpersistent need stats");}
    private void validateFrame(List<Event> frame){
        validateRetirementFrame(frame);validateScheduledFrame(frame);
        var complete=frame.stream().filter(e->e.kind().equals("service.visit.complete.v1")).map(ServiceVisits::decodeCompletion).toList();
        var credit=frame.stream().filter(e->e.kind().equals("cash.service.earn.v1")).toList();
        if(complete.isEmpty()&&credit.isEmpty())return;
        if(complete.size()!=1)throw new IllegalArgumentException("one completion per frame");var c=complete.getFirst();var r=rooms.stored(c.visit().room());
        var old=validateUpdate(c.visit());
        if(old.phase()!=Phase.SERVING||c.visit().phase()!=Phase.EXITING||c.visit().outcome()!=Outcome.SERVED||c.fee()!=r.profile().fee()||credit.size()!=(c.fee()>0?1:0))throw new IllegalArgumentException("service fee mismatch");
        if(c.fee()>0&&!cash.matchesServiceEarn(credit.getFirst(),r,c.fee()))throw new IllegalArgumentException("service outcome/earn mismatch");
        if(waste!=null&&!waste.production(r.layout().tower(),WasteBook.Source.SERVICE).equals(WasteBook.productionEvents(frame)))throw new IllegalArgumentException("service outcome/waste mismatch");
    }
    private void validateScheduledFrame(List<Event> frame){
        var scheduled=frame.stream().filter(e->e.kind().equals("service.visit.begin.v1")).map(ServiceVisits::decode).filter(v->v.purpose()!=Purpose.GENERAL).toList();
        var missed=frame.stream().filter(e->e.kind().equals("service.need.missed.v1")).toList();
        if(scheduled.size()+missed.size()>1)throw new IllegalArgumentException("one scheduled activity result per occurrence");
        long wakes=frame.stream().filter(e->e.kind().equals("schedule.wake.v1")&&e.fields().get(3).equals(ScheduleBook.Outcome.ACTIVITY_ADMITTED.name())).count();
        if(wakes!=scheduled.size())throw new IllegalArgumentException("scheduled visit requires matching agenda admission");
        if(!scheduled.isEmpty())validateScheduledVisit(scheduled.getFirst(),frame);
        if(!missed.isEmpty())validateMissedNeed(missed.getFirst(),frame);
    }
    private void validateScheduledVisit(Visit v,List<Event> frame){
        var kind=v.purpose()==Purpose.NEED?ScheduleBook.Kind.SERVICE_NEED:ScheduleBook.Kind.SERVICE_OPTIONAL;
        if(!schedules.matchesServiceWake(v.person(),v.room(),kind,v.activityUntil(),ScheduleBook.Outcome.ACTIVITY_ADMITTED,frame))throw new IllegalArgumentException("scheduled visit target/window mismatch");
    }
    private void validateMissedNeed(Event e,List<Event> frame){
        var f=e.fields();if(!schedules.matchesServiceWake(id(f,0),id(f,1),ScheduleBook.Kind.SERVICE_NEED,0,ScheduleBook.Outcome.MISSED_WINDOW,frame))throw new IllegalArgumentException("missed need requires final matching agenda outcome");
    }
    private void validateRetirementFrame(List<Event> frame){
        for(Event e:frame){
            if(e.kind().equals("service.visit.forget.v1")){
                UUID p=id(e.fields(),0);long matches=frame.stream().filter(v->v.kind().equals("person.managed.retire.v1")&&id(v.fields(),0).equals(p)).count();
                if(matches!=1||byPerson.containsKey(p))throw new IllegalArgumentException("activity retirement requires person closure");
            }
            if(e.kind().equals("person.managed.retire.v1")){
                UUID p=id(e.fields(),0);if(byPerson.containsKey(p))throw new IllegalArgumentException("open visit blocks person retirement");
                if(activityThrough.containsKey(p)&&frame.stream().noneMatch(v->v.kind().equals("service.visit.forget.v1")&&id(v.fields(),0).equals(p)))throw new IllegalArgumentException("activity history closure missing");
            }
        }
    }
    private static Event event(String kind,Visit v){
        var base=Event.of(kind,v.serial(),v.person(),v.room(),v.lease(),v.activity(),v.revision(),v.phase(),v.order(),v.deadline(),v.station(),v.due(),v.worker()==null?"":v.worker(),v.workerJob(),v.outcome());
        if(v.activityUntil()==Long.MAX_VALUE)return base;
        var fields=new ArrayList<>(base.fields());fields.add(Long.toString(v.activityUntil()));fields.add(v.purpose().name());return new Event(kind,fields);
    }
    private static Event completionEvent(Visit v,long fee){var fields=new ArrayList<>(event("service.visit.complete.v1",v).fields());fields.add(Long.toString(fee));return new Event("service.visit.complete.v1",fields);}
    private static Completion decodeCompletion(Event e){return new Completion(decode(e),n(e.fields(),e.fields().size()-1));}
    private static Visit decode(Event e){var f=e.fields();int base=e.kind().equals("service.visit.complete.v1")?15:14;if(f.size()!=base&&f.size()!=base+2)throw new IllegalArgumentException("service visit payload");boolean scheduled=f.size()==base+2;return new Visit(n(f,0),id(f,1),id(f,2),n(f,3),n(f,4),n(f,5),Phase.valueOf(f.get(6)),n(f,7),n(f,8),Math.toIntExact(n(f,9)),n(f,10),f.get(11).isEmpty()?null:id(f,11),n(f,12),Outcome.valueOf(f.get(13)),scheduled?n(f,14):Long.MAX_VALUE,scheduled?Purpose.valueOf(f.get(15)):Purpose.GENERAL);}
    private static UUID id(List<String> f,int i){return UUID.fromString(f.get(i));}private static long n(List<String> f,int i){return Long.parseLong(f.get(i));}
    private Stream<Event> needSnapshot(){return needs.entrySet().stream().flatMap(p->p.getValue().entrySet().stream().map(e->Event.of("snapshot.service.need.v1",p.getKey(),e.getKey(),e.getValue().fulfilled(),e.getValue().abandoned(),e.getValue().unadmitted())));}
    private Stream<Event> snapshot(){return Stream.of(Stream.of(Event.of("snapshot.service.visit.meta.v1",admittedThrough,queueThrough)),activityThrough.entrySet().stream().map(e->Event.of("snapshot.service.activity.v1",e.getKey(),e.getValue())),visits.values().stream().map(v->event("snapshot.service.visit.v1",v)),stats.entrySet().stream().map(e->Event.of("snapshot.service.stats.v1",e.getKey(),e.getValue().served(),e.getValue().abandoned(),e.getValue().earned())),interrupted.stream().map(id->Event.of("snapshot.service.interrupt.v1",id,visits.get(id).revision())),needSnapshot()).flatMap(s->s);}
}
