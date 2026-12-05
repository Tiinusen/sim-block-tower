package com.simblocktower.neoforge;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.Vec2;
import com.simblocktower.neoforge.mixin.CarrierInputAccessor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;
import java.util.*;

/** Client presentation/control half of the proven guided recipe. No server
 * ticket authority. Never teleports or clears collision. Free-input containment
 * remains a required native negative acceptance, not inferred from suppression. */
public final class PlayerCarrierClient {
    private static boolean installed;
    private static LocalPlayer body,connectionPlayer;
    private static UUID session;
    private static long ticket,sequence,retiredTicket;
    private static boolean originalGravity;
    private static final Set<UUID> retired=new LinkedHashSet<>();
    private PlayerCarrierClient(){}
    /** Physical client startup only, before any packet. No auto activation on server. */
    public static void install(){if(!installed){NeoForge.EVENT_BUS.register(new PlayerCarrierClient());installed=true;}}
    private static void reset(boolean connectionChanged){
        if(body!=null&&session!=null){body.setNoGravity(originalGravity);body.setDeltaMovement(0,0,0);retired.add(session);while(retired.size()>64)retired.remove(retired.iterator().next());retiredTicket=Math.max(retiredTicket,ticket);}
        session=null;ticket=0;sequence=0;body=null;if(connectionChanged){retired.clear();retiredTicket=0;}
    }
    static void follow(NativePlayerCarrier.Frame f){
        if(!installed)return;var p=Minecraft.getInstance().player;if(p==null||!(p.input instanceof CarrierInputAccessor))return;
        if(connectionPlayer!=p){reset(true);connectionPlayer=p;}
        if(retired.contains(f.session())||f.ticket()<=retiredTicket)return;
        if(session!=null&&(!session.equals(f.session())||ticket!=f.ticket()||f.sequence()<sequence))return;
        var b=p.getBoundingBox();double dx=f.x()-(b.minX+b.maxX)/2,dy=f.y()-b.minY,dz=f.z()-(b.minZ+b.maxZ)/2;
        double length=dx*dx+dy*dy+dz*dz;if(!Double.isFinite(length)||length>1.25*1.25)return;
        if(session==null){if(f.sequence()!=1||p.isNoGravity())return;session=f.session();ticket=f.ticket();body=p;originalGravity=p.isNoGravity();}
        sequence=f.sequence();p.setNoGravity(f.armed()||originalGravity);p.setDeltaMovement(0,0,0);
        if(length>1e-8)p.move(MoverType.SELF,new Vec3(dx,dy,dz));
        p.setDeltaMovement(0,0,0);var seen=p.getBoundingBox();
        ClientPacketDistributor.sendToServer(new PlayerCarrierNetwork.Observed(new NativePlayerCarrier.Ack(session,ticket,sequence,p.isNoGravity(),(seen.minX+seen.maxX)/2,seen.minY,(seen.minZ+seen.maxZ)/2)));
    }
    static void release(UUID id,long order){if(session!=null&&session.equals(id)&&ticket==order)reset(false);}
    @SubscribeEvent public void input(MovementInputUpdateEvent event){
        if(session!=null&&event.getEntity()==body){
            event.getInput().keyPresses=new Input(false,false,false,false,false,false,false);
            ((CarrierInputAccessor)event.getInput()).sbt$setMoveVector(Vec2.ZERO);
        }
    }
    @SubscribeEvent public void tick(ClientTickEvent.Post event){var p=Minecraft.getInstance().player;if(connectionPlayer!=p){reset(true);connectionPlayer=p;}}
}
