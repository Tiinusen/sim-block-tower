package com.simblocktower.a3;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Disposable A3 NeoForge probe. NOT production SimBlockTower code.
 * Scope: a few actual world writes, vanilla villager path, reload identity, and evidence cleanup.
 * Run ONLY in a dedicated, disposable Creative superflat world, alone.
 */
@Mod(WorldNpcProbe.MOD_ID)
public final class WorldNpcProbe {
    static final String MOD_ID = "sbta3probe";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String ID_PREFIX = "sbta3-id-";
    private static final String UUID_PREFIX = "sbta3-uuid-";
    // Five seconds of SERVER time after the entire fixture and NPC exist.
    // The server tick loop keeps running; only the probe Villager AI is paused.
    private static final int OBSERVATION_PAUSE_TICKS = 100;
    private Run run;
    private NavSuite navSuite;
    private A3WorksiteSuite worksiteSuite;
    private A3CrowdSuite crowdSuite;
    private A3TrafficDifferentialSuite trafficDifferentialSuite;
    private A3RouteAuthoritySuite routeAuthoritySuite;
    private A3RouteReadinessSuite routeReadinessSuite;
    private A3RouteIntegrationSuite routeIntegrationSuite;
    private A3DoorDifferentialSuite doorDifferentialSuite;
    private A3DoorArrivalPrecisionSuite arrivalPrecisionSuite;
    private A3PersistentQueueSuite persistentQueueSuite;
    private A3TravelAuthoritySuite travelAuthoritySuite;
    private A3QueueHandoffSuite queueHandoffSuite;
    private A3ShaftPrerequisiteSuite shaftPrerequisiteSuite;
    private A3ShaftLandingSuite shaftLandingSuite;
    private A3ScaffoldRouteSuite scaffoldRouteSuite;
    private A3NativeScaffoldSuite nativeScaffoldSuite;
    private A3SharedScaffoldSuite sharedScaffoldSuite;
    private A3JustInTimeScaffoldSuite justInTimeScaffoldSuite;
    private A3FloorTakeoverSuite floorTakeoverSuite;
    private A3MilestoneG2BatchSuite milestoneG2BatchSuite;
    private A3PhysicalLiftSuite physicalLiftSuite;
    private A3LiftFleetPilotSuite liftFleetPilotSuite;
    private A3ThreeLaneShaftSuite threeLaneSuite;
    private int autoWorldTicks;
    private boolean autoSuiteAttempted;


