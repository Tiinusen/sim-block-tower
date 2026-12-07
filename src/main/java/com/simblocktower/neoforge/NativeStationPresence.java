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
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import java.util.*;

/** Explicit initial body materialization and physically present station slice. The existing
 * PersonRegistry owns the durable reservation. A detached new body is admitted only after ACK;
 * an old reservation without a found body is deliberately NOT respawnable. No unbind, migration,
 * recovery of ambiguous effects, key transfer, inventory or route traversal authority.
 * Initial creation and confirmation are one bounded lifecycle on the existing runtime Post. */
public final class NativeStationPresence implements BodyPort, ReceptionBook.Presence, AutoCloseable {
    public static final String BINDING_KEY="simblocktower:body_binding";
    private static final String DIM="minecraft:overworld";
    private static final int MAX_NODES=32;
    // Disposable index of the existing live presence owner, never a body registry.
    private static final Map<ServerLevel,NativeStationPresence> PAIR_AUTHORITIES=new java.util.concurrent.ConcurrentHashMap<>();
    private final ServerFoundationRuntime runtime;private final SimulationRoot root;private final ServerLevel level;private final Thread owner=Thread.currentThread();
    private final Map<UUID,RoomVolumeReadback> stations,sections;private final List<UUID> stationOrder;private final Map<UUID,UUID> initialAfter=new HashMap<>();private int stationCursor;private final NeoForgeCellPort.WatchLease lease;private final UUID save;
    private volatile boolean uncertain;private boolean closed;private NativeMovementController movement;
    public enum SpawnState { WAIT_ACK, WAIT_CLEAR, CREATED, WAIT_CONFIRM_ACK, ACTIVE, REJECTED, AMBIGUOUS }
    public static final class SpawnRequest {
        private final Thread owner=Thread.currentThread();private final Person original;private final Node node;private Villager body;private final UUID entity;private final AsyncCommandLane.Ticket<Person> ticket;
        private SpawnState state=SpawnState.WAIT_ACK;
        private AsyncCommandLane.Ticket<Person> confirmation;
        private String observation="NEW";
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
        stations=Map.copyOf(index);sections=Map.copyOf(bySection);stationOrder=stations.keySet().stream().sorted().toList();lease=runtime.port.retainAll(cells);try{
            if(PAIR_AUTHORITIES.putIfAbsent(level,this)!=null)throw new IllegalStateException("one live presence per level");
            NeoForge.EVENT_BUS.register(this);
        }catch(RuntimeException ex){PAIR_AUTHORITIES.remove(level,this);lease.close();throw ex;}
    }
    private void owner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("native station owner only");}
    /** Generation-bound, save-bound marker format. NOT permission to create or alter a body. */
    public static String bindingMarker(UUID save,UUID person,long generation){if(generation<1)throw new IllegalArgumentException("body generation");return Objects.requireNonNull(save)+":"+Objects.requireNonNull(person)+":"+generation;}
    private static CellKey dy(CellKey c,int delta){return new CellKey(c.dimension(),c.x(),Math.addExact(c.y(),delta),c.z());}
    private static boolean footprint(RoomVolumeReadback room,CellKey c){return DIM.equals(c.dimension())&&"air".equals(room.expected().get(c))&&"air".equals(room.expected().get(dy(c,1)))&&Set.of("stone","iron").contains(room.expected().getOrDefault(dy(c,-1),""));}
    private boolean atRecordedAnchor(Person p,Node node){return !closed&&!uncertain&&runtime.mobilityCurrent()&&root.people.person(p.id()).filter(p::equals).isPresent()&&root.routes.node(node.id()).filter(node::equals).isPresent()&&p.anchor().equals(node.id())&&root.lifts.ticket(p.id()).isEmpty();}
    private boolean eligible(Person p,Node node){return atRecordedAnchor(p,node)&&root.trips.trip(p.id()).isEmpty();}
    /** PopulationLifecycle admits a visitor and its first trip atomically. A first body may
     * materialize at that trip's actual origin, but never after a virtual leg has completed. */
    private boolean initialEligible(Person p,Node node){
        if(!atRecordedAnchor(p,node))return false;
        var trip=root.trips.trip(p.id());
        return trip.isEmpty()?p.tripSerial()==0: p.tripSerial()==1&&trip.get().serial()==1&&trip.get().index()==0&&trip.get().current().from().equals(node.id())&&!root.trips.routeChanged(trip.get());
    }
    private boolean bodyAnchorEligible(Person p,Node node){
        if(eligible(p,node))return true;
        if(p.body().generation()!=1||!initialEligible(p,node))return false;
        if(p.body().state()==BodyState.RESERVED)return true;
        // A lifecycle notification during confirmation ACK invalidates session authority.
        // Reobserve the same pending original at the origin, not a generic active trip.
        var r=pending.get(p.id());
        return p.body().state()==BodyState.ACTIVE&&r!=null&&r.node.equals(node)&&r.entity().equals(p.body().entity())&&(r.state==SpawnState.CREATED||r.state==SpawnState.WAIT_CONFIRM_ACK);
    }
    boolean movementAvailable(){owner();return !closed&&!uncertain;}
    NativeMovementController installMovement(){owner();if(closed||movement!=null)throw new IllegalStateException("one movement owner");return movement=new NativeMovementController(runtime,this);}
    NativeMovementController movementController(){owner();if(movement==null)throw new IllegalStateException("movement not installed");return movement;}
    /** Marker is only a negative AI fence, never identity or movement authorization. */
    public static boolean marked(Villager v){return v.getPersistentData().getString(BINDING_KEY).isPresent();}
    Person personForBody(Villager v){owner();if(!movementAvailable())return null;var marker=v.getPersistentData().getString(BINDING_KEY).orElse("");var parts=marker.split(":",-1);if(parts.length!=3||!parts[0].equals(save.toString()))return null;
        try{var p=root.people.person(UUID.fromString(parts[1])).orElse(null);return p!=null&&boundBody(p)==v?p:null;}catch(IllegalArgumentException ex){return null;}}
    /** D1 v64.1: only two live, distinct, currently confirmed own villagers may
     * suppress mutual push. Markers alone, client bodies, old generations and
     * foreign actors never qualify. No worldblock/entity noPhysics or spawn authority. */
    public static boolean softPair(Entity a,Entity b){
        if(a==b||!(a instanceof Villager x)||!(b instanceof Villager y)||!(x.level() instanceof ServerLevel level)||y.level()!=level)return false;
        var owner=PAIR_AUTHORITIES.get(level);
        return owner!=null&&Thread.currentThread()==owner.owner&&owner.softOwnedPair(x,y,true);
    }
    /** For explicit motion/occupancy checks retain the normal strict journal gate.
     * Only the external vanilla push callback uses the installed observation. */
    boolean softOwnedPair(Entity a,Entity b){return softOwnedPair(a,b,false);}
    private boolean softOwnedPair(Entity a,Entity b,boolean passiveVanillaPush){
        if(a==b||!(a instanceof Villager x)||!(b instanceof Villager y)||closed||uncertain||movement==null||!root.healthy())return false;
        owner();return confirmedPairBody(x,passiveVanillaPush)&&confirmedPairBody(y,passiveVanillaPush);
    }
    private boolean confirmedPairBody(Villager v,boolean passiveVanillaPush){
        // Vanilla pushEntities runs between Posts, including while a disk append
        // is pending. Do not query person()/authorizes() or flicker back to hard
        // own-pair push during ACK. Observe only the installed confirmed binding,
        // together with fresh actual entity identity and canonical save marker.
        if(v.level()!=level||level.getEntity(v.getUUID())!=v||!v.isAlive()||v.isRemoved()||v.getVehicle()!=null||!v.getPassengers().isEmpty())return false;
        var marker=v.getPersistentData().getString(BINDING_KEY).orElse("");var parts=marker.split(":",-1);
        if(parts.length!=3||!parts[0].equals(save.toString()))return false;
        try{var person=UUID.fromString(parts[1]);long generation=Long.parseLong(parts[2]);
            return generation>0&&marker.equals(bindingMarker(save,person,generation))&&(passiveVanillaPush?root.people.observesInstalledBodyForPairPush(person,v.getUUID(),generation):root.people.authorizes(person,v.getUUID(),generation));
        }catch(IllegalArgumentException ex){return false;}
    }
    Villager boundBody(Person p){owner();return movementAvailable()?body(p,p.body().entity(),p.body().generation()):null;}
    private Villager body(Person p,UUID entity,long generation){
        var b=p.body();if(b.state()==BodyState.NONE||b.generation()!=generation||!Objects.equals(b.entity(),entity))return null;
        if(!(level.getEntity(entity) instanceof Villager v)||!v.isAlive()||v.isRemoved()||v.getVehicle()!=null||!v.getPassengers().isEmpty())return null;
        return v.getPersistentData().getString(BINDING_KEY).filter(bindingMarker(save,p.id(),generation)::equals).isPresent()?v:null;
    }
    boolean physicallyAt(Villager v,CellKey c){return loadedAt(c)&&fits(v,c)&&v.onGround();}
    private boolean loadedAt(CellKey c){
        return level.getChunkSource().getChunkNow(c.x()>>4,c.z()>>4)!=null&&level.areEntitiesLoaded(ChunkPos.pack(c.x()>>4,c.z()>>4))&&level.isPositionEntityTicking(new BlockPos(c.x(),c.y(),c.z()));
    }
    private static boolean fits(Villager v,CellKey c){
        var b=v.getBoundingBox();return b.minX>=c.x()&&b.maxX<=c.x()+1.0&&b.minZ>=c.z()&&b.maxZ<=c.z()+1.0&&Math.abs(b.minY-c.y())<=0.05&&b.maxY<=c.y()+2.0;
    }
    /** Native 26.3 skips travel when NoAI disables effective AI. A freshly inserted body
     * at the exact floor plane therefore never acquires onGround by waiting. Ask vanilla
     * collision to resolve one tiny downward contact at the verified original spawn support.
     * No fake onGround, wake, teleport, horizontal move, or movement of another body. */
    private String settleInitial(Person p,Node node,Villager v){
        var c=node.anchor();var room=stations.get(node.id());
        if(!bodyAnchorEligible(p,node)||!v.isNoAi()||room==null||!loadedAt(c)||!fits(v,c))return "WAIT_INITIAL_POSE";
        if(!room.completeCheck(room.profile().section()).matches())return "WAIT_INITIAL_SUPPORT";
        if(v.onGround())return "GROUND_OBSERVED";
        if(Math.abs(v.getBoundingBox().minY-c.y())>0.001||!level.noCollision(v,v.getBoundingBox()))return "WAIT_INITIAL_CONTACT_CLEAR";
        var area=new AABB(c.x(),c.y(),c.z(),c.x()+1,c.y()+2,c.z()+1);
        if(!level.getEntitiesOfClass(Entity.class,area,e->e!=v).isEmpty())return "WAIT_INITIAL_CONTACT_BODY";
        v.move(MoverType.SELF,new Vec3(0,-0.01,0));
        return physicallyAt(v,c)?"GROUND_COLLISION_OBSERVED":"WAIT_INITIAL_CONTACT";
    }
    private void report(SpawnRequest r,String reason,Villager v){
        if(reason.equals(r.observation))return;r.observation=reason;
        if(runtime.diagnostic())System.out.println("SBT_BODY person="+r.original.id()+" entity="+r.entity()+" state="+r.state+" reason="+reason+" post="+runtime.posts()+" ground="+(v!=null&&v.onGround())+" noAI="+(v!=null&&v.isNoAi()));
    }
    @Override public boolean uniqueBodyAt(Person p,UUID entity,long generation,Node node){
        owner();if(!bodyAnchorEligible(p,node))return false;var room=stations.get(node.id());if(room==null)return false;
        var v=body(p,entity,generation);if(v==null||!physicallyAt(v,node.anchor())||!room.completeCheck(room.profile().section()).matches())return false;
        // Re-read native identity, placement and the logical epoch's current body, never use a cached positive.
        return !uncertain&&body(p,entity,generation)==v&&physicallyAt(v,node.anchor())&&bodyAnchorEligible(p,node);
    }
    @Override public boolean uniqueCurrentBody(Person p,UUID entity,long generation){owner();var node=root.routes.node(p.anchor()).orElse(null);return node!=null&&uniqueBodyAt(p,entity,generation,node);}
    @Override public boolean current(Person p,UUID node){owner();var b=p.body();return root.trips.trip(p.id()).isEmpty()&&p.anchor().equals(node)&&b.state()==BodyState.ACTIVE&&root.people.authorizes(p.id(),b.entity(),b.generation())&&uniqueCurrentBody(p,b.entity(),b.generation());}
    /** One canonical section/profile readback for both station and business admission. */
    boolean qualified(Section section){owner();var room=sections.get(section.id());return !closed&&!uncertain&&runtime.mobilityCurrent()&&room!=null&&room.completeCheck(section).matches();}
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
        if(!initialEligible(p,node)||p.body().generation()>1||p.body().state()==BodyState.ACTIVE)return false;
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
        var p=root.people.person(id).orElse(null);if(p==null||p.body().state()!=BodyState.NONE||p.body().generation()!=0)return Optional.empty();
        var node=root.routes.node(p.anchor()).orElse(null);if(node==null||!initialEligible(p,node)||!stations.containsKey(node.id())||pending.values().stream().anyMatch(r->r.node.id().equals(node.id())))return Optional.empty();
        var c=node.anchor();var candidate=new Villager(EntityTypes.VILLAGER,level);candidate.setPos(c.x()+0.5,c.y(),c.z()+0.5);candidate.setPersistenceRequired();
        // A3 v45/v52: never wake autonomous movement before a real route grant.
        // Gravity/collision remain native. The later MovementController owns the wake.
        candidate.setNoAi(true);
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
    /** One rotating registered station per Post, only after opt-in to loaded movement.
     * Logical admission stays in PopulationLifecycle/PersonRegistry. No scan or invented person. */
    void advanceInitialDemand(){
        owner();if(movement==null||!movementAvailable()||!root.healthy()||runtime.lane.metrics().inFlight()||pending.size()>=MAX_NODES||!runtime.mobilityCurrent())return;
        UUID station=stationOrder.get(stationCursor);stationCursor=(stationCursor+1)%stationOrder.size();
        root.people.nextInitialBodyAt(station,initialAfter.get(station)).ifPresent(id->{initialAfter.put(station,id);requestInitialBody(id);});
    }
    /** Existing runtime Post, no new command pump. Never execute while a ledger projection is
     * uncommitted. A reserved but not safely present body has no physical authority. */
    void advanceInitialBody(){
        owner();if(pending.isEmpty()||closed)return;var entry=pending.firstEntry();var r=entry.getValue();pending.remove(entry.getKey());pending.put(entry.getKey(),r);
        var state=r.ticket.state();
        if(state==AsyncCommandLane.State.UNKNOWN){finish(r,SpawnState.AMBIGUOUS);return;}
        if(state==AsyncCommandLane.State.REJECTED){finish(r,SpawnState.REJECTED);return;}
        if(!root.healthy()){finish(r,SpawnState.AMBIGUOUS);return;}
        if(state!=AsyncCommandLane.State.SUCCEEDED||runtime.lane.metrics().inFlight()||!runtime.mobilityCurrent())return;
        if(r.state==SpawnState.CREATED||r.state==SpawnState.WAIT_CONFIRM_ACK){advanceConfirmation(r);return;}
        var p=root.people.require(r.original.id());var reserved=r.ticket.value();
        if(!p.body().equals(reserved.body())||!initialEligible(p,r.node)||p.body().state()!=BodyState.RESERVED||!p.body().entity().equals(r.entity())||uncertain){finish(r,SpawnState.AMBIGUOUS);return;}
        if(!clearForInitialBody(p,r.node,r.body)){r.state=SpawnState.WAIT_CLEAR;report(r,"WAIT_INITIAL_CLEAR",r.body);return;}
        var candidate=r.body;candidate.getPersistentData().putString(BINDING_KEY,bindingMarker(save,p.id(),p.body().generation()));
        // A failed/throwing add is ambiguous, not permission for another physical attempt.
        try{
            if(level.addFreshEntity(candidate)&&level.getEntity(r.entity())==candidate){r.state=SpawnState.CREATED;report(r,"NATIVE_BODY_CREATED",candidate);return;}
        }catch(RuntimeException ex){System.err.println("SBT initial body effect ambiguous for "+r.entity()+": "+ex);}
        finish(r,SpawnState.AMBIGUOUS);
    }
    /** CREATED is not ACTIVE. Revisit only the original entity; no second spawn. A known
     * temporarily unsupported/blocked station waits without another durable command. */
    private void advanceConfirmation(SpawnRequest r){
        var p=root.people.require(r.original.id());var binding=p.body();
        if(uncertain||binding.state()==BodyState.NONE||!r.entity().equals(binding.entity())||binding.generation()!=1){finish(r,SpawnState.AMBIGUOUS);return;}
        if(r.confirmation!=null){
            switch(r.confirmation.state()){
                case QUEUED,PERSISTING -> {return;}
                case UNKNOWN -> {finish(r,SpawnState.AMBIGUOUS);return;}
                case REJECTED,SUCCEEDED -> {r.confirmation=null;r.state=SpawnState.CREATED;}
            }
        }
        // A separate legitimate confirmer may already have completed this exact binding.
        if(binding.state()==BodyState.ACTIVE&&root.people.authorizes(p.id(),r.entity(),binding.generation())){finish(r,SpawnState.ACTIVE);return;}
        var observed=body(p,r.entity(),binding.generation());
        if(observed==null){finish(r,SpawnState.AMBIGUOUS);return;}
        if(binding.state()==BodyState.RESERVED&&!observed.onGround())report(r,settleInitial(p,r.node,observed),observed);
        if(!uniqueBodyAt(p,r.entity(),binding.generation(),r.node)){if(observed.onGround())report(r,"WAIT_INITIAL_PROOF",observed);return;}
        var submitted=runtime.lane.submit(()->root.people.planConfirmBody(p.id(),binding.generation(),r.entity(),this));
        if(submitted.isPresent()){r.confirmation=submitted.get();r.state=SpawnState.WAIT_CONFIRM_ACK;report(r,"CONFIRM_SUBMITTED",observed);}
    }
    private void finish(SpawnRequest r,SpawnState state){r.state=state;report(r,"TERMINAL_"+state,r.body);r.body=null;pending.remove(r.original.id(),r);}
    @Override public boolean safeToUnbind(Person p){owner();return false;}
    /** Entity callbacks invalidate only the already registered body. Async/foreign-thread
     * callback for this world fences the whole narrow observer, never guesses ledger state. */
    private void lifecycle(Object world,UUID entity){if(world!=level)return;if(Thread.currentThread()!=owner){uncertain=true;return;}if(!closed)root.people.invalidateEntityObservation(entity);}
    @SubscribeEvent public void join(EntityJoinLevelEvent event){lifecycle(event.getLevel(),event.getEntity().getUUID());if(event.getLevel()==level&&Thread.currentThread()==owner&&event.getEntity() instanceof Villager v&&marked(v)){v.getNavigation().stop();v.setNoAi(true);}}
    @SubscribeEvent public void movementTick(EntityTickEvent.Pre event){if(event.getEntity() instanceof Villager v&&Thread.currentThread()==owner&&level.getEntity(v.getUUID())==v&&(marked(v)||(movement!=null&&movement.tracks(v.getUUID())))){if(movement!=null)movement.beforeTick(v);else v.setNoAi(true);}}
    @SubscribeEvent public void leave(EntityLeaveLevelEvent event){lifecycle(event.getLevel(),event.getEntity().getUUID());if(event.getLevel()==level&&Thread.currentThread()==owner&&event.getEntity() instanceof Villager v&&(marked(v)||(movement!=null&&movement.tracks(v.getUUID())))){v.getNavigation().stop();v.setNoAi(true);if(movement!=null)movement.departed(v.getUUID());}}
    @Override public void close(){owner();if(closed)return;PAIR_AUTHORITIES.remove(level,this);if(movement!=null)movement.close();closed=true;for(var r:List.copyOf(pending.values()))finish(r,SpawnState.AMBIGUOUS);try{NeoForge.EVENT_BUS.unregister(this);}finally{PAIR_AUTHORITIES.remove(level,this);lease.close();}}
}
