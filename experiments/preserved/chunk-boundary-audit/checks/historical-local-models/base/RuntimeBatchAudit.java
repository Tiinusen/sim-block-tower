package com.simblocktower.k3;
import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.neoforge.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Runs the exact new batch's real ordinary driver/producer and observer against API doubles.
 * Actual lifecycle/timing/physical block behavior of Minecraft are explicitly NOT tested. */
public final class RuntimeBatchAudit {
 static int checks;
 static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static void field(Object o,String name,Object v)throws Exception{var f=o.getClass().getDeclaredField(name);f.setAccessible(true);f.set(o,v);}
 static List<?> steps(K3RoomProbe p)throws Exception{var f=p.getClass().getDeclaredField("steps");f.setAccessible(true);return (List<?>)f.get(p);}
 static int run(K3RoomProbe p,ServerFoundationRuntime rt,K3RuntimeInputBatch batch,int start)throws Exception{
  var all=steps(p);int count=start;
  for(var item:all.subList(start,all.size())){var label=item.getClass().getDeclaredMethod("label");label.setAccessible(true);var task=item.getClass().getDeclaredMethod("run");task.setAccessible(true);var fn=(BooleanSupplier)task.invoke(item);long limit=System.nanoTime()+15_000_000_000L;
   for(;;){if(batch!=null)batch.beforePost();rt.post();if(!rt.lane.metrics().inFlight()&&fn.getAsBoolean())break;if(System.nanoTime()>limit)throw new AssertionError("timeout "+label.invoke(item)+"; "+rt.lastDriverResult());Thread.sleep(1);}count++;System.out.println("STEP_OK "+count+" "+label.invoke(item));}return count;
 }
 static Set<Long> keys(K3OfficeFixture f){var keys=new HashSet<Long>();for(var c:f.readback.expected().keySet())keys.add(ServerLevel.key(c.x()>>4,c.z()>>4));return keys;}
 static void move(ServerFoundationRuntime rt,ServerLevel level,K3RuntimeInputBatch batch,K3OfficeFixture a,K3OfficeFixture b,int x){
  var leave=x<a.origin.x()+1000?keys(b):keys(a);var enter=x<a.origin.x()+1000?keys(a):keys(b);
  for(long k:leave)if(level.absent.add(k)){rt.port.signal(level,(int)(k>>32),(int)k);batch.signal(level,(int)(k>>32),(int)k,false);}
  for(long k:enter)if(level.absent.remove(k)){rt.port.signal(level,(int)(k>>32),(int)k);batch.signal(level,(int)(k>>32),(int)k,true);}
 }
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-runtime-input-");var evidence=new ArrayList<String>();
  try{var rt=new ServerFoundationRuntime(server,i->false,real->real);try{
   var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100,K3RuntimeInputBatch.INTERVAL);var b=new K3OfficeFixture(rt,server.level,3087,64,1033,200,K3RuntimeInputBatch.INTERVAL);
   var probe=new K3RoomProbe(null,null);field(probe,"rt",rt);a.enqueue(probe,true);b.enqueue(probe,false);int setup=run(probe,rt,null,0);
   K3RuntimeInputBatch[] ref=new K3RuntimeInputBatch[1];var batch=new K3RuntimeInputBatch(rt,server.level,a,b,(x,y,z)->move(rt,server.level,ref[0],a,b,x),(k,v)->{evidence.add(k+"\t"+v);System.out.println(k+"\t"+v);});ref[0]=batch;
   batch.enqueue(probe);int steps=run(probe,rt,batch,setup);ok(steps>setup,"new complete runtime sequence");ok(evidence.stream().filter(s->s.startsWith("RUNTIME_PERIOD\t")).count()==6,"six new period markers");ok(rt.root.cash.source(a.key()).orElseThrow().earned()==3000&&rt.root.cash.source(b.key()).orElseThrow().earned()==5000,"exact totals");ok(rt.root.cash.pending(new PendingKey(a.key(),4)).isPresent(),"one unknown");ok(rt.port.writes()==0,"no product writes");batch.close();
  }finally{rt.stop();}
  if(args.length==1)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]));
  System.out.println("RUNTIME_BATCH_PASS checks="+checks+"; API_DOUBLES_ONLY; no physical acceptance");
  }finally{try(var files=Files.walk(server.path)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}
 }
}
