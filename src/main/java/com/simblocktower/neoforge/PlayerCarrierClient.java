package com.simblocktower.neoforge;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.Vec2;
import com.simblocktower.neoforge.mixin.CarrierInputAccessor;
import com.simblocktower.foundation.lift.CarrierAckWindow;
import net.minecraft.world.phys.AABB;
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
    private static long ticket,retiredTicket;
    private static boolean originalGravity;
    private static final CarrierAckWindow.Client observations=new CarrierAckWindow.Client();
    private static final Set<UUID> retired=new LinkedHashSet<>();
    private PlayerCarrierClient(){}
    /** Physical client startup only, before any packet. No auto activation on server. */
    public static void install(){if(!installed){NeoForge.EVENT_BUS.register(new PlayerCarrierClient());installed=true;}}
    private static void reset(boolean connectionChanged){
        if(body!=null&&session!=null){body.setNoGravity(originalGravity);body.setDeltaMovement(0,0,0);retired.add(session);while(retired.size()>64)retired.remove(retired.iterator().next());retiredTicket=Math.max(retiredTicket,ticket);}
        session=null;ticket=0;body=null;observations.clear();if(connectionChanged){retired.clear();retiredTicket=0;}
    }
    private static CarrierAckWindow.Pose actual(LocalPlayer p){var b=p.getBoundingBox();return new CarrierAckWindow.Pose(p.isNoGravity(),(b.minX+b.maxX)/2,b.minY,(b.minZ+b.maxZ)/2);}
    static void follow(NativePlayerCarrier.Frame f){
        if(!installed)return;var p=Minecraft.getInstance().player;if(p==null||!(p.input instanceof CarrierInputAccessor))return;
        if(connectionPlayer!=p){reset(true);connectionPlayer=p;}
        if(retired.contains(f.session())||f.ticket()<=retiredTicket)return;
        if(session!=null&&(!session.equals(f.session())||ticket!=f.ticket()))return;
        var frame=NativePlayerCarrier.observation(f);
        if(session==null){if(f.sequence()!=1||p.isNoGravity()||!CarrierAckWindow.boundedMove(frame,actual(p)))return;session=f.session();ticket=f.ticket();body=p;originalGravity=p.isNoGravity();}
        if(!observations.install(frame))return;
        switch(observations.initial(actual(p))){
            case NONE->{}
            case MOVE->moveAndObserve(p,frame);
            case OBSERVE->observe(p,frame);
        }
    }
    private static boolean horizontalClearanceWait(LocalPlayer p,CarrierAckWindow.Frame f,CarrierAckWindow.Pose pose,double dx,double dy,double dz){
        if(!pose.armed()||!f.pose().armed()||Math.abs(dy)>.001||Math.hypot(dx,dz)<=.05)return false;
        var b=p.getBoundingBox();var swept=new AABB(Math.min(b.minX,b.minX+dx),Math.min(b.minY,b.minY+dy),Math.min(b.minZ,b.minZ+dz),Math.max(b.maxX,b.maxX+dx),Math.max(b.maxY,b.maxY+dy),Math.max(b.maxZ,b.maxZ+dz));
        return CarrierAckWindow.waitForHorizontalClearance(f,pose,p.level().noCollision(p,b),p.level().noCollision(p,swept));
    }
    private static void moveAndObserve(LocalPlayer p,CarrierAckWindow.Frame f){
        var pose=actual(p);if(!CarrierAckWindow.boundedMove(f,pose))return;var target=f.pose();
        double dx=target.x()-pose.x(),dy=target.y()-pose.y(),dz=target.z()-pose.z();
        if(horizontalClearanceWait(p,f,pose,dx,dy,dz)){
            if(Boolean.getBoolean("sbt.diagnostic.cadence"))System.out.println("SBT_PLAYER_CLIENT_CLEARANCE_WAIT session="+f.session()+" ticket="+f.ticket()+" seq="+f.sequence()+" actual="+pose+" target="+target);
            observe(p,f);return;
        }
        p.setNoGravity(target.armed()||originalGravity);p.setDeltaMovement(0,0,0);
        if(dx*dx+dy*dy+dz*dz>1e-8)p.move(MoverType.SELF,new Vec3(dx,dy,dz));
        p.setDeltaMovement(0,0,0);if(!target.armed())settleLocal(p,target.y());
        if(Boolean.getBoolean("sbt.diagnostic.cadence")&&target.armed()&&!CarrierAckWindow.clientMatches(f,actual(p)))System.out.println("SBT_PLAYER_CLIENT_MOVE_MISMATCH session="+f.session()+" ticket="+f.ticket()+" seq="+f.sequence()+" before="+pose+" target="+target+" after="+actual(p));
        observe(p,f);
    }
    /** Local collision contact only. No teleport or client ground flag setter. */
    private static void settleLocal(LocalPlayer p,double y){
        var b=p.getBoundingBox();if(p.onGround()||Math.abs(b.minY-y)>.001||!p.level().noCollision(p,b))return;
        if(p.level().noCollision(p,new AABB(b.minX,b.minY-.01,b.minZ,b.maxX,b.maxY-.01,b.maxZ)))return;
        p.move(MoverType.SELF,new Vec3(0,-.01,0));p.setDeltaMovement(0,0,0);
    }
    private static boolean landingContact(LocalPlayer p,double y){
        var b=p.getBoundingBox();return p.onGround()&&!p.isNoGravity()&&Math.abs(b.minY-y)<=.001&&p.level().noCollision(p,b)
            &&!p.level().noCollision(p,new AABB(b.minX,b.minY-.01,b.minZ,b.maxX,b.maxY-.01,b.maxZ));
    }
    private static void observe(LocalPlayer p,CarrierAckWindow.Frame f){
        // A matched positional frame normally bypasses moveAndObserve. The
        // terminal frame must still resolve real contact at that actual pose.
        if(f.landing()&&CarrierAckWindow.clientMatches(f,actual(p)))settleLocal(p,f.pose().y());
        var seen=actual(p);observations.observed(seen);
        boolean contact=f.landing()&&landingContact(p,f.pose().y());
        ClientPacketDistributor.sendToServer(new PlayerCarrierNetwork.Observed(new NativePlayerCarrier.Ack(f.session(),f.ticket(),f.sequence(),seen.armed(),seen.x(),seen.y(),seen.z(),contact)));
    }
    static void release(UUID id,long order){if(session!=null&&session.equals(id)&&ticket==order)reset(false);}
    @SubscribeEvent public void input(MovementInputUpdateEvent event){
        if(session!=null&&event.getEntity()==body){
            event.getInput().keyPresses=new Input(false,false,false,false,false,false,false);
            ((CarrierInputAccessor)event.getInput()).sbt$setMoveVector(Vec2.ZERO);
        }
    }
    @SubscribeEvent public void tick(ClientTickEvent.Post event){
        var p=Minecraft.getInstance().player;if(connectionPlayer!=p){reset(true);connectionPlayer=p;return;}
        var f=observations.current();if(p==null||p!=body||session==null||f==null)return;
        switch(observations.next(actual(p))){
            case NONE->{}
            case MOVE->moveAndObserve(p,f);
            case OBSERVE->observe(p,f);
        }
    }
}
