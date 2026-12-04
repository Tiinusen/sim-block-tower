package com.simblocktower.probe;

import net.minecraft.server.level.ServerPlayer;
import com.simblocktower.core.PlayerSyncPolicy;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.UUID;

/** Single server owner of one player's guided lift lifecycle and client ACKs.
 * Does NOT own routing, assignments, queues, world mutation or NPC movement.
 * The kernel owns the ticket; the projection owns collisions and real body.
 */
final class PlayerRideController {
    private long ticket=-1,sequence,ackedSequence,pendingSince;
    private byte phase;
    private UUID owner;
    private Vec3 expected=Vec3.ZERO;
    private float facing;
    private boolean travelling,clientDiverged;
    private long ackCount,sendCount,ackMismatch,retransmits;
    // Spatial and replay acceptance live in Minecraft-free PlayerSyncPolicy.

    boolean active(){return ticket>=0;}
    long ticket(){return ticket;}
    long acknowledged(){return ackCount;}
    long sent(){return sendCount;}
    long mismatches(){return ackMismatch;}
    long retransmits(){return retransmits;}
    long pendingSequence(){return sequence;}
    long acknowledgedSequence(){return ackedSequence;}
    Vec3 expectedPose(){return expected;}
    boolean diverged(){return clientDiverged;}
    byte phase(){return phase;}

    void begin(ServerPlayer player,long ticket,long tick){
        if(active())throw new IllegalStateException("another guided player ticket is active");
        this.ticket=ticket;this.owner=player.getUUID();this.sequence=0;this.ackedSequence=0;
        this.pendingSince=tick;this.phase=0;this.expected=player.position();
        this.facing=player.getYRot();this.travelling=false;this.clientDiverged=false;
        publish(player,(byte)0,tick);
    }
    boolean owns(ServerPlayer player,long id){
        return active()&&id==ticket&&player!=null&&owner.equals(player.getUUID());
    }
    /** No next physical movement until the client verified the previous step.
     * In particular a boarded player may not be carried by a second car tick
     * while the client's coordinates are still at the previous location.
     */
    boolean ready(){return !active()||ackedSequence==sequence&&!clientDiverged;}
    void phase(byte newPhase){if(active())phase=newPhase;}
    void publish(ServerPlayer player,byte newPhase,long tick){
        if(!active()||!owner.equals(player.getUUID()))return;
        phase=newPhase;expected=player.position();facing=player.getYRot();
        sequence++;pendingSince=tick;
        PacketDistributor.sendToPlayer(player,new PlayerMotionSyncPayload(ticket,sequence,phase,
            expected.x,expected.y,expected.z,facing));sendCount++;
    }
    void ack(ServerPlayer player,PlayerMotionAckPayload message){
        if(!owns(player,message.ticket())||message.sequence()!=sequence||ackedSequence>=sequence)return;
        boolean accepted=PlayerSyncPolicy.accepts(ticket,sequence,ackedSequence,
            expected.x,expected.y,expected.z,
            message.ticket(),message.sequence(),message.x(),message.y(),message.z());
        if(!accepted){ackMismatch++;clientDiverged=true;return;}
        clientDiverged=false;ackedSequence=sequence;ackCount++;
    }
    void tick(ServerPlayer player,long tick){
        if(!active()||!owner.equals(player.getUUID())||ready())return;
        // No disguised teleport or guessed client pose: resend the same actual
        // server position, and wait for the client to acknowledge its own body.
        if(tick-pendingSince>=12){
            PacketDistributor.sendToPlayer(player,new PlayerMotionSyncPayload(ticket,sequence,phase,
                expected.x,expected.y,expected.z,facing));
            retransmits++;pendingSince=tick;
        }
    }
    void release(ServerPlayer player){
        if(!active())return;
        if(player!=null&&owner.equals(player.getUUID()))
            PacketDistributor.sendToPlayer(player,new PlayerControlReleasePayload(ticket));
        ticket=-1;owner=null;sequence=0;ackedSequence=0;
        travelling=false;clientDiverged=false;
    }
}
