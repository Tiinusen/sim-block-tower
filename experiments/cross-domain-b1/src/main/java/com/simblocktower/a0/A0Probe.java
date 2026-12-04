package com.simblocktower.a0;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.*;

/** A0 research-only Minecraft probe. Every PASS is scoped to an actual observed operation. */
@Mod(A0Probe.MOD_ID)
public final class A0Probe {
    static final String MOD_ID="sbta0probe";
    static final String SUITE="SBT_A0_CROSS_DOMAIN_20261124_B1_1";
    private MinecraftServer currentServer;
    private int ticks;
    private boolean phaseCreatedInThisServer, phase2Checked, hopperReported;
    private A0Evidence log;
    private A0SavedState state;
    private A0Fixture fixture;

    public A0Probe(net.neoforged.bus.api.IEventBus bus,ModContainer container){
        NeoForge.EVENT_BUS.register(this);
    }
    private void tell(ServerPlayer p,String message){
        p.sendSystemMessage(Component.literal("SBT A0: "+message));
    }
    private boolean safeWorld(ServerPlayer player){
        var server=player.level().getServer();
        String gen=player.level().getChunkSource().getGenerator().getClass().getSimpleName().toLowerCase(Locale.ROOT);
        return player.isCreative()&&gen.contains("flat")&&server.isSingleplayer()&&
            server.getPlayerList().getPlayers().size()==1&&player.level()==server.overworld();
    }
    private static String pos(BlockPos p){return p.getX()+","+p.getY()+","+p.getZ();}
    private static BlockPos decode(String s){
        String[] a=s.split(",");
        if(a.length!=3)throw new IllegalArgumentException("BAD_ANCHOR_STRING");
        return new BlockPos(Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]));
    }
    private void init(MinecraftServer server){
        currentServer=server;ticks=0;phaseCreatedInThisServer=false;phase2Checked=false;
        hopperReported=false;state=null;fixture=null;log=null;
    }
    @SubscribeEvent public void onTick(ServerTickEvent.Post e){
        MinecraftServer server=e.getServer();
        if(server!=currentServer)init(server);
        var players=server.getPlayerList().getPlayers();
        if(players.size()!=1)return;
        ServerPlayer p=players.get(0);
        if(!safeWorld(p))return;
        ticks++;
        try{
            if(ticks==45){
                state=server.overworld().getDataStorage().computeIfAbsent(A0SavedState.TYPE);
                if(state.run.isBlank())state.run=UUID.randomUUID().toString();
                log=new A0Evidence(state.run);
                if(state.stage!=0)fixture=new A0Fixture(server.overworld(),decode(state.anchor));
                log.event("world_enter","stage",Integer.toString(state.stage),"player_y",Double.toString(p.getY()),
                    "run_id",state.run,"game_time",Long.toString(server.overworld().getGameTime()));
            }
            if(ticks<55||state==null||log==null)return;
            if(state.stage==0&&ticks==55)start(p);
            if(state.stage==-1&&ticks==56){
                tell(p,"Ofullstandigt bygge i sparat tillstand. Ingen automatisk overwrite. Skicka evidens.");
                log.result("INTERRUPTED_FIXTURE_RECOVERY","NOT_RUN","QUARANTINE_MANUAL_RECONCILIATION_REQUIRED");
                return;
            }
            if(state.stage==1&&!phaseCreatedInThisServer&&!phase2Checked&&ticks>=120){
                phase2Checked=true;resume(p);return;
            }
            if(state.stage==1&&phaseCreatedInThisServer){
                if(!fixture.level.hasChunkAt(fixture.base))state.markUnload();
                if(!hopperReported&&ticks>=250){hopperReported=true;
                    new A0InventoryProbe(fixture).hopperResult(log);
                    new A0InventoryProbe(fixture).blockedHopperResult(log);
                    log.event("checkpoint_ready","message","SAVE_AND_QUIT_THEN_RERUN_SAME_WORLD");
                    tell(p,"Fas 1 klar. Kista med 12 smaragder: " + pos(fixture.at(A0Fixture.MANUAL_CHEST))
                        + "; rod ull: "+pos(fixture.at(A0Fixture.SENTINEL))
                        + ". Spara/avsluta sedan och starta SAMMA varld igen.");
                }
            }
        }catch(Exception ex){
            if(log!=null){log.event("uncaught_exception","exception",ex.toString());log.result("RUNTIME_EXCEPTION","FAIL",ex.toString());}
            tell(p,"FEL: "+ex.getClass().getSimpleName()+". Avbryt och skicka exporten.");
            ticks=-1000000; // fail closed; no repeated retries on a potentially modified world
        }
    }
    private void scenario(String id,Runnable block){
        try{block.run();}
        catch(Exception ex){log.result(id,"FAIL",ex.getClass().getSimpleName()+":"+ex.getMessage());}
    }
    private void start(ServerPlayer player){
        ServerLevel world=(ServerLevel)player.level();
        int x=player.blockPosition().getX()+24,z=player.blockPosition().getZ()+24;
        BlockPos anchor=A0Fixture.anchor(world,x,z);
        fixture=new A0Fixture(world,anchor);
        log.event("fixture_anchor","xyz",pos(anchor),"player_y",Double.toString(player.getY()),
            "height_independent",Boolean.toString(Math.abs(player.getY()-anchor.getY())>1));
        if(!fixture.preflight()){
            log.result("FIXTURE_PREFLIGHT","FAIL","FOREIGN_BLOCK_OR_INVALID_GROUND;ABORT_WITH_NO_WRITES");
            tell(player,"Mark/utrymme blockerat. Inga block andrade. Skicka evidensen.");return;
        }
        // PREPARE must precede any world write. Interrupted fixture never retries blindly.
        state.anchor=pos(anchor);state.player=player.getUUID().toString();
        state.initialPlayerEmeralds=A0InventoryProbe.playerCount(player);
        state.checkpoint(-1);
        if(!fixture.build(log))return;
        scenario("WORLD_GATEWAY_EXCEPTION",()->A0WorldProbe.exercise(fixture,log));
        scenario("INVENTORY_SEED_EXCEPTION",()->new A0InventoryProbe(fixture).seed(log));
        scenario("ROOM_VALIDATOR_EXCEPTION",()->fixture.roomRegression(log));
        scenario("CORE_VALIDATOR_EXCEPTION",()->A0CoreProbe.run(fixture,log));
        scenario("TIME_PROBE_EXCEPTION",()->A0TimeProbe.run(world,state,log));
        final UUID[] person={null};
        scenario("NPC_SPAWN_EXCEPTION",()->person[0]=A0PersonProbe.spawn(fixture,log));
        state.villager=person[0]==null?"":person[0].toString();
        state.checkpoint(1);
        phaseCreatedInThisServer=true;
        log.result("SAVEDDATA_CHECKPOINT_PREPARE","PASS",
            "STAGE=1;SERVER_SAVEDDATA_DIRTY;NEEDS_REAL_RESTART_TO_PROVE_DISK_READBACK");
        log.event("manual_tasks","instructions","OPTIONAL_MOVE_EMERALDS_FROM_CHEST_AND_BREAK_RED_WOOL;SAVE_QUIT_REENTER_SAME_WORLD");
        tell(player,"A0 fas 1 byggd pa mark Y="+anchor.getY()+". Vanta pa 'Fas 1 klar', sedan spara/avsluta och oppna samma varld igen.");
    }
    private void resume(ServerPlayer player){
        log.event("restart_validation_begin","checkpoint_stage",Integer.toString(state.stage),
            "anchor",state.anchor,"villager_uuid",state.villager);
        boolean playerSame=player.getUUID().toString().equals(state.player);
        log.result("SAVEDDATA_REAL_RESTART",!state.anchor.isBlank()&&!state.run.isBlank()&&playerSame?"PASS":"FAIL",
            "STAGE_1_RELOADED;PERSISTED_ANCHOR="+state.anchor+";SAME_PLAYER="+playerSame);
        var world=fixture.level;
        for(int i=0;i<A0Fixture.COUNT;i++){
            boolean same=world.getBlockState(fixture.at(i)).equals(A0Fixture.expected(i));
            if(i==A0Fixture.SENTINEL){
                if(same)log.result("FOREIGN_PLAYER_BLOCK_EDIT","NOT_RUN","RED_WOOL_NOT_MODIFIED");
                else log.result("FOREIGN_PLAYER_BLOCK_EDIT","PASS",
                    "OWNED_CELL_CHANGED_BY_PLAYER;STATE_PRESERVED_NOT_REPAIRED="+fixture.inspect(i));
            }else if(i==A0Fixture.MANUAL_CHEST||i==A0Fixture.HOPPER_SOURCE||i==A0Fixture.HOPPER_SINK||i==A0Fixture.HOPPER||i==A0Fixture.BLOCKED_SOURCE||i==A0Fixture.BLOCKED_HOPPER||i==A0Fixture.BLOCKED_SINK){
                log.result("PERSISTED_CONTAINER_BLOCK_"+i,same?"PASS":"FAIL",fixture.inspect(i));
            }else{
                log.result("WORLD_BLOCK_RESTART_"+i,same?"PASS":"FAIL",fixture.inspect(i));
            }
        }
        log.result("CRASH_WINDOW_QUARANTINE_POLICY",
            world.getBlockState(fixture.at(A0Fixture.AMBIGUOUS)).is(Blocks.IRON_BLOCK)?"PASS":"FAIL",
            "INTENTIONALLY_UNACKNOWLEDGED_ATTEMPTED_CELL;MATCHING_BLOCK_NEVER_COUNTED_AS_DURABLE_ACK");
        scenario("INVENTORY_RELOAD_EXCEPTION",()->new A0InventoryProbe(fixture).hopperResult(log));
        scenario("BLOCKED_HOPPER_RELOAD_EXCEPTION",()->new A0InventoryProbe(fixture).blockedHopperResult(log));
        if(playerSame)scenario("MANUAL_INVENTORY_EXCEPTION",()->new A0InventoryProbe(fixture).manualResult(player,state.initialPlayerEmeralds,log));
        else log.result("MANUAL_CHEST_SHIFT_CLICK","NOT_RUN","DIFFERENT_PLAYER_UUID");
        scenario("NPC_RELOAD_EXCEPTION",()->A0PersonProbe.reload(fixture,state.villager,log));
        scenario("TIME_RELOAD_EXCEPTION",()->A0TimeProbe.reload(state,log));
        log.result("CHUNK_REAL_UNLOAD","NOT_RUN",
            state.unloadObserved?"CHUNK_UNLOADED_OBSERVED_BUT_REJOIN_PATH_NOT_INSTRUMENTED":"CHUNK_UNLOAD_NOT_OBSERVED");
        log.result("HARD_PROCESS_KILL_RECONCILIATION","NOT_RUN","RESTART_IS_GRACEFUL;HARD_KILL_REQUIRES_SEPARATE_CONTROLLED_TEST");
        log.result("VANILLA_SLEEP_PARTICIPANTS","NOT_RUN","SINGLEPLAYER_TIME_JUMP_IS_NOT_VANILLA_MULTIPLAYER_BED_POLICY");
        log.result("CASHLOT_VALUE_AND_METADATA","NOT_RUN","EMERALDS_ARE_TEST_TOKENS_NOT_REGISTERED_SIMBLOCKTOWER_CURRENCY");
        log.result("CONCURRENT_TWO_PLAYER_INVENTORY","NOT_RUN","ONLY_ONE_INTEGRATED_SERVER_PLAYER_IN_THIS_BATCH");
        state.checkpoint(2);
        log.finish();
        tell(player,"A0 fas 2 slutkontrollerad. Spara och avsluta Minecraft; evidensen exporteras automatiskt.");
    }
    @SubscribeEvent public void onCommands(RegisterCommandsEvent e){
        CommandDispatcher<CommandSourceStack> d=e.getDispatcher();
        d.register(Commands.literal("a0")
            .then(Commands.literal("status").executes(c->{
                ServerPlayer p=c.getSource().getPlayerOrException();
                tell(p,"stage="+(state==null?"LOADING":state.stage)+", tick="+ticks+
                    ", run="+(state==null?"none":state.run));return 1;
            }))
            .then(Commands.literal("audit").executes(c->{
                ServerPlayer p=c.getSource().getPlayerOrException();
                if(fixture!=null&&state!=null&&log!=null&&state.stage==1){
                    new A0InventoryProbe(fixture).hopperResult(log);
                    new A0InventoryProbe(fixture).manualResult(p,state.initialPlayerEmeralds,log);
                    tell(p,"Inventarieaudit loggad, se export.");
                }else tell(p,"Inget aktivt fas-1-test.");
                return 1;
            })));
    }
}
