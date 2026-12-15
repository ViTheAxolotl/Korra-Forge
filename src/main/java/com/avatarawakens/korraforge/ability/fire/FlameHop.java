package com.avatarawakens.korraforge.ability.fire;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Passives;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * FlameHop (Avatar Awakens utility, unlocks at level 9): tap sneak on the ground for a burst of fire under your feet
 * that pops you about 5 blocks up, or a long hop forward if you're sprinting. You land safely. Cooldown 3 s.
 * Doesn't work in water.
 */
public class FlameHop extends Ability {
    public static final String NAME = "FlameHop";
    static final double UP_SPEED = 1.05;
    static final double FORWARD_SPEED = 1.2;
    static final long COOLDOWN = 3000;

    public static class Def extends FlameHop {}

    public FlameHop() {
        super(NAME, Element.FIRE, "Utility (movement): a burst of fire under your feet pops you up a ledge or across a gap. For climbing, where FireJet is for distance.",
                "Tap sneak on the ground to hop about 5 blocks up. Sprint first to hop forward instead.");
    }

    @Override
    public void onSneak(ServerPlayer player, BendingPlayer bp) {
        if (bp.isOnCooldown(NAME) || player.isInWater()) return;
        if (!player.onGround()) {
            player.displayClientMessage(Component.literal("FlameHop works from the ground.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        Vec3 v;
        if (player.isSprinting()) {
            Vec3 look = player.getLookAngle();
            Vec3 flat = new Vec3(look.x, 0, look.z);
            flat = flat.lengthSqr() < 1.0e-4 ? Vec3.ZERO : flat.normalize();
            v = flat.scale(FORWARD_SPEED).add(0, 0.55, 0);
        } else {
            Vec3 cur = player.getDeltaMovement();
            v = new Vec3(cur.x, UP_SPEED, cur.z);
        }
        Util.setVelocity(player, v);
        Passives.safeLanding(player, 5000);
        var level = player.serverLevel();
        Util.particles(level, ParticleTypes.FLAME, player.position(), 30, 0.4, 0.08);
        Util.particles(level, ParticleTypes.LARGE_SMOKE, player.position(), 6, 0.3, 0.02);
        Util.sound(level, player.position(), SoundEvents.BLAZE_SHOOT, 0.8f, 1.2f);
        bp.addCooldown(NAME, COOLDOWN);
    }
}
