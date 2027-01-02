package com.hyperion.mod;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Test-only (-Dhyperion.selfTest=true): builds small test rooms in the test
 * server's world and fires Wither Impact's destination search from a fake
 * player at hundreds of angles, checking it never ends up on the far side of a
 * wall a player couldn't get through, and still goes where it should.
 */
final class HyperionSelfTest {
    private static final int Y0 = 150;      // floor level of the test rooms
    private static final int WALL_X = 3;    // wall column, player stands at x=0.5
    private static int passed, failed;
    private static final List<String> failures = new ArrayList<>();

    static void run(MinecraftServer server) {
        ServerLevel level = server.overworld();
        FakePlayer player = FakePlayer.get(level);

        // --- Walls the player must never pass (floor-to-ceiling, in a closed room) ---
        // Each wall is a pattern: block state for each (y, z) in the wall.
        java.util.LinkedHashMap<String, java.util.function.BiFunction<Integer, Integer, BlockState>> walls = new java.util.LinkedHashMap<>();
        for (Direction d : Direction.Plane.HORIZONTAL)
            for (Half half : Half.values())
                for (StairsShape shape : StairsShape.values()) {
                    BlockState s = Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, d)
                        .setValue(StairBlock.HALF, half).setValue(StairBlock.SHAPE, shape);
                    walls.put("stairs " + d + " " + half + " " + shape, (y, z) -> s);
                }
        walls.put("slab bottom", (y, z) -> Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        walls.put("slab top", (y, z) -> Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        walls.put("slabs alternating", (y, z) -> Blocks.OAK_SLAB.defaultBlockState()
            .setValue(SlabBlock.TYPE, ((y + z) & 1) == 0 ? SlabType.TOP : SlabType.BOTTOM));
        Direction[] dirs = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        walls.put("stairs mixed facing", (y, z) -> Blocks.OAK_STAIRS.defaultBlockState()
            .setValue(StairBlock.FACING, dirs[Math.floorMod(y * 3 + z, 4)])
            .setValue(StairBlock.HALF, ((y + z) & 1) == 0 ? Half.TOP : Half.BOTTOM));
        walls.put("stairs mixed shape", (y, z) -> Blocks.OAK_STAIRS.defaultBlockState()
            .setValue(StairBlock.FACING, dirs[Math.floorMod(z, 4)])
            .setValue(StairBlock.SHAPE, StairsShape.values()[Math.floorMod(y + z, 5)])
            .setValue(StairBlock.HALF, (y & 1) == 0 ? Half.TOP : Half.BOTTOM));
        walls.put("stairs and slabs", (y, z) -> ((y + z) & 1) == 0
            ? Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, dirs[Math.floorMod(y + 2 * z, 4)])
            : Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, (z & 1) == 0 ? SlabType.TOP : SlabType.BOTTOM));
        // Joined up along the wall (it runs north-south), as they would be when placed by hand.
        walls.put("fence", (y, z) -> Blocks.OAK_FENCE.defaultBlockState()
            .setValue(net.minecraft.world.level.block.CrossCollisionBlock.NORTH, true)
            .setValue(net.minecraft.world.level.block.CrossCollisionBlock.SOUTH, true));
        walls.put("glass pane", (y, z) -> Blocks.GLASS_PANE.defaultBlockState()
            .setValue(net.minecraft.world.level.block.CrossCollisionBlock.NORTH, true)
            .setValue(net.minecraft.world.level.block.CrossCollisionBlock.SOUTH, true));
        walls.put("cobblestone wall", (y, z) -> Blocks.COBBLESTONE_WALL.defaultBlockState()
            .setValue(net.minecraft.world.level.block.WallBlock.NORTH, net.minecraft.world.level.block.state.properties.WallSide.TALL)
            .setValue(net.minecraft.world.level.block.WallBlock.SOUTH, net.minecraft.world.level.block.state.properties.WallSide.TALL));
        walls.put("stone", (y, z) -> Blocks.STONE.defaultBlockState());

