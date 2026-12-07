package com.simblocktower.activationtest;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.client.event.ScreenEvent;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Historical K3/A3 ClientTickEvent.Post -> Minecraft.stop recipe. Test mod only. */
@EventBusSubscriber(modid = "sbtactivationtest", value = Dist.CLIENT)
public final class ActivationClient {
    private static ActivationSignals.Request request;
    private static boolean initialized, exiting, ordinaryGate, seedRequested, inputObserved;
    private static TitleScreen title;
    /** Observe actual menu initialization; invoke world creation from a later client tick. */
    @SubscribeEvent public static void screen(ScreenEvent.Init.Post event) {
        title=event.getScreen() instanceof TitleScreen t?t:null;
    }
    private static void createSeed(Minecraft client) throws Exception {
        if(seedRequested||title==null||client.player!=null||client.getSingleplayerServer()!=null)return;
        var saves=Path.of("saves");
        if(Files.exists(saves,LinkOption.NOFOLLOW_LINKS)) {
            if(Files.isSymbolicLink(saves)||!Files.isDirectory(saves))throw new IllegalStateException("Unsafe seed directory");
            try(var entries=Files.list(saves)){if(entries.findAny().isPresent())throw new IllegalStateException("Seed directory must be empty");}
        }
        seedRequested=true;
        ActivationSignals.publish("seed-requested",request.token(),ActivationSignals.GATE_WORLD);
        var settings=new LevelSettings(ActivationSignals.GATE_WORLD,GameType.CREATIVE,
                LevelSettings.DifficultySettings.DEFAULT,true,WorldDataConfiguration.DEFAULT);
        // Vanilla world creation: a new flat seed only. No product cells or journal are seeded.
        client.createWorldOpenFlows().createFreshLevel(ActivationSignals.GATE_WORLD,settings,
                new WorldOptions(0x534254L,false,false),
                registries->registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),title);
    }
    private static void observeInput(Minecraft client) throws Exception {
        var player=client.player;
        if(player==null)return;
        if(player.isNoGravity())throw new IllegalStateException("No-profile client unexpectedly has carrier gravity");
        // Test observer has no compile-time dependency on any product class. The real loaded
        // mixin interface must be present on the actual client input instance.
        if(!hasCarrierAccessor(player.input.getClass()))
            throw new IllegalStateException("Ordinary client carrier accessor not applied");
        if(!inputObserved){ActivationSignals.publish("client-input",request.token(),ActivationSignals.INPUT_RESULT);inputObserved=true;}
    }
    private static boolean hasCarrierAccessor(Class<?> type){
        if(type==null)return false;
        if(type.getName().equals("com.simblocktower.neoforge.mixin.CarrierInputAccessor"))return true;
        for(var iface:type.getInterfaces())if(hasCarrierAccessor(iface))return true;
        return hasCarrierAccessor(type.getSuperclass());
    }
    private static int delay = -1;
    private ActivationClient() {}
    @SubscribeEvent public static void onTick(ClientTickEvent.Post event) {
        if (exiting) return;
        try {
            if (!initialized) {
                request = ActivationSignals.request();
                ordinaryGate=ActivationSignals.ordinaryGate(request);
                ActivationSignals.publish("client-ready", request.token(), "READY");
                initialized = true;
            }
            String stop = ActivationSignals.read("stop-request", request.token());
            String terminal = ActivationSignals.read("terminal", request.token());
            if (stop != null || "FAIL".equals(terminal)) delay = 0;
            else if(ordinaryGate){
                var client=Minecraft.getInstance();
                if(request.phase()==1&&terminal==null)createSeed(client);
                observeInput(client);
            }
            if (delay!=0&&"READY_TO_STOP".equals(terminal) && delay < 0) delay = 20;
            if (delay == 0) {
                exiting = true;
                Minecraft.getInstance().stop();
            } else if (delay > 0) delay--;
        } catch (Exception e) {
            e.printStackTrace(System.err);
            if(request!=null)try{ActivationSignals.publish("client-failure",request.token(),e.getClass().getSimpleName());}catch(Exception ignored){}
            exiting = true;
            Minecraft.getInstance().stop();
        }
    }
}
