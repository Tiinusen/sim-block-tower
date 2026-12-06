package com.simblocktower.transportprobe;

import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.business.CashTypes;
import com.simblocktower.foundation.business.RoomVolumeReadback;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.CabinGeometry.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.Layout;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.journal.AsyncCommandLane;
import com.simblocktower.neoforge.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;
import java.util.concurrent.atomic.AtomicLong;
import static com.simblocktower.transportprobe.TransportIntegrationAudit.field;
import static com.simblocktower.transportprobe.TransportIntegrationAudit.require;
import static com.simblocktower.transportprobe.CapacityCompositionAudit.tickCapacity;

/** Real FileJournal stop/open and actual native-adapter code against unchanged
 * ZK API doubles. The model retains the same world/body objects and SavedData
 * instance: NOT proof of vanilla chunk serialization, real client restart, or
 * native lifecycle equivalence. No product body, ticket, ACK or pose invented. */
public final class LoadedBoardRecoveryAudit {
    static final UUID CAR=new UUID(0x5342544d3132L,5);
    static final LiftFleet.AccessPolicy POLICY=new LiftFleet.AccessPolicy(){
        public boolean allowed(Person p,Service s){return true;}
        public boolean allowedPlayer(UUID p,Service s){return true;}
    };
    static int checks;
    static void need(boolean b,String why){checks++;require(b,why);}
    static Car car(ServerFoundationRuntime rt){return rt.root.lifts.car(CAR).orElseThrow();}
    static List<Ticket> manifest(ServerFoundationRuntime rt){return rt.root.lifts.manifest(CAR);}
    static boolean sameBox(net.minecraft.world.phys.AABB a,net.minecraft.world.phys.AABB b){
        return a.minX==b.minX&&a.minY==b.minY&&a.minZ==b.minZ&&a.maxX==b.maxX&&a.maxY==b.maxY&&a.maxZ==b.maxZ;
    }
    static LiftFleet.Result reconcile(ServerFoundationRuntime rt,LiftStepper.Ports ports)throws Exception{
        long seq=rt.root.sequence();
        var request=rt.lane.submit(()->rt.root.liftStepper.planCar(CAR,ports)).orElseThrow();
        rt.lane.pump();
        need(request.state()==AsyncCommandLane.State.SUCCEEDED,"recovery planning state: "+request.reason());
        need(rt.lane.idle()&&rt.root.sequence()==seq,"rejoin preparation must not append a transaction");
        return request.value();
    }
    static void denied(String label,ServerFoundationRuntime rt,LiftStepper.Ports ports,List<Ticket> original,
                        Map<UUID,Body> bindings,long writes)throws Exception{
        var result=reconcile(rt,ports);
        need(result.outcome()!=LiftFleet.Outcome.PROGRESSED&&!rt.root.lifts.reconciledCar(CAR),"invalid rejoin accepted: "+label+" "+result);
        need(manifest(rt).equals(original)&&rt.port.writes()==writes,"negative proof changed custody or world");
        for(var e:bindings.entrySet()){
            var b=e.getValue();need(rt.root.people.require(e.getKey()).body().equals(b),"body generation changed");
            need(!rt.root.people.authorizes(e.getKey(),b.entity(),b.generation()),"partial body authority on invalid scope: "+label);
        }
        System.out.println("RECOVERY_NEGATIVE_PASS "+label+" "+result);
    }
    static void pausedTick(MinecraftServer s,ServerFoundationRuntime rt,NativeStationPresence presence,
                           AtomicLong clock,ServerPlayer player,CapacityCompositionAudit.ClientLink link)throws Exception{
        // Real existing Pre fence runs, no simulated walking while unarmed.
        for(var e:List.copyOf(s.level.bodies))if(e instanceof Villager v){
            var before=v.getBoundingBox();presence.movementTick(new EntityTickEvent.Pre(v));
            need(sameBox(before,v.getBoundingBox())&&v.isNoAi(),"unarmed physical body moved");
        }
        link.deliver(player);player.ground=!player.isNoGravity();
        s.level.modelTime=clock.incrementAndGet();rt.post();Thread.sleep(1);
    }
    public static void main(String[] args)throws Exception{
        var s=new MinecraftServer();s.level.modelDoorCollision=true;s.path=Files.createTempDirectory("sbt-board-rejoin-model-");
        var link=new CapacityCompositionAudit.ClientLink();
        var probe=new TransportProbe(TransportClientBootstrapAudit.bus(link.event),null);
        var clock=new AtomicLong();
        ServerFoundationRuntime rt=ServerFoundationRuntime.openBound(s,probe::permitsTransportMutation,real->real);
        NativeLiftAccess lift=null;boolean stopped=false;
        var player=new ServerPlayer(s.level);s.getPlayerList().players.add(player);s.level.bodies.add(player);
        field(probe,"rt",rt);field(probe,"server",s);field(probe,"level",s.level);field(probe,"player",player);
        field(probe,"trace",s.path.resolve("trace.tsv"));field(probe,"session",UUID.randomUUID().toString());
        try{
            var configure=probe.getClass().getDeclaredMethod("configure");configure.setAccessible(true);configure.invoke(probe);
            var cells=(Map<CellKey,String>)field(probe,"expected");
            int deck=s.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,1032,1025)-1;
            for(var k:cells.keySet())if(k.y()==deck){
                s.level.blocks.put(new BlockPos(k.x(),deck,k.z()),Blocks.GRASS_BLOCK.defaultBlockState());
                s.level.blocks.put(new BlockPos(k.x(),deck-1,k.z()),Blocks.DIRT.defaultBlockState());
            }
            int steps=0;
            for(var item:(List<?>)field(probe,"steps")){
                var label=item.getClass().getDeclaredMethod("label");label.setAccessible(true);
                var task=item.getClass().getDeclaredMethod("run");task.setAccessible(true);
                var name=(String)label.invoke(item);var fn=(BooleanSupplier)task.invoke(item);
                int ticks=0;
                for(;;){
                    tickCapacity(s,rt,clock,probe,player,link);field(probe,"age",++ticks);
                    if(!rt.lane.metrics().inFlight()&&fn.getAsBoolean())break;
                    need(ticks<8000,"setup timed out: "+name);
                }
                if(name.equals("paint initial capacity fixture only"))link.initialTeleport(player);
                steps++;
                if(name.equals("start ordinary dispatch with full demand"))break;
            }
            lift=(NativeLiftAccess)field(probe,"lift");
            // Stop after a real leading player boards, but before all original
            // offered bodies are deep. Normal lane receipts, no injected car state.
            for(int i=0;;i++){
                tickCapacity(s,rt,clock,probe,player,link);
                if(!rt.lane.metrics().inFlight()&&car(rt).phase()==Phase.BOARD&&
                    manifest(rt).stream().anyMatch(t->t.player()&&t.state()==TicketState.RIDING)&&
                    manifest(rt).stream().anyMatch(t->!t.player()&&t.state()==TicketState.OFFERED))break;
                need(i<4000,"no mixed BOARD checkpoint");
            }
            var oldCar=car(rt);var oldAction=rt.root.lifts.action(CAR).orElseThrow();
            var original=List.copyOf(manifest(rt));
            var bindings=new LinkedHashMap<UUID,Body>();
            for(var t:original)if(!t.player())bindings.put(t.person(),rt.root.people.require(t.person()).body());
            need(original.size()==21&&bindings.size()==20,"original full offer scope");
            var overflow=rt.root.lifts.ticket(new UUID(0x5342544d3132L,120)).orElseThrow();
            need(overflow.state()==TicketState.WAITING&&overflow.order()==22,"original overflow");
            int bodyAdds=s.level.bodyAdds;
            var oldPresence=(NativeStationPresence)field(rt,"stationPresence");
            var stationProfiles=(Map<?,RoomVolumeReadback>)field(oldPresence,"stations");
            var profiles=stationProfiles.values().stream().map(RoomVolumeReadback::profile).distinct().toList();
            var cap=field(probe,"capacity");
            var lower=(NativeLiftAccess.StationAccess)field(cap,"lower");
            var upper=(NativeLiftAccess.StationAccess)field(cap,"upper");
            var service=(Service)field(probe,"service");var layout=(Layout)field(probe,"layout");var palette=(Palette)field(probe,"palette");
            var savedPlayer=original.stream().filter(Ticket::player).findFirst().orElseThrow();
            var oldCarrier=(NativePlayerCarrier)field(probe,"carrier");
            var oldSessionMethod=NativePlayerCarrier.class.getDeclaredMethod("sessionId",Ticket.class);
            oldSessionMethod.setAccessible(true);var oldSession=oldSessionMethod.invoke(oldCarrier,savedPlayer);
            need(oldSession!=null,"old client session was established");
            long oldSequence=rt.root.sequence();
            var positions=new LinkedHashMap<UUID,net.minecraft.world.phys.AABB>();
            for(var b:bindings.values())positions.put(b.entity(),s.level.getEntity(b.entity()).getBoundingBox());
            positions.put(player.getUUID(),player.getBoundingBox());
            System.out.println("RECOVERY_CHECKPOINT seq="+oldSequence+" car="+oldCar+" offered="+original.stream().filter(t->t.state()==TicketState.OFFERED).count()+" riding="+original.stream().filter(t->t.state()==TicketState.RIDING).count()+" setupSteps="+steps);
            lift.close();lift=null;rt.stop();stopped=true;
            link.deliver(player);player.ground=!player.isNoGravity();
            need(!player.isNoGravity(),"old server session released gravity");
            // Reopen the actual same journal and model SavedData on a NEW runtime.
            rt=ServerFoundationRuntime.openBound(s,probe::permitsTransportMutation,real->real);stopped=false;
            field(probe,"rt",rt);
            need(car(rt).equals(oldCar)&&manifest(rt).equals(original)&&rt.root.lifts.ticket(overflow.person()).orElseThrow().equals(overflow),"same durable replay state");
            need(rt.root.sequence()==oldSequence+3,"normal seal/open and job boot boundaries");
            need(!rt.root.lifts.reconciledCar(CAR)&&!rt.root.lifts.action(CAR).orElseThrow().session().equals(oldAction.session()),"new unarmed car session");
            for(var e:bindings.entrySet()){var b=e.getValue();need(rt.root.people.require(e.getKey()).body().equals(b)&&!rt.root.people.authorizes(e.getKey(),b.entity(),b.generation()),"old authority survived replay");}
            var presence=rt.installStationPresence(profiles);var movement=rt.installMovement();
            var carrier=rt.installPlayerCarrier((NativePlayerCarrier.Wire)field(probe,"wire"));field(probe,"carrier",carrier);field(probe,"motion",movement);
            // Real client lifecycle resets retired-ticket protection only when
            // the LocalPlayer changes. Model reconnect with a new LocalPlayer
            // at the retained server pose (vanilla login placement is not tested).
            link=new CapacityCompositionAudit.ClientLink();
            link.initialTeleport(player);
            PlayerCarrierNetwork.register(TransportClientBootstrapAudit.bus(link.event),()->carrier);

            lift=rt.openLiftAccess(service.id(),palette,List.of(lower,upper));field(probe,"lift",lift);
            var ports=lift.ports(POLICY);field(cap,"ports",ports);
            // Watch requalification through existing port Posts. No driver or
            // body spawn setup is replayed; no logical or physical fixture writes.
            for(int i=0;i<4;i++)rt.port.post();
            long writes=rt.port.writes();
            var npc=(Villager)s.level.getEntity(bindings.values().iterator().next().entity());
            var marker=npc.getPersistentData().getString(NativeStationPresence.BINDING_KEY).orElseThrow();
            s.level.bodies.remove(npc);
            denied("missing original entity",rt,ports,original,bindings,writes);
            s.level.bodies.add(npc);
            npc.getPersistentData().putString(NativeStationPresence.BINDING_KEY,marker.substring(0,marker.lastIndexOf(':')+1)+"999");
            denied("wrong generation marker",rt,ports,original,bindings,writes);
            npc.getPersistentData().putString(NativeStationPresence.BINDING_KEY,marker);
            var leaf=StationDoor.shape(service,layout,oldCar.station(),true).leaves().keySet().iterator().next();
            var lp=new BlockPos(leaf.x(),leaf.y(),leaf.z());var before=s.level.blocks.get(lp);
            s.level.blocks.put(lp,Blocks.AIR.defaultBlockState());
            denied("door readback mismatch",rt,ports,original,bindings,writes);
            s.level.blocks.put(lp,before);
            var deep=CabinGeometry.dockFeet(service,layout,oldCar.station(),true).getFirst();
            var foreign=new Villager(EntityTypes.VILLAGER,s.level);foreign.setPos(deep.x()+.5,deep.y(),deep.z()+.5);
            s.level.bodies.add(foreign);
            denied("foreign cabin body",rt,ports,original,bindings,writes);
            s.level.bodies.remove(foreign);
            var distant=lower.egress().getFirst();foreign.setPos(distant.x()+.5,distant.y(),distant.z()+.5);
            foreign.getPersistentData().putString(NativeStationPresence.BINDING_KEY,marker);
            s.level.bodies.add(foreign);
            denied("duplicate binding in loaded station",rt,ports,original,bindings,writes);
            s.level.bodies.remove(foreign);
            long chunk=ServerLevel.key(leaf.x()>>4,leaf.z()>>4);s.level.entitiesMissing.add(chunk);
            denied("unloaded entities",rt,ports,original,bindings,writes);
            s.level.entitiesMissing.remove(chunk);
            for(int i=0;i<4;i++)rt.port.post();
            var stale=lift;var staleRequest=rt.lane.submit(()->stale.planRejoin(oldAction).orElseThrow()).orElseThrow();rt.lane.pump();
            need(staleRequest.state()==AsyncCommandLane.State.SUCCEEDED&&staleRequest.value().outcome()!=LiftFleet.Outcome.PROGRESSED&&!rt.root.lifts.reconciledCar(CAR),"stale previous-session action accepted");
            var confirmation=reconcile(rt,ports);
            need(confirmation.reason().equals("BOARD_ORIGINAL_BODIES_REOBSERVED"),"valid original body proof: "+confirmation);
            for(var e:bindings.entrySet()){var b=e.getValue();need(rt.root.people.authorizes(e.getKey(),b.entity(),b.generation()),"missing fresh body confirmation");}
            need(!rt.root.lifts.reconciledCar(CAR)&&manifest(rt).equals(original),"body confirmation armed car or changed custody");
            var noAck=reconcile(rt,ports);
            need(noAck.outcome()!=LiftFleet.Outcome.PROGRESSED&&!rt.root.lifts.reconciledCar(CAR),"car armed without fresh client ACK");
            System.out.println("RECOVERY_NEGATIVE_PASS missing new client ACK "+noAck);
            // Exact lifecycle invalidation, no stale authorization reuse.
            var p=bindings.keySet().iterator().next();var bound=bindings.get(p);
            rt.root.people.invalidateEntityObservation(bound.entity());
            need(!rt.root.people.authorizes(p,bound.entity(),bound.generation()),"lifecycle invalidation did not revoke");
            need(reconcile(rt,ports).reason().equals("BOARD_ORIGINAL_BODIES_REOBSERVED"),"fresh confirmation after observation invalidation");
            need(!rt.root.lifts.reconciledCar(CAR),"reconfirmation armed car without ACK");
            // Resume using actual runtime driver with the new motion hook; no
            // original setup or admission replay, and no fabricated player ACK.
            rt.root.driver(new SimulationDriver.Ports(s1->false,(o,p1,t)->CashTypes.RevenueProof.UNKNOWN,movement,(p1,t)->false,null,0,null,0,movement),
                Set.of(Mode.LIFT),64,null,0,null,null,ports);
            rt.enableDriverPosts(()->ServerFoundationRuntime.ordinaryDayTime(s.level),1000);
            for(int i=0;rt.lane.metrics().inFlight()||!rt.root.lifts.reconciledCar(CAR);i++){
                pausedTick(s,rt,presence,clock,player,link);
                need(i<1200,"new session rejoin did not finish");
                if(!rt.lane.metrics().inFlight())need(car(rt).equals(oldCar)&&manifest(rt).equals(original),"unarmed phase/custody changed");
            }
            need(rt.root.lifts.boardingExpired(car(rt)),"recovered BOARD gained fresh opportunity");
            var newSession=oldSessionMethod.invoke(carrier,savedPlayer);
            need(newSession!=null&&!newSession.equals(oldSession),"old client session reused");
            for(var e:positions.entrySet())need(sameBox(e.getValue(),s.level.getEntity(e.getKey()).getBoundingBox()),"rejoin moved original body");
            need(rt.port.writes()==writes,"rejoin performed a world mutation");
            System.out.println("RECOVERY_REJOIN_PASS newPost="+rt.posts()+" seq="+rt.root.sequence()+" expired=true oldSession="+oldSession+" newSession="+newSession);
            // Fresh BOARD can acknowledge genuinely deep bodies; all other
            // old offers must safely return before the ordinary close effect.
            int returned=0,retained=0;
            for(int i=0;;i++){
                tickCapacity(s,rt,clock,probe,player,link);
                if(!rt.lane.metrics().inFlight()){
                    var c=car(rt);
                    if(c.phase()==Phase.CLOSING||c.phase()==Phase.IDLE||c.phase()==Phase.MOVING){
                        need(manifest(rt).stream().noneMatch(t->t.state()==TicketState.OFFERED),"door close with unsettled offer");
                        
                        if(c.phase()==Phase.IDLE||c.phase()==Phase.MOVING)break;
                    }
                    need(c.phase()==Phase.BOARD||c.phase()==Phase.CLOSING,"unexpected phase before verified close "+c);
                }
                need(i<5000,"expired original offers did not settle");
            }
            // The driver may consume CLOSING and IDLE between observation
            // boundaries. Check the original durable door operation instead.
            var departure=car(rt);
            long closeRevision=departure.revision()-(departure.phase()==Phase.MOVING?2:1);
            var active=rt.root.lifts.action(CAR).orElseThrow();
            var closing=new Action(CAR,closeRevision,active.session(),active.observationEpoch(),Phase.CLOSING);
            var closure=rt.root.world.group(StationDoor.id(closing)).orElseThrow();
            need(closure.phase()==com.simblocktower.foundation.world.WorldMutationGateway.Phase.VERIFIED,"original close not verified");
            System.out.println("RECOVERY_CLOSE_PROOF revision="+closeRevision+" operation="+StationDoor.id(closing)+" phase="+closure.phase());
            for(var t:original){
                var after=rt.root.lifts.ticket(t.person()).orElseThrow();
                need(after.order()==t.order()&&after.person().equals(t.person())&&after.trip()==t.trip()&&after.leg()==t.leg()&&after.from().equals(t.from())&&after.to().equals(t.to())&&after.service().equals(t.service()),"original ticket identity changed");
                if(after.state()==TicketState.WAITING){need(t.state()==TicketState.OFFERED&&after.car()==null,"invalid returned ticket");returned++;}
                else {need(after.state()==TicketState.RIDING&&CAR.equals(after.car()),"unsettled/replaced original ticket");retained++;}
            }
            for(var e:bindings.entrySet()){var b=e.getValue();need(rt.root.people.require(e.getKey()).body().equals(b)&&s.level.getEntity(b.entity())!=null,"original body lost/replaced");}
            need(returned>0&&retained>0&&returned+retained==21,"not a discriminating mixed return/retain");
            need(rt.root.lifts.ticket(overflow.person()).orElseThrow().equals(overflow)&&s.level.bodyAdds==bodyAdds,"overflow or spawn count changed");
            var closed=StationDoor.shape(service,layout,oldCar.station(),false);
            for(var e:closed.leaves().entrySet())need(e.getValue().equals(rt.port.observe(e.getKey()).fingerprint()),"closed dock actual readback");
            System.out.println("LOADED_BOARD_REJOIN_MODEL_PASS checks="+checks+" returned="+returned+" retained="+retained+" originalBodies="+bindings.size()+" overflowOrder="+overflow.order()+" writesSinceRejoin="+(rt.port.writes()-writes)+" native=NOT_RUN");
        }finally{
            if(lift!=null)lift.close();
            if(!stopped)rt.stop();
            if(args.length>0){
                Files.copy(s.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]+".journal"),StandardCopyOption.REPLACE_EXISTING);
                Files.copy(s.path.resolve("trace.tsv"),Path.of(args[0]),StandardCopyOption.REPLACE_EXISTING);
            }
            try(var fs=Files.walk(s.path)){for(var f:fs.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}
        }
    }
}