        // Where you stand: room middle, and pressed right up against the wall (centred and off-centre).
        double[][] starts = {{0.5, 0.5}, {1.5, 0.31}, {2.69, 0.5}, {2.69, 0.0}, {2.69, 0.69}};
        java.util.Map<String, Integer> perWall = new java.util.LinkedHashMap<>();
        for (var wall : walls.entrySet()) {
            int failedBefore = failed;
            buildRoom(level, true, b -> {
                for (int y = Y0 + 1; y <= Y0 + 4; y++)
                    for (int z = -11; z <= 11; z++) b.accept(new Object[]{new BlockPos(WALL_X, y, z), wall.getValue().apply(y, z)});
            });
            // Body (0.3 either side of you) must stay entirely on your side of the wall's real blocks.
            double obstacleMinX = WALL_X + 1;
            for (int y = Y0 + 1; y <= Y0 + 4; y++)
                for (int z = -11; z <= 11; z++) {
                    BlockPos pos = new BlockPos(WALL_X, y, z);
                    var shape = level.getBlockState(pos).getCollisionShape(level, pos);
                    if (!shape.isEmpty()) obstacleMinX = Math.min(obstacleMinX, WALL_X + shape.min(Direction.Axis.X));
                }
            for (double[] st : starts)
                for (float yaw = -78; yaw <= 78; yaw += 6)
                    for (float pitch = -42; pitch <= 72; pitch += 3) {
                        Vec3 dest = aim(level, player, st[0], Y0 + 1, st[1], yaw, pitch);
                        check(dest.x + 0.3 <= obstacleMinX + 1.0E-6, "wall " + wall.getKey() + " from " + st[0] + "," + st[1]
                            + " yaw " + yaw + " pitch " + pitch + " -> " + fmt(dest));
                    }
            perWall.put(wall.getKey(), failed - failedBefore);
        }
        perWall.forEach((k, v) -> { if (v > 0) HyperionMod.LOGGER.info("  wall {}: {} clips", k, v); });
        HyperionMod.LOGGER.info("  walls tested: {}, clips total: {}", perWall.size(), perWall.values().stream().mapToInt(Integer::intValue).sum());
        // --- Ceilings the player must never come up through (one block thick, open sky above) ---
        java.util.LinkedHashMap<String, BlockState> ceilings = new java.util.LinkedHashMap<>();
        ceilings.put("stone", Blocks.STONE.defaultBlockState());
        ceilings.put("planks", Blocks.OAK_PLANKS.defaultBlockState());
        ceilings.put("glass", Blocks.GLASS.defaultBlockState());
        ceilings.put("slab top", Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        ceilings.put("slab bottom", Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        ceilings.put("stairs top", Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.HALF, Half.TOP));
        ceilings.put("stairs bottom", Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.HALF, Half.BOTTOM));
        ceilings.put("leaves", Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
        ceilings.put("trapdoor closed top", Blocks.OAK_TRAPDOOR.defaultBlockState()
            .setValue(net.minecraft.world.level.block.TrapDoorBlock.HALF, Half.TOP));
        double[][] ceilStarts = {{0.5, 0.5}, {0.2, 0.7}, {0.01, 0.99}, {0.35, 0.5}};
        java.util.Map<String, Integer> perCeiling = new java.util.LinkedHashMap<>();
        for (var c : ceilings.entrySet()) {
            for (int height : new int[]{3, 4, 6}) { // ceiling block layer: Y0+3 is just above your head
                int failedBefore = failed;
                int cy = Y0 + height;
                buildRoom(level, false, b -> {
                    for (int x = -4; x <= 16; x++)
                        for (int z = -12; z <= 12; z++) b.accept(new Object[]{new BlockPos(x, cy, z), c.getValue()});
                });
                BlockPos probe = new BlockPos(0, cy, 0);
                double ceilBottom = cy + level.getBlockState(probe).getCollisionShape(level, probe).min(Direction.Axis.Y);
                for (double[] st : ceilStarts)
                    for (float yaw = -70; yaw <= 70; yaw += 10) // stays under the ceiling
                        for (float pitch = -90; pitch <= -10; pitch += 2) {
                            Vec3 dest = aim(level, player, st[0], Y0 + 1, st[1], yaw, pitch);
                            check(dest.y + 1.8 <= ceilBottom + 1.0E-6, "ceiling " + c.getKey() + " at +" + height + " from "
                                + st[0] + "," + st[1] + " yaw " + yaw + " pitch " + pitch + " -> " + fmt(dest));
                        }
                perCeiling.merge(c.getKey(), failed - failedBefore, Integer::sum);
            }
        }
        perCeiling.forEach((k, v) -> { if (v > 0) HyperionMod.LOGGER.info("  ceiling {}: {} clips", k, v); });
        HyperionMod.LOGGER.info("  ceilings tested: {}, clips total: {}", perCeiling.size(), perCeiling.values().stream().mapToInt(Integer::intValue).sum());

        // Open sky, looking straight up: goes 10 blocks up.
        buildRoom(level, false, b -> {});
        Vec3 up = aim(level, player, 0.5, Y0 + 1, 0.5, 0, -90);
        check(Math.abs(up.y - (Y0 + 11)) < 0.3, "open sky straight up -> " + fmt(up));

        // --- Things that must still work ---
        // Open room, looking straight ahead: full 10 blocks.
        buildRoom(level, true, b -> {});
        Vec3 d = aim(level, player, 0.5, Y0 + 1, 0.5, 0, 0);
        check(Math.abs(d.x - 10.5) < 0.3 && Math.abs(d.y - (Y0 + 1)) < 0.01, "open floor straight ahead -> " + fmt(d));

        // 1-wide, 2-tall doorway in a stone wall, straight through it.
        buildRoom(level, true, b -> {
            for (int y = Y0 + 1; y <= Y0 + 4; y++)
                for (int z = -11; z <= 11; z++)
                    if (!(z == 0 && y <= Y0 + 2)) b.accept(new Object[]{new BlockPos(WALL_X, y, z), Blocks.STONE.defaultBlockState()});
        });
        d = aim(level, player, 0.5, Y0 + 1, 0.5, 0, 0);
        check(d.x > WALL_X + 1, "through doorway -> " + fmt(d));

        // Same doorway with an open oak door in it: still goes through.
        buildRoom(level, true, b -> {
            for (int y = Y0 + 1; y <= Y0 + 4; y++)
                for (int z = -11; z <= 11; z++)
                    if (!(z == 0 && y <= Y0 + 2)) b.accept(new Object[]{new BlockPos(WALL_X, y, z), Blocks.STONE.defaultBlockState()});
            BlockState door = Blocks.OAK_DOOR.defaultBlockState()
                .setValue(net.minecraft.world.level.block.DoorBlock.FACING, Direction.EAST)
                .setValue(net.minecraft.world.level.block.DoorBlock.OPEN, true);
            b.accept(new Object[]{new BlockPos(WALL_X, Y0 + 1, 0), door.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER)});
            b.accept(new Object[]{new BlockPos(WALL_X, Y0 + 2, 0), door.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER)});
        });
        d = aim(level, player, 0.5, Y0 + 1, 0.5, 0, 0);
        check(d.x > WALL_X + 1, "through doorway with open door -> " + fmt(d));

        // Carpeted floor, looking slightly down: glides over the carpet, lands on it.
        buildRoom(level, true, b -> {
            for (int x = -4; x <= 16; x++)
                for (int z = -11; z <= 11; z++) b.accept(new Object[]{new BlockPos(x, Y0 + 1, z), Blocks.WHITE_CARPET.defaultBlockState()});
        });
        d = aim(level, player, 0.5, Y0 + 1.0625, 0.5, 0, 8);
        // (May stop just above the carpet; the real ability then glues you down onto it.)
        check(d.x > 8 && d.y >= Y0 + 1.0625 - 1.0E-6 && d.y <= Y0 + 1.5, "low over carpet floor -> " + fmt(d));

        // A row of bottom slabs / stair steps on the floor: you go over them.
        for (BlockState step : List.of(
                Blocks.OAK_SLAB.defaultBlockState(),
                Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST),
                Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST),
                Blocks.WHITE_CARPET.defaultBlockState())) {
            buildRoom(level, true, b -> {
                for (int z = -6; z <= 6; z++) b.accept(new Object[]{new BlockPos(WALL_X, Y0 + 1, z), step});
            });
            d = aim(level, player, 0.5, Y0 + 1, 0.5, 0, 0);
            check(d.x > WALL_X + 1, "over a floor row of " + step + " -> " + fmt(d));
        }

        // Looking down at a bottom-slab floor: land on top of the slab.
        buildRoom(level, true, b -> {
            for (int x = 2; x <= 6; x++)
                for (int z = -6; z <= 6; z++) b.accept(new Object[]{new BlockPos(x, Y0 + 1, z), Blocks.OAK_SLAB.defaultBlockState()});
        });
        d = aim(level, player, 0.5, Y0 + 1, 0.5, 0, 30);
        check(d.x > 2 && Math.abs(d.y - (Y0 + 1.5)) < 0.01, "down onto slab floor -> " + fmt(d));

        // Standing on a ledge 3 high, looking down at the lower floor beyond it.
        buildRoom(level, false, b -> {
            for (int x = -2; x <= 2; x++)
                for (int y = Y0 + 1; y <= Y0 + 3; y++)
                    for (int z = -6; z <= 6; z++) b.accept(new Object[]{new BlockPos(x, y, z), Blocks.STONE.defaultBlockState()});
        });
        d = aim(level, player, 0.5, Y0 + 4, 0.5, 0, 25); // shallow enough to clear the ledge edge
        // (The search can leave you just above the floor; the real ability then glues you down.)
        check(d.x > 3 && d.y >= Y0 + 1 - 1.0E-6 && d.y <= Y0 + 1.5, "ledge down to lower floor -> " + fmt(d));

        // In the air with nothing near: straight down goes 10 blocks, not to the floor.
        buildRoom(level, false, b -> {});
        d = aim(level, player, 0.5, Y0 + 40, 0.5, 0, 90);
        check(Math.abs(d.y - (Y0 + 30)) < 0.3, "mid-air looking down -> " + fmt(d));

        testGlue(level, player);
        testMomentum();
        testRange(level, player);
        testCreativeTab(level);
        testAdvancement(level);

        HyperionMod.LOGGER.info("Hyperion self-test: {} passed, {} failed", passed, failed);
        for (int i = 0; i < Math.min(15, failures.size()); i++) HyperionMod.LOGGER.info("  FAIL {}", failures.get(i));
        HyperionMod.LOGGER.info("Hyperion self-test finished");
    }

    /** The purple advancement loads, hangs under an existing one, and is a challenge. */
    private static void testAdvancement(ServerLevel level) {
        var advancements = level.getServer().getAdvancements();
        var holder = advancements.get(net.minecraft.resources.Identifier.parse("hyperion:obtain_hyperion"));
        check(holder != null, "advancement: loaded");
        if (holder == null) return;
        check(holder.value().display().orElseThrow().getType() == net.minecraft.advancements.AdvancementType.CHALLENGE, "advancement: purple");
        check(holder.value().parent().map(advancements::get).isPresent(), "advancement: parent exists");
        HyperionMod.LOGGER.info("  advancement {} loaded", holder.id());
    }

    /** The sword sits in the last slot of the Combat tab, is searchable, and has no page of its own. */
    private static void testCreativeTab(ServerLevel level) {
        net.minecraft.world.item.CreativeModeTabs.tryRebuildTabContents(level.enabledFeatures(), false, level.registryAccess());
        var registry = net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB;
        check(registry.keySet().stream().noneMatch(id -> id.getNamespace().equals("hyperion")), "creative: no own page");
        List<String> combat = new ArrayList<>();
        registry.getValue(net.minecraft.resources.Identifier.parse("minecraft:combat")).getDisplayItems()
            .forEach(s -> combat.add(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).toString()));
        int at = combat.indexOf("hyperion:hyperion");
        check(at > 0 && at == combat.size() - 1, "creative: last slot, at " + at + " of " + combat.size());
        check(combat.lastIndexOf("hyperion:hyperion") == at, "creative: only once");
        check(net.minecraft.world.item.CreativeModeTabs.searchTab().getDisplayItems().stream()
            .anyMatch(s -> s.getItem() instanceof HyperionItem), "creative: searchable");
        HyperionMod.LOGGER.info("  creative tab: slot {} of {} in Combat", at + 1, combat.size());
    }

    /** Fires the real ability with cows placed around the landing spot and checks which get hurt. */
    private static void testRange(ServerLevel level, FakePlayer player) {
        buildRoom(level, false, b -> {});
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(
            net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse("hyperion:hyperion"))));
        // {sideways, up, should be hit}
        double[][] spots = {{0, 2, 1}, {0, 6, 1}, {0, 7.9, 1}, {0, 8.1, 0}, {0, -6, 1}, {0, -7.9, 1}, {0, -8.1, 0},
            {7.9, 0, 1}, {8.1, 0, 0}, {7.9, 7.9, 1}, {7.9, -7.9, 1}, {5, 8.1, 0}};
        for (double[] s : spots) {
            Vec3 dest = aimFinal(level, player, 0.5, Y0 + 20, 0.5, 0);
            var cow = (net.minecraft.world.entity.LivingEntity) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                .getValue(net.minecraft.resources.Identifier.parse("minecraft:cow")).create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            cow.setPos(dest.x, dest.y + s[1], dest.z + s[0]);
            level.addFreshEntity(cow);
            float before = cow.getHealth();
            HyperionEvents.doWitherImpact(player);
            boolean hit = cow.getHealth() < before;
            check(hit == (s[2] == 1), "range: cow " + s[0] + " sideways, " + s[1] + " up, hit=" + hit);
            cow.discard();
        }
        HyperionMod.LOGGER.info("  range spots tested: {}", spots.length);
    }

    /** What the client works out on arrival: no leftover speed, exact spot, same camera. */
    private static void testMomentum() {
        for (Vec3 speed : List.of(Vec3.ZERO, new Vec3(0.28, 0, 0), new Vec3(-0.2, 0, 0.1), new Vec3(0.3, -2, -0.3))) {
            var before = new net.minecraft.world.entity.PositionMoveRotation(new Vec3(1, 2, 3), speed, 37f, -12f);
            var change = new net.minecraft.world.entity.PositionMoveRotation(new Vec3(11, 2, 3), Vec3.ZERO, 0f, 0f);
            var after = net.minecraft.world.entity.PositionMoveRotation.calculateAbsolute(before, change, HyperionEvents.TELEPORT_KEEPS);
            check(after.deltaMovement().lengthSqr() == 0 && after.position().equals(new Vec3(11, 2, 3))
                && after.yRot() == 37f && after.xRot() == -12f, "momentum " + speed + " -> " + after);
        }
    }

    /** The ground glue: keeps you on a nearby floor, but never drags you down to a far one or through a liquid. */
    private static void testGlue(ServerLevel level, FakePlayer player) {
        double top = Y0 + 1;
        // Flat floor: always ends exactly on it, never floating.
        buildRoom(level, false, b -> {});
        for (float pitch = 0; pitch <= 60; pitch += 1) {
            Vec3 d = aimFinal(level, player, 0.5, top, 0.5, pitch);
            check(Math.abs(d.y - top) < 1.0E-6, "glue flat floor pitch " + pitch + " -> " + fmt(d));
        }

        // Mid-air over a floor at various heights: goes forward, not down to the floor.
        for (double height : new double[]{0.5, 1, 1.5, 2, 3, 5, 9}) {
            Vec3 d = aimFinal(level, player, 0.5, top + height, 0.5, 0);
            check(d.x > 10 && Math.abs(d.y - (top + height)) < 0.07, "mid-air " + height + " above floor -> " + fmt(d));
        }

        // One block down at the far end: still glued onto the lower floor.
        buildRoom(level, false, b -> {
            for (int x = 6; x <= 16; x++)
                for (int z = -12; z <= 12; z++) {
                    b.accept(new Object[]{new BlockPos(x, Y0, z), Blocks.AIR.defaultBlockState()});
                    b.accept(new Object[]{new BlockPos(x, Y0 - 1, z), Blocks.STONE.defaultBlockState()});
                }
        });
        Vec3 step = aimFinal(level, player, 0.5, top, 0.5, 0);
        check(step.x > 10 && Math.abs(step.y - Y0) < 1.0E-6, "glue one block down -> " + fmt(step));

        // Off a ledge into the air, and out over water and lava, standing on the
        // edge or already in the air: never taken down to the bottom.
        for (BlockState fill : List.of(Blocks.AIR.defaultBlockState(), Blocks.WATER.defaultBlockState(), Blocks.LAVA.defaultBlockState())) {
            for (int depth : new int[]{1, 2, 3, 8}) {
                if (fill.isAir() && depth < 3) continue; // shallow empty drops are meant to glue
                buildRoom(level, false, b -> {
                    for (int x = 3; x <= 16; x++)
                        for (int z = -12; z <= 12; z++) {
                            for (int y = Y0 - depth + 1; y <= Y0; y++) b.accept(new Object[]{new BlockPos(x, y, z), fill});
                            b.accept(new Object[]{new BlockPos(x, Y0 - depth, z), Blocks.STONE.defaultBlockState()});
                        }
                });
                String name = fill.getBlock() + " depth " + depth;
                Vec3 d = aimFinal(level, player, 0.5, top, 0.5, 0);
                check(d.x > 10 && Math.abs(d.y - top) < 0.07, "off the edge over " + name + " -> " + fmt(d));
                d = aimFinal(level, player, 0.5, top + 3, 0.5, 0);
                check(d.x > 10 && Math.abs(d.y - (top + 3)) < 0.07, "mid-air over " + name + " -> " + fmt(d));
                if (depth == 8) {
                    d = aimFinal(level, player, 4.5, Y0 - 2, 0.5, 0);
                    check(d.x > 14 && Math.abs(d.y - (Y0 - 2)) < 0.07, "floating inside " + name + " -> " + fmt(d));
                }
            }
        }
    }

    private static Vec3 aimFinal(ServerLevel level, FakePlayer player, double x, double y, double z, float pitch) {
        player.snapTo(x, y, z, -90f, pitch);
        player.setYHeadRot(-90f);
        return HyperionEvents.findFinalDestination(level, player);
    }

    private static Vec3 aim(ServerLevel level, FakePlayer player, double x, double y, double z, float yawFromEast, float pitch) {
        // Minecraft yaw: -90 faces +X (east). yawFromEast turns left/right from there.
        player.snapTo(x, y, z, -90f + yawFromEast, pitch);
        player.setYHeadRot(-90f + yawFromEast);
        return HyperionEvents.findTeleportDestination(level, player);
    }

    /** Clears the test area, lays a stone floor (and ceiling if asked), then places the extra blocks. */
    private static void buildRoom(ServerLevel level, boolean ceiling, Consumer<Consumer<Object[]>> extras) {
        BlockState air = Blocks.AIR.defaultBlockState(), stone = Blocks.STONE.defaultBlockState();
        for (int x = -4; x <= 16; x++)
            for (int z = -12; z <= 12; z++) {
                for (int y = Y0 - 15; y <= Y0 + 45; y++) level.setBlock(new BlockPos(x, y, z), air, Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(x, Y0, z), stone, Block.UPDATE_CLIENTS);
                if (ceiling) {
                    level.setBlock(new BlockPos(x, Y0 + 5, z), stone, Block.UPDATE_CLIENTS);
                    if (Math.abs(z) == 12) for (int y = Y0 + 1; y <= Y0 + 4; y++) level.setBlock(new BlockPos(x, y, z), stone, Block.UPDATE_CLIENTS);
                }
            }
        extras.accept(o -> level.setBlock((BlockPos) o[0], (BlockState) o[1], Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
    }

    private static void check(boolean ok, String what) {
        if (ok) passed++; else { failed++; failures.add(what); }
    }

    private static String fmt(Vec3 v) {
        return String.format("(%.2f, %.2f, %.2f)", v.x, v.y, v.z);
    }

    private HyperionSelfTest() {}
}