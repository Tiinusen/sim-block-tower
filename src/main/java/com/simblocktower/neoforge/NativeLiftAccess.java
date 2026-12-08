package com.simblocktower.neoforge;

import com.simblocktower.foundation.OpenDockRecovery;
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
    record Target(UUID service,UUID station,UUID car,CellKey feet,Kind kind,boolean player,PairedPlayerDock.Column column){}
    private final ServerFoundationRuntime runtime;
    private final NativeStationPresence presence;
    private final NativeMovementController movement;
    private final Service service;
    private final Layout layout;
    private final Palette palette;
    private final Map<UUID,StationAccess> stations;
    private final boolean sharedSeats;
    private final PairedPlayerDock pairedDock;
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
        stations=Map.copyOf(index);
        pairedDock=runtime.diagnostic()?null:runtime.root.lifts.stationAccess(id).flatMap(p->PairedPlayerDock.reviewed(service,layout,p)).orElse(null);
        lease=runtime.port.retainAll(watched);
        NativeCabinMotion candidate=null;
        try{candidate=new NativeCabinMotion(runtime,presence,id,palette);movement.attachLift(id,this);}catch(RuntimeException ex){if(candidate!=null)candidate.close();lease.close();throw ex;}
        motion=candidate;read=motion.observations();
    }
    private void owner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("lift access owner only");}
    private boolean readable(){return !closed&&presence.movementAvailable()&&runtime.root.healthy()&&!runtime.lane.metrics().inFlight()&&runtime.mobilityCurrent();}
    public LiftStepper.Ports ports(AccessPolicy policy){owner();return new LiftStepper.Ports((p,t)->stations.containsKey(t.current().from())&&stations.containsKey(t.current().to())?Optional.of(service.id()):Optional.empty(),policy,this,this);}
    @Override public Optional<Transition<Result>> planMoving(Action a){return readable()?motion.planMoving(a):Optional.of(Transition.done(new Result(Outcome.WAITING,"ORDINARY_SCOPE_WAIT")));}
    @Override public Optional<Transition<Result>> planDock(Action a){return readable()?motion.planDock(a):Optional.of(Transition.done(new Result(Outcome.WAITING,"ORDINARY_SCOPE_WAIT")));}
    @Override public Optional<Transition<Result>> planDockLifecycle(Action a){return readable()?motion.planDockLifecycle(a):Optional.of(Transition.done(new Result(Outcome.WAITING,"ORDINARY_SCOPE_WAIT")));}
    private static CellKey dy(CellKey c,int delta){return new CellKey(c.dimension(),c.x(),Math.addExact(c.y(),delta),c.z());}
    private boolean fresh(CellKey cell,String value){
        if(runtime.root.world.cellState(cell).filter(c->!c.quarantined()&&c.owner().equals(service.tower())&&c.expected().equals(value)).isEmpty()||runtime.root.world.activeOperation(cell).isPresent()||runtime.root.world.hasPhysicalFence(cell))return false;
        var o=runtime.port.observe(cell);return o.availability()==Availability.ENTITY_TICKING&&value.equals(o.fingerprint())&&runtime.level().areEntitiesLoaded(ChunkPos.pack(cell.x()>>4,cell.z()>>4))&&runtime.level().isPositionEntityTicking(new BlockPos(cell.x(),cell.y(),cell.z()));
    }
    boolean ordinaryWalkReady(CellKey foot){return readable()&&stations.values().stream().anyMatch(s->s.walk().contains(foot))&&walkReady(foot);}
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
        long players=java.util.stream.Stream.concat(affected.stream(),custody.stream()).filter(Ticket::player).count();
        return players<=1||runtime.diagnostic()&&!sharedSeats||pairedDock!=null&&players==2&&affected.size()+custody.size()==2;
    }
    private static List<Ticket> combined(List<Ticket> affected,List<Ticket> custody){
        var all=new ArrayList<>(custody);all.addAll(affected);return List.copyOf(all);
    }
    private boolean playerPair(List<Ticket> custody){return !runtime.diagnostic()&&custody.size()==2&&custody.stream().allMatch(Ticket::player);}
    private boolean paired(Car car,List<Ticket> custody){return pairedDock!=null&&PairedPlayerDock.pair(car,custody);}
    /** Full actual foot footprint, not the center tile. No cross-column
     * reseating of a retained passenger to make another offer fit. */
    private Optional<PairedPlayerDock.Column> column(Car c,Entity v){
        if(pairedDock==null||v==null)return Optional.empty();
        var b=v.getBoundingBox();int y=service.station(c.station()).height();
        if(Math.abs(b.minY-y)>.001||b.maxY>y+2||b.maxX-b.minX>1||b.maxZ-b.minZ>1)return Optional.empty();
        var feet=new HashSet<CellKey>();
        for(int x=(int)Math.floor(b.minX);x<=Math.floor(Math.nextDown(b.maxX));x++)for(int z=(int)Math.floor(b.minZ);z<=Math.floor(Math.nextDown(b.maxZ));z++)feet.add(new CellKey(layout.dimension(),x,y,z));
        return pairedDock.at(c.station(),feet);
    }
    private Optional<Map<UUID,PairedPlayerDock.Column>> occupiedColumns(Car c,List<Ticket> custody,boolean all){
        var occupied=new HashMap<UUID,PairedPlayerDock.Column>();var used=new HashSet<PairedPlayerDock.Column>();
        for(var t:custody){
            var v=actor(t);if(v==null)return Optional.empty();
            boolean deep=deepActor(t,c,v,false);var col=column(c,v).orElse(null);
            if(!all&&!deep){
                if(t.state()==TicketState.RIDING)return Optional.empty();
                // A partially entering body already occupies a real column.
                // Never reassign it to cross the doorway after another offer.
                if(col==null)continue;
            }
            if(col==null||!used.add(col))return Optional.empty();occupied.put(t.person(),col);
        }
        return Optional.of(Map.copyOf(occupied));
    }
    private Optional<Map<UUID,PairedPlayerDock.Column>> pairedSeats(Car c,List<Ticket> custody){
        return occupiedColumns(c,custody,false).flatMap(occupied->pairedDock.assign(c,custody,occupied,(t,col)->free(col.seat(),actor(t))));
    }
    private boolean offerColumns(Car c,List<Ticket> affected,List<Ticket> custody){
        var all=combined(affected,custody);return !playerPair(all)||paired(c,all)&&pairedSeats(c,all).isPresent();
    }
    private boolean currentColumns(Car c,List<Ticket> custody){
        return !playerPair(custody)||paired(c,custody)&&occupiedColumns(c,custody,c.phase()==Phase.ALIGHT).isPresent();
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
        return deepActor(t,c,actor(t),frozen);
    }
    /** Geometric fact only; ordinary callers still obtain an authorized actor first. */
    private boolean deepActor(Ticket t,Car c,Entity v,boolean frozen){
        if(v==null||!(t.player()?NativeCabinReadback.playerSupported(runtime,v,cabin(c).interior().minY()):v.onGround())||!NativeCabinReadback.inside(v.getBoundingBox(),cabin(c).interior())||!runtime.level().noCollision(v,v.getBoundingBox()))return false;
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
    /** Loaded stationary open dock only. Reconstruct the original verified
     * opening; never synthesize an open receipt or an EXIT. */
    private static final int MAX_REJOIN_AREA=1024;
    private record RejoinBody(Ticket ticket,Person person,Entity entity,AABB bounds,long epoch,boolean armed){}
    // Observation only: this text never participates in a proof or grants authority.
    private String rejoinDiagnostic="NOT_SAMPLED";
    public String rejoinDiagnostic(){owner();return rejoinDiagnostic;}
    private <T> T rejoinDenied(String reason,T value){rejoinDiagnostic=reason;return value;}
    private static String rejoinBounds(AABB b){return b.minX+","+b.minY+","+b.minZ+","+b.maxX+","+b.maxY+","+b.maxZ;}
    private String rejoinCell(CellKey k,String expected){
        var state=runtime.root.world.cellState(k);
        var actual=runtime.port.observe(k);
        return " cell="+k+" expected="+expected+" ledger="+state+" active="+runtime.root.world.activeOperation(k)+" read="+actual;
    }
    private boolean originalOpen(Action a){
        var receipt=OpenDockRecovery.reviewed(runtime.root,a).orElse(null);
        if(receipt==null)return rejoinDenied("OPEN_RECEIPT_OR_CURRENT_BASELINE_WAIT currentRevision="+a.revision(),false);
        for(var d:receipt.cells())if(!fresh(d.key(),d.after()))return rejoinDenied("OPEN_RECEIPT_READBACK"+rejoinCell(d.key(),d.after()),false);
        return true;
    }
    private static AABB box(Box b){return new AABB(b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ());}
    private static boolean sameBounds(AABB a,AABB b){return a.minX==b.minX&&a.minY==b.minY&&a.minZ==b.minZ&&a.maxX==b.maxX&&a.maxY==b.maxY&&a.maxZ==b.maxZ;}
    /** All footprint cells, not merely the body center, must be supported
     * within the current registered walk/door/cabin scope. */
    private boolean rejoinFeet(Ticket t,Car c,Entity v,AABB b){
        int y=service.station(c.station()).height();
        String subject=" order="+t.order()+" person="+t.person()+" entity="+v.getUUID()+" aabb="+rejoinBounds(b);
        if(Math.abs(b.minY-y)>.001||b.maxY>y+2||b.maxX-b.minX>1||b.maxZ-b.minZ>1)
            return rejoinDenied("BODY_DIMENSIONS_OR_DECK"+subject+" deck="+y,false);
        if(!NativeCabinReadback.playerSupported(runtime,v,y))
            return rejoinDenied("BODY_COLLISION_OR_SUPPORT"+subject+" clear="+runtime.level().noCollision(v,b)+" downClear="+runtime.level().noCollision(v,new AABB(b.minX,b.minY-.01,b.minZ,b.maxX,b.maxY-.01,b.maxZ)),false);
        if(!t.player()&&!v.onGround())return rejoinDenied("NPC_NOT_GROUNDED"+subject,false);
        var station=stations.get(c.station());
        var dock=CabinGeometry.dockFeet(service,layout,c.station(),false);
        var doors=StationDoor.shape(service,layout,c.station(),true).leaves();
        for(int x=(int)Math.floor(b.minX);x<=Math.floor(Math.nextDown(b.maxX));x++)
            for(int z=(int)Math.floor(b.minZ);z<=Math.floor(Math.nextDown(b.maxZ));z++){
                var k=new CellKey(layout.dimension(),x,y,z);
                if(station.walk().contains(k)){if(!walkReady(k))return rejoinDenied("BODY_WALK_READBACK"+subject+rejoinCell(k,"air")+rejoinCell(dy(k,-1),runtime.root.world.cellState(dy(k,-1)).map(WorldMutationGateway.Cell::expected).orElse(""))+rejoinCell(dy(k,1),"air"),false);}
                else if(!lane(k,t.player())||!dock.contains(k)&&!doors.containsKey(k))return rejoinDenied("BODY_OUTSIDE_REGISTERED_FOOTPRINT"+subject+" cell="+k,false);
            }
        return true;
    }
    /** Observe original identities before they have session authority. The scope
     * is the bounded registered station plus cabin and threshold. No marker or
     * old ACK alone establishes presence, support, or permission. */
    private List<RejoinBody> rejoinSample(Action a,Car c,List<Ticket> custody){
        if(!readable())return rejoinDenied("OBSERVATION_UNAVAILABLE",null);
        if(!OpenDockRecovery.supported(c.phase())||!c.service().equals(service.id())||runtime.root.lifts.reconciledCar(c.id())||
                !runtime.root.lifts.action(c.id()).filter(a::equals).isPresent()||!runtime.root.lifts.manifest(c.id()).equals(custody)||
                custody.size()>service.capacity()||!mixedOffer(List.of(),custody))return rejoinDenied("ACTION_OR_MANIFEST_NOT_CURRENT",null);
        var shape=cabin(c);var station=stations.get(c.station());
        if(station==null)return rejoinDenied("STATION_ACCESS_MISSING",null);
        var dockRead=read.dock(a);
        if(dockRead.status()!=NativeCabinReadback.Status.MATCH)
            return rejoinDenied("CABIN_READBACK "+dockRead.status()+" mismatch="+dockRead.mismatch(),null);
        if(!read.doorObserved(a,c.station(),true)){
            var doorShape=StationDoor.shape(service,layout,c.station(),true);
            for(var k:doorShape.leaves().keySet())if(!fresh(k,doorShape.leaves().get(k)))return rejoinDenied("OPEN_DOOR_READBACK"+rejoinCell(k,doorShape.leaves().get(k)),null);
            for(var k:doorShape.supports()){
                var expected=runtime.root.world.cellState(k).map(WorldMutationGateway.Cell::expected).orElse("");
                if(!StationDoor.support(expected)||!fresh(k,expected))return rejoinDenied("OPEN_DOOR_SUPPORT"+rejoinCell(k,expected),null);
            }
            return rejoinDenied("OPEN_DOOR_READBACK_BLOCK_ENTITY_OR_CHANGED_SAMPLE",null);
        }
        if(!originalOpen(a))return null;
        for(var e:shape.cells().entrySet())if(!fresh(e.getKey(),e.getValue()))return rejoinDenied("CABIN_REGISTERED_CELL"+rejoinCell(e.getKey(),e.getValue()),null);
        var cab=box(shape.volume());int y=service.station(c.station()).height();
        var door=StationDoor.shape(service,layout,c.station(),true);
        var threshold=new ArrayList<AABB>();
        long x0=shape.volume().minX(),x1=shape.volume().maxX(),z0=shape.volume().minZ(),z1=shape.volume().maxZ();
        for(var k:door.leaves().keySet())if(k.y()==y){
            threshold.add(new AABB(k.x(),y,k.z(),k.x()+1.0,y+2,k.z()+1.0));
            x0=Math.min(x0,k.x());x1=Math.max(x1,(long)k.x()+1);z0=Math.min(z0,k.z());z1=Math.max(z1,(long)k.z()+1);
        }
        for(var k:station.walk()){
            x0=Math.min(x0,k.x());x1=Math.max(x1,(long)k.x()+1);z0=Math.min(z0,k.z());z1=Math.max(z1,(long)k.z()+1);
        }
        if(x1-x0>MAX_REJOIN_AREA||z1-z0>MAX_REJOIN_AREA||(x1-x0)*(z1-z0)>MAX_REJOIN_AREA)return rejoinDenied("STATION_SCOPE_BUDGET "+x0+","+z0+".."+x1+","+z1,null);
        var scope=new AABB(x0,y-1,z0,x1,y+4,z1);
        var level=runtime.level();
        for(long cx=Math.floorDiv(x0,16);cx<=Math.floorDiv(x1-1,16);cx++)
            for(long cz=Math.floorDiv(z0,16);cz<=Math.floorDiv(z1-1,16);cz++)
                if(level.getChunkSource().getChunkNow((int)cx,(int)cz)==null||!level.areEntitiesLoaded(ChunkPos.pack((int)cx,(int)cz))||
                        !level.isPositionEntityTicking(new BlockPos((int)(cx*16+8),y,(int)(cz*16+8))))return rejoinDenied("STATION_SCOPE_NOT_ENTITY_TICKING chunk="+cx+","+cz,null);
        var bodies=new ArrayList<RejoinBody>();var ids=new HashSet<UUID>();var markers=new HashSet<String>();
        for(var t:custody){
            var role=OpenDockRecovery.role(c,t).orElse(null);
            if(role==null||!runtime.root.lifts.ticket(t.person()).filter(t::equals).isPresent())return rejoinDenied("TICKET_IDENTITY_OR_STATE order="+t.order()+" person="+t.person(),null);
            Person p=null;Entity v;long epoch=0;
            if(t.player()){var pc=players();v=pc==null?null:pc.body(t.person());}
            else{
                p=runtime.root.people.person(t.person()).orElse(null);
                var trip=runtime.root.trips.trip(t.person()).orElse(null);
                if(p==null||p.body().state()!=BodyState.ACTIVE||trip==null||trip.serial()!=t.trip()||trip.index()!=t.leg()||
                        trip.current().mode()!=com.simblocktower.foundation.navigation.RouteNetwork.Mode.LIFT||
                        !trip.current().from().equals(t.from())||!trip.current().to().equals(t.to()))return rejoinDenied("NPC_TRIP_OR_BINDING order="+t.order()+" person="+t.person(),null);
                var npc=presence.boundBody(p);
                if(npc==null)return rejoinDenied("NPC_BOUND_BODY_UNAVAILABLE order="+t.order()+" person="+p.id()+" binding="+p.body(),null);
                if(npc.level()!=level||!npc.isNoAi()||!(npc.getBrain() instanceof NativeMovementController.BrainFence))
                    return rejoinDenied("NPC_BRAIN_OR_LEVEL order="+t.order()+" entity="+npc.getUUID()+" noAi="+npc.isNoAi()+" brain="+npc.getBrain().getClass().getName(),null);
                var marker=npc.getPersistentData().getString(NativeStationPresence.BINDING_KEY).orElseThrow();
                markers.add(marker.substring(0,marker.lastIndexOf(':')+1));
                epoch=runtime.root.people.observationEpoch(p.id());v=npc;
            }
            if(v==null||level.getEntity(v.getUUID())!=v||!ids.add(v.getUUID()))return rejoinDenied("ENTITY_MISSING_OR_DUPLICATED order="+t.order()+" person="+t.person(),null);
            var bounds=v.getBoundingBox();
            if(!rejoinFeet(t,c,v,bounds))return null;
            var arm=OpenDockRecovery.arm(role,deepActor(t,c,v,false));
            if(arm.isEmpty())return rejoinDenied("RETAINED_RIDER_NOT_DEEP order="+t.order()+" entity="+v.getUUID()+" aabb="+rejoinBounds(bounds),null);
            bodies.add(new RejoinBody(t,p,v,bounds,epoch,arm.get()));
        }
        if(!currentColumns(c,custody))return rejoinDenied("PAIRED_PLAYER_COLUMNS_NOT_CURRENT",null);
        var actual=level.getEntitiesOfClass(Entity.class,scope,e->true);
        var observed=new HashSet<UUID>();
        for(var v:actual){
            if(!observed.add(v.getUUID()))return rejoinDenied("DUPLICATE_OBSERVED_ENTITY "+v.getUUID(),null);
            if(ids.contains(v.getUUID())){if(bodies.stream().noneMatch(r->r.entity()==v))return rejoinDenied("ENTITY_INSTANCE_CHANGED "+v.getUUID(),null);continue;}
            if(v instanceof Villager npc&&npc.getPersistentData().getString(NativeStationPresence.BINDING_KEY).filter(m->markers.stream().anyMatch(m::startsWith)).isPresent())return rejoinDenied("DUPLICATE_BINDING "+v.getUUID(),null);
            var bounds=v.getBoundingBox();
            if(NativeCabinReadback.overlap(bounds,cab)||threshold.stream().anyMatch(b->NativeCabinReadback.overlap(bounds,b))||
                    bodies.stream().anyMatch(r->NativeCabinReadback.overlap(bounds,r.bounds())))
                return rejoinDenied("FOREIGN_BODY_OVERLAP entity="+v.getUUID()+" class="+v.getClass().getSimpleName()+" aabb="+rejoinBounds(bounds)+" manifestOrders="+bodies.stream().filter(r->NativeCabinReadback.overlap(bounds,r.bounds())).map(r->r.ticket().order()).toList(),null);
        }
        if(!observed.containsAll(ids)){var missing=new HashSet<>(ids);missing.removeAll(observed);return rejoinDenied("MANIFEST_OUTSIDE_OBSERVATION "+missing.stream().sorted().toList(),null);}
        for(int i=0;i<bodies.size();i++)for(int j=i+1;j<bodies.size();j++){
            var x=bodies.get(i);var z=bodies.get(j);
            if((!sharedSeats||x.ticket().player()||z.ticket().player())&&NativeCabinReadback.overlap(x.bounds(),z.bounds()))return rejoinDenied("HARD_PAIR_OVERLAP orders="+x.ticket().order()+","+z.ticket().order(),null);
        }
        // This geometric sample is not Fleet authority and does not imply a client ACK.
        return List.copyOf(bodies);
    }
    private boolean rejoinReady(Action a,Car c,List<Ticket> custody){
        var sample=rejoinSample(a,c,custody);if(sample==null)return false;
        for(var r:sample){
            if(r.ticket().player()){
                if(!players().ready(r.ticket(),r.armed()))return rejoinDenied("WAIT_FRESH_PLAYER_ACK order="+r.ticket().order()+" session="+players().sessionId(r.ticket())+" armed="+r.armed(),false);
            }else if(!runtime.root.people.authorizes(r.person().id(),r.entity().getUUID(),r.person().body().generation()))
                return rejoinDenied("WAIT_FRESH_NPC_AUTHORITY order="+r.ticket().order(),false);
        }
        return rejoinDenied("REJOIN_PHYSICAL_AND_SESSION_PROOF_READY",true);
    }
    /** Existing Stepper/PersonRegistry planning boundary. Confirm ACTIVE original
     * bodies only, in one no-write transition. The subsequent Fleet REJOIN must
     * freshly prove the whole manifest; this does not arm a car or move a body. */
    @Override public Optional<Transition<Result>> planRejoin(Action a){
        owner();if(!readable()||!runtime.stationEffectsCurrent())return rejoinDenied("OBSERVATION_UNAVAILABLE",Optional.of(Transition.done(new Result(Outcome.WAITING,"REJOIN_OBSERVATION_WAIT"))));
        var c=runtime.root.lifts.car(a.car()).orElse(null);
        if(c==null||!c.service().equals(service.id())||!OpenDockRecovery.supported(c.phase()))return Optional.empty();
        var sample=rejoinSample(a,c,runtime.root.lifts.manifest(c.id()));
        if(sample==null)return Optional.of(Transition.done(new Result(Outcome.WAITING,c.phase()+"_REJOIN_PHYSICAL_WAIT")));
        var confirmations=new ArrayList<Transition<Person>>();
        for(var r:sample){
            if(r.ticket().player()||runtime.root.people.authorizes(r.person().id(),r.entity().getUUID(),r.person().body().generation()))continue;
            var p=r.person();var entity=r.entity().getUUID();long generation=p.body().generation();
            var port=new com.simblocktower.foundation.person.PersonRegistry.BodyPort(){
                public boolean uniqueBodyAt(Person person,UUID id,long gen,com.simblocktower.foundation.navigation.RouteNetwork.Node anchor){return false;}
                public boolean safeToUnbind(Person person){return false;}
                public boolean safeToSpawn(Person person,com.simblocktower.foundation.navigation.RouteNetwork.Node anchor){return false;}
                public boolean uniqueCurrentBody(Person person,UUID id,long gen){
                    return p.equals(person)&&entity.equals(id)&&generation==gen&&person.body().state()==BodyState.ACTIVE&&
                        runtime.root.people.observationEpoch(p.id())==r.epoch()&&presence.boundBody(person)==r.entity()&&
                        sameBounds(r.bounds(),r.entity().getBoundingBox())&&runtime.root.lifts.action(c.id()).filter(a::equals).isPresent()&&
                        runtime.root.lifts.ticket(p.id()).filter(r.ticket()::equals).isPresent();
                }
            };
            var confirmation=runtime.root.people.planConfirmBody(p.id(),generation,entity,port);
            if(!confirmation.events().isEmpty())throw new IllegalStateException("ACTIVE rejoin must not create durable body events");
            confirmations.add(confirmation);
        }
        if(confirmations.isEmpty())return Optional.empty();
        rejoinDiagnostic="CONFIRM_ORIGINAL_NPC_BODIES count="+confirmations.size();
        return Optional.of(Transition.done(new Result(Outcome.PROGRESSED,c.phase()+"_ORIGINAL_BODIES_REOBSERVED")).after(()->{
            for(var confirmation:confirmations)confirmation.afterInstall().run();
        }));
    }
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
    private boolean exited(Car c,Ticket t){
        var v=actor(t);if(v==null||t.player()&&!players().landingReady(t,service.station(c.station()).height()))return false;
        return stations.get(c.station()).egress().stream().anyMatch(k->at(t,k));
    }
    private Optional<CellKey> boardCell(Car c,Ticket ticket){
        var manifest=runtime.root.lifts.manifest(c.id());
        if(playerPair(manifest)){
            if(!paired(c,manifest))return Optional.empty();
            if(manifest.stream().anyMatch(t->t.state()==TicketState.OFFERED&&t.order()<ticket.order()))return Optional.empty();
            return pairedSeats(c,manifest).map(m->m.get(ticket.person())).map(PairedPlayerDock.Column::seat);
        }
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
    /** Return to the current registered queue tile, not a new allocation.
     * At a safe pose the existing movement owner stops the body; a slightly
     * off-centre body may align within that tile only with its full actual
     * swept footprint supported and clear. No change to RETURN_TO_QUEUE proof. */
    private Optional<CellKey> localReturnCell(Ticket t,Villager v){
        if(v==null||!v.onGround())return Optional.empty();
        var k=feet(v);var station=stations.get(t.from());
        if(station==null||!station.queue().contains(k)||!walkReady(k)||!freeNpc(k,v))return Optional.empty();
        if(presence.physicallyAt(v,k)&&runtime.level().noCollision(v,v.getBoundingBox()))return Optional.of(k);
        var b=v.getBoundingBox();double dx=k.x()+.5-(b.minX+b.maxX)/2,dz=k.z()+.5-(b.minZ+b.maxZ)/2;
        if(Math.abs(b.minY-k.y())>.001||b.maxY>k.y()+2||b.maxX-b.minX>1||b.maxZ-b.minZ>1)return Optional.empty();
        var sweep=new AABB(Math.min(b.minX,b.minX+dx),b.minY,Math.min(b.minZ,b.minZ+dz),Math.max(b.maxX,b.maxX+dx),b.maxY,Math.max(b.maxZ,b.maxZ+dz));
        var scope=target(t,t.from(),null,k,Kind.QUEUE);
        if(!npcMotionClear(scope,v,sweep))return Optional.empty();
        return Optional.of(k);
    }
    private Target target(Ticket t,UUID station,UUID car,CellKey feet,Kind kind){return new Target(service.id(),station,car,feet,kind,t.player(),null);}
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
            if(changed||runtime.root.lifts.boardingExpired(c)){
                // A still-valid expired offer can settle at any already proven
                // queue cell. Keep a safe waiting body there instead of starting
                // an unnecessary route to the origin before Fleet can settle it.
                // Changed routes still require their exact original anchor.
                if(!changed&&sharedSeats){var v=body(p.id());
                    var local=localReturnCell(ticket,v);
                    if(local.isPresent())return Optional.of(target(ticket,c.station(),c.id(),local.get(),Kind.RETURN));
                }
                return walkReady(origin)&&freeNpc(origin,body(p.id()))?Optional.of(target(ticket,c.station(),c.id(),origin,Kind.RETURN)):Optional.empty();
            }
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
        if(t.column()!=null&&(t.kind()==Kind.EXIT||t.kind()==Kind.BOARD&&!station.walk().contains(cell))&&!t.column().path().contains(cell))return false;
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
        if(c!=null&&OpenDockRecovery.supported(c.phase())&&!runtime.root.lifts.reconciledCar(c.id())){
            var a=runtime.root.lifts.action(c.id()).orElseThrow();
            var sample=rejoinSample(a,c,runtime.root.lifts.manifest(c.id()));
            if(sample!=null)sample.stream().filter(r->r.ticket().equals(t)&&r.entity()==p).findFirst().ifPresent(r->pc.synchronize(t,r.armed(),true));
            return; // observation handshake only; no guide before Fleet REJOIN
        }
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
        if(target.kind()==Kind.EXIT&&playerAt(p,target.feet())){pc.settleLanding(t,target.feet().y());return;}
        if(!pc.synchronize(t,false,true))return;
        var destination=pc.destination(t,target,approach(target,p),k->fits(p,k));
        guide(t,p,target,destination);
    }
    private Target playerTarget(Ticket t,Car c,ServerPlayer p){
        if(t.state()==TicketState.WAITING)return queueCell(t).filter(k->walkReady(k)&&free(k,p)).map(k->target(t,t.from(),null,k,Kind.QUEUE)).orElse(null);
        if(c==null||!runtime.root.lifts.reconciledCar(c.id())||!openDock(runtime.root.lifts.action(c.id()).orElseThrow(),c))return null;
        if(t.state()==TicketState.OFFERED&&c.phase()==Phase.BOARD){
            if(runtime.root.lifts.boardingExpired(c)){
                var origin=runtime.root.routes.node(t.from()).orElseThrow().anchor();return walkReady(origin)&&free(origin,p)?target(t,t.from(),c.id(),origin,Kind.RETURN):null;
            }
            return boardCell(c,t).map(k->playerBoardTarget(c,t,k)).orElse(null);
        }
        if(t.state()==TicketState.RIDING&&c.phase()==Phase.ALIGHT&&t.to().equals(c.station()))return playerExitTarget(c,t,p);
        return null;
    }
    private Target playerBoardTarget(Car c,Ticket t,CellKey k){
        var col=paired(c,runtime.root.lifts.manifest(c.id()))?pairedDock.seat(c.station(),k).orElseThrow():null;
        return new Target(service.id(),c.station(),c.id(),k,Kind.BOARD,t.player(),col);
    }
    /** A player-only two-column profile can leave directly forward, avoiding
     * a crossing to another column. An old single-player exterior pose keeps
     * the original ordinary landing allocation, not an invented column. */
    private Target playerExitTarget(Car c,Ticket t,ServerPlayer p){
        var manifest=runtime.root.lifts.manifest(c.id());
        if(playerPair(manifest)&&!paired(c,manifest))return null;
        if(pairedDock!=null&&manifest.stream().allMatch(Ticket::player)){
            var col=column(c,p).orElse(null);
            if(col!=null&&currentColumns(c,manifest))return walkReady(col.landing())&&free(col.landing(),p)?new Target(service.id(),c.station(),c.id(),col.landing(),Kind.EXIT,true,col):null;
            if(playerPair(manifest))return null;
        }
        return exitCell(c,t).filter(k->walkReady(k)&&free(k,p)).map(k->target(t,c.station(),c.id(),k,Kind.EXIT)).orElse(null);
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
    /** A real nearby standing body in the reviewed station walk, not one exact
     * anchor tile. Browsing does not reserve a place or require an empty tile. */
    boolean callAnchor(ServerPlayer p,UUID station){return callPosition(p,station,false);}
    private boolean callPosition(ServerPlayer p,UUID station,boolean admission){
        owner();if(!readable()||!stations.containsKey(station)||players()==null||players().body(p.getUUID())!=p||p.isNoGravity()||!p.onGround())return false;
        var b=p.getBoundingBox();var button=StationCallButton.at(service,layout,station);
        var feet=button.standingScope(new StationCallButton.Standing(b.minX,b.minY,b.minZ,b.maxX,b.maxY,b.maxZ),stations.get(station).walk());
        return !feet.isEmpty()&&feet.stream().allMatch(this::walkReady)&&NativeCabinReadback.playerSupported(runtime,p,service.station(station).height())
            &&(!admission||runtime.level().getEntitiesOfClass(Entity.class,b,e->e!=p).isEmpty());
    }
    private boolean atOrigin(Ticket t){return at(t,runtime.root.routes.node(t.from()).orElseThrow().anchor());}
    // A previous physical ALIGHT can leave a body in a registered separate egress cell,
    // not the single station anchor. Both are legitimate entry points for the next lift leg.
    private boolean atStationEntry(Ticket t){var s=stations.get(t.from());if(t.player())return playerStationEntry(t);return queueAt(t,runtime.root.routes.node(t.from()).orElseThrow().anchor())||s.egress().stream().anyMatch(k->at(t,k));}
    private boolean playerStationEntry(Ticket t){
        if(!(actor(t) instanceof ServerPlayer p))return false;
        return runtime.diagnostic()?playerAt(p,runtime.root.routes.node(t.from()).orElseThrow().anchor()):callPosition(p,t.from(),true);
    }
    private boolean safeQueue(Ticket t){var s=stations.get(t.from());return queueAt(t,runtime.root.routes.node(t.from()).orElseThrow().anchor())||s.queue().stream().anyMatch(k->queueAt(t,k));}
    private boolean doorReceipt(Action a,Car c,boolean open){return runtime.root.world.group(StationDoor.id(a)).filter(g->g.phase()==WorldMutationGateway.Phase.VERIFIED).isPresent()&&read.stationary(a).status()==NativeCabinReadback.Status.MATCH&&read.doorObserved(a,c.station(),open);}
    @Override public Proof prove(Check check,Action a,Service s,Car intent,List<Ticket> affected,List<Ticket> custody){
        owner();if(!readable()||!runtime.stationEffectsCurrent()||!service.equals(s)||!runtime.root.lifts.action(a.car()).filter(a::equals).isPresent()||(players()==null&&(affected.stream().anyMatch(Ticket::player)||custody.stream().anyMatch(Ticket::player))))return Proof.DENIED;
        var c=runtime.root.lifts.car(a.car()).orElseThrow();
        // Explicit normal loaded slice; never turn a diagnostic or unsupported state into physical proof.
        boolean result=switch(check){
            case QUEUE -> affected.size()==1&&queued(affected.getFirst().from()).size()<stations.get(affected.getFirst().from()).queue().size()&&atStationEntry(affected.getFirst());
            case CANCEL -> affected.stream().allMatch(this::atOrigin);
            case REJOIN -> c.phase()==Phase.IDLE?closedDock(a,c):OpenDockRecovery.supported(c.phase())&&rejoinReady(a,c,custody);
            case DISPATCH -> c.phase()==Phase.IDLE&&closedDock(a,c)&&read.doorObserved(a,intent.target()==null?intent.station():intent.target(),false)
                &&affected.stream().allMatch(t->!t.player()||queueCell(t).filter(k->queueAt(t,k)).isPresent())
                &&(intent.phase()!=Phase.OPENING||runtime.root.lifts.queueHead(service.id(),c.station(),intent.direction(),1).stream().allMatch(t->queueCell(t).filter(k->queueAt(t,k)).isPresent()));
            case ARRIVE -> motion.arrivalObserved(a);
            case OPEN -> doorReceipt(a,c,true);
            case CLOSE -> doorReceipt(a,c,false);
            case OFFER -> mixedOffer(affected,custody)&&offerColumns(c,affected,custody)&&openDock(a,c)&&knownCabin(c,custody)&&custody.stream().allMatch(t->t.state()==TicketState.RIDING&&deep(t,c,true))&&affected.stream().allMatch(t->queueCell(t).filter(k->queueAt(t,k)).isPresent());
            case BOARD -> currentColumns(c,custody)&&openDock(a,c)&&knownCabin(c,custody)&&custody.stream().filter(t->t.state()==TicketState.RIDING).allMatch(t->deep(t,c,true))&&affected.stream().allMatch(t->deep(t,c,true));
            case EXIT -> currentColumns(c,custody)&&openDock(a,c)&&knownCabin(c,custody)&&affected.stream().allMatch(t->exited(c,t))&&custody.stream().filter(t->!t.to().equals(c.station())).allMatch(t->deep(t,c,true));
            case RETURN_TO_QUEUE -> openDock(a,c)&&knownCabin(c,custody)&&affected.stream().allMatch(this::safeQueue);
            case PARK, RESTORE -> motion.lifecycleObserved(a);
        };
        return result?Proof.PHYSICAL:Proof.DENIED;
    }
    @Override public void close(){owner();if(!closed){closed=true;movement.detachLift(service.id(),this);motion.close();lease.close();}}
}
