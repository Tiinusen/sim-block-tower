package com.simblocktower.k3;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.LiftFleet.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.*;
import com.simblocktower.foundation.lift.CabinGeometry.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.world.*;
import com.simblocktower.neoforge.*;
import static com.simblocktower.foundation.world.WorldMutationGateway.Code.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import java.nio.file.*;
import java.util.*;
import static com.simblocktower.k3.NativeCabinReadbackAudit.*;
import static com.simblocktower.k3.NativeLiftAccessAudit.*;

/** New physical integration only: real Fleet, Gateway, NativeLiftAccess and model world.
 * Reuses existing A3-derived movement/door candidate. No actual Minecraft acceptance. */
public final class NativeDockLifecycleAudit {
 static int checks;
 static final UUID FIRST=id(5),SECOND=id(6);
 static void check(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static Car car(ServerFoundationRuntime rt,UUID id){return rt.root.lifts.car(id).orElseThrow();}
 static Action action(ServerFoundationRuntime rt,UUID id){return rt.root.lifts.action(id).orElseThrow();}
 static Result step(ServerFoundationRuntime rt,LiftStepper.Ports ports,UUID id)throws Exception{return run(rt,()->rt.root.liftStepper.planCar(id,ports));}
 static void phase(ServerFoundationRuntime rt,LiftStepper.Ports ports,UUID id,Phase desired,int budget)throws Exception{
  for(int i=0;i<budget&&car(rt,id).phase()!=desired;i++){var r=step(rt,ports,id);if(r.outcome()==Outcome.BLOCKED)throw new AssertionError("phase "+car(rt,id).phase()+" -> "+desired+" blocked "+r);}
  check(car(rt,id).phase()==desired,"bounded phase "+desired);
 }
 static void boarding(ServerFoundationRuntime rt,LiftStepper.Ports ports,NativeStationPresence presence,UUID id,Villager v)throws Exception{
  check(step(rt,ports,id).outcome()==Outcome.PROGRESSED,"dispatch to open dock");phase(rt,ports,id,Phase.BOARD,8);
  check(step(rt,ports,id).outcome()==Outcome.PROGRESSED,"offer existing original ticket");
  reach(presence,v,grant(presence,v));reach(presence,v,grant(presence,v));
  check(step(rt,ports,id).outcome()==Outcome.PROGRESSED,"actual modeled full body boarding");
  advance(rt,car(rt,id).due());phase(rt,ports,id,Phase.IDLE,8);
 }
 static void ride(ServerFoundationRuntime rt,LiftStepper.Ports ports,NativeStationPresence presence,UUID id,Villager v)throws Exception{
  check(step(rt,ports,id).outcome()==Outcome.PROGRESSED&&car(rt,id).phase()==Phase.MOVING,"departure only after dock release");
  advance(rt,car(rt,id).due()+10);phase(rt,ports,id,Phase.ALIGHT,100);
  reach(presence,v,grant(presence,v));reach(presence,v,grant(presence,v));
  check(step(rt,ports,id).outcome()==Outcome.PROGRESSED,"observed actual modeled egress");
  advance(rt,car(rt,id).due());phase(rt,ports,id,Phase.IDLE,8);
 }
 static void queue(ServerFoundationRuntime rt,LiftStepper.Ports ports,NativeStationPresence presence,UUID p,Villager v)throws Exception{
  check(run(rt,()->rt.root.liftStepper.planAdmission(p,ports)).outcome()==Outcome.PROGRESSED,"actual modeled queue admission");reach(presence,v,grant(presence,v));
 }
 static void shape(ServerFoundationRuntime rt,Map<CellKey,String> expected){check(expected.entrySet().stream().allMatch(e->e.getValue().equals(rt.port.observe(e.getKey()).fingerprint())),"exact full dock state");}
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-dock-lifecycle-");
  try{var rt=ServerFoundationRuntime.openBound(server,i->true,real->real);try{
   var fixture=new K3OfficeFixture(rt,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var probe=new K3RoomProbe(null,null);CombinedStorageBatchAudit.field(probe,"rt",rt);fixture.enqueue(probe,true);CombinedStorageBatchAudit.run(probe,rt);
   var presence=rt.installStationPresence(List.of(fixture.readback.profile()));var movement=rt.installMovement();
   var owner=new Actor(id(2),false);var host=new Actor(id(1),true);var tower=new TowerId(id(3));run(rt,()->rt.root.towers.planIssue(host,tower.value(),owner.player()));run(rt,()->rt.root.towers.planPlace(owner,tower.value(),0,"Dock lifecycle fixture",new Placement(cell(2000,64,2009),Facing.NORTH,new Template(24,24,5,10),new HeightLimits(-64,320))));run(rt,()->rt.root.floors.planRegister(tower,1));
   var a=new Node(id(10),tower,cell(2002,64,2022),NodeKind.INTERIOR);var b=new Node(id(11),tower,cell(2002,69,2022),NodeKind.INTERIOR);run(rt,()->rt.root.routes.planNode(a));run(rt,()->rt.root.routes.planNode(b));run(rt,()->rt.root.routes.planEdge(new Edge(id(13),a.id(),b.id(),Mode.LIFT,1,1,true)));run(rt,()->rt.root.routes.planEdge(new Edge(id(15),b.id(),a.id(),Mode.LIFT,1,1,true)));
   var service=new Service(id(4),tower,Profile.STANDARD,2,1,60,List.of(new Station(a.id(),64),new Station(b.id(),69)));var layout=new Layout(DIM,2000,2009,Axis.Z_POS,4,5,VerticalReference.STANDING_FEET);var palette=new Palette("iron","iron","glass");
   run(rt,()->rt.root.lifts.planRegister(service,FIRST,a.id(),layout,(s,l,c,i)->true));run(rt,()->rt.root.lifts.planAddCar(service.id(),SECOND,b.id(),(s,l,c,i)->true));
   var sa=station(a);var sb=station(b);var keys=new LinkedHashSet<CellKey>();
   for(var from:List.of(a,b)){var to=from.equals(a)?b:a;var pose=new Pose(from.anchor().y(),8);var trip=new Car(FIRST,service.id(),from.id(),to.id(),com.simblocktower.foundation.lift.LiftTypes.Direction.between(from.anchor().y(),to.anchor().y()),Phase.MOVING,1,0);while(true){var n=CabinGeometry.step(service,layout,trip,pose,palette);if(n.isEmpty())break;keys.addAll(n.get().expected().keySet());pose=n.get().after().pose();}}
   var upper=CabinGeometry.dockCells(service,layout,b.id(),palette,true);var absent=CabinGeometry.dockCells(service,layout,b.id(),palette,false);paint(server.level,CabinGeometry.dockCells(service,layout,a.id(),palette,true));paint(server.level,upper);
   for(var s:List.of(sa,sb)){
    var d=StationDoor.shape(service,layout,s.station(),false);for(var e:d.leaves().entrySet()){server.level.setBlock(pos(e.getKey()),door(e.getValue()),3);keys.add(e.getKey());}for(var c:d.supports()){server.level.setBlock(pos(c),Blocks.STONE_BRICKS.defaultBlockState(),3);keys.add(c);}
    for(var c:s.walk()){var floor=cell(c.x(),c.y()-1,c.z());server.level.setBlock(pos(floor),Blocks.STONE_BRICKS.defaultBlockState(),3);keys.addAll(List.of(floor,c,cell(c.x(),c.y()+1,c.z())));}
   }
   try(var lease=rt.port.retainAll(keys);var access=rt.openLiftAccess(service.id(),palette,List.of(sa,sb))){posts(rt);for(var k:keys){var value=rt.port.observe(k).fingerprint();if(run(rt,()->rt.root.world.planClaim(k,tower,value,rt.port)).code()!=ACCEPTED)throw new AssertionError("fixture claim "+k);}
    var ports=access.ports(ACCESS);check(step(rt,ports,FIRST).outcome()==Outcome.PROGRESSED&&step(rt,ports,SECOND).outcome()==Outcome.PROGRESSED,"both independently reconciled");
    long writes=rt.port.writes();check(step(rt,ports,SECOND).outcome()==Outcome.NO_DEMAND&&rt.port.writes()==writes&&rt.root.dockLifecycleGroup(action(rt,SECOND),palette,false).isEmpty(),"no idle eviction or fake lifecycle authority");shape(rt,upper);
    var v=rider(rt,server,a,b,id(12));queue(rt,ports,presence,id(12),v);boarding(rt,ports,presence,FIRST,v);
    check(step(rt,ports,FIRST).reason().equals("DEMAND_PARKING_STARTED")&&car(rt,SECOND).phase()==Phase.PARKING,"real occupied-dock demand");
    var parking=action(rt,SECOND);var op=CabinGeometry.lifecycleId(parking);check(rt.root.lifts.envelope(SECOND).size()==1,"dock still reserved");writes=rt.port.writes();
    var observer=new Villager(EntityTypes.VILLAGER,server.level);pose(observer,cell(2001,73,2018));server.level.bodies.add(observer); // Feet exactly on top of existing roof.
    for(int i=0;i<5;i++)step(rt,ports,SECOND);
    check(rt.port.writes()==writes&&rt.root.world.group(op).isEmpty(),"standing on roof blocks removal before durable attempt");
    check(step(rt,ports,FIRST).outcome()==Outcome.BLOCKED,"requester cannot enter uncleared dock");
    server.level.bodies.remove(observer);
    check(step(rt,ports,SECOND).reason().equals("GROUP_ATTEMPT_DURABLE"),"same original prepared after clearance");
    pose(observer,cell(2001,69,2018));server.level.bodies.add(observer); // New body after ACK.
    check(step(rt,ports,SECOND).reason().equals("GROUP_LATE_WAIT_NO_WRITE")&&rt.root.world.group(op).orElseThrow().phase()==WorldMutationGateway.Phase.PREPARED&&rt.port.writes()==writes,"late body no write, no release");
    server.level.bodies.remove(observer);
    check(step(rt,ports,SECOND).reason().equals("GROUP_ATTEMPT_DURABLE"),"retry same original");
    check(step(rt,ports,SECOND).reason().equals("GROUP_PHYSICAL_READBACK_CONFIRMED"),"whole original removal verified");shape(rt,absent);
    check(car(rt,SECOND).phase()==Phase.PARKING&&rt.root.lifts.envelope(SECOND).size()==1&&step(rt,ports,FIRST).outcome()==Outcome.BLOCKED,"physical receipt alone not dock release");
    check(step(rt,ports,SECOND).outcome()==Outcome.PROGRESSED&&car(rt,SECOND).phase()==Phase.DORMANT&&rt.root.lifts.envelope(SECOND).isEmpty(),"verified release exact car ID");
    ride(rt,ports,presence,FIRST,v);check(rt.root.people.require(id(12)).anchor().equals(b.id()),"arrival into released dock");
    run(rt,()->rt.root.trips.planStart(id(12),rt.root.people.require(id(12)).revision(),a.id(),Set.of(Mode.LIFT),32));queue(rt,ports,presence,id(12),v);
    check(step(rt,ports,SECOND).outcome()==Outcome.BLOCKED,"dormant cannot restore while first car occupies dock");
    boarding(rt,ports,presence,FIRST,v);ride(rt,ports,presence,FIRST,v);shape(rt,absent);
    // Real next WALK grant clears the first rider from the shared egress before the next arrival.
    var onward=new Node(id(16),tower,cell(2005,64,2025),NodeKind.INTERIOR);
    run(rt,()->rt.root.routes.planNode(onward));run(rt,()->rt.root.routes.planEdge(new Edge(id(17),a.id(),onward.id(),Mode.WALK,1,1,true)));
    run(rt,()->rt.root.trips.planStart(id(12),rt.root.people.require(id(12)).revision(),onward.id(),Set.of(Mode.WALK),32));
    reach(presence,v,grant(presence,v));advance(rt,rt.root.trips.trip(id(12)).orElseThrow().due());
    check(run(rt,()->rt.root.trips.planPhysicalArrival(rt.root.trips.action(id(12)).orElseThrow(),movement)).status()==com.simblocktower.foundation.person.TripCoordinator.Status.ARRIVED,"previous rider clears egress on legitimate next leg");
    var returning=rider(rt,server,b,a,id(14));queue(rt,ports,presence,id(14),returning);
    check(step(rt,ports,SECOND).outcome()==Outcome.PROGRESSED&&car(rt,SECOND).phase()==Phase.RESTORING&&rt.root.lifts.envelope(SECOND).size()==1,"fresh demand claims dock before revival");
    var restore=action(rt,SECOND);var restoreId=CabinGeometry.lifecycleId(restore);writes=rt.port.writes();var foreign=upper.entrySet().stream().filter(e->e.getValue().equals("iron")).findFirst().orElseThrow().getKey();
    server.level.setBlock(pos(foreign),Blocks.OBSIDIAN.defaultBlockState(),3);posts(rt);for(int i=0;i<5;i++)step(rt,ports,SECOND);
    check(rt.port.writes()==writes&&rt.root.world.group(restoreId).isEmpty()&&rt.port.observe(foreign).fingerprint().equals("obsidian"),"foreign block never overwritten");
    server.level.setBlock(pos(foreign),Blocks.AIR.defaultBlockState(),3);posts(rt);
    check(step(rt,ports,SECOND).reason().equals("GROUP_ATTEMPT_DURABLE"),"revival original ACK");check(step(rt,ports,SECOND).reason().equals("GROUP_PHYSICAL_READBACK_CONFIRMED"),"full restored car readback");shape(rt,upper);
    check(car(rt,SECOND).phase()==Phase.RESTORING,"before domain commit cannot board");check(step(rt,ports,SECOND).outcome()==Outcome.PROGRESSED&&car(rt,SECOND).phase()==Phase.IDLE&&car(rt,SECOND).id().equals(SECOND),"same identity revival");
    check(rt.root.world.group(op).orElseThrow().phase()==WorldMutationGateway.Phase.VERIFIED&&rt.root.world.group(restoreId).orElseThrow().phase()==WorldMutationGateway.Phase.VERIFIED&&!op.equals(restoreId),"two original receipts, no duplicate car");
    boarding(rt,ports,presence,SECOND,returning);check(step(rt,ports,SECOND).reason().equals("DEMAND_PARKING_STARTED"),"revived car can legitimately carry next rider");phase(rt,ports,FIRST,Phase.DORMANT,8);ride(rt,ports,presence,SECOND,returning);
    check(rt.root.people.require(id(14)).anchor().equals(a.id())&&rt.root.lifts.ticket(id(14)).isEmpty()&&rt.root.lifts.manifest(SECOND).isEmpty(),"revived car completed next actual modeled journey");
    System.out.println("NATIVE_DOCK_LIFECYCLE_API_DOUBLE_PASS checks="+checks+" fixture_claims="+keys.size()+" physical Minecraft=NOT_RUN");
   }
  }finally{rt.stop();}if(args.length>0)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]),StandardCopyOption.REPLACE_EXISTING);
  }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
