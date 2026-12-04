package com.simblocktower.k3;
import com.simblocktower.neoforge.ServerFoundationRuntime;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.journal.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;
/** Actual scenario command sequence, using explicitly synthetic physical/lifecycle/mutation API doubles. */
public final class ActualInputFixtureAudit {
 static void field(Object o,String name,Object v)throws Exception{var f=o.getClass().getDeclaredField(name);f.setAccessible(true);f.set(o,v);}
 static Object field(Object o,String name)throws Exception{var f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}
 static void require(boolean b,String why){if(!b)throw new AssertionError(why);}
 static Set<Long> chunkKeys(K3OfficeFixture f){var keys=new HashSet<Long>();for(var c:f.readback.expected().keySet())keys.add(ServerLevel.key(c.x()>>4,c.z()>>4));for(var spec:f.receptionSection.specs())keys.add(ServerLevel.key(spec.cell().x()>>4,spec.cell().z()>>4));for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)keys.add(ServerLevel.key((f.origin.x()+10+dx)>>4,(f.origin.z()+7+dz)>>4));return keys;}
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-k3-actual-");var inputs=new ObservedRentInputs[1];var material=new K3MaterializationBatch[1];var rt=new ServerFoundationRuntime(server,i->material[0]!=null&&material[0].permits(i),real->inputs[0]=new ObservedRentInputs(real));
  try{
   var probe=new K3RoomProbe(null,null);field(probe,"rt",rt);
   var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100);var b=new K3OfficeFixture(rt,server.level,3087,64,1033,200);
   var ac=chunkKeys(a);var bc=chunkKeys(b);var holder=new K3ActualInputBatch[1];
   K3ActualInputBatch.Move move=(x,y,z)->{
    var target=x<2000?ac:bc;var other=x<2000?bc:ac;
    for(long k:target)if(server.level.absent.remove(k)){rt.port.signal(server.level,(int)(k>>32),(int)k);if(holder[0]!=null)holder[0].signal(server.level,(int)(k>>32),(int)k,true);}
    for(long k:other)if(server.level.absent.add(k)){rt.port.signal(server.level,(int)(k>>32),(int)k);if(holder[0]!=null)holder[0].signal(server.level,(int)(k>>32),(int)k,false);}
   };
   probe.action("fixture move A",()->move.to(1034,64,1030));a.enqueue(probe,true);probe.action("fixture move B",()->move.to(3082,64,1030));b.enqueue(probe,false);
   var rows=new ArrayList<String>();var batch=new K3ActualInputBatch(rt,server.level,inputs[0],a,b,(type,detail)->{if(!type.equals("ACTUAL_CONTINUITY"))rows.add(type+"\t"+detail);},move);holder[0]=batch;batch.enqueue(probe);probe.action("close rent observation",()->{batch.close();holder[0]=null;});material[0]=new K3MaterializationBatch(rt,server.level,a,b,move,(type,detail)->rows.add(type+"\t"+detail));material[0].enqueue(probe);
   var steps=(List<?>)field(probe,"steps");int n=0;
   for(var item:steps){var label=item.getClass().getDeclaredMethod("label");label.setAccessible(true);var task=item.getClass().getDeclaredMethod("run");task.setAccessible(true);var fn=(BooleanSupplier)task.invoke(item);long limit=System.nanoTime()+15_000_000_000L;
    for(;;){long post=rt.posts();rt.postObserved(()->batch.observe(post));if(!rt.lane.metrics().inFlight()){try{if(fn.getAsBoolean())break;}catch(RuntimeException ex){throw new IllegalStateException(label.invoke(item).toString(),ex);}}
     if(System.nanoTime()>limit)throw new AssertionError("timeout "+label.invoke(item));Thread.sleep(1);}
    n++;
   }
   require(rt.port.writes()==2&&rt.root.logicalBuilds.activeCount()==0,"two physical-fixture writes and no pending projection");
   require(a.office().phase()==OfficeBook.Phase.ACTIVE&&b.office().phase()==OfficeBook.Phase.ACTIVE,"both active");
   require(rt.root.cash.source(a.key()).orElseThrow().earned()==2000&&rt.root.cash.source(b.key()).orElseThrow().earned()==3000,"exact final amounts");
   for(int p=0;p<4;p++){require(rt.root.cash.pending(new PendingKey(a.key(),p)).isEmpty(),"no unresolved A");require(rt.root.cash.pending(new PendingKey(b.key(),p)).isEmpty(),"no unresolved B");}
   rows.forEach(System.out::println);System.out.println("K3_ACTUAL_INPUT_FIXTURE_PLAN_PASS steps="+n+"; actual reducer + synthetic lifecycle/API doubles ONLY; no physical acceptance");
  }finally{rt.stop();if(args.length==1)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]));try(var files=Files.walk(server.path)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}
 }
}
