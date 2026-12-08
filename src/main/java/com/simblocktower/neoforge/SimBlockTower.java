package com.simblocktower.neoforge;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.minecraft.server.level.ServerLevel;
import org.slf4j.Logger;
import java.util.UUID;

/** Ordinary mod composition: existing owner-backed scope or lane-only. */
@Mod("simblocktower")
public final class SimBlockTower {
    private static final Logger LOG = LogUtils.getLogger();
    // Server lifecycle events and Posts are delivered on the owning server thread.
    // No published global runtime, packet authority, driver or test fixture.
    private volatile ServerFoundationRuntime active;
    private UUID save;
    private final NativePlayerCarrier.Wire carrierWire;
    public SimBlockTower(IEventBus bus) {
        NativeScaffoldBlock.register(bus);
        NativeLiftCallBlocks.register(bus);LiftCallNetwork.register(bus,()->active);
        carrierWire=PlayerCarrierNetwork.register(bus,()->{var runtime=active;return runtime==null?null:runtime.playerCarrier();});
        NeoForge.EVENT_BUS.register(this);
        LOG.info("SBT_ACTIVATION mod_loaded");
    }

    /** First bounded commissioning input; intentionally not a Core/Start/payment bypass. */
    @SubscribeEvent public void commands(net.neoforged.neoforge.event.RegisterCommandsEvent event){
        event.getDispatcher().register(net.minecraft.commands.Commands.literal("sbt")
            .then(net.minecraft.commands.Commands.literal("commission")
                .then(net.minecraft.commands.Commands.argument("layout",com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                    .executes(ctx->{
                        var player=ctx.getSource().getPlayerOrException();var runtime=active;
                        if(runtime==null||!runtime.belongsTo(ctx.getSource().getServer()))return 0;
                        try{
                            if(!runtime.startCommissioning(player,com.mojang.brigadier.arguments.StringArgumentType.getString(ctx,"layout"))){player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Commissioning unavailable: runtime busy or already attached"));return 0;}
                            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Commissioning requested; checking exact paid construction and loaded world"));return 1;
                        }catch(IllegalArgumentException|ArithmeticException|IllegalStateException ex){player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Commissioning refused: "+ex.getMessage()));return 0;}
                    }))));
    }

    @SubscribeEvent public void useCall(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event){
        var runtime=active;
        if(runtime!=null&&event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player&&event.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND&&runtime.useLiftCall(player,event.getPos()))event.setCanceled(true);
    }

    @SubscribeEvent public void start(ServerStartedEvent event) {
        if (active != null) throw new IllegalStateException("SBT runtime already bound");
        ServerFoundationRuntime candidate = null;
        try {
            candidate = ServerFoundationRuntime.openOrdinary(event.getServer(),carrierWire);
            var identity = candidate.root.saveIdentity.identity().orElseThrow();
            var matched = candidate.root.saveIdentity.matchedStartupBoundary();
            long sequence = candidate.root.sequence();
            save = identity;
            active = candidate;
            LOG.info("SBT_ACTIVATION bound save={} sequence={} matched_sequence={} matched_session={}",
                    identity, sequence, matched.map(b -> b.sequence()).orElse(0L),
                    matched.map(b -> b.session().toString()).orElse("none"));
        } catch (Exception failure) {
            active = null;
            save = null;
            if (candidate != null) {
                try { candidate.stop(); } catch (Exception close) { failure.addSuppressed(close); }
            }
            LOG.error("SBT_ACTIVATION bind_failed", failure);
            throw new IllegalStateException("SBT runtime binding failed", failure);
        }
    }

    // Only the existing watch counters are touched; callbacks may be off the owner thread.
    @SubscribeEvent public void load(ChunkEvent.Load event) { signal(event,true); }
    @SubscribeEvent public void unload(ChunkEvent.Unload event) { signal(event,false); }
    private void signal(ChunkEvent event,boolean load) {
        var runtime=active;
        if(runtime!=null&&event.getLevel() instanceof ServerLevel level){
            var pos=event.getChunk().getPos();runtime.port.signal(level,pos.x(),pos.z(),load);
        }
    }

    @SubscribeEvent public void tick(ServerTickEvent.Post event) {
        var runtime = active;
        if (runtime == null || !runtime.belongsTo(event.getServer())) return;
        try {
            runtime.post();
            if (!runtime.root.healthy()) throw new IllegalStateException("SBT journal unhealthy");
            if (runtime.posts() == 1) LOG.info("SBT_ACTIVATION first_post save={}", save);
        } catch (RuntimeException failure) {
            active = null;
            save = null;
            try { runtime.stop(); } catch (Exception close) { failure.addSuppressed(close); }
            LOG.error("SBT_ACTIVATION post_failed", failure);
            throw failure;
        }
    }

    @SubscribeEvent public void stop(ServerStoppingEvent event) {
        var runtime = active;
        if (runtime == null || !runtime.belongsTo(event.getServer())) return;
        var identity = save;
        // Detach first, even if drain/seal/closure fails. Never reuse this binding.
        active = null;
        save = null;
        try {
            boolean healthy = runtime.root.healthy();
            long sequence = runtime.root.sequence();
            runtime.stop();
            // stop() can close an unhealthy root without publishing a marker.
            if (!healthy || runtime.root.sequence() <= sequence) {
                throw new IllegalStateException("SBT clean world seal not established");
            }
            LOG.info("SBT_ACTIVATION seal_ack_and_close save={} sequence={} posts={}",
                    identity, runtime.root.sequence(), runtime.posts());
        } catch (Exception failure) {
            LOG.error("SBT_ACTIVATION stop_failed", failure);
            throw new IllegalStateException("SBT runtime stop failed", failure);
        }
    }
    /** Client-only carrier input hook; diagnostics retain their own mod entry. */
    @net.neoforged.fml.common.EventBusSubscriber(modid="simblocktower",value=net.neoforged.api.distmarker.Dist.CLIENT)
    public static final class OrdinaryCarrierClient {
        @SubscribeEvent public static void pre(net.neoforged.neoforge.client.event.ClientTickEvent.Pre event){PlayerCarrierClient.install();}
    }
}
