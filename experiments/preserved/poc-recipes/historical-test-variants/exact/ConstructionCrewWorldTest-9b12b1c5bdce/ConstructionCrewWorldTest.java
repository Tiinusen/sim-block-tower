package com.simblocktower.minecraft;
import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.RoomTemplate.Material;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
/** Compile and drive the REAL ConstructionCrew, not a mock of its tick loop. */
public final class ConstructionCrewWorldTest{
 static int checks;
 static void ok(boolean b,String msg){checks++;if(!b)throw new AssertionError(msg);}
 static void execute(){
  Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Paid site",new Pos(0,64,8),5000,45);t.centeredCore=true;t.receptionBuilt=true;t.receptionStyle=1;
  ServerLevel level=new ServerLevel();
  for(int x=t.minX;x<=t.maxX;x++)for(int z=t.frontZ()-2;z<=t.frontZ()+Geometry.DEPTH+1;z++)
   level.setBlock(new BlockPos(x,t.core.y(),z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
  Map<Pos,Material> cells=new LinkedHashMap<>();cells.put(t.at(-2,0,1,5),Material.WALL);
  cells.put(t.at(-2,0,2,5),Material.WALL);cells.put(t.at(-1,0,1,5),Material.WALL);
  var job=ConstructionOrders.enqueue(t,ConstructionOrders.Type.SHELL,null,0,90,cells);
  var crew=new ConstructionCrew();var traffic=new TowerVisitorTraffic();Map<UUID,Tower> towers=Map.of(t.id,t);
  int[] commissions={0};
  for(int tick=0;tick<12000&&(!job.commissioned||!t.constructionWorkers.isEmpty());tick++){
   final int now=tick;
   crew.tick(level,towers,traffic,tick,Runnable::run,(tower,done,world)->commissions[0]++,(tower,pos,kind)->false);
  }
  ok(job.commissioned&&job.finished.size()==cells.size(),"all three real shell blocks built");
  ok(commissions[0]==1,"commission invoked once only");
  for(var p:cells.keySet())ok(level.getBlockState(MinecraftWorldView.bp(p)).is(Blocks.STONE_BRICKS),"actual wall block at "+p);
  ok(t.constructionWorkers.isEmpty(),"builders leave tower after job completed");
  ok(level.entities.values().stream().noneMatch(ConstructionCrew::isWorker),"no lingering worker entities");
  ok(level.entities.values().stream().noneMatch(e->e.teleports>0),"no worksite or exit teleport");
 }
 static void roofFromBelow(){
  Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Real roof",new Pos(0,64,8),15000,45);
  t.centeredCore=true;t.receptionBuilt=true;t.receptionStyle=1;
  ServerLevel l=new ServerLevel();for(int x=t.minX;x<=t.maxX;x++)for(int z=t.frontZ()-2;z<=t.frontZ()+Geometry.DEPTH+1;z++)
   l.setBlock(new BlockPos(x,t.core.y(),z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
  Map<Pos,Material> plan=new LinkedHashMap<>();
  // The target slab at Y+4 is anchored by a real Y+3 wall. There is no Y+5 floor for the
  // builder to stand on. This used to send it to the unbuilt floor above.
  Pos roof=t.at(-1,0,4,10);plan.put(roof,Material.CEILING);
  plan.put(t.at(-1,0,1,10),Material.WALL);plan.put(t.at(-1,0,2,10),Material.WALL);
  plan.put(t.at(-1,0,3,10),Material.WALL);
  var job=ConstructionOrders.enqueue(t,ConstructionOrders.Type.SHELL,null,0,70,plan);
  ok(job.cells.getLast().phase()==ConstructionOrders.Phase.CEILING,"roof belongs to paid floor's ceiling phase");
  ok(ConstructionCrew.workFloor(t,job,job.cells.getLast())==0,"worker must install ceiling from floor zero");
  ConstructionCrew crew=new ConstructionCrew();TowerVisitorTraffic nav=new TowerVisitorTraffic();
  for(int tick=0;tick<18000&&!job.commissioned;tick++)crew.tick(l,Map.of(t.id,t),nav,tick,Runnable::run,(a,b,c)->{},(a,b,c)->false);
  ok(job.commissioned,"real builder installs an upper roof from the actual lower floor");
  ok(l.getBlockState(MinecraftWorldView.bp(roof)).is(Blocks.QUARTZ_BLOCK),"roof is a physical ceiling block");
  ok(l.entities.values().stream().noneMatch(e->e.teleports>0),"roof built without teleport");
 }
 static void stairWithoutOtherTransport(){
  Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Stair access",new Pos(0,64,8),15000,45);
  t.centeredCore=true;t.receptionBuilt=true;t.receptionStyle=1;
  ServerLevel l=new ServerLevel();for(int x=t.minX;x<=t.maxX;x++)for(int z=t.frontZ()-2;z<=t.frontZ()+Geometry.DEPTH+1;z++)
   l.setBlock(new BlockPos(x,t.core.y(),z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
  var flight=StairwayBlueprint.plan(t,0,0);
  Map<Pos,Material> cells=new LinkedHashMap<>();
  for(Pos riser:flight.supports())cells.put(riser,Material.FLOOR);
  for(var step:flight.steps())cells.put(step.block(),Material.STAIR);
  // Old physical controller is cleared on successful purchase, never
  // replaced by one of the now-deleted full-block stair supports.
  Pos tool=new Pos(0,t.core.y()+1,t.frontZ()+TransitSystem.CORRIDOR_STAIR_Z);
  ok(flight.supports().isEmpty(),"open flight has no paid masonry risers");
  l.setBlock(MinecraftWorldView.bp(tool),Blocks.STAIR_MARKER.defaultBlockState(),3);
  t.playerPlacedPositions.add(tool);
  // The purchase path clears ONLY the old controller before enqueuing.
  l.setBlock(MinecraftWorldView.bp(tool),Blocks.AIR.defaultBlockState(),3);
  t.playerPlacedPositions.remove(tool);
  var job=ConstructionOrders.enqueue(t,ConstructionOrders.Type.TRANSIT,null,0,120,cells);
  job.transitAnchorX=0;
  var crew=new ConstructionCrew();var nav=new TowerVisitorTraffic();
  for(int tick=0;tick<16000&&!job.commissioned;tick++)
   crew.tick(l,Map.of(t.id,t),nav,tick,Runnable::run,(tower,done,world)->{},(tower,pos,kind)->false);
  ok(job.commissioned,"five physical stair treads installed without prior elevator/stair transport");
  ok(job.finished.size()==5,"only five paid diagonal treads, no filled risers");
  ok(l.getBlockState(MinecraftWorldView.bp(tool)).isAir(),"obsolete own controller cleared, not filled in");
  ok(!t.playerPlacedPositions.contains(tool),"owned controller does not remain player debris after installation");
  for(var step:flight.steps())ok(l.getBlockState(MinecraftWorldView.bp(step.block())).is(Blocks.STONE_STAIRS),"physical tread "+step.block());
  ok(l.entities.values().stream().noneMatch(e->e.teleports>0),"stair team did not teleport to upper floor");
 }
 static void replacementWorkerCompletesPrepaidJob(){
  Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Recovered paid job",new Pos(0,64,8),9000,40);
  t.centeredCore=true;t.receptionBuilt=true;t.receptionStyle=1;
  ServerLevel l=new ServerLevel();for(int x=t.minX;x<=t.maxX;x++)for(int z=t.frontZ()-2;z<=t.frontZ()+Geometry.DEPTH+1;z++)
   l.setBlock(new BlockPos(x,t.core.y(),z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
  Map<Pos,Material> target=new LinkedHashMap<>();
  for(int z=2;z<12;z++)target.put(t.at(3,0,1,z),Material.WALL);
  JobTracker tracker=new JobTracker();
  var order=ConstructionOrders.enqueue(t,ConstructionOrders.Type.SHELL,null,0,210,target);
  ConstructionCrew crew=new ConstructionCrew();TowerVisitorTraffic nav=new TowerVisitorTraffic();
  long tick=0;
  for(;tick<9000&&order.finished.isEmpty();tick++)crew.tick(l,Map.of(t.id,t),nav,tick,Runnable::run,
    (tower,job,level)->tracker.done++,(tower,pos,mat)->false);
  ok(!order.finished.isEmpty()&&!order.complete(),"site started before simulated Builder death");
  int doneBefore=order.finished.size();
  for(UUID actor:new ArrayList<>(t.constructionWorkers.values())){
   var entity=l.getEntity(actor);if(entity!=null)entity.discard();
   ConstructionCrew.workerDied(Map.of(t.id,t),actor);
  }
  ok(t.constructionWorkers.isEmpty(),"dead worker identity removed, paid job kept");
  for(;tick<22000&&!order.commissioned;tick++)crew.tick(l,Map.of(t.id,t),nav,tick,Runnable::run,
    (tower,job,level)->tracker.done++,(tower,pos,mat)->false);
  ok(order.commissioned&&order.finished.size()==target.size(),"new staff finishes paid remaining work");
  ok(tracker.done==1&&order.paid==210&&doneBefore<order.finished.size(),
    "recovery commissions once, with unchanged original price");
 }
 static final class JobTracker {int done;}
 static void upperFloorDeckReach(){
  Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Upper deck",new Pos(0,64,8),8000,45);
  t.centeredCore=true;t.receptionBuilt=true;t.receptionStyle=1;
  Pos floor1=t.at(1,1,0,11);
  var job=ConstructionOrders.enqueue(t,ConstructionOrders.Type.SHELL,null,1,50,Map.of(floor1,Material.FLOOR));
  ok(ConstructionCrew.workingFeetY(t,job,job.cells.getFirst())==floor1.y(),
     "upper deck worker stands on old roof, not on nonexistent new floor");
  ServerLevel l=new ServerLevel();
  for(int x=t.minX;x<=t.maxX;x++)for(int z=t.frontZ();z<t.frontZ()+Geometry.DEPTH;z++)
     l.setBlock(new BlockPos(x,floor1.y()-1,z),Blocks.QUARTZ_BLOCK.defaultBlockState(),3);
  ok(GuidedWalk.supported(l,new BlockPos(floor1.x()+1,floor1.y(),floor1.z())),
     "existing lower roof physically supports an upper-floor builder");
 }
 static void distantReachAndRoute(){
  Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Two-block reach",new Pos(0,64,8),15000,40);
  t.centeredCore=true;t.receptionBuilt=true;t.receptionStyle=1;
  ServerLevel l=new ServerLevel();
  for(int x=t.minX;x<=t.maxX;x++)for(int z=t.frontZ()-2;z<=t.frontZ()+Geometry.DEPTH+1;z++)
      l.setBlock(new BlockPos(x,t.core.y(),z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
  Pos work=t.at(0,0,1,12);
  // All eight immediately adjacent standing positions are blocked. The
  // corridor at Z14 is still reachable and exactly TWO blocks from work.
  for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)if(dx!=0||dz!=0)
      l.setBlock(new BlockPos(work.x()+dx,work.y(),work.z()+dz),Blocks.STONE_BRICKS.defaultBlockState(),3);
  var job=ConstructionOrders.enqueue(t,ConstructionOrders.Type.SHELL,null,0,100,Map.of(work,Material.WALL));
  ConstructionCrew crew=new ConstructionCrew();TowerVisitorTraffic traffic=new TowerVisitorTraffic();
  for(int tick=0;tick<12000&&!job.commissioned;tick++)
      crew.tick(l,Map.of(t.id,t),traffic,tick,Runnable::run,(a,b,c)->{},(a,b,c)->false);
  ok(job.commissioned,"Builder constructs a wall from reachable position 2 blocks away");
  ok(l.getBlockState(MinecraftWorldView.bp(work)).is(Blocks.STONE_BRICKS),
      "real block appears despite all immediate adjacent tiles blocked");
  ok(l.entities.values().stream().noneMatch(e->e.teleports>0),"worksite route does not teleport");
 }
 static void threeDistinctBuildersPerOrder(){
  Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Three per order",new Pos(0,64,8),25000,45);
  t.centeredCore=true;t.receptionBuilt=true;t.receptionStyle=1;
  ServerLevel l=new ServerLevel();for(int x=t.minX;x<=t.maxX;x++)for(int z=t.frontZ()-2;z<=t.frontZ()+Geometry.DEPTH+1;z++)
    l.setBlock(new BlockPos(x,t.core.y(),z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
  Map<Pos,Material> plan=new LinkedHashMap<>();
  for(int x=-3;x<=3;x++)for(int z=2;z<13;z++)plan.put(t.at(x,0,1,z),Material.WALL);
  var order=ConstructionOrders.enqueue(t,ConstructionOrders.Type.SHELL,null,0,2700,plan);
  ConstructionCrew crew=new ConstructionCrew();TowerVisitorTraffic traffic=new TowerVisitorTraffic();
  crew.tick(l,Map.of(t.id,t),traffic,0,Runnable::run,(a,b,c)->{},(a,b,c)->false);
  ok(t.constructionWorkers.size()==3,"exactly three physical builders spawned on one paid order");
  Set<BlockPos> locations=new HashSet<>();
  for(int member=0;member<3;member++){
   int slot=ConstructionCrew.workerSlot(order,member);
   ok(t.constructionWorkers.containsKey(slot),"team member "+member+" assigned to correct paid job");
   locations.add(l.getEntity(t.constructionWorkers.get(slot)).blockPosition());
  }
  ok(locations.size()==3,"all three builders initially spawn on different real tiles");
  ok(t.constructionJobs.size()==1,"three workers are one paid job, never three charges");
 }
 static void concurrentWallOrders(){
  Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Two paid wall teams",new Pos(0,64,8),18000,40);
  t.centeredCore=true;t.receptionBuilt=true;t.receptionStyle=1;
  ServerLevel l=new ServerLevel();for(int x=t.minX;x<=t.maxX;x++)for(int z=t.frontZ()-2;z<=t.frontZ()+Geometry.DEPTH+1;z++)
   l.setBlock(new BlockPos(x,t.core.y(),z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
  var left=ConstructionOrders.enqueue(t,ConstructionOrders.Type.SHELL,null,0,300,
      Map.of(t.at(-3,0,1,5),Material.WALL,t.at(-3,0,2,5),Material.WALL));
  var right=ConstructionOrders.enqueue(t,ConstructionOrders.Type.SHELL,null,0,300,
      Map.of(t.at(3,0,1,5),Material.WALL,t.at(3,0,2,5),Material.WALL));
  ConstructionCrew crew=new ConstructionCrew();TowerVisitorTraffic traffic=new TowerVisitorTraffic();
  crew.tick(l,Map.of(t.id,t),traffic,0,Runnable::run,(a,b,c)->{},(a,b,c)->false);
  ok(left.crewSlot!=right.crewSlot,"two independent side wall orders never share a crew");
  ok(t.constructionWorkers.containsKey(left.crewSlot)&&t.constructionWorkers.containsKey(right.crewSlot),
      "two separate visible builder identities spawned for two orders");
  for(int tick=1;tick<12000&&(!left.commissioned||!right.commissioned);tick++)
   crew.tick(l,Map.of(t.id,t),traffic,tick,Runnable::run,(a,b,c)->{},(a,b,c)->false);
  ok(left.commissioned&&right.commissioned,"both simultaneous paid side walls finish independently");
 }
 static void occupantSafety(){
  Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Safe construction",new Pos(0,64,8),15000,45);
  t.centeredCore=true;t.receptionBuilt=true;t.receptionStyle=1;
  ServerLevel l=new ServerLevel();for(int x=t.minX;x<=t.maxX;x++)for(int z=t.frontZ()-2;z<=t.frontZ()+Geometry.DEPTH+1;z++)
   l.setBlock(new BlockPos(x,t.core.y(),z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
  Pos target=t.at(2,0,1,6);var visitor=new net.minecraft.world.entity.npc.villager.Villager(l);
  visitor.setPos(target.x()+.5,target.y(),target.z()+.5);
  var job=ConstructionOrders.enqueue(t,ConstructionOrders.Type.SHELL,null,0,40,Map.of(target,Material.WALL));
  var crew=new ConstructionCrew();var traffic=new TowerVisitorTraffic();
  for(int tick=0;tick<10000&&!job.commissioned;tick++)
   crew.tick(l,Map.of(t.id,t),traffic,tick,Runnable::run,(tower,done,world)->{},(tower,pos,material)->false);
  ok(job.commissioned,"occupied static shell wall can be built after local safety move");
  ok(visitor.isAlive()&&Math.abs(visitor.getX()-target.x()-.5)+Math.abs(visitor.getZ()-target.z()-.5)>0.5,
      "villager moved to a nearby supported cell, not deleted");
  ok(visitor.teleports<=2,"occupant rescue is bounded, not a remote pathfinding shortcut");
  Pos floor=t.at(-2,0,0,9);
  l.setBlock(MinecraftWorldView.bp(floor),Blocks.AIR.defaultBlockState(),3);
  var person=new net.minecraft.world.entity.npc.villager.Villager(l);
  person.setPos(floor.x()+.5,floor.y(),floor.z()+.5);
  var deck=ConstructionOrders.enqueue(t,ConstructionOrders.Type.SHELL,null,0,15,Map.of(floor,Material.FLOOR));
  for(int tick=0;tick<10000&&!deck.commissioned;tick++)
   crew.tick(l,Map.of(t.id,t),traffic,20000+tick,Runnable::run,(tower,done,world)->{},(tower,pos,material)->false);
  ok(deck.commissioned,"missing floor can be replaced under a protected villager");
  ok(Math.abs(person.getY()-(floor.y()+1))<.01,"floor occupant lifted exactly one Y before placing deck");
  ok(l.getBlockState(MinecraftWorldView.bp(floor)).is(Blocks.SMOOTH_STONE),"actual floor placed after safe lift");
 }
 static void distinctSpecialists(){
  Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Transport builders",new Pos(0,64,8),15000,45);
  t.centeredCore=true;t.receptionBuilt=true;t.receptionStyle=1;
  ServerLevel l=new ServerLevel();for(int x=t.minX;x<=t.maxX;x++)for(int z=t.frontZ()-2;z<=t.frontZ()+Geometry.DEPTH+1;z++)
   l.setBlock(new BlockPos(x,t.core.y(),z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
  var stairs=ConstructionOrders.enqueue(t,ConstructionOrders.Type.TRANSIT,null,0,120,
      Map.of(t.at(-2,0,1,14),Material.STAIR));
  stairs.transitAnchorX=0;
  var elevator=ConstructionOrders.enqueue(t,ConstructionOrders.Type.ELEVATOR,null,0,120,
      Map.of(t.at(2,0,1,5),Material.WALL));
  elevator.liftKind=com.simblocktower.core.RoomTemplate.Kind.ELEVATOR_SERVICE;
  ConstructionCrew crew=new ConstructionCrew();TowerVisitorTraffic nav=new TowerVisitorTraffic();
  crew.tick(l,Map.of(t.id,t),nav,0,Runnable::run,(a,b,c)->{},(a,b,c)->false);
  ok(stairs.crewSlot!=elevator.crewSlot,"different paid orders have their own persistent crew slots");
  ok(t.constructionWorkers.containsKey(stairs.crewSlot),"stair worker spawned on its own order slot");
  ok(t.constructionWorkers.containsKey(elevator.crewSlot),"elevator worker spawned on its own order slot");
  ok(!Objects.equals(t.constructionWorkers.get(stairs.crewSlot),t.constructionWorkers.get(elevator.crewSlot)),
      "stair and elevator workers are distinct physical villagers");
 }
 static void noFloatingInAnyBuildType(){
  Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Unsupported build",new Pos(0,64,8),20000,45);
  t.centeredCore=true;t.receptionBuilt=true;t.receptionStyle=1;
  ServerLevel l=new ServerLevel();
  for(int x=t.minX;x<=t.maxX;x++)for(int z=t.frontZ()-2;z<=t.frontZ()+Geometry.DEPTH+1;z++)
    l.setBlock(new BlockPos(x,64,z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
  Pos floating=t.at(3,2,2,10);
  var job=ConstructionOrders.enqueue(t,ConstructionOrders.Type.SHELL,null,2,100,Map.of(floating,Material.WALL));
  ConstructionCrew crew=new ConstructionCrew();TowerVisitorTraffic nav=new TowerVisitorTraffic();
  for(int tick=0;tick<1100;tick++)crew.tick(l,Map.of(t.id,t),nav,tick,Runnable::run,(a,b,c)->{},(a,b,c)->false);
  ok(!job.commissioned&&!job.finished.contains(floating),"unsupported cell stays PAID, not commissioned");
  ok(l.getBlockState(MinecraftWorldView.bp(floating)).isAir(),"even group deadlock cannot place a floating block");
  // A diagonal touches at a corner, not any of the six valid attachment
  // faces. This is especially important for the ascending staircase.
  var task=job.cells.getFirst();
  BlockPos at=MinecraftWorldView.bp(floating);
  l.setBlock(at.offset(1,1,0),Blocks.STONE_BRICKS.defaultBlockState(),3);
  ok(!ConstructionCrew.structurallySupported(l,job,task),"diagonal-only neighbour is NOT structural support");
  l.setBlock(at.offset(1,0,0),Blocks.STONE_BRICKS.defaultBlockState(),3);
  ok(ConstructionCrew.structurallySupported(l,job,task),"direct six-face neighbour enables installation");
 }
 static void crewWideRescueCanCompleteSupportedJob(){
  Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Blocked work crew",new Pos(0,64,8),20000,45);
  t.centeredCore=true;t.receptionBuilt=true;t.receptionStyle=1;
  ServerLevel l=new ServerLevel();
  for(int x=t.minX;x<=t.maxX;x++)for(int z=t.frontZ()-2;z<=t.frontZ()+Geometry.DEPTH+1;z++)
    l.setBlock(new BlockPos(x,64,z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
  Pos p=t.at(4,0,1,8);
  // Paid elevator cells, stranded crew in a closed original shaft chamber.
  var job=ConstructionOrders.enqueue(t,ConstructionOrders.Type.ELEVATOR,null,0,120,
    Map.of(p,Material.WALL));
  job.liftKind=com.simblocktower.core.RoomTemplate.Kind.ELEVATOR_SERVICE;
  ConstructionCrew crew=new ConstructionCrew();TowerVisitorTraffic nav=new TowerVisitorTraffic();
  crew.tick(l,Map.of(t.id,t),nav,0,Runnable::run,(a,b,c)->{},(a,b,c)->false);
  ok(t.constructionWorkers.size()==2,"two transport crew members required for deadlock recovery");
  for(UUID id:t.constructionWorkers.values()){
    var worker=l.getEntity(id);worker.setPos(.5,65,6.5);
  }
  for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)if(dx!=0||dz!=0)
    for(int y=65;y<=66;y++)l.setBlock(new BlockPos(dx,y,6+dz),Blocks.STONE_BRICKS.defaultBlockState(),3);
  for(int tick=1;tick<1800&&!job.commissioned;tick++)
    crew.tick(l,Map.of(t.id,t),nav,tick,Runnable::run,(a,b,c)->{},(a,b,c)->false);
  ok(job.commissioned,"entire trapped crew eventually recovers and commissions supported lift cell");
  ok(l.getBlockState(MinecraftWorldView.bp(p)).is(Blocks.STONE_BRICKS),"remote result is the actual canonical lift cell");
  ok(l.entities.values().stream().filter(ConstructionCrew::isWorker).anyMatch(e->e.teleports>0),
    "emergency recovery used the explicitly approved corridor teleport, not normal movement");
 }
 static void deferredDoorwayCloseout(){
  Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Doorway test",new Pos(0,64,8),12000,45);
  t.centeredCore=true;t.receptionBuilt=true;t.receptionStyle=1;
  ServerLevel l=new ServerLevel();
  for(int x=t.minX;x<=t.maxX;x++)for(int z=t.frontZ()-2;z<=t.frontZ()+Geometry.DEPTH+1;z++)
   l.setBlock(new BlockPos(x,64,z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
  for(int x:new int[]{-1,1})for(int z=10;z<=13;z++)for(int y=65;y<=66;y++)
   l.setBlock(new BlockPos(x,y,t.frontZ()+z),Blocks.STONE_BRICKS.defaultBlockState(),3);
  for(int x=-1;x<=1;x++)for(int y=65;y<=66;y++)
   l.setBlock(new BlockPos(x,y,t.frontZ()+10),Blocks.STONE_BRICKS.defaultBlockState(),3);
  Pos low=t.at(0,0,1,13),high=t.at(0,0,2,13);
  var cells=new LinkedHashMap<Pos,Material>();cells.put(low,Material.WALL);cells.put(high,Material.WALL);
  var job=ConstructionOrders.enqueue(t,ConstructionOrders.Type.ROOM,null,0,200,cells);
  var crew=new ConstructionCrew();var nav=new TowerVisitorTraffic();
  crew.tick(l,Map.of(t.id,t),nav,0,Runnable::run,(a,b,c)->{},(a,b,c)->false);
  ok(t.constructionWorkers.size()==3,"normal room gets three Builders");
  int z=11;
  for(var id:t.constructionWorkers.values()){
   var worker=l.getEntity(id);worker.setPos(.5,65,t.frontZ()+z+.5);z=Math.min(12,z+1);
  }
  ok(ConstructionCrew.wouldSealCrewExit(l,t,job,job.cells.getFirst()),"lower seal blocks crew exit");
  ok(ConstructionCrew.wouldSealCrewExit(l,t,job,job.cells.getLast()),"upper seal blocks crew exit");
  for(int tick=1;tick<4000&&!job.commissioned;tick++)
   crew.tick(l,Map.of(t.id,t),nav,tick,Runnable::run,(a,b,c)->{},(a,b,c)->false);
  ok(job.commissioned,"all paid closing blocks installed after crew evacuated");
  ok(l.getBlockState(MinecraftWorldView.bp(low)).is(Blocks.STONE_BRICKS),"lower seal installed");
  ok(l.getBlockState(MinecraftWorldView.bp(high)).is(Blocks.STONE_BRICKS),"upper seal installed");
  ok(l.entities.values().stream().noneMatch(e->e.teleports>0),
    "ordinary planned closeout never teleports Builders");
 }
 public static void main(String[]a){deferredDoorwayCloseout();execute();roofFromBelow();stairWithoutOtherTransport();noFloatingInAnyBuildType();crewWideRescueCanCompleteSupportedJob();distinctSpecialists();concurrentWallOrders();threeDistinctBuildersPerOrder();upperFloorDeckReach();distantReachAndRoute();occupantSafety();replacementWorkerCompletesPrepaidJob();System.out.println("PASS "+checks+" ConstructionCrew physical build, roof from below, distinct specialists, commission and exit");}
}
