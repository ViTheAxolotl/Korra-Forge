package com.avatarawakens.korraforge.core;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;

import java.util.List;

public final class Util {
    private Util() {}

    // ---- block categories ----

    /**
     * Blocks earthbenders can move. Ores are left out on purpose: bending them would delete them (tunnels) or
     * duplicate them (pillars, boulders). Metalbenders still get their metal out with Extraction.
     */
    public static boolean isEarth(BlockState s) {
        if (isOre(s)) return false;
        return s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SAND)
                || s.is(BlockTags.TERRACOTTA) || s.is(Tags.Blocks.SANDSTONE) || s.is(Tags.Blocks.STONE)
                || s.is(Tags.Blocks.COBBLESTONE) || s.is(Tags.Blocks.GRAVEL) || s.is(Tags.Blocks.SAND)
                || s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY) || s.is(Blocks.COBBLESTONE) || s.is(Blocks.MOSSY_COBBLESTONE)
                || s.is(Blocks.DIRT_PATH) || s.is(Blocks.FARMLAND) || s.is(Blocks.MUD) || s.is(Blocks.PACKED_MUD)
                || s.is(Blocks.CALCITE) || s.is(Blocks.DRIPSTONE_BLOCK) || s.is(Blocks.SMOOTH_BASALT)
                // The Nether: netherrack, basalt and blackstone (BASE_STONE_NETHER), the nylium "grass" on netherrack,
                // and soul sand and soil. The End: end stone.
                || s.is(BlockTags.BASE_STONE_NETHER) || s.is(BlockTags.NYLIUM)
                || s.is(Blocks.NETHERRACK) || s.is(Blocks.BLACKSTONE) || s.is(Blocks.BASALT)
                || s.is(Blocks.SOUL_SAND) || s.is(Blocks.SOUL_SOIL) || s.is(Blocks.END_STONE);
    }

    /** Ore blocks (Forge's ores tag, plus modded blocks named "..._ore"). */
    public static boolean isOre(BlockState s) {
        if (s.is(Tags.Blocks.ORES)) return true;
        // Gilded blackstone drops gold, so it counts as an ore (not bendable, so it can't be duplicated).
        if (s.is(Blocks.GILDED_BLACKSTONE) || s.is(Blocks.ANCIENT_DEBRIS)) return true;
        var key = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(s.getBlock());
        return key != null && (key.getPath().endsWith("_ore") || key.getPath().contains("_ore_"));
    }

    /** Ground an earthbender can stand on and feel: earth, plus ores (standing on them doesn't move them). */
    public static boolean isEarthGround(BlockState s) {
        return isEarth(s) || isOre(s);
    }

    /**
     * The earth an entity is standing on, checking under every corner of its feet (so standing on an edge still
     * counts) and up to about a block below. Null if none of it is earth.
     */
    public static BlockState earthUnder(ServerLevel level, Entity e) {
        return under(level, e, Util::isEarthGround);
    }

    /**
     * Anything an earthbender can land on safely: their bendable earth and ores, plus every other rock or earth
     * type block, vanilla or modded (anything mined with a pickaxe or shovel: stone bricks, slabs, stairs, deepslate,
     * tuff, basalt, blackstone, netherrack, end stone, obsidian, metal blocks), and pointed dripstone.
     */
    public static boolean isEarthFooting(BlockState s) {
        return isEarthGround(s) || s.is(BlockTags.MINEABLE_WITH_PICKAXE) || s.is(BlockTags.MINEABLE_WITH_SHOVEL)
                || s.is(Blocks.POINTED_DRIPSTONE) || s.is(Blocks.DRIPSTONE_BLOCK);
    }

    /** Like earthUnder, but for safe landings (see isEarthFooting). Null if there's none under you. */
    public static BlockState footingUnder(ServerLevel level, Entity e) {
        BlockState on = level.getBlockState(e.getOnPos());
        if (isEarthFooting(on)) return on;
        return under(level, e, Util::isEarthFooting);
    }

    private static BlockState under(ServerLevel level, Entity e, java.util.function.Predicate<BlockState> test) {
        AABB box = e.getBoundingBox();
        double[] xs = {box.minX + 0.01, (box.minX + box.maxX) / 2, box.maxX - 0.01};
        double[] zs = {box.minZ + 0.01, (box.minZ + box.maxZ) / 2, box.maxZ - 0.01};
        for (double dy : new double[]{0.01, 0.6, 1.2}) {
            int y = (int) Math.floor(box.minY - dy);
            for (double x : xs) {
                for (double z : zs) {
                    BlockState s = level.getBlockState(new BlockPos((int) Math.floor(x), y, (int) Math.floor(z)));
                    if (test.test(s)) return s;
                }
            }
        }
        return null;
    }

    public static boolean isWaterSource(ServerLevel level, BlockPos pos) {
        var fluid = level.getFluidState(pos);
        return fluid.is(FluidTags.WATER) && fluid.isSource();
    }

    public static boolean isSolid(ServerLevel level, BlockPos pos) {
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    // ---- targeting ----

    public static BlockHitResult clip(ServerPlayer p, double range, ClipContext.Fluid fluid) {
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(p.getLookAngle().scale(range));
        // COLLIDER looks through tall grass, flowers and other plants to the ground behind them.
        return p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, fluid, p));
    }

    /** Point the player is aiming at: the first living entity, else the first block, else the end of the range. */
    public static Vec3 targetPoint(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(p.getLookAngle().scale(range));
        BlockHitResult block = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 blockEnd = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        AABB box = p.getBoundingBox().expandTowards(blockEnd.subtract(eye)).inflate(1.0);
        EntityHitResult ent = ProjectileUtil.getEntityHitResult(p.level(), p, eye, blockEnd, box,
                e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator() && e != p);
        if (ent != null) return ent.getEntity().getBoundingBox().getCenter();
        return blockEnd;
    }

    /** The living entity the player is aiming at within range, or null. */
    public static LivingEntity targetEntity(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(p.getLookAngle().scale(range));
        BlockHitResult block = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 blockEnd = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        AABB box = p.getBoundingBox().expandTowards(blockEnd.subtract(eye)).inflate(1.0);
        EntityHitResult ent = ProjectileUtil.getEntityHitResult(p.level(), p, eye, blockEnd, box,
                e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator() && e != p);
        return ent != null ? (LivingEntity) ent.getEntity() : null;
    }

    /** Height of the first solid block below pos (searching down to maxDepth), or Integer.MIN_VALUE if none. */
    public static int groundBelow(ServerLevel level, BlockPos pos, int maxDepth) {
        for (int i = 0; i <= maxDepth; i++) {
            BlockPos p = pos.below(i);
            if (isSolid(level, p)) return p.getY();
        }
        return Integer.MIN_VALUE;
    }

    /** Height of the first water block below pos (searching down to maxDepth), or Integer.MIN_VALUE if none or ground first. */
    public static int waterBelow(ServerLevel level, BlockPos pos, int maxDepth) {
        for (int i = 0; i <= maxDepth; i++) {
            BlockPos p = pos.below(i);
            if (level.getFluidState(p).is(FluidTags.WATER)) return p.getY();
            if (isSolid(level, p)) return Integer.MIN_VALUE;
        }
        return Integer.MIN_VALUE;
    }

    /** A direction rotated around the vertical axis by the given angle in degrees. */
    public static Vec3 rotateY(Vec3 v, double degrees) {
        double r = Math.toRadians(degrees), c = Math.cos(r), s = Math.sin(r);
        return new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
    }

    // ---- entities ----

    public static List<LivingEntity> livingAround(ServerLevel level, Vec3 pos, double radius, Entity exclude) {
        AABB box = new AABB(pos, pos).inflate(radius + 2);
        return level.getEntitiesOfClass(LivingEntity.class, box, e -> e != exclude && e.isAlive() && !e.isSpectator()
                && e.getBoundingBox().inflate(radius).contains(pos));
    }

    /**
     * True if the entity is a pet or mount that belongs to this player: a tamed wolf, cat or parrot, a spirit
     * companion, a tamed horse or one of our mounts. Their own bending never hurts them.
     */
    public static boolean isOwnPet(Entity target, Entity owner) {
        if (target == null || owner == null || target == owner) return false;
        java.util.UUID id = owner.getUUID();
        if (target instanceof net.minecraft.world.entity.OwnableEntity o && id.equals(o.getOwnerUUID())) return true;
        if (target instanceof net.minecraft.world.entity.animal.horse.AbstractHorse h && id.equals(h.getOwnerUUID())) return true;
        return target instanceof com.avatarawakens.korraforge.mount.BendingMount m && m.isTamed() && id.equals(m.getOwnerUUID());
    }

    /** Sets a creature on fire from the current bending move, unless it is the bender's own pet or mount. */
    public static void ignite(Entity target, int seconds) {
        if (isOwnPet(target, Scaling.currentPlayer())) return;
        if (com.avatarawakens.korraforge.team.Teams.friendly(Scaling.currentPlayer(), target)) return;   // 2.15.0
        target.setSecondsOnFire(seconds);
    }

    public static void setVelocity(Entity e, Vec3 v) {
        // 2.15.0: a bending move doesn't knock back the bender's teammates (or their pets, mounts and summons).
        ServerPlayer caster = Scaling.currentPlayer();
        if (caster != null && e != caster && com.avatarawakens.korraforge.team.Teams.friendly(caster, e)) return;
        e.setDeltaMovement(v);
        e.hurtMarked = true;
    }

    public static void damage(LivingEntity target, ServerPlayer source, float amount) {
        if (amount <= 0) return;
        if (blueFire()) amount *= BendingPlayer.BLUE_FIRE_DAMAGE_FACTOR;
        amount *= (float) Scaling.factor("Damage");
        // Remember which element this hit was: if it kills, that element gets the XP.
        Ability used = Scaling.currentAbility();
        if (used != null) BendingData.get(source).noteElement(used.element);
        // Chi against bending mobs (1.1.0): +30% damage, and the hit blocks the mob's bending for 4 s.
        if (target instanceof com.avatarawakens.korraforge.mob.BenderMob mob) {
            Ability a = Scaling.currentAbility();
            if (a != null && a.element == Element.CHI) {
                amount *= 1.3f;
                mob.chiBlock(4000);
            }
        }
        target.hurt(source.damageSources().playerAttack(source), amount);
    }

    // ---- effects ----

    public static void particles(ServerLevel level, ParticleOptions type, Vec3 pos, int count, double spread, double speed) {
        if (type == net.minecraft.core.particles.ParticleTypes.FLAME && blueFire()) type = net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME;
        level.sendParticles(type, pos.x, pos.y, pos.z, count, spread, spread, spread, speed);
    }

    public static void sound(ServerLevel level, Vec3 pos, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** True while a fire ability of a blue-fire bender is running: its damage is boosted and its flames are blue. */
    private static boolean blueFire() {
        ActiveAbility a = AbilityManager.current();
        if (a == null) return false;
        Ability def = Abilities.get(a.name());
        return def != null && def.element == Element.FIRE && a.bp.hasSubElement(SubElement.BLUE_FIRE);
    }

    public static double angleBetween(Vec3 a, Vec3 b) {
        double d = a.normalize().dot(b.normalize());
        return Math.acos(Math.max(-1.0, Math.min(1.0, d)));
    }
}
