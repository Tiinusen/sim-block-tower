package com.simblocktower.k3;
import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.neoforge.ServerFoundationRuntime;
import net.minecraft.server.MinecraftServer;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.concurrent.atomic.AtomicLong;
/** Real adapter+driver+domain chain against existing API doubles only. No physical world proof. */
public final class OrderedPostFixtureAudit {
 static void require(boolean value,String why){if(!value)throw new AssertionError(why);}
 static void field(Object o,String name,Object v)throws Exception{var f=o.getClass().getDeclaredField(name);f.setAccessible(true);f.set(o,v);}
 static List<?> steps(Object o)throws Exception{var f=o.getClass().getDeclaredField("steps");f.setAccessible(true);return (List<?>)f.get(o);}
 static int runSetup(K3RoomProbe probe,ServerFoundationRuntime rt)throws Exception{
  int count=0;for(var item:steps(probe)){var label=item.getClass().getDeclaredMethod("label");label.setAccessible(true);var task=item.getClass().getDeclaredMethod("run");task.setAccessible(true);var fn=(BooleanSupplier)task.invoke(item);long limit=System.nanoTime()+15_000_000_000L;
   for(;;){rt.post();if(!rt.lane.metrics().inFlight()&&fn.getAsBoolean())break;if(System.nanoTime()>limit)throw new AssertionError("timeout "+label.invoke(item));Thread.sleep(1);}count++;}return count;
 }
 static void post(ServerFoundationRuntime rt,AtomicLong clock,AtomicLong reads,ServerFoundationRuntime.ClockObservation observation){
  long previous=reads.get(),ordinal=rt.posts();rt.postObservedAtClock((post,raw)->{require(post==ordinal&&raw==clock.get()&&reads.get()==previous+1,"one clock sample before observer");observation.sample(post,raw);});require(reads.get()==previous+1,"driver reuses exact clock sample");
 }
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-ordered-post-");var rt=new ServerFoundationRuntime(server,i->false,real->real);
  try{
   var probe=new K3RoomProbe(null,null);field(probe,"rt",rt);var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100);a.enqueue(probe,true);int setup=runSetup(probe,rt);
   var d=rt.root.driver(new SimulationDriver.Ports(s->true,(o,k,due)->RevenueProof.QUALIFIED,(p,n)->false,(p,t)->false),Set.of(Mode.WALK),128);
   d.installOfficeInputProfiles(r->r.equals(a.room())?Optional.of(a.readback):Optional.empty());var clock=new AtomicLong();var reads=new AtomicLong();
   try(var inbox=d.enableOrderedRoomInputs(8);var source=inbox.register(a.readback)){
    rt.enableDriverPosts(()->{reads.incrementAndGet();return clock.get();},10000);
    clock.set(1000);a.foreignEdit();post(rt,clock,reads,(ordinal,raw)->require(source.capture(raw)==RoomInputInbox.Offer.QUEUED,"actual adapter read at due"));
    clock.set(1500);a.restoreFixtureCorridor();post(rt,clock,reads,(ordinal,raw)->require(source.capture(raw)==RoomInputInbox.Offer.QUEUED,"actual restoration during queued runtime work"));
    clock.set(2000);long deadline=System.nanoTime()+15_000_000_000L;
    for(;;){post(rt,clock,reads,(ordinal,raw)->{});var result=rt.lastDriverResult().orElseThrow();if(result.state()==SimulationDriver.State.CAUGHT_UP)break;require(result.state()==SimulationDriver.State.WORKING&&System.nanoTime()<deadline,"bounded catch up: "+result);Thread.sleep(1);}
    require(rt.root.calendar.state().orElseThrow().cursor()==2000&&inbox.metrics().applied()==2&&inbox.metrics().queued()==0,"normal runtime driver consumed both original inputs");
    var f=rt.root.roomInputs.lastFact(a.readback.profile().section().id()).orElseThrow();require(f.acceptedAt()==1500&&f.observedVanillaTick()==1500&&f.condition()==RoomInputBook.Condition.FUNCTIONAL,"actual restoration at its own cursor");
    var money=rt.root.cash.source(a.key()).orElseThrow();require(money.earned()==1000&&money.nextPeriod()==2&&rt.root.cash.pending(new PendingKey(a.key(),0)).isEmpty(),"exact blocked occurrence and subsequent ordinary current rent");
    require(rt.port.writes()==0,"no product block write");System.out.println("ORDERED_POST_FIXTURE_PASS setupSteps="+setup+"; clockReads="+reads.get()+"; inputs=2; blockedDue=1000; ordinaryCurrentDue=2000; earned=1000; API_DOUBLES_ONLY");
   }
  }finally{rt.stop();if(args.length==1)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]));try(var files=Files.walk(server.path)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}
 }
}