    public WorldNpcProbe(IEventBus bus, ModContainer ignored) {
        A3NativeScaffoldBlocks.register(bus);
        NeoForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void registerCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal("a3")
                .then(Commands.literal("prepare").executes(c -> prepare(c.getSource().getPlayerOrException())))
                .then(Commands.literal("cell_write").executes(c -> cellWrite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("cell_stale").executes(c -> cellStale(c.getSource().getPlayerOrException())))
                .then(Commands.literal("cell_lease").executes(c -> cellLease(c.getSource().getPlayerOrException())))
                .then(Commands.literal("cell_blockentity").executes(c -> cellBlockEntity(c.getSource().getPlayerOrException())))
                .then(Commands.literal("cell_external").executes(c -> cellExternal(c.getSource().getPlayerOrException())))
                .then(Commands.literal("cell_check").executes(c -> cellCheck(c.getSource().getPlayerOrException())))
                .then(Commands.literal("maze_open").executes(c -> maze(c.getSource().getPlayerOrException(), 0)))
                .then(Commands.literal("maze_basic").executes(c -> maze(c.getSource().getPlayerOrException(), 1)))
                .then(Commands.literal("maze").executes(c -> maze(c.getSource().getPlayerOrException(), 1)))
                .then(Commands.literal("maze_detour").executes(c -> maze(c.getSource().getPlayerOrException(), 2)))
                .then(Commands.literal("nav_suite").executes(c -> navSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("nav_height_suite").executes(c -> navHeightSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("nav_barrier_suite").executes(c -> navBarrierSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("nav_gate_recovery_suite").executes(c -> navGateRecoverySuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("nav_dynamic_suite").executes(c -> navDynamicSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("nav_floor_suite").executes(c -> navFloorSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("worksite_suite").executes(c -> worksiteSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("traffic_suite").executes(c -> trafficSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("traffic_diff_suite").executes(c -> trafficDiffSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("route_authority_suite").executes(c -> routeAuthoritySuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("route_readiness_suite").executes(c -> routeReadinessSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("route_integration_suite").executes(c -> routeIntegrationSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("door_differential_suite").executes(c -> doorDifferentialSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("door_arrival_suite").executes(c -> arrivalPrecisionSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("persistent_queue_suite").executes(c -> persistentQueueSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("travel_authority_suite").executes(c -> travelAuthoritySuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("test").executes(c -> latestAutomaticSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("bank_two_car_suite").executes(c -> liftFleetPilotSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("three_lane_shaft_suite").executes(c -> threeLaneShaftSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("queue_handoff_suite").executes(c -> queueHandoffSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("shaft_prerequisite_suite").executes(c -> shaftPrerequisiteSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("shaft_landing_suite").executes(c -> shaftLandingSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("scaffold_route_suite").executes(c -> scaffoldRouteSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("native_scaffold_batch").executes(c -> nativeScaffoldBatch(c.getSource().getPlayerOrException())))
                .then(Commands.literal("shared_scaffold_suite").executes(c -> sharedScaffoldSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("lazy_scaffold_suite").executes(c -> justInTimeScaffoldSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("floor_takeover_suite").executes(c -> floorTakeoverSuite(c.getSource().getPlayerOrException())))
                .then(Commands.literal("npc_arm").executes(c -> npcArm(c.getSource().getPlayerOrException())))
                .then(Commands.literal("npc_check").executes(c -> npcCheck(c.getSource().getPlayerOrException())))
                .then(Commands.literal("drops").executes(c -> drops(c.getSource().getPlayerOrException())))
                .then(Commands.literal("report").executes(c -> report(c.getSource().getPlayerOrException()))));
    }

    private int prepare(ServerPlayer p) {
        return prepareAt(p, null);
    }

    // All automatic suites pass a suite-fixed ground anchor. Manual /prepare remains unchanged.
    private int prepareAt(ServerPlayer p, BlockPos suiteGroundAnchor) {
        if (justInTimeScaffoldSuite != null || sharedScaffoldSuite != null || nativeScaffoldSuite != null || scaffoldRouteSuite != null || shaftPrerequisiteSuite != null || shaftLandingSuite != null) { say(p,"A3: Schaktprov aktivt."); return 0; }
        if (queueHandoffSuite != null) { say(p,"A3: Ko-overlamningssvit aktiv."); return 0; }
        if (worksiteSuite != null || crowdSuite != null || trafficDifferentialSuite != null || (routeAuthoritySuite != null || (routeReadinessSuite != null || routeIntegrationSuite != null || (doorDifferentialSuite != null || (arrivalPrecisionSuite != null || (persistentQueueSuite != null || travelAuthoritySuite != null)))))) { say(p,"A3: Testsvit aktiv. Avsluta den innan prepare."); return 0; }
        if (navSuite != null && !navSuite.startingStage) {
            say(p, "A3: Navigationsserien kor. Vanta tills den ar klar; ingen manuell prepare behovs."); return 0;
        }
        ServerLevel level = p.level();
        if (run != null && !run.completed) {
            say(p, "A3: Kör /a3 report innan nästa prepare (eller starta om en disposable testvärld vid fel).");
            return 0;
        }
        BlockPos origin = suiteGroundAnchor != null ? suiteGroundAnchor
                : run == null ? p.blockPosition() : run.origin;
        if (run != null && (!run.dimension.equals(level.dimension().toString()) || !run.player.equals(p.getUUID()))) {
            say(p, "A3: Byt till samma spelare/testdimension."); return 0;
        }
        // Remove ONLY fixtures this probe recorded in this process. Never reset arbitrary player buildings.
        if (run != null) {
            for (BlockPos b : run.ownedBlocks) {
                if (level.hasChunkAt(b)) level.setBlockAndUpdate(b, Blocks.AIR.defaultBlockState());
            }
            if (run.npc != null && level.getEntity(run.npc) instanceof Villager v
                    && v.entityTags().contains(ID_PREFIX + run.id)) v.discard();
        }
        BlockPos marker = origin.offset(3, 0, 0), cell = marker.above();
        if ((!level.getBlockState(marker).isAir() && (run == null || !run.ownedBlocks.contains(marker)))
                || !level.getBlockState(cell).isAir()) {
            say(p, "A3: Markerområdet (3 block österut) är upptaget. Stå på en fri, platt testyta.");
            return 0;
        }
        level.setBlockAndUpdate(marker, Blocks.GOLD_BLOCK.defaultBlockState());
        Run fresh = new Run(UUID.randomUUID().toString(), p.getUUID(), level, origin, marker, cell);
        fresh.ownedBlocks.add(marker);
        run = fresh;
        log(fresh, "prepare", "origin", origin.toShortString(), "cell", cell.toShortString(),
                "java", System.getProperty("java.version"));
        say(p, "A3 READY. Guldblocket 3 block österut markerar skrivcellen OVANPÅ. Välj ett scenario.");
        return 1;
    }

    private boolean valid(ServerPlayer p) {
        if (run == null || run.completed || !p.getUUID().equals(run.player) || run.level != p.level()) {
            say(p, "A3: Kör /a3 prepare först (och inte efter att testet avslutats)."); return false;
        }
        if (run.kind != null) { say(p, "A3: Scenariot har redan startats. Kör /a3 report."); return false; }
        return true;
    }

    private boolean gateway(Run r, long expected, String requester, BlockState desired) {
        String reason = "";
        if (!r.level.hasChunkAt(r.cell)) reason = "unloaded";
        else if (!"SHELL".equals(requester)) reason = "lease_owner";
        else if (r.revision != expected) reason = "stale_revision";
        else if (r.level.getBlockEntity(r.cell) != null) reason = "block_entity_present";
        else if (!r.level.getBlockState(r.cell).equals(r.snapshot)) reason = "external_world_edit";
        if (!reason.isEmpty()) {
            log(r, "write_refused", "reason", reason, "expected_revision", Long.toString(expected),
                    "current_revision", Long.toString(r.revision), "world_block", r.level.getBlockState(r.cell).getBlock().toString());
            r.refusals++; r.lastRefusal = reason; return false;
        }
        boolean wrote = r.level.setBlockAndUpdate(r.cell, desired);
        if (wrote && r.level.getBlockState(r.cell).equals(desired)) {
            r.revision++; r.snapshot = desired;
            if (!r.ownedBlocks.contains(r.cell)) r.ownedBlocks.add(r.cell);
            log(r, "write_commit", "revision", Long.toString(r.revision), "block", desired.getBlock().toString());
            return true;
        }
        log(r, "write_failure", "reason", "set_block_not_confirmed");
        return false;
    }

    private int cellWrite(ServerPlayer p) {
        if (!valid(p)) return 0; run.kind = "cell_write";
        run.firstAccepted = gateway(run, 0, "SHELL", Blocks.STONE.defaultBlockState());
        say(p, "A3 cell_write klar. Kör /a3 report."); return 1;
    }
    private int cellStale(ServerPlayer p) {
        if (!valid(p)) return 0; run.kind = "cell_stale";
        run.firstAccepted = gateway(run, 0, "SHELL", Blocks.STONE.defaultBlockState());
        run.secondAccepted = gateway(run, 0, "SHELL", Blocks.DIRT.defaultBlockState());
        say(p, "A3 cell_stale klar. Kör /a3 report."); return 1;
    }
    private int cellLease(ServerPlayer p) {
        if (!valid(p)) return 0; run.kind = "cell_lease";
        run.firstAccepted = gateway(run, 0, "LIFT", Blocks.STONE.defaultBlockState());
        say(p, "A3 cell_lease klar. Kör /a3 report."); return 1;
    }
    private int cellBlockEntity(ServerPlayer p) {
        if (!valid(p)) return 0; run.kind = "cell_blockentity";
        run.level.setBlockAndUpdate(run.cell, Blocks.CHEST.defaultBlockState());
        run.ownedBlocks.add(run.cell);
        run.snapshot = Blocks.CHEST.defaultBlockState();
        run.firstAccepted = gateway(run, 0, "SHELL", Blocks.STONE.defaultBlockState());
        say(p, "A3 cell_blockentity klar. Kör /a3 report."); return 1;
    }
    private int cellExternal(ServerPlayer p) {
        if (!valid(p)) return 0; run.kind = "cell_external";
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT,1));
        log(run,"fixture_item_equipped","item","minecraft:dirt","count","1");
        say(p, "A3: Ett Dirt-block har utrustats i handen. Placera det pa guldblocket och kor /a3 cell_check.");
        return 1;
    }
    private int cellCheck(ServerPlayer p) {
        if (run == null || !"cell_external".equals(run.kind) || run.completed) return 0;
        run.externalSeen = run.level.getBlockState(run.cell).is(Blocks.DIRT);
        if (run.externalSeen && !run.ownedBlocks.contains(run.cell)) run.ownedBlocks.add(run.cell); // test-owned cell, reset next prepare
        run.firstAccepted = gateway(run, 0, "SHELL", Blocks.STONE.defaultBlockState());
        log(run, "external_check", "dirt_seen", Boolean.toString(run.externalSeen));
        if (run.externalSeen) {
            say(p,"A3 cell_check: dirt observerat. Slutrapport skapas automatiskt.");
            return report(p);
        }
        say(p,"A3 cell_check: Dirt hittades inte. Kontrollera blocket och prova cell_check igen.");
        return 1;
    }

    /** Old flat-ground suite is retained for explicit regression debugging ONLY. */
    private int navSuite(ServerPlayer p) {
        if (navSuite != null || worksiteSuite != null || crowdSuite != null || trafficDifferentialSuite != null || (routeAuthoritySuite != null || (routeReadinessSuite != null || routeIntegrationSuite != null || (doorDifferentialSuite != null || (arrivalPrecisionSuite != null || (persistentQueueSuite != null || travelAuthoritySuite != null)))))) {
            say(p,"A3: Navigationsserien kor redan. Vanta pa automatisk rapport."); return 0;
        }
        if (run != null && !run.completed) {
            say(p,"A3: Ett tidigare scenario ar aktivt. Avsluta det innan nav_suite."); return 0;
        }
        navSuite = new NavSuite(p, false);
        say(p,"A3 nav_suite: C0 + C1 + C2 kor automatiskt. Ror inte NPC eller banorna. Ingen /report behovs.");
        if (!startSuiteStage()) { navSuite = null; return 0; }
        return 1;
    }

    /** NEW: three height-only experiments; do not rerun the already PASSed C0-C2. */
    private int navHeightSuite(ServerPlayer p) {
        if (navSuite != null || worksiteSuite != null || crowdSuite != null || trafficDifferentialSuite != null || (routeAuthoritySuite != null || (routeReadinessSuite != null || routeIntegrationSuite != null || (doorDifferentialSuite != null || (arrivalPrecisionSuite != null || (persistentQueueSuite != null || travelAuthoritySuite != null))))) || (run != null && !run.completed)) {
            say(p,"A3: Ett annat scenario ar aktivt. Avsluta det forst.");
            return 0;
        }
        navSuite = new NavSuite(p, true);
        say(p,"A3 HEIGHT: C4 steg upp/ned, C5 plattform och C6 nedstigning kor automatiskt. Ingen /report.");
        if (!startSuiteStage()) { navSuite = null; return 0; }
        return 1;
    }

    /** A3 v8: ONLY new PoC risks, preserving earlier scoped PASS scenarios. */
    private int navBarrierSuite(ServerPlayer p) {
        if (navSuite != null || worksiteSuite != null || crowdSuite != null || trafficDifferentialSuite != null || (routeAuthoritySuite != null || (routeReadinessSuite != null || routeIntegrationSuite != null || (doorDifferentialSuite != null || (arrivalPrecisionSuite != null || (persistentQueueSuite != null || travelAuthoritySuite != null))))) || (run != null && !run.completed)) {
            say(p, "A3: Annat scenario aktivt. Avsluta det forst."); return 0;
        }
        navSuite = new NavSuite(p,"barrier");
        say(p,"A3 BARRIER: dorrlage, grindar, staket, upptagen byggcell och rorelsestabilitet testas automatiskt.");
        if (!startSuiteStage()) {navSuite = null; return 0;}
        return 1;
    }

    /** v9: two NEW access-boundary probes; v8 D0-W0 need not be rerun. */
    private int navGateRecoverySuite(ServerPlayer p) {
        if (navSuite != null || worksiteSuite != null || crowdSuite != null || trafficDifferentialSuite != null || (routeAuthoritySuite != null || (routeReadinessSuite != null || routeIntegrationSuite != null || (doorDifferentialSuite != null || (arrivalPrecisionSuite != null || (persistentQueueSuite != null || travelAuthoritySuite != null))))) || (run != null && !run.completed)) {
            say(p, "A3: Ett annat scenario ar aktivt. Avsluta det forst."); return 0;
        }
        navSuite = new NavSuite(p, "gate_recovery");
        say(p, "A3 GATE RECOVERY: G2 oppna grind, G3 oppna + be om ny vanilla-rutt. Fast testyta. Ingen /report.");
        if (!startSuiteStage()) { navSuite = null; return 0; }
        return 1;
    }

    /** v10: NEW mid-trip obstacle experiments. Historic PASS tests remain out of the suite. */
    private int navDynamicSuite(ServerPlayer p) {
        if (navSuite != null || worksiteSuite != null || crowdSuite != null || trafficDifferentialSuite != null || (routeAuthoritySuite != null || (routeReadinessSuite != null || routeIntegrationSuite != null || (doorDifferentialSuite != null || (arrivalPrecisionSuite != null || (persistentQueueSuite != null || travelAuthoritySuite != null))))) || (run != null && !run.completed)) {
            say(p, "A3: Ett annat scenario ar aktivt. Avsluta det forst."); return 0;
        }
        navSuite = new NavSuite(p, "dynamic");
        say(p, "A3 DYNAMIC: tva NYA hinderprov. Bana + NPC visas forst; fem sekunders stillastaende observationspaus fore varje start.");
        if (!startSuiteStage()) { navSuite = null; return 0; }
        return 1;
    }

    /** v11: NEW 3D floor/stair/roof probes; no historic A3 tests are rerun. */
    private int navFloorSuite(ServerPlayer p) {
        if (navSuite != null || worksiteSuite != null || crowdSuite != null || trafficDifferentialSuite != null || (routeAuthoritySuite != null || (routeReadinessSuite != null || routeIntegrationSuite != null || (doorDifferentialSuite != null || (arrivalPrecisionSuite != null || (persistentQueueSuite != null || travelAuthoritySuite != null))))) || (run != null && !run.completed)) {
            say(p, "A3: Ett annat scenario ar aktivt. Avsluta det forst."); return 0;
        }
        navSuite = new NavSuite(p, "floor");
        say(p, "A3 FLOOR_SUITE: 7 NYA prov. Fasta koordinater + 5 sekunders observation fore varje NPC-start.");
        if (!startSuiteStage()) { navSuite = null; return 0; }
        return 1;
    }

    /** D1 M1: independent, scoped four-test worksite/door probe. */
    private int worksiteSuite(ServerPlayer p) {
        if (worksiteSuite != null || crowdSuite != null || trafficDifferentialSuite != null || (routeAuthoritySuite != null || (routeReadinessSuite != null || routeIntegrationSuite != null || (doorDifferentialSuite != null || (arrivalPrecisionSuite != null || (persistentQueueSuite != null || travelAuthoritySuite != null))))) || navSuite != null || (run != null && !run.completed)) {
            say(p, "A3: En annan serie ar aktiv. Avsluta den forst.");
            return 0;
        }
        worksiteSuite = A3WorksiteSuite.start(p);
        return worksiteSuite == null ? 0 : 1;
    }

    /** D1 M2: multi-NPC traffic contention with one fixed origin and automatic reports. */
    private int trafficSuite(ServerPlayer p) {
        if (worksiteSuite != null || crowdSuite != null || trafficDifferentialSuite != null || (routeAuthoritySuite != null || (routeReadinessSuite != null || routeIntegrationSuite != null || (doorDifferentialSuite != null || (arrivalPrecisionSuite != null || (persistentQueueSuite != null || travelAuthoritySuite != null))))) || navSuite != null || (run != null && !run.completed)) {
            say(p, "A3: En annan serie ar aktiv. Avsluta den forst.");
            return 0;
        }
        crowdSuite = A3CrowdSuite.start(p);
        return crowdSuite == null ? 0 : 1;
    }

    /** D1 M2 follow-up: baseline geometry vs multi-entity congestion, not a production controller. */
    private int trafficDiffSuite(ServerPlayer p) {
        if (worksiteSuite != null || crowdSuite != null || trafficDifferentialSuite != null || (routeAuthoritySuite != null || (routeReadinessSuite != null || routeIntegrationSuite != null || (doorDifferentialSuite != null || (arrivalPrecisionSuite != null || (persistentQueueSuite != null || travelAuthoritySuite != null))))) || navSuite != null || (run != null && !run.completed)) {
            say(p, "A3: Annan testsvit aktiv. Avsluta den forst.");
            return 0;
        }
        trafficDifferentialSuite = A3TrafficDifferentialSuite.start(p);
        return trafficDifferentialSuite == null ? 0 : 1;
    }

    /** D1 M3b: bounded readiness and owner-vs-Brain authority diagnostics. */
    private int routeReadinessSuite(ServerPlayer p) {
        if (worksiteSuite != null || crowdSuite != null || trafficDifferentialSuite != null
                || routeAuthoritySuite != null || (routeReadinessSuite != null || routeIntegrationSuite != null || (doorDifferentialSuite != null || (arrivalPrecisionSuite != null || (persistentQueueSuite != null || travelAuthoritySuite != null)))) || navSuite != null
                || (run != null && !run.completed)) {
            say(p, "A3: En annan testserie ar aktiv. Avsluta den forst.");
            return 0;
        }
        routeReadinessSuite = A3RouteReadinessSuite.start(p);
        return routeReadinessSuite == null ? 0 : 1;
    }

    /** D1 M3c: route loss injection and first real door/traffic integration probes. */
    private int routeIntegrationSuite(ServerPlayer p) {
        if (worksiteSuite != null || crowdSuite != null || trafficDifferentialSuite != null
                || routeAuthoritySuite != null || routeReadinessSuite != null || routeIntegrationSuite != null || (doorDifferentialSuite != null || (arrivalPrecisionSuite != null || (persistentQueueSuite != null || travelAuthoritySuite != null)))
                || navSuite != null || (run != null && !run.completed)) {
            say(p, "A3: Annan testsvit aktiv. Avsluta den forst.");
            return 0;
        }
        routeIntegrationSuite = A3RouteIntegrationSuite.start(p);
        return routeIntegrationSuite == null ? 0 : 1;
    }

    /** D1 M24-M26: compare three physical door passage/replan contracts. */
    private int doorDifferentialSuite(ServerPlayer p) {
        if (worksiteSuite != null || crowdSuite != null || trafficDifferentialSuite != null
                || routeAuthoritySuite != null || routeReadinessSuite != null || routeIntegrationSuite != null
                || (doorDifferentialSuite != null || (arrivalPrecisionSuite != null || (persistentQueueSuite != null || travelAuthoritySuite != null))) || navSuite != null || (run != null && !run.completed)) {
            say(p, "A3: Annan testsvit aktiv. Avsluta den forst.");
            return 0;
        }
        doorDifferentialSuite = A3DoorDifferentialSuite.start(p);
        return doorDifferentialSuite == null ? 0 : 1;
    }


    /** D1 M27-M29: exact arrival in physical goal cell with PathNavigation reachRange 0. */
    /** D1 M30-M32: persistent physical queues, repeated passage lease, +5 stairs F0→F1. */
    private int persistentQueueSuite(ServerPlayer p) {
        if (worksiteSuite != null || crowdSuite != null || trafficDifferentialSuite != null
                || routeAuthoritySuite != null || routeReadinessSuite != null || routeIntegrationSuite != null
                || doorDifferentialSuite != null || arrivalPrecisionSuite != null || (persistentQueueSuite != null || travelAuthoritySuite != null)
                || navSuite != null || (run != null && !run.completed)) {
            say(p, "A3: Annan testsvit aktiv. Avsluta den forst.");
            return 0;
        }
        persistentQueueSuite=A3PersistentQueueSuite.start(p);
        return persistentQueueSuite==null?0:1;
    }

    /** D1 M37-M40: isolated Brain-override and bounded recovery differential. */
    private int travelAuthoritySuite(ServerPlayer p) {
        if (worksiteSuite != null || crowdSuite != null || trafficDifferentialSuite != null
                || routeAuthoritySuite != null || routeReadinessSuite != null || routeIntegrationSuite != null
                || doorDifferentialSuite != null || arrivalPrecisionSuite != null
                || persistentQueueSuite != null || travelAuthoritySuite != null
                || navSuite != null || (run != null && !run.completed)) {
            say(p,"A3: Annan testsvit aktiv. Avsluta den forst.");return 0;
        }
        travelAuthoritySuite=A3TravelAuthoritySuite.start(p);
        return travelAuthoritySuite==null?0:1;
    }

    /** Stable player-facing command. For each A3 release, only this delegation changes. */
    /** One stable user command, versioned implementation behind it. */
    private int latestAutomaticSuite(ServerPlayer p) {
        return threeLaneShaftSuite(p);
    }
    /** G2 TL0-TL9 + PX10-PX20: shared UP/DOWN/DOCK shaft, three PoC profiles. */
    private int threeLaneShaftSuite(ServerPlayer p) {
        if(threeLaneSuite != null || liftFleetPilotSuite != null || physicalLiftSuite != null ||
           milestoneG2BatchSuite != null || floorTakeoverSuite != null ||
           justInTimeScaffoldSuite != null || sharedScaffoldSuite != null ||
           nativeScaffoldSuite != null || navSuite != null || (run != null && !run.completed)) {
            say(p,"A3: Annan testsvit aktiv.");return 0;
        }
        threeLaneSuite=A3ThreeLaneShaftSuite.start(p);
        return threeLaneSuite==null?0:1;
    }
    /** G2 BF0-BF7, two physical cabins and three actual station floors. */
    private int liftFleetPilotSuite(ServerPlayer p) {
        if(liftFleetPilotSuite != null || physicalLiftSuite != null || milestoneG2BatchSuite != null ||
           floorTakeoverSuite != null || justInTimeScaffoldSuite != null || sharedScaffoldSuite != null ||
           nativeScaffoldSuite != null || navSuite != null || (run != null && !run.completed)) {
            say(p,"A3: Annan testsvit aktiv. Avsluta den forst.");return 0;
        }
        liftFleetPilotSuite=A3LiftFleetPilotSuite.start(p);
        return liftFleetPilotSuite==null?0:1;
    }
    private int physicalLiftSuite(ServerPlayer p) {
        if(physicalLiftSuite != null || milestoneG2BatchSuite != null || floorTakeoverSuite != null ||
            justInTimeScaffoldSuite != null || sharedScaffoldSuite != null ||
            nativeScaffoldSuite != null || navSuite != null || (run != null && !run.completed)) {
            say(p,"A3: Annan testsvit aktiv. Avsluta den forst.");return 0;
        }
        physicalLiftSuite=A3PhysicalLiftSuite.start(p);
        return physicalLiftSuite==null?0:1;
    }
    private int milestoneG2BatchSuite(ServerPlayer p) {
        if(physicalLiftSuite != null || milestoneG2BatchSuite != null || floorTakeoverSuite != null ||
            justInTimeScaffoldSuite != null || sharedScaffoldSuite != null ||
            nativeScaffoldSuite != null || navSuite != null ||
            (run != null && !run.completed)) {
            say(p,"A3: En annan testserie ar aktiv.");return 0;
        }
        milestoneG2BatchSuite=A3MilestoneG2BatchSuite.start(p);
        return milestoneG2BatchSuite==null?0:1;
    }
    private int floorTakeoverSuite(ServerPlayer p) {
        if(floorTakeoverSuite!=null || justInTimeScaffoldSuite!=null || sharedScaffoldSuite!=null ||
           nativeScaffoldSuite!=null || scaffoldRouteSuite!=null || shaftPrerequisiteSuite!=null ||
           shaftLandingSuite!=null || queueHandoffSuite!=null || navSuite!=null ||
           (run!=null&&!run.completed) || worksiteSuite!=null || crowdSuite!=null ||
           trafficDifferentialSuite!=null || routeAuthoritySuite!=null || routeReadinessSuite!=null ||
           routeIntegrationSuite!=null || doorDifferentialSuite!=null || arrivalPrecisionSuite!=null ||
           persistentQueueSuite!=null || travelAuthoritySuite!=null) {
            say(p,"A3: En annan testserie ar aktiv.");return 0;
        }
        floorTakeoverSuite=A3FloorTakeoverSuite.start(p);
        return floorTakeoverSuite==null?0:1;
    }

    private int justInTimeScaffoldSuite(ServerPlayer p) {
        if (justInTimeScaffoldSuite!=null || sharedScaffoldSuite!=null || nativeScaffoldSuite!=null ||
            scaffoldRouteSuite!=null || shaftPrerequisiteSuite!=null || shaftLandingSuite!=null ||
            queueHandoffSuite!=null || navSuite!=null || (run!=null&&!run.completed) ||
            worksiteSuite!=null || crowdSuite!=null || trafficDifferentialSuite!=null ||
            routeAuthoritySuite!=null || routeReadinessSuite!=null || routeIntegrationSuite!=null ||
            doorDifferentialSuite!=null || arrivalPrecisionSuite!=null || persistentQueueSuite!=null ||
            travelAuthoritySuite!=null) {
            say(p,"A3: Annan testsvit aktiv."); return 0;
        }
        justInTimeScaffoldSuite=A3JustInTimeScaffoldSuite.start(p);
        return justInTimeScaffoldSuite==null?0:1;
    }

    private int sharedScaffoldSuite(ServerPlayer p) {
        if(justInTimeScaffoldSuite!=null || sharedScaffoldSuite!=null || nativeScaffoldSuite!=null || scaffoldRouteSuite!=null || shaftLandingSuite!=null ||
            shaftPrerequisiteSuite!=null || queueHandoffSuite!=null || navSuite!=null ||
            worksiteSuite!=null || crowdSuite!=null || trafficDifferentialSuite!=null ||
            routeAuthoritySuite!=null || routeReadinessSuite!=null || routeIntegrationSuite!=null ||
            doorDifferentialSuite!=null || arrivalPrecisionSuite!=null || persistentQueueSuite!=null ||
            travelAuthoritySuite!=null || (run!=null&&!run.completed)) {
            say(p,"A3: En annan testserie ar aktiv.");return 0;
        }
        sharedScaffoldSuite=A3SharedScaffoldSuite.start(p);
        return sharedScaffoldSuite==null?0:1;
    }

    private int nativeScaffoldBatch(ServerPlayer p) {
        if(justInTimeScaffoldSuite!=null || sharedScaffoldSuite!=null || nativeScaffoldSuite!=null || scaffoldRouteSuite!=null || shaftLandingSuite!=null ||
            shaftPrerequisiteSuite!=null || queueHandoffSuite!=null || navSuite!=null ||
            worksiteSuite!=null || crowdSuite!=null || trafficDifferentialSuite!=null ||
            routeAuthoritySuite!=null || routeReadinessSuite!=null || routeIntegrationSuite!=null ||
            doorDifferentialSuite!=null || arrivalPrecisionSuite!=null || persistentQueueSuite!=null ||
            travelAuthoritySuite!=null || run!=null&&!run.completed) {
            say(p,"A3: En annan testserie ar redan aktiv. Avsluta forst.");return 0;
        }
        nativeScaffoldSuite=A3NativeScaffoldSuite.start(p);
        return nativeScaffoldSuite==null?0:1;
    }

    private int scaffoldRouteSuite(ServerPlayer p) {
        if (nativeScaffoldSuite != null || scaffoldRouteSuite != null || shaftLandingSuite != null || shaftPrerequisiteSuite != null ||
            queueHandoffSuite != null || navSuite != null || (run != null && !run.completed) ||
            worksiteSuite != null || crowdSuite != null || trafficDifferentialSuite != null ||
            routeAuthoritySuite != null || routeReadinessSuite != null || routeIntegrationSuite != null ||
            doorDifferentialSuite != null || arrivalPrecisionSuite != null || persistentQueueSuite != null ||
            travelAuthoritySuite != null) {
            say(p,"A3: Annan testsvit aktiv. Avsluta den forst.");return 0;
        }
        scaffoldRouteSuite=A3ScaffoldRouteSuite.start(p);
        return scaffoldRouteSuite==null?0:1;
    }

    private int shaftLandingSuite(ServerPlayer p) {
        if (nativeScaffoldSuite != null || scaffoldRouteSuite != null || shaftLandingSuite != null || shaftPrerequisiteSuite != null || queueHandoffSuite != null || navSuite != null ||
            (run != null && !run.completed) || worksiteSuite != null || crowdSuite != null ||
            trafficDifferentialSuite != null || routeAuthoritySuite != null || routeReadinessSuite != null ||
            routeIntegrationSuite != null || doorDifferentialSuite != null || arrivalPrecisionSuite != null ||
            persistentQueueSuite != null || travelAuthoritySuite != null) {
            say(p,"A3: Annan testsvit aktiv. Avsluta den forst.");return 0;
        }
        shaftLandingSuite=A3ShaftLandingSuite.start(p);
        return shaftLandingSuite==null?0:1;
    }

    private int shaftPrerequisiteSuite(ServerPlayer p) {
        if (scaffoldRouteSuite != null || shaftPrerequisiteSuite != null || shaftLandingSuite != null || queueHandoffSuite != null || navSuite != null ||
            (run != null && !run.completed) || worksiteSuite != null || crowdSuite != null ||
            trafficDifferentialSuite != null || routeAuthoritySuite != null || routeReadinessSuite != null ||
            routeIntegrationSuite != null || doorDifferentialSuite != null || arrivalPrecisionSuite != null ||
            persistentQueueSuite != null || travelAuthoritySuite != null) {
            say(p,"A3: Annan testsvit aktiv. Avsluta den forst.");return 0;
        }
        shaftPrerequisiteSuite=A3ShaftPrerequisiteSuite.start(p);
        return shaftPrerequisiteSuite==null?0:1;
    }

    private int queueHandoffSuite(ServerPlayer p) {
        if (justInTimeScaffoldSuite != null || sharedScaffoldSuite != null || nativeScaffoldSuite != null || scaffoldRouteSuite != null || shaftPrerequisiteSuite != null || shaftLandingSuite != null) { say(p,"A3: Schaktprov aktivt."); return 0; }
        if (queueHandoffSuite != null || navSuite != null || (run != null && !run.completed)
                || worksiteSuite != null || crowdSuite != null || trafficDifferentialSuite != null
                || routeAuthoritySuite != null || routeReadinessSuite != null || routeIntegrationSuite != null
                || doorDifferentialSuite != null || arrivalPrecisionSuite != null
                || persistentQueueSuite != null || travelAuthoritySuite != null) {
            say(p,"A3: Annan testsvit aktiv. Avsluta den forst.");return 0;
        }
        queueHandoffSuite=A3QueueHandoffSuite.start(p);
        return queueHandoffSuite==null?0:1;
    }

    private int arrivalPrecisionSuite(ServerPlayer p) {
        if (worksiteSuite != null || crowdSuite != null || trafficDifferentialSuite != null
                || routeAuthoritySuite != null || routeReadinessSuite != null
                || routeIntegrationSuite != null || doorDifferentialSuite != null
                || (arrivalPrecisionSuite != null || (persistentQueueSuite != null || travelAuthoritySuite != null)) || navSuite != null
                || (run != null && !run.completed)) {
            say(p, "A3: En annan testserie ar aktiv. Avsluta den forst.");
            return 0;
        }
        arrivalPrecisionSuite = A3DoorArrivalPrecisionSuite.start(p);
        return arrivalPrecisionSuite == null ? 0 : 1;
    }

    /** Historical M12-M16 route-authority comparison retained for optional diagnostics. */
    private int routeAuthoritySuite(ServerPlayer p) {
        if (worksiteSuite != null || crowdSuite != null || trafficDifferentialSuite != null
                || (routeAuthoritySuite != null || (routeReadinessSuite != null || routeIntegrationSuite != null || (doorDifferentialSuite != null || (arrivalPrecisionSuite != null || (persistentQueueSuite != null || travelAuthoritySuite != null))))) || navSuite != null || (run != null && !run.completed)) {
            say(p, "A3: En annan testserie ar aktiv. Avsluta den forst.");
            return 0;
        }
        routeAuthoritySuite = A3RouteAuthoritySuite.start(p);
        return routeAuthoritySuite == null ? 0 : 1;
    }

    private boolean startSuiteStage() {
        NavSuite suite = navSuite;
        if (suite == null) return false;
        if (suite.player.level() != suite.level) {
            say(suite.player,"A3: Testspelaren bytte dimension; navigationsserien avbruten.");
            return false;
        }
        // Clear ONLY previous probe-owned fixtures. This lets the same clean course be
        // reused, rather than forcing users to move after each successful scenario.
        Run previous = run;
        if (previous != null && previous.completed && previous.level == suite.level) {
            for (BlockPos b : previous.ownedBlocks)
                if (suite.level.hasChunkAt(b)) suite.level.setBlockAndUpdate(b, Blocks.AIR.defaultBlockState());
            if (previous.npc != null && suite.level.getEntity(previous.npc) instanceof Villager v
                    && v.entityTags().contains(ID_PREFIX + previous.id)) v.discard();
        }
        // Select the site ONCE when the suite begins. Spectator movement must never
        // shift the course or the yellow/gold marker during subsequent stages.
        BlockPos site = suite.fixedSite != null ? suite.fixedSite
                : selectNavigationSite(suite.player, suite.heightSuite || suite.barrierSuite || suite.gateSuite || suite.floorSuite);
        if (site == null) {
            Run failed = new Run(UUID.randomUUID().toString(), suite.player.getUUID(),
                    suite.level, suite.player.blockPosition(), suite.player.blockPosition(), suite.player.blockPosition());
            log(failed, "suite_setup_refused", "test", suite.testName(suite.stage),
                    "reason", "no_flat_unoccupied_site_near_initial_player_position", "checked_candidates", "12",
                    "note", "no_other_blocks_or_mobs_modified");
            log(failed, "result", "status", "INCONCLUSIVE_ENVIRONMENT", "test", "suite_setup");
            say(suite.player, "A3: Ingen fri plan markyta utan mobs hittades inom testomradet. Se logg. Andra inga block manuellt.");
            return false;
        }
        suite.startingStage = true;
        int prepared = prepareAt(suite.player, site);
        suite.startingStage = false;
        if (prepared == 0) return false;
        boolean firstStage = suite.fixedSite == null;
        if (firstStage) suite.fixedSite = site;
        log(run, firstStage ? "suite_origin_locked" : "suite_origin_reused",
                "origin",suite.fixedSite.toShortString(),
                "current_player_pos",suite.player.blockPosition().toShortString(),
                "stage",Integer.toString(suite.stage),
                "policy","fixed_for_entire_suite");
        log(run,"suite_site_selected","origin",site.toShortString(),
                "player_y",Integer.toString(suite.player.blockPosition().getY()),
                "ground_y",Integer.toString(site.getY()),
                "mobs_in_test_area","0","locked","true");
        int variant = suite.floorSuite ? suite.stage + 16
                : suite.dynamicSuite ? suite.stage + 14
                : suite.gateSuite ? suite.stage + 12
                : suite.barrierSuite ? suite.stage + 6
                : suite.heightSuite ? suite.stage + 3 : suite.stage;
        if (maze(suite.player, variant) == 0) {
            Run r = run;
            if (r != null && !r.completed) {
                log(r,"result","status","INCONCLUSIVE","test","maze_setup","reason","fixture_not_ready");
                r.completed = true;
            }
            say(suite.player,"A3: Banans fixture kunde inte skapas. Serien avbruten; flytta till en orord testyta.");
            return false;
        }
        suite.nextStageTick = -1;
        return true;
    }

    private void advanceSuite() {
        NavSuite suite = navSuite;
        Run r = run;
        if (suite == null || r == null || !r.completed) return;
        if (suite.nextStageTick < 0) {
            if (suite.stage == suite.outcomes.length - 1 && (!"MAZE_ENVIRONMENT".equals(suite.outcomes[suite.stage])
                    || suite.stageRetries >= 2)) {
                log(r,"suite_complete","tests",suite.testNames(),
                        "outcomes",String.join(",",suite.outcomes));
                say(suite.player,(suite.floorSuite?"A3 FLOOR_SUITE KLAR: ":suite.dynamicSuite?"A3 DYNAMIC_SUITE KLAR: ":suite.gateSuite?"A3 GATE_RECOVERY_SUITE KLAR: ":suite.barrierSuite?"A3 BARRIER_SUITE KLAR: ":suite.heightSuite?"A3 HEIGHT_SUITE KLAR: ":"A3 NAV_SUITE KLAR: ")
                        +String.join(" / ",suite.outcomes)+". Exportera EN ZIP.");
                navSuite = null;
                return;
            }
            if ("MAZE_ENVIRONMENT".equals(suite.outcomes[suite.stage]) && suite.stageRetries < 2) {
                suite.stageRetries++;
                log(r,"suite_environment_retry","stage",Integer.toString(suite.stage),
                        "retry",Integer.toString(suite.stageRetries),
                        "reason","unrelated_mob_entered_test_course");
                suite.nextStageTick = r.level.getGameTime() + 20;
                return;
            }
            suite.stage++;
            suite.stageRetries = 0;
            suite.nextStageTick = r.level.getGameTime() + 40; // 2 seconds to inspect last fixture
            return;
        }
        if (r.level.getGameTime() < suite.nextStageTick) return;
        if (!startSuiteStage()) navSuite = null;
    }

    /**
     * Server-authoritative site selection, independent of Creative flying height.
     * Only inspect LOADED chunks and existing blocks; never terraform, kill wildlife,
     * force-load chunks, or globally disable spawning. Candidate layout is bounded.
     */
    private BlockPos selectNavigationSite(ServerPlayer player, boolean heightCourse) {
        ServerLevel level = player.level();
        BlockPos at = player.blockPosition();
        int[][] offsets = {{8,8},{18,-12},{-24,8},{-24,-24},{30,8},
                {-32,8},{8,30},{-8,-32},{35,-24},{-38,24},{18,24},{-24,24}};
        for (int[] offset : offsets) {
            int x = at.getX() + offset[0], z = at.getZ() + offset[1];
            BlockPos sample = new BlockPos(x, at.getY(), z);
            if (!level.hasChunkAt(sample)) continue;
            // Heightmap returns the first free air cell above the motion-blocking ground.
            BlockPos origin = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sample);
            if (!siteHasFlatGround(level, origin, false, heightCourse)) continue;
            if (!foreignMobs(level, origin, null, player).isEmpty()) continue;
            return origin;
        }
        return null;
    }

    private static boolean siteHasFlatGround(ServerLevel level, BlockPos origin,
                                             boolean markerPresent, boolean heightCourse) {
        // Include the gold marker (x=3,z=0), start, goal, walls and detour envelope.
        // Air is required up to 2 blocks high. No other block is ever removed.
        for (int x = 1; x <= 13; x++) for (int z = 0; z <= 11; z++) {
            BlockPos foot = origin.offset(x, 0, z);
            // prepareAt intentionally places exactly one gold marker at (3,0,0).
            // A second fixture validation must accept THAT owned marker, not arbitrary blocks.
            boolean ownedMarker = markerPresent && x == 3 && z == 0
                    && level.getBlockState(foot).is(Blocks.GOLD_BLOCK);
            if (!level.hasChunkAt(foot) || !level.getBlockState(foot.below()).isSolid()
                    || (!level.getBlockState(foot).isAir() && !ownedMarker)
                    || !level.getBlockState(foot.above()).isAir()
                    || (heightCourse && (!level.getBlockState(foot.above(2)).isAir()
                    || !level.getBlockState(foot.above(3)).isAir()))) return false;
        }
        return true;
    }

    // Only ambient living entities INSIDE/at the edge of the course count as interference.
    // In particular, never delete or relocate unrelated mobs as test cleanup.
    private static List<LivingEntity> foreignMobs(ServerLevel level, BlockPos origin,
                                                   UUID testNpc, ServerPlayer owner) {
        AABB area = new AABB(origin.getX(), origin.getY() - 0.2, origin.getZ() - 1,
                origin.getX() + 15, origin.getY() + 13.5, origin.getZ() + 13);
        return level.getEntitiesOfClass(LivingEntity.class, area, e -> e.isAlive()
                && !e.getUUID().equals(owner.getUUID())
                && (testNpc == null || !e.getUUID().equals(testNpc)));
    }

    /** v11-only: validate the entire intended air volume BEFORE any new world writes.
     * This fixture never edits old player buildings, other inventories or natural terrain.
     * The single gold marker is probe-owned; every other non-air cell aborts setup.
     */
    private static boolean floorAirVolumeClear(Run r) {
        for (int x=1; x<=13; x++) for (int z=2; z<=10; z++) for (int y=0; y<=12; y++) {
            BlockPos pos = r.origin.offset(x,y,z);
            if (!r.level.hasChunkAt(pos) || !r.level.getBlockState(pos).isAir()) return false;
        }
        return true;
    }

    /** All floor fixtures are built from one bounded, deterministic layout plan.
     * Stairs/support/floors are physical blocks; "roof" and "floor" differ ONLY in
     * registered intent in this probe. Minecraft pathfinding sees actual collision.
     */
    private static void floorPut(Map<BlockPos,BlockState> plan, BlockPos pos, BlockState state) {
        plan.put(pos,state);
    }
    private static void floorColumn(Map<BlockPos,BlockState> plan, Run r, int x,int z,int topY,BlockState top) {
        for (int y=0; y<topY; y++) floorPut(plan,r.origin.offset(x,y,z),Blocks.STONE_BRICKS.defaultBlockState());
        floorPut(plan,r.origin.offset(x,topY,z),top);
    }
    private static BlockState stair(Direction direction) {
        return Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING,direction)
                .setValue(StairBlock.HALF,Half.BOTTOM);
    }
    private static void firstFlight(Map<BlockPos,BlockState> plan, Run r, int steps, boolean narrow) {
        for (int x=3; x<3+steps; x++) for (int z=narrow?5:4; z<=(narrow?5:6); z++)
            floorColumn(plan,r,x,z,x-3,stair(Direction.EAST));
    }
    private static void roofDeck(Map<BlockPos,BlockState> plan,Run r,boolean narrow,boolean gap, boolean copper) {
        for(int x=8; x<=12; x++) for(int z=narrow?5:4; z<=(narrow?5:6); z++) {
            if(gap && x==10) continue;
            floorPut(plan,r.origin.offset(x,4,z),
                    copper?Blocks.RAW_COPPER_BLOCK.defaultBlockState():Blocks.STONE_BRICKS.defaultBlockState());
        }
        if(gap) for(int x=9; x<=11; x++) for(int z=7; z<=8; z++)
            floorPut(plan,r.origin.offset(x,4,z),Blocks.RAW_COPPER_BLOCK.defaultBlockState());
        // The F0 roof is a horizontal roof/deck, NOT a solid mass filling F0.
        // Visible corner supports do not provide a fake walkable floor across the hole.
        for (int y=0; y<4; y++) {
            floorPut(plan,r.origin.offset(8,y,4),Blocks.STONE_BRICKS.defaultBlockState());
            floorPut(plan,r.origin.offset(12,y,6),Blocks.STONE_BRICKS.defaultBlockState());
        }
    }
    private static void upperFlight(Map<BlockPos,BlockState> plan,Run r) {
        // F1 turning landing for northbound approach to the second ascent.
        for(int x=8; x<=12; x++) for(int z=5; z<=9; z++)
            floorColumn(plan,r,x,z,4,Blocks.STONE_BRICKS.defaultBlockState());
        // Stair no. 1 is one block above the F1 floor, then four more westwards.
        for(int i=0;i<5;i++) for(int z=8;z<=9;z++)
            floorColumn(plan,r,12-i,z,5+i,stair(Direction.WEST));
        for(int x=5;x<=7;x++)for(int z=7;z<=9;z++)
            floorColumn(plan,r,x,z,9,Blocks.STONE_BRICKS.defaultBlockState());
    }
    private static boolean makeFloorFixture(Run r,int variant) {
        if (!floorAirVolumeClear(r)) {
            log(r,"floor_fixture_refused","reason","non_air_or_unloaded_in_3d_envelope",
                    "origin",r.origin.toShortString(),"max_y_offset","12");
            return false;
        }
        Map<BlockPos,BlockState> plan=new LinkedHashMap<>();
        if(variant==16) {
            firstFlight(plan,r,2,false);
            for(int x=5;x<=12;x++)for(int z=4;z<=6;z++)
                floorColumn(plan,r,x,z,1,Blocks.STONE_BRICKS.defaultBlockState());
        } else {
            firstFlight(plan,r,5,variant==21 || variant==22);
            roofDeck(plan,r,variant==21 || variant==22,variant==20,
                    variant==19 || variant==20 || variant==21);
            if(variant==18) upperFlight(plan,r);
            if(variant==22) {
                // Force a real upper-floor door crossing instead of walking around.
                for(int x=9;x<=11;x++)for(int z:new int[]{4,6})for(int y=5;y<=6;y++)
                    floorPut(plan,r.origin.offset(x,y,z),Blocks.GLASS.defaultBlockState());
                BlockPos d=r.origin.offset(10,5,5);
                BlockState bottom=Blocks.OAK_DOOR.defaultBlockState()
                        .setValue(DoorBlock.FACING,Direction.EAST)
                        .setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER)
                        .setValue(DoorBlock.OPEN,false);
                floorPut(plan,d,bottom);
                floorPut(plan,d.above(),bottom.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
                r.obstacle=d;
            }
        }
        // Validate whole plan as a unit. No partial overwrite of an unknown block.
        for(Map.Entry<BlockPos,BlockState> item:plan.entrySet()) {
            if(!r.level.hasChunkAt(item.getKey()) || !r.level.getBlockState(item.getKey()).isAir()) {
                log(r,"floor_fixture_refused","reason","cell_occupied_before_write",
                        "cell",item.getKey().toShortString());
                return false;
            }
        }
        int writes=0;
        for(Map.Entry<BlockPos,BlockState> item:plan.entrySet()) {
            BlockPos pos=item.getKey();BlockState desired=item.getValue();
            // Track before mutation, including a potentially failed partial write.
            r.ownedBlocks.add(pos);
            if(!r.level.setBlockAndUpdate(pos,desired)
                    || !r.level.getBlockState(pos).equals(desired)) {
                log(r,"floor_fixture_write_failure","cell",pos.toShortString(),"writes_before_failure",Integer.toString(writes));
                return false;
            }
            writes++;
        }
        r.floorFixtureWritten=true;
        r.floorGap=variant==20?r.origin.offset(10,4,5):null;
        log(r,"floor_fixture_complete","variant",Integer.toString(variant),
                "written_blocks",Integer.toString(writes),"start",r.origin.toShortString(),
                "actual_roof_surface","true","stair_material","minecraft:stone_brick_stairs",
                "visual_scaffolding_in_path","false",
                "roof_only",Boolean.toString(variant==19 || variant==20 || variant==21),
                "upper_floor_commissioned",Boolean.toString(variant==18),
                "roof_gap",r.floorGap==null?"none":r.floorGap.toShortString());
        return true;
    }

    /**
     * 0-2 = historic flat courses, 3-5 = NEW height courses in a sealed, one-cell lane.
     * Side walls are THREE blocks high so a Villager cannot bypass a raised step.
     * Every placed block is tracked and only probe-owned fixtures are subsequently removed.
     */
    private int maze(ServerPlayer p, int variant) {
        if (!valid(p)) return 0;
        Run r = run;
        boolean height = variant >= 3 && variant <= 5;
        boolean enclosed = variant >= 3 && variant <= 13;
        List<BlockPos> walls = new ArrayList<>();
        if (!enclosed) {
            if (variant >= 1 && variant <= 2) for (int z=2; z<=8; z++) for (int y=0; y<=1; y++)
                walls.add(r.origin.offset(6,y,z));
            if (variant == 2) for (int x=6; x<=9; x++) for (int y=0; y<=1; y++)
                walls.add(r.origin.offset(x,y,9));
        } else {
            // Closed corridor: x2..11, z5. No route around the raised course.
            for (int x=1; x<=13; x++) for (int y=0; y<=2; y++) {
                walls.add(r.origin.offset(x,y,4));
                walls.add(r.origin.offset(x,y,6));
            }
            for (int y=0; y<=2; y++) {
                walls.add(r.origin.offset(1,y,5));
                walls.add(r.origin.offset(13,y,5));
            }
            if (variant == 3) walls.add(r.origin.offset(6,0,5)); // 1-block up, then down
            if (variant == 4) for (int x=5; x<=8; x++) walls.add(r.origin.offset(x,0,5));
            if (variant == 5) for (int x=2; x<=5; x++) walls.add(r.origin.offset(x,0,5));
        }
        BlockPos start = r.origin.offset(2, variant==5 ? 1 : 0,5);
        BlockPos goal = r.origin.offset(11,0,5);
        if (variant==16) goal=r.origin.offset(10,2,5);
        if (variant==17 || variant==19 || variant==20 || variant==21) goal=r.origin.offset(11,5,5);
        if (variant==18) goal=r.origin.offset(5,10,8);
        if (variant==22) goal=r.origin.offset(12,5,5);
        if (!siteHasFlatGround(r.level,r.origin,true,enclosed)) {
            log(r,"maze_refused","reason","ground_not_flat_or_obstructed",
                    "origin",r.origin.toShortString(),"height_course",Boolean.toString(height));
            say(p,"A3: Testbanans mark/luft ar inte fri. INCONCLUSIVE."); return 0;
        }
        if (!foreignMobs(r.level,r.origin,null,p).isEmpty()) {
            log(r,"maze_refused","reason","ambient_mobs_entered_before_spawn",
                    "origin",r.origin.toShortString());
            say(p,"A3: Mob i banan före start. INCONCLUSIVE."); return 0;
        }
        if (!r.level.getBlockState(start).isAir() || !r.level.getBlockState(start.above()).isAir()
                || !r.level.getBlockState(goal).isAir()
                || (variant<16 && !r.level.getBlockState(goal.below()).isSolid())
                || (!height && !r.level.getBlockState(start.below()).isSolid())) {
            log(r,"maze_refused","reason","start_goal_not_walkable",
                    "start",start.toShortString(),"goal",goal.toShortString());
            return 0;
        }
        for (BlockPos b : walls) {
            if (!r.level.hasChunkAt(b) || !r.level.getBlockState(b).isAir()) {
                log(r,"maze_refused","reason","occupied_or_unloaded","pos",b.toShortString());
                return 0;
            }
        }
        r.kind = switch (variant) {
            case 0 -> "maze_open"; case 1 -> "maze_basic"; case 2 -> "maze_detour";
            case 3 -> "maze_step"; case 4 -> "maze_platform"; case 5 -> "maze_drop";
            case 6 -> "maze_door_default"; case 7 -> "maze_door_enabled";
            case 8 -> "maze_gate_closed"; case 9 -> "maze_gate_open";
            case 10 -> "maze_fence"; case 11 -> "maze_worksite";
            case 12 -> "maze_gate_open_only"; case 13 -> "maze_gate_open_replan";
            case 14 -> "maze_dynamic_vanilla"; case 15 -> "maze_dynamic_replan";
            case 16 -> "maze_vanilla_stairs";
            case 17 -> "maze_f0_f1_stairs";
            case 18 -> "maze_f0_f2_stairs";
            case 19 -> "maze_f1_roof_only";
            case 20 -> "maze_f1_roof_gap_detour";
            case 21 -> "maze_f1_roof_worksite";
            case 22 -> "maze_f1_landing_door";
            default -> "maze_unknown";
        };
        r.variant=variant;
        for (BlockPos b : walls) {
            if (!r.level.setBlockAndUpdate(b,Blocks.STONE_BRICKS.defaultBlockState())
                    || !r.level.getBlockState(b).is(Blocks.STONE_BRICKS)) {
                log(r,"fixture_write_failure","pos",b.toShortString());
                r.fixtureFailed=true;
                r.ownedBlocks.add(b); // conservative: never ignore a partially written test cell
                break;
            }
            r.ownedBlocks.add(b);
        }
        if (!r.fixtureFailed && ((variant >= 6 && variant <= 10) || variant == 12 || variant == 13)) {
            BlockPos obstacle = r.origin.offset(7,0,5);
            r.obstacle = obstacle;
            if (variant == 6 || variant == 7) {
                BlockState lower = Blocks.OAK_DOOR.defaultBlockState()
                        .setValue(DoorBlock.FACING,Direction.EAST)
                        .setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER)
                        .setValue(DoorBlock.OPEN,false);
                BlockState upper = lower.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER);
                boolean wroteLow = r.level.setBlockAndUpdate(obstacle,lower);
                boolean wroteHigh = r.level.setBlockAndUpdate(obstacle.above(),upper);
                r.ownedBlocks.add(obstacle); r.ownedBlocks.add(obstacle.above());
                r.fixtureFailed = !wroteLow || !wroteHigh
                        || !r.level.getBlockState(obstacle).is(Blocks.OAK_DOOR)
                        || !r.level.getBlockState(obstacle.above()).is(Blocks.OAK_DOOR);
            } else if (variant == 8 || variant == 9 || variant == 12 || variant == 13) {
                BlockState gate = Blocks.OAK_FENCE_GATE.defaultBlockState()
                        .setValue(FenceGateBlock.FACING, Direction.EAST)
                        .setValue(FenceGateBlock.OPEN,variant == 9);
                r.fixtureFailed = !r.level.setBlockAndUpdate(obstacle,gate)
                        || !r.level.getBlockState(obstacle).is(Blocks.OAK_FENCE_GATE);
                r.ownedBlocks.add(obstacle);
            } else if (variant == 10) {
                r.fixtureFailed = !r.level.setBlockAndUpdate(obstacle,Blocks.OAK_FENCE.defaultBlockState())
                        || !r.level.getBlockState(obstacle).is(Blocks.OAK_FENCE);
                r.ownedBlocks.add(obstacle);
            }
            log(r,"barrier_fixture", "kind",r.kind,"pos",obstacle.toShortString(),
                    "block",r.level.getBlockState(obstacle).getBlock().toString(),
                    "expected_open",Boolean.toString(variant==9),
                    "valid",Boolean.toString(!r.fixtureFailed));
        }
        if (variant>=16 && !r.fixtureFailed) r.fixtureFailed=!makeFloorFixture(r,variant);
        if (r.fixtureFailed || !r.level.getBlockState(start.below()).isSolid()
                || !r.level.getBlockState(goal.below()).isSolid()
                || !r.level.getBlockState(goal).isAir()
                || !r.level.getBlockState(goal.above()).isAir()) {
            log(r,"fixture_invalid","reason","write_failed_or_start_not_supported");
            return 0;
        }
        Villager v = new Villager(EntityTypes.VILLAGER,r.level);
        v.setPos(start.getX()+0.5,start.getY(),start.getZ()+0.5);
        v.setCustomName(Component.literal("A3 path probe"));
        v.setPersistenceRequired();
        v.addTag(ID_PREFIX+r.id);
        if (!r.level.addFreshEntity(v)) {
            log(r,"npc_spawn_fail","reason","addFreshEntity_false"); return 0;
        }
        r.npc=v.getUUID();r.goal=goal;
        // Freeze after the real spawn (not before fixture construction). The same
        // individual remains visible and stationary during camera positioning.
        v.setNoAi(true);
        r.observationPauseUntil=r.level.getGameTime()+OBSERVATION_PAUSE_TICKS;
        if (variant == 14 || variant == 15) {
            r.dynamicObstacleCell = r.origin.offset(7,0,5);
            log(r,"dynamic_obstacle_planned","cell",r.dynamicObstacleCell.toShortString(),
                    "height_blocks","2","policy",variant==14?"vanilla_only":"single_target_reissue");
        }
        r.lastX=v.getX();r.lastY=v.getY();r.lastZ=v.getZ();
        r.sampleX=v.getX();r.sampleY=v.getY();r.sampleZ=v.getZ();
        r.minObservedY=v.getY();r.maxObservedY=v.getY();
        r.ownerRef=p;
        r.startedTicks=r.level.getGameTime();
        if (variant == 21) r.worksiteCell = r.origin.offset(9,5,5);
        if (variant == 11) {
            r.worksiteCell = start;
            r.worksiteBeforeBlocked = !worksiteTryPlace(r, "before_departure");
            log(r,"worksite_before","blocked",Boolean.toString(r.worksiteBeforeBlocked),
                    "occupied_npc",Boolean.toString(isOccupiedByNpc(r, start)),
                    "block",r.level.getBlockState(start).getBlock().toString());
        }

        // A drop-only course starts one full block above ground.
        if (variant==5) {
            r.raisedSeen=true;
            log(r,"height_transition","kind","raised_spawn","pos",pos(v),
                    "y",format(v.getY()));
        }
        log(r,"npc_spawn","npc_uuid",v.getUUID().toString(),"pos",pos(v),
                "goal",goal.toShortString(),"navigation_mode","delayed_brain_walk_target",
                "wall_blocks",Integer.toString(walls.size()),"height_variant",Integer.toString(variant),
                "start_y",Integer.toString(start.getY()),"goal_y",Integer.toString(goal.getY()),
                "enclosed",Boolean.toString(height));
        log(r,"observation_pause_started","duration_server_ticks",Integer.toString(OBSERVATION_PAUSE_TICKS),
                "fixture_complete","true","npc_spawned",Boolean.toString(r.npc!=null),
                "npc_ai_paused","true","player_pos",p.blockPosition().toShortString(),
                "site",r.origin.toShortString());
        say(p,"A3 "+r.kind+": Bana och NPC klara. NPC star stilla i 5 sekunder. Flyg till observationsplats! Startar automatiskt.");
        return 1;
    }


    /** Avoid synchronous disk writes for every physics tick; flush route evidence at verdict. */
    private static void flushRouteTicks(Run r) {
        for (String[] fields : r.routeTickRecords) log(r, "route_tick", fields);
        r.routeTickRecords.clear();
    }

    /** Log a bounded full route of planned Minecraft path nodes, not merely its length. */
    private static void logPathNodes(Run r, Path path, String source, long tick) {
        if (path == null) {
            log(r, "planned_route_missing", "source",source,"tick",Long.toString(tick));
            return;
        }
        int nodes = path.getNodeCount();
        int limit = Math.min(nodes, 160);
        log(r, "planned_route_header", "source",source,"tick",Long.toString(tick),
                "node_count",Integer.toString(nodes),"logged_count",Integer.toString(limit),
                "reaches_target",Boolean.toString(path.canReach()));
        for (int i=0; i<limit; i++) {
            BlockPos at=path.getNodePos(i);
            log(r, "planned_route_node", "source",source,"tick",Long.toString(tick),
                    "index",Integer.toString(i),"x",Integer.toString(at.getX()),
                    "y",Integer.toString(at.getY()),"z",Integer.toString(at.getZ()));
        }
        r.plannedNodesLogged+=limit;
        if (nodes > limit) {
            r.routeTraceTruncated=true;
            log(r, "planned_route_truncated", "source",source,"total",Integer.toString(nodes),
                    "logged",Integer.toString(limit));
        }
    }

    /** A Brain may change its executing path after the initial path probe. Preserve those changes. */
    private static void observeActivePath(Run r, Path path) {
        if (path == null) return;
        // The probe's small maze normally has under 20 nodes; hash the entire bounded route.
        StringBuilder fingerprint=new StringBuilder();
        fingerprint.append(path.getNodeCount()).append(':');
        for (int i=0, max=Math.min(path.getNodeCount(), 160); i<max; i++)
            fingerprint.append(path.getNodePos(i).asLong()).append(',');
        String signature=fingerprint.toString();
        if (signature.equals(r.activePathSignature)) return;
        r.activePathSignature=signature;
        r.activePathChanges++;
        if (r.activePathChanges<=12) {
            logPathNodes(r,path,"executing_"+r.activePathChanges,r.ticks);
        } else if (!r.routeTraceTruncated) {
            r.routeTraceTruncated=true;
            log(r,"active_route_revision_limit","changes",Integer.toString(r.activePathChanges),
                    "reason","too_many_route_recalculations");
        }
    }

    @SubscribeEvent
    public void onTick(ServerTickEvent.Post event) {
        // World entry is the beginning of the countdown. One automatic run per
        // integrated-server session, never in multiplayer/dedicated or nonflat worlds.
        if(!autoSuiteAttempted){
            var server=event.getServer();
            if(server.isSingleplayer() && server.getPlayerList().getPlayers().size()==1){
                ServerPlayer player=server.getPlayerList().getPlayers().get(0);
                String generator=player.level().getChunkSource().getGenerator().getClass().getSimpleName();
                if(player.isCreative() && generator.toLowerCase(java.util.Locale.ROOT).contains("flat")){
                    autoWorldTicks++;
                    if(autoWorldTicks==100){
                        autoSuiteAttempted=true;
                        player.sendSystemMessage(Component.literal(
                            "A3: Testsviten startar automatiskt om 5 sekunder (10 sek efter varldsstart)."));
                        // First fixture visible at tick 100; first test delayed to tick 200.
                        threeLaneShaftSuite(player);
                    }
                }else autoWorldTicks=0;
            }else autoWorldTicks=0;
        }
        if (worksiteSuite != null) {
            worksiteSuite.tick();
            if (worksiteSuite.finished()) worksiteSuite = null;
        }
        if (crowdSuite != null) {
            crowdSuite.tick();
            if (crowdSuite.finished()) crowdSuite = null;
        }
        if (trafficDifferentialSuite != null) {
            trafficDifferentialSuite.tick();
            if (trafficDifferentialSuite.finished()) trafficDifferentialSuite = null;
        }
        if (routeAuthoritySuite != null) {
            routeAuthoritySuite.tick();
            if (routeAuthoritySuite.finished()) routeAuthoritySuite = null;
        }
        if (routeReadinessSuite != null) {
            routeReadinessSuite.tick();
            if (routeReadinessSuite.finished()) routeReadinessSuite = null;
        }
        if (routeIntegrationSuite != null) {
            routeIntegrationSuite.tick();
            if (routeIntegrationSuite.finished()) routeIntegrationSuite = null;
        }
        if (doorDifferentialSuite != null) {
            doorDifferentialSuite.tick();
            if (doorDifferentialSuite.finished()) doorDifferentialSuite = null;
        }
        if (arrivalPrecisionSuite != null) {
            arrivalPrecisionSuite.tick();
            if (arrivalPrecisionSuite.finished()) arrivalPrecisionSuite = null;
        }
        if (persistentQueueSuite != null) {
            persistentQueueSuite.tick();
            if (persistentQueueSuite.finished()) persistentQueueSuite = null;
        }
        if (travelAuthoritySuite != null) {
            travelAuthoritySuite.tick();
            if (travelAuthoritySuite.finished()) travelAuthoritySuite = null;
        }
        if (queueHandoffSuite != null) {
            queueHandoffSuite.tick();
            if (queueHandoffSuite.finished()) queueHandoffSuite = null;
        }
        if (shaftPrerequisiteSuite != null) {
            shaftPrerequisiteSuite.tick();
            if (shaftPrerequisiteSuite.finished()) shaftPrerequisiteSuite = null;
        }
        if (shaftLandingSuite != null) {
            shaftLandingSuite.tick();
            if (shaftLandingSuite.finished()) shaftLandingSuite = null;
        }
        if (nativeScaffoldSuite != null) {
            nativeScaffoldSuite.tick();
            if(nativeScaffoldSuite.finished())nativeScaffoldSuite=null;
        }
        if (sharedScaffoldSuite != null) {
            sharedScaffoldSuite.tick();
            if(sharedScaffoldSuite.finished())sharedScaffoldSuite=null;
        }
        if (justInTimeScaffoldSuite != null) {
            justInTimeScaffoldSuite.tick();
            if (justInTimeScaffoldSuite.finished())justInTimeScaffoldSuite=null;
        }
        if (floorTakeoverSuite != null) {
            floorTakeoverSuite.tick();
            if (floorTakeoverSuite.finished()) floorTakeoverSuite = null;
        }
        if (milestoneG2BatchSuite != null) {
            milestoneG2BatchSuite.tick();
            if (milestoneG2BatchSuite.finished()) milestoneG2BatchSuite = null;
        }
        if (physicalLiftSuite != null) {
            physicalLiftSuite.tick();
            if (physicalLiftSuite.finished()) physicalLiftSuite = null;
        }
        if (threeLaneSuite != null) {
            threeLaneSuite.tick();
            if (threeLaneSuite.finished()) threeLaneSuite = null;
        }
        if (liftFleetPilotSuite != null) {
            liftFleetPilotSuite.tick();
            if (liftFleetPilotSuite.finished()) liftFleetPilotSuite = null;
        }
        if (scaffoldRouteSuite != null) {
            scaffoldRouteSuite.tick();
            if (scaffoldRouteSuite.finished()) scaffoldRouteSuite = null;
        }
        Run r = run;
        if (r != null && !r.completed && r.kind != null && r.kind.startsWith("maze") && r.npc != null) {
            if (r.observationPauseUntil > 0) {
                long remaining = r.observationPauseUntil - r.level.getGameTime();
                if (remaining > 0) {
                    // Action bar instead of chat spam. The test countdown is server-tick based,
                    // so pausing the local singleplayer world does NOT secretly run the NPC.
                    if (r.ownerRef != null && r.ownerRef.level() == r.level
                            && (remaining == OBSERVATION_PAUSE_TICKS || remaining % 20 == 0))
                        r.ownerRef.sendSystemMessage(Component.literal(
                                "A3 " + r.kind + " | START OM " + ((remaining + 19) / 20) + " s"), true);
                    advanceSuite();
                    return;
                }
                Entity pausedEntity = r.level.getEntity(r.npc);
                if (!(pausedEntity instanceof Villager v)) {
                    log(r,"observation_pause_abort","reason","test_npc_missing_before_start");
                    if (r.ownerRef != null) {
                        r.fixtureFailed = true;
                        report(r.ownerRef);
                    } else {
                        log(r,"result","status","INCONCLUSIVE","reason","npc_missing_before_start");
                        r.completed = true;
                    }
                    advanceSuite();
                    return;
                }
                List<LivingEntity> unexpected = r.ownerRef == null ? List.of()
                        : foreignMobs(r.level, r.origin, r.npc, r.ownerRef);
                if (!unexpected.isEmpty()) {
                    r.mobInterference = true;
                    r.mobInterferenceTick = 0;
                    log(r,"observation_pause_abort","reason","ambient_mob_entered_during_countdown",
                            "mob_count",Integer.toString(unexpected.size()));
                    if (r.ownerRef != null) report(r.ownerRef);
                    else {log(r,"result","status","INCONCLUSIVE_ENVIRONMENT");r.completed=true;}
                    advanceSuite();
                    return;
                }
                // Release is an explicit transition, not a repeated navigation order.
                v.setNoAi(false);
                r.observationPauseUntil=0;
                r.startedTicks=r.level.getGameTime();
                r.lastX=v.getX();r.lastY=v.getY();r.lastZ=v.getZ();
                r.sampleX=v.getX();r.sampleY=v.getY();r.sampleZ=v.getZ();
                log(r,"observation_pause_ended","duration_server_ticks",Integer.toString(OBSERVATION_PAUSE_TICKS),
                        "npc_pos",pos(v),"npc_ai_resumed","true",
                        "player_pos",r.ownerRef==null?"offline":r.ownerRef.blockPosition().toShortString());
                if (r.ownerRef != null) {
                    r.ownerRef.sendSystemMessage(Component.literal("A3 " + r.kind + " | START NU!"), true);
                    say(r.ownerRef,"A3 " + r.kind + ": startar NU. Automatisk rapport vid ankomst eller timeout.");
                }
                advanceSuite();
                return; // tick 1 of movement starts on NEXT server tick
            }
            r.ticks++;
            Entity e = r.level.getEntity(r.npc);
            if (!r.mobInterference && r.ownerRef != null) {
                List<LivingEntity> strangers = foreignMobs(r.level, r.origin, r.npc, r.ownerRef);
                if (!strangers.isEmpty()) {
                    r.mobInterference = true;
                    r.mobInterferenceTick = r.ticks;
                    log(r, "environment_interference", "tick", Long.toString(r.ticks),
                            "mob_count", Integer.toString(strangers.size()),
                            "first_mob_type", strangers.getFirst().getType().toString(),
                            "first_mob_pos", pos(strangers.getFirst()),
                            "reason", "unrelated_living_entity_in_navigation_course");
                }
            }
            if (r.ticks == 2 && !r.mobInterference) {
                if (e instanceof Villager v) {
                    if (r.variant == 7 || r.variant == 22) v.getNavigation().setCanOpenDoors(true); // Vanilla option, not a custom pathfinder.
                    Path candidate = v.getNavigation().createPath(r.goal,1);
                    r.pathReachable = candidate != null && candidate.canReach();
                    r.pathNodes = candidate == null ? 0 : candidate.getNodeCount();
                    logPathNodes(r, candidate, "candidate", r.ticks);
                    v.getBrain().setMemory(MemoryModuleType.WALK_TARGET,new WalkTarget(r.goal,0.8F,1));
                    r.navRequested = true;
                    log(r,"nav_probe","goal",r.goal.toShortString(),
                            "path_found",Boolean.toString(candidate != null),
                            "path_reachable",Boolean.toString(r.pathReachable),
                            "path_nodes",Integer.toString(r.pathNodes),
                            "brain_walk_target_present",Boolean.toString(v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent()),
                            "request_tick",Long.toString(r.ticks));
                } else log(r,"nav_probe","error","npc_missing_at_goal_request");
            }
            if (r.ticks >= 3 && e instanceof Villager v) {
                // Distinguish planned path nodes from the actual physical route, per server tick.
                Path currentPath = v.getNavigation().getPath();
                observeActivePath(r, currentPath);
                double dx=v.getX()-r.lastX;
                double dy=v.getY()-r.lastY;
                double dz=v.getZ()-r.lastZ;
                double tickStep=Math.sqrt(dx*dx+dy*dy+dz*dz);
                if (r.variant >= 6 && r.ticks > 6) {
                    if (tickStep < 0.008 && Math.hypot(v.getX()-(r.goal.getX()+0.5),
                            v.getZ()-(r.goal.getZ()+0.5)) > 1.8) {
                        r.stuckStreak++;
                        r.maxStuckStreak=Math.max(r.maxStuckStreak,r.stuckStreak);
                    } else r.stuckStreak=0;
                    double motionDot=dx*r.prevMoveDx + dz*r.prevMoveDz;
                    if (motionDot < -0.003) r.reverseTicks++;
                    r.prevMoveDx=dx; r.prevMoveDz=dz;
                }
                r.routeTickRecords.add(new String[] { "tick",Long.toString(r.ticks),
                        "x",format(v.getX()), "y",format(v.getY()), "z",format(v.getZ()),
                        "dx",format(dx), "dy",format(dy), "dz",format(dz),
                        "step",format(tickStep), "on_ground",Boolean.toString(v.onGround()),
                        "navigation_path_present",Boolean.toString(currentPath != null),
                        "active_node_index",currentPath == null ? "-1" : Integer.toString(currentPath.getNextNodeIndex()),
                        "walk_target_present",Boolean.toString(v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent())});
                r.routeTicksLogged++;
                if (dy > 0.025) {r.upwardTicks++;r.maxUpTick=Math.max(r.maxUpTick,dy);}
                if (dy < -0.025) {r.downwardTicks++;r.maxDownTick=Math.min(r.maxDownTick,dy);}
                r.maxTickStep=Math.max(r.maxTickStep,tickStep);
                r.lastX=v.getX(); r.lastY=v.getY(); r.lastZ=v.getZ();
                double distance=Math.hypot(v.getX()-(r.goal.getX()+0.5),v.getZ()-(r.goal.getZ()+0.5));
                r.minDistance=Math.min(r.minDistance,distance);
                r.minObservedY=Math.min(r.minObservedY,v.getY());
                r.maxObservedX=Math.max(r.maxObservedX,v.getX());
                if ((r.variant == 14 || r.variant == 15) && !r.dynamicObstaclePlaced
                        && !r.fixtureFailed && r.ticks >= 12 && r.dynamicObstacleCell != null) {
                    BlockPos lower = r.dynamicObstacleCell, upper = lower.above();
                    boolean safe = r.level.hasChunkAt(lower)
                            && r.level.getBlockState(lower).isAir()
                            && r.level.getBlockState(upper).isAir()
                            && !v.getBoundingBox().intersects(new AABB(lower))
                            && !v.getBoundingBox().intersects(new AABB(upper))
                            && (r.ownerRef == null || (!r.ownerRef.getBoundingBox().intersects(new AABB(lower))
                            && !r.ownerRef.getBoundingBox().intersects(new AABB(upper))));
                    if (!safe) {
                        log(r,"dynamic_obstacle_refused","tick",Long.toString(r.ticks),
                                "reason","cell_occupied_or_unloaded","npc_pos",pos(v));
                        r.fixtureFailed = true; // Never overwrite a live entity or protected block.
                    } else {
                        boolean lowerOk = r.level.setBlockAndUpdate(lower,Blocks.STONE_BRICKS.defaultBlockState())
                                && r.level.getBlockState(lower).is(Blocks.STONE_BRICKS);
                        if (lowerOk) r.ownedBlocks.add(lower);
                        boolean upperOk = r.level.setBlockAndUpdate(upper,Blocks.STONE_BRICKS.defaultBlockState())
                                && r.level.getBlockState(upper).is(Blocks.STONE_BRICKS);
                        if (upperOk) r.ownedBlocks.add(upper);
                        r.dynamicObstaclePlaced=lowerOk && upperOk;
                        r.fixtureFailed = !r.dynamicObstaclePlaced;
                        log(r,"dynamic_obstacle_injected","tick",Long.toString(r.ticks),
                                "cell",lower.toShortString(),"upper",upper.toShortString(),
                                "written",Boolean.toString(r.dynamicObstaclePlaced),
                                "npc_pos",pos(v),"server_only","true");
                        if (r.dynamicObstaclePlaced) {
                            Path after = v.getNavigation().createPath(r.goal,1);
                            r.dynamicPostPathReachable=after!=null && after.canReach();
                            logPathNodes(r,after,"after_dynamic_obstacle",r.ticks);
                            log(r,"dynamic_obstacle_path_probe","reachable",Boolean.toString(r.dynamicPostPathReachable),
                                    "mode",r.variant==14?"vanilla_recovery":"reissue_once");
                            if (r.variant==15) {
                                v.getBrain().setMemory(MemoryModuleType.WALK_TARGET,
                                        new WalkTarget(r.goal,0.8F,1));
                                r.dynamicReissueSent=true;
                                log(r,"dynamic_obstacle_reissue","tick",Long.toString(r.ticks),
                                        "target_present",Boolean.toString(v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent()));
                            }
                        }
                    }
                }
                if ((r.variant == 14 || r.variant == 15) && r.dynamicObstaclePlaced
                        && v.getX() > r.dynamicObstacleCell.getX()-1.5
                        && v.getX() < r.dynamicObstacleCell.getX()+2.5
                        && Math.abs(v.getZ()-(r.origin.getZ()+5.5))>=0.6) {
                    if (!r.dynamicDetourObserved)
                        log(r,"dynamic_obstacle_detour","tick",Long.toString(r.ticks),"npc_pos",pos(v));
                    r.dynamicDetourObserved=true;
                }
                if ((r.variant == 12 || r.variant == 13) && !r.gateAccessOpened
                        && r.ticks >= 18 && !r.mobInterference && r.obstacle != null) {
                    // A3 disposable access adapter: only the registered test gate at this
                    // recorded cell, only when the test NPC is physically nearby. No
                    // teleport, no global door scanning or bespoke pathfinder.
                    double toGate = Math.hypot(v.getX() - (r.obstacle.getX() + 0.5),
                            v.getZ() - (r.obstacle.getZ() + 0.5));
                    if (toGate <= 2.5) {
                        BlockState existing = r.level.getBlockState(r.obstacle);
                        if (existing.is(Blocks.OAK_FENCE_GATE)
                                && !existing.getValue(FenceGateBlock.OPEN)) {
                            boolean wrote = r.level.setBlockAndUpdate(r.obstacle,
                                    existing.setValue(FenceGateBlock.OPEN, true));
                            r.gateAccessOpened = wrote && r.level.getBlockState(r.obstacle).getValue(FenceGateBlock.OPEN);
                            log(r, "gate_access_transition", "tick",Long.toString(r.ticks),
                                    "mode",r.variant == 12 ? "open_only" : "open_and_reissue_brain_target",
                                    "distance",format(toGate),"opened",Boolean.toString(r.gateAccessOpened),
                                    "gate",r.obstacle.toShortString());
                            if (!r.gateAccessOpened) r.fixtureFailed = true;
                            else {
                                Path after = v.getNavigation().createPath(r.goal, 1);
                                r.gatePostOpenReachable = after != null && after.canReach();
                                logPathNodes(r, after, "after_gate_open", r.ticks);
                                log(r, "gate_after_open_path", "reachable",Boolean.toString(r.gatePostOpenReachable),
                                        "node_count",Integer.toString(after == null ? 0 : after.getNodeCount()),
                                        "initial_reachable",Boolean.toString(r.pathReachable));
                                if (r.variant == 13) {
                                    v.getBrain().setMemory(MemoryModuleType.WALK_TARGET,
                                            new WalkTarget(r.goal, 0.8F, 1));
                                    r.gateReissueSent = true;
                                    log(r, "gate_replan_requested", "tick",Long.toString(r.ticks),
                                            "brain_walk_target_present",Boolean.toString(
                                                    v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent()));
                                }
                            }
                        }
                    }
                }
                if ((r.variant >= 6 && r.variant <= 9 || r.variant == 12 || r.variant == 13)
                        && r.obstacle != null) {
                    BlockState bs=r.level.getBlockState(r.obstacle);
                    boolean isOpen=(bs.getBlock() instanceof DoorBlock && bs.getValue(DoorBlock.OPEN))
                            || (bs.getBlock() instanceof FenceGateBlock && bs.getValue(FenceGateBlock.OPEN));
                    if (isOpen && !r.obstacleEverOpen) log(r,"barrier_open_observed","tick",Long.toString(r.ticks),
                            "pos",r.obstacle.toShortString(),"test",r.kind);
                    r.obstacleEverOpen|=isOpen;
                }
                if (r.ticks >= 10 && r.ticks % 10 == 0 && r.variant >= 6 && r.variant <= 13
                        && !r.goalReached && tickStep < 0.012 && distance > 2) r.lowMotionCheckpoints++;
                if (r.variant == 11 && r.ticks > 5 && r.worksiteBeforeBlocked && !r.worksiteAfterWritten
                        && v.distanceToSqr(r.worksiteCell.getX()+0.5,r.worksiteCell.getY(),r.worksiteCell.getZ()+0.5) > 8) {
                    r.worksiteAfterWritten = worksiteTryPlace(r,"after_departure");
                    log(r,"worksite_after","written",Boolean.toString(r.worksiteAfterWritten),
                            "tick",Long.toString(r.ticks),"cell",r.worksiteCell.toShortString());
                }

                r.maxObservedY=Math.max(r.maxObservedY,v.getY());
                if (r.variant >= 3 && r.variant <= 5) {
                    // Height is measured from actual feet coordinates on each server tick.
                    // Only count climbing INSIDE the enclosed lane, not a stray jump elsewhere.
                    double centerX=v.getX()-r.origin.getX();
                    double centerZ=v.getZ()-r.origin.getZ();
                    boolean insideLane=centerZ>=4.1 && centerZ<=6.9;
                    boolean overRaisedCourse= r.variant==3 ? centerX>=5.2 && centerX<=7.5
                            : centerX>=4.3 && centerX<=9.2;
                    if (!r.raisedSeen && insideLane && overRaisedCourse
                            && v.getY()>=r.origin.getY()+0.75) {
                        r.raisedSeen=true;
                        log(r,"height_transition","kind","raised_platform_reached",
                                "tick",Long.toString(r.ticks),"pos",pos(v),"y",format(v.getY()));
                    }
                    if (r.raisedSeen && !r.groundAfterRaised && insideLane
                            && centerX>=9.0 && v.getY()<=r.origin.getY()+0.25) {
                        r.groundAfterRaised=true;
                        log(r,"height_transition","kind","descended_to_ground",
                                "tick",Long.toString(r.ticks),"pos",pos(v),"y",format(v.getY()));
                    }
                }
                if (r.variant>=16 && r.variant<=22) {
                    double relativeY=v.getY()-r.origin.getY();
                    if (relativeY>4.5 && !r.floorF1Reached) {
                        r.floorF1Reached=true;
                        log(r,"floor_level_transition","level","F1","tick",Long.toString(r.ticks),"pos",pos(v));
                    }
                    if (relativeY>9.5 && !r.floorF2Reached) {
                        r.floorF2Reached=true;
                        log(r,"floor_level_transition","level","F2","tick",Long.toString(r.ticks),"pos",pos(v));
                    }
                    if (relativeY>4.6 && v.getX()>r.origin.getX()+8.0
                            && v.getX()<r.origin.getX()+12.9) r.floorRoofTraversed=true;
                    if (r.floorGap!=null && relativeY>4.2 && relativeY<5.8
                            && v.getX()>r.floorGap.getX()+0.2 && v.getX()<r.floorGap.getX()+0.8) {
                        if(v.getZ()>r.origin.getZ()+7.1) r.floorDetourSeen=true;
                        if(v.getZ()>r.origin.getZ()+4.1 && v.getZ()<r.origin.getZ()+6.9) {
                            if(!r.floorGapNearObserved)
                                log(r,"roof_gap_unsafe_crossing","tick",Long.toString(r.ticks),"pos",pos(v));
                            r.floorGapNearObserved=true;
                        }
                    }
                    if(r.variant==21 && !r.worksiteBeforeBlocked && r.worksiteCell!=null
                            && isOccupiedByNpc(r,r.worksiteCell)) {
                        r.worksiteBeforeBlocked=!worksiteTryPlace(r,"roof_occupied");
                        log(r,"floor_roof_worksite_occupied","tick",Long.toString(r.ticks),
                                "blocked",Boolean.toString(r.worksiteBeforeBlocked),"npc_pos",pos(v));
                    }
                    if(r.variant==21 && r.worksiteBeforeBlocked && !r.worksiteAfterWritten
                            && r.worksiteCell!=null
                            && v.distanceToSqr(r.worksiteCell.getX()+0.5,r.worksiteCell.getY(),r.worksiteCell.getZ()+0.5)>2.56) {
                        r.worksiteAfterWritten=worksiteTryPlace(r,"roof_after_departure");
                        log(r,"floor_roof_worksite_released","tick",Long.toString(r.ticks),
                                "written",Boolean.toString(r.worksiteAfterWritten),"npc_pos",pos(v));
                    }
                    if(r.variant==22 && r.obstacle!=null && !r.obstacleEverOpen
                            && r.level.getBlockState(r.obstacle).is(Blocks.OAK_DOOR)
                            && r.level.getBlockState(r.obstacle).getValue(DoorBlock.OPEN)) {
                        r.obstacleEverOpen=true;
                        log(r,"upper_door_open_observed","tick",Long.toString(r.ticks),"pos",pos(v));
                    }
                }
                boolean hasTarget=v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent();
                if (!hasTarget && !r.goalReached) r.targetAbsentTicks++;
                // Horizontal proximity ALONE must not count as arrival on a raised edge.
                if (distance<=1.25 && Math.abs(v.getY()-r.goal.getY())<=0.35)
                    r.nearGoalTicks++; else r.nearGoalTicks=0;
                if (r.nearGoalTicks >= 2 && !r.goalReached) {
                    r.goalReached=true;
                    r.firstArrivalTick=r.ticks;
                    r.firstArrivalDistance=distance;
                    log(r,"goal_arrival","tick",Long.toString(r.ticks),"pos",pos(v),
                            "distance",format(distance),"y",format(v.getY()),
                            "max_tick_step",format(r.maxTickStep),
                            "path_reachable",Boolean.toString(r.pathReachable),
                            "raised_seen",Boolean.toString(r.raisedSeen),
                            "ground_after_raised",Boolean.toString(r.groundAfterRaised));
                }
                if (r.ticks % 20 == 0 && r.ticks <= 800) {
                    double sampleStep=Math.sqrt(Math.pow(v.getX()-r.sampleX,2)+Math.pow(v.getY()-r.sampleY,2)+Math.pow(v.getZ()-r.sampleZ,2));
                    r.maxSampleStep=Math.max(r.maxSampleStep,sampleStep);
                    r.sampleX=v.getX(); r.sampleY=v.getY(); r.sampleZ=v.getZ();
                    r.samples++;
                    log(r,"npc_sample","tick",Long.toString(r.ticks),"pos",pos(v),
                            "goal_distance",format(distance),"y",format(v.getY()),
                            "sample_delta_20_ticks",format(sampleStep),
                            "nav_done",Boolean.toString(v.getNavigation().isDone()),
                            "brain_walk_target_present",Boolean.toString(hasTarget));
                }
            }
            // Automatic report when FIRST arrival is proved; otherwise finite timeout.
            long maxTicks = r.variant >= 16 ? 500 : r.variant >= 6 ? 260 : 800;
            if (r.goalReached || r.ticks >= maxTicks || r.mobInterference) {
                if (r.ownerRef != null && r.ownerRef.level() == r.level) {
                    log(r,"auto_report","trigger",r.mobInterference?"ambient_mob_interference"
                                    :r.goalReached?"first_arrival":"timeout",
                            "ticks",Long.toString(r.ticks));
                    report(r.ownerRef);
                } else {
                    flushRouteTicks(r);
                    log(r,"result","status","INCONCLUSIVE","reason","test_player_unavailable");
                    r.completed=true;
                }
            }
        }
        advanceSuite();
    }

    private static boolean isOccupiedByNpc(Run r, BlockPos cell) {
        if (r.npc == null) return false;
        Entity e = r.level.getEntity(r.npc);
        return e != null && e.isAlive() && e.getBoundingBox().intersects(new AABB(cell));
    }

    /** Probe only: demonstrate that a block write is denied while the NPC physically occupies its cell. */
    private static boolean worksiteTryPlace(Run r, String phase) {
        BlockPos target=r.worksiteCell;
        if (target == null || !r.level.hasChunkAt(target) || !r.level.getBlockState(target).isAir()) return false;
        boolean occupied=isOccupiedByNpc(r,target);
        log(r,"worksite_permit_check", "phase",phase,"occupied",Boolean.toString(occupied),
                "cell",target.toShortString());
        if (occupied) return false;
        boolean wrote=r.level.setBlockAndUpdate(target, Blocks.DIRT.defaultBlockState());
        if (wrote && r.level.getBlockState(target).is(Blocks.DIRT)) {
            r.ownedBlocks.add(target);
            return true;
        }
        return false;
    }

    private int npcArm(ServerPlayer p) {
        if (!valid(p)) return 0;
        Run r = run;
        r.kind = "npc_reload";
        BlockPos at = r.origin.offset(5,0,5);
        if (!r.level.getBlockState(at).isAir() || !r.level.getBlockState(at.below()).isSolid()) {
            say(p, "A3: NPC-området saknar ledig mark."); r.kind = null; return 0;
        }
        Villager v = new Villager(EntityTypes.VILLAGER, r.level);
        v.setPos(at.getX()+0.5,at.getY(),at.getZ()+0.5);
        v.setNoAi(true); // stationary identity probe, NOT a navigation test
        v.setPersistenceRequired();
        v.setCustomName(Component.literal("A3 reload identity"));
        v.addTag(ID_PREFIX + r.id);
        v.addTag(UUID_PREFIX + v.getUUID());
        if (!r.level.addFreshEntity(v)) {
            log(r,"npc_spawn_fail","reason","addFreshEntity_false"); r.kind=null; return 0;
        }
        r.npc=v.getUUID();
        log(r,"npc_arm","uuid",v.getUUID().toString(),"run_id",r.id,"pos",pos(v));
        r.completed = true;
        say(p,"A3 ARMED. Save and Quit -> stäng hela klienten -> starta om SAMMA värld -> /a3 npc_check. INGET /report innan omstart.");
        return 1;
    }

    private int npcCheck(ServerPlayer p) {
        if (run != null) {
            say(p,"A3: Starta om hela klienten först så att världens entity faktiskt laddas om."); return 0;
        }
        ServerLevel level = p.level();
        AABB area = around(p.blockPosition(), 24);
        List<Villager> matched = level.getEntitiesOfClass(Villager.class, area,
                v -> v.entityTags().stream().anyMatch(t -> t.startsWith(ID_PREFIX)));
        if (matched.size() != 1) {
            String id = "unmatched-" + UUID.randomUUID();
            Run fail = new Run(id,p.getUUID(),level,p.blockPosition(),p.blockPosition(),p.blockPosition());
            log(fail,"result","status","INCONCLUSIVE","test","npc_reload","found",Integer.toString(matched.size()));
            say(p,"A3 NPC reload INCONCLUSIVE: Hittade " + matched.size() + " test-NPC inom 24 block.");
            return 0;
        }
        Villager v = matched.getFirst();
        String id = v.entityTags().stream().filter(t -> t.startsWith(ID_PREFIX))
                .map(t -> t.substring(ID_PREFIX.length())).findFirst().orElse("unknown");
        String expected = v.entityTags().stream().filter(t -> t.startsWith(UUID_PREFIX))
                .map(t -> t.substring(UUID_PREFIX.length())).findFirst().orElse("missing");
        Run restored = new Run(id, p.getUUID(), level, p.blockPosition(), p.blockPosition(), p.blockPosition());
        boolean ok = v.getUUID().toString().equals(expected) && matched.size() == 1 && v.isAlive();
        log(restored,"npc_rebind","expected_uuid",expected,"loaded_uuid",v.getUUID().toString(),
                "found",Integer.toString(matched.size()),"pos",pos(v));
        Cleanup c = cleanup(restored, p);
        log(restored,"result","status",restored.evidenceFailed ? "INCONCLUSIVE" : ok && c.ok ? "NPC_RELOAD_PASS" : "NPC_RELOAD_FAIL",
                "test","npc_reload","loaded_uuid",v.getUUID().toString(),"duplicate_entities",Integer.toString(matched.size()-1));
        say(p,"A3 NPC reload: " + (ok && c.ok ? "PASS" : "FAIL") + ". Loggar sparade. Test-NPC lämnas synlig.");
        return 1;
    }

    private int drops(ServerPlayer p) {
        if (!valid(p)) return 0;
        Run r = run;
        r.kind="drops";
        p.getInventory().add(new ItemStack(Items.EMERALD,4));
        BlockPos at = r.origin.offset(8,1,3);
        for (int qty : new int[]{3,2,1}) {
            ItemEntity drop = new ItemEntity(r.level,at.getX()+0.5,at.getY(),at.getZ()+0.5,
                    new ItemStack(Items.EMERALD,qty));
            r.level.addFreshEntity(drop);
        }
        log(r,"drops_spawned","expected_world_units","6","added_inventory_units","4");
        say(p,"A3 drops: stå stilla och kör /a3 report. För- och eftervärden loggas; droppade items städas.");
        return 1;
    }

    private int report(ServerPlayer p) {
        if (run == null || run.completed || run.kind == null || !run.player.equals(p.getUUID())) {
            say(p,"A3: Kör /a3 prepare och ett scenario först."); return 0;
        }
        if (run.kind.equals("cell_external") && !run.externalSeen) {
            say(p,"A3: Placera dirt ovanpå guldblocket och kör /a3 cell_check först.");return 0;
        }
        Run r=run;
        if (r.kind.startsWith("maze")) flushRouteTicks(r);
        BlockState current = r.level.getBlockState(r.cell);
        String status;
        switch (r.kind) {
            case "cell_write" -> status = r.firstAccepted && current.is(Blocks.STONE) && r.revision==1 ? "CELL_PASS" : "CELL_FAIL";
            case "cell_stale" -> status = r.firstAccepted && !r.secondAccepted && "stale_revision".equals(r.lastRefusal)
                    && current.is(Blocks.STONE) && r.revision==1 ? "STALE_PASS" : "STALE_FAIL";
            case "cell_lease" -> status = !r.firstAccepted && "lease_owner".equals(r.lastRefusal)
                    && current.isAir() && r.revision==0 ? "LEASE_PASS" : "LEASE_FAIL";
            case "cell_blockentity" -> status = !r.firstAccepted && "block_entity_present".equals(r.lastRefusal)
                    && current.is(Blocks.CHEST) && r.level.getBlockEntity(r.cell)!=null ? "BLOCKENTITY_PASS" : "BLOCKENTITY_FAIL";
            case "cell_external" -> status = r.externalSeen && !r.firstAccepted && "external_world_edit".equals(r.lastRefusal)
                    && current.is(Blocks.DIRT) ? "EXTERNAL_PASS" : "EXTERNAL_FAIL";
            case "maze_open", "maze_basic", "maze_detour", "maze_step", "maze_platform", "maze_drop",
                    "maze_door_default", "maze_door_enabled", "maze_gate_closed", "maze_gate_open",
                    "maze_fence", "maze_worksite", "maze_gate_open_only", "maze_gate_open_replan",
                    "maze_dynamic_vanilla", "maze_dynamic_replan",
                    "maze_vanilla_stairs", "maze_f0_f1_stairs", "maze_f0_f2_stairs",
                    "maze_f1_roof_only", "maze_f1_roof_gap_detour",
                    "maze_f1_roof_worksite", "maze_f1_landing_door" -> {
                Entity e=r.npc==null?null:r.level.getEntity(r.npc);
                double dist=e==null?999.0:Math.hypot(e.getX()-(r.goal.getX()+0.5),e.getZ()-(r.goal.getZ()+0.5));
                boolean height=r.variant>=3 && r.variant<=5;
                boolean heightProved=r.raisedSeen && r.groundAfterRaised
                        && r.maxObservedY>=r.origin.getY()+0.75
                        && r.minObservedY<=r.origin.getY()+0.25
                        && r.downwardTicks > 0
                        && (r.variant==5 || r.upwardTicks>0);
                status=r.mobInterference ? "MAZE_ENVIRONMENT"
                        : r.fixtureFailed || e==null || !r.navRequested ? "INCONCLUSIVE"
                        : r.goalReached && r.pathReachable && r.maxTickStep<=1.5
                            && (!height || heightProved) ? (height?"HEIGHT_PASS":"MAZE_PASS")
                        : r.goalReached && r.maxTickStep>1.5 ? "MAZE_MOVEMENT_ANOMALY"
                        : r.goalReached && height && !heightProved ? "HEIGHT_NOT_PROVEN"
                        : !r.pathReachable ? "MAZE_NO_PATH"
                        : r.ticks<800 ? "INCONCLUSIVE" : "MAZE_TIMEOUT";
                if (r.variant >= 6 && r.variant <= 15) {
                    // Observations are deliberately diagnostic: vanilla is not promised to open gates.
                    boolean crossed=r.maxObservedX >= r.origin.getX()+8.0;
                    String barrierVerdict = switch (r.variant) {
                        case 6,7 -> r.goalReached && r.obstacleEverOpen ? "DOOR_OPEN_AND_CROSS_PASS"
                                : (r.goalReached || crossed) && !r.obstacleEverOpen ? "DOOR_CROSSED_WITHOUT_OPEN_FAIL"
                                : "DOOR_BLOCKED_OBSERVED";
                        case 8 -> r.goalReached || crossed ? "CLOSED_GATE_CROSSED_FAIL" : "CLOSED_GATE_BLOCKED_OBSERVED";
                        case 9 -> r.goalReached ? "OPEN_GATE_PASS" : "OPEN_GATE_NO_ROUTE";
                        case 10 -> r.goalReached || crossed ? "FENCE_BYPASS_FAIL" : "FENCE_HELD_PASS";
                        case 11 -> r.goalReached && r.worksiteBeforeBlocked && r.worksiteAfterWritten
                                ? "WORKSITE_OCCUPANCY_PASS" : "WORKSITE_INCONCLUSIVE";
                        // These NEW results do not redefine v8's confirmed closed-gate observation.
                        case 12 -> r.goalReached && r.gateAccessOpened && r.gatePostOpenReachable
                                ? "GATE_OPEN_ONLY_PASS" : r.gateAccessOpened
                                ? "GATE_OPEN_ONLY_NO_RECOVERY_OBSERVED" : "GATE_ACCESS_NOT_TRIGGERED";
                        case 13 -> r.goalReached && r.gateAccessOpened && r.gatePostOpenReachable && r.gateReissueSent
                                ? "GATE_OPEN_REPLAN_PASS" : r.gateAccessOpened
                                ? "GATE_OPEN_REPLAN_NOT_REACHED" : "GATE_ACCESS_NOT_TRIGGERED";
                        case 14,15 -> !r.dynamicObstaclePlaced ? "DYNAMIC_OBSTACLE_NOT_PLACED"
                                : r.goalReached && r.dynamicDetourObserved && r.dynamicPostPathReachable
                                && (r.variant==14 || r.dynamicReissueSent)
                                ? r.variant==14 ? "DYNAMIC_VANILLA_REROUTE_PASS" : "DYNAMIC_REISSUE_REROUTE_PASS"
                                : r.goalReached ? "DYNAMIC_ARRIVED_WITHOUT_PROVEN_DETOUR"
                                : "DYNAMIC_NO_ARRIVAL";
                        default -> "INCONCLUSIVE";
                    };
                    if (r.fixtureFailed || !r.navRequested || r.mobInterference) {
                        barrierVerdict = r.mobInterference ? "MAZE_ENVIRONMENT" : "INCONCLUSIVE";
                    }
                    if (r.maxTickStep > 1.5) barrierVerdict = "MOVEMENT_ANOMALY";
                    status=barrierVerdict;
                    log(r,"barrier_metrics", "variant",Integer.toString(r.variant),
                            "planned_route_reachable",Boolean.toString(r.pathReachable),
                            "arrived",Boolean.toString(r.goalReached),"obstacle_opened",Boolean.toString(r.obstacleEverOpen),
                            "crossed_obstacle_x",Boolean.toString(crossed),
                            "max_tick_step",format(r.maxTickStep),
                            "max_stationary_streak_ticks",Integer.toString(r.maxStuckStreak),
                            "reverse_direction_ticks",Integer.toString(r.reverseTicks),
                            "path_versions",Integer.toString(r.activePathChanges),
                            "low_motion_checkpoints",Integer.toString(r.lowMotionCheckpoints),
                            "worksite_pre_denied",Boolean.toString(r.worksiteBeforeBlocked),
                            "worksite_post_written",Boolean.toString(r.worksiteAfterWritten),
                            "gate_access_opened",Boolean.toString(r.gateAccessOpened),
                            "post_open_path_reachable",Boolean.toString(r.gatePostOpenReachable),
                            "brain_reissue_sent",Boolean.toString(r.gateReissueSent),
                            "dynamic_obstacle_placed",Boolean.toString(r.dynamicObstaclePlaced),
                            "dynamic_post_path_reachable",Boolean.toString(r.dynamicPostPathReachable),
                            "dynamic_detour_observed",Boolean.toString(r.dynamicDetourObserved),
                            "dynamic_reissue_sent",Boolean.toString(r.dynamicReissueSent),
                            "interpretation",barrierVerdict);
                }
                if (r.variant>=16 && r.variant<=22) {
                    boolean clean = !r.mobInterference && !r.fixtureFailed && r.navRequested
                            && r.floorFixtureWritten && r.maxTickStep<=1.5;
                    boolean reached = r.goalReached && r.pathReachable;
                    boolean climbed = r.floorF1Reached && r.upwardTicks>0;
                    boolean pass = clean && reached && climbed && r.maxStuckStreak<=30;
                    switch (r.variant) {
                        case 16 -> pass=clean && reached && r.maxStuckStreak<=30 && r.upwardTicks>0
                                    && r.maxObservedY>=r.origin.getY()+1.75;
                        case 17 -> pass=pass && r.maxObservedY>=r.origin.getY()+4.75;
                        case 18 -> pass=pass && r.floorF2Reached && r.maxObservedY>=r.origin.getY()+9.75;
                        case 19 -> pass=pass && r.floorRoofTraversed;
                        case 20 -> pass=pass && r.floorDetourSeen && !r.floorGapNearObserved;
                        case 21 -> pass=pass && r.worksiteBeforeBlocked && r.worksiteAfterWritten;
                        case 22 -> pass=pass && r.obstacleEverOpen;
                        default -> { }
                    }
                    status = !clean ? (r.mobInterference?"MAZE_ENVIRONMENT":"FLOOR_INCONCLUSIVE")
                            : pass ? "FLOOR_PASS"
                            : reached ? "FLOOR_ARRIVED_WITH_UNVERIFIED_SAFETY"
                            : !r.pathReachable ? "FLOOR_NO_PATH"
                            : "FLOOR_NO_ARRIVAL";
                    log(r,"floor_metrics","variant",Integer.toString(r.variant),"status",status,
                            "fixture_written",Boolean.toString(r.floorFixtureWritten),
                            "start_y",r.origin.getY()+"", "goal_y",r.goal.getY()+"",
                            "f1_reached",Boolean.toString(r.floorF1Reached),
                            "f2_reached",Boolean.toString(r.floorF2Reached),
                            "roof_traversed",Boolean.toString(r.floorRoofTraversed),
                            "safe_gap_detour_seen",Boolean.toString(r.floorDetourSeen),
                            "unsafe_gap_crossing_seen",Boolean.toString(r.floorGapNearObserved),
                            "roof_occupied_write_blocked",Boolean.toString(r.worksiteBeforeBlocked),
                            "roof_after_departure_written",Boolean.toString(r.worksiteAfterWritten),
                            "motion_stall_gate_ticks","30",
                            "upper_door_opened",Boolean.toString(r.obstacleEverOpen),
                            "max_stuck_ticks",Integer.toString(r.maxStuckStreak),
                            "notes","path arrival alone never implies safe construction access");
                }
                log(r,"maze_metrics","ticks",Long.toString(r.ticks),"samples",Integer.toString(r.samples),
                        "path_reachable",Boolean.toString(r.pathReachable),"path_nodes",Integer.toString(r.pathNodes),
                        "nav_requested",Boolean.toString(r.navRequested),"goal_reached",Boolean.toString(r.goalReached),
                        "first_arrival_tick",Long.toString(r.firstArrivalTick),
                        "first_arrival_distance",format(r.firstArrivalDistance),"min_distance",format(r.minDistance),
                        "final_distance",format(dist),"max_tick_step",format(r.maxTickStep),
                        "max_sample_step",format(r.maxSampleStep),
                        "brain_target_absent_ticks",Long.toString(r.targetAbsentTicks),
                        "mob_interference",Boolean.toString(r.mobInterference),
                        "mob_interference_tick",Long.toString(r.mobInterferenceTick),
                        "height_variant",Integer.toString(r.variant),
                        "raised_seen",Boolean.toString(r.raisedSeen),
                        "ground_after_raised",Boolean.toString(r.groundAfterRaised),
                        "min_observed_y",format(r.minObservedY),"max_observed_y",format(r.maxObservedY),
                        "height_verified",Boolean.toString(!height || heightProved),
                        "upward_ticks",Integer.toString(r.upwardTicks),
                        "downward_ticks",Integer.toString(r.downwardTicks),
                        "max_up_tick_y",format(r.maxUpTick),"max_down_tick_y",format(r.maxDownTick),
                        "npc_uuid",r.npc==null?"missing":r.npc.toString(),
                        "route_ticks_logged",Long.toString(r.routeTicksLogged),
                        "planned_nodes_logged",Integer.toString(r.plannedNodesLogged),
                        "executing_path_versions",Integer.toString(r.activePathChanges),
                        "route_trace_truncated",Boolean.toString(r.routeTraceTruncated));
                // Freeze for VISUAL INSPECTION only AFTER evidence has determined route outcome.
                if (e instanceof Villager v) {
                    v.setNoAi(true);
                    log(r,"npc_frozen_after_verdict","pos",pos(v),"test",r.kind);
                }
            }
            case "drops" -> status = "DROPS_OBSERVED";
            default -> status = "INCONCLUSIVE";
        }
        log(r,"scenario_verdict","status",status,"test",r.kind,"revision",Long.toString(r.revision),
                "refusals",Integer.toString(r.refusals),"cell",current.getBlock().toString());
        Cleanup c = cleanup(r,p); // Explicitly AFTER verdict snapshot and evidence.
        boolean ok = c.ok;
        if (r.kind.equals("drops")) {
            ok = ok && c.preWorldUnits>=6 && c.preInventoryUnits>=4;
            if (!ok) status="DROPS_FAIL"; else status="DROPS_PASS";
        }
        if (!c.ok) status="CLEANUP_FAIL";
        if (r.evidenceFailed) status="INCONCLUSIVE";
        log(r,"result","status",status,"test",r.kind,"cleanup_ok",Boolean.toString(c.ok),
                "world_drops_post",Integer.toString(c.postWorldEntities),
                "player_inventory_post",Integer.toString(c.postInventoryUnits));
        r.completed=true;
        if (navSuite != null && r.kind.startsWith("maze") && navSuite.stage < navSuite.outcomes.length)
            navSuite.outcomes[navSuite.stage] = status;
        say(p,"A3 "+r.kind+": "+status+". Inventory/drops: "+c.preInventoryUnits+"/"+c.preWorldUnits+
                " -> "+c.postInventoryUnits+"/"+c.postWorldUnits+". Labyrinten/blocken lämnas kvar.");
        return 1;
    }

    private static Cleanup cleanup(Run r, ServerPlayer p) {
        ServerLevel level = p.level();
        AABB area=around(r.origin,20);
        List<ItemEntity> drops=level.getEntitiesOfClass(ItemEntity.class,area);
        int worldUnits=0;
        for (ItemEntity drop : drops) worldUnits+=drop.getItem().getCount();
        int invUnits=0, invStacks=0;
        for(int i=0;i<p.getInventory().getContainerSize();i++){
            ItemStack item=p.getInventory().getItem(i);
            if(!item.isEmpty()) {invUnits+=item.getCount();invStacks++;}
        }
        int cursorUnits=p.containerMenu.getCarried().getCount();
        log(r,"cleanup_before","world_item_entities",Integer.toString(drops.size()),
                "world_item_units",Integer.toString(worldUnits),"inventory_stacks",Integer.toString(invStacks),
                "inventory_units",Integer.toString(invUnits),"cursor_units",Integer.toString(cursorUnits));
        for (ItemEntity drop : drops) drop.discard();
        p.getInventory().clearContent();
        p.containerMenu.setCarried(ItemStack.EMPTY);
        int postStacks=0,postInv=0;
        for(int i=0;i<p.getInventory().getContainerSize();i++){
            ItemStack item=p.getInventory().getItem(i);
            if(!item.isEmpty()) {postInv+=item.getCount();postStacks++;}
        }
        List<ItemEntity> remaining=level.getEntitiesOfClass(ItemEntity.class,area);
        int postWorld=0;
        for (ItemEntity item:remaining) postWorld+=item.getItem().getCount();
        boolean ok=postInv==0 && postWorld==0 && p.containerMenu.getCarried().isEmpty();
        log(r,"cleanup_after","world_item_entities",Integer.toString(remaining.size()),
                "world_item_units",Integer.toString(postWorld),"inventory_stacks",Integer.toString(postStacks),
                "inventory_units",Integer.toString(postInv),"cursor_units",Integer.toString(p.containerMenu.getCarried().getCount()),
                "status",ok?"CLEAN":"DIRTY");
        return new Cleanup(invUnits,worldUnits,postInv,postWorld,remaining.size(),ok);
    }
    private record Cleanup(int preInventoryUnits,int preWorldUnits,int postInventoryUnits,
                           int postWorldUnits,int postWorldEntities,boolean ok) {}
    private static AABB around(BlockPos o,int r){return new AABB(o.getX()-r,o.getY()-8,o.getZ()-r,o.getX()+r,o.getY()+16,o.getZ()+r);}
    private static String pos(Entity e){return format(e.getX())+","+format(e.getY())+","+format(e.getZ());}
    private static String format(double d){return String.format(java.util.Locale.ROOT,"%.3f",d);}
    private static void say(ServerPlayer p,String s){p.sendSystemMessage(Component.literal(s));}

    private static void log(Run r,String event,String... fields){
        StringBuilder json=new StringBuilder("{\"schema\":1,\"run_id\":\"").append(r.id)
                .append("\",\"time\":\"").append(Instant.now()).append("\",\"event\":\"").append(event).append('"');
        for(int i=0;i+1<fields.length;i+=2)json.append(",\"").append(fields[i]).append("\":\"")
                .append(fields[i+1].replace("\\","\\\\").replace("\"","\\\"")).append('"');
        json.append("}\n");
        try{
            java.nio.file.Path dir=java.nio.file.Path.of("sbt-a3-evidence");Files.createDirectories(dir);
            Files.writeString(dir.resolve("events-"+r.id+".jsonl"),json.toString(),StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,StandardOpenOption.APPEND);
        }catch(IOException ex){r.evidenceFailed=true;LOGGER.error("A3 EVIDENCE WRITE FAILED; tests cannot be PASS without file",ex);}
    }
    private static final class NavSuite {
        final ServerPlayer player;
        final ServerLevel level;
        final boolean heightSuite, barrierSuite, gateSuite, dynamicSuite, floorSuite;
        final String[] outcomes;
        BlockPos fixedSite; // selected ONCE at suite command; never depends on later player motion
        int stage=0;
        int stageRetries;
        long nextStageTick=-1;
        boolean startingStage;
        NavSuite(ServerPlayer player,boolean heightSuite) {
            this(player, heightSuite?"height":"flat");
        }
        NavSuite(ServerPlayer player,String type) {
            this.player=player;this.level=player.level();
            this.heightSuite="height".equals(type);
            this.barrierSuite="barrier".equals(type);
            this.gateSuite="gate_recovery".equals(type);
            this.dynamicSuite="dynamic".equals(type);
            this.floorSuite="floor".equals(type);
            this.outcomes=new String[floorSuite?7:dynamicSuite?2:gateSuite?2:barrierSuite?6:3];
            java.util.Arrays.fill(this.outcomes,"NOT_RUN");
        }
        String testName(int i) {
            if(floorSuite) return new String[]{"vanilla_stairs","f0_f1","f0_f2","roof_only","roof_gap","roof_worksite","upper_door"}[i];
            if (dynamicSuite) return new String[]{"maze_dynamic_vanilla","maze_dynamic_replan"}[i];
            if (gateSuite) return new String[]{"maze_gate_open_only","maze_gate_open_replan"}[i];
            if (barrierSuite) return new String[]{"maze_door_default","maze_door_enabled",
                    "maze_gate_closed","maze_gate_open","maze_fence","maze_worksite"}[i];
            return (heightSuite ? new String[]{"maze_step","maze_platform","maze_drop"}
                    : new String[]{"maze_open","maze_basic","maze_detour"})[i];
        }
        String testNames() {
            return floorSuite ? "vanilla_stairs,f0_f1,f0_f2,roof_only,roof_gap,roof_worksite,upper_door" : dynamicSuite ? "dynamic_vanilla,dynamic_replan" : gateSuite ? "gate_open_only,gate_open_replan"
                    : barrierSuite ? "door_default,door_enabled,gate_closed,gate_open,fence,worksite"
                    : heightSuite ? "maze_step,maze_platform,maze_drop" : "maze_open,maze_basic,maze_detour";
        }
    }
    private static final class Run{
        final String id,dimension;
        final UUID player;
        final ServerLevel level;
        final BlockPos origin,marker,cell;
        final List<BlockPos> ownedBlocks=new ArrayList<>();
        String kind,lastRefusal="";
        long revision,startedTicks,ticks,observationPauseUntil;
        BlockState snapshot=Blocks.AIR.defaultBlockState();
        boolean completed,firstAccepted,secondAccepted,externalSeen,navRequested,evidenceFailed,pathReachable;
        boolean obstacleEverOpen,worksiteBeforeBlocked,worksiteAfterWritten;
        boolean gateAccessOpened,gatePostOpenReachable,gateReissueSent;
        boolean dynamicObstaclePlaced,dynamicPostPathReachable,dynamicDetourObserved,dynamicReissueSent;
        boolean floorFixtureWritten,floorF1Reached,floorF2Reached,floorRoofTraversed,
                floorDetourSeen,floorGapNearObserved;
        BlockPos floorGap;
        BlockPos dynamicObstacleCell;
        BlockPos obstacle, worksiteCell;
        double maxObservedX=-999999;
        int lowMotionCheckpoints, stuckStreak, maxStuckStreak, reverseTicks;
        double prevMoveDx, prevMoveDz;
        int refusals,samples,pathNodes;
        UUID npc;
        BlockPos goal;
        ServerPlayer ownerRef; // ephemeral player reference for automatic report; never persisted
        double lastX,lastY,lastZ,sampleX,sampleY,sampleZ;
        double maxTickStep,maxSampleStep,firstArrivalDistance=999.0,minDistance=999.0;
        long firstArrivalTick=-1,targetAbsentTicks;
        int nearGoalTicks;
        boolean goalReached, mobInterference, raisedSeen, groundAfterRaised, fixtureFailed;
        long mobInterferenceTick=-1;
        int variant=-1, upwardTicks, downwardTicks;
        long routeTicksLogged;
        int plannedNodesLogged, activePathChanges;
        String activePathSignature="";
        boolean routeTraceTruncated;
        final List<String[]> routeTickRecords=new ArrayList<>();
        double maxUpTick, maxDownTick;
        double minObservedY=999.0, maxObservedY=-999.0;
        Run(String id,UUID player,ServerLevel level,BlockPos origin,BlockPos marker,BlockPos cell){
            this.id=id;this.player=player;this.level=level;this.origin=origin;
            this.marker=marker;this.cell=cell;this.dimension=level.dimension().toString();
        }
    }
}
