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
    /** Optional adapter motion within the already committed MOVING action. A present
     * transition handles this round; empty delegates to the ordinary arrival proof.
     * A durable attempt or verified physical microstep can signal PHYSICAL_PROGRESS
     * without advancing the Fleet action. Retry/refusal remains WAITING or BLOCKED. */
    @FunctionalInterface public interface MotionPort {
        Optional<Transition<Result>> planMoving(Action action);
        /** Optional preparation of fresh body authority for an unarmed car.
         * No car arming or phase advancement here; Fleet still owns REJOIN proof. */
        default Optional<Transition<Result>> planRejoin(Action action){return Optional.empty();}
        default Optional<Transition<Result>> planDock(Action action){return Optional.empty();}
        default Optional<Transition<Result>> planDockLifecycle(Action action){return Optional.empty();}
    }
    public record Ports(ServicePort service,AccessPolicy access,EvidencePort evidence,MotionPort motion){
        public Ports(ServicePort service,AccessPolicy access,EvidencePort evidence){this(service,access,evidence,a->Optional.empty());}
        public Ports{Objects.requireNonNull(service);Objects.requireNonNull(access);Objects.requireNonNull(evidence);Objects.requireNonNull(motion);}
    }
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
        if(!fleet.reconciledCar(c.id()))return ports.motion().planRejoin(a).orElseGet(()->fleet.planReconcile(a,ports.evidence()));
        return switch(c.phase()){
            case IDLE -> fleet.planDispatch(a,ports.access(),ports.evidence());
            case MOVING -> ports.motion().planMoving(a).orElseGet(()->fleet.planArrive(a,ports.evidence()));
            case OPENING -> ports.motion().planDock(a).orElseGet(()->fleet.planOpened(a,ports.evidence()));
            case ALIGHT -> fleet.planExit(a,ports.evidence());
            case BOARD -> boarding(c,a,ports);
            case CLOSING -> ports.motion().planDock(a).orElseGet(()->fleet.planClosed(a,ports.evidence()));
            case PARKING -> ports.motion().planDockLifecycle(a).orElseGet(()->fleet.planParked(a,ports.evidence()));
            case DORMANT -> fleet.planRestore(a,ports.access());
            case RESTORING -> ports.motion().planDockLifecycle(a).orElseGet(()->fleet.planRestored(a,ports.evidence()));
        };
    }
    private Transition<Result> boarding(Car c,Action a,Ports p){
        var offered=fleet.manifest(c.id()).stream().filter(t->t.state()==TicketState.OFFERED).map(Ticket::person).toList();
        if(!offered.isEmpty()){
            // One durable offer window, parallel physical paths. Confirm all ready together;
            // a delayed rider must not prevent acknowledging another already inside.
            var batch=fleet.planBoard(a,offered,p.access(),p.evidence());
            if(batch.value().outcome()==Outcome.PROGRESSED)return batch;
            if(offered.size()>1)for(var person:offered){var one=fleet.planBoard(a,List.of(person),p.access(),p.evidence());if(one.value().outcome()==Outcome.PROGRESSED)return one;}
            if(!fleet.boardingExpired(c))return batch;
            // A timeout cannot erase custody; only the existing safe-return proof may do so.
            var returned=fleet.planReturnOffers(a,offered,p.evidence());
            if(returned.value().outcome()==Outcome.PROGRESSED)return returned;
            if(offered.size()>1)for(var person:offered){var one=fleet.planReturnOffers(a,List.of(person),p.evidence());if(one.value().outcome()==Outcome.PROGRESSED)return one;}
            return returned;
        }
        if(fleet.boardingExpired(c))return fleet.planClose(a);
        var settled=fleet.planCloseIfSettled(a);if(settled.isPresent())return settled.get();
        var offer=fleet.planOffer(a,p.access(),p.evidence());return map(offer,"OFFERED");
    }
    private static Transition<Result> map(Transition<?> t,String reason){return new Transition<>(t.events(),new Result(t.events().isEmpty()?Outcome.WAITING:Outcome.PROGRESSED,reason),t.afterInstall());}
    private static Transition<Result> waitFor(String reason){return Transition.done(new Result(Outcome.WAITING,reason));}
}
