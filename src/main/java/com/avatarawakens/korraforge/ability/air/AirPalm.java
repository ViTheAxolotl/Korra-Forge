package com.avatarawakens.korraforge.ability.air;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * AirPalm (Avatar Awakens original, level 1 starter): a short burst of compressed air from your palm that hits the
 * first creature in front of you, up to 5 blocks away. Damage 1 heart, good knockback, cooldown 0.8 s.
 */
public class AirPalm extends Ability {
    public static final String NAME = "AirPalm";
    static final double RANGE = 5;
    static final float DAMAGE = 2;
    static final double KNOCKBACK = 1.2;
    static final long COOLDOWN = 800;

    public static class Def extends AirPalm {}

    public AirPalm() {
        super(NAME, Element.AIR, "Starter attack: a short, sharp burst of compressed air from your palm that knocks back the first enemy in front of you.",
                "Left click. Hits the first creature within 5 blocks in front of you.");
    }

    @Override
    public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
        if (bp.isOnCooldown(NAME)) return;
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle();
        Vec3 p = player.getEyePosition();
        double range = Scaling.of("Range", RANGE);
        LivingEntity hit = null;
        for (double d = 0.5; d <= range && hit == null; d += 0.5) {
            p = player.getEyePosition().add(look.scale(d));
            if (Util.isSolid(level, BlockPos.containing(p))) break;
            if (d % 1.0 == 0) Util.particles(level, ParticleTypes.CLOUD, p, 2, 0.1, 0.02);
            var list = Util.livingAround(level, p, 0.6, player);
            if (!list.isEmpty()) hit = list.get(0);
        }
        bp.addCooldown(NAME, COOLDOWN);
        Util.sound(level, player.getEyePosition(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.6f);
        if (hit == null) return;
        Util.damage(hit, player, DAMAGE);
        Util.setVelocity(hit, look.scale(Scaling.of("Knockback", KNOCKBACK)).add(0, 0.3, 0));
        hit.clearFire();
        Util.particles(level, ParticleTypes.POOF, hit.getBoundingBox().getCenter(), 8, 0.3, 0.05);
    }
}
