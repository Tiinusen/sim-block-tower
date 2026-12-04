package com.simblocktower.neoforge;

import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.business.RoomVolumeReadback;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.world.MutationIntent;
import com.simblocktower.foundation.world.WorldCellsPort.WriteReadiness;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

/** Explicit experimental rejoin boundary, not a complete ManagedRegionCertificate. A native
 * source adapter may refuse a competing WHOLE action before its side effects; unexpected raw
 * writes are method failures, never silently canceled or rewritten. No force-loads or I/O.
 * Retain from before detached acquisition until actual full materialization/readback.
 * Does not control arbitrary commands/mods, BE, client chunk exposure or every entity path. */
public final class RoomMaterializationBarrier implements AutoCloseable {
    public enum Channel { PLAYER_BREAK, PLAYER_USE, FLUID_SPREAD, FALLING_ENTITY, PISTON, EXPLOSION_BLOCK, CHUNK_SEND }
    public enum State { ARMED, BREACHED, RELEASED, ABORTED }
    public enum NativeEvidence { RESOLVED_PISTON, OCCUPIED_EXPLOSION }
    private static final String DIM="minecraft:overworld";
    private static final int MAX_CELLS=4096,MAX_SCOPES=32;
    private static final Map<ServerLevel,RoomMaterializationBarrier> ACTIVE=new ConcurrentHashMap<>();
    private final ServerLevel level;private final NeoForgeCellPort port;private final SimulationRoot root;private final ServerFoundationRuntime runtime;private final Thread owner=Thread.currentThread();
    private final Map<BlockPos,Scope> cells=new ConcurrentHashMap<>();private final Map<Long,Set<Scope>> chunks=new ConcurrentHashMap<>();private final Set<Scope> scopes=ConcurrentHashMap.newKeySet();
    private Permit permit;private boolean closed;
    
