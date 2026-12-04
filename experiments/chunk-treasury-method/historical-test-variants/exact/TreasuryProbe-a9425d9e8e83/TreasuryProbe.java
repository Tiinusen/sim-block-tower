package com.simblocktower.a0;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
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
 * It tests client-origin menu transfer attribution and a vanilla hopper bypass.
 * Only run in a NEW, DISPOSABLE, SINGLE-PLAYER test world.
 */
@Mod(TreasuryProbe.MOD_ID)
public final class TreasuryProbe {
    public static final String MOD_ID = "sbta0probe";
    private static final Logger LOGGER = LogUtils.getLogger();
    private ProbeRun run;

    public TreasuryProbe(IEventBus ignoredModBus, ModContainer ignoredContainer) {
        NeoForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void commands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("a0")
                .then(Commands.literal("prepare").executes(ctx -> prepare(ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("outsider").executes(ctx -> open(ctx.getSource().getPlayerOrException(), false)))
                .then(Commands.literal("member").executes(ctx -> open(ctx.getSource().getPlayerOrException(), true)))
                .then(Commands.literal("hopper").executes(ctx -> hopper(ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("report").executes(ctx -> report(ctx.getSource().getPlayerOrException()))));
    }

    private int prepare(ServerPlayer player) {
        ServerLevel level = player.level();
        if (player.containerMenu instanceof ObservedChestMenu) {
            say(player, "A0: Stäng först testkistans fönster.");
            return 0;
        }
        if (run != null && !run.dimension.equals(level.dimension().toString())) {
            say(player, "A0: Byt tillbaka till testdimensionen innan nytt prepare.");
            return 0;
        }
        BlockPos p = run == null ? player.blockPosition().offset(2, 1, 0) : run.pos;
        BlockPos below = p.below();
        if (run == null && (!level.getBlockState(p).isAir() || !level.getBlockState(below).isAir())) {
            say(player, "A0: Platsen 2 block österut / 1 upp och blocket under måste vara luft. Flytta dig.");
            return 0;
        }
        // Reusing only the explicitly owned fixture is safe in a disposable test world.
        if (run != null && !level.getBlockState(p).is(Blocks.CHEST)) {
            say(player, "A0: Testkistan har ändrats; nytt testområde krävs.");
            return 0;
        }
        if (run != null && level.getBlockState(below).is(Blocks.HOPPER)) {
            level.setBlockAndUpdate(below, Blocks.AIR.defaultBlockState());
        }
        level.setBlockAndUpdate(p, Blocks.CHEST.defaultBlockState());
        BlockEntity blockEntity = level.getBlockEntity(p);
        if (!(blockEntity instanceof Container chest)) {
            say(player, "A0: ERROR – kistblockentity saknas.");
            return 0;
        }
        chest.clearContent();
        // Three separate 1 000-unit tokens: shift-click takes only one item.
        for (int i = 0; i < 3; i++) chest.setItem(i, new ItemStack(Items.EMERALD, 1));
        chest.setChanged();
        run = new ProbeRun(UUID.randomUUID().toString(), level.dimension().toString(), p,
                player.getUUID(), countPlayer(player));
        evidence(run, "prepare", "actor", player.getUUID().toString(), "chest", "3", "player_baseline", Integer.toString(run.playerBaseline), "java_version", System.getProperty("java.version"));
        say(player, "A0 READY. Kista 2 block österut, 1 upp. Kör /a0 outsider eller /a0 member.");
        return 1;
    }

    private int open(ServerPlayer player, boolean member) {
        if (!checkOwner(player)) return 0;
        if (player.containerMenu instanceof ObservedChestMenu) {
            say(player, "A0: Stäng det gamla testfönstret först.");
            return 0;
        }
        if (run.completed || run.hopperMode) {
            say(player, "A0: Kör /a0 prepare för att starta om fixturen.");
            return 0;
        }
        if (!player.level().getBlockState(run.pos).is(Blocks.CHEST)) {
            evidence(run, "fixture_missing", "actor", player.getUUID().toString());
            say(player, "A0: Testkistan saknas. INCONCLUSIVE.");
            return 0;
        }
        BlockEntity blockEntity = player.level().getBlockEntity(run.pos);
        if (!(blockEntity instanceof Container chest)) {
            evidence(run, "fixture_missing_inventory", "actor", player.getUUID().toString());
            return 0;
        }
        if (chestMoney(chest) != 3) {
            evidence(run, "fixture_contaminated", "chest", Integer.toString(chestMoney(chest)));
            say(player, "A0: Fel belopp i kistan. Kör /a0 prepare.");
            return 0;
        }
        run.member = member;
        run.testType = member ? "member" : "outsider";
        evidence(run, "menu_request", "actor", player.getUUID().toString(), "role", run.testType);
        player.openMenu(new SimpleMenuProvider((id, inventory, ignored) ->
                new ObservedChestMenu(id, inventory, chest, this, run), Component.literal("A0 Treasury Probe")));
        say(player, "A0: Ta EN smaragd ur översta vänstra slotten. Stäng menyn och kör /a0 report.");
        return 1;
    }

    private int hopper(ServerPlayer player) {
        if (!checkOwner(player)) return 0;
        if (run.completed || run.testType != null) {
            say(player, "A0: Kör /a0 prepare först, utan att öppna kistan.");
            return 0;
        }
        BlockPos below = run.pos.below();
        if (!player.level().getBlockState(below).isAir()) {
            evidence(run, "hopper_fixture_blocked", "below", below.toShortString());
            say(player, "A0: Block under kistan är upptaget. INCONCLUSIVE.");
            return 0;
        }
        run.hopperMode = true;
        run.testType = "hopper";
        run.hopperStartedNs = System.nanoTime();
        player.level().setBlockAndUpdate(below, Blocks.HOPPER.defaultBlockState());
        evidence(run, "hopper_placed", "pos", below.toShortString());
        say(player, "A0: Vänta 5 sekunder verklig tid och kör /a0 report. Flytta inte föremålen.");
        return 1;
    }

    private int report(ServerPlayer player) {
        if (!checkOwner(player)) return 0;
        if (run.testType == null) {
            say(player, "A0: Välj först /a0 outsider, /a0 member eller /a0 hopper.");
            return 0;
        }
        BlockEntity be = player.level().getBlockEntity(run.pos);
        if (!(be instanceof Container chest)) {
            evidence(run, "result", "status", "INCONCLUSIVE", "reason", "missing_chest");
            say(player, "A0: INCONCLUSIVE – testkista saknas.");
            return 0;
        }
        int c = chestMoney(chest);
        int p = countPlayer(player) - run.playerBaseline;
        if (run.hopperMode) {
            BlockEntity beBelow = player.level().getBlockEntity(run.pos.below());
            int h = beBelow instanceof HopperBlockEntity hopper ? chestMoney(hopper) : -1;
            long elapsedMs = (System.nanoTime() - run.hopperStartedNs) / 1_000_000L;
            String status = elapsedMs < 3000 || run.evidenceFailed ? "INCONCLUSIVE"
                    : ((c < 3 && h > 0) ? "BYPASS_DETECTED" : (c == 3 && h == 0 ? "BLOCKED" : "INCONCLUSIVE"));
            evidence(run, "result", "status", status, "chest", Integer.toString(c), "hopper", Integer.toString(h), "player_delta", Integer.toString(p), "elapsed_ms", Long.toString(elapsedMs));
            say(player, "A0 HOPPER: " + (run.evidenceFailed ? "INCONCLUSIVE" : status) + ". Loggfil: sbt-a0-evidence.");
        } else {
            boolean good = c == 2 && p == 1 && run.moves == 1 && run.alarms == (run.member ? 0 : 1);
            String status = run.evidenceFailed ? "INCONCLUSIVE" : (good ? "MENU_PASS" : (run.safetyViolations > 0 || run.moves > 0 ? "MENU_FAIL" : "INCONCLUSIVE"));
            evidence(run, "result", "status", status, "chest", Integer.toString(c), "player_delta", Integer.toString(p),
                    "moves", Integer.toString(run.moves), "alarms", Integer.toString(run.alarms));
            say(player, "A0 " + run.testType + ": " + (run.evidenceFailed ? "INCONCLUSIVE" : status) + ". Loggfil: sbt-a0-evidence.");
        }
        run.completed = true;
        return 1;
    }

    private boolean checkOwner(ServerPlayer player) {
        if (run == null || !run.playerId.equals(player.getUUID())
                || !run.dimension.equals(player.level().dimension().toString())) {
            say(player, "A0: Kör /a0 prepare i en ny, separat testvärld först.");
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

    private static void say(Player p, String text) {
        p.displayClientMessage(Component.literal(text), false);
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
            Path folder = Path.of("sbt-a0-evidence");
            Files.createDirectories(folder);
            Files.writeString(folder.resolve("events-" + run.id + ".jsonl"), json.toString(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            LOGGER.error("A0 EVIDENCE WRITE FAILED; result MUST BE INCONCLUSIVE", e);
            run.evidenceFailed = true;
        }
    }

    private static final class ProbeRun {
        final String id, dimension;
        final BlockPos pos;
        final UUID playerId;
        final int playerBaseline;
        String testType;
        boolean member, hopperMode, completed, evidenceFailed;
        int moves, alarms, safetyViolations;
        long hopperStartedNs;
        ProbeRun(String id, String dimension, BlockPos pos, UUID playerId, int playerBaseline) {
            this.id = id; this.dimension = dimension; this.pos = pos;
            this.playerId = playerId; this.playerBaseline = playerBaseline;
        }
    }

    private static final class ObservedChestMenu extends ChestMenu {
        private final Container chest;
        private final TreasuryProbe probe;
        private final ProbeRun run;
        private boolean counted;

        ObservedChestMenu(int id, net.minecraft.world.entity.player.Inventory inventory,
                          Container chest, TreasuryProbe probe, ProbeRun run) {
            super(MenuType.GENERIC_9x3, id, inventory, chest, 3);
            this.chest = chest; this.probe = probe; this.run = run;
        }

        @Override
        public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
            if (!(player instanceof ServerPlayer sp) || run.completed) return;
            if (counted && slotIndex >= 0 && slotIndex < 27) return; // one cash lot per experiment
            if (input != ContainerInput.PICKUP && input != ContainerInput.QUICK_MOVE) {
                evidence(run, "unsupported_input", "kind", input.name());
                return; // do not allow an unobserved transfer during this A0 smoke test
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
}
