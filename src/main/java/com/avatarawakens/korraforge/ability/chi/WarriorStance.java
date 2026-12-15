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
 * An aggressive stance. Ported from ProjectKorra's WarriorStance: Strength I, but you take more damage
 * (PK applies Resistance -3, which works out to 40% more damage taken). Left click to toggle; replaces AcrobatStance.
 */
public class WarriorStance extends ActiveAbility {
    public static final String NAME = "WarriorStance";
    static final int STRENGTH_AMPLIFIER = 0;
    public static final float DAMAGE_TAKEN_MULTIPLIER = 1.4f;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.CHI, "Stance: hit harder, but take more damage.",
                    "Left click to enter the stance, left click again to leave it.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            WarriorStance existing = AbilityManager.get(player, WarriorStance.class);
            if (existing != null) {
                AbilityManager.remove(existing);
                return;
            }
            AbilityManager.removeIf(player, AcrobatStance.class);
            AbilityManager.start(new WarriorStance(player, bp));
            Util.sound(player.serverLevel(), player.position(), SoundEvents.ARMOR_EQUIP_IRON, 0.8f, 0.8f);
        }
    }

    public WarriorStance(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 15, STRENGTH_AMPLIFIER, true, false));
        if (ticks % 20 == 0) Util.particles(level, ParticleTypes.ANGRY_VILLAGER, player.position().add(0, 2.2, 0), 1, 0.1, 0.0);
        return true;
    }

    @Override
    public void onRemove() {
        player.removeEffect(MobEffects.DAMAGE_BOOST);
    }
}
