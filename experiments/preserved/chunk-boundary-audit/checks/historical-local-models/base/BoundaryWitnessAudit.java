package com.simblocktower.k3;

import com.simblocktower.neoforge.*;
import com.simblocktower.foundation.world.MutationIntent;
import com.simblocktower.foundation.core.Ids.OperationId;
import net.minecraft.core.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Actual candidate batch, reducers, barrier and handlers on API doubles. Explicit shaped
 * native stimuli below are NOT Minecraft physics, packet scheduling or real event wiring. */
public final class BoundaryWitnessAudit {
 static void ok(boolean b,String why){if(!b)throw new AssertionError(why);}
 static RoomMaterializationBarrier.Scope scope(K3OperationalAuthorityBatch b)throws Exception{var f=b.getClass().getDeclaredField("scope");f.setAccessible(true);return (RoomMaterializationBarrier.Scope)f.get(b);}
 static BlockPos at(K3OfficeFixture r,int x,int y,int z){return new BlockPos(r.origin.x()+x,r.origin.y()+y,r.origin.z()+z);}
 static void send(K3OfficeFixture room,K3MaterializationChallenges c,boolean denied){var seen=new HashSet<Long>();for(var cell:room.readback.expected().keySet()){
  int x=cell.x()>>4,z=cell.z()>>4;if(!seen.add(ServerLevel.key(x,z)))continue;var chunk=room.level.getChunkSource().getChunkNow(x,z);ok(chunk!=null,"send fixture present");ok(RoomMaterializationBarrier.withholdChunk(chunk)==denied,"packet admission");if(!denied){RoomMaterializationBarrier.sentChunk(chunk);c.sent(chunk);}}
  ok(seen.size()==2,"two guarded chunks");
 }
 static void physics(K3OfficeFixture r,boolean denied){var l=r.level;var sand=at(r,3,7,2);var landing=at(r,3,4,2);var water=at(r,2,2,-2);var waterTarget=at(r,2,2,-1);var piston=at(r,7,2,2);var stone=at(r,6,2,2);var target=at(r,5,2,2);
  var hook=new NativeMaterializationHooks();
  var f=new FallingBlockEntity(l,new AABB(landing.getX()+.01,landing.getY()+1.1,landing.getZ()+.01,landing.getX()+.99,landing.getY()+2,landing.getZ()+.99),new Vec3(0,-.8,0));var tick=new EntityTickEvent.Pre(f);hook.falling(tick);ok(tick.isCanceled()==denied,"fall admission");
  ok(NativeMaterializationHooks.deferFluidTick(l,water)==denied,"fluid admission");
  var p=new PistonEvent.Pre(l,piston,Direction.WEST,new PistonStructureResolver(List.of(stone),List.of(),Direction.WEST));hook.piston(p);ok(p.isCanceled()==denied,"whole piston admission");
  if(denied)ok(l.setBlock(sand,Blocks.AIR.defaultBlockState(),3),"model external falling source consumed");
  else{ok(l.setBlock(landing,Blocks.SAND.defaultBlockState(),3),"model landing");ok(l.setBlock(waterTarget,Blocks.WATER.defaultBlockState(),3),"model fluid spread");ok(l.setBlock(target,Blocks.STONE_BRICKS.defaultBlockState(),3),"model piston destination");ok(l.setBlock(stone,Blocks.AIR.defaultBlockState(),3),"model piston source");}
 }
 static void checkAdmission(ServerFoundationRuntime rt,K3OfficeFixture room,K3OperationalAuthorityBatch batch)throws Exception{
  var g=RoomMaterializationBarrier.forLevel(room.level);var s=scope(batch);ok(g.activeCells()==252&&s.current()&&!s.release(),"252 exact cells, cannot release pending");
  try{g.arm(room.readback);throw new AssertionError("overlap admitted");}catch(IllegalArgumentException|IllegalStateException expected){}
  var method=g.getClass().getDeclaredMethod("allowsProduct",MutationIntent.class);method.setAccessible(true);var section=room.layout.profile().section();for(var t:rt.root.builds.pending(section.id())){var r=rt.root.logicalBuilds.unmaterializedReceipt(t).orElseThrow();var i=new MutationIntent(t.work().operation(),section.tower(),t.spec().cell(),r.baselineRevision(),r.before(),t.spec().target());ok((Boolean)method.invoke(g,i),"original admitted");var forged=new MutationIntent(new OperationId(UUID.randomUUID()),i.tower(),i.cell(),i.expectedRevision(),i.before(),i.after());ok(!(Boolean)method.invoke(g,forged),"forged denied");}
  var outside=at(room,30,1,1);ok(!g.denies(outside,RoomMaterializationBarrier.Channel.PLAYER_BREAK)&&!g.near(outside,14),"outside action unaffected");
 }
 static MutationIntent intent(ServerFoundationRuntime rt,K3OfficeFixture room){var task=rt.root.builds.pending(room.layout.profile().section().id()).getFirst();var r=rt.root.logicalBuilds.unmaterializedReceipt(task).orElseThrow();return new MutationIntent(task.work().operation(),r.tower(),task.spec().cell(),r.baselineRevision(),r.before(),task.spec().target());}
 static boolean allows(ServerFoundationRuntime rt,K3OfficeFixture room,MutationIntent intent)throws Exception{var g=RoomMaterializationBarrier.forLevel(room.level);var m=g.getClass().getDeclaredMethod("allowsProduct",MutationIntent.class);m.setAccessible(true);return (Boolean)m.invoke(g,intent);}
 static net.minecraft.world.entity.Entity bodyAt(K3OfficeFixture room){var c=room.layout.corridor();var e=new net.minecraft.world.entity.Entity();e.box=new AABB(c.x()+.2,c.y(),c.z()+.2,c.x()+.8,c.y()+1.8,c.z()+.8);return e;}
 static void savedChange(K3OfficeFixture room,String scenario){
  var cell=room.layout.corridor();var p=new net.minecraft.world.level.ChunkPos(cell.x()>>4,cell.z()>>4);var tag=room.level.getChunkSource().chunkMap.answers.get(p).join().orElseThrow();var data=tag.decoded;
  if(scenario.equals("stored-digest")){var section=data.sectionData().stream().filter(x->x.y()==cell.y()>>4).findFirst().orElseThrow().chunkSection();section.putDecoded(cell.x()&15,cell.y()&15,cell.z()&15,Blocks.OBSIDIAN.defaultBlockState());}
  else if(scenario.equals("stored-be")||scenario.equals("stored-be-malformed")){var be=new net.minecraft.nbt.CompoundTag();be.putInt("x",cell.x());be.putInt("z",cell.z());if(!scenario.equals("stored-be-malformed"))be.putInt("y",cell.y());tag.decoded=new net.minecraft.world.level.chunk.storage.SerializableChunkData(p,data.chunkStatus(),data.sectionData(),List.of(be),List.of());}
  else if(scenario.equals("embedded-entity"))tag.decoded=new net.minecraft.world.level.chunk.storage.SerializableChunkData(p,data.chunkStatus(),data.sectionData(),List.of(),List.of(new net.minecraft.nbt.CompoundTag()));
  else if(scenario.equals("absent-aba")){room.rt.port.signal(room.level,p.x(),p.z(),true);room.rt.port.signal(room.level,p.x(),p.z(),false);}
 }
 static int run(K3RoomProbe probe,ServerFoundationRuntime rt,K3OfficeFixture room,K3OperationalAuthorityBatch batch,K3MaterializationChallenges challenge,String scenario)throws Exception{
  var f=probe.getClass().getDeclaredField("steps");f.setAccessible(true);int count=0;
  for(var item:(List<?>)f.get(probe)){
   var label=item.getClass().getDeclaredMethod("label");label.setAccessible(true);String name=(String)label.invoke(item);var task=item.getClass().getDeclaredMethod("run");task.setAccessible(true);var fn=(BooleanSupplier)task.invoke(item);long limit=System.nanoTime()+20_000_000_000L;boolean injected=false;
   for(;;){
    if(!injected&&scenario.equals("early-blocked")&&name.equals("fresh ordinary input after release")){
     ok(scope(batch).state()==RoomMaterializationBarrier.State.RELEASED,"real release before resumed fluid");
     ok(room.rt.root.roomInputs.lastFact(room.layout.profile().section().id()).isEmpty(),"no earlier B input");
     ok(room.level.setBlock(at(room,2,2,-1),Blocks.WATER.defaultBlockState(),3),"resumed fluid before first input");injected=true;
    }
    if(!injected&&scenario.equals("foreign-body")&&name.equals("prove stable body preflight then relocate only fixture items")){
     var c=at(room,5,1,2);var e=new net.minecraft.world.entity.item.ItemEntity(room.level,c.getX()+.5,c.getY()+.25,c.getZ()+.5,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS),0,0,0);room.level.addFreshEntity(e);injected=true;
    }
    batch.beforePost();rt.post();if(!rt.lane.metrics().inFlight()){
    if(scenario.equals("foreign-body")&&name.equals("prove stable body preflight then relocate only fixture items")){
      try{if(fn.getAsBoolean())throw new AssertionError("foreign body admitted");}catch(IllegalStateException expected){ok(expected.getMessage().contains("unowned body")&&rt.port.writes()==0&&scope(batch).current()&&scope(batch).lastBlockingBodies().size()==3,"foreign body preserved with no write");System.out.println("BOUNDARY_NEGATIVE_PASS foreign-body "+expected.getMessage());return count;}
      if(System.nanoTime()>limit)throw new AssertionError("foreign body timeout");Thread.sleep(1);continue;
    }
    if(!injected&&name.equals("capture unfinished physical baseline")&&(scenario.equals("loaded-body")||scenario.equals("loaded-be"))){
     var c=room.layout.corridor();var p=new BlockPos(c.x(),c.y(),c.z());if(scenario.equals("loaded-body"))room.level.bodies.add(bodyAt(room));else room.level.getChunkSource().getChunkNow(c.x()>>4,c.z()>>4).bePositions.add(p);
     try{fn.getAsBoolean();throw new AssertionError("unsafe initial baseline admitted");}catch(IllegalStateException expected){ok(expected.getMessage().contains("complete loaded baseline"),"initial rejection: "+expected);}
     ok(RoomMaterializationBarrier.forLevel(room.level).activeCells()==0&&rt.root.commissioning.operationalReceipt(room.layout.profile().section().id()).isEmpty()&&rt.port.writes()==0,"no guard leak or authority");
     System.out.println("BOUNDARY_NEGATIVE_PASS "+scenario);return count;
    }else if(!injected&&name.equals("begin original logical witness and native read")&&Set.of("stored-digest","stored-be","stored-be-malformed","embedded-entity","absent-aba").contains(scenario)){
     savedChange(room,scenario);injected=true;
    }else if(name.equals("native projection sample")&&Set.of("stored-digest","stored-be","stored-be-malformed","embedded-entity","absent-aba").contains(scenario)){
     try{if(fn.getAsBoolean())throw new AssertionError("unsafe detached proof admitted");}catch(IllegalStateException expected){ok(rt.root.commissioning.operationalReceipt(room.layout.profile().section().id()).isEmpty()&&rt.port.writes()==0,"no false commission or write");System.out.println("BOUNDARY_NEGATIVE_PASS "+scenario+" "+expected.getMessage());return count;}
     if(System.nanoTime()>limit)throw new AssertionError("timeout "+scenario);Thread.sleep(1);continue;
    }else if(!injected&&name.equals("actual B loaded")&&Set.of("positive","early-blocked","foreign-body").contains(scenario)){
     var original=intent(rt,room);ok(room.readback.expected().keySet().stream().anyMatch(rt.port::actuallyAbsent),"one room chunk must still be absent");
     ok(!allows(rt,room,original)&&scope(batch).current()&&!scope(batch).release(),"partial rejoin denied without method failure");
     CombinedStorageBatchAudit.move(rt,room.level,room,room.origin.x());injected=true;System.out.println("BOUNDARY_PARTIAL_REJOIN_PASS");
    }else if(!injected&&name.equals("native packet selection withheld before materialization")){
     checkAdmission(rt,room,batch);
     if(Set.of("positive","early-blocked","foreign-body").contains(scenario)){
      var original=intent(rt,room);var chunkKey=ServerLevel.key(original.cell().x()>>4,original.cell().z()>>4);
      room.level.dataOnly.add(chunkKey);rt.port.post();rt.port.post();ok(!allows(rt,room,original)&&scope(batch).current(),"BLOCK_DATA_ONLY wait without false release");room.level.dataOnly.remove(chunkKey);rt.port.post();rt.port.post();
      room.level.bodies.add(bodyAt(room));ok(!allows(rt,room,original)&&scope(batch).current(),"live body waits before write");room.level.bodies.clear();ok(allows(rt,room,original),"body leaves, original operation available");
      ok(!room.readback.current(room.readback.profile().section())&&room.readback.capturePhysical().status()==com.simblocktower.foundation.business.RoomVolumeReadback.Status.UNAVAILABLE,"exposure remains fenced");System.out.println("BOUNDARY_REJOIN_WAIT_PASS block-data-only; live body; exposure fence");
     }else if(Set.of("rejoin-be","rejoin-aba","abort-permit").contains(scenario)){
      var original=intent(rt,room);var c=room.layout.corridor();var p=new BlockPos(c.x(),c.y(),c.z());
      if(scenario.equals("rejoin-be")){room.level.getChunkSource().getChunkNow(c.x()>>4,c.z()>>4).bePositions.add(p);ok(!allows(rt,room,original)&&scope(batch).state()==RoomMaterializationBarrier.State.BREACHED,"rejoin BE denied");}
      if(scenario.equals("rejoin-aba")){rt.port.signal(room.level,c.x()>>4,c.z()>>4,false);rt.port.signal(room.level,c.x()>>4,c.z()>>4,true);rt.port.post();rt.port.post();ok(!allows(rt,room,original)&&scope(batch).state()==RoomMaterializationBarrier.State.BREACHED,"rejoin ABA denied");}
      if(scenario.equals("abort-permit")){scope(batch).close();var construction=batch.getClass().getDeclaredField("construction");construction.setAccessible(true);((K3FinalRoomBatch)construction.get(batch)).enableProjection();ok(rt.port.compareWrite(original,rt.port.observe(original.cell()))==com.simblocktower.foundation.world.WorldCellsPort.WriteResult.REFUSED_NO_WRITE,"historical receipt cannot write after abort");}
      ok(rt.port.writes()==0,"no physical writes");System.out.println("BOUNDARY_NEGATIVE_PASS "+scenario);return count;
     }else{
      var s=scope(batch);var target=at(room,-1,1,1);if(scenario.equals("raw")){ok(room.level.setBlock(target,Blocks.OBSIDIAN.defaultBlockState(),3),"foreign raw write preserved");ok(room.level.getBlockState(target).is(Blocks.OBSIDIAN),"foreign not erased");}
      else RoomMaterializationBarrier.sentChunk(room.level.getChunkSource().getChunkNow(target.getX()>>4,target.getZ()>>4));
      ok(s.state()==RoomMaterializationBarrier.State.BREACHED&&s.violation().isPresent()&&!s.current()&&!s.release()&&s.observedWrites()==0&&rt.port.writes()==0,"sticky method failure before release");
      try{batch.beforePost();throw new AssertionError("method continued after failure");}catch(IllegalStateException expected){ok(expected.getMessage().contains("materialization method failure"),"explicit method failure");}
      System.out.println("BARRIER_NEGATIVE_PASS "+scenario+" "+s.violation().orElseThrow());return count;
     }
     send(room,challenge,true);injected=true;
    }else if(!injected&&name.equals("natural falling fluid and piston reached guarded boundary")){physics(room,true);injected=true;}
    else if(!injected&&name.equals("native sends resume after physical release")){send(room,challenge,false);injected=true;}
    else if(!injected&&name.equals("deferred native sand fluid and piston have actual effects")){physics(room,false);injected=true;}
    if(fn.getAsBoolean()){
     if(name.equals("fresh ordinary input after release")&&scenario.equals("early-blocked")){
      ok(rt.root.roomInputs.lastFact(room.layout.profile().section().id()).orElseThrow().condition()==com.simblocktower.foundation.business.RoomInputBook.Condition.BLOCKED,"first committed actual B input is BLOCKED");System.out.println("EARLY_BLOCKED_INPUT_PASS");
     }break;
    }
   }if(System.nanoTime()>limit)throw new AssertionError("timeout "+name);Thread.sleep(1);}count++;System.out.println("STEP_OK "+count+" "+name);
  }
  ok(scope(batch).state()==RoomMaterializationBarrier.State.RELEASED&&rt.port.writes()==2&&RoomMaterializationBarrier.forLevel(room.level).activeCells()==0,"final release");
  System.out.println("K3_MATERIALIZATION_CHANNELS_MODEL_PASS steps="+count+"; API_DOUBLES_ONLY");return count;
 }
 public static void main(String[] args)throws Exception{
  for(var scenario:List.of("positive","early-blocked","foreign-body","raw","packet","loaded-body","loaded-be","stored-digest","stored-be","stored-be-malformed","embedded-entity","absent-aba","rejoin-be","rejoin-aba","abort-permit")){
   var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-barrier-batch-");
   try{var ref=new K3OperationalAuthorityBatch[1];var rt=ServerFoundationRuntime.openBound(server,i->ref[0]!=null&&ref[0].permits(i),real->real);try{
    var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var b=new K3OfficeFixture(rt,server.level,3087,64,1033,200,K3FinalRoomBatch.INTERVAL);var probe=new K3RoomProbe(null,null);CombinedStorageBatchAudit.field(probe,"rt",rt);
    K3RoomProbe.Move mover=(x,y,z)->{for(var room:List.of(a,b)){
     if(Set.of("positive","early-blocked","foreign-body").contains(scenario)&&room==b&&x==b.origin.x()-24){var c=b.readback.expected().keySet().iterator().next();var k=ServerLevel.key(c.x()>>4,c.z()>>4);if(server.level.absent.remove(k))rt.port.signal(server.level,c.x()>>4,c.z()>>4,true);}
     else CombinedStorageBatchAudit.move(rt,server.level,room,room.origin.x()+(Math.abs(x-room.origin.x())<100?0:2000));}};
    java.util.function.BiConsumer<String,String> log=(k,v)->System.out.println(scenario+"\t"+k+"\t"+v);
    try(var batch=new K3OperationalAuthorityBatch(rt,server.level,a,b,mover,log)){ref[0]=batch;var challenge=new K3MaterializationChallenges(b,new ServerPlayer(server.level),log);batch.enqueueReference(probe,challenge);run(probe,rt,b,batch,challenge,scenario);}
    ok(RoomMaterializationBarrier.forLevel(server.level)==null,"lifecycle cleanup");
   }finally{rt.stop();}
   if(scenario.equals("abort-permit")){
    // Distinct runtime and deserialized native marker; same durable journal and modeled world.
    var snapshot=server.level.getDataStorage().snapshot();server.level.getDataStorage().restore(snapshot);
    var reopened=ServerFoundationRuntime.openBound(server,i->true,real->real);try{
     var room=new K3OfficeFixture(reopened,server.level,3087,64,1033,200,K3FinalRoomBatch.INTERVAL);reopened.port.post();reopened.port.post();
     var original=intent(reopened,room);ok(room.ready()&&reopened.root.commissioning.operationalReceipt(room.layout.profile().section().id()).isPresent(),"durable operational receipt restored without guard");
     ok(RoomMaterializationBarrier.forLevel(server.level)==null&&reopened.port.compareWrite(original,reopened.port.observe(original.cell()))==com.simblocktower.foundation.world.WorldCellsPort.WriteResult.REFUSED_NO_WRITE&&reopened.port.writes()==0,"boot receipt does not authorize projection");
     System.out.println("BOUNDARY_REOPEN_FENCE_PASS");
    }finally{reopened.stop();}
   }
   if(scenario.equals("positive")&&args.length>=1)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]));
   if(scenario.equals("early-blocked")&&args.length>=2)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[1]));
   }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
  }
 }
}
