package com.avatarawakens.korraforge.combo;

import com.avatarawakens.korraforge.ability.chi.ChiUtil;
import com.avatarawakens.korraforge.ability.chi.Strikes;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;

import static com.avatarawakens.korraforge.combo.Combo.Click.LEFT_CLICK;
import static com.avatarawakens.korraforge.combo.Combo.Click.LEFT_CLICK_ENTITY;

/** ProjectKorra's chi combos: Immobilize. */
final class ChiCombos {
    private ChiCombos() {}

    /** Freeze the creature you're looking at (within 5 blocks) for 3.5 s. Cooldown 15 s. */
    static final class Immobilize extends Combo {
        static final String NAME = "Immobilize";
        static final long DURATION = 3500;
        static final long COOLDOWN = 15_000;

        Immobilize() {
            super(NAME, Element.CHI, "Immobilizes the opponent for several seconds.",
                    "QuickStrike > SwiftKick > QuickStrike > QuickStrike (punching your target)",
                    s("QuickStrike", LEFT_CLICK), s("SwiftKick", LEFT_CLICK), s("QuickStrike", LEFT_CLICK), s("QuickStrike", LEFT_CLICK_ENTITY));
        }

        @Override
        public void start(ServerPlayer player, BendingPlayer bp) {
            LivingEntity target = Util.targetEntity(player, 5);
            if (target == null) return;
            long duration = Scaling.of("Duration", DURATION);
            AbilityManager.start(new Strikes.Paralyze.Paralyzed(player, bp, target, NAME, duration));
            if (target instanceof ServerPlayer victim) ChiUtil.block(victim, duration);
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), target.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1.0f, 0.4f);
        }
    }
}
