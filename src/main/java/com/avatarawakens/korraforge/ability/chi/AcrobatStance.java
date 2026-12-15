package com.avatarawakens.korraforge.ability.chi;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * A light, quick stance. Ported from ProjectKorra's AcrobatStance: Speed III and Jump Boost III while active,
 * and +3% chance to chiblock. Left click to toggle; replaces WarriorStance.
 */
public class AcrobatStance extends ActiveAbility {
    public static final String NAME = "AcrobatStance";
    static final int SPEED_AMPLIFIER = 2;
    static final int JUMP_AMPLIFIER = 2;
    static final double CHI_BLOCK_BOOST = 3;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.CHI, "Stance: run faster, jump higher, and block chi more often.",
                    "Left click to enter the stance, left click again to leave it.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            AcrobatStance existing = AbilityManager.get(player, AcrobatStance.class);
            if (existing != null) {
                AbilityManager.remove(existing);
                return;
            }
            AbilityManager.removeIf(player, WarriorStance.class);
            AbilityManager.start(new AcrobatStance(player, bp));
            Util.sound(player.serverLevel(), player.position(), SoundEvents.ARMOR_EQUIP_LEATHER, 0.8f, 1.4f);
        }
    }

    public AcrobatStance(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 15, SPEED_AMPLIFIER, true, false));
        player.addEffect(new MobEffectInstance(MobEffects.JUMP, 15, JUMP_AMPLIFIER, true, false));
        if (ticks % 20 == 0) Util.particles(level, ParticleTypes.CRIT, player.position().add(0, 0.2, 0), 3, 0.3, 0.0);
        return true;
    }

    @Override
    public void onRemove() {
        player.removeEffect(MobEffects.MOVEMENT_SPEED);
        player.removeEffect(MobEffects.JUMP);
    }
}
