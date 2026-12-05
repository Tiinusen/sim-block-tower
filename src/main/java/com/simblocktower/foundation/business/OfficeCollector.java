package com.simblocktower.foundation.business;

import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.person.TripCoordinator;
import com.simblocktower.foundation.person.PersonRegistry.Person;
import java.util.*;
import static com.simblocktower.foundation.business.CashTypes.*;

/** One bounded, event-driven Office collection step. No money or person state owned here.
 * Call on a selected source; all successful steps retain the original reducer and after-install callback. */
public final class OfficeCollector {
    public record Ports(ReceptionBook.Qualification qualification,ReceptionBook.Presence presence,CustodyProof custody,OfficeBook.KeyProof keyReturn){
        public Ports(ReceptionBook.Qualification qualification,ReceptionBook.Presence presence,CustodyProof custody){this(qualification,presence,custody,null);}
        public Ports{Objects.requireNonNull(qualification);Objects.requireNonNull(presence);Objects.requireNonNull(custody);}
    }
    public enum State { PROGRESSED, WAITING, RECONCILIATION_REQUIRED, INACTIVE }
    public record Result(State state,String reason){}
    private final JournalEngine journal;
    private final OfficeBook offices;
    private final ReceptionBook reception;
    private final ManagerCash cash;
    private final TripCoordinator trips;
    private ServiceBook services;
    public void installServiceBook(ServiceBook book){journal.checkThread();if(services!=null)throw new IllegalStateException("service book already installed");services=Objects.requireNonNull(book);}
    public OfficeCollector(JournalEngine journal,OfficeBook offices,ReceptionBook reception,ManagerCash cash,TripCoordinator trips){
        this.journal=journal;this.offices=offices;this.reception=reception;this.cash=cash;this.trips=trips;
    }
    public Transition<Result> planStep(SourceKey key,Ports ports,Set<Mode> modes,int routeBudget){
        journal.requirePlanning();var office=offices.office(key.room()).orElse(null);
        if(office==null||office.keyGeneration()!=key.lease()||office.phase()!=OfficeBook.Phase.ACTIVE)return idle(State.INACTIVE,"OFFICE_NOT_ACTIVE");
        try{return step(key,ports,modes,routeBudget,()->offices.qualified(office.layout(),ports.qualification()));}
        catch(IllegalArgumentException ex){return idle(State.WAITING,"LOCAL_PRECONDITION:"+ex.getMessage());}
    }
    public Transition<Result> planServiceStep(SourceKey key,Ports ports,Set<Mode> modes,int routeBudget){
        journal.requirePlanning();var room=services==null?null:services.room(key.room()).orElse(null);
        if(room==null||!room.active()||room.generation()!=key.lease())return idle(State.INACTIVE,"SERVICE_NOT_ACTIVE");
        try{return step(key,ports,modes,routeBudget,()->services.qualified(room.layout(),ports.qualification()));}
        catch(IllegalArgumentException ex){return idle(State.WAITING,"LOCAL_PRECONDITION:"+ex.getMessage());}
    }
    /** Already allocated custody survives room closure. Never start a new pickup on a closed source. */
    public Transition<Result> planClosedLot(long serial,Ports ports,Set<Mode> modes,int budget){
        journal.requirePlanning();var lot=cash.lot(serial).orElse(null);
        if(lot==null||cash.sourceOperating(lot.source()))return idle(State.INACTIVE,"NO_CLOSED_LOT_WORK");
        try{return closedStep(lot,ports,modes,budget);}catch(IllegalArgumentException ex){return idle(State.WAITING,"LOCAL_PRECONDITION:"+ex.getMessage());}
    }
    private Transition<Result> closedStep(Lot lot,Ports ports,Set<Mode> modes,int budget){
        if(lot.phase()==Phase.ASSIGNED)return progress(cash.planCancelAssignment(lot.serial(),lot.revision(),ports.custody()),"CLOSED_ASSIGNMENT_NO_TRANSFER");
        var manager=cashPerson(lot);
        if(manager==null||manager.jobGeneration()!=lot.jobGeneration())return idle(State.RECONCILIATION_REQUIRED,"MANAGER_AUTHORITY_CHANGED");
        if(trips.trip(manager.id()).isPresent()||!offices.currentBody(manager))return idle(State.WAITING,"CLOSED_LOT_MANAGER_BUSY_OR_UNVERIFIED");
        return switch(lot.phase()){
            case CARRIED -> carried(lot,manager,ports,modes,budget);
            case QUEUED -> queued(lot,manager,ports,modes,budget);
            case PROCESSING -> cash.serviceWindow(lot)==ManagerCash.WindowState.MISSING?progress(cash.planRequeue(lot.serial(),lot.revision(),ports.custody()),"CLOSED_LOT_REQUEUED"):processing(lot,ports);
            case DROP_PENDING,RECONCILIATION -> idle(State.RECONCILIATION_REQUIRED,"CUSTODY_RECOVERY_REQUIRED");
            case ASSIGNED -> throw new IllegalStateException("assignment handled before carrier");
        };
    }
    private Person cashPerson(Lot lot){return cash.carrier(lot);}
    private Transition<Result> step(SourceKey key,Ports ports,Set<Mode> modes,int budget,java.util.function.BooleanSupplier qualified){
        var pickup=cash.pickup(key);Person manager=pickup.manager();
        if(trips.trip(manager.id()).isPresent())return idle(State.WAITING,"MANAGER_TRAVELLING");
        var lot=cash.lotForSource(key).orElse(null);
        if(lot==null)return pickupOrReturn(pickup.anchor(),key,manager,ports,modes,budget,qualified);
        if(!lot.manager().equals(manager.id())||lot.jobGeneration()!=manager.jobGeneration())return idle(State.RECONCILIATION_REQUIRED,"MANAGER_AUTHORITY_CHANGED");
        return switch(lot.phase()){
            case ASSIGNED -> progress(cash.planConfirmPickup(lot.serial(),lot.revision(),ports.presence(),ports.custody()),"PICKUP_CONFIRMED");
            case CARRIED -> carried(lot,manager,ports,modes,budget);
            case QUEUED -> queued(lot,manager,ports,modes,budget);
            case PROCESSING -> processing(lot,ports);
            case DROP_PENDING,RECONCILIATION -> idle(State.RECONCILIATION_REQUIRED,"CUSTODY_RECOVERY_REQUIRED");
        };
    }
    private Transition<Result> pickupOrReturn(UUID anchor,SourceKey key,Person manager,Ports ports,Set<Mode> modes,int budget,java.util.function.BooleanSupplier qualified){
        if(cash.busyManager(manager.id()))return idle(State.WAITING,"MANAGER_OTHER_CASH_LOT");
        if(!manager.anchor().equals(anchor))return progress(trips.planStart(manager.id(),manager.revision(),anchor,modes,budget),"RETURN_TO_OFFICE");
        var source=cash.source(key).orElse(null);
        if(source==null||source.local()<1000)return idle(State.WAITING,"NO_SPENDABLE_LOCAL_REVENUE");
        if(!qualified.getAsBoolean())return idle(State.WAITING,"OFFICE_UNQUALIFIED");
        return progress(cash.planAssignLot(key,source.revision(),ports.presence()),"LOT_ASSIGNED");
    }
    private Transition<Result> carried(Lot lot,Person manager,Ports ports,Set<Mode> modes,int budget){
        UUID queue=reception.layout(lot.tower()).orElseThrow().queue();
        if(!manager.anchor().equals(queue))return progress(cash.planTravelToQueue(lot.serial(),lot.revision(),modes,budget),"TRAVEL_TO_QUEUE");
        return progress(cash.planQueue(lot.serial(),lot.revision(),ports.qualification(),ports.presence(),ports.custody()),"QUEUED");
    }
    private Transition<Result> queued(Lot lot,Person manager,Ports ports,Set<Mode> modes,int budget){
        if(cash.head(lot.tower()).map(Lot::serial).orElse(-1L)!=lot.serial())return idle(State.WAITING,"FIFO_WAIT");
        UUID station=reception.layout(lot.tower()).orElseThrow().station(ReceptionBook.Role.CASHIER);
        if(!manager.anchor().equals(station))return progress(cash.planTravelToService(lot.serial(),lot.revision(),modes,budget),"TRAVEL_TO_CASHIER");
        return progress(cash.planStartService(lot.serial(),lot.revision(),ports.qualification(),ports.presence(),ports.custody()),"SERVICE_STARTED");
    }
    private Transition<Result> processing(Lot lot,Ports ports){
        return switch(cash.serviceWindow(lot)){
            case MISSING -> idle(State.RECONCILIATION_REQUIRED,"NO_LIVE_SERVICE_WINDOW");
            case IN_PROGRESS -> idle(State.WAITING,"NORMAL_SERVICE_TICKS_PENDING");
            case ELAPSED -> progress(cash.planDeposit(lot.serial(),lot.revision(),ports.qualification(),ports.presence(),ports.custody()),"DEPOSITED");
        };
    }
    private static Transition<Result> idle(State state,String reason){return Transition.done(new Result(state,reason));}
    private static Transition<Result> progress(Transition<?> plan,String reason){if(plan.events().isEmpty())throw new IllegalStateException("collector step must change durable state");return new Transition<>(plan.events(),new Result(State.PROGRESSED,reason),plan.afterInstall());}
}
