package com.simblocktower.neoforge;

import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.lift.CabinGeometry;
import com.simblocktower.foundation.lift.StationDoor;
import com.simblocktower.foundation.lift.CabinGeometry.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.*;
import com.simblocktower.foundation.person.PersonRegistry.BodyState;
import com.simblocktower.foundation.world.WorldCellsPort;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.ChunkPos;
import java.util.*;

/** Read-only native carrier observations of the existing Fleet reservation. This is deliberately
 * NOT a LiftFleet.EvidencePort: cell and rider observations alone do not prove a safe physical
 * door, PlayerCarrier, step commit, or car identity. No physical effects are performed here. */
public final class NativeCabinReadback implements AutoCloseable {
    public enum Status { MATCH, STALE_ACTION, WAIT_LOADED, CELL_MISMATCH, BLOCK_ENTITY, WAIT_BODY, RIDER_UNVERIFIED, NOT_A_STEP }
    public record Body(UUID person,UUID entity,long generation,long epoch,UUID playerSession,double minX,double minY,double minZ,double maxX,double maxY,double maxZ){}
    public record Sample(Status status,Action action,Pose pose,Map<CellKey,WorldCellsPort.Observation> cells,List<Body> riders,List<UUID> blockers,CellKey mismatch){
        public Sample{cells=Map.copyOf(cells);riders=List.copyOf(riders);blockers=List.copyOf(blockers);}
    }
    private final ServerFoundationRuntime runtime;
    private final NativeStationPresence presence;
    private final UUID serviceId;
    private final Layout layout;
    private final Palette palette;
    private final NeoForgeCellPort.WatchLease lease;
    private final Thread owner=Thread.currentThread();
    private boolean closed;
    NativeCabinReadback(ServerFoundationRuntime runtime,NativeStationPresence presence,UUID serviceId,Palette palette){
        this.runtime=runtime;this.presence=presence;this.serviceId=serviceId;this.palette=Objects.requireNonNull(palette);
        var service=runtime.root.lifts.service(serviceId).orElseThrow();layout=runtime.root.lifts.layout(serviceId).orElseThrow();
        if(!CabinGeometry.matches(service,layout)||!layout.dimension().equals("minecraft:overworld"))throw new IllegalArgumentException("explicit physical shaft layout required");
        var b=layout.volume(service);var keys=new ArrayList<CellKey>();
        // Observe the bounded shaft's horizontal columns without acquiring chunk tickets.
        for(long x=Math.floorDiv(b.minX(),16);x<=Math.floorDiv(b.maxX()-1,16);x++)for(long z=Math.floorDiv(b.minZ(),16);z<=Math.floorDiv(b.maxZ()-1,16);z++)
            keys.add(new CellKey(b.dimension(),Math.toIntExact(x*16),Math.toIntExact(b.minY()),Math.toIntExact(z*16)));
        for(var station:service.stations())keys.addAll(StationDoor.shape(service,layout,station.node(),false).supports());
        lease=runtime.port.retainAll(keys);
    }
    private void owner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("cabin observation owner only");}
    private boolean readable(){return !closed&&presence.movementAvailable()&&runtime.root.healthy()&&!runtime.lane.metrics().inFlight()&&runtime.mobilityCurrent();}
    private Car current(Action a){
        if(!readable())return null;
        var car=runtime.root.lifts.car(a.car()).orElse(null);
        if(car==null||!runtime.root.lifts.action(a.car()).filter(a::equals).isPresent())return null;
        return car.service().equals(serviceId)&&runtime.root.lifts.layout(serviceId).filter(layout::equals).isPresent()?car:null;
    }
    /** A stationary dock's actual moving block shape (open cabin front, not station door).
     * Rider/body evidence is not inferred by this read. */
    public Sample dock(Action action){
        owner();var car=current(action);if(car==null)return empty(Status.STALE_ACTION,action,null);
        if(car.phase()==Phase.MOVING||car.phase()==Phase.DORMANT||car.phase()==Phase.PARKING||car.phase()==Phase.RESTORING)return empty(Status.NOT_A_STEP,action,null);
        var s=runtime.root.lifts.service(serviceId).orElseThrow();var pose=new Pose(s.station(car.station()).height(),8);var shape=CabinGeometry.shape(s,layout,pose,true,palette);
        return cells(action,pose,shape.cells());
    }
    /** Read actual stationary dock and manifest together before a door effect. */
    Sample stationary(Action action){
        var sample=dock(action);if(sample.status()!=Status.MATCH)return sample;
        var car=current(action);if(car==null)return empty(Status.STALE_ACTION,action,null);
        var shape=CabinGeometry.shape(runtime.root.lifts.service(serviceId).orElseThrow(),layout,sample.pose(),true,palette);
        return custody(sample,car,shape,shape);
    }
    /** Fresh exact door plus actual support, not inferred from a historical group receipt.
     * Only registered, same-tower, unfenced expected state may be used. */
    boolean doorObserved(Action action,UUID station,boolean open){
        var car=current(action);if(car==null)return false;
        var s=runtime.root.lifts.service(serviceId).orElseThrow();
        if(s.stations().stream().noneMatch(n->n.node().equals(station)))return false;
        var shape=StationDoor.shape(s,layout,station,open);var expected=new LinkedHashMap<>(shape.leaves());
        for(var c:shape.supports()){
            var value=runtime.root.world.cellState(c).map(com.simblocktower.foundation.world.WorldMutationGateway.Cell::expected).orElse("");
            if(!StationDoor.support(value))return false;expected.put(c,value);
        }
        for(var e:expected.entrySet())if(runtime.root.world.cellState(e.getKey()).filter(c->!c.quarantined()&&c.owner().equals(s.tower())&&c.expected().equals(e.getValue())).isEmpty()||runtime.root.world.activeOperation(e.getKey()).isPresent())return false;
        return cells(action,null,expected).status()==Status.MATCH;
    }
    /** Empty dock handoff. Check the real cabin/air and closed station door,
     * including unregistered observers standing on the roof or touching the deck.
     * No inference of release from a vanished logical ticket. */
    boolean lifecycleObserved(Action a,boolean materialized){
        owner();var car=current(a);if(car==null||!runtime.root.lifts.dockLifecycleAuthority(a))return false;
        var service=runtime.root.lifts.service(serviceId).orElseThrow();
        var pose=new Pose(service.station(car.station()).height(),8);
        var shape=CabinGeometry.shape(service,layout,pose,true,palette);
        if(!doorObserved(a,car.station(),false)||cells(a,pose,CabinGeometry.dockCells(service,layout,car.station(),palette,materialized)).status()!=Status.MATCH)return false;
        var b=shape.volume();var sweep=new AABB(b.minX()-.03,b.minY()-.03,b.minZ()-.03,b.maxX()+.03,b.maxY()+.05,b.maxZ()+.03);
        return runtime.level().getEntitiesOfClass(Entity.class,sweep,e->true).isEmpty();
    }
    /** Sample the exact CURRENT and next one-block footprint and actual NPC custody.
     * No write, no automatic movement, no cached positive authority. Unknown or foreign body blocks the step. Player custody requires exact armed session ACK. */
    public Sample step(Action action,Pose actual){
        owner();var car=current(action);if(car==null)return empty(Status.STALE_ACTION,action,actual);
        if(!runtime.root.lifts.reconciledCar(car.id()))return empty(Status.STALE_ACTION,action,actual);
        var plan=runtime.root.lifts.carrierStep(action,actual,palette).orElse(null);
        if(plan==null)return empty(Status.NOT_A_STEP,action,actual);
        var sample=cells(action,actual,plan.expected());if(sample.status()!=Status.MATCH)return sample;
        return custody(sample,car,plan.before(),plan.after());
    }
    /** New observation session at the receipt-derived pose. No client ACK or
     * motion authority is inferred from this read; ordinary step custody still gates. */
    boolean rearmAt(Action a,Pose pose,com.simblocktower.foundation.core.Ids.OperationId allowed,Ticket ticket,ServerPlayer player){
        owner();var car=current(a);if(car==null||!runtime.root.lifts.reconciledCar(car.id())||!ticket.player()||ticket.state()!=TicketState.RIDING||!runtime.root.lifts.manifest(car.id()).contains(ticket)||!ticket.person().equals(player.getUUID()))return false;
        var service=runtime.root.lifts.service(serviceId).orElseThrow();var shape=CabinGeometry.shape(service,layout,pose,pose.offset()==8,palette);
        for(var e:shape.cells().entrySet())if(runtime.root.world.cellState(e.getKey()).filter(c->!c.quarantined()&&c.owner().equals(service.tower())&&c.expected().equals(e.getValue())).isEmpty()||runtime.root.world.activeOperation(e.getKey()).filter(id->!id.equals(allowed)).isPresent())return false;
        return cells(a,pose,shape.cells()).status()==Status.MATCH&&player.onGround()&&inside(player.getBoundingBox(),shape.interior())&&runtime.level().noCollision(player,player.getBoundingBox());
    }
    /** Physical target dock/body facts while the Fleet still owns the MOVING action.
     * Not door proof and not an ARRIVE authorization. */
    Sample destination(Action action){
        owner();var car=current(action);if(car==null||!runtime.root.lifts.reconciledCar(car.id()))return empty(Status.STALE_ACTION,action,null);
        if(car.phase()!=Phase.MOVING)return empty(Status.NOT_A_STEP,action,null);
        var service=runtime.root.lifts.service(serviceId).orElseThrow();var pose=new Pose(service.station(car.target()).height(),8);var shape=CabinGeometry.shape(service,layout,pose,true,palette);
        var sample=cells(action,pose,shape.cells());return sample.status()!=Status.MATCH?sample:custody(sample,car,shape,shape);
    }
    private static Sample empty(Status state,Action action,Pose pose){return new Sample(state,action,pose,Map.of(),List.of(),List.of(),null);}
    private boolean entitiesLoaded(CellKey c){return runtime.level().areEntitiesLoaded(ChunkPos.pack(c.x()>>4,c.z()>>4))&&runtime.level().isPositionEntityTicking(new BlockPos(c.x(),c.y(),c.z()));}
    private Sample cells(Action action,Pose pose,Map<CellKey,String> expected){
        var seen=new LinkedHashMap<CellKey,WorldCellsPort.Observation>();
        // Stable ordering provides useful deterministic diagnosis, not an arbitrary first mismatch.
        var keys=expected.keySet().stream().sorted(Comparator.comparingInt(CellKey::x).thenComparingInt(CellKey::y).thenComparingInt(CellKey::z)).toList();
        for(var c:keys){var obs=runtime.port.observe(c);seen.put(c,obs);}
        for(var c:keys){var obs=seen.get(c);if(obs.availability()!=WorldCellsPort.Availability.ENTITY_TICKING||!entitiesLoaded(c))return new Sample(Status.WAIT_LOADED,action,pose,seen,List.of(),List.of(),c);}
        for(var c:keys)if(!expected.get(c).equals(seen.get(c).fingerprint()))return new Sample(Status.CELL_MISMATCH,action,pose,seen,List.of(),List.of(),c);
        if(!runtime.port.noBlockEntities(keys))return new Sample(Status.BLOCK_ENTITY,action,pose,seen,List.of(),List.of(),null);
        if(current(action)==null||keys.stream().anyMatch(c->!seen.get(c).equals(runtime.port.observe(c))))return new Sample(Status.STALE_ACTION,action,pose,seen,List.of(),List.of(),null);
        return new Sample(Status.MATCH,action,pose,seen,List.of(),List.of(),null);
    }
    private Sample custody(Sample sample,Car car,Shape from,Shape to){
        var riders=new ArrayList<Body>();var permitted=new HashSet<UUID>();
        for(var ticket:runtime.root.lifts.manifest(car.id())){
            var v=sampleRider(ticket,riders);if(v==null)return result(sample,Status.RIDER_UNVERIFIED,riders,List.of(ticket.person()));
            var b=v.getBoundingBox();
            if(!(ticket.player()?playerSupported(runtime,v,from.interior().minY()):v.onGround())||!inside(b,from.interior())||!runtime.level().noCollision(v,b)||!permitted.add(v.getUUID()))return result(sample,Status.RIDER_UNVERIFIED,riders,List.of(v.getUUID()));
        }
        if(!hardPairsClear(riders))return result(sample,Status.WAIT_BODY,riders,List.of());
        var a=from.volume();var b=to.volume();
        var sweep=new AABB(Math.min(a.minX(),b.minX()),Math.min(a.minY(),b.minY()),Math.min(a.minZ(),b.minZ()),Math.max(a.maxX(),b.maxX()),Math.max(a.maxY(),b.maxY()),Math.max(a.maxZ(),b.maxZ()));
        var observed=runtime.level().getEntitiesOfClass(Entity.class,sweep,e->true);
        var unknown=observed.stream().map(Entity::getUUID).filter(id->!permitted.contains(id)).sorted().toList();
        if(!unknown.isEmpty())return result(sample,Status.WAIT_BODY,riders,unknown);
        if(!observed.stream().map(Entity::getUUID).collect(java.util.stream.Collectors.toSet()).containsAll(permitted))return result(sample,Status.RIDER_UNVERIFIED,riders,List.of());
        return result(sample,Status.MATCH,riders,List.of());
    }
    /** Shared NPC footprints are deliberate; any intersecting pair containing a
     * player is unsafe even when each ticket/body is independently authorized. */
    private static boolean hardPairsClear(List<Body> bodies){
        for(int i=0;i<bodies.size();i++)for(int j=i+1;j<bodies.size();j++){
            var a=bodies.get(i);var b=bodies.get(j);
            if((a.playerSession()!=null||b.playerSession()!=null)&&overlap(bounds(a),bounds(b)))return false;
        }return true;
    }
    private static AABB bounds(Body b){return new AABB(b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ());}
    static boolean overlap(AABB a,AABB b){return a.minX<b.maxX&&a.maxX>b.minX&&a.minY<b.maxY&&a.maxY>b.minY&&a.minZ<b.maxZ&&a.maxZ>b.minZ;}
    private static Body actualBounds(Body b,AABB a){return new Body(b.person(),b.entity(),b.generation(),b.epoch(),b.playerSession(),a.minX,a.minY,a.minZ,a.maxX,a.maxY,a.maxZ);}
    private Entity sampleRider(Ticket ticket,List<Body> riders){
        if(ticket.state()!=TicketState.RIDING)return null;
        if(ticket.player()){
            var pc=runtime.playerCarrier();if(pc==null||!pc.ready(ticket,true))return null;
            var v=pc.body(ticket.person());if(v==null)return null;var b=v.getBoundingBox();
            riders.add(new Body(ticket.person(),v.getUUID(),ticket.order(),0,pc.sessionId(ticket),b.minX,b.minY,b.minZ,b.maxX,b.maxY,b.maxZ));return v;
        }
        var p=runtime.root.people.require(ticket.person());var v=presence.boundBody(p);
        if(p.body().state()!=BodyState.ACTIVE||v==null||!v.isNoAi()||!runtime.root.people.authorizes(p.id(),v.getUUID(),p.body().generation()))return null;
        var b=v.getBoundingBox();riders.add(new Body(p.id(),v.getUUID(),p.body().generation(),runtime.root.people.observationEpoch(p.id()),null,b.minX,b.minY,b.minZ,b.maxX,b.maxY,b.maxZ));return v;
    }
    /** Resolve the exact body observed before a gateway effect. A player's client
     * will ACK the new pose only AFTER actual world readback, not before. */
    Entity body(Body b){
        if(b.playerSession()!=null){
            var pc=runtime.playerCarrier();var t=runtime.root.lifts.ticket(b.person()).orElse(null);
            if(pc==null||t==null||!t.player()||t.state()!=TicketState.RIDING||t.order()!=b.generation()||!b.playerSession().equals(pc.sessionId(t)))return null;
            var v=pc.body(b.person());return v!=null&&v.getUUID().equals(b.entity())&&v.isNoGravity()?v:null;
        }
        var p=runtime.root.people.require(b.person());var v=presence.boundBody(p);return sameBody(b,p,v)?v:null;
    }
    /** A guided ServerPlayer can have vanilla onGround=false even at a
     * supported stationary pose after a valid carrier ACK (native ZA). Observe real
     * support at the verified feet plane instead of trusting that transient flag.
     * Callers must also verify the exact loaded deck or registered walk support.
     * No pose/flag setter and no relaxed collision tolerance. */
    static boolean playerSupported(ServerFoundationRuntime rt,Entity v,double feetY){
        var b=v.getBoundingBox();
        if(Math.abs(b.minY-feetY)>.001||!rt.level().noCollision(v,b))return false;
        return !rt.level().noCollision(v,new AABB(b.minX,b.minY-.01,b.minZ,b.maxX,b.maxY-.01,b.maxZ));
    }
    static boolean inside(AABB b,Box v){return b.minX>v.minX()+.03&&b.maxX<v.maxX()-.03&&b.minZ>v.minZ()+.03&&b.maxZ<v.maxZ()-.03&&Math.abs(b.minY-v.minY())<=.05&&b.maxY<=v.maxY();}
    /** After a single physical translation, compare the actual same bodies to the exact
     * pre-effect sample. Ground flag can be cleared by Entity.move; this read-only check
     * proves the actual deck and translated feet before the motion owner resolves contact. */
    boolean moved(Sample prior,Step step,double dx,double dy,double dz){
        owner();if(cells(prior.action(),step.after().pose(),step.target()).status()!=Status.MATCH)return false;
        var expected=new HashSet<UUID>();var actual=new ArrayList<Body>();
        for(var b:prior.riders()){
            var v=body(b);
            if(v==null||!translated(b,v.getBoundingBox(),dx,dy,dz)||!inside(v.getBoundingBox(),step.after().interior())||!runtime.level().noCollision(v,v.getBoundingBox()))return false;
            expected.add(b.entity());actual.add(actualBounds(b,v.getBoundingBox()));
        }
        if(!hardPairsClear(actual))return false;
        var a=step.before().volume();var b=step.after().volume();
        var sweep=new AABB(Math.min(a.minX(),b.minX()),Math.min(a.minY(),b.minY()),Math.min(a.minZ(),b.minZ()),Math.max(a.maxX(),b.maxX()),Math.max(a.maxY(),b.maxY()),Math.max(a.maxZ(),b.maxZ()));
        return runtime.level().getEntitiesOfClass(Entity.class,sweep,e->true).stream().map(Entity::getUUID).collect(java.util.stream.Collectors.toSet()).equals(expected);
    }
    boolean sameBody(Body b,com.simblocktower.foundation.person.PersonRegistry.Person p,net.minecraft.world.entity.npc.villager.Villager v){
        return v!=null&&v.getUUID().equals(b.entity())&&v.isNoAi()&&p.body().state()==BodyState.ACTIVE&&p.body().generation()==b.generation()&&runtime.root.people.observationEpoch(p.id())==b.epoch()&&runtime.root.people.authorizes(p.id(),b.entity(),b.generation());
    }
    static boolean translated(Body b,AABB a,double dx,double dy,double dz){
        return near(a.minX,b.minX()+dx)&&near(a.maxX,b.maxX()+dx)&&near(a.minY,b.minY()+dy)&&near(a.maxY,b.maxY()+dy)&&near(a.minZ,b.minZ()+dz)&&near(a.maxZ,b.maxZ()+dz);
    }
    private static boolean near(double a,double b){return Math.abs(a-b)<=.05;}
    private static Sample result(Sample s,Status status,List<Body> bodies,List<UUID> blockers){return new Sample(status,s.action(),s.pose(),s.cells(),bodies,blockers,s.mismatch());}
    @Override public void close(){owner();if(!closed){closed=true;lease.close();}}
}
