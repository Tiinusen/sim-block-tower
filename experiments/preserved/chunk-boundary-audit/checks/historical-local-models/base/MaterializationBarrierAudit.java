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
public final class MaterializationBarrierAudit {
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
 static int run(K3RoomProbe probe,ServerFoundationRuntime rt,K3OfficeFixture room,K3OperationalAuthorityBatch batch,K3MaterializationChallenges challenge,String scenario)throws Exception{
  var f=probe.getClass().getDeclaredField("steps");f.setAccessible(true);int count=0;
  for(var item:(List<?>)f.get(probe)){
   var label=item.getClass().getDeclaredMethod("label");label.setAccessible(true);String name=(String)label.invoke(item);var task=item.getClass().getDeclaredMethod("run");task.setAccessible(true);var fn=(BooleanSupplier)task.invoke(item);long limit=System.nanoTime()+20_000_000_000L;boolean injected=false;
   for(;;){batch.beforePost();rt.post();if(!rt.lane.metrics().inFlight()){
    if(!injected&&name.equals("native packet selection withheld before materialization")){
     checkAdmission(rt,room,batch);
     if(!scenario.equals("positive")){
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
    if(fn.getAsBoolean())break;
   }if(System.nanoTime()>limit)throw new AssertionError("timeout "+name);Thread.sleep(1);}count++;System.out.println("STEP_OK "+count+" "+name);
  }
  ok(scope(batch).state()==RoomMaterializationBarrier.State.RELEASED&&rt.port.writes()==2&&RoomMaterializationBarrier.forLevel(room.level).activeCells()==0,"final release");
  System.out.println("K3_MATERIALIZATION_CHANNELS_MODEL_PASS steps="+count+"; API_DOUBLES_ONLY");return count;
 }
 public static void main(String[] args)throws Exception{
  for(var scenario:List.of("positive","raw","packet")){
   var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-barrier-batch-");
   try{var ref=new K3OperationalAuthorityBatch[1];var rt=ServerFoundationRuntime.openBound(server,i->ref[0]!=null&&ref[0].permits(i),real->real);try{
    var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var b=new K3OfficeFixture(rt,server.level,3087,64,1033,200,K3FinalRoomBatch.INTERVAL);var probe=new K3RoomProbe(null,null);CombinedStorageBatchAudit.field(probe,"rt",rt);
    K3RoomProbe.Move mover=(x,y,z)->{for(var room:List.of(a,b))CombinedStorageBatchAudit.move(rt,server.level,room,room.origin.x()+(Math.abs(x-room.origin.x())<100?0:2000));};
    java.util.function.BiConsumer<String,String> log=(k,v)->System.out.println(scenario+"\t"+k+"\t"+v);
    try(var batch=new K3OperationalAuthorityBatch(rt,server.level,a,b,mover,log)){ref[0]=batch;var challenge=new K3MaterializationChallenges(b,new ServerPlayer(server.level),log);batch.enqueueReference(probe,challenge);run(probe,rt,b,batch,challenge,scenario);}
    ok(RoomMaterializationBarrier.forLevel(server.level)==null,"lifecycle cleanup");
   }finally{rt.stop();}if(scenario.equals("positive")&&args.length==1)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]));
   }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
  }
 }
}
