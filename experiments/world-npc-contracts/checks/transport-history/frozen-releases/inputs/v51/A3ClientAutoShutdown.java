package com.simblocktower.a3;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Disposable client-side automation: equivalent to a normal Alt+F4, not taskkill. */
@EventBusSubscriber(modid = WorldNpcProbe.MOD_ID, value = Dist.CLIENT)
public final class A3ClientAutoShutdown {
    private static final Path READY=Path.of("a3-auto-exit.ready");
    private static int delay=-1;
    private static boolean exiting=false;
    private A3ClientAutoShutdown() {}

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc=Minecraft.getInstance();
        if(exiting || mc.level==null || mc.player==null)return;
        if(delay<0){
            if(!Files.isRegularFile(READY))return;
            try {
                String value=Files.readString(READY,StandardCharsets.UTF_8);
                if(!value.startsWith("A3_G2_BODY_CLEARANCE_EXIT_ORDER_V51\n"))return;
                delay=20; // one second after confirmed suite_complete
            }catch(IOException e){return;}
        }
        if(--delay==0){
            exiting=true;
            mc.stop(); // graceful client shutdown: save local level and close normally
        }
    }
}
