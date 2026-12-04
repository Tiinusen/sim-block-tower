package com.simblocktower.k3;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.LiftFleet.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.*;
import com.simblocktower.foundation.lift.CabinGeometry.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.neoforge.*;
import com.simblocktower.foundation.world.*;
import static com.simblocktower.foundation.world.WorldMutationGateway.Code.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import java.nio.file.*;
import java.util.*;
import static com.simblocktower.k3.NativeCabinReadbackAudit.*;

/** Production Fleet, gateway, movement and station proof; fixture initial bodies/blocks,
 * model path and actual observed pose, not native Minecraft navigation/physics. */
public final class NativeLiftAccessAudit {
 static int assertions;
 static void expect(boolean b,String why){assertions++;if(!b)throw new AssertionError(why);}
 static CellKey cell(int x,int y,int z){return new CellKey(DIM,x,y,z);}
 static void pose(Villager v,CellKey c){v.setPos(c.x()+.5,c.y(),c.z()+.5);v.ground=true;}
 static NativeLiftAccess.StationAccess station(Node n){int y=n.anchor().y();var walk=new HashSet<CellKey>();var through=new HashSet<CellKey>();for(int x=2000;x<=2005;x++){through.add(cell(x,y,2023));through.add(cell(x,y,2024));for(int z=2022;z<=2026;z++)walk.add(cell(x,y,z));}return new NativeLiftAccess.StationAccess(n.id(),List.of(cell(2003,y,2025),cell(2004,y,2025)),List.of(cell(2000,y,2026),cell(2001,y,2026)),through,walk);}
 static void advance(ServerFoundationRuntime rt,long tick)throws Exception{long now=rt.root.calendar.state().orElseThrow().cursor();if(tick>now)run(rt,()->rt.root.calendar.planAdvance(tick,1000000,false));}
 static Result step(ServerFoundationRuntime rt,LiftStepper.Ports ports)throws Exception{return run(rt,()->rt.root.liftStepper.planCar(id(5),ports));}
 static Car car(ServerFoundationRuntime rt){return rt.root.lifts.car(id(5)).orElseThrow();}
 static void phase(ServerFoundationRuntime rt,LiftStepper.Ports ports,Phase desired,int budget)throws Exception{for(int i=0;i<budget&&car(rt).phase()!=desired;i++){var r=step(rt,ports);if(r.outcome()==Outcome.BLOCKED)throw new AssertionError("phase "+car(rt).phase()+" -> "+desired+" blocked "+r); }expect(car(rt).phase()==desired,"bounded phase "+desired);}
 static Villager rider(ServerFoundationRuntime rt,MinecraftServer server,Node a,Node b,UUID id)throws Exception{
  var p=run(rt,()->rt.root.people.planCreate(id,"Rider "+id,Depth.PERSISTENT,a.id()));var v=new Villager(EntityTypes.VILLAGER,server.level);var reserved=run(rt,()->rt.root.people.planReserveBody(p.id(),p.revision(),v.getUUID(),BODY_FIXTURE));v.getPersistentData().putString(NativeStationPresence.BINDING_KEY,NativeStationPresence.bindingMarker(rt.root.saveIdentity.identity().orElseThrow(),p.id(),reserved.body().generation()));server.level.bodies.add(v);v.setNoAi(true);pose(v,a.anchor());run(rt,()->rt.root.people.planConfirmBody(p.id(),reserved.body().generation(),v.getUUID(),BODY_FIXTURE));run(rt,()->rt.root.trips.planStart(p.id(),rt.root.people.require(p.id()).revision(),b.id(),Set.of(Mode.LIFT),32));return v;
 }
 static CellKey grant(NativeStationPresence p,Villager v){p.movementTick(new EntityTickEvent.Pre(v));expect(!v.isNoAi()&&v.getNavigation().getPath()!=null,"actual modeled path granted");BlockPos b=v.getNavigation().getPath().getTarget();return cell(b.getX(),b.getY(),b.getZ());}
 static void reach(NativeStationPresence p,Villager v,CellKey c){pose(v,c);p.movementTick(new EntityTickEvent.Pre(v));expect(v.isNoAi(),"actual target stops movement");}
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-lift-access-model-");
  try{var rt=ServerFoundationRuntime.openBound(server,i->true,real->real);try{
   var fixture=new K3OfficeFixture(rt,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var probe=new K3RoomProbe(null,null);CombinedStorageBatchAudit.field(probe,"rt",rt);fixture.enqueue(probe,true);CombinedStorageBatchAudit.run(probe,rt);
   var presence=rt.installStationPresence(List.of(fixture.readback.profile()));rt.installMovement();
   var owner=new Actor(id(2),false);var host=new Actor(id(1),true);var tower=new TowerId(id(3));run(rt,()->rt.root.towers.planIssue(host,tower.value(),owner.player()));run(rt,()->rt.root.towers.planPlace(owner,tower.value(),0,"Lift access fixture",new Placement(cell(2000,64,2009),Facing.NORTH,new Template(24,24,5,10),new HeightLimits(-64,320))));run(rt,()->rt.root.floors.planRegister(tower,1));
   var a=new Node(id(10),tower,cell(2002,64,2022),NodeKind.INTERIOR);var b=new Node(id(11),tower,cell(2002,69,2022),NodeKind.INTERIOR);run(rt,()->rt.root.routes.planNode(a));run(rt,()->rt.root.routes.planNode(b));run(rt,()->rt.root.routes.planEdge(new Edge(id(13),a.id(),b.id(),Mode.LIFT,1,1,true)));
   var service=new Service(id(4),tower,Profile.STANDARD,2,1,60,List.of(new Station(a.id(),64),new Station(b.id(),69)));var layout=new Layout(DIM,2000,2009,Axis.Z_POS,4,5,VerticalReference.STANDING_FEET);var palette=new Palette("iron","iron","glass");var initial=new Pose(64,8);run(rt,()->rt.root.lifts.planRegister(service,id(5),a.id(),layout,(s,l,c,i)->true));
   var sa=station(a);var sb=station(b);var keys=new LinkedHashSet<CellKey>();var shape=CabinGeometry.shape(service,layout,initial,true,palette);paint(server.level,shape.cells());
   var itinerary=new Car(id(5),service.id(),a.id(),b.id(),com.simblocktower.foundation.lift.LiftTypes.Direction.UP,Phase.MOVING,1,0);var pp=initial;while(true){var n=CabinGeometry.step(service,layout,itinerary,pp,palette);if(n.isEmpty())break;keys.addAll(n.get().expected().keySet());pp=n.get().after().pose();}
   for(var s:List.of(sa,sb)){
    var d=StationDoor.shape(service,layout,s.station(),false);for(var e:d.leaves().entrySet()){server.level.setBlock(pos(e.getKey()),door(e.getValue()),3);keys.add(e.getKey());}for(var c:d.supports()){server.level.setBlock(pos(c),Blocks.STONE_BRICKS.defaultBlockState(),3);keys.add(c);}
    for(var c:s.walk()){var floor=cell(c.x(),c.y()-1,c.z());server.level.setBlock(pos(floor),Blocks.STONE_BRICKS.defaultBlockState(),3);keys.addAll(List.of(floor,c,cell(c.x(),c.y()+1,c.z())));}
   }
   try(var lease=rt.port.retainAll(keys);var access=rt.openLiftAccess(service.id(),palette,List.of(sa,sb))){posts(rt);for(var k:keys){var value=rt.port.observe(k).fingerprint();expect(run(rt,()->rt.root.world.planClaim(k,tower,value,rt.port)).code()==ACCEPTED,"fixture cell claim "+k);}
    var ports=access.ports(ACCESS);expect(step(rt,ports).outcome()==Outcome.PROGRESSED,"current physical idle reconcile");
    var v1=rider(rt,server,a,b,id(12));expect(run(rt,()->rt.root.liftStepper.planAdmission(id(12),ports)).outcome()==Outcome.PROGRESSED,"first actual origin queue admission");var q1=grant(presence,v1);expect(q1.equals(sa.queue().getFirst()),"FIFO head");reach(presence,v1,q1);
    var v2=rider(rt,server,a,b,id(14));expect(run(rt,()->rt.root.liftStepper.planAdmission(id(14),ports)).outcome()==Outcome.PROGRESSED,"second actual origin queue admission");var q2=grant(presence,v2);expect(q2.equals(sa.queue().get(1)),"FIFO second distinct slot");reach(presence,v2,q2);
    expect(step(rt,ports).outcome()==Outcome.PROGRESSED,"dispatch actual queue/dock");phase(rt,ports,Phase.BOARD,8);expect(step(rt,ports).outcome()==Outcome.PROGRESSED,"single durable FIFO offer window");expect(rt.root.lifts.manifest(id(5)).size()==2&&rt.root.lifts.manifest(id(5)).stream().allMatch(t->t.state()==TicketState.OFFERED),"both have custody reservations before movement");
    var via1=grant(presence,v1);var via2=grant(presence,v2);expect(sa.through().containsAll(List.of(via1,via2))&&!via1.equals(via2),"distinct door approach before boarding");reach(presence,v1,via1);reach(presence,v2,via2);var seat1=grant(presence,v1);var seat2=grant(presence,v2);expect(via1.x()==seat1.x()&&via2.x()==seat2.x(),"same door column before seat");expect(!seat1.equals(seat2)&&CabinGeometry.dockFeet(service,layout,a.id(),true).containsAll(List.of(seat1,seat2)),"parallel distinct deep seats");
    expect(step(rt,ports).outcome()==Outcome.BLOCKED,"offer alone never proves boarding");reach(presence,v1,seat1);reach(presence,v2,seat2);expect(step(rt,ports).outcome()==Outcome.PROGRESSED,"one commit for both actual deep riders");expect(rt.root.lifts.manifest(id(5)).stream().allMatch(t->t.state()==TicketState.RIDING),"both confirmed");
    advance(rt,car(rt).due());expect(step(rt,ports).outcome()==Outcome.PROGRESSED,"close armed");phase(rt,ports,Phase.IDLE,5);expect(step(rt,ports).outcome()==Outcome.PROGRESSED&&car(rt).phase()==Phase.MOVING,"actual closed departure");advance(rt,Math.max(car(rt).due(),Math.max(rt.root.trips.trip(id(12)).orElseThrow().due(),rt.root.trips.trip(id(14)).orElseThrow().due())));phase(rt,ports,Phase.OPENING,64);expect(v1.motionCalls==21&&v2.motionCalls==21,"same two original bodies on every modeled microstep");phase(rt,ports,Phase.ALIGHT,5);
    var out1=grant(presence,v1);var out2=grant(presence,v2);expect(sb.through().containsAll(List.of(out1,out2))&&out1.x()==seat1.x()&&out2.x()==seat2.x(),"straight door clearance before lateral egress");reach(presence,v1,out1);reach(presence,v2,out2);
    // Real observed occupation of the normally preferred reverse-order slot.
    var blocked=sb.egress().getFirst();var obstruction=new net.minecraft.world.entity.Entity();obstruction.box=new net.minecraft.world.phys.AABB(blocked.x()+.2,blocked.y(),blocked.z()+.2,blocked.x()+.8,blocked.y()+1.8,blocked.z()+.8);server.level.bodies.add(obstruction);
    var e2=grant(presence,v2);expect(e2.equals(sb.egress().get(1)),"preferred slot occupied, alternate actual slot granted");
    expect(step(rt,ports).outcome()==Outcome.BLOCKED,"door open not physical clearance");
    reach(presence,v2,e2);var oldAction=rt.root.lifts.action(id(5)).orElseThrow();
    expect(step(rt,ports).reason().equals("ALIGHT_PARTIAL"),"one physically exited rider releases custody immediately");
    expect(car(rt).phase()==Phase.ALIGHT&&rt.root.lifts.ticket(id(14)).isEmpty()&&rt.root.trips.trip(id(14)).isEmpty()&&rt.root.lifts.ticket(id(12)).isPresent(),"remaining rider retains dock/custody; arrived rider free for onward trip");
    expect(run(rt,()->rt.root.lifts.planExit(oldAction,access)).outcome()==Outcome.STALE,"old action cannot release remaining rider");
    var save=rt.root.saveIdentity.identity().orElseThrow();var partial=server.path.resolve("partial-exit.journal");Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),partial);
    try(var replay=new com.simblocktower.foundation.SimulationRoot(new com.simblocktower.foundation.journal.FileJournal(partial),java.util.random.RandomGenerator.getDefault(),save)){
      expect(replay.lifts.car(id(5)).orElseThrow().phase()==Phase.ALIGHT&&replay.lifts.ticket(id(14)).isEmpty()&&replay.lifts.ticket(id(12)).isPresent(),"durable partial exit replay retains exactly remaining custody");
      expect(replay.trips.trip(id(14)).isEmpty()&&replay.people.require(id(14)).anchor().equals(b.id()),"replay released arrival exactly once");
      replay.exportCheckpoint(server.path.resolve("partial-exit.checkpoint"));
    }
    try(var replay=new com.simblocktower.foundation.SimulationRoot(new com.simblocktower.foundation.journal.FileJournal(server.path.resolve("partial-exit.checkpoint")),java.util.random.RandomGenerator.getDefault(),save)){
      expect(replay.lifts.car(id(5)).orElseThrow().phase()==Phase.ALIGHT&&replay.lifts.ticket(id(12)).isPresent()&&replay.lifts.ticket(id(14)).isEmpty(),"checkpoint partial exit custody");
    }
    long seq=rt.root.sequence(),writes=rt.port.writes();for(int i=0;i<4;i++){presence.movementTick(new EntityTickEvent.Pre(v1));expect(step(rt,ports).outcome()==Outcome.BLOCKED,"all slots actually occupied: no false arrival");}
    expect(rt.root.sequence()==seq&&rt.port.writes()==writes&&server.level.bodies.contains(obstruction),"local occupancy wait has no durable retry or mutation");
    server.level.bodies.remove(obstruction);var e1=grant(presence,v1);expect(e1.equals(blocked),"same waiting rider granted newly clear slot");reach(presence,v1,e1);
    expect(step(rt,ports).reason().equals("ALIGHT_COMPLETE"),"last actual exit alone opens next boarding window");
    expect(rt.root.lifts.manifest(id(5)).isEmpty()&&rt.root.trips.trip(id(12)).isEmpty()&&rt.root.trips.trip(id(14)).isEmpty(),"no residual tickets");expect(rt.root.people.require(id(12)).anchor().equals(b.id())&&rt.root.people.require(id(14)).anchor().equals(b.id())&&rt.root.people.require(id(12)).body().entity().equals(v1.getUUID())&&rt.root.people.require(id(14)).body().entity().equals(v2.getUUID()),"same identities at target logical station");advance(rt,car(rt).due());phase(rt,ports,Phase.IDLE,6);expect(rt.root.lifts.car(id(5)).orElseThrow().station().equals(b.id()),"destination dock closed and idle");
    // A second legitimate trip starts from the actual registered exit slots, not a
    // teleport back to the common station anchor. The late offer must return physically.
    run(rt,()->rt.root.routes.planEdge(new Edge(id(15),b.id(),a.id(),Mode.LIFT,1,1,true)));
    for(var person:List.of(id(12),id(14)))run(rt,()->rt.root.trips.planStart(person,rt.root.people.require(person).revision(),a.id(),Set.of(Mode.LIFT),32));
    expect(run(rt,()->rt.root.liftStepper.planAdmission(id(12),ports)).outcome()==Outcome.PROGRESSED,"next trip from actual egress");reach(presence,v1,grant(presence,v1));
    expect(run(rt,()->rt.root.liftStepper.planAdmission(id(14),ports)).outcome()==Outcome.PROGRESSED,"next second trip from actual egress");reach(presence,v2,grant(presence,v2));
    expect(step(rt,ports).outcome()==Outcome.PROGRESSED,"return service dispatch");phase(rt,ports,Phase.BOARD,8);expect(step(rt,ports).outcome()==Outcome.PROGRESSED,"two return offers");var before1=grant(presence,v1);var before2=grant(presence,v2);reach(presence,v1,before1);reach(presence,v2,before2);var new1=grant(presence,v1);var new2=grant(presence,v2);expect(!new1.equals(new2),"distinct return seats");
    reach(presence,v2,new2);expect(step(rt,ports).outcome()==Outcome.PROGRESSED,"second ready rider acknowledged while first delayed");expect(rt.root.lifts.ticket(id(14)).orElseThrow().state()==TicketState.RIDING&&rt.root.lifts.ticket(id(12)).orElseThrow().state()==TicketState.OFFERED,"first retains unresolved offer");
    // First is deliberately left at the lip (actual model pose), not a safe queue cell.
    var lip=CabinGeometry.dockFeet(service,layout,b.id(),false).getLast();pose(v1,lip);v1.setNoAi(true);advance(rt,car(rt).due());expect(step(rt,ports).outcome()==Outcome.BLOCKED,"expired offer at lip cannot be silently released");
    var clear=grant(presence,v1);expect(sb.through().contains(clear),"expired lip offer clears door first");reach(presence,v1,clear);var back=grant(presence,v1);expect(back.equals(b.anchor()),"existing movement port returns expired offer to safe origin");reach(presence,v1,back);expect(step(rt,ports).outcome()==Outcome.PROGRESSED,"same original FIFO age retained after verified return");expect(rt.root.lifts.ticket(id(12)).orElseThrow().state()==TicketState.WAITING&&rt.root.lifts.ticket(id(14)).orElseThrow().state()==TicketState.RIDING,"only returned offer released");expect(step(rt,ports).outcome()==Outcome.PROGRESSED,"door may close after safe return");phase(rt,ports,Phase.IDLE,5);
    System.out.println("NATIVE_LIFT_ACCESS_API_DOUBLE_PASS checks="+assertions+" fixture_claims="+keys.size()+" riders=2 microsteps=21 actual_minecraft=NOT_RUN");
   }
  }finally{rt.stop();}if(args.length>0){var src=server.path.resolve("simblocktower/foundation-v1.journal");Files.copy(src,Path.of(args[0]),StandardCopyOption.REPLACE_EXISTING);}
  }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
