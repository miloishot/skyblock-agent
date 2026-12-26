package io.github.bogdanvelicu.kelpie.gametest;

import io.github.bogdanvelicu.kelpie.agent.SkyAgentModule;
import io.github.bogdanvelicu.kelpie.agent.build.BuildPlanner;
import io.github.bogdanvelicu.kelpie.agent.build.BuildDebugRenderer;
import io.github.bogdanvelicu.kelpie.agent.build.BuilderWandModel;
import io.github.bogdanvelicu.kelpie.agent.build.BuildingToolPolicy;
import io.github.bogdanvelicu.kelpie.agent.build.MinecraftBuildAccess;
import io.github.bogdanvelicu.kelpie.agent.build.SchematicLoader;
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
import net.minecraft.server.MinecraftServer;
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

import java.util.List;
import java.util.Set;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.GZIPOutputStream;

/**
 * FLAT singleplayer Builder's Wand integration test. The wand item and GRAND_ARCHITECT behavior are a clearly labeled
 * TEST DOUBLE implementing documented wiki rules (connected faces, 241 cap, inventory then virtual wand storage), not
 * Hypixel server code. The seed row itself is built by the real generalized MinecraftBuildAccess; wand extension is
 * triggered by real client useItemOn -> Fabric UseBlockCallback -> test server mutation.
 */
public class BuilderWandGameTest implements FabricClientGameTest {
    private static final AtomicBoolean REGISTERED = new AtomicBoolean(false);
    private static volatile List<BuilderWandModel.Target> lastFills = List.of();
    private static volatile String lastReason = "none";
    private static volatile int lastInventoryUsed, lastStorageUsed;
    private static final AtomicInteger storageDirt = new AtomicInteger(32);
    private static int sx, sy, z0;
    private static final String WAND_NAME = "Builder's Wand";
    // A 7-block L-shaped connected surface in the XZ plane: arms of length four sharing the corner.
    private static final int[][] L_SURFACE = {{0,0},{1,0},{2,0},{3,0},{0,1},{0,2},{0,3}};

