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
    private static long nextCheck,lastChange;private static String lastHeartbeat;
    private static boolean exiting=false;
    private TransportClientAutoShutdown() {}
    @SubscribeEvent public static void onTick(ClientTickEvent.Post event){
        Minecraft mc=Minecraft.getInstance();
        if(exiting||mc.level==null||mc.player==null)return;
        if(delay<0){
            if(!Files.isRegularFile(READY)||!Files.isRegularFile(SESSION)){watchdog(mc);return;}
            try{
                String session=UUID.fromString(Files.readString(SESSION,StandardCharsets.UTF_8).trim()).toString();
                var lines=Files.readAllLines(READY,StandardCharsets.UTF_8);
                if(lines.size()!=2||!session.equals(lines.getFirst())){watchdog(mc);return;}
                String status=lines.get(1);
                if(!status.equals("PASS_M12_LOADED_INTEGRATION_SCOPED")&&!status.equals("PASS_M12_SCAFFOLD_SCOPED")&&!status.equals("PASS_M12_SHARED_CAPACITY_SCOPED")&&!status.startsWith("FAIL")&&!status.startsWith("INCOMPLETE")){watchdog(mc);return;}
                delay=100;
            }catch(IOException|IllegalArgumentException ex){watchdog(mc);return;}
        }
        if(--delay==0){exiting=true;mc.stop();}
    }
    /** Client-side observation survives paused integrated-server ticks. Graceful stop only;
     * a completely frozen JVM/OS is outside this in-process watchdog's guarantee. */
    private static void watchdog(Minecraft mc){
        long now=System.nanoTime();if(now<nextCheck)return;nextCheck=now+TransportDeadline.SECOND;
        try{
            var claim=Path.of("k3-session.claimed");if(!Files.isRegularFile(claim)||!Files.isRegularFile(SESSION))return;
            String session=UUID.fromString(Files.readString(SESSION).trim()).toString();if(!session.equals(Files.readString(claim).trim()))return;
            var heartbeat=Path.of("k3-heartbeat.txt");String sample=Files.isRegularFile(heartbeat)?Files.readString(heartbeat):"NO_HEARTBEAT";
            if(lastChange==0||!sample.equals(lastHeartbeat)){lastChange=now;lastHeartbeat=sample;return;}
            if(now-lastChange<40*TransportDeadline.SECOND)return;
            Files.writeString(Path.of("k3-watchdog.log"),"INCOMPLETE_CLIENT_WATCHDOG; session="+session+"; lastHeartbeat="+sample.replace('\n',' ')+"\n",StandardCharsets.UTF_8);
            exiting=true;mc.stop();
        }catch(IOException|IllegalArgumentException ex){System.err.println("SBT client watchdog: "+ex);}
    }
}
