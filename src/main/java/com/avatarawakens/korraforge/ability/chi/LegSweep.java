package com.avatarawakens.korraforge.ability.chi;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/**
 * LegSweep (Avatar Awakens original): hit an enemy with LegSweep selected to kick their legs out from under them.
 * 1 heart, heavy Slowness (III) and Weakness for 3 s so they can't run or hit back hard. Cooldown 8 s.
 */
public class LegSweep extends Ability {
    public static final String NAME = "LegSweep";
    static final float DAMAGE = 2;
    static final int DURATION_TICKS = 60;
    static final long COOLDOWN = 8000;

    public static class Def extends LegSweep {}

    public LegSweep() {
        super(NAME, Element.CHI, "Setup: sweep an enemy's legs so they can barely move or fight back for a few seconds. Follow up with your strikes.",
                "Punch a creature or player with LegSweep selected.");
    }

    @Override
    public void onHitEntity(ServerPlayer player, BendingPlayer bp, LivingEntity target) {
        if (bp.isOnCooldown(NAME)) return;
        Util.damage(target, player, DAMAGE);
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, DURATION_TICKS, 2));
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, DURATION_TICKS, 0));
        Util.particles(player.serverLevel(), ParticleTypes.SWEEP_ATTACK, target.position().add(0, 0.3, 0), 1, 0.0, 0.0);
        Util.sound(player.serverLevel(), target.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.8f);
        bp.addCooldown(NAME, COOLDOWN);
    }
}
