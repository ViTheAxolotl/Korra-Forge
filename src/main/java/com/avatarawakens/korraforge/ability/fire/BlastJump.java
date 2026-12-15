package com.avatarawakens.korraforge.ability.fire;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Passives;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * BlastJump (Avatar Awakens, Combustion, unlocks at level 15): tap sneak to set off a small, controlled explosion
 * under your feet that launches you where you're looking (always at least a little upward). You land safely and no
 * blocks break. Cooldown 6 s.
 */
public class BlastJump extends Ability {
    public static final String NAME = "BlastJump";
    static final double SPEED = 1.7;
    static final long COOLDOWN = 6000;

    public static class Def extends BlastJump {}

    public BlastJump() {
        super(NAME, SubElement.COMBUSTION, "Movement: a controlled explosion under your feet launches you far through the air.",
                "Look where you want to go and tap sneak. You always go at least a little upward, and you land safely.");
    }

    @Override
    public void onSneak(ServerPlayer player, BendingPlayer bp) {
        if (bp.isOnCooldown(NAME)) return;
        Vec3 look = player.getLookAngle();
        Vec3 dir = new Vec3(look.x, Math.max(look.y, 0.35), look.z).normalize();
        Util.setVelocity(player, dir.scale(Scaling.of("Speed", SPEED)));
        player.resetFallDistance();
        Passives.safeLanding(player, 8000);
        var level = player.serverLevel();
        Util.particles(level, ParticleTypes.EXPLOSION, player.position(), 1, 0.0, 0.0);
        Util.particles(level, ParticleTypes.FLAME, player.position(), 20, 0.5, 0.1);
        Util.sound(level, player.position(), SoundEvents.GENERIC_EXPLODE, 0.8f, 1.4f);
        bp.addCooldown(NAME, COOLDOWN);
    }
}
