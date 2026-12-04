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
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import java.nio.file.*;
import java.util.*;
import static com.simblocktower.k3.NativeCabinReadbackAudit.*;
import static com.simblocktower.k3.NativeLiftAccessAudit.cell;
import static com.simblocktower.k3.NativeLiftAccessAudit.advance;
import static com.simblocktower.k3.NativeLiftAccessAudit.rider;
import static com.simblocktower.k3.NativeLiftAccessAudit.pose;
import static com.simblocktower.foundation.world.WorldMutationGateway.Code.ACCEPTED;

/** Actual production tickets, ports, groups and original body handles. The fixture
 * supplies modeled vanilla path nodes/poses and client acknowledgements, NOT real engine acceptance. */
public final class NativeSharedCapacityAudit {
 static int checks;
 static void check(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static NativeLiftAccess.StationAccess station(Node n){
  int y=n.anchor().y();var walk=new HashSet<CellKey>();var through=new HashSet<CellKey>();var queue=new ArrayList<CellKey>();var egress=new ArrayList<CellKey>();
  for(int x=1989;x<=2020;x++)for(int z=2022;z<=2027;z++){var c=cell(x,y,z);walk.add(c);if(z==2023||z==2024)through.add(c);}
  for(int x=2003;x<=2014;x++)queue.add(cell(x,y,2025));for(int x=2014;x>=2003;x--)queue.add(cell(x,y,2026));
  for(int x=1989;x<=1999;x++)egress.add(cell(x,y,2025));for(int x=1989;x<=1998;x++)egress.add(cell(x,y,2026));
  return new NativeLiftAccess.StationAccess(n.id(),queue,egress,through,walk);
 }
 static CellKey feet(Villager v){var b=v.getBoundingBox();return cell((int)Math.floor((b.minX+b.maxX)/2),(int)Math.floor(b.minY),(int)Math.floor((b.minZ+b.maxZ)/2));}
 static void append(List<CellKey> out,CellKey from,CellKey to){
  int x=from.x(),z=from.z();while(x!=to.x()){x+=Integer.compare(to.x(),x);out.add(cell(x,from.y(),z));}while(z!=to.z()){z+=Integer.compare(to.z(),z);out.add(cell(x,from.y(),z));}
 }
 static List<CellKey> route(Villager v,CellKey ... waypoints){var list=new ArrayList<CellKey>();var from=feet(v);for(var to:waypoints){append(list,from,to);from=to;}return list;}
 /** Each modeled unit segment is checked by the actual movement fence before
  * the test supplies its observed endpoint. No test writes a logical arrival. */
 static void walk(ServerFoundationRuntime rt,NativeStationPresence p,Villager v,CellKey ... waypoints){
  var cells=route(v,waypoints);check(!cells.isEmpty(),"nonempty path");var dest=cells.getLast();var nav=v.getNavigation();nav.overrideNodes=cells.stream().map(c->new net.minecraft.world.level.pathfinder.Node(c.x(),c.y(),c.z())).toList();rt.post();p.movementTick(new EntityTickEvent.Pre(v));
  var path=nav.getPath();check(path!=null&&!v.isNoAi()&&path.getTarget().equals(pos(dest)),"granted path to "+dest+" from "+feet(v));
  for(int i=0;i<cells.size();i++){path.next=i;p.movementTick(new EntityTickEvent.Pre(v));if(v.isNoAi()||nav.getPath()!=path)throw new AssertionError("fenced model segment "+feet(v)+" -> "+cells.get(i));pose(v,cells.get(i));}
  p.movementTick(new EntityTickEvent.Pre(v));check(v.isNoAi()&&feet(v).equals(dest),"full body stopped at actual model destination");nav.overrideNodes=null;
 }
 /** Drive the exact existing production Entity Pre callback across the door.
  * No path/pose assignment, no synthetic boarding receipt. */
 static void guide(ServerFoundationRuntime rt,NativeStationPresence p,Villager v,CellKey dest){
  var start=v.getBoundingBox();int moves=v.motionCalls;boolean ok=false;
  for(int i=0;i<100;i++){rt.post();p.movementTick(new EntityTickEvent.Pre(v));var b=v.getBoundingBox();
   if(b.minX>=dest.x()&&b.maxX<=dest.x()+1&&b.minZ>=dest.z()&&b.maxZ<=dest.z()+1&&v.onGround()&&v.isNoAi()){ok=true;break;}}
  check(ok&&v.motionCalls>moves&&v.getNavigation().getPath()==null,"measured guided door to "+dest+" from "+start+" now "+v.getBoundingBox());
  p.movementTick(new EntityTickEvent.Pre(v)); // clear observed outward waypoint, if any
 }
 static Result step(ServerFoundationRuntime rt,LiftStepper.Ports ports)throws Exception{return NativePlayerCarrierAudit.step(rt,ports);}
 static Car car(ServerFoundationRuntime rt){return NativePlayerCarrierAudit.car(rt);}
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-capacity-model-");Villager first=null,second=null;
  try{var rt=ServerFoundationRuntime.openBound(server,i->true,real->real);try{
   var fixture=new K3OfficeFixture(rt,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var probe=new K3RoomProbe(null,null);CombinedStorageBatchAudit.field(probe,"rt",rt);fixture.enqueue(probe,true);CombinedStorageBatchAudit.run(probe,rt);
   var presence=rt.installStationPresence(List.of(fixture.readback.profile()));rt.installMovement();var w=new NativePlayerCarrierAudit.Wire();w.pc=rt.installPlayerCarrier(w);
   var owner=new Actor(id(2),false);var host=new Actor(id(1),true);var tower=new TowerId(id(3));run(rt,()->rt.root.towers.planIssue(host,tower.value(),owner.player()));run(rt,()->rt.root.towers.planPlace(owner,tower.value(),0,"Capacity fixture",new Placement(cell(1988,64,2009),Facing.NORTH,new Template(40,24,5,10),new HeightLimits(-64,320))));run(rt,()->rt.root.floors.planRegister(tower,1));
   var a=new Node(id(10),tower,cell(2002,64,2022),NodeKind.INTERIOR);var b=new Node(id(11),tower,cell(2002,69,2022),NodeKind.INTERIOR);run(rt,()->rt.root.routes.planNode(a));run(rt,()->rt.root.routes.planNode(b));run(rt,()->rt.root.routes.planEdge(new Edge(id(13),a.id(),b.id(),Mode.LIFT,1,1,true)));run(rt,()->rt.root.routes.planEdge(new Edge(id(15),b.id(),a.id(),Mode.LIFT,1,1,true)));
   var service=new Service(id(4),tower,Profile.STANDARD,21,1,400,List.of(new Station(a.id(),64),new Station(b.id(),69)));var layout=new Layout(DIM,2000,2009,Axis.Z_POS,4,5,VerticalReference.STANDING_FEET);var palette=new Palette("iron","iron","glass");var initial=new Pose(64,8);run(rt,()->rt.root.lifts.planRegister(service,id(5),a.id(),layout,(s,l,c,i)->true));
   var sa=station(a);var sb=station(b);var keys=new LinkedHashSet<CellKey>();paint(server.level,CabinGeometry.shape(service,layout,initial,true,palette).cells());
   for(var from:List.of(a,b)){var to=from.equals(a)?b:a;var pose=new Pose(from.anchor().y(),8);var trip=new Car(id(5),service.id(),from.id(),to.id(),com.simblocktower.foundation.lift.LiftTypes.Direction.between(from.anchor().y(),to.anchor().y()),Phase.MOVING,1,0);while(true){var n=CabinGeometry.step(service,layout,trip,pose,palette);if(n.isEmpty())break;keys.addAll(n.get().expected().keySet());pose=n.get().after().pose();}}
   for(var s:List.of(sa,sb)){
    var d=StationDoor.shape(service,layout,s.station(),false);for(var e:d.leaves().entrySet()){server.level.setBlock(pos(e.getKey()),door(e.getValue()),3);keys.add(e.getKey());}for(var c:d.supports()){server.level.setBlock(pos(c),Blocks.STONE_BRICKS.defaultBlockState(),3);keys.add(c);}
    for(var c:s.walk()){var floor=cell(c.x(),c.y()-1,c.z());server.level.setBlock(pos(floor),Blocks.STONE_BRICKS.defaultBlockState(),3);keys.addAll(List.of(floor,c,cell(c.x(),c.y()+1,c.z())));}
   }
   try(var lease=rt.port.retainAll(keys);var access=rt.openLiftAccess(service.id(),palette,List.of(sa,sb))){posts(rt);for(var k:keys){var value=rt.port.observe(k).fingerprint();if(run(rt,()->rt.root.world.planClaim(k,tower,value,rt.port)).code()!=ACCEPTED)throw new AssertionError("fixture claim "+k);}
    var ports=access.ports(NativePlayerCarrierAudit.BOTH);check(step(rt,ports).outcome()==Outcome.PROGRESSED,"current physical reconcile");
    var player=new ServerPlayer(server.level);NativePlayerCarrierAudit.pose(player,a.anchor());server.level.bodies.add(player);server.getPlayerList().players.add(player);
    var ticket=run(rt,()->rt.root.lifts.planPlayerQueue(player.getUUID(),service.id(),a.id(),b.id(),NativePlayerCarrierAudit.BOTH,access));check(ticket.player(),"original player FIFO head");
    NativePlayerCarrierAudit.drive(rt,w,()->NativePlayerCarrierAudit.centered(player,sa.queue().getFirst()),200);
    var bodies=new ArrayList<Villager>();var persons=new ArrayList<UUID>();
    for(int i=0;i<21;i++){
     UUID who=id(100+i);var v=rider(rt,server,a,b,who);bodies.add(v);persons.add(who);check(run(rt,()->rt.root.liftStepper.planAdmission(who,ports)).outcome()==Outcome.PROGRESSED,"admit original NPC "+i);
     var q=sa.queue().get(i+1);walk(rt,presence,v,cell(2002,64,2024),cell(q.x(),64,2024));walk(rt,presence,v,q);
    }
    first=bodies.getFirst();second=bodies.get(1);var v0=first;var v1=second;
    check(NativeStationPresence.softPair(v0,v1)&&NativeStationPresence.softPair(v1,v0),"pair-soft only both original confirmed NPCs");
    check(!NativeStationPresence.softPair(v0,v0)&&!NativeStationPresence.softPair(v0,player)&&!NativeStationPresence.softPair(player,v0),"self/player hard");
    var stranger=new Villager(EntityTypes.VILLAGER,server.level);stranger.getPersistentData().putString(NativeStationPresence.BINDING_KEY,v0.getPersistentData().getString(NativeStationPresence.BINDING_KEY).orElseThrow());server.level.bodies.add(stranger);
    check(!NativeStationPresence.softPair(stranger,v0)&&!NativeStationPresence.softPair(v0,stranger),"copied marker has no pair authority");server.level.bodies.remove(stranger);
    var cross=new Villager(EntityTypes.VILLAGER,new net.minecraft.server.level.ServerLevel());check(!NativeStationPresence.softPair(v0,cross),"foreign world hard");
    var async=new java.util.concurrent.atomic.AtomicBoolean(true);var otherThread=new Thread(()->async.set(NativeStationPresence.softPair(v0,v1)));otherThread.start();otherThread.join();check(!async.get(),"other thread hard");
    v1.alive=false;check(!NativeStationPresence.softPair(v0,v1),"dead body hard");v1.alive=true;
    rt.root.people.invalidateEntityObservation(v1.getUUID());check(!NativeStationPresence.softPair(v0,v1),"stale observation hard");var p1=rt.root.people.require(persons.get(1));run(rt,()->rt.root.people.planConfirmBody(p1.id(),p1.body().generation(),v1.getUUID(),BODY_FIXTURE));check(NativeStationPresence.softPair(v0,v1),"fresh modeled same binding");
    // Actual asynchronous append started and not installed by owner yet. Vanilla
    // Entity.push can occur at exactly this boundary (ZH server crash).
    var before=rt.root.people.require(persons.getFirst());long pairSequence=rt.root.sequence();
    var pending=rt.lane.submit(()->rt.root.people.planRename(before.id(),before.revision(),"Pending pair-push probe")).orElseThrow();
    check(rt.lane.startSubmitted(pending)&&rt.lane.metrics().inFlight()&&pending.state()==com.simblocktower.foundation.journal.AsyncCommandLane.State.PERSISTING,"real pending commit");
    check(rt.root.sequence()==pairSequence,"pending frame not installed");
    check(NativeStationPresence.softPair(v0,v1)&&NativeStationPresence.softPair(v1,v0),"PAIR_PUSH_DURING_ACK original pair remains soft without crashing");
    boolean blocked=false;try{rt.root.people.person(before.id());}catch(IllegalStateException ex){blocked=ex.getMessage().contains("commit pending");}check(blocked,"general person read still fenced");
    blocked=false;try{rt.root.people.authorizes(before.id(),v0.getUUID(),before.body().generation());}catch(IllegalStateException ex){blocked=ex.getMessage().contains("commit pending");}check(blocked,"movement authorization still fenced");
    var strictPair=NativeStationPresence.class.getDeclaredMethod("softOwnedPair",Entity.class,Entity.class);strictPair.setAccessible(true);
    blocked=false;try{strictPair.invoke(presence,v0,v1);}catch(java.lang.reflect.InvocationTargetException ex){blocked=ex.getCause() instanceof IllegalStateException&&ex.getCause().getMessage().contains("commit pending");}check(blocked,"explicit motion/occupancy pair policy still has strict journal guard");
    server.level.bodies.add(stranger);check(!NativeStationPresence.softPair(stranger,v0)&&!NativeStationPresence.softPair(v0,player)&&!NativeStationPresence.softPair(v0,cross),"pending foreign/player/copy remains hard");server.level.bodies.remove(stranger);
    rt.root.people.invalidateEntityObservation(v1.getUUID());check(!NativeStationPresence.softPair(v0,v1),"observation invalidation immediate while append pending");
    long deadline=System.nanoTime()+10_000_000_000L;while(!rt.lane.idle()){rt.post();if(System.nanoTime()>deadline)throw new AssertionError("pair ack drain");Thread.sleep(1);}
    check(pending.state()==com.simblocktower.foundation.journal.AsyncCommandLane.State.SUCCEEDED&&rt.root.sequence()==pairSequence+1,"actual ACK installed once");check(!NativeStationPresence.softPair(v0,v1),"ACK unrelated to observation must not resurrect stale pair");
    var pFresh=rt.root.people.require(persons.get(1));run(rt,()->rt.root.people.planConfirmBody(pFresh.id(),pFresh.body().generation(),v1.getUUID(),BODY_FIXTURE));check(NativeStationPresence.softPair(v0,v1),"fresh confirmation restores pair after ACK");
    System.out.println("PAIR_PUSH_PENDING_ACK_MODEL_PASS actual append, normal reads fenced, immediate invalidation and re-confirmation");
    check(rt.root.lifts.queueHead(service.id(),a.id(),com.simblocktower.foundation.lift.LiftTypes.Direction.UP,24).size()==22,"22 actual tickets for 21 seats");
    check(step(rt,ports).outcome()==Outcome.PROGRESSED,"dispatch actual queue");NativePlayerCarrierAudit.phase(rt,ports,Phase.BOARD,12,w);
    check(step(rt,ports).outcome()==Outcome.PROGRESSED,"full FIFO offer");var offered=rt.root.lifts.manifest(id(5));check(offered.size()==21&&offered.getFirst().player()&&offered.stream().allMatch(t->t.state()==TicketState.OFFERED),"21 offered, player and 20 NPCs");
    check(rt.root.lifts.ticket(persons.getLast()).orElseThrow().state()==TicketState.WAITING,"overflow remains original FIFO");
    var playerSeat=cell(2002,64,2019);NativePlayerCarrierAudit.drive(rt,w,()->w.latest!=null&&w.latest.armed()&&NativePlayerCarrierAudit.centered(player,playerSeat),300);w.deliver();
    var seat=cell(2001,64,2019);var approach=cell(2001,64,2023);server.level.modelDoorCollision=true;
    if(args.length>1&&args[1].equals("return-only")){
     var v=bodies.getFirst();var q=feet(v);walk(rt,presence,v,cell(q.x(),64,2024),cell(2001,64,2024),approach);v.setPos(2001.475,64,2023.5);v.ground=true;
     // Stop while the BODY still overlaps the threshold, not when merely a
     // tile center reports it. Expire the original offer without relocation.
     for(int k=0;k<60&&v.getBoundingBox().minZ>=2022;k++){rt.post();presence.movementTick(new EntityTickEvent.Pre(v));}
     check(v.getBoundingBox().minZ<2022&&v.getBoundingBox().maxZ>2021&&v.getBoundingBox().maxZ>2022,"actual partial door passage before return");
     var person=persons.getFirst();var originalOrder=rt.root.lifts.ticket(person).orElseThrow().order();advance(rt,car(rt).due());
     check(run(rt,()->rt.root.lifts.planReturnOffers(rt.root.lifts.action(id(5)).orElseThrow(),List.of(person),ports.evidence())).outcome()==Outcome.BLOCKED,"cannot release a straddling offered NPC");
     guide(rt,presence,v,cell(2001,64,2024));walk(rt,presence,v,cell(2002,64,2024),a.anchor());
     check(run(rt,()->rt.root.lifts.planReturnOffers(rt.root.lifts.action(id(5)).orElseThrow(),List.of(person),ports.evidence())).outcome()==Outcome.PROGRESSED,"physical return permits original FIFO ticket");
     check(rt.root.lifts.ticket(person).filter(t->t.state()==TicketState.WAITING&&t.order()==originalOrder).isPresent(),"same age after actual return");
     System.out.println("GUIDED_DOOR_RETURN_MODEL_PASS checks="+checks+" setup_claims="+keys.size()+" original_order="+originalOrder);return;
    }
    for(int i=0;i<20;i++){
     var v=bodies.get(i);var q=feet(v);walk(rt,presence,v,cell(q.x(),64,2024),cell(2001,64,2024),approach);
     // Model a measured offset of 0.025 from the block center, as in ZI.
     // Subsequent passage is ONLY actual production Entity.move, not pose.
     v.setPos(2001.475,64,2023.5);v.ground=true;
     if(i==0){
      var obstruction=new Entity();obstruction.box=new AABB(2001.3,64,2022.4,2001.95,65.8,2022.9);server.level.bodies.add(obstruction);
      for(int k=0;k<30;k++){rt.post();presence.movementTick(new EntityTickEvent.Pre(v));}
      var stopped=v.getBoundingBox();int calls=v.motionCalls;long seq=rt.root.sequence();
      for(int k=0;k<8;k++){rt.post();presence.movementTick(new EntityTickEvent.Pre(v));}
      check(v.getBoundingBox()==stopped,"foreign body denies next guided sweep");check(v.isNoAi()&&v.getNavigation().getPath()==null&&v.motionCalls==calls&&rt.root.sequence()==seq,"blocked physical guide does not write or progress");
      check(rt.root.lifts.ticket(persons.getFirst()).filter(t->t.state()==TicketState.OFFERED).isPresent(),"foreign obstruction retains original offer");server.level.bodies.remove(obstruction);
      v.rejectMotion=true;calls=v.motionCalls;rt.post();presence.movementTick(new EntityTickEvent.Pre(v));check(v.motionCalls>calls&&v.getBoundingBox()==stopped,"collision-limited move refusal does not forge pose");v.rejectMotion=false;
      // Explicitly remove the existing loaded door support; old observed
      // path or offer cannot authorize a movement through a damaged dock.
      var floor=cell(2001,63,2021);var orig=server.level.getBlockState(pos(floor));server.level.setBlock(pos(floor),Blocks.AIR.defaultBlockState(),2);calls=v.motionCalls;
      rt.post();presence.movementTick(new EntityTickEvent.Pre(v));check(v.motionCalls==calls,"unverified door support blocks direct passage");server.level.setBlock(pos(floor),orig,2);
     }
     guide(rt,presence,v,seat);check(feet(v).equals(seat),"shared own-NPC deep goal");
    }
    check(bodies.subList(0,20).stream().allMatch(v->feet(v).equals(seat)),"20 actual modeled bodies share same deep cell without reseating");
    check(step(rt,ports).outcome()==Outcome.PROGRESSED&&rt.root.lifts.manifest(id(5)).stream().allMatch(t->t.state()==TicketState.RIDING),"all 21 physically observed boarding");
    check(step(rt,ports).outcome()==Outcome.PROGRESSED&&car(rt).phase()==Phase.CLOSING,"full car closes despite waiting overflow");NativePlayerCarrierAudit.phase(rt,ports,Phase.IDLE,10,w);check(step(rt,ports).outcome()==Outcome.PROGRESSED&&car(rt).phase()==Phase.MOVING,"actual closed departure");advance(rt,Math.max(car(rt).due(),rt.root.trips.trip(persons.getFirst()).orElseThrow().due()));
    var original=v0.box;v0.box=player.box;long writes=rt.port.writes(),seq=rt.root.sequence();step(rt,ports);check(rt.port.writes()==writes&&rt.root.sequence()==seq,"player/NPC intersection blocks same physical move even with valid ticket/ACK");v0.box=original;
    var foreign=new Entity();foreign.box=new AABB(2001.1,64,2018.1,2001.9,65.9,2018.9);server.level.bodies.add(foreign);step(rt,ports);check(rt.port.writes()==writes&&rt.root.sequence()==seq,"unknown entity inside car blocks durable physical attempt");server.level.bodies.remove(foreign);
    server.level.bodies.remove(v0);step(rt,ports);check(rt.port.writes()==writes&&rt.root.sequence()==seq&&rt.root.lifts.manifest(id(5)).size()==21,"missing body cannot release custody");server.level.bodies.add(v0);
    var moveCounts=bodies.subList(0,20).stream().map(v->v.motionCalls).toList();
    NativePlayerCarrierAudit.phase(rt,ports,Phase.OPENING,100,w);boolean allTranslated=true;for(int i=0;i<20;i++)allTranslated&=bodies.get(i).motionCalls-moveCounts.get(i)==21;
    check(allTranslated&&player.getBoundingBox().minY==69,"all original bodies translated over 21 actual model steps");
    NativePlayerCarrierAudit.phase(rt,ports,Phase.ALIGHT,12,w);rt.post();presence.movementTick(new EntityTickEvent.Pre(v0));check(v0.isNoAi(),"NPC waits in own lane until departing player exits");
    NativePlayerCarrierAudit.drive(rt,w,()->NativePlayerCarrierAudit.centered(player,sb.egress().getFirst()),600);check(step(rt,ports).reason().equals("ALIGHT_PARTIAL"),"player independently exits, retains NPC custody");posts(rt);check(w.releases==1&&rt.root.lifts.ticket(player.getUUID()).isEmpty()&&rt.root.lifts.manifest(id(5)).size()==20,"player released exactly once");
    // Reverse ticket order, distinct physical landing cells. No NPC movement while player crosses.
    for(int i=19;i>=0;i--){var v=bodies.get(i);var e=sb.egress().get(20-i);guide(rt,presence,v,cell(2001,69,2024));
      if(e.z()==2025)walk(rt,presence,v,cell(e.x(),69,2024),e);
      else walk(rt,presence,v,cell(2000,69,2024),cell(2000,69,2027),cell(e.x(),69,2027),e);
      var r=step(rt,ports);check(r.reason().equals(i==0?"ALIGHT_COMPLETE":"ALIGHT_PARTIAL"),"one verified egress "+i+" "+r);check(rt.root.people.require(persons.get(i)).anchor().equals(b.id())&&rt.root.people.require(persons.get(i)).body().entity().equals(v.getUUID()),"same original body and arrival "+i);
    }
    check(rt.root.lifts.manifest(id(5)).isEmpty()&&car(rt).phase()==Phase.BOARD,"all original custody released only after distinct exits");check(rt.root.lifts.ticket(persons.getLast()).orElseThrow().state()==TicketState.WAITING,"overflow still original ticket");
    check(bodies.subList(0,20).stream().map(NativeSharedCapacityAudit::feet).distinct().count()==20,"20 distinct NPC egress positions plus one player");
    System.out.println("NATIVE_SHARED_CAPACITY_API_DOUBLE_PASS checks="+checks+" setup_claims="+keys.size()+" capacity=21 npc=20 player=1 waiting=1 steps=21 native=NOT_RUN");
   }
  }finally{rt.stop();}check(first!=null&&second!=null&&!NativeStationPresence.softPair(first,second),"closed runtime has no pair authority");if(args.length>0)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]),StandardCopyOption.REPLACE_EXISTING);
  }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
