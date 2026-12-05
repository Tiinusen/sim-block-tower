package com.simblocktower.foundation.business;

import com.simblocktower.foundation.calendar.CalendarTimeline;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import java.util.*;
import java.util.stream.Stream;

/** Scoped external demand/return obligation. ServiceVisits alone owns activity, result and fee. */
public final class ServiceDemand {
    public record Offer(UUID entrance,String name,PopulationLifecycle.ArrivalProof access){public Offer(UUID entrance,String name){this(entrance,name,PopulationLifecycle.NO_SPECIAL_PROOF);}public Offer{Objects.requireNonNull(access);Objects.requireNonNull(entrance);if(name==null||name.isBlank()||name.length()>128)throw new IllegalArgumentException("visitor name");}}
    @FunctionalInterface public interface Admission {Optional<Offer> offer(ServiceBook.Room room,long now);}
    @FunctionalInterface public interface ReturnPermission {boolean mayReturn(Person p,Node entrance);}
    public record Ports(Admission admission,ReturnPermission returning,PopulationLifecycle.ClosurePort departure){public Ports{Objects.requireNonNull(admission);Objects.requireNonNull(returning);Objects.requireNonNull(departure);}}
    public record Pending(UUID room,UUID person,UUID entrance,long visit){}
    public record Step(boolean progressed,String reason){}
    private final JournalEngine journal;private final ServiceBook rooms;private final ServiceVisits visits;private final PersonRegistry people;private final TripCoordinator trips;private final RouteNetwork routes;private final CalendarTimeline calendar;private final PopulationLifecycle population;
    private final NavigableMap<UUID,Pending> pending=new TreeMap<>();private final Map<UUID,Pending> byPerson=new HashMap<>();
    private UUID retiring;
    public ServiceDemand(JournalEngine j,ServiceBook rooms,ServiceVisits visits,PersonRegistry people,TripCoordinator trips,RouteNetwork routes,CalendarTimeline calendar,PopulationLifecycle population){
        journal=j;this.rooms=rooms;this.visits=visits;this.people=people;this.trips=trips;this.routes=routes;this.calendar=calendar;this.population=population;
        j.registerModule(new CheckpointModule("service-demand-v1",Map.of("service.demand.admit.v1",this::install,"service.demand.release.v1",this::release),Map.of("snapshot.service.demand.v1",this::install),this::snapshot));j.registerTransactionValidator(this::validateFrame);
    }
    public int activeCount(){journal.requireHealthy();return pending.size();}
    public Optional<Pending> pending(UUID room){journal.requireHealthy();return Optional.ofNullable(pending.get(room));}
    public boolean ownsReturn(UUID person,UUID entrance){journal.requireHealthy();var a=byPerson.get(person);return a!=null&&a.entrance().equals(entrance);}
    public boolean busy(UUID person){journal.requireHealthy();return byPerson.containsKey(person);}
    public boolean blocksRetirement(UUID person){return busy(person)&&!person.equals(retiring);}
    public Optional<UUID> next(UUID after){journal.requireHealthy();if(pending.isEmpty())return Optional.empty();var id=after==null?pending.firstKey():pending.higherKey(after);return Optional.of(id==null?pending.firstKey():id);}
    /** One outstanding generated visitor per room. Demand cadence and names are explicit policy, not hardcoded balancing. */
    public Transition<Step> planIntake(UUID room,ReceptionBook.Qualification q,Ports ports,Set<Mode> modes,int budget){
        journal.requirePlanning();if(pending.containsKey(room)||!visits.admissionAvailable(room,q))return waitFor("INTAKE_UNAVAILABLE");
        var r=rooms.require(room);var offer=ports.admission().offer(r,calendar.state().orElseThrow().cursor());if(offer.isEmpty())return waitFor("NO_EXTERNAL_DEMAND");
        var o=offer.get();var entry=routes.node(o.entrance()).orElse(null);
        if(entry==null||entry.kind()!=NodeKind.ENTRANCE||!entry.tower().equals(r.layout().tower())||entry.id().equals(r.layout().corridor()))return waitFor("INVALID_VISITOR_ENTRANCE");
        try{
            var arrival=population.planVisitorArrival(o.name(),entry.id(),r.layout().corridor(),r.layout().exit(),modes,budget,PopulationLifecycle.ArrivalPurpose.SERVICE,o.access());
            var visit=visits.planBeginNew(room,arrival.value(),q);
            var a=new Pending(room,arrival.value(),entry.id(),visit.value().serial());var events=new ArrayList<>(arrival.events());events.addAll(visit.events());events.add(event("service.demand.admit.v1",a));
            return Transition.of(new Step(true,"EXTERNAL_VISIT_ADMITTED"),events);
        }catch(PopulationLifecycle.ArrivalUnavailable ex){return waitFor(ex.getMessage());}catch(TripCoordinator.NoRoute|RoutePlanner.BudgetExceeded ex){return waitFor("EXTERNAL_ROUTE_UNAVAILABLE");}
    }
    /** Service exit is not departure from the world. Continue through ordinary route/custody authority. */
    public Transition<Step> planDeparture(UUID room,Ports ports,Set<Mode> modes,int budget){
        journal.requirePlanning();var a=pending.get(room);if(a==null)return waitFor("NO_PENDING_VISITOR");var p=people.require(a.person());
        if(visits.hasVisit(p.id())||trips.trip(p.id()).isPresent())return waitFor("ACTIVITY_OR_TRIP_ACTIVE");
        boolean retained=p.depth()==Depth.PERSISTENT||p.job().type()!=Employment.UNEMPLOYED;
        if(retained&&!population.requiresSourceReturn(p.id()))return Transition.of(new Step(true,"PERSON_RETAINED"),releaseEvent(a));
        if(!p.anchor().equals(a.entrance()))return returnTrip(a,p,ports,modes,budget);
        if(retained)return retainedExit(a,p,ports);
        return retire(a,p,ports);
    }
    private Transition<Step> returnTrip(Pending a,Person p,Ports ports,Set<Mode> modes,int budget){
        if(!trips.canStart(p.id())||p.body().state()!=BodyState.NONE&&!people.authorizes(p.id(),p.body().entity(),p.body().generation())||!ports.returning().mayReturn(p,routes.node(a.entrance()).orElseThrow()))return waitFor("RETURN_AUTHORITY_UNAVAILABLE");
        try{var trip=trips.planStart(p.id(),p.revision(),a.entrance(),modes,budget);return new Transition<>(trip.events(),new Step(true,"EXTERNAL_RETURN_STARTED"),trip.afterInstall());}
        catch(TripCoordinator.NoRoute|RoutePlanner.BudgetExceeded ex){return waitFor("EXTERNAL_RETURN_UNAVAILABLE");}
    }
    private Transition<Step> retainedExit(Pending a,Person p,Ports ports){
        var exit=population.planRetainedSourceExit(p,ports.departure());if(exit.isEmpty())return waitFor("RETAINED_SOURCE_EXIT_UNVERIFIED");
        var events=new ArrayList<>(exit.get());events.add(releaseEvent(a));return Transition.of(new Step(true,"RETAINED_SOURCE_EXIT"),events);
    }
    private Transition<Step> retire(Pending a,Person p,Ports ports){
        retiring=p.id();try{
            if(!population.retirementReady(p)||!ports.departure().allClosed(p))return waitFor("EXTERNAL_DEPARTURE_UNVERIFIED");
            var retirement=population.planRetireVisitor(p.id(),p.revision(),p::equals);var events=new ArrayList<>(retirement.events());events.add(releaseEvent(a));
            return new Transition<>(events,new Step(true,"EXTERNAL_VISITOR_RETIRED"),retirement.afterInstall());
        }finally{retiring=null;}
    }
    private void validateFrame(List<Event> frame){
        for(var e:frame){
            if(e.kind().equals("service.demand.admit.v1"))validateAdmission(e,frame);
            if(e.kind().equals("person.managed.retire.v1")){var a=byPerson.get(UUID.fromString(e.fields().getFirst()));if(a!=null&&!frame.contains(releaseEvent(a)))throw new IllegalArgumentException("external visitor retirement must release demand obligation");}
        }
    }
    private void validateAdmission(Event e,List<Event> frame){
        var f=e.fields();String room=f.get(0),person=f.get(1),entrance=f.get(2),visit=f.get(3);String destination=rooms.stored(UUID.fromString(room)).layout().corridor().toString();
        if(frame.stream().noneMatch(x->x.kind().equals("person.managed.create.v1")&&x.fields().get(0).equals(person)&&x.fields().get(3).equals(entrance))||frame.stream().noneMatch(x->x.kind().equals("trip.start.v1")&&x.fields().get(0).equals(person)&&x.fields().get(1).equals("1")&&x.fields().get(2).equals(destination))||frame.stream().noneMatch(x->x.kind().equals("service.visit.begin.v1")&&x.fields().get(0).equals(visit)&&x.fields().get(1).equals(person)&&x.fields().get(2).equals(room)))throw new IllegalArgumentException("external demand requires atomic person, trip and visit");
    }
    public void validateRestored(){journal.requireHealthy();for(var a:pending.values()){var p=people.require(a.person());var r=rooms.require(a.room());if(!p.id().equals(PersonRegistry.managedId(p.id().getLeastSignificantBits()))||!routes.node(a.entrance()).filter(n->n.kind()==NodeKind.ENTRANCE&&n.tower().equals(r.layout().tower())).isPresent()||a.visit()<1||a.visit()>visits.admittedThrough()||visits.visit(a.visit()).filter(v->!v.person().equals(p.id())||!v.room().equals(a.room())).isPresent())throw new IllegalStateException("invalid external demand reference");}}
    private static Transition<Step> waitFor(String reason){return Transition.done(new Step(false,reason));}
    private static Event event(String kind,Pending a){return Event.of(kind,a.room(),a.person(),a.entrance(),a.visit());}
    private static Event releaseEvent(Pending a){return Event.of("service.demand.release.v1",a.room(),a.person());}
    private void install(Event e){var f=e.fields();var a=new Pending(UUID.fromString(f.get(0)),UUID.fromString(f.get(1)),UUID.fromString(f.get(2)),Long.parseLong(f.get(3)));if(pending.putIfAbsent(a.room(),a)!=null||byPerson.putIfAbsent(a.person(),a)!=null)throw new IllegalStateException("duplicate external demand");}
    private void release(Event e){var f=e.fields();var a=pending.get(UUID.fromString(f.get(0)));if(a==null||!a.person().equals(UUID.fromString(f.get(1))))throw new IllegalStateException("invalid external demand release");pending.remove(a.room());byPerson.remove(a.person());}
    private Stream<Event> snapshot(){return pending.values().stream().map(a->event("snapshot.service.demand.v1",a));}
}
