package com.simblocktower.k3;

import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.business.CashTypes;
import com.simblocktower.foundation.business.RoomVolumeReadback;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.construction.ScaffoldSupportRegistry.State;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.world.*;
import com.simblocktower.neoforge.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;
import static com.simblocktower.k3.NativeCabinReadbackAudit.*;

/** New composed loaded floor handoff candidate. First bodies are created by the native
 * station owner, no model relocation across scaffold, all support/build actions use ordinary Post.
 * Model collision/normal walk only, not a native Minecraft result. */
public final class SharedFloorCompositionAudit {
 static final TowerId T=new TowerId(id(600)); static final UUID FIRST=id(601),SECOND=id(602),FLOOR=id(603);
 static int checks;static void expect(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static CellKey c(int x,int y,int z){return new CellKey(DIM,x,y,z);}static CellKey dy(CellKey k,int y){return c(k.x(),k.y()+y,k.z());}
 static Node n(long id,int x,int z){return new Node(id(id),T,c(x,69,z),NodeKind.INTERIOR);}
 static Edge e(long id,Node a,Node b){return new Edge(id(id),a.id(),b.id(),Mode.WALK,1,1,true);}
 static Section section(long id,CellKey k){return new Section(id(id),T,Kind.ROOM,Policy.STRICT,List.of(new Spec(k,"stone",List.of())));}
 final MinecraftServer s=new MinecraftServer();ServerFoundationRuntime rt;NativeStationPresence presence;NativeMovementController movement;NativeScaffoldAccess access;long clock;
 final Map<UUID,UUID> bodies=new LinkedHashMap<>();final Map<CellKey,String> cells=new LinkedHashMap<>();
 final Node A=n(610,2002,2022), B=n(611,2008,2022), C1=n(612,2008,2021), C2=n(613,2008,2023), F=n(614,2003,2023), AS=n(615,2001,2022), FS=n(616,2003,2024);
 final Edge bridge=e(617,A,B),exit1=e(618,B,C1),exit2=e(619,B,C2),approach=e(620,AS,A),floorApproach=e(621,FS,F);
 final CellKey first=c(2003,68,2022);final Section aSection=section(622,dy(A.anchor(),-1)),fSection=section(623,dy(F.anchor(),-1)),work1=section(624,dy(C1.anchor(),1)),work2=section(625,dy(C2.anchor(),1)),floor=section(626,first);
 final WorksiteBook.SitePort assign=new WorksiteBook.SitePort(){public Optional<UUID> candidate(Person p,Task task){if(p.id().equals(FIRST)&&task.section().equals(work1.id()))return Optional.of(C1.id());if(p.id().equals(SECOND)&&task.section().equals(work2.id()))return Optional.of(C2.id());if(p.id().equals(FLOOR)&&task.section().equals(floor.id()))return Optional.of(F.id());return Optional.empty();}public boolean clear(Person p,WorksiteBook.Mandate m){return rt.root.routes.node(p.anchor()).filter(n->movement.safeAt(p,n)).isPresent();}};
 final WorksiteBook.SitePort locations=new WorksiteBook.SitePort(){public Optional<UUID> candidate(Person p,Task t){return Optional.empty();}public boolean clear(Person p,WorksiteBook.Mandate m){return assign.clear(p,m);}};
 void tick()throws Exception{
  if(presence!=null)for(var entity:List.copyOf(s.level.bodies))if(entity instanceof Villager v){
   if(!v.modelCarrierGroundLoss){v.modelCarrierGroundLoss=true;v.modelSupport=y->{var box=v.getBoundingBox();return s.level.getBlockState(pos(c((int)Math.floor((box.minX+box.maxX)/2),(int)Math.floor(y)-1,(int)Math.floor((box.minZ+box.maxZ)/2)))).is(Blocks.STONE_BRICKS);};}
   presence.movementTick(new EntityTickEvent.Pre(v));
   if(!v.isNoAi()){var path=v.getNavigation().getPath();var box=v.getBoundingBox();double tx=path!=null?path.getTarget().getX()+.5:v.getMoveControl().x,tz=path!=null?path.getTarget().getZ()+.5:v.getMoveControl().z;double dx=tx-(box.minX+box.maxX)/2,dz=tz-(box.minZ+box.maxZ)/2,len=Math.hypot(dx,dz);if(len>.001){double m=Math.min(1,.18/len);dx*=m;dz*=m;var sweep=new AABB(Math.min(box.minX,box.minX+dx),box.minY,Math.min(box.minZ,box.minZ+dz),Math.max(box.maxX,box.maxX+dx),box.maxY,Math.max(box.maxZ,box.maxZ+dz));if(s.level.noCollision(v,sweep)&&s.level.getEntitiesOfClass(Entity.class,sweep,b->b!=v).isEmpty())v.move(MoverType.SELF,new Vec3(dx,0,dz));}v.move(MoverType.SELF,new Vec3(0,-.01,0));}
  }
  clock++;rt.post();Thread.sleep(1);
 }
 void until(String why,BooleanSupplier check)throws Exception{for(int i=0;i<3500;i++){tick();if(!rt.lane.metrics().inFlight()&&check.getAsBoolean())return;}throw new AssertionError("bounded wait "+why+" bodies="+bodies+" support="+(!rt.lane.metrics().inFlight()?rt.root.scaffolds.activeAt(first):"ACK")+" posts="+rt.posts());}
 <V>V command(Supplier<Transition<V>> plan)throws Exception{var t=rt.lane.submit(plan).orElseThrow();until("command",()->t.state()!=AsyncCommandLane.State.QUEUED&&t.state()!=AsyncCommandLane.State.PERSISTING);expect(t.state()==AsyncCommandLane.State.SUCCEEDED,"command "+t.reason());return t.value();}
 Villager body(UUID person){var p=rt.root.people.require(person);if(p.body().state()!=BodyState.ACTIVE)return null;var v=s.level.getEntity(p.body().entity());if(!(v instanceof Villager b))return null;expect(rt.root.people.authorizes(person,b.getUUID(),p.body().generation()),"current original authority");var previous=bodies.putIfAbsent(person,b.getUUID());expect(previous==null||previous.equals(b.getUUID()),"same original body");return b;}
 boolean clearFirst(UUID person){var v=body(person);return v!=null&&v.getBoundingBox().minX>first.x()+1.03;}
 void create(UUID who,Node at)throws Exception{command(()->rt.root.people.planCreate(who,"Builder "+who,Depth.PERSISTENT,at.id()));until("spawn "+who,()->body(who)!=null);command(()->rt.root.people.planEmployment(who,rt.root.people.require(who).revision(),new Job(Employment.TOWER,T,"BUILDER")));}
 void mandate(UUID who,Section sec,Node at)throws Exception{command(()->rt.root.worksites.planAssign(who,T,sec.id(),sec.specs().getFirst().cell(),at.id(),Set.of(Mode.WALK),32,assign));}
 void platform(Node n){for(int y=64;y<69;y++)cells.put(c(n.anchor().x(),y,n.anchor().z()),"stone");cells.put(n.anchor(),"air");cells.put(dy(n.anchor(),1),"air");}
 RoomVolumeReadback.Profile profile(Section sec,Node origin,Node end,Edge edge){var external=new LinkedHashMap<CellKey,String>();for(var n:List.of(origin,end))for(var k:List.of(dy(n.anchor(),-1),n.anchor(),dy(n.anchor(),1)))if(!k.equals(sec.specs().getFirst().cell()))external.put(k,cells.get(k));return new RoomVolumeReadback.Profile("shared-floor-v1-"+sec.id(),sec,external,List.of(origin,end),List.of(edge),Map.of(edge.id(),List.of(origin.anchor(),end.anchor())));}
 void setup()throws Exception{
  var root=rt.root;var host=new Actor(id(627),true);var owner=new Actor(id(628),false);
  expect(command(()->root.towers.planIssue(host,T.value(),owner.player())),"issue");expect(command(()->root.towers.planPlace(owner,T.value(),0,"Shared floor arena",new Placement(c(2000,64,2009),Facing.NORTH,new Template(24,24,5,10),new HeightLimits(-64,320)),clock)),"place");expect(command(()->root.towers.planStart(host,clock)),"start clock");expect(command(()->root.floors.planRegister(T,1)),"upper floor");
  for(var node:List.of(A,B,C1,C2,F,AS,FS)){platform(node);expect(command(()->root.routes.planNode(node)),"node");}
  for(var edge:List.of(bridge,exit1,exit2,approach,floorApproach))expect(command(()->root.routes.planEdge(edge)),"edge");
  for(int x=2003;x<=2007;x++)for(int y=68;y<=70;y++)cells.put(c(x,y,2022),"air");
  rt.port.watchAll(cells.keySet());for(var ent:cells.entrySet())s.level.setBlock(pos(ent.getKey()),ent.getValue().equals("stone")?Blocks.STONE_BRICKS.defaultBlockState():Blocks.AIR.defaultBlockState(),3);
  until("loaded cells",()->cells.keySet().stream().allMatch(k->rt.port.observe(k).availability()==WorldCellsPort.Availability.ENTITY_TICKING));
  for(var sec:List.of(aSection,fSection,work1,work2))expect(command(()->root.builds.planRegister(sec)).pending()==1,"section");
  for(var sec:List.of(aSection,fSection)){var k=sec.specs().getFirst().cell();var token=root.buildAssignments.assign(id(629),T,sec.id(),k,10000).orElseThrow();for(int i=0;i<8;i++){var r=command(()->root.buildExecutor.planStep(token,rt.port,(w,o)->w.cell().equals(k)&&w.target().equals(o.fingerprint())?CellWorkDriver.Access.ALLOW:CellWorkDriver.Access.DENY));if(r.status()==CellWorkDriver.Status.VERIFIED)break;}expect(root.builds.task(sec.id(),k).orElseThrow().state()==BuildPlanRegistry.State.VERIFIED,"verified existing support");root.buildAssignments.release(token);}
  var keys=new ArrayList<>(cells.keySet());keys.remove(aSection.specs().getFirst().cell());keys.remove(fSection.specs().getFirst().cell());for(int i=0;i<keys.size();i+=32){var batch=List.copyOf(keys.subList(i,Math.min(i+32,keys.size())));expect(command(()->{var events=new ArrayList<Event>();for(var k:batch){var claim=root.world.planClaim(k,T,cells.get(k),rt.port);expect(claim.value().code()==WorldMutationGateway.Code.ACCEPTED,"claim "+k);events.addAll(claim.events());}return Transition.of(true,events);}),"claim batch");}
  var profiles=List.of(profile(aSection,AS,A,approach),profile(fSection,FS,F,floorApproach));for(var p:profiles)expect(new RoomVolumeReadback(p,root.builds,root.routes,root.world,rt.port).completeCheck(p.section()).matches(),"spawn profile");
  presence=rt.installStationPresence(profiles);movement=rt.installMovement();NativeScaffoldBlock.register(new net.neoforged.bus.api.IEventBus(){});access=rt.installScaffoldAccess(NativeScaffoldBlock.state(),List.of(new NativeScaffoldAccess.Span(bridge.id())));
  root.driver(new SimulationDriver.Ports(s0->false,(o,p,t)->CashTypes.RevenueProof.UNKNOWN,movement,(p,t)->false,null,0,null,0,movement),Set.of(Mode.WALK),64,null,0,new SimulationDriver.CrewPorts(rt.port,access.floorAccess(),access.floorWorksite(),(p,t)->p.id().equals(FLOOR)&&t.section().equals(floor.id()),3,16,100,locations),access.ports(8));rt.enableDriverPosts(()->clock,1000);
 }
 void exercise()throws Exception{
  var root=rt.root;var blocker=new Entity();blocker.box=new AABB(2008.2,69,2022.2,2008.8,70.8,2022.8);s.level.bodies.add(blocker);
  create(FIRST,A);mandate(FIRST,work1,C1);until("first clears shared cell",()->clearFirst(FIRST));
  create(SECOND,A);mandate(SECOND,work2,C2);until("two lease users clear of first support",()->root.scaffolds.activeAt(first).filter(v->v.state()==State.SUPPORTED&&v.users().keySet().equals(Set.of(FIRST,SECOND))).isPresent()&&clearFirst(FIRST)&&clearFirst(SECOND));
  var held=root.scaffolds.activeAt(first).orElseThrow();System.out.println("SHARED_FLOOR_TWO_USERS support="+held.spec().id()+" users="+held.users()+" post="+rt.posts());
  create(FLOOR,F);expect(command(()->root.builds.planRegister(floor)).pending()==1,"floor pending after lease formation");
  long before=rt.port.writes();mandate(FLOOR,floor,F);until("ordinary driver floor replacement",()->root.scaffolds.activeAt(first).filter(v->v.state()==State.PERMANENT).isPresent());var permanent=root.scaffolds.activeAt(first).orElseThrow();expect(permanent.spec().id().equals(held.spec().id())&&permanent.users().equals(held.users())&&root.resources.fenced(first),"shared users survive permanent handoff");expect(root.builds.task(floor.id(),first).orElseThrow().state()==BuildPlanRegistry.State.VERIFIED&&root.world.cellState(first).orElseThrow().expected().equals("stone")&&s.level.getBlockState(pos(first)).is(Blocks.STONE_BRICKS),"permanent verified in world and ledger");System.out.println("SHARED_FLOOR_PERMANENT sameSupport="+permanent.spec().id()+" users="+permanent.users()+" writeDelta="+(rt.port.writes()-before)+" post="+rt.posts());
  s.level.bodies.remove(blocker);until("both builders separate destination and no temporary lease",()->root.trips.trip(FIRST).isEmpty()&&root.trips.trip(SECOND).isEmpty()&&root.scaffolds.activeCount()==0&&root.people.require(FIRST).anchor().equals(C1.id())&&root.people.require(SECOND).anchor().equals(C2.id()));
  expect(movement.safeAt(root.people.require(FIRST),C1)&&movement.safeAt(root.people.require(SECOND),C2)&&movement.safeAt(root.people.require(FLOOR),F),"three original grounded endpoints");expect(body(FIRST)!=null&&body(SECOND)!=null&&body(FLOOR)!=null&&new HashSet<>(bodies.values()).size()==3,"three distinct originals");expect(!root.resources.fenced(first)&&s.level.getBlockState(pos(first)).is(Blocks.STONE_BRICKS),"permanent floor never retired");for(var who:List.of(FIRST,SECOND,FLOOR)){if(root.worksites.mandate(who).isPresent())expect(command(()->root.worksites.planRelease(root.worksites.mandate(who).orElseThrow(),locations)),"release fixture mandate after actual clearance");}expect(root.worksites.mandate(FIRST).isEmpty()&&root.worksites.mandate(SECOND).isEmpty()&&root.worksites.mandate(FLOOR).isEmpty(),"no remaining fixture mandate");for(int x=2004;x<=2007;x++)expect(s.level.getBlockState(pos(c(x,68,2022))).isAir(),"only temporary supports retired");System.out.println("SHARED_FLOOR_COMPOSITION_MODEL_PASS checks="+checks+" originalBodies="+bodies+" writes="+rt.port.writes()+" native=NOT_RUN");
 }
 public static void main(String[] args)throws Exception{var a=new SharedFloorCompositionAudit();a.s.path=Files.createTempDirectory("sbt-shared-floor-");try{a.rt=ServerFoundationRuntime.openBound(a.s,i->i.tower().equals(T)&&i.cell().y()==68&&i.cell().z()==2022&&i.cell().x()>=2003&&i.cell().x()<=2007&&(i.before().equals("air")&&i.after().equals("scaffold")||i.before().equals("scaffold")&&i.after().equals(i.cell().x()==2003?"stone":"air")),real->real);try{a.setup();a.exercise();}finally{a.rt.stop();}if(args.length>0)Files.copy(a.s.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]),StandardCopyOption.REPLACE_EXISTING);}finally{try(var files=Files.walk(a.s.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}}
}
