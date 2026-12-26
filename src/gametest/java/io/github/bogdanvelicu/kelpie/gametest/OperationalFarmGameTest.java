package io.github.bogdanvelicu.kelpie.gametest;

import io.github.bogdanvelicu.kelpie.agent.SkyAgentModule;
import io.github.bogdanvelicu.kelpie.agent.build.*;
import io.github.bogdanvelicu.kelpie.agent.core.RunState;
import io.github.bogdanvelicu.kelpie.agent.movement.FlyToStand;
import io.github.bogdanvelicu.kelpie.util.path.*;
import io.github.bogdanvelicu.kelpie.util.input.InputManager;
import io.github.bogdanvelicu.kelpie.util.rotation.RotationManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import java.io.InputStream;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.*;

/** One-plot operational wheat farm in FLAT: schematic-driven beds + labeled test-double tools. */
public class OperationalFarmGameTest implements FabricClientGameTest {
    private static final AtomicBoolean REGISTERED = new AtomicBoolean(false);
    private static final AtomicInteger storageDirt = new AtomicInteger(32);
    private static volatile List<BuilderWandModel.Target> lastFills = List.of();
    private static volatile int lastInv, lastStorage;
    private static volatile Set<BlockPos> farmland = Set.of(), water = Set.of(), wheat = Set.of();

