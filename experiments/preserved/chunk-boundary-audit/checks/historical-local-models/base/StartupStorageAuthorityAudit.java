package com.simblocktower.k3;

import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.journal.SaveIdentity;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.neoforge.*;
import net.minecraft.server.MinecraftServer;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/** Actual journal, core, runtime and native acquisition code on API doubles. No physical
 * native marker serialization/save or real Minecraft ingress/body/BE closure claim. */
public final class StartupStorageAuthorityAudit {
 static final long INTERVAL=20000;
 static int checks;
 static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static long earned(ServerFoundationRuntime rt,K3OfficeFixture f){return rt.root.cash.source(f.key()).map(Source::earned).orElse(0L);}
 static void move(ServerFoundationRuntime rt,K3OfficeFixture f,boolean absent){CombinedStorageBatchAudit.move(rt,f.level,f,f.origin.x()+(absent?2000:0));}
 static void advance(ServerFoundationRuntime rt,AtomicLong clock,int count)throws Exception{for(int i=0;i<count;i++){clock.incrementAndGet();rt.post();Thread.sleep(1);}}
 static void fixed(ServerFoundationRuntime rt,AtomicLong clock,long tick)throws Exception{
  clock.set(tick);long until=System.nanoTime()+15_000_000_000L;
  for(;;){rt.post();var r=rt.lastDriverResult().orElseThrow();if(r.state()==SimulationDriver.State.CAUGHT_UP&&rt.lane.idle())return;if(r.state()!=SimulationDriver.State.WORKING&&r.state()!=SimulationDriver.State.CAUGHT_UP||System.nanoTime()>until)throw new AssertionError("driver "+r);Thread.sleep(1);}
 }
 static RoomInputProducer start(ServerFoundationRuntime rt,K3OfficeFixture a,K3OfficeFixture b,AtomicLong clock,boolean stored){
  var driver=rt.root.driver(new SimulationDriver.Ports(s->false,(o,k,d)->RevenueProof.QUALIFIED,(p,n)->false,(p,t)->false),Set.of(Mode.WALK),128);
  var producer=rt.installRoomInputProducer(driver,64,RuntimeRoomContinuity.factory(a.level,rt.port));
  ok(rt.initialRoomRestore().size()==2&&rt.initialRoomRestore().stream().allMatch(x->x.status()==RoomInputProducer.RestoreStatus.BOUND),"two durable bindings restored");
  if(stored)rt.enableStoredRoomStartup(Set.of(a.readback.profileIdentity(),b.readback.profileIdentity()));
  rt.enableLiveRoomProfileAttachment();rt.enableDriverPosts(clock::get,10000);return producer;
 }
 static void period(ServerFoundationRuntime rt,K3OfficeFixture a,K3OfficeFixture b,AtomicLong clock,int n,long av,boolean unknown)throws Exception{
  fixed(rt,clock,n*INTERVAL);ok(rt.root.cash.nextPeriod(a.key())==n&&rt.root.cash.nextPeriod(b.key())==n,"original due count "+n);
  ok(earned(rt,a)==av&&earned(rt,b)==1000L*n,"ordinary income "+n+" A="+earned(rt,a)+" B="+earned(rt,b));
  ok(rt.root.cash.pending(new PendingKey(a.key(),n-1)).isPresent()==unknown&&!rt.root.cash.pending(new PendingKey(b.key(),n-1)).isPresent(),"original pending "+n);
  ok(rt.port.writes()==0,"no physical writes");System.out.println("STARTUP_PERIOD "+n+" A="+av+" B="+1000L*n+" unknown="+unknown+" absent="+a.absent());
 }
 static K3OfficeFixture a(ServerFoundationRuntime rt,MinecraftServer s){return new K3OfficeFixture(rt,s.level,1039,64,1033,100,INTERVAL);}
 static K3OfficeFixture b(ServerFoundationRuntime rt,MinecraftServer s){return new K3OfficeFixture(rt,s.level,3087,64,1033,200,INTERVAL);}
 static void waitForStorage(ServerFoundationRuntime rt,RoomInputProducer p,AtomicLong clock)throws Exception{
  advance(rt,clock,60);fixed(rt,clock,clock.get());var m=p.storedStartupMetrics().orElseThrow();ok(m.matchedBoundary()&&m.handedOff()==1&&m.refused()==1&&m.queued()==0&&!m.reading(),"one absent read, one loaded refusal: "+m);
 }
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-startup-authority-");var clock=new AtomicLong();int setup;SaveIdentity.WorldBoundary first;
  try{
   var rt=ServerFoundationRuntime.openBound(server,i->false,real->real);try{
    var a=a(rt,server);var b=b(rt,server);ok(rt.root.saveIdentity.identity().isPresent()&&rt.root.saveIdentity.matchedStartupBoundary().isEmpty(),"new native identity, no old proof");
    rt.root.roomInputs.installReviewedOfficeCommissioning(s->s.equals(a.layout.profile().section().id())?Optional.of(a.readback):s.equals(b.layout.profile().section().id())?Optional.of(b.readback):Optional.empty());
    var probe=new K3RoomProbe(null,null);CombinedStorageBatchAudit.field(probe,"rt",rt);a.enqueue(probe,true);b.enqueue(probe,false);setup=CombinedStorageBatchAudit.run(probe,rt);
    clock.set(rt.root.calendar.state().orElseThrow().cursor());start(rt,a,b,clock,true);advance(rt,clock,20);period(rt,a,b,clock,1,1000,false);
    move(rt,a,true);advance(rt,clock,20);fixed(rt,clock,clock.get());ok(a.absent(),"A absent before shutdown");
   }finally{rt.stop();}
   var saved1=server.level.getDataStorage().snapshot();server.level.getDataStorage().restore(saved1);
   var second=ServerFoundationRuntime.openBound(server,i->false,real->real);try{
    var a=a(second,server);var b=b(second,server);first=second.root.saveIdentity.matchedStartupBoundary().orElseThrow();ok(a.absent(),"new runtime A never visited");clock.set(second.root.calendar.state().orElseThrow().cursor());var p=start(second,a,b,clock,true);
    waitForStorage(second,p,clock);ok(a.absent()&&p.metrics(a.room()).queued()==1,"fresh storage entered the ordinary input queue, no live A sample");period(second,a,b,clock,2,2000,false);ok(a.absent(),"A ordinary due without player visit");
    // Even if no block fingerprint changes, a lifecycle ABA ends native-derived coverage.
    var c=a.layout.corridor();second.port.signal(server.level,c.x()>>4,c.z()>>4,true);second.port.signal(server.level,c.x()>>4,c.z()>>4,false);advance(second,clock,10);period(second,a,b,clock,3,2000,true);
    move(second,a,false);advance(second,clock,10);a.foreignEdit();advance(second,clock,20);fixed(second,clock,clock.get());move(second,a,true);advance(second,clock,20);fixed(second,clock,clock.get());ok(a.absent(),"actual blocked fixture absent before second shutdown");
   }finally{second.stop();}
   var saved2=server.level.getDataStorage().snapshot();server.level.getDataStorage().restore(saved2);
   var third=ServerFoundationRuntime.openBound(server,i->false,real->real);try{
    var a=a(third,server);var b=b(third,server);var boundary=third.root.saveIdentity.matchedStartupBoundary().orElseThrow();ok(!boundary.equals(first)&&boundary.sequence()>first.sequence(),"new independent save boundary");
    clock.set(third.root.calendar.state().orElseThrow().cursor());var p=start(third,a,b,clock,true);waitForStorage(third,p,clock);ok(a.absent()&&p.metrics(a.room()).queued()==1,"fresh stored negative observation admitted");period(third,a,b,clock,4,2000,false);
   }finally{third.stop();}
   // Deliberately restore older marker, but not old journal. Identity is still same save.
   server.level.getDataStorage().restore(saved2);
   var fourth=ServerFoundationRuntime.openBound(server,i->false,real->real);try{
    var a=a(fourth,server);var b=b(fourth,server);ok(fourth.root.saveIdentity.matchedStartupBoundary().isEmpty(),"stale native marker cannot match newer journal");clock.set(fourth.root.calendar.state().orElseThrow().cursor());var p=start(fourth,a,b,clock,true);advance(fourth,clock,30);fixed(fourth,clock,clock.get());
    var m=p.storedStartupMetrics().orElseThrow();ok(!m.matchedBoundary()&&m.handedOff()==0&&m.queued()==0,"stale marker never schedules native input");period(fourth,a,b,clock,5,2000,true);
    move(fourth,a,false);advance(fourth,clock,10);ok(a.foreignPreserved(),"later actual foreign block preserved");a.restoreFixtureCorridor();advance(fourth,clock,20);move(fourth,a,true);advance(fourth,clock,20);period(fourth,a,b,clock,6,3000,false);
    ok(fourth.root.cash.pending(new PendingKey(a.key(),2)).isPresent()&&fourth.root.cash.pending(new PendingKey(a.key(),4)).isPresent(),"no retroactive settlement after rejoin");
   }finally{fourth.stop();}
   // Exact native marker, but mutate only the persisted decoder output to another
   // functionally allowed door state. The journal and live fixture remain unchanged.
   var saved4=server.level.getDataStorage().snapshot();server.level.getDataStorage().restore(saved4);
   var fifth=ServerFoundationRuntime.openBound(server,i->false,real->real);try{
    var a=a(fifth,server);var b=b(fifth,server);ok(fifth.root.saveIdentity.matchedStartupBoundary().isPresent()&&a.absent(),"exact marker and absent A");
    var cells=List.of(a.layout.doorLower(),a.layout.doorUpper());
    for(int i=0;i<cells.size();i++){var c=cells.get(i);var pos=new net.minecraft.world.level.ChunkPos(c.x()>>4,c.z()>>4);var tag=server.level.getChunkSource().chunkMap.answers.get(pos).join().orElseThrow();
     var section=tag.decoded.sectionData().stream().filter(x->x.y()==c.y()>>4).findFirst().orElseThrow().chunkSection();
     section.putDecoded(c.x()&15,c.y()&15,c.z()&15,(i==0?a.lower:a.upper).setValue(net.minecraft.world.level.block.DoorBlock.OPEN,true));}
    clock.set(fifth.root.calendar.state().orElseThrow().cursor());var p=start(fifth,a,b,clock,true);advance(fifth,clock,60);fixed(fifth,clock,clock.get());
    var m=p.storedStartupMetrics().orElseThrow();ok(m.matchedBoundary()&&m.handedOff()==0&&m.refused()==2&&m.queued()==0&&!m.reading(),"matched marker, changed scope digest refused: "+m);
    period(fifth,a,b,clock,7,3000,true);ok(a.absent(),"no player visit or false authority");
    System.out.println("MATCHED_MARKER_CHANGED_SCOPE_REFUSED "+m);
   }finally{fifth.stop();}
   if(args.length==1)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]));
   System.out.println("STARTUP_STORAGE_AUTHORITY_PASS checks="+checks+" setup="+setup+"; A3000/B7000; 14 original dues; three deliberately UNKNOWN; API_DOUBLES_ONLY");
  }finally{try(var files=Files.walk(server.path)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}
 }
}
