package com.avatarawakens.korraforge.ability.water;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Undertow (Avatar Awakens original): aim at water (or at the ground, using a water bottle) to make a whirlpool,
 * radius 4, that drags enemies toward its middle and slows them for up to 8 s. Left click to burst it into a geyser
 * that launches everyone in it for 2 hearts. Cooldown 8 s.
 */
public class Undertow extends ActiveAbility {
    public static final String NAME = "Undertow";
    static final double SELECT_RANGE = 15;
    static final double RADIUS = 4;
    static final long DURATION = 8000;
    static final float DAMAGE = 4;
    static final double KNOCKBACK = 1.1;
    static final long COOLDOWN = 8000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.WATER, "Control: make a whirlpool that drags enemies in and slows them, then burst it into a geyser that launches them.",
                    "Tap sneak while looking at water (or at the ground, using a water bottle) to make a whirlpool. Left click to burst it into a geyser.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, Undertow.class)) return;
            BlockHitResult hit = Util.clip(player, SELECT_RANGE, ClipContext.Fluid.SOURCE_ONLY);
            if (hit.getType() == HitResult.Type.MISS) return;
            BlockPos pos = hit.getBlockPos();
            boolean bottle = false;
            if (!player.serverLevel().getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER)) {
                if (!WaterUtil.useWaterBottle(player)) {
                    player.displayClientMessage(Component.literal("Look at water, or carry a water bottle to make a whirlpool on the ground.")
                            .withStyle(ChatFormatting.GRAY), true);
                    return;
                }
                bottle = true;
            }
            AbilityManager.start(new Undertow(player, bp, Vec3.atCenterOf(pos).add(0, 0.6, 0), bottle));
            Util.sound(player.serverLevel(), Vec3.atCenterOf(pos), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, 1.0f, 1.0f);
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            Undertow u = AbilityManager.get(player, Undertow.class);
            if (u != null) u.erupted = true;
        }
    }

    private final Vec3 center;
    private final boolean fromBottle;
    boolean erupted;

    public Undertow(ServerPlayer player, BendingPlayer bp, Vec3 center, boolean fromBottle) {
        super(player, bp);
        this.center = center;
        this.fromBottle = fromBottle;
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        double radius = Scaling.of("Radius", RADIUS);
        if (erupted) {
            for (LivingEntity e : Util.livingAround(level, center, radius, player)) {
                if (e.position().distanceTo(center) > radius + 1) continue;
                Util.damage(e, player, DAMAGE);
                Util.setVelocity(e, new Vec3(0, Scaling.of("Knockback", KNOCKBACK), 0));
                e.clearFire();
            }
            for (double y = 0; y < 5; y += 0.5) {
                Util.particles(level, ParticleTypes.SPLASH, center.add(0, y, 0), 10, 0.6, 0.1);
                WaterUtil.showWater(level, BlockPos.containing(center.add(0, y, 0)), 400, player);
            }
            Util.sound(level, center, SoundEvents.GENERIC_SPLASH, 1.2f, 0.8f);
            return false;
        }
        if (elapsed() > DURATION || !stillBound(NAME)) return false;
        // A swirl of water and bubbles.
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(ticks * 15 + i * 60);
            double r = radius * (0.3 + 0.7 * ((ticks + i * 7) % 20) / 20.0);
            Util.particles(level, ParticleTypes.SPLASH, center.add(Math.cos(a) * r, 0, Math.sin(a) * r), 2, 0.05, 0.0);
            Util.particles(level, ParticleTypes.BUBBLE_POP, center.add(Math.cos(a) * r, 0.1, Math.sin(a) * r), 1, 0.05, 0.0);
        }
        for (LivingEntity e : Util.livingAround(level, center, radius, player)) {
            Vec3 d = center.subtract(e.position());
            d = new Vec3(d.x, 0, d.z);
            if (d.length() > radius) continue;
            Vec3 swirl = new Vec3(-d.z, 0, d.x).normalize().scale(0.08);
            Vec3 pull = d.lengthSqr() < 0.25 ? Vec3.ZERO : d.normalize().scale(0.15);
            Util.setVelocity(e, new Vec3(pull.x + swirl.x, e.getDeltaMovement().y, pull.z + swirl.z));
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 1));
        }
        if (ticks % 30 == 0) Util.sound(level, center, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, 0.8f, 1.0f);
        return true;
    }

    @Override
    public void onRemove() {
        bp.addCooldown(NAME, COOLDOWN);
        if (fromBottle) WaterReturn.start(player, bp, center);
    }
}
