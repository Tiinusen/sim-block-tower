package com.simblocktower.foundation.lift;

import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.navigation.RouteNetwork;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.calendar.CalendarTimeline;
import static com.simblocktower.foundation.lift.LiftTypes.*;
import static com.simblocktower.foundation.lift.LiftCodec.*;
import java.util.*;
import java.util.stream.Stream;

/** Durable per-car custody, shared directional queues and optional absolute shaft geometry.
 * All observation ports are trusted server-side evidence; never a client assertion. */
public final class LiftFleet {
    public static final class QueueUnavailable extends IllegalArgumentException {public QueueUnavailable(String reason){super(reason);}}
    public enum Check { REJOIN, QUEUE, OFFER, DISPATCH, ARRIVE, OPEN, BOARD, RETURN_TO_QUEUE, EXIT, CLOSE, CANCEL, PARK, RESTORE }
    public enum Outcome { PROGRESSED, WAITING, BLOCKED, STALE, NO_DEMAND, PHYSICAL_PROGRESS }
    public record Result(Outcome outcome,String reason){}
    /** For physical proof: check the actual shaft/dock/door/swept volumes, every relevant body,
     * full-body clearance and generation. For offscreen: certify the ENTIRE affected volume/time interval,
     * all custody and no observers/players. PARTIAL/UNKNOWN returns DENIED. This is not implemented in Minecraft yet. */
    @FunctionalInterface public interface EvidencePort { Proof prove(Check check,Action action,Service service,Car car,List<Ticket> affected,List<Ticket> custody); }
    @FunctionalInterface public interface CommissionPort {boolean commissioned(Service service,UUID car,UUID initialStation);}
    @FunctionalInterface public interface AccessPolicy {boolean allowed(Person person,Service service); default boolean allowedPlayer(UUID player,Service service){return false;}}
    @FunctionalInterface public interface GeometryPort {boolean commissioned(Service service,ShaftSpaceIndex.Layout layout,UUID car,UUID initialStation);}
    private final ShaftSpaceIndex space=new ShaftSpaceIndex();
    private java.util.function.Predicate<ShaftSpaceIndex.Box> commissionClear=b->false;
    private boolean commissionGuardInstalled;
    private java.util.function.BiPredicate<Service,ShaftSpaceIndex.Box> layoutOwned=(s,b)->false;
    public void installLayoutOwnership(java.util.function.BiPredicate<Service,ShaftSpaceIndex.Box> proof){journal.checkThread();layoutOwned=Objects.requireNonNull(proof);}
    public void installCommissionGuard(java.util.function.Predicate<ShaftSpaceIndex.Box> guard){journal.checkThread();if(commissionGuardInstalled)throw new IllegalStateException("commission guard installed");commissionClear=Objects.requireNonNull(guard);commissionGuardInstalled=true;}
    /** Exact mutation authority with an exclusive work/body envelope, not permission to move a cabin. */
    public record WorkPermit(long serial,UUID service,UUID station,OperationId operation,CellKey cell,ShaftSpaceIndex.Box volume,boolean stationManaged){
        public WorkPermit(long serial,UUID service,UUID station,OperationId operation,CellKey cell,ShaftSpaceIndex.Box volume){this(serial,service,station,operation,cell,volume,false);}
        public WorkPermit{Objects.requireNonNull(service);Objects.requireNonNull(operation);Objects.requireNonNull(cell);Objects.requireNonNull(volume);if(serial<1||!volume.contains(cell)||stationManaged&&station==null)throw new IllegalArgumentException("work permit volume");}
    }
    @FunctionalInterface public interface WorkProof {boolean verified(WorkPermit permit);}
    private final Map<OperationId,WorkPermit> workPermits=new HashMap<>();
    private final Map<UUID,Set<OperationId>> workByService=new HashMap<>();
    private final Set<OperationId> armedWork=new HashSet<>();
    private long workSerial;
    private List<WorkPermit> workFor(UUID service){return workByService.getOrDefault(service,Set.of()).stream().map(workPermits::get).toList();}
    public long workWatermark(){journal.requireHealthy();return workSerial;}
    public Optional<WorkPermit> workPermit(OperationId op){journal.requireHealthy();return Optional.ofNullable(workPermits.get(op));}
    private record Binding(UUID person,Body body,long epoch){}
    private final JournalEngine journal;
    private final PersonRegistry people;
    private final TripCoordinator trips;
    private final RouteNetwork network;
    private final CalendarTimeline calendar;
    private final Map<UUID,Service> services=new LinkedHashMap<>();
    private final Map<UUID,Map<UUID,StationAccessProfile.Stop>> stationAccess=new HashMap<>();
    private final Map<UUID,CabinGeometry.Palette> stationPalettes=new HashMap<>();
    /** Commissioning owner supplies fresh server evidence; no default or replayed positive proof. */
    @FunctionalInterface public interface StationCommissionPort {boolean commissioned(Service service,ShaftSpaceIndex.Layout layout,StationAccessProfile profile);}
    private StationAccessProfile accessProfile(UUID id){
        var s=requireService(id);var rows=stationAccess.get(id);
        if(rows==null)return null;
        if(rows.size()!=s.stations().size())throw new IllegalStateException("incomplete station access profile");
        return new StationAccessProfile(id,stationPalettes.get(id),s.stations().stream().map(t->Objects.requireNonNull(rows.get(t.node()))).toList());
    }
    /** A configuration lookup only. Stale/disabled route references do not activate access. */
    public Optional<StationAccessProfile> stationAccess(UUID id){
        journal.requireHealthy();if(!services.containsKey(id))return Optional.empty();
        var p=accessProfile(id);return p!=null&&currentAccessRoutes(p)&&currentAccessGeometry(p)?Optional.of(p):Optional.empty();
    }
    public List<StationAccessProfile> stationAccessProfiles(){
        journal.requireHealthy();return stationAccess.keySet().stream().sorted().map(this::stationAccess).flatMap(Optional::stream).toList();
    }
    private boolean currentAccessRoutes(StationAccessProfile p){
        return p.stops().stream().allMatch(t->network.current(t.entry()).filter(e->e.mode()==Mode.WALK&&e.to().equals(t.station())).isPresent()&&network.current(t.onward()).filter(e->e.mode()==Mode.WALK&&e.from().equals(t.station())).isPresent());
    }
    private boolean currentAccessGeometry(StationAccessProfile profile){
        var s=requireService(profile.service());
        for(var stop:profile.stops())for(var c:stop.walk())if(!layoutOwned.test(s,new ShaftSpaceIndex.Box(c.dimension(),c.x(),c.y(),c.z(),(long)c.x()+1,(long)c.y()+1,(long)c.z()+1))||space.shaftAt(c).isPresent())return false;
        return true;
    }
    private void validateAccessStructure(StationAccessProfile p){
        var s=requireService(p.service());var l=space.layout(s.id()).orElseThrow();
        for(var t:p.stops()){
            StationAccessProfile.validate(s,l,t,network.node(t.station()).orElseThrow().anchor());
            validateAccessLeg(t.entry(),t.station(),true);validateAccessLeg(t.onward(),t.station(),false);
        }
    }
    private void validateAccessLeg(Leg leg,UUID station,boolean inbound){
        var e=network.edge(leg.edge()).orElseThrow();
        if(e.mode()!=Mode.WALK||e.revision()<leg.revision()||!(inbound?e.to():e.from()).equals(station))throw new IllegalArgumentException("invalid access route reference");
    }
    private static boolean overlap(StationAccessProfile.Stop a,StationAccessProfile.Stop b){
        return a.queue().stream().anyMatch(b.walk()::contains)||a.egress().stream().anyMatch(b.walk()::contains)||b.queue().stream().anyMatch(a.walk()::contains)||b.egress().stream().anyMatch(a.walk()::contains);
    }
    private void rejectPrivateAccessOverlap(StationAccessProfile p){
        for(var id:stationAccess.keySet())if(!id.equals(p.service()))for(var a:p.stops())for(var b:accessProfile(id).stops())if(overlap(a,b))throw new IllegalArgumentException("station private access overlap");
    }
    /** Read-only proposed configuration gate. Never commits, retains a lease or grants physical proof. */
    public void validateStationAccessProposal(StationAccessProfile profile){
        journal.requireHealthy();var s=requireService(profile.service());
        if(space.layout(s.id()).isEmpty())throw new IllegalArgumentException("no commissioned layout");
        if(!profile.stops().stream().map(StationAccessProfile.Stop::station).toList().equals(s.stations().stream().map(Station::node).toList())||!currentAccessRoutes(profile))throw new IllegalArgumentException("station access stop/route identity");
        validateAccessStructure(profile);if(!currentAccessGeometry(profile))throw new IllegalArgumentException("station cell not owned or inside shaft");rejectPrivateAccessOverlap(profile);
        var previous=accessProfile(s.id());if(previous!=null){if(!previous.equals(profile))throw new IllegalArgumentException("station access immutable");return;}
        requireDrainedStationAccess(s);
    }
    /** Full profile installed in one journal frame. Immutable; explicit future migration required to replace. */
    public Transition<Boolean> planStationAccess(StationAccessProfile profile,StationCommissionPort proof){
        journal.requirePlanning();validateStationAccessProposal(profile);var s=requireService(profile.service());
        if(accessProfile(s.id())!=null)return Transition.done(false);
        if(!proof.commissioned(s,space.layout(s.id()).orElseThrow(),profile))throw new IllegalArgumentException("station access not commissioned");
        return Transition.of(true,profile.stops().stream().map(t->StationAccessProfile.encode(accessEventKind(profile,false),s.id(),profile.palette(),t)).toList());
    }
    private void requireDrainedStationAccess(Service s){
        if(ticketCounts.containsKey(s.id())||!workFor(s.id()).isEmpty()||carIds(s.id()).isEmpty()||carIds(s.id()).stream().map(this::requireCar).anyMatch(c->c.phase()!=Phase.IDLE))throw new IllegalArgumentException("station access requires drained idle service");
    }
    private void installStationAccess(Event e){
        var f=e.fields();var s=requireService(UUID.fromString(f.getFirst()));var l=space.layout(s.id()).orElseThrow();
        var t=StationAccessProfile.decode(e,l.dimension());var palette=new CabinGeometry.Palette(f.get(2),f.get(3),f.get(4));
        s.station(t.station());var previous=stationPalettes.putIfAbsent(s.id(),palette);
        if(previous!=null&&!previous.equals(palette)||stationAccess.computeIfAbsent(s.id(),k->new HashMap<>()).putIfAbsent(t.station(),t)!=null)throw new IllegalStateException("duplicate or inconsistent station access");
    }
    // A profile frame cannot be a partial registration or be mixed with other commands.
    // Uses already-installed owner state, safe during ordinary replay before journal.open completes.
    private void validateStationAccessFrame(List<Event> events){
        var rows=events.stream().filter(e->e.kind().equals("lift.station.access.v1")||e.kind().equals("lift.station.access.v2")).toList();if(rows.isEmpty())return;
        var s=requireService(UUID.fromString(rows.getFirst().fields().getFirst()));
        if(rows.size()!=events.size()||rows.size()!=s.stations().size()||stationAccess.containsKey(s.id())||space.layout(s.id()).isEmpty())throw new IllegalArgumentException("incomplete or duplicate station access frame");
        requireDrainedStationAccess(s);
        var first=rows.getFirst();var stops=new ArrayList<StationAccessProfile.Stop>();
        for(int i=0;i<rows.size();i++){
            var row=rows.get(i);var f=row.fields();var stop=StationAccessProfile.decode(row,space.layout(s.id()).orElseThrow().dimension());
            if(!row.kind().equals(first.kind())||!f.getFirst().equals(s.id().toString())||!stop.station().equals(s.stations().get(i).node())||!f.subList(2,5).equals(first.fields().subList(2,5)))throw new IllegalArgumentException("station access frame identity");
            stops.add(stop);
        }
        var f=first.fields();new StationAccessProfile(s.id(),new CabinGeometry.Palette(f.get(2),f.get(3),f.get(4)),stops);
    }
    private static String accessEventKind(StationAccessProfile p,boolean snapshot){return (snapshot?"snapshot.":"")+"lift.station.access."+(p.roomBound()?"v2":"v1");}
    private Stream<Event> stationAccessSnapshot(){return stationAccess.keySet().stream().sorted().map(this::accessProfile).flatMap(p->p.stops().stream().map(t->StationAccessProfile.encode(accessEventKind(p,true),p.service(),p.palette(),t)));}
    private final Map<UUID,Car> cars=new HashMap<>();
    private final NavigableSet<UUID> activeCarIds=new TreeSet<>();
    private final Map<UUID,Integer> ticketCounts=new HashMap<>();
    private void refreshCar(UUID service){for(var id:carIds(service)){var c=cars.get(id);if(c.phase()!=Phase.IDLE&&c.phase()!=Phase.DORMANT||ticketCounts.containsKey(service))activeCarIds.add(id);else activeCarIds.remove(id);}}
    private void addDemand(UUID service){ticketCounts.merge(service,1,Math::addExact);refreshCar(service);}
    private void removeDemand(UUID service){ticketCounts.compute(service,(k,n)->n==1?null:n-1);refreshCar(service);}
    private record Deadline(long tick,UUID car) implements Comparable<Deadline>{public int compareTo(Deadline other){int cmp=Long.compare(tick,other.tick);return cmp==0?car.compareTo(other.car):cmp;}}
    private final NavigableSet<Deadline> deadlines=new TreeSet<>();
    private static boolean timed(Car c){return c.phase()==Phase.MOVING||c.phase()==Phase.BOARD;}
    private void index(Car c){if(timed(c))deadlines.add(new Deadline(c.due(),c.id()));}
    private void unindex(Car c){if(timed(c))deadlines.remove(new Deadline(c.due(),c.id()));}
    public int activeCarCount(){journal.requireHealthy();return activeCarIds.size();}
    public Optional<Car> nextActiveCar(UUID after){journal.requireHealthy();if(activeCarIds.isEmpty())return Optional.empty();UUID id=after==null?activeCarIds.first():activeCarIds.higher(after);return Optional.of(cars.get(id==null?activeCarIds.first():id));}
    public OptionalLong nextFutureDue(){journal.requireHealthy();var n=deadlines.higher(new Deadline(now(),new UUID(Long.MAX_VALUE,Long.MAX_VALUE)));return n==null?OptionalLong.empty():OptionalLong.of(n.tick());}
    private final Map<UUID,NavigableSet<UUID>> carsForService=new HashMap<>();
    private NavigableSet<UUID> carIds(UUID service){return carsForService.getOrDefault(service,Collections.emptyNavigableSet());}
    private Car primary(UUID service){return requireCar(carIds(service).first());}
    private List<Car> otherCars(Car c){return carIds(c.service()).stream().filter(id->!id.equals(c.id())).map(cars::get).toList();}
    private final Map<UUID,Ticket> tickets=new HashMap<>();
    private final LiftQueueIndex queue=new LiftQueueIndex();
    private final DirectionalStopPlanner planner=new DirectionalStopPlanner();
    private final LiftHealth health;
    private final UUID session=UUID.randomUUID();
    private final Map<UUID,Long> observationEpochs=new HashMap<>();
    private final Set<UUID> armed=new HashSet<>();
    private long order;
    // A runtime boarding window counts actual unfenced ordinary Posts, not
    // calendar catch-up. The Fleet owns the only expiry predicate.
    private boolean runtimeBoarding;
    private long availableBoardingPosts;
    private final Map<UUID,Long> boardingStarts=new HashMap<>();
    /** Called once from SimulationRoot's guarded normal Post, before the lane
     * is pumped. Never read uninstalled state or grant credit for skipped Posts. */
    public void normalBoardingPost(boolean available){
        journal.checkThread();
        runtimeBoarding=true;
        if(available)availableBoardingPosts=Math.addExact(availableBoardingPosts,1);
    }
    /** A replayed BOARD has no current-session opportunity grant. Recover
     * existing physical board proof first, otherwise use safe return/close.
     * Direct synchronous logical operations keep their calendar policy. */
    public boolean boardingExpired(Car c){
        journal.requireHealthy();
        if(c.phase()!=Phase.BOARD||!c.equals(cars.get(c.id())))throw new IllegalArgumentException("stale boarding window");
        if(!runtimeBoarding)return now()>=c.due();
        var start=boardingStarts.get(c.id());
        return start==null||availableBoardingPosts-start>=requireService(c.service()).boardingWindowTicks();
    }
    public LiftFleet(JournalEngine journal,PersonRegistry people,TripCoordinator trips,RouteNetwork network,CalendarTimeline calendar){
        this.journal=journal;this.people=people;this.trips=trips;this.network=network;this.calendar=calendar;
        health=new LiftHealth(journal);
        journal.registerModule(new CheckpointModule("lift-fleet-v1",Map.ofEntries(
                Map.entry("lift.station.access.v1",this::installStationAccess),Map.entry("lift.station.access.v2",this::installStationAccess),Map.entry("lift.service.v1",this::installService),Map.entry("lift.layout.v1",this::installLayout),Map.entry("lift.car.create.v1",this::installCar),Map.entry("lift.car.step.v1",this::applyCar),
                Map.entry("lift.ticket.queue.v1",this::installTicket),Map.entry("lift.ticket.state.v1",this::applyTicket),Map.entry("lift.ticket.exit.v1",this::removeTicket),Map.entry("lift.ticket.cancel.v1",this::removeTicket),Map.entry("lift.ticket.withdraw.v1",this::removeTicket),Map.entry("lift.player.exit.v1",this::removeTicket),Map.entry("lift.player.cancel.v1",this::removeTicket),Map.entry("lift.leg.cancel.v1",this::validateUnqueuedCancel),Map.entry("lift.work.grant.v1",this::installWork),Map.entry("lift.work.release.v1",this::releaseWork)),
                Map.of("snapshot.lift.station.access.v1",this::installStationAccess,"snapshot.lift.station.access.v2",this::installStationAccess,"snapshot.lift.meta.v1",this::restoreMeta,"snapshot.lift.service.v1",this::installService,"snapshot.lift.layout.v1",this::installLayout,"snapshot.lift.car.v1",this::installCar,"snapshot.lift.ticket.v1",this::restoreTicket,"snapshot.lift.work.v1",this::restoreWork),this::snapshot));
        journal.registerTransactionValidator(this::validateReleaseFrame);journal.registerTransactionValidator(this::validateStationAccessFrame);
        people.installCarrierGuard(id->{var t=tickets.get(id);return t!=null&&t.state()!=TicketState.WAITING;});
        people.installPlayerIdentityGuard(id->{var t=tickets.get(id);return t!=null&&t.player();});
    }
    /** Bounded first ordinary composition: exactly one existing service and one car.
     * Not a physical or reconciliation receipt. */
    public int serviceCount(){journal.requireHealthy();return services.size();}
    public Optional<Car> soleCar(){
        journal.requireHealthy();return services.size()==1&&cars.size()==1?Optional.of(cars.values().iterator().next()):Optional.empty();
    }
    public Optional<Service> service(UUID id){journal.requireHealthy();return Optional.ofNullable(services.get(id));}
    public Optional<Car> car(UUID id){journal.requireHealthy();return Optional.ofNullable(cars.get(id));}
    public Optional<Ticket> ticket(UUID person){journal.requireHealthy();return Optional.ofNullable(tickets.get(person));}
    public int activeTickets(){journal.requireHealthy();return tickets.size();}
    public List<Ticket> manifest(UUID car){journal.requireHealthy();requireCar(car);return queue.custody(car);}
    public List<Ticket> queueHead(UUID service,UUID station,Direction direction,int limit){journal.requireHealthy();if(limit<1||limit>128||direction==Direction.NONE)throw new IllegalArgumentException("queue budget/direction");var s=requireService(service);s.station(station);return queue.head(s,station,direction,limit);}
    public Optional<Action> action(UUID car){journal.requireHealthy();return Optional.of(actionFor(requireCar(car)));}
    private Action actionFor(Car c){return new Action(c.id(),c.revision(),session,observationEpochs.getOrDefault(c.service(),0L),c.phase());}
    /** Observation invalidation is allowed while the journal is waiting for a disk ACK.
     * The callback runs on the owner thread, never touches Minecraft and does not mutate durable state. */
    public void invalidateShaftObservation(UUID service){
        journal.checkThread();if(!services.containsKey(service))return;
        armed.removeAll(carIds(service));armedWork.removeAll(workByService.getOrDefault(service,Set.of()));observationEpochs.merge(service,1L,Math::addExact);
    }
    public boolean reconciled(UUID service){journal.requireHealthy();return !carIds(service).isEmpty()&&armed.containsAll(carIds(service));}
    public boolean reconciledCar(UUID car){journal.requireHealthy();return armed.contains(car);}
    public Optional<ShaftSpaceIndex.Layout> layout(UUID service){journal.requireHealthy();return space.layout(service);}
    public List<ShaftSpaceIndex.Box> envelope(UUID car){journal.requireHealthy();var c=requireCar(car);return space.envelope(requireService(c.service()),c);}
    /** Committed moving action only; no physical arrival, pose inference or write occurs here. */
    public Optional<CabinGeometry.Step> carrierStep(Action action,CabinGeometry.Pose from,CabinGeometry.Palette palette){
        journal.requireHealthy();var c=cars.get(action.car());if(c==null||!actionFor(c).equals(action)||!armed.contains(c.id())||c.phase()!=Phase.MOVING)return Optional.empty();
        var s=requireService(c.service());var layout=space.layout(s.id()).orElse(null);
        if(layout==null||!CabinGeometry.matches(s,layout)||!health.shaftReady(s.id())||!health.dockReady(s.id(),c.target())||workConflict(c))return Optional.empty();
        var envelope=space.envelope(s,c);return CabinGeometry.step(s,layout,c,from,palette).filter(step->step.expected().keySet().stream().allMatch(key->envelope.stream().anyMatch(b->b.contains(key))));
    }
    /** Only the already armed, stationary dock owner may request a door effect. */
    public boolean doorAuthority(Action a){
        var c=cars.get(a.car());if(c==null||!actionFor(c).equals(a)||!armed.contains(c.id())||c.phase()!=Phase.OPENING&&c.phase()!=Phase.CLOSING)return false;
        var s=requireService(c.service());var l=space.layout(s.id()).orElse(null);
        return l!=null&&CabinGeometry.matches(s,l)&&health.shaftReady(s.id())&&health.dockReady(s.id(),c.station())&&!workConflict(c)&&conflict(c).isEmpty();
    }
    /** A committed empty-car dock handoff, never idle eviction. The same Fleet
     * retains the physical dock until PARK is proven and reserves it before RESTORE. */
    public boolean dockLifecycleAuthority(Action a){
        journal.requireHealthy();var c=cars.get(a.car());
        if(c==null||!actionFor(c).equals(a)||!armed.contains(c.id())||!queue.custody(c.id()).isEmpty())return false;
        if(c.phase()!=Phase.PARKING&&c.phase()!=Phase.RESTORING||c.phase()==Phase.PARKING&&!validParkingDemand(c))return false;
        var s=requireService(c.service());var l=space.layout(s.id()).orElse(null);
        return l!=null&&CabinGeometry.matches(s,l)&&health.shaftReady(s.id())&&health.dockReady(s.id(),c.station())&&!workConflict(c)&&conflict(c).isEmpty();
    }
    public boolean allowsOrdinaryWrite(CellKey cell){journal.requireHealthy();return space.shaftAt(cell).isEmpty();}
    public boolean allowsWrite(OperationId operation,TowerId tower,CellKey cell){
        journal.requireHealthy();var shaft=space.shaftAt(cell);if(shaft.isEmpty())return true;var p=workPermits.get(operation);
        return p!=null&&armedWork.contains(operation)&&p.service().equals(shaft.get())&&p.cell().equals(cell)&&requireService(p.service()).tower().equals(tower)&&workDisabled(p);
    }
    private boolean workDisabled(WorkPermit p){return isWorkDisabled(health.state(p.service(),p.station()).condition());}
    private static boolean isWorkDisabled(LiftHealth.Condition c){return c==LiftHealth.Condition.PLANNED_DISABLED||c==LiftHealth.Condition.SHAFT_UNSAFE||c==LiftHealth.Condition.DOCK_UNSAFE;}
    private boolean carConflict(WorkPermit p){var s=requireService(p.service());return carIds(p.service()).stream().map(cars::get).flatMap(c->space.envelope(s,c).stream()).anyMatch(p.volume()::overlaps);}
    private boolean workConflict(Car c){var volume=space.envelope(requireService(c.service()),c);return workFor(c.service()).stream().anyMatch(p->volume.stream().anyMatch(p.volume()::overlaps));}
    private boolean validWorkVolume(WorkPermit p){
        var s=requireService(p.service());var l=space.layout(s.id()).orElseThrow();
        if(!l.volume(s).contains(p.volume()))return false;
        if(p.station()==null)return true;
        var y=s.station(p.station()).height();return l.stationRow(y).contains(p.volume());
    }
    public Transition<Optional<WorkPermit>> planGrantWork(long expectedWatermark,UUID service,UUID station,OperationId operation,CellKey cell,ShaftSpaceIndex.Box volume,WorkProof proof){
        journal.requirePlanning();if(expectedWatermark!=workSerial||workPermits.containsKey(operation))return Transition.done(Optional.empty());
        var p=new WorkPermit(Math.addExact(workSerial,1),service,station,operation,cell,volume);
        if(!validWorkVolume(p)||!workDisabled(p)||carConflict(p)||workFor(service).size()>=128||workFor(service).stream().anyMatch(o->o.volume().overlaps(volume)||managed(o)&&Objects.equals(o.station(),station)))return Transition.done(Optional.empty());
        long epoch=observationEpochs.getOrDefault(service,0L);
        if(!commissionClear.test(volume)||!proof.verified(p)||!sameEpoch(service,epoch))return Transition.done(Optional.empty());
        return Transition.of(Optional.of(p),workEvent("lift.work.grant.v1",p)).after(()->armWork(p,epoch));
    }
    /** Normal crew work is one exclusive station access transaction, not a separate
     * maintenance state machine. The existing permit carries the closure scope; generic damage/repair
     * authority stays distinct even if a fault changes the health reason. */
    private static String crewReason(WorkPermit p){return "CREW_STATION_WORK:"+p.operation().value();}
    private boolean managed(WorkPermit p){return p.stationManaged();}
    public Optional<WorkPermit> managedWorkAt(CellKey cell){
        journal.requireHealthy();return space.shaftAt(cell).flatMap(id->workFor(id).stream().filter(p->p.cell().equals(cell)&&managed(p)).findFirst());
    }
    private boolean crosses(Service s,UUID from,UUID to,ShaftSpaceIndex.Box volume){
        if(from.equals(to))return false;
        var c=new Car(primary(s.id()).id(),s.id(),from,to,s.direction(from,to),Phase.MOVING,1,0);
        return space.envelope(s,c).stream().anyMatch(volume::overlaps);
    }
    private boolean promiseConflict(WorkPermit p){
        var s=requireService(p.service());
        for(var id:carIds(s.id())){
            var c=requireCar(id);
            if(p.station().equals(c.target())||p.station().equals(c.station())&&c.phase()!=Phase.DORMANT&&c.phase()!=Phase.IDLE)return true;
            var from=c.target()==null?c.station():c.target();
            for(var t:queue.custody(id))if(p.station().equals(c.station())||p.station().equals(t.to())||crosses(s,from,t.to(),p.volume()))return true;
        }
        return false;
    }
    private boolean managedTravelClear(UUID service,UUID from,UUID to){
        var s=requireService(service);return workFor(service).stream().filter(this::managed).noneMatch(p->crosses(s,from,to,p.volume()));
    }
    /** All old riders/active target claims are respected before closing a station.
     * A denied request has no health event, no permit and no journal retry. */
    public Transition<Optional<WorkPermit>> planBeginStationWork(long expectedWatermark,UUID service,UUID station,OperationId operation,CellKey cell,ShaftSpaceIndex.Box volume,WorkProof proof){
        journal.requirePlanning();Objects.requireNonNull(station);var old=health.state(service,station);
        if(expectedWatermark!=workSerial||workPermits.containsKey(operation)||old.condition()!=LiftHealth.Condition.READY||!health.shaftReady(service))return Transition.done(Optional.empty());
        var p=new WorkPermit(Math.addExact(workSerial,1),service,station,operation,cell,volume,true);
        if(!validWorkVolume(p)||carConflict(p)||promiseConflict(p)||workFor(service).size()>=128||workFor(service).stream().anyMatch(o->station.equals(o.station())||o.volume().overlaps(volume)))return Transition.done(Optional.empty());
        long epoch=observationEpochs.getOrDefault(service,0L);
        if(!commissionClear.test(volume)||!proof.verified(p)||!sameEpoch(service,epoch))return Transition.done(Optional.empty());
        var disable=health.planChange(old.key(),old.revision(),LiftHealth.Condition.PLANNED_DISABLED,crewReason(p),(a,b,c)->true);
        var events=new ArrayList<>(disable.events());events.add(workEvent("lift.work.grant.v1",p));
        return Transition.of(Optional.of(p),events).after(()->{
            boolean fresh=sameEpoch(service,epoch);invalidateShaftObservation(service);
            if(fresh)armWork(p,observationEpochs.getOrDefault(service,0L));
        });
    }
    /** Release and re-enable together; neither a timer nor a vanished worker is a proof.
     * Re-arm of other native cars remains subject to their existing fresh readback. */
    public Transition<Boolean> planFinishStationWork(WorkPermit expected,WorkProof clearance,WorkProof restored){
        journal.requirePlanning();if(!expected.equals(workPermits.get(expected.operation()))||!managed(expected)||!workDisabled(expected))return Transition.done(false);
        var old=health.state(expected.service(),expected.station());long epoch=observationEpochs.getOrDefault(expected.service(),0L);
        if(!commissionClear.test(expected.volume())||!clearance.verified(expected)||!sameEpoch(expected.service(),epoch))return Transition.done(false);
        var events=new ArrayList<Event>();events.add(workEvent("lift.work.release.v1",expected));
        if(old.condition()==LiftHealth.Condition.PLANNED_DISABLED){
            if(!restored.verified(expected)||!sameEpoch(expected.service(),epoch))return Transition.done(false);
            var ready=health.planChange(old.key(),old.revision(),LiftHealth.Condition.READY,"CREW_STATION_WORK_CLEARED",(a,b,c)->true);events.addAll(ready.events());
        }
        return Transition.of(true,events).after(()->invalidateShaftObservation(expected.service()));
    }
    private boolean sameEpoch(UUID service,long epoch){return observationEpochs.getOrDefault(service,0L)==epoch;}
    private void armWork(WorkPermit p,long epoch){if(p.equals(workPermits.get(p.operation()))&&observationEpochs.getOrDefault(p.service(),0L)==epoch)armedWork.add(p.operation());}
    public Transition<Boolean> planReconcileWork(WorkPermit expected,WorkProof proof){
        journal.requirePlanning();long epoch=observationEpochs.getOrDefault(expected.service(),0L);if(!expected.equals(workPermits.get(expected.operation()))||!workDisabled(expected)||carConflict(expected)||!proof.verified(expected)||!sameEpoch(expected.service(),epoch))return Transition.done(false);
        return Transition.done(true).after(()->armWork(expected,epoch));
    }
    public Transition<Boolean> planReleaseWork(WorkPermit expected,WorkProof clearance){
        journal.requirePlanning();long epoch=observationEpochs.getOrDefault(expected.service(),0L);if(!expected.equals(workPermits.get(expected.operation()))||managed(expected)||!commissionClear.test(expected.volume())||!clearance.verified(expected)||!sameEpoch(expected.service(),epoch))return Transition.done(false);
        return Transition.of(true,workEvent("lift.work.release.v1",expected));
    }
    private static Event workEvent(String kind,WorkPermit p){var c=p.cell();var b=p.volume();var legacy=Event.of(kind,p.serial(),p.service(),p.station()==null?"":p.station(),p.operation().value(),c.dimension(),c.x(),c.y(),c.z(),b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ());if(!p.stationManaged())return legacy;var fields=new ArrayList<>(legacy.fields());fields.add("true");return new Event(kind,fields);}
    private static WorkPermit decodeWork(Event e){var f=e.fields();if(f.size()!=14&&(f.size()!=15||!f.get(14).equals("true")))throw new IllegalArgumentException("work event schema");var c=new CellKey(f.get(4),Integer.parseInt(f.get(5)),Integer.parseInt(f.get(6)),Integer.parseInt(f.get(7)));return new WorkPermit(Long.parseLong(f.get(0)),UUID.fromString(f.get(1)),f.get(2).isEmpty()?null:UUID.fromString(f.get(2)),new OperationId(UUID.fromString(f.get(3))),c,new ShaftSpaceIndex.Box(c.dimension(),Long.parseLong(f.get(8)),Long.parseLong(f.get(9)),Long.parseLong(f.get(10)),Long.parseLong(f.get(11)),Long.parseLong(f.get(12)),Long.parseLong(f.get(13))),f.size()>14&&Boolean.parseBoolean(f.get(14)));}
    private void installWork(Event e){var p=decodeWork(e);if(p.serial()!=Math.addExact(workSerial,1))throw new IllegalStateException("work serial");workSerial=p.serial();putWork(p);}
    private void restoreWork(Event e){var p=decodeWork(e);if(p.serial()>workSerial)throw new IllegalStateException("work watermark");putWork(p);}
    private void putWork(WorkPermit p){if(!validWorkVolume(p)||carConflict(p)||workFor(p.service()).stream().anyMatch(o->o.volume().overlaps(p.volume())||(managed(o)||managed(p))&&Objects.equals(o.station(),p.station()))||workPermits.putIfAbsent(p.operation(),p)!=null)throw new IllegalStateException("work envelope conflict");workByService.computeIfAbsent(p.service(),s->new HashSet<>()).add(p.operation());}
    private void releaseWork(Event e){var p=decodeWork(e);if(!workPermits.remove(p.operation(),p))throw new IllegalStateException("stale work release");var set=workByService.get(p.service());set.remove(p.operation());if(set.isEmpty())workByService.remove(p.service());armedWork.remove(p.operation());}

