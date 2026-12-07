package com.simblocktower.foundation;

import com.simblocktower.foundation.application.EffectOutbox;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.calendar.CalendarTimeline;
import com.simblocktower.foundation.core.Ids.TowerId;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.world.WorldCellsPort;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.person.*;
import com.simblocktower.foundation.progression.ProgressionBook;
import com.simblocktower.foundation.security.HazardBook;
import com.simblocktower.foundation.security.SearchPassBook;
import com.simblocktower.foundation.security.SecurityIncidents;
import com.simblocktower.foundation.maintenance.RepairBook;
import com.simblocktower.foundation.lift.*;
import java.util.*;
import java.util.function.Supplier;

/** Owner-thread orchestration, not a second simulation. At most one command submitted per pump.
 * Requires the same root's lane and explicit evidence ports. Never waits for disk or invents receipts. */
public final class SimulationDriver {
    public record Ports(ReceptionBook.Qualification qualification, CashTypes.PeriodProof revenue,
                        TripCoordinator.ArrivalPort arrival, TripCoordinator.OffscreenPort offscreen,WorldCellsPort commissionWorld,int commissionBudget,BuildPayments.DebitProof paymentProof,int paymentBudget,TripCoordinator.RecoveryPort recovery,ServiceVisits.Ports service,int serviceBudget,HotelBook.Ports hotel,int hotelBudget,IncidentPorts incidents,HousingPorts housing,HotelDemandPorts hotelDemand,ProgressionPorts progression,WasteBook.AccessProof waste) {
        public Ports(ReceptionBook.Qualification qualification, CashTypes.PeriodProof revenue,
                        TripCoordinator.ArrivalPort arrival, TripCoordinator.OffscreenPort offscreen,WorldCellsPort commissionWorld,int commissionBudget,BuildPayments.DebitProof paymentProof,int paymentBudget,TripCoordinator.RecoveryPort recovery,ServiceVisits.Ports service,int serviceBudget,HotelBook.Ports hotel,int hotelBudget,IncidentPorts incidents,HousingPorts housing,HotelDemandPorts hotelDemand,ProgressionPorts progression){this(qualification,revenue,arrival,offscreen,commissionWorld,commissionBudget,paymentProof,paymentBudget,recovery,service,serviceBudget,hotel,hotelBudget,incidents,housing,hotelDemand,progression,null);}
        public Ports(ReceptionBook.Qualification qualification, CashTypes.PeriodProof revenue,TripCoordinator.ArrivalPort arrival,TripCoordinator.OffscreenPort offscreen,WorldCellsPort commissionWorld,int commissionBudget,BuildPayments.DebitProof paymentProof,int paymentBudget,TripCoordinator.RecoveryPort recovery,ServiceVisits.Ports service,int serviceBudget,HotelBook.Ports hotel,int hotelBudget,IncidentPorts incidents,HousingPorts housing,HotelDemandPorts hotelDemand){this(qualification,revenue,arrival,offscreen,commissionWorld,commissionBudget,paymentProof,paymentBudget,recovery,service,serviceBudget,hotel,hotelBudget,incidents,housing,hotelDemand,null);}
        public Ports(ReceptionBook.Qualification qualification, CashTypes.PeriodProof revenue,TripCoordinator.ArrivalPort arrival,TripCoordinator.OffscreenPort offscreen,WorldCellsPort commissionWorld,int commissionBudget,BuildPayments.DebitProof paymentProof,int paymentBudget,TripCoordinator.RecoveryPort recovery,ServiceVisits.Ports service,int serviceBudget,HotelBook.Ports hotel,int hotelBudget,IncidentPorts incidents,HousingPorts housing){this(qualification,revenue,arrival,offscreen,commissionWorld,commissionBudget,paymentProof,paymentBudget,recovery,service,serviceBudget,hotel,hotelBudget,incidents,housing,null);}
        public Ports(ReceptionBook.Qualification qualification, CashTypes.PeriodProof revenue,TripCoordinator.ArrivalPort arrival, TripCoordinator.OffscreenPort offscreen,WorldCellsPort commissionWorld,int commissionBudget,BuildPayments.DebitProof paymentProof,int paymentBudget,TripCoordinator.RecoveryPort recovery,ServiceVisits.Ports service,int serviceBudget,HotelBook.Ports hotel,int hotelBudget,IncidentPorts incidents){this(qualification,revenue,arrival,offscreen,commissionWorld,commissionBudget,paymentProof,paymentBudget,recovery,service,serviceBudget,hotel,hotelBudget,incidents,null);}
        public Ports(ReceptionBook.Qualification qualification,CashTypes.PeriodProof revenue,TripCoordinator.ArrivalPort arrival,TripCoordinator.OffscreenPort offscreen,WorldCellsPort commissionWorld,int commissionBudget,BuildPayments.DebitProof paymentProof,int paymentBudget,TripCoordinator.RecoveryPort recovery,ServiceVisits.Ports service,int serviceBudget,HotelBook.Ports hotel,int hotelBudget){this(qualification,revenue,arrival,offscreen,commissionWorld,commissionBudget,paymentProof,paymentBudget,recovery,service,serviceBudget,hotel,hotelBudget,null);}
        public Ports(ReceptionBook.Qualification qualification,CashTypes.PeriodProof revenue,TripCoordinator.ArrivalPort arrival,TripCoordinator.OffscreenPort offscreen,WorldCellsPort commissionWorld,int commissionBudget,BuildPayments.DebitProof paymentProof,int paymentBudget,TripCoordinator.RecoveryPort recovery,ServiceVisits.Ports service,int serviceBudget){this(qualification,revenue,arrival,offscreen,commissionWorld,commissionBudget,paymentProof,paymentBudget,recovery,service,serviceBudget,null,0);}
        public Ports(ReceptionBook.Qualification qualification,CashTypes.PeriodProof revenue,TripCoordinator.ArrivalPort arrival,TripCoordinator.OffscreenPort offscreen,WorldCellsPort commissionWorld,int commissionBudget,BuildPayments.DebitProof paymentProof,int paymentBudget,TripCoordinator.RecoveryPort recovery){this(qualification,revenue,arrival,offscreen,commissionWorld,commissionBudget,paymentProof,paymentBudget,recovery,null,0);}
        public Ports(ReceptionBook.Qualification qualification,CashTypes.PeriodProof revenue,TripCoordinator.ArrivalPort arrival,TripCoordinator.OffscreenPort offscreen,WorldCellsPort commissionWorld,int commissionBudget,BuildPayments.DebitProof paymentProof,int paymentBudget){this(qualification,revenue,arrival,offscreen,commissionWorld,commissionBudget,paymentProof,paymentBudget,null);}
        public Ports(ReceptionBook.Qualification qualification,CashTypes.PeriodProof revenue,TripCoordinator.ArrivalPort arrival,TripCoordinator.OffscreenPort offscreen){this(qualification,revenue,arrival,offscreen,null,0,null,0);}
        public Ports(ReceptionBook.Qualification qualification,CashTypes.PeriodProof revenue,TripCoordinator.ArrivalPort arrival,TripCoordinator.OffscreenPort offscreen,WorldCellsPort commissionWorld,int commissionBudget){this(qualification,revenue,arrival,offscreen,commissionWorld,commissionBudget,null,0);}
        public Ports { Objects.requireNonNull(qualification);Objects.requireNonNull(revenue);Objects.requireNonNull(arrival);Objects.requireNonNull(offscreen);if(commissionWorld==null?commissionBudget!=0:commissionBudget<1||commissionBudget>128)throw new IllegalArgumentException("commission budget");if(paymentProof==null?paymentBudget!=0:paymentBudget<1||paymentBudget>128)throw new IllegalArgumentException("payment budget");if(service==null?serviceBudget!=0:serviceBudget<1||serviceBudget>128)throw new IllegalArgumentException("service budget");if(hotel==null?hotelBudget!=0:hotelBudget<1||hotelBudget>128)throw new IllegalArgumentException("hotel budget");if(hotelDemand!=null&&hotel==null)throw new IllegalArgumentException("hotel demand requires hotel work"); }
    }
    public record ProgressionPorts(ProgressionBook.Ports ports,int budget){public ProgressionPorts{Objects.requireNonNull(ports);if(budget<1||budget>128)throw new IllegalArgumentException("progression budget");}}
    public record HotelDemandPorts(HotelBook.DemandPorts ports,int budget){public HotelDemandPorts{Objects.requireNonNull(ports);if(budget<1||budget>128)throw new IllegalArgumentException("hotel demand budget");}}
    public record HousingPorts(CondoBook.Ports ports,int budget){public HousingPorts{Objects.requireNonNull(ports);if(budget<1||budget>128)throw new IllegalArgumentException("housing budget");}}
    /** Optional bounded incident and maintenance observation work. */
    public record IncidentPorts(HazardBook.Ports hazards,int hazardBudget,RepairBook.Ports repairs,int repairBudget,SearchPassBook.Ports searches,int searchBudget,java.util.function.Predicate<SecurityIncidents.Case> resolution,int caseBudget){
        public IncidentPorts(HazardBook.Ports hazards,int hazardBudget,RepairBook.Ports repairs,int repairBudget){this(hazards,hazardBudget,repairs,repairBudget,null,0,null,0);}
        public IncidentPorts{checkBudget(hazards,hazardBudget);checkBudget(repairs,repairBudget);checkBudget(searches,searchBudget);checkBudget(resolution,caseBudget);}
        private static void checkBudget(Object p,int b){if(p==null?b!=0:b<1||b>128)throw new IllegalArgumentException("incident budget");}
    }
    /** Optional currently loaded construction work. Normal offscreen construction is not implemented by this port. */
    public record CrewPorts(WorldCellsPort world,CellWorkDriver.AccessPort access,CrewWork.WorksitePort worksite,CrewDispatch.Readiness readiness,int builderBudget,int candidateBudget,long ttl,WorksiteBook.SitePort locations,CrewOrders.Ports orders,int orderBudget,LogicalBuildBook.Proof logicalProof,int projectionBudget){
        public CrewPorts(WorldCellsPort world,CellWorkDriver.AccessPort access,CrewWork.WorksitePort worksite,CrewDispatch.Readiness readiness,int builderBudget,int candidateBudget,long ttl){this(world,access,worksite,readiness,builderBudget,candidateBudget,ttl,null,null,0,null,0);}
        public CrewPorts(WorldCellsPort world,CellWorkDriver.AccessPort access,CrewWork.WorksitePort worksite,CrewDispatch.Readiness readiness,int builderBudget,int candidateBudget,long ttl,WorksiteBook.SitePort locations){this(world,access,worksite,readiness,builderBudget,candidateBudget,ttl,locations,null,0,null,0);}
        public CrewPorts(WorldCellsPort world,CellWorkDriver.AccessPort access,CrewWork.WorksitePort worksite,CrewDispatch.Readiness readiness,int builderBudget,int candidateBudget,long ttl,WorksiteBook.SitePort locations,CrewOrders.Ports orders,int orderBudget){this(world,access,worksite,readiness,builderBudget,candidateBudget,ttl,locations,orders,orderBudget,null,0);}
        public CrewPorts{Objects.requireNonNull(world);Objects.requireNonNull(access);Objects.requireNonNull(worksite);Objects.requireNonNull(readiness);validateCrewBudget(builderBudget,candidateBudget,ttl);validateOptionalBudget(orders,locations,orderBudget);validateOptionalBudget(logicalProof,locations,projectionBudget);}
    }
    private static void validateOptionalBudget(Object port,WorksiteBook.SitePort locations,int budget){if(port==null?budget!=0:locations==null||budget<1||budget>128)throw new IllegalArgumentException("optional work budget/routing");}
    private static void validateCrewBudget(int builders,int cells,long ttl){if(builders<1||builders>128||cells<1||cells>128||ttl<1)throw new IllegalArgumentException("crew budget");}
    public record ScaffoldPorts(ScaffoldLifecycle.Ports ports,int budget){public ScaffoldPorts{Objects.requireNonNull(ports);if(budget<1||budget>128)throw new IllegalArgumentException("scaffold budget");}}
    public record ScaffoldMetrics(long attempts,long progressed,long blocked){}
    public record ScaffoldObservation(UUID support,CellWorkDriver.Step step,long logicalTick){}
    public enum State { WORKING, CAUGHT_UP, UNANCHORED, HALTED }
    public record Result(State state,String reason) {}
    public record Metrics(long agenda,long tripAttempts,long tripArrivals,long tripLegs,long tripBlocked,long advances,long securityReceives,long securityAcks) {}
    public record CollectionMetrics(long attempts,long progressed,long waiting,long reconciliation,long inactive) {}
    public record CollectionObservation(CashTypes.SourceKey source,OfficeCollector.Result result,long logicalTick) {}
    public record CrewMetrics(long attempts,long verified,long progressed,long blocked,long inspected) {}
    public record CrewObservation(UUID builder,TowerId tower,CrewDispatch.Selection selection,long logicalTick) {}
    public record LiftMetrics(long admissions,long carSteps,long progressed,long waiting) {}
    private enum Work { AGENDA, TRIP, ADVANCE, RECEIVE, ACK, OFFICE, CREW, SCAFFOLD, LIFT_ADMIT, LIFT_CAR, CREW_ORDER, LOGICAL_PROJECT, COMMISSION, PAYMENT, SERVICE, SERVICE_CASH, SERVICE_DEMAND, APPLICANT, HOTEL, HAZARD, REPAIR, SEARCH, CASE, HOUSING, HOUSING_DEBT, OFFICE_LEASE, CLOSED_LOT, HOTEL_DEMAND, PROGRESSION, ROOM_INPUT }
    private final SimulationRoot root;
    private final AsyncCommandLane lane;
    private final Ports ports;
    private java.util.function.Function<UUID,Optional<RoomVolumeReadback>> officeInputProfiles;
    private RoomInputInbox roomInputInbox;
    private Runnable committedRoomMaintenance=()->{};private boolean roomMaintenanceInstalled;
    private final Set<Mode> modes;
    private final int routeBudget;
    private final OfficeCollector.Ports officePorts;
    private final int officeBudget;
    private int officeRemaining,serviceCashRemaining;private UUID serviceCashAfter;
    private UUID officeAfter;
    private CashTypes.SourceKey officePending;
    private CollectionObservation lastCollection;
    private long officeAttempts,officeProgressed,officeWaiting,officeReconciliation,officeInactive;
    private final CrewPorts crewPorts;
    private int crewRemaining,orderRemaining,projectionRemaining;
    private long projectionAfter,projectionAttempts,projectionVerified;
    private final WorkRound serviceRound=new WorkRound();private long serviceAfter,serviceAttempts,serviceProgress;
    public record ServiceMetrics(long attempts,long progressed){}
    public ServiceMetrics serviceMetrics(){return new ServiceMetrics(serviceAttempts,serviceProgress);}
    private int paymentRemaining;private UUID paymentAfter;private long paymentAttempts,paymentProgress;
    private PaymentObservation lastPayment;
    public record PaymentObservation(UUID payment,BuildPayments.Step step,long logicalTick){}
    public record PaymentMetrics(long attempts,long progressed){}
    public PaymentMetrics paymentMetrics(){return new PaymentMetrics(paymentAttempts,paymentProgress);}
    public Optional<PaymentObservation> lastPayment(){return Optional.ofNullable(lastPayment);}
    private int commissionRemaining;private UUID commissionAfter;private long commissionAttempts,commissioned;
    public record CommissionMetrics(long attempts,long commissioned){}
    public CommissionMetrics commissionMetrics(){return new CommissionMetrics(commissionAttempts,commissioned);}
    public record ProjectionMetrics(long attempts,long verified){}
    public ProjectionMetrics projectionMetrics(){return new ProjectionMetrics(projectionAttempts,projectionVerified);}
    private UUID orderAfter;
    private long orderAttempts,orderProgress;
    public record OrderMetrics(long attempts,long progressed){}
    public OrderMetrics orderMetrics(){return new OrderMetrics(orderAttempts,orderProgress);}
    private UUID crewAfter;
    private PersonRegistry.Person crewPending;
    private TowerId crewPendingTower;
    private CrewObservation lastCrew;
    private long crewAttempts,crewVerified,crewProgressed,crewBlocked,crewInspected;
    private final ScaffoldPorts scaffoldPorts;
    private int scaffoldRemaining;private UUID scaffoldAfter,scaffoldPending;
    private long scaffoldAttempts,scaffoldProgressed,scaffoldBlocked;
    private ScaffoldObservation lastScaffold;
    private final LiftStepper.Ports liftPorts;
    private UUID liftLegAfter,liftCarAfter,liftPendingCar;
    private int liftLegRemaining,liftCarRemaining;
    private boolean liftProgress,liftPhysicalProgress,liftSettled;
    // Bound physical-only continuation even if several cars continuously move.
    private static final int PHYSICAL_LIFT_ROUNDS_PER_SWEEP=4;
    private static final int LIFT_SKIP_BUDGET=32;
    private long delegatedLiftWakes;
    /** Due wakes examined without re-submitting an already-owned, unchanged lift leg. */
    public long delegatedLiftWakes(){return delegatedLiftWakes;}
    private int liftPhysicalRounds;
    private long liftAdmissions,liftCarSteps,liftProgressed,liftWaiting;
    public LiftMetrics liftMetrics(){return new LiftMetrics(liftAdmissions,liftCarSteps,liftProgressed,liftWaiting);}
    private AsyncCommandLane.Ticket<?> pending;
    private Work work;
    private TripCoordinator.Wake after;
    private long sweptAt=Long.MIN_VALUE,latestObservedVanillaTick=Long.MIN_VALUE,currentObservedVanillaTick;
    private boolean tripSweepComplete, alarmSweepComplete;
    private EffectOutbox.Effect awaitingAck;
    private String halt;
    private java.util.function.BooleanSupplier runGuard=()->true;
    private boolean runGuardInstalled;
    /** Optional ordinary composition fence. Checked after ACK and again inside
     * every queued plan; never used to manufacture domain evidence. */
    public void installRunGuard(java.util.function.BooleanSupplier guard){
        if(runGuardInstalled||latestObservedVanillaTick!=Long.MIN_VALUE)throw new IllegalStateException("run guard already installed or started");
        runGuard=Objects.requireNonNull(guard);runGuardInstalled=true;
    }

