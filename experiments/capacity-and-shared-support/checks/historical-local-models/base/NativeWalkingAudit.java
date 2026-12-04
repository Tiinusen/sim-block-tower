package com.simblocktower.k3;

import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.person.TripCoordinator.Status;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.navigation.RouteNetwork.Node;
import com.simblocktower.neoforge.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.entity.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Actual journal/person/trip and adapter code, hand-shaped API doubles for native physics,
 * path results and entity events. Supplied poses are observations, NOT real movement. */
public final class NativeWalkingAudit {
 static int checks;
 static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static void tick(NativeStationPresence port,Villager v){port.movementTick(new EntityTickEvent.Pre(v));}
 static void pose(Villager v,Node n,double dx){var c=n.anchor();v.setPos(c.x()+.5+dx,c.y(),c.z()+.5);v.ground=true;}
 static BlockPos pos(Node n){var c=n.anchor();return new BlockPos(c.x(),c.y(),c.z());}
 static void until(ServerFoundationRuntime rt,BooleanSupplier condition)throws Exception{long limit=System.nanoTime()+10_000_000_000L;while(!condition.getAsBoolean()){rt.post();if(System.nanoTime()>limit)throw new AssertionError("wait timeout");Thread.sleep(1);}}
 static void idle(ServerFoundationRuntime rt)throws Exception{until(rt,rt.lane::idle);}
 static void posts(ServerFoundationRuntime rt,int count){for(int i=0;i<count;i++)rt.post();}
 static Villager body(ServerFoundationRuntime rt,MinecraftServer server,UUID person){if(rt.lane.metrics().inFlight())return null;var p=rt.root.people.require(person);return p.body().entity()!=null&&server.level.getEntity(p.body().entity()) instanceof Villager v?v:null;}
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-walk-model-");
  try{var rt=ServerFoundationRuntime.openBound(server,i->false,real->real);try{
   var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var b=new K3OfficeFixture(rt,server.level,3087,64,1033,200,K3FinalRoomBatch.INTERVAL);var probe=new K3RoomProbe(null,null);CombinedStorageBatchAudit.field(probe,"rt",rt);
   a.enqueueBuild(probe,true,Set.of());a.enqueueCommission(probe,true);b.enqueueBuild(probe,false,Set.of());b.enqueueCommission(probe,false);CombinedStorageBatchAudit.run(probe,rt);a.door(true);b.door(true);
   var originA=a.layout.profile().nodes().getFirst();var targetA=a.layout.profile().nodes().getLast();var originB=b.layout.profile().nodes().getFirst();var targetB=b.layout.profile().nodes().getLast();
   var port=rt.installStationPresence(List.of(a.readback.profile(),b.readback.profile()));var movement=rt.installMovement();
   int adds=server.level.bodyAdds;
   var idA=NativeStationPresenceAudit.run(rt,()->rt.root.population.planVisitorArrival("Walker A",originA.id(),targetA.id(),targetA.id(),Set.of(Mode.WALK),32));
   var idB=NativeStationPresenceAudit.run(rt,()->rt.root.population.planVisitorArrival("Walker B",originB.id(),targetB.id(),targetB.id(),Set.of(Mode.WALK),32));
   until(rt,()->body(rt,server,idA)!=null&&body(rt,server,idB)!=null);var va=body(rt,server,idA);var vb=body(rt,server,idB);va.ground=true;vb.ground=true;
   until(rt,()->!rt.lane.metrics().inFlight()&&rt.root.people.authorizes(idA,va.getUUID(),1)&&rt.root.people.authorizes(idB,vb.getUUID(),1));idle(rt);
   ok(server.level.bodyAdds==adds+2,"first-body demand automatically created exact two originals");ok(rt.root.people.nextInitialBodyAt(originA.id(),null).isEmpty()&&rt.root.people.nextInitialBodyAt(originB.id(),null).isEmpty(),"reservation removes generation-zero demand");
   ok(va.isNoAi()&&vb.isNoAi(),"initial bodies frozen");var actionA=rt.root.trips.action(idA).orElseThrow();var actionB=rt.root.trips.action(idB).orElseThrow();
   va.brain=new Brain<>();tick(port,va);ok(va.isNoAi()&&va.getNavigation().plans==0,"missing applied Brain fence never wakes body");va.brain=new Brain.Fenced<>();
   va.getNavigation().reachable=false;tick(port,va);tick(port,vb);ok(va.isNoAi()&&va.getNavigation().plans==1&&va.getNavigation().moves==0,"no reachable path no wake");ok(!vb.isNoAi()&&vb.getNavigation().moves==1&&vb.getNavigation().getPath().getTarget().equals(pos(targetB)),"other tower has independent route grant");
   long seq=rt.root.sequence();for(int i=0;i<10;i++){rt.post();tick(port,va);tick(port,vb);}ok(va.getNavigation().plans==1&&rt.root.sequence()==seq,"blocked retry is bounded and not durable");
   va.getNavigation().reachable=true;posts(rt,21);tick(port,va);ok(!va.isNoAi()&&va.getNavigation().moves==1&&va.getNavigation().getPath().getTarget().equals(pos(targetA)),"clear blocker grants actual path in model");
   var originalB=vb.getNavigation().getPath();var rename=rt.lane.submit(()->rt.root.people.planRename(idA,rt.root.people.require(idA).revision(),"A renamed")).orElseThrow();rt.post();ok(rt.lane.metrics().inFlight(),"pending commit");tick(port,vb);ok(vb.isNoAi()&&vb.getNavigation().getPath()==originalB,"in-flight commit pauses without discarding path");idle(rt);tick(port,vb);ok(!vb.isNoAi()&&vb.getNavigation().getPath()==originalB&&rename.state()==com.simblocktower.foundation.journal.AsyncCommandLane.State.SUCCEEDED,"resume exact path after committed ACK");
   var c=targetA.anchor();long missing=net.minecraft.server.level.ServerLevel.key(c.x()>>4,c.z()>>4);server.level.dataOnly.add(missing);tick(port,va);ok(va.isNoAi()&&va.getNavigation().getPath()==null,"data-only target pauses physical route");server.level.dataOnly.remove(missing);posts(rt,21);tick(port,va);ok(!va.isNoAi(),"loaded target recovers same trip");
   long due=Math.max(rt.root.trips.trip(idA).orElseThrow().due(),rt.root.trips.trip(idB).orElseThrow().due());NativeStationPresenceAudit.run(rt,()->rt.root.calendar.planAdvance(due,1000000,false));
   va.getNavigation().done=true;tick(port,va);ok(!movement.arrived(actionA,targetA),"path done is not arrival");ok(NativeStationPresenceAudit.run(rt,()->rt.root.trips.planPhysicalArrival(actionA,movement)).status()==Status.BLOCKED,"logical due alone never completes");
   posts(rt,21);pose(va,targetA,-.38);tick(port,va);ok(va.getMoveControl().requests==1&&!va.isNoAi()&&!movement.arrived(actionA,targetA),"same-cell bounded alignment still not full-body arrival");pose(va,targetA,0);tick(port,va);ok(va.isNoAi()&&movement.arrived(actionA,targetA)&&!port.current(rt.root.people.require(idA),targetA.id()),"actual target plus stop; station fenced until trip ACK");
   ok(NativeStationPresenceAudit.run(rt,()->rt.root.trips.planPhysicalArrival(actionA,movement)).status()==Status.ARRIVED,"actual full body arrival commits original trip");ok(rt.root.people.require(idA).anchor().equals(targetA.id())&&port.current(rt.root.people.require(idA),targetA.id()),"station authority only after durable arrival");ok(NativeStationPresenceAudit.run(rt,()->rt.root.trips.planPhysicalArrival(actionA,movement)).status()==Status.STALE,"duplicate stale arrival denied");
   // Change the registered edge while B is between anchors. Controller must return to the
   // recorded origin before recovery, never create a new destination or arrival on its own.
   var oldB=rt.root.trips.trip(idB).orElseThrow();var edge=rt.root.routes.edge(oldB.current().edge()).orElseThrow();pose(vb,originB,1);NativeStationPresenceAudit.run(rt,()->rt.root.routes.planChange(edge.id(),edge.revision(),edge.duration(),false));tick(port,vb);
   ok(!vb.isNoAi()&&vb.getNavigation().getPath().getTarget().equals(pos(originB)),"changed route uses safe-origin recovery goal");ok(!movement.arrived(actionB,targetB)&&!rt.root.trips.safeOrigin(oldB,movement),"no stale target or inferred origin proof");pose(vb,originB,0);tick(port,vb);ok(vb.isNoAi()&&rt.root.trips.safeOrigin(oldB,movement),"actual original anchor recovered");
   var changed=rt.root.routes.edge(edge.id()).orElseThrow();NativeStationPresenceAudit.run(rt,()->rt.root.routes.planChange(edge.id(),changed.revision(),changed.duration(),true));var recovered=NativeStationPresenceAudit.run(rt,()->rt.root.trips.planRecoverChanged(oldB,Set.of(Mode.WALK),32,movement));ok(recovered.status()==Status.REPLANNED,"recovery through existing trip owner");var newB=rt.root.trips.trip(idB).orElseThrow();var actionNewB=rt.root.trips.action(idB).orElseThrow();ok(newB.serial()!=oldB.serial()&&actionNewB.entity().equals(vb.getUUID()),"same body new legitimate trip revision");tick(port,vb);ok(!vb.isNoAi()&&vb.getNavigation().getPath().getTarget().equals(pos(targetB)),"replanned trip resumes");
   var marker=vb.getPersistentData().getString(NativeStationPresence.BINDING_KEY).orElseThrow();vb.getPersistentData().remove(NativeStationPresence.BINDING_KEY);tick(port,vb);ok(vb.isNoAi()&&vb.getNavigation().getPath()==null,"removed binding marker cannot leave active grant");vb.getPersistentData().putString(NativeStationPresence.BINDING_KEY,marker);tick(port,vb);ok(!vb.isNoAi(),"exact restored marker can resume original valid authority");
   // Native join/leave invalidation is deliberately not converted into a fresh binding or
   // synthetic rejoin: M2 owns the full rebind problem. Stop here, preserve original UUID.
   port.leave(new EntityLeaveLevelEvent(vb,server.level));ok(vb.isNoAi()&&rt.root.trips.action(idB).isEmpty(),"leave fences active path");port.join(new EntityJoinLevelEvent(vb,server.level));tick(port,vb);ok(vb.isNoAi()&&rt.root.people.require(idB).body().entity().equals(vb.getUUID())&&server.level.bodyAdds==adds+2,"no respawn or wake on unconfirmed join");
   // The existing ordinary Post driver must consume the actual arrival port, not a
   // diagnostic direct-call completion. Supply only observed pose and ordinary clock.
   var tripA=NativeStationPresenceAudit.run(rt,()->rt.root.trips.planStart(idA,rt.root.people.require(idA).revision(),originA.id(),Set.of(Mode.WALK),32));
   tick(port,va);ok(!va.isNoAi()&&va.getNavigation().getPath().getTarget().equals(pos(originA)),"ordinary return trip uses same native port");
   idle(rt);var d=rt.root.driver(new com.simblocktower.foundation.SimulationDriver.Ports(s->false,(o,p,t)->com.simblocktower.foundation.business.CashTypes.RevenueProof.UNKNOWN,movement,(p,t)->false,null,0,null,0,movement),Set.of(Mode.WALK),32);
   long raw=tripA.due()+1000;rt.enableDriverPosts(()->raw,1000);pose(va,originA,0);tick(port,va);
   until(rt,()->!rt.lane.metrics().inFlight()&&rt.root.trips.trip(idA).isEmpty());ok(rt.root.people.require(idA).anchor().equals(originA.id())&&d.metrics().tripArrivals()>0,"ordinary runtime Post consumes original actual arrival without fixture completion");
   System.out.println("NATIVE_WALKING_API_DOUBLE_PASS checks="+checks+" actual_minecraft=NOT_RUN");
  }finally{rt.stop();}
  if(args.length>0)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]),StandardCopyOption.REPLACE_EXISTING);
  }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
