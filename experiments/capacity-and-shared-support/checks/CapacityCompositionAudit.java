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
   // Delay only armed client-generated ACKs by a bounded number of model Posts.
   // Exact same client/server callbacks, no synthesized frame or pose. This
   // exercises the native uneven-ACK/sweep boundary without an infinite wait.
   final int armedDelay=Integer.getInteger("sbt.model.armedAckDelay",0);
   record Delivery(long due,PlayerCarrierNetwork.Observed observation){}
   final ArrayDeque<Delivery> waiting=new ArrayDeque<>();long tick;
   void accept(PlayerCarrierNetwork.Observed observed,ServerPlayer p){event.dispatchServer(observed,p);acks++;var a=observed.ack();sequences.add(a.session()+":"+a.sequence());}
   ClientLink(){require(armedDelay>=0&&armedDelay<=8,"bounded model ACK delay");Minecraft.getInstance().player=client;}
   void initialTeleport(ServerPlayer p){client.box=p.getBoundingBox();client.ground=p.onGround();}
   void deliver(ServerPlayer p){
     tick++;while(!waiting.isEmpty()&&waiting.peek().due()<=tick)accept(waiting.remove().observation(),p);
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
       if(f.armed()&&armedDelay>0)waiting.add(new Delivery(tick+armedDelay,observed));else accept(observed,p);
     }else if(packet instanceof PlayerCarrierNetwork.Release){releases++;require(!client.isNoGravity(),"actual client callback did not restore gravity");}
   }
 }
 static long pendingPairSamples,idlePairSamples;
 static void tickCapacity(MinecraftServer s,ServerFoundationRuntime rt,AtomicLong clock,TransportProbe probe,ServerPlayer player,ClientLink link)throws Exception{
   // Invoke the exact predicate used by the native Entity.push mixin between
   // Posts, not just during a synchronously drained unit test. The observed
   // body map contains only originals already confirmed by probe.npc().
   Object cap=field(probe,"capacity");if(cap!=null){var bodies=(Map<UUID,UUID>)field(cap,"bodies");var known=new ArrayList<>(bodies.values());
      if(known.size()>=2){var a=s.level.getEntity(known.get(0));var b=s.level.getEntity(known.get(1));
         require(NativeStationPresence.softPair(a,b)&&NativeStationPresence.softPair(b,a),"vanilla pair observation during runtime Post/ACK boundary");
         require(!NativeStationPresence.softPair(a,player),"player remains hard");
         if(rt.lane.metrics().inFlight())pendingPairSamples++;else idlePairSamples++;
      }
   }

   var presence=(NativeStationPresence)field(rt,"stationPresence");
   if(presence!=null)for(var e:List.copyOf(s.level.bodies))if(e instanceof Villager v){
     if(!v.modelCarrierGroundLoss){v.modelCarrierGroundLoss=true;v.modelSupport=y->{var b=v.getBoundingBox();int x=(int)Math.floor((b.minX+b.maxX)/2),z=(int)Math.floor((b.minZ+b.maxZ)/2);return !s.level.getBlockState(new BlockPos(x,(int)Math.floor(y)-1,z)).is(net.minecraft.world.level.block.Blocks.AIR);};}
     v.getNavigation().modelPath=t->path(v,t,rt,probe);presence.movementTick(new EntityTickEvent.Pre(v));
     // No instant path-node placement. The former composition assigned poses,
     // masking both real door lip clipping and time spent in the station.
     // Model a measured short vanilla movement with the native ZI drift near
     // the left door, and ask the geometric door/solid model about each sweep.
     if(!v.isNoAi()){
       var p=v.getNavigation().getPath();var b=v.getBoundingBox();double x=(b.minX+b.maxX)/2,z=(b.minZ+b.maxZ)/2;
       double tx,tz;boolean nav=p!=null&&p.next<p.getNodeCount();
       if(nav){var n=p.getNode(p.next);tx=n.x+.5;tz=n.z+.5;var layout=(Layout)field(probe,"layout");
          // Reproduce native ZI's slight leftward path drift into the open
          // leaf. The production guide must clear it, not rely on this model
          // spontaneously re-centering a jammed body.
          if(n.x==layout.x()+1&&n.z>=layout.z()+9&&n.z<=layout.z()+14)tx=n.x+.475;
       }else{tx=v.getMoveControl().x;tz=v.getMoveControl().z;}
       double dx=tx-x,dz=tz-z,dist=Math.hypot(dx,dz);double speed=.18;
       if(dist>1e-6){double ratio=Math.min(1,speed/dist);dx*=ratio;dz*=ratio;
         var sweep=new net.minecraft.world.phys.AABB(Math.min(b.minX,b.minX+dx),b.minY,Math.min(b.minZ,b.minZ+dz),Math.max(b.maxX,b.maxX+dx),b.maxY,Math.max(b.maxZ,b.maxZ+dz));
         if(s.level.noCollision(v,sweep)){v.move(net.minecraft.world.entity.MoverType.SELF,new net.minecraft.world.phys.Vec3(dx,0,dz));v.move(net.minecraft.world.entity.MoverType.SELF,new net.minecraft.world.phys.Vec3(0,-.01,0));}
       }
       b=v.getBoundingBox();if(nav&&Math.abs((b.minX+b.maxX)/2-tx)<1e-5&&Math.abs((b.minZ+b.maxZ)/2-tz)<1e-5){p.next++;if(p.next>=p.getNodeCount())v.getNavigation().done=true;}
     }
   }
   link.deliver(player);
   player.ground=!player.isNoGravity();s.level.modelTime=clock.incrementAndGet();rt.post();Thread.sleep(1);
 }
 public static void main(String[] args)throws Exception{
  var s=new MinecraftServer();s.level.modelDoorCollision=true;s.path=Files.createTempDirectory("sbt-m12-capacity-composition-");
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

   }
   Object cap=field(probe,"capacity");var terminal=cap.getClass().getDeclaredMethod("verifyTerminal");terminal.setAccessible(true);terminal.invoke(cap);require((boolean)field(cap,"fullyBoarded")&&((Set<?>)field(cap,"receipts")).size()==21&&((Set<?>)field(cap,"arrived")).size()==21,"full mixed original ride");require(((Map<?,?>)field(cap,"bodies")).size()==21&&new HashSet<>(((Map<?,?>)field(cap,"exits")).values()).size()==21,"distinct actual egress observations");require((long)field(probe,"deniedChecks")==0,"no intended effect denied");require((boolean)field(cap,"obstacleCleared")&&((Set<?>)field(cap,"receipts")).contains(field(cap,"obstructedOriginal")),"same original resumes after real modeled external obstruction");
   var trace=Files.readString(s.path.resolve("trace.tsv"));require(trace.lines().filter(l->l.contains("\tCAPACITY_BODY\t")).count()==21&&trace.lines().filter(l->l.contains("\tCAPACITY_READY\t")).count()==22,"real production first-body and physical queue setup");require(trace.lines().filter(l->l.contains("\tCAPACITY_EXIT\t")).count()==21,"physical exit before terminal ticket release");
   link.deliver(player);require(link.frames>21&&link.frames==link.acks&&link.releases==1&&link.waiting.isEmpty(),"actual client callback transcript incomplete");
   require(pendingPairSamples>0&&idlePairSamples>0,"did not exercise vanilla pair observation across real pending/idle command lane");System.out.println("CAPACITY_PAIR_CALLBACK_MODEL_PASS pending="+pendingPairSamples+" idle="+idlePairSamples);
   System.out.println("CAPACITY_CLIENT_WIRE_MODEL_PASS frames="+link.frames+" acks="+link.acks+" unique="+link.sequences.size()+" releases="+link.releases+"; armedAckDelay="+link.armedDelay+"; native=NOT_RUN");
   System.out.println("MODEL_DOOR_LIP_COLLISION_COUNT "+s.level.modelDoorLipBlocks);System.out.println("M12_CAPACITY_COMPOSITION_MODEL_PASS steps="+count+" writes="+rt.port.writes()+" bodies=21 passenger=21 overflow=1 steps=21 native=NOT_RUN");
  }finally{if(args.length>0&&Files.exists(s.path.resolve("trace.tsv")))Files.copy(s.path.resolve("trace.tsv"),Path.of(args[0]),StandardCopyOption.REPLACE_EXISTING);var lift=(NativeLiftAccess)field(probe,"lift");if(lift!=null)lift.close();rt.stop();if(args.length>0)Files.copy(s.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]+".journal"),StandardCopyOption.REPLACE_EXISTING);try(var files=Files.walk(s.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
