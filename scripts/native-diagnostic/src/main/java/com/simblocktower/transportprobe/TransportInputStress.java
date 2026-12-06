package com.simblocktower.transportprobe;

import com.simblocktower.neoforge.PlayerCarrierClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import java.nio.file.*;
import java.util.*;

/** Test-only keyboard actor. No teleport, frame, packet or acceptance proof.
 * Uses actual Minecraft key mappings; sample the real KeyboardInput before production suppression.
 * Full raw human input and all reconnect/flight cases are not implied by this probe. */
@EventBusSubscriber(modid="sbtk3probe",value=Dist.CLIENT)
public final class TransportInputStress {
    private static final Path OUTPUT=Path.of("sbt-k3-evidence","player-input.tsv");
    private static final Set<String> seen=new HashSet<>();
    private static boolean active,clientStarted;private static int ticks;
    private TransportInputStress(){}
    private static KeyMapping[] keys(Minecraft mc){var o=mc.options;return new KeyMapping[]{o.keyUp,o.keyDown,o.keyLeft,o.keyRight,o.keyJump,o.keyShift,o.keySprint};}
    private static void clear(Minecraft mc){for(var key:keys(mc))key.setDown(false);}
    @SubscribeEvent public static void pre(ClientTickEvent.Pre e){
        var scenario=TransportScenario.current();
        if(!scenario.playerCarrier())return;
        // Install before any carrier frame in *both* carrier scenarios. Stress
        // is separate and already accepted in the historical transport suite.
        if(!clientStarted){PlayerCarrierClient.install();clientStarted=true;System.out.println("SBT_TEST_CLIENT_READY mode="+scenario);}
        if(!scenario.keyboardStress())return;
        var mc=Minecraft.getInstance();var p=mc.player;
        if(p==null||!p.isNoGravity()||!Files.isRegularFile(Path.of("k3-session.claimed"))){if(active){clear(mc);active=false;}return;}
        if(!active){ticks=0;seen.clear();active=true;}
        clear(mc);var k=keys(mc);int pattern=(ticks++/3)%7;k[pattern].setDown(true);if(pattern==6)k[0].setDown(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void input(MovementInputUpdateEvent e){
        if(!active||e.getEntity()!=Minecraft.getInstance().player)return;var i=e.getInput().keyPresses;
        String mask=""+(i.forward()?1:0)+(i.backward()?1:0)+(i.left()?1:0)+(i.right()?1:0)+(i.jump()?1:0)+(i.shift()?1:0)+(i.sprint()?1:0);
        if(mask.equals("0000000")||!seen.add(mask))return;
        try{Files.createDirectories(OUTPUT.getParent());Files.writeString(OUTPUT,java.time.Instant.now()+"\t"+mask+"\t"+e.getInput().getMoveVector()+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(java.io.IOException ex){System.err.println("SBT_INPUT_STRESS_LOG "+ex);}
    }
}
