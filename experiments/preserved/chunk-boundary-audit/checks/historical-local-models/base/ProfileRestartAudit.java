package com.simblocktower.k3;
import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.neoforge.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/** Actual runtime composition and file reopen on API doubles; no physical session or G-U0 proof. */
public final class ProfileRestartAudit {
 static int checks;
 static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static <T>T run(ServerFoundationRuntime rt,Supplier<Transition<T>> cmd)throws Exception{
  var t=rt.lane.submit(cmd).orElseThrow();long limit=System.nanoTime()+15_000_000_000L;
  for(;;){rt.post();if(t.state()==AsyncCommandLane.State.SUCCEEDED)return t.value();if(t.state()!=AsyncCommandLane.State.PERSISTING&&t.state()!=AsyncCommandLane.State.QUEUED||System.nanoTime()>limit)throw new AssertionError(t.state()+" "+t.reason());Thread.sleep(1);}
 }
 static RoomInputProducer start(ServerFoundationRuntime rt,AtomicLong clock){
  var d=rt.root.driver(new SimulationDriver.Ports(s->true,(o,k,due)->RevenueProof.QUALIFIED,(p,n)->false,(p,t)->false),Set.of(Mode.WALK),128);
  var p=rt.installRoomInputProducer(d,32);rt.enableDriverPosts(clock::get,10000);return p;
 }
 static long earned(ServerFoundationRuntime rt,UUID room){return rt.root.cash.source(new SourceKey(room,1)).orElseThrow().earned();}
 static boolean pending(ServerFoundationRuntime rt,UUID room,int period){return rt.root.cash.pending(new PendingKey(new SourceKey(room,1),period)).isPresent();}
 static RoomInputProducer.RestoreStatus status(ServerFoundationRuntime rt,UUID room){return rt.initialRoomRestore().stream().filter(r->r.room().equals(room)).findFirst().orElseThrow().status();}
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-profile-restart-");var clock=new AtomicLong();UUID aRoom,bRoom,aSection;Set<com.simblocktower.foundation.core.Ids.CellKey> aCells;String aIdentity,bIdentity;com.simblocktower.foundation.navigation.RouteNetwork.Edge aEdge;int steps;
  try{
   var rt=new ServerFoundationRuntime(server,i->false,real->real);try{
    var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100);var b=new K3OfficeFixture(rt,server.level,2031,64,1033,200);
    var probe=new K3RoomProbe(null,null);ProducerFixtureAudit.field(probe,"rt",rt);a.enqueue(probe,true);b.enqueue(probe,false);steps=ProducerFixtureAudit.setup(probe,rt);
    aRoom=a.room();bRoom=b.room();aSection=a.readback.profile().section().id();aIdentity=a.readback.profileIdentity();bIdentity=b.readback.profileIdentity();aCells=Set.copyOf(a.readback.expected().keySet());aEdge=a.readback.profile().edges().getFirst();
    ok(run(rt,()->rt.root.roomInputs.planBindProfile(a.readback))&&run(rt,()->rt.root.roomInputs.planBindProfile(b.readback)),"both actual canonical definitions committed");
    ok(rt.root.roomInputs.retainedFacts()==0&&rt.root.roomInputs.boundProfiles().size()==2,"restart before first fact; no producer installed");
   }finally{rt.stop();}
   for(var c:aCells)server.level.absent.add(ServerLevel.key(c.x()>>4,c.z()>>4));
   var reopened=new ServerFoundationRuntime(server,i->false,real->real);try{
    // Deliberately do not instantiate K3OfficeFixture or manually register any profile in either new runtime.
    var p=start(reopened,clock);
    ok(status(reopened,aRoom)==RoomInputProducer.RestoreStatus.BOUND&&status(reopened,bRoom)==RoomInputProducer.RestoreStatus.BOUND,"automatic durable profile resolution without prior physical reads");
    ok(p.profile(aRoom).orElseThrow().profileIdentity().equals(aIdentity)&&p.profile(bRoom).orElseThrow().profileIdentity().equals(bIdentity),"canonical digest retained");
    ok(p.metrics(aRoom).queued()==0&&p.metrics(bRoom).queued()==0&&reopened.root.roomInputs.retainedFacts()==0,"no copied observation or interval proof at startup");
    ProducerFixtureAudit.pump(reopened,clock,10);ProducerFixtureAudit.pump(reopened,clock,11);ProducerFixtureAudit.pump(reopened,clock,1000);
    ok(p.metrics(aRoom).unreadableSkips()>0&&earned(reopened,aRoom)==0&&pending(reopened,aRoom,0)&&earned(reopened,bRoom)==1000,"unloaded startup no positive authority; independent current room works");
    server.level.absent.clear();clock.set(1100);reopened.post();ProducerFixtureAudit.pump(reopened,clock,1101);ProducerFixtureAudit.pump(reopened,clock,2000);
    ok(reopened.root.roomInputs.lastFact(aSection).orElseThrow().condition()==RoomInputBook.Condition.FUNCTIONAL&&earned(reopened,aRoom)==1000&&earned(reopened,bRoom)==2000&&pending(reopened,aRoom,0),"fresh rejoin only future due, no prior compensation");
    ok(p.unregister(aRoom)&&p.restoreBoundProfiles().stream().anyMatch(x->x.room().equals(aRoom)&&x.status()==RoomInputProducer.RestoreStatus.BOUND),"explicit idle reattach uses same durable recipe");
    ok(p.restoreBoundProfiles().stream().allMatch(x->x.status()==RoomInputProducer.RestoreStatus.ALREADY_BOUND),"idempotent attach without duplicate scopes");
    ok(p.budget().scopes()==2&&p.budget().watches().leases()==2&&reopened.port.writes()==0,"exact scope/lease accounting, no world writes");
   }finally{reopened.stop();}
   // Change canonical route revision offline, via ordinary lane-only runtime. No altered profile bytes.
   var changed=new ServerFoundationRuntime(server,i->false,real->real);try{
    ok(run(changed,()->changed.root.routes.planChange(aEdge.id(),aEdge.revision(),aEdge.duration(),false)),"route disabled");
    ok(run(changed,()->changed.root.routes.planChange(aEdge.id(),aEdge.revision()+1,aEdge.duration(),true)),"route re-enabled with new revision");
   }finally{changed.stop();}
   var finalRt=new ServerFoundationRuntime(server,i->false,real->real);try{
    var p=start(finalRt,clock);ok(status(finalRt,aRoom)==RoomInputProducer.RestoreStatus.LOGICAL_DEPENDENCY_CHANGED&&status(finalRt,bRoom)==RoomInputProducer.RestoreStatus.BOUND,"stale recipe not automatically rewritten");
    ok(p.profile(aRoom).isEmpty()&&p.budget().scopes()==1&&p.budget().watches().leases()==1,"no leaked physical source for stale profile");
    ok(finalRt.root.roomInputs.tracksSection(aSection)&&finalRt.root.roomInputs.lastFact(aSection).isPresent(),"durable guard and prior fact remain");
    ProducerFixtureAudit.pump(finalRt,clock,2100);ProducerFixtureAudit.pump(finalRt,clock,2101);ProducerFixtureAudit.pump(finalRt,clock,3000);
    ok(earned(finalRt,aRoom)==1000&&earned(finalRt,bRoom)==3000&&pending(finalRt,aRoom,2),"stale scope fail closed and independent room continues");
    ok(finalRt.port.writes()==0,"no world mutation in automatic rebind");
   }finally{finalRt.stop();}
   if(args.length==1)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]));
   System.out.println("PROFILE_RESTART_PASS checks="+checks+" setup="+steps+"; two durable scopes; pre-fact restart, actual observation, stale route; A1000/B3000; two pending; API_DOUBLES_ONLY");
  }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
