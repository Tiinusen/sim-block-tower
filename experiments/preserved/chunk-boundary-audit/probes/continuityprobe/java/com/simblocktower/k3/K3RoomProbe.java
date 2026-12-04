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

/** K3 runtime-input candidate. Actual room producer and ordinary driver, only in a new disposable
 * world. The candidate is not generally activated, and no G-U0 acceptance is claimed. */
@Mod("sbtk3probe")
public final class K3RoomProbe {
    private static final Path SESSION=Path.of("k3-session.token"),CLAIM=Path.of("k3-session.claimed"),READY=Path.of("k3-auto-exit.ready"),RESUME=Path.of("k3-resume.authorized");
    private static final int X=1039,Z=1033,REMOTE=X+2048;
    @FunctionalInterface interface Move {void to(int x,int y,int z);}
    private record Step(String label,BooleanSupplier run){}
    private final List<Step> steps=new ArrayList<>();
    private volatile ServerFoundationRuntime rt;private ServerLevel level;private ServerPlayer player;private MinecraftServer server;
    private Evidence log;private String session,startupError;
    private K3OperationalAuthorityBatch authorityBatch;private K3MaterializationChallenges challenges;
    private int warmup,joinWait,index,age;private long post,deferredReads,stepStarted;
    private boolean done,configured;
    public K3RoomProbe(IEventBus bus,ModContainer ignored){NeoForge.EVENT_BUS.register(this);NeoForge.EVENT_BUS.register(new NativeMaterializationHooks());}
    @SubscribeEvent public void start(ServerStartedEvent e){
        var s=e.getServer();if(!s.isSingleplayer())return;server=s;player=null;rt=null;log=null;session=null;startupError=null;steps.clear();
        warmup=joinWait=index=age=0;stepStarted=0;deferredReads=0;post=0;done=configured=false;authorityBatch=null;challenges=null;
        try{
            session=UUID.fromString(Files.readString(SESSION).trim()).toString();Files.writeString(CLAIM,session,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
            var path=s.getWorldPath(LevelResource.ROOT).toRealPath();var saves=Path.of("saves").toRealPath();log=new Evidence(path,session);
            if(!saves.equals(path.getParent()))throw new IllegalStateException("Use the disposable world in this isolated test client");
            if(Files.exists(RESUME)||Files.exists(path.resolve("simblocktower")))throw new IllegalStateException("Use a NEW disposable world for single-session K3r10");
            if(!s.overworld().getChunkSource().getGenerator().getClass().getSimpleName().toLowerCase(Locale.ROOT).contains("flat"))throw new IllegalStateException("Create a Creative Superflat world (any name)");
            level=s.overworld();rt=ServerFoundationRuntime.openBound(s,i->authorityBatch!=null&&authorityBatch.permits(i),real->real);
            disableNaturalSpawning(s);
            log.write("START","scoped pre-unload and entity storage diagnostic; residual synthetic closure; two permitted roof writes; G-U0=NOT_PASSED");
        }catch(Exception ex){startupError=ex.toString();ex.printStackTrace(System.err);}
    }
    @SubscribeEvent public void stop(ServerStoppingEvent e){if(server!=e.getServer())return;
        try{if(authorityBatch!=null)authorityBatch.close();if(rt!=null){rt.stop();log.write("STOP","journal drained");}}
        catch(Exception ex){if(log!=null)log.write("STOP_FAILED",ex.toString());ex.printStackTrace(System.err);}
        finally{rt=null;server=null;}
    }
    @SubscribeEvent public void load(ChunkEvent.Load e){signal(e,true);}
    @SubscribeEvent public void unload(ChunkEvent.Unload e){signal(e,false);}
    @SubscribeEvent public void sent(net.neoforged.neoforge.event.level.ChunkWatchEvent.Sent e){if(challenges!=null)challenges.sent(e.getChunk());}
    private void signal(ChunkEvent e,boolean load){var r=rt;if(r!=null&&e.getLevel() instanceof ServerLevel l){var p=e.getChunk().getPos();r.port.signal(l,p.x(),p.z(),load);}}
    @SubscribeEvent public void tick(ServerTickEvent.Post e){if(server!=e.getServer()||done)return;
        try{
            var ps=server.getPlayerList().getPlayers();if(ps.isEmpty()){if(++joinWait>2400)finish("INCOMPLETE_TIMEOUT","no player joined");return;}
            if(player==null)player=ps.getFirst();if(startupError!=null){finish("FAIL_START",startupError);return;}
            require(ps.size()==1&&player==ps.getFirst()&&player.isCreative()&&player.level()==level,"one unchanged Creative overworld player required");
            require(rt!=null,"runtime missing");post=rt.posts();if(authorityBatch!=null)authorityBatch.beforePost();rt.post();require(rt.port.writes()<=2,"unexpected product write count");
            if(!configured){if(warmup==0)say("Testet startar om 10 sekunder. Inget manuellt agerande kravs.");
                if(++warmup==200){say("Flyttar till testomradet.");move(X-5,(int)Math.floor(player.getY()),Z+32);}
                if(warmup<240||!rawPresent(X,Z)){if(warmup>2600)finish("INCOMPLETE_TIMEOUT","initial chunks unavailable");return;}
                configure();configured=true;
            }
            require(index<steps.size(),"test ended without terminal result");var s=steps.get(index);
            // Announce the actual current step even when its first Post is an in-flight append.
            if(age==0){stepStarted=System.nanoTime();log.write("STEP",s.label());if(!s.label().contains("verify cell")&&!s.label().contains("route node"))say("["+(index+1)+"/"+steps.size()+"] "+s.label());}
            age++;boolean critical=s.label().equals("guarded physical release")||s.label().equals("fresh ordinary input after release")||s.label().equals("prove stable body preflight then relocate only fixture items")||s.label().equals("two real writes and original physical receipts");
            boolean pending=rt.lane.metrics().inFlight();
            if(age>(critical?600:1800)||System.nanoTime()-stepStarted>(critical?30_000_000_000L:90_000_000_000L)){
                finish("INCOMPLETE_TIMEOUT","step="+(index+1)+"; "+s.label()+"; activePosts="+age+"; inFlight="+pending+"; "+(authorityBatch==null?"no authority batch":authorityBatch.refusalDiagnostic()));return;
            }
            // K2r4 committed-read boundary: no projection reads during an outstanding append.
            if(pending){deferredReads++;return;}
            if(s.run().getAsBoolean()){if(!done)log.write("STEP_DONE",s.label());index++;age=0;}
        }catch(Exception ex){ex.printStackTrace(System.err);finish("FAIL","step="+(index+1)+"; "+ex);}
    }
    private boolean rawPresent(int x,int z){return level.getChunkSource().getChunkNow(x>>4,z>>4)!=null&&level.getChunkSource().getChunkNow((x+4)>>4,z>>4)!=null;}
    private void move(int x,int y,int z){player.teleportTo(x+.5,y+1,z+.5);}
    private void configure(){
        int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,X,Z)+3;
        var a=new K3OfficeFixture(rt,level,X,y,Z,100,K3FinalRoomBatch.INTERVAL);
        var b=new K3OfficeFixture(rt,level,REMOTE,y,Z,200,K3FinalRoomBatch.INTERVAL);
        authorityBatch=new K3OperationalAuthorityBatch(rt,level,a,b,this::move,log::write);
        challenges=new K3MaterializationChallenges(b,player,log::write);authorityBatch.enqueueReference(this,challenges,new K3EntityRegionProbe(b,log::write));
        action("finish scoped native barrier sequence",()->finish("PASS_K3_BOUNDARY_ENTITY_STORAGE_SCOPED","pre-unload/rejoin boundary, native separate entity storage, selected ingress; residual synthetic closure; no full G-U0 acceptance"));
    }
    private void disableNaturalSpawning(MinecraftServer s){
        var rules=s.getGameRules();var spawn=net.minecraft.world.level.gamerules.GameRules.SPAWN_MOBS;
        rules.set(spawn,false,s);require(!rules.get(spawn),"could not disable natural mob spawning");log.write("TEST_RULE","spawn_mobs=false in new disposable world only; no unrelated entity removals");
    }
    private void finish(String status,String detail){if(done)return;done=true;
        try{if(log!=null)log.write("COMPLETE",status+"; "+detail+"; G-U0=NOT_PASSED; general physical NPC/key/work/BE/ingress and pre-exposure closure=NOT_RUN");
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
