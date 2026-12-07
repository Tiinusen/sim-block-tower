package com.simblocktower.activationtest;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.commands.CommandSourceStack;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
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
    private boolean finished, ordinaryGate;
    private static final String COMMISSION="sbt commission 00000000-0000-0000-0000-000000005342 0 0 Z_POS 65 70 75 2 1 100";
    private static void requireParsed(CommandDispatcher<CommandSourceStack> dispatcher,CommandSourceStack source){
        var parse=dispatcher.parse(COMMISSION,source);
        if(parse.getReader().canRead()||parse.getContext().getCommand()==null)throw new IllegalStateException("Ordinary commissioning command not registered or not executable");
    }
    /** Exercise the ordinary registered command callback with real sources, not a second runtime.
     * This tests absence of authority only; it is not a successful paid commissioning proof. */
    private void commandProbe(ServerPlayer player) throws Exception {
        var dispatcher=server.getCommands().getDispatcher();
        var console=server.createCommandSourceStack();requireParsed(dispatcher,console);
        boolean denied=false;
        try{dispatcher.execute(COMMISSION,console);}catch(CommandSyntaxException expected){denied=true;}
        if(!denied)throw new IllegalStateException("Console must be refused as non-player");
        var source=player.createCommandSourceStack();requireParsed(dispatcher,source);
        if(dispatcher.execute(COMMISSION,source)!=0)throw new IllegalStateException("Unaffiliated player unexpectedly commissioned");
        ActivationSignals.publish("command-negative",request.token(),ActivationSignals.COMMAND_RESULT);
    }
    public ActivationTest(IEventBus ignored) {
        NeoForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent public void start(ServerStartedEvent event) {
        if (finished || server != null) return;
        server = event.getServer();
        started = System.nanoTime();
        try {
            request = ActivationSignals.request();
            ordinaryGate=ActivationSignals.ordinaryGate(request);
            if (!server.isSingleplayer()) throw new IllegalStateException("Singleplayer only");
            var world = server.getWorldPath(LevelResource.ROOT).toRealPath();
            if (!Path.of("saves").toRealPath().equals(world.getParent()))
                throw new IllegalStateException("Not an isolated local save");
            var name = world.getFileName().toString();
            if(ordinaryGate&&(!ActivationSignals.GATE_WORLD.equals(name)||
                    request.phase()==1&&!ActivationSignals.GATE_WORLD.equals(ActivationSignals.read("seed-requested",request.token()))))
                throw new IllegalStateException("Automatic seed identity missing or wrong");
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
            ++posts;
            if(ordinaryGate){
                if(players.getFirst().isNoGravity())throw new IllegalStateException("No-profile server unexpectedly has carrier gravity");
                if(posts==40)commandProbe(players.getFirst());
                if(posts==200&&!ActivationSignals.INPUT_RESULT.equals(ActivationSignals.read("client-input",request.token())))
                    throw new IllegalStateException("Actual client accessor observation missing");
            }
            if (posts == 200) {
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
