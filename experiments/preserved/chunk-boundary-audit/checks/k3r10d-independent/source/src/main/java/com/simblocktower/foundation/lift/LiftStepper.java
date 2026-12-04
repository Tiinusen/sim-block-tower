package com.simblocktower.foundation.lift;

import com.simblocktower.foundation.calendar.CalendarTimeline;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.person.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import java.util.*;
import static com.simblocktower.foundation.lift.LiftTypes.*;
import static com.simblocktower.foundation.lift.LiftFleet.*;

/** One non-blocking orchestration step over the existing shared fleet. No new custody or motion owner. */
public final class LiftStepper {
    @FunctionalInterface public interface ServicePort {Optional<UUID> choose(PersonRegistry.Person person,TripCoordinator.Trip trip);}
    public record Ports(ServicePort service,AccessPolicy access,EvidencePort evidence){public Ports{Objects.requireNonNull(service);Objects.requireNonNull(access);Objects.requireNonNull(evidence);}}
    private final JournalEngine journal;private final CalendarTimeline calendar;private final LiftFleet fleet;private final PersonRegistry people;private final TripCoordinator trips;
    public LiftStepper(JournalEngine j,CalendarTimeline calendar,LiftFleet fleet,PersonRegistry people,TripCoordinator trips){journal=j;this.calendar=calendar;this.fleet=fleet;this.people=people;this.trips=trips;}
    public Transition<Result> planAdmission(UUID person,Ports ports){
        journal.requirePlanning();var trip=trips.trip(person).orElse(null);if(trip==null||trip.current().mode()!=Mode.LIFT||fleet.ticket(person).isPresent())return waitFor("NO_UNADMITTED_LIFT_LEG");
        var selected=ports.service().choose(people.require(person),trip);if(selected.isEmpty())return waitFor("NO_AUTHORIZED_SERVICE");
        var service=fleet.service(selected.get()).orElse(null);if(service==null||!hasStops(service,trip))return waitFor("INVALID_SERVICE_SELECTION");
        try{var t=fleet.planQueue(person,trip.serial(),trip.index(),service.id(),ports.access(),ports.evidence());return map(t,"QUEUED");}
        catch(QueueUnavailable e){return waitFor(e.getMessage());}
    }
    private static boolean hasStops(Service s,TripCoordinator.Trip t){return s.stations().stream().anyMatch(x->x.node().equals(t.current().from()))&&s.stations().stream().anyMatch(x->x.node().equals(t.current().to()));}
    public Transition<Result> planCar(UUID id,Ports ports){
        journal.requirePlanning();var c=fleet.car(id).orElseThrow();var a=fleet.action(id).orElseThrow();
        if(!fleet.reconciledCar(c.id()))return fleet.planReconcile(a,ports.evidence());
        return switch(c.phase()){
            case IDLE -> fleet.planDispatch(a,ports.access(),ports.evidence());
            case MOVING -> fleet.planArrive(a,ports.evidence());
            case OPENING -> fleet.planOpened(a,ports.evidence());
            case ALIGHT -> fleet.planExit(a,ports.evidence());
            case BOARD -> boarding(c,a,ports);
            case CLOSING -> fleet.planClosed(a,ports.evidence());
            case PARKING -> fleet.planParked(a,ports.evidence());
            case DORMANT -> fleet.planRestore(a,ports.access());
            case RESTORING -> fleet.planRestored(a,ports.evidence());
        };
    }
    private Transition<Result> boarding(Car c,Action a,Ports p){
        long now=calendar.state().orElseThrow().cursor();
        var offered=fleet.manifest(c.id()).stream().filter(t->t.state()==TicketState.OFFERED).findFirst();
        if(offered.isPresent()){
            var ids=List.of(offered.get().person());var t=fleet.planBoard(a,ids,p.access(),p.evidence());
            if(t.value().outcome()==Outcome.PROGRESSED||now<c.due())return t;
            // A timeout cannot erase custody; only the existing safe-return proof may do so.
            return fleet.planReturnOffers(a,ids,p.evidence());
        }
        if(now>=c.due())return fleet.planClose(a);
        var offer=fleet.planOffer(a,p.access(),p.evidence());return map(offer,"OFFERED");
    }
    private static Transition<Result> map(Transition<?> t,String reason){return new Transition<>(t.events(),new Result(t.events().isEmpty()?Outcome.WAITING:Outcome.PROGRESSED,reason),t.afterInstall());}
    private static Transition<Result> waitFor(String reason){return Transition.done(new Result(Outcome.WAITING,reason));}
}
