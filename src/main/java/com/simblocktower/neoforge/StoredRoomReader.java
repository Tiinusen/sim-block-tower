package com.simblocktower.neoforge;

import com.simblocktower.foundation.business.RoomVolumeReadback;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.world.WorldCellsPort;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Candidate native-storage acquisition, NOT an operational certificate. One request at a time;
 * native storage may return a pending save, not necessarily fsynced data. No chunk loads, writes,
 * tickets or synchronous IO waits. Decode at most one chunk per owner poll; real decode cost,
 * native codec failure semantics and the saved-generation/exposure contract remain unverified. */
public final class StoredRoomReader implements AutoCloseable {
    public enum Status { IDLE, READING, COMPLETE, CONSUMED, INVALIDATED, MISSING, REFUSED, FAILED, CLOSED }
    public static final class Sample {
        private final String profileIdentity;private final Map<CellKey,String> fingerprints;private final RoomVolumeReadback.DetachedInspection structuralInspection;
        private final NeoForgeCellPort.AbsenceWitness witness;
        private final Set<CellKey> blockEntities;private final boolean embeddedEntities;
        private Sample(String identity,Map<CellKey,String> fingerprints,RoomVolumeReadback.DetachedInspection inspection,NeoForgeCellPort.AbsenceWitness witness,Set<CellKey> blockEntities,boolean embeddedEntities){this.profileIdentity=identity;this.fingerprints=Map.copyOf(fingerprints);this.structuralInspection=inspection;this.witness=witness;this.blockEntities=Set.copyOf(blockEntities);this.embeddedEntities=embeddedEntities;}
        public String profileIdentity(){return profileIdentity;}public Map<CellKey,String> fingerprints(){return fingerprints;}public RoomVolumeReadback.DetachedInspection structuralInspection(){return structuralInspection;}
        /** Only while another scope retained the exact same Watch objects through handoff. */
        public boolean current(NeoForgeCellPort port){return witness.current(port);}
        public Set<CellKey> blockEntities(){return blockEntities;}
        /** Embedded chunk records only; modern entity-region storage is a separate dependency. */
        public boolean embeddedEntities(){return embeddedEntities;}
    }
    /** Exact scoped block digest, with length-delimited fingerprints (not a region-file hash).
     * Used only to bind a fresh restart read to the last sealed scope, not as a world model. */
    static String fingerprintDigest(Map<CellKey,String> fingerprints){
        try{var hash=MessageDigest.getInstance("SHA-256");var order=Comparator.comparing(CellKey::dimension).thenComparingInt(CellKey::x).thenComparingInt(CellKey::y).thenComparingInt(CellKey::z);
            for(var c:fingerprints.keySet().stream().sorted(order).toList()){put(hash,c.dimension());put(hash,Integer.toString(c.x()));put(hash,Integer.toString(c.y()));put(hash,Integer.toString(c.z()));put(hash,fingerprints.get(c));}return HexFormat.of().formatHex(hash.digest());
        }catch(NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}
    }
    private static void put(MessageDigest digest,String value){var bytes=value.getBytes(StandardCharsets.UTF_8);int n=bytes.length;digest.update(new byte[]{(byte)(n>>>24),(byte)(n>>>16),(byte)(n>>>8),(byte)n});digest.update(bytes);}
    /** Lifecycle-only read of a fully live scope; same actual port and matching double read. */
    static Optional<Map<CellKey,String>> loadedFingerprints(NeoForgeCellPort port,RoomVolumeReadback profile){
        var observed=new LinkedHashMap<CellKey,WorldCellsPort.Observation>();for(var c:profile.expected().keySet()){
            var o=port.observe(c);if(o.availability()!=WorldCellsPort.Availability.ENTITY_TICKING)return Optional.empty();observed.put(c,o);}
        if(!observed.entrySet().stream().allMatch(e->e.getValue().equals(port.observe(e.getKey()))))return Optional.empty();
        var result=new HashMap<CellKey,String>();observed.forEach((c,o)->result.put(c,o.fingerprint()));return Optional.of(Map.copyOf(result));
    }
    private record Region(ChunkPos pos,List<CellKey> cells) {}
    private final ServerLevel level;
    private final NeoForgeCellPort port;
    private final int dataVersion;
    private final Thread owner=Thread.currentThread();
    private final Map<CellKey,String> collected=new HashMap<>();
    private final Set<CellKey> blockEntities=new HashSet<>();private boolean embeddedEntities;
    private List<Region> regions=List.of();
    private RoomVolumeReadback profile;
    private NeoForgeCellPort.WatchLease lease;private NeoForgeCellPort.AbsenceWitness witness;
    private CompletableFuture<Optional<CompoundTag>> pending;
    private int index;
    private Status status=Status.IDLE;
    private Sample sample;
    private String detail="";
    public StoredRoomReader(ServerLevel level,NeoForgeCellPort port){
        this.level=Objects.requireNonNull(level);this.port=Objects.requireNonNull(port);
        if(!port.boundTo(level))throw new IllegalArgumentException("storage world mismatch");
        dataVersion=NbtUtils.getDataVersion(NbtUtils.addCurrentDataVersion(new CompoundTag()),-1);
        if(dataVersion<0)throw new IllegalStateException("unknown native data version");
    }
    private void owner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("server owner only");}
    public Status status(){owner();return status;}
    public String detail(){owner();return detail;}
    /** Single-use handoff. The scope lease survives decode completion until the owner
     * consumes or closes the request. Recheck presence and lifecycle at handoff, so an
     * ABA between IO completion and the committed consumer cannot be missed. The returned
     * value is still detached evidence, not saved-generation/interval authority. */
    public Optional<Sample> takeSample(){
        owner();if(status!=Status.COMPLETE)return Optional.empty();
        try{
            if(!unchanged()){finish(Status.INVALIDATED,"lifecycle/presence changed before handoff");return Optional.empty();}
            var value=Objects.requireNonNull(sample);finish(Status.CONSUMED,"detached storage sample handed off");return Optional.of(value);
        }catch(RuntimeException ex){finish(Status.FAILED,ex.toString());return Optional.empty();}
    }
    public boolean busy(){owner();return status==Status.READING||status==Status.COMPLETE||pending!=null&&!pending.isDone();}
    /** Requires whole reviewed scope absent, with the existing lifecycle watch retained. No
     * partial output on missing or stale input. A refused/in-flight request does not replace one. */
    public boolean begin(RoomVolumeReadback next){
        owner();Objects.requireNonNull(next);if(status==Status.CLOSED||busy())return false;
        if(!next.boundToWorld(port))throw new IllegalArgumentException("profile world mismatch");
        pending=null;profile=next;sample=null;collected.clear();blockEntities.clear();embeddedEntities=false;index=0;detail="";regions=List.of();
        try{
            lease=port.retainAll(next.expected().keySet());
            regions=regions(next.expected().keySet());witness=port.witnessAbsent(next.expected().keySet());
            if(!unchanged()){finish(Status.REFUSED,"whole scope must be absent");return false;}
            status=Status.READING;return true;
        }catch(RuntimeException ex){finish(Status.REFUSED,ex.toString());return false;}
    }
    private List<Region> regions(Collection<CellKey> cells){
        var grouped=new LinkedHashMap<ChunkPos,List<CellKey>>();
        for(var c:cells)grouped.computeIfAbsent(new ChunkPos(c.x()>>4,c.z()>>4),p->new ArrayList<>()).add(c);
        var result=new ArrayList<Region>();
        grouped.forEach((p,cs)->result.add(new Region(p,List.copyOf(cs))));
        return List.copyOf(result);
    }
    private boolean unchanged(){
        return witness!=null&&witness.current(port);
    }
    /** Called by the owner from a safe Post. Do not join/wait for a future, including after
     * invalidation. Retain the single in-flight slot until native IO actually completes. */
    public Status poll(){
        owner();if(status!=Status.READING)return status;
        try{
            if(!unchanged())return finish(Status.INVALIDATED,"lifecycle/presence changed");
            var region=regions.get(index);
            if(pending==null){pending=Objects.requireNonNull(level.getChunkSource().chunkMap.read(region.pos()));return status;}
            if(!pending.isDone())return status;
            var raw=pending.getNow(null);pending=null;
            if(raw==null||raw.isEmpty())return finish(Status.MISSING,"no stored chunk "+region.pos());
            var tag=raw.orElseThrow();
            if(NbtUtils.getDataVersion(tag,-1)!=dataVersion)return finish(Status.REFUSED,"stored data version mismatch");
            var data=SerializableChunkData.parse(level,level.palettedContainerFactory(),tag);
            if(!collect(region,data))return finish(Status.MISSING,"incomplete/misplaced chunk data "+region.pos());
            if(!unchanged())return finish(Status.INVALIDATED,"lifecycle/presence changed during read");
            if(++index<regions.size())return status;
            sample=new Sample(profile.profileIdentity(),collected,profile.inspectFingerprints(collected),witness,blockEntities,embeddedEntities);
            collected.clear();profile=null;status=Status.COMPLETE;detail="awaiting single-use detached sample handoff";return status;
        }catch(RuntimeException ex){return finish(Status.FAILED,ex.toString());}
    }
    private boolean collect(Region region,SerializableChunkData data){
        if(data==null||!region.pos().equals(data.chunkPos())||data.chunkStatus()!=ChunkStatus.FULL)return false;
        var sections=new HashMap<Integer,LevelChunkSection>();var sectionIds=new HashSet<Integer>();
        for(var section:data.sectionData()){
            if(!sectionIds.add(section.y()))return false;
            if(section.chunkSection()!=null)sections.put(section.y(),section.chunkSection());
        }
        // Preserve the existing block sample semantics, but carry explicit BE observations
        // for the structural rejoin witness. Malformed coordinates are unknown, not absence.
        var scope=Set.copyOf(region.cells());var seenBE=new HashSet<CellKey>();
        for(var tag:data.blockEntities()){
            var x=tag.getInt("x").orElseThrow();var y=tag.getInt("y").orElseThrow();var z=tag.getInt("z").orElseThrow();
            if((x>>4)!=region.pos().x()||(z>>4)!=region.pos().z())return false;
            var c=new CellKey(region.cells().getFirst().dimension(),x,y,z);if(!seenBE.add(c))return false;if(scope.contains(c))blockEntities.add(c);
        }
        embeddedEntities|=!data.entities().isEmpty();
        for(var cell:region.cells()){
            var section=sections.get(cell.y()>>4);if(section==null)return false;
            var state=section.getBlockState(cell.x()&15,cell.y()&15,cell.z()&15);collected.put(cell,NeoForgeCellPort.fingerprint(state));if(state.hasBlockEntity())blockEntities.add(cell);
        }
        return true;
    }
    private Status finish(Status next,String reason){
        status=next;detail=reason;sample=null;
        collected.clear();blockEntities.clear();embeddedEntities=false;regions=List.of();profile=null;witness=null;
        if(lease!=null){lease.close();lease=null;}
        return status;
    }
    @Override public void close(){owner();finish(Status.CLOSED,"closed");}
}
