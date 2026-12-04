package com.simblocktower.k3;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.world.WorldCellsPort;
import com.simblocktower.neoforge.ServerFoundationRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;

/** K3 actual-input diagnostic candidate. Reuses proven K2r4 lifecycle, session/export and async lane.
 * Intentionally NO production V authority. Previous K3r2 ingress diagnostics remain evidence.
 * Paired room scenario uses a scoped hypothetical authority in a disposable test journal.
 * Never a G-U0 pass, physical worker acceptance or product mod. */
@Mod("sbtk3probe")
public final class K3RoomProbe {
    private static final Path SESSION=Path.of("k3-session.token"),CLAIM=Path.of("k3-session.claimed"),READY=Path.of("k3-auto-exit.ready");
    private static final int X=1039,Z=1033,REMOTE=X+2048;
    private record Step(String label,BooleanSupplier run){}
    private final List<Step> steps=new ArrayList<>();
    private volatile ServerFoundationRuntime rt;private ServerLevel level;private ServerPlayer player;private MinecraftServer server;
    private Evidence log;private ObservedRentInputs inputs;private String session,startupError;
    private volatile K3ActualInputBatch actual;private K3MaterializationBatch materialization;
    private int warmup,joinWait,index,age;private long post,deferredReads;
    private boolean done,configured;
    public K3RoomProbe(IEventBus bus,ModContainer ignored){NeoForge.EVENT_BUS.register(this);}
    @SubscribeEvent public void start(ServerStartedEvent e){
        var s=e.getServer();if(!s.isSingleplayer())return;server=s;player=null;rt=null;log=null;session=null;startupError=null;steps.clear();
        warmup=joinWait=index=age=0;deferredReads=0;post=0;done=configured=false;actual=null;materialization=null;inputs=null;
        try{
            session=UUID.fromString(Files.readString(SESSION).trim()).toString();Files.writeString(CLAIM,session,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
            var path=s.getWorldPath(LevelResource.ROOT).toRealPath();var saves=Path.of("saves").toRealPath();log=new Evidence(path,session);
            if(!saves.equals(path.getParent())||Files.exists(path.resolve("simblocktower")))throw new IllegalStateException("Use a NEW disposable world in this isolated test client");
            if(!s.overworld().getChunkSource().getGenerator().getClass().getSimpleName().toLowerCase(Locale.ROOT).contains("flat"))throw new IllegalStateException("Create a Creative Superflat world (any name)");
            level=s.overworld();rt=new ServerFoundationRuntime(s,i->materialization!=null&&materialization.permits(i),real->{inputs=new ObservedRentInputs(real);return inputs;});
            log.write("START","fixture-only writes; actual-input paired test with HYPOTHETICAL_AUTHORITY; G-U0=NOT_PASSED; no production authority");
        }catch(Exception ex){startupError=ex.toString();ex.printStackTrace(System.err);}
    }
    @SubscribeEvent public void stop(ServerStoppingEvent e){if(server!=e.getServer())return;
        try{closeScopes("server stopping");if(rt!=null){rt.stop();log.write("STOP","journal drained");}}
        catch(Exception ex){if(log!=null)log.write("STOP_FAILED",ex.toString());ex.printStackTrace(System.err);}
        finally{rt=null;server=null;}
    }
    @SubscribeEvent public void load(ChunkEvent.Load e){signal(e,true);}
    @SubscribeEvent public void unload(ChunkEvent.Unload e){signal(e,false);}
    private void signal(ChunkEvent e,boolean load){var r=rt;if(r!=null&&e.getLevel() instanceof ServerLevel l){var p=e.getChunk().getPos();r.port.signal(l,p.x(),p.z());
        var test=actual;if(test!=null)test.signal(l,p.x(),p.z(),load);}}
    @SubscribeEvent public void tick(ServerTickEvent.Post e){if(server!=e.getServer()||done)return;
        try{
            var ps=server.getPlayerList().getPlayers();if(ps.isEmpty()){if(++joinWait>2400)finish("INCOMPLETE_TIMEOUT","no player joined");return;}
            if(player==null)player=ps.getFirst();if(startupError!=null){finish("FAIL_START",startupError);return;}
            require(ps.size()==1&&player==ps.getFirst()&&player.isCreative()&&player.level()==level,"one unchanged Creative overworld player required");
            require(rt!=null,"runtime missing");post=rt.posts();rt.postObserved(()->{var test=actual;if(test!=null)test.observe(post);});require(rt.port.writes()<=2,"unexpected product write count");
            if(!configured){if(warmup==0)say("Testet startar om 10 sekunder. Inget manuellt agerande kravs.");
                if(++warmup==200){say("Flyttar till testomradet.");move(X-5,(int)Math.floor(player.getY()),Z+32);}
                if(warmup<240||!rawPresent(X,Z)){if(warmup>2600)finish("INCOMPLETE_TIMEOUT","initial chunks unavailable");return;}
                configure();configured=true;
            }
            // K2r4 committed-read boundary: no projection reads during an outstanding append.
            if(rt.lane.metrics().inFlight()){deferredReads++;if(++age>4800)finish("INCOMPLETE_TIMEOUT","awaiting committed read at step "+index);return;}
            require(index<steps.size(),"test ended without terminal result");var s=steps.get(index);
            if(age++==0){log.write("STEP",s.label());if(!s.label().contains("verify cell")&&!s.label().contains("route node"))say("["+(index+1)+"/"+steps.size()+"] "+s.label());}
            if(s.run().getAsBoolean()){index++;age=0;}else if(age>4800)finish("INCOMPLETE_TIMEOUT",s.label());
        }catch(Exception ex){ex.printStackTrace(System.err);finish("FAIL","step="+(index+1)+"; "+ex);}
    }
    private boolean rawPresent(int x,int z){return level.getChunkSource().getChunkNow(x>>4,z>>4)!=null&&level.getChunkSource().getChunkNow((x+4)>>4,z>>4)!=null;}
    private void move(int x,int y,int z){player.teleportTo(x+.5,y+1,z+.5);}
    private void configure(){
        int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,X,Z)+3;
        var a=new K3OfficeFixture(rt,level,X,y,Z,100);var b=new K3OfficeFixture(rt,level,REMOTE,y,Z,200);
        action("move to first office site",()->move(X-5,y,Z-3));a.enqueue(this,true);
        action("move to independent second tower",()->move(REMOTE-5,y,Z-3));b.enqueue(this,false);
        actual=new K3ActualInputBatch(rt,level,inputs,a,b,log::write,this::move);actual.enqueue(this);
        action("close rent observation window before projection",()->{actual.close();actual=null;});
        materialization=new K3MaterializationBatch(rt,level,a,b,this::move,log::write);materialization.enqueue(this);
        action("final scoped actual-input diagnostic",()->finish("PASS_K3_ACTUAL_INPUT_SCOPED","four periods and scoped static projection; HYPOTHETICAL_AUTHORITY; deferredReads="+deferredReads));
    }
    private void closeScopes(String why){var test=actual;actual=null;if(test!=null)test.close();}
    private void finish(String status,String detail){if(done)return;done=true;
        try{closeScopes(detail);if(log!=null)log.write("COMPLETE",status+"; "+detail+"; G-U0=NOT_PASSED; physical NPC/key/work and full certified room materialization=NOT_RUN");
            say(status+": Minecraft stangs och exporteras automatiskt.");System.out.println("SBT K3 COMPLETE: "+status+"; "+detail);
            if(session!=null){var tmp=Path.of("k3-auto-exit.tmp");Files.writeString(tmp,session+"\n"+status+"\n",StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);try{Files.move(tmp,READY,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,READY);}}
            else say("Starttoken saknas. Stang Minecraft normalt sa att felloggen exporteras.");
        }catch(Exception ex){ex.printStackTrace(System.err);say("Exportmarkering misslyckades. Stang Minecraft normalt; launchern exporterar felloggen.");}}
    void step(String label,BooleanSupplier s){steps.add(new Step(label,s));}
    void action(String label,Runnable a){step(label,()->{a.run();return true;});}
    <V> void command(String label,Supplier<Transition<V>> plan,Consumer<V> verify){step(label,new BooleanSupplier(){AsyncCommandLane.Ticket<V> ticket;public boolean getAsBoolean(){if(ticket==null){ticket=rt.lane.submit(plan).orElseThrow();return false;}return switch(ticket.state()){case QUEUED,PERSISTING->false;case SUCCEEDED->{verify.accept(ticket.value());yield true;}default->throw new IllegalStateException(label+": "+ticket.state()+" "+ticket.reason());};}});}
    private static void require(boolean b,String why){if(!b)throw new IllegalStateException(why);}
    private void say(String s){if(player!=null)player.sendSystemMessage(Component.literal("SBT K3: "+s));}
    private static final class Evidence{
        private final Path file;private final String run;
        Evidence(Path save,String run)throws java.io.IOException{this.run=run;var dir=Path.of("sbt-k3-evidence");Files.createDirectories(dir);file=dir.resolve("events-"+run+".tsv");write("SAVE",save.toString());}
        void write(String kind,String detail){try{Files.writeString(file,java.time.Instant.now()+"\t"+run+"\t"+kind+"\t"+detail.replace('\n',' ').replace('\r',' ').replace('\t',' ')+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(java.io.IOException ex){throw new IllegalStateException("evidence write failed",ex);}}
    }
}
