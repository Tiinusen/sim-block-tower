package com.simblocktower.transportprobe;

import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.lift.CabinGeometry.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.Layout;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.neoforge.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import static com.simblocktower.transportprobe.TransportIntegrationAudit.*;
import static com.simblocktower.transportprobe.CapacityCompositionAudit.*;

/** Exercise the actual diagnostic probe's two arm methods, not a second
 * recovery implementation. Same model world objects survive; no native save
 * serialization, real JVM reconnect, or native physics claim. */
public final class NativeBoardLifecycleModelAudit {
    static TransportProbe probe(MinecraftServer s,ServerPlayer player,ClientLink link,String arm,int phase)throws Exception{
        System.setProperty("sbt.diagnostic.arm",arm);
        String token=UUID.randomUUID().toString();
        Files.writeString(Path.of("k3-session.token"),token+"\n");
        Files.createDirectories(Path.of("sbt-activation-control"));
        Files.writeString(Path.of("sbt-activation-control/request"),token+"\n"+phase+"\n"+(phase==1?"-":"world")+"\n");
        var p=new TransportProbe(TransportClientBootstrapAudit.bus(link.event),null);
        p.start(new ServerStartedEvent(){public MinecraftServer getServer(){return s;}});
        require(field(p,"startupError")==null,"actual probe start: "+field(p,"startupError"));
        field(p,"player",player);
        return p;
    }
    static void stop(TransportProbe p,MinecraftServer s){p.stop(new ServerStoppingEvent(){public MinecraftServer getServer(){return s;}});}
    // Extract the same movement step from the retained model CapacityCompositionAudit
    // in the runner, so the real probe tick owns the only runtime Post on reopen.
    static void resumeTick(MinecraftServer s,TransportProbe probe,ServerPlayer player,ClientLink link,AtomicLong clock)throws Exception{
        var rt=(ServerFoundationRuntime)field(probe,"rt");
        ProfileMovementModel.move(s,rt,clock,probe,player,link);
        probe.tick(new ServerTickEvent.Post(){public MinecraftServer getServer(){return s;}});
        Thread.sleep(1);
    }
    public static void main(String[] args)throws Exception{
        var s=new MinecraftServer();s.level.modelDoorCollision=true;
        s.path=Files.createDirectories(Path.of("saves/world")).toRealPath();
        var clock=new AtomicLong();
        var player=new ServerPlayer(s.level);s.getPlayerList().players.add(player);s.level.bodies.add(player);
        var link=new ClientLink();var p=probe(s,player,link,"capacity-recovery-checkpoint",1);
        var rt=(ServerFoundationRuntime)field(p,"rt");
        var configure=p.getClass().getDeclaredMethod("configure");configure.setAccessible(true);configure.invoke(p);
        var cells=(Map<CellKey,String>)field(p,"expected");
        int deck=s.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,1032,1025)-1;
        for(var k:cells.keySet())if(k.y()==deck){
            s.level.blocks.put(new BlockPos(k.x(),deck,k.z()),Blocks.GRASS_BLOCK.defaultBlockState());
            s.level.blocks.put(new BlockPos(k.x(),deck-1,k.z()),Blocks.DIRT.defaultBlockState());
        }
        try{
            for(var item:(List<?>)field(p,"steps")){
                var label=item.getClass().getDeclaredMethod("label");label.setAccessible(true);
                var task=item.getClass().getDeclaredMethod("run");task.setAccessible(true);
                var name=(String)label.invoke(item);var fn=(BooleanSupplier)task.invoke(item);
                int ticks=0;
                for(;;){
                    tickCapacity(s,rt,clock,p,player,link);field(p,"age",++ticks);
                    if(!rt.lane.metrics().inFlight()&&fn.getAsBoolean())break;
                    require(ticks<8000,"setup/checkpoint timed out: "+name);
                }
                if(name.equals("paint initial capacity fixture only"))link.initialTeleport(player);
            }
            require((boolean)field(p,"done")&&field(p,"rt")==null,"checkpoint did not stop runtime");
            require(Files.readAllLines(Path.of("k3-auto-exit.ready")).get(1).equals("RECOVERY_CHECKPOINT_READY"),"first terminal");
            stop(p,s);link.deliver(player);player.ground=!player.isNoGravity();
            Files.copy(s.path.resolve("simblocktower/foundation-v1.journal"),Path.of("first.journal"));
            Files.copy(Path.of("sbt-k3-evidence/recovery-checkpoint.properties"),Path.of("board-recovery.checkpoint"));
            Files.move(Path.of("sbt-k3-evidence"),Path.of("first-evidence"));
            for(var file:List.of("k3-session.claimed","k3-auto-exit.ready"))Files.delete(Path.of(file));
            int bodies=s.level.bodyAdds;
            // Real model client callbacks now bind a fresh LocalPlayer, retaining
            // original server entity poses. Not a real native login/serialization.
            link=new ClientLink();link.initialTeleport(player);
            p=probe(s,player,link,"capacity-recovery-resume",2);
            for(int i=0;!(boolean)field(p,"done");i++){
                resumeTick(s,p,player,link,clock);require(i<2400,"resume timeout");
            }
            require(Files.readAllLines(Path.of("k3-auto-exit.ready")).get(1).equals("PASS_LOADED_BOARD_RECOVERY_SCOPED"),"second terminal "+Files.readAllLines(Path.of("k3-auto-exit.ready")));
            require(s.level.bodyAdds==bodies&&((List<?>)field(p,"steps")).isEmpty(),"resume created bodies or setup steps");
            stop(p,s);
            Files.copy(s.path.resolve("simblocktower/foundation-v1.journal"),Path.of("second.journal"));
            System.out.println("NATIVE_PROFILE_MODEL_PASS exact probe checkpoint/recompose; native=NOT_RUN");
        }finally{if(field(p,"rt")!=null)stop(p,s);}
    }
}