    private long agenda,tripAttempts,tripArrivals,tripLegs,tripBlocked,advances,securityReceives,securityAcks;

    SimulationDriver(SimulationRoot root,AsyncCommandLane lane,Ports ports,Set<Mode> modes,int routeBudget){this(root,lane,ports,modes,routeBudget,null,0);}
    SimulationDriver(SimulationRoot root,AsyncCommandLane lane,Ports ports,Set<Mode> modes,int routeBudget,OfficeCollector.Ports officePorts,int officeBudget){
        this(root,lane,ports,modes,routeBudget,officePorts,officeBudget,null);
    }
    SimulationDriver(SimulationRoot root,AsyncCommandLane lane,Ports ports,Set<Mode> modes,int routeBudget,OfficeCollector.Ports officePorts,int officeBudget,CrewPorts crewPorts){
        this(root,lane,ports,modes,routeBudget,officePorts,officeBudget,crewPorts,null);
    }
    SimulationDriver(SimulationRoot root,AsyncCommandLane lane,Ports ports,Set<Mode> modes,int routeBudget,OfficeCollector.Ports officePorts,int officeBudget,CrewPorts crewPorts,ScaffoldPorts scaffoldPorts){this(root,lane,ports,modes,routeBudget,officePorts,officeBudget,crewPorts,scaffoldPorts,null);}
    SimulationDriver(SimulationRoot root,AsyncCommandLane lane,Ports ports,Set<Mode> modes,int routeBudget,OfficeCollector.Ports officePorts,int officeBudget,CrewPorts crewPorts,ScaffoldPorts scaffoldPorts,LiftStepper.Ports liftPorts){
        this.liftPorts=liftPorts;this.root=root;this.lane=lane;this.ports=Objects.requireNonNull(ports);this.modes=Set.copyOf(modes);
        if(routeBudget<1||routeBudget>4096)throw new IllegalArgumentException("route budget");this.routeBudget=routeBudget;
        if(officePorts==null?officeBudget!=0:officeBudget<1||officeBudget>128)throw new IllegalArgumentException("office budget");
        this.officePorts=officePorts;this.officeBudget=officeBudget;this.crewPorts=crewPorts;this.scaffoldPorts=scaffoldPorts;
    }
    public Metrics metrics(){return new Metrics(agenda,tripAttempts,tripArrivals,tripLegs,tripBlocked,advances,securityReceives,securityAcks);}
    public CollectionMetrics collectionMetrics(){return new CollectionMetrics(officeAttempts,officeProgressed,officeWaiting,officeReconciliation,officeInactive);}
    public Optional<CollectionObservation> lastCollection(){return Optional.ofNullable(lastCollection);}
    public CrewMetrics crewMetrics(){return new CrewMetrics(crewAttempts,crewVerified,crewProgressed,crewBlocked,crewInspected);}
    public Optional<CrewObservation> lastCrew(){return Optional.ofNullable(lastCrew);}
    public ScaffoldMetrics scaffoldMetrics(){return new ScaffoldMetrics(scaffoldAttempts,scaffoldProgressed,scaffoldBlocked);}
    public Optional<ScaffoldObservation> lastScaffold(){return Optional.ofNullable(lastScaffold);}
    /** Composition only, before first pump. A configured resolver is the trusted server's
     * reviewed office-profile registry, not a player input or an offscreen certificate.
     * Missing profile follows the pre-existing ports, not a synthetic success. */
    public void installOfficeInputProfiles(java.util.function.Function<UUID,Optional<RoomVolumeReadback>> resolver){
        if(!root.healthy()||officeInputProfiles!=null||latestObservedVanillaTick!=Long.MIN_VALUE)throw new IllegalStateException("office input profiles already bound or driver started");
        officeInputProfiles=Objects.requireNonNull(resolver);
    }
    /** Optional trusted producer; install before first pump after Start. No auto scan or certificate. */
    public RoomInputInbox enableOrderedRoomInputs(int capacity){
        if(roomInputInbox!=null||latestObservedVanillaTick!=Long.MIN_VALUE||!lane.idle())throw new IllegalStateException("input inbox already bound or runtime started");
        return roomInputInbox=root.roomInputs.orderedInbox(capacity);
    }
    /** Same owner, after a durable ACK and before the next driver plan. Runtime profile
     * maintenance must be read/lease-only; cannot enqueue an input for this sealed Post. */
    public void installCommittedRoomMaintenance(Runnable maintenance){
        if(roomInputInbox==null||roomMaintenanceInstalled||latestObservedVanillaTick!=Long.MIN_VALUE)throw new IllegalStateException("room maintenance requires unused ordered inbox");
        committedRoomMaintenance=Objects.requireNonNull(maintenance);roomMaintenanceInstalled=true;
    }
    private Transition<CalendarTimeline.Series> planOfficeDue(UUID room,long generation){
        var projected=root.roomInputs.planProjectedOfficeDue(room,generation,currentObservedVanillaTick,ports.revenue());if(projected.isPresent())return projected.orElseThrow();
        var p=officeInputProfiles==null?Optional.<RoomVolumeReadback>empty():officeInputProfiles.apply(room);
        if(p.filter(root.roomInputs::matchesReviewedProfile).isPresent())return roomInputInbox==null?root.roomInputs.planOfficeDue(room,generation,p.get(),currentObservedVanillaTick,ports.revenue()):roomInputInbox.planOfficeDue(room,generation,p.get(),currentObservedVanillaTick,ports.revenue());
        // A missing producer must not silently downgrade an already observed profile to a legacy port.
        if(root.offices.office(room).filter(o->tracksRoomInput(o.layout().section())).isPresent())return root.cash.planDue(room,generation,s->false,(o,k,d)->CashTypes.RevenueProof.UNKNOWN);
        return root.cash.planDue(room,generation,ports.qualification(),ports.revenue());
    }
    private boolean tracksRoomInput(UUID section){return root.roomInputs.tracksSection(section)||roomInputInbox!=null&&roomInputInbox.tracks(section);}
    /** The caller supplies authoritative ordinary day time. A forward jump is catch-up, not permission to change vanilla time. */
    public Result pump(long observedVanillaTick,long advanceBudget){
        if(advanceBudget<1)throw new IllegalArgumentException("advance budget");
        if(halt!=null)return result(State.HALTED,halt);
        currentObservedVanillaTick=observedVanillaTick;latestObservedVanillaTick=Math.max(latestObservedVanillaTick,observedVanillaTick);
        if(roomInputInbox!=null)roomInputInbox.seal(observedVanillaTick);
        boolean noQueuedPlan=lane.metrics().queued()==0;
        lane.pump();
        if(!root.healthy())return stop("JOURNAL_UNAVAILABLE");
        // Some completion metrics require projections; finish only after the lane is idle.
        if(!lane.idle())return result(State.WORKING,pending==null?"EXTERNAL_COMMAND_PENDING":"WAIT_DURABLE_ACK");
        if(pending!=null&&!finish())return halt==null?result(State.WORKING,"WAIT_DURABLE_ACK"):result(State.HALTED,halt);
        if(!runGuard.getAsBoolean())return stop("COMPOSITION_SCOPE_REVOKED");
        committedRoomMaintenance.run();
        var result=planNext(observedVanillaTick,advanceBudget);
        // Only when the initial pump had no queued command to plan. One plan and
        // at most one ACK poll per Post; preserve FIFO and all physical fences.
        if(noQueuedPlan&&pending!=null&&work==Work.LIFT_CAR&&pending.state()==AsyncCommandLane.State.QUEUED)lane.startSubmitted(pending);
        return result;
    }
    private Result planNext(long observedVanillaTick,long advanceBudget){
        var state=root.calendar.state().orElse(null);
        if(state==null)return result(State.UNANCHORED,"START_OR_MIGRATION_REQUIRED");
        if(roomInputInbox!=null&&roomInputInbox.ready(state.cursor()))return submit(Work.ROOM_INPUT,()->roomInputInbox.planBatch(32));
        if(roomInputInbox!=null&&roomInputInbox.awaitingSeal(state.cursor()))return result(State.WORKING,"WAIT_INPUT_SEAL");
        if(sweptAt!=state.cursor())resetSweep(state.cursor());
        if(awaitingAck!=null)return submit(Work.ACK,()->root.security.planAcknowledge(awaitingAck));
        if(!alarmSweepComplete&&tryAlarm())return result(State.WORKING,"SECURITY_RECEIVE");
        if(!tripSweepComplete&&tryTrip())return result(State.WORKING,"TRIP_ATTEMPT");
        var next=root.calendar.next().orElse(null);
        if(next!=null&&next.due().orElseThrow()==state.cursor())return dispatch(next);
        if(tryIncidents())return result(State.WORKING,"INCIDENT_OR_REPAIR_ATTEMPT");
        return workOrAdvance(state,observedVanillaTick,advanceBudget);
    }
    private Result workOrAdvance(CalendarTimeline.State state,long observedVanillaTick,long advanceBudget){
        if(serviceRound.available()&&tryService())return result(State.WORKING,"SERVICE_ATTEMPT");
        if(tryDemand())return result(State.WORKING,"SERVICE_DEMAND_ATTEMPT");
        if(tryHotelDemand())return result(State.WORKING,"HOTEL_DEMAND_ATTEMPT");
        if(hotelRound.available()&&tryHotel())return result(State.WORKING,"HOTEL_ATTEMPT");
        if(tryHousing())return result(State.WORKING,"HOUSING_ATTEMPT");
        if(tryOfficeLifecycle())return result(State.WORKING,"OFFICE_LIFECYCLE");
        if(officeRemaining>0&&tryOffice())return result(State.WORKING,"OFFICE_ATTEMPT");
        if(serviceCashRemaining>0&&tryServiceCash())return result(State.WORKING,"SERVICE_CASH_ATTEMPT");
        if(paymentRemaining>0&&tryPayment())return result(State.WORKING,"PAYMENT_ATTEMPT");
        return constructionOrAdvance(state,observedVanillaTick,advanceBudget);
    }
    private Result constructionOrAdvance(CalendarTimeline.State state,long observedVanillaTick,long advanceBudget){
        var recruitment=tryRecruitment();if(recruitment!=null)return recruitment;
        if(crewRemaining>0&&tryCrew())return result(State.WORKING,"CREW_ATTEMPT");
        if(projectionRemaining>0&&tryProject())return result(State.WORKING,"LOGICAL_PROJECTION_ATTEMPT");
        if(commissionRemaining>0&&tryCommission())return result(State.WORKING,"ROOM_COMMISSION_ATTEMPT");
        if(scaffoldRemaining>0&&tryScaffold())return result(State.WORKING,"SCAFFOLD_ATTEMPT");
        if(liftPorts!=null&&tryLift())return result(State.WORKING,"LIFT_STEP");
        return settleOrAdvance(state,observedVanillaTick,advanceBudget);
    }
    private Result settleOrAdvance(CalendarTimeline.State state,long observedVanillaTick,long advanceBudget){
        if(continueOfficeLifecycle())return result(State.WORKING,"OFFICE_LIFECYCLE_ROUND");
        if(continueHousing())return result(State.WORKING,"HOUSING_ROUND");
        if(ports.hotel()!=null&&!hotelRound.settled()&&continueHotel())return result(State.WORKING,"HOTEL_ROUND");
        if(ports.service()!=null&&!serviceRound.settled()&&continueService())return result(State.WORKING,"SERVICE_ROUND");
        if(state.anchor().elapsedTicks(latestObservedVanillaTick)<=state.cursor()&&tryProgression())return result(State.WORKING,"PROGRESSION_ATTEMPT");
        return advanceOrCaughtUp(state,observedVanillaTick,advanceBudget);
    }
    /** Shared recruitment work precedes construction, including departure after an order has closed. */
    private Result tryRecruitment(){
        if(orderRemaining>0&&tryOrder())return result(State.WORKING,"CREW_ORDER_ATTEMPT");
        if(applicantRemaining>0&&tryApplicant())return result(State.WORKING,"APPLICANT_ATTEMPT");
        return null;
    }
    private Result advanceOrCaughtUp(CalendarTimeline.State state,long observedVanillaTick,long advanceBudget){
        if(state.anchor().elapsedTicks(observedVanillaTick)<=state.cursor()){
            // Rebuild the next sweep at its actual start; external commands can commit between pumps.
            sweptAt=Long.MIN_VALUE;return result(State.CAUGHT_UP,"DUE_SWEEP_COMPLETE; LOCAL_BLOCKS_MAY_REMAIN");
        }
        long future=root.trips.nextFutureDue().orElse(Long.MAX_VALUE);
        if(liftPorts!=null)future=Math.min(future,root.lifts.nextFutureDue().orElse(Long.MAX_VALUE));
        if(ports.service()!=null)future=Math.min(future,root.visits.nextFutureDue().orElse(Long.MAX_VALUE));
        if(ports.hotel()!=null)future=Math.min(future,root.hotels.nextFutureDue().orElse(Long.MAX_VALUE));
        if(crewPorts!=null&&crewPorts.locations()!=null)future=Math.min(future,root.worksites.nextFutureWorkDue(state.cursor()).orElse(Long.MAX_VALUE));
        long budget=Math.min(advanceBudget,future-state.cursor());
        return submit(Work.ADVANCE,()->root.calendar.planAdvance(observedVanillaTick,budget,false));
    }
    private void resetSweep(long cursor){sweptAt=cursor;after=null;tripSweepComplete=false;alarmSweepComplete=false;officeRemaining=officePorts==null?0:Math.min(officeBudget,root.offices.activeCount());crewRemaining=crewPorts==null?0:Math.min(crewPorts.builderBudget(),Math.max(root.people.builderCount(),crewPorts.locations()==null?0:root.worksites.activeCount()));scaffoldRemaining=scaffoldPorts==null?0:Math.min(scaffoldPorts.budget(),root.scaffolds.activeCount());liftSettled=false;liftLegRemaining=-1;liftCarRemaining=-1;liftProgress=false;liftPhysicalProgress=false;liftPhysicalRounds=0;resetConstructionSweeps();resetIncidents();}
    private void resetConstructionSweeps(){resetDemand();resetApplicants();resetHotel();resetHotelDemand();resetProgression();resetHousing();resetOfficeLifecycle();serviceCashRemaining=ports.service()==null||officePorts==null?0:Math.min(officeBudget,root.services.activeCount());serviceRound.reset(ports.serviceBudget(),ports.service()==null?0:root.visits.activeCount());paymentRemaining=ports.paymentProof()==null?0:Math.min(ports.paymentBudget(),root.buildPayments.unresolvedCount());orderRemaining=crewPorts==null||crewPorts.orders()==null?0:Math.min(crewPorts.orderBudget(),root.crewOrders.activeCount());projectionRemaining=crewPorts==null||crewPorts.logicalProof()==null?0:Math.min(crewPorts.projectionBudget(),root.logicalBuilds.activeCount());commissionRemaining=ports.commissionWorld()==null?0:Math.min(ports.commissionBudget(),root.commissioning.activeCount());}
    private int hazardRemaining,repairRemaining,searchRemaining,caseRemaining;private HazardBook.Key hazardAfter;private RepairBook.WorkKey repairAfter;private SearchPassBook.WorkKey searchAfter;private SecurityIncidents.Key caseAfter;
    private long hazardAttempts,hazardProgress,repairAttempts,repairProgress,repairsCompleted,searchAttempts,searchProgress,caseAttempts,casesResolved;
    public record IncidentMetrics(long hazardAttempts,long hazardProgress,long repairAttempts,long repairProgress,long repairsCompleted,long searchAttempts,long searchProgress,long caseAttempts,long casesResolved){}
    public IncidentMetrics incidentMetrics(){return new IncidentMetrics(hazardAttempts,hazardProgress,repairAttempts,repairProgress,repairsCompleted,searchAttempts,searchProgress,caseAttempts,casesResolved);}
    public record RepairObservation(RepairBook.WorkKey key,RepairBook.Outcome outcome,long logicalTick){}
    private RepairObservation lastRepair;
    public Optional<RepairObservation> lastRepair(){return Optional.ofNullable(lastRepair);}
    private void resetIncidents(){var p=ports.incidents();hazardRemaining=p==null?0:Math.min(p.hazardBudget(),root.hazards.activeCount());repairRemaining=p==null?0:Math.min(p.repairBudget(),root.repairs.activeCount());searchRemaining=p==null?0:Math.min(p.searchBudget(),root.searches.activeCount());caseRemaining=p==null?0:Math.min(p.caseBudget(),root.security.activeCount());}
    private boolean tryIncidents(){
        if(hazardRemaining>0){var next=root.hazards.nextActive(hazardAfter);if(next.isEmpty())hazardRemaining=0;else{hazardAfter=next.get();hazardRemaining--;submit(Work.HAZARD,()->root.hazards.planStep(hazardAfter,root.calendar.state().orElseThrow().anchor().elapsedTicks(latestObservedVanillaTick),ports.incidents().hazards()));return true;}}
        if(trySecurityWork())return true;
        if(repairRemaining>0){var next=root.repairs.nextActive(repairAfter);if(next.isEmpty())repairRemaining=0;else{repairAfter=next.get();repairRemaining--;submit(Work.REPAIR,()->root.repairs.planAutonomousStep(repairAfter,ports.incidents().repairs()));return true;}}
        return false;
    }
    private boolean trySecurityWork(){
        if(caseRemaining>0){var next=root.security.nextActive(caseAfter);if(next.isEmpty())caseRemaining=0;else{caseAfter=next.get();caseRemaining--;submit(Work.CASE,()->root.security.planStep(caseAfter,ports.incidents().resolution()));return true;}}
        if(searchRemaining>0){var next=root.searches.nextActive(searchAfter);if(next.isEmpty())searchRemaining=0;else{searchAfter=next.get();searchRemaining--;submit(Work.SEARCH,()->root.searches.planStep(searchAfter,ports.incidents().searches(),routeBudget));return true;}}
        return false;
    }
    private void recordRepair(RepairBook.Outcome outcome){repairAttempts++;if(outcome==RepairBook.Outcome.PROGRESS||outcome==RepairBook.Outcome.REPAIRED)repairProgress++;if(outcome==RepairBook.Outcome.REPAIRED)repairsCompleted++;lastRepair=new RepairObservation(repairAfter,outcome,sweptAt);}
    /** Bound per sweep, round-robin across sweeps including same-tick calls. No persisted cursor needed. */
    private UUID housingAfter,debtAfter;
    private final WorkRound housingRound=new WorkRound();
    private int debtRemaining,debtRoundRemaining;
    private long housingAttempts,housingProgress,debtAttempts,debtProgress;
    public record HousingMetrics(long moveAttempts,long moveProgress,long debtAttempts,long debtProgress){}
    public HousingMetrics housingMetrics(){return new HousingMetrics(housingAttempts,housingProgress,debtAttempts,debtProgress);}
    private void resetHousing(){
        var p=ports.housing();housingRound.reset(p==null?0:p.budget(),p==null?0:root.condos.activeCount());
        debtRoundRemaining=p==null?0:root.housingLedger.outstandingAccounts();debtRemaining=p==null?0:Math.min(p.budget(),debtRoundRemaining);
    }
    private boolean tryHousing(){
        if(housingRound.available()){var next=root.condos.nextActive(housingAfter);if(next.isEmpty()){housingRound.empty(false);}else{housingAfter=next.get();housingRound.take();submit(Work.HOUSING,()->root.condos.planStep(housingAfter,ports.qualification(),ports.housing().ports(),modes,routeBudget));return true;}}
        if(debtRemaining>0){var next=root.housingLedger.nextOutstanding(debtAfter);if(next.isEmpty()){debtRemaining=0;debtRoundRemaining=0;}else{debtAfter=next.get();debtRemaining--;debtRoundRemaining--;submit(Work.HOUSING_DEBT,()->root.condos.planDebtStep(debtAfter,ports.housing().ports().payout()));return true;}}
        return false;
    }
    private boolean continueHousing(){
        if(ports.housing()==null)return false;
        if(debtRoundRemaining>0){debtRemaining=Math.min(ports.housing().budget(),debtRoundRemaining);if(tryHousing())return true;}
        return housingRound.refill(ports.housing().budget(),root.condos::activeCount)&&tryHousing();
    }
    private void recordHousing(){var step=(CondoBook.Step)pending.value();if(work==Work.HOUSING){housingAttempts++;if(step.progressed()){housingProgress++;housingRound.progress();}}else{debtAttempts++;if(step.progressed())debtProgress++;}}
    private final Set<UUID> hotelDeferred=new HashSet<>();
    private final WorkRound hotelRound=new WorkRound();private UUID hotelAfter;private long hotelAttempts,hotelProgress;
    public record HotelMetrics(long attempts,long progressed){}
    public HotelMetrics hotelMetrics(){return new HotelMetrics(hotelAttempts,hotelProgress);}
    private void resetHotel(){hotelDeferred.clear();hotelRound.reset(ports.hotelBudget(),ports.hotel()==null?0:root.hotels.activeCount());}
    private boolean continueHotel(){
        return hotelRound.refill(ports.hotelBudget(),root.hotels::activeCount)&&tryHotel();
    }
    private boolean tryHotel(){var next=root.hotels.nextActive(hotelAfter);if(next.isEmpty()){hotelRound.empty(false);return false;}hotelAfter=next.get();hotelRound.take();submit(Work.HOTEL,()->hotelDeferred.contains(hotelAfter)?Transition.done(new HotelBook.Step(false,"RELEASED_THIS_SWEEP")):root.hotels.planStep(hotelAfter,ports.qualification(),ports.hotel(),modes,routeBudget));return true;}
    private int progressionRemaining;private UUID progressionAfter;private long progressionAttempts,progressionAwards;
    public record ProgressionMetrics(long attempts,long awards){}
    public record ProgressionObservation(TowerId tower,ProgressionBook.Step step,long logicalTick){}
    private ProgressionObservation lastProgression;
    public ProgressionMetrics progressionMetrics(){return new ProgressionMetrics(progressionAttempts,progressionAwards);}
    public Optional<ProgressionObservation> lastProgression(){return Optional.ofNullable(lastProgression);}
    private void resetProgression(){progressionRemaining=ports.progression()==null?0:Math.min(ports.progression().budget(),root.towers.activeCount());}
    private boolean tryProgression(){
        if(progressionRemaining<=0)return false;var next=root.towers.nextActive(progressionAfter);if(next.isEmpty()){progressionRemaining=0;return false;}
        var tower=next.get();progressionAfter=tower.value();progressionRemaining--;submit(Work.PROGRESSION,()->planCurrentProgression(tower));return true;
    }
    private Transition<ProgressionBook.Step> planCurrentProgression(TowerId tower){var s=root.calendar.state().orElseThrow();if(s.anchor().elapsedTicks(latestObservedVanillaTick)>s.cursor())return Transition.done(new ProgressionBook.Step(false,"CLOCK_CATCHUP",List.of("CURRENT_CLOCK")));return root.progression.planStep(tower,ports.progression().ports());}
    private void recordProgression(){var step=(ProgressionBook.Step)pending.value();progressionAttempts++;if(step.progressed())progressionAwards++;lastProgression=new ProgressionObservation(new TowerId(progressionAfter),step,sweptAt);}
    private int hotelIntakeRemaining,hotelDepartureRemaining;private UUID hotelIntakeAfter,hotelDepartureAfter;
    private long hotelDemandAttempts,hotelDemandProgress;
    public record HotelDemandMetrics(long attempts,long progressed){}
    public HotelDemandMetrics hotelDemandMetrics(){return new HotelDemandMetrics(hotelDemandAttempts,hotelDemandProgress);}
    private void resetHotelDemand(){var p=ports.hotelDemand();int b=p==null?0:p.budget();hotelIntakeRemaining=Math.min(b,root.hotels.cleanCount());hotelDepartureRemaining=Math.min(b,root.hotels.externalCount());}
    private boolean tryHotelDemand(){
        if(hotelDepartureRemaining>0){var next=root.hotels.nextExternal(hotelDepartureAfter);if(next.isEmpty())hotelDepartureRemaining=0;else{hotelDepartureAfter=next.get();hotelDepartureRemaining--;submit(Work.HOTEL_DEMAND,()->root.hotels.planExternalDeparture(hotelDepartureAfter,ports.hotelDemand().ports(),modes,routeBudget));return true;}}
        if(hotelIntakeRemaining<=0)return false;
        var next=root.hotels.nextClean(hotelIntakeAfter);if(next.isEmpty()){hotelIntakeRemaining=0;return false;}
        hotelIntakeAfter=next.get();hotelIntakeRemaining--;submit(Work.HOTEL_DEMAND,()->root.hotels.planIntake(hotelIntakeAfter,ports.qualification(),ports.hotelDemand().ports(),modes,routeBudget));return true;
    }
    private int demandRemaining,departureRemaining;private UUID demandAfter,departureAfter;private long demandAttempts,demandProgress;
    public record DemandMetrics(long attempts,long progressed){}
    public DemandMetrics demandMetrics(){return new DemandMetrics(demandAttempts,demandProgress);}
    private void resetDemand(){var p=ports.service();int b=p==null?0:p.demandBudget();demandRemaining=Math.min(b,root.services.activeCount());departureRemaining=Math.min(b,root.serviceDemand.activeCount());}
    private boolean tryDemand(){
        if(departureRemaining>0){var next=root.serviceDemand.next(departureAfter);if(next.isEmpty())departureRemaining=0;else{var id=next.get();departureAfter=id;departureRemaining--;submit(Work.SERVICE_DEMAND,()->root.serviceDemand.planDeparture(id,ports.service().demand(),modes,routeBudget));return true;}}
        if(demandRemaining<=0)return false;
        var next=root.services.nextActive(demandAfter);if(next.isEmpty()){demandRemaining=0;return false;}
        var id=next.get().room();demandAfter=id;demandRemaining--;submit(Work.SERVICE_DEMAND,()->root.serviceDemand.planIntake(id,ports.qualification(),ports.service().demand(),modes,routeBudget));return true;
    }
    private boolean continueService(){
        return serviceRound.refill(ports.serviceBudget(),root.visits::activeCount)&&tryService();
    }
    private boolean tryService(){
        var next=root.visits.next(serviceAfter);if(next.isEmpty()){serviceRound.empty(true);return false;}
        serviceAfter=next.get().serial();serviceRound.take();submit(Work.SERVICE,()->root.visits.planStep(serviceAfter,ports.qualification(),ports.service(),modes,routeBudget));return true;
    }
    private boolean tryServiceCash(){
        var next=root.services.nextActive(serviceCashAfter);if(next.isEmpty()){serviceCashRemaining=0;return false;}
        var key=next.get();serviceCashRemaining--;serviceCashAfter=key.room();officePending=key;
        submit(Work.SERVICE_CASH,()->root.collector.planServiceStep(key,officePorts,modes,routeBudget));return true;
    }
    private int officeLeaseRemaining,closedLotRemaining,officeLeaseRound,closedLotRound;
    private UUID officeLeaseAfter;private long closedLotAfter,officeLeaseAttempts,officeLeaseProgress;
    public record OfficeLeaseMetrics(long attempts,long progressed){}
    public OfficeLeaseMetrics officeLeaseMetrics(){return new OfficeLeaseMetrics(officeLeaseAttempts,officeLeaseProgress);}
    private void resetOfficeLifecycle(){
        boolean enabled=officePorts!=null&&officePorts.keyReturn()!=null;
        officeLeaseRound=enabled?root.offices.pendingCount():0;closedLotRound=enabled?root.cash.activeLots():0;
        refillOfficeLifecycle();
    }
    private void refillOfficeLifecycle(){officeLeaseRemaining=Math.min(officeBudget,officeLeaseRound);closedLotRemaining=Math.min(officeBudget,closedLotRound);}
    private boolean continueOfficeLifecycle(){refillOfficeLifecycle();return tryOfficeLifecycle();}
    private boolean tryOfficeLifecycle(){
        if(officeLeaseRemaining>0){var next=root.offices.nextPending(officeLeaseAfter);if(next.isEmpty()){officeLeaseRemaining=0;officeLeaseRound=0;}else{officeLeaseAfter=next.get();officeLeaseRemaining--;officeLeaseRound--;submit(Work.OFFICE_LEASE,()->root.offices.planLifecycle(officeLeaseAfter,officePorts.qualification(),officePorts.presence(),officePorts.keyReturn(),modes,routeBudget));return true;}}
        return tryClosedLot();
    }
    private boolean tryClosedLot(){
        if(closedLotRemaining<=0)return false;
        var next=root.cash.nextActiveLot(closedLotAfter);if(next.isEmpty()){closedLotRemaining=0;closedLotRound=0;return false;}
        var lot=next.get();closedLotAfter=lot.serial();closedLotRemaining--;closedLotRound--;officePending=lot.source();
        submit(Work.CLOSED_LOT,()->root.collector.planClosedLot(lot.serial(),officePorts,modes,routeBudget));return true;
    }
    private boolean tryOffice(){
        var next=root.offices.nextActive(officeAfter);if(next.isEmpty()){officeRemaining=0;return false;}
        var key=next.get();officeRemaining--;officeAfter=key.room();officePending=key;
        submit(Work.OFFICE,()->root.collector.planStep(key,officePorts,modes,routeBudget));return true;
    }
    private boolean tryPayment(){
        var next=root.buildPayments.nextUnresolved(paymentAfter);if(next.isEmpty()){paymentRemaining=0;return false;}
        var id=next.get();paymentAfter=id;paymentRemaining--;submit(Work.PAYMENT,()->root.buildPayments.planStep(id,ports.paymentProof()));return true;
    }
    private boolean tryCommission(){
        var next=root.commissioning.next(commissionAfter);if(next.isEmpty()){commissionRemaining=0;return false;}
        var id=next.get();commissionAfter=id;commissionRemaining--;submit(Work.COMMISSION,()->root.commissioning.planStep(id,ports.commissionWorld(),ports.qualification()));return true;
    }
    private boolean tryProject(){
        var next=root.logicalBuilds.next(projectionAfter);if(next.isEmpty()){projectionRemaining=0;return false;}
        var id=next.get().serial();projectionAfter=id;projectionRemaining--;submit(Work.LOGICAL_PROJECT,()->root.logicalBuilds.planProject(id,crewPorts.world(),crewPorts.logicalProof()));return true;
    }
    private int applicantRemaining;private UUID applicantAfter;private long applicantAttempts,applicantProgress;
    public record ApplicantMetrics(long attempts,long progressed){}
    public ApplicantMetrics applicantMetrics(){return new ApplicantMetrics(applicantAttempts,applicantProgress);}
    private void resetApplicants(){applicantRemaining=crewPorts==null||crewPorts.orders()==null?0:Math.min(crewPorts.orderBudget(),root.applicantArrivals.activeCount());}
    private boolean tryApplicant(){
        var next=root.applicantArrivals.next(applicantAfter);if(next.isEmpty()){applicantRemaining=0;return false;}
        var a=next.get();applicantAfter=a.reception();applicantRemaining--;submit(Work.APPLICANT,()->root.applicantArrivals.planSweep(a.reception(),crewPorts.orders(),ports.recovery(),modes,routeBudget));return true;
    }
    private boolean tryOrder(){
        var next=root.crewOrders.next(orderAfter);if(next.isEmpty()){orderRemaining=0;return false;}
        var id=next.get();orderAfter=id;orderRemaining--;submit(Work.CREW_ORDER,()->root.crewOrders.planStep(id,crewPorts.orders(),modes,routeBudget));return true;
    }
    private boolean tryCrew(){
        var next=nextCrew();if(next.isEmpty()){crewRemaining=0;return false;}
        var p=next.get();crewRemaining--;crewAfter=p.id();crewPending=p;
        var tower=root.worksites.mandate(p.id()).map(WorksiteBook.Mandate::tower).orElse(p.job().tower());crewPendingTower=tower;
        submit(Work.CREW,()->crewPorts.locations()==null?root.crewDispatch.planStep(p.id(),tower,crewPorts.candidateBudget(),crewPorts.ttl(),crewPorts.world(),crewPorts.access(),crewPorts.worksite(),crewPorts.readiness()):root.crewDispatch.planRoutedStep(p.id(),tower,crewPorts.candidateBudget(),crewPorts.ttl(),crewPorts.world(),crewPorts.access(),crewPorts.worksite(),crewPorts.readiness(),crewPorts.locations(),modes,routeBudget,crewPorts.logicalProof()));return true;
    }
    private Optional<PersonRegistry.Person> nextCrew(){
        var employed=root.people.nextBuilder(crewAfter);if(crewPorts.locations()==null)return employed;
        var held=root.worksites.next(crewAfter);if(held.isEmpty())return employed;
        var owner=root.people.require(held.get().builder());
        return employed.isEmpty()||earlierInRing(owner.id(),employed.get().id())?Optional.of(owner):employed;
    }
    private boolean earlierInRing(UUID a,UUID b){
        if(crewAfter==null)return a.compareTo(b)<0;
        boolean aWrap=a.compareTo(crewAfter)<=0,bWrap=b.compareTo(crewAfter)<=0;
        return aWrap!=bWrap?!aWrap:a.compareTo(b)<0;
    }
    private boolean tryScaffold(){
        var next=root.scaffolds.nextActive(scaffoldAfter);if(next.isEmpty()){scaffoldRemaining=0;return false;}
        var id=next.get();scaffoldRemaining--;scaffoldAfter=id;scaffoldPending=id;
        submit(Work.SCAFFOLD,()->root.scaffoldLifecycle.planStep(id,scaffoldPorts.ports()));return true;
    }
    /** Full bounded-by-live-index rounds, one command per pump. Repeat only after actual progress;
     * a blocked shaft never requires success before the calendar or other shafts can advance. */
    private boolean tryLift(){
        if(liftSettled)return false;
        if(liftLegRemaining<0)beginLiftRound();
        if(tryLiftAdmission()||tryLiftCar())return true;
        if(liftPhysicalProgress)liftPhysicalRounds++;
        if(!liftProgress&&(!liftPhysicalProgress||liftPhysicalRounds>=PHYSICAL_LIFT_ROUNDS_PER_SWEEP)){liftSettled=true;return false;}
        beginLiftRound();
        if(tryLiftAdmission()||tryLiftCar())return true;
        liftSettled=true;return false;
    }
    private void beginLiftRound(){liftProgress=false;liftPhysicalProgress=false;liftLegRemaining=root.trips.liftLegCount();liftCarRemaining=root.lifts.activeCarCount();}
    private boolean tryLiftAdmission(){
        // Already admitted legs are not work. Skip a bounded prefix without
        // burning one entire Post per rider, retaining the existing ring cursor.
        for(int i=0;i<LIFT_SKIP_BUDGET&&liftLegRemaining>0;i++){
            var next=root.trips.nextLiftLeg(liftLegAfter);if(next.isEmpty()){liftLegRemaining=0;return false;}
            var id=next.get().person();liftLegAfter=id;liftLegRemaining--;
            if(root.lifts.ticket(id).isPresent())continue;
            submit(Work.LIFT_ADMIT,()->root.liftStepper.planAdmission(id,liftPorts));return true;
        }
        return liftLegRemaining>0;
    }
    private boolean tryLiftCar(){
        if(liftCarRemaining<=0)return false;
        var next=root.lifts.nextActiveCar(liftCarAfter);if(next.isEmpty()){liftCarRemaining=0;return false;}
        var id=next.get().id();liftCarAfter=id;liftPendingCar=id;liftCarRemaining--;submit(Work.LIFT_CAR,()->root.liftStepper.planCar(id,liftPorts));return true;
    }
    private long tripReplans,tripCancellations;
    private TripRecoveryObservation lastTripRecovery;
    public record TripRecoveryObservation(UUID person,long serial,TripCoordinator.Result result,long logicalTick){}
    public record TripRecoveryMetrics(long replans,long cancellations){}
    public TripRecoveryMetrics tripRecoveryMetrics(){return new TripRecoveryMetrics(tripReplans,tripCancellations);}
    public Optional<TripRecoveryObservation> lastTripRecovery(){return Optional.ofNullable(lastTripRecovery);}
    private TripCoordinator.Trip tripPending;
    /** A current admitted lift leg cannot produce a walking/offscreen arrival;
     * its original Fleet ticket owns completion. Do not spend one whole Post
     * on FLEET_RECEIPT_REQUIRED for every such rider on every calendar sweep.
     * Changed routes and potentially abandoned worksites still run the original
     * recovery path. The wake cursor advances exactly as in the ordinary sweep. */
    private boolean delegatedLiftWake(TripCoordinator.Trip t){
        if(liftPorts==null||t.current().mode()!=Mode.LIFT||root.trips.routeChanged(t))return false;
        if(ports.recovery()!=null&&crewPorts!=null&&crewPorts.locations()!=null&&root.worksites.mandate(t.person()).isPresent())return false;
        return root.lifts.ticket(t.person()).filter(ticket->!ticket.player()&&ticket.trip()==t.serial()&&ticket.leg()==t.index()).isPresent();
    }
    private boolean tryTrip(){
        for(int i=0;i<LIFT_SKIP_BUDGET;i++){
            var batch=root.trips.dueAfter(after,1);
            if(batch.isEmpty()){tripSweepComplete=true;return false;}
            var wake=batch.getFirst();after=wake;
            if(delegatedLiftWake(root.trips.trip(wake.person()).orElseThrow())){delegatedLiftWakes++;continue;}
            submit(Work.TRIP,()->{
                var trip=root.trips.trip(wake.person()).orElseThrow();tripPending=trip;
                if(ports.recovery()!=null){var recovery=planTripRecovery(trip);if(recovery!=null)return recovery;}
                var action=root.trips.action(wake.person());
                return action.isPresent()?root.trips.planPhysicalArrival(action.get(),ports.arrival()):root.trips.planOffscreen(wake.person(),trip.serial(),trip.index(),ports.offscreen());
            });
            return true;
        }
        // Bounded scan even with thousands of admitted riders; continue the
        // same sweep next Post, rather than starving other phases indefinitely.
        return true;
    }
    private Transition<TripCoordinator.Result> planTripRecovery(TripCoordinator.Trip trip){
        boolean lift=trip.current().mode()==Mode.LIFT;
        if(crewPorts!=null&&crewPorts.locations()!=null&&root.worksites.shouldAbandon(trip,crewPorts.locations())){
            var cancel=cancelOwnerTrip(trip,lift,"WORKSITE_LIFT_TRIP_CANCELLED");if(cancel!=null)return cancel;
        }
        if(!root.trips.routeChanged(trip))return null;
        if(root.hotels.requiresCleaningRoute(trip.person())){
            var cancel=cancelOwnerTrip(trip,lift,"HOTEL_CLEANING_ROUTE_CANCELLED");return cancel==null?Transition.done(new TripCoordinator.Result(TripCoordinator.Status.BLOCKED,"CLEANING_ROUTE_RECOVERY_UNVERIFIED")):cancel;
        }
        return lift?liftPorts==null?null:root.lifts.planRecoverChanged(trip,modes,routeBudget,ports.recovery(),liftPorts.evidence()):root.trips.planRecoverChanged(trip,modes,routeBudget,ports.recovery());
    }
    private Transition<TripCoordinator.Result> cancelOwnerTrip(TripCoordinator.Trip t,boolean lift,String reason){
        if(!lift){var cancel=root.trips.planCancelIfSafe(t,ports.recovery());return cancel.events().isEmpty()?null:reason.startsWith("HOTEL_")?cancelled(cancel,reason):cancel;}
        if(liftPorts==null||!root.trips.safeOrigin(t,ports.recovery()))return null;
        var ticket=root.lifts.ticket(t.person());var cancel=ticket.isPresent()?root.lifts.planCancelWaiting(t.person(),t.serial(),t.index(),liftPorts.evidence()):root.lifts.planCancelUnqueued(t.person(),t.serial(),t.index(),this::liftOriginProof);
        return cancel.value().outcome()==LiftFleet.Outcome.PROGRESSED?cancelled(cancel,reason):null;
    }
    private LiftTypes.Proof liftOriginProof(PersonRegistry.Person p,com.simblocktower.foundation.navigation.RouteNetwork.Node n){
        if(!ports.recovery().safeAt(p,n))return LiftTypes.Proof.DENIED;
        return p.body().state()==PersonRegistry.BodyState.NONE?LiftTypes.Proof.OFFSCREEN:LiftTypes.Proof.PHYSICAL;
    }
    private static Transition<TripCoordinator.Result> cancelled(Transition<?> t,String reason){return new Transition<>(t.events(),new TripCoordinator.Result(TripCoordinator.Status.CANCELLED,reason),t.afterInstall());}
    /** Rotate a bounded batch. Unknown receivers are left pending, never acknowledged on their behalf. */
    private boolean tryAlarm(){
        alarmSweepComplete=true;
        for(var effect:root.outbox.pending(16)){
            if(!effect.key().receiver().equals("security")||!effect.kind().equals("TREASURY_THEFT"))continue;
            awaitingAck=effect;
            submit(Work.RECEIVE,()->root.security.planReceive(effect));return true;
        }
        return false;
    }
    private Result dispatch(CalendarTimeline.Series series){
        String id=series.id();
        if(WasteBook.ownsSeries(id))return submit(Work.AGENDA,()->root.waste.planDue(WasteBook.seriesTower(id),series.generation(),ports.qualification(),ports.waste()==null?(c,d)->WasteBook.Access.UNKNOWN:ports.waste()));
        if(id.startsWith("office-rent:"))return submit(Work.AGENDA,()->planOfficeDue(UUID.fromString(id.substring(12)),series.generation()));
        if(id.startsWith("person-schedule/"))return submit(Work.AGENDA,()->{
            UUID person=UUID.fromString(id.substring(16));var schedule=root.schedules.schedule(person).orElseThrow();
            return root.schedules.planWake(person,schedule.revision(),series.generation(),modes,routeBudget,
                    (p,w,until,m,b)->ports.service()==null?Optional.empty():root.visits.planScheduled(w.destination(),p.id(),until,w.kind()==ScheduleBook.Kind.SERVICE_NEED?ServiceVisits.Purpose.NEED:ServiceVisits.Purpose.OPTIONAL,ports.qualification(),m,b),
                    (p,w)->ports.service()==null?List.of():root.visits.planMissedNeed(p.id(),w.destination()));
        });
        if(id.startsWith("hazard/"))return submit(Work.AGENDA,()->{
            var fields=id.split("/",-1);if(fields.length!=3)throw new IllegalArgumentException("invalid hazard series");
            return root.hazards.planDue(new HazardBook.Key(new TowerId(UUID.fromString(fields[1])),Long.parseLong(fields[2])),series.generation());
        });
        return stop("UNREGISTERED_AGENDA_RULE:"+id);
    }
    private <T> Result submit(Work kind,Supplier<Transition<T>> command){
        var ticket=lane.submit(()->{
            if(!runGuard.getAsBoolean())throw new IllegalStateException("COMPOSITION_SCOPE_REVOKED");
            return command.get();
        });
        if(ticket.isEmpty())return stop("COMMAND_LANE_UNAVAILABLE");
        pending=ticket.get();work=kind;return result(State.WORKING,kind.name());
    }
    private boolean finish(){
        var state=pending.state();
        if(state==AsyncCommandLane.State.QUEUED||state==AsyncCommandLane.State.PERSISTING)return false;
        if(state!=AsyncCommandLane.State.SUCCEEDED){stop(work+":"+state+":"+pending.reason());return false;}
        recordCompletedWork();pending=null;return true;
    }
    private void recordCompletedWork(){
        if(recordDomainWork())return;
        switch(work){
            case AGENDA -> recordAgenda();
            case ADVANCE -> advances++;
            case ROOM_INPUT -> { /* inbox owns bounded completion counters */ }
            case TRIP -> recordTrip((TripCoordinator.Result)pending.value());
            case RECEIVE -> securityReceives++;
            case ACK -> {securityAcks++;awaitingAck=null;}
            case OFFICE,SERVICE_CASH,CLOSED_LOT -> recordCollection((OfficeCollector.Result)pending.value());
            case CREW -> recordCrew((CrewDispatch.Selection)pending.value());
            case CREW_ORDER,LOGICAL_PROJECT,COMMISSION,APPLICANT -> recordConstructionJob();
            case SERVICE,SERVICE_DEMAND,HOTEL -> recordService();
            default -> throw new IllegalStateException("unhandled work "+work);
            case PAYMENT -> recordPayment((BuildPayments.Step)pending.value());
            case SCAFFOLD -> recordScaffold((CellWorkDriver.Step)pending.value());
            case LIFT_ADMIT,LIFT_CAR -> recordLift((LiftFleet.Result)pending.value());
        }
    }
    private void recordAgenda(){
        agenda++;
        // Admission can occur after the sweep captured its active count, including an already-at-corridor customer.
        if(pending.value() instanceof ScheduleBook.Schedule s&&s.outcome()==ScheduleBook.Outcome.ACTIVITY_ADMITTED){serviceRound.wake();}
    }
    private boolean recordDomainWork(){switch(work){
        case HOTEL_DEMAND -> recordHotelDemand();
        case PROGRESSION -> recordProgression();
        case HAZARD,REPAIR,SEARCH,CASE -> recordIncident();
        case HOUSING,HOUSING_DEBT -> recordHousing();
        case OFFICE_LEASE -> {officeLeaseAttempts++;if(((OfficeBook.Step)pending.value()).progressed())officeLeaseProgress++;}
        default -> {return false;}
        }return true;
    }
    private void recordHotelDemand(){hotelDemandAttempts++;if(((HotelBook.Step)pending.value()).progressed()){hotelDemandProgress++;hotelRound.progress();}}
    private void recordIncident(){switch(work){
        case REPAIR -> recordRepair((RepairBook.Outcome)pending.value());
        case HAZARD -> {hazardAttempts++;if(((HazardBook.Step)pending.value()).progressed())hazardProgress++;}
        case SEARCH -> {searchAttempts++;if(((SearchPassBook.Step)pending.value()).progressed())searchProgress++;}
        case CASE -> {caseAttempts++;if((Boolean)pending.value())casesResolved++;}
        default -> throw new IllegalStateException("not incident work");
    }}
    private void recordService(){
        if(work==Work.HOTEL){recordHotel((HotelBook.Step)pending.value());}
        else if(work==Work.SERVICE_DEMAND){demandAttempts++;if(((ServiceDemand.Step)pending.value()).progressed())demandProgress++;}
        else{serviceAttempts++;if(((ServiceVisits.Step)pending.value()).progressed()){serviceProgress++;serviceRound.progress();}}
    }
    private void recordHotel(HotelBook.Step step){hotelAttempts++;if(step.progressed()){hotelProgress++;hotelRound.progress();if(step.reason().equals("CLEANING_RELEASED"))hotelDeferred.add(hotelAfter);}}
    private void recordTrip(TripCoordinator.Result r){
        tripAttempts++;switch(r.status()){
            case ARRIVED -> tripArrivals++;
            case REPLANNED -> tripReplans++;
            case CANCELLED -> tripCancellations++;
            default -> {if(r.reason().equals("NEXT_LEG"))tripLegs++;else tripBlocked++;}
        }
        if(r.status()==TripCoordinator.Status.REPLANNED||r.status()==TripCoordinator.Status.CANCELLED||r.status()==TripCoordinator.Status.ROUTE_CHANGED||r.reason().equals("RECOVERY_ORIGIN_UNVERIFIED")||r.reason().equals("CARRIER_CUSTODY")||r.reason().equals("ORIGIN_UNVERIFIED"))lastTripRecovery=new TripRecoveryObservation(tripPending.person(),tripPending.serial(),r,sweptAt);
        tripPending=null;
    }
    private void recordLift(LiftFleet.Result r){
        if(work==Work.LIFT_ADMIT)liftAdmissions++;else liftCarSteps++;
        boolean progress=r.outcome()==LiftFleet.Outcome.PROGRESSED;
        if(progress&&r.reason().equals("SESSION_RECONCILED"))progress=root.lifts.reconciledCar(liftPendingCar);
        if(progress){liftProgressed++;liftProgress=true;}
        else if(work==Work.LIFT_CAR&&r.outcome()==LiftFleet.Outcome.PHYSICAL_PROGRESS){liftProgressed++;liftPhysicalProgress=true;}
        else liftWaiting++;
        liftPendingCar=null;
    }
    private void recordCollection(OfficeCollector.Result r){
        officeAttempts++;lastCollection=new CollectionObservation(officePending,r,sweptAt);
        switch(r.state()){
            case PROGRESSED -> officeProgressed++;
            case WAITING -> officeWaiting++;
            case RECONCILIATION_REQUIRED -> officeReconciliation++;
            case INACTIVE -> officeInactive++;
        }
        officePending=null;
    }
    private void recordPayment(BuildPayments.Step step){paymentAttempts++;if(step.progressed())paymentProgress++;lastPayment=new PaymentObservation(paymentAfter,step,sweptAt);}
    private void recordConstructionJob(){
        if(work==Work.APPLICANT){applicantAttempts++;if(((ApplicantArrivals.Step)pending.value()).progressed())applicantProgress++;}
        else if(work==Work.CREW_ORDER){orderAttempts++;if(((CrewOrders.Step)pending.value()).progressed())orderProgress++;}
        else if(work==Work.COMMISSION){commissionAttempts++;if(((RoomCommissioning.Step)pending.value()).progressed())commissioned++;}
        else{projectionAttempts++;if(((CellWorkDriver.Step)pending.value()).status()==CellWorkDriver.Status.VERIFIED)projectionVerified++;}
    }
    private void recordCrew(CrewDispatch.Selection s){
        crewAttempts++;crewInspected+=s.inspected();lastCrew=new CrewObservation(crewPending.id(),crewPendingTower,s,sweptAt);
        switch(s.step().status()){
            case VERIFIED -> crewVerified++;
            case PROGRESS -> crewProgressed++;
            case BLOCKED,WAIT_UNLOADED -> crewBlocked++;
        }
        crewPending=null;crewPendingTower=null;
    }
    private void recordScaffold(CellWorkDriver.Step step){
        scaffoldAttempts++;if(step.status()==CellWorkDriver.Status.PROGRESS||step.status()==CellWorkDriver.Status.VERIFIED)scaffoldProgressed++;else scaffoldBlocked++;
        lastScaffold=new ScaffoldObservation(scaffoldPending,step,sweptAt);scaffoldPending=null;
    }
    private Result stop(String reason){halt=reason;return result(State.HALTED,reason);}
    private static Result result(State state,String reason){return new Result(state,reason);}
}
