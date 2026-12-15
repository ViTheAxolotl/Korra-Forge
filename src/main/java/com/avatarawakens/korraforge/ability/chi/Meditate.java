package com.avatarawakens.korraforge.ability.chi;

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
import net.minecraft.world.phys.Vec3;

/**
 * Meditate (Avatar Awakens utility, unlocks at level 11): stand still and hold sneak to steady your breathing. After
 * a second, you regain half a heart and a point of hunger every 2 s, and other players within 3 blocks regain half
 * a heart too. Moving or taking damage breaks it. Cooldown 5 s after you stop.
 */
public class Meditate extends ActiveAbility {
    public static final String NAME = "Meditate";
    static final double RADIUS = 3;
    static final long COOLDOWN = 5000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.CHI, "Utility (survival): meditate to slowly recover health and hunger, and help friends beside you recover too. Breaks if you move or get hit.",
                    "Stand still and hold sneak.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, Meditate.class)) return;
            AbilityManager.start(new Meditate(player, bp));
        }
    }

    private final Vec3 start;

    public Meditate(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        this.start = player.position();
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!player.isShiftKeyDown() || !stillBound(NAME)) return false;
        Vec3 now = player.position();
        double moved = (now.x - start.x) * (now.x - start.x) + (now.z - start.z) * (now.z - start.z);
        if (moved > 0.25 || player.hurtTime > 0) {
            player.displayClientMessage(Component.literal("Your meditation was broken.").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (ticks % 8 == 0) Util.particles(level, ParticleTypes.ENCHANT, player.position().add(0, 1.2, 0), 6, 0.6, 0.3);
        if (ticks < 20 || ticks % 40 != 0) return true;
        player.heal(1.0f);
        player.getFoodData().eat(1, 0.1f);
        for (ServerPlayer other : level.getEntitiesOfClass(ServerPlayer.class, player.getBoundingBox().inflate(RADIUS),
                p -> p != player && p.isAlive())) {
            other.heal(1.0f);
            Util.particles(level, ParticleTypes.HEART, other.getEyePosition().add(0, 0.4, 0), 1, 0.1, 0.0);
        }
        Util.particles(level, ParticleTypes.HEART, player.getEyePosition().add(0, 0.4, 0), 1, 0.1, 0.0);
        Util.sound(level, player.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 0.4f, 0.8f);
        return true;
    }

    @Override
    public void onRemove() {
        bp.addCooldown(NAME, COOLDOWN);
    }
}
