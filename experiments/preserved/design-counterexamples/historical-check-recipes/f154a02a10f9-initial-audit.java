package com.simblocktower.k3;
import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.neoforge.*;
import net.minecraft.server.MinecraftServer;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import static com.simblocktower.k3.ProfileRestartAudit.*;

/** Actual runtime, normal committed profile changes, API doubles only. No offscreen authority. */
public final class LiveProfileAttachmentAudit {
 static void pump(ServerFoundationRuntime rt,AtomicLong clock,long tick)throws Exception{ProducerFixtureAudit.pump(rt,clock,tick);rt.post();ProducerFixtureAudit.pump(rt,clock,tick);}
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-live-profile-");var clock=new AtomicLong();int steps;
  try{
   var rt=new ServerFoundationRuntime(server,i->false,real->real);try{
    var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100);var b=new K3OfficeFixture(rt,server.level,2031,64,1033,200);
    var probe=new K3RoomProbe(null,null);ProducerFixtureAudit.field(probe,"rt",rt);a.enqueue(probe,true);b.enqueue(probe,false);steps=ProducerFixtureAudit.setup(probe,rt);
    var as=a.readback.profile().section().id();var bs=b.readback.profile().section().id();
    var d=rt.root.driver(new SimulationDriver.Ports(s->true,(o,k,due)->RevenueProof.UNKNOWN,(p,n)->false,(p,t)->false),Set.of(Mode.WALK),128);
    var p=rt.installRoomInputProducer(d,32);rt.enableLiveRoomProfileAttachment();rt.enableDriverPosts(clock::get,10000);
    pump(rt,clock,10);ok(p.budget().scopes()==0&&p.liveAttachmentMetrics().catalogPasses()==0,"no per-post discovery before any commit");
    long rev=rt.root.roomInputs.profileCatalogRevision();ok(run(rt,()->rt.root.roomInputs.planBindProfile(a.readback)),"commit first reviewed profile");
    pump(rt,clock,11);ok(rt.root.roomInputs.profileCatalogRevision()==rev+1&&p.profile(a.room()).isPresent()&&p.budget().scopes()==1,"automatically attach committed binding");
    ok(p.liveAttachmentMetrics().catalogPasses()==1&&p.liveAttachmentMetrics().lastResults().size()==1&&p.liveAttachmentMetrics().lastResults().getFirst().status()==RoomInputProducer.RestoreStatus.BOUND,"single changed-catalog pass");
    ok(!run(rt,()->rt.root.roomInputs.planBindProfile(a.readback)),"idempotent bind");pump(rt,clock,12);
    ok(p.liveAttachmentMetrics().catalogPasses()==1,"no catalog scan on retry or ordinary clock commit");
    ok(run(rt,()->rt.root.roomInputs.planBindProfile(b.readback)),"commit independent second profile");pump(rt,clock,13);
    ok(p.budget().scopes()==2&&p.budget().watches().leases()==2&&p.liveAttachmentMetrics().catalogPasses()==2&&p.liveAttachmentMetrics().lastResults().size()==1,"attach only new generation, no duplicated leases");
    pump(rt,clock,1000);System.out.println("debug earned "+earned(rt,a.room())+" "+earned(rt,b.room())+" metrics "+p.metrics(a.room())+" "+p.metrics(b.room())+" facts "+rt.root.roomInputs.lastFact(as)+" "+rt.root.roomInputs.lastFact(bs));ok(earned(rt,a.room())==1000&&earned(rt,b.room())==1000,"both current rooms earn via ordinary driver");
    ok(p.unregister(a.room())&&run(rt,()->rt.root.roomInputs.planSuspendProfile(as,1)),"pause first durable profile after detach");pump(rt,clock,1001);
    ok(p.budget().scopes()==1&&p.liveAttachmentMetrics().rememberedGenerations()==1&&p.profile(a.room()).isEmpty(),"release source; forget suspended generation");
    ok(p.unregister(b.room()),"explicitly detach second unchanged profile");
    ok(run(rt,()->rt.root.roomInputs.planReviewProfile(a.readback,2)),"commit reviewed generation three");pump(rt,clock,1002);
    ok(p.profile(a.room()).isPresent()&&p.profile(b.room()).isEmpty()&&p.budget().scopes()==1&&p.liveAttachmentMetrics().lastResults().size()==1,"new generation auto attaches, deliberately detached unchanged B stays detached");
    ok(rt.root.roomInputs.profileState(as).orElseThrow().generation()==3&&rt.root.roomInputs.profileState(bs).orElseThrow().generation()==1,"generation ownership intact");
    pump(rt,clock,2000);ok(earned(rt,a.room())==2000&&earned(rt,b.room())==1000&&pending(rt,b.room(),1),"detached tracked B has no legacy fallback");
    ok(p.restoreBoundProfiles().stream().anyMatch(x->x.room().equals(b.room())&&x.status()==RoomInputProducer.RestoreStatus.BOUND),"explicit recovery of unchanged deliberately detached profile");pump(rt,clock,2001);pump(rt,clock,3000);
    ok(earned(rt,a.room())==3000&&earned(rt,b.room())==2000&&pending(rt,b.room(),1),"future income only; no retroactive money");
    ok(p.liveAttachmentMetrics().catalogPasses()==4&&p.budget().watches().leases()==2&&rt.port.writes()==0,"four metadata change batches, bounded resources, no world writes");
   }finally{rt.stop();}
   if(args.length==1)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]));
   System.out.println("LIVE_PROFILE_ATTACHMENT_PASS checks="+checks+" setup="+steps+"; change-driven attach after commit; A3000/B2000; B original pending; API_DOUBLES_ONLY");
  }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
