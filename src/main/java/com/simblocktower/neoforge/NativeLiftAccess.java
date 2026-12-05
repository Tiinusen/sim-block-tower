package com.simblocktower.neoforge;

import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.journal.Transition;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.CabinGeometry.*;
import com.simblocktower.foundation.lift.LiftFleet.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.*;
import com.simblocktower.foundation.person.PersonRegistry.Person;
import com.simblocktower.foundation.person.PersonRegistry.BodyState;
import com.simblocktower.foundation.world.WorldCellsPort.Availability;
import com.simblocktower.foundation.world.WorldMutationGateway;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import java.util.*;

/** Representative loaded NPC station projection. Fleet owns every ticket, dispatch and
 * capacity; the existing movement controller owns the only on-foot grants. Immutable
 * access geometry is supplied by the registered station layout, not a second queue/pose.
 * Distinct legacy seat goals or explicit loaded STANDARD shared-NPC capacity.
 * No offscreen/restart authority. Empty-car demand parking/revival uses the same gateway. No fallback fixture evidence. */
public final class NativeLiftAccess implements LiftFleet.EvidencePort, LiftStepper.MotionPort, AutoCloseable {
    public record StationAccess(UUID station,List<CellKey> queue,List<CellKey> egress,Set<CellKey> through,Set<CellKey> walk){
        public StationAccess{
            Objects.requireNonNull(station);queue=List.copyOf(queue);egress=List.copyOf(egress);through=Set.copyOf(through);walk=Set.copyOf(walk);
            var reserved=new HashSet<CellKey>();
            if(queue.isEmpty()||queue.size()>128||egress.isEmpty()||egress.size()>64||through.isEmpty()||walk.size()>256)throw new IllegalArgumentException("station access budget");
            for(var c:queue)if(!reserved.add(c))throw new IllegalArgumentException("duplicate queue cell");
            for(var c:egress)if(!reserved.add(c))throw new IllegalArgumentException("overlapping queue/egress");
            for(var c:through)if(!reserved.add(c))throw new IllegalArgumentException("through line reserved");
            if(!walk.containsAll(reserved))throw new IllegalArgumentException("station walk scope");
            for(int i=1;i<queue.size();i++){var a=queue.get(i-1);var b=queue.get(i);if(Math.abs((long)a.x()-b.x())+Math.abs((long)a.z()-b.z())!=1||a.y()!=b.y())throw new IllegalArgumentException("discontinuous queue");}
        }
    }
    enum Kind { QUEUE, BOARD, EXIT, RETURN }
    record Target(UUID service,UUID station,UUID car,CellKey feet,Kind kind,boolean player){}
    private final ServerFoundationRuntime runtime;
    private final NativeStationPresence presence;
    private final NativeMovementController movement;
    private final Service service;
    private final Layout layout;
    private final Palette palette;
    private final Map<UUID,StationAccess> stations;
    private final boolean sharedSeats;
    private final NativeCabinMotion motion;
    private final NativeCabinReadback read;
    private final NeoForgeCellPort.WatchLease lease;
    private final Thread owner=Thread.currentThread();
    private boolean closed;