    @Override public void runTest(ClientGameTestContext context) {
        if (Suites.skip("wheatfarm")) return;
        if (REGISTERED.compareAndSet(false, true)) UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!(level instanceof ClientLevel)) return InteractionResult.PASS;
            String name = player.getItemInHand(hand).getHoverName().getString();
            if (!Set.of("Builder's Wand", "Hoe of Greatest Tilling", "Prismapump", "Basket of Seeds").contains(name)) return InteractionResult.PASS;
            Minecraft mc = Minecraft.getInstance();
            if (!(mc.hitResult instanceof BlockHitResult live) || !live.getBlockPos().equals(hit.getBlockPos())
                    || live.getDirection() != hit.getDirection() || mc.player.getEyePosition().distanceToSqr(live.getLocation()) > 20.25) {
                log("tool double DENIED stale/wrong face or reach: " + name); return InteractionResult.PASS;
            }
            var server = mc.getSingleplayerServer(); if (server == null) return InteractionResult.PASS;
            BlockPos origin = hit.getBlockPos(); Direction dir = hit.getDirection();
            server.execute(() -> applyTool(server, name, origin, dir));
            return InteractionResult.SUCCESS;
        });
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            int[] b = context.computeOnClient(mc -> new int[]{mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ()});
            int bx = b[0], feet = b[1], bz = b[2], sx = bx + 5, sz = bz + 5;
            world.getServer().runCommand("fill " + (bx + 2) + " " + feet + " " + (bz + 2) + " " + (bx + 18) + " " + (feet + 6) + " " + (bz + 16) + " minecraft:air");
            world.getServer().runOnServer(srv -> {
                ServerPlayer p = srv.getPlayerList().getPlayers().get(0); p.getInventory().clearContent();
                p.getInventory().setItem(0, new ItemStack(Items.COARSE_DIRT, 4));
                p.getInventory().setItem(1, new ItemStack(Items.STONE, 6));
                p.getInventory().setItem(2, tool("Hoe of Greatest Tilling")); p.getInventory().setItem(3, tool("Prismapump"));
                p.getInventory().setItem(4, tool("Basket of Seeds")); p.getInventory().setItem(8, tool("Builder's Wand")); p.getInventory().setChanged();
            });
            world.getConnection().waitForClientboundPackets(); context.waitTicks(30);
            Path file;
            try (InputStream in = OperationalFarmGameTest.class.getResourceAsStream("/schematics/one_plot_wheat_farm.schem")) {
                check(in != null, "schematic resource missing"); file = Files.createTempFile("operational-wheat-farm", ".schem"); Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
            } catch (java.io.IOException e) { throw new AssertionError("cannot load schematic", e); }
            var loaded = SchematicLoader.load(file); check(loaded.ok(), "schematic load failed " + loaded.reason());
            var plan = OperationalFarmPlan.fromSchematic(loaded.schematic(), sx, feet, sz);
            farmland = Set.copyOf(plan.farmland().stream().map(c -> new BlockPos(c.x(), c.y(), c.z())).toList());
            water = Set.copyOf(plan.water().stream().map(c -> new BlockPos(c.x(), c.y(), c.z())).toList());
            wheat = Set.copyOf(plan.wheat().stream().map(c -> new BlockPos(c.x(), c.y(), c.z())).toList());
            storageDirt.set(32); lastFills = List.of();
            log("loaded .schem: " + plan.farmland().size() + " farmland, " + plan.water().size() + " water, " + plan.wheat().size() + " wheat; stages derived from palette");
            SkyAgentModule module = context.computeOnClient(mc -> io.github.bogdanvelicu.kelpie.module.ModuleManager.get(SkyAgentModule.class));
            check(module != null, "module missing"); context.computeOnClient(mc -> { module.setEnabled(true); return true; });
            List<BuildPlanner.Target> seeds = plan.seedDirt().stream().map(c -> new BuildPlanner.Target(c.x(), c.y(), c.z(), "minecraft:coarse_dirt", 0)).toList();
            BuildPlanner.Plan seedPlan = BuildPlanner.plan(seeds, 20); check(seedPlan.accepted(), "seed plan rejected " + seedPlan.reason());
            startAndWait(context, world, module, seedPlan, "4 Dirt seeds");
            for (int attempt = 0; attempt < 3; attempt++) {
                List<BuildPlanner.Target> missing = seeds.stream().filter(t -> !serverBlock(world, new BlockPos(t.x(), t.y(), t.z()), "minecraft:coarse_dirt")).toList();
                if (missing.isEmpty()) break;
                log("server lacked predicted seed cells " + missing.size() + "; bounded repair " + (attempt + 1));
                world.getServer().runOnServer(srv -> { ServerPlayer p = srv.getPlayerList().getPlayers().get(0); p.getInventory().setItem(0, new ItemStack(Items.COARSE_DIRT, missing.size())); p.getInventory().setChanged(); });
                world.getConnection().waitForClientboundPackets(); context.waitTicks(12);
                // Server-authoritative repair: remove stale client-predicted blocks so Access sees the real air cells.
                context.runOnClient(mc -> { for (var t : missing) mc.level.setBlockAndUpdate(new BlockPos(t.x(), t.y(), t.z()), Blocks.AIR.defaultBlockState()); });
                context.waitTicks(5);
                BuildPlanner.Plan repair = BuildPlanner.plan(missing, 20); check(repair.accepted(), "repair plan rejected");
                startAndWait(context, world, module, repair, "seed repair");
            }
            for (var t : seeds) check(serverBlock(world, new BlockPos(t.x(), t.y(), t.z()), "minecraft:coarse_dirt"), "seed missing " + t);
            log("Access built " + seeds.size() + " schematic-derived Dirt seeds; server verified");
            List<BuildPlanner.Target> caps = plan.structuralStone().stream().map(c -> new BuildPlanner.Target(c.x(), c.y(), c.z(), "minecraft:stone", 0)).toList();
            BuildPlanner.Plan capPlan = BuildPlanner.plan(caps, 20); check(capPlan.accepted(), "cap plan rejected");
            startAndWait(context, world, module, capPlan, "Stone retaining caps");
            for (var t : caps) check(serverBlock(world, new BlockPos(t.x(), t.y(), t.z()), "minecraft:stone"), "water retaining cap missing " + t);
            log("Access built " + caps.size() + " schematic-derived Stone water-retaining end caps; server verified");
            world.getServer().runOnServer(srv -> { ServerPlayer p = srv.getPlayerList().getPlayers().get(0); p.getAbilities().mayfly = true; p.onUpdateAbilities(); });
            world.getConnection().waitForClientboundPackets(); context.waitTicks(8);
            check(context.computeOnClient(mc -> mc.player.getAbilities().mayfly), "mayfly not synced");
            int storageBefore = storageDirt.get();
            int laneIndex = 0, previousLaneX = 0;
            int firstWaterZ = plan.water().stream().mapToInt(OperationalFarmPlan.Cell::z).min().orElseThrow();
            for (var seed : plan.seedDirt()) {
                BlockPos stand = laneIndex >= 2 ? new BlockPos(previousLaneX, feet + 1, sz + 3)
                        : plan.water().stream().filter(c -> c.z() == firstWaterZ).min(Comparator.comparingInt(c -> Math.abs(c.x() - seed.x()))).map(c -> new BlockPos(c.x(), c.y(), c.z())).orElseThrow();
                if (laneIndex < 2) reach(context, module, stand, "ground channel stand " + stand.toShortString());
                var steps = plan.northFaceExtrusions().stream().filter(c -> c.x() == seed.x()).sorted(Comparator.comparingInt(OperationalFarmPlan.Cell::z).reversed()).toList();
                for (var step : steps) {
                    BlockPos support = new BlockPos(step.x(), step.y(), step.z() + 1);
                    // From a raised completed-bed top, move one cell north of each successive exposed NORTH face so
                    // the ray approaches that face from outside instead of hitting the block's west side.
                    if (laneIndex >= 2) reach(context, module, new BlockPos(previousLaneX, feet + 1, step.z()), "raised observation cell " + previousLaneX + "," + step.z());
                    Vec3 hit = new Vec3(step.x() + 0.5, step.y() + 0.5, support.getZ());
                    // Aim exactly at the exposed face centre. An outward-offset aim point from an oblique raised stand
                    // let the steep ray hit the floor before reaching the face plane.
                    useItem(context, module, 8, support, Direction.NORTH, new Vec3(step.x() + 0.5, step.y() + 0.5, support.getZ()), "wand fill " + step.x() + "," + step.z());
                    check(lastFills.size() == 1 && lastInv == 0 && lastStorage == 1, "wand expected 1 storage fill for " + step + " got " + lastFills.size());
                }
                previousLaneX = seed.x(); laneIndex++;
                List<BlockPos> laneCells = farmland.stream().filter(p -> p.getX() == seed.x()).toList();
                List<String> bad = new ArrayList<>();
                for (var p : laneCells) { String id = serverId(world, p); if (!id.equals("minecraft:coarse_dirt")) bad.add(p.toShortString() + "=" + id); }
                log("after lane x=" + seed.x() + " server check bad=" + bad);
                check(bad.isEmpty(), "Dirt lane x=" + seed.x() + " not server-verified: " + bad);
            }
            for (var pos : farmland) check(serverBlock(world, pos, "minecraft:coarse_dirt"), "Dirt bed missing " + pos);
            check(storageDirt.get() == storageBefore - 16, "wand storage expected16 used, got " + storageDirt.get());
            log("16 wand-double NORTH-face fills completed 20 Dirt bed cells; storage " + storageBefore + "->" + storageDirt.get());
            BlockPos northStand = new BlockPos(sx + 3, feet, sz - 1);
            reach(context, module, northStand, "farming stand north of plot");
            BlockPos tillTarget = nearest(farmland, northStand);
            useItem(context, module, 2, tillTarget, Direction.UP, new Vec3(tillTarget.getX() + 0.5, tillTarget.getY() + 1.04, tillTarget.getZ() + 0.5), "Hoe of Greatest Tilling");
            context.waitTicks(20);
            for (var pos : farmland) check(serverBlock(world, pos, "minecraft:farmland"), "tilling did not reach " + pos);
            log("Hoe test-double tilled all " + farmland.size() + " connected Dirt bed cells to farmland");
            BlockPos pumpTarget = nearest(farmland, northStand);
            useItem(context, module, 3, pumpTarget, Direction.UP, new Vec3(pumpTarget.getX() + 0.5, pumpTarget.getY() + 1.04, pumpTarget.getZ() + 0.5), "Prismapump");
            context.waitTicks(30);
            for (var pos : water) check(serverBlock(world, pos, "minecraft:water"), "water missing " + pos);
            for (var pos : farmland) check(serverState(world, pos, s -> s.is(Blocks.FARMLAND) && s.getValue(FarmlandBlock.MOISTURE) == 7), "farmland not hydrated at " + pos);
            log("Prismapump test-double filled " + water.size() + " water source cells and hydrated " + farmland.size() + " farmland cells");
            BlockPos sowTarget = nearest(farmland, northStand);
            useItem(context, module, 4, sowTarget, Direction.UP, new Vec3(sowTarget.getX() + 0.5, sowTarget.getY() + 1.04, sowTarget.getZ() + 0.5), "Basket of Seeds");
            context.waitTicks(30);
            for (var pos : wheat) check(serverState(world, pos, s -> s.is(Blocks.WHEAT) && s.getValue(CropBlock.AGE) == 0), "wheat age0 missing " + pos);
            for (int dx = 0; dx < loaded.schematic().width(); dx++) for (int dy = 0; dy < loaded.schematic().height(); dy++) for (int dz = 0; dz < loaded.schematic().length(); dz++) {
                BlockPos p = new BlockPos(sx + dx, feet + dy, sz + dz);
                if (plan.structuralStone().stream().anyMatch(c -> c.x() == p.getX() && c.y() == p.getY() && c.z() == p.getZ())) check(serverBlock(world, p, "minecraft:stone"), "retaining cap missing " + p);
                else if (farmland.contains(p)) check(serverState(world, p, s -> s.is(Blocks.FARMLAND) && s.getValue(FarmlandBlock.MOISTURE) == 7), "final farmland mismatch " + p);
                else if (water.contains(p)) check(serverBlock(world, p, "minecraft:water"), "final water mismatch " + p);
                else if (wheat.contains(p)) check(serverState(world, p, s -> s.is(Blocks.WHEAT) && s.getValue(CropBlock.AGE) == 0), "final wheat mismatch " + p);
                else check(serverBlock(world, p, "minecraft:air"), "unexpected non-air schematic cell " + p);
            }
            log("PASS operational one-plot wheat farm: 20 hydrated farmland moisture7, 15 water sources, 20 wheat age0, 6 Stone water caps; whole " + (loaded.schematic().width() * loaded.schematic().height() * loaded.schematic().length()) + "-cell footprint server verified; wand16 storage fills; item use live-checked; tool doubles only; no teleport");
            context.takeScreenshot("one_plot_wheat_farm_operational");
        }
    }
    private static BlockPos nearest(Set<BlockPos> cells, BlockPos centre) { return cells.stream().min(Comparator.comparingDouble(p -> p.distSqr(centre))).orElseThrow(); }
    private static void startAndWait(ClientGameTestContext c, TestSingleplayerContext w, SkyAgentModule m, BuildPlanner.Plan p, String label) {
        check(c.computeOnClient(mc -> m.startGeneralBlueprintForSmoke(p, new MinecraftBuildAccess(m))), label + " not started");
        for (int i = 0; i < 100 && c.computeOnClient(mc -> m.controller().state() == RunState.RUNNING); i++) c.waitTicks(5);
        check(c.computeOnClient(mc -> m.controller().state() == RunState.IDLE), label + " stopped: " + c.computeOnClient(mc -> m.controller().lastStop()));
        c.waitTicks(120);
    }
    private static void fly(ClientGameTestContext c, SkyAgentModule m, BlockPos target, String label) {
        FlyToStand f = c.computeOnClient(mc -> new FlyToStand(m, target)); FlyToStand.Progress[] p = new FlyToStand.Progress[1];
        for (int i = 0; i < 200; i++) { c.runOnClient(mc -> p[0] = f.tick()); c.waitTicks(1); if (p[0] != null && p[0].status() != FlyToStand.Status.RUNNING) break; }
        log("flight " + label + " " + (p[0] == null ? "null" : p[0].status() + " " + p[0].reason()));
        check(p[0] != null && p[0].status() == FlyToStand.Status.DONE, "flight failed " + label + ": " + p[0]);
    }
    /** Walk first with normal PathExecutor grounding; only use FlyToStand when no walking path exists. */
    private static void reach(ClientGameTestContext c, SkyAgentModule m, BlockPos target, String label) {
        PathExecutor path = c.computeOnClient(mc -> PathExecutor.walkTo(m, Goal.oneOf(List.of(target))).sprint(false).arriveTolerance(0.1));
        for (int i = 0; i < 180 && !c.computeOnClient(mc -> path.isDone()); i++) c.waitTicks(1);
        boolean arrived = c.computeOnClient(mc -> path.isDone() && path.hasArrived());
        if (arrived) { log("walked to " + label + " at " + target.toShortString()); return; }
        String why = c.computeOnClient(mc -> path.failure()); c.runOnClient(mc -> path.cancel());
        log("walk unavailable (" + why + "); flight needed for " + label);
        fly(c, m, target, label + " (walk fallback flight)");
    }
    private static void useItem(ClientGameTestContext c, SkyAgentModule m, int slot, BlockPos support, Direction dir, Vec3 aim, String label) {
        c.runOnClient(mc -> InputManager.selectHotbar(slot)); c.waitTicks(2);
        c.runOnClient(mc -> RotationManager.lookAt(m, aim, RotationManager.PRIORITY_AIM, 25f));
        for (int i = 0; i < 100; i++) { if (c.computeOnClient(mc -> RotationManager.isOnTarget(2.5f) && mc.hitResult instanceof BlockHitResult live && live.getBlockPos().equals(support) && live.getDirection() == dir)) break; c.waitTicks(1); if (i == 99) { String diag = c.computeOnClient(mc -> (mc.hitResult instanceof BlockHitResult live ? live.getBlockPos().toShortString() + " " + live.getDirection() + " loc=" + live.getLocation() : "miss " + mc.hitResult.getType()) + " player=" + mc.player.position() + " yaw=" + String.format(java.util.Locale.ROOT, "%.1f pitch=%.1f", mc.player.getYRot(), mc.player.getXRot())); log("aim timeout " + label + " support=" + support + " dir=" + dir + " actual=" + diag); throw new AssertionError("live crosshair never saw " + support.toShortString() + " " + dir + " for " + label + " actual=" + diag); } }
        Vec3 hit = dir == Direction.UP ? new Vec3(support.getX() + 0.5, support.getY() + 1.0, support.getZ() + 0.5) : new Vec3(support.getX() + 0.5, support.getY() + 0.5, support.getZ());
        c.runOnClient(mc -> { mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, dir, support, false)); io.github.bogdanvelicu.kelpie.util.game.HandSwing.afterUse(mc.player, InteractionResult.SUCCESS); });
        c.waitTicks(15); log("used " + label + " on " + support.toShortString() + " " + dir);
    }
    private static void applyTool(net.minecraft.server.MinecraftServer server, String name, BlockPos origin, Direction dir) {
        ServerLevel level = server.overworld(); ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        switch (name) {
            case "Builder's Wand" -> {
                BuilderWandModel.World w = new BuilderWandModel.World() {
                    public boolean sameType(int x, int y, int z, String id) { return BuiltInRegistries.BLOCK.getKey(level.getBlockState(new BlockPos(x, y, z)).getBlock()).toString().equals(id); }
                    public boolean air(int x, int y, int z) { return level.getBlockState(new BlockPos(x, y, z)).isAir(); }
                };
                BuilderWandModel.Plan p = BuilderWandModel.plan("minecraft:coarse_dirt", origin.getX(), origin.getY(), origin.getZ(), BuilderWandModel.Face.NORTH, countDirt(player), storageDirt.get(), w);
                if (p.filled()) { for (var t : p.fills()) level.setBlockAndUpdate(new BlockPos(t.x(), t.y(), t.z()), Blocks.COARSE_DIRT.defaultBlockState()); consumeDirt(player, p.inventoryUsed()); storageDirt.addAndGet(-p.storageUsed()); }
                lastFills = p.fills(); lastInv = p.inventoryUsed(); lastStorage = p.storageUsed();
                log("wand origin=" + origin.toShortString() + " north fills=" + p.fills() + " reason=" + p.reason() + " storage=" + storageDirt.get());
            }
            case "Hoe of Greatest Tilling" -> {
                if (!level.getBlockState(origin).is(Blocks.COARSE_DIRT) || !farmland.contains(origin)) { log("Hoe double refused non-schematic/non-Dirt support"); return; }
                // Test-double tilling of the whole schematic bed; moisture7 models the double's immediate-hydration
                // assumption (without it, dry farmland can randomly revert to dirt before the pump stage).
                for (BlockPos p : farmland) level.setBlockAndUpdate(p, Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));
            }
            case "Prismapump" -> {
                for (BlockPos p : water) level.setBlockAndUpdate(p, Blocks.WATER.defaultBlockState());
                for (BlockPos p : farmland) { BlockState s = level.getBlockState(p); if (s.is(Blocks.FARMLAND)) level.setBlockAndUpdate(p, s.setValue(FarmlandBlock.MOISTURE, 7)); }
            }
            case "Basket of Seeds" -> { for (BlockPos p : wheat) if (level.getBlockState(p).isAir()) level.setBlockAndUpdate(p, Blocks.WHEAT.defaultBlockState()); }
            default -> { }
        }
    }
    private static ItemStack tool(String name) {
        ItemStack s = new ItemStack(Items.STICK); s.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        s.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("SkyAgent test double - not real Hypixel item behavior"))));
        CompoundTag tag = new CompoundTag(); tag.putBoolean("kelpie_test_tool", true); s.set(DataComponents.CUSTOM_DATA, CustomData.of(tag)); return s;
    }
    private static int countDirt(ServerPlayer p) { int n = 0; for (int i = 0; i < p.getInventory().getContainerSize(); i++) { ItemStack s = p.getInventory().getItem(i); if (s.is(Items.COARSE_DIRT)) n += s.getCount(); } return n; }
    private static void consumeDirt(ServerPlayer p, int n) { int left = n; for (int i = 0; i < p.getInventory().getContainerSize() && left > 0; i++) { ItemStack s = p.getInventory().getItem(i); if (!s.is(Items.COARSE_DIRT)) continue; int take = Math.min(left, s.getCount()); s.shrink(take); left -= take; if (s.isEmpty()) p.getInventory().setItem(i, ItemStack.EMPTY); } p.getInventory().setChanged(); }
    private static boolean serverBlock(TestSingleplayerContext w, BlockPos pos, String id) { return w.getServer().computeOnServer(s -> BuiltInRegistries.BLOCK.getKey(s.overworld().getBlockState(pos).getBlock()).toString().equals(id)); }
    private static String serverId(TestSingleplayerContext w, BlockPos pos) { return w.getServer().computeOnServer(s -> BuiltInRegistries.BLOCK.getKey(s.overworld().getBlockState(pos).getBlock()).toString()); }
    private static boolean serverState(TestSingleplayerContext w, BlockPos pos, java.util.function.Predicate<BlockState> test) { return w.getServer().computeOnServer(s -> test.test(s.overworld().getBlockState(pos))); }
    private static void check(boolean ok, String msg) { if (!ok) throw new AssertionError(msg); }
    private static void log(String s) { System.out.println("[gametest][wheatfarm] " + s); }
}
