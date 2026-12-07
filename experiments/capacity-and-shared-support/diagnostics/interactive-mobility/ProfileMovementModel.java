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

final class ProfileMovementModel {
 static void move(MinecraftServer s,ServerFoundationRuntime rt,AtomicLong clock,TransportProbe probe,ServerPlayer player,CapacityCompositionAudit.ClientLink link)throws Exception{
   var presence=(NativeStationPresence)field(rt,"stationPresence");
   if(presence!=null)for(var e:List.copyOf(s.level.bodies))if(e instanceof Villager v){
     if(!v.modelCarrierGroundLoss){v.modelCarrierGroundLoss=true;v.modelSupport=y->{var b=v.getBoundingBox();int x=(int)Math.floor((b.minX+b.maxX)/2),z=(int)Math.floor((b.minZ+b.maxZ)/2);return !s.level.getBlockState(new BlockPos(x,(int)Math.floor(y)-1,z)).is(net.minecraft.world.level.block.Blocks.AIR);};}
     v.getNavigation().modelPath=t->CapacityCompositionAudit.path(v,t,rt,probe);presence.movementTick(new EntityTickEvent.Pre(v));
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

   link.deliver(player);player.ground=!player.isNoGravity();s.level.modelTime=clock.incrementAndGet();
 }
}
