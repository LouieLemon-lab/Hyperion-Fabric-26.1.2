package com.hyperion.mod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class HyperionEvents {

    public static final ResourceKey<DamageType> WITHER_IMPACT_DAMAGE = ResourceKey.create(
        Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath("hyperion", "wither_impact"));

    /** How far Wither Impact teleports you. */
    private static final double MAX_DISTANCE = 10.0;
    /** How far to step back along the look vector when a spot is blocked. */
    private static final double STEP_BACK = 0.25;
    /** Step-up increment (1/16 block = one carpet / pixel). */
    private static final double STEP_UP = 1.0 / 16.0;
    /** Highest step-up tried at each spot (covers slabs, carpets, snow layers). */
    private static final double MAX_STEP_UP = 1.0;
    /**
     * Blocks whose collision box is no taller than this (carpets, snow layers,
     * bottom slabs) don't stop the raycast; the step-up check handles them instead.
     */
    private static final double PASSABLE_MAX_HEIGHT = 0.5;

    /** Wither Impact base damage. Shown in the tooltip, so keep them in sync. */
    public static final float ABILITY_BASE_DAMAGE = 7.0f;
    /** Melee attack damage (1 fist + 8 sword). Shown in the tooltip. */
    public static final float MELEE_DAMAGE = 9.0f;
    /** Sharpness: +6% Wither Impact damage per level (V = +30%). */
    private static final float SHARPNESS_PER_LEVEL = 0.06f;
    /** Smite / Bane of Arthropods: +20% per level vs their mob type (V = +100%). */
    private static final float TYPE_BONUS_PER_LEVEL = 0.20f;

    /** Wither Impact cooldown: 2 ticks = 0.1 seconds. */
    private static final long COOLDOWN_TICKS = 2;
    /** Game time of each player's last Wither Impact (server thread only). */
    private static final Map<UUID, Long> LAST_USE = new HashMap<>();

    /**
     * Returns true and starts the cooldown if the player may use Wither Impact
     * now; false if they used it less than 0.1s ago. Silent: no hotbar
     * cooldown overlay.
     */
    public static boolean tryStartCooldown(ServerPlayer player) {
        long now = player.level().getGameTime();
        Long last = LAST_USE.get(player.getUUID());
        if (last != null && now >= last && now - last < COOLDOWN_TICKS) return false;
        LAST_USE.put(player.getUUID(), now);
        return true;
    }

    /** Wither Shield lasts 5 seconds and can't be re-applied until it has run out. */
    private static final long SHIELD_TICKS = 100;
    /** Game time each player last got the Wither Shield (server thread only). */
    private static final Map<UUID, Long> LAST_SHIELD = new HashMap<>();

    /** True (and starts a new shield period) if the player's previous shield has run out. */
    private static boolean tryStartShield(ServerPlayer player) {
        long now = player.level().getGameTime();
        Long last = LAST_SHIELD.get(player.getUUID());
        if (last != null && now >= last && now - last < SHIELD_TICKS) return false;
        LAST_SHIELD.put(player.getUUID(), now);
        return true;
    }

    /**
     * Wither Shield ring: a vertical circle of purple witch particles at eye
     * height, straight ahead of the way the player is facing. Always drawn as
     * if looking level (pitch 0), wherever the camera is actually pointing.
     */
    private static void spawnShieldRing(ServerLevel level, ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        double yaw = Math.toRadians(player.getYRot());
        Vec3 look = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)); // horizontal facing
        // The ring's plane is vertical, facing the player.
        Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = new Vec3(0, 1, 0);
        // Sits a little below eye level.
        Vec3 centre = eye.add(look.scale(RING_DISTANCE)).subtract(0, RING_DROP, 0);
        for (int i = 0; i < RING_POINTS; i++) {
            double a = 2 * Math.PI * i / RING_POINTS;
            Vec3 p = centre.add(right.scale(Math.cos(a) * RING_RADIUS)).add(up.scale(Math.sin(a) * RING_RADIUS));
            level.sendParticles(ParticleTypes.WITCH, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
    }

    private static final double RING_DISTANCE = 0.75;
    private static final int RING_POINTS = 20;
    // Was 24 particles at 0.8 blocks; scaled down with the count so the gaps between them stay the same.
    private static final double RING_RADIUS = 0.8 * RING_POINTS / 24;

    /** Wither Impact hits mobs within this many blocks around you... */
    private static final double HIT_RADIUS = 8.0;
    /** ...and the same distance above and below your feet. */
    private static final double HIT_HEIGHT = HIT_RADIUS;
    private static final double RING_DROP = 0.1;

    /**
     * Players protected from fall damage after Wither Impact, with the game time
     * they used it. Cleared once they're standing on a block again.
     */
    private static final Map<UUID, Long> NO_FALL = new HashMap<>();

    /** True if this player's fall damage should be cancelled right now. */
    public static boolean isFallProtected(LivingEntity entity) {
        return entity instanceof ServerPlayer && NO_FALL.containsKey(entity.getUUID());
    }

    /**
     * Every server tick: ends the fall protection for players who have landed.
     * Waits 2 ticks after the teleport so a stale "on ground" from before it
     * doesn't end the protection straight away.
     */
    public static void tickFallProtection(MinecraftServer server) {
        var it = NO_FALL.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null || !player.isAlive()) { it.remove(); continue; }
            long since = player.level().getGameTime() - entry.getValue();
            // After a teleport the server keeps the old "on ground" value until
            // the client confirms the teleport, so it can't be trusted on its own:
            // also check there really is a block right under the player's feet.
            if (since >= 2 && player.onGround() && isStandingOnBlock(player)) {
                it.remove();
            } else {
                // Still in the air: keep the fall counter at zero as a second safeguard.
                player.resetFallDistance();
            }
        }
    }

    /** True if a block's hitbox is directly under the player's feet. */
    private static boolean isStandingOnBlock(ServerPlayer player) {
        AABB below = player.getBoundingBox().move(0, -0.05, 0);
        return !player.level().noCollision(player, below);
    }

    /**
     * Makes a mob hit by Wither Impact go after the player: hostile mobs target
     * them, and neutral mobs (piglins, endermen, golems, wolves...) get angry.
     * Passive mobs and your own tamed pets are left alone.
     */
    private static void aggro(LivingEntity living, ServerPlayer player) {
        if (!(living instanceof Mob mob)) return;
        if (!(mob instanceof Enemy) && !(mob instanceof NeutralMob)) return;
        if (mob instanceof OwnableEntity pet && pet.getOwner() == player) return;
        if (!mob.canAttack(player)) return; // e.g. creative/spectator
        mob.setTarget(player);
        if (mob instanceof NeutralMob neutral) {
            neutral.setPersistentAngerTarget(EntityReference.of(player));
            neutral.startPersistentAngerTimer();
        }
    }

    public static boolean isHyperion(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof HyperionItem;
    }

    // ---------------------------------------------------------------------
    // Teleport destination
    // ---------------------------------------------------------------------

    /** True if the ray should pass through this block. */
    private static boolean isPassable(VoxelShape collision) {
        return collision.isEmpty() || collision.max(Direction.Axis.Y) <= PASSABLE_MAX_HEIGHT;
    }

    /**
     * The hitbox Wither Impact uses for a block. Anything with a hitbox taller
     * than half a block (stairs, top slabs, fences, walls, panes, chests...) is
     * treated as a whole solid cube, so there's no gap in it to slip through.
     * Low blocks (bottom slabs, carpets, snow layers) keep their real shape so
     * you can still go over and land on them, and doors, trapdoors and ladders
     * keep theirs so open doorways and ladder shafts still work.
     */
    private static VoxelShape teleportShape(BlockState state, VoxelShape collision) {
        if (isPassable(collision) || Boolean.getBoolean("hyperion.oldRay")) return collision; // oldRay: test-only, old behaviour
        Block block = state.getBlock();
        if (block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof LadderBlock) return collision;
        return Shapes.or(collision, Shapes.block());
    }

    /**
     * First block along the look vector that should stop the teleport, ignoring
     * blocks with no hitbox (grass, flowers) and low ones (carpets, snow layers,
     * bottom slabs). Null if nothing within range.
     */
    private static BlockHitResult raycast(ServerLevel level, ServerPlayer player, Vec3 eye, Vec3 end) {
        CollisionContext ctx = CollisionContext.of(player);
        return BlockGetter.traverseBlocks(eye, end, ctx, (context, pos) -> {
            BlockState state = level.getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(level, pos, context);
            if (isPassable(shape)) return null;
            return teleportShape(state, shape).clip(eye, end, pos); // null if the ray misses the actual hitbox
        }, context -> null);
    }

    /**
     * Tries to stand the player with their feet at {@code feet}, raising them in
     * 1/16 steps up to one block. Returns the first spot where a full standing
     * player hitbox (not a crouching/swimming one) touches no block, entity
     * hitbox or world border, or null if there is none.
     */
    private static Vec3 tryStandAt(ServerLevel level, ServerPlayer player, Vec3 feet) {
        return tryStandAt(level, player, feet, false);
    }

    /**
     * As above. With {@code onlyStepOnto}, the step-up may only climb onto
     * things whose bottom is at or below your feet (carpets, slabs, stair
     * steps), never through a block that starts above your feet, such as a
     * ceiling or overhang you would otherwise come up through.
     */
    private static Vec3 tryStandAt(ServerLevel level, ServerPlayer player, Vec3 feet, boolean onlyStepOnto) {
        EntityDimensions standing = player.getDimensions(Pose.STANDING);
        double raiseLimit = Double.POSITIVE_INFINITY; // feet must stay below this
        if (onlyStepOnto && !Boolean.getBoolean("hyperion.oldRay")) {
            AABB sweep = standing.makeBoundingBox(feet).expandTowards(0, MAX_STEP_UP, 0);
            for (VoxelShape shape : level.getBlockCollisions(player, sweep)) {
                for (AABB b : shape.toAabbs()) {
                    if (b.intersects(sweep) && b.minY > feet.y + 1.0E-3) raiseLimit = Math.min(raiseLimit, b.minY);
                }
            }
        }
        int steps = (int) Math.round(MAX_STEP_UP / STEP_UP);
        for (int i = 0; i <= steps; i++) {
            Vec3 candidate = feet.add(0, i * STEP_UP, 0);
            if (i > 0 && candidate.y >= raiseLimit) break; // would come up through something above your feet
            AABB box = standing.makeBoundingBox(candidate);
            if (level.getWorldBorder().isWithinBounds(box) && level.noCollision(player, box)) {
                // The 1/16 steps can leave you hovering just above a surface: settle onto it.
                return snapDown(level, player, candidate, STEP_UP);
            }
        }
        return null;
    }

    /**
     * Finds where Wither Impact should put the player.
     *
     * Looking down at the top of a block: lands you centred on that block,
     * standing on its hitbox (stepping up over any carpet/slab/snow on it).
     * Otherwise, or if that spot is blocked: goes as far along the look vector
     * as possible (up to 10 blocks), stepping back 0.25 blocks at a time until
     * the player's hitbox fits.
     *
     * Every returned spot has passed a full noCollision check; if none does,
     * the player stays where they are.
     */
    public static Vec3 findTeleportDestination(ServerLevel level, ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 dir = player.getLookAngle();
        double eyeHeight = player.getEyeHeight();

        BlockHitResult hit = raycast(level, player, eye, eye.add(dir.scale(MAX_DISTANCE)));
        double rayT = hit == null ? MAX_DISTANCE : Math.min(MAX_DISTANCE, hit.getLocation().distanceTo(eye));
        // The ray is only a thin line: it can slip through gaps in stairs, slabs,
        // fences and so on that your body never could. Only go as far along it as
        // a whole player hitbox could follow.
        double clearT = Boolean.getBoolean("hyperion.oldRay") // test-only: old thin-ray behaviour
            ? rayT : clearDistance(level, player, eye, dir, rayT);
        if (clearT < rayT - 1.0E-6) hit = null; // the ray's own hit is beyond where your body can get

        if (hit != null && hit.getDirection() == Direction.UP) {
            BlockPos pos = hit.getBlockPos();
            VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos, CollisionContext.of(player));
            Vec3 centre = new Vec3(pos.getX() + 0.5, pos.getY() + shape.max(Direction.Axis.Y), pos.getZ() + 0.5);
            Vec3 spot = tryStandAt(level, player, centre, true);
            if (spot != null) return spot;
        }

        double maxT = clearT;
        int steps = (int) Math.ceil(maxT / STEP_BACK);

        for (int i = 0; i <= steps; i++) {
            double t = Math.max(0.0, maxT - i * STEP_BACK);
            Vec3 point = eye.add(dir.scale(t));

            // 1) Keep the same eye line: feet sit eye-height below the ray point.
            Vec3 spot = tryStandAt(level, player, point.subtract(0, eyeHeight, 0));
            // 2) Looking down at a floor: stand on the point the ray reached.
            // Only when looking downward: looking up, the ray's end is on the
            // underside of a ceiling, and standing there (with the step-up)
            // put you on top of the ceiling.
            boolean lookingDown = dir.y < 0 || Boolean.getBoolean("hyperion.oldRay");
            if (spot == null && lookingDown) spot = tryStandAt(level, player, point, true);
            if (spot != null) return spot;
        }
        return player.position();
    }

    /** Spacing of the body-fit checks along the look ray. */
    private static final double PATH_STEP = 0.1;
    /** How far the body may be shifted sideways around a ray point (just under half its width). */
    private static final double[] SIDE_SHIFTS = {0.0, -0.29, 0.29};
    /** A block top this far above a ray point still counts as floor you'd step onto. */
    private static final double FLOOR_STEP = 0.5;

    /**
     * How far along the look ray (up to {@code maxT}) a standing player's hitbox
     * can follow without ever having to pass through a block.
     */
    static double clearDistance(ServerLevel level, ServerPlayer player, Vec3 eye, Vec3 dir, double maxT) {
        double last = 0.0;
        int n = (int) Math.ceil(maxT / PATH_STEP);
        for (int i = 1; i <= n; i++) {
            double t = Math.min(maxT, i * PATH_STEP);
            if (!bodyFitsAround(level, player, eye.add(dir.scale(t)))) return last;
            last = t;
        }
        return maxT;
    }

    /**
     * True if a standing player's hitbox could be placed somewhere around this
     * point: shifted sideways by up to just under half its width, and at any
     * height that keeps the point inside it. Low blocks just under the point
     * (bottom slabs, carpets, stair steps) count as floor to stand on.
     */
    private static boolean bodyFitsAround(ServerLevel level, ServerPlayer player, Vec3 p) {
        EntityDimensions dims = player.getDimensions(Pose.STANDING);
        double h = dims.height();
        double half = dims.width() / 2.0;
        for (double ox : SIDE_SHIFTS) {
            for (double oz : SIDE_SHIFTS) {
                double cx = p.x + ox, cz = p.z + oz;
                AABB column = new AABB(cx - half, p.y - h, cz - half, cx + half, p.y + h, cz + half);
                if (!level.getWorldBorder().isWithinBounds(column)) continue;
                double floor = p.y - h, ceil = p.y + h;
                boolean blocked = false;
                CollisionContext ctx = CollisionContext.of(player);
                for (BlockPos pos : BlockPos.betweenClosed(
                        Mth.floor(column.minX), Mth.floor(column.minY), Mth.floor(column.minZ),
                        Mth.floor(column.maxX), Mth.floor(column.maxY), Mth.floor(column.maxZ))) {
                    BlockState state = level.getBlockState(pos);
                    VoxelShape collision = state.getCollisionShape(level, pos, ctx);
                    if (collision.isEmpty()) continue;
                    for (AABB local : teleportShape(state, collision).toAabbs()) {
                        AABB b = local.move(pos.getX(), pos.getY(), pos.getZ());
                        if (!b.intersects(column)) continue;
                        if (b.maxY <= p.y) floor = Math.max(floor, b.maxY);
                        else if (b.minY >= p.y) ceil = Math.min(ceil, b.minY);
                        else if (b.maxY - p.y <= FLOOR_STEP) floor = Math.max(floor, b.maxY);
                        else { blocked = true; break; }
                    }
                    if (blocked) break;
                }
                if (!blocked && ceil - floor >= h - 1.0E-7) return true;
            }
        }
        return false;
    }

    /** What the teleport keeps from before it: the camera direction only, no speed in any direction. */
    static final Set<Relative> TELEPORT_KEEPS = EnumSet.of(Relative.X_ROT, Relative.Y_ROT);

    /** The furthest the ground glue may lower you (the most the search leaves you floating is about 1.6). */
    private static final double GLUE_MAX_DROP = 2.0;

    /**
     * Where Wither Impact actually puts the player.
     *
     * Like Hypixel: if you use it while standing on the ground and aren't
     * looking above the horizon, you stay glued to the floor instead of being
     * left floating just above it. In the air you just go 10 blocks along your
     * look direction.
     */
    static Vec3 findFinalDestination(ServerLevel level, ServerPlayer player) {
        // Checked before moving: were you standing on a block when you used it?
        boolean glued = isStandingOnBlock(player) && player.getXRot() >= 0.0f;
        Vec3 dest = findTeleportDestination(level, player);
        return glued ? settleOnGround(level, player, dest) : dest;
    }

    /**
     * Moves a standing spot down onto the ground just below it. Left unchanged
     * if the ground is further than GLUE_MAX_DROP (you teleported off a ledge),
     * or if there's water or lava in between: you must never be pulled down to
     * a far-off floor or to the bottom of a lake.
     */
    private static Vec3 settleOnGround(ServerLevel level, ServerPlayer player, Vec3 feet) {
        Vec3 landed = snapDown(level, player, feet, GLUE_MAX_DROP);
        double drop = feet.y - landed.y;
        if (drop >= GLUE_MAX_DROP - 1.0E-7) return feet; // no ground close enough
        if (drop > 1.0E-3) {
            AABB path = player.getDimensions(Pose.STANDING).makeBoundingBox(landed);
            path = new AABB(path.minX, landed.y, path.minZ, path.maxX, feet.y, path.maxZ).deflate(1.0E-4);
            if (level.containsAnyLiquid(path)) return feet;
        }
        return landed;
    }

    /**
     * Lowers a standing spot by up to {@code maxDrop} blocks, stopping exactly on
     * the first block surface below (vanilla's own collision maths, so there is
     * no gap at all between your feet and the floor).
     */
    private static Vec3 snapDown(ServerLevel level, ServerPlayer player, Vec3 feet, double maxDrop) {
        AABB box = player.getDimensions(Pose.STANDING).makeBoundingBox(feet);
        double moved = Shapes.collide(Direction.Axis.Y, box,
            level.getBlockCollisions(player, box.expandTowards(0, -maxDrop, 0)), -maxDrop);
        return feet.add(0, moved, 0);
    }

    // ---------------------------------------------------------------------
    // Wither Impact
    // ---------------------------------------------------------------------

    public static void doWitherImpact(ServerPlayer player) {
        ServerLevel level = player.level();
        ItemStack sword = player.getMainHandItem();

        Vec3 dest = findFinalDestination(level, player);
        double finalX = dest.x, finalY = dest.y, finalZ = dest.z;

        // Wither Shield: 8 absorption hearts and light regen for 5 seconds, nothing else.
        // Only when the previous shield has run out.
        // Absorption IV allows up to 8 hearts; we fill all 8 (16 HP), or keep
        // more if you already had it (e.g. from a golden apple).
        boolean shield = tryStartShield(player);
        if (shield) {
            float absorptionBefore = player.getAbsorptionAmount();
            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, (int) SHIELD_TICKS, 3, false, false));
            player.setAbsorptionAmount(Math.max(absorptionBefore, 16.0f)); // 8 hearts
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, (int) SHIELD_TICKS, 0, false, false));
        }

        // A mount would drag you back to its own position, so get off it first.
        if (player.isPassenger()) player.stopRiding();
        // Teleport with all your momentum cancelled and only the camera kept, so
        // walking, sprinting or falling never changes how far you end up going.
        player.teleportTo(level, finalX, finalY, finalZ, TELEPORT_KEEPS, 0.0f, 0.0f, true);
        // No fall damage from here until you next land on a block.
        player.resetFallDistance();
        NO_FALL.put(player.getUUID(), level.getGameTime());

        player.resetAttackStrengthTicker();

        if (shield) {
            // Ring in front of you, from where you landed, plus the zombie villager cure sound.
            spawnShieldRing(level, player);
            level.playSound(null, finalX, finalY, finalZ,
                SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.PLAYERS, 1.0f, 0.6984127f); // Hypixel's lower pitch (best guess)
        }

        // Ender pearl landing sound, same as vanilla.
        level.playSound(null, finalX, finalY, finalZ,
            SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1.0f, 1.0f);

        // (Explosion particles removed; the boom sound stays.)
        level.playSound(null, finalX, finalY, finalZ,
            SoundEvents.GENERIC_EXPLODE, SoundSource.MASTER, 2.0f, 0.8f);

        int sharpness = 0, smite = 0, bane = 0;
        for (var entry : sword.getEnchantments().entrySet()) {
            Holder<Enchantment> holder = entry.getKey();
            int lvl = entry.getIntValue();
            if (holder.is(Enchantments.SHARPNESS)) sharpness = lvl;
            else if (holder.is(Enchantments.SMITE)) smite = lvl;
            else if (holder.is(Enchantments.BANE_OF_ARTHROPODS)) bane = lvl;
        }
        // Sharpness: +SHARPNESS_PER_LEVEL to everything.
        // Smite / Bane: +TYPE_BONUS_PER_LEVEL against undead / arthropods.
        float totalDamage = ABILITY_BASE_DAMAGE * (1f + sharpness * SHARPNESS_PER_LEVEL);
        float smiteBonus = ABILITY_BASE_DAMAGE * smite * TYPE_BONUS_PER_LEVEL;
        float baneBonus = ABILITY_BASE_DAMAGE * bane * TYPE_BONUS_PER_LEVEL;

        // Hits everything within 8 blocks around you (a circle) and up to
        // 8 blocks above or below your feet.
        AABB box = new AABB(finalX - HIT_RADIUS, finalY - HIT_HEIGHT - 3, finalZ - HIT_RADIUS,
                            finalX + HIT_RADIUS, finalY + HIT_HEIGHT + 1, finalZ + HIT_RADIUS);
        for (Entity entity : level.getEntities(player, box)) {
            if (entity == player) continue;
            double dx = entity.getX() - finalX, dz = entity.getZ() - finalZ;
            if (dx * dx + dz * dz > HIT_RADIUS * HIT_RADIUS) continue;
            if (Math.abs(entity.getY() - finalY) > HIT_HEIGHT) continue;
            if (entity instanceof LivingEntity living) {
                float dmg = totalDamage;
                if (entity instanceof WitherBoss || entity instanceof WitherSkeleton) dmg *= 1.25f;
                if (living.typeHolder().is(EntityTypeTags.SENSITIVE_TO_SMITE)) dmg += smiteBonus;
                if (living.typeHolder().is(EntityTypeTags.SENSITIVE_TO_BANE_OF_ARTHROPODS)) dmg += baneBonus;
                if (living instanceof Mob) {
                    living.invulnerableTime = 0;
                }
                // Own damage type (behaves like magic) tagged no_knockback, so mobs stay put.
                DamageSource source = new DamageSource(
                    level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(WITHER_IMPACT_DAMAGE),
                    player, player);
                // Fire Aspect and Knockback deliberately don't apply to Wither Impact
                // (they still work on normal sword hits).
                living.hurtServer(level, source, dmg);
                if (living.isAlive()) aggro(living, player);
                // Looting needs nothing extra: kills are credited to you while
                // holding the sword, so its drop bonus applies automatically.
            }
        }
    }

    // ---------------------------------------------------------------------
    // +25% damage to Withers (called from LivingEntityMixin)
    // ---------------------------------------------------------------------

    public static float modifyIncomingDamage(LivingEntity target, DamageSource source, float amount) {
        if (!(target instanceof WitherBoss) && !(target instanceof WitherSkeleton)) return amount;
        if (!(source.getEntity() instanceof ServerPlayer player)) return amount;
        if (!isHyperion(player.getMainHandItem())) return amount;
        return amount * 1.25f;
    }
}
