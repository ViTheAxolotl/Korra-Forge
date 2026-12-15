package com.avatarawakens.korraforge.ability.air;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Pull the air out of a target's lungs. Ported from ProjectKorra's Suffocate: range 20, 0.5 s charge,
 * slowness after 0.5 s, blindness after 2 s, 2 damage every second after 2 s, cooldown 6.5 s.
 * You have to keep aiming within 5 blocks of the target and keep holding sneak.
 */
public class Suffocate extends ActiveAbility {
    public static final String NAME = "Suffocate";
    static final double RANGE = 20;
    static final long CHARGE_TIME = 500;
    static final long COOLDOWN = 10_000;
    static final float DAMAGE = 2;
    static final long DAMAGE_DELAY = 2000;
    static final long DAMAGE_INTERVAL = 1000;
    static final long SLOW_DELAY = 500;
    static final long BLIND_DELAY = 2000;
    static final double AIM_RADIUS = 5;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.AIR, "Control: steal a target's air, slowing, blinding and slowly choking them while you hold it.",
                    "Look at a target and hold sneak. Keep aiming at them to keep choking them; release sneak to stop.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, Suffocate.class)) return;
            LivingEntity target = Util.targetEntity(player, Scaling.of("Range", RANGE));
            if (target != null) AbilityManager.start(new Suffocate(player, bp, target));
        }
    }

    private final LivingEntity target;
    private long lastDamage;

    public Suffocate(ServerPlayer player, BendingPlayer bp, LivingEntity target) {
        super(player, bp);
        this.target = target;
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!player.isShiftKeyDown() || !stillBound(NAME)) return false;
        if (!target.isAlive() || target.level() != level) return false;
        Vec3 eye = player.getEyePosition();
        Vec3 head = target.getEyePosition();
        double dist = eye.distanceTo(head);
        if (dist > Scaling.of("Range", RANGE)) return false;
        // Must keep aiming near the target.
        Vec3 aim = eye.add(player.getLookAngle().scale(dist));
        if (aim.distanceTo(head) > AIM_RADIUS) return false;

        long t = elapsed();
        if (t < Scaling.of("ChargeTime", CHARGE_TIME)) return true;
        if (t >= SLOW_DELAY) target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 0, false, false));
        if (t >= BLIND_DELAY) target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
        if (t >= DAMAGE_DELAY && System.currentTimeMillis() - lastDamage >= DAMAGE_INTERVAL) {
            lastDamage = System.currentTimeMillis();
            Util.damage(target, player, DAMAGE);
        }
        double a = Math.toRadians(ticks * 25 % 360);
        Util.particles(level, ParticleTypes.CLOUD, head.add(Math.cos(a) * 0.8, 0.1, Math.sin(a) * 0.8), 1, 0.02, 0.0);
        Util.particles(level, ParticleTypes.CLOUD, head.add(-Math.cos(a) * 0.8, -0.1, -Math.sin(a) * 0.8), 1, 0.02, 0.0);
        return true;
    }

    @Override
    public void onRemove() {
        bp.addCooldown(NAME, COOLDOWN);
    }
}
