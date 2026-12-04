package com.simblocktower.a2;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.minecraft.core.Direction;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.UUID;

/**
 * THROWAWAY NeoForge spike. This is deliberately not production economy code.
 * Batch A2: transfer attribution, automation ports and clean shutdown/reload persistence.
 * Test-only emerald serialization; NOT a crash-safe economic journal.
 * Only run in a NEW, DISPOSABLE, SINGLE-PLAYER test world.
 */
@Mod(BatchTreasuryProbe.MOD_ID)
public final class BatchTreasuryProbe {
    public static final String MOD_ID = "sbta2probe";
    // Only this purpose-built test block has a private inventory. It is NOT a vanilla chest.
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    private static final DeferredBlock<Block> TREASURY = BLOCKS.registerBlock(
            "treasury_probe", PrivateTreasuryBlock::new, props -> props.strength(2.0F));
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);
    private static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PrivateTreasuryBE>> TREASURY_BE =
            BLOCK_ENTITY_TYPES.register("treasury_probe", () -> new BlockEntityType<>(PrivateTreasuryBE::new, TREASURY.get()));
    private static final Logger LOGGER = LogUtils.getLogger();
    private ProbeRun run;

    public BatchTreasuryProbe(IEventBus modBus, ModContainer ignoredContainer) {
        BLOCKS.register(modBus);
        BLOCK_ENTITY_TYPES.register(modBus);
        NeoForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void commands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("a2")
                .then(Commands.literal("prepare").executes(ctx -> prepare(ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("outsider").executes(ctx -> open(ctx.getSource().getPlayerOrException(), false)))
                .then(Commands.literal("member").executes(ctx -> open(ctx.getSource().getPlayerOrException(), true)))
                .then(Commands.literal("hopper_below").executes(ctx -> hopper(ctx.getSource().getPlayerOrException(), false)))
                .then(Commands.literal("hopper_above").executes(ctx -> hopper(ctx.getSource().getPlayerOrException(), true)))
                .then(Commands.literal("unsupported").executes(ctx -> unsupported(ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("ports").executes(ctx -> ports(ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("persist_arm").executes(ctx -> persistArm(ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("persist_check").executes(ctx -> persistCheck(ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("report").executes(ctx -> report(ctx.getSource().getPlayerOrException()))));
    }

    private int prepare(ServerPlayer player) {
        ServerLevel level = player.level();
        if (player.containerMenu instanceof ObservedChestMenu) {
            say(player, "A2: Stäng först testkistans fönster.");
            return 0;
        }
        if (run != null && !run.dimension.equals(level.dimension().toString())) {
            say(player, "A2: Byt tillbaka till testdimensionen innan nytt prepare.");
            return 0;
        }
        BlockPos p = run == null ? player.blockPosition().offset(2, 1, 0) : run.pos;
        BlockPos below = p.below();
        if (run == null && (!level.getBlockState(p).isAir() || !level.getBlockState(below).isAir())) {
            say(player, "A2: Platsen 2 block österut / 1 upp och blocket under måste vara luft. Flytta dig.");
            return 0;
        }
        // Reusing only the explicitly owned fixture is safe in a disposable test world.
        if (run != null && !level.getBlockState(p).is(TREASURY.get())) {
            say(player, "A2: Testkistan har ändrats; nytt testområde krävs.");
            return 0;
        }
        if (run != null && level.getBlockState(below).is(Blocks.HOPPER)) {
            level.setBlockAndUpdate(below, Blocks.AIR.defaultBlockState());
        }
        if (run != null && level.getBlockState(p.above()).is(Blocks.HOPPER)) {
            level.setBlockAndUpdate(p.above(), Blocks.AIR.defaultBlockState());
        }
        // Replace only the probe-owned block, never arbitrary player structures.
        if (run != null) level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(p, TREASURY.get().defaultBlockState());
        BlockEntity blockEntity = level.getBlockEntity(p);
        if (!(blockEntity instanceof PrivateTreasuryBE treasuryBE)) {
            say(player, "A2: ERROR – kistblockentity saknas.");
            return 0;
        }
        Container chest = treasuryBE.inventory;
        chest.clearContent();
        // Three separate 1 000-unit tokens: shift-click takes only one item.
        for (int i = 0; i < 3; i++) chest.setItem(i, new ItemStack(Items.EMERALD, 1));
        chest.setChanged();
        run = new ProbeRun(UUID.randomUUID().toString(), level.dimension().toString(), p,
                player.getUUID(), countPlayer(player));
        evidence(run, "prepare", "actor", player.getUUID().toString(), "chest", "3", "player_baseline", Integer.toString(run.playerBaseline), "java_version", System.getProperty("java.version"));
        say(player, "A2 READY. Kista 2 block österut, 1 upp. Kör valt /a2 scenario.");
        return 1;
    }

    private int open(ServerPlayer player, boolean member) {
        if (!checkOwner(player)) return 0;
        if (player.containerMenu instanceof ObservedChestMenu) {
            say(player, "A2: Stäng det gamla testfönstret först.");
            return 0;
        }
        if (run.completed || run.hopperMode || run.testType != null) {
            say(player, "A2: Kör /a2 prepare för att starta om fixturen.");
            return 0;
        }
        if (!player.level().getBlockState(run.pos).is(TREASURY.get())) {
            evidence(run, "fixture_missing", "actor", player.getUUID().toString());
            say(player, "A2: Testkistan saknas. INCONCLUSIVE.");
            return 0;
        }
        BlockEntity blockEntity = player.level().getBlockEntity(run.pos);
        if (!(blockEntity instanceof PrivateTreasuryBE treasuryBE)) {
            evidence(run, "fixture_missing_inventory", "actor", player.getUUID().toString());
            return 0;
        }
        Container chest = treasuryBE.inventory;
        if (chestMoney(chest) != 3) {
            evidence(run, "fixture_contaminated", "chest", Integer.toString(chestMoney(chest)));
            say(player, "A2: Fel belopp i kistan. Kör /a2 prepare.");
            return 0;
        }
        run.member = member;
        run.testType = member ? "member" : "outsider";
        evidence(run, "menu_request", "actor", player.getUUID().toString(), "role", run.testType);
        player.openMenu(new SimpleMenuProvider((id, inventory, ignored) ->
                new ObservedChestMenu(id, inventory, chest, run), Component.literal("A2 Treasury Probe")));
        say(player, "A2: Ta EN smaragd ur första slotten. Stäng menyn; /a2 report (eller /a2 persist_arm efter member).");
        return 1;
    }

    private int ports(ServerPlayer player) {
        if (!checkOwner(player)) return 0;
        if (run.completed || run.testType != null) { say(player, "A2: /a2 prepare först."); return 0; }
        BlockEntity be = player.level().getBlockEntity(run.pos);
        if (!(be instanceof PrivateTreasuryBE treasuryBE) || chestMoney(treasuryBE.inventory) != 3) return 0;
        int accessible = 0;
        for (Direction side : Direction.values()) {
            boolean exposed = player.level().getCapability(Capabilities.Item.BLOCK, run.pos, side) != null;
            if (exposed) accessible++;
            evidence(run, "port_probe", "side", side.name(), "exposed", Boolean.toString(exposed));
        }
        boolean vanillaContainer = be instanceof Container;
        String status = accessible == 0 && !vanillaContainer ? "PORTS_BLOCKED" : "PORTS_FAIL";
        evidence(run, "result", "status", status, "exposed_ports", Integer.toString(accessible),
                "vanilla_container", Boolean.toString(vanillaContainer));
        run.testType = "ports"; run.completed = true;
        say(player, "A2 ports: " + status);
        return 1;
    }

    private int unsupported(ServerPlayer player) {
        if (!checkOwner(player)) return 0;
        if (run.completed || run.testType != null || run.hopperMode) {
            say(player, "A2: /a2 prepare först."); return 0;
        }
        BlockEntity be = player.level().getBlockEntity(run.pos);
        if (!(be instanceof PrivateTreasuryBE treasuryBE) || chestMoney(treasuryBE.inventory) != 3) return 0;
        run.member = true;
        run.testType = "unsupported";
        player.openMenu(new SimpleMenuProvider((id, inventory, ignored) ->
                new ObservedChestMenu(id, inventory, treasuryBE.inventory, run), Component.literal("A2 Treasury Probe")));
        say(player, "A2: Håll musen över FÖRSTA emerald-slotten och tryck snabbfältsknapp 1. Ta INTE item. Esc, /a2 report.");
        return 1;
    }

    private int hopper(ServerPlayer player, boolean above) {
        if (!checkOwner(player)) return 0;
        if (run.completed || run.testType != null) {
            say(player, "A2: Kör /a2 prepare först."); return 0;
        }
        BlockPos probe = above ? run.pos.above() : run.pos.below();
        if (!player.level().getBlockState(probe).isAir()) {
            evidence(run, "hopper_fixture_blocked", "pos", probe.toShortString());
            say(player, "A2: Block där hoppern ska stå är upptaget. INCONCLUSIVE."); return 0;
        }
        run.hopperMode = true;
        run.hopperAbove = above;
        run.testType = above ? "hopper_above" : "hopper_below";
        boolean capabilityExposed = player.level().getCapability(Capabilities.Item.BLOCK, run.pos,
                above ? Direction.UP : Direction.DOWN) != null;
        run.capabilityExposed = capabilityExposed;
        evidence(run, "automation_boundary", "direction", above ? "UP" : "DOWN",
                "blockentity_is_container", Boolean.toString(player.level().getBlockEntity(run.pos) instanceof Container),
                "item_capability_exposed", Boolean.toString(capabilityExposed));
        player.level().setBlockAndUpdate(probe, Blocks.HOPPER.defaultBlockState());
        BlockEntity be = player.level().getBlockEntity(probe);
        if (above) {
            if (be instanceof HopperBlockEntity hopper) hopper.setItem(0, new ItemStack(Items.EMERALD, 2));
            else { evidence(run, "fixture_error", "reason", "hopper_missing"); return 0; }
        }
        run.hopperStartedNs = System.nanoTime();
        evidence(run, "hopper_placed", "pos", probe.toShortString(), "loaded", above ? "2" : "0");
        say(player, "A2: Vänta minst fem verkliga sekunder. Kör /a2 report.");
        return 1;
    }

    private int persistArm(ServerPlayer player) {
        if (!checkOwner(player)) return 0;
        if (player.containerMenu instanceof ObservedChestMenu) {
            say(player, "A2: Stäng menyn med Esc före persist_arm."); return 0;
        }
        if (run.completed || !"member".equals(run.testType) || run.moves != 1 || run.alarms != 0
                || countPlayer(player) - run.playerBaseline != 1) {
            say(player, "A2: Gör /a2 prepare, /a2 member, ta exakt ett emerald och stäng menyn först."); return 0;
        }
        BlockEntity be = player.level().getBlockEntity(run.pos);
        if (!(be instanceof PrivateTreasuryBE primary) || chestMoney(primary.inventory) != 2) {
            evidence(run, "persist_arm_rejected", "reason", "unexpected_primary"); return 0;
        }
        BlockPos controlPos = run.pos.offset(0, 0, 2);
        if (!player.level().getBlockState(controlPos).isAir()) {
            evidence(run, "persist_arm_rejected", "reason", "control_space_blocked");
            say(player, "A2: Andra testblockets plats är upptagen. Flytta till fri yta och gör prepare igen."); return 0;
        }
        player.level().setBlockAndUpdate(controlPos, TREASURY.get().defaultBlockState());
        BlockEntity controlBe = player.level().getBlockEntity(controlPos);
        if (!(controlBe instanceof PrivateTreasuryBE control)) {
            evidence(run, "persist_arm_rejected", "reason", "missing_control_be"); return 0;
        }
        for (int i = 0; i < 3; i++) control.inventory.setItem(i, new ItemStack(Items.EMERALD, 1));
        primary.checkpointId = run.id;
        primary.checkpointRole = "spent";
        primary.checkpointOwner = player.getUUID().toString();
        primary.checkpointPlayerCount = countPlayer(player);
        control.checkpointId = run.id;
        control.checkpointRole = "control";
        control.checkpointOwner = player.getUUID().toString();
        primary.setChanged(); control.setChanged();
        evidence(run, "persist_arm", "spent_pos", run.pos.toShortString(), "spent", "2",
                "control_pos", controlPos.toShortString(), "control", "3",
                "player_count", Integer.toString(primary.checkpointPlayerCount));
        run.completed = true;
        say(player, "A2 ARMED. Spara och stäng Minecraft HELT. Starta A2 igen, öppna SAMMA värld, kör /a2 persist_check.");
        return 1;
    }

    private int persistCheck(ServerPlayer player) {
        if (run != null) {
            say(player, "A2: Måste starta om Minecraft helt efter /a2 persist_arm. INCONCLUSIVE."); return 0;
        }
        ServerLevel level = player.level();
        BlockPos center = player.blockPosition();
        PrivateTreasuryBE primary = null, control = null;
        int found = 0;
        // Bounded scan ONLY when operator requests it. No tick scans or chunkloads.
        for (int x = -8; x <= 8; x++) for (int y = -4; y <= 4; y++) for (int z = -8; z <= 8; z++) {
            BlockPos p = center.offset(x,y,z);
            if (!level.hasChunkAt(p)) continue;
            if (level.getBlockEntity(p) instanceof PrivateTreasuryBE be &&
                    player.getUUID().toString().equals(be.checkpointOwner) && !be.checkpointId.isEmpty()) {
                if ("spent".equals(be.checkpointRole)) { primary = be; found++; }
                if ("control".equals(be.checkpointRole)) { control = be; found++; }
            }
        }
        if (primary == null || control == null || found != 2) {
            ProbeRun errorRun = new ProbeRun(UUID.randomUUID().toString(), level.dimension().toString(), center,
                    player.getUUID(), countPlayer(player));
            evidence(errorRun, "persist_result", "status", "INCONCLUSIVE", "reason", "checkpoint_pair_missing_or_ambiguous",
                    "found", Integer.toString(found));
            say(player, "A2 PERSIST INCONCLUSIVE: två märkta block hittades inte inom 8 block. Se logg.");
            return 0;
        }
        ProbeRun restored = new ProbeRun(primary.checkpointId, level.dimension().toString(), primary.getBlockPos(),
                player.getUUID(), 0);
        int spent = chestMoney(primary.inventory), clean = chestMoney(control.inventory);
        int playerCount = countPlayer(player);
        boolean tokensOk = spent == 2 && clean == 3;
        boolean playerOk = playerCount == primary.checkpointPlayerCount;
        boolean rolesOk = primary.checkpointId.equals(control.checkpointId);
        boolean noAutoPorts = level.getCapability(Capabilities.Item.BLOCK, primary.getBlockPos(), Direction.DOWN) == null;
        String status = tokensOk && playerOk && rolesOk && noAutoPorts ? "PERSIST_PASS" : "PERSIST_FAIL";
        evidence(restored, "persist_result", "status", status, "spent", Integer.toString(spent),
                "control", Integer.toString(clean), "player_count", Integer.toString(playerCount),
                "expected_player_count", Integer.toString(primary.checkpointPlayerCount),
                "id_match", Boolean.toString(rolesOk), "automation_port_absent", Boolean.toString(noAutoPorts),
                "java_version", System.getProperty("java.version"));
        say(player, "A2 PERSIST: " + status + ". Exportera en ZIP efter alla scenarier.");
        return 1;
    }

    private int report(ServerPlayer player) {
        if (!checkOwner(player)) return 0;
        if (run.testType == null) {
            say(player, "A2: Välj ett scenario efter /a2 prepare.");
            return 0;
        }
        BlockEntity be = player.level().getBlockEntity(run.pos);
        if (!(be instanceof PrivateTreasuryBE treasuryBE)) {
            evidence(run, "result", "status", "INCONCLUSIVE", "reason", "missing_chest");
            say(player, "A2: INCONCLUSIVE – testkista saknas.");
            return 0;
        }
        Container chest = treasuryBE.inventory;
        int c = chestMoney(chest);
        int p = countPlayer(player) - run.playerBaseline;
        if (run.hopperMode) {
            BlockPos probe = run.hopperAbove ? run.pos.above() : run.pos.below();
            BlockEntity hbe = player.level().getBlockEntity(probe);
            int h = hbe instanceof HopperBlockEntity hopper ? chestMoney(hopper) : -1;
            long elapsedMs = (System.nanoTime() - run.hopperStartedNs) / 1_000_000L;
            int expectedHopper = run.hopperAbove ? 2 : 0;
            String status = elapsedMs < 4000 || run.evidenceFailed || h < 0 ? "INCONCLUSIVE"
                    : c == 3 && h == expectedHopper && !run.capabilityExposed && p == 0
                        ? "HOPPER_BLOCKED" : "HOPPER_FAIL";
            evidence(run, "result", "status", status, "test", run.testType,
                    "chest", Integer.toString(c), "hopper", Integer.toString(h),
                    "player_delta", Integer.toString(p), "elapsed_ms", Long.toString(elapsedMs),
                    "capability_exposed", Boolean.toString(run.capabilityExposed));
            say(player, "A2 " + run.testType + ": " + status);
        } else if ("unsupported".equals(run.testType)) {
            String status = c == 3 && p == 0 && run.unsupportedInputs > 0 && run.moves == 0
                    && !run.evidenceFailed ? "UNSUPPORTED_BLOCKED" : "INCONCLUSIVE";
            evidence(run, "result", "status", status, "chest", Integer.toString(c),
                    "player_delta", Integer.toString(p), "blocked_inputs", Integer.toString(run.unsupportedInputs));
            say(player, "A2 unsupported input: " + status);
        } else {
            boolean good = c == 2 && p == 1 && run.moves == 1 && run.alarms == (run.member ? 0 : 1);
            String status = run.evidenceFailed ? "INCONCLUSIVE"
                    : (good ? "MENU_PASS" : (run.safetyViolations > 0 || run.moves > 0 ? "MENU_FAIL" : "INCONCLUSIVE"));
            evidence(run, "result", "status", status, "test", run.testType,
                    "chest", Integer.toString(c), "player_delta", Integer.toString(p),
                    "moves", Integer.toString(run.moves), "alarms", Integer.toString(run.alarms));
            say(player, "A2 " + run.testType + ": " + status);
        }
        run.completed = true;
        return 1;
    }

    private boolean checkOwner(ServerPlayer player) {
        if (run == null || !run.playerId.equals(player.getUUID())
                || !run.dimension.equals(player.level().dimension().toString())) {
            say(player, "A2: Kör /a2 prepare i en ny, separat testvärld först.");
            return false;
        }
        return true;
    }

    private static int chestMoney(Container container) {
        int sum = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.is(Items.EMERALD)) sum += stack.getCount();
        }
        return sum;
    }

    private static int countPlayer(ServerPlayer player) {
        int sum = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(Items.EMERALD)) sum += s.getCount();
        }
        ItemStack carried = player.containerMenu.getCarried();
        if (carried.is(Items.EMERALD)) sum += carried.getCount();
        return sum;
    }

    private static void say(ServerPlayer p, String text) {
        p.sendSystemMessage(Component.literal(text));
    }

    // Minimal append-only evidence; no game chat debug stream, no personal display names.
    private static void evidence(ProbeRun run, String event, String... fields) {
        StringBuilder json = new StringBuilder("{\"schema\":1,\"run_id\":\"").append(run.id)
                .append("\",\"time\":\"").append(Instant.now()).append("\",\"event\":\"").append(event).append('"');
        for (int i = 0; i + 1 < fields.length; i += 2) {
            // Only static field names and validated UUID/number/enum fields are emitted here.
            json.append(",\"").append(fields[i]).append("\":\"").append(fields[i + 1]).append('"');
        }
        json.append("}\n");
        try {
            Path folder = Path.of("sbt-a2-evidence");
            Files.createDirectories(folder);
            Files.writeString(folder.resolve("events-" + run.id + ".jsonl"), json.toString(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            LOGGER.error("A2 EVIDENCE WRITE FAILED; result MUST BE INCONCLUSIVE", e);
            run.evidenceFailed = true;
        }
    }

    private static final class ProbeRun {
        final String id, dimension;
        final BlockPos pos;
        final UUID playerId;
        final int playerBaseline;
        String testType;
        boolean member, hopperMode, hopperAbove, completed, evidenceFailed, capabilityExposed;
        int moves, alarms, safetyViolations, unsupportedInputs;
        long hopperStartedNs;
        ProbeRun(String id, String dimension, BlockPos pos, UUID playerId, int playerBaseline) {
            this.id = id; this.dimension = dimension; this.pos = pos;
            this.playerId = playerId; this.playerBaseline = playerBaseline;
        }
    }

    private static final class ObservedChestMenu extends ChestMenu {
        private final Container chest;
        private final ProbeRun run;
        private boolean counted;

        ObservedChestMenu(int id, net.minecraft.world.entity.player.Inventory inventory,
                          Container chest, ProbeRun run) {
            super(MenuType.GENERIC_9x3, id, inventory, chest, 3);
            this.chest = chest; this.run = run;
        }

        @Override
        public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
            if (!(player instanceof ServerPlayer sp) || run.completed) return;
            if (slotIndex >= 27) {
                evidence(run, "player_slot_denied", "slot", Integer.toString(slotIndex));
                return; // probe does not accept arbitrary player deposits
            }
            if (counted && slotIndex >= 0 && slotIndex < 27) return; // one cash lot per experiment
            if (input != ContainerInput.PICKUP && input != ContainerInput.QUICK_MOVE) {
                run.unsupportedInputs++;
                evidence(run, "unsupported_input", "kind", input.name());
                return; // do not allow an unobserved transfer during this A2 smoke test
            }
            int chestBefore = chestMoney(chest);
            int playerBefore = countPlayer(sp);
            super.clicked(slotIndex, button, input, player);
            int chestAfter = chestMoney(chest);
            int playerAfter = countPlayer(sp);
            int moved = chestBefore - chestAfter;
            int gained = playerAfter - playerBefore;
            evidence(run, "click", "actor", sp.getUUID().toString(), "input", input.name(),
                    "chest_before", Integer.toString(chestBefore), "chest_after", Integer.toString(chestAfter),
                    "player_before", Integer.toString(playerBefore), "player_after", Integer.toString(playerAfter));
            if (moved > 0 && gained == moved && !counted) {
                counted = true;
                run.moves++;
                evidence(run, "transfer_commit", "actor", sp.getUUID().toString(), "units", Integer.toString(moved));
                if (!run.member) {
                    run.alarms++;
                    evidence(run, "theft_alert", "actor", sp.getUUID().toString(), "alarm_id", run.id + "-theft");
                }
            } else if (moved > 0 && gained != moved) {
                run.safetyViolations++;
                evidence(run, "transfer_ambiguous", "chest_delta", Integer.toString(moved), "player_delta", Integer.toString(gained));
            }
        }
    }

    /** Private BlockEntity test storage: emerald counts only, NOT production item persistence. */
    private static final class PrivateTreasuryBE extends BlockEntity {
        final SimpleContainer inventory = new SimpleContainer(27) {
            @Override public void setChanged() {
                super.setChanged();
                PrivateTreasuryBE.this.setChanged(); // mark the chunk dirty for disk save
            }
        };
        String checkpointId = "", checkpointRole = "", checkpointOwner = "";
        int checkpointPlayerCount;
        PrivateTreasuryBE(BlockPos pos, BlockState state) {
            super(TREASURY_BE.get(), pos, state);
        }
        @Override protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            for (int i = 0; i < 27; i++) {
                ItemStack s = inventory.getItem(i);
                output.putInt("e" + i, s.is(Items.EMERALD) ? s.getCount() : 0);
            }
            output.putString("checkpointId", checkpointId);
            output.putString("checkpointRole", checkpointRole);
            output.putString("checkpointOwner", checkpointOwner);
            output.putInt("checkpointPlayerCount", checkpointPlayerCount);
        }
        @Override protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            for (int i = 0; i < 27; i++) {
                int amount = Math.max(0, Math.min(64, input.getIntOr("e" + i, 0)));
                inventory.setItem(i, amount == 0 ? ItemStack.EMPTY : new ItemStack(Items.EMERALD, amount));
            }
            checkpointId = input.getStringOr("checkpointId", "");
            checkpointRole = input.getStringOr("checkpointRole", "");
            checkpointOwner = input.getStringOr("checkpointOwner", "");
            checkpointPlayerCount = input.getIntOr("checkpointPlayerCount", 0);
        }
    }

    /** Purpose-built physical block: avoids vanilla ChestBlockEntity's automatic inventory port. */
    private static final class PrivateTreasuryBlock extends Block implements EntityBlock {
        PrivateTreasuryBlock(BlockBehaviour.Properties properties) { super(properties); }
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new PrivateTreasuryBE(pos, state);
        }
    }

}
