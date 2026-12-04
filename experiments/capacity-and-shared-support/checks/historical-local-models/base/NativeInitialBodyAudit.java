package com.simblocktower.k3;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.neoforge.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Actual reservation/ACK adapter and registry, hand-shaped native entity double only. */
public final class NativeInitialBodyAudit {
 static int checks;
 static void ok(boolean v,String why){checks++;if(!v)throw new AssertionError(why);}
 static void until(ServerFoundationRuntime rt,BooleanSupplier condition)throws Exception{long stop=System.nanoTime()+10_000_000_000L;while(!condition.getAsBoolean()){rt.post();if(System.nanoTime()>stop)throw new AssertionError("wait timeout");Thread.sleep(1);}}
 static void ready(ServerFoundationRuntime rt)throws Exception{until(rt,rt.lane::idle);}
 static void lostAck()throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-initial-body-ack-");var fail=new java.util.concurrent.atomic.AtomicBoolean();var id=UUID.randomUUID();UUID candidate;
  try{var rt=ServerFoundationRuntime.openBound(server,i->false,real->new JournalStore(){public List<Transaction> readAll()throws java.io.IOException{return real.readAll();}public void append(Transaction tx)throws java.io.IOException{real.append(tx);if(fail.compareAndSet(true,false))throw new java.io.IOException("injected lost ACK after append");}public void close()throws java.io.IOException{real.close();}});try{
   var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var probe=new K3RoomProbe(null,null);CombinedStorageBatchAudit.field(probe,"rt",rt);a.enqueue(probe,true);CombinedStorageBatchAudit.run(probe,rt);var port=rt.installStationPresence(List.of(a.readback.profile()));
   NativeStationPresenceAudit.run(rt,()->rt.root.people.planCreate(id,"Lost ACK",Depth.PERSISTENT,a.layout.office().anchor()));int adds=server.level.bodyAdds;
   var request=port.requestInitialBody(id).orElseThrow();candidate=request.entity();fail.set(true);until(rt,()->request.state()==NativeStationPresence.SpawnState.AMBIGUOUS);ok(!rt.root.healthy()&&server.level.bodyAdds==adds&&server.level.getEntity(candidate)==null,"lost ACK never spawns a body");
  }finally{rt.stop();}
  try(var raw=new FileJournal(server.path.resolve("simblocktower/foundation-v1.journal"))){ok(raw.readAll().stream().flatMap(t->t.events().stream()).anyMatch(e->e.kind().equals("person.update.v1")&&e.fields().get(0).equals(id.toString())&&e.fields().get(8).equals(candidate.toString())&&e.fields().get(9).equals("RESERVED")),"lost ACK reservation exists on disk");}
  System.out.println("NATIVE_INITIAL_BODY_LOST_ACK_PASS");
  }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-initial-body-");UUID id=UUID.randomUUID(),id2=UUID.randomUUID(),id3=UUID.randomUUID();UUID node1,node2,created,ambiguous;long gen;
  try{var rt=ServerFoundationRuntime.openBound(server,i->false,real->real);try{
   var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var b=new K3OfficeFixture(rt,server.level,3087,64,1033,200,K3FinalRoomBatch.INTERVAL);var probe=new K3RoomProbe(null,null);CombinedStorageBatchAudit.field(probe,"rt",rt);a.enqueue(probe,true);b.enqueue(probe,false);int setup=CombinedStorageBatchAudit.run(probe,rt);
   node1=a.layout.office().anchor();node2=b.layout.office().anchor();var c=rt.root.routes.node(node1).orElseThrow().anchor();var port=rt.installStationPresence(List.of(a.readback.profile(),b.readback.profile()));
   var p=NativeStationPresenceAudit.run(rt,()->rt.root.people.planCreate(id,"First",Depth.PERSISTENT,node1));NativeStationPresenceAudit.run(rt,()->rt.root.people.planCreate(id2,"Second",Depth.PERSISTENT,node2));NativeStationPresenceAudit.run(rt,()->rt.root.people.planCreate(id3,"Rejected",Depth.PERSISTENT,node1));
   var blocker=new Villager(EntityTypes.VILLAGER,server.level);blocker.setPos(c.x()+.5,c.y(),c.z()+.5);server.level.bodies.add(blocker);
   ok(port.requestInitialBody(id).isEmpty()&&rt.root.people.require(id).body().state()==BodyState.NONE,"occupied preflight denies before reserve");server.level.bodies.remove(blocker);
   int adds=server.level.bodyAdds;var request=port.requestInitialBody(id).orElseThrow();created=request.entity();ok(request.state()==NativeStationPresence.SpawnState.WAIT_ACK&&server.level.bodyAdds==adds&&port.requestInitialBody(id).isEmpty(),"detached candidate only, duplicate blocked");
   rt.post();ok(rt.lane.metrics().inFlight(),"reserve ACK in flight");server.level.bodies.add(blocker);until(rt,()->request.state()==NativeStationPresence.SpawnState.WAIT_CLEAR);ok(rt.root.people.require(id).body().state()==BodyState.RESERVED&&server.level.bodyAdds==adds,"late body blocks after durable ACK");
   var second=port.requestInitialBody(id2).orElseThrow();until(rt,()->second.state()==NativeStationPresence.SpawnState.CREATED);ok(server.level.bodyAdds==adds+1&&request.state()==NativeStationPresence.SpawnState.WAIT_CLEAR,"other tower proceeds independently");
   long seq=rt.root.sequence();for(int i=0;i<100;i++)rt.post();ok(rt.root.sequence()==seq&&server.level.bodyAdds==adds+1&&request.state()==NativeStationPresence.SpawnState.WAIT_CLEAR,"no repeated effects while obstructed");server.level.bodies.remove(blocker);
   until(rt,()->request.state()==NativeStationPresence.SpawnState.CREATED);var v=(Villager)server.level.getEntity(created);var reserved=rt.root.people.require(id);gen=reserved.body().generation();ok(v!=null&&reserved.body().state()==BodyState.RESERVED&&server.level.bodyAdds==adds+2&&!port.current(reserved,node1),"created once, not authorized before confirmation");
   ok(v.getPersistentData().getString(NativeStationPresence.BINDING_KEY).orElseThrow().equals(NativeStationPresence.bindingMarker(rt.root.saveIdentity.identity().orElseThrow(),id,gen)),"native marker bound to original reservation");
   NativeStationPresenceAudit.reject(rt,()->rt.root.people.planConfirmBody(id,gen,created,port));
   ok(v.isNoAi(),"no autonomous AI before movement grant");
   var v2=(Villager)server.level.getEntity(second.entity());v2.ground=true;until(rt,()->second.state()==NativeStationPresence.SpawnState.ACTIVE);ok(port.current(rt.root.people.require(id2),node2)&&request.state()==NativeStationPresence.SpawnState.CREATED,"other tower independently confirms");
   long beforeConfirm=rt.root.sequence();v.ground=true;until(rt,()->request.state()==NativeStationPresence.SpawnState.ACTIVE);var active=rt.root.people.require(id);ok(port.current(active,node1)&&active.body().entity().equals(created)&&rt.root.sequence()>beforeConfirm,"fresh actual proof plus ACK automatically authorizes original identity");
   long afterConfirm=rt.root.sequence();for(int i=0;i<100;i++)rt.post();ok(rt.root.sequence()==afterConfirm&&server.level.bodyAdds==adds+2,"no repeated confirmation or spawn");
   var origin=a.layout.profile().nodes().getFirst().id();var visitor=NativeStationPresenceAudit.run(rt,()->rt.root.population.planVisitorArrival("Incoming",origin,node1,node1,Set.of(Mode.WALK),32));
   var incoming=port.requestInitialBody(visitor).orElseThrow();until(rt,()->incoming.state()==NativeStationPresence.SpawnState.CREATED);var vv=(Villager)server.level.getEntity(incoming.entity());vv.ground=true;until(rt,()->incoming.state()==NativeStationPresence.SpawnState.WAIT_CONFIRM_ACK);rt.post();ok(rt.lane.metrics().inFlight(),"confirmation ACK pending");rt.root.people.invalidateEntityObservation(incoming.entity());until(rt,()->incoming.state()==NativeStationPresence.SpawnState.ACTIVE);var vp=rt.root.people.require(visitor);ok(vp.body().entity().equals(incoming.entity())&&rt.root.people.authorizes(visitor,incoming.entity(),vp.body().generation())&&rt.root.trips.trip(visitor).orElseThrow().index()==0&&!port.current(vp,origin),"initial trip admission reobserves same body after ACK invalidation without false arrival or station authority");
   // Model a native body moving away; no movement or deletion by the candidate adapter.
   v.setPos(c.x()+10.5,c.y(),c.z()+.5);server.level.rejectNextBody=true;var failed=port.requestInitialBody(id3).orElseThrow();ambiguous=failed.entity();until(rt,()->failed.state()==NativeStationPresence.SpawnState.AMBIGUOUS);ok(rt.root.people.require(id3).body().state()==BodyState.RESERVED&&server.level.getEntity(ambiguous)==null&&port.requestInitialBody(id3).isEmpty(),"ambiguous add cannot retry with new UUID");
   v.setPos(c.x()+.5,c.y(),c.z()+.5);v.ground=true;System.out.println("INITIAL_BODY_SESSION1_PASS setup="+setup+" checks="+checks);
  }finally{rt.stop();}
  server.level.getDataStorage().restore(server.level.getDataStorage().snapshot());var rt2=ServerFoundationRuntime.openBound(server,i->false,real->real);try{
   var a=new K3OfficeFixture(rt2,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var b=new K3OfficeFixture(rt2,server.level,3087,64,1033,200,K3FinalRoomBatch.INTERVAL);var port=rt2.installStationPresence(List.of(a.readback.profile(),b.readback.profile()));for(int i=0;i<5;i++)rt2.post();var p=rt2.root.people.require(id);ok(!port.current(p,node1)&&port.requestInitialBody(id).isEmpty(),"no respawn and no stale authority after restart");NativeStationPresenceAudit.run(rt2,()->rt2.root.people.planConfirmBody(id,gen,created,port));ok(port.current(rt2.root.people.require(id),node1),"same identity reconfirmed");ok(rt2.root.people.require(id3).body().entity().equals(ambiguous)&&port.requestInitialBody(id3).isEmpty(),"ambiguous prior reservation not respawned");
  }finally{rt2.stop();}if(args.length==1)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]));lostAck();System.out.println("NATIVE_INITIAL_BODY_PASS checks="+checks+"; API_DOUBLES_ONLY; NO_AMBIGUOUS_RECOVERY_OR_CUSTODY");
  }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
