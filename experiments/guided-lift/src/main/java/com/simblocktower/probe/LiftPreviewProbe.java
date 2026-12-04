package com.simblocktower.probe;

import com.simblocktower.core.LiftKernel;
import com.simblocktower.core.ShaftPlan;
import com.simblocktower.core.ShaftAnchorPolicy;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.time.Instant;
import java.util.*;

/**
 * Clean-kernel projection PROTOTYPE, not the final elevator mod.
 * A3 code is not imported. Runtime is a normal server-tick event;
 * right-click is a native Minecraft button event. User controls the END.
 */
@Mod(LiftPreviewProbe.MOD_ID)
public final class LiftPreviewProbe {
    public static final String MOD_ID="sbtv7532probe";
    public static final String SUITE="SBT_D1_G2_PLAYER_SAFE_DEEP_BOARD_V75_3_2";
    private static final int SCRIPTED_NPC=72;
    private final String runId=UUID.randomUUID().toString();
    private final StringBuilder logBuffer=new StringBuilder();
    private LiftKernel kernel;
    private LiftWorldProjection projection;
    private final PlayerRideController playerControl=new PlayerRideController();
    private ServerPlayer local;
    private int readyTicks,sessionTicks;
    private int scripted,physicalErrors,passengerErrors,lastProgressTick;
    private long lastPhysicalProgress=-1;
    private boolean started,finishRequested,finished,reportedNpc;
    private boolean stationLayoutPass;
    private long nextPerson=1000;
    private final Random traffic=new Random(202611230070L);
    private final Set<Long> announcedAction=new HashSet<>();
    private final Set<Long> completedAction=new HashSet<>();
    private record PanelSelection(int floor,BlockPos position,int tick) {}
    private final Map<UUID,PanelSelection> openPanel=new HashMap<>();
    private int playerTripsCompleted;
    private long lastRecoveryReport;
    private long lastCarrierStepTrace;
    private int menuOpens;
    private int playerCancels;
    private long playerTripId=-1;
    private boolean hadPlayerRequest,playerArrived;

