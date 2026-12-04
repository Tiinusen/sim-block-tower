package com.simblocktower.k3;

import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.world.*;
import com.simblocktower.neoforge.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import java.nio.file.*;
import java.util.*;
import static com.simblocktower.k3.NativeCabinReadbackAudit.*;

/** Actual production crew/Fleet/gateway commands, API-double bodies, blocks and timing. */
public final class NativeShaftWorkAudit {
 static int checks;
 static void expect(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static CellKey c(int x,int y,int z){return new CellKey(DIM,x,y,z);}
 static CrewDispatch.Selection step(ServerFoundationRuntime rt,UUID b,TowerId tower,SimulationDriver.CrewPorts ports)throws Exception{
   return run(rt,()->rt.root.crewDispatch.planRoutedStep(b,tower,8,100,ports.world(),ports.access(),ports.worksite(),ports.readiness(),ports.locations(),Set.of(Mode.WALK),32));
 }
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-shaft-work-model-");
  try{var rt=ServerFoundationRuntime.openBound(server,i->true,real->real);try{
   var fixture=new K3OfficeFixture(rt,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var probe=new K3RoomProbe(null,null);CombinedStorageBatchAudit.field(probe,"rt",rt);fixture.enqueue(probe,true);CombinedStorageBatchAudit.run(probe,rt);
   var presence=rt.installStationPresence(List.of(fixture.readback.profile()));var movement=rt.installMovement();
   var tower=new TowerId(id(430));var owner=new Actor(id(431),false);var host=new Actor(id(432),true);
   run(rt,()->rt.root.towers.planIssue(host,tower.value(),owner.player()));run(rt,()->rt.root.towers.planPlace(owner,tower.value(),0,"Shaft work fixture",new Placement(c(2000,64,2009),Facing.NORTH,new Template(24,24,5,10),new HeightLimits(-64,320))));run(rt,()->rt.root.floors.planRegister(tower,1));
   var a=new Node(id(433),tower,c(2002,64,2022),NodeKind.INTERIOR);var b=new Node(id(434),tower,c(2002,69,2022),NodeKind.INTERIOR);var platform=new Node(id(435),tower,c(2004,69,2010),NodeKind.INTERIOR);
   for(var n:List.of(a,b,platform))run(rt,()->rt.root.routes.planNode(n));var service=new Service(id(436),tower,Profile.STANDARD,2,1,60,List.of(new Station(a.id(),64),new Station(b.id(),69)));var layout=new Layout(DIM,2000,2009,Axis.Z_POS,4,5,VerticalReference.STANDING_FEET);run(rt,()->rt.root.lifts.planRegister(service,id(437),a.id(),layout,(s,l,x,i)->true));
   var target=c(2003,69,2010);var second=c(2003,70,2010);var section=new Section(id(438),tower,Kind.SHELL,Policy.STRICT,List.of(new Spec(target,"stone",List.of())));run(rt,()->rt.root.builds.planRegister(section));
   var door=StationDoor.shape(service,layout,b.id(),false);var keys=new LinkedHashSet<CellKey>();for(var e:door.leaves().entrySet()){server.level.setBlock(pos(e.getKey()),NativeCabinReadbackAudit.door(e.getValue()),3);keys.add(e.getKey());}
   for(var f:door.supports()){server.level.setBlock(pos(f),Blocks.STONE_BRICKS.defaultBlockState(),3);keys.add(f);}
   var floor=c(2004,68,2010);server.level.setBlock(pos(floor),Blocks.STONE_BRICKS.defaultBlockState(),3);keys.addAll(List.of(floor,platform.anchor(),c(2004,70,2010),target,second));
   try(var lease=rt.port.retainAll(keys);var access=rt.openShaftWorkAccess(service.id(),List.of(new NativeShaftWorkAccess.Site(b.id(),target,platform.id()),new NativeShaftWorkAccess.Site(b.id(),second,platform.id())))){
    posts(rt);for(var k:keys){var value=rt.port.observe(k).fingerprint();expect(run(rt,()->rt.root.world.planClaim(k,tower,value,rt.port)).code()==WorldMutationGateway.Code.ACCEPTED,"fixture claims "+k);}
    var builder=id(439);var p=run(rt,()->rt.root.people.planCreate(builder,"Builder",Depth.PERSISTENT,platform.id()));var employed=run(rt,()->rt.root.people.planEmployment(builder,p.revision(),new Job(Employment.TOWER,tower,"BUILDER")));
    var v=new Villager(EntityTypes.VILLAGER,server.level);var reserved=run(rt,()->rt.root.people.planReserveBody(builder,employed.revision(),v.getUUID(),BODY_FIXTURE));v.getPersistentData().putString(NativeStationPresence.BINDING_KEY,NativeStationPresence.bindingMarker(rt.root.saveIdentity.identity().orElseThrow(),builder,reserved.body().generation()));server.level.bodies.add(v);v.setNoAi(true);NativeLiftAccessAudit.pose(v,platform.anchor());run(rt,()->rt.root.people.planConfirmBody(builder,reserved.body().generation(),v.getUUID(),BODY_FIXTURE));presence.movementTick(new EntityTickEvent.Pre(v));
    expect(movement.safeAt(rt.root.people.require(builder),platform),"same bound body physically at safe adjacent anchor");
    var baseSites=new WorksiteBook.SitePort(){public Optional<UUID> candidate(Person p,Task t){return Optional.empty();}public boolean clear(Person p,WorksiteBook.Mandate m){return false;}};
    var ports=access.ports(new SimulationDriver.CrewPorts(rt.port,(w,o)->CellWorkDriver.Access.ALLOW,(p0,t)->false,(p0,t)->true,1,8,100,baseSites));
    var m=run(rt,()->rt.root.worksites.planAssign(builder,tower,section.id(),target,platform.id(),Set.of(Mode.WALK),32,ports.locations()));
    var blocker=new Entity();blocker.box=new AABB(target.x()+.1,target.y(),target.z()+.1,target.x()+.9,target.y()+1.8,target.z()+.9);server.level.bodies.add(blocker);
    long seq=rt.root.sequence();expect(step(rt,builder,tower,ports).step().reason().equals("WAIT_SHAFT_WORK_CLEARANCE")&&rt.root.sequence()==seq,"real modeled body blocks grant without durable retry");
    expect(rt.root.lifts.health(service.id(),b.id()).condition()==LiftHealth.Condition.READY,"failed attempt does not close station");server.level.bodies.remove(blocker);
    expect(step(rt,builder,tower,ports).step().reason().equals("SHAFT_WORK_GRANTED"),"existing routed crew obtains durable exact permit");
    var op=rt.root.builds.task(section.id(),target).orElseThrow().work().operation();expect(rt.root.lifts.workPermit(op).orElseThrow().stationManaged(),"same original work operation");
    expect(!run(rt,()->rt.root.worksites.planRelease(m,ports.locations())),"cannot abandon site while protected access retained");
    long writes=rt.port.writes();server.level.bodies.add(blocker);for(int i=0;i<5;i++)step(rt,builder,tower,ports);expect(rt.port.writes()==writes,"body entering after grant cannot be written through");server.level.bodies.remove(blocker);
    for(int i=0;i<15&&rt.root.builds.task(section.id(),target).orElseThrow().state()!=State.VERIFIED;i++){var r=step(rt,builder,tower,ports);System.out.println("SHAFT_WORK_STEP "+r.step());}
    expect(rt.root.builds.task(section.id(),target).orElseThrow().state()==State.VERIFIED&&rt.port.writes()==writes+1&&server.level.getBlockState(pos(target)).is(Blocks.STONE_BRICKS),"one actual adapter effect and verified task");
    server.level.bodies.add(blocker);expect(step(rt,builder,tower,ports).step().reason().equals("WAIT_SHAFT_WORK_RESTORE"),"no re-open while body occupies work scope");server.level.bodies.remove(blocker);
    expect(step(rt,builder,tower,ports).step().reason().equals("SHAFT_WORK_RELEASED"),"actual closed door, solid wall and body clearance release managed permit");
    expect(rt.root.lifts.health(service.id(),b.id()).condition()==LiftHealth.Condition.READY&&rt.root.lifts.workPermit(op).isEmpty(),"station re-enabled and protected authority removed");
    expect(step(rt,builder,tower,ports).step().reason().equals("WORKSITE_RELEASED")&&rt.root.worksites.mandate(builder).isEmpty(),"same routed command releases worksite after shaft permit");
    expect(rt.root.people.require(builder).body().entity().equals(v.getUUID())&&movement.safeAt(rt.root.people.require(builder),platform),"same worker never teleported inside shaft");
    var secondSection=new Section(id(440),tower,Kind.SHELL,Policy.STRICT,List.of(new Spec(second,"stone",List.of())));run(rt,()->rt.root.builds.planRegister(secondSection));
    var driver=rt.root.driver(new SimulationDriver.Ports(x->false,(o,p0,t)->com.simblocktower.foundation.business.CashTypes.RevenueProof.UNKNOWN,movement,(p0,t)->false,null,0,null,0,movement),Set.of(Mode.WALK),32,null,0,ports);
    long[] clock={rt.root.calendar.state().orElseThrow().cursor()+1};rt.enableDriverPosts(()->clock[0],1000);
    boolean done=false;for(int i=0;i<2000;i++){clock[0]++;presence.movementTick(new EntityTickEvent.Pre(v));rt.post();Thread.sleep(1);if(!rt.lane.metrics().inFlight()&&rt.root.builds.task(secondSection.id(),second).orElseThrow().state()==State.VERIFIED&&rt.root.worksites.mandate(builder).isEmpty()){done=true;break;}}
    expect(done&&rt.port.writes()==writes+2&&server.level.getBlockState(pos(second)).is(Blocks.STONE_BRICKS),"ordinary Post driver chooses and completes second legitimate fixture side-wall task");
    expect(rt.root.lifts.health(service.id(),b.id()).condition()==LiftHealth.Condition.READY&&rt.root.lifts.managedWorkAt(second).isEmpty(),"driver releases exact shaft and worksite authority");
    System.out.println("NATIVE_SHAFT_SIDE_WORK_API_DOUBLE_PASS checks="+checks+" original_writes=2 ordinary_post=true actual_minecraft=NOT_RUN");
   }
  }finally{rt.stop();}if(args.length>0)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]),StandardCopyOption.REPLACE_EXISTING);
  }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
