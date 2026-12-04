package com.simblocktower.transportprobe;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/** A3 v53 graceful client shutdown recipe, restricted to this launcher session. */
@EventBusSubscriber(modid = "sbtk3probe", value = Dist.CLIENT)
public final class TransportClientAutoShutdown {
    private static final Path READY=Path.of("k3-auto-exit.ready"), SESSION=Path.of("k3-session.token");
    private static int delay=-1;
    private static boolean exiting=false;
    private TransportClientAutoShutdown() {}
    @SubscribeEvent public static void onTick(ClientTickEvent.Post event){
        Minecraft mc=Minecraft.getInstance();
        if(exiting||mc.level==null||mc.player==null)return;
        if(delay<0){
            if(!Files.isRegularFile(READY)||!Files.isRegularFile(SESSION))return;
            try{
                String session=UUID.fromString(Files.readString(SESSION,StandardCharsets.UTF_8).trim()).toString();
                var lines=Files.readAllLines(READY,StandardCharsets.UTF_8);
                if(lines.size()!=2||!session.equals(lines.getFirst()))return;
                String status=lines.get(1);
                if(!status.equals("PASS_M12_NPC_TRANSPORT_SCOPED")&&!status.startsWith("FAIL")&&!status.startsWith("INCOMPLETE"))return;
                delay=100;
            }catch(IOException|IllegalArgumentException ex){return;}
        }
        if(--delay==0){exiting=true;mc.stop();}
    }
}
