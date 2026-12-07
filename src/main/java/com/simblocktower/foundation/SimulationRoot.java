package com.simblocktower.foundation;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.application.*;
import com.simblocktower.foundation.scheduler.DurableScheduler;
import com.simblocktower.foundation.scheduler.OccurrenceRegistry;
import com.simblocktower.foundation.world.*;
import com.simblocktower.foundation.resources.ResourceCoordinator;
import com.simblocktower.foundation.tower.TowerRegistry;
import com.simblocktower.foundation.tower.LandPurchases;
import com.simblocktower.foundation.tower.FloorRegistry;
import com.simblocktower.foundation.economy.TreasuryRecord;
import com.simblocktower.foundation.economy.HousingLedger;
import com.simblocktower.foundation.calendar.CalendarTimeline;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.navigation.RouteNetwork;
import com.simblocktower.foundation.person.*;
import com.simblocktower.foundation.lift.LiftFleet;
import com.simblocktower.foundation.lift.CabinGeometry;
import com.simblocktower.foundation.lift.StationDoor;
import java.util.LinkedHashMap;
import com.simblocktower.foundation.lift.LiftTypes.Action;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.core.Ids.OperationId;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Set;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.maintenance.RepairBook;
import com.simblocktower.foundation.economy.MaintenanceBudget;
import com.simblocktower.foundation.security.SecurityIncidents;
import com.simblocktower.foundation.security.SearchPassBook;
import com.simblocktower.foundation.security.HazardBook;
import com.simblocktower.foundation.progression.ProgressionBook;
import java.util.random.RandomGenerator;
import java.util.List;
import java.util.UUID;
import java.io.IOException;
import java.nio.file.Path;
/** One composition root per Minecraft save, not per level/chunk. No gameplay rules here. */
public final class SimulationRoot implements AutoCloseable {
    private final JournalEngine journal;
    private AsyncCommandLane lane;
    private SimulationDriver driver;
    private long lastRuntimePost=-1;
    public final EffectOutbox outbox;
    public final EffectInbox inbox;
    public final DurableScheduler scheduler;
    public final OccurrenceRegistry occurrences;
    public final WorldMutationGateway world;
    public final ResourceCoordinator resources;
    public final ChunkObservationGate chunks;
    public final TowerRegistry towers;
    public final SaveIdentity saveIdentity;
    public final TreasuryRecord treasury;
    public final LandPurchases land;
    public final FloorRegistry floors;
    public final CalendarTimeline calendar;
    public final LandPreparation preparation;
    public final BuildPlanRegistry builds;
    public final BuildAssignments buildAssignments;
    public final BuildExecutor buildExecutor;
    public final InitialDoorPlacement initialDoors;
    public final ScaffoldSupportRegistry scaffolds;
    public final ScaffoldLifecycle scaffoldLifecycle;
    public final RouteNetwork routes;
    public final PersonRegistry people;
    public final TripCoordinator trips;
    public final CrewWork crewWork;
    public final CrewDispatch crewDispatch;
    public final WorksiteBook worksites;
    public final CrewOrders crewOrders;
    public final BuildPayments buildPayments;
    public final LogicalBuildBook logicalBuilds;
    public final RoomCommissioning commissioning;
    public final ScheduleBook schedules;
    public final PopulationLifecycle population;
    public final ApplicantArrivals applicantArrivals;
    public final ServiceDemand serviceDemand;
    public final LiftFleet lifts;
    public final com.simblocktower.foundation.lift.LiftStepper liftStepper;
    public final ReceptionBook reception;
    public final OfficeBook offices;
    public final ManagerCash cash;
    public final OfficeCollector collector;
    public final TreasuryAccess treasuryAccess;
    public final ServiceBook services;
    public final ServiceVisits visits;
    public final WasteBook waste;
    public final ArrivalSources arrivalSources;
    public final RoomInputBook roomInputs;
    public final StationAccessCommissioning stationAccessCommissioning;
    public final HotelBook hotels;
    public final CondoBook condos;
    public final HousingLedger housingLedger;
    public final MaintenanceBudget maintenanceBudget;
    public final RepairBook repairs;
    public final SecurityIncidents security;
    public final SearchPassBook searches;
    public final HazardBook hazards;
    public final ProgressionBook progression;
    public SimulationRoot(JournalStore store) throws IOException { this(store, RandomGenerator.getDefault()); }
    public SimulationRoot(JournalStore store, RandomGenerator random) throws IOException { this(store, random, null); }
    public SimulationRoot(JournalStore store, RandomGenerator random, UUID expectedSave) throws IOException {this(store,random,expectedSave,null);}
    /** Native-world mode only: independently loaded native world marker, not a path-derived ID. */
    public SimulationRoot(JournalStore store, RandomGenerator random, UUID expectedSave, SaveIdentity.WorldStartup nativeBoundary) throws IOException {
        journal=new JournalEngine(store);outbox=new EffectOutbox(journal);inbox=new EffectInbox(journal);scheduler=new DurableScheduler(journal);occurrences=new OccurrenceRegistry(journal);resources=new ResourceCoordinator(journal);world=new WorldMutationGateway(journal,outbox,resources,scheduler::processingTick);chunks=new ChunkObservationGate();
        towers=new TowerRegistry(journal,random);
        saveIdentity=new SaveIdentity(journal);
        treasury=new TreasuryRecord(journal);
        floors=new FloorRegistry(journal,towers);
        land=new LandPurchases(journal,towers,treasury,floors);
        calendar=new CalendarTimeline(journal);
        floors.registerModule();
        var cellWork=new CellWorkDriver(world);
        preparation=new LandPreparation(journal,land,towers,floors,cellWork);
        builds=new BuildPlanRegistry(journal,towers,floors,preparation,world,resources);
        buildAssignments=new BuildAssignments(builds,scheduler::processingTick);
        scaffolds=new ScaffoldSupportRegistry(journal,towers,floors,preparation,world,resources,cellWork,builds);
        resources.installFenceUseGuard(scaffolds::permitsFloorWrite);
        scaffoldLifecycle=new ScaffoldLifecycle(journal,scaffolds,builds);
        initialDoors=new InitialDoorPlacement(journal,builds,buildAssignments,world,this::initialDoorAuthority);
        buildExecutor=new BuildExecutor(journal,builds,buildAssignments,cellWork,scaffolds,initialDoors);
        routes=new RouteNetwork(journal,towers,floors);
        people=new PersonRegistry(journal,routes,towers);
        trips=new TripCoordinator(journal,people,routes,calendar);
        crewWork=new CrewWork(people,trips,buildAssignments,buildExecutor);
        crewDispatch=new CrewDispatch(journal,builds,buildAssignments,crewWork,people,trips);
        schedules=new ScheduleBook(journal,calendar,people,trips,routes);
        population=new PopulationLifecycle(journal,people,trips,schedules);
        lifts=new LiftFleet(journal,people,trips,routes,calendar);
        liftStepper=new com.simblocktower.foundation.lift.LiftStepper(journal,calendar,lifts,people,trips);
        reception=new ReceptionBook(journal,builds,routes,people,trips);
        offices=new OfficeBook(journal,towers,builds,routes,people,trips,calendar,reception);
        cash=new ManagerCash(journal,offices,reception,treasury,calendar,people,trips);
        collector=new OfficeCollector(journal,offices,reception,cash,trips);
        treasuryAccess=new TreasuryAccess(journal,treasury,towers,reception,outbox);
        services=new ServiceBook(journal,towers,builds,routes,people,trips,offices);
        cash.installServiceBook(services);collector.installServiceBook(services);
        visits=new ServiceVisits(journal,services,people,trips,calendar,cash,schedules);
        hotels=new HotelBook(journal,services,offices,builds,routes,people,trips,calendar,cash,population);
        housingLedger=new HousingLedger(journal,treasury);
        condos=new CondoBook(journal,towers,builds,routes,people,trips,reception,treasury,treasuryAccess,housingLedger);
        maintenanceBudget=new MaintenanceBudget(journal);
        repairs=new RepairBook(journal,builds,reception,world,resources,maintenanceBudget,people,trips);
        lifts.installLayoutOwnership(this::ownsShaft);
        security=new SecurityIncidents(journal,treasuryAccess,outbox,inbox);
        hazards=new HazardBook(journal,calendar,towers);
        searches=new SearchPassBook(journal,towers,routes,people,trips,security,hazards);
        progression=new ProgressionBook(journal,towers);progression.installVipEvidence(hotels::positiveVip);
        worksites=new WorksiteBook(journal,builds,buildAssignments,people,trips,routes,()->calendar.state().map(com.simblocktower.foundation.calendar.CalendarTimeline.State::cursor).orElse(0L));
        crewOrders=new CrewOrders(journal,towers,builds,people,trips,worksites,buildAssignments,t->reception.layout(t).map(ReceptionBook.Layout::returns));
        logicalBuilds=new LogicalBuildBook(journal,builds,worksites,people,trips,world,cellWork,scaffolds,resources,c->lifts.allowsOrdinaryWrite(c)&&builds.transferredServiceAt(c).isEmpty()&&!initialDoors.reservedLeaf(c));
        commissioning=new RoomCommissioning(journal,builds,logicalBuilds,routes,reception,offices,services,hotels,condos);
        crewOrders.installReceptionCommission((t,s)->reception.layout(t).filter(l->l.section().equals(s)).isPresent());
        buildPayments=new BuildPayments(journal,crewOrders,builds,towers);logicalBuilds.connectPayments(buildPayments);
        applicantArrivals=new ApplicantArrivals(journal,people,trips,routes,population,crewOrders::needsApplicant,crewOrders::matchesApplicantOrder);
        serviceDemand=new ServiceDemand(journal,services,visits,people,trips,routes,calendar,population);
        waste=new WasteBook(journal,calendar,builds,towers);
        arrivalSources=new ArrivalSources(journal,calendar,builds,towers,routes,people,trips);
        roomInputs=new RoomInputBook(journal,calendar,commissioning,builds,routes,world,offices,cash,saveIdentity);
        stationAccessCommissioning=new StationAccessCommissioning(lifts,roomInputs,commissioning,builds);
        arrivalSources.installOtherOwner(s->otherSpecialRoomOwner(RoomOwner.ARRIVAL,s));
        arrivalSources.installExternalObligation((p,e)->serviceDemand.ownsReturn(p,e)||hotels.ownsExternalReturn(p,e));
        population.installArrivalGate(arrivalSources);
        visits.installWaste(waste);hotels.installWaste(waste);
        waste.installOtherOwner(s->otherSpecialRoomOwner(RoomOwner.WASTE,s));
        crewOrders.installApplicantArrivals(applicantArrivals);
        builds.installCancellationGuard(crewOrders::permitsCancellation);commissioning.installCancellationGuard(crewOrders::permitsCancellation);
        connectConstructionGuards(cellWork);
        connectCommissioningGuards();
        worksites.installCrewGuard(crewOrders::permitsWork);
        worksites.installWorkCapacity(schedules::workCapacity);
        worksites.installMandateRequirement(crewOrders::busy);
        crewDispatch.installOrders(crewOrders);
        buildAssignments.installGuard(worksites::permitsLease);
        crewDispatch.installWorksites(worksites);
        crewDispatch.installProtectedWork(new ShaftWorkCoordination(lifts)::step);
        worksites.installReleaseGuard(m->lifts.managedWorkAt(m.cell()).isEmpty());
        calendar.installAccelerationBarrier(hazards::critical);
        connectBusinessGuards();
        connectMovementGuards();
        trips.installReplacementGuard(id->!hotels.requiresCleaningRoute(id));
        population.installRetirementEvents(this::retirementEvents);
        var initialShaft=new InitialShaftCommissioning(this);
        journal.registerTransactionValidator(initialShaft::validateHandoverFrame);
        journal.registerTransactionValidator(this::validatePaidDoorFrame);
        SimulationManifest.configure(journal);
        try{journal.open();towers.validateRestored();floors.validateRestored();land.validateRestored();preparation.validateRestored();builds.validateRestored();scaffolds.validateRestored();routes.validateRestored();people.validateRestored();trips.validateRestored();schedules.validateRestored();lifts.validateRestored();initialShaft.validateRestoredHandover();reception.validateRestored();offices.validateRestored();services.validateRestored();visits.validateRestored();hotels.validateRestored();condos.validateRestored();housingLedger.validateRestored(condos::ownsLiability);cash.validateRestored();treasuryAccess.validateRestored();repairs.validateRestored();searches.validateRestored();hazards.validateRestored();progression.validateRestored();worksites.validateRestored();crewOrders.validateRestored();logicalBuilds.validateRestored();commissioning.validateRestored();validateBootstrapDeclarations();buildPayments.validateRestored();applicantArrivals.validateRestored();serviceDemand.validateRestored();waste.validateRestored();arrivalSources.validateRestored();roomInputs.validateRestored();if(calendar.state().isPresent()&&!towers.state().started())throw new IllegalStateException("calendar without Start");if(nativeBoundary==null)saveIdentity.verifyOrBind(expectedSave);else{if(expectedSave!=null)throw new IllegalArgumentException("choose one save identity source");saveIdentity.startWorldSession(nativeBoundary);}scheduler.startBoot();}catch(IOException|RuntimeException e){try{journal.close();}catch(IOException close){e.addSuppressed(close);}throw e;}
    }
    /** Trusted server initial reception command; never a player purchase. One durable frame, no world write. */
    public Transition<CrewOrders.View> planReceptionBootstrap(TowerRegistry.Actor host,CrewOrders.Order order,BuildPlanRegistry.Section section,String name,ReceptionBook.Layout layout){
        journal.requirePlanning();if(!layout.section().equals(section.id())||!layout.tower().equals(order.tower())||!layout.returns().equals(order.reception()))throw new IllegalArgumentException("bootstrap layout identity/return anchor");
        var crew=crewOrders.planBootstrap(host,order,section,name);var intent=RoomCommissioning.Intent.reception(layout);
        var commission=crew.events().isEmpty()?commissioning.planDeclare(intent):commissioning.planDeclareNewReception(intent,section);
        var events=new java.util.ArrayList<>(crew.events());events.addAll(commission.events());return new Transition<>(events,crew.value(),()->{crew.afterInstall().run();commission.afterInstall().run();});
    }
    private void validateBootstrapDeclarations(){
        for(var core:towers.activeTowers())crewOrders.bootstrap(new com.simblocktower.foundation.core.Ids.TowerId(core.id())).ifPresent(v->{
            var entry=commissioning.view(v.order().section()).orElseThrow(()->new IllegalStateException("bootstrap missing commission intent"));
            if(entry.phase()==RoomCommissioning.Phase.CANCELLED||entry.intent().kind()!=RoomCommissioning.Kind.RECEPTION||!entry.intent().tower().equals(v.order().tower())||!entry.intent().reception().returns().equals(v.order().reception()))throw new IllegalStateException("bootstrap commission mismatch");
        });
    }
    private enum RoomOwner { OFFICE,SERVICE,HOTEL,CONDO,WASTE,ARRIVAL }
    private boolean otherSpecialRoomOwner(RoomOwner owner,UUID section){
        return roomConflict(owner,null,section)||commissioning.view(section).filter(v->v.phase()!=RoomCommissioning.Phase.CANCELLED).isPresent();
    }
    private java.util.List<Event> retirementEvents(UUID person){var events=new java.util.ArrayList<>(visits.retirementEvents(person));events.addAll(arrivalSources.retirementEvents(person));return events;}
    /** Central cross-domain exclusion only; each registry remains the owner of its own rooms. */
    private boolean roomConflict(RoomOwner except,UUID room,UUID section){
        return except!=RoomOwner.OFFICE&&ownsOfficeRoom(room,section)
            ||except!=RoomOwner.SERVICE&&ownsServiceRoom(room,section)
            ||except!=RoomOwner.HOTEL&&ownsHotelRoom(room,section)
            ||except!=RoomOwner.CONDO&&ownsCondoRoom(room,section)
            ||except!=RoomOwner.WASTE&&waste.ownsSection(section)
            ||except!=RoomOwner.ARRIVAL&&arrivalSources.ownsSection(section);
    }
    private boolean ownsOfficeRoom(UUID room,UUID section){return offices.ownsSection(section)||room!=null&&offices.office(room).isPresent();}
    private boolean ownsServiceRoom(UUID room,UUID section){return services.ownsSection(section)||room!=null&&services.room(room).isPresent();}
    private boolean ownsHotelRoom(UUID room,UUID section){return hotels.ownsSection(section)||room!=null&&hotels.room(room).isPresent();}
    private boolean ownsCondoRoom(UUID room,UUID section){return condos.ownsSection(section)||room!=null&&condos.unit(room).isPresent();}
    private void connectRoomOwnershipGuards(){
        condos.installOtherRoomGuard((r,s)->roomConflict(RoomOwner.CONDO,r,s));
        hotels.installOtherRoomGuard((r,s)->roomConflict(RoomOwner.HOTEL,r,s));
        offices.installOtherRoomGuard((r,s)->roomConflict(RoomOwner.OFFICE,r,s));
        services.installOtherRoomGuard((r,s)->roomConflict(RoomOwner.SERVICE,r,s));
    }
    private void connectCommissioningGuards(){
        commissioning.installSpecialRoomGuard(s->waste.ownsSection(s)||arrivalSources.ownsSection(s));
        reception.installCommissionGuard(commissioning::permitsReception);offices.installCommissionGuard(commissioning::permitsRegistration);services.installCommissionGuard(commissioning::permitsRegistration);hotels.installCommissionGuard(commissioning::permitsRegistration);condos.installCommissionGuard(commissioning::permitsRegistration);
    }
    private void connectConstructionGuards(CellWorkDriver cellWork){
        lifts.installCommissionGuard(box->!builds.hasTransferredWithin(box::contains)&&!world.hasActiveWithin(box::contains)&&!resources.hasFenceWithin(box::contains)&&!scaffolds.hasActiveWithin(box::contains)&&!logicalBuilds.hasActiveWithin(box::contains));
        scaffolds.installAdmissionGuard(c->builds.transferredServiceAt(c).isEmpty()&&lifts.allowsOrdinaryWrite(c)&&logicalBuilds.allowsOrdinaryCell(c));
        crewOrders.installLogicalCompletion(logicalBuilds::workFinished);
        worksites.installWorkNeeded(logicalBuilds::needsWork);
        worksites.installSiteEligibility(logicalBuilds::prerequisitesReady);
        crewDispatch.installLogical(logicalBuilds);
        connectWorldMutationGuards(cellWork);
    }
    /** All single-cell paths share the transferred-scope exclusion; group operations
     * remain checked by their existing carrier/door owner-specific receipts. */
    private Optional<InitialDoorPlacement.Authority> initialDoorAuthority(BuildPlanRegistry.Section section,BuildAssignments.Token token,boolean crew){
        var order=crewOrders.view(section.id()).orElse(null);
        if(order==null){
            if(crew||section.specs().stream().anyMatch(s->!initialDoorCellFree(section,s.cell(),null)))return Optional.empty();
            return Optional.of(new InitialDoorPlacement.Authority(token.session(),token.generation()));
        }
        if(!crew||!paidDoorOrder(order,token))return Optional.empty();
        var mandate=worksites.mandate(token.builder()).orElse(null);
        if(mandate==null||!paidDoorMandate(mandate,token)||section.specs().stream().anyMatch(s->!initialDoorCellFree(section,s.cell(),mandate)))return Optional.empty();
        var body=people.require(token.builder()).body();
        if(!people.authorizes(token.builder(),body.entity(),body.generation()))return Optional.empty();
        // Same boot, same durable workplace and body generation across fresh microstep leases.
        // A new mandate or body cannot inherit the prior group's pre-write observation.
        var session=UUID.nameUUIDFromBytes((token.session()+":"+mandate.serial()+":"+body.entity()+":"+body.generation()+":"+people.observationEpoch(token.builder())).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return Optional.of(new InitialDoorPlacement.Authority(session,mandate.serial()));
    }
    private boolean paidDoorOrder(CrewOrders.View order,BuildAssignments.Token t){
        return !order.closed()&&!order.order().bootstrap()&&crewOrders.permitsWork(t.builder(),t.section())&&buildPayments.consumedPayment(t.section(),t.tower()).filter(order.order().payment()::equals).isPresent();
    }
    private boolean paidDoorMandate(WorksiteBook.Mandate m,BuildAssignments.Token t){
        return m.section().equals(t.section())&&m.cell().equals(t.cell())&&m.tower().equals(t.tower())&&worksites.current(m)&&worksites.progress(m).filter(WorksiteBook.WorkProgress::complete).isPresent()&&people.require(t.builder()).anchor().equals(m.anchor())&&trips.trip(t.builder()).isEmpty();
    }
    private boolean initialDoorCellFree(BuildPlanRegistry.Section section,CellKey c,WorksiteBook.Mandate mandate){
        return towers.ownerAt(c).filter(section.tower()::equals).isPresent()&&builds.transferredServiceAt(c).isEmpty()&&lifts.allowsOrdinaryWrite(c)&&java.util.Objects.equals(worksites.mandateAt(c).orElse(null),mandate)&&!scaffolds.hasActive(c)&&!logicalBuilds.hasActiveWithin(c::equals)&&repairs.damage(c).isEmpty()&&!world.hasPhysicalFence(c);
    }
    private void validatePaidDoorFrame(List<Event> events){
        for(var e:events){
            if(e.kind().equals("cell.group.attempt.v1")&&e.fields().get(6).equals(InitialDoorPlacement.COMMAND)){
                validatePaidGroup(world.groupAttemptForFrame(e));
            }else if(e.kind().equals("cell.group.phase.v1")&&e.fields().get(1).equals("VERIFIED")){
                world.groupForFrame(new OperationId(UUID.fromString(e.fields().getFirst()))).map(WorldMutationGateway.GroupEntry::intent).filter(g->InitialDoorPlacement.COMMAND.equals(g.command())).ifPresent(this::validatePaidGroup);
            }else if(e.kind().equals("build.phase.v1")){
                builds.doorConfirmationForFrame(e).ifPresent(lower->{var section=UUID.fromString(e.fields().getFirst());if(crewOrders.hasOrderForFrame(section))requirePaidDoorFrame(section,lower,0);});
            }
        }
    }
    private void validatePaidGroup(CellGroup group){
        if(!crewOrders.hasOrderForFrame(group.subject()))return;
        if(group.epoch()<1)throw new IllegalArgumentException("paid door epoch required");
        requirePaidDoorFrame(group.subject(),group.cells().get(1).key(),group.epoch());
    }
    private void requirePaidDoorFrame(UUID section,CellKey lower,long epoch){
        var m=worksites.paidDoorForFrame(section,lower).orElseThrow(()->new IllegalArgumentException("paid door requires earned worksite"));
        if(crewOrders.paidMemberForFrame(m).filter(id->buildPayments.consumedPaymentForFrame(section,m.tower()).filter(id::equals).isPresent()).isEmpty()||epoch!=0&&m.serial()!=epoch)throw new IllegalArgumentException("paid door mandate identity");
    }
    private boolean ordinaryConstructionCell(CellKey cell){return builds.transferredServiceAt(cell).isEmpty()&&!initialDoors.reservedLeaf(cell);}
    private void connectWorldMutationGuards(CellWorkDriver cellWork){
        cellWork.installGuard(w->ordinaryConstructionCell(w.cell())&&lifts.allowsWrite(w.operation(),w.tower(),w.cell())&&logicalBuilds.allowsWrite(w.operation(),w.cell())&&worksites.permitsTaskMutation(w.operation(),w.cell()));
        world.installGroupGuard(g->projectionGroupCurrent(g,false));
        world.installGroupRecoveryGuard(g->projectionGroupCurrent(g,true));
        world.installStageGuard(i->ordinaryConstructionCell(i.cell())&&scaffolds.allowsGatewayStage(i)&&lifts.allowsWrite(i.id(),i.tower(),i.cell())&&logicalBuilds.allowsWrite(i.id(),i.cell())&&worksites.permitsTaskMutation(i.id(),i.cell()));
        world.installAdvanceGuard(id->repairs.allowsGatewayAdvance(id)&&scaffolds.allowsGatewayAdvance(id)&&world.operation(id).map(e->ordinaryConstructionCell(e.intent().cell())&&lifts.allowsWrite(id,e.intent().tower(),e.intent().cell())&&logicalBuilds.allowsWrite(id,e.intent().cell())&&worksites.permitsTaskMutation(id,e.intent().cell())).orElse(true));
    }
    /** Assemble a physical projection request from the existing Fleet and cell owners.
     * Actual port is still responsible for the complete before/after body and world observations. */
    public Optional<CellGroup> carrierGroup(Action action,CabinGeometry.Pose from,CabinGeometry.Palette palette){return carrierGroup(action,from,palette,false);}
    /** Recovery-only request: quarantined cells must all still belong to the same original.
     * This is not permission to repair or write, only to observe restored original state. */
    public Optional<CellGroup> carrierRecoveryGroup(Action action,CabinGeometry.Pose from,CabinGeometry.Palette palette){return carrierGroup(action,from,palette,true);}
    private Optional<CellGroup> carrierGroup(Action action,CabinGeometry.Pose from,CabinGeometry.Palette palette,boolean recovery){
        if(!Set.of("iron","stone","glass","obsidian").containsAll(List.of(palette.deck(),palette.roof(),palette.ends())))return Optional.empty();
        var plan=lifts.carrierStep(action,from,palette).orElse(null);if(plan==null)return Optional.empty();
        var car=lifts.car(action.car()).orElseThrow();var service=lifts.service(car.service()).orElseThrow();var key=CabinGeometry.stepId(car.id(),car.revision(),from);
        var previous=CabinGeometry.previous(service,car,from);
        if(previous.isPresent()&&!world.group(CabinGeometry.stepId(car.id(),car.revision(),previous.get())).filter(e->e.phase()==WorldMutationGateway.Phase.VERIFIED&&e.intent().command().equals(CabinGeometry.command(previous.get(),palette))).isPresent())return Optional.empty();
        if(scaffolds.hasActiveWithin(plan.expected()::containsKey)||logicalBuilds.hasActiveWithin(plan.expected()::containsKey))return Optional.empty();
        var deltas=new ArrayList<CellGroup.Delta>();
        for(var e:plan.expected().entrySet()){
            var cell=e.getKey();var state=world.cellState(cell).orElse(null);
            if(!carrierCellAvailable(state,service.id(),service.tower(),cell,key,e.getValue(),recovery))return Optional.empty();
            deltas.add(new CellGroup.Delta(cell,state.revision(),e.getValue(),plan.target().get(cell)));
        }
        return Optional.of(new CellGroup(key,service.tower(),car.id(),car.revision(),action.session(),action.observationEpoch(),CabinGeometry.command(from,palette),deltas));
    }
    private boolean carrierCellAvailable(WorldMutationGateway.Cell state,UUID service,com.simblocktower.foundation.core.Ids.TowerId owner,com.simblocktower.foundation.core.Ids.CellKey cell,com.simblocktower.foundation.core.Ids.OperationId id,String expected,boolean recovery){
        if(builds.transferredServiceAt(cell).filter(id0->!id0.equals(service)).isPresent()||state==null||!state.owner().equals(owner)||state.quarantined()!=recovery||!state.expected().equals(expected)||builds.claimAt(cell).isPresent()||worksites.reservedCell(cell))return false;
        return !recovery||world.activeOperation(cell).filter(id::equals).isPresent();
    }
    /** Door and support claims are outside the moving shaft; enforce estate ownership and
     * no overlap with another shaft or active construction. The same gateway owns receipts. */
    public Optional<CellGroup> stationDoorGroup(Action a,boolean recovery){
        if(!lifts.doorAuthority(a))return Optional.empty();
        var car=lifts.car(a.car()).orElseThrow();var s=lifts.service(car.service()).orElseThrow();var l=lifts.layout(s.id()).orElseThrow();
        boolean open=a.phase()==com.simblocktower.foundation.lift.LiftTypes.Phase.OPENING;
        var before=StationDoor.shape(s,l,car.station(),!open);var after=StationDoor.shape(s,l,car.station(),open);var id=StationDoor.id(a);
        var expected=new LinkedHashMap<>(before.leaves());var target=new LinkedHashMap<>(after.leaves());
        for(var cell:before.supports()){
            var value=world.cellState(cell).map(WorldMutationGateway.Cell::expected).orElse("");if(!StationDoor.support(value))return Optional.empty();expected.put(cell,value);target.put(cell,value);
        }
        if(scaffolds.hasActiveWithin(expected::containsKey)||logicalBuilds.hasActiveWithin(expected::containsKey))return Optional.empty();
        var deltas=new ArrayList<CellGroup.Delta>();
        for(var e:expected.entrySet()){
            var cell=e.getKey();if(towers.ownerAt(cell).filter(s.tower()::equals).isEmpty()||!lifts.allowsOrdinaryWrite(cell)||!carrierCellAvailable(world.cellState(cell).orElse(null),s.id(),s.tower(),cell,id,e.getValue(),recovery))return Optional.empty();
            deltas.add(new CellGroup.Delta(cell,world.cellState(cell).orElseThrow().revision(),e.getValue(),target.get(cell)));
        }
        return Optional.of(new CellGroup(id,s.tower(),car.id(),car.revision(),a.session(),a.observationEpoch(),StationDoor.COMMAND,deltas));
    }
    /** Empty physical dock handoff. No new cabin owner or unreserved world operation. */
    public Optional<CellGroup> dockLifecycleGroup(Action a,CabinGeometry.Palette p,boolean recovery){
        if(!lifts.dockLifecycleAuthority(a)||!Set.of("iron","stone","glass","obsidian").containsAll(List.of(p.deck(),p.roof(),p.ends())))return Optional.empty();
        var car=lifts.car(a.car()).orElseThrow();var s=lifts.service(car.service()).orElseThrow();var l=lifts.layout(s.id()).orElseThrow();
        boolean park=a.phase()==com.simblocktower.foundation.lift.LiftTypes.Phase.PARKING;
        var before=CabinGeometry.dockCells(s,l,car.station(),p,park);var after=CabinGeometry.dockCells(s,l,car.station(),p,!park);var id=CabinGeometry.lifecycleId(a);
        if(scaffolds.hasActiveWithin(before::containsKey)||logicalBuilds.hasActiveWithin(before::containsKey))return Optional.empty();
        var deltas=new ArrayList<CellGroup.Delta>();
        for(var e:before.entrySet()){
            var cell=e.getKey();var state=world.cellState(cell).orElse(null);
            if(!carrierCellAvailable(state,s.id(),s.tower(),cell,id,e.getValue(),recovery))return Optional.empty();
            deltas.add(new CellGroup.Delta(cell,state.revision(),e.getValue(),after.get(cell)));
        }
        return Optional.of(new CellGroup(id,s.tower(),car.id(),car.revision(),a.session(),a.observationEpoch(),CabinGeometry.lifecycleCommand(p),deltas));
    }
    /** The ordinary native effect scope may ask the existing owner to rederive
     * its exact group, never arm a construction command or grant physical proof. */
    public boolean fleetProjectionCurrent(CellGroup g,boolean recovery){
        return !InitialDoorPlacement.COMMAND.equals(g.command())&&projectionGroupCurrent(g,recovery);
    }
    private boolean projectionGroupCurrent(CellGroup g,boolean recovery){
        if(InitialDoorPlacement.COMMAND.equals(g.command()))return !recovery&&initialDoors.current(g);
        if(g.command().startsWith(CabinGeometry.DOCK_LIFECYCLE+":")){
            var parts=g.command().split(":",-1);if(parts.length!=4||lifts.car(g.subject()).isEmpty())return false;
            try{return dockLifecycleGroup(lifts.action(g.subject()).orElseThrow(),new CabinGeometry.Palette(parts[1],parts[2],parts[3]),recovery).filter(g::equals).isPresent();}
            catch(IllegalArgumentException ex){return false;}
        }
        if(StationDoor.COMMAND.equals(g.command()))return lifts.car(g.subject()).isPresent()&&stationDoorGroup(lifts.action(g.subject()).orElseThrow(),recovery).filter(g::equals).isPresent();
        var fields=g.command().split(":",-1);if(fields.length!=5||lifts.car(g.subject()).isEmpty())return false;
        try{
            var a=lifts.action(g.subject()).orElseThrow();var from=new CabinGeometry.Pose(Integer.parseInt(fields[0]),Integer.parseInt(fields[1]));var palette=new CabinGeometry.Palette(fields[2],fields[3],fields[4]);
            return carrierGroup(a,from,palette,recovery).filter(g::equals).isPresent();
        }catch(IllegalArgumentException ex){return false;}
    }
    /** Commission/restore-time only; bounded horizontal footprint, not a voxel/tick scan. */
    private boolean ownsShaft(com.simblocktower.foundation.lift.LiftTypes.Service service,com.simblocktower.foundation.lift.ShaftSpaceIndex.Box box){
        var core=towers.core(service.tower().value()).orElseThrow();var placement=core.placement();
        if(placement==null||box.minY()<placement.limits().minY()||box.maxY()>placement.limits().maxYExclusive()||box.minX()<Integer.MIN_VALUE||box.maxX()>1L+Integer.MAX_VALUE||box.minZ()<Integer.MIN_VALUE||box.maxZ()>1L+Integer.MAX_VALUE)return false;
        for(long x=box.minX();x<box.maxX();x++)for(long z=box.minZ();z<box.maxZ();z++)if(towers.ownerAt(new com.simblocktower.foundation.core.Ids.CellKey(box.dimension(),(int)x,(int)box.minY(),(int)z)).filter(service.tower()::equals).isEmpty())return false;
        return true;
    }
    private void connectBusinessGuards(){
        connectRoomOwnershipGuards();
        condos.installActivityGuard(this::housingActivityBusy);
        cash.installHousingGuard(this::relocating);
        offices.installActivityGuard(this::ordinaryActivityBusy);
        offices.installAdmissionGuard(id->!condos.moving(id)&&!ordinaryActivityBusy(id));
        hotels.installAdmissionGuard(id->!relocating(id));
        searches.installAdmissionGuard(id->!relocating(id));
        hotels.installVisitGuard(visits::hasVisit);
        hotels.installActivityGuard(this::hotelActivityBusy);
        visits.installOtherActivityGuard(this::blocksVisit);
        connectPopulationGuard();
        crewOrders.installRecruitmentGuard(this::recruitmentAvailable);
    }
    private void connectMovementGuards(){
        schedules.installHomeResolver(condos::homeAnchor);
        schedules.installServiceResolver(id->services.room(id).filter(r->r.profile().kind()!=ServiceBook.Kind.HOTEL_OPERATOR).isPresent());
        schedules.installBusyGuard(this::scheduleBusy);
        trips.installStartGuard(this::permitsTrip);
    }
    private boolean scheduleBusy(UUID id){return relocating(id)||searches.assignment(id).isPresent()||cash.busyManager(id)||worksites.busy(id)||crewOrders.busy(id)||visits.hasVisit(id)||hotels.blocksNewVisit(id)||applicantArrivals.busy(id)||serviceDemand.busy(id);}
    private boolean permitsTrip(UUID id){return condos.permitsTrip(id)&&offices.permitsTrip(id)&&visits.permitsTrip(id)&&hotels.permitsTrip(id)&&searches.assignment(id).isEmpty()&&!worksites.busy(id)&&(crewOrders.permitsTrip(id)||worksites.startingTrip(id));}
    private boolean relocating(UUID id){return condos.moving(id)||offices.moving(id);}
    private boolean housingActivityBusy(UUID id){return offices.moving(id)||ordinaryActivityBusy(id);}
    private boolean ordinaryActivityBusy(UUID id){return visits.hasVisit(id)||hotels.obligated(id)||applicantArrivals.busy(id)||serviceDemand.busy(id)||crewOrders.busy(id)||worksites.busy(id)||cash.busyManager(id)||searches.assignment(id).isPresent()||lifts.ticket(id).isPresent();}
    private boolean hotelActivityBusy(UUID id){return applicantArrivals.busy(id)||serviceDemand.busy(id)||crewOrders.busy(id)||worksites.busy(id)||cash.busyManager(id)||searches.assignment(id).isPresent()||lifts.ticket(id).isPresent();}
    private boolean blocksVisit(UUID id){return relocating(id)||serviceDemand.busy(id)||applicantArrivals.busy(id)||hotels.blocksNewVisit(id)||crewOrders.busy(id)||worksites.busy(id)||cash.busyManager(id)||searches.assignment(id).isPresent();}
    private boolean recruitmentAvailable(UUID id){return !relocating(id)&&applicantArrivals.permitsRecruitment(id)&&!serviceDemand.busy(id)&&!visits.hasVisit(id)&&!services.assigned(id)&&!hotels.obligated(id)&&!cash.busyManager(id)&&searches.assignment(id).isEmpty()&&schedules.schedule(id).isEmpty()&&lifts.ticket(id).isEmpty();}
    private void connectPopulationGuard(){population.installObligationGuard(id->visits.hasVisit(id)||services.assigned(id)||hotels.blocksRetirement(id)||condos.obligated(id)||worksites.busy(id)||crewOrders.busy(id)||applicantArrivals.blocksRetirement(id)||serviceDemand.blocksRetirement(id)||cash.busyManager(id)||searches.assignment(id).isPresent()||lifts.ticket(id).isPresent());}
    /** Enable after startup replay/boot; runtime may use only planned commands. */
    public AsyncCommandLane enableRuntime(int capacity){return enableRuntime(capacity,180_000);}
    public AsyncCommandLane enableRuntime(int capacity,long timeoutMillis){if(lane!=null)throw new IllegalStateException("runtime already enabled");return lane=journal.enableAsync(capacity,timeoutMillis);}
    /** One orchestration cursor per live root. Server adapters must provide actual evidence. */
    public SimulationDriver driver(SimulationDriver.Ports ports,java.util.Set<com.simblocktower.foundation.navigation.RouteNetwork.Mode> modes,int routeBudget){
        if(lane==null||driver!=null)throw new IllegalStateException("driver requires one enabled runtime lane");
        return driver=new SimulationDriver(this,lane,ports,modes,routeBudget);
    }
    /** Optional autonomous Office selection; same command lane, no synthetic observations. */
    public SimulationDriver driver(SimulationDriver.Ports ports,java.util.Set<com.simblocktower.foundation.navigation.RouteNetwork.Mode> modes,int routeBudget,OfficeCollector.Ports officePorts,int officeBudget){
        if(lane==null||driver!=null)throw new IllegalStateException("driver requires one enabled runtime lane");
        return driver=new SimulationDriver(this,lane,ports,modes,routeBudget,officePorts,officeBudget);
    }
    /** Both optional work selectors run on the same lane. No world writes outside CrewWork. */
    public SimulationDriver driver(SimulationDriver.Ports ports,java.util.Set<com.simblocktower.foundation.navigation.RouteNetwork.Mode> modes,int routeBudget,OfficeCollector.Ports officePorts,int officeBudget,SimulationDriver.CrewPorts crewPorts){
        if(lane==null||driver!=null)throw new IllegalStateException("driver requires one enabled runtime lane");
        return driver=new SimulationDriver(this,lane,ports,modes,routeBudget,officePorts,officeBudget,crewPorts);
    }
    /** Optional scaffold maintenance shares the same budgeted command lane. */
    public SimulationDriver driver(SimulationDriver.Ports ports,java.util.Set<com.simblocktower.foundation.navigation.RouteNetwork.Mode> modes,int routeBudget,OfficeCollector.Ports officePorts,int officeBudget,SimulationDriver.CrewPorts crewPorts,SimulationDriver.ScaffoldPorts scaffoldPorts){
        if(lane==null||driver!=null)throw new IllegalStateException("driver requires one enabled runtime lane");
        return driver=new SimulationDriver(this,lane,ports,modes,routeBudget,officePorts,officeBudget,crewPorts,scaffoldPorts);
    }
    /** Optional autonomous single-car lift driver, with no synthetic physical evidence. */
    public SimulationDriver driver(SimulationDriver.Ports ports,java.util.Set<com.simblocktower.foundation.navigation.RouteNetwork.Mode> modes,int routeBudget,OfficeCollector.Ports officePorts,int officeBudget,SimulationDriver.CrewPorts crewPorts,SimulationDriver.ScaffoldPorts scaffoldPorts,com.simblocktower.foundation.lift.LiftStepper.Ports liftPorts){
        if(lane==null||driver!=null)throw new IllegalStateException("driver requires one enabled runtime lane");
        return driver=new SimulationDriver(this,lane,ports,modes,routeBudget,officePorts,officeBudget,crewPorts,scaffoldPorts,liftPorts);
    }
    /** Runtime composition boundary. The adapter supplies the ordinary day-time observation and one
     * monotonically increasing session-local ordinal per eligible server Post. No elapsed service
     * is inferred from a day-time jump, skipped Posts, disk acknowledgements or pump calls. */
    public boolean hasRuntimeDriver(){journal.checkThread();return driver!=null;}
    public boolean ownsRuntimeDriver(SimulationDriver candidate){journal.checkThread();return driver!=null&&driver==candidate;}
    public SimulationDriver.Result runtimePost(long postOrdinal,long observedDayTime,long advanceBudget){
        journal.checkThread();
        if(driver==null||postOrdinal<0||postOrdinal<=lastRuntimePost||advanceBudget<1)throw new IllegalArgumentException("driver, fresh normal Post and positive budget required");
        lastRuntimePost=postOrdinal;
        if(journal.healthy()){
            lifts.normalBoardingPost(!lane.metrics().inFlight());
            cash.normalPost();
        }
        return driver.pump(observedDayTime,advanceBudget);
    }
    /** Export only before enableRuntime, to a new path. No active-file rotation. */
    public void exportCheckpoint(Path target) throws IOException { journal.exportCheckpoint(target); }
    public boolean healthy(){return journal.healthy();}
    public long sequence(){return journal.sequence();}
    @Override public void close() throws IOException{if(lane==null)journal.close();else lane.closeDrained();}
}
