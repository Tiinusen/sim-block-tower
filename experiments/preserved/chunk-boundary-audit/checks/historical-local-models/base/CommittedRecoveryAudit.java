package com.simblocktower.k3;
import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.neoforge.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.*;
import static com.simblocktower.k3.ProfileRestartAudit.*;
import static com.simblocktower.k3.AutomaticCoverageAudit.*;

/** Actual core, ordered room inputs and production candidate adapter on API doubles only.
 * Continuous monotone Post time, frozen and rewound observations, fence ABA and partial recovery. */
public final class CommittedRecoveryAudit {
 static void advance(ServerFoundationRuntime rt,AtomicLong clock,int count)throws Exception{
  for(int i=0;i<count;i++){clock.incrementAndGet();rt.post();Thread.sleep(2);}
 }
 static void fixed(ServerFoundationRuntime rt,AtomicLong clock,long tick)throws Exception{ProducerFixtureAudit.pump(rt,clock,tick);}
 static void checkPeriod(ServerFoundationRuntime rt,UUID a,UUID b,int p,long total,boolean unresolved){result(rt,a,b,p,total,unresolved);}
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-committed-recovery-");var clock=new AtomicLong();int setup;
  try{
   var rt=new ServerFoundationRuntime(server,i->false,real->real);try{
    var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100);var b=new K3OfficeFixture(rt,server.level,3087,64,1033,200);
    var probe=new K3RoomProbe(null,null);ProducerFixtureAudit.field(probe,"rt",rt);a.enqueue(probe,true);b.enqueue(probe,false);setup=ProducerFixtureAudit.setup(probe,rt);
    var ar=a.room();var br=b.room();var as=a.readback.profile().section().id();var keys=RuntimeBatchAudit.keys(a);
    ok(run(rt,()->rt.root.roomInputs.planBindProfile(b.readback)),"bind B before startup");
    var created=new AtomicInteger();var p=start(rt,server.level,clock,created);clock.set(10);advance(rt,clock,30);
    // Queue A's durable profile while the ordinary clock advances and the driver stays active.
    var t=rt.lane.submit(()->rt.root.roomInputs.planBindProfile(a.readback)).orElseThrow();int busyAtPost=0;
    for(int i=0;i<80;i++){if(!rt.lane.idle())busyAtPost++;advance(rt,clock,1);}
    ok(t.state()==AsyncCommandLane.State.SUCCEEDED&&busyAtPost>=60&&p.budget().scopes()==2&&created.get()==2,"attachment progresses with continuously busy pre-Post lane, busy="+busyAtPost);
    fixed(rt,clock,200);ok(!p.metrics(ar).gap()&&p.metrics(ar).queued()>0,"actual new observation committed");
    fixed(rt,clock,1000);checkPeriod(rt,ar,br,0,1000,false);
    // Known change at an already sealed tick must NOT grant current authority; refresh remains
    // fenced until a new timestamp and committed observation.
    a.foreignEdit();fixed(rt,clock,1000);ok(p.metrics(ar).gap()&&p.profile(ar).isEmpty()&&p.recoveries(ar)==1,"frozen change recovery is fenced until new input");
    fixed(rt,clock,1000);ok(p.metrics(ar).gap()&&p.recoveries(ar)==1,"repeated frozen Posts do not repeatedly rebind");
    fixed(rt,clock,1100);ok(!p.metrics(ar).gap()&&rt.root.roomInputs.lastFact(as).orElseThrow().condition()==RoomInputBook.Condition.BLOCKED,"new actual blocked input clears recovery guard");
    presence(rt,server.level,keys,false);pair(rt,clock,1200);fixed(rt,clock,2000);checkPeriod(rt,ar,br,1,1000,false);
    presence(rt,server.level,keys,true);pair(rt,clock,2100);a.restoreFixtureCorridor();pair(rt,clock,2200);fixed(rt,clock,3000);checkPeriod(rt,ar,br,2,2000,false);
    // Rewind with A loaded and B absent would invalidate both if B later read an old raw tick.
    // Keep both present here; both must rebind and neither may create a repeated period.
    fixed(rt,clock,2900);ok(p.metrics(ar).gap()&&p.metrics(br).gap(),"rewind fences both observed rooms");
    fixed(rt,clock,3000);ok(p.metrics(ar).gap()&&p.metrics(br).gap(),"return to already sealed time is not fresh");
    fixed(rt,clock,3100);ok(!p.metrics(ar).gap()&&!p.metrics(br).gap(),"monotone fresh observations recover both without manual input");
    fixed(rt,clock,4000);checkPeriod(rt,ar,br,3,3000,false);
    // ABA: logical guard changed and restored, do not resurrect old continuity. A remains absent.
    presence(rt,server.level,keys,false);pair(rt,clock,4100);
    var cell=a.layout.corridor();var op=new OperationId(UUID.randomUUID());
    run(rt,()->rt.root.resources.planMarkPhysicalFence(cell,op));run(rt,()->rt.root.resources.planReleaseVerifiedFence(cell,op));
    fixed(rt,clock,5000);checkPeriod(rt,ar,br,4,3000,true);
    long before=p.recoveries(ar);ok(p.budget().scopes()==2,"no replacement scope on invalidation");
    // Only one chunk returns: no full proof, no automatic recovery yet.
    long one=keys.iterator().next();presence(rt,server.level,Set.of(one),true);pair(rt,clock,5100);
    ok(p.recoveries(ar)==before,"partial return cannot rebind");
    fixed(rt,clock,6000);checkPeriod(rt,ar,br,5,3000,true);
    presence(rt,server.level,keys,true);pair(rt,clock,6100);pair(rt,clock,6200);
    ok(p.recoveries(ar)==before+1&&!p.metrics(ar).gap(),"full rejoin automatically refreshes logical witness and commits later actual sample");
    presence(rt,server.level,keys,false);pair(rt,clock,6300);fixed(rt,clock,7000);checkPeriod(rt,ar,br,6,4000,false);
    ok(pending(rt,ar,4)&&pending(rt,ar,5)&&p.budget().watches().leases()==2&&created.get()==2,"original unresolved dues retained, no new observer/lease");
    System.out.println("COMMITTED_RECOVERY_PASS checks="+checks+" setup="+setup+" busyAtPost="+busyAtPost+" recoveries A="+p.recoveries(ar)+" B="+p.recoveries(br)+"; 14 original dues A4000/B7000; two UNKNOWN; API_DOUBLES_ONLY");
   }finally{rt.stop();}
   if(args.length==1)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]));
  }finally{try(var files=Files.walk(server.path)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}
 }
}
