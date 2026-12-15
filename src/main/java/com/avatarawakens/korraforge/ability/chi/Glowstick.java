package com.avatarawakens.korraforge.ability.chi;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.ThrownLight;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

/**
 * Glowstick (Avatar Awakens utility, unlocks at level 8): throw a glowstick that lights the spot where it lands for
 * 5 minutes, in the air or underwater. Up to 6 at once (the oldest goes out). Cooldown 1 s.
 */
public class Glowstick extends Ability {
    public static final String NAME = "Glowstick";
    static final int MAX_LIGHTS = 6;
    static final long COOLDOWN = 1000;

    public static class Def extends Glowstick {}

    public Glowstick() {
        super(NAME, Element.CHI, "Utility (light): throw a glowstick that lights where it lands, even underwater. Up to 6 at once; each lasts 5 minutes.",
                "Left click to throw. It sticks to the first block it hits.");
    }

    @Override
    public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
        if (bp.isOnCooldown(NAME)) return;
        AbilityManager.start(new ThrownLight(player, bp, NAME, ParticleTypes.HAPPY_VILLAGER, MAX_LIGHTS, 0, false, 1.1));
        Util.sound(player.serverLevel(), player.position(), SoundEvents.SNOWBALL_THROW, 0.7f, 1.2f);
        bp.addCooldown(NAME, COOLDOWN);
    }
}
