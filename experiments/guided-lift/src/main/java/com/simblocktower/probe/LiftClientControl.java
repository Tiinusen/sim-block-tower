package com.simblocktower.probe;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Client half of the PoC's GuidedWalk/CancelLiftQueuePayload contract.
 * Owns only player input suppression and collision-checked visual steps;
 * never changes the server's ticket, physics truth or dispatcher.
 */
@EventBusSubscriber(modid=LiftPreviewProbe.MOD_ID,value=Dist.CLIENT)
public final class LiftClientControl {
    private static long currentTicket=-1,retiredTicket=-1,lastSequence=-1;
    private static byte phase;
    private static Boolean previousNoGravity;
    private LiftClientControl(){}
    static void follow(PlayerMotionSyncPayload data){
        var player=Minecraft.getInstance().player;
        if(player==null||data.ticket()==retiredTicket)return;
        if(data.ticket()!=currentTicket){
            currentTicket=data.ticket();lastSequence=-1;
        }
        if(data.sequence()<lastSequence)return;
        if(data.sequence()>lastSequence)lastSequence=data.sequence();
        phase=data.phase();
        if(phase==2){
            if(previousNoGravity==null)previousNoGravity=player.isNoGravity();
            player.setNoGravity(true);
        }
        Vec3 delta=new Vec3(data.x()-player.getX(),data.y()-player.getY(),data.z()-player.getZ());
        if(delta.lengthSqr()>9.0)return; // never snap a wildly desynced player
        player.setDeltaMovement(Vec3.ZERO);
        player.move(MoverType.SELF,delta);
        player.setDeltaMovement(Vec3.ZERO);
        // The rider faces the next queue slot/door, but vertical cab travel
        // keeps the last deliberate facing instead of spinning the camera.
        if(phase!=2){
            player.setYRot(data.yaw());
            player.setYHeadRot(data.yaw());
            player.setYBodyRot(data.yaw());
        }
        ClientPacketDistributor.sendToServer(new PlayerMotionAckPayload(data.ticket(),data.sequence(),
            player.getX(),player.getY(),player.getZ()));
    }
    static void release(PlayerControlReleasePayload data){
        if(currentTicket==data.ticket()){
            currentTicket=-1;retiredTicket=data.ticket();lastSequence=-1;
            var player=Minecraft.getInstance().player;
            if(player!=null){
                player.setDeltaMovement(Vec3.ZERO);
                if(previousNoGravity!=null)player.setNoGravity(previousNoGravity);
            }
            previousNoGravity=null;
        }
    }
    @SubscribeEvent public static void suppressMovement(MovementInputUpdateEvent event){
        if(currentTicket<0)return;
        var player=Minecraft.getInstance().player;
        if(event.getEntity()!=player)return;
        // Public 26.3 ClientInput.keyPresses; retain mouse look and dialogs.
        event.getInput().keyPresses=new net.minecraft.world.entity.player.Input(
            false,false,false,false,false,false,false);
    }
    @SubscribeEvent public static void rightClickEmpty(PlayerInteractEvent.RightClickEmpty event){
        if(currentTicket>=0&&phase==0&&event.getHand()==InteractionHand.MAIN_HAND)
            ClientPacketDistributor.sendToServer(new CancelLiftWaitPayload());
    }
}
