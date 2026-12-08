package com.simblocktower.neoforge;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.UUID;
import java.util.function.Supplier;
import static com.simblocktower.neoforge.NativePlayerCarrier.*;

/** v75.3.2 RegisterPayloadHandlersEvent recipe, now scoped to one runtime's
 * disposable session nonce and original Fleet ticket. Mandatory channel;
 * no optional vanilla-client gameplay grant. No packet can request a move. */
public final class PlayerCarrierNetwork {
    private PlayerCarrierNetwork(){}
    private static void uuid(RegistryFriendlyByteBuf b,UUID id){b.writeLong(id.getMostSignificantBits());b.writeLong(id.getLeastSignificantBits());}
    private static UUID uuid(RegistryFriendlyByteBuf b){return new UUID(b.readLong(),b.readLong());}
    private static boolean flag(RegistryFriendlyByteBuf b){byte value=b.readByte();if(value!=0&&value!=1)throw new IllegalArgumentException("carrier flag");return value==1;}
    public record Sync(Frame frame) implements CustomPacketPayload {
        public static final Type<Sync> TYPE=new Type<>(Identifier.fromNamespaceAndPath("simblocktower","carrier_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Sync> CODEC=StreamCodec.of((b,p)->{
            var f=p.frame();uuid(b,f.session());b.writeLong(f.ticket());b.writeLong(f.sequence());b.writeByte(f.armed()?1:0);b.writeDouble(f.x());b.writeDouble(f.y());b.writeDouble(f.z());b.writeByte(f.landing()?1:0);
        },b->new Sync(new Frame(uuid(b),b.readLong(),b.readLong(),flag(b),b.readDouble(),b.readDouble(),b.readDouble(),flag(b))));
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record Observed(Ack ack) implements CustomPacketPayload {
        public static final Type<Observed> TYPE=new Type<>(Identifier.fromNamespaceAndPath("simblocktower","carrier_observed"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Observed> CODEC=StreamCodec.of((b,p)->{
            var f=p.ack();uuid(b,f.session());b.writeLong(f.ticket());b.writeLong(f.sequence());b.writeByte(f.armed()?1:0);b.writeDouble(f.x());b.writeDouble(f.y());b.writeDouble(f.z());b.writeByte(f.contact()?1:0);
        },b->new Observed(new Ack(uuid(b),b.readLong(),b.readLong(),flag(b),b.readDouble(),b.readDouble(),b.readDouble(),flag(b))));
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record Release(UUID session,long ticket) implements CustomPacketPayload {
        public static final Type<Release> TYPE=new Type<>(Identifier.fromNamespaceAndPath("simblocktower","carrier_release"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Release> CODEC=StreamCodec.of((b,p)->{uuid(b,p.session());b.writeLong(p.ticket());},b->new Release(uuid(b),b.readLong()));
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    /** Register on the mod bus at startup, and install the client input hook on
     * the physical client. Caller supplies the currently owned save's carrier. */
    public static Wire register(IEventBus bus,Supplier<NativePlayerCarrier> carrier){
        bus.addListener((RegisterPayloadHandlersEvent event)->event.registrar("2")
            .playToServer(Observed.TYPE,Observed.CODEC,(p,context)->{
                var c=carrier.get();if(c!=null&&context.player() instanceof ServerPlayer player)c.acknowledge(player,p.ack());
            })
            .playToClient(Sync.TYPE,Sync.CODEC,(p,context)->PlayerCarrierClient.follow(p.frame()))
            .playToClient(Release.TYPE,Release.CODEC,(p,context)->PlayerCarrierClient.release(p.session(),p.ticket())));
        return new Wire(){
            public boolean available(ServerPlayer player){return true;} // mandatory channel negotiated at login
            public void frame(ServerPlayer player,Frame f){PacketDistributor.sendToPlayer(player,new Sync(f));}
            public void release(ServerPlayer player,UUID session,long ticket){PacketDistributor.sendToPlayer(player,new Release(session,ticket));}
        };
    }
}
