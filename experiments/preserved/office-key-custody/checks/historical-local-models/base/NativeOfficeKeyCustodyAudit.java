package com.simblocktower.k3;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.OfficeBook.*;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.neoforge.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Actual production core, station and native custody candidate on explicitly hand-written API doubles.
 * Fixture construction and player movement are controlled; not a product reception/asset, actual NeoForge
 * inventory transaction, input exclusivity across the whole world, pathfinding or crash-consistency proof. */
public final class NativeOfficeKeyCustodyAudit {
 static int checks;
 static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static UUID id(long n){return new UUID(0x4b334b4559L,n);}
 static final OfficeBook.AcceptanceProof ACCEPT=(o,p,t)->true; // negotiated outcome fixture only
 static void until(ServerFoundationRuntime rt,BooleanSupplier condition)throws Exception{long end=System.nanoTime()+20_000_000_000L;while(!condition.getAsBoolean()){rt.post();if(System.nanoTime()>end)throw new AssertionError("runtime timeout, sequence="+rt.root.sequence());Thread.sleep(1);}}
 static void posts(ServerFoundationRuntime rt,int count){for(int i=0;i<count;i++)rt.post();}
 static <T>T run(ServerFoundationRuntime rt,java.util.function.Supplier<Transition<T>> cmd)throws Exception{return NativeStationPresenceAudit.run(rt,cmd);}
 static record Rec(K3OfficeFixture room,ReceptionBook.Layout layout,RoomVolumeReadback.Profile profile,UUID staff,UUID customer,ServerPlayer player){}
 static Rec prepare(ServerFoundationRuntime rt,K3OfficeFixture room,long base)throws Exception{
  var nodes=new ArrayList<Node>();var specs=new ArrayList<Spec>();var exterior=new HashMap<CellKey,String>();var ids=new ArrayList<UUID>();
  // Seven distinct physical station footprints on a disposable flat platform, not the D1 full reception design.
  for(int n=0;n<7;n++){var floor=new CellKey(room.origin.dimension(),room.origin.x()+7+n,room.origin.y(),room.origin.z()+2);var foot=new CellKey(floor.dimension(),floor.x(),floor.y()+1,floor.z());var above=new CellKey(floor.dimension(),floor.x(),floor.y()+2,floor.z());
   var node=new Node(id(base+n),room.tower,foot,NodeKind.INTERIOR);nodes.add(node);ids.add(node.id());specs.add(new Spec(floor,"stone",List.of()));exterior.put(foot,"air");exterior.put(above,"air");
   rt.port.watch(floor);rt.port.watch(foot);rt.port.watch(above);room.level.setBlock(new BlockPos(floor.x(),floor.y(),floor.z()),Blocks.STONE_BRICKS.defaultBlockState(),3);
   run(rt,()->rt.root.routes.planNode(node));
  }
  var section=new Section(id(base+10),room.tower,Kind.RECEPTION,Policy.STRICT,specs);var layout=new ReceptionBook.Layout(room.tower,section.id(),ids.subList(0,4),ids.get(4),ids.get(5),ids.get(6));
  var edge=new Edge(id(base+11),nodes.get(0).id(),nodes.get(1).id(),Mode.WALK,1,1,true);run(rt,()->rt.root.routes.planEdge(edge));
  var profile=new RoomVolumeReadback.Profile("native-key-station-fixture-v1",section,exterior,nodes,List.of(edge),Map.of(edge.id(),List.of(nodes.get(0).anchor(),nodes.get(1).anchor())));
  run(rt,()->rt.root.builds.planRegister(section));for(var spec:specs){var token=rt.root.buildAssignments.assign(id(base+12),room.tower,section.id(),spec.cell(),10000).orElseThrow();boolean verified=false;
   for(int i=0;i<8;i++){var result=run(rt,()->rt.root.buildExecutor.planStep(token,rt.port,(w,o)->w.target().equals(o.fingerprint())?CellWorkDriver.Access.ALLOW:CellWorkDriver.Access.DENY));if(result.status()==CellWorkDriver.Status.VERIFIED){verified=true;break;}}
   ok(verified,"station floor physical verification");}
  var readback=new RoomVolumeReadback(profile,rt.root.builds,rt.root.routes,rt.root.world,rt.port);ok(readback.completeCheck(section).matches(),"entire declared platform footprint current");
  run(rt,()->rt.root.commissioning.planDeclare(RoomCommissioning.Intent.reception(layout)));ok(run(rt,()->rt.root.commissioning.planStep(section.id(),rt.port,readback)).progressed(),"normal seven-node commission");
  var staff=id(base+20);var app=id(base+21);var s=run(rt,()->rt.root.people.planCreate(staff,"Rental staff",Depth.PERSISTENT,layout.station(ReceptionBook.Role.RENTAL)));run(rt,()->rt.root.people.planEmployment(staff,s.revision(),new Job(Employment.TOWER,room.tower,ReceptionBook.Role.RENTAL.name())));run(rt,()->rt.root.reception.planAssign(room.tower,ReceptionBook.Role.RENTAL,staff,0));
  run(rt,()->rt.root.people.planCreate(app,"Applicant",Depth.VISITOR,layout.rentalHandover()));var player=new ServerPlayer(room.level);player.id=new UUID(0x5342544b33L,base==1000?103:203); // exact existing tower member; stub UUID field only
  player.box=new AABB(room.origin.x()+13.2,room.origin.y()+1,room.origin.z()+3.2,room.origin.x()+13.8,room.origin.y()+2.8,room.origin.z()+3.8);room.level.bodies.add(player);
  return new Rec(room,layout,profile,staff,app,player);
 }
 static Villager body(ServerFoundationRuntime rt,MinecraftServer server,NativeStationPresence port,UUID person)throws Exception{
  var request=port.requestInitialBody(person).orElseThrow();until(rt,()->request.state()==NativeStationPresence.SpawnState.CREATED);var v=(Villager)server.level.getEntity(request.entity());v.ground=true;var p=rt.root.people.require(person);run(rt,()->rt.root.people.planConfirmBody(person,p.body().generation(),v.getUUID(),port));ok(port.current(rt.root.people.require(person),p.anchor()),"actual candidate spawn and fresh confirmation");return v;
 }
 static KeyAction checkout(Rec r,int slot){var o=r.room.office();return new KeyAction(o.layout().room(),o.revision(),o.keyGeneration()+1,Transfer.CHECKOUT,r.player.getUUID(),r.player.getUUID(),null,null,new KeySlot(r.player.getUUID(),0,slot));}
 static KeyAction handover(Rec r,int source,int dest,Villager v){var o=r.room.office();var p=r.room.rt.root.people.require(r.customer);return new KeyAction(o.layout().room(),o.revision(),o.keyGeneration(),Transfer.HANDOVER,r.player.getUUID(),r.customer,new Terms(1000,20000,20000,"key-test-fixture"),new KeySlot(r.player.getUUID(),0,source),new KeySlot(v.getUUID(),p.body().generation(),dest));}
 static boolean empty(ServerPlayer p,int n){return p.getInventory().getItem(n).isEmpty();}
 static void atReturn(Rec r){var c=r.room.rt.root.routes.node(r.layout.returns()).orElseThrow().anchor();r.player.box=new AABB(c.x()+.2,c.y(),c.z()+1.2,c.x()+.8,c.y()+1.8,c.z()+1.8);}
 static void atRental(Rec r){var c=r.room.rt.root.routes.node(r.layout.rentalHandover()).orElseThrow().anchor();r.player.box=new AABB(c.x()+.2,c.y(),c.z()+1.2,c.x()+.8,c.y()+1.8,c.z()+1.8);}
 static void complete(ServerFoundationRuntime rt,NativeOfficeKeyCustody.Request r)throws Exception{until(rt,()->r.state()==NativeOfficeKeyCustody.State.COMPLETE||r.state()==NativeOfficeKeyCustody.State.AMBIGUOUS||r.state()==NativeOfficeKeyCustody.State.REJECTED||r.state()==NativeOfficeKeyCustody.State.COMMITTED_CHANGED);ok(r.state()==NativeOfficeKeyCustody.State.COMPLETE,"actual exact completion: "+r.state()+" "+r.reason());}
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-native-keys-");List<RoomVolumeReadback.Profile> profiles;KeyAction unresolved;UUID roomA,roomB;ServerPlayer pB;
  try{var rt=ServerFoundationRuntime.openBound(server,i->false,real->real);try{
   var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var b=new K3OfficeFixture(rt,server.level,3087,64,1033,200,K3FinalRoomBatch.INTERVAL);roomA=a.room();roomB=b.room();
   var probe=new K3RoomProbe(null,null);CombinedStorageBatchAudit.field(probe,"rt",rt);a.enqueueBuild(probe,true,Set.of());a.enqueueCommission(probe,true);b.enqueueBuild(probe,false,Set.of());b.enqueueCommission(probe,false);int setup=CombinedStorageBatchAudit.run(probe,rt);
   var ra=prepare(rt,a,1000);var rb=prepare(rt,b,2000);pB=rb.player;profiles=List.of(a.readback.profile(),b.readback.profile(),ra.profile,rb.profile);var port=rt.installStationPresence(profiles);
   var staffA=body(rt,server,port,ra.staff);var appA=body(rt,server,port,ra.customer);body(rt,server,port,rb.staff);body(rt,server,port,rb.customer);
   var custody=rt.installOfficeKeyCandidate(Items.OAK_PLANKS); // provisional non-product carrier, no registered key asset
   var first=checkout(ra,4);ra.player.getInventory().setItem(4,new ItemStack(Items.OAK_PLANKS));long seq=rt.root.sequence();ok(custody.request(first,ACCEPT).isEmpty()&&rt.root.sequence()==seq,"foreign item blocks checkout before journal");ra.player.getInventory().setItem(4,ItemStack.EMPTY);
   var req=custody.request(first,ACCEPT).orElseThrow();ok(empty(ra.player,4)&&custody.request(first,ACCEPT).isEmpty(),"no effect before ACK; same room cannot duplicate request");rt.post();ok(rt.lane.metrics().inFlight(),"prepare in flight");var foreign=new ItemStack(Items.OAK_PLANKS);ra.player.getInventory().setItem(4,foreign);
   until(rt,()->req.state()==NativeOfficeKeyCustody.State.WAIT_BEFORE);ok(a.office().phase()==Phase.AVAILABLE&&rt.root.offices.keyAction(a.room()).orElseThrow().equals(first)&&ra.player.getInventory().getItem(4)==foreign,"durable prepare late occupied slot preserved");
   var other=checkout(rb,5);var otherReq=custody.request(other,ACCEPT).orElseThrow();complete(rt,otherReq);ok(b.office().phase()==Phase.LOANED&&!empty(rb.player,5)&&req.state()==NativeOfficeKeyCustody.State.WAIT_BEFORE,"independent tower progresses");seq=rt.root.sequence();posts(rt,50);ok(rt.root.sequence()==seq&&ra.player.getInventory().getItem(4)==foreign,"50 Posts no retry journal or overwrite");ra.player.getInventory().setItem(4,ItemStack.EMPTY);complete(rt,req);ok(a.office().phase()==Phase.LOANED&&!empty(ra.player,4)&&rt.root.offices.keyAction(a.room()).isEmpty(),"actual first checkout");
   // Local duplicate rejection including a marked token in the wrong slot.
   var key=ra.player.getInventory().getItem(4);var hand=handover(ra,4,0,appA);ra.player.getInventory().setItem(7,key.copy());ok(custody.request(hand,ACCEPT).isEmpty(),"duplicate endpoint token refused");ra.player.getInventory().setItem(7,ItemStack.EMPTY);
   var hr=custody.request(hand,ACCEPT).orElseThrow();rt.post();ok(rt.lane.metrics().inFlight(),"handover prepare in flight");staffA.ground=false;until(rt,()->hr.state()==NativeOfficeKeyCustody.State.WAIT_BEFORE);ok(ra.player.getInventory().getItem(4)==key&&appA.getInventory().getItem(0).isEmpty(),"staff loss after prepare prevents effect");staffA.ground=true;
   appA.getInventory().denyInsert=true;seq=rt.root.sequence();posts(rt,20);ok(rt.root.sequence()==seq&&ra.player.getInventory().getItem(4)==key&&appA.getInventory().getItem(0).isEmpty(),"native-shaped transaction rollback preserves source; no journal retry");appA.getInventory().denyInsert=false;
   until(rt,()->hr.state()==NativeOfficeKeyCustody.State.COMPLETING);ok(empty(ra.player,4)&&!appA.getInventory().getItem(0).isEmpty()&&a.office().phase()==Phase.LOANED,"native exact effect precedes domain commit");
   var transferred=appA.getInventory().getItem(0);appA.getInventory().setItem(1,transferred);appA.getInventory().setItem(0,ItemStack.EMPTY);until(rt,()->hr.state()==NativeOfficeKeyCustody.State.WAIT_AFTER);seq=rt.root.sequence();posts(rt,20);ok(rt.root.sequence()==seq&&empty(ra.player,4)&&appA.getInventory().getItem(1)==transferred&&appA.getInventory().getItem(0).isEmpty()&&!hr.cancelBeforeEffect(),"moved destination key prevents completion and never replays effect");appA.getInventory().setItem(1,ItemStack.EMPTY);appA.getInventory().setItem(0,transferred);complete(rt,hr);ok(a.office().phase()==Phase.MOVING_IN&&a.office().holder().equals(ra.customer)&&rt.root.calendar.series(OfficeBook.rentSeries(a.room())).isEmpty(),"key/employee atomic, no fabricated arrival or rent");
   // Exact real slot return of the independent player-held key.
   var o=b.office();var back=new KeyAction(o.layout().room(),o.revision(),o.keyGeneration(),Transfer.RETURN,rb.player.getUUID(),null,null,other.to(),null);atReturn(rb);var ret=custody.request(back,ACCEPT).orElseThrow();complete(rt,ret);ok(b.office().phase()==Phase.AVAILABLE&&empty(rb.player,5),"player returns actual key to register, no second inventory");atRental(rb);
   var cancel=checkout(rb,6);var cr=custody.request(cancel,ACCEPT).orElseThrow();ok(cr.cancelBeforeEffect(),"known no-effect cancellation requested");until(rt,()->cr.state()==NativeOfficeKeyCustody.State.CANCELLED);ok(empty(rb.player,6)&&b.office().phase()==Phase.AVAILABLE&&rt.root.offices.keyAction(b.room()).isEmpty(),"durable cancellation no key effect");
   unresolved=checkout(rb,8);var pending=custody.request(unresolved,ACCEPT).orElseThrow();until(rt,()->pending.state()==NativeOfficeKeyCustody.State.COMPLETING);ok(!empty(rb.player,8)&&b.office().phase()==Phase.AVAILABLE&&rt.root.offices.keyAction(b.room()).isPresent(),"effect before shutdown, completion still queued");System.out.println("NATIVE_KEY_SESSION1_PASS setup="+setup+" checks="+checks);
  }finally{rt.stop();}
  server.level.getDataStorage().restore(server.level.getDataStorage().snapshot());var rt2=ServerFoundationRuntime.openBound(server,i->false,real->real);try{
   rt2.installStationPresence(profiles);var custody=rt2.installOfficeKeyCandidate(Items.OAK_PLANKS);ok(rt2.root.offices.keyAction(roomB).orElseThrow().equals(unresolved)&&rt2.root.offices.office(roomB).orElseThrow().phase()==Phase.AVAILABLE,"exact uncertain durable action survives normal reopen");System.out.println("REOPEN_INITIAL="+custody.inspectPending(roomB));posts(rt2,5);System.out.println("REOPEN_FRESH="+custody.inspectPending(roomB));ok(custody.inspectPending(roomB)==NativeOfficeKeyCustody.Observation.AFTER&&custody.request(unresolved,ACCEPT).isEmpty(),"AFTER endpoint observation is not permission to replay or finish automatically");long seq=rt2.root.sequence();posts(rt2,100);ok(rt2.root.sequence()==seq&&!empty(pB,8)&&rt2.root.offices.keyAction(roomB).isPresent(),"no reissue, cancellation or invented completion on restart");ok(rt2.root.offices.office(roomA).orElseThrow().phase()==Phase.MOVING_IN,"independent completed handover preserved");
  }finally{rt2.stop();}if(args.length==1)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]));System.out.println("NATIVE_KEY_CUSTODY_MODEL_PASS checks="+checks+"; API_DOUBLES_ONLY; NO_GLOBAL_EXCLUSIVITY_OR_RESTART_RECONCILIATION");
  }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
