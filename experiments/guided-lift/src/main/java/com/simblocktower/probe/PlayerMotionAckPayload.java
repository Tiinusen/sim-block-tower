package com.simblocktower.probe;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client->server observation only. The server still verifies real collision
 * and AABB locally; a client's ACK is never accepted as a ticket or move. */
public record PlayerMotionAckPayload(long ticket,long sequence,double x,double y,double z)
    implements CustomPacketPayload {
    public static final Type<PlayerMotionAckPayload> TYPE=new Type<>(
        Identifier.fromNamespaceAndPath(LiftPreviewProbe.MOD_ID,"player_motion_ack"));
    public static final StreamCodec<RegistryFriendlyByteBuf,PlayerMotionAckPayload> CODEC=StreamCodec.of(
        (buf,p)->{buf.writeLong(p.ticket);buf.writeLong(p.sequence);
                    buf.writeDouble(p.x);buf.writeDouble(p.y);buf.writeDouble(p.z);},
        buf->new PlayerMotionAckPayload(buf.readLong(),buf.readLong(),buf.readDouble(),buf.readDouble(),buf.readDouble()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
