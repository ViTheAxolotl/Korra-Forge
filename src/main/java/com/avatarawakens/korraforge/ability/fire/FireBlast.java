package com.avatarawakens.korraforge.ability.fire;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.TempBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Ported from ProjectKorra's FireBlast.
 * Left click: a fireball (speed 20, range 20, damage 3, knockback 0.3, cooldown 1.5 s).
 * Hold sneak 3 s, then release: a charged blast that explodes for 2-4 damage within 4 blocks (cooldown 2 s).
 */
public class FireBlast extends ActiveAbility {
    public static final String NAME = "FireBlast";
    static final double SPEED = 20;
    static final double RANGE = 20;
    static final double COLLISION_RADIUS = 1.0;
    static final float DAMAGE = 4;
    static final double KNOCKBACK = 0.3;
    static final long COOLDOWN = 1500;

    static final long CHARGE_TIME = 3000;
    static final double CHARGED_COLLISION_RADIUS = 2;
    static final float CHARGED_MIN_DAMAGE = 4;
    static final float CHARGED_MAX_DAMAGE = 8;
    static final double CHARGED_DAMAGE_RADIUS = 4;
    static final long CHARGED_COOLDOWN = 4000;
    static final String CHARGED_COOLDOWN_KEY = NAME + ".Charged";

    static final long FIRE_DURATION = 4000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.FIRE, "Firebending's main shot: hurl a ball of fire that sets the target alight, or charge up an explosive blast that hits everyone nearby.",
                    "Left click to shoot a fireball. Hold sneak for 3 seconds, then release to fire a charged blast that explodes on impact.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || player.isInWater()) return;
            AbilityManager.start(new FireBlast(player, bp, false));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.getEyePosition(), SoundEvents.BLAZE_SHOOT, 0.6f, 1.2f);
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(CHARGED_COOLDOWN_KEY) || player.isInWater()) return;
            if (AbilityManager.has(player, Charging.class)) return;
            AbilityManager.start(new Charging(player, bp));
        }
    }

    /** Holding sneak to charge; releasing after CHARGE_TIME fires a charged blast. */
    public static class Charging extends ActiveAbility {
        Charging(ServerPlayer player, BendingPlayer bp) {
            super(player, bp);
        }

        @Override
        public String name() { return NAME; }

        @Override
        public boolean tick() {
            var bound = bp.getBoundAbility(player);
            if (bound == null || !NAME.equals(bound.name) || player.isInWater()) return false;
            boolean charged = elapsed() >= Scaling.of("ChargeTime", CHARGE_TIME);
            if (!player.isShiftKeyDown()) {
                if (charged) {
                    AbilityManager.start(new FireBlast(player, bp, true));
                    bp.addCooldown(CHARGED_COOLDOWN_KEY, CHARGED_COOLDOWN);
                    Util.sound(level, player.getEyePosition(), SoundEvents.GHAST_SHOOT, 0.8f, 0.9f);
                }
                return false;
            }
            Vec3 hand = player.getEyePosition().add(player.getLookAngle().scale(1.2)).add(0, -0.3, 0);
            Util.particles(level, ParticleTypes.FLAME, hand, charged ? 6 : 2, charged ? 0.25 : 0.1, 0.01);
            if (charged && ticks % 10 == 0) Util.particles(level, ParticleTypes.LARGE_SMOKE, hand, 1, 0.1, 0.0);
            return true;
        }
    }

    private final boolean charged;
    private final Vec3 origin;
    private final Vec3 direction;
    private Vec3 location;
    private final double range;
    private final float damage;
    private final double particleChance;
    private final int burnSeconds;

    public FireBlast(ServerPlayer player, BendingPlayer bp, boolean charged) {
        this(player, bp, charged, player.getEyePosition(), player.getLookAngle(), Scaling.of("Range", RANGE), DAMAGE, 1.0, 0);
    }

    /** A plain fireball with custom settings, used by FireBurst. */
    public FireBlast(ServerPlayer player, BendingPlayer bp, Vec3 origin, Vec3 direction, double range, float damage,
                     double particleChance, int burnSeconds) {
        this(player, bp, false, origin, direction, range, damage, particleChance, burnSeconds);
    }

    private FireBlast(ServerPlayer player, BendingPlayer bp, boolean charged, Vec3 origin, Vec3 direction, double range,
                      float damage, double particleChance, int burnSeconds) {
        super(player, bp);
        this.charged = charged;
        this.origin = origin;
        this.location = origin;
        this.direction = direction.normalize();
        this.range = range;
        this.damage = damage;
        this.particleChance = particleChance;
        this.burnSeconds = burnSeconds;
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        double step = Scaling.of("Speed", SPEED) / 20.0;
        double radius = charged ? CHARGED_COLLISION_RADIUS : COLLISION_RADIUS;
        for (double moved = 0; moved < step; moved += 0.5) {
            Vec3 prev = location;
            location = location.add(direction.scale(0.5));
            if (location.distanceToSqr(origin) > range * range) {
                if (charged) explode();
                return false;
            }
            BlockPos pos = BlockPos.containing(location);
            if (level.getFluidState(pos).is(FluidTags.WATER)) {
                Util.particles(level, ParticleTypes.CLOUD, location, 6, 0.2, 0.02);
                Util.sound(level, location, SoundEvents.FIRE_EXTINGUISH, 0.5f, 1.0f);
                return false;
            }
            if (Util.isSolid(level, pos)) {
                if (charged) explode();
                else ignite(BlockPos.containing(prev));
                return false;
            }
            List<LivingEntity> hit = Util.livingAround(level, location, radius - 0.5, player);
            if (!hit.isEmpty()) {
                if (charged) {
                    explode();
                } else {
                    LivingEntity target = hit.get(0);
                    Util.damage(target, player, damage);
                    if (burnSeconds > 0) com.avatarawakens.korraforge.core.Util.ignite(target, burnSeconds);
                    target.push(direction.x * Scaling.of("Knockback", KNOCKBACK), 0.1, direction.z * Scaling.of("Knockback", KNOCKBACK));
                    target.hurtMarked = true;
                }
                return false;
            }
        }
        if (charged) {
            Util.particles(level, ParticleTypes.FLAME, location, 14, 0.45, 0.01);
            Util.particles(level, ParticleTypes.SMOKE, location, 4, 0.45, 0.0);
        } else if (particleChance >= 1.0 || level.random.nextDouble() < particleChance) {
            Util.particles(level, ParticleTypes.FLAME, location, 6, 0.275, 0.0);
            Util.particles(level, ParticleTypes.SMOKE, location, 3, 0.3, 0.0);
        }
        return true;
    }

    /** Place a short-lived fire where the blast lands, like PK's temporary fire. */
    private void ignite(BlockPos pos) {
        if (level.getBlockState(pos).isAir() && BaseFireBlock.canBePlacedAt(level, pos, Direction.UP)) {
            TempBlocks.place(level, pos, BaseFireBlock.getState(level, pos), FIRE_DURATION, player);
        }
    }

    private void explode() {
        // Visual explosion only: no block damage, so bending can't grief builds.
        level.explode(player, location.x, location.y, location.z, 1.0f, Level.ExplosionInteraction.NONE);
        for (LivingEntity e : Util.livingAround(level, location, CHARGED_DAMAGE_RADIUS, player)) {
            double d = e.getBoundingBox().getCenter().distanceTo(location);
            float dmg = (float) Math.max(CHARGED_MIN_DAMAGE, CHARGED_MAX_DAMAGE * (1 - d / CHARGED_DAMAGE_RADIUS));
            Util.damage(e, player, dmg);
        }
    }
}
