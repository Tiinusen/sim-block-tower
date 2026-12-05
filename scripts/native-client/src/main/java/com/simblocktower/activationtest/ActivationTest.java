package com.simblocktower.activationtest;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.nio.file.Path;
import java.util.Locale;

/** Test-only observer. Does not instantiate a runtime, change rules, or mutate the world. */
@Mod("sbtactivationtest")
public final class ActivationTest {
    private ActivationSignals.Request request;
    private MinecraftServer server;
    private long started;
    private int posts;
    private boolean finished;
    public ActivationTest(IEventBus ignored) {
        NeoForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent public void start(ServerStartedEvent event) {
        if (finished || server != null) return;
        server = event.getServer();
        started = System.nanoTime();
        try {
            request = ActivationSignals.request();
            if (!server.isSingleplayer()) throw new IllegalStateException("Singleplayer only");
            var world = server.getWorldPath(LevelResource.ROOT).toRealPath();
            if (!Path.of("saves").toRealPath().equals(world.getParent()))
                throw new IllegalStateException("Not an isolated local save");
            var name = world.getFileName().toString();
            if (request.phase() == 2 && !request.expectedWorld().equals(name))
                throw new IllegalStateException("Restart opened the wrong save");
            if (!server.overworld().getChunkSource().getGenerator().getClass().getSimpleName()
                    .toLowerCase(Locale.ROOT).contains("flat"))
                throw new IllegalStateException("Create one Creative Superflat world");
            ActivationSignals.publish("world-claimed", request.token(), name);
        } catch (Exception e) { fail(e); }
    }

    @SubscribeEvent public void tick(ServerTickEvent.Post event) {
        if (finished || server == null || server != event.getServer() || request == null) return;
        try {
            if (System.nanoTime() - started > 90_000_000_000L)
                throw new IllegalStateException("World/player/tick deadline exceeded");
            var players = server.getPlayerList().getPlayers();
            if (players.isEmpty()) {
                if (posts != 0) throw new IllegalStateException("Player left test");
                return;
            }
            if (players.size() != 1 || !players.getFirst().isCreative()
                    || players.getFirst().level() != server.overworld())
                throw new IllegalStateException("One Creative overworld player required");
            if (++posts == 200) {
                ActivationSignals.publish("terminal", request.token(), "READY_TO_STOP");
                finished = true;
            }
        } catch (Exception e) { fail(e); }
    }

    private void fail(Exception e) {
        finished = true;
        e.printStackTrace(System.err);
        if (request != null) try {
            ActivationSignals.publish("terminal", request.token(), "FAIL");
        } catch (Exception markerFailure) { markerFailure.printStackTrace(System.err); }
    }
}
