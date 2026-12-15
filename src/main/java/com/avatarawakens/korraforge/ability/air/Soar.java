package com.avatarawakens.korraforge.ability.air;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Flight;
import com.avatarawakens.korraforge.core.Passives;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

/**
 * Soar (Avatar Awakens, Flight, unlocks at level 14): tap sneak to take off and fly freely for 10 s (double-tap
 * jump to fly, like creative). Left click to land early. You land safely. Cooldown 30 s.
 */
public class Soar extends ActiveAbility {
    public static final String NAME = "Soar";
    static final long DURATION = 10_000;
    static final long COOLDOWN = 30_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.FLIGHT, "Movement: true flight. Take to the sky and fly freely for a short time.",
                    "Tap sneak to take off. You fly like in creative for 10 seconds. Left click to land early.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, Soar.class) || Flight.isFlying(player)) return;
            AbilityManager.start(new Soar(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            Soar s = AbilityManager.get(player, Soar.class);
            if (s != null) AbilityManager.remove(s);
        }
    }

    public Soar(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        Flight.enable(player);
        Util.setVelocity(player, player.getDeltaMovement().add(0, 0.6, 0));
        Util.particles(level, ParticleTypes.CLOUD, player.position(), 20, 0.5, 0.05);
        Util.sound(level, player.position(), SoundEvents.ELYTRA_FLYING, 0.6f, 1.6f);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        long left = Scaling.of("Duration", DURATION) - elapsed();
        if (left <= 0) return false;
        if (ticks % 4 == 0) Util.particles(level, ParticleTypes.CLOUD, player.position(), 2, 0.3, 0.0);
        if (left < 3000 && ticks % 20 == 0) {
            player.displayClientMessage(Component.literal("Flight ends in " + (left / 1000 + 1) + "...").withStyle(ChatFormatting.WHITE), true);
        }
        return true;
    }

    @Override
    public void onRemove() {
        Flight.disable(player);
        Passives.safeLanding(player, 8000);
    }
}
