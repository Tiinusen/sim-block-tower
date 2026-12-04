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
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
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
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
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
    private Run run;

    public WorldNpcProbe(IEventBus bus, ModContainer ignored) {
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
                .then(Commands.literal("maze").executes(c -> maze(c.getSource().getPlayerOrException(), false)))
                .then(Commands.literal("maze_detour").executes(c -> maze(c.getSource().getPlayerOrException(), true)))
                .then(Commands.literal("npc_arm").executes(c -> npcArm(c.getSource().getPlayerOrException())))
                .then(Commands.literal("npc_check").executes(c -> npcCheck(c.getSource().getPlayerOrException())))
                .then(Commands.literal("drops").executes(c -> drops(c.getSource().getPlayerOrException())))
                .then(Commands.literal("report").executes(c -> report(c.getSource().getPlayerOrException()))));
    }

    private int prepare(ServerPlayer p) {
        ServerLevel level = p.level();
        if (run != null && !run.completed) {
            say(p, "A3: Kör /a3 report innan nästa prepare (eller starta om en disposable testvärld vid fel).");
            return 0;
        }
        BlockPos origin = run == null ? p.blockPosition() : run.origin;
        if (run != null && (!run.dimension.equals(level.dimension().toString()) || !run.player.equals(p.getUUID()))) {
            say(p, "A3: Byt till samma spelare/testdimension."); return 0;
        }
        // Remove ONLY fixtures this probe recorded in this process. Never reset arbitrary player buildings.
        if (run != null) {
            for (BlockPos b : run.ownedBlocks) {
                if (level.hasChunkAt(b)) level.setBlockAndUpdate(b, Blocks.AIR.defaultBlockState());
            }
            if (run.npc != null && level.getEntity(run.npc) instanceof Villager v
                    && v.getTags().contains(ID_PREFIX + run.id)) v.discard();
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
        say(p, "A3: Placera ett VANLIGT DIRT-block ovanpå guldblocket. Kör sedan /a3 cell_check och /a3 report.");
        return 1;
    }
    private int cellCheck(ServerPlayer p) {
        if (run == null || !"cell_external".equals(run.kind) || run.completed) return 0;
        run.externalSeen = run.level.getBlockState(run.cell).is(Blocks.DIRT);
        if (run.externalSeen && !run.ownedBlocks.contains(run.cell)) run.ownedBlocks.add(run.cell); // test-owned cell, reset next prepare
        run.firstAccepted = gateway(run, 0, "SHELL", Blocks.STONE.defaultBlockState());
        log(run, "external_check", "dirt_seen", Boolean.toString(run.externalSeen));
        say(p, "A3 cell_check klar. Kör /a3 report."); return 1;
    }

    private int maze(ServerPlayer p, boolean detour) {
        if (!valid(p)) return 0;
        Run r = run;
        // Simple 2-high barrier. The detour variant adds a second wall so a longer route is required.
        List<BlockPos> walls = new ArrayList<>();
        for (int z = 2; z <= 8; z++) for (int y = 0; y <= 1; y++) walls.add(r.origin.offset(6, y, z));
        if (detour) for (int x = 6; x <= 9; x++) for (int y = 0; y <= 1; y++) walls.add(r.origin.offset(x, y, 9));
        BlockPos start = r.origin.offset(2, 0, 5), goal = r.origin.offset(11, 0, 5);
        for (BlockPos b : walls) {
            if (!r.level.hasChunkAt(b) || !r.level.getBlockState(b).isAir()) {
                log(r, "maze_refused", "reason", "occupied_or_unloaded", "pos", b.toShortString());
                say(p, "A3: Maze-området är inte tomt. Flytta till en större tom gräsyta."); return 0;
            }
        }
        if (!r.level.getBlockState(start).isAir() || !r.level.getBlockState(goal).isAir()
                || !r.level.getBlockState(start.below()).isSolid()
                || !r.level.getBlockState(goal.below()).isSolid()) {
            log(r, "maze_refused", "reason", "start_goal_not_walkable");
            say(p, "A3: Start eller mål saknar platt mark/luft. Använd superflat."); return 0;
        }
        r.kind = detour ? "maze_detour" : "maze";
        for (BlockPos b : walls) {
            r.level.setBlockAndUpdate(b, Blocks.STONE_BRICKS.defaultBlockState());
            r.ownedBlocks.add(b);
        }
        Villager v = new Villager(EntityTypes.VILLAGER, r.level);
        v.setPos(start.getX()+0.5, start.getY(), start.getZ()+0.5);
        v.setCustomName(Component.literal("A3 path probe"));
        v.setPersistenceRequired();
        v.addTag(ID_PREFIX + r.id);
        if (!r.level.addFreshEntity(v)) {
            log(r, "npc_spawn_fail", "reason", "addFreshEntity_false");
            say(p, "A3: NPC kunde inte skapas. INCONCLUSIVE."); return 0;
        }
        r.npc = v.getUUID();
        r.goal = goal;
        r.lastX = v.getX(); r.lastY = v.getY(); r.lastZ = v.getZ();
        r.startedTicks = r.level.getGameTime();
        r.navRequested = v.getNavigation().moveTo(goal.getX()+0.5, goal.getY(), goal.getZ()+0.5, 0.8D);
        log(r, "npc_spawn", "npc_uuid", v.getUUID().toString(), "pos", pos(v),
                "goal", goal.toShortString(), "navigation_accepted", Boolean.toString(r.navRequested),
                "wall_blocks", Integer.toString(walls.size()));
        say(p, "A3 maze: Vänta cirka 30 SEKUNDER utan att knuffa NPC:n. Kör sedan /a3 report. Väggarna lämnas för inspektion.");
        return 1;
    }

    @SubscribeEvent
    public void onTick(ServerTickEvent.Post event) {
        Run r = run;
        if (r == null || r.completed || r.kind == null || !r.kind.startsWith("maze") || r.npc == null) return;
        r.ticks++;
        if (r.ticks % 20 != 0 || r.ticks > 1200) return; // one sample each ~1s, up to 60s
        Entity e = r.level.getEntity(r.npc);
        if (!(e instanceof Villager v)) {
            log(r, "npc_sample", "tick", Long.toString(r.ticks), "state", "entity_unavailable");
            return;
        }
        double step = Math.sqrt(Math.pow(v.getX()-r.lastX, 2)+Math.pow(v.getY()-r.lastY,2)+Math.pow(v.getZ()-r.lastZ,2));
        r.maxStep = Math.max(r.maxStep, step);
        r.lastX=v.getX(); r.lastY=v.getY(); r.lastZ=v.getZ(); r.samples++;
        double distance = Math.hypot(v.getX()-(r.goal.getX()+0.5),v.getZ()-(r.goal.getZ()+0.5));
        r.lastDistance = distance;
        log(r, "npc_sample", "tick", Long.toString(r.ticks), "pos", pos(v),
                "goal_distance", format(distance), "sample_delta", format(step),
                "nav_done", Boolean.toString(v.getNavigation().isDone()));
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
                v -> v.getTags().stream().anyMatch(t -> t.startsWith(ID_PREFIX)));
        if (matched.size() != 1) {
            String id = "unmatched-" + UUID.randomUUID();
            Run fail = new Run(id,p.getUUID(),level,p.blockPosition(),p.blockPosition(),p.blockPosition());
            log(fail,"result","status","INCONCLUSIVE","test","npc_reload","found",Integer.toString(matched.size()));
            say(p,"A3 NPC reload INCONCLUSIVE: Hittade " + matched.size() + " test-NPC inom 24 block.");
            return 0;
        }
        Villager v = matched.getFirst();
        String id = v.getTags().stream().filter(t -> t.startsWith(ID_PREFIX))
                .map(t -> t.substring(ID_PREFIX.length())).findFirst().orElse("unknown");
        String expected = v.getTags().stream().filter(t -> t.startsWith(UUID_PREFIX))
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
            case "maze", "maze_detour" -> {
                Entity e=r.npc==null?null:r.level.getEntity(r.npc);
                double dist=e==null?999.0:Math.hypot(e.getX()-(r.goal.getX()+0.5),e.getZ()-(r.goal.getZ()+0.5));
                status=r.ticks<300||e==null ? "INCONCLUSIVE"
                        : r.navRequested && dist<=2.25 && r.maxStep<=4.0 ? "MAZE_PASS" : "MAZE_FAIL";
                log(r,"maze_metrics","ticks",Long.toString(r.ticks),"samples",Integer.toString(r.samples),
                        "final_distance",format(dist),"max_step",format(r.maxStep),"npc_uuid",r.npc==null?"missing":r.npc.toString());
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
    private static AABB around(BlockPos o,int r){return new AABB(o.getX()-r,o.getY()-8,o.getZ()-r,o.getX()+r,o.getY()+8,o.getZ()+r);}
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
            Path dir=Path.of("sbt-a3-evidence");Files.createDirectories(dir);
            Files.writeString(dir.resolve("events-"+r.id+".jsonl"),json.toString(),StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,StandardOpenOption.APPEND);
        }catch(IOException ex){r.evidenceFailed=true;LOGGER.error("A3 EVIDENCE WRITE FAILED; tests cannot be PASS without file",ex);}
    }
    private static final class Run{
        final String id,dimension;
        final UUID player;
        final ServerLevel level;
        final BlockPos origin,marker,cell;
        final List<BlockPos> ownedBlocks=new ArrayList<>();
        String kind,lastRefusal="";
        long revision,startedTicks,ticks;
        BlockState snapshot=Blocks.AIR.defaultBlockState();
        boolean completed,firstAccepted,secondAccepted,externalSeen,navRequested,evidenceFailed;
        int refusals,samples;
        UUID npc;
        BlockPos goal;
        double lastX,lastY,lastZ,lastDistance,maxStep;
        Run(String id,UUID player,ServerLevel level,BlockPos origin,BlockPos marker,BlockPos cell){
            this.id=id;this.player=player;this.level=level;this.origin=origin;
            this.marker=marker;this.cell=cell;this.dimension=level.dimension().toString();
        }
    }
}
