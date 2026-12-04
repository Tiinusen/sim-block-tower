package com.simblocktower.foundation.person;

import com.simblocktower.foundation.core.Ids.TowerId;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import java.util.*;
import java.util.stream.Stream;

/** One outstanding external applicant per reception. Identity and route are owned by existing registries. */
public final class ApplicantArrivals {
    /** Trusted server admission policy: only a currently admissible entrance/name, not an arrival or body proof. */
    public record Offer(UUID entrance,String name,PopulationLifecycle.ArrivalProof access){public Offer(UUID entrance,String name){this(entrance,name,PopulationLifecycle.NO_SPECIAL_PROOF);}public Offer{Objects.requireNonNull(access);Objects.requireNonNull(entrance);if(name==null||name.isBlank()||name.length()>128)throw new IllegalArgumentException("applicant name");}}
    public record Pending(TowerId tower,UUID reception,UUID person,UUID entrance,UUID section,boolean returning){}
    @FunctionalInterface public interface OrderMatch {boolean matches(TowerId tower,UUID reception,UUID section);}
    public interface Departure {boolean mayReturn(Pending a,PersonRegistry.Person p);boolean departed(Pending a,PersonRegistry.Person p);}
    public record Step(boolean progressed,String reason){}
    private final JournalEngine journal;
    private final PersonRegistry people;
    private final PopulationLifecycle population;
    private final TripCoordinator trips;
    private final RouteNetwork routes;
    private final NavigableMap<UUID,Pending> byReception=new TreeMap<>();private final Map<UUID,Pending> byPerson=new HashMap<>();
    private final java.util.function.Predicate<UUID> needsApplicant;private final OrderMatch orderMatch;private UUID retiring;
    public ApplicantArrivals(JournalEngine j,PersonRegistry p,TripCoordinator t,RouteNetwork r,PopulationLifecycle population,java.util.function.Predicate<UUID> needsApplicant,OrderMatch orderMatch){
        journal=j;people=p;trips=t;routes=r;this.population=population;this.needsApplicant=Objects.requireNonNull(needsApplicant);this.orderMatch=Objects.requireNonNull(orderMatch);
        j.registerModule(new CheckpointModule("applicant-arrivals-v1",Map.of("applicant.admit.v1",this::install,"applicant.release.v1",this::release,"applicant.return.v1",this::markReturning),Map.of("snapshot.applicant.v1",this::install),this::snapshot));
        j.registerTransactionValidator(this::validateFrame);
    }
    public Optional<Pending> pending(UUID reception){journal.requireHealthy();return Optional.ofNullable(byReception.get(reception));}
    public boolean busy(UUID person){journal.requireHealthy();return byPerson.containsKey(person);}
    public boolean permitsRecruitment(UUID person){journal.requireHealthy();var a=byPerson.get(person);return a==null||!a.returning();}
    public boolean blocksRetirement(UUID person){return busy(person)&&!person.equals(retiring);}
    public int activeCount(){journal.requireHealthy();return byReception.size();}
    public Optional<Pending> next(UUID after){journal.requireHealthy();if(byReception.isEmpty())return Optional.empty();var id=after==null?byReception.firstKey():byReception.higherKey(after);return Optional.of(byReception.get(id==null?byReception.firstKey():id));}
    /** Called only after both candidate pools were exhausted, from a current unfilled order. */
    public Transition<Step> planDemand(TowerId tower,UUID reception,UUID section,java.util.function.Supplier<Optional<Offer>> policy,Set<Mode> modes,int budget){
        journal.requirePlanning();if(!orderMatch.matches(tower,reception,section)||!needsApplicant.test(section))return waitFor("NO_CREW_DEMAND");var prior=byReception.get(reception);
        if(prior!=null){if(!prior.tower().equals(tower))throw new IllegalArgumentException("applicant tower mismatch");return prior.returning()?waitFor("APPLICANT_RETURNING"):continuePending(prior,modes,budget);}
        var offer=policy.get();if(offer.isEmpty())return waitFor("ADMISSION_NOT_AVAILABLE");
        var o=offer.get();var entry=routes.node(o.entrance()).orElse(null);var target=routes.node(reception).orElse(null);
        if(entry==null||target==null||!entry.tower().equals(tower)||!target.tower().equals(tower)||entry.kind()!=NodeKind.ENTRANCE||entry.id().equals(reception))return waitFor("INVALID_APPLICANT_ENTRANCE");
        try{
            var arrival=population.planVisitorArrival(o.name(),entry.id(),reception,reception,modes,budget,PopulationLifecycle.ArrivalPurpose.APPLICANT,o.access());
            var events=new ArrayList<>(arrival.events());events.add(event("applicant.admit.v1",new Pending(tower,reception,arrival.value(),entry.id(),section,false)));
            return Transition.of(new Step(true,"APPLICANT_ADMITTED"),events);
        }catch(PopulationLifecycle.ArrivalUnavailable ex){return waitFor(ex.getMessage());}catch(TripCoordinator.NoRoute|RoutePlanner.BudgetExceeded ex){return waitFor("APPLICANT_ROUTE_UNAVAILABLE");}
    }
    private Transition<Step> continuePending(Pending a,Set<Mode> modes,int budget){
        var p=people.require(a.person());
        if(p.job().type()==PersonRegistry.Employment.TOWER)return Transition.of(new Step(true,"APPLICANT_EMPLOYED"),releaseEvent(a));
        if(trips.trip(p.id()).isPresent()||p.anchor().equals(a.reception())||!trips.canStart(p.id())||!bodyCurrent(p))return waitFor("APPLICANT_PENDING");
        try{var trip=trips.planStart(p.id(),p.revision(),a.reception(),modes,budget);return new Transition<>(trip.events(),new Step(true,"APPLICANT_TRIP_RESTARTED"),trip.afterInstall());}
        catch(TripCoordinator.NoRoute|RoutePlanner.BudgetExceeded ex){return waitFor("APPLICANT_ROUTE_UNAVAILABLE");}
    }
    private boolean bodyCurrent(PersonRegistry.Person p){return p.body().state()==PersonRegistry.BodyState.NONE||people.authorizes(p.id(),p.body().entity(),p.body().generation());}
    /** Release in the same frame as recruitment. No new person or route event. */
    public List<Event> recruitmentEvents(UUID person){journal.requirePlanning();var a=byPerson.get(person);return a==null?List.of():List.of(releaseEvent(a));}
    /** Bound to the initiating vacancy; an independent sweep survives order close or supersession. */
    public Transition<Step> planSweep(UUID reception,Departure proof,TripCoordinator.RecoveryPort recovery,Set<Mode> modes,int budget){
        journal.requirePlanning();var a=byReception.get(reception);if(a==null)return waitFor("NO_PENDING_APPLICANT");var p=people.require(a.person());
        if(p.job().type()==PersonRegistry.Employment.TOWER&&trips.trip(p.id()).isEmpty())return Transition.of(new Step(true,"APPLICANT_EMPLOYED"),releaseEvent(a));
        if(!a.returning())return needsApplicant.test(a.section())?waitFor("CREW_DEMAND_ACTIVE"):Transition.of(new Step(true,"APPLICANT_RETURN_REQUESTED"),Event.of("applicant.return.v1",a.reception(),a.person()));
        return returnStep(a,p,proof,recovery,modes,budget);
    }
    private Transition<Step> returnStep(Pending a,PersonRegistry.Person p,Departure proof,TripCoordinator.RecoveryPort recovery,Set<Mode> modes,int budget){
        var trip=trips.trip(p.id()).orElse(null);
        if(trip!=null)return tryCancelInbound(a,p,trip,proof,recovery);
        if(p.depth()==PersonRegistry.Depth.PERSISTENT||p.job().type()!=PersonRegistry.Employment.UNEMPLOYED)return Transition.of(new Step(true,"APPLICANT_RETAINED"),releaseEvent(a));
        if(p.anchor().equals(a.entrance())){var result=planDeparted(p.id(),v->proof.departed(a,v));return new Transition<>(result.events(),new Step(result.value(),result.value()?"APPLICANT_DEPARTED":"APPLICANT_DEPARTURE_UNVERIFIED"),result.afterInstall());}
        if(!trips.canStart(p.id())||!bodyCurrent(p)||!proof.mayReturn(a,p))return waitFor("APPLICANT_RETURN_UNVERIFIED");
        try{var next=trips.planStart(p.id(),p.revision(),a.entrance(),modes,budget);return new Transition<>(next.events(),new Step(true,"APPLICANT_RETURN_STARTED"),next.afterInstall());}
        catch(TripCoordinator.NoRoute|RoutePlanner.BudgetExceeded ex){return waitFor("APPLICANT_RETURN_ROUTE_UNAVAILABLE");}
    }
    private Transition<Step> tryCancelInbound(Pending a,PersonRegistry.Person p,TripCoordinator.Trip trip,Departure proof,TripCoordinator.RecoveryPort recovery){
        if(recovery==null||!trip.destination().equals(a.reception())||!proof.mayReturn(a,p))return waitFor("APPLICANT_TRIP_ACTIVE");
        var result=trips.planCancelIfSafe(trip,recovery);return result.events().isEmpty()?waitFor("APPLICANT_TRIP_ACTIVE"):new Transition<>(result.events(),new Step(true,"APPLICANT_INBOUND_CANCELLED"),result.afterInstall());
    }
    /** Explicit outside departure, atomically retiring the light identity and releasing the obligation. */
    public Transition<Boolean> planDeparted(UUID person,PopulationLifecycle.ClosurePort proof){
        journal.requirePlanning();var a=byPerson.get(person);if(a==null)return Transition.done(false);var p=people.require(person);
        if(!p.anchor().equals(a.entrance()))return Transition.done(false);
        retiring=person;try{
            if(!population.retirementReady(p)||!proof.allClosed(p))return Transition.done(false);
            var retirement=population.planRetireVisitor(person,p.revision(),p::equals);var events=new ArrayList<>(retirement.events());events.add(releaseEvent(a));
            return new Transition<>(events,true,retirement.afterInstall());
        }finally{retiring=null;}
    }
    private void validateFrame(List<Event> frame){
        for(var e:frame){
            if(e.kind().equals("person.managed.retire.v1")){var a=byPerson.get(UUID.fromString(e.fields().getFirst()));if(a!=null&&!frame.contains(releaseEvent(a)))throw new IllegalArgumentException("applicant retirement requires release");}
            if(e.kind().equals("applicant.admit.v1"))validateAdmission(e,frame);
        }
    }
    private static void validateAdmission(Event e,List<Event> frame){
            var f=e.fields();String person=f.get(2),entrance=f.get(3),reception=f.get(1);
            if(frame.stream().noneMatch(x->x.kind().equals("person.managed.create.v1")&&x.fields().get(0).equals(person)&&x.fields().get(3).equals(entrance)&&x.fields().get(2).equals("VISITOR"))||frame.stream().noneMatch(x->x.kind().equals("trip.start.v1")&&x.fields().get(0).equals(person)&&x.fields().get(1).equals("1")&&x.fields().get(2).equals(reception))||frame.stream().noneMatch(x->x.kind().equals("person.update.v1")&&x.fields().get(0).equals(person)&&x.fields().get(3).equals(entrance)&&x.fields().get(10).equals("1")&&x.fields().get(11).equals("1")))throw new IllegalArgumentException("applicant requires atomic admission and trip");
    }
    public void validateRestored(){journal.requireHealthy();for(var a:byReception.values()){var p=people.require(a.person());if(!orderMatch.matches(a.tower(),a.reception(),a.section())||!p.id().equals(PersonRegistry.managedId(p.id().getLeastSignificantBits()))||!routes.node(a.entrance()).filter(n->n.kind()==NodeKind.ENTRANCE&&n.tower().equals(a.tower())).isPresent()||!routes.node(a.reception()).filter(n->n.tower().equals(a.tower())).isPresent())throw new IllegalStateException("invalid applicant reference");}}
    private static Transition<Step> waitFor(String reason){return Transition.done(new Step(false,reason));}
    private static Event event(String kind,Pending a){return Event.of(kind,a.tower().value(),a.reception(),a.person(),a.entrance(),a.section(),a.returning());}
    private static Event releaseEvent(Pending a){return Event.of("applicant.release.v1",a.reception(),a.person());}
    private void install(Event e){var f=e.fields();var a=new Pending(new TowerId(UUID.fromString(f.get(0))),UUID.fromString(f.get(1)),UUID.fromString(f.get(2)),UUID.fromString(f.get(3)),UUID.fromString(f.get(4)),Boolean.parseBoolean(f.get(5)));if(byReception.putIfAbsent(a.reception(),a)!=null||byPerson.putIfAbsent(a.person(),a)!=null)throw new IllegalStateException("duplicate applicant");}
    private void markReturning(Event e){var f=e.fields();var a=byReception.get(UUID.fromString(f.get(0)));if(a==null||a.returning()||!a.person().equals(UUID.fromString(f.get(1))))throw new IllegalStateException("invalid applicant return");var next=new Pending(a.tower(),a.reception(),a.person(),a.entrance(),a.section(),true);byReception.put(a.reception(),next);byPerson.put(a.person(),next);}
    private void release(Event e){var f=e.fields();var a=byReception.get(UUID.fromString(f.get(0)));if(a==null||!a.person().equals(UUID.fromString(f.get(1))))throw new IllegalStateException("applicant release mismatch");byReception.remove(a.reception());byPerson.remove(a.person());}
    private Stream<Event> snapshot(){return byReception.values().stream().map(a->event("snapshot.applicant.v1",a));}
}
