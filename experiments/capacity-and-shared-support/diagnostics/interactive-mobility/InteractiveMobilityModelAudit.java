package com.simblocktower.transportprobe;

import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Node;
import com.simblocktower.neoforge.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import static com.simblocktower.transportprobe.TransportIntegrationAudit.*;
import static com.simblocktower.transportprobe.CapacityCompositionAudit.*;

/** Actual interactive fixture, real owner/driver/journal and codec callbacks,
 * retained API-double physics only. Free player steps stand in for manual input;
 * neither test nor fixture relocates a player during a ticket or spoofs an ACK. */
public final class InteractiveMobilityModelAudit {
    static void tick(MinecraftServer s,TransportProbe probe,ServerPlayer p,ClientLink link,AtomicLong clock)throws Exception{
        var rt=(ServerFoundationRuntime)field(probe,"rt");
        ProfileMovementModel.move(s,rt,clock,probe,p,link);
        probe.tick(new ServerTickEvent.Post(){public MinecraftServer getServer(){return s;}});
        Thread.sleep(1);
    }
    static void freeStep(MinecraftServer s,TransportProbe probe,ServerPlayer p,ClientLink link,double x,double z)throws Exception{
        var rt=(ServerFoundationRuntime)field(probe,"rt");require(!p.isNoGravity()&&!link.client.isNoGravity(),"free input during custody");if(!rt.lane.metrics().inFlight())require(rt.root.lifts.ticket(p.getUUID()).isEmpty(),"free input with ticket");
        var bb=p.getBoundingBox();double dx=x-(bb.minX+bb.maxX)/2,dz=z-(bb.minZ+bb.maxZ)/2;
        require(Math.abs(dx)+Math.abs(dz)<=.301&&Math.abs(dx*dz)<1e-8,"not local axis-aligned player input");
        var swept=new net.minecraft.world.phys.AABB(Math.min(bb.minX,bb.minX+dx),bb.minY,Math.min(bb.minZ,bb.minZ+dz),Math.max(bb.maxX,bb.maxX+dx),bb.maxY,Math.max(bb.maxZ,bb.maxZ+dz));
        require(s.level.noCollision(p,swept),"manual model path blocked");p.move(net.minecraft.world.entity.MoverType.SELF,new net.minecraft.world.phys.Vec3(dx,0,dz));p.ground=true;
        // Independent local body follows only the deliberately simulated normal input.
        link.client.box=p.getBoundingBox();link.client.ground=true;
    }
    static void walk(MinecraftServer s,TransportProbe probe,ServerPlayer p,ClientLink link,AtomicLong clock,CellKey k)throws Exception{
        var session=field(probe,"capacity");if(field(session,"playtestCall")!=null||field(session,"activeRide")!=null)return;require(Math.abs(p.getY()-k.y())<.05,"manual input floor mismatch");
        for(int i=0;i<200;i++){
            var bb=p.getBoundingBox();double x=(bb.minX+bb.maxX)/2,z=(bb.minZ+bb.maxZ)/2,dx=k.x()+.5-x,dz=k.z()+.5-z;
            if(Math.abs(dx)+Math.abs(dz)<.001)return;
            if(Math.abs(dx)>.001)freeStep(s,probe,p,link,x+Math.copySign(Math.min(Math.abs(dx),.28),dx),z);
            else freeStep(s,probe,p,link,x,z+Math.copySign(Math.min(Math.abs(dz),.28),dz));
            // Stop input as soon as a call is submitted; the ordinary carrier owns motion.
            tick(s,probe,p,link,clock);var cap=field(probe,"capacity");if(field(cap,"playtestCall")!=null||field(cap,"activeRide")!=null)return;
        }
        throw new AssertionError("manual walk bound");
    }
    static void toPad(MinecraftServer s,TransportProbe probe,ServerPlayer p,ClientLink link,AtomicLong clock,CellKey target)throws Exception{
        var bb=p.getBoundingBox();int x=(int)Math.floor((bb.minX+bb.maxX)/2);int y=(int)Math.floor(bb.minY);
        // Use the unreserved through row, not NPC queue/parking cells.
        walk(s,probe,p,link,clock,cell(x,y,1040));walk(s,probe,p,link,clock,cell(target.x(),y,1040));walk(s,probe,p,link,clock,target);
    }
    public static void main(String[] args)throws Exception{
        var s=new MinecraftServer();s.level.modelDoorCollision=true;s.path=Files.createDirectories(Path.of("saves/world")).toRealPath();
        var p=new ServerPlayer(s.level);s.getPlayerList().players.add(p);s.level.bodies.add(p);
        var clock=new AtomicLong();var link=new ClientLink();String token=UUID.randomUUID().toString();
        Files.writeString(Path.of("k3-session.token"),token+"\n");Files.createDirectories(Path.of("sbt-activation-control"));Files.writeString(Path.of("sbt-activation-control/request"),token+"\n1\n-\n");
        var probe=new TransportProbe(TransportClientBootstrapAudit.bus(link.event),null);
        probe.start(new ServerStartedEvent(){public MinecraftServer getServer(){return s;}});require(field(probe,"startupError")==null,"probe start "+field(probe,"startupError"));field(probe,"player",p);
        var rt=(ServerFoundationRuntime)field(probe,"rt");var configure=probe.getClass().getDeclaredMethod("configure");configure.setAccessible(true);configure.invoke(probe);field(probe,"configured",true);
        var cells=(Map<CellKey,String>)field(probe,"expected");int deck=s.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,1032,1025)-1;
        for(var k:cells.keySet())if(k.y()==deck){s.level.blocks.put(new BlockPos(k.x(),deck,k.z()),Blocks.GRASS_BLOCK.defaultBlockState());s.level.blocks.put(new BlockPos(k.x(),deck-1,k.z()),Blocks.DIRT.defaultBlockState());}
        var cap=field(probe,"capacity");int last=-1;
        boolean held=args.length>0&&args[0].equals("held");
        try{
            if(held){
                for(int i=0;!(boolean)field(probe,"done");i++){tick(s,probe,p,link,clock);int n=(int)field(probe,"index");if(n!=last){if(n==2)link.initialTeleport(p);last=n;}require(i<8000,"held arm bound");}
                String terminal=Files.readAllLines(Path.of("k3-auto-exit.ready")).get(1);require(terminal.equals("PASS_M12_SHARED_CAPACITY_SCOPED"),"held arm failed: "+terminal);
                require(((Map<?,?>)field(cap,"exits")).size()==21&&link.releases==1&&link.waiting.isEmpty(),"held observations missing");
                System.out.println("ACTUAL_HELD_PROFILE_MODEL_PASS exits=21 releases=1 native=NOT_RUN");return;
            }
            for(int i=0;!(boolean)field(cap,"playtestStarted");i++){
                tick(s,probe,p,link,clock);int n=(int)field(probe,"index");if(n!=last){
                    if(n==2)link.initialTeleport(p);last=n;
                }
                require(!(boolean)field(probe,"done")&&i<8000,"setup stopped or timed out; index="+n);
            }
            var a=(Node)field(probe,"a");var b=(Node)field(probe,"b");
            boolean partial=args.length>0&&args[0].equals("partial");
            if(!partial){
                // A user calls at each floor; the model waits on real client release and
                // observes the exact durable ticket and whole-body physical landing.
                for(int j=0;j<3;j++){
                    Node from=j%2==0?a:b;toPad(s,probe,p,link,clock,from.anchor());
                    for(int i=0;(int)field(cap,"rideCount")<=j;i++){
                        tick(s,probe,p,link,clock);require(!(boolean)field(probe,"done")&&i<6000,"ride stalled "+j);
                    }
                    for(int i=0;i<10;i++)tick(s,probe,p,link,clock);
                    require(!p.isNoGravity()&&!link.client.isNoGravity(),"no real release");
                    System.out.println("INTERACTIVE_RIDE_MODEL_PASS direction="+(j%2==0?"UP":"DOWN")+" orderCount="+field(cap,"rideCount"));
                }
                // Give the original NPCs their one bounded return without more user commands.
                for(int i=0;i<4000;i++){
                    if(!rt.lane.metrics().inFlight()&&((Set<?>)field(cap,"shuttleStarted")).size()==6&&((List<UUID>)field(cap,"npcIds")).stream().allMatch(id->rt.root.trips.trip(id).isEmpty()&&rt.root.lifts.ticket(id).isEmpty()&&rt.root.people.require(id).anchor().equals(a.id())))break;
                    tick(s,probe,p,link,clock);require(i<3999&&!(boolean)field(probe,"done"),"NPC return did not settle");
                }
                require(((Map<?,?>)field(cap,"bodies")).size()==6&&s.level.bodyAdds==6,"original NPCs replaced");
            }
            Node finish=partial?a:b;var marker=cell(1060,finish.anchor().y(),1043);toPad(s,probe,p,link,clock,marker);
            for(int i=0;!(boolean)field(probe,"done");i++){tick(s,probe,p,link,clock);require(i<2000,"finish pad timeout");}
            String result=Files.readAllLines(Path.of("k3-auto-exit.ready")).get(1);require(result.equals(partial?"PLAYTEST_PARTIAL_COLLECTED":"PLAYTEST_ROUND_TRIP_COLLECTED"),"wrong finish "+result);
            require(link.releases==(partial?0:3),"client release count");
            System.out.println("INTERACTIVE_PROFILE_MODEL_PASS result="+result+" playerReleases="+link.releases+" npcBodies="+s.level.bodyAdds+" native=NOT_RUN");
        }finally{probe.stop(new ServerStoppingEvent(){public MinecraftServer getServer(){return s;}});}
    }
}
