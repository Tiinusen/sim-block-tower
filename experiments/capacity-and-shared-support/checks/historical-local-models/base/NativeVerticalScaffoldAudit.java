package com.simblocktower.k3;

import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.construction.ScaffoldSupportRegistry.State;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.person.TripCoordinator.Status;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.world.*;
import com.simblocktower.neoforge.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import java.nio.file.*;
import java.util.*;
import static com.simblocktower.k3.NativeCabinReadbackAudit.*;

/** Production scaffold leases, journal, gateway, movement and actual adapter readback against
 * API doubles. Fixture: registered no-collision block, body binding and initial solid platforms. */
public final class NativeVerticalScaffoldAudit {
 static int checks;
 static void expect(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static CellKey c(int x,int y,int z){return new CellKey(DIM,x,y,z);}
 static void idle(ServerFoundationRuntime rt)throws Exception{long end=System.nanoTime()+10_000_000_000L;while(!rt.lane.idle()){rt.post();if(System.nanoTime()>end)throw new AssertionError("lane timeout");Thread.sleep(1);}}
 static void tick(NativeStationPresence p,Villager v){p.movementTick(new EntityTickEvent.Pre(v));}
 static void lifecycle(ServerFoundationRuntime rt,NativeScaffoldAccess access)throws Exception{var cur=rt.root.scaffolds.nextActive(null);int n=rt.root.scaffolds.activeCount();for(int i=0;i<n&&cur.isPresent();i++){var id=cur.get();run(rt,()->rt.root.scaffoldLifecycle.planStep(id,access.ports(8).ports()));cur=rt.root.scaffolds.nextActive(id);}}
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-scaffold-model-");
  try{var rt=ServerFoundationRuntime.openBound(server,i->true,real->real);try{
   var fixture=new K3OfficeFixture(rt,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var probe=new K3RoomProbe(null,null);CombinedStorageBatchAudit.field(probe,"rt",rt);fixture.enqueue(probe,true);CombinedStorageBatchAudit.run(probe,rt);
   var presence=rt.installStationPresence(List.of(fixture.readback.profile()));var movement=rt.installMovement();
   var tower=new TowerId(id(300));var owner=new Actor(id(301),false);var host=new Actor(id(302),true);
   run(rt,()->rt.root.towers.planIssue(host,tower.value(),owner.player()));run(rt,()->rt.root.towers.planPlace(owner,tower.value(),0,"Scaffold fixture",new Placement(c(2000,64,2009),Facing.NORTH,new Template(24,24,5,10),new HeightLimits(-64,320))));
   var a=new Node(id(303),tower,c(2002,66,2022),NodeKind.INTERIOR);var b=new Node(id(304),tower,c(2002,69,2022),NodeKind.INTERIOR);var e=new Edge(id(305),a.id(),b.id(),Mode.WALK,1,1,true);
   run(rt,()->rt.root.routes.planNode(a));run(rt,()->rt.root.routes.planNode(b));run(rt,()->rt.root.routes.planEdge(e));var reverse=new Edge(id(310),b.id(),a.id(),Mode.WALK,1,1,true);run(rt,()->rt.root.routes.planEdge(reverse));
   run(rt,()->rt.root.floors.planRegister(tower,1));var target=c(2002,70,2023);var section=new Section(id(306),tower,Kind.ROOM,Policy.STRICT,List.of(new Spec(target,"stone",List.of())));run(rt,()->rt.root.builds.planRegister(section));
   var nativeSupport=new Blocks.Block("model_temporary_scaffold").defaultBlockState();var access=rt.installScaffoldAccess(nativeSupport,List.of(new NativeScaffoldAccess.Span(e.id(),c(2003,66,2022)),new NativeScaffoldAccess.Span(reverse.id(),c(2003,69,2022))));
   server.level.setBlock(pos(c(2002,65,2022)),Blocks.STONE_BRICKS.defaultBlockState(),3);server.level.setBlock(pos(c(2002,68,2022)),Blocks.STONE_BRICKS.defaultBlockState(),3);
   posts(rt);var builder=id(307);var p=run(rt,()->rt.root.people.planCreate(builder,"Builder",Depth.PERSISTENT,a.id()));
   var employed=run(rt,()->rt.root.people.planEmployment(builder,p.revision(),new Job(Employment.TOWER,tower,"BUILDER")));
   var v=new Villager(EntityTypes.VILLAGER,server.level);var reserved=run(rt,()->rt.root.people.planReserveBody(builder,employed.revision(),v.getUUID(),BODY_FIXTURE));v.getPersistentData().putString(NativeStationPresence.BINDING_KEY,NativeStationPresence.bindingMarker(rt.root.saveIdentity.identity().orElseThrow(),builder,reserved.body().generation()));server.level.bodies.add(v);v.setNoAi(true);v.setPos(2002.65,66,2022.37);v.ground=true;run(rt,()->rt.root.people.planConfirmBody(builder,reserved.body().generation(),v.getUUID(),BODY_FIXTURE));
   var sites=new WorksiteBook.SitePort(){public Optional<UUID> candidate(Person p,Task t){return Optional.of(b.id());}public boolean clear(Person p,WorksiteBook.Mandate m){return true;}};
   run(rt,()->rt.root.worksites.planAssign(builder,tower,section.id(),target,b.id(),Set.of(Mode.WALK),32,sites));
   v.modelCarrierGroundLoss=true;v.modelSupport=y->{var box=v.getBoundingBox();int x=(int)Math.floor((box.minX+box.maxX)/2),z=(int)Math.floor((box.minZ+box.maxZ)/2);return server.level.getBlockState(pos(c(x,(int)Math.floor(y)-1,z))).is(Blocks.STONE_BRICKS);};
   var action=rt.root.trips.action(builder).orElseThrow();
   var first=c(2003,66,2022);var second=c(2003,67,2022);var third=c(2003,68,2022);var fourth=c(2003,69,2022);var all=List.of(first,second,third,fourth);
   expect(rt.root.scaffolds.activeCount()==0,"no prebuilt column");
   for(int i=0;i<30&&rt.root.scaffolds.activeAt(first).isEmpty();i++){tick(presence,v);idle(rt);}
   expect(rt.root.scaffolds.activeAt(first).isPresent()&&rt.root.scaffolds.activeCount()==1,"first actual JIT need");
   int before=v.motionCalls;tick(presence,v);idle(rt);expect(v.motionCalls==before,"no movement until support readback");
   for(int i=0;i<80&&rt.root.scaffolds.activeAt(second).isEmpty();i++){tick(presence,v);idle(rt);lifecycle(rt,access);}
   expect(rt.root.scaffolds.activeAt(second).isPresent()&&rt.root.scaffolds.activeCount()==2,"next support requested by body at column");
   var blocker=new net.minecraft.world.entity.LivingEntity();blocker.box=new AABB(2003.1,67,2022.1,2003.9,68.9,2022.9);server.level.bodies.add(blocker);
   for(int i=0;i<10;i++){tick(presence,v);idle(rt);lifecycle(rt,access);}
   expect(server.level.getBlockState(pos(second)).isAir()&&rt.root.scaffolds.activeAt(second).orElseThrow().state()==State.REQUESTED,"foreign body denies even passable own support");
   server.level.bodies.remove(blocker);
   for(int i=0;i<16;i++){lifecycle(rt,access);if(rt.root.world.activeOperation(second).flatMap(rt.root.world::operation).filter(o->o.phase()==WorldMutationGateway.Phase.ATTEMPTED).isPresent())break;}
   var op=rt.root.world.activeOperation(second).orElseThrow();expect(rt.root.world.operation(op).orElseThrow().phase()==WorldMutationGateway.Phase.ATTEMPTED,"durable original before physical placement");
   long writes=rt.port.writes();server.level.bodies.add(blocker);lifecycle(rt,access);
   expect(rt.port.writes()==writes&&server.level.getBlockState(pos(second)).isAir()&&rt.root.world.activeOperation(second).filter(op::equals).isPresent(),"late foreign body after ACK denies original without replacement");
   server.level.bodies.remove(blocker);for(int i=0;i<180&&!movement.arrived(action,b);i++){tick(presence,v);idle(rt);lifecycle(rt,access);}
   expect(rt.root.world.operation(op).orElseThrow().phase()==WorldMutationGateway.Phase.VERIFIED,"original support resumes after late body clears");
   expect(movement.arrived(action,b)&&!v.noGravity&&v.onGround()&&v.contactCalls>0,"same body ascends and lands on actual modeled support");
   expect(all.stream().allMatch(base->rt.root.scaffolds.activeAt(base).orElseThrow().users().containsKey(builder)),"all column leases held until durable arrival");
   NativeLiftAccessAudit.advance(rt,rt.root.trips.trip(builder).orElseThrow().due());expect(run(rt,()->rt.root.trips.planPhysicalArrival(action,movement)).status()==Status.ARRIVED,"trip authority commits");
   for(int i=0;i<40&&rt.root.scaffolds.activeCount()>0;i++)lifecycle(rt,access);
   expect(rt.root.scaffolds.activeCount()==0&&all.stream().allMatch(base->server.level.getBlockState(pos(base)).isAir()),"column cleaned after arrival, no residual support");
   var held=rt.root.worksites.mandate(builder).orElseThrow();expect(run(rt,()->rt.root.worksites.planRelease(held,sites)),"release worksite at safe endpoint");
   var backTarget=c(2002,67,2023);var backSection=new Section(id(311),tower,Kind.ROOM,Policy.STRICT,List.of(new Spec(backTarget,"stone",List.of())));run(rt,()->rt.root.builds.planRegister(backSection));
   var backSites=new WorksiteBook.SitePort(){public Optional<UUID> candidate(Person p,Task t){return Optional.of(a.id());}public boolean clear(Person p,WorksiteBook.Mandate m){return movement.safeAt(p,rt.root.routes.node(p.anchor()).orElseThrow());}};
   run(rt,()->rt.root.worksites.planAssign(builder,tower,backSection.id(),backTarget,a.id(),Set.of(Mode.WALK),32,backSites));var backTrip=rt.root.trips.trip(builder).orElseThrow();
   for(int i=0;i<180&&v.getBoundingBox().minY>66.4;i++){tick(presence,v);idle(rt);lifecycle(rt,access);}
   expect(v.getBoundingBox().minY<66.41&&v.noGravity&&rt.root.scaffolds.activeCount()==4,"same body descends on JIT column");
   run(rt,()->rt.root.routes.planChange(reverse.id(),reverse.revision(),reverse.duration(),false));
   var d=rt.root.driver(new com.simblocktower.foundation.SimulationDriver.Ports(s->false,(o,person,t)->com.simblocktower.foundation.business.CashTypes.RevenueProof.UNKNOWN,movement,(person,t)->false,null,0,null,0,movement),Set.of(Mode.WALK),32,null,0,null,access.ports(8));
   long[] clock={backTrip.due()+1000};rt.enableDriverPosts(()->clock[0],1000);
   var returnBlocker=new Entity();returnBlocker.box=new AABB(2002.1,69,2022.1,2002.9,70.9,2022.9);server.level.bodies.add(returnBlocker);
   boolean safe=false;boolean retiredBeforeReturn=false;for(int i=0;i<2500;i++){tick(presence,v);clock[0]++;rt.post();Thread.sleep(1);if(!rt.lane.metrics().inFlight()){safe=rt.root.trips.safeOrigin(backTrip,movement);if(!safe&&rt.root.scaffolds.activeCount()<4&&!retiredBeforeReturn){retiredBeforeReturn=true;server.level.bodies.remove(returnBlocker);}if(safe&&rt.root.scaffolds.activeCount()==0)break;}}
   expect(safe&&!v.noGravity&&v.onGround()&&rt.root.people.require(builder).body().entity().equals(v.getUUID()),"descent abort returns same body to actual safe origin");
   expect(rt.root.scaffolds.activeCount()==0&&all.stream().allMatch(base->server.level.getBlockState(pos(base)).isAir()),"all column leases retired safely");
   expect(retiredBeforeReturn,"retirement of passed vertical segment during retreat");
   expect(rt.root.trips.trip(builder).filter(backTrip::equals).isPresent(),"no invented arrival on retreat");
   System.out.println("NATIVE_VERTICAL_SCAFFOLD_API_DOUBLE_PASS checks="+checks+" ascent=3 descent_abort=true same_body=true retired_before_return="+retiredBeforeReturn+" actual_minecraft=NOT_RUN");
  }finally{rt.stop();}if(args.length>0)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]),StandardCopyOption.REPLACE_EXISTING);
  }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
