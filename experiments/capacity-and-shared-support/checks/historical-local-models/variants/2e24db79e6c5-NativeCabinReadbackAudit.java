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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.phys.AABB;
import java.nio.file.*;
import java.util.*;
import static com.simblocktower.neoforge.NativeCabinReadback.Status.*;

/** Real Fleet/person/journal and native adapter, explicit model poses/blocks/events only.
 * Fixture commission/board proofs deliberately do not stand for actual Minecraft effects. */
public final class NativeCabinReadbackAudit {
 static int checks;
 static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static UUID id(long n){return new UUID(5300,n);}
 static final String DIM="minecraft:overworld";
 static final EvidencePort FIXTURE=(check,a,s,c,affected,custody)->Proof.PHYSICAL;
 static final AccessPolicy ACCESS=(p,s)->true;
 static final BodyPort BODY_FIXTURE=new BodyPort(){public boolean safeToSpawn(Person p,Node n){return true;}public boolean safeToUnbind(Person p){return false;}public boolean uniqueBodyAt(Person p,UUID e,long g,Node n){return true;}public boolean uniqueCurrentBody(Person p,UUID e,long g){return true;}};
 static BlockPos pos(CellKey c){return new BlockPos(c.x(),c.y(),c.z());}
 static void paint(ServerLevel level,Map<CellKey,String> cells){for(var e:cells.entrySet())level.setBlock(pos(e.getKey()),switch(e.getValue()){case "air"->Blocks.AIR.defaultBlockState();case "iron"->Blocks.IRON_BLOCK.defaultBlockState();case "glass"->Blocks.GLASS.defaultBlockState();default->throw new AssertionError();},3);}
 static void posts(ServerFoundationRuntime rt){for(int i=0;i<5;i++)rt.post();}
 static Action action(ServerFoundationRuntime rt){return rt.root.lifts.action(id(5)).orElseThrow();}
 static <T>T run(ServerFoundationRuntime rt,java.util.function.Supplier<com.simblocktower.foundation.journal.Transition<T>> cmd)throws Exception{return NativeStationPresenceAudit.run(rt,cmd);}
 static void progress(Result r){ok(r.outcome()==Outcome.PROGRESSED,r.toString());}
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-cabin-model-");
  try{var rt=ServerFoundationRuntime.openBound(server,i->false,real->real);try{
   var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var probe=new K3RoomProbe(null,null);CombinedStorageBatchAudit.field(probe,"rt",rt);a.enqueue(probe,true);CombinedStorageBatchAudit.run(probe,rt);
   rt.installStationPresence(List.of(a.readback.profile()));
   var owner=new Actor(id(2),false);var host=new Actor(id(1),true);var tower=new TowerId(id(3));
   run(rt,()->rt.root.towers.planIssue(host,tower.value(),owner.player()));
   run(rt,()->rt.root.towers.planPlace(owner,tower.value(),0,"Lift readback fixture",new Placement(new CellKey(DIM,2000,64,2009),Facing.NORTH,new Template(24,24,5,10),new HeightLimits(-64,320))));
   run(rt,()->rt.root.floors.planRegister(tower,1));
   var n0=new Node(id(10),tower,new CellKey(DIM,2002,64,2022),NodeKind.INTERIOR);var n1=new Node(id(11),tower,new CellKey(DIM,2002,69,2022),NodeKind.INTERIOR);
   run(rt,()->rt.root.routes.planNode(n0));run(rt,()->rt.root.routes.planNode(n1));
   var service=new Service(id(4),tower,Profile.STANDARD,2,1,6,List.of(new Station(n0.id(),64),new Station(n1.id(),69)));
   var layout=new Layout(DIM,2000,2009,Axis.Z_POS,4,5,VerticalReference.STANDING_FEET);var palette=new Palette("iron","iron","glass");var initial=new Pose(64,8);
   run(rt,()->rt.root.lifts.planRegister(service,id(5),n0.id(),layout,(s,l,c,i)->true));
   var shape=CabinGeometry.shape(service,layout,initial,true,palette);paint(server.level,shape.cells());
   var priorLeases=rt.port.watchMetrics().leases();var writes=rt.port.writes();
   try(var read=rt.openCabinReadback(service.id(),palette)){
    ok(read.dock(action(rt)).status()==WAIT_LOADED,"unobserved chunks not assumed available");posts(rt);
    ok(read.dock(action(rt)).status()==MATCH,"complete dock shape readback");
    var old=action(rt);progress(run(rt,()->rt.root.lifts.planReconcile(old,FIXTURE)));
    var p=run(rt,()->rt.root.people.planCreate(id(12),"Rider",Depth.PERSISTENT,n0.id()));var v=new Villager(EntityTypes.VILLAGER,server.level);
    var reserved=run(rt,()->rt.root.people.planReserveBody(p.id(),p.revision(),v.getUUID(),BODY_FIXTURE));
    v.getPersistentData().putString(NativeStationPresence.BINDING_KEY,NativeStationPresence.bindingMarker(rt.root.saveIdentity.identity().orElseThrow(),p.id(),reserved.body().generation()));
    server.level.bodies.add(v);v.setNoAi(true);v.setPos(2001.5,64,2018.5);v.ground=true;
    run(rt,()->rt.root.people.planConfirmBody(p.id(),reserved.body().generation(),v.getUUID(),BODY_FIXTURE));
    var edge=new Edge(id(13),n0.id(),n1.id(),Mode.LIFT,1,1,true);run(rt,()->rt.root.routes.planEdge(edge));
    var trip=run(rt,()->rt.root.trips.planStart(p.id(),rt.root.people.require(p.id()).revision(),n1.id(),Set.of(Mode.LIFT),32));
    run(rt,()->rt.root.lifts.planQueue(p.id(),trip.serial(),trip.index(),service.id(),ACCESS,FIXTURE));
    progress(run(rt,()->rt.root.lifts.planDispatch(action(rt),ACCESS,FIXTURE)));progress(run(rt,()->rt.root.lifts.planOpened(action(rt),FIXTURE)));progress(run(rt,()->rt.root.lifts.planExit(action(rt),FIXTURE)));
    var offers=run(rt,()->rt.root.lifts.planOffer(action(rt),ACCESS,FIXTURE));ok(offers.size()==1,"one durable offer");
    progress(run(rt,()->rt.root.lifts.planBoard(action(rt),List.of(p.id()),ACCESS,FIXTURE)));progress(run(rt,()->rt.root.lifts.planClose(action(rt))));progress(run(rt,()->rt.root.lifts.planClosed(action(rt),FIXTURE)));progress(run(rt,()->rt.root.lifts.planDispatch(action(rt),ACCESS,FIXTURE)));
    var moving=action(rt);ok(read.step(old,initial).status()==STALE_ACTION,"old action does not authorize next step");ok(read.dock(moving).status()==NOT_A_STEP,"moving car cannot assert dock");
    var good=read.step(moving,initial);ok(good.status()==MATCH&&good.riders().size()==1&&good.riders().getFirst().entity().equals(v.getUUID())&&good.riders().getFirst().generation()==1,"exact manifest/body facts");
    ok(good.cells().size()==50,"full overlap and entering column sampled");
    var planned=CabinGeometry.step(service,layout,rt.root.lifts.car(id(5)).orElseThrow(),initial,palette).orElseThrow();
    var entering=planned.expected().keySet().stream().filter(c->!shape.cells().containsKey(c)).findFirst().orElseThrow();server.level.setBlock(pos(entering),Blocks.OBSIDIAN.defaultBlockState(),3);
    ok(read.step(moving,initial).status()==CELL_MISMATCH,"foreign block retained");server.level.setBlock(pos(entering),Blocks.AIR.defaultBlockState(),3);
    var chunk=server.level.getChunkSource().getChunkNow(entering.x()>>4,entering.z()>>4);chunk.bePositions.add(pos(entering));ok(read.step(moving,initial).status()==BLOCK_ENTITY,"pending BE at AIR still blocks");chunk.bePositions.clear();
    long key=ServerLevel.key(entering.x()>>4,entering.z()>>4);server.level.entitiesMissing.add(key);ok(read.step(moving,initial).status()==WAIT_LOADED,"missing entity data waits");server.level.entitiesMissing.clear();
    server.level.absent.add(key);ok(read.step(moving,initial).status()==WAIT_LOADED,"missing chunk waits without force load");server.level.absent.clear();posts(rt);
    var blocker=new Entity();blocker.box=new AABB(2002.1,64,2019.1,2002.7,65,2019.7);server.level.bodies.add(blocker);
    var blocked=read.step(moving,initial);ok(blocked.status()==WAIT_BODY&&blocked.blockers().contains(blocker.getUUID()),"unknown body is not silently acquired/removed");server.level.bodies.remove(blocker);
    v.setNoAi(false);ok(read.step(moving,initial).status()==RIDER_UNVERIFIED,"competing AI denied");v.setNoAi(true);
    v.ground=false;ok(read.step(moving,initial).status()==RIDER_UNVERIFIED,"unsupported rider denied");v.ground=true;
    var b=v.box;v.box=new AABB(2001.2,64,2020.8,2001.8,65.95,2021.4);ok(read.step(moving,initial).status()==RIDER_UNVERIFIED,"shallow body in open lip denied");v.box=b;
    var marker=v.getPersistentData().getString(NativeStationPresence.BINDING_KEY).orElseThrow();v.getPersistentData().putString(NativeStationPresence.BINDING_KEY,marker+"wrong");ok(read.step(moving,initial).status()==RIDER_UNVERIFIED,"wrong binding denied");v.getPersistentData().putString(NativeStationPresence.BINDING_KEY,marker);
    server.level.bodies.remove(v);ok(read.step(moving,initial).status()==RIDER_UNVERIFIED,"missing same UUID denied");server.level.bodies.add(v);
    ok(read.step(moving,initial).status()==MATCH,"cleared blockers allow fresh sample");ok(rt.port.writes()==writes&&rt.root.lifts.action(id(5)).orElseThrow().equals(moving)&&rt.root.lifts.manifest(id(5)).size()==1,"observer has no mutation or custody effect");
   }
   ok(rt.port.watchMetrics().leases()==priorLeases,"scope released");
  }finally{rt.stop();}
  System.out.println("NATIVE_CABIN_READBACK_MODEL_PASS checks="+checks+" plus fixture commands; no physical move or native engine tested");
  if(args.length>0){try(var files=Files.walk(server.path)){var f=files.filter(Files::isRegularFile).filter(p->p.toString().endsWith(".journal")).findFirst();if(f.isPresent())Files.copy(f.get(),Path.of(args[0]),StandardCopyOption.REPLACE_EXISTING);}}
  }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
