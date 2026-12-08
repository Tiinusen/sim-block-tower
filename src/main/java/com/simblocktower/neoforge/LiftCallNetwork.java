package com.simblocktower.neoforge;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.*;
import java.util.function.Supplier;

/** Separate bounded presentation/choice protocol. No client-supplied origin, position,
 * authorization, route revision, or ticket identity. */
final class LiftCallNetwork {
    private LiftCallNetwork(){}
    record Floor(UUID station,int floor,int height){}
    private static void uuid(RegistryFriendlyByteBuf b,UUID id){b.writeLong(id.getMostSignificantBits());b.writeLong(id.getLeastSignificantBits());}
    private static UUID uuid(RegistryFriendlyByteBuf b){return new UUID(b.readLong(),b.readLong());}
    record Menu(UUID nonce,List<Floor> floors) implements CustomPacketPayload {
        Menu{Objects.requireNonNull(nonce);floors=List.copyOf(floors);if(floors.isEmpty()||floors.size()>128||floors.stream().map(Floor::station).distinct().count()!=floors.size())throw new IllegalArgumentException("lift menu size/identity");}
        static final Type<Menu> TYPE=new Type<>(Identifier.fromNamespaceAndPath("simblocktower","lift_call_menu"));
        static final StreamCodec<RegistryFriendlyByteBuf,Menu> CODEC=StreamCodec.of((b,p)->{
            uuid(b,p.nonce());b.writeInt(p.floors().size());for(var f:p.floors()){uuid(b,f.station());b.writeInt(f.floor());b.writeInt(f.height());}
        },b->{var nonce=uuid(b);int count=b.readInt();if(count<1||count>128)throw new IllegalArgumentException("lift menu size");var floors=new ArrayList<Floor>(count);for(int i=0;i<count;i++)floors.add(new Floor(uuid(b),b.readInt(),b.readInt()));return new Menu(nonce,floors);});
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    record Choose(UUID nonce,UUID station) implements CustomPacketPayload {
        static final Type<Choose> TYPE=new Type<>(Identifier.fromNamespaceAndPath("simblocktower","lift_call_choose"));
        static final StreamCodec<RegistryFriendlyByteBuf,Choose> CODEC=StreamCodec.of((b,p)->{uuid(b,p.nonce());uuid(b,p.station());},b->new Choose(uuid(b),uuid(b)));
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    static void register(IEventBus bus,Supplier<ServerFoundationRuntime> active){
        bus.addListener((RegisterPayloadHandlersEvent event)->event.registrar("1")
            .playToClient(Menu.TYPE,Menu.CODEC,(p,context)->LiftCallScreen.open(p))
            .playToServer(Choose.TYPE,Choose.CODEC,(p,context)->{var runtime=active.get();if(runtime!=null&&context.player() instanceof ServerPlayer player)runtime.chooseLift(player,p.nonce(),p.station());}));
    }
    static void open(ServerPlayer player,UUID nonce,List<Floor> floors){PacketDistributor.sendToPlayer(player,new Menu(nonce,floors));}
}
