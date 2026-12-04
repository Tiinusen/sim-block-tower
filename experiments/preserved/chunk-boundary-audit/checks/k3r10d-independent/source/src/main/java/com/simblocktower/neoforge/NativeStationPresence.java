package com.simblocktower.neoforge;

import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.business.ReceptionBook;
import com.simblocktower.foundation.business.RoomVolumeReadback;
import com.simblocktower.foundation.construction.BuildPlanRegistry.Section;
import net.minecraft.server.level.ServerPlayer;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.navigation.RouteNetwork.Node;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.journal.AsyncCommandLane;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import java.util.*;

/** Explicit initial body materialization and physically present station slice. The existing
 * PersonRegistry owns the durable reservation. A detached new body is admitted only after ACK;
 * an old reservation without a found body is deliberately NOT respawnable. No unbind, migration,
 * recovery of ambiguous effects, key transfer, inventory or route traversal authority. */
public final class NativeStationPresence implements BodyPort, ReceptionBook.Presence, AutoCloseable {
    public static final String BINDING_KEY="simblocktower:body_binding";
    private static final String DIM="minecraft:overworld";
    private static final int MAX_NODES=32;
    private final ServerFoundationRuntime runtime;private final SimulationRoot root;private final ServerLevel level;private final Thread owner=Thread.currentThread();
    private final Map<UUID,RoomVolumeReadback> stations,sections;private final NeoForgeCellPort.WatchLease lease;private final UUID save;
    private volatile boolean uncertain;private boolean closed;
    public enum SpawnState { WAIT_ACK, WAIT_CLEAR, CREATED, REJECTED, AMBIGUOUS }
    public static final class SpawnRequest {
        private final Thread owner=Thread.currentThread();private final Person original;private final Node node;private Villager body;private final UUID entity;private final AsyncCommandLane.Ticket<Person> ticket;
        private SpawnState state=SpawnState.WAIT_ACK;
        private SpawnRequest(Person original,Node node,Villager body,AsyncCommandLane.Ticket<Person> ticket){this.original=original;this.node=node;this.body=body;this.entity=body.getUUID();this.ticket=ticket;}
        public SpawnState state(){if(Thread.currentThread()!=owner)throw new IllegalStateException("spawn ticket owner only");return state;}
        public UUID entity(){return entity;}
    }
    private final LinkedHashMap<UUID,SpawnRequest> pending=new LinkedHashMap<>();
    NativeStationPresence(ServerFoundationRuntime runtime,Collection<RoomVolumeReadback.Profile> profiles){
        this.runtime=Objects.requireNonNull(runtime);root=runtime.root;level=runtime.level();save=root.saveIdentity.identity().orElseThrow(()->new IllegalArgumentException("native world identity required"));
        if(profiles.isEmpty()||profiles.size()>MAX_NODES)throw new IllegalArgumentException("station profile budget");var index=new HashMap<UUID,RoomVolumeReadback>();var bySection=new HashMap<UUID,RoomVolumeReadback>();var cells=new HashSet<CellKey>();
        for(var profile:profiles){var room=new RoomVolumeReadback(profile,root.builds,root.routes,root.world,runtime.port);if(!root.builds.section(profile.section().id()).filter(profile.section()::equals).isPresent())throw new IllegalArgumentException("noncanonical profile");
            if(bySection.putIfAbsent(profile.section().id(),room)!=null)throw new IllegalArgumentException("ambiguous station section profile");
            cells.addAll(room.expected().keySet());for(var node:profile.nodes()){
                if(!root.routes.node(node.id()).filter(node::equals).isPresent())throw new IllegalArgumentException("noncanonical station");
                if(!footprint(room,node.anchor()))continue;
                if(index.putIfAbsent(node.id(),room)!=null||index.size()>MAX_NODES)throw new IllegalArgumentException("ambiguous station or station budget");
            }
        }
        if(index.isEmpty()||cells.size()>RoomVolumeReadback.MAX_OBSERVED_CELLS*MAX_NODES)throw new IllegalArgumentException("station coverage budget");
        stations=Map.copyOf(index);sections=Map.copyOf(bySection);lease=runtime.port.retainAll(cells);try{NeoForge.EVENT_BUS.register(this);}catch(RuntimeException ex){lease.close();throw ex;}
    }
    private void owner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("native station owner only");}
    /** Generation-bound, save-bound marker format. NOT permission to create or alter a body. */
    public static String bindingMarker(UUID save,UUID person,long generation){if(generation<1)throw new IllegalArgumentException("body generation");return Objects.requireNonNull(save)+":"+Objects.requireNonNull(person)+":"+generation;}
    private static CellKey dy(CellKey c,int delta){return new CellKey(c.dimension(),c.x(),Math.addExact(c.y(),delta),c.z());}
    private static boolean footprint(RoomVolumeReadback room,CellKey c){return DIM.equals(c.dimension())&&"air".equals(room.expected().get(c))&&"air".equals(room.expected().get(dy(c,1)))&&Set.of("stone","iron").contains(room.expected().getOrDefault(dy(c,-1),""));}
    private boolean eligible(Person p,Node node){return !closed&&!uncertain&&root.people.person(p.id()).filter(p::equals).isPresent()&&root.routes.node(node.id()).filter(node::equals).isPresent()&&p.anchor().equals(node.id())&&root.trips.trip(p.id()).isEmpty()&&root.lifts.ticket(p.id()).isEmpty();}
    private Villager body(Person p,UUID entity,long generation){
        var b=p.body();if(b.state()==BodyState.NONE||b.generation()!=generation||!Objects.equals(b.entity(),entity))return null;
        if(!(level.getEntity(entity) instanceof Villager v)||!v.isAlive()||v.isRemoved()||v.getVehicle()!=null||!v.getPassengers().isEmpty())return null;
        return v.getPersistentData().getString(BINDING_KEY).filter(bindingMarker(save,p.id(),generation)::equals).isPresent()?v:null;
    }
    private boolean physicallyAt(Villager v,CellKey c){
        var pos=new BlockPos(c.x(),c.y(),c.z());if(level.getChunkSource().getChunkNow(c.x()>>4,c.z()>>4)==null||!level.areEntitiesLoaded(ChunkPos.pack(c.x()>>4,c.z()>>4))||!level.isPositionEntityTicking(pos))return false;
        var b=v.getBoundingBox();return b.minX>=c.x()&&b.maxX<=c.x()+1.0&&b.minZ>=c.z()&&b.maxZ<=c.z()+1.0&&Math.abs(b.minY-c.y())<=0.05&&b.maxY<=c.y()+2.0&&v.onGround();
    }
    @Override public boolean uniqueBodyAt(Person p,UUID entity,long generation,Node node){
        owner();if(!eligible(p,node))return false;var room=stations.get(node.id());if(room==null)return false;
        var v=body(p,entity,generation);if(v==null||!physicallyAt(v,node.anchor())||!room.completeCheck(room.profile().section()).matches())return false;
        // Re-read native identity, placement and the logical epoch's current body, never use a cached positive.
        return !uncertain&&body(p,entity,generation)==v&&physicallyAt(v,node.anchor())&&eligible(p,node);
    }
    @Override public boolean uniqueCurrentBody(Person p,UUID entity,long generation){owner();var node=root.routes.node(p.anchor()).orElse(null);return node!=null&&uniqueBodyAt(p,entity,generation,node);}
    @Override public boolean current(Person p,UUID node){owner();var b=p.body();return p.anchor().equals(node)&&b.state()==BodyState.ACTIVE&&root.people.authorizes(p.id(),b.entity(),b.generation())&&uniqueCurrentBody(p,b.entity(),b.generation());}
    /** One canonical section/profile readback for both station and business admission. */
    boolean qualified(Section section){owner();var room=sections.get(section.id());return !closed&&!uncertain&&room!=null&&room.completeCheck(section).matches();}
    boolean coversReception(ReceptionBook.Layout layout){owner();var room=sections.get(layout.section());return layout.distinctRentalApplicant()&&room!=null&&room.profile().section().tower().equals(layout.tower())&&layout.nodes().stream().allMatch(n->stations.get(n)==room);}
    Villager confirmedAt(UUID person,UUID node){owner();var p=root.people.person(person).orElse(null);if(p==null||!current(p,node))return null;return body(p,p.body().entity(),p.body().generation());}
    /** Bounded server-side proximity check for the candidate interaction; not a UI or path proof. */
    ServerPlayer playerAt(UUID player,UUID nodeId){owner();var room=stations.get(nodeId);var node=root.routes.node(nodeId).orElse(null);
        if(closed||uncertain||room==null||node==null||!qualified(room.profile().section())||!(level.getEntity(player) instanceof ServerPlayer p)||p.level()!=level||!p.isAlive()||p.isRemoved()||p.getVehicle()!=null)return null;
        var c=node.anchor();var b=p.getBoundingBox();double dx=(b.minX+b.maxX)/2-(c.x()+.5),dz=(b.minZ+b.maxZ)/2-(c.z()+.5);
        return dx*dx+dz*dz<=9&&Math.abs(b.minY-c.y())<=2?p:null;
    }
    /** No generic reservation grant: only requestInitialBody can bind this new native candidate. */
    @Override public boolean safeToSpawn(Person p,Node node){owner();return false;}
    private boolean clearForInitialBody(Person p,Node node,Villager candidate){
        if(!eligible(p,node)||p.body().generation()>1||p.body().state()==BodyState.ACTIVE)return false;
        var room=stations.get(node.id());if(room==null||!room.completeCheck(room.profile().section()).matches())return false;
        var c=node.anchor();var bounds=candidate.getBoundingBox();
        if(bounds.minX<c.x()||bounds.maxX>c.x()+1.0||bounds.minZ<c.z()||bounds.maxZ>c.z()+1.0||Math.abs(bounds.minY-c.y())>0.001||bounds.maxY>c.y()+2.0)return false;
        // Bounded halo for the native collision/entity queries. Never force-load a neighbor.
        for(int x=(c.x()-2)>>4;x<=(c.x()+2)>>4;x++)for(int z=(c.z()-2)>>4;z<=(c.z()+2)>>4;z++)
            if(level.getChunkSource().getChunkNow(x,z)==null||!level.areEntitiesLoaded(ChunkPos.pack(x,z)))return false;
        if(!level.isPositionEntityTicking(new BlockPos(c.x(),c.y(),c.z()))||level.getEntity(candidate.getUUID())!=null)return false;
        var stationBox=new AABB(c.x(),c.y(),c.z(),c.x()+1,c.y()+2,c.z()+1);
        return level.getEntitiesOfClass(Entity.class,stationBox,e->true).isEmpty()&&level.noCollision(candidate,bounds);
    }
    /** Bounded explicit request, only first materialization of a logical person. Creating
     * the detached Java object is not a world effect. Its native UUID is reserved in the same
     * command lane before any addFreshEntity. No caller-supplied UUID/marker. */
    public Optional<SpawnRequest> requestInitialBody(UUID id){
        owner();if(closed||uncertain||pending.containsKey(id)||pending.size()>=MAX_NODES||(!root.healthy()||runtime.lane.metrics().inFlight()))return Optional.empty();
        var p=root.people.person(id).orElse(null);if(p==null||p.body().state()!=BodyState.NONE||p.body().generation()!=0||p.tripSerial()!=0)return Optional.empty();
        var node=root.routes.node(p.anchor()).orElse(null);if(node==null||!eligible(p,node)||!stations.containsKey(node.id())||pending.values().stream().anyMatch(r->r.node.id().equals(node.id())))return Optional.empty();
        var c=node.anchor();var candidate=new Villager(EntityTypes.VILLAGER,level);candidate.setPos(c.x()+0.5,c.y(),c.z()+0.5);candidate.setPersistenceRequired();
        if(!clearForInitialBody(p,node,candidate))return Optional.empty();
        BodyPort admission=new BodyPort(){
            public boolean uniqueBodyAt(Person person,UUID entity,long generation,Node anchor){return false;}
            public boolean uniqueCurrentBody(Person person,UUID entity,long generation){return false;}
            public boolean safeToUnbind(Person person){return false;}
            public boolean safeToSpawn(Person person,Node anchor){return person.equals(p)&&anchor.equals(node)&&clearForInitialBody(person,anchor,candidate);}
        };
        var ticket=runtime.lane.submit(()->root.people.planReserveBody(id,p.revision(),candidate.getUUID(),admission));
        if(ticket.isEmpty())return Optional.empty();var request=new SpawnRequest(p,node,candidate,ticket.orElseThrow());pending.put(id,request);return Optional.of(request);
    }
    /** Existing runtime Post, no new command pump. Never execute while a ledger projection is
     * uncommitted. A reserved but not safely present body has no physical authority. */
    void advanceInitialBody(){
        owner();if(pending.isEmpty()||closed)return;var entry=pending.firstEntry();var r=entry.getValue();pending.remove(entry.getKey());pending.put(entry.getKey(),r);
        var state=r.ticket.state();
        if(state==AsyncCommandLane.State.UNKNOWN){finish(r,SpawnState.AMBIGUOUS);return;}
        if(state==AsyncCommandLane.State.REJECTED){finish(r,SpawnState.REJECTED);return;}
        if(!root.healthy()){finish(r,SpawnState.AMBIGUOUS);return;}
        if(state!=AsyncCommandLane.State.SUCCEEDED||runtime.lane.metrics().inFlight())return;
        var p=root.people.require(r.original.id());var reserved=r.ticket.value();
        if(!p.equals(reserved)||p.body().state()!=BodyState.RESERVED||!p.body().entity().equals(r.entity())||uncertain){finish(r,SpawnState.AMBIGUOUS);return;}
        if(!clearForInitialBody(p,r.node,r.body)){r.state=SpawnState.WAIT_CLEAR;return;}
        var candidate=r.body;candidate.getPersistentData().putString(BINDING_KEY,bindingMarker(save,p.id(),p.body().generation()));
        // A failed/throwing add is ambiguous, not permission for another physical attempt.
        finish(r,SpawnState.AMBIGUOUS);
        try{if(level.addFreshEntity(candidate)&&level.getEntity(r.entity())==candidate)r.state=SpawnState.CREATED;}catch(RuntimeException ex){System.err.println("SBT initial body effect ambiguous for "+r.entity()+": "+ex);}
        // CREATED is not ACTIVE. The existing planConfirmBody requires a fresh native proof,
        // including actual onGround, and lifecycle epoch acknowledgement before authorization.
    }
    private void finish(SpawnRequest r,SpawnState state){r.state=state;r.body=null;pending.remove(r.original.id(),r);}
    @Override public boolean safeToUnbind(Person p){owner();return false;}
    /** Entity callbacks invalidate only the already registered body. Async/foreign-thread
     * callback for this world fences the whole narrow observer, never guesses ledger state. */
    private void lifecycle(Object world,UUID entity){if(world!=level)return;if(Thread.currentThread()!=owner){uncertain=true;return;}if(!closed)root.people.invalidateEntityObservation(entity);}
    @SubscribeEvent public void join(EntityJoinLevelEvent event){lifecycle(event.getLevel(),event.getEntity().getUUID());}
    @SubscribeEvent public void leave(EntityLeaveLevelEvent event){lifecycle(event.getLevel(),event.getEntity().getUUID());}
    @Override public void close(){owner();if(closed)return;closed=true;for(var r:List.copyOf(pending.values()))finish(r,SpawnState.AMBIGUOUS);try{NeoForge.EVENT_BUS.unregister(this);}finally{lease.close();}}
}
