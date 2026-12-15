package com.avatarawakens.korraforge.ability.fire;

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
 * Flare (Avatar Awakens utility, unlocks at level 8): throw a burning flare that sticks where it lands and lights the
 * area for 5 minutes. Creatures within 12 blocks of it glow, so hidden and invisible mobs show up. Up to 4 at once
 * (the oldest goes out). Fizzles in water. Cooldown 2 s.
 */
public class Flare extends Ability {
    public static final String NAME = "Flare";
    static final double RADIUS = 12;
    static final int MAX_FLARES = 4;
    static final long COOLDOWN = 2000;

    public static class Def extends Flare {}

    public Flare() {
        super(NAME, Element.FIRE, "Utility (light at range): throw a flare that lights up a cave from the entrance and makes nearby creatures glow, even invisible ones. Up to 4; each burns 5 minutes.",
                "Left click to throw. It sticks to the first block it hits. Fizzles in water.");
    }

    @Override
    public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
        if (bp.isOnCooldown(NAME) || player.isInWater()) return;
        AbilityManager.start(new ThrownLight(player, bp, NAME, ParticleTypes.FLAME, MAX_FLARES, RADIUS, true, 1.3));
        Util.sound(player.serverLevel(), player.position(), SoundEvents.FIRECHARGE_USE, 0.7f, 1.3f);
        bp.addCooldown(NAME, COOLDOWN);
    }
}
