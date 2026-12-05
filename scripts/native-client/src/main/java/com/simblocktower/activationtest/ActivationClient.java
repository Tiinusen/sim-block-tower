package com.simblocktower.activationtest;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Historical K3/A3 ClientTickEvent.Post -> Minecraft.stop recipe. Test mod only. */
@EventBusSubscriber(modid = "sbtactivationtest", value = Dist.CLIENT)
public final class ActivationClient {
    private static ActivationSignals.Request request;
    private static boolean initialized, exiting;
    private static int delay = -1;
    private ActivationClient() {}
    @SubscribeEvent public static void onTick(ClientTickEvent.Post event) {
        if (exiting) return;
        try {
            if (!initialized) {
                request = ActivationSignals.request();
                ActivationSignals.publish("client-ready", request.token(), "READY");
                initialized = true;
            }
            String stop = ActivationSignals.read("stop-request", request.token());
            String terminal = ActivationSignals.read("terminal", request.token());
            if (stop != null || "FAIL".equals(terminal)) delay = 0;
            else if ("READY_TO_STOP".equals(terminal) && delay < 0) delay = 20;
            if (delay == 0) {
                exiting = true;
                Minecraft.getInstance().stop();
            } else if (delay > 0) delay--;
        } catch (Exception e) {
            e.printStackTrace(System.err);
            exiting = true;
            Minecraft.getInstance().stop();
        }
    }
}
