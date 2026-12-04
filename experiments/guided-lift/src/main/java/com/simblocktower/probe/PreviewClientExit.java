package com.simblocktower.probe;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.IOException;

@EventBusSubscriber(modid=LiftPreviewProbe.MOD_ID,value=Dist.CLIENT)
public final class PreviewClientExit {
    private static int delay=-1;private static boolean exiting;
    private PreviewClientExit(){}
    @SubscribeEvent public static void onTick(ClientTickEvent.Post event){
        Minecraft mc=Minecraft.getInstance();
        if(exiting||mc.level==null||mc.player==null)return;
        if(delay<0){
            Path p=Path.of("a3-auto-exit.ready");if(!Files.isRegularFile(p))return;
            try{if(Files.readString(p,StandardCharsets.UTF_8).startsWith(LiftPreviewProbe.SUITE+"\n"))delay=40;}
            catch(IOException ignored){}
        }else if(--delay<=0){exiting=true;mc.stop();}
    }
}
