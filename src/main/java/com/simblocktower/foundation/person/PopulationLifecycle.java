package com.simblocktower.foundation.person;

import com.simblocktower.foundation.journal.*;
import java.util.UUID;

/** Only retire a light visitor when all owners explicitly confirm closure. No time-to-live deletion. */
public final class PopulationLifecycle {
    /** Future integrated owner checks visit outcome, financial custody, security, queues, relationships and physical stale-body gate. */
    @FunctionalInterface public interface ClosurePort {boolean allClosed(PersonRegistry.Person visitor);}
    private final JournalEngine journal;
    private final PersonRegistry people;
    private final TripCoordinator trips;
    private final ScheduleBook schedules;
    public PopulationLifecycle(JournalEngine journal,PersonRegistry people,TripCoordinator trips,ScheduleBook schedules){
        this.journal=journal;this.people=people;this.trips=trips;this.schedules=schedules;
    }
    private java.util.function.Predicate<UUID> registeredObligation=id->false;
    private boolean installed;
    private java.util.function.Function<UUID,java.util.List<Event>> retirementEvents=id->java.util.List.of();
    public void installObligationGuard(java.util.function.Predicate<UUID> guard){journal.checkThread();if(installed)throw new IllegalStateException("obligation guard installed");registeredObligation=java.util.Objects.requireNonNull(guard);installed=true;}
    public void installRetirementEvents(java.util.function.Function<UUID,java.util.List<Event>> events){journal.checkThread();retirementEvents=java.util.Objects.requireNonNull(events);}
    public enum ArrivalPurpose { SERVICE, HOTEL, APPLICANT }
    /** Trusted server observation for this source revision and logical admission tick; default denies special access. */
    @FunctionalInterface public interface ArrivalProof {boolean current(UUID entrance,long revision,long tick);}
    public static final ArrivalProof NO_SPECIAL_PROOF=(e,r,t)->false;
    public static final class ArrivalUnavailable extends RuntimeException {public ArrivalUnavailable(String reason){super(reason);}}
    @FunctionalInterface public interface ArrivalGate {
        java.util.List<Event> plan(UUID entrance,UUID person,ArrivalPurpose purpose,ArrivalProof proof);
        default boolean mustReturn(UUID person){return false;}
        default java.util.List<Event> planRetainedExit(PersonRegistry.Person person){return java.util.List.of();}
    }
    private ArrivalGate arrivalGate=(e,p,k,q)->java.util.List.of();
    public void installArrivalGate(ArrivalGate gate){journal.checkThread();arrivalGate=java.util.Objects.requireNonNull(gate);}
    /** New visitor and first route are one frame, never a body spawn or arrival proof. */
    public Transition<UUID> planVisitorArrival(String name,UUID entrance,UUID destination,UUID departure,java.util.Set<com.simblocktower.foundation.navigation.RouteNetwork.Mode> modes,int budget){
        return planVisitorArrival(name,entrance,destination,departure,modes,budget,null,NO_SPECIAL_PROOF);
    }
    public Transition<UUID> planVisitorArrival(String name,UUID entrance,UUID destination,UUID departure,java.util.Set<com.simblocktower.foundation.navigation.RouteNetwork.Mode> modes,int budget,ArrivalPurpose purpose,ArrivalProof proof){
        journal.requirePlanning();trips.requireRoute(departure,entrance,modes,budget);if(!destination.equals(departure))trips.requireRoute(destination,departure,modes,budget);
        var creation=people.planCreateManaged(Math.addExact(people.admittedThrough(),1),name,PersonRegistry.Depth.VISITOR,entrance);
        var p=creation.value().orElseThrow();var trip=trips.planInitialManagedTrip(p,destination,modes,budget);
        var events=new java.util.ArrayList<>(creation.events());events.addAll(trip.events());events.addAll(arrivalGate.plan(entrance,p.id(),purpose,proof));return Transition.of(p.id(),events);
    }
    public boolean requiresSourceReturn(UUID person){journal.requireHealthy();return arrivalGate.mustReturn(person);}
    public java.util.Optional<java.util.List<Event>> planRetainedSourceExit(PersonRegistry.Person p,ClosurePort closure){
        journal.requirePlanning();if(!requiresSourceReturn(p.id())||trips.trip(p.id()).isPresent()||!closure.allClosed(p))return java.util.Optional.empty();
        return java.util.Optional.of(arrivalGate.planRetainedExit(p));
    }
    public boolean retirementReady(PersonRegistry.Person p){journal.requireHealthy();return PersonRegistry.retirable(p)&&trips.trip(p.id()).isEmpty()&&schedules.schedule(p.id()).isEmpty()&&!registeredObligation.test(p.id());}
    public Transition<Boolean> planRetireVisitor(UUID id,long expectedRevision,ClosurePort closure){
        journal.requirePlanning();if(people.retired(id))return Transition.done(false);
        var p=people.expected(id,expectedRevision);
        if(trips.trip(id).isPresent()||schedules.schedule(id).isPresent()||registeredObligation.test(id))throw new IllegalArgumentException("visitor still has travel/schedule obligations");
        if(!closure.allClosed(p))throw new IllegalArgumentException("unclosed external visitor obligations");
        var retire=people.planRetireClosedVisitor(p);var events=new java.util.ArrayList<>(retirementEvents.apply(id));events.addAll(retire.events());return new Transition<>(events,retire.value(),retire.afterInstall());
    }
}
