package com.simblocktower.k3;
import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.neoforge.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
/** API-doubles ONLY: real runtime, producer, core and port. No actual NeoForge or G-U0 authority. */
public final class ProducerFixtureAudit {
 static int checks;
 static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static void field(Object o,String name,Object v)throws Exception{var f=o.getClass().getDeclaredField(name);f.setAccessible(true);f.set(o,v);}
 static int setup(K3RoomProbe probe,ServerFoundationRuntime rt)throws Exception{
  var f=probe.getClass().getDeclaredField("steps");f.setAccessible(true);int count=0;
  for(var item:(List<?>)f.get(probe)){var label=item.getClass().getDeclaredMethod("label");label.setAccessible(true);var task=item.getClass().getDeclaredMethod("run");task.setAccessible(true);var fn=(BooleanSupplier)task.invoke(item);long limit=System.nanoTime()+15_000_000_000L;
   for(;;){rt.post();if(rt.lane.idle()&&fn.getAsBoolean())break;if(System.nanoTime()>limit)throw new AssertionError("timeout "+label.invoke(item));Thread.sleep(1);}count++;}return count;
 }
 static RoomInputProducer bind(ServerFoundationRuntime rt,K3OfficeFixture a,K3OfficeFixture b,AtomicLong clock){
  var d=rt.root.driver(new SimulationDriver.Ports(s->true,(o,k,due)->RevenueProof.QUALIFIED,(p,n)->false,(p,t)->false),Set.of(Mode.WALK),128);
  var producer=rt.installRoomInputProducer(d,32);producer.register(a.room(),a.readback);producer.register(b.room(),b.readback);rt.enableDriverPosts(clock::get,10000);return producer;
 }
 static void pump(ServerFoundationRuntime rt,AtomicLong clock,long tick)throws Exception{
  clock.set(tick);long limit=System.nanoTime()+15_000_000_000L;
  for(;;){rt.post();var r=rt.lastDriverResult().orElseThrow();if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>limit)throw new AssertionError(r);Thread.sleep(1);}
 }
 static long earned(ServerFoundationRuntime rt,K3OfficeFixture f){return rt.root.cash.source(f.key()).orElseThrow().earned();}
 static RoomInputBook.Fact fact(ServerFoundationRuntime rt,K3OfficeFixture f){return rt.root.roomInputs.lastFact(f.readback.profile().section().id()).orElseThrow();}
 static void partial(ServerLevel level,K3OfficeFixture a){var c=a.layout.corridor();for(var p:a.readback.expected().keySet())if((p.x()>>4)!=(c.x()>>4)||(p.z()>>4)!=(c.z()>>4))level.absent.add(ServerLevel.key(p.x()>>4,p.z()>>4));ok(!level.absent.isEmpty(),"distinct chunk missing");}
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-producer-");var clock=new AtomicLong();int steps;
  try{
   var rt=new ServerFoundationRuntime(server,i->false,real->real);
   try{
    var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100);var b=new K3OfficeFixture(rt,server.level,2031,64,1033,200);var probe=new K3RoomProbe(null,null);field(probe,"rt",rt);a.enqueue(probe,true);b.enqueue(probe,false);steps=setup(probe,rt);
    var producer=bind(rt,a,b,clock);pump(rt,clock,10);ok(fact(rt,a).condition()==RoomInputBook.Condition.FUNCTIONAL&&fact(rt,b).condition()==RoomInputBook.Condition.FUNCTIONAL,"actual initial observations from registered producer");
    var count=producer.metrics(a.room()).queued();pump(rt,clock,20);ok(producer.metrics(a.room()).queued()==count&&producer.metrics(a.room()).unchanged()>0,"no queue growth for unchanged physical condition");
    partial(server.level,a);a.foreignEdit();pump(rt,clock,1000);
    ok(fact(rt,a).condition()==RoomInputBook.Condition.BLOCKED&&fact(rt,a).acceptedAt()==1000,"actual partial blocker at due");ok(earned(rt,a)==0&&earned(rt,b)==1000&&rt.root.cash.pending(new PendingKey(a.key(),0)).isEmpty(),"ordinary negative due and independent tower");
    a.restoreFixtureCorridor();pump(rt,clock,1500);pump(rt,clock,2000);ok(fact(rt,a).condition()==RoomInputBook.Condition.BLOCKED&&rt.root.cash.pending(new PendingKey(a.key(),1)).isPresent(),"incomplete restoration not positive proof");ok(earned(rt,b)==2000,"B independent");
    server.level.absent.clear();clock.set(2500);rt.post();pump(rt,clock,2501);ok(fact(rt,a).condition()==RoomInputBook.Condition.FUNCTIONAL,"new physical generation requires actual full read");
    pump(rt,clock,3000);ok(earned(rt,a)==1000&&earned(rt,b)==3000,"normal current dues after rejoin");
    a.foreignEdit();pump(rt,clock,3000);ok(producer.metrics(a.room()).gap()&&producer.profile(a.room()).isEmpty()&&producer.profile(b.room()).isPresent(),"same-time change quarantines one resolver, no fallback");
    a.restoreFixtureCorridor();pump(rt,clock,3200);pump(rt,clock,4000);ok(earned(rt,a)==1000&&earned(rt,b)==4000&&rt.root.cash.pending(new PendingKey(a.key(),3)).isPresent(),"missed time not healed by current read alone");
    ok(producer.rebind(a.room())&&!producer.metrics(a.room()).gap(),"explicit idle full rebind");pump(rt,clock,4100);pump(rt,clock,5000);ok(earned(rt,a)==2000&&earned(rt,b)==5000,"renewed observation future only");ok(rt.port.writes()==0,"no product writes");
    System.out.println("PRODUCER_FIRST_SESSION_PASS setup="+steps+"; A=2000; B=5000; A_metrics="+producer.metrics(a.room())+"; B_metrics="+producer.metrics(b.room()));
   }finally{rt.stop();}
   var reopened=new ServerFoundationRuntime(server,i->false,real->real);
   try{
    var a=new K3OfficeFixture(reopened,server.level,1039,64,1033,100);var b=new K3OfficeFixture(reopened,server.level,2031,64,1033,200);
    ok(earned(reopened,a)==2000&&earned(reopened,b)==5000&&fact(reopened,a).condition()==RoomInputBook.Condition.FUNCTIONAL,"durable state survives new runtime");
    reopened.post();reopened.post();var p=bind(reopened,a,b,clock);ok(p.metrics(a.room()).queued()==0,"no session witness reused");pump(reopened,clock,5100);pump(reopened,clock,6000);ok(earned(reopened,a)==3000&&earned(reopened,b)==6000,"fresh read, next original due after restart");ok(reopened.port.writes()==0,"restart no writes");
   }finally{reopened.stop();}
   if(args.length==1)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]));
   System.out.println("PRODUCER_FIXTURE_PASS checks="+checks+"; two rooms; partial/rejoin, frozen gap, explicit rebind, restart; API_DOUBLES_ONLY");
  }finally{try(var files=Files.walk(server.path)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}
 }
}
