package com.simblocktower.k3;

import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.neoforge.NeoForgeCellPort;
import com.simblocktower.neoforge.RoomMaterializationBarrier;
import com.simblocktower.k3.mixin.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ChunkPos;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;

/** Diagnostic only. Probes the native entity-region owner without entity deserialization,
 * new storage handles, force-loading or synchronous waiting. Never authorizes a room or
 * asserts absence of bodies from a missing/empty record. A known persistent body outside
 * the reviewed room but in its chunk supplies a positive native storage witness. */
final class K3EntityRegionProbe {
    private final K3OfficeFixture room;private final ServerLevel level;private final BiConsumer<String,String> log;
    private final Map<ChunkPos,CellKey> chunks=new LinkedHashMap<>();
    private final Map<ChunkPos,NeoForgeCellPort.Lifecycle> marks=new LinkedHashMap<>();
    private final Map<ChunkPos,Records> results=new LinkedHashMap<>();
    private UUID marker;private ChunkPos markerChunk;private CompletableFuture<Optional<CompoundTag>> pending;
    private boolean started,complete;
    record Records(boolean missing,Set<UUID> identities) {Records{identities=Set.copyOf(identities);}}
    K3EntityRegionProbe(K3OfficeFixture room,BiConsumer<String,String> log){this.room=room;this.level=room.level;this.log=log;
        room.readback.expected().keySet().stream().sorted(Comparator.comparingInt(CellKey::x).thenComparingInt(CellKey::z)).forEach(c->chunks.putIfAbsent(new ChunkPos(c.x()>>4,c.z()>>4),c));
        require(chunks.size()==2,"expected two room chunks");}
    private static void require(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
    private ArmorStand stand(double x,double y,double z){var e=new ArmorStand(level,x,y,z);e.setNoGravity(true);require(level.addFreshEntity(e),"fixture body spawn refused");return e;}
    void enqueueLoaded(K3RoomProbe run,RoomMaterializationBarrier barrier){
        run.action("real body inside room refuses pre-unload barrier",()->{
            var c=room.layout.corridor();var body=stand(c.x()+.5,c.y(),c.z()+.5);
            try{boolean rejected=false;try(var unexpected=barrier.arm(room.readback)){throw new IllegalStateException("unsafe physical body admitted");}catch(IllegalStateException ex){require(ex.getMessage().contains("complete loaded baseline"),"unexpected arm failure: "+ex);rejected=true;}
                require(rejected&&barrier.activeCells()==0&&room.rt.port.writes()==0,"failed arm leaked scope or wrote blocks");log.accept("AUTH_BODY_REFUSAL","real loaded armor stand refused; no scope or writes");
            }finally{body.discard();}
        });
        run.action("create separate persistent entity-region witness",()->{
            double x=room.origin.x()+8.5,y=room.origin.y()+2,z=room.origin.z()+3.5;
            var p=new net.minecraft.core.BlockPos((int)Math.floor(x),(int)y,(int)Math.floor(z));
            markerChunk=new ChunkPos(p.getX()>>4,p.getZ()>>4);require(chunks.containsKey(markerChunk)&&!room.readback.expected().keySet().contains(new CellKey(K3OfficeFixture.DIM,p.getX(),p.getY(),p.getZ())),"entity witness not outside declared volume in same chunk");
            var body=stand(x,y,z);marker=body.getUUID();require(level.getEntity(marker)==body,"marker not visible in loaded entity owner");
            log.accept("AUTH_ENTITY_MARKER","uuid="+marker+"; chunk="+markerChunk.x()+","+markerChunk.z()+"; outside room, inside watched chunk");
        });
    }
    private boolean absent(){return room.absent()&&chunks.keySet().stream().noneMatch(p->level.areEntitiesLoaded(ChunkPos.pack(p.x(),p.z())))&&level.getEntity(marker)==null;}
    private boolean current(){return absent()&&marks.entrySet().stream().allMatch(e->room.rt.port.lifecycle(chunks.get(e.getKey())).filter(e.getValue()::equals).isPresent());}
    private CompletableFuture<Optional<CompoundTag>> read(ChunkPos pos){
        var manager=((ServerLevelEntityStorageAccessor)(Object)level).sbt$entityManager();
        var storage=((EntityManagerStorageAccessor)(Object)manager).sbt$permanentStorage();
        return ((EntityRegionStorageAccessor)(Object)storage).sbt$regionStorage().read(pos);
    }
    static Records decode(ChunkPos pos,Optional<CompoundTag> raw,int version){
        if(raw.isEmpty())return new Records(true,Set.of());
        var tag=raw.orElseThrow();require(NbtUtils.getDataVersion(tag,-1)==version,"entity storage DataVersion mismatch");
        var coords=tag.getIntArray("Position").orElseThrow();require(coords.length==2&&coords[0]==pos.x()&&coords[1]==pos.z(),"misplaced entity chunk");
        var list=tag.getList("Entities").orElseThrow();require(list.size()<=256,"entity probe record budget");var ids=new HashSet<UUID>();
        for(int i=0;i<list.size();i++){var entity=list.getCompound(i).orElseThrow();var u=entity.getIntArray("UUID").orElseThrow();require(u.length==4,"malformed entity UUID");
            var id=new UUID(((long)u[0]<<32)|(u[1]&0xffffffffL),((long)u[2]<<32)|(u[3]&0xffffffffL));require(ids.add(id),"duplicate root entity UUID");}
        return new Records(false,ids);
    }
    boolean poll(){
        if(complete)return true;
        if(!started){if(!absent())return false;chunks.forEach((p,c)->marks.put(p,room.rt.port.lifecycle(c).orElseThrow()));started=true;}
        require(current(),"entity storage observation lost absence/lifecycle");
        var pos=chunks.keySet().stream().filter(p->!results.containsKey(p)).findFirst().orElseThrow();
        if(pending==null){pending=Objects.requireNonNull(read(pos));return false;}if(!pending.isDone())return false;
        int version=NbtUtils.getDataVersion(NbtUtils.addCurrentDataVersion(new CompoundTag()),-1);require(version>=0,"unknown current DataVersion");
        var decoded=decode(pos,Objects.requireNonNull(pending.getNow(null)),version);pending=null;require(current(),"entity storage changed during native read");results.put(pos,decoded);
        if(results.size()!=chunks.size())return false;
        long occurrences=results.values().stream().filter(r->r.identities().contains(marker)).count();
        require(occurrences==1&&results.get(markerChunk).identities().contains(marker),"known persistent entity missing or duplicated in native entity-region read");
        complete=true;log.accept("AUTH_ENTITY_STORAGE","uuid="+marker+"; chunks=2; markerOccurrences=1; absent=true; no entity instantiation; other dependencies unknown");return true;
    }
    boolean rejoined(){var e=level.getEntity(marker);if(e==null)return false;require(complete&&e instanceof ArmorStand&&e.getUUID().equals(marker),"entity identity changed after rejoin");log.accept("AUTH_ENTITY_REJOIN","uuid="+marker+"; same persistent entity identity; not NPC authority");return true;}
}
