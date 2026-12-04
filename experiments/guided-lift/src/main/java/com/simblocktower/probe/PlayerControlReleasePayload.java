package com.simblocktower.probe;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server->client: restore vanilla controls after safe cancel/alight/cleanup. */
public record PlayerControlReleasePayload(long ticket) implements CustomPacketPayload {
    public static final Type<PlayerControlReleasePayload> TYPE = new Type<>(
        Identifier.fromNamespaceAndPath(LiftPreviewProbe.MOD_ID,"player_control_release"));
    public static final StreamCodec<RegistryFriendlyByteBuf,PlayerControlReleasePayload> CODEC = StreamCodec.of(
        (buf,p)->buf.writeLong(p.ticket),buf->new PlayerControlReleasePayload(buf.readLong()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
