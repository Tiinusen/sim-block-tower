package com.simblocktower.k3;
import com.simblocktower.foundation.business.ReceptionBook;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Node;
import com.simblocktower.neoforge.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Supplier;
/** Native candidate geometry and binding gates against API doubles; not a villager spawn or actual event test. */
public final class NativeStationPresenceAudit {
 static int checks;
 static void ok(boolean v,String why){checks++;if(!v)throw new AssertionError(why);}
 static <T>T run(ServerFoundationRuntime r,Supplier<Transition<T>> cmd)throws Exception{var t=r.lane.submit(cmd).orElseThrow();long end=System.nanoTime()+10_000_000_000L;while(!r.lane.idle()){r.post();if(System.nanoTime()>end)throw new AssertionError("lane timeout");Thread.sleep(1);}ok(t.state()==AsyncCommandLane.State.SUCCEEDED,"command "+t.reason());return t.value();}
 static void reject(ServerFoundationRuntime r,Supplier<Transition<?>> cmd)throws Exception{var t=r.lane.submit(cmd::get).orElseThrow();long end=System.nanoTime()+10_000_000_000L;while(!r.lane.idle()){r.post();if(System.nanoTime()>end)throw new AssertionError("lane timeout");Thread.sleep(1);}ok(t.state()==AsyncCommandLane.State.REJECTED,"must reject "+t.reason());}
 static final BodyPort RESERVATION_FIXTURE=new BodyPort(){public boolean safeToSpawn(Person p,Node n){return true;}public boolean safeToUnbind(Person p){return false;}public boolean uniqueBodyAt(Person p,UUID e,long g,Node n){return false;}public boolean uniqueCurrentBody(Person p,UUID e,long g){return false;}};
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-station-presence-");UUID id=UUID.randomUUID();UUID nodeId;Villager entity;String marker;
  try{var rt=ServerFoundationRuntime.openBound(server,i->false,real->real);try{
   var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var probe=new K3RoomProbe(null,null);CombinedStorageBatchAudit.field(probe,"rt",rt);a.enqueue(probe,true);int setup=CombinedStorageBatchAudit.run(probe,rt);
   nodeId=a.layout.office().anchor();var node=rt.root.routes.node(nodeId).orElseThrow();var c=node.anchor();var port=rt.installStationPresence(List.of(a.readback.profile()));
   var p=run(rt,()->rt.root.people.planCreate(id,"Station fixture",Depth.PERSISTENT,nodeId));
   ok(!port.current(p,nodeId)&&!port.safeToSpawn(p,node)&&!port.safeToUnbind(p),"NONE not native body; no spawn/unbind grant");
   entity=new Villager(EntityTypes.VILLAGER,server.level);entity.box=new AABB(c.x()+.2,c.y(),c.z()+.2,c.x()+.8,c.y()+1.95,c.z()+.8);
   reject(rt,()->rt.root.people.planReserveBody(id,p.revision(),entity.getUUID(),port));
   var reserved=run(rt,()->rt.root.people.planReserveBody(id,p.revision(),entity.getUUID(),RESERVATION_FIXTURE));
   ok(!port.uniqueBodyAt(reserved,entity.getUUID(),reserved.body().generation(),node),"reserved body not yet native");
   server.level.bodies.add(entity);ok(!port.uniqueBodyAt(reserved,entity.getUUID(),reserved.body().generation(),node),"native UUID without binding marker denied");
   marker=NativeStationPresence.bindingMarker(rt.root.saveIdentity.identity().orElseThrow(),id,reserved.body().generation());
   entity.getPersistentData().putString(NativeStationPresence.BINDING_KEY,NativeStationPresence.bindingMarker(rt.root.saveIdentity.identity().orElseThrow(),id,reserved.body().generation()+1));
   reject(rt,()->rt.root.people.planConfirmBody(id,reserved.body().generation(),entity.getUUID(),port));
   entity.getPersistentData().putString(NativeStationPresence.BINDING_KEY,marker);
   ok(port.uniqueBodyAt(reserved,entity.getUUID(),reserved.body().generation(),node)&&!port.current(reserved,nodeId),"reservation observation not confirmed presence");
   var active=run(rt,()->rt.root.people.planConfirmBody(id,reserved.body().generation(),entity.getUUID(),port));ok(port.current(active,nodeId),"canonical active live body");
   ok(!port.current(active,UUID.randomUUID()),"foreign node refused");
   var stale=active;run(rt,()->rt.root.people.planRename(id,stale.revision(),"Changed"));active=rt.root.people.require(id);ok(!port.current(stale,nodeId)&&port.current(active,nodeId),"stale person revision denied");
   var box=entity.box;entity.box=new AABB(c.x()-.01,c.y(),c.z()+.2,c.x()+.8,c.y()+1.95,c.z()+.8);ok(!port.current(active,nodeId),"body partly outside station");entity.box=box;
   entity.ground=false;ok(!port.current(active,nodeId),"body airborne");entity.ground=true;
   entity.vehicle=new net.minecraft.world.entity.Entity();ok(!port.current(active,nodeId),"carrier body not station");entity.vehicle=null;
   entity.alive=false;ok(!port.current(active,nodeId),"dead body denied");entity.alive=true;
   long chunk=ServerLevel.key(c.x()>>4,c.z()>>4);server.level.entitiesMissing.add(chunk);ok(!port.current(active,nodeId),"block data without loaded entities");server.level.entitiesMissing.clear();server.level.dataOnly.add(chunk);ok(!port.current(active,nodeId),"block data without entity ticking");server.level.dataOnly.clear();
   a.foreignEdit();ok(!port.current(active,nodeId),"full room contradiction denies station");a.restoreFixtureCorridor();ok(port.current(active,nodeId),"fresh actual read restored");
   long epoch=rt.root.people.observationEpoch(id);port.leave(new EntityLeaveLevelEvent(entity,server.level));ok(!port.current(active,nodeId)&&rt.root.people.observationEpoch(id)==epoch+1,"actual lifecycle invalidates canonical authority");
   port.join(new EntityJoinLevelEvent(entity,server.level));ok(!port.current(active,nodeId),"JOIN not confirmation");
   long gen=active.body().generation();run(rt,()->rt.root.people.planConfirmBody(id,gen,entity.getUUID(),port));ok(port.current(rt.root.people.require(id),nodeId),"fresh body confirmation after lifecycle");
   // Exercise the existing ReceptionBook (its reception geometry is the historical
   // one-cell fixture, not a representative production reception). No key transfer.
   var post=rt.root.reception.post(a.tower,ReceptionBook.Role.RENTAL).orElseThrow();var staff=rt.root.people.require(post.person());var rental=rt.root.routes.node(staff.anchor()).orElseThrow();var sc=rental.anchor();
   ReceptionBook.Qualification q=section->rt.root.builds.physicallyCurrent(section.id(),rt.port);
   ok(!rt.root.reception.staffedAt(a.tower,ReceptionBook.Role.RENTAL,q,port),"fixture staff NONE cannot authorize reception");
   var staffBody=new Villager(EntityTypes.VILLAGER,server.level);staffBody.box=new AABB(sc.x()+.2,sc.y(),sc.z()+.2,sc.x()+.8,sc.y()+1.95,sc.z()+.8);
   var sr=run(rt,()->rt.root.people.planReserveBody(staff.id(),staff.revision(),staffBody.getUUID(),RESERVATION_FIXTURE));staffBody.getPersistentData().putString(NativeStationPresence.BINDING_KEY,NativeStationPresence.bindingMarker(rt.root.saveIdentity.identity().orElseThrow(),staff.id(),sr.body().generation()));server.level.bodies.add(staffBody);
   run(rt,()->rt.root.people.planConfirmBody(staff.id(),sr.body().generation(),staffBody.getUUID(),port));ok(rt.root.reception.staffedAt(a.tower,ReceptionBook.Role.RENTAL,q,port),"ordinary reception owner uses native presence proof");
   port.leave(new EntityLeaveLevelEvent(staffBody,server.level));ok(!rt.root.reception.staffedAt(a.tower,ReceptionBook.Role.RENTAL,q,port),"ordinary staffedAt revoked by lifecycle");
   System.out.println("NATIVE_STATION_SESSION1_PASS setup="+setup+" checks="+checks);
  }finally{rt.stop();}
  server.level.getDataStorage().restore(server.level.getDataStorage().snapshot());
  var second=ServerFoundationRuntime.openBound(server,i->false,real->real);try{
   var a=new K3OfficeFixture(second,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var port=second.installStationPresence(List.of(a.readback.profile()));for(int i=0;i<5;i++)second.post();var p=second.root.people.require(id);
   ok(!port.current(p,nodeId),"durable body not confirmed after restart");ok(port.uniqueCurrentBody(p,p.body().entity(),p.body().generation()),"fresh native observation of same stored binding (modeled)");
   run(second,()->second.root.people.planConfirmBody(id,p.body().generation(),p.body().entity(),port));ok(port.current(p,nodeId),"reconfirmed current session");
   var t=new Thread(()->port.join(new EntityJoinLevelEvent(entity,server.level)));t.start();t.join();ok(!port.current(p,nodeId)&&!port.uniqueCurrentBody(p,p.body().entity(),p.body().generation()),"unknown off-owner lifecycle fails closed");
  }finally{second.stop();}
  if(args.length==1)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]));
  System.out.println("NATIVE_STATION_PRESENCE_PASS checks="+checks+"; API_DOUBLES_ONLY; NO_SPAWN_OR_CUSTODY_AUTHORITY");
 }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
