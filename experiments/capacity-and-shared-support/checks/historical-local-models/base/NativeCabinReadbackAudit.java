package com.simblocktower.k3;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.journal.FileJournal;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.core.Direction;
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
 static net.minecraft.world.level.block.state.BlockState door(String value){
  var f=value.split(":");return Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.valueOf(f[1].toUpperCase(Locale.ROOT))).setValue(DoorBlock.HALF,f[3].equals("upper")?DoubleBlockHalf.UPPER:DoubleBlockHalf.LOWER).setValue(DoorBlock.HINGE,f[2].equals("left")?DoorHingeSide.LEFT:DoorHingeSide.RIGHT).setValue(DoorBlock.OPEN,f[4].equals("open")).setValue(DoorBlock.POWERED,false);
 }
 static void posts(ServerFoundationRuntime rt){for(int i=0;i<5;i++)rt.post();}
 static Action action(ServerFoundationRuntime rt){return rt.root.lifts.action(id(5)).orElseThrow();}
 static <T>T run(ServerFoundationRuntime rt,java.util.function.Supplier<com.simblocktower.foundation.journal.Transition<T>> cmd)throws Exception{return NativeStationPresenceAudit.run(rt,cmd);}
 static void progress(Result r){ok(r.outcome()==Outcome.PROGRESSED,r.toString());}
 public static void main(String[] args)throws Exception{
  var verified=new ArrayList<OperationId>();UUID saveId;
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-cabin-model-");
  try{var allow=new java.util.concurrent.atomic.AtomicBoolean(false);var rt=ServerFoundationRuntime.openBound(server,i->allow.get()&&i.cell().x()>=2000&&i.cell().x()<2004,real->real);saveId=rt.root.saveIdentity.identity().orElseThrow();try{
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
    // Fixture legitimately commissioned station leaves/support; new integration performs only the actual open/close effect.
    for(var station:service.stations()){
     var door=StationDoor.shape(service,layout,station.node(),false);
     for(var e:door.leaves().entrySet()){server.level.setBlock(pos(e.getKey()),door(e.getValue()),3);ok(run(rt,()->rt.root.world.planClaim(e.getKey(),tower,e.getValue(),rt.port)).code()==ACCEPTED,"exact door leaf claim");}
     for(var c:door.supports()){server.level.setBlock(pos(c),Blocks.STONE_BRICKS.defaultBlockState(),3);ok(run(rt,()->rt.root.world.planClaim(c,tower,"stone",rt.port)).code()==ACCEPTED,"door support claim");}
    }
    var old=action(rt);progress(run(rt,()->rt.root.lifts.planReconcile(old,FIXTURE)));
    var p=run(rt,()->rt.root.people.planCreate(id(12),"Rider",Depth.PERSISTENT,n0.id()));var v=new Villager(EntityTypes.VILLAGER,server.level);
    var reserved=run(rt,()->rt.root.people.planReserveBody(p.id(),p.revision(),v.getUUID(),BODY_FIXTURE));
    v.getPersistentData().putString(NativeStationPresence.BINDING_KEY,NativeStationPresence.bindingMarker(rt.root.saveIdentity.identity().orElseThrow(),p.id(),reserved.body().generation()));
    server.level.bodies.add(v);v.setNoAi(true);v.setPos(2001.5,64,2018.5);v.ground=true;
    run(rt,()->rt.root.people.planConfirmBody(p.id(),reserved.body().generation(),v.getUUID(),BODY_FIXTURE));
    var edge=new Edge(id(13),n0.id(),n1.id(),Mode.LIFT,1,1,true);run(rt,()->rt.root.routes.planEdge(edge));
    var trip=run(rt,()->rt.root.trips.planStart(p.id(),rt.root.people.require(p.id()).revision(),n1.id(),Set.of(Mode.LIFT),32));
    run(rt,()->rt.root.lifts.planQueue(p.id(),trip.serial(),trip.index(),service.id(),ACCESS,FIXTURE));
    // Model-only relocation for existing fixture boarding; not evidence of physical navigation.
    var initialBox=v.box;v.setPos(2002.5,64,2023.5);
    progress(run(rt,()->rt.root.lifts.planDispatch(action(rt),ACCESS,FIXTURE)));
    try(var doorMotion=rt.openCabinMotion(service.id(),palette)){
     var dp=new LiftStepper.Ports((person,t)->Optional.of(service.id()),ACCESS,FIXTURE,doorMotion);
     var opening=action(rt);var openId=StationDoor.id(opening);var closedShape=StationDoor.shape(service,layout,n0.id(),false);var openShape=StationDoor.shape(service,layout,n0.id(),true);
     var leaf=closedShape.leaves().keySet().stream().min(Comparator.comparingInt(CellKey::y)).orElseThrow();
     var doorBlocker=new Entity();doorBlocker.box=new AABB(leaf.x()+.1,leaf.y(),leaf.z()+.1,leaf.x()+.7,leaf.y()+1.8,leaf.z()+.7);server.level.bodies.add(doorBlocker);
     allow.set(true);long seq=rt.root.sequence();
     ok(run(rt,()->rt.root.liftStepper.planCar(id(5),dp)).reason().equals("GROUP_PREFLIGHT_WAIT"),"door sweep blocked before durable attempt");
     ok(rt.root.sequence()==seq&&rt.root.world.group(openId).isEmpty(),"no durable retry while door blocked");server.level.bodies.remove(doorBlocker);
     var support=closedShape.supports().iterator().next();server.level.setBlock(pos(support),Blocks.AIR.defaultBlockState(),3);
     ok(run(rt,()->rt.root.liftStepper.planCar(id(5),dp)).reason().equals("GROUP_PREFLIGHT_WAIT"),"missing support blocks opening");server.level.setBlock(pos(support),Blocks.STONE_BRICKS.defaultBlockState(),3);
     server.level.setBlock(pos(leaf),door(closedShape.leaves().get(leaf)).setValue(DoorBlock.POWERED,true),3);
     ok(run(rt,()->rt.root.liftStepper.planCar(id(5),dp)).reason().equals("GROUP_PREFLIGHT_WAIT"),"powered foreign state not overwritten");server.level.setBlock(pos(leaf),door(closedShape.leaves().get(leaf)),3);
     ok(run(rt,()->rt.root.liftStepper.planCar(id(5),dp)).reason().equals("GROUP_ATTEMPT_DURABLE"),"both halves reserved before write");
     server.level.bodies.add(doorBlocker);ok(run(rt,()->rt.root.liftStepper.planCar(id(5),dp)).reason().equals("GROUP_LATE_WAIT_NO_WRITE"),"late door body denied after ACK");server.level.bodies.remove(doorBlocker);
     ok(run(rt,()->rt.root.liftStepper.planCar(id(5),dp)).reason().equals("GROUP_ATTEMPT_DURABLE"),"same door original rearms");
     ok(run(rt,()->rt.root.liftStepper.planCar(id(5),dp)).reason().equals("GROUP_PHYSICAL_READBACK_CONFIRMED"),"both halves read back");
     ok(action(rt).equals(opening)&&rt.root.world.group(openId).orElseThrow().phase()==WorldMutationGateway.Phase.VERIFIED,"door receipt not logical OPEN by itself");
     ok(openShape.leaves().entrySet().stream().allMatch(e->e.getValue().equals(rt.port.observe(e.getKey()).fingerprint())),"all real adapter model door leaves open");
     server.level.setBlock(pos(leaf),door(closedShape.leaves().get(leaf)),3);ok(run(rt,()->rt.root.liftStepper.planCar(id(5),dp)).reason().equals("DOOR_FRESH_READBACK_WAIT"),"historical receipt does not prove current open door");server.level.setBlock(pos(leaf),door(openShape.leaves().get(leaf)),3);
     progress(run(rt,()->rt.root.liftStepper.planCar(id(5),dp)));progress(run(rt,()->rt.root.lifts.planExit(action(rt),FIXTURE)));
     var offers=run(rt,()->rt.root.lifts.planOffer(action(rt),ACCESS,FIXTURE));ok(offers.size()==1,"one durable offer");v.box=initialBox;v.ground=true;
     progress(run(rt,()->rt.root.lifts.planBoard(action(rt),List.of(p.id()),ACCESS,FIXTURE)));progress(run(rt,()->rt.root.lifts.planClose(action(rt))));
     var closing=action(rt);var closeResult=run(rt,()->rt.root.liftStepper.planCar(id(5),dp));ok(closeResult.reason().equals("GROUP_ATTEMPT_DURABLE"),"close exact original: "+closeResult);
     ok(run(rt,()->rt.root.liftStepper.planCar(id(5),dp)).reason().equals("GROUP_PHYSICAL_READBACK_CONFIRMED"),"close all actual leaves");
     ok(closedShape.leaves().entrySet().stream().allMatch(e->e.getValue().equals(rt.port.observe(e.getKey()).fingerprint())),"all leaves closed before dispatch");progress(run(rt,()->rt.root.liftStepper.planCar(id(5),dp)));
    }
    allow.set(false);writes=rt.port.writes();progress(run(rt,()->rt.root.lifts.planDispatch(action(rt),ACCESS,FIXTURE)));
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
    // New integration: claim the exact original trip path using the actual world port.
    // Setup uses modeled blocks and fixture boarding; it is NOT a native Minecraft run.
    var car=rt.root.lifts.car(id(5)).orElseThrow();var path=new ArrayList<Step>();var pose=initial;
    for(;;){var next=CabinGeometry.step(service,layout,car,pose,palette);if(next.isEmpty())break;path.add(next.get());pose=next.get().after().pose();}
    ok(path.size()==21,"complete DOCK-UP-Y-DOCK itinerary");
    var keys=new LinkedHashSet<CellKey>();for(var step:path)keys.addAll(step.expected().keySet());
    for(var c:keys){var expected=rt.port.observe(c).fingerprint();ok(run(rt,()->rt.root.world.planClaim(c,tower,expected,rt.port)).code()==ACCEPTED,"owned observed path cell");}
    try(var motion=rt.openCabinMotion(service.id(),palette)){
     var ports=new com.simblocktower.foundation.lift.LiftStepper.Ports((person,t)->Optional.of(service.id()),ACCESS,(check,act,svc,cc,affected,custody)->Proof.DENIED,motion);

     var first=rt.root.carrierGroup(moving,initial,palette).orElseThrow();long seq=rt.root.sequence();
     ok(run(rt,()->motion.planStep(moving,initial)).reason().equals("GROUP_PREFLIGHT_WAIT"),"no native permission");
     ok(rt.root.sequence()==seq&&rt.port.writes()==writes&&v.motionCalls==0,"denial is write-free");allow.set(true);
     var sourceDoor=StationDoor.shape(service,layout,n0.id(),false);var badLeaf=sourceDoor.leaves().entrySet().iterator().next();
     server.level.setBlock(pos(badLeaf.getKey()),door(badLeaf.getValue().replace(":closed",":open")),3);
     ok(run(rt,()->motion.planStep(moving,initial)).reason().equals("GROUP_PREFLIGHT_WAIT")&&rt.root.sequence()==seq,"carrier cannot move with changed source door");
     server.level.setBlock(pos(badLeaf.getKey()),door(badLeaf.getValue()),3);
     server.level.bodies.add(blocker);
     for(int i=0;i<3;i++)ok(run(rt,()->motion.planStep(moving,initial)).reason().equals("GROUP_PREFLIGHT_WAIT"),"stable foreign body waits");
     ok(rt.root.sequence()==seq&&v.motionCalls==0,"known wait creates no attempts");server.level.bodies.remove(blocker);
     ok(run(rt,()->motion.planStep(moving,initial)).reason().equals("GROUP_ATTEMPT_DURABLE")&&v.motionCalls==0,"no movement before durable attempt");
     server.level.bodies.add(blocker);
     ok(run(rt,()->motion.planStep(moving,initial)).reason().equals("GROUP_LATE_WAIT_NO_WRITE")&&rt.port.writes()==writes&&v.motionCalls==0,"late foreign body waits without effect");server.level.bodies.remove(blocker);
     int failedMoves=0;
     for(int i=0;i<path.size();i++){
      var step=path.get(i);var from=step.before().pose();var group=rt.root.carrierGroup(moving,from,palette).orElseThrow();
      if(i==0||i==8){
       // New fault: actual adapter has begun its writes but modeled body move refuses.
       // Source deck must remain for horizontal/up. External fixture repair is not a product write.
       var box=v.box;v.rejectMotion=true;
       ok(run(rt,()->rt.root.liftStepper.planCar(id(5),ports)).reason().equals("GROUP_ATTEMPT_DURABLE"),"fault original persisted");
       ok(run(rt,()->rt.root.liftStepper.planCar(id(5),ports)).outcome()==Outcome.BLOCKED,"ambiguous effect fenced");failedMoves++;
       ok(v.box==box&&rt.root.world.group(group.id()).orElseThrow().phase()==WorldMutationGateway.Phase.QUARANTINED,"same unmoved body, whole group quarantined");
       ok(step.before().cells().entrySet().stream().filter(e->e.getKey().y()==step.before().volume().minY()).allMatch(e->e.getValue().equals(rt.port.observe(e.getKey()).fingerprint())),"source deck retained after refused horizontal/up motion");
       long frozen=rt.root.sequence();ok(run(rt,()->rt.root.liftStepper.planCar(id(5),ports)).reason().equals("GROUP_RESTORED_BASELINE_WAIT"),"mixed world cannot be adopted");
       ok(rt.root.sequence()==frozen,"no durable spin on quarantine");
       paint(server.level,step.expected());v.rejectMotion=false;var effectCalls=v.motionCalls;var mutationCalls=rt.port.writes();
       ok(run(rt,()->rt.root.liftStepper.planCar(id(5),ports)).reason().equals("GROUP_RESTORED_BASELINE_NO_RECEIPT"),"fresh exact source and custody reopen same original");
       ok(v.motionCalls==effectCalls&&rt.port.writes()==mutationCalls&&rt.root.world.group(group.id()).orElseThrow().phase()==WorldMutationGateway.Phase.PREPARED,"reopen makes no physical effect or success receipt");
       ok(group.keys().stream().allMatch(c->rt.root.world.activeOperation(c).filter(group.id()::equals).isPresent()),"reservation retained across reopen");
      }
      ok(run(rt,()->rt.root.liftStepper.planCar(id(5),ports)).reason().equals("GROUP_ATTEMPT_DURABLE"),"exact durable original "+i);
      ok(run(rt,()->rt.root.liftStepper.planCar(id(5),ports)).reason().equals("GROUP_PHYSICAL_READBACK_CONFIRMED"),"stepper uses actual adapter "+i);
      ok(rt.root.world.group(group.id()).orElseThrow().phase()==WorldMutationGateway.Phase.VERIFIED,"exact durable group receipt "+i);verified.add(group.id());
      ok(v.motionCalls==i+1+failedMoves&&v.getUUID().equals(good.riders().getFirst().entity()),"one successful physical API move, same body "+i);
      ok(step.target().entrySet().stream().allMatch(e->e.getValue().equals(rt.port.observe(e.getKey()).fingerprint())),"complete actual model-cell readback "+i);
      ok(rt.root.lifts.action(id(5)).orElseThrow().equals(moving),"no fabricated Fleet ARRIVE "+i);
     }
     ok(Math.abs(v.box.minY-69)<.05&&Math.abs(v.box.minZ-b.minZ)<.05,"actual model body at destination");
     ok(rt.root.lifts.manifest(id(5)).size()==1&&rt.root.people.require(p.id()).body().entity().equals(v.getUUID()),"rider custody retained until real exit");
     var finalBox=v.box;v.box=new AABB(2001.2,69,2020.8,2001.8,70.95,2021.4);
     ok(run(rt,()->rt.root.liftStepper.planCar(id(5),ports)).reason().equals("CARRIER_DESTINATION_READBACK_WAIT"),"historical steps do not substitute for actual destination body");v.box=finalBox;
     long due=Math.max(rt.root.lifts.car(id(5)).orElseThrow().due(),rt.root.trips.trip(p.id()).orElseThrow().due());
     run(rt,()->rt.root.calendar.planAdvance(due,1000000,false));
     ok(run(rt,()->rt.root.liftStepper.planCar(id(5),ports)).reason().equals("SHAFT_OR_DOCK_UNVERIFIED"),"independent arrival evidence still required after all verified steps");
     // Separate fixture handoff ONLY to construct the return MOVING state. No assertion
     // of real door, boarding, alighting or physical anchor acceptance from these calls.
     progress(run(rt,()->rt.root.lifts.planArrive(moving,FIXTURE)));progress(run(rt,()->rt.root.lifts.planOpened(action(rt),FIXTURE)));progress(run(rt,()->rt.root.lifts.planExit(action(rt),FIXTURE)));
     progress(run(rt,()->rt.root.lifts.planClose(action(rt))));progress(run(rt,()->rt.root.lifts.planClosed(action(rt),FIXTURE)));
     var backEdge=new Edge(id(14),n1.id(),n0.id(),Mode.LIFT,1,1,true);run(rt,()->rt.root.routes.planEdge(backEdge));
     var back=run(rt,()->rt.root.trips.planStart(p.id(),rt.root.people.require(p.id()).revision(),n0.id(),Set.of(Mode.LIFT),32));
     run(rt,()->rt.root.lifts.planQueue(p.id(),back.serial(),back.index(),service.id(),ACCESS,FIXTURE));
     progress(run(rt,()->rt.root.lifts.planDispatch(action(rt),ACCESS,FIXTURE)));progress(run(rt,()->rt.root.lifts.planOpened(action(rt),FIXTURE)));progress(run(rt,()->rt.root.lifts.planExit(action(rt),FIXTURE)));
     ok(run(rt,()->rt.root.lifts.planOffer(action(rt),ACCESS,FIXTURE)).size()==1,"fixture return offer");progress(run(rt,()->rt.root.lifts.planBoard(action(rt),List.of(p.id()),ACCESS,FIXTURE)));progress(run(rt,()->rt.root.lifts.planClose(action(rt))));progress(run(rt,()->rt.root.lifts.planClosed(action(rt),FIXTURE)));progress(run(rt,()->rt.root.lifts.planDispatch(action(rt),ACCESS,FIXTURE)));
     var downAction=action(rt);var downCar=rt.root.lifts.car(id(5)).orElseThrow();var down=new ArrayList<Step>();var downPose=new Pose(69,8);
     for(;;){var next=CabinGeometry.step(service,layout,downCar,downPose,palette);if(next.isEmpty())break;down.add(next.get());downPose=next.get().after().pose();}
     ok(down.size()==13,"complete DOCK-DOWN-Y-DOCK itinerary");
     var downKeys=new LinkedHashSet<CellKey>();for(var step:down)downKeys.addAll(step.expected().keySet());
     for(var c:downKeys)if(rt.root.world.cellState(c).isEmpty()){var expected=rt.port.observe(c).fingerprint();ok(run(rt,()->rt.root.world.planClaim(c,tower,expected,rt.port)).code()==ACCEPTED,"owned observed return cell");}
     var failed=down.get(4);var failureId=CabinGeometry.stepId(downCar.id(),downCar.revision(),failed.before().pose());var preFailureId=CabinGeometry.stepId(downCar.id(),downCar.revision(),down.get(3).before().pose());
     var finalId=CabinGeometry.stepId(downCar.id(),downCar.revision(),down.getLast().before().pose());
     int priorCalls=v.motionCalls;long raw=downCar.due()+8;
     var driver=rt.root.driver(new com.simblocktower.foundation.SimulationDriver.Ports(a0->false,(a0,p0,t0)->com.simblocktower.foundation.business.CashTypes.RevenueProof.UNKNOWN,(a0,b0)->false,(a0,b0)->true),Set.of(Mode.LIFT),32,null,0,null,null,ports);
     rt.enableDriverPosts(()->raw,1000);boolean faultArmed=false,restored=false;long deadline=System.nanoTime()+30_000_000_000L;
     while(System.nanoTime()<deadline){
      rt.post();
      if(rt.lane.metrics().inFlight()){Thread.sleep(1);continue;}
      if(!faultArmed&&rt.root.world.group(preFailureId).filter(e->e.phase()==WorldMutationGateway.Phase.VERIFIED).isPresent()){v.rejectMotion=true;faultArmed=true;}
      if(faultArmed&&!restored&&rt.root.world.group(failureId).filter(e->e.phase()==WorldMutationGateway.Phase.QUARANTINED).isPresent()){
       ok(failed.after().cells().entrySet().stream().filter(e->e.getKey().y()==failed.after().volume().minY()).allMatch(e->e.getValue().equals(rt.port.observe(e.getKey()).fingerprint())),"target deck established before old downward support removed");
       // Actual external restore is a test setup, NOT a modeled successful in-product repair.
       paint(server.level,failed.expected());v.rejectMotion=false;restored=true;
      }
      if(rt.root.world.group(finalId).filter(e->e.phase()==WorldMutationGateway.Phase.VERIFIED).isPresent()&&rt.root.calendar.state().orElseThrow().cursor()==raw)break;
      Thread.sleep(1);
     }
     ok(faultArmed&&restored,"driver observed downward fault and allowed external baseline repair");
     ok(rt.root.world.group(finalId).filter(e->e.phase()==WorldMutationGateway.Phase.VERIFIED).isPresent(),"driver completed all actual adapter return steps");
     for(var step:down)verified.add(CabinGeometry.stepId(downCar.id(),downCar.revision(),step.before().pose()));
     ok(rt.root.calendar.state().orElseThrow().cursor()==raw&&driver.liftMetrics().waiting()>0,"physical microsteps did not block calendar progress");
     ok(v.motionCalls==priorCalls+down.size()+1&&Math.abs(v.box.minY-64)<.05&&v.getUUID().equals(good.riders().getFirst().entity()),"same body returned with 13 moves and one refused move");
     ok(rt.root.lifts.action(id(5)).orElseThrow().equals(downAction),"no forged destination arrival with denied evidence");
    }

   }
   ok(rt.port.watchMetrics().leases()==priorLeases,"scope released");
  }finally{rt.stop();}
  Path journal;try(var files=Files.walk(server.path)){journal=files.filter(Files::isRegularFile).filter(p->p.toString().endsWith(".journal")).findFirst().orElseThrow();}
  var checkpoint=server.path.resolve("carrier-checkpoint");
  ok(verified.size()==34&&new HashSet<>(verified).size()==34,"34 unique original operation IDs");
  try(var root=new SimulationRoot(new FileJournal(journal),java.util.random.RandomGenerator.getDefault(),saveId)){for(var op:verified)ok(root.world.group(op).orElseThrow().phase()==WorldMutationGateway.Phase.VERIFIED,"journal verified original "+op);root.exportCheckpoint(checkpoint);}
  try(var root=new SimulationRoot(new FileJournal(checkpoint),java.util.random.RandomGenerator.getDefault(),saveId)){for(var op:verified)ok(root.world.group(op).orElseThrow().phase()==WorldMutationGateway.Phase.VERIFIED,"checkpoint verified original "+op);}
  if(args.length>0){Files.copy(journal,Path.of(args[0]),StandardCopyOption.REPLACE_EXISTING);Files.copy(checkpoint,Path.of(args[0]+".checkpoint"),StandardCopyOption.REPLACE_EXISTING);}
  System.out.println("NATIVE_CABIN_MOTION_API_MODEL_PASS checks="+checks+" plus fixture commands; real adapter calls on API models, no native engine tested");
  }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
