package com.simblocktower.k3;

import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.neoforge.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.*;
import static com.simblocktower.k3.ProfileRestartAudit.*;
import static com.simblocktower.k3.LiveProfileAttachmentAudit.pump;

/** Real runtime + reviewed profile catalog + ordinary cash, API doubles only.
 * One typed chunk callback at the port, no per-room callback or manual continuity attachment. */
public final class AutomaticCoverageAudit {
 static RoomInputProducer start(ServerFoundationRuntime rt,ServerLevel level,AtomicLong clock,AtomicInteger created){
  var d=rt.root.driver(new SimulationDriver.Ports(s->true,(o,k,due)->RevenueProof.QUALIFIED,(p,n)->false,(p,t)->false),Set.of(Mode.WALK),128);
  var factory=RuntimeRoomContinuity.factory(level,rt.port);
  var p=rt.installRoomInputProducer(d,32,r->{created.incrementAndGet();return factory.create(r);});
  rt.enableLiveRoomProfileAttachment();rt.enableDriverPosts(clock::get,10000);return p;
 }
 static void presence(ServerFoundationRuntime rt,ServerLevel level,Set<Long> keys,boolean live){
  for(long k:keys)if(live?level.absent.remove(k):level.absent.add(k))rt.port.signal(level,(int)(k>>32),(int)k,live);
 }
 static void unknownSignal(ServerFoundationRuntime rt,ServerLevel level,Set<Long> keys){long k=keys.iterator().next();rt.port.signal(level,(int)(k>>32),(int)k);}
 static void pair(ServerFoundationRuntime rt,AtomicLong clock,long tick)throws Exception{
  // Ordinary advancing clock, never repeat a sealed timestamp while a new chunk generation settles.
  long end=System.nanoTime()+15_000_000_000L;int posts=0;clock.set(tick);
  for(;;){rt.post();posts++;var r=rt.lastDriverResult().orElseThrow();if(posts>=4&&r.state()==SimulationDriver.State.CAUGHT_UP)return;
   if(r.state()!=SimulationDriver.State.WORKING&&r.state()!=SimulationDriver.State.CAUGHT_UP||System.nanoTime()>end)throw new AssertionError(r);
   if(posts<4)clock.incrementAndGet();Thread.sleep(1);}
 }
 static void result(ServerFoundationRuntime rt,UUID a,UUID b,int period,long totalA,boolean unknown){
  ok(earned(rt,a)==totalA&&earned(rt,b)==1000L*(period+1),"actual rent totals period "+period+" A="+earned(rt,a)+" B="+earned(rt,b));
  ok(pending(rt,a,period)==unknown&&!pending(rt,b,period),"pending status period "+period+" A="+pending(rt,a,period)+" B="+pending(rt,b,period));
  ok(rt.port.writes()==0,"no product writes");
  System.out.println("AUTO_PERIOD "+period+" A="+totalA+" B="+1000L*(period+1)+" unknown="+unknown);
 }
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-auto-coverage-");var clock=new AtomicLong();var created=new AtomicInteger();UUID ar,br,section;Set<Long> keys;RoomVolumeReadback.Profile definition;int setup;
  try{
   var rt=new ServerFoundationRuntime(server,i->false,real->real);try{
    var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100);var b=new K3OfficeFixture(rt,server.level,3087,64,1033,200);
    var probe=new K3RoomProbe(null,null);ProducerFixtureAudit.field(probe,"rt",rt);a.enqueue(probe,true);b.enqueue(probe,false);setup=ProducerFixtureAudit.setup(probe,rt);
    ar=a.room();br=b.room();section=a.readback.profile().section().id();keys=RuntimeBatchAudit.keys(a);definition=a.readback.profile();
    ok(run(rt,()->rt.root.roomInputs.planBindProfile(a.readback)),"bind A before producer installation");
    var p=start(rt,server.level,clock,created);ok(created.get()==1&&status(rt,ar)==RoomInputProducer.RestoreStatus.BOUND,"factory used at startup");pair(rt,clock,10);
    ok(run(rt,()->rt.root.roomInputs.planBindProfile(b.readback)),"bind B after producer installation");pair(rt,clock,40);
    ok(created.get()==2&&p.profile(br).isPresent()&&p.budget().scopes()==2,"change-driven factory for B");
    presence(rt,server.level,keys,false);pair(rt,clock,100);pump(rt,clock,1000);result(rt,ar,br,0,1000,false);
    presence(rt,server.level,keys,true);pair(rt,clock,1100);a.foreignEdit();pair(rt,clock,1200);
    System.out.println("PRE_BLOCKED "+p.metrics(ar)+" fact="+rt.root.roomInputs.lastFact(section));presence(rt,server.level,keys,false);pair(rt,clock,1300);System.out.println("ABSENT_BLOCKED "+p.metrics(ar)+" fact="+rt.root.roomInputs.lastFact(section));pump(rt,clock,2000);result(rt,ar,br,1,1000,false);
    unknownSignal(rt,server.level,keys);pair(rt,clock,2100);pump(rt,clock,3000);result(rt,ar,br,2,1000,true);
    presence(rt,server.level,keys,true);pair(rt,clock,3100);a.restoreFixtureCorridor();pair(rt,clock,3150);
    presence(rt,server.level,keys,false);pair(rt,clock,3200);pump(rt,clock,4000);result(rt,ar,br,3,2000,false);
    ok(created.get()==2&&p.budget().watches().leases()==2,"no factory recreation on normal Posts");
   }finally{rt.stop();}
   var reopened=new ServerFoundationRuntime(server,i->false,real->real);try{
    var p=start(reopened,server.level,clock,created);ok(created.get()==4&&p.budget().scopes()==2,"new observer instances from durable profiles only");pair(reopened,clock,4100);pump(reopened,clock,5000);result(reopened,ar,br,4,2000,true);
    presence(reopened,server.level,keys,true);pair(reopened,clock,5100);presence(reopened,server.level,keys,false);pair(reopened,clock,5200);pump(reopened,clock,6000);result(reopened,ar,br,5,3000,false);
    ok(p.unregister(ar)&&run(reopened,()->reopened.root.roomInputs.planSuspendProfile(section,1)),"explicit idle detach before durable suspension");pair(reopened,clock,6100);ok(p.budget().scopes()==1&&created.get()==4,"suspended A not automatically restored");pump(reopened,clock,7000);result(reopened,ar,br,6,3000,true);
    ok(reopened.root.roomInputs.profileState(section).orElseThrow().generation()==2&&p.budget().watches().leases()==1,"durable pause and resource release");
    var revised=new RoomVolumeReadback(new RoomVolumeReadback.Profile("automatic-review-2",definition.section(),definition.external(),definition.nodes(),definition.edges(),definition.walks(),definition.functionalStates()),reopened.root.builds,reopened.root.routes,reopened.root.world,reopened.port);
    ok(run(reopened,()->reopened.root.roomInputs.planReviewProfile(revised,2)),"explicit reviewed replacement while absent");pair(reopened,clock,7100);
    ok(created.get()==5&&p.budget().scopes()==2&&reopened.root.roomInputs.lastFact(section).isEmpty(),"replacement attaches fresh factory without fact or interval");pump(reopened,clock,8000);result(reopened,ar,br,7,3000,true);
    presence(reopened,server.level,keys,true);pair(reopened,clock,8100);presence(reopened,server.level,keys,false);pair(reopened,clock,8200);pump(reopened,clock,9000);result(reopened,ar,br,8,4000,false);
    ok(pending(reopened,ar,2)&&pending(reopened,ar,4)&&pending(reopened,ar,6)&&pending(reopened,ar,7),"original unknowns remain pending");
    ok(created.get()==5&&p.budget().watches().leases()==2&&reopened.root.roomInputs.profileState(section).orElseThrow().generation()==3,"new generation, no observer or lease leak");
   }finally{reopened.stop();}
   if(args.length==1)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]));
   System.out.println("AUTOMATIC_COVERAGE_PASS checks="+checks+" setup="+setup+"; A4000/B9000; four original UNKNOWN; API_DOUBLES_ONLY");
  }finally{try(var files=Files.walk(server.path)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}
 }
}
