package com.simblocktower.k3;
import com.simblocktower.foundation.business.RoomInputBook;
import com.simblocktower.foundation.business.CashTypes.PendingKey;
import com.simblocktower.neoforge.*;
import net.minecraft.server.MinecraftServer;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/** Exercises ordinary runtime registration/retirement with two real core office owners. */
public final class ProducerLifecycleAudit {
 static int checks;
 static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-producer-lifecycle-");var clock=new AtomicLong();
  try{var rt=new ServerFoundationRuntime(server,i->false,real->real);try{
   var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100);var b=new K3OfficeFixture(rt,server.level,2031,64,1033,200);
   var probe=new K3RoomProbe(null,null);ProducerFixtureAudit.field(probe,"rt",rt);a.enqueue(probe,true);b.enqueue(probe,false);int steps=ProducerFixtureAudit.setup(probe,rt);
   var producer=ProducerFixtureAudit.bind(rt,a,b,clock);var base=producer.budget();
   ok(base.scopes()==2&&base.cellReferences()==a.readback.expected().size()+b.readback.expected().size()&&base.watches().leases()==2,"two real scoped producer bindings");
   ok(producer.unregister(a.room())&&producer.unregister(a.room())&&producer.profile(a.room()).isEmpty(),"release before first observation");
   ok(producer.budget().scopes()==1&&producer.budget().watches().leases()==1,"physical and logical scope count drops");
   ProducerFixtureAudit.pump(rt,clock,1000);
   ok(rt.root.roomInputs.lastFact(a.readback.profile().section().id()).isEmpty()&&rt.root.cash.pending(new PendingKey(a.key(),0)).isPresent()&&ProducerFixtureAudit.earned(rt,a)==0,"pre-fact retirement cannot grant fallback rent");
   ok(ProducerFixtureAudit.earned(rt,b)==1000,"independent tower proceeds");
   boolean rejected=false;try{producer.register(a.room(),a.readback,new RuntimeRoomContinuity(server.level,rt.port,b.readback));}catch(IllegalArgumentException ex){rejected=true;}
   ok(rejected&&producer.budget().scopes()==1&&producer.budget().watches().leases()==1,"foreign observer cannot attach or leak a lease");
   producer.register(a.room(),a.readback);ProducerFixtureAudit.pump(rt,clock,1100);ok(ProducerFixtureAudit.fact(rt,a).condition()==RoomInputBook.Condition.FUNCTIONAL,"new actual read after registration");
   ProducerFixtureAudit.pump(rt,clock,2000);ok(ProducerFixtureAudit.earned(rt,a)==1000&&ProducerFixtureAudit.earned(rt,b)==2000,"new original due only, no retroactive money");
   for(int n=0;n<100;n++){ok(producer.unregister(a.room()),"repeat release");producer.register(a.room(),a.readback);}
   ok(producer.budget().equals(base)&&rt.root.world.inputWatchMetrics().scopes()==2,"100 scope cycles no growing references");
   ok(producer.unregister(a.room()),"final release");ProducerFixtureAudit.pump(rt,clock,3000);
   ok(ProducerFixtureAudit.earned(rt,a)==1000&&ProducerFixtureAudit.earned(rt,b)==3000&&rt.root.cash.pending(new PendingKey(a.key(),2)).isPresent(),"durable fact alone cannot authorize released room");
   producer.register(a.room(),a.readback);for(var cell:a.readback.expected().keySet())server.level.absent.add(net.minecraft.server.level.ServerLevel.key(cell.x()>>4,cell.z()>>4));
   ProducerFixtureAudit.pump(rt,clock,3100);ok(producer.metrics(a.room()).unreadableSkips()>0&&producer.metrics(a.room()).queued()==0,"all-unreadable scope bypasses cell scan without new fact");
   server.level.absent.clear();ProducerFixtureAudit.pump(rt,clock,3200);ProducerFixtureAudit.pump(rt,clock,3201);ok(producer.metrics(a.room()).queued()>0,"actual rejoin uses fresh full observation");
   ok(rt.port.writes()==0,"no world writes from lifecycle");
   System.out.println("PRODUCER_LIFECYCLE_PASS checks="+checks+" setup="+steps+"; two actual office owners; A1000/B3000; two pending; API_DOUBLES_ONLY");
  }finally{rt.stop();}
  if(args.length==1)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]));
  }finally{try(var files=Files.walk(server.path)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}
 }
}