    /** Broadphase: at most 32 scope boxes, then only intersecting exact cells. */
    private record Bounds(double x0,double y0,double z0,double x1,double y1,double z1){
        static Bounds of(Set<BlockPos> keys){
            int x0=Integer.MAX_VALUE,y0=x0,z0=x0,x1=Integer.MIN_VALUE,y1=x1,z1=x1;
            for(var p:keys){x0=Math.min(x0,p.getX());y0=Math.min(y0,p.getY());z0=Math.min(z0,p.getZ());x1=Math.max(x1,p.getX());y1=Math.max(y1,p.getY());z1=Math.max(z1,p.getZ());}
            return new Bounds(x0,y0,z0,(double)x1+1,(double)y1+1,(double)z1+1);
        }
        boolean overlaps(double a,double b,double c,double d,double e,double f){return x1>a&&x0<d&&y1>b&&y0<e&&z1>c&&z0<f;}
        boolean near(BlockPos p,int distance){return overlaps((double)p.getX()-distance,(double)p.getY()-distance,(double)p.getZ()-distance,(double)p.getX()+distance+1,(double)p.getY()+distance+1,(double)p.getZ()+distance+1);}
    }
    private static final class Permit {final Scope scope;final MutationIntent intent;boolean seen;Permit(Scope scope,MutationIntent intent){this.scope=scope;this.intent=intent;}}
    public RoomMaterializationBarrier(ServerFoundationRuntime runtime){
        this.runtime=Objects.requireNonNull(runtime);this.level=runtime.level();this.port=runtime.port;this.root=runtime.root;
        if(ACTIVE.putIfAbsent(level,this)!=null)throw new IllegalArgumentException("foreign or already guarded world");
    }
    private void owner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("barrier owner only");}
    private static BlockPos pos(CellKey c){return new BlockPos(c.x(),c.y(),c.z());}
    public static RoomMaterializationBarrier forLevel(Object candidate){return candidate instanceof ServerLevel l?ACTIVE.get(l):null;}
    /** Arm while the entire declared volume is actually loaded, before the first unload.
     * Bind exact original operations, capture their observed baseline, and keep the lease.
     * Arming is not a certificate and does not infer a complete causal closure. */
    public Scope arm(RoomVolumeReadback room){
        owner();if(closed||scopes.size()>=MAX_SCOPES||!runtime.lane.idle()||!root.healthy()||!room.boundToWorld(port))throw new IllegalStateException("barrier admission");
        var section=room.profile().section();if(!root.builds.section(section.id()).filter(section::equals).isPresent())throw new IllegalArgumentException("foreign section");
        var planned=new HashMap<CellKey,MutationIntent>();for(var t:root.builds.pending(section.id())){
            var c=t.spec().cell();var baseline=root.world.cellState(c).orElseThrow();
            if(!baseline.owner().equals(section.tower())||baseline.quarantined()||root.world.operation(t.work().operation()).isPresent()||root.world.activeOperation(c).isPresent())throw new IllegalArgumentException("unsafe original pending projection");
            planned.put(c,new MutationIntent(t.work().operation(),section.tower(),c,baseline.revision(),baseline.expected(),t.spec().target()));
        }
        if(planned.isEmpty())throw new IllegalArgumentException("no original pending projection");
        var keys=new HashSet<BlockPos>();for(var c:room.expected().keySet()){
            if(!DIM.equals(c.dimension())||!keys.add(pos(c))||cells.containsKey(pos(c)))throw new IllegalArgumentException("overlapping or foreign scope");}
        if(keys.isEmpty()||keys.size()+cells.size()>MAX_CELLS)throw new IllegalStateException("barrier cell budget");
        var lease=port.retainAll(room.expected().keySet());RoomBoundaryWitness boundary;
        try{boundary=RoomBoundaryWitness.capture(port,level,room,planned).orElseThrow(()->new IllegalStateException("complete loaded baseline, no BE and clear physical volume required"));}
        catch(RuntimeException ex){lease.close();throw ex;}
        var scope=new Scope(room,keys,planned,lease,boundary);scopes.add(scope);keys.forEach(p->cells.put(p,scope));for(var k:scope.chunkKeys)chunks.compute(k,(ignored,prior)->{var next=new HashSet<Scope>(prior==null?Set.of():prior);next.add(scope);return Set.copyOf(next);});return scope;
    }
    public final class Scope implements AutoCloseable {
        private final RoomVolumeReadback room;private final Set<BlockPos> keys;private final Bounds bounds;private final Set<Long> chunkKeys;private final Map<CellKey,MutationIntent> planned;private final NeoForgeCellPort.WatchLease lease;private final RoomBoundaryWitness boundary;
        private final AtomicReference<String> breach=new AtomicReference<>();private final EnumMap<Channel,Long> refused=new EnumMap<>(Channel.class);private final Set<CellKey> observedWrites=new HashSet<>();private final EnumMap<NativeEvidence,Long> evidence=new EnumMap<>(NativeEvidence.class);
        private RoomBoundaryWitness.Rejoin lastRejoin;
        private State terminal;private Scope(RoomVolumeReadback room,Set<BlockPos> keys,Map<CellKey,MutationIntent> planned,NeoForgeCellPort.WatchLease lease,RoomBoundaryWitness boundary){this.room=room;this.keys=Set.copyOf(keys);this.bounds=Bounds.of(keys);this.chunkKeys=keys.stream().map(p->chunkKey(p.getX()>>4,p.getZ()>>4)).collect(java.util.stream.Collectors.toUnmodifiableSet());this.planned=Map.copyOf(planned);this.lease=lease;this.boundary=boundary;}
        private void breach(String why){breach.compareAndSet(null,why);}
        public State state(){owner();return terminal!=null?terminal:breach.get()!=null?State.BREACHED:State.ARMED;}
        public Optional<String> violation(){owner();return Optional.ofNullable(breach.get());}
        public boolean current(){return state()==State.ARMED;}
        /** After legitimate logical work, bind the exact pre-unload operations to the
         * actual detached sample. No new operation, world fact or service authority. */
        public boolean acceptDetached(StoredRoomReader.Sample sample){
            owner();if(!current()||runtime.lane.metrics().inFlight()||!root.healthy())return false;
            for(var e:planned.entrySet()){
                var task=root.builds.task(room.profile().section().id(),e.getKey()).orElseThrow();var r=root.logicalBuilds.unmaterializedReceipt(task).orElse(null);
                if(r==null||!e.getValue().equals(new MutationIntent(task.work().operation(),r.tower(),e.getKey(),r.baselineRevision(),r.before(),task.spec().target())))return false;
            }
            if(!boundary.accept(sample)){breach("detached baseline, BE or lifecycle differs from last loaded observation");return false;}return true;
        }
        public boolean detachedCurrent(){owner();return current()&&boundary.absentCurrent();}
        private boolean rejoinReady(){if(!current())return false;var status=boundary.rejoin(planned,observedWrites);lastRejoin=status;if(status==RoomBoundaryWitness.Rejoin.INVALID)breach("complete rejoin baseline, BE or lifecycle mismatch");return status==RoomBoundaryWitness.Rejoin.MATCH;}
        /** Read-only diagnostic of the last actual rejoin check; never authority or a new read. */
        public String lastRejoin(){owner();return lastRejoin==null?"NOT_CHECKED":lastRejoin.name();}
        public List<UUID> lastBlockingBodies(){owner();return boundary.lastBlockingBodies();}
        public long refused(Channel channel){owner();return refused.getOrDefault(channel,0L);}
        public int observedWrites(){owner();return observedWrites.size();}
        public long evidence(NativeEvidence kind){owner();return evidence.getOrDefault(kind,0L);}
        /** Only committed physical receipts and a full current readback release a clean scope.
         * On a breach keep the failure explicit; no retry or repair can resurrect this witness. */
        public boolean release(){owner();if(!current()||runtime.lane.metrics().inFlight()||!root.healthy()||observedWrites.size()!=planned.size())return false;
            var section=room.profile().section();if(!root.builds.summary(section.id()).allSpecifiedCellsVerified()||!rejoinReady()||!room.completeCheckBeforeExposure(section).matches()||planned.keySet().stream().anyMatch(c->root.logicalBuilds.receipt(section.id(),c).isPresent()))return false;
            if(!current())return false;finish(State.RELEASED);return true;}
        private void finish(State state){if(terminal!=null)return;terminal=state;keys.forEach(k->cells.remove(k,this));for(var k:chunkKeys)chunks.computeIfPresent(k,(ignored,prior)->{var next=new HashSet<>(prior);next.remove(this);return next.isEmpty()?null:Set.copyOf(next);});scopes.remove(this);lease.close();}
        /** Abort never claims successful release. Runtime must not expose product service under
         * this scope; old certificate remains revoked. */
        @Override public void close(){owner();finish(State.ABORTED);}
    }
    private static long chunkKey(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
    public int activeCells(){owner();return cells.size();}
    /** Candidate native send selection: defer only guarded chunks, not their server loading/ticking. */
    public static boolean withholdChunk(LevelChunk chunk){var g=forLevel(chunk.getLevel());if(g==null)return false;
        var p=chunk.getPos();var group=g.chunks.get(chunkKey(p.x(),p.z()));if(group==null)return false;
        if(Thread.currentThread()!=g.owner){group.forEach(s->s.breach("off-owner native chunk send"));return false;}
        boolean denied=false;for(var s:group)if(s.current()){s.refused.merge(Channel.CHUNK_SEND,1L,Math::addExact);denied=true;}return denied;}
    /** Independent event: a sent chunk while armed is a method failure, not a successful release. */
    public static void sentChunk(LevelChunk chunk){var g=forLevel(chunk.getLevel());if(g==null)return;var p=chunk.getPos();var group=g.chunks.get(chunkKey(p.x(),p.z()));if(group!=null)group.forEach(s->s.breach("native chunk sent before release "+p));}
    /** Pure coordinate preflight, no world reads. Count denial only at an actual source action. */
    public boolean covers(BlockPos p){return cells.containsKey(p);}
    public boolean denies(BlockPos p,Channel channel){return denies(p,channel,null);}
    public boolean denies(BlockPos p,Channel channel,NativeEvidence proof){var s=cells.get(p);if(s==null)return false;
        if(Thread.currentThread()!=owner){s.breach("off-owner source "+channel);return false;}
        if(!s.current())return false;s.refused.merge(channel,1L,Math::addExact);if(proof!=null)s.evidence.merge(proof,1L,Math::addExact);return true;}
    /** Used for finite whole-action affected cells (piston, explosion). */
    public boolean deniesAny(Collection<BlockPos> affected,Channel channel){return deniesAny(affected,channel,null);}
    public boolean deniesAny(Collection<BlockPos> affected,Channel channel,NativeEvidence proof){for(var p:affected)if(denies(p,channel,proof))return true;return false;}
    /** Bounded candidate swept-volume preflight (falling entity only). No chunk queries. */
    public boolean deniesBox(double minX,double minY,double minZ,double maxX,double maxY,double maxZ,Channel channel){
        if(!Double.isFinite(minX+minY+minZ+maxX+maxY+maxZ))return false;
        for(var s:scopes)if(s.bounds.overlaps(minX,minY,minZ,maxX,maxY,maxZ))for(var p:s.keys)if(p.getX()+1>minX&&p.getX()<maxX&&p.getY()+1>minY&&p.getY()<maxY&&p.getZ()+1>minZ&&p.getZ()<maxZ&&denies(p,channel))return true;return false;}
    /** Necessary piston candidate envelope only, before any native resolver read. */
    public boolean near(BlockPos p,int distance){return matchNear(p,distance,q->true);}
    public boolean deniesNear(BlockPos p,int distance,Channel channel){return matchNear(p,distance,q->denies(q,channel));}
    private boolean matchNear(BlockPos p,int distance,java.util.function.Predicate<BlockPos> match){
        if(distance<0)throw new IllegalArgumentException("negative radius");
        for(var s:scopes)if(s.bounds.near(p,distance))for(var q:s.keys)if(Math.abs((long)p.getX()-q.getX())+Math.abs((long)p.getY()-q.getY())+Math.abs((long)p.getZ()-q.getZ())<=distance&&match.test(q))return true;return false;
    }
    /** Called only by the existing gateway port after its normal compare/body/permission checks. */
    boolean allowsProduct(MutationIntent intent){return productReadiness(intent)==WriteReadiness.READY;}
    WriteReadiness productReadiness(MutationIntent intent){
        owner();var scope=cells.get(pos(intent.cell()));if(scope==null)return WriteReadiness.READY;
        var expected=scope.planned.get(intent.cell());if(!scope.current()||expected==null||!expected.equals(intent)||scope.observedWrites.contains(intent.cell())||permit!=null)return WriteReadiness.WAIT_BOUNDARY;
        if(scope.rejoinReady())return WriteReadiness.READY;
        return scope.lastRejoin==RoomBoundaryWitness.Rejoin.WAIT_BODY?WriteReadiness.WAIT_BODY:WriteReadiness.WAIT_BOUNDARY;
    }
    boolean productWrite(MutationIntent intent,BooleanSupplier action){
        owner();var scope=cells.get(pos(intent.cell()));if(scope==null)return action.getAsBoolean();
        if(!allowsProduct(intent))throw new IllegalStateException("guarded effect not admitted");
        permit=new Permit(scope,intent);try{boolean changed=action.getAsBoolean();if(changed&&!permit.seen)scope.breach("missing native write hook for "+intent.id());if(changed&&permit.seen)scope.observedWrites.add(intent.cell());return changed;}finally{permit=null;}
    }
    /** Existing native LevelChunk HEAD hook; no cancellation or repair. A raw write to a
     * protected cell other than the exact admitted product effect falsifies the method. */
    public static void beforeMutation(LevelChunk chunk,BlockPos p,BlockState next){
        var g=forLevel(chunk.getLevel());if(g==null)return;var s=g.cells.get(p);if(s==null)return;
        if(Thread.currentThread()!=g.owner){s.breach("off-owner raw mutation at "+p);return;}
        var old=chunk.getBlockState(p);if(old.equals(next))return;var permit=g.permit;
        if(permit!=null&&permit.scope==s&&!permit.seen&&pos(permit.intent.cell()).equals(p)&&permit.intent.before().equals(NeoForgeCellPort.fingerprint(old))&&permit.intent.after().equals(NeoForgeCellPort.fingerprint(next))){permit.seen=true;return;}
        s.breach("unexpected native write at "+p+": "+old+" -> "+next);
    }
    @Override public void close(){owner();if(closed)return;closed=true;for(var scope:List.copyOf(scopes))scope.close();ACTIVE.remove(level,this);}
}
