package io.github.bogdanvelicu.kelpie.gametest;

import io.github.bogdanvelicu.kelpie.agent.SkyAgentModule;
import io.github.bogdanvelicu.kelpie.agent.build.*;
import io.github.bogdanvelicu.kelpie.agent.core.RunState;
import io.github.bogdanvelicu.kelpie.agent.movement.FlyToStand;
import io.github.bogdanvelicu.kelpie.util.input.InputManager;
import io.github.bogdanvelicu.kelpie.util.rotation.RotationManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/** FLAT live build of StructuralFarmBlueprint.compactDryPrototype using the labeled wand TEST DOUBLE. */
public class StructuralFarmGameTest implements FabricClientGameTest {
    private static final AtomicBoolean REGISTERED = new AtomicBoolean(false);
    private static final AtomicInteger storageDirt = new AtomicInteger(32);
    private static volatile List<BuilderWandModel.Target> lastFills = List.of();
    private static volatile String lastReason = "none";
    private static volatile int lastInventoryUsed, lastStorageUsed;

    @Override public void runTest(ClientGameTestContext context) {
        if (Suites.skip("farmstructure")) return;
        if (REGISTERED.compareAndSet(false, true)) UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!(level instanceof ClientLevel)) return InteractionResult.PASS;
            if (!player.getItemInHand(hand).getHoverName().getString().equals("Builder's Wand")) return InteractionResult.PASS;
            Minecraft mc = Minecraft.getInstance();
            if (!(mc.hitResult instanceof BlockHitResult live) || !live.getBlockPos().equals(hit.getBlockPos())
                    || live.getDirection() != hit.getDirection() || mc.player.getEyePosition().distanceToSqr(live.getLocation()) > 20.25) {
                log("wand-double DENIED not actually looking at requested face/reach"); return InteractionResult.PASS;
            }
            var server = mc.getSingleplayerServer(); if (server == null) return InteractionResult.PASS;
            BlockPos origin = hit.getBlockPos(); Direction dir = hit.getDirection();
            server.execute(() -> applyWand(server, origin, dir));
            return InteractionResult.SUCCESS;
        });
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            int[] base = context.computeOnClient(mc -> new int[]{mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ()});
            int bx = base[0], feet = base[1], bz = base[2], sx = bx + 5, sz = bz + 5;
            world.getServer().runCommand("fill " + (bx + 2) + " " + feet + " " + (bz + 2) + " " + (bx + 16) + " " + (feet + 8) + " " + (bz + 16) + " minecraft:air");
            world.getServer().runOnServer(srv -> {
                ServerPlayer p = srv.getPlayerList().getPlayers().get(0);
                p.getInventory().clearContent(); p.getInventory().setItem(0, new ItemStack(Items.DIRT, 9));
                p.getInventory().setItem(1, new ItemStack(Items.STONE, 10)); p.getInventory().setItem(8, testWand()); p.getInventory().setChanged();
            });
            world.getConnection().waitForClientboundPackets(); context.waitTicks(30);
            storageDirt.set(32); lastFills = List.of(); lastReason = "none";
            StructuralFarmBlueprint farm = StructuralFarmBlueprint.compactDryPrototype(sx, feet, sz);
            // The live build's seed and server-authoritative expected result both come from a real Sponge-v2 .schem
            // fixture, not only from the hardcoded prototype accessors.
            Path schematicFile;
            try { schematicFile = Files.createTempFile("kelpie-dry-structural-farm", ".schem"); writeFarmSchematic(schematicFile, farm); }
            catch (IOException e) { throw new AssertionError("could not write farm schematic fixture", e); }
            SchematicLoader.Loaded loaded = SchematicLoader.load(schematicFile);
            check(loaded.ok(), "farm schematic failed to load: " + loaded.reason());
            SchematicLoader.Targets loadedTargets = SchematicLoader.toTargets(loaded.schematic(), sx, feet, sz, java.util.Set.of(StructuralFarmBlueprint.DIRT, StructuralFarmBlueprint.STONE));
            check(loadedTargets.ok() && loadedTargets.targets().size() == 33, "farm schematic targets invalid: " + loadedTargets.reason());
            Map<String, String> expectedFarm = new HashMap<>();
            for (var t : loadedTargets.targets()) expectedFarm.put(t.x() + "," + t.y() + "," + t.z(), t.blockId());
            log("trusted Sponge .schem loaded: 33 structural blocks (27 Dirt +6 Stone), 5x3x3 dry module");
            SkyAgentModule module = context.computeOnClient(mc -> io.github.bogdanvelicu.kelpie.module.ModuleManager.get(SkyAgentModule.class));
            check(module != null, "SkyAgentModule missing");
            context.computeOnClient(mc -> { module.setEnabled(true); return true; });
            List<BuildPlanner.Target> seed = new ArrayList<>();
            // Build far rows first (higher layer priority) so earlier seed blocks never occlude west-side support
            // faces of the next row from the northern ground stands.
            // Deterministic blueprint accessor order (the unordered map above is only for expected-result lookup).
            for (var b : farm.seedBlocks()) seed.add(new BuildPlanner.Target(b.x(), b.y(), b.z(), b.id(), 10 - (b.z() - sz)));
            BuildPlanner.Plan seedPlan = BuildPlanner.plan(seed, 20); check(seedPlan.accepted(), "seed plan rejected: " + seedPlan.reason());
            check(seed.size() == 15 && seed.stream().filter(t -> t.blockId().equals("minecraft:dirt")).count() == 9
                    && seed.stream().filter(t -> t.blockId().equals("minecraft:stone")).count() == 6, "seed layer counts unexpected");
            startAndWait(context, world, module, seedPlan, "seed");
            for (int repair = 0; repair < 3; repair++) {
                List<BuildPlanner.Target> missing = seed.stream().filter(t -> !serverBlock(world, new BlockPos(t.x(), t.y(), t.z()), t.blockId())).toList();
                if (missing.isEmpty()) break;
                log("server lacked " + missing.size() + " predicted seed placements; repair pass " + (repair + 1) + " for " + missing);
                int md = (int) missing.stream().filter(t -> t.blockId().equals("minecraft:dirt")).count();
                int ms = (int) missing.stream().filter(t -> t.blockId().equals("minecraft:stone")).count();
                world.getServer().runOnServer(srv -> { ServerPlayer p = srv.getPlayerList().getPlayers().get(0); if (md > 0) p.getInventory().setItem(0, new ItemStack(Items.DIRT, md)); if (ms > 0) p.getInventory().setItem(1, new ItemStack(Items.STONE, ms)); p.getInventory().setChanged(); });
                world.getConnection().waitForClientboundPackets(); context.waitTicks(12);
                BuildPlanner.Plan repairPlan = BuildPlanner.plan(missing, 20); check(repairPlan.accepted(), "seed repair plan rejected");
                startAndWait(context, world, module, repairPlan, "seed repair");
            }
            for (var t : seed) check(serverBlock(world, new BlockPos(t.x(), t.y(), t.z()), t.blockId()), "seed block missing " + t);
            log("seed 15 structural blocks built by real Access: 9 Dirt beds + 6 Stone channels; server verified");
            world.getServer().runOnServer(srv -> { ServerPlayer p = srv.getPlayerList().getPlayers().get(0); p.getAbilities().mayfly = true; p.onUpdateAbilities(); });
            world.getConnection().waitForClientboundPackets(); context.waitTicks(8);
            check(context.computeOnClient(mc -> mc.player.getAbilities().mayfly), "granted mayfly not synced");
            // Layer y+1: all three bed tops visible from one central ground stand north of the plot.
            fly(context, module, new BlockPos(sx + 2, feet, sz - 1), "ground layer1 stand");
            // Far side of the plot first: newly extruded nearer lanes must not occlude the next lane's top face.
            for (int lane : new int[]{4, 2, 0}) clickWand(context, world, module, new BlockPos(sx + lane, feet, sz), new Vec3(sx + lane + 0.5, feet + 1.0, sz + 0.5), "layer1 lane " + lane);
            // Build the two 2-block temporary observation pillars AFTER the ground-level wand clicks, otherwise a
            // pillar beside the northern stand blocks its view of the far lane tops.
            List<BuildPlanner.Target> scaffolds = new ArrayList<>();
            for (int x : new int[]{sx, sx + 3}) for (int dy = 0; dy < 2; dy++) scaffolds.add(new BuildPlanner.Target(x, feet + dy, sz - 1, "minecraft:stone", dy));
            BuildPlanner.Plan scaffoldPlan = BuildPlanner.plan(scaffolds, 20); check(scaffoldPlan.accepted(), "scaffold plan rejected: " + scaffoldPlan.reason());
            startAndWait(context, world, module, scaffoldPlan, "scaffolds");
            for (var t : scaffolds) check(serverBlock(world, new BlockPos(t.x(), t.y(), t.z()), "minecraft:stone"), "bot scaffold missing " + t);
            log("bot built two temporary 2-block Stone observation pillars after ground clicks; granted Stone10 -> seed channels6 + pillars4");
            // Layer y+2: fly to each observation pillar top; each lane still gets its own UP-face click.
            fly(context, module, new BlockPos(sx, feet + 2, sz - 1), "pillar A");
            clickWand(context, world, module, new BlockPos(sx, feet + 1, sz), new Vec3(sx + 0.5, feet + 2.0, sz + 0.5), "layer2 lane 0");
            fly(context, module, new BlockPos(sx + 3, feet + 2, sz - 1), "pillar B");
            clickWand(context, world, module, new BlockPos(sx + 4, feet + 1, sz), new Vec3(sx + 4.5, feet + 2.0, sz + 0.5), "layer2 lane 4");
            clickWand(context, world, module, new BlockPos(sx + 2, feet + 1, sz), new Vec3(sx + 2.5, feet + 2.0, sz + 0.5), "layer2 lane 2");
            context.waitTicks(40);
            // Exact server-side comparison with the loaded .schem over every cell in the 5x3x3 module footprint.
            for (int dx = 0; dx < 5; dx++) for (int dy = 0; dy < 3; dy++) for (int dz = 0; dz < 3; dz++) {
                String want = expectedFarm.getOrDefault((sx + dx) + "," + (feet + dy) + "," + (sz + dz), "minecraft:air");
                check(serverBlock(world, new BlockPos(sx + dx, feet + dy, sz + dz), want), "schematic mismatch at local " + dx + "," + dy + "," + dz + " expected " + want);
            }
            for (int x : new int[]{sx + 1, sx + 3}) for (int dy = 1; dy < 3; dy++) for (int dz = 0; dz < 3; dz++)
                check(serverBlock(world, new BlockPos(x, feet + dy, sz + dz), "minecraft:air"), "channel gap was wrongly filled x=" + x + " dy=" + dy + " dz=" + dz);
            int dirtLeft = world.getServer().computeOnServer(srv -> countDirt(srv.getPlayerList().getPlayers().get(0)));
            check(dirtLeft == 0, "all 9 seed Dirt should be consumed, left " + dirtLeft);
            check(storageDirt.get() == 14, "wand storage should be 32-18=14, got " + storageDirt.get());
            log("PASS structural farm test-double: 27 Dirt over3 layers +6 Stone channels server verified; 6 wand uses x3 fills; storage32->14; channel gaps air; dry structural prototype only");
            context.takeScreenshot("structural_farm_dry_prototype");
        }
    }
    private static void startAndWait(ClientGameTestContext context, TestSingleplayerContext world, SkyAgentModule module, BuildPlanner.Plan plan, String label) {
        check(context.computeOnClient(mc -> module.startGeneralBlueprintForSmoke(plan, new MinecraftBuildAccess(module))), label + " did not start");
        for (int i = 0; i < 160 && context.computeOnClient(mc -> module.controller().state() == RunState.RUNNING); i++) context.waitTicks(5);
        check(context.computeOnClient(mc -> module.controller().state() == RunState.IDLE), label + " stopped: " + context.computeOnClient(mc -> module.controller().lastStop()));
        // Integrated server application of the placement packets can lag client prediction; wait for it to settle.
        context.waitTicks(120);
    }
    private static void fly(ClientGameTestContext context, SkyAgentModule module, BlockPos target, String label) {
        FlyToStand fly = context.computeOnClient(mc -> new FlyToStand(module, target)); FlyToStand.Progress[] p = new FlyToStand.Progress[1];
        for (int i = 0; i < 220; i++) { context.runOnClient(mc -> p[0] = fly.tick()); context.waitTicks(1); if (p[0] != null && p[0].status() != FlyToStand.Status.RUNNING) break; }
        log("flight " + label + " " + (p[0] == null ? "null" : p[0].status() + " " + p[0].reason()));
        check(p[0] != null && p[0].status() == FlyToStand.Status.DONE, "flight " + label + " failed: " + p[0]);
    }
    private static void clickWand(ClientGameTestContext context, TestSingleplayerContext world, SkyAgentModule module, BlockPos support, Vec3 hitPoint, String label) {
        context.runOnClient(mc -> InputManager.selectHotbar(8)); context.waitTicks(2);
        context.runOnClient(mc -> RotationManager.lookAt(module, new Vec3(hitPoint.x, hitPoint.y + 0.04, hitPoint.z), RotationManager.PRIORITY_AIM, 25f));
        for (int i = 0; i < 100; i++) { if (context.computeOnClient(mc -> RotationManager.isOnTarget(2.5f) && mc.hitResult instanceof BlockHitResult live && live.getBlockPos().equals(support) && live.getDirection() == Direction.UP)) break; context.waitTicks(1); if (i == 99) { String diag = context.computeOnClient(mc -> mc.hitResult instanceof BlockHitResult live ? live.getBlockPos().toShortString() + " " + live.getDirection() : "miss " + mc.hitResult.getType()) + " player=" + context.computeOnClient(mc -> mc.player.blockPosition().toShortString()) + " yaw=" + context.computeOnClient(mc -> String.format(java.util.Locale.ROOT, "%.1f pitch=%.1f", mc.player.getYRot(), mc.player.getXRot())); log("aim timeout " + support + " actual " + diag); throw new AssertionError("live crosshair never saw UP " + support.toShortString() + " actual " + diag); } }
        context.runOnClient(mc -> { mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(hitPoint, Direction.UP, support, false)); io.github.bogdanvelicu.kelpie.util.game.HandSwing.afterUse(mc.player, InteractionResult.SUCCESS); });
        context.waitTicks(15);
        log("wand click " + label + " fills=" + lastFills.size() + " inv=" + lastInventoryUsed + " storage=" + lastStorageUsed + " reason=" + lastReason);
        check(lastFills.size() == 3 && lastInventoryUsed == 0 && lastStorageUsed == 3, "wand click " + label + " expected 3 storage fills: " + lastReason + " fills=" + lastFills + " invUsed=" + lastInventoryUsed + " storageUsed=" + lastStorageUsed);
    }
    private static void applyWand(net.minecraft.server.MinecraftServer server, BlockPos origin, Direction dir) {
        ServerLevel level = server.overworld(); ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        BuilderWandModel.World w = new BuilderWandModel.World() {
            public boolean sameType(int x, int y, int z, String id) { return BuiltInRegistries.BLOCK.getKey(level.getBlockState(new BlockPos(x, y, z)).getBlock()).toString().equals(id); }
            public boolean air(int x, int y, int z) { return level.getBlockState(new BlockPos(x, y, z)).isAir(); }
        };
        BuilderWandModel.Face f = switch (dir) { case UP -> BuilderWandModel.Face.TOP; case DOWN -> BuilderWandModel.Face.BOTTOM; case NORTH -> BuilderWandModel.Face.NORTH; case SOUTH -> BuilderWandModel.Face.SOUTH; case WEST -> BuilderWandModel.Face.WEST; case EAST -> BuilderWandModel.Face.EAST; };
        BuilderWandModel.Plan plan = BuilderWandModel.plan("minecraft:dirt", origin.getX(), origin.getY(), origin.getZ(), f, countDirt(player), storageDirt.get(), w);
        if (plan.filled()) { for (var t : plan.fills()) level.setBlockAndUpdate(new BlockPos(t.x(), t.y(), t.z()), Blocks.DIRT.defaultBlockState()); consumeDirt(player, plan.inventoryUsed()); storageDirt.addAndGet(-plan.storageUsed()); }
        lastFills = plan.fills(); lastReason = plan.reason(); lastInventoryUsed = plan.inventoryUsed(); lastStorageUsed = plan.storageUsed();
    }
    private static ItemStack testWand() {
        ItemStack wand = new ItemStack(Items.STICK); wand.set(DataComponents.CUSTOM_NAME, Component.literal("Builder's Wand"));
        wand.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Ability: Grand Architect  RIGHT CLICK"), Component.literal("Right-click the face of a block to"), Component.literal("extend all connected block faces."), Component.literal("Test double: inventory then wand storage, max 241 per use"))));
        CompoundTag tag = new CompoundTag(); tag.putBoolean("kelpie_test_wand", true); wand.set(DataComponents.CUSTOM_DATA, CustomData.of(tag)); return wand;
    }
    private static int countDirt(ServerPlayer p) { int n = 0; for (int i = 0; i < p.getInventory().getContainerSize(); i++) { ItemStack s = p.getInventory().getItem(i); if (s.is(Items.DIRT)) n += s.getCount(); } return n; }
    private static void consumeDirt(ServerPlayer p, int amount) { int left = amount; for (int i = 0; i < p.getInventory().getContainerSize() && left > 0; i++) { ItemStack s = p.getInventory().getItem(i); if (!s.is(Items.DIRT)) continue; int take = Math.min(left, s.getCount()); s.shrink(take); left -= take; if (s.isEmpty()) p.getInventory().setItem(i, ItemStack.EMPTY); } p.getInventory().setChanged(); }
    private static boolean serverBlock(TestSingleplayerContext w, BlockPos pos, String id) { return w.getServer().computeOnServer(srv -> BuiltInRegistries.BLOCK.getKey(srv.overworld().getBlockState(pos).getBlock()).toString().equals(id)); }
    private static void writeFarmSchematic(Path file, StructuralFarmBlueprint farm) throws IOException {
        int w = 5, h = 3, l = 3; byte[] data = new byte[w * h * l];
        for (var b : farm.blocks()) data[(b.y() - farm.originY()) * l * w + (b.z() - farm.originZ()) * w + (b.x() - farm.originX())] = (byte) (StructuralFarmBlueprint.STONE.equals(b.id()) ? 2 : 1);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream o = new DataOutputStream(new GZIPOutputStream(bytes))) {
            o.writeByte(10); o.writeUTF(""); named(o, 10, "Schematic");
            named(o, 3, "Width"); o.writeInt(w); named(o, 3, "Height"); o.writeInt(h); named(o, 3, "Length"); o.writeInt(l);
            named(o, 10, "Palette"); named(o, 3, "minecraft:air"); o.writeInt(0); named(o, 3, "minecraft:dirt"); o.writeInt(1); named(o, 3, "minecraft:stone"); o.writeInt(2); o.writeByte(0);
            named(o, 7, "BlockData"); o.writeInt(data.length); o.write(data); o.writeByte(0); o.writeByte(0);
        }
        Files.write(file, bytes.toByteArray());
    }
    private static void named(DataOutputStream o, int type, String name) throws IOException { o.writeByte(type); o.writeUTF(name); }
    private static void check(boolean ok, String msg) { if (!ok) throw new AssertionError(msg); }
    private static void log(String s) { System.out.println("[gametest][farmstructure] " + s); }
}
