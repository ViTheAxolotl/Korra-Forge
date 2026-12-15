package com.avatarawakens.korraforge.ability.fire;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * FireJab (Avatar Awakens original, level 1 starter): a quick punch of flame in a short cone in front of you.
 * Range 4, damage 1 heart plus 2 s of burning to everyone in the cone, cooldown 0.5 s. Doesn't work in water.
 */
public class FireJab extends Ability {
    public static final String NAME = "FireJab";
    static final double RANGE = 4;
    static final float DAMAGE = 2;
    static final int BURN_SECONDS = 2;
    static final double CONE_DEGREES = 30;
    static final long COOLDOWN = 500;

    public static class Def extends FireJab {}

    public FireJab() {
        super(NAME, Element.FIRE, "Starter attack: a fast punch of flame that burns everything in a short cone in front of you. Can be spammed.",
                "Left click. Hits everyone within a few blocks in front of you. Doesn't work in water.");
    }

    @Override
    public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
        if (bp.isOnCooldown(NAME) || player.isInWater()) return;
        var level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double range = Scaling.of("Range", RANGE);
        for (double d = 0.8; d <= range; d += 0.5) {
            Util.particles(level, ParticleTypes.FLAME, eye.add(look.scale(d)).add(0, -0.2, 0), 2, d * 0.08, 0.01);
        }
        for (LivingEntity e : Util.livingAround(level, eye.add(look.scale(range / 2)), range / 2 + 1, player)) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            if (to.length() > range + 0.5) continue;
            if (Math.toDegrees(Util.angleBetween(look, to)) > CONE_DEGREES) continue;
            Util.damage(e, player, DAMAGE);
            com.avatarawakens.korraforge.core.Util.ignite(e, BURN_SECONDS);
        }
        Util.sound(level, eye, SoundEvents.BLAZE_SHOOT, 0.6f, 1.6f);
        bp.addCooldown(NAME, COOLDOWN);
    }
}
