package com.simblocktower.transportprobe;

import java.nio.file.*;
import java.util.*;
import java.util.function.*;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.Villager;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import com.simblocktower.neoforge.*;
import com.simblocktower.foundation.core.Ids.*;

/** Executes exact Windows probe setup, permission policy, production driver, and oracles.
 * Model supplies vanilla path poses, support collision and network delivery, NOT native acceptance. */
public final class TransportIntegrationAudit {
 static void field(Object o,String n,Object v)throws Exception{var f=o.getClass().getDeclaredField(n);f.setAccessible(true);f.set(o,v);}
 static Object field(Object o,String n)throws Exception{var f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 static void require(boolean condition,String why){if(!condition)throw new AssertionError(why);}
 static void tick(MinecraftServer s,ServerFoundationRuntime rt,AtomicLong clock,TransportProbe probe,ServerPlayer player)throws Exception{
   var presence=(NativeStationPresence)field(rt,"stationPresence");
   if(presence!=null)for(var e:List.copyOf(s.level.bodies))if(e instanceof Villager v){
     if(!v.modelCarrierGroundLoss){v.modelCarrierGroundLoss=true;v.modelSupport=y->{var b=v.getBoundingBox();int x=(int)Math.floor((b.minX+b.maxX)/2),z=(int)Math.floor((b.minZ+b.maxZ)/2);return !s.level.getBlockState(new net.minecraft.core.BlockPos(x,(int)Math.floor(y)-1,z)).is(net.minecraft.world.level.block.Blocks.AIR);};}
     presence.movementTick(new EntityTickEvent.Pre(v));
     if(!v.isNoAi()&&v.getNavigation().getPath()!=null){var target=v.getNavigation().getPath().getTarget();v.setPos(target.getX()+.5,target.getY(),target.getZ()+.5);v.ground=true;}
   }
   var carrier=(NativePlayerCarrier)field(probe,"carrier");if(carrier!=null&&PacketDistributor.last instanceof PlayerCarrierNetwork.Sync sync){var f=sync.frame();var b=player.getBoundingBox();carrier.acknowledge(player,new NativePlayerCarrier.Ack(f.session(),f.ticket(),f.sequence(),player.isNoGravity(),(b.minX+b.maxX)/2,b.minY,(b.minZ+b.maxZ)/2));}
   // Model the exact ZA observed onGround loss after client packets while armed.
   player.ground=!player.isNoGravity();
   clock.incrementAndGet();rt.post();Thread.sleep(1);
 }
 public static void main(String[] args)throws Exception{
  boolean full=Boolean.getBoolean("sbt.test.transport");boolean displaced=false;
  var s=new MinecraftServer();s.path=Files.createTempDirectory("sbt-m12-composition-model-");
  var probe=new TransportProbe(new net.neoforged.bus.api.IEventBus(){},null);var rt=ServerFoundationRuntime.openBound(s,probe::permitsTransportMutation,real->real);
  var clock=new AtomicLong();field(probe,"rt",rt);field(probe,"server",s);field(probe,"level",s.level);var player=new ServerPlayer(s.level);s.getPlayerList().players.add(player);s.level.bodies.add(player);field(probe,"player",player);
  field(probe,"trace",s.path.resolve("trace.tsv"));field(probe,"session",UUID.randomUUID().toString());
  var configure=probe.getClass().getDeclaredMethod("configure");configure.setAccessible(true);configure.invoke(probe);
  var cells=(Map<CellKey,String>)field(probe,"expected");
  int deck=s.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,1032,1025)-1;
  for(var k:cells.keySet())if(k.y()==deck){s.level.blocks.put(new net.minecraft.core.BlockPos(k.x(),deck,k.z()),net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());s.level.blocks.put(new net.minecraft.core.BlockPos(k.x(),deck-1,k.z()),net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState());}
  int count=0;
  try{
   for(var item:(List<?>)field(probe,"steps")){
    var label=item.getClass().getDeclaredMethod("label");label.setAccessible(true);var task=item.getClass().getDeclaredMethod("run");task.setAccessible(true);var name=(String)label.invoke(item);
    if(name.equals("terminal evidence")){var terminal=probe.getClass().getDeclaredMethod("verifyTerminal");terminal.setAccessible(true);terminal.invoke(probe);System.out.println("MODEL_TERMINAL_ORACLE_PASS");break;}
    var fn=(BooleanSupplier)task.invoke(item);long limit=System.nanoTime()+90_000_000_000L;int ticks=0;
    for(;;){tick(s,rt,clock,probe,player);field(probe,"age",++ticks);
      if(!rt.lane.metrics().inFlight()){
       if(full&&!displaced&&name.equals("actual revive same second car and player descent")&&field(probe,"playerExit")!=null&&rt.root.lifts.ticket(player.getUUID()).isEmpty()&&!player.isNoGravity()){
        var snapshot=field(probe,"playerExit");field(probe,"playerExit",null);
        try{fn.getAsBoolean();throw new AssertionError("missing exit observation accepted");}catch(IllegalStateException expected){require(expected.getMessage().contains("missing committed physical player exit"),"wrong negative oracle");}
        field(probe,"playerExit",snapshot);
        var lower=(com.simblocktower.foundation.navigation.RouteNetwork.Node)field(probe,"a");player.teleportTo(lower.anchor().x()+3.6,lower.anchor().y(),lower.anchor().z()+9.8);displaced=true;
        System.out.println("MODEL_NEGATIVE_EXIT missing proof denied; player displaced after durable exit before test observation");
       }
       if(fn.getAsBoolean())break;
      }if(System.nanoTime()>limit){var diag=probe.getClass().getDeclaredMethod("diagnostic");diag.setAccessible(true);throw new AssertionError("timeout "+name+" "+diag.invoke(probe));}}
    count++;System.out.println("MODEL_STEP_OK "+count+" "+name+" ticks="+ticks);
    if(name.equals("verify original upper parking")){
     // Exact failure class in Z: already grounded but displaced from the later required station cell.
     var upper=(com.simblocktower.foundation.navigation.RouteNetwork.Node)field(probe,"b");player.teleportTo(upper.anchor().x()+.6,upper.anchor().y(),upper.anchor().z()+3.8);require(rt.root.lifts.ticket(player.getUUID()).isEmpty(),"fixture displacement precedes admission");
     System.out.println("MODEL_NEGATIVE_START prior player position displaced before scenario setup");
    }
    if(name.startsWith("compose actual")){require(rt.root.towers.core(new UUID(0x5342544d3132L,3)).orElseThrow().placement().origin().y()==deck,"ground surface anchor");require(rt.port.writes()==0,"fixture no product writes before movement");field(rt,"dayTime",(LongSupplier)clock::get);}
   }
   require((boolean)field(probe,"retreatProgress")&&(!full||(boolean)field(probe,"parkObserved")&&(boolean)field(probe,"restoreObserved")&&(boolean)field(probe,"playerRiding")&&displaced),"all selected scenario oracles");
   if(!full)require(rt.root.lifts.activeCarCount()==0&&rt.root.people.person(new UUID(0x5342544d3132L,12)).isEmpty(),"no redundant lift or transport NPC fixture");
   require(rt.root.scaffolds.activeCount()==0&&rt.root.lifts.ticket(player.getUUID()).isEmpty(),"no residual scaffold/custody");
   require(rt.port.writes()>0,"actual gateway effects in model");
   require((long)field(probe,"deniedChecks")==0,"no intended effect denied");
   var trace=Files.readString(s.path.resolve("trace.tsv"));require(trace.lines().filter(l->l.contains("\tPLAYER_STEP\t")).count()==(full?13:0),"exact selected player receipts");
   if(full){require(trace.lines().filter(l->l.contains("\tPLAYER_EXIT_PROOF\t")).count()==1&&trace.indexOf("\tPLAYER_EXIT_PROOF\t")<trace.indexOf("\tPLAYER_EXIT\t"),"physical exit observation before release");
   require(trace.lines().filter(l->l.contains("\tPLAYER_INITIAL\t")).count()==1&&trace.indexOf("\tPLAYER_INITIAL\t")>trace.indexOf("\tRIDE\tdirection=DOWN")&&trace.indexOf("\tPLAYER_READY\t")>trace.indexOf("\tPLAYER_INITIAL\t")&&trace.indexOf("\tPLAYER_BOARD\t")>trace.indexOf("\tPLAYER_READY\t"),"independent player setup once after NPC ride and before boarding");}
   require(trace.lines().filter(l->l.contains("\tSCAFFOLD_ARRIVAL\t")).count()==2,"horizontal and vertical oracles");
   require(trace.lines().filter(l->l.contains("\tFS4_RETREAT\t")).count()==1,"FS4 oracle");
   require(trace.lines().filter(l->l.contains("\tSUPPORT_OBSERVED\t")).count()==10,"ten original supports");
   System.out.println((full?"M12_COMPOSITION_MODEL_PASS":"M12_SCAFFOLD_MODEL_PASS")+" steps="+count+" writes="+rt.port.writes()+"; physical client/engine NOT_RUN");
  }finally{if(args.length>0&&Files.exists(s.path.resolve("trace.tsv")))Files.copy(s.path.resolve("trace.tsv"),Path.of(args[0]),StandardCopyOption.REPLACE_EXISTING);var lift=(NativeLiftAccess)field(probe,"lift");if(lift!=null)lift.close();rt.stop();try(var files=Files.walk(s.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
