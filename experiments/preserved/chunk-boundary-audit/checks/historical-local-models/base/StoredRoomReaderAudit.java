package com.simblocktower.neoforge;

import com.simblocktower.foundation.*;
import com.simblocktower.foundation.business.RoomVolumeReadback;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.world.WorldCellsPort;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Tests actual reader and existing world port with explicitly simulated storage futures and
 * native-decoder output, NOT actual NBT, Minecraft persistence or G-U0. */
public final class StoredRoomReaderAudit {
 static int checks;
 static void ok(boolean v,String s){checks++;if(!v)throw new AssertionError(s);}
 static final class Fixture implements AutoCloseable {
  final ServerLevel level=new ServerLevel();final SimulationRoot root;final NeoForgeCellPort port;final RoomVolumeReadback profile;
  final StoredRoomReader reader;final OfficeProbeLayout layout;final Map<ChunkPos,List<CellKey>> cells=new LinkedHashMap<>();
  final BlockState lower=Blocks.OAK_DOOR.defaultBlockState().setValue("half","lower"),upper=lower.setValue("half","upper");
  final Path dir;
  Fixture()throws Exception{
   dir=Files.createTempDirectory("sbt-stored-reader-");root=new SimulationRoot(new FileJournal(dir.resolve("world.journal")));port=new NeoForgeCellPort(level,root.chunks,i->false);
   layout=OfficeProbeLayout.create(new TowerId(UUID.randomUUID()),UUID.randomUUID(),UUID.randomUUID(),new CellKey("minecraft:overworld",-1,-17,3),"foreign:"+lower,"foreign:"+upper);
   var p=layout.functionalDoor("foreign:"+lower.setValue("open",true),"foreign:"+upper.setValue("open",true));profile=new RoomVolumeReadback(p,root.builds,root.routes,root.world,port);
   for(var c:profile.expected().keySet())cells.computeIfAbsent(new ChunkPos(c.x()>>4,c.z()>>4),k->new ArrayList<>()).add(c);
   for(var k:cells.keySet())level.absent.add(ServerLevel.key(k.x(),k.z()));
   reader=new StoredRoomReader(level,port);resetAnswers();
  }
  BlockState block(String fp){return switch(fp){case "air"->Blocks.AIR.defaultBlockState();case "stone"->Blocks.STONE_BRICKS.defaultBlockState();case "iron"->Blocks.IRON_BLOCK.defaultBlockState();default->{if(fp.equals("foreign:"+lower))yield lower;if(fp.equals("foreign:"+upper))yield upper;throw new IllegalArgumentException(fp);}};}
  CompoundTag tag(ChunkPos pos){return tag(pos,Map.of());}
  CompoundTag tag(ChunkPos pos,Map<CellKey,BlockState> edits){var sections=new TreeMap<Integer,LevelChunkSection>();for(var c:cells.get(pos))sections.computeIfAbsent(c.y()>>4,i->new LevelChunkSection()).putDecoded(c.x()&15,c.y()&15,c.z()&15,edits.getOrDefault(c,block(profile.expected().get(c))));
   var t=NbtUtils.addCurrentDataVersion(new CompoundTag());t.decoded=new SerializableChunkData(pos,ChunkStatus.FULL,sections.entrySet().stream().map(e->new SerializableChunkData.SectionData(e.getKey(),e.getValue())).toList());return t;}
  void answer(ChunkPos pos,CompoundTag t){level.getChunkSource().chunkMap.answers.put(pos,CompletableFuture.completedFuture(Optional.of(t)));}
  void resetAnswers(){level.getChunkSource().chunkMap.requests.clear();for(var p:cells.keySet())answer(p,tag(p));}
  void absent(ChunkPos p,boolean absent){if(absent)level.absent.add(ServerLevel.key(p.x(),p.z()));else level.absent.remove(ServerLevel.key(p.x(),p.z()));port.signal(level,p.x(),p.z(),!absent);port.post();}
  void finish(StoredRoomReader.Status want){for(int n=0;n<12&&reader.status()==StoredRoomReader.Status.READING;n++)reader.poll();ok(reader.status()==want,"terminal "+want+" actual="+reader.status()+" "+reader.detail());if(want==StoredRoomReader.Status.COMPLETE)ok(port.watchMetrics().leases()==1&&port.watchMetrics().chunks()==2,"retain lifecycle watch until handoff");else{ok(reader.takeSample().isEmpty(),"no partial output");ok(port.watchMetrics().leases()==0&&port.watchMetrics().chunks()==0,"release all watch resources");}}
  void start(){ok(reader.begin(profile),"begin absent complete scope");}
  @Override public void close()throws Exception{reader.close();root.close();try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
 public static void main(String[] args)throws Exception{
  try(var f=new Fixture()){
   var first=f.cells.keySet().iterator().next();var second=f.cells.keySet().stream().filter(p->!p.equals(first)).findFirst().orElseThrow();
   ok(f.cells.size()==2&&f.profile.expected().size()==252,"two chunks, 252 declared cells including negative coords and y");
   long seq=f.root.sequence();var delayed=new CompletableFuture<Optional<CompoundTag>>();f.level.getChunkSource().chunkMap.answers.put(first,delayed);f.start();
   ok(f.reader.poll()==StoredRoomReader.Status.READING&&f.level.getChunkSource().chunkMap.requests.equals(List.of(first)),"one request on first poll");
   for(int i=0;i<20;i++)ok(f.reader.poll()==StoredRoomReader.Status.READING,"unfinished future never blocks or yields data");
   ok(!f.reader.begin(f.profile)&&f.level.getChunkSource().chunkMap.requests.size()==1&&f.reader.takeSample().isEmpty(),"no overlapping request");
   delayed.complete(Optional.of(f.tag(first)));f.finish(StoredRoomReader.Status.COMPLETE);
   ok(f.reader.busy()&&!f.reader.begin(f.profile),"cannot replace completed unread observation");
   var result=f.reader.takeSample().orElseThrow();ok(f.reader.status()==StoredRoomReader.Status.CONSUMED&&!f.reader.busy()&&f.reader.takeSample().isEmpty()&&f.port.watchMetrics().leases()==0&&f.port.watchMetrics().chunks()==0,"single-use handoff releases watches");ok(result.fingerprints().equals(f.profile.expected())&&result.structuralInspection().status()==RoomVolumeReadback.Status.MATCH&&result.profileIdentity().equals(f.profile.profileIdentity()),"same vocabulary, exact cells and reviewed profile");
   ok(f.level.getChunkSource().chunkMap.requests.size()==2&&f.root.sequence()==seq&&f.port.writes()==0&&!f.profile.current(f.profile.profile().section()),"two reads, no write, no new journal/qualification");
   ok(f.profile.expected().keySet().stream().allMatch(c->f.port.actuallyAbsent(c)&&f.port.observe(c).availability()==WorldCellsPort.Availability.UNAVAILABLE),"storage read never becomes live observation");
   f.resetAnswers();f.start();f.finish(StoredRoomReader.Status.COMPLETE);f.absent(first,false);f.absent(first,true);
   ok(f.reader.takeSample().isEmpty()&&f.reader.status()==StoredRoomReader.Status.INVALIDATED&&f.port.watchMetrics().leases()==0&&f.port.watchMetrics().chunks()==0,"load/unload ABA after IO before handoff invalidates complete sample");
   f.resetAnswers();f.start();f.finish(StoredRoomReader.Status.COMPLETE);f.port.signal(f.level,second.x(),second.z());
   ok(f.reader.takeSample().isEmpty()&&f.reader.status()==StoredRoomReader.Status.INVALIDATED&&f.port.watchMetrics().leases()==0,"untyped signal after IO before handoff invalidates sample");
   f.resetAnswers();f.absent(first,false);ok(!f.reader.begin(f.profile)&&f.reader.status()==StoredRoomReader.Status.REFUSED&&f.level.getChunkSource().chunkMap.requests.isEmpty(),"partial live scope refused before IO");f.absent(first,true);
   f.resetAnswers();var d=new CompletableFuture<Optional<CompoundTag>>();f.level.getChunkSource().chunkMap.answers.put(first,d);f.start();f.reader.poll();f.absent(first,false);f.absent(first,true);f.finish(StoredRoomReader.Status.INVALIDATED);
   ok(f.reader.busy()&&!f.reader.begin(f.profile),"load/unload ABA invalidates; outstanding slot retained");d.complete(Optional.of(f.tag(first)));ok(!f.reader.busy(),"slot reusable only after old IO settles");
   f.resetAnswers();f.start();f.reader.poll();f.reader.poll();f.absent(first,false);f.finish(StoredRoomReader.Status.INVALIDATED);f.absent(first,true);
   f.resetAnswers();f.level.getChunkSource().chunkMap.answers.put(second,CompletableFuture.completedFuture(Optional.empty()));f.start();f.finish(StoredRoomReader.Status.MISSING);
   f.resetAnswers();var old=f.tag(first);old.version--;f.answer(first,old);f.start();f.finish(StoredRoomReader.Status.REFUSED);
   f.resetAnswers();var bad=f.tag(first);bad.corrupt=true;f.answer(first,bad);f.start();f.finish(StoredRoomReader.Status.FAILED);
   f.resetAnswers();f.level.getChunkSource().chunkMap.answers.put(first,CompletableFuture.failedFuture(new IllegalStateException("simulated IO failure")));f.start();f.finish(StoredRoomReader.Status.FAILED);
   f.resetAnswers();var misplaced=f.tag(first);misplaced.decoded=new SerializableChunkData(second,ChunkStatus.FULL,misplaced.decoded.sectionData());f.answer(first,misplaced);f.start();f.finish(StoredRoomReader.Status.MISSING);
   f.resetAnswers();var incomplete=f.tag(first);incomplete.decoded=new SerializableChunkData(first,ChunkStatus.EMPTY,incomplete.decoded.sectionData());f.answer(first,incomplete);f.start();f.finish(StoredRoomReader.Status.MISSING);
   f.resetAnswers();var missingSection=f.tag(first);missingSection.decoded=new SerializableChunkData(first,ChunkStatus.FULL,List.of());f.answer(first,missingSection);f.start();f.finish(StoredRoomReader.Status.MISSING);
   f.resetAnswers();var duplicate=f.tag(first);var sections=new ArrayList<>(duplicate.decoded.sectionData());sections.add(sections.getFirst());duplicate.decoded=new SerializableChunkData(first,ChunkStatus.FULL,sections);f.answer(first,duplicate);f.start();f.finish(StoredRoomReader.Status.MISSING);
   f.resetAnswers();var corridor=f.layout.corridor();var chunk=new ChunkPos(corridor.x()>>4,corridor.z()>>4);f.answer(chunk,f.tag(chunk,Map.of(corridor,Blocks.OBSIDIAN.defaultBlockState())));f.start();f.finish(StoredRoomReader.Status.COMPLETE);
   var blocked=f.reader.takeSample().orElseThrow();ok(blocked.structuralInspection().status()==RoomVolumeReadback.Status.FINGERPRINT_CHANGED&&blocked.fingerprints().get(corridor).equals("obsidian"),"storage blocker retained, not turned into expected state");
   f.resetAnswers();var untyped=new CompletableFuture<Optional<CompoundTag>>();f.level.getChunkSource().chunkMap.answers.put(first,untyped);f.start();f.reader.poll();f.port.signal(f.level,first.x(),first.z());f.finish(StoredRoomReader.Status.INVALIDATED);untyped.complete(Optional.of(f.tag(first)));
   f.resetAnswers();var closePending=new CompletableFuture<Optional<CompoundTag>>();f.level.getChunkSource().chunkMap.answers.put(first,closePending);f.start();f.reader.poll();f.reader.close();ok(f.reader.status()==StoredRoomReader.Status.CLOSED&&f.reader.takeSample().isEmpty()&&f.port.watchMetrics().leases()==0&&f.port.watchMetrics().chunks()==0&&!f.reader.begin(f.profile),"close invalidates and releases with IO in flight");closePending.complete(Optional.of(f.tag(first)));
   ok(f.reader.poll()==StoredRoomReader.Status.CLOSED&&f.root.sequence()==seq&&f.port.writes()==0,"no late data, no authority or journal writes");
  }
  System.out.println("STORED_ROOM_READER_PASS checks="+checks+"; API doubles only; native decoder output simulated; NOT G-U0");
 }
}
