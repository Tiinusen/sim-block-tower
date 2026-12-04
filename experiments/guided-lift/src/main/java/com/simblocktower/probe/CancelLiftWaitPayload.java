package com.simblocktower.probe;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** PoC-inspired: right click into air is only delivered to the CLIENT. */
public record CancelLiftWaitPayload() implements CustomPacketPayload {
    public static final Type<CancelLiftWaitPayload> TYPE=new Type<>(
        Identifier.fromNamespaceAndPath(LiftPreviewProbe.MOD_ID,"cancel_lift_wait"));
    public static final StreamCodec<RegistryFriendlyByteBuf,CancelLiftWaitPayload> CODEC=
        StreamCodec.unit(new CancelLiftWaitPayload());
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
