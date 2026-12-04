package com.simblocktower.k3;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.neoforge.*;
import net.minecraft.server.MinecraftServer;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import static com.simblocktower.k3.ProfileRestartAudit.*;
/** Ordinary runtime composition, two offices, durable profile suspension and reviewed restoration.
 * API doubles only; no physical observation or production authority. */
public final class ProfileLifecycleAudit {
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-profile-lifecycle-");var clock=new AtomicLong();UUID aRoom,bRoom,aSection;RoomVolumeReadback.Profile definition;int steps;
  try{
   var rt=new ServerFoundationRuntime(server,i->false,real->real);try{
    var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100);var b=new K3OfficeFixture(rt,server.level,2031,64,1033,200);
    var probe=new K3RoomProbe(null,null);ProducerFixtureAudit.field(probe,"rt",rt);a.enqueue(probe,true);b.enqueue(probe,false);steps=ProducerFixtureAudit.setup(probe,rt);
    aRoom=a.room();bRoom=b.room();aSection=a.readback.profile().section().id();definition=a.readback.profile();
    ok(run(rt,()->rt.root.roomInputs.planBindProfile(a.readback))&&run(rt,()->rt.root.roomInputs.planBindProfile(b.readback)),"commit reviewed definitions");
    var p=start(rt,clock);ProducerFixtureAudit.pump(rt,clock,10);ProducerFixtureAudit.pump(rt,clock,11);ProducerFixtureAudit.pump(rt,clock,1000);
    ok(earned(rt,aRoom)==1000&&earned(rt,bRoom)==1000,"initial operations");
    ok(p.unregister(aRoom)&&run(rt,()->rt.root.roomInputs.planSuspendProfile(aSection,1)),"explicit idle detach and durable suspend");
    ok(p.budget().scopes()==1&&p.budget().watches().leases()==1&&rt.root.roomInputs.lastFact(aSection).isPresent(),"no leaked active source; old fact kept");
   }finally{rt.stop();}
   var reopened=new ServerFoundationRuntime(server,i->false,real->real);try{
    var p=start(reopened,clock);ok(reopened.initialRoomRestore().size()==1&&status(reopened,bRoom)==RoomInputProducer.RestoreStatus.BOUND&&p.profile(aRoom).isEmpty(),"no suspended recipe restored");
    ProducerFixtureAudit.pump(reopened,clock,1100);ProducerFixtureAudit.pump(reopened,clock,1101);ProducerFixtureAudit.pump(reopened,clock,2000);
    ok(earned(reopened,aRoom)==1000&&pending(reopened,aRoom,1)&&earned(reopened,bRoom)==2000,"suspended A unknown, B current");
    var revised=new RoomVolumeReadback(new RoomVolumeReadback.Profile("explicit-review-2",definition.section(),definition.external(),definition.nodes(),definition.edges(),definition.walks(),definition.functionalStates()),reopened.root.builds,reopened.root.routes,reopened.root.world,reopened.port);
    ok(run(reopened,()->reopened.root.roomInputs.planReviewProfile(revised,2))&&reopened.root.roomInputs.lastFact(aSection).isEmpty(),"no observation inferred by new review");
    ok(p.restoreBoundProfiles().stream().anyMatch(x->x.room().equals(aRoom)&&x.status()==RoomInputProducer.RestoreStatus.BOUND),"explicit restore after review durable");
    ok(p.budget().scopes()==2&&p.metrics(aRoom).queued()==0&&reopened.root.roomInputs.lastFact(aSection).isEmpty(),"new binding fresh, old session proof absent");
    ProducerFixtureAudit.pump(reopened,clock,2100);ProducerFixtureAudit.pump(reopened,clock,2101);ProducerFixtureAudit.pump(reopened,clock,3000);
    ok(earned(reopened,aRoom)==2000&&earned(reopened,bRoom)==3000&&pending(reopened,aRoom,1)&&reopened.root.roomInputs.profileState(aSection).orElseThrow().generation()==3,"only next qualified due; unresolved original stays");
    ok(reopened.port.writes()==0&&p.budget().watches().leases()==2,"no world writes or leaked sources");
   }finally{reopened.stop();}
   if(args.length==1)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]));
   System.out.println("PROFILE_LIFECYCLE_ADAPTER_PASS checks="+checks+" setup="+steps+"; A2000/B3000; one UNKNOWN; API_DOUBLES_ONLY");
  }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
