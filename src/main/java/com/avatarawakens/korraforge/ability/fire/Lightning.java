package com.avatarawakens.korraforge.ability.fire;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Generate lightning and shoot it. Ported from ProjectKorra's Lightning: hold sneak 2.5 s until sparks gather,
 * then release sneak to fire. Range 20, damage 4, 20% chance to stun for 1.5 s, cooldown 0.5 s.
 * Hits can arc on to another creature within 6 blocks (50% chance, up to 2 arcs). Lightning that strikes water
 * spreads to up to 4 creatures standing in water nearby, and can hit you too if you're in the water.
 * Redirection isn't ported yet.
 */
public class Lightning extends ActiveAbility {
    public static final String NAME = "Lightning";
    static final float DAMAGE = 8;
    static final double RANGE = 20;
    static final long CHARGE_TIME = 2500;
    static final long COOLDOWN = 4000;
    static final double STUN_CHANCE = 0.20;
    static final int STUN_TICKS = 30;
    static final double MAX_ARC_ANGLE = 2.5;
    static final double CHAIN_RANGE = 6;
    static final double CHAIN_CHANCE = 0.5;
    static final int MAX_CHAINS = 2;
    static final int WATER_ARCS = 4;
    static final double WATER_ARC_RANGE = 8;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.LIGHTNING, "Heavy hit: charge lightning and release it for big damage that can stun and arc between enemies.",
                    "Hold sneak until sparks appear around you, then release sneak to send lightning where you're looking. Letting go early cancels it.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, Lightning.class)) return;
            AbilityManager.start(new Lightning(player, bp));
        }
    }

    public Lightning(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!stillBound(NAME)) return false;
        boolean charged = elapsed() >= Scaling.of("ChargeTime", CHARGE_TIME);
        if (!player.isShiftKeyDown()) {
            if (charged) strike();
            return false;
        }
        Vec3 hand = player.getEyePosition().add(player.getLookAngle().scale(0.8)).add(0, -0.3, 0);
        if (charged) {
            Util.particles(level, ParticleTypes.ELECTRIC_SPARK, hand, 4, 0.25, 0.05);
            if (ticks % 10 == 0) Util.sound(level, hand, SoundEvents.BEEHIVE_WORK, 0.3f, 2.0f);
        } else if (ticks % 4 == 0) {
            Util.particles(level, ParticleTypes.SMOKE, hand, 1, 0.1, 0.0);
        }
        return true;
    }

    private void strike() {
        bp.addCooldown(NAME, COOLDOWN);
        Set<Integer> hit = new HashSet<>();
        Vec3 dir = player.getLookAngle();
        Vec3 pos = player.getEyePosition().add(dir.scale(0.6));
        Vec3 start = pos;
        Vec3 end = null;
        boolean hitWater = false;
        List<LivingEntity> struck = new ArrayList<>();
        var random = level.random;
        for (double d = 0; d < Scaling.of("Range", RANGE); d += 0.5) {
            // A jagged bolt: wiggle a little off the aimed line at every step.
            double a = Math.toRadians(MAX_ARC_ANGLE * 4);
            Vec3 jitter = new Vec3((random.nextDouble() - 0.5) * a, (random.nextDouble() - 0.5) * a, (random.nextDouble() - 0.5) * a);
            pos = pos.add(dir.add(jitter).normalize().scale(0.5));
            BlockPos bpos = BlockPos.containing(pos);
            Util.particles(level, ParticleTypes.ELECTRIC_SPARK, pos, 2, 0.03, 0.0);
            if (level.getFluidState(bpos).is(FluidTags.WATER)) {
                hitWater = true;
                end = pos;
                break;
            }
            if (Util.isSolid(level, bpos)) {
                end = pos;
                break;
            }
            for (LivingEntity e : Util.livingAround(level, pos, 0.7, player)) {
                if (hit.add(e.getId())) struck.add(e);
            }
            if (!struck.isEmpty()) {
                end = pos;
                break;
            }
        }
        if (end == null) end = pos;
        Util.sound(level, start, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.5f, 1.8f);
        Util.sound(level, end, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.0f, 1.2f);

        // Chain arcs from the creatures it hit.
        List<LivingEntity> all = new ArrayList<>(struck);
        int chains = 0;
        for (int i = 0; i < all.size() && chains < MAX_CHAINS; i++) {
            if (random.nextDouble() >= CHAIN_CHANCE) continue;
            LivingEntity from = all.get(i);
            for (LivingEntity next : level.getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(CHAIN_RANGE),
                    e -> e != player && e.isAlive() && !e.isSpectator())) {
                if (hit.add(next.getId())) {
                    arc(from.position().add(0, from.getBbHeight() / 2, 0), next.position().add(0, next.getBbHeight() / 2, 0));
                    all.add(next);
                    chains++;
                    break;
                }
            }
        }
        // Water conducts it to whoever stands in it nearby, possibly including you.
        if (hitWater) {
            int arcs = 0;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(end, end).inflate(WATER_ARC_RANGE),
                    e -> e.isAlive() && !e.isSpectator() && e.isInWater())) {
                if (arcs >= WATER_ARCS) break;
                if (!hit.add(e.getId())) continue;
                arc(end, e.position().add(0, 0.5, 0));
                all.add(e);
                arcs++;
            }
        }
        for (LivingEntity e : all) zap(e);
    }

    private void zap(LivingEntity e) {
        if (e == player) {
            player.hurt(player.damageSources().lightningBolt(), DAMAGE);
        } else {
            Util.damage(e, player, DAMAGE);
        }
        Util.particles(level, ParticleTypes.ELECTRIC_SPARK, e.position().add(0, e.getBbHeight() / 2, 0), 15, 0.3, 0.1);
        if (level.random.nextDouble() < STUN_CHANCE) {
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, STUN_TICKS, 127, false, false));
            e.addEffect(new MobEffectInstance(MobEffects.JUMP, STUN_TICKS, 128, false, false));
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, STUN_TICKS, 127, false, false));
            Util.setVelocity(e, Vec3.ZERO);
        }
    }

    private void arc(Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        double len = d.length();
        for (double t = 0; t < len; t += 0.4) {
            Vec3 p = from.add(d.scale(t / len)).add((level.random.nextDouble() - 0.5) * 0.3, (level.random.nextDouble() - 0.5) * 0.3,
                    (level.random.nextDouble() - 0.5) * 0.3);
            Util.particles(level, ParticleTypes.ELECTRIC_SPARK, p, 1, 0.02, 0.0);
        }
    }
}
