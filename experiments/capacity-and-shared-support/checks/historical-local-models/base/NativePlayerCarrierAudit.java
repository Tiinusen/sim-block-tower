package com.simblocktower.k3;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.LiftFleet.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.*;
import com.simblocktower.foundation.lift.CabinGeometry.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.Person;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.neoforge.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import java.nio.file.*;
import java.util.*;
import static com.simblocktower.k3.NativeCabinReadbackAudit.*;
import static com.simblocktower.k3.NativeLiftAccessAudit.cell;
import static com.simblocktower.k3.NativeLiftAccessAudit.station;
import static com.simblocktower.k3.NativeLiftAccessAudit.advance;
import static com.simblocktower.k3.NativeLiftAccessAudit.rider;
import static com.simblocktower.k3.NativeLiftAccessAudit.grant;
import static com.simblocktower.k3.NativeLiftAccessAudit.reach;
import static com.simblocktower.foundation.world.WorldMutationGateway.Code.ACCEPTED;

/** Actual production Fleet/Gateway/adapter with model bodies and modeled network delivery.
 * Test does not set the player's pose after admission or invoke fake physical proof. */
public final class NativePlayerCarrierAudit {
 static int checks;
 static void check(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static final AccessPolicy BOTH=new AccessPolicy(){public boolean allowed(Person p,Service s){return true;}public boolean allowedPlayer(UUID id,Service s){return true;}};
 static class Wire implements NativePlayerCarrier.Wire {
  NativePlayerCarrier.Frame latest;NativePlayerCarrier pc;ServerPlayer player;int frames,releases,acks;boolean hold;
  public boolean available(ServerPlayer p){return true;}
  public void frame(ServerPlayer p,NativePlayerCarrier.Frame f){player=p;latest=f;frames++;}
  public void release(ServerPlayer p,UUID id,long ticket){check(p==player&&latest.session().equals(id)&&latest.ticket()==ticket,"release exact session/ticket");releases++;}
  NativePlayerCarrier.Ack ack(NativePlayerCarrier.Frame f){return new NativePlayerCarrier.Ack(f.session(),f.ticket(),f.sequence(),f.armed(),f.x(),f.y(),f.z());}
  boolean deliver(){if(latest==null||hold)return false;boolean accepted=pc.acknowledge(player,ack(latest));if(accepted)acks++;return accepted;}
 }
 static Car car(ServerFoundationRuntime rt){return rt.root.lifts.car(id(5)).orElseThrow();}
 static Result step(ServerFoundationRuntime rt,LiftStepper.Ports ports)throws Exception{return run(rt,()->rt.root.liftStepper.planCar(id(5),ports));}
 static void phase(ServerFoundationRuntime rt,LiftStepper.Ports ports,Phase desired,int budget,Wire w)throws Exception{
  for(int i=0;i<budget&&car(rt).phase()!=desired;i++){w.deliver();var r=step(rt,ports);if(r.outcome()==Outcome.BLOCKED)throw new AssertionError("phase "+car(rt).phase()+" -> "+desired+" blocked "+r);w.deliver();}
  check(car(rt).phase()==desired,"bounded phase "+desired);
 }
 static void pose(ServerPlayer p,CellKey c){p.box=new AABB(c.x()+.2,c.y(),c.z()+.2,c.x()+.8,c.y()+1.8,c.z()+.8);p.ground=true;}
 static boolean centered(ServerPlayer p,CellKey c){var b=p.getBoundingBox();return Math.abs((b.minX+b.maxX)/2-c.x()-.5)<.026&&Math.abs((b.minZ+b.maxZ)/2-c.z()-.5)<.026&&Math.abs(b.minY-c.y())<.05;}
 static void drive(ServerFoundationRuntime rt,Wire w,java.util.function.BooleanSupplier ready,int budget){for(int i=0;i<budget&&!ready.getAsBoolean();i++){rt.post();w.deliver();}check(ready.getAsBoolean(),"bounded guided progress pose="+w.player.getBoundingBox().minX+","+w.player.getBoundingBox().minY+","+w.player.getBoundingBox().minZ+" latest="+w.latest);}
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-player-carrier-model-");
  try{var rt=ServerFoundationRuntime.openBound(server,i->true,real->real);try{
   var fixture=new K3OfficeFixture(rt,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var probe=new K3RoomProbe(null,null);CombinedStorageBatchAudit.field(probe,"rt",rt);fixture.enqueue(probe,true);CombinedStorageBatchAudit.run(probe,rt);
   var presence=rt.installStationPresence(List.of(fixture.readback.profile()));rt.installMovement();var w=new Wire();w.pc=rt.installPlayerCarrier(w);
   var owner=new Actor(id(2),false);var host=new Actor(id(1),true);var tower=new TowerId(id(3));run(rt,()->rt.root.towers.planIssue(host,tower.value(),owner.player()));run(rt,()->rt.root.towers.planPlace(owner,tower.value(),0,"Player carrier fixture",new Placement(cell(2000,64,2009),Facing.NORTH,new Template(24,24,5,10),new HeightLimits(-64,320))));run(rt,()->rt.root.floors.planRegister(tower,1));
   var a=new Node(id(10),tower,cell(2002,64,2022),NodeKind.INTERIOR);var b=new Node(id(11),tower,cell(2002,69,2022),NodeKind.INTERIOR);run(rt,()->rt.root.routes.planNode(a));run(rt,()->rt.root.routes.planNode(b));run(rt,()->rt.root.routes.planEdge(new Edge(id(13),a.id(),b.id(),Mode.LIFT,1,1,true)));run(rt,()->rt.root.routes.planEdge(new Edge(id(15),b.id(),a.id(),Mode.LIFT,1,1,true)));
   var service=new Service(id(4),tower,Profile.STANDARD,2,1,60,List.of(new Station(a.id(),64),new Station(b.id(),69)));var layout=new Layout(DIM,2000,2009,Axis.Z_POS,4,5,VerticalReference.STANDING_FEET);var palette=new Palette("iron","iron","glass");var initial=new Pose(64,8);run(rt,()->rt.root.lifts.planRegister(service,id(5),a.id(),layout,(s,l,c,i)->true));
   var sa=station(a);var sb=station(b);var keys=new LinkedHashSet<CellKey>();paint(server.level,CabinGeometry.shape(service,layout,initial,true,palette).cells());
   for(var from:List.of(a,b)){var to=from.equals(a)?b:a;var pos=new Pose(from.anchor().y(),8);var trip=new Car(id(5),service.id(),from.id(),to.id(),com.simblocktower.foundation.lift.LiftTypes.Direction.between(from.anchor().y(),to.anchor().y()),Phase.MOVING,1,0);while(true){var n=CabinGeometry.step(service,layout,trip,pos,palette);if(n.isEmpty())break;keys.addAll(n.get().expected().keySet());pos=n.get().after().pose();}}
   for(var s:List.of(sa,sb)){
    var d=StationDoor.shape(service,layout,s.station(),false);for(var e:d.leaves().entrySet()){server.level.setBlock(pos(e.getKey()),door(e.getValue()),3);keys.add(e.getKey());}for(var c:d.supports()){server.level.setBlock(pos(c),Blocks.STONE_BRICKS.defaultBlockState(),3);keys.add(c);}
    for(var c:s.walk()){var floor=cell(c.x(),c.y()-1,c.z());server.level.setBlock(pos(floor),Blocks.STONE_BRICKS.defaultBlockState(),3);keys.addAll(List.of(floor,c,cell(c.x(),c.y()+1,c.z())));}
   }
   try(var lease=rt.port.retainAll(keys);var access=rt.openLiftAccess(service.id(),palette,List.of(sa,sb))){posts(rt);for(var k:keys){var value=rt.port.observe(k).fingerprint();if(run(rt,()->rt.root.world.planClaim(k,tower,value,rt.port)).code()!=ACCEPTED)throw new AssertionError("fixture claim "+k);}
    var ports=access.ports(BOTH);check(step(rt,ports).outcome()==Outcome.PROGRESSED,"current actual idle reconcile");
    var p=new ServerPlayer(server.level);pose(p,a.anchor());server.level.bodies.add(p);server.getPlayerList().players.add(p);
    var ticket=run(rt,()->rt.root.lifts.planPlayerQueue(p.getUUID(),service.id(),a.id(),b.id(),BOTH,access));check(ticket.player()&&rt.root.people.person(p.getUUID()).isEmpty(),"one real player ticket not NPC identity");
    for(int i=0;i<10&&w.latest==null;i++)rt.post();var first=w.latest;check(first!=null&&first.sequence()==1&&!first.armed(),"initial exact pose observation");
    var wrong=new ServerPlayer(server.level);wrong.id=p.getUUID();check(!w.pc.acknowledge(wrong,w.ack(first)),"same UUID wrong actual connection rejected");
    check(!w.pc.acknowledge(p,new NativePlayerCarrier.Ack(UUID.randomUUID(),first.ticket(),first.sequence(),false,first.x(),first.y(),first.z())),"wrong session");
    check(!w.pc.acknowledge(p,new NativePlayerCarrier.Ack(first.session(),first.ticket()+1,first.sequence(),false,first.x(),first.y(),first.z())),"wrong ticket");
    check(!w.pc.acknowledge(p,new NativePlayerCarrier.Ack(first.session(),first.ticket(),first.sequence()+1,false,first.x(),first.y(),first.z())),"future sequence");
    check(!w.pc.acknowledge(p,new NativePlayerCarrier.Ack(first.session(),first.ticket(),first.sequence(),true,first.x(),first.y(),first.z())),"wrong arm observation");
    check(!w.pc.acknowledge(p,new NativePlayerCarrier.Ack(first.session(),first.ticket(),first.sequence(),false,Double.NaN,first.y(),first.z())),"nonfinite pose");
    check(!w.pc.acknowledge(p,new NativePlayerCarrier.Ack(first.session(),first.ticket(),first.sequence(),false,first.x()+1,first.y(),first.z())),"wrong pose");
    long moves=p.motionCalls;for(int i=0;i<25;i++)rt.post();check(p.motionCalls==moves&&w.frames>=3&&w.latest.equals(first),"lost ACK only retries exact frame, no player movement");
    check(w.deliver()&&!w.pc.acknowledge(p,w.ack(first)),"exact ACK once; duplicate ignored");
    drive(rt,w,()->centered(p,sa.queue().getFirst()),200);check(!p.isNoGravity(),"normal supported queue not carrier armed");
    var v=rider(rt,server,a,b,id(12));check(run(rt,()->rt.root.liftStepper.planAdmission(id(12),ports)).outcome()==Outcome.PROGRESSED,"NPC shares actual queue");reach(presence,v,grant(presence,v));check(rt.root.lifts.queueHead(service.id(),a.id(),com.simblocktower.foundation.lift.LiftTypes.Direction.UP,2).getFirst().player(),"same original FIFO");
    check(step(rt,ports).outcome()==Outcome.PROGRESSED,"shared queue dispatch");phase(rt,ports,Phase.BOARD,8,w);check(step(rt,ports).outcome()==Outcome.PROGRESSED,"offer real seats");check(rt.root.lifts.manifest(id(5)).size()==2,"capacity shared");
    // Guide the player with actual bounded modeled Entity.move and exact client observations.
    for(int i=0;i<350;i++){rt.post();if(w.latest.armed())break;w.deliver();}
    check(w.latest.armed()&&p.isNoGravity(),"deep boarding arms actual client before any car movement");
    long writes=rt.port.writes();check(step(rt,ports).outcome()==Outcome.BLOCKED&&rt.port.writes()==writes&&rt.root.lifts.ticket(p.getUUID()).orElseThrow().state()==TicketState.OFFERED,"client prearm not yet ACKed, no boarding or write");
    check(w.deliver(),"exact deep arm ACK");p.ground=false;
    var boardBox=p.getBoundingBox();var under=cell((int)Math.floor((boardBox.minX+boardBox.maxX)/2),(int)Math.floor(boardBox.minY)-1,(int)Math.floor((boardBox.minZ+boardBox.maxZ)/2));
    var oldDeck=server.level.getBlockState(pos(under));server.level.setBlock(pos(under),Blocks.AIR.defaultBlockState(),3);
    check(step(rt,ports).outcome()==Outcome.BLOCKED&&rt.port.writes()==writes,"false ground flag is not permission on absent deck");
    server.level.setBlock(pos(under),oldDeck,3);
    p.box=new AABB(boardBox.minX,boardBox.minY+.02,boardBox.minZ,boardBox.maxX,boardBox.maxY+.02,boardBox.maxZ);p.ground=true;
    check(step(rt,ports).outcome()==Outcome.BLOCKED&&rt.port.writes()==writes,"even true ground flag and near ACK cannot prove feet above deck");
    p.box=boardBox;p.ground=false;
    check(step(rt,ports).outcome()==Outcome.PROGRESSED&&rt.root.lifts.ticket(p.getUUID()).orElseThrow().state()==TicketState.RIDING,"actual mixed manifest player boarded");
    reach(presence,v,grant(presence,v));reach(presence,v,grant(presence,v));check(step(rt,ports).outcome()==Outcome.PROGRESSED,"same car NPC boarding");
    advance(rt,car(rt).due());phase(rt,ports,Phase.IDLE,8,w);check(step(rt,ports).outcome()==Outcome.PROGRESSED&&car(rt).phase()==Phase.MOVING,"closed and armed departure");advance(rt,Math.max(car(rt).due(),rt.root.trips.trip(id(12)).orElseThrow().due()));
    p.modelCarrierGroundLoss=true;p.modelSupport=y->{var bb=p.getBoundingBox();return server.level.getBlockState(new net.minecraft.core.BlockPos((int)Math.floor((bb.minX+bb.maxX)/2),(int)Math.floor(y)-1,(int)Math.floor((bb.minZ+bb.maxZ)/2))).is(Blocks.IRON_BLOCK);};
    var pre=w.latest;check(step(rt,ports).reason().equals("GROUP_ATTEMPT_DURABLE"),"original prepared");check(step(rt,ports).reason().equals("GROUP_PHYSICAL_READBACK_CONFIRMED"),"actual model player and NPC moved together");var frame=w.latest;check(frame.sequence()==pre.sequence()+1&&frame.armed()&&!w.pc.acknowledge(p,w.ack(pre)),"old ACK cannot unlock next step");
    writes=rt.port.writes();long seq=rt.root.sequence();for(int i=0;i<5;i++)step(rt,ports);check(rt.port.writes()==writes&&rt.root.sequence()==seq,"pending client observation blocks next physical effect without durable retry");
    check(w.deliver(),"current post-move ACK");
    var saved=p.box;var previous=w.latest;server.level.bodies.remove(p);server.getPlayerList().players.remove(p);rt.post();
    check(rt.root.lifts.ticket(p.getUUID()).orElseThrow().state()==TicketState.RIDING&&!p.isNoGravity(),"disconnect releases transient controls, not custody");
    pose(p,a.anchor());server.level.bodies.add(p);server.getPlayerList().players.add(p);for(int i=0;i<5;i++)rt.post();
    check(w.latest.equals(previous)&&!w.pc.acknowledge(p,w.ack(previous)),"wrong deck or old session cannot rearm");
    p.box=saved;p.ground=true;for(int i=0;i<10&&w.latest.equals(previous);i++)rt.post();
    check(!w.latest.session().equals(previous.session())&&w.latest.sequence()==1&&w.latest.armed()&&w.latest.ticket()==previous.ticket(),"verified deck starts fresh observation with same ticket");
    writes=rt.port.writes();step(rt,ports);check(rt.port.writes()==writes,"rejoin cannot move before fresh client ACK");check(w.deliver(),"fresh rejoin ACK");
    phase(rt,ports,Phase.OPENING,80,w);check(p.contactCalls==0&&v.motionCalls==21,"same player/NPC on all 21 steps with actual deck proof; no synthetic player ground");p.modelCarrierGroundLoss=false;p.ground=true;
    phase(rt,ports,Phase.ALIGHT,8,w);reach(presence,v,grant(presence,v));reach(presence,v,grant(presence,v));drive(rt,w,()->centered(p,sb.egress().get(1)),350);
    check(!p.isNoGravity()&&step(rt,ports).outcome()==Outcome.PROGRESSED,"observed safe actual model exit");posts(rt);check(w.releases==1&&rt.root.lifts.ticket(p.getUUID()).isEmpty()&&rt.root.people.person(p.getUUID()).isEmpty()&&rt.root.people.require(id(12)).anchor().equals(b.id()),"same player ticket retired only after exit and NPC arrived");
    check(!w.pc.acknowledge(p,w.ack(w.latest)),"released session cannot acknowledge");
    System.out.println("NATIVE_PLAYER_CARRIER_API_DOUBLE_PASS checks="+checks+" fixture_claims="+keys.size()+" player_motion_calls="+p.motionCalls+" carrier_contact_checks="+p.contactCalls+" frames="+w.frames+" acks="+w.acks+" releases="+w.releases+" actual_minecraft=NOT_RUN");
   }
  }finally{rt.stop();}if(args.length>0){var src=server.path.resolve("simblocktower/foundation-v1.journal");Files.copy(src,Path.of(args[0]),StandardCopyOption.REPLACE_EXISTING);}
  }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
