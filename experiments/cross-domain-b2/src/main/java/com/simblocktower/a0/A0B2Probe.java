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
import net.minecraft.world.clock.WorldClocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.*;

/** A0 B2: new independent research mod, two-phase physical experiment.
 * No PASS based on a pure model alone. User actions are never silently inferred.
 */
@Mod(A0B2Probe.MOD_ID)
public final class A0B2Probe {
    static final String MOD_ID="sbta0probe";
    static final String SUITE="SBT_A0_CROSS_DOMAIN_20261125_B2";
    private MinecraftServer currentServer;
    private int ticks;
    private boolean createdHere,phase2Ready,automaticReported,halted;
    private A0B2State state;
    private A0B2Fixture fixture;
    private A0B2Evidence log;

    public A0B2Probe(net.neoforged.bus.api.IEventBus bus,ModContainer container){NeoForge.EVENT_BUS.register(this);}
    static String xyz(BlockPos p){return p.getX()+" "+p.getY()+" "+p.getZ();}
    private static String encoded(BlockPos p){return p.getX()+","+p.getY()+","+p.getZ();}
    private static BlockPos decode(String raw){String[] a=raw.split(",");
        if(a.length!=3)throw new IllegalArgumentException("BAD_POSITION "+raw);
        return new BlockPos(Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]));}
    private static void tell(ServerPlayer p,String message){p.sendSystemMessage(Component.literal("SBT A0 B2: "+message));}
    private static boolean safe(ServerPlayer p){
        var s=p.level().getServer();
        String generator=p.level().getChunkSource().getGenerator().getClass().getSimpleName().toLowerCase(Locale.ROOT);
        return p.isCreative()&&generator.contains("flat")&&s.isSingleplayer()&&s.getPlayerList().getPlayers().size()==1&&p.level()==s.overworld();
    }
    private void init(MinecraftServer server){
        currentServer=server;ticks=0;createdHere=false;phase2Ready=false;
        automaticReported=false;halted=false;state=null;fixture=null;log=null;
    }
    @SubscribeEvent public void tick(ServerTickEvent.Post event){
        MinecraftServer server=event.getServer();
        if(server!=currentServer)init(server);
        if(halted)return;
        var players=server.getPlayerList().getPlayers();
        if(players.size()!=1||!safe(players.get(0)))return;
        ServerPlayer player=players.get(0);ticks++;
        try{
            if(ticks==45){
                state=server.overworld().getDataStorage().computeIfAbsent(A0B2State.TYPE);
                if(state.run.isBlank()){state.run=UUID.randomUUID().toString();state.setDirty();}
                log=new A0B2Evidence(state.run);
                if(state.stage!=0)fixture=new A0B2Fixture(server.overworld(),decode(state.anchor));
                log.event("world_enter","stage",Integer.toString(state.stage),"run_id",state.run,
                    "player_y",Double.toString(player.getY()),"game_ticks",Long.toString(server.overworld().getGameTime()));
            }
            if(ticks<65||state==null||log==null)return;
            if(state.stage==0&&ticks==65){start(player);return;}
            if(state.stage==-1){if(ticks==70)tell(player,"AVBRUTET BYGGE: karantan. Anvand en NY disponibel varld. Exportera evidens.");return;}
            if(state.stage==1){
                if(fixture!=null)A0B2Npc.tick(fixture,state,log);
                if(createdHere){
                    if(!automaticReported&&ticks>=290){automaticReported=true;
                        tell(player,"FAS 1 KLAR. Skriv /a0b2 tasks. Gor momenten och sedan spara/avsluta HELA Minecraft.");
                        log.event("phase1_ready","instructions","USE_/a0b2_tasks_THEN_SAVE_QUIT_REOPEN_SAME_WORLD");
                    }
                }else if(!phase2Ready&&ticks>=150){
                    phase2Ready=true;
                    tell(player,"FAS 2: omstart last. Kontrollera att du ar nara stationen. /a0b2 tasks, sedan /a0b2 finish.");
                    log.event("phase2_reopened","saved_stage","1","anchor",state.anchor,"gateway_bytes",Integer.toString(state.gatewaySnapshot.length()));
                }
            }
        }catch(Exception x){
            halted=true;
            if(log!=null){log.event("uncaught_exception","exception",x.toString());log.result("B2_RUNTIME_EXCEPTION","FAIL",x.toString());}
            tell(player,"FEL: "+x.getClass().getSimpleName()+". Avsluta och skicka A0-evidence-incomplete.zip.");
        }
    }
    private void start(ServerPlayer player){
        ServerLevel world=(ServerLevel)player.level();
        // Deliberately offset beyond ordinary spawn chunks; never derive Y from player flight.
        BlockPos base=A0B2Fixture.anchor(world,player.blockPosition().getX()+48,player.blockPosition().getZ()+48);
        fixture=new A0B2Fixture(world,base);
        fixture.prepareChunks();
        log.event("fixture_anchor","xyz",encoded(base),"player_y",Double.toString(player.getY()),
            "y_calculated_from","REAL_GRASS_HEIGHTMAP_NOT_PLAYER_Y");
        if(!fixture.preflight()){
            log.result("B2_FIXTURE_PREFLIGHT","FAIL","NON_AIR_OR_NON_GRASS;NO_WORLD_WRITES");
            halted=true;tell(player,"Byggplats blockerad; inga block skrivna. Ny varld eller export.");return;
        }
        state.anchor=encoded(base);state.player=player.getUUID().toString();
        state.stage(-1); // fail-closed quarantine if build is interrupted
        if(!fixture.build(log)){halted=true;return;}
        try{new A0B2Journal(fixture,state).stage(log);}catch(Exception x){log.result("JOURNAL_STAGE_EXCEPTION","FAIL",x.toString());halted=true;return;}
        try{new A0B2Cash(fixture,state.run).seed(log);}catch(Exception x){log.result("CASH_SEED_EXCEPTION","FAIL",x.toString());halted=true;return;}
        try{A0B2Npc.spawn(fixture,state,log);}catch(Exception x){log.result("NPC_SPAWN_EXCEPTION","FAIL",x.toString());halted=true;return;}
        try{
            var clock=world.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
            long original=world.clockManager().getInstance(clock).totalTicks();
            long forward,back,restored;
            try{world.clockManager().setTotalTicks(clock,original+48000L);
                forward=world.clockManager().getInstance(clock).totalTicks();
                world.clockManager().setTotalTicks(clock,original+24000L);
                back=world.clockManager().getInstance(clock).totalTicks();
            }finally{world.clockManager().setTotalTicks(clock,original);}
            restored=world.clockManager().getInstance(clock).totalTicks();
            if(state.timeCursor==0){state.timeCursor=1;state.setDirty();}
            log.result("B2_CLOCK_OCCURRENCE",forward==original+48000L&&back==original+24000L&&restored==original&&state.timeCursor==1?"PASS":"FAIL",
                "ORIGINAL="+original+";FORWARD="+forward+";BACKWARD="+back+";RESTORED="+restored+";OCCURRENCE_ID="+state.timeCursor);
        }catch(Exception x){log.result("B2_CLOCK_EXCEPTION","FAIL",x.toString());}
        log.result("B2_CORE_OWNED_MARKERS",world.getBlockState(fixture.at(A0B2Fixture.CORE_A)).is(Blocks.IRON_BLOCK)
                &&world.getBlockState(fixture.at(A0B2Fixture.CORE_B)).is(Blocks.IRON_BLOCK)?"PASS":"FAIL",
            "TWO_DISTINCT_PHYSICAL_MARKERS;TWO_PLAYER_CONCURRENCY_NOT_PROVED");
        boolean flight=Math.abs(player.getY()-base.getY())>10;
        log.result("B2_FLYING_START_ANCHOR",flight?"PASS":"NOT_RUN",
            "PLAYER_Y="+player.getY()+";FIXTURE_Y="+base.getY()+";HEIGHT_FROM_GROUND=true;FLIGHT_START_OBSERVED="+flight);
        state.stage(1);createdHere=true;
        tell(player,"A0 B2 byggt. Skriv /a0b2 tasks for EXAKTA kommandon. Station: "+xyz(base));
    }
    private void showTasks(ServerPlayer player){
        if(fixture==null){tell(player,"Testplats inte klar. Vanta pa A0-start.");return;}
        BlockPos b=fixture.base;
        var cash=fixture.at(A0B2Fixture.CASH_MANUAL);
        var stale=fixture.at(A0B2Fixture.STALE);
        tell(player,"[1] /tp "+xyz(b.offset(6,2,5))+"   (stationen / manuell kista)");
        tell(player,"[2] Kista "+xyz(cash)+": SHIFT+vansterklicka BADA specialsedlarna (17 och 39) till inventory. LAT VANLIGT PAPPER vara.");
        tell(player,"[3] Flytta 39-sedeln till HOTBAR, stang alla GUI, valj slotten och tryck Q EN gang i varlden nara kistan. /a0b2 audit DIREKT, sedan plocka UPP sedeln.");
        tell(player,"[4] Efter att ha plockat upp sedeln, gor /a0b2 audit igen. Bryt ENDAST stenbrickan vid "+xyz(stale)+". Placera inte tillbaka blocket. /a0b2 audit.");
        tell(player,"[5] Chunk: sta vid stationen, skriv /tp "+xyz(b.offset(512,2,512))+"; vanta 30 SEKUNDER (rakna en halv minut).");
        tell(player,"[6] Atervand med /tp "+xyz(b.offset(6,2,5))+"; vanta 10 sekunder. /a0b2 audit. Kontrollera /a0b2 status.");
        if(createdHere)tell(player,"[7] Efter FAS 1: Spara och STANG HELA Minecraft. Starta BAT och SAMMA VARLD igen.");
        else tell(player,"[7] Efter omstart: /a0b2 finish (nara stationen). Stang sedan Minecraft, skicka A0-evidence-export.zip.");
        tell(player,"Inget av stegen far goras i en viktig varld. Om du skippar en handling blir just den kontrollen NOT_RUN.");
    }
    private void audit(ServerPlayer player){
        if(state==null||fixture==null||log==null){tell(player,"Ingen aktiv A0 B2-korning.");return;}
        if(!fixture.level.hasChunkAt(fixture.base)){tell(player,"Stationen ej laddad. /tp "+xyz(fixture.base.offset(6,2,5)));return;}
        new A0B2Cash(fixture,state.run).transfer(log,!createdHere);
        new A0B2Cash(fixture,state.run).manual(player,log,!createdHere);
        if(new A0B2Cash(fixture,state.run).seesDroppedNote()&&!state.cashDropObserved){
            state.cashDropObserved=true;state.setDirty();
            log.event("cashlot_real_item_entity_observed","lot_value","39","phase",createdHere?"1":"2");
        }
        A0B2Npc.tick(fixture,state,log);
        tell(player,"Audit loggad: se A0-export. Chunk unload="+state.chunkUnloaded+", rejoin="+state.chunkRejoined);
    }
    private void finish(ServerPlayer player){
        if(state==null||fixture==null||log==null){tell(player,"A0 B2 inte redo.");return;}
        if(createdHere||!phase2Ready){tell(player,"Finish krav: spara och starta om Minecraft med SAMMA varld (FAS 2).");return;}
        if(!fixture.level.hasChunkAt(fixture.base)){tell(player,"Stationen ej laddad, /tp "+xyz(fixture.base.offset(6,2,5)));return;}
        try{
            boolean samePlayer=state.player.equals(player.getUUID().toString());
            log.result("B2_SAVEDDATA_REAL_RESTART",samePlayer&&state.stage==1&&!state.gatewaySnapshot.isBlank()?"PASS":"FAIL",
                "SAME_PLAYER="+samePlayer+";ORIGINAL_RUN="+state.run+";GATEWAY_BYTES="+state.gatewaySnapshot.length());
            new A0B2Journal(fixture,state).reload(log);
            new A0B2Cash(fixture,state.run).transfer(log,true);
            new A0B2Cash(fixture,state.run).manual(player,log,true);
            log.result("CASH_PHYSICAL_DROP_OBSERVED",state.cashDropObserved?"PASS":"NOT_RUN",
                "CUSTOM_DATA_CASHLOT_39_OBSERVED_AS_REAL_ITEM_ENTITY="+state.cashDropObserved+
                ";FINAL_CONSERVATION_CHECKED_SEPARATELY");
            log.result("CASH_ITEMENTITY_PICKED_UP",!state.cashDropObserved?"NOT_RUN":
                new A0B2Cash(fixture,state.run).lotInPlayer(player,7)?"PASS":"FAIL",
                "LOT_39_BACK_IN_PLAYER_INVENTORY="+new A0B2Cash(fixture,state.run).lotInPlayer(player,7));
            A0B2Npc.finish(fixture,state,log);
            log.result("B2_OCCURRENCE_ONCE_RESTART",state.timeCursor==1?"PASS":"FAIL",
                "DURABLE_OCCURRENCE_CURSOR="+state.timeCursor+";NO_DUPLICATE_RENT_ACTION");
            log.result("CORE_TWO_PLAYER_RACE","NOT_RUN","REQUIRES_TWO_REAL_PLAYERS_CONNECTED_TO_SAME_SERVER;SINGLEPLAYER_FIXTURE");
            log.result("CONCURRENT_TWO_PLAYER_INVENTORY","NOT_RUN","REQUIRES_TWO_REAL_CLIENTS_WITH_SIMULTANEOUS_CHEST_ACTIONS");
            log.result("VANILLA_SLEEP_PARTICIPANTS","NOT_RUN","REQUIRES_MULTIPLAYER_BED_AND_CLOCK_POLICY_TEST");
            log.result("HARD_PROCESS_KILL_RECONCILIATION","NOT_RUN","THIS_RUN_USES_NORMAL_SAVE_QUIT;NO_HARD_KILL_INJECTED");
            log.result("REGISTERED_PRODUCTION_CURRENCY_ITEM","NOT_RUN","PROBE_USES_PAPER_WITH_REAL_DATA_COMPONENTS;PRODUCTION_ITEM_NOT_REGISTERED");
            log.result("ATOMIC_CHUNK_AND_SAVEDDATA_COMMIT","NOT_RUN","RESTART_READBACK_IS_NOT_ATOMIC_HARD_CRASH_PROOF");
            state.stage(2);
            log.finish();
            tell(player,"FAS 2 SLUT: suite_complete skrivet. Avsluta Minecraft och skicka A0-evidence-export.zip.");
        }catch(Exception x){log.result("B2_FINISH_EXCEPTION","FAIL",x.toString());tell(player,"Finish-fel: "+x);}
    }
    @SubscribeEvent public void commands(RegisterCommandsEvent e){
        CommandDispatcher<CommandSourceStack> d=e.getDispatcher();
        d.register(Commands.literal("a0b2")
            .then(Commands.literal("tasks").executes(c->{showTasks(c.getSource().getPlayerOrException());return 1;}))
            .then(Commands.literal("status").executes(c->{
                var p=c.getSource().getPlayerOrException();
                tell(p,"run="+(state==null?"LOADING":state.run)+";stage="+(state==null?"?":state.stage)+
                    ";phase2_ready="+phase2Ready+";chunk_unloaded="+(state!=null&&state.chunkUnloaded)+
                    ";chunk_rejoined="+(state!=null&&state.chunkRejoined));return 1;}))
            .then(Commands.literal("audit").executes(c->{audit(c.getSource().getPlayerOrException());return 1;}))
            .then(Commands.literal("finish").executes(c->{finish(c.getSource().getPlayerOrException());return 1;}))
        );
    }
}
