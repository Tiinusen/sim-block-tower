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
public final class NativeScaffoldAccessAudit {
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
   var a=new Node(id(303),tower,c(2002,66,2022),NodeKind.INTERIOR);var b=new Node(id(304),tower,c(2006,66,2022),NodeKind.INTERIOR);var e=new Edge(id(305),a.id(),b.id(),Mode.WALK,1,1,true);
   run(rt,()->rt.root.routes.planNode(a));run(rt,()->rt.root.routes.planNode(b));run(rt,()->rt.root.routes.planEdge(e));var reverse=new Edge(id(310),b.id(),a.id(),Mode.WALK,1,1,true);run(rt,()->rt.root.routes.planEdge(reverse));
   var target=c(2006,67,2023);var section=new Section(id(306),tower,Kind.ROOM,Policy.STRICT,List.of(new Spec(target,"stone",List.of())));run(rt,()->rt.root.builds.planRegister(section));
   var nativeSupport=new Blocks.Block("model_temporary_scaffold").defaultBlockState();var access=rt.installScaffoldAccess(nativeSupport,List.of(new NativeScaffoldAccess.Span(e.id()),new NativeScaffoldAccess.Span(reverse.id())));
   for(int x:List.of(2002,2006))server.level.setBlock(pos(c(x,65,2022)),Blocks.STONE_BRICKS.defaultBlockState(),3);
   posts(rt);var builder=id(307);var p=run(rt,()->rt.root.people.planCreate(builder,"Builder",Depth.PERSISTENT,a.id()));
   var employed=run(rt,()->rt.root.people.planEmployment(builder,p.revision(),new Job(Employment.TOWER,tower,"BUILDER")));
   var v=new Villager(EntityTypes.VILLAGER,server.level);var reserved=run(rt,()->rt.root.people.planReserveBody(builder,employed.revision(),v.getUUID(),BODY_FIXTURE));v.getPersistentData().putString(NativeStationPresence.BINDING_KEY,NativeStationPresence.bindingMarker(rt.root.saveIdentity.identity().orElseThrow(),builder,reserved.body().generation()));server.level.bodies.add(v);v.setNoAi(true);v.setPos(2002.5,66,2022.5);v.ground=true;run(rt,()->rt.root.people.planConfirmBody(builder,reserved.body().generation(),v.getUUID(),BODY_FIXTURE));
   var sites=new WorksiteBook.SitePort(){public Optional<UUID> candidate(Person p,Task t){return Optional.of(b.id());}public boolean clear(Person p,WorksiteBook.Mandate m){return true;}};
   run(rt,()->rt.root.worksites.planAssign(builder,tower,section.id(),target,b.id(),Set.of(Mode.WALK),32,sites));
   var action=rt.root.trips.action(builder).orElseThrow();
   var first=c(2003,65,2022);var second=c(2004,65,2022);var third=c(2005,65,2022);
   // Unregistered raw scaffold writes never borrow the special palette.
   expect(rt.port.preflight(new MutationIntent(new OperationId(id(309)),tower,first,0,"air","scaffold"),rt.port.observe(first))==WorldCellsPort.WriteReadiness.WAIT_PERMISSION,"raw palette cannot authorize support");
   expect(!movement.arrived(action,b),"no early arrival");
   for(int i=0;i<30&&rt.root.scaffolds.activeAt(first).isEmpty();i++){tick(presence,v);idle(rt);}
   expect(rt.root.scaffolds.activeAt(first).isPresent()&&rt.root.scaffolds.activeAt(second).isEmpty()&&rt.root.scaffolds.activeAt(third).isEmpty(),"first JIT need only");
   expect(server.level.getBlockState(pos(first)).isAir(),"reservation not physical support");
   int initialMoves=v.motionCalls;tick(presence,v);idle(rt);expect(v.motionCalls==initialMoves,"no motion before actual readback");
   for(int i=0;i<16&&rt.root.scaffolds.activeAt(first).orElseThrow().state()!=State.SUPPORTED;i++)lifecycle(rt,access);
   expect(rt.root.scaffolds.activeAt(first).orElseThrow().state()==State.SUPPORTED&&server.level.getBlockState(pos(first)).equals(nativeSupport),"first physical original support via gateway");
   expect(rt.root.scaffolds.activeAt(second).isEmpty(),"no bulk deployment");
   // Foreign block in the next cell cannot be cleared/adopted by the route.
   server.level.setBlock(pos(second),Blocks.OAK_PLANKS.defaultBlockState(),3);
   for(int i=0;i<30;i++){tick(presence,v);idle(rt);lifecycle(rt,access);}
   expect(rt.root.scaffolds.activeAt(second).isEmpty()&&server.level.getBlockState(pos(second)).is(Blocks.OAK_PLANKS),"foreign support untouched");
   expect(v.noGravity&&!movement.arrived(action,b)&&rt.root.scaffolds.activeAt(first).orElseThrow().users().containsKey(builder),"blocked crossing retains body and lease");
   double stalled=v.getBoundingBox().maxX;tick(presence,v);idle(rt);expect(Math.abs(v.getBoundingBox().maxX-stalled)<.00001,"stable obstacle no movement");
   server.level.setBlock(pos(second),Blocks.AIR.defaultBlockState(),3);
   // A loaded foreign body also blocks the next movement. No support ownership for that body.
   var foreign=new Entity();foreign.box=new AABB(2004.2,66,2022.2,2004.8,67.8,2022.8);server.level.bodies.add(foreign);
   tick(presence,v);idle(rt);expect(rt.root.scaffolds.activeAt(second).isEmpty(),"foreign body blocks next step");server.level.bodies.remove(foreign);
   for(int i=0;i<160&&!movement.arrived(action,b);i++){tick(presence,v);idle(rt);lifecycle(rt,access);}
   expect(movement.arrived(action,b)&&!v.noGravity&&v.motionCalls>20,"same actual model body reaches solid endpoint without teleport");
   for(var base:List.of(first,second,third))expect(rt.root.scaffolds.activeAt(base).orElseThrow().users().containsKey(builder),"lease retained until durable arrival");
   long due=rt.root.trips.trip(builder).orElseThrow().due();NativeLiftAccessAudit.advance(rt,due);expect(run(rt,()->rt.root.trips.planPhysicalArrival(action,movement)).status()==Status.ARRIVED,"existing trip owner commits arrival");
   expect(rt.root.people.require(builder).anchor().equals(b.id())&&rt.root.people.require(builder).body().entity().equals(v.getUUID()),"same person and body");
   var block=new Entity();block.box=new AABB(2004.2,66,2022.2,2004.8,67.8,2022.8);server.level.bodies.add(block);
   for(int i=0;i<30;i++)lifecycle(rt,access);
   expect(rt.root.scaffolds.activeAt(first).isEmpty()&&rt.root.scaffolds.activeAt(third).isEmpty(),"other support sections retire progressively");
   expect(rt.root.scaffolds.activeAt(second).isPresent()&&rt.root.scaffolds.activeAt(second).orElseThrow().users().isEmpty()&&server.level.getBlockState(pos(second)).equals(nativeSupport),"actual foreign body prevents retirement");
   server.level.bodies.remove(block);for(int i=0;i<16&&rt.root.scaffolds.activeCount()>0;i++)lifecycle(rt,access);
   expect(rt.root.scaffolds.activeCount()==0&&List.of(first,second,third).stream().allMatch(base->server.level.getBlockState(pos(base)).isAir()),"no residual scaffold after physical clearance");
   expect(rt.root.world.cellState(first).orElseThrow().expected().equals("air"),"gateway readback owns cleanup");
   // New legitimate worksite and reverse edge. Abort while actually on the span.
   var held=rt.root.worksites.mandate(builder).orElseThrow();expect(run(rt,()->rt.root.worksites.planRelease(held,sites)),"prior mandate released at safe anchor");
   var backTarget=c(2002,67,2023);var backSection=new Section(id(311),tower,Kind.ROOM,Policy.STRICT,List.of(new Spec(backTarget,"stone",List.of())));run(rt,()->rt.root.builds.planRegister(backSection));
   var backSites=new WorksiteBook.SitePort(){public Optional<UUID> candidate(Person p,Task t){return Optional.of(a.id());}public boolean clear(Person p,WorksiteBook.Mandate m){return movement.safeAt(p,rt.root.routes.node(p.anchor()).orElseThrow());}};
   run(rt,()->rt.root.worksites.planAssign(builder,tower,backSection.id(),backTarget,a.id(),Set.of(Mode.WALK),32,backSites));var backTrip=rt.root.trips.trip(builder).orElseThrow();
   for(int i=0;i<180&&v.getBoundingBox().maxX>2003.85;i++){tick(presence,v);idle(rt);lifecycle(rt,access);}
   expect(v.getBoundingBox().maxX<2003.86&&v.noGravity&&rt.root.scaffolds.activeCount()==3,"abort midspan after actual JIT deployment");
   run(rt,()->rt.root.routes.planChange(reverse.id(),reverse.revision(),reverse.duration(),false));
   // From here use the ordinary driver for recovery, support lifecycle and actual arrival proof.
   var d=rt.root.driver(new com.simblocktower.foundation.SimulationDriver.Ports(s->false,(o,person,t)->com.simblocktower.foundation.business.CashTypes.RevenueProof.UNKNOWN,movement,(person,t)->false,null,0,null,0,movement),Set.of(Mode.WALK),32,null,0,null,access.ports(8));
   long[] clock={backTrip.due()+1000};rt.enableDriverPosts(()->clock[0],1000);
   // A foreign body occupies the return platform while the driver clears vacated supports.
   var returnBlocker=new Entity();returnBlocker.box=new AABB(2006.2,66,2022.2,2006.8,67.8,2022.8);server.level.bodies.add(returnBlocker);
   boolean retiredDuringReturn=false;boolean safe=false;for(int i=0;i<2500;i++){
    tick(presence,v);clock[0]++;rt.post();Thread.sleep(1);
    if(!rt.lane.metrics().inFlight()){
     safe=rt.root.trips.safeOrigin(backTrip,movement);
     if(!safe&&rt.root.scaffolds.activeCount()<3&&!retiredDuringReturn){retiredDuringReturn=true;server.level.bodies.remove(returnBlocker);}
     if(safe&&rt.root.scaffolds.activeCount()==0)break;
    }
   }
   expect(safe&&!v.noGravity&&rt.root.people.require(builder).anchor().equals(b.id()),"changed reverse edge returns original body to real safe origin");
   expect(retiredDuringReturn&&rt.root.scaffolds.activeCount()==0,"progressive cleanup occurs DURING retreat via ordinary driver");
   expect(rt.root.trips.trip(builder).filter(backTrip::equals).isPresent(),"no invented arrival or cancelled trip without owner");
   expect(d.scaffoldMetrics().progressed()>0&&List.of(first,second,third).stream().allMatch(base->server.level.getBlockState(pos(base)).isAir()),"ordinary Post owns physical lifecycle");
   System.out.println("NATIVE_SCAFFOLD_ACCESS_API_DOUBLE_PASS checks="+checks+" original_supports=6 movement_calls="+v.motionCalls+" progressive_retreat="+retiredDuringReturn+" actual_minecraft=NOT_RUN");
  }finally{rt.stop();}if(args.length>0)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]),StandardCopyOption.REPLACE_EXISTING);
  }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
