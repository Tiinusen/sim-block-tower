package com.simblocktower.transportprobe;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.CabinGeometry.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Node;
import com.simblocktower.neoforge.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.Villager;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;
import java.util.concurrent.atomic.AtomicLong;
import static com.simblocktower.transportprobe.TransportIntegrationAudit.*;

/** Runs the exact new native fixture composition and normal driver, with a
 * deliberately limited model of vanilla pathfinding (Manhattan BFS) and
 * observed node poses. Never claims to execute Minecraft physics or mixins. */
public final class CapacityCompositionAudit {
 static final String DIM="minecraft:overworld";
 static CellKey cell(int x,int y,int z){return new CellKey(DIM,x,y,z);}
 static CellKey feet(Villager v){var b=v.getBoundingBox();return cell((int)Math.floor((b.minX+b.maxX)/2),(int)Math.floor(b.minY),(int)Math.floor((b.minZ+b.maxZ)/2));}
 static List<net.minecraft.world.level.pathfinder.Node> path(Villager v,BlockPos target,ServerFoundationRuntime rt,TransportProbe probe){try{
   var start=feet(v);var goal=cell(target.getX(),target.getY(),target.getZ());if(start.equals(goal))return List.of(new net.minecraft.world.level.pathfinder.Node(goal.x(),goal.y(),goal.z()));
   Object cap=field(probe,"capacity");var low=(NativeLiftAccess.StationAccess)field(cap,"lower");var high=(NativeLiftAccess.StationAccess)field(cap,"upper");var service=(Service)field(probe,"service");var layout=(Layout)field(probe,"layout");
   var station=start.y()==service.stations().getFirst().height()?low:high;var allowed=new HashSet<>(station.walk());
   var car=rt.root.lifts.car(new UUID(0x5342544d3132L,5)).orElseThrow();
   if(car.station().equals(station.station())&&(car.phase()==Phase.BOARD||car.phase()==Phase.ALIGHT)){
    for(var k:CabinGeometry.dockFeet(service,layout,station.station(),false))if(k.x()==layout.x()+1)allowed.add(k);
    for(var k:StationDoor.shape(service,layout,station.station(),true).leaves().keySet())if(k.x()==layout.x()+1&&k.y()==start.y())allowed.add(k);
   }
   var previous=new HashMap<CellKey,CellKey>();var q=new ArrayDeque<CellKey>();previous.put(start,start);q.add(start);
   while(!q.isEmpty()&&!previous.containsKey(goal)){var at=q.remove();for(int[] d:new int[][]{{0,1},{0,-1},{1,0},{-1,0}}){var k=cell(at.x()+d[0],at.y(),at.z()+d[1]);if(allowed.contains(k)&&!previous.containsKey(k)){previous.put(k,at);q.add(k);}}}
   if(!previous.containsKey(goal))return null;var result=new ArrayList<net.minecraft.world.level.pathfinder.Node>();for(var k=goal;!k.equals(start);k=previous.get(k))result.add(new net.minecraft.world.level.pathfinder.Node(k.x(),k.y(),k.z()));Collections.reverse(result);return result;
 }catch(Exception e){throw new IllegalStateException(e);}}
 /** Delivers the actual production codecs/registered callbacks, never fabricates
  * Ack from server position. The local model only represents vanilla client pose
  * on the one initial fixture teleport, as an independent body thereafter. */
 static final class ClientLink {
   final RegisterPayloadHandlersEvent event=new RegisterPayloadHandlersEvent();
   final LocalPlayer client=new LocalPlayer();
   int frames,acks,releases;final Set<String> sequences=new HashSet<>();
   ClientLink(){Minecraft.getInstance().player=client;}
   void initialTeleport(ServerPlayer p){client.box=p.getBoundingBox();client.ground=p.onGround();}
   void deliver(ServerPlayer p){
     TransportInputStress.pre(new ClientTickEvent.Pre());
     var packet=PacketDistributor.last;PacketDistributor.last=null;
     if(packet==null)return;
     ClientPacketDistributor.last=null;
     event.dispatchClient(packet,client);
     if(packet instanceof PlayerCarrierNetwork.Sync sync){
       frames++;var f=sync.frame();var reply=ClientPacketDistributor.last;
       require(reply instanceof PlayerCarrierNetwork.Observed,"real client callback did not acknowledge frame "+f+" (bootstrap or modeled pose)");
       var observed=(PlayerCarrierNetwork.Observed)reply;
       require(observed.ack().session().equals(f.session())&&observed.ack().sequence()==f.sequence(),"wrong client observation");
       event.dispatchServer(observed,p);acks++;sequences.add(f.session()+":"+f.sequence());
     }else if(packet instanceof PlayerCarrierNetwork.Release){releases++;require(!client.isNoGravity(),"actual client callback did not restore gravity");}
   }
 }
 static void tickCapacity(MinecraftServer s,ServerFoundationRuntime rt,AtomicLong clock,TransportProbe probe,ServerPlayer player,ClientLink link)throws Exception{
   var presence=(NativeStationPresence)field(rt,"stationPresence");
   if(presence!=null)for(var e:List.copyOf(s.level.bodies))if(e instanceof Villager v){
     if(!v.modelCarrierGroundLoss){v.modelCarrierGroundLoss=true;v.modelSupport=y->{var b=v.getBoundingBox();int x=(int)Math.floor((b.minX+b.maxX)/2),z=(int)Math.floor((b.minZ+b.maxZ)/2);return !s.level.getBlockState(new BlockPos(x,(int)Math.floor(y)-1,z)).is(net.minecraft.world.level.block.Blocks.AIR);};}
     v.getNavigation().modelPath=t->path(v,t,rt,probe);presence.movementTick(new EntityTickEvent.Pre(v));
     var p=v.getNavigation().getPath();if(!v.isNoAi()&&p!=null&&p.next<p.getNodeCount()){var n=p.getNode(p.next++);v.setPos(n.x+.5,n.y,n.z+.5);v.ground=true;if(p.next>=p.getNodeCount())v.getNavigation().done=true;}
   }
   link.deliver(player);
   player.ground=!player.isNoGravity();clock.incrementAndGet();rt.post();Thread.sleep(1);
 }
 public static void main(String[] args)throws Exception{
  var s=new MinecraftServer();s.path=Files.createTempDirectory("sbt-m12-capacity-composition-");
  var link=new ClientLink();var probe=new TransportProbe(TransportClientBootstrapAudit.bus(link.event),null);var rt=ServerFoundationRuntime.openBound(s,probe::permitsTransportMutation,real->real);
  var clock=new AtomicLong();field(probe,"rt",rt);field(probe,"server",s);field(probe,"level",s.level);var player=new ServerPlayer(s.level);s.getPlayerList().players.add(player);s.level.bodies.add(player);field(probe,"player",player);field(probe,"trace",s.path.resolve("trace.tsv"));field(probe,"session",UUID.randomUUID().toString());
  var configure=probe.getClass().getDeclaredMethod("configure");configure.setAccessible(true);configure.invoke(probe);
  var cells=(Map<CellKey,String>)field(probe,"expected");int deck=s.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,1032,1025)-1;
  for(var k:cells.keySet())if(k.y()==deck){s.level.blocks.put(new BlockPos(k.x(),deck,k.z()),net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());s.level.blocks.put(new BlockPos(k.x(),deck-1,k.z()),net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState());}
  int count=0;
  try{
   for(var item:(List<?>)field(probe,"steps")){
    var label=item.getClass().getDeclaredMethod("label");label.setAccessible(true);var task=item.getClass().getDeclaredMethod("run");task.setAccessible(true);var name=(String)label.invoke(item);if(name.equals("terminal capacity evidence"))break;
    var fn=(BooleanSupplier)task.invoke(item);long limit=System.nanoTime()+25_000_000_000L;int ticks=0;
    for(;;){tickCapacity(s,rt,clock,probe,player,link);field(probe,"age",++ticks);if(!rt.lane.metrics().inFlight()&&fn.getAsBoolean())break;if(System.nanoTime()>limit){var diag=probe.getClass().getDeclaredMethod("diagnostic");diag.setAccessible(true);throw new AssertionError("timeout "+name+" "+diag.invoke(probe));}}
    if(name.equals("paint initial capacity fixture only"))link.initialTeleport(player);
    count++;System.out.println("CAPACITY_MODEL_STEP_OK "+count+" "+name+" ticks="+ticks);
    if(name.equals("start ordinary dispatch with full demand")){field(rt,"dayTime",(LongSupplier)clock::get);}
   }
   Object cap=field(probe,"capacity");var terminal=cap.getClass().getDeclaredMethod("verifyTerminal");terminal.setAccessible(true);terminal.invoke(cap);require((boolean)field(cap,"fullyBoarded")&&((Set<?>)field(cap,"receipts")).size()==21&&((Set<?>)field(cap,"arrived")).size()==21,"full mixed original ride");require(((Map<?,?>)field(cap,"bodies")).size()==21&&new HashSet<>(((Map<?,?>)field(cap,"exits")).values()).size()==21,"distinct actual egress observations");require((long)field(probe,"deniedChecks")==0,"no intended effect denied");require((boolean)field(cap,"obstacleCleared")&&((Set<?>)field(cap,"receipts")).contains(field(cap,"obstructedOriginal")),"same original resumes after real modeled external obstruction");
   var trace=Files.readString(s.path.resolve("trace.tsv"));require(trace.lines().filter(l->l.contains("\tCAPACITY_BODY\t")).count()==21&&trace.lines().filter(l->l.contains("\tCAPACITY_READY\t")).count()==22,"real production first-body and physical queue setup");require(trace.lines().filter(l->l.contains("\tCAPACITY_EXIT\t")).count()==21,"physical exit before terminal ticket release");
   link.deliver(player);require(link.frames>21&&link.frames==link.acks&&link.releases==1,"actual client callback transcript incomplete");
   System.out.println("CAPACITY_CLIENT_WIRE_MODEL_PASS frames="+link.frames+" acks="+link.acks+" unique="+link.sequences.size()+" releases="+link.releases+"; native=NOT_RUN");
   System.out.println("M12_CAPACITY_COMPOSITION_MODEL_PASS steps="+count+" writes="+rt.port.writes()+" bodies=21 passenger=21 overflow=1 steps=21 native=NOT_RUN");
  }finally{if(args.length>0&&Files.exists(s.path.resolve("trace.tsv")))Files.copy(s.path.resolve("trace.tsv"),Path.of(args[0]),StandardCopyOption.REPLACE_EXISTING);var lift=(NativeLiftAccess)field(probe,"lift");if(lift!=null)lift.close();rt.stop();if(args.length>0)Files.copy(s.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]+".journal"),StandardCopyOption.REPLACE_EXISTING);try(var files=Files.walk(s.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