    public LiftPreviewProbe(IEventBus bus,ModContainer ignored){
        NeoForge.EVENT_BUS.register(this);
        // Original PoC 0.7.79 used the same registerPayloadHandlers bus
        // contract. No reflected imports / no fake teleport packets.
        bus.addListener((RegisterPayloadHandlersEvent event)->event.registrar("1")
            .playToServer(CancelLiftWaitPayload.TYPE,CancelLiftWaitPayload.CODEC,
                (payload,context)->{
                    if(context.player() instanceof ServerPlayer p)cancelWaiting(p,"RIGHT_CLICK_AIR");
                })
            .playToServer(PlayerMotionAckPayload.TYPE,PlayerMotionAckPayload.CODEC,
                (payload,context)->{
                    if(context.player() instanceof ServerPlayer p)playerControl.ack(p,payload);
                })
            .playToClient(PlayerMotionSyncPayload.TYPE,PlayerMotionSyncPayload.CODEC,
                (payload,context)->LiftClientControl.follow(payload))
            .playToClient(PlayerControlReleasePayload.TYPE,PlayerControlReleasePayload.CODEC,
                (payload,context)->LiftClientControl.release(payload)));
    }
    private void say(String message){if(local!=null)local.sendSystemMessage(Component.literal("SBT v75.3.2: "+message));}
    private static String escape(String s){return s.replace("\\","\\\\").replace("\"","\\\"").replace("\n"," ");}
    private void log(String event,String...props){
        StringBuilder b=new StringBuilder("{\"schema\":23,\"suite\":\"").append(SUITE).append("\",\"run_id\":\"").append(runId)
            .append("\",\"event\":\"").append(escape(event)).append("\",\"time\":\"").append(Instant.now()).append("\"");
        for(int i=0;i+1<props.length;i+=2)b.append(",\"").append(escape(props[i])).append("\":\"").append(escape(props[i+1])).append('"');
        logBuffer.append(b).append("}\n");
        if(logBuffer.length()>16_000||event.equals("suite_complete")||event.equals("result"))flush();
    }
    private void flush(){
        if(logBuffer.isEmpty())return;
        try{Path dir=Path.of("sbt-a3-evidence");Files.createDirectories(dir);
            Files.writeString(dir.resolve("events-"+runId+".jsonl"),logBuffer,StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,StandardOpenOption.APPEND);logBuffer.setLength(0);
        }catch(IOException e){say("EVIDENSFEL: "+e.getMessage());}
    }
    @SubscribeEvent public void commands(RegisterCommandsEvent e){
        CommandDispatcher<CommandSourceStack> dispatcher=e.getDispatcher();
        dispatcher.register(Commands.literal("sbt")
            .then(Commands.literal("status").executes(c->{status(c.getSource().getPlayerOrException());return 1;}))
            .then(Commands.literal("destinations")
                .then(Commands.argument("page",IntegerArgumentType.integer(0))
                    .executes(c->{ServerPlayer p=c.getSource().getPlayerOrException();
                        showSelectedPanel(p,IntegerArgumentType.getInteger(c,"page"));return 1;})))
            .then(Commands.literal("ride")
                .then(Commands.argument("floor",IntegerArgumentType.integer(0))
                    .executes(c->{ServerPlayer p=c.getSource().getPlayerOrException();
                        requestSelectedDestination(p,IntegerArgumentType.getInteger(c,"floor"));return 1;})))
            .then(Commands.literal("finish").executes(c->{finishRequested=true;say("Avslut begart.");return 1;})));
    }
    private void status(ServerPlayer player){
        if(kernel==null){player.sendSystemMessage(Component.literal("SBT v75.3.2: Vantar pa Creative Superflat."));return;}
        player.sendSystemMessage(Component.literal("SBT v75.3.2: "+kernel.completed()+"/"+scripted+
            " NPC, spelarresor="+playerTripsCompleted+", korgar="+kernel.cars()+
            ", WORLD="+projection.positionSummary()+", tick="+kernel.tickCount()+
            ", clientAck="+playerControl.acknowledged()+"/"+playerControl.sent()+
            ", clientMismatch="+playerControl.mismatches()));
    }
    private PanelSelection validPanel(ServerPlayer p){
        PanelSelection selected=openPanel.get(p.getUUID());
        if(selected==null||kernel==null||projection==null||
           sessionTicks-selected.tick()>600||p!=local||
           !projection.ownedStationButton(selected.position(),selected.floor())||
           !kernel.availableStop(selected.floor()) ||
           p.position().distanceToSqr(Vec3.atCenterOf(selected.position()))>64.0){
            say("Menyn har gatt ut. Klicka pa hissens anropsknapp igen.");
            openPanel.remove(p.getUUID());return null;
        }
        return selected;
    }
    private void showSelectedPanel(ServerPlayer p,int page){
        PanelSelection selected=validPanel(p);
        if(selected==null)return;
        LiftPanelDialog.show(p,kernel,selected.floor(),page);
        menuOpens++;
        log("player_lift_menu_open","uuid",p.getUUID().toString(),
            "station",Integer.toString(selected.floor()),"page",Integer.toString(page),
            "available_stops",Integer.toString(kernel.floors()-1),"xyz",xyz(p));
    }
    private void requestSelectedDestination(ServerPlayer p,int destination){
        PanelSelection selected=validPanel(p);
        if(selected==null)return;
        if(destination==selected.floor()||destination<0||destination>=kernel.floors()||
            !kernel.availableStop(destination)){
            say("Det malet ar inte tillgangligt.");return;
        }
        if(playerControl.active()){say("Du har redan en aktiv hissbiljett.");return;}
        long id=++nextPerson;
        kernel.call(id,selected.floor(),destination,"PLAYER:"+p.getUUID());
        playerTripId=id;hadPlayerRequest=true;playerArrived=false;
        playerControl.begin(p,id,p.level().getGameTime());
        projection.resetPlayerOrientation();
        openPanel.remove(p.getUUID());
        log("player_ticket_issued","player_uuid",p.getUUID().toString(),"ticket",Long.toString(id),
            "origin",Integer.toString(selected.floor()),"destination",Integer.toString(destination),
            "xyz",xyz(p),"button",selected.position().toShortString());
        say("Biljett F"+selected.floor()+" -> F"+destination+". AUTOMATISK ko och resa startar nu.");
        say("HOGERKLICKA i luften eller pa golvet I KON innan boarding for att avbryta och aterfa kontroll.");
    }
    private void cancelWaiting(ServerPlayer p,String how){
        if(p!=local||kernel==null||projection==null||finished||!playerControl.active())return;
        long ticket=playerControl.ticket();
        var person=kernel.person(ticket);
        if(person==null||!(person.status()==LiftKernel.Status.WAITING||person.status()==LiftKernel.Status.RESERVED)){
            say("Kan inte avbryta efter att boarding har borjat. Du far kontrollen vid ankomst.");return;
        }
        if(kernel.cancelWaiting(ticket,"PLAYER:"+p.getUUID())){
            playerControl.release(p);playerTripId=-1;
            playerCancels++;playerArrived=false;
            log("player_wait_cancelled","ticket",Long.toString(ticket),
                "before",person.status().name(),"method",how,"xyz",xyz(p));
            say("Biljett avbruten innan boarding. Du har kontrollen igen.");
        }
    }
    @SubscribeEvent public void onPlayerBreak(BreakBlockEvent event){
        if(projection==null||finished||!(event.getPlayer() instanceof ServerPlayer player))return;
        if(projection.isProtectedCabinDeck(event.getPos())){
            event.setCanceled(true);event.setNotifyClient(true);
            log("cabin_deck_protected","player_uuid",player.getUUID().toString(),
                "block",event.getPos().toShortString());
            player.sendSystemMessage(Component.literal("SBT: Hisskorgens golv ar skyddat. Fasta knappar och stationer kan fortfarande skadas."));
        }
    }
    @SubscribeEvent public void onRightClick(PlayerInteractEvent.RightClickBlock event){
        if(kernel==null||projection==null||finished)return;
        if(!(event.getEntity() instanceof ServerPlayer player)||player!=local||
            event.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND)return;
        BlockPos at=event.getPos();
        if(at.equals(projection.finishButton())){
            event.setCanceled(true);finishRequested=true;say("Avslut begart med gron knapp.");return;
        }
        for(int floor=0;floor<kernel.floors();floor++)if(at.equals(projection.stationButton(floor))){
            event.setCanceled(true); // suppress vanilla redstone activation
            if(!projection.ownedStationButton(at,floor)||!kernel.availableStop(floor)){
                log("player_menu_denied","floor",Integer.toString(floor),"reason","DAMAGED_OR_DISABLED_STATION");
                say("Hissstationen ar ur funktion/avstangd.");return;
            }
            openPanel.put(player.getUUID(),new PanelSelection(floor,at,sessionTicks));
            showSelectedPanel(player,0);return;
        }
        if(playerControl.active()&&projection.isQueueCancelArea(player,kernel.person(playerControl.ticket()))){
            event.setCanceled(true);cancelWaiting(player,"RIGHT_CLICK_QUEUE_BLOCK");
        }
    }
    private static String xyz(Entity e){return String.format(Locale.ROOT,"%.3f,%.3f,%.3f",e.getX(),e.getY(),e.getZ());}
    private boolean safeWorld(ServerPlayer p){
        String generator=p.level().getChunkSource().getGenerator().getClass().getSimpleName().toLowerCase(Locale.ROOT);
        return p.isCreative()&&generator.contains("flat")&&p.level().getServer().isSingleplayer()&&
            p.level().getServer().getPlayerList().getPlayers().size()==1;
    }
    /** Ground scan is independent of player altitude.  A flight at startup
     * must not create a tower in the sky. Reject non-natural terrain.
     * This harness intentionally accepts ONLY a Creative Superflat world.
     */
    private BlockPos surfaceAnchoredFixture(ServerPlayer player){
        // NeoForge/Minecraft 26.3 provides the inherited level() accessor here.
        // This method is server-side and safeWorld() already restricts the run
        // to a single integrated server. Keep the world-derived ground anchor.
        ServerLevel level=(ServerLevel)player.level();
        int x=player.blockPosition().getX()+8,z=player.blockPosition().getZ()+8;
        int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)-1;
        for(int scan=y;scan>=level.getMinY()+1;scan--){
            BlockPos at=new BlockPos(x,scan,z);
            if(level.getBlockState(at).is(Blocks.GRASS_BLOCK)){
                int safeY=ShaftAnchorPolicy.deckFromNaturalSurface(scan,true,
                    level.getBlockState(at.below()).is(Blocks.DIRT),
                    level.getMinY(),level.getMaxY(),LiftWorldProjection.FLOORS);
                return new BlockPos(x,safeY,z);
            }
        }
        throw new IllegalArgumentException("NO_NATURAL_SUPERFLAT_SURFACE_AT_XZ:"+x+","+z);
    }
    @SubscribeEvent public void tick(ServerTickEvent.Post e){
        if(finished)return;
        var server=e.getServer();
        if(!started){
            if(!server.isSingleplayer()||server.getPlayerList().getPlayers().size()!=1){readyTicks=0;return;}
            ServerPlayer player=server.getPlayerList().getPlayers().get(0);
            if(!safeWorld(player)){readyTicks=0;return;}
            if(++readyTicks<200)return; // ten seconds after world entry
            started=true;local=player;
            BlockPos location;
            try{location=surfaceAnchoredFixture(player);}
            catch(IllegalArgumentException anchorError){
                log("result","test","V75_3_GROUND_ANCHOR_PREFLIGHT","status","FAIL",
                    "reason",anchorError.getMessage(),"player_y",Double.toString(player.getY()));
                finished=true;flush();
                try{Files.writeString(Path.of("a3-auto-exit.ready"),SUITE+"\n",StandardCharsets.UTF_8);}
                catch(IOException ignored){}
                say("Markankaret avvisades. Inga block har andrats. Se exporten.");return;
            }
            kernel=new LiftKernel(LiftWorldProjection.FLOORS,new int[]{0,7,15},21);
            projection=new LiftWorldProjection(player.level(),location,playerControl);
            projection.createFixture(new int[]{0,7,15});
            log("shaft_ground_preflight","status",projection.isSafe()&&projection.preparedShaftCells()==24?"PASS":"FAIL",
                "prepared_cells",Integer.toString(projection.preparedShaftCells()),
                "natural_surface_cells",Integer.toString(projection.naturalSurfaceCells()),
                "reason",projection.isSafe()?"":""+projection.fault());
            var visual=projection.auditLayout();
            stationLayoutPass=visual.pass();
            log("station_layout_preflight","status",stationLayoutPass?"PASS":"FAIL",
                "stations",Integer.toString(visual.stations()),
                "full_doors",Integer.toString(visual.doorPairs()),
                "clear_corridor_cells",Integer.toString(visual.clearCorridorCells()),
                "room_floors",Integer.toString(visual.floorsWithRooms()),
                "first_failure",visual.firstFailure(),
                "button",projection.stationButton(0).toShortString(),
                "layout","DOOR_X1_2_Z12_BUTTON_X0_Z13_FIFO_X2_55_Z15_47_EXIT_NEG_X_FREE_THROUGH_Z13");
            lastProgressTick=sessionTicks;
            log("start","seed","202611230073","world","CREATIVE_SUPERFLAT",
                "projection_scope","SHARED_X_STANDARD_UP0_DOWN4_DOCK8",
                "simulation_owner","LiftKernel","minecraft_harness","LiftWorldProjection",
                "player_uuid",player.getUUID().toString(),"anchor",location.toShortString(),
                "anchor_source","NATURAL_SUPERFLAT_GRASS_SURFACE", "player_start_y",Double.toString(player.getY()));
            say("Testtorn pa NATURLIG MARK (flyghojd ignoreras). Gul hissknapp: "+
                projection.stationButton(0).toShortString()+"; gron avslutningsknapp: "+projection.finishButton().toShortString()+
                ". Vanlig automatisk ko/resa; /sbt status vid behov.");
            if(!projection.isSafe()||!stationLayoutPass){
                log("result","test","V75_3_WORLD_VISUAL_PREFLIGHT","status","FAIL",
                    "reason",projection.isSafe()?visual.firstFailure():projection.fault());
                finishRequested=true;
                finish(); // fail preflight without running or spawning a fake test
            }
            return;
        }
        sessionTicks++;
        if(kernel==null||projection==null)return;
        if(sessionTicks%6==0&&scripted<SCRIPTED_NPC){
            // Realistic wave over 432 ticks; player may enter while traffic is growing.
            int origin=traffic.nextInt(16),dest=traffic.nextInt(15);if(dest>=origin)dest++;
            long id=++nextPerson;
            kernel.call(id,origin,dest,"NPC:"+id);scripted++;
        }
        playerControl.tick(local,local.level().getGameTime());
        kernel.tick();projection.syncWaiting(kernel);
        projection.monitorPlayerCarrier(kernel,local);
        projection.guidePlayerQueue(kernel,local,playerTripId);
        // Commands are independent of the world's render update and use ACKs.
        for(LiftKernel.Action action:kernel.awaiting()){
            if(announcedAction.add(action.id()) && action.people().contains(playerTripId)){
                if(action.type()==LiftKernel.ActionType.BOARD_GROUP)
                    say("Din korg #"+action.carId()+" har oppnat vid F"+action.from()+". AUTOMATISK boarding pagar.");
                if(action.type()==LiftKernel.ActionType.ALIGHT_GROUP)
                    say("Framme pa F"+action.from()+". AUTOMATISK avstigning pagar.");
            }
            var result=projection.apply(action,kernel,local);
            // Pure evidence, never a simulation side-effect: show exactly when
            // the REAL eight-cell deck and actual player body advance.
            long carrierStep=projection.realCarrierDeckSteps();
            if(carrierStep>lastCarrierStepTrace){
                lastCarrierStepTrace=carrierStep;
                if(carrierStep<=12 || carrierStep%5==0){
                    log("player_carrier_step","step",Long.toString(carrierStep),
                        "action",Long.toString(action.id()),"car",Integer.toString(action.carId()),
                        "lane",Integer.toString(projection.actualZ(action.carId())),
                        "floor",Integer.toString(projection.physicalFloor(action.carId())),
                        "player_xyz",xyz(local),
                        "client_expected",playerControl.expectedPose().toString(),
                        "client_ack",playerControl.acknowledgedSequence()+"/"+playerControl.pendingSequence());
                }
            }
            if(!result.safe()){
                physicalErrors++;log("physical_projection_denied","action",Long.toString(action.id()),
                    "type",action.type().name(),"reason",result.detail());
                finishRequested=true;break;
            }
            if(!result.complete()&&sessionTicks%60==0 &&
               !result.detail().equals("IN_PROGRESS") && !result.detail().equals("DOCKING")){
                log("physical_wait","tick",Integer.toString(sessionTicks),
                    "action",Long.toString(action.id()),"car",Integer.toString(action.carId()),
                    "type",action.type().name(),"floor",Integer.toString(action.from()),
                    "reason",result.detail(),"physicalPositions",projection.positionSummary());
            }
            if(result.detail().equals("DOOR_OR_CABIN_UNREGISTERED_OCCUPANT") ||
               result.detail().equals("TRAVEL_UNREGISTERED_OCCUPANT")){
                if(sessionTicks%100==0){say("Hissen vantar: obehorig person/entitet i korgen. Lamna korgen innan avgang.");}
                if(sessionTicks%40==0)log("safety_wait","action",Long.toString(action.id()),"reason",result.detail());
            }
            if(result.complete()){
                if(action.type()==LiftKernel.ActionType.BOARD_GROUP &&
                    action.people().contains(playerTripId)){
                    var b=local.getBoundingBox();
                    log("player_secure_boarding_ack",
                        "ticket",Long.toString(playerTripId),"car",Integer.toString(action.carId()),
                        "lane",Integer.toString(projection.actualZ(action.carId())),
                        "xyz",xyz(local),"body_bounds",b.toString(),
                        "secure_checks",Long.toString(projection.securePlayerBoardChecks()),
                        "client_ack",playerControl.acknowledgedSequence()+"/"+playerControl.pendingSequence());
                }
                kernel.acknowledge(action.id(),true,result.detail());
                if(completedAction.add(action.id()))log("physical_action_ack","action",Long.toString(action.id()),
                    "type",action.type().name(),"car",Integer.toString(action.carId()),
                    "floor_from",Integer.toString(action.from()),"floor_to",Integer.toString(action.to()),
                    "riders",action.people().toString(),"witness",result.detail());
            }
        }
        long progressMarker=kernel.completed()+projection.boarded()+projection.alighted()+
            projection.physicalSteps()+completedAction.size();
        if(progressMarker!=lastPhysicalProgress){lastPhysicalProgress=progressMarker;lastProgressTick=sessionTicks;}
        // A stuck unattended test must fail promptly; never cap an active manual
        // player experiment or a fully completed NPC run just because it waits.
        boolean stillNeedsNPC=scripted<SCRIPTED_NPC || kernel.completed()<scripted;
        if(sessionTicks-lastProgressTick>450&&stillNeedsNPC&&!(hadPlayerRequest&&!playerArrived)){
            log("watchdog","reason","NPC_NO_PHYSICAL_PROGRESS_450_TICKS",
                "pending",Integer.toString(kernel.awaiting().size()),
                "completed",Long.toString(kernel.completed()),
                "physicalSteps",Long.toString(projection.physicalSteps()));
            finishRequested=true;
        }
        if(projection.playerVerticalDriftEvents()>lastRecoveryReport){
            lastRecoveryReport=projection.playerVerticalDriftEvents();
            log("player_carrier_vertical_drift","tick",Integer.toString(sessionTicks),
                "detail",projection.playerCarrierPoseDetail(),
                "correction_steps",Long.toString(projection.playerVerticalRecoverySteps()),
                "client_sequence",Long.toString(playerControl.pendingSequence()),
                "client_acked_sequence",Long.toString(playerControl.acknowledgedSequence()));
        }
        if(sessionTicks%100==0){
            log("heartbeat","tick",Integer.toString(sessionTicks),
                "sim_completed",Long.toString(kernel.completed()),
                "car_physical_positions",projection.positionSummary(),
                "scripted",Integer.toString(scripted),
                "physicalSteps",Long.toString(projection.physicalSteps()),
                "queue_body_steps",Long.toString(projection.queueBodySteps()),
                "player_queue_body_steps",Long.toString(projection.playerQueueBodySteps()),
                "player_sync_sent",Long.toString(playerControl.sent()),
                "player_sync_acked",Long.toString(playerControl.acknowledged()),
                "player_sync_mismatches",Long.toString(playerControl.mismatches()),
                "player_carrier_vertical_drift_events",Long.toString(projection.playerVerticalDriftEvents()),
                "player_carrier_vertical_recovery_steps",Long.toString(projection.playerVerticalRecoverySteps()),
                "player_carrier_recovery_blocked",Long.toString(projection.playerVerticalRecoveryBlocked()),
                "boarding_moves_denied",Long.toString(projection.boardMoveDenied()),
                "exit_moves_denied",Long.toString(projection.exitMoveDenied()),
                "physicalBoards",Long.toString(projection.boarded()),
                "physicalAlights",Long.toString(projection.alighted()),
                "active_displays",Integer.toString(projection.activeDisplays()),
                "dock_deck_transitions",Long.toString(projection.deckTransitions()),
                "physical_dock_deferrals",Long.toString(projection.physicalDockDeferrals()),
                "unauthorized_ejections",Long.toString(projection.unauthorizedEjections()),
                "soft_cabin_npc_overlaps",Long.toString(projection.softCabinNpcOverlaps()),
                "foreign_body_waits",Long.toString(projection.foreignBodyWaits()),
                "pending_actions",Integer.toString(kernel.awaiting().size()));
        }
        if(sessionTicks%20==0){
            var p=kernel.people().stream().filter(v->v.id()==playerTripId).findFirst().orElse(null);
            log("player_pose","tick",Integer.toString(sessionTicks),"uuid",local.getUUID().toString(),
                "xyz",xyz(local),"player_ticket",Long.toString(playerTripId),
                "car_physical_positions",projection.positionSummary(),
                "state",p==null?"NO_TICKET":p.status().name(),"car",p==null?"-1":Integer.toString(p.carId()),
                "client_expected_pose",playerControl.expectedPose().toString(),
                "client_seq",Long.toString(playerControl.pendingSequence()),
                "client_acked_seq",Long.toString(playerControl.acknowledgedSequence()),
                "recovery_detail",projection.playerCarrierPoseDetail());
        }
        if(playerControl.active()){
            var p=kernel.person(playerControl.ticket());
            if(p!=null&&p.status()==LiftKernel.Status.RESERVED&&sessionTicks%100==0)
                say("Du ar tilldelad korg #"+p.carId()+" i samma schakt. Hall dig vid stationsdorren.");
            if(p!=null&&p.status()==LiftKernel.Status.ARRIVED&&!playerArrived&&playerControl.ready()){
                playerArrived=true;playerTripsCompleted++;log("player_physical_arrival","uuid",local.getUUID().toString(),
                    "ticket",Long.toString(p.id()),"floor",Integer.toString(p.destination()),"xyz",xyz(local),
                    "client_acks",Long.toString(playerControl.acknowledged()));
                playerControl.release(local);
                say("Verklig ankomst kvitterad av server + klient. Kontrollen aterstalld!");
            }
        }
        if(scripted==SCRIPTED_NPC&&kernel.completed()>=scripted&&!reportedNpc){
            reportedNpc=true;log("npc_stress_done","count",Integer.toString(scripted),
                "physical_board_count",Long.toString(projection.boarded()),
                "physical_alight_count",Long.toString(projection.alighted()),
                "visual_cabin_steps",Long.toString(projection.physicalSteps()),
                "adaptive_insertions",Long.toString(kernel.adaptiveAssignments()));
            say("Alla NPC-resor klara. Testa sjalv med gul knapp, avsluta med gron knapp eller /sbt finish.");
        }
        if(sessionTicks>12000){finishRequested=true;log("watchdog","reason","SESSION_12000_TICKS");}
        if(finishRequested){finish();}
    }
    private void finish(){
        if(finished)return;
        if(projection.playerInCabin(local) || projection.playerAboveTemporaryFloor(local)){
            if(physicalErrors>0||!projection.isSafe()){
                // A failing test must still return raw evidence if player is
                // suspended over an unfinished shaft. NEVER remove the solid
                // test floors or ghost cabin while the body is in danger.
                finished=true;
                log("fixture_cleanup","status","SKIPPED_UNSAFE_TO_REMOVE_WORLD_WHILE_PLAYER_IN_SHAFT",
                    "player",xyz(local),"fault",projection.fault());
                projection.restorePlayerSettings(local);
                playerControl.release(local);
                log("result","test","V75_3_EMERGENCY_PLAYER_OR_WORLD_ABORT","status","FAIL",
                    "reason",projection.fault(),"player",xyz(local));
                log("suite_complete","summary","ABORTED_UNSAFE_NO_WORLD_CLEANUP",
                    "npc_status","FAIL","player_status","FAIL","world_cleanup","NOT_RUN",
                    "physical_errors",Integer.toString(physicalErrors));
                flush();
                try{Files.writeString(Path.of("a3-auto-exit.ready"),SUITE+"\n",StandardCharsets.UTF_8);}
                catch(IOException ex){say("Emergency autoexport marker fail: "+ex);}
                say("Sakerhetsavbrott! Varlden lamnas oforandrad for din kropps sakerhet; skicka evidensen.");
                return;
            }
            finishRequested=false;log("finish_denied","reason","PLAYER_IN_PHYSICAL_CABIN");
            say("Stadning nekad: flyg tillbaka till MARKNIVAN utanfor hissen innan avslut.");
            return;
        }
        finished=true;
        // Count ONLY owned NPC tickets. A completed player ticket must never
        // mask a missing NPC arrival (previous aggregate counters allowed it).
        long npcCompleted=kernel.people().stream().filter(v->
            v.owner().startsWith("NPC:")&&v.status()==LiftKernel.Status.ARRIVED).count();
        boolean npcOK=stationLayoutPass&&scripted==SCRIPTED_NPC&&npcCompleted==SCRIPTED_NPC&&
            projection.boarded()>=SCRIPTED_NPC&&projection.alighted()>=SCRIPTED_NPC&&
            projection.queueBodySteps()>0&&kernel.adaptiveAssignments()>0;
        boolean playerOK=hadPlayerRequest&&playerArrived&&playerTripsCompleted>=2&&
            playerControl.acknowledged()>0&&
            projection.realCarrierDeckSteps()>0&&projection.carrierArmAcks()>0;
        boolean safe=projection.isSafe()&&physicalErrors==0;
        projection.restorePlayerSettings(local);
        playerControl.release(local);
        var cleanup=projection.cleanup();
        log("fixture_cleanup","restored",Integer.toString(cleanup.restored()),
            "foreign_edits_refused",Integer.toString(cleanup.foreignEdits()),
            "owned_npcs_removed",Integer.toString(cleanup.ourNpcsRemoved()),
            "item_drops_before",Integer.toString(cleanup.itemDropsBefore()),
            "item_drops_after",Integer.toString(cleanup.itemDropsAfter()));
        safe=safe && cleanup.foreignEdits()==0 && cleanup.itemDropsAfter()<=cleanup.itemDropsBefore();
        var waitTicks=new ArrayList<Long>();
        for(var person:kernel.people())if(person.owner().startsWith("NPC")&&person.boardTick()>=0)
            waitTicks.add(person.boardTick()-person.requestTick());
        Collections.sort(waitTicks);
        long p95=waitTicks.isEmpty()?-1:waitTicks.get((int)Math.ceil(waitTicks.size()*.95)-1);
        log("traffic_summary","npc_requests",Integer.toString(scripted),
            "npc_arrivals_verified",Long.toString(npcCompleted),
            "menu_open_count",Integer.toString(menuOpens),
            "player_trips_completed",Integer.toString(playerTripsCompleted),
            "player_wait_cancels",Integer.toString(playerCancels),
            "client_motion_sent",Long.toString(playerControl.sent()),
            "client_motion_acks",Long.toString(playerControl.acknowledged()),
            "client_ack_mismatch",Long.toString(playerControl.mismatches()),
            "client_sync_resends",Long.toString(playerControl.retransmits()),
            "real_carrier_deck_steps",Long.toString(projection.realCarrierDeckSteps()),
            "real_carrier_deck_blocks_verified",Long.toString(projection.realCarrierDeckBlocks()),
            "carrier_arm_acks",Long.toString(projection.carrierArmAcks()),
            "player_vertical_drift_events",Long.toString(projection.playerVerticalDriftEvents()),
            "player_vertical_recovery_steps",Long.toString(projection.playerVerticalRecoverySteps()),
            "player_vertical_recovery_blocked",Long.toString(projection.playerVerticalRecoveryBlocked()),
            "shaft_deferrals",Long.toString(projection.occupancyDeferrals()),
            "world_refusals",Long.toString(projection.worldRefusals()),
            "completed",Long.toString(kernel.completed()),
            "max_wait_ticks",Long.toString(kernel.maxWaitTicks()),
            "p95_wait_ticks",Long.toString(p95),
            "adaptive_assignments",Long.toString(kernel.adaptiveAssignments()),
            "car_stops",Long.toString(kernel.stops()),"car_floor_steps",Long.toString(kernel.moves()),
            "max_onboard",Integer.toString(kernel.maxOccupancy()),
            "player_ticket",Long.toString(playerTripId));
        log("result","test","V75_3_PHYSICAL_NPC_16F_3CAR","status",npcOK&&safe?"PASS":"FAIL",
            "requests",Integer.toString(scripted),"npc_completed",Long.toString(npcCompleted),
            "all_tickets_completed",Long.toString(kernel.completed()),
            "physical_board",Long.toString(projection.boarded()),"physical_alight",Long.toString(projection.alighted()),
            "physical_steps",Long.toString(projection.physicalSteps()),
            "queue_body_steps",Long.toString(projection.queueBodySteps()),
            "board_move_denials",Long.toString(projection.boardMoveDenied()),
            "player_queue_body_steps",Long.toString(projection.playerQueueBodySteps()),
            "display_frames",Long.toString(projection.renderedFrames()),
            "soft_cabin_npc_overlaps",Long.toString(projection.softCabinNpcOverlaps()),
            "foreign_body_waits",Long.toString(projection.foreignBodyWaits()),
            "station_layout_pass",Boolean.toString(stationLayoutPass),
            "deck_transitions",Long.toString(projection.deckTransitions()),
            "dock_wait_ticks",Long.toString(projection.physicalDockDeferrals()),
            "unauthorized_ejections",Long.toString(projection.unauthorizedEjections()),
            "safe",Boolean.toString(safe),
            "adaptive_calls",Long.toString(kernel.adaptiveAssignments()),"fault",projection.fault());
        boolean playerQueueBodyProof=projection.playerQueueBodySteps()>0;
        log("result","test","V75_3_TWO_FULL_PLAYER_TRIPS_REAL_CARRIER_FLOOR","status",hadPlayerRequest?(playerOK&&playerQueueBodyProof&&safe?"PASS":"FAIL"):"NOT_RUN",
            "required_player_trips","2","player_trips_completed",Integer.toString(playerTripsCompleted),
            "attempted",Boolean.toString(hadPlayerRequest),"arrived",Boolean.toString(playerArrived),
            "wait_cancel_count",Integer.toString(playerCancels),
            "client_ack_count",Long.toString(playerControl.acknowledged()),
            "client_ack_mismatches",Long.toString(playerControl.mismatches()),
            "player_vertical_drift_events",Long.toString(projection.playerVerticalDriftEvents()),
            "player_vertical_recovery_steps",Long.toString(projection.playerVerticalRecoverySteps()),
            "player_vertical_recovery_blocked",Long.toString(projection.playerVerticalRecoveryBlocked()),
            "automatic_queue_real_body_steps",Long.toString(projection.playerQueueBodySteps()),
            "server_player_pos",xyz(local),
            "real_carrier_deck_steps",Long.toString(projection.realCarrierDeckSteps()),
            "carrier_arm_acks",Long.toString(projection.carrierArmAcks()));
        log("result","test","V75_3_PLAYER_CANCEL_AND_RESUME", "status",playerCancels>0?"PASS":"NOT_RUN",
            "cancel_count",Integer.toString(playerCancels),
            "reason",playerCancels>0?"CANCEL_BEFORE_BOARDING_RESTORED":"USER_DID_NOT_CANCEL");
        log("result","test","V75_3_HUMAN_RENDER_APPROVAL","status","NOT_RUN",
            "reason","VISUAL_ACCEPTANCE_REQUIRES_USER_SCREENSHOTS_AND_OBSERVATION");
        log("result","test","V75_3_UNLOAD_RESTART_EXPRESS","status","NOT_RUN",
            "reason","NO_ACTUAL_SERVER_CHUNK_UNLOAD_OR_RESTART_EXPRESS_PROFILE");
        log("suite_complete","summary","SHARED_SHAFT_GUIDED_PLAYER_TEST_ENDED",
            "npc_status",npcOK?"PASS":"FAIL","player_status",hadPlayerRequest?(playerOK&&playerQueueBodyProof?"PASS":"FAIL"):"NOT_RUN",
            "physical_errors",Integer.toString(physicalErrors),"world_cleanup",safe?"VERIFIED":"FAILED");
        flush();
        try{Files.writeString(Path.of("a3-auto-exit.ready"),SUITE+"\n",StandardCharsets.UTF_8);}catch(IOException ex){say("Autoexit marker failed "+ex);}
        say("Testet avslutat. Evidens skapas av BAT.");
    }
}
