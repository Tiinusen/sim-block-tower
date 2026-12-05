package com.simblocktower.neoforge;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import java.util.UUID;

/** Ordinary mod composition, deliberately lane-only until owner-backed profiles are qualified. */
@Mod("simblocktower")
public final class SimBlockTower {
    private static final Logger LOG = LogUtils.getLogger();
    // Server lifecycle events and Posts are delivered on the owning server thread.
    // No published global runtime, packet authority, driver or test fixture.
    private ServerFoundationRuntime active;
    private UUID save;
    public SimBlockTower(IEventBus bus) {
        NativeScaffoldBlock.register(bus);
        NeoForge.EVENT_BUS.register(this);
        LOG.info("SBT_ACTIVATION mod_loaded");
    }

    @SubscribeEvent public void start(ServerStartedEvent event) {
        if (active != null) throw new IllegalStateException("SBT runtime already bound");
        ServerFoundationRuntime candidate = null;
        try {
            candidate = ServerFoundationRuntime.openBound(event.getServer(), intent -> false, store -> store);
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
}
