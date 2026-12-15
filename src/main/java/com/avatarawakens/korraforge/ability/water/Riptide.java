package com.avatarawakens.korraforge.ability.water;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Passives;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * Riptide (Avatar Awakens utility, unlocks at level 9): hold sneak to pull water into a spinning column under you,
 * then release to fling yourself where you're looking. The longer you hold (up to 1.5 s), the farther you go.
 * Works on land as long as you have water access (water within 8 blocks, rain, or a water bottle, not used up).
 * You land safely. Cooldown 4 s.
 */
public class Riptide extends ActiveAbility {
    public static final String NAME = "Riptide";
    static final long CHARGE_TIME = 1500;
    static final long MIN_CHARGE = 300;
    static final double SPEED = 2.2;
    static final long COOLDOWN = 4000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.WATER, "Utility (movement): gather water into a spinning column and fling yourself through the air. Works on land too.",
                    "Hold sneak to gather water (longer = farther, up to 1.5 s), release to launch where you're looking. Needs water nearby, rain, or a water bottle.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, Riptide.class)) return;
            if (!WaterUtil.hasWaterAccess(player, 8)) {
                player.displayClientMessage(Component.literal("You need water nearby, rain, or a water bottle.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new Riptide(player, bp));
        }
    }

    private boolean launched;
    private int launchTick;

    public Riptide(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!launched) {
            if (!stillBound(NAME) || elapsed() > 10_000) return false;
            double charge = Math.min(1.0, elapsed() / (double) Scaling.of("ChargeTime", CHARGE_TIME));
            // A ring of water spinning faster as it charges.
            double angle = ticks * (0.3 + charge * 0.5);
            for (int i = 0; i < 3; i++) {
                double a = angle + i * Math.PI * 2 / 3;
                Vec3 p = player.position().add(Math.cos(a) * 0.9, 0.2 + charge * 0.8, Math.sin(a) * 0.9);
                Util.particles(level, ParticleTypes.SPLASH, p, 3, 0.05, 0.0);
                Util.particles(level, ParticleTypes.FALLING_WATER, p, 1, 0.05, 0.0);
            }
            if (charge >= 1.0 && ticks % 10 == 0) Util.sound(level, player.position(), SoundEvents.WATER_AMBIENT, 0.5f, 1.6f);
            if (player.isShiftKeyDown()) return true;
            if (elapsed() < MIN_CHARGE) return false;
            Vec3 v = player.getLookAngle().scale(Scaling.of("Speed", 0.6 + (SPEED - 0.6) * charge)).add(0, 0.3, 0);
            Util.setVelocity(player, v);
            player.resetFallDistance();
            Passives.safeLanding(player, 8000);
            launched = true;
            launchTick = ticks;
            bp.addCooldown(NAME, COOLDOWN);
            Util.particles(level, ParticleTypes.SPLASH, player.position(), 40, 0.6, 0.2);
            Util.sound(level, player.position(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.0f, 1.0f);
            return true;
        }
        player.resetFallDistance();
        Util.particles(level, ParticleTypes.SPLASH, player.position().add(0, 0.5, 0), 4, 0.2, 0.0);
        int since = ticks - launchTick;
        if (since > 3 && (player.onGround() || player.isInWater())) {
            Util.particles(level, ParticleTypes.SPLASH, player.position(), 30, 0.8, 0.1);
            Util.sound(level, player.position(), SoundEvents.GENERIC_SPLASH, 0.8f, 1.0f);
            return false;
        }
        return since < 160;
    }
}