    /** Every startup/rejoin must reconcile the whole car, manifest, doors and swept-volume authority.
     * No current observation is serialized in a checkpoint; a new session starts unarmed. */
    public Transition<Result> planReconcile(Action action,EvidencePort port){
        journal.requirePlanning();var c=cars.get(action.car());
        if(c==null||!actionFor(c).equals(action))return stale();
        if(!proven(Check.REJOIN,c,List.of(),port))return blocked("REJOIN_UNVERIFIED");
        return done(Outcome.PROGRESSED,"SESSION_RECONCILED").after(()->{
            if(actionFor(requireCar(c.id())).equals(action))armed.add(c.id());
        });
    }
    private Car requireCar(UUID id){return Optional.ofNullable(cars.get(id)).orElseThrow(()->new IllegalArgumentException("unknown car"));}
    private Service requireService(UUID id){return Optional.ofNullable(services.get(id)).orElseThrow(()->new IllegalArgumentException("unknown service"));}
    private Ticket requireTicket(UUID person){return Optional.ofNullable(tickets.get(person)).orElseThrow(()->new IllegalArgumentException("unknown ticket"));}
    private long now(){return calendar.state().orElseThrow().cursor();}
    private boolean mixedLayoutTower(Service candidate,boolean geometric){return services.values().stream().anyMatch(s->!s.id().equals(candidate.id())&&s.tower().equals(candidate.tower())&&space.layout(s.id()).isPresent()!=geometric);}
    public Transition<Boolean> planRegister(Service s,UUID car,UUID initial,CommissionPort port){
        journal.requirePlanning();validateService(s);s.station(initial);Objects.requireNonNull(car);
        if(services.containsKey(s.id())||cars.containsKey(car)||mixedLayoutTower(s,false))throw new IllegalArgumentException("service/car already registered or tower requires geometry");
        if(!port.commissioned(s,car,initial))throw new IllegalArgumentException("shaft not commissioned");
        return Transition.of(true,serviceEvent("lift.service.v1",s),carEvent("lift.car.create.v1",new Car(car,s.id(),initial,null,Direction.NONE,Phase.IDLE,1,0)));
    }
    /** Geometry-aware commissioning is a separate explicit contract, never inferred from old stop coordinates. */
    public Transition<Boolean> planRegister(Service s,UUID car,UUID initial,ShaftSpaceIndex.Layout layout,GeometryPort port){
        journal.requirePlanning();validateInitialGeometryProposal(s,car,initial,layout);
        if(!port.commissioned(s,layout,car,initial))throw new IllegalArgumentException("shaft geometry not commissioned or conflicts");
        return Transition.of(true,serviceEvent("lift.service.v1",s),ShaftSpaceIndex.event("lift.layout.v1",s.id(),layout),carEvent("lift.car.create.v1",new Car(car,s.id(),initial,null,Direction.NONE,Phase.IDLE,1,0)));
    }
    /** Same logical checks before watch acquisition and again in the registration frame.
     * Not a physical read or reservation. */
    public void validateInitialGeometryProposal(Service s,UUID car,UUID initial,ShaftSpaceIndex.Layout layout){
        journal.requireHealthy();validateService(s);s.station(initial);Objects.requireNonNull(car);
        if(services.containsKey(s.id())||cars.containsKey(car)||mixedLayoutTower(s,true)||!validLayout(s,layout)||!layoutOwned.test(s,layout.volume(s))||!space.available(s,layout)||!commissionClear.test(layout.volume(s)))throw new IllegalArgumentException("shaft geometry not commissioned or conflicts");
    }
    /** Explicit single-service legacy upgrade only, after the old transport obligations are drained. */
    public Transition<Boolean> planAttachLayout(UUID service,ShaftSpaceIndex.Layout layout,GeometryPort proof){
        journal.requirePlanning();var s=requireService(service);var c=primary(service);
        if(space.layout(service).isPresent()||carIds(service).size()!=1||c.phase()!=Phase.IDLE||ticketCounts.containsKey(service)||mixedLayoutTower(s,true))return Transition.done(false);
        if(!validLayout(s,layout)||!layoutOwned.test(s,layout.volume(s))||!space.available(s,layout)||!commissionClear.test(layout.volume(s))||!proof.commissioned(s,layout,c.id(),c.station()))return Transition.done(false);
        return Transition.of(true,ShaftSpaceIndex.event("lift.layout.v1",service,layout)).after(()->invalidateShaftObservation(service));
    }
    public Transition<Boolean> planAddCar(UUID service,UUID car,UUID initial,GeometryPort port){
        journal.requirePlanning();var s=requireService(service);s.station(initial);var layout=space.layout(service).orElseThrow(()->new IllegalArgumentException("legacy shaft requires explicit geometry"));
        var c=new Car(car,service,initial,null,Direction.NONE,Phase.IDLE,1,0);
        if(cars.containsKey(car)||carIds(service).size()>=64||conflict(c).isPresent()||workConflict(c)||!health.shaftReady(service)||!health.dockReady(service,initial)||!port.commissioned(s,layout,car,initial))throw new IllegalArgumentException("additional car not commissioned or conflicts");
        if(otherCars(c).stream().anyMatch(o->claims(o,initial)))throw new IllegalArgumentException("destination already promised");
        return Transition.of(true,carEvent("lift.car.create.v1",c));
    }
    private boolean validLayout(Service s,ShaftSpaceIndex.Layout l){
        if(l.verticalReference()==ShaftSpaceIndex.VerticalReference.STANDING_FEET&&!CabinGeometry.matches(s,l))return false;
        int prior=s.stations().getFirst().height();for(var stop:s.stations()){
            if(!network.node(stop.node()).orElseThrow().anchor().dimension().equals(l.dimension())||stop.height()!=prior&&(long)stop.height()-prior<l.height())return false;prior=stop.height();
        }return true;
    }
    private void validateService(Service s){for(var stop:s.stations()){
        var n=network.node(stop.node()).orElseThrow();if(!n.tower().equals(s.tower())||n.anchor().y()!=stop.height())throw new IllegalArgumentException("station topology mismatch");
    }}
    public LiftHealth.State health(UUID service,UUID station){var s=requireService(service);if(station!=null)s.station(station);return health.state(service,station);}
    /** Trusted damage/admin/repair owner. New fault invalidates live projection; repair is not a fresh reconcile. */
    public Transition<LiftHealth.State> planHealth(UUID service,UUID station,long expected,LiftHealth.Condition condition,String reason,LiftHealth.HealthPort port){
        journal.requirePlanning();var s=requireService(service);if(station!=null)s.station(station);
        if(workFor(service).stream().anyMatch(p->Objects.equals(p.station(),station)&&(!isWorkDisabled(condition)||managed(p)&&condition==LiftHealth.Condition.PLANNED_DISABLED)))throw new IllegalArgumentException("shaft work still active");
        var transition=health.planChange(new LiftHealth.Key(service,station),expected,condition,reason,port);
        return transition.events().isEmpty()?transition:transition.after(()->invalidateShaftObservation(service));
    }
    /** A destination of this service, independent of car occupancy, current movement
     * phase or session reconciliation. Excludes disabled/unsafe travel. Not a grant. */
    public boolean playerCallReachable(UUID service,UUID from,UUID to){
        journal.requireHealthy();var s=requireService(service);s.station(from);s.station(to);
        return !from.equals(to)&&health.shaftReady(service)&&health.callReady(service,from)&&health.dockReady(service,to)&&managedTravelClear(service,from,to);
    }
    /** Admission additionally requires live reconciliation, never an empty car. */
    public boolean playerCallAvailable(UUID service,UUID from,UUID to){
        return playerCallReachable(service,from,to)&&reconciled(service);
    }
    /** Existing waiting and custodial demand; admission limits are derived from
     * the reviewed ordinary geometry, not a second passenger or seat owner. */
    public long playerDemandCount(UUID service){
        journal.requireHealthy();requireService(service);
        return tickets.values().stream().filter(t->t.player()&&t.service().equals(service)).count();
    }
    public boolean hasPlayerDemand(UUID service){return playerDemandCount(service)>0;}
    private boolean callsAllowed(Ticket t){return health.callReady(t.service(),t.from())&&health.dockReady(t.service(),t.to());}
    private boolean eligible(Ticket t,AccessPolicy policy){
        if(!managedTravelClear(t.service(),t.from(),t.to()))return false;
        if(t.player())return callsAllowed(t)&&policy.allowedPlayer(t.person(),requireService(t.service()));
        var trip=currentTrip(t);return callsAllowed(t)&&network.current(new Leg(trip.current().edge(),trip.current().revision())).isPresent()&&policy.allowed(people.require(t.person()),requireService(t.service()));
    }
    private TripCoordinator.Trip currentTrip(Ticket t){
        var trip=trips.trip(t.person()).orElseThrow(()->new IllegalArgumentException("no active trip"));
        if(trip.serial()!=t.trip()||trip.index()!=t.leg()||trip.current().mode()!=Mode.LIFT||!trip.current().from().equals(t.from())||!trip.current().to().equals(t.to()))throw new IllegalArgumentException("ticket/leg mismatch");return trip;
    }
    public Transition<Ticket> planQueue(UUID person,long serial,int leg,UUID service,AccessPolicy policy,EvidencePort port){
        journal.requirePlanning();var old=tickets.get(person);
        if(old!=null){if(old.player()||old.trip()!=serial||old.leg()!=leg||!old.service().equals(service))throw new IllegalArgumentException("person already has a lift ticket");return Transition.done(old);}
        var trip=trips.trip(person).orElseThrow();var step=trip.current();var s=requireService(service);var p=people.require(person);
        if(trip.serial()!=serial||trip.index()!=leg||step.mode()!=Mode.LIFT||network.current(new Leg(step.edge(),step.revision())).isEmpty()||!policy.allowed(p,s))throw new QueueUnavailable("invalid lift leg/access");
        s.station(step.from());s.station(step.to());
        var t=new Ticket(person,serial,leg,service,step.from(),step.to(),Math.addExact(order,1),TicketState.WAITING);
        if(!callsAllowed(t))throw new QueueUnavailable("station unavailable");
        var c=primary(service);if(!proven(Check.QUEUE,c,List.of(t),port))throw new QueueUnavailable("queue admission unverified");
        return Transition.of(t,ticketEvent("lift.ticket.queue.v1",t));
    }
    /** Trusted server player admission. Same FIFO, capacity and manifest, but no NPC/trip creation.
     * Physical proof must check actual server player and station; clients cannot self-certify.
     * Default access policy denies players. The current NPC-only native adapter denies this proof. */
    public Transition<Ticket> planPlayerQueue(UUID player,UUID service,UUID from,UUID to,AccessPolicy policy,EvidencePort port){
        journal.requirePlanning();Objects.requireNonNull(player);var s=requireService(service);s.station(from);s.station(to);
        if(!people.externalPlayerIdentity(player)||!policy.allowedPlayer(player,s))throw new QueueUnavailable("PLAYER_IDENTITY_OR_ACCESS");
        var old=tickets.get(player);
        if(old!=null){if(!old.player()||!old.service().equals(service)||!old.from().equals(from)||!old.to().equals(to))throw new QueueUnavailable("PLAYER_ALREADY_HAS_TICKET");return Transition.done(old);}
        long serial=Math.addExact(order,1);var t=new Ticket(player,serial,0,service,from,to,serial,TicketState.WAITING,null,PassengerKind.PLAYER);
        if(!callsAllowed(t)||!proven(Check.QUEUE,primary(service),List.of(t),port))throw new QueueUnavailable("PLAYER_QUEUE_UNVERIFIED");
        return Transition.of(t,ticketEvent("lift.ticket.queue.v1",t));
    }
    /** Bounded per shaft. A stale/blocked waiting ticket must be cancelled safely, never silently discarded. */
    public Transition<Result> planDispatch(Action a,AccessPolicy policy,EvidencePort port){
        journal.requirePlanning();var c=current(a,Phase.IDLE);if(c==null)return stale();var s=requireService(c.service());
        if(!health.shaftReady(s.id()))return blocked("SHAFT_UNSAFE");
        var stop=planner.next(s,c,queue,t->eligible(t,policy)&&availableCall(c,t));if(stop.isEmpty())return queue.hasWaiting(s)?blocked("NO_ELIGIBLE_CALL"):done(Outcome.NO_DEMAND,"IDLE");var selected=stop.get();
        if(!health.dockReady(s.id(),selected.station()))return blocked("DESTINATION_DOCK_UNSAFE");
        // A selected live player call cannot be dispatched on an offscreen certificate.
        var pickup=queue.custody(c.id()).size()<s.capacity()?queue.head(s,selected.station(),selected.direction(),1).stream().filter(Ticket::player).filter(t->eligible(t,policy)&&availableCall(c,t)).toList():List.<Ticket>of();
        if(selected.station().equals(c.station())){
            var intent=next(c,Phase.OPENING,c.station(),null,selected.direction(),now());
            if(!proven(Check.DISPATCH,c,intent,pickup,port))return blocked("DISPATCH_UNVERIFIED");
            return change(c,Phase.OPENING,c.station(),null,selected.direction(),now());
        }
        long travel=Math.multiplyExact(Math.abs((long)s.station(c.station()).height()-s.station(selected.station()).height()),s.ticksPerBlock());
        var intent=next(c,Phase.MOVING,c.station(),selected.station(),selected.direction(),Math.addExact(now(),travel));
        if(workConflict(intent))return blocked("SHAFT_WORK_RESERVED");
        var conflict=conflict(intent);
        if(conflict.isPresent())return resolveConflict(c,intent,conflict.get());
        if(!proven(Check.DISPATCH,c,intent,pickup,port))return blocked("DISPATCH_UNVERIFIED");
        return change(c,Phase.MOVING,c.station(),selected.station(),selected.direction(),intent.due());
    }
    /** All offered/riding destination docks are promises; no circular occupied-dock exchange is admitted. */
    private boolean claims(Car car,UUID station){return queue.custody(car.id()).stream().anyMatch(t->t.to().equals(station));}
    private boolean canAccept(Car c,Ticket t){
        if(space.layout(c.service()).isEmpty())return true;
        for(var other:otherCars(c)){
            if(claims(other,t.from())||claims(other,t.to())||t.to().equals(other.target()))return false;
            if(other.phase()!=Phase.DORMANT&&other.station().equals(t.to())&&!queue.custody(other.id()).isEmpty())return false;
        }return true;
    }
    private boolean availableCall(Car c,Ticket t){
        if(!canAccept(c,t)||!managedTravelClear(c.service(),c.station(),t.from()))return false;
        if(space.layout(c.service()).isEmpty())return true;
        return otherCars(c).stream().noneMatch(o->o.phase()!=Phase.DORMANT&&(t.from().equals(o.station())||t.from().equals(o.target())));
    }
    private Optional<Car> conflict(Car intended){var s=requireService(intended.service());return otherCars(intended).stream().filter(o->space.intersects(s,intended,o)).findFirst();}
    private Transition<Result> resolveConflict(Car requester,Car intended,Car occupant){
        if(!intended.target().equals(occupant.station())||occupant.phase()!=Phase.IDLE||!queue.custody(occupant.id()).isEmpty()||!armed.contains(occupant.id()))return blocked("SHAFT_SWEEP_RESERVED");
        // A specific actual destination conflict, not an idle timeout. Reservation remains until PARK receipt.
        if(!claims(requester,intended.target()))return blocked("DESTINATION_OCCUPIED");
        var parking=new Car(occupant.id(),occupant.service(),occupant.station(),null,Direction.NONE,Phase.PARKING,Math.addExact(occupant.revision(),1),now(),requester.id());
        return Transition.of(new Result(Outcome.PROGRESSED,"DEMAND_PARKING_STARTED"),carEvent("lift.car.step.v1",parking));
    }
    private boolean validParkingDemand(Car c){var requester=cars.get(c.parkingFor());return requester!=null&&requester.service().equals(c.service())&&claims(requester,c.station());}
    public Transition<Result> planParked(Action action,EvidencePort port){
        journal.requirePlanning();var c=current(action,Phase.PARKING);if(c==null)return stale();
        if(!queue.custody(c.id()).isEmpty()||!validParkingDemand(c)||!proven(Check.PARK,c,List.of(),port))return blocked("PARKING_CLEARANCE_UNVERIFIED");
        return change(c,Phase.DORMANT,c.station(),null,Direction.NONE,now());
    }
    public Transition<Result> planRestore(Action action,AccessPolicy policy){
        journal.requirePlanning();var c=current(action,Phase.DORMANT);if(c==null)return stale();var s=requireService(c.service());
        if(!health.shaftReady(s.id())||!health.dockReady(s.id(),c.station()))return blocked("RESTORE_DOCK_UNSAFE");
        var intent=next(c,Phase.RESTORING,c.station(),null,Direction.NONE,now());
        if(workConflict(intent)||conflict(intent).isPresent()||otherCars(c).stream().anyMatch(o->claims(o,c.station())))return blocked("RESTORE_DOCK_RESERVED");
        var call=queue.oldestEligible(s,t->t.from().equals(c.station())&&eligible(t,policy)&&canAccept(c,t));
        if(call.isEmpty())return done(Outcome.NO_DEMAND,"NO_LOCAL_RESTORE_DEMAND");
        return change(c,Phase.RESTORING,c.station(),null,Direction.NONE,now());
    }
    public Transition<Result> planRestored(Action action,EvidencePort port){
        journal.requirePlanning();var c=current(action,Phase.RESTORING);if(c==null)return stale();
        if(!health.shaftReady(c.service())||!health.dockReady(c.service(),c.station())||!proven(Check.RESTORE,c,List.of(),port))return blocked("RESTORE_UNVERIFIED");
        return change(c,Phase.IDLE,c.station(),null,Direction.NONE,now());
    }
    public Transition<Result> planArrive(Action a,EvidencePort port){
        journal.requirePlanning();var c=current(a,Phase.MOVING);if(c==null)return stale();if(now()<c.due())return done(Outcome.WAITING,"TRAVEL_DURATION");
        if(!health.shaftReady(c.service())||!health.dockReady(c.service(),c.target()))return blocked("SHAFT_OR_DOCK_UNSAFE");
        if(!proven(Check.ARRIVE,c,queue.custody(c.id()),port))return blocked("SHAFT_OR_DOCK_UNVERIFIED");
        return change(c,Phase.OPENING,c.target(),null,c.direction(),now());
    }
    public Transition<Result> planOpened(Action a,EvidencePort port){
        journal.requirePlanning();var c=current(a,Phase.OPENING);if(c==null)return stale();
        if(!health.dockReady(c.service(),c.station())||!proven(Check.OPEN,c,List.of(),port))return blocked("OPEN_DOOR_UNVERIFIED");
        return change(c,Phase.ALIGHT,c.station(),null,c.direction(),now());
    }
    /** A physically cleared rider may release custody independently; no boarding
     * window or door closing until every destined rider has actually exited. */
    public Transition<Result> planExit(Action a,EvidencePort port){
        journal.requirePlanning();var c=current(a,Phase.ALIGHT);if(c==null)return stale();var s=requireService(c.service());
        if(!health.dockReady(s.id(),c.station()))return blocked("DOCK_UNSAFE");
        var exiting=queue.custody(c.id()).stream().filter(t->t.to().equals(c.station())).toList();
        if(exiting.stream().anyMatch(t->t.state()!=TicketState.RIDING))throw new IllegalStateException("offered ticket at arrival");
        var due=exiting.stream().filter(t->t.player()||now()>=currentTrip(t).due()).toList();
        if(due.size()==exiting.size()&&proven(Check.EXIT,c,exiting,port))return exitTransition(c,s,exiting,true);
        for(var t:due)if(proven(Check.EXIT,c,List.of(t),port))return exitTransition(c,s,List.of(t),exiting.size()==1);
        return due.isEmpty()&&!exiting.isEmpty()?done(Outcome.WAITING,"TRIP_DURATION"):blocked("EXIT_CLEARANCE_UNVERIFIED");
    }
    private Transition<Result> exitTransition(Car c,Service s,List<Ticket> exiting,boolean complete){
        var events=new ArrayList<Event>();for(var t:exiting){events.add(terminal(t.player()?"lift.player.exit.v1":"lift.ticket.exit.v1",t));if(!t.player())events.addAll(trips.planLiftArrival(t.person(),t.trip(),t.leg(),t.to(),now()).events());}
        var next=complete?next(c,Phase.BOARD,c.station(),null,c.direction(),Math.addExact(now(),s.boardingWindowTicks())):next(c,Phase.ALIGHT,c.station(),null,c.direction(),c.due());
        events.add(carEvent("lift.car.step.v1",next));
        return Transition.of(new Result(Outcome.PROGRESSED,complete?"ALIGHT_COMPLETE":"ALIGHT_PARTIAL"),events);
    }
    /** Reserve compatible FIFO seats in one durable boarding window. Physical motion starts only after ACK.
     * An inaccessible/stale queue head is not skipped within its direction; explicit safe cancellation is required. */
    public Transition<List<Ticket>> planOffer(Action a,AccessPolicy policy,EvidencePort port){
        journal.requirePlanning();var c=current(a,Phase.BOARD);if(c==null)throw new IllegalArgumentException("stale boarding window");var s=requireService(c.service());
        if((runtimeBoarding?boardingExpired(c):now()>c.due())||!health.shaftReady(s.id())||!health.callReady(s.id(),c.station()))return Transition.done(List.of());
        int free=s.capacity()-queue.custody(c.id()).size();var offers=new ArrayList<Ticket>();
        for(var t:queue.head(s,c.station(),c.direction(),free)){
            if(!eligible(t,policy)||!canAccept(c,t))break;
            offers.add(t.offerTo(c.id()));
        }
        // Preserve the FIFO prefix, but an unready later caller must not indefinitely
        // prevent the physically ready head from boarding. The proof port is read-only.
        while(!offers.isEmpty()&&!proven(Check.OFFER,c,offers,port))offers.removeLast();
        if(offers.isEmpty())return Transition.done(List.of());
        var events=new ArrayList<Event>();offers.forEach(t->events.add(ticketEvent("lift.ticket.state.v1",t)));events.add(carEvent("lift.car.step.v1",next(c,Phase.BOARD,c.station(),null,c.direction(),c.due())));
        return Transition.of(List.copyOf(offers),events);
    }
    /** Multiple individually proven boarders can be acknowledged together; unresolved offers still occupy capacity. */
    public Transition<Result> planBoard(Action a,List<UUID> persons,AccessPolicy policy,EvidencePort port){
        journal.requirePlanning();var c=current(a,Phase.BOARD);if(c==null)return stale();var affected=offered(c,persons);
        var s=requireService(c.service());for(var t:affected){if(!health.shaftReady(s.id())||!eligible(t,policy))return blocked("OFFER_REVOKED_REQUIRES_SAFE_RETURN");}
        if(!proven(Check.BOARD,c,affected,port))return blocked("BOARDING_UNVERIFIED");
        return changeTickets(c,affected,TicketState.RIDING,"BOARDING_CONFIRMED");
    }
    public Transition<Result> planReturnOffers(Action a,List<UUID> persons,EvidencePort port){
        journal.requirePlanning();var c=current(a,Phase.BOARD);if(c==null)return stale();var affected=offered(c,persons);
        if(!proven(Check.RETURN_TO_QUEUE,c,affected,port))return blocked("RETURN_UNVERIFIED");
        return changeTickets(c,affected,TicketState.WAITING,"RETURNED_SAME_FIFO_AGE");
    }
    private List<Ticket> offered(Car c,List<UUID> ids){
        if(ids.isEmpty()||ids.size()>64||new HashSet<>(ids).size()!=ids.size())throw new IllegalArgumentException("offer batch");
        return ids.stream().map(this::requireTicket).peek(t->{if(t.state()!=TicketState.OFFERED||!c.id().equals(t.car())||!t.service().equals(c.service())||!t.from().equals(c.station()))throw new IllegalArgumentException("not offered at this dock");}).toList();
    }
    private Transition<Result> changeTickets(Car c,List<Ticket> affected,TicketState state,String reason){
        var events=new ArrayList<Event>();affected.forEach(t->events.add(ticketEvent("lift.ticket.state.v1",t.withState(state))));events.add(carEvent("lift.car.step.v1",next(c,c.phase(),c.station(),null,c.direction(),c.due())));
        return Transition.of(new Result(Outcome.PROGRESSED,reason),events);
    }
    /** The configured window is a maximum for pending compatible demand, not an
     * obligatory idle dwell. Do not infer readiness from a failed physical offer. */
    public Optional<Transition<Result>> planCloseIfSettled(Action a){
        journal.requirePlanning();var c=current(a,Phase.BOARD);if(c==null)return Optional.of(stale());
        var held=queue.custody(c.id());if(held.stream().anyMatch(t->t.state()==TicketState.OFFERED))return Optional.empty();
        var s=requireService(c.service());
        if(held.size()<s.capacity()&&!queue.head(s,c.station(),c.direction(),1).isEmpty())return Optional.empty();
        return Optional.of(planClose(a));
    }
    public Transition<Result> planClose(Action a){
        journal.requirePlanning();var c=current(a,Phase.BOARD);if(c==null)return stale();
        if(queue.custody(c.id()).stream().anyMatch(t->t.state()==TicketState.OFFERED))return blocked("UNRESOLVED_BOARDING");
        return change(c,Phase.CLOSING,c.station(),null,c.direction(),now());
    }
    public Transition<Result> planClosed(Action a,EvidencePort port){
        journal.requirePlanning();var c=current(a,Phase.CLOSING);if(c==null)return stale();
        if(!proven(Check.CLOSE,c,List.of(),port))return blocked("DOOR_OR_SWEEP_UNVERIFIED");
        return change(c,Phase.IDLE,c.station(),null,c.direction(),now());
    }
    /** Only a non-custodial ticket may cancel at a proven original anchor. Riding cannot be cancelled by timeouts. */
    public Transition<Result> planCancelWaiting(UUID person,long serial,int leg,EvidencePort port){
        journal.requirePlanning();var t=tickets.get(person);if(t==null||t.player()||t.trip()!=serial||t.leg()!=leg)return stale();
        if(t.state()!=TicketState.WAITING)return blocked("CARRIER_CUSTODY");
        var c=primary(t.service());if(!proven(Check.CANCEL,c,List.of(t),port))return blocked("ANCHOR_UNVERIFIED");
        var events=new ArrayList<Event>();events.add(terminal("lift.ticket.cancel.v1",t));events.addAll(trips.planLiftCancel(person,serial,leg).events());return Transition.of(new Result(Outcome.PROGRESSED,"WAITING_CANCELLED"),events);
    }
    /** No expiry-based release of offered/riding player custody. Only a proven waiting cancellation. */
    public Transition<Result> planCancelPlayerWaiting(UUID player,long serial,EvidencePort port){
        journal.requirePlanning();var t=tickets.get(player);if(t==null||!t.player()||t.trip()!=serial)return stale();
        if(t.state()!=TicketState.WAITING)return blocked("CARRIER_CUSTODY");
        if(!proven(Check.CANCEL,primary(t.service()),List.of(t),port))return blocked("PLAYER_ANCHOR_UNVERIFIED");
        return Transition.of(new Result(Outcome.PROGRESSED,"PLAYER_WAITING_CANCELLED"),terminal("lift.player.cancel.v1",t));
    }
    /** Replace a stale leg atomically with non-custodial queue release. If no path exists,
     * withdraw only the obsolete waiting ticket, preserving the durable trip/destination. */
    public Transition<TripCoordinator.Result> planRecoverChanged(TripCoordinator.Trip trip,Set<Mode> modes,int budget,TripCoordinator.RecoveryPort origin,EvidencePort evidence){
        journal.requirePlanning();if(!trips.routeChanged(trip)||!trips.trip(trip.person()).filter(trip::equals).isPresent()||trip.current().mode()!=Mode.LIFT)return recoveryWait("NOT_CHANGED_LIFT_LEG");
        var ticket=tickets.get(trip.person());if(ticket!=null&&ticket.state()!=TicketState.WAITING)return recoveryWait("CARRIER_CUSTODY");
        if(!trips.safeOrigin(trip,origin)||ticket!=null&&!proven(Check.CANCEL,primary(ticket.service()),List.of(ticket),evidence))return recoveryWait("ORIGIN_UNVERIFIED");
        var next=trips.planLiftReplacement(trip.person(),trip.serial(),trip.index(),modes,budget);
        if(next.events().isEmpty())return ticket==null?next:Transition.of(new TripCoordinator.Result(TripCoordinator.Status.ROUTE_CHANGED,"STALE_TICKET_WITHDRAWN; "+next.value().reason()),terminal("lift.ticket.withdraw.v1",ticket));
        var release=ticket==null?Event.of("lift.leg.cancel.v1",trip.person(),trip.serial(),trip.index(),trip.current().to()):terminal("lift.ticket.cancel.v1",ticket);
        var events=new ArrayList<Event>();events.add(release);events.addAll(next.events());return new Transition<>(events,next.value(),next.afterInstall());
    }
    private static Transition<TripCoordinator.Result> recoveryWait(String reason){return Transition.done(new TripCoordinator.Result(TripCoordinator.Status.BLOCKED,reason));}
    @FunctionalInterface public interface AnchorEvidencePort {Proof safeAt(Person person,Node anchor);}
    /** A lift leg which never entered a queue may return to ordinary planning only from its proven origin. */
    public Transition<Result> planCancelUnqueued(UUID person,long serial,int leg,AnchorEvidencePort port){
        journal.requirePlanning();if(tickets.containsKey(person))return blocked("ACTIVE_TICKET");
        var trip=trips.trip(person).orElse(null);if(trip==null||trip.serial()!=serial||trip.index()!=leg||trip.current().mode()!=Mode.LIFT)return stale();
        var p=people.require(person);var epoch=people.observationEpoch(person);var proof=port.safeAt(p,network.node(trip.current().from()).orElseThrow());
        var b=new Binding(person,p.body(),epoch);
        if(people.observationEpoch(person)!=epoch||!(proof==Proof.PHYSICAL&&physicalBinding(b)||proof==Proof.OFFSCREEN&&p.body().state()==BodyState.NONE))return blocked("ORIGIN_UNVERIFIED");
        var events=new ArrayList<Event>();events.add(Event.of("lift.leg.cancel.v1",person,serial,leg,trip.current().to()));events.addAll(trips.planLiftCancel(person,serial,leg).events());
        return Transition.of(new Result(Outcome.PROGRESSED,"UNQUEUED_LEG_CANCELLED"),events);
    }
    private void validateUnqueuedCancel(Event e){if(tickets.containsKey(UUID.fromString(e.fields().getFirst())))throw new IllegalStateException("unqueued cancellation with active ticket");}
    private Car current(Action a,Phase phase){var c=cars.get(a.car());return c!=null&&armed.contains(c.id())&&c.phase()==phase&&actionFor(c).equals(a)?c:null;}
    private static Transition<Result> stale(){return done(Outcome.STALE,"STALE_ACTION");}
    private static Transition<Result> blocked(String reason){return done(Outcome.BLOCKED,reason);}
    private static Transition<Result> done(Outcome o,String reason){return Transition.done(new Result(o,reason));}
    private Car next(Car c,Phase phase,UUID station,UUID target,Direction direction,long due){return new Car(c.id(),c.service(),station,target,direction,phase,Math.addExact(c.revision(),1),due);}
    private Transition<Result> change(Car c,Phase phase,UUID station,UUID target,Direction direction,long due){return Transition.of(new Result(Outcome.PROGRESSED,phase.name()),carEvent("lift.car.step.v1",next(c,phase,station,target,direction,due)));}
    private List<Binding> bindings(Collection<Ticket> affected){return affected.stream().filter(t->!t.player()).map(t->{var p=people.require(t.person());return new Binding(p.id(),p.body(),people.observationEpoch(p.id()));}).toList();}
    private boolean physicalBinding(Binding b){return b.body().state()==BodyState.ACTIVE&&people.authorizes(b.person(),b.body().entity(),b.body().generation());}
    private boolean proven(Check check,Car c,List<Ticket> affected,EvidencePort port){
        return proven(check,c,c,affected,port);
    }
    private boolean proven(Check check,Car c,Car observedIntent,List<Ticket> affected,EvidencePort port){
        var s=requireService(c.service());var custody=queue.custody(c.id());var all=new LinkedHashMap<UUID,Ticket>();affected.forEach(t->all.put(t.person(),t));
        if(check!=Check.QUEUE&&check!=Check.CANCEL)custody.forEach(t->all.put(t.person(),t));
        var before=bindings(all.values());var action=actionFor(c);Proof proof=port.prove(check,action,s,observedIntent,List.copyOf(affected),custody);
        if(!actionFor(c).equals(action)||!before.equals(bindings(all.values())))return false;
        return switch(proof){case DENIED->false;case PHYSICAL->before.stream().allMatch(this::physicalBinding);case OFFSCREEN->all.values().stream().noneMatch(Ticket::player)&&before.stream().allMatch(b->b.body().state()==BodyState.NONE);};
    }
    private void installService(Event e){Service s=decodeService(e);if(services.putIfAbsent(s.id(),s)!=null)throw new IllegalStateException("duplicate service");}
    private void installLayout(Event e){var s=requireService(UUID.fromString(e.fields().getFirst()));space.install(s,ShaftSpaceIndex.decode(e));}
    private void installCar(Event e){var c=decodeCar(e);if(cars.containsKey(c.id())||carIds(c.service()).size()>=64||space.layout(c.service()).isEmpty()&&!carIds(c.service()).isEmpty()||conflict(c).isPresent()||workConflict(c))throw new IllegalStateException("duplicate or overlapping car");cars.put(c.id(),c);carsForService.computeIfAbsent(c.service(),k->new TreeSet<>()).add(c.id());index(c);refreshCar(c.service());}
    private void applyCar(Event e){var c=decodeCar(e);var old=requireCar(c.id());if(!old.service().equals(c.service())||c.revision()!=Math.addExact(old.revision(),1))throw new IllegalStateException("car revision");if(!legalCarStep(old,c)||conflict(c).isPresent()||workConflict(c))throw new IllegalStateException("invalid car step/envelope");unindex(old);cars.put(c.id(),c);index(c);refreshCar(c.service());
        if(runtimeBoarding&&old.phase()!=Phase.BOARD&&c.phase()==Phase.BOARD)boardingStarts.put(c.id(),availableBoardingPosts);
        if(c.phase()!=Phase.BOARD)boardingStarts.remove(c.id());
    }
    private boolean legalCarStep(Car old,Car next){
        if(space.layout(old.service()).isEmpty()&&(next.phase()==Phase.PARKING||next.phase()==Phase.DORMANT||next.phase()==Phase.RESTORING))return false;
        return switch(old.phase()){
            case IDLE->legalDeparture(old,next);
            case MOVING->next.phase()==Phase.OPENING&&old.target().equals(next.station());
            case OPENING->next.phase()==Phase.ALIGHT;
            case ALIGHT->legalAlightStep(old,next);
            case BOARD->next.phase()==Phase.BOARD||next.phase()==Phase.CLOSING;
            case CLOSING,RESTORING->next.phase()==Phase.IDLE;
            case PARKING->next.phase()==Phase.DORMANT&&queue.custody(old.id()).isEmpty();
            case DORMANT->next.phase()==Phase.RESTORING;
        };
    }
    private boolean legalAlightStep(Car old,Car next){
        if(!old.station().equals(next.station())||old.direction()!=next.direction()||next.target()!=null)return false;
        boolean remaining=queue.custody(old.id()).stream().anyMatch(t->t.to().equals(old.station()));
        return remaining?next.phase()==Phase.ALIGHT&&old.due()==next.due():next.phase()==Phase.BOARD;
    }
    private boolean legalDeparture(Car old,Car next){return next.phase()==Phase.MOVING||next.phase()==Phase.OPENING||next.phase()==Phase.PARKING&&queue.custody(old.id()).isEmpty()&&validParkingDemand(next);}
    private void installTicket(Event e){var t=decodeTicket(e);if(t.order()!=Math.addExact(order,1)||t.state()!=TicketState.WAITING)throw new IllegalStateException("queue order");order=t.order();restoreTicket(e);}
    private void restoreTicket(Event e){var t=readTicket(e);if(t.order()>order||tickets.putIfAbsent(t.person(),t)!=null)throw new IllegalStateException("ticket snapshot");queue.add(requireService(t.service()),t);addDemand(t.service());}
    private Ticket readTicket(Event e){var t=decodeTicket(e);
        if(t.state()==TicketState.WAITING){if(t.car()!=null)throw new IllegalStateException("waiting ticket has car");return t;}
        if(t.car()==null&&e.fields().size()==8&&space.layout(t.service()).isEmpty()&&carIds(t.service()).size()==1)t=t.withCar(primary(t.service()).id());
        if(t.car()==null||!requireCar(t.car()).service().equals(t.service()))throw new IllegalStateException("ticket custody owner missing");return t;
    }
    private void applyTicket(Event e){var t=readTicket(e);var old=requireTicket(t.person());var expected=old.state()==TicketState.WAITING?old.offerTo(t.car()):old.withState(t.state());if(!expected.equals(t)||!validStateChange(old.state(),t.state()))throw new IllegalStateException("ticket transition");if(t.state()==TicketState.OFFERED&&!validOffer(t))throw new IllegalStateException("invalid car-specific offer");var s=requireService(t.service());queue.remove(s,old);queue.add(s,t);tickets.put(t.person(),t);}
    private boolean validOffer(Ticket t){var c=requireCar(t.car());return c.phase()==Phase.BOARD&&c.station().equals(t.from())&&queue.custody(c.id()).size()<requireService(c.service()).capacity()&&canAccept(c,t);}
    private static boolean validStateChange(TicketState from,TicketState to){return from==TicketState.WAITING&&to==TicketState.OFFERED||from==TicketState.OFFERED&&(to==TicketState.WAITING||to==TicketState.RIDING);}
    private void validateReleaseFrame(List<Event> events){
        for(var e:events){if(e.kind().equals("lift.ticket.exit.v1")||e.kind().equals("lift.ticket.cancel.v1")||e.kind().equals("lift.ticket.withdraw.v1")||e.kind().equals("lift.player.exit.v1")||e.kind().equals("lift.player.cancel.v1"))validateRelease(e);else if(e.kind().equals("lift.leg.cancel.v1"))validateUnqueuedCancel(e); }
    }
    private Ticket validateRelease(Event e){
        var f=e.fields();var t=requireTicket(UUID.fromString(f.get(0)));boolean player=e.kind().startsWith("lift.player.");boolean exit=e.kind().equals("lift.ticket.exit.v1")||e.kind().equals("lift.player.exit.v1");
        if(player!=t.player())throw new IllegalStateException("passenger type mismatch");
        if(t.trip()!=Long.parseLong(f.get(1))||t.leg()!=Integer.parseInt(f.get(2))||!t.to().toString().equals(f.get(3))||t.state()!=(exit?TicketState.RIDING:TicketState.WAITING))throw new IllegalStateException("invalid ticket release");
        if(exit){var c=requireCar(t.car());if(c.phase()!=Phase.ALIGHT||!c.station().equals(t.to()))throw new IllegalStateException("wrong exit dock");}return t;
    }
    private void removeTicket(Event e){var t=validateRelease(e);queue.remove(requireService(t.service()),t);tickets.remove(t.person());removeDemand(t.service());}
    public void validateRestored(){journal.requireHealthy();stationAccess.keySet().stream().map(this::accessProfile).forEach(p->{validateAccessStructure(p);rejectPrivateAccessOverlap(p);});for(var s:services.values()){validateService(s);if(carIds(s.id()).isEmpty())throw new IllegalStateException("shaft without car");space.layout(s.id()).ifPresent(l->{if(!validLayout(s,l)||!layoutOwned.test(s,l.volume(s))||mixedLayoutTower(s,true))throw new IllegalStateException("invalid restored layout");});for(var id:carIds(s.id())){var c=requireCar(id);s.station(c.station());if(c.target()!=null)s.station(c.target());validateCustody(s,c);if(c.phase()==Phase.PARKING&&!validParkingDemand(c))throw new IllegalStateException("orphan parking demand");if(conflict(c).isPresent()||workConflict(c))throw new IllegalStateException("restored sweep conflict");}}for(var t:tickets.values())validateRestoredTicket(t);for(var p:workPermits.values())if(!workDisabled(p))throw new IllegalStateException("restored work not disabled");health.validateRestored(k->{var s=services.get(k.service());return s!=null&&(k.station()==null||s.stations().stream().anyMatch(x->x.node().equals(k.station())));});}
    private void validateRestoredTicket(Ticket t){
        if(!t.player()){currentTrip(t);return;}
        if(!people.externalPlayerIdentity(t.person()))throw new IllegalStateException("player identity conflict");
        var service=requireService(t.service());service.station(t.from());service.station(t.to());
    }
    private void validateCustody(Service s,Car c){var held=queue.custody(c.id());if(held.size()>s.capacity()||!held.isEmpty()&&(c.phase()==Phase.PARKING||c.phase()==Phase.DORMANT||c.phase()==Phase.RESTORING))throw new IllegalStateException("over capacity");for(var t:held){if(t.state()==TicketState.OFFERED&&(c.phase()!=Phase.BOARD||!t.from().equals(c.station())))throw new IllegalStateException("orphan offer");if(s.direction(t.from(),t.to())!=c.direction())throw new IllegalStateException("wrong rider direction");if(space.layout(s.id()).isPresent()&&otherCars(c).stream().anyMatch(o->claims(o,t.to())))throw new IllegalStateException("duplicate destination promise");}}
    private void restoreMeta(Event e){order=Long.parseLong(e.fields().getFirst());workSerial=e.fields().size()>1?Long.parseLong(e.fields().get(1)):0;if(order<0||workSerial<0)throw new IllegalStateException("negative watermark");}
    private Stream<Event> snapshot(){return Stream.of(Stream.of(Event.of("snapshot.lift.meta.v1",order,workSerial)),services.values().stream().map(s->serviceEvent("snapshot.lift.service.v1",s)),space.snapshot(),stationAccessSnapshot(),cars.values().stream().map(c->carEvent("snapshot.lift.car.v1",c)),tickets.values().stream().map(t->ticketEvent("snapshot.lift.ticket.v1",t)),workPermits.values().stream().map(p->workEvent("snapshot.lift.work.v1",p))).flatMap(x->x);}
}