    private static boolean registerOnce() {
        if (!REGISTERED.compareAndSet(false, true)) return true;
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!(level instanceof ClientLevel)) return InteractionResult.PASS;
            ItemStack held = player.getItemInHand(hand);
            if (!held.getHoverName().getString().equals(WAND_NAME)) return InteractionResult.PASS;
            Minecraft mc = Minecraft.getInstance();
            // The test double still enforces real client interaction visibility: the crosshair ray must currently
            // hit the same block face passed to useItemOn, within survival reach. No blind server mutation.
            if (!(mc.hitResult instanceof BlockHitResult live) || !live.getBlockPos().equals(hit.getBlockPos())
                    || live.getDirection() != hit.getDirection()) {
                log("wand-double DENIED crosshair is not on requested face " + hit.getBlockPos().toShortString() + " " + hit.getDirection()
                        + " actual=" + (mc.hitResult instanceof BlockHitResult b ? b.getBlockPos().toShortString() + " " + b.getDirection() : mc.hitResult.getType()));
                return InteractionResult.PASS;
            }
            if (mc.player.getEyePosition().distanceToSqr(live.getLocation()) > 4.5 * 4.5) {
                log("wand-double DENIED target outside survival reach");
                return InteractionResult.PASS;
            }
            MinecraftServer server = mc.getSingleplayerServer();
            if (server == null) return InteractionResult.PASS;
            BlockPos origin = hit.getBlockPos(); Direction direction = hit.getDirection();
            server.execute(() -> applyWandOnServer(server, origin, direction));
            return InteractionResult.SUCCESS;
        });
        return true;
    }

    private static ItemStack testWand() {
        ItemStack wand = new ItemStack(Items.STICK);
        wand.set(DataComponents.CUSTOM_NAME, Component.literal(WAND_NAME));
        wand.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("Ability: Grand Architect  RIGHT CLICK"),
                Component.literal("Right-click the face of a block to"),
                Component.literal("extend all connected block faces."),
                Component.literal("Test double: inventory then wand storage, max 241 per use"))));
        CompoundTag tag = new CompoundTag(); tag.putBoolean("kelpie_test_wand", true);
        wand.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return wand;
    }
    private static BuilderWandModel.Face face(Direction d) {
        return switch (d) { case EAST -> BuilderWandModel.Face.EAST; case WEST -> BuilderWandModel.Face.WEST;
            case NORTH -> BuilderWandModel.Face.NORTH; case SOUTH -> BuilderWandModel.Face.SOUTH;
            case UP -> BuilderWandModel.Face.TOP; case DOWN -> BuilderWandModel.Face.BOTTOM; };
    }
    private static void applyWandOnServer(MinecraftServer server, BlockPos origin, Direction direction) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        BuilderWandModel.World world = new BuilderWandModel.World() {
            public boolean sameType(int x, int y, int z, String id) {
                return BuiltInRegistries.BLOCK.getKey(level.getBlockState(new BlockPos(x,y,z)).getBlock()).toString().equals(id);
            }
            public boolean air(int x, int y, int z) { return level.getBlockState(new BlockPos(x,y,z)).isAir(); }
        };
        BuilderWandModel.Plan plan = BuilderWandModel.plan("minecraft:dirt", origin.getX(), origin.getY(), origin.getZ(),
                face(direction), countDirt(player), storageDirt.get(), world);
        if (plan.filled()) {
            BlockPos feetPos = player.blockPosition(), headPos = feetPos.above();
            for (BuilderWandModel.Target t : plan.fills()) {
                if ((t.x() == feetPos.getX() && t.z() == feetPos.getZ() && (t.y() == feetPos.getY() || t.y() == headPos.getY()))) {
                    log("test-double refused would_overlap_player target=" + t.x() + "," + t.y() + "," + t.z());
                    lastFills = List.of(); lastReason = "would_overlap_player"; lastInventoryUsed = 0; lastStorageUsed = 0;
                    return;
                }
            }
            for (BuilderWandModel.Target t : plan.fills()) level.setBlockAndUpdate(new BlockPos(t.x(),t.y(),t.z()), Blocks.DIRT.defaultBlockState());
            consumeDirt(player, plan.inventoryUsed());
            storageDirt.addAndGet(-plan.storageUsed());
        }
        lastFills = plan.fills(); lastReason = plan.reason(); lastInventoryUsed = plan.inventoryUsed(); lastStorageUsed = plan.storageUsed();
        log("test-double wand " + direction + " origin=" + origin.toShortString() + " fills=" + plan.fills().size()
                + " inv=" + lastInventoryUsed + " storage=" + lastStorageUsed + " reason=" + lastReason);
    }
    private static int countDirt(ServerPlayer player) {
        int n = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(Items.DIRT)) n += s.getCount();
        }
        return n;
    }
    private static void consumeDirt(ServerPlayer player, int amount) {
        int left = amount;
        for (int i = 0; i < player.getInventory().getContainerSize() && left > 0; i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (!s.is(Items.DIRT)) continue;
            int take = Math.min(left, s.getCount()); s.shrink(take); left -= take;
            if (s.isEmpty()) player.getInventory().setItem(i, ItemStack.EMPTY);
        }
        player.getInventory().setChanged();
    }
    private static String fill(int x1,int y1,int z1,int x2,int y2,int z2,String block) {
        return "fill " + x1 + " " + y1 + " " + z1 + " " + x2 + " " + y2 + " " + z2 + " " + block;
    }
    private static boolean serverBlock(TestSingleplayerContext world, BlockPos pos, String id) {
        return world.getServer().computeOnServer(srv -> BuiltInRegistries.BLOCK.getKey(srv.overworld().getBlockState(pos).getBlock()).toString().equals(id));
    }
    private static void waitLiveFace(ClientGameTestContext context, BlockPos expected, Direction direction, int maxTicks) {
        for (int i = 0; i < maxTicks; i++) {
            boolean seen = context.computeOnClient(mc -> RotationManager.isOnTarget(2.5f) && mc.hitResult instanceof BlockHitResult live
                    && live.getBlockPos().equals(expected) && live.getDirection() == direction);
            if (seen) return;
            context.waitTicks(1);
        }
        throw new AssertionError("crosshair did not actually see " + expected.toShortString() + " " + direction + " within " + maxTicks + " ticks");
    }

    @Override public void runTest(ClientGameTestContext context) {
        if (Suites.skip("builderwand")) return;
        registerOnce();
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            context.waitTicks(20);
            int[] base = context.computeOnClient(mc -> new int[]{mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ()});
            int bx = base[0], bz = base[2], feet = base[1];
            // Use the FLAT world's natural spawn ground. No /tp: the scenario must not move the player by server command.
            world.getServer().runCommand(fill(bx + 4, feet, bz + 4, bx + 10, feet + 8, bz + 10, "minecraft:air"));
            world.getServer().runOnServer(srv -> {
                ServerPlayer p = srv.getPlayerList().getPlayers().get(0);
                p.getInventory().clearContent();
                p.getInventory().setItem(0, new ItemStack(Items.DIRT, 14));
                p.getInventory().setItem(1, new ItemStack(Items.STONE, 2));
                p.getInventory().setItem(8, testWand());
                p.getInventory().setChanged();
            });
            world.getConnection().waitForClientboundPackets();
            context.waitTicks(30);
            world.getConnection().waitForChunksRender();
            storageDirt.set(32); lastFills = List.of(); lastReason = "none";
            sx = bx + 5; sy = feet; z0 = bz + 5;

            Path schematicFile;
            try {
                schematicFile = Files.createTempFile("kelpie-l-surface", ".schem");
                writeLSchematic(schematicFile);
            } catch (IOException e) { throw new AssertionError("could not write schematic fixture", e); }
            SchematicLoader.Loaded loaded = SchematicLoader.load(schematicFile);
            check(loaded.ok(), "trusted L .schem failed to load: " + loaded.reason());
            SchematicLoader.Targets schematicTargets = SchematicLoader.toTargets(loaded.schematic(), sx, sy, z0, Set.of("minecraft:dirt"));
            check(schematicTargets.ok() && schematicTargets.targets().size() == 7, "L .schem targets invalid: " + schematicTargets.reason());
            log("seed targets loaded from trusted Sponge .schem: " + schematicTargets.targets().stream().map(t -> "(" + t.x() + "," + t.y() + "," + t.z() + ")").toList());
            List<BuildPlanner.Target> targets = schematicTargets.targets();
            BuildPlanner.Plan plan = BuildPlanner.plan(targets, 20);
            check(plan.accepted(), "L seed plan rejected: " + plan.reason());
            SkyAgentModule module = context.computeOnClient(mc -> io.github.bogdanvelicu.kelpie.module.ModuleManager.get(SkyAgentModule.class));
            check(module != null, "SkyAgentModule missing");
            boolean started = context.computeOnClient(mc -> { module.setEnabled(true); return module.startGeneralBlueprintForSmoke(plan, new MinecraftBuildAccess(module)); });
            check(started, "seed build did not start");
            for (int i = 0; i < 100 && context.computeOnClient(mc -> module.controller().state() == RunState.RUNNING); i++) context.waitTicks(5);
            check(context.computeOnClient(mc -> module.controller().state() == RunState.IDLE), "seed build stopped: " + context.computeOnClient(mc -> module.controller().lastStop()));
            // Client block prediction can report placement one tick before the integrated server applies it; assertions
            // below are server-authoritative and deliberately wait for packet application.
            context.waitTicks(40);
            for (int[] d : L_SURFACE) check(serverBlock(world, new BlockPos(sx + d[0], sy, z0 + d[1]), "minecraft:dirt"), "L seed block missing at " + d[0] + "," + d[1]);
            check(serverBlock(world, new BlockPos(sx + 1, sy, z0 + 1), "minecraft:air"), "non-L corner of seed should stay air (must be a shape, not rectangle)");
            int afterSeedDirt = world.getServer().computeOnServer(srv -> countDirt(srv.getPlayerList().getPlayers().get(0)));
            check(afterSeedDirt == 7, "expected 7 Dirt after 7-block L seed from 14, got " + afterSeedDirt);
            log("seed connected L surface 7/7 built by MinecraftBuildAccess; remaining Dirt=" + afterSeedDirt);

            String title = context.computeOnClient(mc -> mc.player.getInventory().getItem(8).getHoverName().getString());
            check(title.equals(WAND_NAME), "test wand custom name lost: " + title);
            List<String> tooltip = context.computeOnClient(mc -> mc.player.getInventory().getItem(8).getTooltipLines(
                    net.minecraft.world.item.Item.TooltipContext.of(mc.level), mc.player, net.minecraft.world.item.TooltipFlag.Default.NORMAL)
                    .stream().map(Component::getString).toList());
            check(BuildingToolPolicy.identify(new BuildingToolPolicy.ObservedTool(title, tooltip)) == BuildingToolPolicy.Kind.BUILDER_WAND,
                    "test wand did not pass strict capability gate: " + tooltip);

            // Click 1 (UP face of corner): extruding the whole connected XZ L surface one layer upward,
            // not a single row/column. Inventory has exactly 7 Dirt left, so all 7 come from inventory.
            context.runOnClient(mc -> InputManager.selectHotbar(8));
            context.runOnClient(mc -> RotationManager.lookAt(module, new Vec3(sx + 0.5, sy + 1.0 + 0.04, z0 + 0.5), RotationManager.PRIORITY_AIM, 25f));
            waitLiveFace(context, new BlockPos(sx, sy, z0), Direction.UP, 80);
            context.runOnClient(mc -> { mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(new Vec3(sx + 0.5, sy + 1.0, z0 + 0.5), Direction.UP, new BlockPos(sx, sy, z0), false));
                    io.github.bogdanvelicu.kelpie.util.game.HandSwing.afterUse(mc.player, net.minecraft.world.InteractionResult.SUCCESS);
                    });
            context.waitTicks(12);
            for (int[] d : L_SURFACE) check(serverBlock(world, new BlockPos(sx + d[0], sy + 1, z0 + d[1]), "minecraft:dirt"), "first extruded L layer missing at " + d[0] + "," + d[1]);
            check(serverBlock(world, new BlockPos(sx + 1, sy + 1, z0 + 1), "minecraft:air"), "extruded layer filled the L's missing corner: not matching surface shape");
            check(lastFills.size() == 7 && lastInventoryUsed == 7 && lastStorageUsed == 0, "wand click1 expected 7 inventory fills: " + lastReason + " fills=" + lastFills.size());
            int afterWand1 = world.getServer().computeOnServer(srv -> countDirt(srv.getPlayerList().getPlayers().get(0)));
            check(afterWand1 == 0, "inventory Dirt should be 0 after inventory-funded L extrusion, got " + afterWand1);
            check(storageDirt.get() == 32, "wand storage should still be 32 after inventory-funded click, got " + storageDirt.get());
            log("wand click1 extruded matching L layer y+1 (7 blocks) from inventory; missing L corner remains air; inventory=0 storage=32");

            // Third story without flight/elevation must be REFUSED: from the ground the eye is below the y+1 layer
            // top, so the crosshair hits its north side rather than the UP face. Try to interact with the UP face while
            // the live hit result disagrees; the test double must not mutate the world.
            int fillsAfterFirstLayer = lastFills.size();
            context.runOnClient(mc -> RotationManager.lookAt(module, new Vec3(sx + 0.5, sy + 2.0 + 0.04, z0 + 0.5), RotationManager.PRIORITY_AIM, 25f));
            context.waitTicks(30);
            String deniedView = context.computeOnClient(mc -> mc.hitResult instanceof BlockHitResult live
                    ? live.getBlockPos().toShortString() + " " + live.getDirection() : mc.hitResult.getType().name());
            log("third-story visibility probe from ground (no tp/fly): crosshair actually hits " + deniedView);
            context.runOnClient(mc -> { mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(new Vec3(sx + 0.5, sy + 2.0, z0 + 0.5), Direction.UP, new BlockPos(sx, sy + 1, z0), false));
                    io.github.bogdanvelicu.kelpie.util.game.HandSwing.afterUse(mc.player, net.minecraft.world.InteractionResult.SUCCESS);
                    });
            context.waitTicks(12);
            for (int[] d : L_SURFACE) check(serverBlock(world, new BlockPos(sx + d[0], sy + 2, z0 + d[1]), "minecraft:air"), "third story appeared without seeing its support top: " + d[0] + "," + d[1]);
            check(lastFills.size() == fillsAfterFirstLayer && lastInventoryUsed == 7, "blind third-story attempt changed test-double result");
            check(storageDirt.get() == 32, "wand storage should stay 32 after refused blind attempt, got " + storageDirt.get());
            log("third story DENIED: crosshair saw " + deniedView + ", not the requested UP face; no blocks/blocks-in-storage consumed; no teleport used");

            // Bot-built temporary scaffold: two Stone blocks placed by the real Access/Executor, beside the L and
            // outside its footprint. Stone is not the wand's Dirt type, so it cannot join the connected Dirt surface.
            List<BuildPlanner.Target> scaffoldTargets = List.of(
                    new BuildPlanner.Target(sx - 1, sy, z0, "minecraft:stone", 0),
                    new BuildPlanner.Target(sx - 1, sy + 1, z0, "minecraft:stone", 1));
            BuildPlanner.Plan scaffoldPlan = BuildPlanner.plan(scaffoldTargets, 4);
            check(context.computeOnClient(mc -> module.startGeneralBlueprintForSmoke(scaffoldPlan, new MinecraftBuildAccess(module))), "bot scaffold build did not start");
            for (int i = 0; i < 100 && context.computeOnClient(mc -> module.controller().state() == RunState.RUNNING); i++) context.waitTicks(5);
            check(context.computeOnClient(mc -> module.controller().state() == RunState.IDLE), "bot scaffold build stopped: " + context.computeOnClient(mc -> module.controller().lastStop()));
            context.waitTicks(40);
            check(serverBlock(world, new BlockPos(sx - 1, sy, z0), "minecraft:stone")
                    && serverBlock(world, new BlockPos(sx - 1, sy + 1, z0), "minecraft:stone"), "bot-built Stone scaffold missing");
            int stoneLeft = world.getServer().computeOnServer(srv -> {
                int n = 0; for (int i = 0; i < srv.getPlayerList().getPlayers().get(0).getInventory().getContainerSize(); i++) {
                    ItemStack s = srv.getPlayerList().getPlayers().get(0).getInventory().getItem(i); if (s.is(Items.STONE)) n += s.getCount();
                } return n;
            });
            check(stoneLeft == 0, "bot scaffold should consume both Stone fixtures, left=" + stoneLeft);
            log("bot built own temporary 2-block Stone scaffold beside L via MinecraftBuildAccess; Stone2->0; no server setBlock for scaffold");

            // Grant vanilla mayfly only as a labeled FLAT test stand-in for SkyBlock soup/cookie flight. The controller
            // itself never edits abilities or positions; it must take off/land with normal movement inputs.
            world.getServer().runOnServer(srv -> {
                ServerPlayer p = srv.getPlayerList().getPlayers().get(0);
                p.getAbilities().mayfly = true;
                p.onUpdateAbilities();
            });
            world.getConnection().waitForClientboundPackets();
            context.waitTicks(8);
            check(context.computeOnClient(mc -> mc.player.getAbilities().mayfly), "server-granted mayfly did not sync to client");
            Vec3 beforeFlight = context.computeOnClient(mc -> mc.player.position());
            BlockPos flightStand = new BlockPos(sx - 1, sy + 2, z0); // top of bot-built two-block scaffold beside the L
            FlyToStand fly = context.computeOnClient(mc -> new FlyToStand(module, flightStand));
            FlyToStand.Progress[] fp = new FlyToStand.Progress[1];
            List<double[]> flightCamera = new ArrayList<>();
            boolean flightBoxShot = false;
            for (int i = 0; i < 180; i++) {
                context.runOnClient(mc -> fp[0] = fly.tick());
                context.waitTicks(1);
                if (fp[0] != null && fp[0].phase() == FlyToStand.Phase.HORIZONTAL) {
                    double[] cam = context.computeOnClient(mc -> RotationManager.isOnTarget(2.5f) ? new double[]{mc.player.getYRot(), mc.player.getXRot()} : null);
                    if (cam != null) flightCamera.add(cam);
                    if (!flightBoxShot && fp[0].status() == FlyToStand.Status.RUNNING) {
                        flightBoxShot = true;
                        check(context.computeOnClient(mc -> BuildDebugRenderer.flightTarget() != null && BuildDebugRenderer.flightTarget().x() == flightStand.getX()
                                && BuildDebugRenderer.flightTarget().y() == flightStand.getY() && BuildDebugRenderer.flightTarget().z() == flightStand.getZ()),
                                "flight target debug box not published");
                        context.takeScreenshot("builderwand_flight_target_box");
                    }
                }
                if (fp[0] != null && fp[0].status() != FlyToStand.Status.RUNNING) break;
            }
            double yawMin = 999, yawMax = -999, pitchMin = 999, pitchMax = -999;
            for (double[] cam : flightCamera) { yawMin = Math.min(yawMin, cam[0]); yawMax = Math.max(yawMax, cam[0]); pitchMin = Math.min(pitchMin, cam[1]); pitchMax = Math.max(pitchMax, cam[1]); }
            log("flight camera once-aligned horizontal samples=" + flightCamera.size() + " yawRange=" + (flightCamera.isEmpty() ? "n/a" : String.format(java.util.Locale.ROOT, "%.3f", yawMax - yawMin)) + " pitchRange=" + (flightCamera.isEmpty() ? "n/a" : String.format(java.util.Locale.ROOT, "%.3f", pitchMax - pitchMin)));
            check(!flightCamera.isEmpty(), "no aligned horizontal camera samples captured");
            check(yawMax - yawMin < 1.5 && pitchMax - pitchMin < 1.5, "camera kept rotating during horizontal flight: yawRange=" + (yawMax - yawMin) + " pitchRange=" + (pitchMax - pitchMin));
            log("mayfly flight-to-stand result status=" + (fp[0] == null ? "null" : fp[0].status()) + " phase=" + (fp[0] == null ? "?" : fp[0].phase())
                    + " reason=" + (fp[0] == null ? "?" : fp[0].reason()) + " from=" + beforeFlight + " to=" + (fp[0] == null ? "?" : fp[0].feetY()));
            check(fp[0] != null && fp[0].status() == FlyToStand.Status.DONE, "FlyToStand did not land on the extruded layer: " + fp[0]);
            context.waitTicks(8);
            Vec3 afterFlight = context.computeOnClient(mc -> mc.player.position());
            check(afterFlight.y > beforeFlight.y + 1.5, "mayfly flight did not legitimately gain height: before=" + beforeFlight + " after=" + afterFlight);
            check(Math.abs(afterFlight.x - (flightStand.getX() + 0.5)) < 0.5 && Math.abs(afterFlight.z - (flightStand.getZ() + 0.5)) < 0.5,
                    "flight landed off target stand: " + afterFlight);
            log("flew via normal inputs to stand " + flightStand.toShortString() + " at " + afterFlight + "; no teleport");

            // From the legitimately reached high stand, the crosshair can actually see the y+1 layer's UP face.
            // Access scaffold placement left hotbar slot1 (Stone) selected; equip the test wand again before clicking.
            context.runOnClient(mc -> InputManager.selectHotbar(8));
            context.waitTicks(2);
            context.runOnClient(mc -> RotationManager.lookAt(module, new Vec3(sx + 0.5, sy + 2.0 + 0.04, z0 + 0.5), RotationManager.PRIORITY_AIM, 25f));
            waitLiveFace(context, new BlockPos(sx, sy + 1, z0), Direction.UP, 100);
            context.runOnClient(mc -> { mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(new Vec3(sx + 0.5, sy + 2.0, z0 + 0.5), Direction.UP, new BlockPos(sx, sy + 1, z0), false));
                    io.github.bogdanvelicu.kelpie.util.game.HandSwing.afterUse(mc.player, net.minecraft.world.InteractionResult.SUCCESS);
                    });
            context.waitTicks(12);
            for (int[] d : L_SURFACE) check(serverBlock(world, new BlockPos(sx + d[0], sy + 2, z0 + d[1]), "minecraft:dirt"), "third extruded L layer missing at " + d[0] + "," + d[1]);
            check(serverBlock(world, new BlockPos(sx + 1, sy + 2, z0 + 1), "minecraft:air"), "third extruded layer filled the L's missing corner");
            check(lastFills.size() == 7 && lastInventoryUsed == 0 && lastStorageUsed == 7, "wand click2 expected 7 storage fills: " + lastReason + " fills=" + lastFills.size());
            check(storageDirt.get() == 25, "wand storage should be 25 after third-story extrusion, got " + storageDirt.get());
            log("third story extruded matching L layer y+2 (7 blocks) from wand storage only after legitimate mayfly flight made top face visible; storage=25");
            check(context.computeOnClient(mc -> module.controller().state() == RunState.IDLE), "module not IDLE after wand flow");
            context.waitTicks(10);
            // Look at the side from the current legitimate high stand; no teleport or server-command reposition.
            context.runOnClient(mc -> RotationManager.lookAt(module, new Vec3(sx + 2.0, sy + 1.5, z0 + 2.0), RotationManager.PRIORITY_AIM, 25f));
            context.waitTicks(20);
            context.takeScreenshot("builderwand_flat_l_surface");

            // Exercise MinecraftBuildAccess's own flight fallback: return to ground by normal flight inputs, grant one
            // fixture Dirt, then request a Dirt block on top of the third layer. Ground PathExecutor cannot reach a
            // stand at that height; Access must call FlyToStand to a pre-validated elevated stand and place it.
            FlyToStand descend = context.computeOnClient(mc -> new FlyToStand(module, new BlockPos(bx + 1, feet, bz + 1)));
            FlyToStand.Progress[] down = new FlyToStand.Progress[1];
            for (int i = 0; i < 220; i++) {
                context.runOnClient(mc -> down[0] = descend.tick());
                context.waitTicks(1);
                if (down[0] != null && down[0].status() != FlyToStand.Status.RUNNING) break;
            }
            log("flight descend-to-ground result status=" + (down[0] == null ? "null" : down[0].status()) + " reason=" + (down[0] == null ? "?" : down[0].reason()));
            check(down[0] != null && down[0].status() == FlyToStand.Status.DONE, "FlyToStand did not return to ground: " + down[0]);
            Vec3 backOnGround = context.computeOnClient(mc -> mc.player.position());
            check(Math.abs(backOnGround.y - feet) < 0.4, "flight descend did not reach natural floor: " + backOnGround);
            world.getServer().runOnServer(srv -> {
                ServerPlayer p = srv.getPlayerList().getPlayers().get(0);
                p.getInventory().setItem(0, new ItemStack(Items.DIRT, 1));
                p.getInventory().setChanged();
            });
            world.getConnection().waitForClientboundPackets();
            context.waitTicks(8);
            BlockPos highTarget = new BlockPos(sx + 2, sy + 3, z0); // on top of the third L layer (support top sy+3)
            BuildPlanner.Plan highPlan = BuildPlanner.plan(List.of(new BuildPlanner.Target(highTarget.getX(), highTarget.getY(), highTarget.getZ(), "minecraft:dirt", 0)), 4);
            boolean highStarted = context.computeOnClient(mc -> module.startGeneralBlueprintForSmoke(highPlan, new MinecraftBuildAccess(module)));
            check(highStarted, "Access flight-fallback build did not start");
            for (int i = 0; i < 140 && context.computeOnClient(mc -> module.controller().state() == RunState.RUNNING); i++) context.waitTicks(5);
            check(context.computeOnClient(mc -> module.controller().state() == RunState.IDLE), "Access flight-fallback build stopped: " + context.computeOnClient(mc -> module.controller().lastStop()));
            context.waitTicks(40);
            check(serverBlock(world, highTarget, "minecraft:dirt"), "Access flight-fallback target missing at " + highTarget.toShortString());
            int highDirtLeft = world.getServer().computeOnServer(srv -> countDirt(srv.getPlayerList().getPlayers().get(0)));
            check(highDirtLeft == 0, "Access flight-fallback should consume the fixture Dirt, left=" + highDirtLeft);
            log("MinecraftBuildAccess flight fallback placed Dirt at high target " + highTarget.toShortString() + "; fixture Dirt consumed; no tp");
            check(context.computeOnClient(mc -> net.minecraft.world.InteractionHand.MAIN_HAND != null), "sanity");
            log("PASS BuilderWandGameTest FLAT test-double: L-surface seed + one matching layer extrusion; blind third story denied; mayfly normal-input flight to high stand; third matching layer extruded only after top face visible; ZERO /tp commands");
        }
    }
    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
    private static void log(String s) { System.out.println("[gametest][builderwand] " + s); }

    /** Build a tiny trusted Sponge-v2 schematic NBT in a temp file: 4x1x4, dirt L with the shared corner. */
    private static void writeLSchematic(Path file) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream o = new DataOutputStream(new GZIPOutputStream(bytes))) {
            o.writeByte(10); o.writeUTF("");
            writeNamed(o, 10, "Schematic");
            writeNamed(o, 3, "Width"); o.writeInt(4);
            writeNamed(o, 3, "Height"); o.writeInt(1);
            writeNamed(o, 3, "Length"); o.writeInt(4);
            writeNamed(o, 10, "Palette");
            writeNamed(o, 3, "minecraft:air"); o.writeInt(0);
            writeNamed(o, 3, "minecraft:dirt"); o.writeInt(1);
            o.writeByte(0);
            byte[] data = new byte[16];
            for (int z = 0; z < 4; z++) data[z * 4] = 1; // x=0 arm along z
            for (int x = 1; x < 4; x++) data[x] = 1; // z=0 arm along x; corner already set
            writeNamed(o, 7, "BlockData"); o.writeInt(data.length); o.write(data);
            o.writeByte(0); o.writeByte(0);
        }
        Files.write(file, bytes.toByteArray());
    }
    private static void writeNamed(DataOutputStream o, int type, String name) throws IOException {
        o.writeByte(type); o.writeUTF(name);
    }
}
