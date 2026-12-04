package com.simblocktower.k3;
import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.neoforge.*;
import net.minecraft.server.MinecraftServer;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.*;
import static com.simblocktower.k3.ProfileRestartAudit.*;
import static com.simblocktower.k3.AutomaticCoverageAudit.*;
/** No fallback to legacy authority after a factory refuses to create a fresh observer. */
public final class CoverageFactoryRefusalAudit {
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-coverage-refusal-");var clock=new AtomicLong();var allow=new AtomicBoolean();
  try{var rt=new ServerFoundationRuntime(server,i->false,real->real);try{
   var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100);var b=new K3OfficeFixture(rt,server.level,3087,64,1033,200);
   var probe=new K3RoomProbe(null,null);ProducerFixtureAudit.field(probe,"rt",rt);a.enqueue(probe,true);b.enqueue(probe,false);int setup=ProducerFixtureAudit.setup(probe,rt);
   ok(run(rt,()->rt.root.roomInputs.planBindProfile(a.readback))&&run(rt,()->rt.root.roomInputs.planBindProfile(b.readback)),"bind reviewed recipes");
   var d=rt.root.driver(new SimulationDriver.Ports(s->true,(o,k,due)->RevenueProof.QUALIFIED,(p,n)->false,(p,t)->false),Set.of(Mode.WALK),128);
   var factory=RuntimeRoomContinuity.factory(server.level,rt.port);var p=rt.installRoomInputProducer(d,32,r->r.profile().section().id().equals(a.readback.profile().section().id())&&!allow.get()?null:factory.create(r));
   rt.enableLiveRoomProfileAttachment();rt.enableDriverPosts(clock::get,10000);
   ok(status(rt,a.room())==RoomInputProducer.RestoreStatus.ADMISSION_REFUSED&&status(rt,b.room())==RoomInputProducer.RestoreStatus.BOUND,"local explicit factory refusal");
   ok(p.budget().scopes()==1&&p.budget().watches().leases()==1,"no leaked failed scope");pair(rt,clock,10);ProducerFixtureAudit.pump(rt,clock,1000);
   result(rt,a.room(),b.room(),0,0,true);
   allow.set(true);ok(p.restoreBoundProfiles().stream().anyMatch(x->x.room().equals(a.room())&&x.status()==RoomInputProducer.RestoreStatus.BOUND),"explicit reviewed scope restoration");pair(rt,clock,1100);
   presence(rt,server.level,RuntimeBatchAudit.keys(a),false);pair(rt,clock,1200);ProducerFixtureAudit.pump(rt,clock,2000);result(rt,a.room(),b.room(),1,1000,false);
   ok(pending(rt,a.room(),0)&&p.budget().scopes()==2&&p.budget().watches().leases()==2,"no retrospective payment; two live leases");
   System.out.println("COVERAGE_FACTORY_REFUSAL_PASS checks="+checks+" setup="+setup+"; A1000/B2000; first A UNKNOWN; API_DOUBLES_ONLY");
  }finally{rt.stop();}}finally{try(var files=Files.walk(server.path)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}
 }
}