    NativeLiftAccess(ServerFoundationRuntime runtime,NativeStationPresence presence,UUID id,Palette palette,Collection<StationAccess> access){
        this.runtime=runtime;this.presence=presence;this.palette=palette;movement=presence.movementController();
        service=runtime.root.lifts.service(id).orElseThrow();layout=runtime.root.lifts.layout(id).orElseThrow();
        if(!CabinGeometry.matches(service,layout)||access.size()!=service.stations().size())throw new IllegalArgumentException("registered station layout required");
        sharedSeats=service.capacity()>CabinGeometry.dockFeet(service,layout,service.stations().getFirst().node(),true).size();
        if(sharedSeats&&(service.profile()!=Profile.STANDARD||service.capacity()>21))throw new IllegalArgumentException("shared-seat candidate restricted to STANDARD up to 21");
        var index=new HashMap<UUID,StationAccess>();var watched=new HashSet<CellKey>();
        for(var station:access){
            var stop=service.station(station.station());var node=runtime.root.routes.node(stop.node()).orElseThrow();
            if(index.putIfAbsent(stop.node(),station)!=null||station.egress().size()<(sharedSeats?21:service.capacity())||!station.walk().contains(node.anchor())||station.through().contains(node.anchor())||station.queue().contains(node.anchor())||station.egress().contains(node.anchor()))throw new IllegalArgumentException("station anchor/capacity");
            for(var foot:CabinGeometry.dockFeet(service,layout,stop.node(),true))for(boolean exiting:List.of(false,true))if(!station.through().contains(CabinGeometry.doorApproach(layout,foot,exiting)))throw new IllegalArgumentException("station door approach not kept clear");
            for(var cell:station.walk()){
                if(!cell.dimension().equals(layout.dimension())||cell.y()!=stop.height()||layout.volume(service).contains(cell)||StationDoor.shape(service,layout,stop.node(),true).leaves().containsKey(cell)||runtime.root.towers.ownerAt(cell).filter(service.tower()::equals).isEmpty())throw new IllegalArgumentException("unowned/shaft station walk cell");
                watched.add(cell);
            }
        }
        stations=Map.copyOf(index);lease=runtime.port.retainAll(watched);
        NativeCabinMotion candidate=null;
        try{candidate=new NativeCabinMotion(runtime,presence,id,palette);movement.attachLift(id,this);}catch(RuntimeException ex){if(candidate!=null)candidate.close();lease.close();throw ex;}
        motion=candidate;read=motion.observations();
    }
    private void owner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("lift access owner only");}
    private boolean readable(){return !closed&&presence.movementAvailable()&&runtime.root.healthy()&&!runtime.lane.metrics().inFlight();}
    public LiftStepper.Ports ports(AccessPolicy policy){owner();return new LiftStepper.Ports((p,t)->stations.containsKey(t.current().from())&&stations.containsKey(t.current().to())?Optional.of(service.id()):Optional.empty(),policy,this,this);}
    @Override public Optional<Transition<Result>> planMoving(Action a){return motion.planMoving(a);}
    @Override public Optional<Transition<Result>> planDock(Action a){return motion.planDock(a);}
    @Override public Optional<Transition<Result>> planDockLifecycle(Action a){return motion.planDockLifecycle(a);}
    private static CellKey dy(CellKey c,int delta){return new CellKey(c.dimension(),c.x(),Math.addExact(c.y(),delta),c.z());}
    private boolean fresh(CellKey cell,String value){
        if(runtime.root.world.cellState(cell).filter(c->!c.quarantined()&&c.owner().equals(service.tower())&&c.expected().equals(value)).isEmpty()||runtime.root.world.activeOperation(cell).isPresent())return false;
        var o=runtime.port.observe(cell);return o.availability()==Availability.ENTITY_TICKING&&value.equals(o.fingerprint())&&runtime.level().areEntitiesLoaded(ChunkPos.pack(cell.x()>>4,cell.z()>>4))&&runtime.level().isPositionEntityTicking(new BlockPos(cell.x(),cell.y(),cell.z()));
    }
    private boolean walkReady(CellKey foot){
        var support=runtime.root.world.cellState(dy(foot,-1)).map(WorldMutationGateway.Cell::expected).orElse("");
        return StationDoor.support(support)&&fresh(dy(foot,-1),support)&&fresh(foot,"air")&&fresh(dy(foot,1),"air")&&runtime.port.noBlockEntities(List.of(dy(foot,-1),foot,dy(foot,1)));
    }
    private Villager body(UUID person){var p=runtime.root.people.person(person).orElse(null);if(p==null)return null;var v=presence.boundBody(p);return v!=null&&p.body().state()==BodyState.ACTIVE&&runtime.root.people.authorizes(person,v.getUUID(),p.body().generation())&&v.getBrain() instanceof NativeMovementController.BrainFence?v:null;}
    private NativePlayerCarrier players(){return runtime.playerCarrier();}
    private Entity actor(Ticket t){return t.player()?players()==null?null:players().body(t.person()):body(t.person());}
    private static boolean fits(Entity v,CellKey c){var b=v.getBoundingBox();return b.minX>=c.x()&&b.maxX<=c.x()+1&&b.minZ>=c.z()&&b.maxZ<=c.z()+1&&Math.abs(b.minY-c.y())<=.05&&b.maxY<=c.y()+2;}
    private boolean at(Ticket t,CellKey cell){
        if(t.player()){var p=actor(t);return p!=null&&players().ready(t,false)&&playerAt(p,cell);}
        var v=body(t.person());return v!=null&&v.isNoAi()&&walkReady(cell)&&presence.physicallyAt(v,cell)&&runtime.level().noCollision(v,v.getBoundingBox())&&free(cell,v);
    }
    private boolean playerAt(Entity p,CellKey cell){return walkReady(cell)&&fits(p,cell)&&NativeCabinReadback.playerSupported(runtime,p,cell.y())&&free(cell,p);}
    private boolean free(CellKey c,Entity self){return runtime.level().getEntitiesOfClass(Entity.class,new AABB(c.x(),c.y(),c.z(),c.x()+1,c.y()+2,c.z()+1),e->e!=self).isEmpty();}
    private boolean freeNpc(CellKey c,Entity self){
        return runtime.level().getEntitiesOfClass(Entity.class,new AABB(c.x(),c.y(),c.z(),c.x()+1,c.y()+2,c.z()+1),e->e!=self&&!presence.softOwnedPair(self,e)).isEmpty();
    }
    private boolean queueAt(Ticket t,CellKey c){
        if(t.player())return at(t,c);
        var v=body(t.person());return v!=null&&v.isNoAi()&&walkReady(c)&&presence.physicallyAt(v,c)&&runtime.level().noCollision(v,v.getBoundingBox())&&freeNpc(c,v);
    }
    private int across(CellKey c){return switch(layout.axis()){case Z_POS,Z_NEG->c.x()-layout.x();case X_POS,X_NEG->c.z()-layout.z();};}
    /** Keep one physical column clear for a real player; NPC overlap is allowed
     * only in the other column. No rider is ever ordered to regroup. */
    private boolean lane(CellKey c,boolean player){return !sharedSeats||across(c)==(player?2:1);}
    boolean sharedCapacity(){return sharedSeats;}
    private boolean mixedOffer(List<Ticket> affected,List<Ticket> custody){
        return !sharedSeats||java.util.stream.Stream.concat(affected.stream(),custody.stream()).filter(Ticket::player).count()<=1;
    }
    private List<Ticket> queued(UUID station){
        var list=new ArrayList<Ticket>();for(var direction:List.of(Direction.UP,Direction.DOWN))list.addAll(runtime.root.lifts.queueHead(service.id(),station,direction,128));
        list.sort(Comparator.comparingLong(Ticket::order));return list;
    }
    private Optional<CellKey> queueCell(Ticket ticket){
        var station=stations.get(ticket.from());if(station==null)return Optional.empty();var waiting=queued(ticket.from());
        for(int i=0;i<Math.min(waiting.size(),station.queue().size());i++)if(waiting.get(i).person().equals(ticket.person()))return Optional.of(station.queue().get(i));return Optional.empty();
    }
    private Shape cabin(Car c){return CabinGeometry.shape(service,layout,new Pose(service.station(c.station()).height(),8),true,palette);}
    private boolean deep(Ticket t,Car c,boolean frozen){
        var v=actor(t);if(v==null||!(t.player()?NativeCabinReadback.playerSupported(runtime,v,cabin(c).interior().minY()):v.onGround())||!NativeCabinReadback.inside(v.getBoundingBox(),cabin(c).interior())||!runtime.level().noCollision(v,v.getBoundingBox()))return false;
        if(sharedSeats&&CabinGeometry.dockFeet(service,layout,c.station(),true).stream().noneMatch(k->lane(k,t.player())&&fits(v,k)))return false;
        if(t.player()){
            // v75.3.2 secure depth, not just touching the door lip. Require a
            // centered deep cell in the registered orientation before arming.
            var b=v.getBoundingBox();boolean centered=CabinGeometry.dockFeet(service,layout,c.station(),true).stream().anyMatch(k->Math.abs((b.minX+b.maxX)/2-k.x()-.5)<.12&&Math.abs((b.minZ+b.maxZ)/2-k.z()-.5)<.12);
            return centered&&(!frozen||players().ready(t,true));
        }
        return !frozen||((Villager)v).isNoAi();
    }
    private boolean knownCabin(Car c,List<Ticket> custody){
        var b=cabin(c).volume();var ids=new HashSet<UUID>();for(var t:custody){var v=actor(t);if(v==null||!ids.add(v.getUUID()))return false;}
        var observed=runtime.level().getEntitiesOfClass(Entity.class,new AABB(b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ()),e->true);
        if(observed.stream().anyMatch(e->!ids.contains(e.getUUID())))return false;
        for(var p:observed)if(p instanceof ServerPlayer&&observed.stream().anyMatch(e->e!=p&&NativeCabinReadback.overlap(e.getBoundingBox(),p.getBoundingBox())))return false;
        return true;
    }
    private boolean openDock(Action a,Car c){return read.dock(a).status()==NativeCabinReadback.Status.MATCH&&read.doorObserved(a,c.station(),true);}
    private boolean closedDock(Action a,Car c){return read.stationary(a).status()==NativeCabinReadback.Status.MATCH&&read.doorObserved(a,c.station(),false);}
    private Optional<CellKey> exitCell(Car c,Ticket ticket){
        var exiting=runtime.root.lifts.manifest(c.id()).stream().filter(t->t.to().equals(c.station())).sorted(sharedSeats?Comparator.comparing(Ticket::player).reversed().thenComparing(Comparator.comparingLong(Ticket::order).reversed()):Comparator.comparingLong(Ticket::order).reversed()).toList();
        var slots=stations.get(c.station()).egress();var chosen=new HashMap<UUID,CellKey>();var available=new ArrayList<>(slots);
        // v52 reverse-order landing, but a physically occupied landing slot must not
        // be reassigned to another rider. Preserve existing arrivals before allocating.
        for(var t:exiting){var v=actor(t);if(v==null)continue;for(var k:slots)if(fits(v,k)&&walkReady(k)&&free(k,v)&&(!sharedSeats||!(v instanceof Villager npc)||npc.isNoAi())&&available.remove(k)){chosen.put(t.person(),k);break;}}
        var transiting=new HashSet<UUID>();for(var t:exiting){var v=actor(t);if(v instanceof Villager&&!chosen.containsKey(t.person()))transiting.add(v.getUUID());}
        for(var t:exiting){if(chosen.containsKey(t.person()))continue;var v=actor(t);if(v==null)continue;
            var k=available.stream().filter(slot->walkReady(slot)&&egressAvailable(slot,v,transiting)).findFirst().orElse(null);
            if(k!=null){available.remove(k);chosen.put(t.person(),k);}
        }
        return Optional.ofNullable(chosen.get(ticket.person()));
    }
    /** A passing, still-owned NPC may share the path, not the terminal landing.
     * Preserve distinct targets even when another exiting NPC crosses the tile.
     * Released/parked bodies, players and foreign entities remain hard blockers. */
    private boolean egressAvailable(CellKey c,Entity self,Set<UUID> transiting){
        if(!sharedSeats||!(self instanceof Villager))return free(c,self);
        return runtime.level().getEntitiesOfClass(Entity.class,new AABB(c.x(),c.y(),c.z(),c.x()+1,c.y()+2,c.z()+1),e->e!=self&&(!transiting.contains(e.getUUID())||!presence.softOwnedPair(self,e))).isEmpty();
    }
    private boolean exited(Car c,Ticket t){return stations.get(c.station()).egress().stream().anyMatch(k->at(t,k));}
    private Optional<CellKey> boardCell(Car c,Ticket ticket){
        if(sharedSeats){var v=actor(ticket);if(v==null)return Optional.empty();
            return CabinGeometry.dockFeet(service,layout,c.station(),true).reversed().stream().filter(k->lane(k,ticket.player())&&(ticket.player()?free(k,v):freeNpc(k,v))).findFirst();}
        var available=new ArrayList<>(CabinGeometry.dockFeet(service,layout,c.station(),true));
        // Already inside bodies keep their actual place. No reseating retained riders.
        // Each candidate excludes OTHER bodies, not its own approaching rider.
        for(var t:runtime.root.lifts.manifest(c.id()))if(t.state()==TicketState.OFFERED&&!deep(t,c,false)){
            var v=actor(t);if(v==null)return Optional.empty();var chosen=available.stream().filter(k->free(k,v)).findFirst().orElse(null);if(chosen==null)return Optional.empty();
            if(t.person().equals(ticket.person()))return Optional.of(chosen);available.remove(chosen);
        }return Optional.empty();
    }
    private Target target(Ticket t,UUID station,UUID car,CellKey feet,Kind kind){return new Target(service.id(),station,car,feet,kind,t.player());}
    Optional<Target> target(Person p,Ticket ticket){
        owner();if(!readable()||!ticket.service().equals(service.id())||!ticket.person().equals(p.id())||body(p.id())==null)return Optional.empty();
        var trip=runtime.root.trips.trip(p.id()).orElse(null);if(trip==null||trip.serial()!=ticket.trip()||trip.index()!=ticket.leg())return Optional.empty();
        var origin=runtime.root.routes.node(ticket.from()).orElseThrow().anchor();
        if(ticket.state()==TicketState.WAITING){
            var cell=runtime.root.trips.routeChanged(trip)?origin:queueCell(ticket).orElse(null);
            return cell!=null&&walkReady(cell)&&freeNpc(cell,body(p.id()))?Optional.of(target(ticket,ticket.from(),null,cell,Kind.QUEUE)):Optional.empty();
        }
        var c=runtime.root.lifts.car(ticket.car()).orElse(null);if(c==null)return Optional.empty();var a=runtime.root.lifts.action(c.id()).orElseThrow();
        if(!runtime.root.lifts.reconciledCar(c.id())||!openDock(a,c))return Optional.empty();
        if(ticket.state()==TicketState.OFFERED&&c.phase()==Phase.BOARD){
            boolean changed=runtime.root.trips.routeChanged(trip);
            if(deep(ticket,c,false)&&!changed)return Optional.empty();
            if(changed||runtime.root.calendar.state().orElseThrow().cursor()>=c.due())return walkReady(origin)&&freeNpc(origin,body(p.id()))?Optional.of(target(ticket,c.station(),c.id(),origin,Kind.RETURN)):Optional.empty();
            // A leading player uses the clear shared station corridor before the
            // parallel NPC paths cross it. This is a physical ordering guard,
            // not a second FIFO or a new custody state. Timeouts still safe-return.
            if(sharedSeats&&runtime.root.lifts.manifest(c.id()).stream().anyMatch(t->t.player()&&t.state()==TicketState.OFFERED&&t.order()<ticket.order()&&!deep(t,c,false)))return Optional.empty();
            return boardCell(c,ticket).map(k->target(ticket,c.station(),c.id(),k,Kind.BOARD));
        }
        if(ticket.state()==TicketState.RIDING&&c.phase()==Phase.ALIGHT&&ticket.to().equals(c.station())&&(!sharedSeats||runtime.root.lifts.manifest(c.id()).stream().noneMatch(t->t.player()&&t.to().equals(c.station()))))return exitCell(c,ticket).filter(k->walkReady(k)&&(sharedSeats||free(k,body(p.id())))).map(k->target(ticket,c.station(),c.id(),k,Kind.EXIT));
        return Optional.empty();
    }
    /** Approach a shared queue rank from the registered through corridor in its
     * own column. A direct diagonal path can otherwise run through the leading
     * player even with an empty corridor. Do not send an arrived body backwards. */
    private CellKey queueApproach(Target t,Entity v){
        if(!sharedSeats||fits(v,t.feet()))return null;
        var station=stations.get(t.station());var b=v.getBoundingBox();int x=(int)Math.floor((b.minX+b.maxX)/2),z=(int)Math.floor((b.minZ+b.maxZ)/2);
        var foot=new CellKey(layout.dimension(),x,t.feet().y(),z);
        var near=station.through().stream().filter(k->across(k)==across(t.feet())&&walkReady(k))
            .min(Comparator.comparingLong(k->Math.abs((long)k.x()-t.feet().x())+Math.abs((long)k.z()-t.feet().z()))).orElse(null);
        if(near==null)return null;
        if(across(foot)==across(t.feet())&&foot.x()>=Math.min(near.x(),t.feet().x())&&foot.x()<=Math.max(near.x(),t.feet().x())&&foot.z()>=Math.min(near.z(),t.feet().z())&&foot.z()<=Math.max(near.z(),t.feet().z()))return null;
        return near;
    }
    /** One disposable waypoint on the existing path grant, never a new ticket
     * state. Already-inside/cleared poses may continue without walking backwards. */
    CellKey approach(Target t,Entity v){
        if(t.kind()==Kind.QUEUE)return queueApproach(t,v);
        if(t.kind()!=Kind.BOARD&&t.kind()!=Kind.EXIT&&t.kind()!=Kind.RETURN)return null;
        var b=v.getBoundingBox();var foot=new CellKey(layout.dimension(),(int)Math.floor((b.minX+b.maxX)/2),(int)Math.floor(b.minY),(int)Math.floor((b.minZ+b.maxZ)/2));
        var doors=StationDoor.shape(service,layout,t.station(),true).leaves();var interior=CabinGeometry.dockFeet(service,layout,t.station(),false);
        // An entire body can still straddle the doorway when its center is
        // already in the exterior cell. Do not assign a lateral return/exit
        // path until that same-column threshold passage is complete.
        boolean straddling=sharedSeats&&!t.player()&&doors.keySet().stream().filter(k->k.y()==foot.y()).anyMatch(k->NativeCabinReadback.overlap(b,new AABB(k.x(),k.y(),k.z(),k.x()+1,k.y()+2,k.z()+1)));
        if(t.kind()==Kind.BOARD)return interior.contains(foot)||doors.containsKey(foot)||straddling?null:CabinGeometry.doorApproach(layout,t.feet(),false);
        if(!interior.contains(foot)&&!doors.containsKey(foot)&&!straddling)return null;
        // A shared NPC must leave along its own assigned column, including
        // when an off-center body overlaps the threshold from the exterior.
        if(sharedSeats&&!t.player())return interior.stream().filter(k->across(k)==1).findFirst().map(k->CabinGeometry.doorApproach(layout,k,true)).orElseThrow();
        return CabinGeometry.doorApproach(layout,foot,true);
    }
    boolean pathCell(Target t,CellKey cell){
        owner();if(!readable()||!service.id().equals(t.service()))return false;var station=stations.get(t.station());if(station==null)return false;
        if(station.walk().contains(cell))return walkReady(cell);
        if(t.kind()==Kind.QUEUE||t.car()==null)return false;
        var car=runtime.root.lifts.car(t.car()).orElse(null);if(car==null||!car.station().equals(t.station())||car.phase()!=(t.kind()==Kind.EXIT?Phase.ALIGHT:Phase.BOARD)||!openDock(runtime.root.lifts.action(car.id()).orElseThrow(),car))return false;
        return lane(cell,t.player())&&(CabinGeometry.dockFeet(service,layout,t.station(),false).contains(cell)||StationDoor.shape(service,layout,t.station(),true).leaves().containsKey(cell)&&cell.y()==service.station(t.station()).height());
    }
    boolean npcMotionClear(Target t,Villager v,AABB sweep){
        if(!sharedSeats)return true;
        if(!readable()||t.player()||!runtime.level().noCollision(v,sweep))return false;
        int y=t.feet().y();
        for(int x=(int)Math.floor(sweep.minX);x<=Math.floor(Math.nextDown(sweep.maxX));x++)for(int z=(int)Math.floor(sweep.minZ);z<=Math.floor(Math.nextDown(sweep.maxZ));z++)if(!pathCell(t,new CellKey(layout.dimension(),x,y,z)))return false;
        return runtime.level().getEntitiesOfClass(Entity.class,sweep,e->e!=v&&!presence.softOwnedPair(v,e)).isEmpty();
    }
    /** The historical v75.3.2 physical doorway primitive: align across the
     * opening first, then take one short collision-limited step along its depth.
     * Vanilla path nodes target block centers and may cut a jamb on the next
     * tick (ZI native, repeatedly at the same door plane). Shared STANDARD's
     * two open iron leaves leave very little margin at a block center. Bias
     * the NPC lane inward by 1/8 block, not into the player's separate column.
     * Used only by the existing granted Entity Pre owner, after actual approach
     * or during outward clearance. No pose setter, new route or ticket owner. */
    boolean guidedNpcDoor(Target t,Villager v,CellKey destination){
        owner();if(!sharedSeats||t.player()||!readable()||!v.isNoAi()||bodyForTarget(t,v)==null||!v.onGround()||Math.abs(v.getBoundingBox().minY-destination.y())>.001||across(destination)!=1)return false;
        if(t.kind()==Kind.BOARD){if(!destination.equals(t.feet()))return false;}
        else if(t.kind()==Kind.EXIT||t.kind()==Kind.RETURN){if(!destination.equals(CabinGeometry.doorApproach(layout,destination,true)))return false;}
        else return false;
        var b=v.getBoundingBox();boolean zAxis=layout.axis()==Axis.Z_POS||layout.axis()==Axis.Z_NEG;
        double x=(b.minX+b.maxX)/2,z=(b.minZ+b.maxZ)/2;
        double dx=destination.x()+(zAxis?.625:.5)-x,dz=destination.z()+(zAxis?.5:.625)-z;
        // Unlike a vanilla path's waypoint tolerance, alignment is measured
        // to within 1/64 block before any perpendicular step is attempted.
        if(zAxis){if(Math.abs(dx)>.015625)dz=0;else dx=0;}
        else{if(Math.abs(dz)>.015625)dx=0;else dz=0;}
        dx=Math.copySign(Math.min(.18,Math.abs(dx)),dx);dz=Math.copySign(Math.min(.18,Math.abs(dz)),dz);
        if(Math.abs(dx)+Math.abs(dz)<.00001)return false;
        var swept=new AABB(Math.min(b.minX,b.minX+dx),b.minY,Math.min(b.minZ,b.minZ+dz),Math.max(b.maxX,b.maxX+dx),b.maxY,Math.max(b.maxZ,b.maxZ+dz));
        if(!npcMotionClear(t,v,swept))return false;
        v.setDeltaMovement(0,0,0);v.move(MoverType.SELF,new Vec3(dx,0,dz));v.setDeltaMovement(0,0,0);
        // Horizontal Entity.move may clear onGround. Resolve actual contact,
        // exactly as the existing cabin/scaffold/initial-body owners do.
        if(!v.onGround())v.move(MoverType.SELF,new Vec3(0,-.01,0));
        var after=v.getBoundingBox();double mx=(after.minX+after.maxX)/2-x,mz=(after.minZ+after.maxZ)/2-z;
        if(v.onGround()&&Math.abs(after.minY-b.minY)<.001&&Math.abs(mx-dx)<.02&&Math.abs(mz-dz)<.02){
            // v75.3.2 facing recipe, no forced repositioning of other bodies.
            float yaw=(float)(Math.atan2(-dx,dz)*180/Math.PI);v.setYRot(yaw);v.setYHeadRot(yaw);v.setYBodyRot(yaw);v.resetFallDistance();return true;
        }
        return false;
    }
    private Ticket bodyForTarget(Target t,Villager v){
        var p=presence.personForBody(v);if(p==null||body(p.id())!=v)return null;
        var ticket=runtime.root.lifts.ticket(p.id()).orElse(null);
        return ticket!=null&&target(p,ticket).filter(t::equals).isPresent()?ticket:null;
    }
    /** Guided players share the same target layout and tickets as NPCs. v75 planar
     * walk is limited to verified registered cells, not a second route/path planner.
     * Do not activate until a real client wire is explicitly installed. */
    void advancePlayer(Ticket t){
        owner();var pc=players();if(pc==null||!readable()||!t.player()||!service.id().equals(t.service()))return;
        var p=pc.body(t.person());if(p==null)return;
        var c=t.car()==null?null:runtime.root.lifts.car(t.car()).orElse(null);
        if(c!=null&&c.phase()==Phase.MOVING){boolean rearm=pc.sessionId(t)==null&&motion.rearmSafe(runtime.root.lifts.action(c.id()).orElseThrow(),t,p);pc.synchronize(t,true,rearm);return;}
        if(c!=null&&t.state()==TicketState.RIDING&&!(c.phase()==Phase.ALIGHT&&t.to().equals(c.station()))){
            pc.synchronize(t,true,deep(t,c,false)&&read.dock(runtime.root.lifts.action(c.id()).orElseThrow()).status()==NativeCabinReadback.Status.MATCH);return;
        }
        var target=playerTarget(t,c,p);
        if(c!=null&&t.state()==TicketState.OFFERED&&c.phase()==Phase.BOARD&&deep(t,c,false)&&openDock(runtime.root.lifts.action(c.id()).orElseThrow(),c)){
            pc.synchronize(t,true,true);return;
        }
        if(target==null){pc.synchronize(t,false,false);return;}
        var foot=feet(p);if(!pathCell(target,foot)||!NativeCabinReadback.playerSupported(runtime,p,foot.y()))return;
        if(!pc.synchronize(t,false,true))return;
        var destination=pc.destination(t,target,approach(target,p),k->fits(p,k));
        guide(t,p,target,destination);
    }
    private Target playerTarget(Ticket t,Car c,ServerPlayer p){
        if(t.state()==TicketState.WAITING)return queueCell(t).filter(k->walkReady(k)&&free(k,p)).map(k->target(t,t.from(),null,k,Kind.QUEUE)).orElse(null);
        if(c==null||!runtime.root.lifts.reconciledCar(c.id())||!openDock(runtime.root.lifts.action(c.id()).orElseThrow(),c))return null;
        if(t.state()==TicketState.OFFERED&&c.phase()==Phase.BOARD){
            if(runtime.root.calendar.state().orElseThrow().cursor()>=c.due()){
                var origin=runtime.root.routes.node(t.from()).orElseThrow().anchor();return walkReady(origin)&&free(origin,p)?target(t,t.from(),c.id(),origin,Kind.RETURN):null;
            }
            return boardCell(c,t).map(k->target(t,c.station(),c.id(),k,Kind.BOARD)).orElse(null);
        }
        if(t.state()==TicketState.RIDING&&c.phase()==Phase.ALIGHT&&t.to().equals(c.station()))return exitCell(c,t).filter(k->walkReady(k)&&free(k,p)).map(k->target(t,c.station(),c.id(),k,Kind.EXIT)).orElse(null);
        return null;
    }
    private CellKey feet(Entity p){var b=p.getBoundingBox();return new CellKey(layout.dimension(),(int)Math.floor((b.minX+b.maxX)/2),(int)Math.floor(b.minY+.05),(int)Math.floor((b.minZ+b.maxZ)/2));}
    private void guide(Ticket t,ServerPlayer p,Target target,CellKey destination){
        var b=p.getBoundingBox();double dx=destination.x()+.5-(b.minX+b.maxX)/2,dz=destination.z()+.5-(b.minZ+b.maxZ)/2;
        if(Math.abs(dx)<.025&&Math.abs(dz)<.025)return;
        double x=Math.copySign(Math.min(Math.abs(dx),.125),dx),z=Math.copySign(Math.min(Math.abs(dz),.125),dz);
        if(Math.abs(dx)>=.025&&clearPlayerStep(p,target,x,0))players().walk(t,x,0);
        else if(Math.abs(dz)>=.025&&clearPlayerStep(p,target,0,z))players().walk(t,0,z);
    }
    private boolean clearPlayerStep(ServerPlayer p,Target t,double dx,double dz){
        var b=p.getBoundingBox();var swept=new AABB(Math.min(b.minX,b.minX+dx),b.minY,Math.min(b.minZ,b.minZ+dz),Math.max(b.maxX,b.maxX+dx),b.maxY,Math.max(b.maxZ,b.maxZ+dz));
        int y=feet(p).y();for(int x=(int)Math.floor(swept.minX);x<=Math.floor(Math.nextDown(swept.maxX));x++)for(int z=(int)Math.floor(swept.minZ);z<=Math.floor(Math.nextDown(swept.maxZ));z++)if(!pathCell(t,new CellKey(layout.dimension(),x,y,z)))return false;
        return runtime.level().noCollision(p,swept)&&runtime.level().getEntitiesOfClass(Entity.class,swept,e->e!=p).isEmpty();
    }
    private boolean atOrigin(Ticket t){return at(t,runtime.root.routes.node(t.from()).orElseThrow().anchor());}
    // A previous physical ALIGHT can leave a body in a registered separate egress cell,
    // not the single station anchor. Both are legitimate entry points for the next lift leg.
    private boolean atStationEntry(Ticket t){var s=stations.get(t.from());if(t.player()){var p=actor(t);return p!=null&&playerAt(p,runtime.root.routes.node(t.from()).orElseThrow().anchor());}return queueAt(t,runtime.root.routes.node(t.from()).orElseThrow().anchor())||s.egress().stream().anyMatch(k->at(t,k));}
    private boolean safeQueue(Ticket t){var s=stations.get(t.from());return queueAt(t,runtime.root.routes.node(t.from()).orElseThrow().anchor())||s.queue().stream().anyMatch(k->queueAt(t,k));}
    private boolean doorReceipt(Action a,Car c,boolean open){return runtime.root.world.group(StationDoor.id(a)).filter(g->g.phase()==WorldMutationGateway.Phase.VERIFIED).isPresent()&&read.stationary(a).status()==NativeCabinReadback.Status.MATCH&&read.doorObserved(a,c.station(),open);}
    @Override public Proof prove(Check check,Action a,Service s,Car intent,List<Ticket> affected,List<Ticket> custody){
        owner();if(!readable()||!service.equals(s)||!runtime.root.lifts.action(a.car()).filter(a::equals).isPresent()||(players()==null&&(affected.stream().anyMatch(Ticket::player)||custody.stream().anyMatch(Ticket::player))))return Proof.DENIED;
        var c=runtime.root.lifts.car(a.car()).orElseThrow();
        // Explicit normal loaded slice; never turn a diagnostic or unsupported state into physical proof.
        boolean result=switch(check){
            case QUEUE -> affected.size()==1&&queued(affected.getFirst().from()).size()<stations.get(affected.getFirst().from()).queue().size()&&atStationEntry(affected.getFirst());
            case CANCEL -> affected.stream().allMatch(this::atOrigin);
            case REJOIN -> c.phase()==Phase.IDLE&&closedDock(a,c); // current loaded idle only
            case DISPATCH -> c.phase()==Phase.IDLE&&closedDock(a,c)&&read.doorObserved(a,intent.target()==null?intent.station():intent.target(),false)
                &&affected.stream().allMatch(t->!t.player()||queueCell(t).filter(k->queueAt(t,k)).isPresent())
                &&(intent.phase()!=Phase.OPENING||runtime.root.lifts.queueHead(service.id(),c.station(),intent.direction(),1).stream().allMatch(t->queueCell(t).filter(k->queueAt(t,k)).isPresent()));
            case ARRIVE -> motion.arrivalObserved(a);
            case OPEN -> doorReceipt(a,c,true);
            case CLOSE -> doorReceipt(a,c,false);
            case OFFER -> mixedOffer(affected,custody)&&openDock(a,c)&&knownCabin(c,custody)&&custody.stream().allMatch(t->t.state()==TicketState.RIDING&&deep(t,c,true))&&affected.stream().allMatch(t->queueCell(t).filter(k->queueAt(t,k)).isPresent());
            case BOARD -> openDock(a,c)&&knownCabin(c,custody)&&custody.stream().filter(t->t.state()==TicketState.RIDING).allMatch(t->deep(t,c,true))&&affected.stream().allMatch(t->deep(t,c,true));
            case EXIT -> openDock(a,c)&&knownCabin(c,custody)&&affected.stream().allMatch(t->exited(c,t))&&custody.stream().filter(t->!t.to().equals(c.station())).allMatch(t->deep(t,c,true));
            case RETURN_TO_QUEUE -> openDock(a,c)&&knownCabin(c,custody)&&affected.stream().allMatch(this::safeQueue);
            case PARK, RESTORE -> motion.lifecycleObserved(a);
        };
        return result?Proof.PHYSICAL:Proof.DENIED;
    }
    @Override public void close(){owner();if(!closed){closed=true;movement.detachLift(service.id(),this);motion.close();lease.close();}}
}
