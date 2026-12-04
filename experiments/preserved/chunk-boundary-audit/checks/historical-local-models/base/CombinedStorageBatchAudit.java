package com.simblocktower.k3;

import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.neoforge.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;

/** Exact K3r6 batch on simulated storage-decoder output. NOT a physical save/restart test. */
public final class CombinedStorageBatchAudit {
 static void field(Object o,String name,Object v)throws Exception{var f=o.getClass().getDeclaredField(name);f.setAccessible(true);f.set(o,v);}
 static void move(ServerFoundationRuntime rt,ServerLevel level,K3OfficeFixture a,int x){
  boolean home=x<a.origin.x()+1000;var chunks=new HashMap<ChunkPos,List<CellKey>>();for(var c:a.readback.expected().keySet())chunks.computeIfAbsent(new ChunkPos(c.x()>>4,c.z()>>4),p->new ArrayList<>()).add(c);
  for(var entry:chunks.entrySet()){
   var p=entry.getKey();long key=ServerLevel.key(p.x(),p.z());
   if(home){if(level.absent.remove(key))rt.port.signal(level,p.x(),p.z(),true);continue;}
   if(level.absent.add(key)){
    // Explicit simulated saved decoder result. No native NBT serialization, IO or chunk store.
    var sections=new TreeMap<Integer,LevelChunkSection>();for(var c:entry.getValue())sections.computeIfAbsent(c.y()>>4,i->new LevelChunkSection()).putDecoded(c.x()&15,c.y()&15,c.z()&15,level.getBlockState(new BlockPos(c.x(),c.y(),c.z())));
    var tag=NbtUtils.addCurrentDataVersion(new CompoundTag());tag.decoded=new SerializableChunkData(p,ChunkStatus.FULL,sections.entrySet().stream().map(e->new SerializableChunkData.SectionData(e.getKey(),e.getValue())).toList());
    level.getChunkSource().chunkMap.answers.put(p,CompletableFuture.completedFuture(Optional.of(tag)));rt.port.signal(level,p.x(),p.z(),false);
   }
  }
 }
 static int run(K3RoomProbe probe,ServerFoundationRuntime rt)throws Exception{
  var f=probe.getClass().getDeclaredField("steps");f.setAccessible(true);int count=0;
  for(var item:(List<?>)f.get(probe)){
   var label=item.getClass().getDeclaredMethod("label");label.setAccessible(true);var task=item.getClass().getDeclaredMethod("run");task.setAccessible(true);var fn=(BooleanSupplier)task.invoke(item);long limit=System.nanoTime()+20_000_000_000L;
   for(;;){rt.post();if(!rt.lane.metrics().inFlight()&&fn.getAsBoolean())break;if(System.nanoTime()>limit)throw new AssertionError("timeout "+label.invoke(item));Thread.sleep(1);}count++;System.out.println("STEP_OK "+count+" "+label.invoke(item));
  }return count;
 }
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-stored-room-batch-");
  try{
   for(int phase=1;phase<=2;phase++){
    final int phaseNumber=phase;var rt=new ServerFoundationRuntime(server,i->false,real->real);try{
     var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var b=new K3OfficeFixture(rt,server.level,1103,64,1033,200,K3FinalRoomBatch.INTERVAL);var probe=new K3RoomProbe(null,null);field(probe,"rt",rt);
     K3RoomProbe.Move mover=(x,y,z)->{move(rt,server.level,a,x);move(rt,server.level,b,x);};
     java.util.function.BiConsumer<String,String> logger=(k,v)->System.out.println("P"+phaseNumber+"\t"+k+"\t"+v);
     try(var batch=new K3StoredRoomBatch(rt,server.level,a,3087,mover,logger);var projection=new K3StoredProjectionBatch(rt,server.level,b,a,3087,mover,logger)){
      if(phase==1){batch.enqueue(probe,false);projection.enqueueReference(probe,server.level);}else{batch.enqueueRestartRead(probe,2);projection.enqueueRestartRead(probe);batch.enqueueRestartVisit(probe);projection.enqueueRestartVisit(probe);}int count=run(probe,rt);if(rt.port.writes()!=0||rt.root.roomInputs.retainedFacts()!=0||rt.root.roomInputs.boundProfiles().size()!=1||rt.root.logicalBuilds.activeCount()!=2)throw new AssertionError("no authority expected");
      System.out.println("K3_COMBINED_STORAGE_BATCH_PASS phase="+phase+" steps="+count+"; API_DOUBLES_ONLY");
     }
    }finally{rt.stop();}
    if(args.length==2)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[phase-1]));
   }
  }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
