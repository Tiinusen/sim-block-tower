package com.simblocktower.activationtest;

import com.simblocktower.neoforge.ServerFoundationRuntime;
import net.minecraft.server.MinecraftServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.io.BufferedWriter;
import java.nio.file.*;
import java.util.*;

/** Test stimulus/observer only. Never opens a product runtime or drives Fleet directly.
 * Only declared player staging BEFORE each call, none during a journey. */
@Mod("sbtactivationtest")
public final class ActivationTest {
    private ActivationSignals.Request request;
    private MinecraftServer server;
    private PositiveFixture fixture;
    private BufferedWriter samples;
    private long started;
    private int posts,callStage,stable,callReadyPost,selectionPost,ackPost;
    private boolean finished,commissionIssued,restartObserved;
    public ActivationTest(IEventBus ignored){NeoForge.EVENT_BUS.register(this);}
    private static void require(boolean value,String reason){PositiveFixture.require(value,reason);}
    private String signal(String name)throws Exception{return ActivationSignals.read(name,request.token());}
    private void publish(String name,String value)throws Exception{ActivationSignals.publish(name,request.token(),value);}
    private String world(MinecraftServer s)throws Exception{
        require(s.isSingleplayer(),"singleplayer required");var path=s.getWorldPath(LevelResource.ROOT).toRealPath();
        require(path.getParent().equals(Path.of("saves").toRealPath())&&path.getFileName().toString().equals(ActivationSignals.GATE_WORLD),"wrong disposable save");
        require(request.phase()==1||request.expectedWorld().equals(path.getFileName().toString()),"restart world mismatch");
        require(s.overworld().getChunkSource().getGenerator().getClass().getSimpleName().toLowerCase(Locale.ROOT).contains("flat"),"flat seed required");return path.getFileName().toString();
    }
    @SubscribeEvent public void starting(ServerStartingEvent event){
        try{request=ActivationSignals.request();ActivationSignals.positiveProfile(request);world(event.getServer());
            if(request.phase()>1){fixture=PositiveFixture.read();if(request.phase()==2){PositiveFixture.install(event.getServer().overworld());publish("seed-installed","TEST_ONLY_EXACT_1159_CELLS");}}
        }catch(Exception e){fail(e);throw new IllegalStateException("positive fixture startup refused",e);}
    }
    @SubscribeEvent public void started(ServerStartedEvent event){
        if(finished)return;
        try{server=event.getServer();started=System.nanoTime();require(request!=null,"starting phase missing");publish("world-claimed",world(server));
            if(request.phase()>1)samples=Files.newBufferedWriter(ActivationSignals.CONTROL.resolve("server-poses.tsv"),StandardOpenOption.CREATE_NEW);
        }catch(Exception e){fail(e);}
    }
    private Villager npc(){
        var marker=fixture.save+":"+PositiveFixture.NPC+":1";
        var bodies=server.overworld().getEntitiesOfClass(Villager.class,new AABB(38,62,-2,56,82,21),v->v.getPersistentData().getString("simblocktower:body_binding").filter(marker::equals).isPresent());
        require(bodies.size()<=1,"duplicate exact NPC body");return bodies.isEmpty()?null:bodies.getFirst();
    }
    private static boolean near(Entity v,double x,double y,double z){return Math.abs(v.getX()-x)<.07&&Math.abs(v.getY()-y)<.03&&Math.abs(v.getZ()-z)<.07;}
    private static boolean grounded(Entity v){return v!=null&&v.onGround()&&!v.isNoGravity()&&v.isAlive();}
    private static boolean corridor(Entity v){return grounded(v)&&Math.floor(v.getX())==43&&Math.floor(v.getZ())==15&&Math.abs(v.getY()-75)<=.05;}
    private static boolean egress(Entity v,int y){return grounded(v)&&Math.abs(v.getY()-y)<.03&&v.getX()>=40&&v.getX()<47&&v.getZ()>=16&&v.getZ()<19;}
    private void sample(String role,Entity v)throws Exception{
        if(v==null)return;samples.write(posts+"\t"+role+"\t"+v.getUUID()+"\t"+v.getX()+"\t"+v.getY()+"\t"+v.getZ()+"\t"+v.onGround()+"\t"+v.isNoGravity()+"\n");
    }
    private void commission(ServerPlayer player)throws Exception{
        require(near(player,50.5,65,1.5)&&grounded(player),"administrator staging not grounded");
        var source=player.createCommandSourceStack();var dispatcher=server.getCommands().getDispatcher();
        require(dispatcher.execute("sbt commission "+PositiveFixture.ARGS,source)==1,"ordinary commissioning refused");
        commissionIssued=true;publish("commission-issued","ORDINARY_ADMIN_COMMAND_ACCEPTED");
    }
    private void positive(ServerPlayer p,Villager n)throws Exception{
        if(posts==1){require(!p.getAbilities().flying&&!p.isNoGravity(),"player must use ordinary gravity");p.sendSystemMessage(Component.literal("Automated SBT test – no keyboard or mouse input needed."));p.teleportTo(50.5,65,1.5);publish("admin-staged","TEST_ONLY_BEFORE_COMMISSION");}
        if(posts>=60&&!commissionIssued&&near(p,50.5,65,1.5)&&grounded(p))commission(p);
        // Returned native poses showed the NPC crossing back through the call-anchor
        // after leaving its queue slot. Stage only AFTER the actual NPC has cleared
        // that crossing and entered the separate door approach. No body/ticket action.
        if(commissionIssued&&callStage==0&&n!=null&&grounded(n)&&Math.abs(n.getY()-65)<.03&&n.getX()>=41&&n.getX()<42.4&&n.getZ()>=14&&n.getZ()<16){
            p.teleportTo(43.5,65,13.5);callStage=1;publish("player-staged","TEST_ONLY_BEFORE_CALL");
        }
        journey(p,n,65,75,"UPPER_EGRESS_GROUNDED");
    }
    private void journey(ServerPlayer p,Villager n,int sourceY,int destinationY,String clientArrival)throws Exception{
        if(callStage==1&&near(p,43.5,sourceY,13.5)&&grounded(p)){publish("call-ready","SOURCE_ANCHOR_GROUNDED");callStage=2;callReadyPost=posts;}
        if(callStage==2&&selectionPost==0&&signal("menu-selection")==null)require(posts-callReadyPost<300,"automatic call did not reach menu selection; do not intervene");
        if(callStage==2&&signal("menu-selection")!=null){
            if(selectionPost==0)selectionPost=posts;
            if(signal("menu-ack")==null)require(posts-selectionPost<300,"no correlated durable call ACK; do not intervene");
            else {if(ackPost==0)ackPost=posts;require(posts-ackPost<1400,"acknowledged journey did not complete; do not intervene");}
        }
        if(callStage==2&&ackPost>0&&egress(p,destinationY)&&corridor(n)&&clientArrival.equals(signal("client-arrival"))){
            if(++stable>=120){publish("server-arrival",n.getUUID().toString());finish();}
        }else stable=0;
    }
    private void returnJourney(ServerPlayer p,Villager n)throws Exception{
        if(!restartObserved){
            // No block changes or player staging before actual persisted custody
            // and grounded readback have been observed for 100 server Posts.
            if(egress(p,75)&&corridor(n)&&signal("client-restart-arrival")!=null){
                if(++stable>=100){publish("restart-arrival",n.getUUID()+";"+posts);restartObserved=true;stable=0;}
            }else stable=0;
            require(restartObserved||posts<600,"persisted arrival not observed after restart; do not intervene");return;
        }
        if(callStage==0){
            require(egress(p,75)&&corridor(n),"persisted arrival changed before declared return stimulus");
            // This staging is after measured readback, before the next actual call.
            // It is not a native walking claim and cannot move an active rider.
            p.teleportTo(43.5,75,13.5);callStage=1;publish("player-staged","TEST_ONLY_AFTER_REJOIN_BEFORE_CALL;"+posts);return;
        }
        journey(p,n,75,65,"LOWER_EGRESS_GROUNDED");
    }
    @SubscribeEvent public void tick(ServerTickEvent.Post event){
        if(finished||server==null||server!=event.getServer())return;
        try{
            require(System.nanoTime()-started<360_000_000_000L,"positive server deadline");var players=server.getPlayerList().getPlayers();
            if(players.isEmpty()){require(posts==0,"player left test");return;}
            require(players.size()==1,"one local player required");var p=players.getFirst();require(p.isCreative()&&p.level()==server.overworld()&&p.isAlive(),"player mode or dimension");++posts;
            if(request.phase()==1){if(posts==200){require(!p.isNoGravity(),"unexpected seeded gravity");publish("seed-player",p.getUUID()+";"+ServerFoundationRuntime.ordinaryDayTime(server.overworld()));finish();}return;}
            require(posts<=6000&&p.getUUID().equals(fixture.player),"positive player identity or tick budget");var n=npc();sample("player",p);sample("npc",n);if(posts%20==0)samples.flush();
            if(request.phase()==2){positive(p,n);return;}
            returnJourney(p,n);
        }catch(Exception e){fail(e);}
    }
    private void finish()throws Exception{if(samples!=null)samples.flush();publish("terminal","READY_TO_STOP");finished=true;}
    private void fail(Exception e){finished=true;e.printStackTrace(System.err);try{if(samples!=null)samples.flush();if(request!=null)publish("terminal","FAIL");}catch(Exception extra){extra.printStackTrace(System.err);}}
    @SubscribeEvent public void stop(ServerStoppingEvent event){if(samples!=null)try{samples.close();}catch(Exception e){e.printStackTrace(System.err);}}
}
