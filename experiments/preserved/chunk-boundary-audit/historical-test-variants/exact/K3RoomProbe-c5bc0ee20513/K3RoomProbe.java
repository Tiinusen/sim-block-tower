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
    private K3StoredRoomBatch storageBatch;private K3StoredProjectionBatch projectionBatch;private boolean resume;
    private int warmup,joinWait,index,age;private long post,deferredReads;
    private boolean done,configured;
    public K3RoomProbe(IEventBus bus,ModContainer ignored){NeoForge.EVENT_BUS.register(this);}
    @SubscribeEvent public void start(ServerStartedEvent e){
        var s=e.getServer();if(!s.isSingleplayer())return;server=s;player=null;rt=null;log=null;session=null;startupError=null;steps.clear();
        warmup=joinWait=index=age=0;deferredReads=0;post=0;done=configured=false;storageBatch=null;projectionBatch=null;resume=false;
        try{
            session=UUID.fromString(Files.readString(SESSION).trim()).toString();Files.writeString(CLAIM,session,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
            var path=s.getWorldPath(LevelResource.ROOT).toRealPath();var saves=Path.of("saves").toRealPath();log=new Evidence(path,session);
            if(!saves.equals(path.getParent()))throw new IllegalStateException("Use the disposable world in this isolated test client");
            resume=Files.isRegularFile(RESUME);
            if(resume){var authorization=Files.readAllLines(RESUME);if(authorization.size()!=2||!session.equals(authorization.getFirst())||!path.equals(Path.of(authorization.get(1)).toRealPath())||!Files.isRegularFile(path.resolve("simblocktower/foundation-v1.journal")))throw new IllegalStateException("Resume only the authorized completed stage-one save");}
            else if(Files.exists(path.resolve("simblocktower")))throw new IllegalStateException("Use a NEW disposable world in this isolated test client");
            if(!s.overworld().getChunkSource().getGenerator().getClass().getSimpleName().toLowerCase(Locale.ROOT).contains("flat"))throw new IllegalStateException("Create a Creative Superflat world (any name)");
            level=s.overworld();rt=new ServerFoundationRuntime(s,i->false,real->real);
            disableNaturalSpawning(s);
            log.write("START","fixture edits only; native storage method probe; productwrites=0; authority=NONE; G-U0=NOT_PASSED");
        }catch(Exception ex){startupError=ex.toString();ex.printStackTrace(System.err);}
    }
    @SubscribeEvent public void stop(ServerStoppingEvent e){if(server!=e.getServer())return;
        try{if(projectionBatch!=null)projectionBatch.close();if(storageBatch!=null)storageBatch.close();if(rt!=null){rt.stop();log.write("STOP","journal drained");}}
        catch(Exception ex){if(log!=null)log.write("STOP_FAILED",ex.toString());ex.printStackTrace(System.err);}
        finally{rt=null;server=null;}
    }
    @SubscribeEvent public void load(ChunkEvent.Load e){signal(e,true);}
    @SubscribeEvent public void unload(ChunkEvent.Unload e){signal(e,false);}
    private void signal(ChunkEvent e,boolean load){var r=rt;if(r!=null&&e.getLevel() instanceof ServerLevel l){var p=e.getChunk().getPos();r.port.signal(l,p.x(),p.z(),load);}}
    @SubscribeEvent public void tick(ServerTickEvent.Post e){if(server!=e.getServer()||done)return;
        try{
            var ps=server.getPlayerList().getPlayers();if(ps.isEmpty()){if(++joinWait>2400)finish("INCOMPLETE_TIMEOUT","no player joined");return;}
            if(player==null)player=ps.getFirst();if(startupError!=null){finish("FAIL_START",startupError);return;}
            require(ps.size()==1&&player==ps.getFirst()&&player.isCreative()&&player.level()==level,"one unchanged Creative overworld player required");
            require(rt!=null,"runtime missing");post=rt.posts();rt.post();require(rt.port.writes()==0,"unexpected product write count");
            if(!configured){if(warmup==0)say("Testet startar om 10 sekunder. Inget manuellt agerande kravs.");
                if(++warmup==200){say("Flyttar till testomradet.");move((resume?REMOTE:X)-5,(int)Math.floor(player.getY()),Z+32);}
                if(warmup<240||!rawPresent(resume?REMOTE:X,Z)){if(warmup>2600)finish("INCOMPLETE_TIMEOUT","initial chunks unavailable");return;}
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
        int y=resume?rt.root.builds.section(new UUID(0x5342544b33L,104)).orElseThrow().specs().stream().mapToInt(s->s.cell().y()).min().orElseThrow():level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,X,Z)+3;
        var a=new K3OfficeFixture(rt,level,X,y,Z,100,K3FinalRoomBatch.INTERVAL);
        var b=new K3OfficeFixture(rt,level,X+64,y,Z,200,K3FinalRoomBatch.INTERVAL);
        storageBatch=new K3StoredRoomBatch(rt,level,a,REMOTE,this::move,log::write);
        projectionBatch=new K3StoredProjectionBatch(rt,level,b,a,REMOTE,this::move,log::write);
        if(resume){storageBatch.enqueueRestartRead(this,2);projectionBatch.enqueueRestartRead(this);storageBatch.enqueueRestartVisit(this);projectionBatch.enqueueRestartVisit(this);}
        else{storageBatch.enqueue(this,false);projectionBatch.enqueueReference(this,level);}
        action("finish native storage scope",()->finish(resume?"PASS_K3_STORAGE_PROJECTION_RESTART_SCOPED":"PASS_K3_STORAGE_PROJECTION_REFERENCE_SCOPED","native storage and projected structural inspection; no operational authority or new economic proof"));
    }
    private void disableNaturalSpawning(MinecraftServer s){
        var rules=s.getGameRules();var spawn=net.minecraft.world.level.gamerules.GameRules.SPAWN_MOBS;
        rules.set(spawn,false,s);require(!rules.get(spawn),"could not disable natural mob spawning");log.write("TEST_RULE","spawn_mobs=false in new disposable world only; no entity removals");
    }
    private void finish(String status,String detail){if(done)return;done=true;
        try{if(log!=null)log.write("COMPLETE",status+"; "+detail+"; G-U0=NOT_PASSED; physical NPC/key/work, full offline commission and positive cross-session authority=NOT_RUN");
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
