package com.simblocktower.neoforge;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.world.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

/** Initial static-cell slice. No force loads, no general multiblock/body or permission certification. */
public final class NeoForgeCellPort implements WorldCellsPort {
    private static final String DIM="minecraft:overworld";
    private static final Map<String,BlockState> STATIC=Map.of("air",Blocks.AIR.defaultBlockState(),"stone",Blocks.STONE_BRICKS.defaultBlockState(),"iron",Blocks.IRON_BLOCK.defaultBlockState(),"glass",Blocks.GLASS.defaultBlockState(),"obsidian",Blocks.OBSIDIAN.defaultBlockState());
    private static final int MAX_WATCHED=64,MAX_LEASES=256;
    /** One atomic observation of the existing watch's lifecycle. Untyped legacy signals
     * invalidate continuity authority; they still serve the ordinary no-load port. */
    public record Lifecycle(long serial,long loads,long unloads,long untyped){
        Lifecycle next(Boolean load){return new Lifecycle(Math.incrementExact(serial),load==Boolean.TRUE?Math.incrementExact(loads):loads,load==Boolean.FALSE?Math.incrementExact(unloads):unloads,load==null?Math.incrementExact(untyped):untyped);}
    }
    private static final class Watch {
        final Object identity=new Object();
        final AtomicReference<Lifecycle> events=new AtomicReference<>(new Lifecycle(0,0,0,0));boolean pinned;int holders;long seen=-1,notBefore;LevelChunk chunk;ChunkObservationGate.State sampled=ChunkObservationGate.State.UNKNOWN;ChunkObservationGate.Ticket ticket;
    }
    private final ServerLevel level;private final ChunkObservationGate gate;private final Predicate<MutationIntent> permission;private final Thread owner=Thread.currentThread();
    private final ConcurrentHashMap<ChunkObservationGate.Key,Watch> watched=new ConcurrentHashMap<>();
    private long tick,signals,writes,refusals;private String lastRefusal="NONE";private int leases;
    public NeoForgeCellPort(ServerLevel level,ChunkObservationGate gate,Predicate<MutationIntent> permission){this.level=Objects.requireNonNull(level);this.gate=gate;this.permission=permission;}
    public boolean boundTo(ServerLevel candidate){owner();return level==candidate;}
    private void owner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("server owner only");}
    private static ChunkObservationGate.Key key(CellKey c){return new ChunkObservationGate.Key(c.dimension(),c.x()>>4,c.z()>>4);}
    private static BlockPos pos(CellKey c){return new BlockPos(c.x(),c.y(),c.z());}
    /** Legacy/test fixture pin: intentionally retained for this runtime. New room scopes use leases. */
    public void watch(CellKey c){watchAll(List.of(c));}
    public void watchAll(Collection<CellKey> cells){owner();for(var k:preflight(cells))watched.computeIfAbsent(k,ignored->new Watch()).pinned=true;}
    private Set<ChunkObservationGate.Key> preflight(Collection<CellKey> cells){
        var keys=new HashSet<ChunkObservationGate.Key>();
        for(var c:cells){if(!DIM.equals(c.dimension()))throw new IllegalArgumentException("overworld-only initial slice");keys.add(key(c));if(keys.size()>MAX_WATCHED)throw new IllegalStateException("watch budget exhausted");}
        var union=new HashSet<>(keys);union.addAll(watched.keySet());if(union.size()>MAX_WATCHED)throw new IllegalStateException("watch budget exhausted");return Set.copyOf(keys);
    }
    /** Scope-owned, all-or-nothing no-load retention. Shared chunks have independent holders. */
    public WatchLease retainAll(Collection<CellKey> cells){
        owner();if(leases>=MAX_LEASES)throw new IllegalStateException("watch lease budget exhausted");var keys=preflight(cells);if(keys.isEmpty())throw new IllegalArgumentException("empty watch scope");
        for(var k:keys)watched.computeIfAbsent(k,ignored->new Watch()).holders++;leases++;return new WatchLease(keys);
    }
    public final class WatchLease implements AutoCloseable {
        private final Set<ChunkObservationGate.Key> keys;private boolean closed;
        private WatchLease(Set<ChunkObservationGate.Key> keys){this.keys=keys;}
        /** Cheap necessary-condition filter; false means no cell in this scope can be read as
         * ENTITY_TICKING through this port until the owner runs another Post. True is NOT proof. */
        public boolean mayReadEntityCells(){owner();return !closed&&keys.stream().anyMatch(NeoForgeCellPort.this::readableTicket);}
        /** Necessary condition only; still require a complete fresh readback before recovery. */
        public boolean allMayReadEntityCells(){owner();return !closed&&keys.stream().allMatch(NeoForgeCellPort.this::readableTicket);}
        @Override public void close(){owner();if(closed)return;for(var k:keys)release(k);leases--;closed=true;}
    }
    /** A finite no-load observation tied to the exact retained Watch objects as well as
     * their counters. Releasing/reacquiring a key cannot resurrect a detached sample. */
    public final class AbsenceWitness {
        private final Map<CellKey,Object> watches;private final Map<CellKey,Lifecycle> marks;
        private AbsenceWitness(Map<CellKey,Object> watches,Map<CellKey,Lifecycle> marks){this.watches=Map.copyOf(watches);this.marks=Map.copyOf(marks);}
        public boolean current(NeoForgeCellPort candidate){owner();if(candidate!=NeoForgeCellPort.this)return false;
            return watches.entrySet().stream().allMatch(e->{var w=watched.get(key(e.getKey()));return w!=null&&w.identity==e.getValue()&&w.events.get().equals(marks.get(e.getKey()))&&actuallyAbsent(e.getKey());});}
    }
    AbsenceWitness witnessAbsent(Collection<CellKey> cells){
        owner();var refs=new HashMap<CellKey,Object>();var marks=new HashMap<CellKey,Lifecycle>();var seen=new HashSet<ChunkObservationGate.Key>();
        for(var c:cells){var k=key(c);if(seen.add(k)){var w=Objects.requireNonNull(watched.get(k),"unretained chunk");refs.put(c,w.identity);marks.put(c,w.events.get());}}
        return new AbsenceWitness(refs,marks);
    }
    private boolean readableTicket(ChunkObservationGate.Key k){var w=watched.get(k);return w!=null&&w.sampled==ChunkObservationGate.State.ENTITY_TICKING&&w.ticket!=null&&w.events.get().serial()==w.seen&&gate.permits(w.ticket,true);}
    private void release(ChunkObservationGate.Key k){
        var w=Objects.requireNonNull(watched.get(k));if(w.holders<=0)throw new IllegalStateException("watch holder accounting");
        if(--w.holders==0&&!w.pinned){watched.remove(k,w);gate.release(k);}
    }
    public record WatchMetrics(int chunks,int leases,int pinned,int gateEntries,int pending){}
    public WatchMetrics watchMetrics(){owner();var m=gate.metrics();return new WatchMetrics(watched.size(),leases,(int)watched.values().stream().filter(w->w.pinned).count(),m.tracked(),m.pending());}
    /** Lifecycle callback, potentially other thread: one bounded existing-key update, NO world queries. */
    public void signal(ServerLevel from,int x,int z){recordSignal(from,x,z,null);}
    public void signal(ServerLevel from,int x,int z,boolean load){recordSignal(from,x,z,load);}
    private void recordSignal(ServerLevel from,int x,int z,Boolean load){if(from!=level)return;var w=watched.get(new ChunkObservationGate.Key(DIM,x,z));if(w!=null)w.events.updateAndGet(e->e.next(load));}
    public Optional<Lifecycle> lifecycle(CellKey c){owner();var w=watched.get(key(c));return w==null?Optional.empty():Optional.of(w.events.get());}
    private LevelChunk now(ChunkObservationGate.Key k){return level.getChunkSource().getChunkNow(k.x(),k.z());}
    private ChunkObservationGate.State state(ChunkObservationGate.Key k,LevelChunk c){if(c==null)return ChunkObservationGate.State.ABSENT;var p=new BlockPos((k.x()<<4)+8,level.getMinY(),(k.z()<<4)+8);return level.isPositionEntityTicking(p)?ChunkObservationGate.State.ENTITY_TICKING:ChunkObservationGate.State.BLOCK_DATA;}
    /** At most 64 tracked chunks in this slice; no global chunk scan. Observe in later Post, not callback. */
    public void post(){owner();tick++;for(var item:watched.entrySet()){
        var k=item.getKey();var w=item.getValue();long serial=w.events.get().serial();var c=now(k);var actual=state(k,c);
        if(w.seen!=serial||w.chunk!=c||w.sampled!=actual){if(w.seen>=0&&serial!=w.seen)signals++;w.seen=serial;w.chunk=c;w.sampled=actual;w.notBefore=tick+1;w.ticket=null;gate.invalidate(k);}
    }
        for(var ticket:gate.take(MAX_WATCHED)){var w=watched.get(ticket.key());if(w==null)continue;if(tick<w.notBefore||w.events.get().serial()!=w.seen){gate.publish(ticket,ChunkObservationGate.State.UNKNOWN);continue;}if(gate.publish(ticket,w.sampled))w.ticket=ticket;}
    }
    public long lifecycleSignals(){owner();return signals;} public long writes(){owner();return writes;} public long refusals(){owner();return refusals;} public String lastRefusal(){owner();return lastRefusal;}
    public boolean actuallyAbsent(CellKey c){owner();return DIM.equals(c.dimension())&&now(key(c))==null&&!level.hasChunkAt(pos(c));}
    public ChunkObservationGate.Ticket currentTicket(CellKey c){owner();var w=watched.get(key(c));return w==null?null:w.ticket;}
    public boolean staleRejected(ChunkObservationGate.Ticket t){owner();return t!=null&&!gate.permits(t,false);}
    private boolean valid(Watch w,ChunkObservationGate.Key k){return w!=null&&w.ticket!=null&&w.events.get().serial()==w.seen&&gate.permits(w.ticket,false)&&w.chunk!=null&&now(k)==w.chunk&&state(k,w.chunk)==w.sampled;}
    /** Identical fingerprint vocabulary for a detached storage sample. Does not grant access. */
    static String fingerprint(BlockState block){return STATIC.entrySet().stream().filter(e->e.getValue().equals(block)).map(Map.Entry::getKey).findFirst().orElse("foreign:"+block);}
    @Override public Observation observe(CellKey c){owner();var k=key(c);var w=watched.get(k);long generation=gate.view(k).generation();if(!DIM.equals(c.dimension())||!valid(w,k))return new Observation(Availability.UNAVAILABLE,null,generation);
        String fingerprint=fingerprint(w.chunk.getBlockState(pos(c)));
        return new Observation(w.sampled==ChunkObservationGate.State.ENTITY_TICKING?Availability.ENTITY_TICKING:Availability.BLOCK_DATA,fingerprint,generation);
    }
    @Override public boolean roomExposureAllowed(Collection<CellKey> scope){owner();var barrier=RoomMaterializationBarrier.forLevel(level);return barrier==null||scope.stream().noneMatch(c->barrier.covers(pos(c)));}
    /** No-load BE inventory of the exact reviewed cells, including pending NBT positions.
     * Absence of a BE-capable block alone is not sufficient. Not a body/custody proof. */
    boolean noBlockEntities(Collection<CellKey> scope){
        owner();var positions=new HashMap<ChunkObservationGate.Key,Set<BlockPos>>();
        for(var c:scope){var k=key(c);var w=watched.get(k);if(!valid(w,k)||w.sampled!=ChunkObservationGate.State.ENTITY_TICKING)return false;
            var p=pos(c);if(w.chunk.getBlockState(p).hasBlockEntity()||positions.computeIfAbsent(k,ignored->Set.copyOf(w.chunk.getBlockEntitiesPos())).contains(p))return false;}
        return true;
    }
    private long preflightWaits;private final EnumMap<WriteReadiness,Long> readinessWaits=new EnumMap<>(WriteReadiness.class);private WriteReadiness lastReadiness=WriteReadiness.UNCHECKED;
    public long preflightWaits(){owner();return preflightWaits;}
    public long preflightWaits(WriteReadiness reason){owner();return readinessWaits.getOrDefault(reason,0L);}
    public WriteReadiness lastReadiness(){owner();return lastReadiness;}
    @Override public WriteReadiness preflight(MutationIntent intent,Observation expected){
        owner();var result=readiness(intent,expected);lastReadiness=result;if(result!=WriteReadiness.READY){preflightWaits=Math.addExact(preflightWaits,1);readinessWaits.merge(result,1L,Math::addExact);}return result;
    }
    /** One read-only policy, reused by advisory planning and actual compareWrite. No cached permit. */
    private WriteReadiness readiness(MutationIntent intent,Observation expected){
        var c=intent.cell();var p=pos(c);var k=key(c);var w=watched.get(k);
        if(!permission.test(intent))return WriteReadiness.WAIT_PERMISSION;
        if(!STATIC.containsKey(intent.before())||!STATIC.containsKey(intent.after()))return WriteReadiness.WAIT_UNSUPPORTED;
        if(!valid(w,k)||!expected.equals(observe(c))||!expected.fingerprint().equals(intent.before())||w.sampled!=ChunkObservationGate.State.ENTITY_TICKING)return WriteReadiness.WAIT_OBSERVATION;
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)if(level.getChunkSource().getChunkNow(k.x()+dx,k.z()+dz)==null)return WriteReadiness.WAIT_NEIGHBORS;
        if(!level.isInWorldBounds(p)||w.chunk.getBlockState(p).hasBlockEntity()||!w.chunk.getBlockState(p).equals(STATIC.get(intent.before())))return WriteReadiness.WAIT_CELL_STATE;
        var body=new AABB(p.getX(),p.getY(),p.getZ(),p.getX()+1,p.getY()+2,p.getZ()+1);
        if(!level.getEntitiesOfClass(LivingEntity.class,body,e->true).isEmpty())return WriteReadiness.WAIT_BODY;
        var barrier=RoomMaterializationBarrier.forLevel(level);
        if(barrier!=null&&barrier.covers(p)&&!level.getEntitiesOfClass(Entity.class,body,e->true).isEmpty())return WriteReadiness.WAIT_BODY;
        if(!valid(w,k)||!expected.equals(observe(c)))return WriteReadiness.WAIT_OBSERVATION;
        return barrier==null?WriteReadiness.READY:barrier.productReadiness(intent);
    }
    @Override public WriteResult compareWrite(MutationIntent intent,Observation expected){
        owner();var ready=readiness(intent,expected);if(ready!=WriteReadiness.READY)return refuse(ready.name());
        var p=pos(intent.cell());var barrier=RoomMaterializationBarrier.forLevel(level);
        // From here even a false/exception is ambiguous, never REFUSED_NO_WRITE.
        boolean changed=barrier==null?level.setBlock(p,STATIC.get(intent.after()),3):barrier.productWrite(intent,()->level.setBlock(p,STATIC.get(intent.after()),3));if(!changed)return WriteResult.UNKNOWN;writes++;return WriteResult.APPLIED;
    }
    private WriteResult refuse(String reason){lastRefusal=reason;refusals++;return WriteResult.REFUSED_NO_WRITE;}
}
