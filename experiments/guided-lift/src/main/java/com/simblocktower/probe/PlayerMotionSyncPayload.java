package com.simblocktower.probe;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server->client: one real collision-verified body movement, NOT teleport.
 * id+sequence protect against stale movements after a cancelled ticket.
 * 0 waiting, 1 boarding, 2 riding, 3 leaving.
 */
public record PlayerMotionSyncPayload(long ticket,long sequence,byte phase,
                                      double x,double y,double z,float yaw)
    implements CustomPacketPayload {
    public static final Type<PlayerMotionSyncPayload> TYPE = new Type<>(
        Identifier.fromNamespaceAndPath(LiftPreviewProbe.MOD_ID,"player_motion"));
    public static final StreamCodec<RegistryFriendlyByteBuf,PlayerMotionSyncPayload> CODEC=StreamCodec.of(
        (buf,p)->{
            buf.writeLong(p.ticket);buf.writeLong(p.sequence);buf.writeByte(p.phase);
            buf.writeDouble(p.x);buf.writeDouble(p.y);buf.writeDouble(p.z);buf.writeFloat(p.yaw);
        },
        buf->new PlayerMotionSyncPayload(buf.readLong(),buf.readLong(),buf.readByte(),
            buf.readDouble(),buf.readDouble(),buf.readDouble(),buf.readFloat()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
