package com.simblocktower.a0;

import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import java.util.*;

/** Isolated architecture method probe. Never run in a real tower/world. */
@Mod(GuProbe.MOD_ID)
public final class GuProbe {
    static final String MOD_ID="sbta0probe",SUITE="SBT_GU_EXTENDED_METHOD_20261129_A111";
    private enum Phase { WAIT, LOADED, WAIT_UNLOAD, OFFSCREEN, WAIT_REJOIN, HELD, READY, SECOND_WAIT_UNLOAD, SECOND_OFFSCREEN, SECOND_WAIT_REJOIN, STOP, DONE }
    private Phase phase=Phase.WAIT;
    private MinecraftServer server;
    private ServerPlayer owner;
    private GuFixture f;
    private GuTreasury treasury;
    private GuEvidence log;
    private GuTrial a,c;
    private GuRuntime runtime;
    private int stableRejoinTicks;
    private int previousMenuGeneration;
    private boolean firstBodiesRejoined,secondBodiesRejoined,secondMenuOpened;
    private boolean worldReady,cashReady,worldEdited,cashWithdrawn;
    private int readyTicks,waitTicks,offscreenWrites,rejoinedTicks;
    private boolean certificate,breakDenied,clickDenied,placeDenied,breakAllowed,partialSeen;
    private AbstractContainerMenu deniedMenuAtClick;
    private boolean menuFenceViolation,secondComplete;
    private int secondTicks,secondWrites;
    private static final String[] CASES={"FIXTURE","GU0_LOADED_PHYSICAL","GU0_TRUE_UNLOAD","GU0_MODEL_TIMELINE","GU0_NO_OFFSCREEN_WRITE",
        "GU0_TWO_CHUNK_READBACK","GU0_CERTIFICATE_BASE_UNCHANGED","GU0_INJECTED_CONFLICT","GU0_REAL_BREAK_FENCE","GU0_REAL_PLACE_FENCE","GU0_NORMAL_EDIT_AFTER_RELEASE",
        "GU0_PARTIAL_CHUNK_OBSERVED","GU5_RECORD_DEPOSIT","GU5_MARKER_REJOIN","GU5_REAL_MENU_FENCE","GU5_REAL_WITHDRAWAL","GU5_REAL_HOPPERS","GU5_SECOND_UNLOAD_REPLAY","GU5_SECOND_REJOIN","GU0_SECOND_REJOIN"};
    public GuProbe(IEventBus bus,ModContainer ignored){GuTreasury.register(bus);NeoForge.EVENT_BUS.register(this);}
    private void say(String s){if(owner!=null)owner.sendSystemMessage(Component.literal("SBT GU: "+s));}
    private static boolean safe(ServerPlayer p){
        var s=p.level().getServer();String generator=p.level().getChunkSource().getGenerator().getClass().getSimpleName().toLowerCase(Locale.ROOT);
        return p.isCreative()&&generator.contains("flat")&&s.isSingleplayer()&&s.getPlayerList().getPlayers().size()==1&&p.level()==s.overworld();
    }
    @SubscribeEvent public void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("gu")
            .then(Commands.literal("tasks").executes(x->{if(x.getSource().getPlayerOrException()==owner)tasks();return 1;}))
            .then(Commands.literal("release").executes(x->{if(x.getSource().getPlayerOrException()==owner)release(false);return 1;}))
            .then(Commands.literal("cycle").executes(x->{if(x.getSource().getPlayerOrException()==owner)cycle(false);return 1;}))
            .then(Commands.literal("skip").executes(x->{if(x.getSource().getPlayerOrException()==owner){if(phase==Phase.HELD)release(true);else if(phase==Phase.READY&&!secondComplete)cycle(true);else tasks();}return 1;}))
            .then(Commands.literal("finish").executes(x->{if(x.getSource().getPlayerOrException()==owner)finish();return 1;})));
    }
    @SubscribeEvent public void joined(EntityJoinLevelEvent e){if(runtime!=null)runtime.signal(e.getEntity(),"JOIN");}
    @SubscribeEvent public void left(EntityLeaveLevelEvent e){if(runtime!=null)runtime.signal(e.getEntity(),"LEAVE");}
    @SubscribeEvent public void entityTick(EntityTickEvent.Post e){if(runtime!=null)runtime.entityTick(e.getEntity());}
    @SubscribeEvent public void tick(ServerTickEvent.Post e){
        var s=e.getServer();if(server!=null&&server!=s)return; // one session; no restart inference
        if(phase==Phase.DONE||phase==Phase.STOP)return;
        var players=s.getPlayerList().getPlayers();if(players.size()!=1||!safe(players.get(0)))return;
        if(owner==null){owner=players.get(0);server=s;}
        if(owner!=players.get(0)){stop("PLAYER_IDENTITY_CHANGED");return;}
        try{
            if(runtime!=null)runtime.post();
            switch(phase){
                case WAIT -> {if(++readyTicks==200)setup();}
                case LOADED -> loadedTrial();
                case WAIT_UNLOAD -> {
                    if(f.allAbsent()){
                        treasury.beginUnload();if(runtime!=null)runtime.beginAbsent(1);c=new GuTrial();offscreenWrites=f.writes();phase=Phase.OFFSCREEN;
                        log.event("both_fixture_chunks_unloaded","hasChunkAt_left","false","hasChunkAt_right","false","server_tick",Long.toString(f.level.getGameTime()),"no_forced_ticket_in_probe","true");
                    }else if(++waitTicks>2400)stop("UNLOAD_NEVER_OBSERVED;NO_PASS");
                }
                case OFFSCREEN -> offscreenTrial();
                case WAIT_REJOIN -> {
                    if(f.partial()&&!partialSeen){partialSeen=true;log.event("partial_fixture_loaded","writes",Integer.toString(f.writes()));
                        int before=f.writes();boolean refused=!f.project(f.c)&&f.writes()==before;
                        log.result("GU3_PARTIAL_VOLUME_REFUSAL",refused?"PASS":"FAIL","REAL_PARTIAL_TWO_CHUNK_DATA_PRESENT;PAIR_REFUSED_BEFORE_WRITE;NOT_MOVING_CABIN");
                        if(!refused){stop("Partial region write was not refused");return;}}
                    
                    if(f.allLoaded()){if(++stableRejoinTicks<40)break;phase=Phase.HELD;if(runtime!=null)runtime.startDynamic();log.event("rejoin_held","server_tick",Long.toString(f.level.getGameTime()));tasks();}
                    else {stableRejoinTicks=0;if(++waitTicks>2400)stop("REJOIN_NEVER_OBSERVED");}
                }
                case HELD -> {if(runtime!=null){runtime.dynamicTick();if(!firstBodiesRejoined)firstBodiesRejoined=runtime.observeRejoin(1);}if(clickDenied&&(owner.containerMenu!=deniedMenuAtClick||treasury.isProbeMenuOpen(owner)))menuFenceViolation=true; if(!f.allLoaded()){phase=Phase.WAIT_REJOIN;waitTicks=0;stableRejoinTicks=0;}}
                case READY -> {if(f.allLoaded()){rejoinedTicks++;if(runtime!=null&&!secondComplete&&!firstBodiesRejoined)firstBodiesRejoined=runtime.observeRejoin(1);if(secondComplete&&treasury.isProbeMenuOpen(owner)){secondMenuOpened=true;}}}
                case SECOND_WAIT_UNLOAD -> {
                    if(f.allAbsent()){if(runtime!=null)runtime.beginAbsent(2);phase=Phase.SECOND_OFFSCREEN;secondTicks=0;secondWrites=f.writes();}
                    else if(++waitTicks>2400)stop("SECOND_UNLOAD_NEVER_OBSERVED");
                }
                case SECOND_OFFSCREEN -> {
                    if(!f.allAbsent()){stop("SECOND_UNLOAD_INTERRUPTED");return;}
                    if(runtime!=null)runtime.absentTick();
                    if(++secondTicks==40){
                        if(cashWithdrawn){
                            boolean replayRejected=!treasury.syntheticDeposit()&&treasury.balance()==4&&f.writes()==secondWrites;
                            log.result("GU5_SECOND_UNLOAD_REPLAY",replayRejected?"PASS":"FAIL","40_REAL_ABSENT_TICKS;SAME_SYNTHETIC_DEPOSIT_REPLAY_REJECTED;RECORD_4="+replayRejected);
                            if(!replayRejected)cashReady=false;
                        }else log.result("GU5_SECOND_UNLOAD_REPLAY","NOT_RUN","FIRST_REAL_WITHDRAWAL_NOT_CONFIRMED");
                        phase=Phase.SECOND_WAIT_REJOIN;waitTicks=0;stableRejoinTicks=0;tasks();
                    }
                }
                case SECOND_WAIT_REJOIN -> {
                    if(f.allLoaded()){
                        if(++stableRejoinTicks<40)break;
                        if(runtime!=null&&!secondBodiesRejoined)secondBodiesRejoined=runtime.observeRejoin(2);
                        if(runtime!=null&&!secondBodiesRejoined&&stableRejoinTicks<200)break;
                        if(cashWithdrawn&&cashReady){
                            String status=treasury.markerStatus();
                            if(!status.equals("PASS")&&stableRejoinTicks<200)break;
                            boolean bind=status.equals("PASS")&&treasury.enable()&&treasury.balance()==4&&treasury.hopperClean();
                            log.result("GU5_SECOND_REJOIN",bind?"PASS":status.equals("NOT_RUN")?"NOT_RUN":"FAIL","NEW_MARKER_AND_RECORD_4;NO_REPEAT_DEPOSIT;HOPPERS_UNCHANGED");
                            cashReady=bind;
                        }else cashReady=false;
                        if(worldEdited){
                            boolean worldOk=f.level.getBlockState(f.c[0]).isAir()&&f.level.getBlockState(f.c[1]).is(Blocks.GLASS)&&f.negativeIntact()&&f.writes()==secondWrites;
                            log.result("GU0_SECOND_REJOIN",worldOk?"PASS":"FAIL","NORMAL_PLAYER_EDIT_PRESERVED;NO_AUTOREPLAY_OF_OLD_BUILD;FOREIGN_OBSIDIAN_PRESERVED");
                            worldReady=worldOk;
                        }else worldReady=false;
                        if(runtime!=null)runtime.reportMissing(2,secondBodiesRejoined);
                        secondComplete=true;phase=Phase.READY;tasks();
                    }else {stableRejoinTicks=0;if(++waitTicks>2400)stop("SECOND_REJOIN_NEVER_OBSERVED");}
                }
                default -> {}
            }
        }catch(Exception x){if(log!=null)log.result("RUNTIME_EXCEPTION","FAIL",x.toString());stop(x.toString());}
    }
    private void setup(){
        log=new GuEvidence();f=GuFixture.create(owner);
        if(!f.build(log)){log.result("FIXTURE","FAIL","NOT_NATURAL_OR_NONMATCHING_CELL;ABORT");stop("Fixture failed. Use a NEW disposable world.");return;}
        treasury=new GuTreasury(f,log);
        if(!treasury.init()){log.result("FIXTURE","FAIL","TREASURY_MARKER_MISSING");stop("Treasury setup failed");return;}
        log.result("FIXTURE","PASS","STATIC_TWO_CHUNK_FIXTURE;PRIVATE_MARKER;TWO_REAL_HOPPERS");
        runtime=new GuRuntime(f,log);
        if(!runtime.setup()){log.event("extra_fixture_invalid","reason","BODY_OR_DYNAMIC_FIXTURE_SETUP_FAILED;EXTRA_ORACLES_NOT_RUN");runtime=null;}
        a=new GuTrial();phase=Phase.LOADED;say("Loaded fixture test running. Stay nearby; /gu tasks for coordinates.");
    }
    private void loadedTrial(){
        if(!f.allLoaded()){stop("LOADED_CONTROL_CHUNKS_NOT_AVAILABLE");return;}
        boolean permitted=false;
        if(a.tick()+1==GuTrial.BUILD_DUE){permitted=f.project(f.a);log.result("GU0_LOADED_PHYSICAL",permitted?"PASS":"FAIL","TWO_ACTUAL_BLOCK_READBACKS;FIXTURE_NOT_REAL_ROOM");if(!permitted){stop("Loaded write failed");return;}}
        if(a.advance(permitted)){
            if(runtime!=null)runtime.loadedControl();
            certificate=f.baseMatches(f.c)&&f.baseMatches(f.negative)&&f.targetMatches(f.a);
            if(!certificate){stop("CERTIFICATION_BASE_READBACK_FAILED");return;}
            log.event("certified_static_base","digest",a.digest(),"candidate","TEST_ONLY_STATIC_CELLS");
            phase=Phase.WAIT_UNLOAD;waitTicks=0;tasks();
        }
    }
    private void offscreenTrial(){
        if(!f.allAbsent()){log.result("GU0_TRUE_UNLOAD","NOT_RUN","C_INTERRUPTED_BEFORE_80_SERVER_TICKS");stop("Returned too early. No unload PASS.");return;}
        if(f.writes()!=offscreenWrites){log.result("GU0_NO_OFFSCREEN_WRITE","FAIL","WRITE_COUNTER_CHANGED");stop("Unsafe write");return;}
        if(runtime!=null)runtime.absentTick();
        boolean complete=c.advance(c.tick()+1==GuTrial.BUILD_DUE&&certificate);
        if(c.tick()==60){boolean deposited=treasury.syntheticDeposit();log.result("GU5_RECORD_DEPOSIT",deposited?"PASS":"FAIL","SERVER_SESSION_RECORD_3_TO_5;SYNTHETIC_UPSTREAM_RECEIPT;NOT_REAL_MANAGER");if(!deposited){stop("Record deposit failed");return;}}
        if(complete){
            log.result("GU0_TRUE_UNLOAD","PASS","80_CONSECUTIVE_SERVER_TICKS_BOTH_FIXTURE_CHUNKS_HAS_CHUNK_AT_FALSE;NO_TICKET_CREATED_BY_PROBE");
            log.result("GU0_NO_OFFSCREEN_WRITE","PASS","HOME_FIXTURE_WRITE_COUNTER_UNCHANGED;DISTANT_CONTROL_WRITE_COUNTED_SEPARATELY;NONLOADING_CHECKS_ONLY");
            log.result("GU0_MODEL_TIMELINE",a.digest().equals(c.digest())?"MODEL_PASS":"FAIL","SYNTHETIC_FROZEN_REDUCER;A="+a.digest()+";C="+c.digest()+";NOT_REAL_ROOM_REVENUE");
            if(!a.digest().equals(c.digest())){stop("MODEL_TIMELINE_MISMATCH");return;}
            phase=Phase.WAIT_REJOIN;waitTicks=0;stableRejoinTicks=0;tasks();
        }
    }
    private void release(boolean skip){
        if(phase!=Phase.HELD||!f.allLoaded()){say("Not all chunks ready. Wait at fixture.");return;}
        if(!skip&&(!breakDenied||!clickDenied||!placeDenied)){say("First try break, place into reserved AIR, and right-click treasury while held. /gu tasks. If impossible, /gu skip to keep other tests running (missing remains NOT_RUN).");return;}
        if(runtime!=null&&!runtime.dynamicDone()){say("Extra vanilla gravity observation is still running; wait briefly and retry the command.");return;}
        try{
            boolean pre=f.baseMatches(f.c);
            log.result("GU0_CERTIFICATE_BASE_UNCHANGED",pre?"PASS":"FAIL","ACTUAL_BASE_READBACK_BEFORE_FIRST_WRITE;CERTIFIED_STATIC_PAIR_ONLY");
            log.result("GU0_REAL_BREAK_FENCE",breakDenied?(pre?"PASS":"FAIL"):"NOT_RUN","REAL_BREAK_EVENT_OBSERVED="+breakDenied+";BASE_READBACK="+pre);
            log.result("GU0_REAL_PLACE_FENCE",placeDenied?(pre?"PASS":"FAIL"):"NOT_RUN","PLACE_EVENT_OBSERVED="+placeDenied+";BASE_READBACK="+pre);
            boolean menuSafe=clickDenied&&!menuFenceViolation&&owner.containerMenu==deniedMenuAtClick&&!treasury.isProbeMenuOpen(owner)&&treasury.balance()==5;
            log.result("GU5_REAL_MENU_FENCE",clickDenied?(menuSafe?"PASS":"FAIL"):"NOT_RUN","REAL_RIGHT_CLICK_DENIED;MENU_IDENTITY_UNCHANGED="+menuSafe+";RECORD="+treasury.balance());
            // Negative control is independent of whether the main C fence passed.
            boolean preserved=false;
            if(f.injectNegative()){
                int before=f.writes();boolean wrong=f.project(f.negative);
                preserved=!wrong&&f.negativeIntact()&&f.writes()==before;
                log.result("GU0_INJECTED_CONFLICT",preserved?"PASS":"FAIL","HARNESS_INJECTED_OBSIDIAN;WHOLE_PAIR_REFUSED;NO_OVERWRITE="+preserved);
            }else log.result("GU0_INJECTED_CONFLICT","NOT_RUN","INJECTION_FAILED");
            if(pre&&breakDenied&&placeDenied&&preserved){
                worldReady=f.project(f.c)&&f.targetMatches(f.c);
                log.result("GU0_TWO_CHUNK_READBACK",worldReady?"PASS":"FAIL","TWO_REAL_TARGET_BLOCKS_AFTER_REJOIN;SYNTHETIC_COMMISSION_NOT_PHYSICAL_ROOM");
            }else log.result("GU0_TWO_CHUNK_READBACK","NOT_RUN","WORLD_BRANCH_HELD;FENCE_OR_NEGATIVE_CONTROL_NOT_VERIFIED");
            String marker=treasury.markerStatus();
            log.result("GU5_MARKER_REJOIN",marker,"NEW_BE_INSTANCE_AND_SAME_MARKER;CENTRAL_RECORD_5;NORMAL_SESSION_ONLY;NO_BE_CASH");
            cashReady=menuSafe&&marker.equals("PASS")&&treasury.enable();
            if(menuSafe&&marker.equals("PASS")&&!cashReady)log.result("GU5_MARKER_REJOIN","FAIL","MARKER_OBSERVED_BUT_EXCLUSIVE_ENABLE_FAILED");
            log.event("independent_branch_release","world_ready",Boolean.toString(worldReady),"cash_ready",Boolean.toString(cashReady));
            phase=Phase.READY;rejoinedTicks=0;tasks();
        }catch(Exception x){log.result("REJOIN_EXCEPTION","FAIL",x.toString());stop(x.toString());}
    }
    @SubscribeEvent public void breakBlock(BreakBlockEvent e){
        if(f==null||owner==null||e.getPlayer()!=owner||e.getLevel()!=f.level||!(f.guardedCell(e.getPos())||(runtime!=null&&runtime.guards(e.getPos())))||phase==Phase.DONE)return;
        if(phase!=Phase.READY||!worldReady||!Arrays.asList(f.c).contains(e.getPos())){e.setCanceled(true);e.setNotifyClient(true);
            if((phase==Phase.HELD||phase==Phase.WAIT_REJOIN)&&e.getPos().equals(f.c[0])){breakDenied=true;log.event("real_break_denied","pos",GuFixture.xyz(e.getPos()),"phase",phase.name());say("Correct: break held until safe projection.");}
        }else if(e.getPos().equals(f.c[0])){breakAllowed=true;log.event("normal_break_not_cancelled","pos",GuFixture.xyz(e.getPos()));}
    }
    @SubscribeEvent public void place(BlockEvent.EntityPlaceEvent e){
        if(f==null||owner==null||e.getEntity()!=owner||e.getLevel()!=f.level||!(f.guardedCell(e.getPos())||(runtime!=null&&runtime.guards(e.getPos())))||phase==Phase.DONE)return;
        if(phase==Phase.READY&&worldReady&&Arrays.asList(f.c).contains(e.getPos()))return;
        e.setCanceled(true);
        if((phase==Phase.HELD||phase==Phase.WAIT_REJOIN)&&e.getPos().equals(f.c[1])){placeDenied=true;log.event("real_place_denied","pos",GuFixture.xyz(e.getPos()));say("Correct: placement held.");}
    }
    @SubscribeEvent public void rightClick(PlayerInteractEvent.RightClickBlock e){
        if(f==null||owner==null||e.getEntity()!=owner||owner.level()!=f.level||e.getHand()!=InteractionHand.MAIN_HAND||!e.getPos().equals(f.chest)||phase==Phase.DONE)return;
        e.setCanceled(true);
        if(phase!=Phase.READY||!cashReady){if(phase==Phase.HELD||phase==Phase.WAIT_REJOIN){clickDenied=true;deniedMenuAtClick=owner.containerMenu;log.event("real_treasury_open_denied","phase",phase.name(),"generation",Integer.toString(treasury.generation()));say("Correct: treasury access held.");}return;}
        if(treasury.open(owner)){
            log.event("real_treasury_menu_opened","generation",Integer.toString(treasury.generation()),"balance",Integer.toString(treasury.balance()));
            if(secondComplete){boolean oldDenied=!treasury.admissible(owner,previousMenuGeneration)&&treasury.admissible(owner,treasury.generation());
                log.result("GU5_STALE_GENERATION",oldDenied?"PASS":"FAIL","REAL_CURRENT_MENU_ADMISSIBLE;INJECTED_OLD_GENERATION_REJECTED;NO_STALE_NETWORK_PACKET");}
        }
        else say("Treasury not available; no new menu.");
    }
    private void tasks(){
        if(f==null){say("Wait for fixture setup in NEW Creative Superflat.");return;}
        say("Phase="+phase+". Fixture near /tp "+GuFixture.xyz(f.near));
        switch(phase){
            case WAIT_UNLOAD -> say("A loaded control done. /tp "+GuFixture.xyz(f.away)+" ; wait for the automatic C DONE message. Do not return early.");
            case OFFSCREEN -> say("C actual unload trial running. Wait until C DONE.");
            case WAIT_REJOIN -> say("C DONE. Return: /tp "+GuFixture.xyz(f.near)+" ; wait for HELD.");
            case HELD -> {say("HELD: break C STONE BRICKS at "+GuFixture.xyz(f.c[0])+" once. It must remain.");say("Right-click treasury marker at "+GuFixture.xyz(f.chest)+" once. No menu must open.");say("Place any Creative block against the EAST (+X) face of C STONE BRICKS into reserved AIR "+GuFixture.xyz(f.c[1])+". Then /gu release.");}
            case READY -> {
                if(secondComplete){say("SECOND REJOIN DONE. "+(cashReady?"Right-click treasury once, verify 4 emeralds, wait 2 sec and close menu. ":"Cash branch fenced; skip menu. ")+"/gu finish, then save/quit and close Minecraft.");}
                else{
                    if(cashReady)say("READY: right-click treasury at "+GuFixture.xyz(f.chest)+", SHIFT-click ONE emerald slot, then close.");else say("Cash branch held: skip withdrawal; other checks continue.");
                    if(worldReady)say("Break the now IRON block at "+GuFixture.xyz(f.c[0])+" (normal edit should work).");else say("World branch held: do not edit C cells; other checks continue.");
                    say("Wait 5 sec, /gu cycle for second unload. If a manual action cannot be completed, /gu skip (NOT_RUN remains).");
                }}
            case SECOND_WAIT_UNLOAD -> say("SECOND CYCLE: /tp "+GuFixture.xyz(f.away)+" ; wait for SECOND C DONE.");
            case SECOND_OFFSCREEN -> say("Second actual unload running.");
            case SECOND_WAIT_REJOIN -> say("SECOND C DONE. Return: /tp "+GuFixture.xyz(f.near)+"; wait for SECOND REJOIN DONE.");
            case STOP -> say("Stopped; /gu finish, then close Minecraft for evidence.");
            default -> {}
        }
    }
    private void stop(String reason){phase=Phase.STOP;if(log!=null)log.event("stopped","reason",reason);say("STOP: "+reason+". /gu finish and close Minecraft.");}
    private void cycle(boolean skip){
        if(phase!=Phase.READY||secondComplete||!f.allLoaded()){say("Second cycle not available yet.");return;}
        if(rejoinedTicks<100||treasury.isProbeMenuOpen(owner)){say("Close menu and wait at fixture for at least 5 sec.");return;}
        worldEdited=worldReady&&breakAllowed&&f.level.getBlockState(f.c[0]).isAir();
        cashWithdrawn=cashReady&&treasury.withdrawalStatus().equals("PASS");
        if(!skip&&((cashReady&&!cashWithdrawn)||(worldReady&&!worldEdited))){say("Complete available withdrawal and normal break first. /gu tasks, or /gu skip if impossible.");return;}
        log.result("GU5_REAL_WITHDRAWAL",cashReady?treasury.withdrawalStatus():"NOT_RUN","REAL_SHIFT_CLICK_ONE;RECORD_BALANCE="+treasury.balance());
        boolean clean=treasury.hopperClean();log.result("GU5_REAL_HOPPERS",clean?"PASS":"FAIL","100+LOADED_TICKS;ABOVE_1_BELOW_0;SIX_CAPABILITY_SIDES");
        if(!clean)cashReady=false;
        log.result("GU0_NORMAL_EDIT_AFTER_RELEASE",worldEdited?"PASS":breakAllowed?"FAIL":"NOT_RUN","REAL_PLAYER_BREAK;C_LEFT_AIR="+worldEdited);
        if(runtime!=null)runtime.reportMissing(1,firstBodiesRejoined);
        previousMenuGeneration=treasury.generation();treasury.beginUnload();phase=Phase.SECOND_WAIT_UNLOAD;waitTicks=0;tasks();
    }
    private void finish(){
        if(log==null||phase==Phase.DONE)return;
        if(phase==Phase.READY&&f.allLoaded()&&!secondComplete&&treasury!=null){
            if(!log.has("GU5_REAL_WITHDRAWAL"))log.result("GU5_REAL_WITHDRAWAL",cashReady?treasury.withdrawalStatus():"NOT_RUN","REAL_SHIFT_CLICK_EXPECTED_1;RECORD_BALANCE="+treasury.balance());
            log.result("GU5_REAL_HOPPERS",rejoinedTicks>=100?(treasury.hopperClean()?"PASS":"FAIL"):"NOT_RUN","REJOIN_LOADED_TICKS="+rejoinedTicks+";ABOVE_1_BELOW_0;SIX_CAPABILITY_SIDES");
            log.result("GU0_NORMAL_EDIT_AFTER_RELEASE",breakAllowed?(f.level.getBlockState(f.c[0]).isAir()?"PASS":"FAIL"):"NOT_RUN","REAL_NORMAL_EDIT_AFTER_FENCE_RELEASE");
        }
        log.result("GU0_PARTIAL_CHUNK_OBSERVED",partialSeen?"PASS":"NOT_RUN","OBSERVATION_ONLY;NOT_FULL_SHAFT_SAFETY;PARTIAL="+partialSeen);
        if(runtime!=null)runtime.finish();
        log.result("GU5_SECOND_REAL_MENU",secondMenuOpened?(treasury!=null&&treasury.balance()==4?"PASS":"FAIL"):"NOT_RUN","ACTUAL_SECOND_REJOIN_MENU_OBSERVED_ON_SERVER_TICK;RECORD_BALANCE="+(treasury==null?"UNKNOWN":treasury.balance()));
        for(String id:GuRuntime.CASES)if(!log.has(id))log.result(id,"NOT_RUN","NO_REQUIRED_OBSERVATION;NO_INFERRED_PASS");
        for(String id:CASES)if(!log.has(id))log.result(id,"NOT_RUN","NO_REQUIRED_OBSERVATION;NO_INFERRED_PASS");
        log.event("fixture_disposition","mode","DISPOSABLE_RETAINED_FOR_INSPECTION","cleanup_pass","NOT_RUN");
        log.finish(Set.of("GU0_PARTIAL_CHUNK_OBSERVED","GU3_PARTIAL_VOLUME_REFUSAL","GU1_DATA_PRESENT_NOT_TICKING"));phase=Phase.DONE;say("Method probe export ready. Close Minecraft. Send A0-evidence-export.zip (or incomplete if indicated).");
    }
}
