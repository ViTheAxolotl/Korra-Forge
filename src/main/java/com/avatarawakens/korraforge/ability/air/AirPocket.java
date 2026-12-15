package com.avatarawakens.korraforge.ability.air;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

/**
 * AirPocket (Avatar Awakens utility, unlocks at level 11): hold sneak underwater to keep a bubble of air around your
 * head. Your air stays full, and so does the air of other players within 3 blocks. Up to 30 s at a time,
 * cooldown 10 s after you let go.
 */
public class AirPocket extends ActiveAbility {
    public static final String NAME = "AirPocket";
    static final long DURATION = 30_000;
    static final double RADIUS = 3;
    static final long COOLDOWN = 10_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.AIR, "Utility (survival): hold a pocket of air around your head underwater so you and nearby friends never run out of breath.",
                    "Hold sneak underwater, for up to 30 seconds. Players within 3 blocks share your air.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, AirPocket.class)) return;
            if (!player.isUnderWater()) {
                player.displayClientMessage(Component.literal("Use AirPocket underwater.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new AirPocket(player, bp));
            Util.sound(player.serverLevel(), player.position(), SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 1.0f, 1.2f);
        }
    }

    public AirPocket(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!player.isShiftKeyDown() || !stillBound(NAME) || elapsed() > DURATION) return false;
        player.setAirSupply(player.getMaxAirSupply());
        for (ServerPlayer other : level.getEntitiesOfClass(ServerPlayer.class, player.getBoundingBox().inflate(RADIUS),
                p -> p != player && p.isAlive() && p.isUnderWater())) {
            other.setAirSupply(other.getMaxAirSupply());
        }
        if (ticks % 3 == 0) Util.particles(level, ParticleTypes.BUBBLE, player.getEyePosition(), 4, 0.4, 0.02);
        return true;
    }

    @Override
    public void onRemove() {
        bp.addCooldown(NAME, COOLDOWN);
    }
}
