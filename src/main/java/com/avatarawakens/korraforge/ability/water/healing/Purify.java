package com.avatarawakens.korraforge.ability.water.healing;

import com.avatarawakens.korraforge.ability.water.WaterUtil;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/**
 * Purify (Avatar Awakens, Healing, unlocks at level 15): tap sneak to wash away poison, wither, slowness, weakness,
 * mining fatigue, blindness, nausea and hunger, and put out fire, on the player you're looking at (within 10 blocks)
 * or on yourself. Needs water access. Cooldown 8 s.
 */
public class Purify extends Ability {
    public static final String NAME = "Purify";
    static final double RANGE = 10;
    static final long COOLDOWN = 8000;
    static final MobEffect[] CLEANSED = {MobEffects.POISON, MobEffects.WITHER, MobEffects.MOVEMENT_SLOWDOWN, MobEffects.WEAKNESS,
            MobEffects.DIG_SLOWDOWN, MobEffects.BLINDNESS, MobEffects.CONFUSION, MobEffects.HUNGER, MobEffects.DARKNESS};

    public static class Def extends Purify {}

    public Purify() {
        super(NAME, SubElement.HEALING, "Support: wash away poison, wither, slowness, blindness and other harmful effects, and put out fire, on a friend or yourself.",
                "Look at a player and tap sneak to cleanse them, or tap sneak looking anywhere else to cleanse yourself. Needs water access.");
    }

    @Override
    public void onSneak(ServerPlayer player, BendingPlayer bp) {
        if (bp.isOnCooldown(NAME)) return;
        if (!WaterUtil.hasWaterAccess(player, 8)) {
            player.displayClientMessage(Component.literal("You need water nearby, rain, or a water bottle.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        LivingEntity aimed = Util.targetEntity(player, RANGE);
        // A Hollow Shade: wash the darkness out of it (it becomes a gentle spirit).
        if (aimed instanceof com.avatarawakens.korraforge.spirit.HollowShade shade && !shade.isCalm()) {
            shade.soothe(player);
            Util.particles(player.serverLevel(), ParticleTypes.SPLASH, shade.position().add(0, 1, 0), 40, 0.4, 0.1);
            bp.addCooldown(NAME, COOLDOWN);
            return;
        }
        LivingEntity target = aimed instanceof ServerPlayer ? aimed : player;
        for (MobEffect e : CLEANSED) target.removeEffect(e);
        target.clearFire();
        var level = player.serverLevel();
        Util.particles(level, ParticleTypes.SPLASH, target.position().add(0, 1, 0), 40, 0.4, 0.1);
        Util.particles(level, ParticleTypes.HAPPY_VILLAGER, target.position().add(0, 1, 0), 8, 0.4, 0.0);
        Util.sound(level, target.position(), SoundEvents.BREWING_STAND_BREW, 0.6f, 1.5f);
        player.displayClientMessage(Component.literal(target == player ? "You feel cleansed." : "You cleansed " + target.getName().getString() + ".")
                .withStyle(ChatFormatting.AQUA), true);
        bp.addCooldown(NAME, COOLDOWN);
    }
}
