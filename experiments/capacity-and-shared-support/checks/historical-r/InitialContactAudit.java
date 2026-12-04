package com.simblocktower.k3;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.neoforge.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import java.nio.file.*;
import java.util.*;
/** Model only: explicit collision reply for a NoAI body on the original spawn floor. */
public final class InitialContactAudit {
 static int checks;
 static void ok(boolean v,String why){checks++;if(!v)throw new AssertionError(why);}
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-contact-");
  try{var rt=ServerFoundationRuntime.openBound(server,i->false,real->real);try{
   var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var probe=new K3RoomProbe(null,null);CombinedStorageBatchAudit.field(probe,"rt",rt);a.enqueue(probe,true);CombinedStorageBatchAudit.run(probe,rt);
   var port=rt.installStationPresence(List.of(a.readback.profile()));var origin=a.layout.profile().nodes().getFirst().id();var destination=a.layout.office().anchor();
   var id=NativeStationPresenceAudit.run(rt,()->rt.root.population.planVisitorArrival("Native contact",origin,destination,destination,Set.of(Mode.WALK),32));
   var request=port.requestInitialBody(id).orElseThrow();NativeInitialBodyAudit.until(rt,()->request.state()==NativeStationPresence.SpawnState.CREATED);
   var v=(Villager)server.level.getEntity(request.entity());var c=rt.root.routes.node(origin).orElseThrow().anchor();var support=new BlockPos(c.x(),c.y()-1,c.z());var before=server.level.getBlockState(support);
   ok(v.isNoAi()&&!v.onGround()&&v.motionCalls==0,"fresh NoAI ungrounded");v.contactFloor=(double)c.y();server.level.setBlock(support,Blocks.AIR.defaultBlockState(),3);
   for(int i=0;i<20;i++)rt.post();ok(v.motionCalls==0&&!v.onGround()&&rt.root.people.require(id).body().state()==BodyState.RESERVED,"no probe/ACK without verified support");
   server.level.setBlock(support,before,3);NativeInitialBodyAudit.until(rt,()->request.state()==NativeStationPresence.SpawnState.ACTIVE);
   ok(v.motionCalls==1&&v.onGround()&&v.isNoAi()&&v.getBoundingBox().minY==c.y(),"one actual collision call, no displacement or AI wake in model");
   var person=rt.root.people.require(id);ok(person.body().entity().equals(request.entity())&&rt.root.people.authorizes(id,v.getUUID(),person.body().generation()),"same original body, durable confirmation");
   ok(rt.root.trips.trip(id).orElseThrow().index()==0,"no fabricated route completion");
   for(int i=0;i<20;i++)rt.post();ok(v.motionCalls==1,"no unnecessary repeat after confirmation");
   System.out.println("INITIAL_CONTACT_MODEL_PASS checks="+checks);
  }finally{rt.stop();}}finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
