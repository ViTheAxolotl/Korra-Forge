package com.avatarawakens.korraforge.ability.dual;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Scalding Cloud (Water + Fire, dual): left click to boil a cloud of steam around you (radius 4) for 6 seconds. Everyone
 * else inside is scalded every half second and blinded. It follows you. Cooldown 16 s.
 */
public class ScaldingCloud extends ActiveAbility {
    public static final String NAME = "ScaldingCloud";
    static final double DAMAGE = 1.5;
    static final double RADIUS = 4;
    static final long DURATION = 6000;
    static final long COOLDOWN = 16_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.WATER, Element.FIRE, "Steam (Water + Fire): boil a cloud of steam around you that scalds and blinds everyone inside.",
                    "Left click. The cloud follows you for 6 seconds and doesn't hurt you.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            AbilityManager.start(new ScaldingCloud(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.FIRE_EXTINGUISH, 1.4f, 0.5f);
        }
    }

    public ScaldingCloud(ServerPlayer player, BendingPlayer bp) { super(player, bp); }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (elapsed() > Scaling.of("Duration", DURATION)) return false;
        double radius = Scaling.of("Radius", RADIUS);
        Vec3 c = player.position().add(0, 1.0, 0);
        Util.particles(level, ParticleTypes.CLOUD, c, 10, radius * 0.45, 0.01);
        Util.particles(level, ParticleTypes.WHITE_ASH, c, 6, radius * 0.5, 0.01);
        if (ticks % 10 == 0) {
            for (LivingEntity e : Dual.around(level, player, c, radius)) {
                Util.damage(e, player, (float) Scaling.of("Damage", DAMAGE));
                e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, true));
            }
        }
        if (ticks % 30 == 0) Util.sound(level, c, SoundEvents.FIRE_EXTINGUISH, 0.5f, 0.7f);
        return true;
    }
}
