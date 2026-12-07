package com.simblocktower.transportprobe;

import net.minecraft.server.MinecraftServer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.nio.file.*;
import java.util.Locale;

/** Test-only protocol bridge. A seed contains no SimBlockTower runtime or journal.
 * Transport terminal status is not converted into a gameplay PASS: READY_TO_STOP
 * means only that the host may collect the independently classified result. */
public final class DiagnosticSession {
    private ActivationSignals.Request request;
    private MinecraftServer server;
    private int posts;
    private boolean done, announced;
    private static String progress(){
        String arm=System.getProperty("sbt.diagnostic.arm");
        String label=switch(arm){
            case "seed" -> "Clean world template (no gameplay test)";
            case "capacity-control" -> "Mixed capacity control (no disk hold)";
            case "capacity-held" -> "Mixed capacity: deliberate journal hold";
            case "capacity-recovery-checkpoint" -> "Mixed BOARD checkpoint";
            case "capacity-recovery-resume" -> "Reopen original mixed BOARD";
            case "mobility-playtest" -> "Interactive two-floor mobility fixture";
            case "transport" -> "Transport integration + scaffold";
            case "scaffold" -> "Independent scaffold";
            default -> throw new IllegalStateException("Unknown diagnostic arm");
        };
        int ordinal=Integer.getInteger("sbt.diagnostic.ordinal",1), total=Integer.getInteger("sbt.diagnostic.total",1);
        if(ordinal<1||ordinal>total||total>5)throw new IllegalStateException("Invalid finite boot count");
        return "SBT boot "+ordinal+"/"+total+": "+label+(ordinal==total?" (final boot)":"");
    }
    static boolean seed(){return "seed".equals(System.getProperty("sbt.diagnostic.arm"));}
    @SubscribeEvent public void start(ServerStartedEvent e){
        try {
            server=e.getServer(); request=ActivationSignals.request();
            if(!server.isSingleplayer())throw new IllegalStateException("Singleplayer only");
            var world=server.getWorldPath(LevelResource.ROOT).toRealPath();
            if(!Path.of("saves").toRealPath().equals(world.getParent()))throw new IllegalStateException("Not a disposable local save");
            if(request.phase()==2&&!request.expectedWorld().equals(world.getFileName().toString()))throw new IllegalStateException("Wrong cloned save");
            if(!server.overworld().getChunkSource().getGenerator().getClass().getSimpleName().toLowerCase(Locale.ROOT).contains("flat"))throw new IllegalStateException("Create one Creative Superflat world");
            ActivationSignals.publish("world-claimed",request.token(),world.getFileName().toString());
        }catch(Exception e1){fail(e1);}
    }
    @SubscribeEvent public void tick(ServerTickEvent.Post e){
        if(done||server!=e.getServer()||request==null)return;
        try {
            var ps=server.getPlayerList().getPlayers();
            if(ps.isEmpty())return;
            if(ps.size()!=1||!ps.getFirst().isCreative()||ps.getFirst().level()!=server.overworld())throw new IllegalStateException("One Creative overworld player required");
            if(!announced){ps.getFirst().sendSystemMessage(Component.literal(progress()));announced=true;}
            if(seed()){
                if(++posts<20)return;
                if(Files.exists(server.getWorldPath(LevelResource.ROOT).resolve("simblocktower")))throw new IllegalStateException("Seed unexpectedly has runtime journal");
            }else{
                var terminal=Path.of("k3-auto-exit.ready");
                if(!Files.isRegularFile(terminal))return;
                var lines=Files.readAllLines(terminal);
                if(lines.size()!=2||!request.token().equals(lines.getFirst()))throw new IllegalStateException("Wrong transport terminal token");
                // The raw status stays in the historical marker; it is independently audited by the host.
            }
            ActivationSignals.publish("terminal",request.token(),"READY_TO_STOP");done=true;
        }catch(Exception ex){fail(ex);}
    }
    private void fail(Exception ex){
        done=true;ex.printStackTrace(System.err);
        if(request!=null)try{ActivationSignals.publish("terminal",request.token(),"FAIL");}catch(Exception x){x.printStackTrace(System.err);}
    }
}
