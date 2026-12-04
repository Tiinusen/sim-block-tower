package com.simblocktower.transportprobe;

import java.nio.file.*;
import java.util.*;
import java.util.function.*;
import java.util.concurrent.atomic.AtomicLong;
import java.lang.reflect.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.Villager;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import com.simblocktower.neoforge.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.world.MutationIntent;
import com.simblocktower.foundation.lift.LiftTypes.*;

/** Actual Windows probe composition, synthetic clock and explicit model path positions.
 * No claim of real movement/physics. The actual probe ride oracles must pass unchanged. */
public final class TransportSetupAudit {
 static void field(Object o,String n,Object v)throws Exception{var f=o.getClass().getDeclaredField(n);f.setAccessible(true);f.set(o,v);}
 static Object field(Object o,String n)throws Exception{var f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 static void require(boolean condition,String why){if(!condition)throw new AssertionError(why);}
 static void tick(MinecraftServer s,ServerFoundationRuntime rt,AtomicLong clock)throws Exception{
   var presence=(NativeStationPresence)field(rt,"stationPresence");
   if(presence!=null)for(var e:List.copyOf(s.level.bodies))if(e instanceof Villager v){
     if(!v.modelCarrierGroundLoss){v.modelCarrierGroundLoss=true;v.modelSupport=y->{var b=v.getBoundingBox();int x=(int)Math.floor((b.minX+b.maxX)/2),z=(int)Math.floor((b.minZ+b.maxZ)/2);return !s.level.getBlockState(new net.minecraft.core.BlockPos(x,(int)Math.floor(y)-1,z)).is(net.minecraft.world.level.block.Blocks.AIR);};}
     presence.movementTick(new EntityTickEvent.Pre(v));
     if(!v.isNoAi()&&v.getNavigation().getPath()!=null){var target=v.getNavigation().getPath().getTarget();v.setPos(target.getX()+.5,target.getY(),target.getZ()+.5);v.ground=true;}
   }
   clock.incrementAndGet();rt.post();Thread.sleep(1);
 }
 public static void main(String[] args)throws Exception{
  var s=new MinecraftServer();s.path=Files.createTempDirectory("sbt-transport-full-model-");
  var probe=new TransportProbe(null,null);var rt=ServerFoundationRuntime.openBound(s,probe::permitsTransportMutation,real->real);
  var clock=new AtomicLong();field(probe,"rt",rt);field(probe,"server",s);field(probe,"level",s.level);field(probe,"player",new ServerPlayer(s.level));
  field(probe,"trace",s.path.resolve("trace.tsv"));field(probe,"session",UUID.randomUUID().toString());
  var configure=probe.getClass().getDeclaredMethod("configure");configure.setAccessible(true);configure.invoke(probe);
  var cells=(Map<com.simblocktower.foundation.core.Ids.CellKey,String>)field(probe,"expected");
  int deck=s.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,1032,1025)-1;
  for(var k:cells.keySet())if(k.y()==deck){s.level.blocks.put(new net.minecraft.core.BlockPos(k.x(),deck,k.z()),net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());s.level.blocks.put(new net.minecraft.core.BlockPos(k.x(),deck-1,k.z()),net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState());}
  int count=0;
  try{
   for(var item:(List<?>)field(probe,"steps")){
    var label=item.getClass().getDeclaredMethod("label");label.setAccessible(true);var task=item.getClass().getDeclaredMethod("run");task.setAccessible(true);var name=(String)label.invoke(item);
    if(name.equals("terminal evidence"))break;
    var fn=(BooleanSupplier)task.invoke(item);long limit=System.nanoTime()+30_000_000_000L;
    for(;;){tick(s,rt,clock);if(!rt.lane.metrics().inFlight()&&fn.getAsBoolean())break;if(System.nanoTime()>limit){var diag=probe.getClass().getDeclaredMethod("diagnostic");diag.setAccessible(true);throw new AssertionError("timeout "+name+" "+diag.invoke(probe));}}
    count++;System.out.println("MODEL_STEP_OK "+count+" "+name);
    if(count==41){require(rt.root.towers.core(new UUID(0x5342544d3132L,3)).orElseThrow().placement().origin().y()==deck,"ground surface anchor");require(rt.port.writes()==0,"fixture no product writes before movement");field(rt,"dayTime",(LongSupplier)clock::get);}
   }
   require(count==44,"both ride oracles executed");
   require(rt.port.writes()>0,"actual gateway effects in model");
   var rider=(Villager)s.level.getEntity(rt.root.people.require(new UUID(0x5342544d3132L,12)).body().entity());require(rider.contactCalls==35,"one initial and 34 restored collision contacts: "+rider.contactCalls);
   require((long)field(probe,"deniedChecks")==0,"no intended effect denied");
   require((long)field(probe,"permittedChecks")>0,"same permission seam exercised");
   var person=new UUID(0x5342544d3132L,12);var p=rt.root.people.require(person);var tower=new TowerId(new UUID(0x5342544d3132L,3));
   var op=new OperationId(UUID.randomUUID());
   require(!probe.permitsTransportMutation(new MutationIntent(op,tower,new CellKey("minecraft:overworld",0,64,0),0,"air","iron")),"foreign cell denied");
   require(!probe.permitsTransportMutation(new MutationIntent(op,tower,new CellKey("minecraft:overworld",1037,p.anchor()==null?64:rt.root.routes.node(p.anchor()).orElseThrow().anchor().y()-1,1038),0,"stone","air")),"fixed station floor denied");
   require(!probe.permitsTransportMutation(new MutationIntent(op,new TowerId(UUID.randomUUID()),new CellKey("minecraft:overworld",1033,64,1033),0,"air","iron")),"foreign owner denied");
   var trace=Files.readString(s.path.resolve("trace.tsv"));require(trace.lines().filter(l->l.contains("\tCARRIER_RECEIPT\t")).count()==34,"34 original receipts");
   if(args.length>0)Files.writeString(Path.of(args[0]),trace);
   System.out.println("TRANSPORT_FULL_COMPOSITION_MODEL_PASS steps="+count+" writes="+rt.port.writes()+" receipts=34 collision_contacts="+rider.contactCalls+"; native physics NOT_RUN");
  }finally{var lift=(NativeLiftAccess)field(probe,"lift");if(lift!=null)lift.close();rt.stop();try(var files=Files.walk(s.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
