package com.simblocktower.k3;
import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.neoforge.*;
import net.minecraft.server.MinecraftServer;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.*;
import static com.simblocktower.k3.ProfileRestartAudit.*;
import static com.simblocktower.k3.LiveProfileAttachmentAudit.pump;

/** An actual pending commission is swept by the normal driver, committed, then attached on an
 * idle Post without explicit bind/restore commands. API doubles, not physical proof. */
public final class AutomaticCommissionCoverageAudit {
 static void truncate(K3RoomProbe probe,String after)throws Exception{
  var f=probe.getClass().getDeclaredField("steps");f.setAccessible(true);var list=(List<?>)f.get(probe);int end=-1;
  for(int i=0;i<list.size();i++){var item=list.get(i);var label=item.getClass().getDeclaredMethod("label");label.setAccessible(true);if(after.equals(label.invoke(item))){end=i;break;}}
  if(end<0)throw new AssertionError("missing fixture boundary");list.subList(end+1,list.size()).clear();
 }
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-live-commission-");var clock=new AtomicLong();int steps;UUID section,room;
  try{
   var rt=new ServerFoundationRuntime(server,i->false,real->real);try{
    var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100);var b=new K3OfficeFixture(rt,server.level,2031,64,1033,200);
    var probe=new K3RoomProbe(null,null);ProducerFixtureAudit.field(probe,"rt",rt);a.enqueue(probe,true);b.enqueue(probe,false);truncate(probe,"B declare office commission");steps=ProducerFixtureAudit.setup(probe,rt);
    section=b.readback.profile().section().id();room=b.room();
    ok(run(rt,()->rt.root.roomInputs.planBindProfile(a.readback)),"bind already commissioned A");
    var review=new AtomicReference<RoomVolumeReadback>();rt.root.roomInputs.installReviewedOfficeCommissioning(s->s.equals(section)?Optional.ofNullable(review.get()):Optional.empty());
    var d=rt.root.driver(new SimulationDriver.Ports(s->true,(o,k,due)->RevenueProof.QUALIFIED,(p,n)->false,(p,t)->false,rt.port,2),Set.of(Mode.WALK),128);
    var created=new AtomicInteger();var factory=RuntimeRoomContinuity.factory(server.level,rt.port);var p=rt.installRoomInputProducer(d,32,r->{created.incrementAndGet();return factory.create(r);});rt.enableLiveRoomProfileAttachment();rt.enableDriverPosts(clock::get,10000);
    pump(rt,clock,10);ok(created.get()==1&&p.budget().scopes()==1&&rt.root.commissioning.view(section).orElseThrow().phase()==RoomCommissioning.Phase.WAITING&&rt.root.offices.office(room).isEmpty(),"no review, no commission or attach");
    review.set(b.readback);b.foreignEdit();pump(rt,clock,11);
    ok(rt.root.roomInputs.profileState(section).isEmpty()&&rt.root.offices.office(room).isEmpty()&&p.budget().scopes()==1,"blocked actual ingress does not commission");
    b.restoreFixtureCorridor();pump(rt,clock,12);pump(rt,clock,13);
    ok(rt.root.commissioning.view(section).orElseThrow().phase()==RoomCommissioning.Phase.COMMISSIONED&&rt.root.offices.office(room).isPresent()&&rt.root.roomInputs.profileState(section).orElseThrow().active(),"ordinary commission commits room and guard");
    ok(created.get()==2&&p.profile(room).isPresent()&&p.budget().scopes()==2&&p.liveAttachmentMetrics().catalogPasses()==1,"automatic attach after ordinary commission ACK");
    ok(rt.root.roomInputs.lastFact(section).orElseThrow().condition()==RoomInputBook.Condition.FUNCTIONAL,"new actual post observation, no retrospective fact");
    long seq=rt.root.sequence();pump(rt,clock,13);ok(rt.root.sequence()==seq&&p.liveAttachmentMetrics().catalogPasses()==1&&rt.port.writes()==0,"idle same tick no duplicate commission or scan");
   }finally{rt.stop();}
   var path=server.path.resolve("simblocktower/foundation-v1.journal");try(var store=new FileJournal(path)){
    var frames=store.readAll().stream().filter(tx->tx.events().stream().anyMatch(e->e.kind().equals("room.input.bind-commission.v1"))).toList();
    ok(frames.size()==1&&frames.getFirst().events().stream().map(Event::kind).toList().equals(List.of("office.create.v1","commission.phase.v1","room.input.bind-commission.v1")),"one exact atomic journal frame");
   }
   if(args.length==1)Files.copy(path,Path.of(args[0]));System.out.println("AUTOMATIC_COMMISSION_COVERAGE_PASS checks="+checks+" setup="+steps+"; normal commission sweep + automatic post-commit attach; API_DOUBLES_ONLY");
  }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
