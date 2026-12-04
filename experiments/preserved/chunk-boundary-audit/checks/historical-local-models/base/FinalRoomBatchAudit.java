package com.simblocktower.k3;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.neoforge.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Exact K3r5 candidate on API doubles; real core, adapter, journal, no physical proof. */
public final class FinalRoomBatchAudit {
 static void field(Object o,String name,Object v)throws Exception{var f=o.getClass().getDeclaredField(name);f.setAccessible(true);f.set(o,v);}
 static Set<Long> keys(K3OfficeFixture f){var keys=new HashSet<Long>();for(var c:f.readback.expected().keySet())keys.add(ServerLevel.key(c.x()>>4,c.z()>>4));return keys;}
 static void move(ServerFoundationRuntime rt,ServerLevel level,K3OfficeFixture a,K3OfficeFixture b,int x){
  var leave=x<a.origin.x()+1000?keys(b):keys(a);var enter=x<a.origin.x()+1000?keys(a):keys(b);
  for(long k:leave)if(level.absent.add(k))rt.port.signal(level,(int)(k>>32),(int)k,false);
  for(long k:enter)if(level.absent.remove(k))rt.port.signal(level,(int)(k>>32),(int)k,true);
 }
 static int run(K3RoomProbe probe,ServerFoundationRuntime rt,Runnable before)throws Exception{
  var f=probe.getClass().getDeclaredField("steps");f.setAccessible(true);int count=0;
  for(var item:(List<?>)f.get(probe)){var label=item.getClass().getDeclaredMethod("label");label.setAccessible(true);var task=item.getClass().getDeclaredMethod("run");task.setAccessible(true);var fn=(BooleanSupplier)task.invoke(item);long limit=System.nanoTime()+20_000_000_000L;
   for(;;){before.run();rt.post();if(!rt.lane.metrics().inFlight()&&fn.getAsBoolean())break;if(System.nanoTime()>limit)throw new AssertionError("timeout "+label.invoke(item)+"; "+rt.lastDriverResult());Thread.sleep(1);}count++;System.out.println("STEP_OK "+count+" "+label.invoke(item));}return count;
 }
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-final-room-");var evidence=new ArrayList<String>();
  try{var ref=new K3FinalRoomBatch[1];var rt=new ServerFoundationRuntime(server,i->ref[0]!=null&&ref[0].permits(i),real->real);try{
   var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var b=new K3OfficeFixture(rt,server.level,3087,64,1033,200,K3FinalRoomBatch.INTERVAL);
   var probe=new K3RoomProbe(null,null);field(probe,"rt",rt);
   var batch=new K3FinalRoomBatch(rt,server.level,a,b,(x,y,z)->move(rt,server.level,a,b,x),(k,v)->{evidence.add(k+"\t"+v);System.out.println(k+"\t"+v);});ref[0]=batch;batch.enqueue(probe);
   int count=run(probe,rt,batch::beforePost);
   if(evidence.stream().filter(s->s.startsWith("FINAL_PERIOD\t")).count()!=3||rt.port.writes()!=2||rt.root.cash.source(a.key()).orElseThrow().earned()!=1000||rt.root.cash.source(b.key()).orElseThrow().earned()!=3000||!a.absent())throw new AssertionError("final totals");
   System.out.println("FINAL_ROOM_BATCH_PASS steps="+count+"; API_DOUBLES_ONLY; no physical acceptance");
  }finally{rt.stop();}
  if(args.length==2)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]));
  // Fresh runtime/journal on same simulated world; this does NOT emulate physical save/restart.
  var resumed=new ServerFoundationRuntime(server,i->false,real->real);try{
   var a=new K3OfficeFixture(resumed,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var b=new K3OfficeFixture(resumed,server.level,3087,64,1033,200,K3FinalRoomBatch.INTERVAL);
   var probe=new K3RoomProbe(null,null);field(probe,"rt",resumed);
   var batch=new K3RestartRoomBatch(resumed,server.level,a,b,(x,y,z)->move(resumed,server.level,a,b,x),(k,v)->{evidence.add(k+"\t"+v);System.out.println(k+"\t"+v);});batch.enqueue(probe);
   int count=run(probe,resumed,batch::beforePost);
   if(evidence.stream().filter(s->s.startsWith("RESTART_PERIOD\t")).count()!=2||resumed.port.writes()!=0||resumed.root.cash.source(a.key()).orElseThrow().earned()!=2000||resumed.root.cash.source(b.key()).orElseThrow().earned()!=5000||!resumed.root.cash.pending(new PendingKey(a.key(),3)).isPresent())throw new AssertionError("restart totals");
   System.out.println("RESTART_ROOM_BATCH_PASS steps="+count+"; API_DOUBLES_ONLY; physical save/restart NOT_RUN");
  }finally{resumed.stop();}
  if(args.length==2)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[1]));
  }finally{try(var files=Files.walk(server.path)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}
 }
}
