package com.simblocktower.k3;
import com.simblocktower.neoforge.ServerFoundationRuntime;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.journal.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;
/** JVM-only check of the actual K3 fixture command plan with hand-shaped world/API doubles.
 * No claim about Minecraft, chunk lifecycle, Mixin application or vanilla effects. */
public final class FixtureAudit {
 static void field(Object o,String name,Object v)throws Exception{var f=o.getClass().getDeclaredField(name);f.setAccessible(true);f.set(o,v);}
 static Object field(Object o,String name)throws Exception{var f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}
 static void require(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-k3-plan-");var rt=new ServerFoundationRuntime(server,i->false,real->real);
  try{
   var probe=new K3RoomProbe(null,null);field(probe,"rt",rt);
   var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100);var b=new K3OfficeFixture(rt,server.level,3087,64,1033,200);
   a.enqueue(probe,true);b.enqueue(probe,false);
   var steps=(List<?>)field(probe,"steps");int n=0;
   for(var item:steps){var label=item.getClass().getDeclaredMethod("label");label.setAccessible(true);var task=item.getClass().getDeclaredMethod("run");task.setAccessible(true);var fn=(BooleanSupplier)task.invoke(item);long limit=System.nanoTime()+10_000_000_000L;
    for(;;){rt.post();if(!rt.lane.metrics().inFlight()){try{if(fn.getAsBoolean())break;}catch(RuntimeException ex){throw new IllegalStateException(label.invoke(item).toString(),ex);}}
     if(System.nanoTime()>limit)throw new AssertionError("timeout "+label.invoke(item));Thread.sleep(1);}
    n++;
   }
   require(a.office().phase()==OfficeBook.Phase.ACTIVE&&b.office().phase()==OfficeBook.Phase.ACTIVE,"both active");
   for(var c:a.readback.expected().keySet())server.level.absent.add(ServerLevel.key(c.x()>>4,c.z()>>4));
   rt.post();rt.post();require(a.absent()&&b.readback.current(b.layout.profile().section()),"paired fixture state");
   field(probe,"a",a);field(probe,"b",b);
   var ticket=rt.lane.submit(()->rt.root.calendar.planAdvance(1000,10000,false)).orElseThrow();waitTicket(rt,ticket);
   var settle=K3RoomProbe.class.getDeclaredMethod("settleNext");settle.setAccessible(true);
   for(int i=0;i<2;i++){var t=rt.lane.submit(()->{try{return (Transition<?>)settle.invoke(probe);}catch(Exception ex){throw new IllegalStateException(ex);}}).orElseThrow();waitTicket(rt,t);}
   require(rt.root.cash.source(a.key()).orElseThrow().earned()==0&&rt.root.cash.pending(new PendingKey(a.key(),0)).orElseThrow().due()==1000,"strict A");require(rt.root.cash.source(b.key()).orElseThrow().earned()==1000,"loaded B");
   System.out.println("K3_FIXTURE_COMMAND_PLAN_PASS steps="+n+" both leases ACTIVE; same due1000; A pending1000, B earned1000, actual reducer + API doubles; NO PHYSICAL PROOF");
  }finally{rt.stop();if(args.length==1)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]));try(var files=Files.walk(server.path)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}
 }
 static void waitTicket(ServerFoundationRuntime rt,AsyncCommandLane.Ticket<?> t)throws Exception{long limit=System.nanoTime()+10_000_000_000L;while(t.state()==AsyncCommandLane.State.QUEUED||t.state()==AsyncCommandLane.State.PERSISTING){rt.post();if(System.nanoTime()>limit)throw new AssertionError("ticket timeout");Thread.sleep(1);}require(t.state()==AsyncCommandLane.State.SUCCEEDED,t.state()+" "+t.reason());}
}
