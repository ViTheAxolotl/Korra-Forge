package com.avatarawakens.korraforge.ability.water;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * WaterLash (Avatar Awakens original, level 1 starter): crack a short whip of water 6 blocks in front of you.
 * Works within 8 blocks of any water, in the rain, or while carrying a water bottle. Damage 1.5 hearts, cooldown 0.8 s.
 */
public class WaterLash extends Ability {
    public static final String NAME = "WaterLash";
    static final double RANGE = 6;
    static final float DAMAGE = 3;
    static final double KNOCKBACK = 0.5;
    static final long COOLDOWN = 800;
    static final int WATER_SEARCH = 8;

    public static class Def extends WaterLash {}

    public WaterLash() {
        super(NAME, Element.WATER, "Starter attack: crack a quick whip of water at the enemy in front of you. Needs water within 8 blocks, rain, or a water bottle.",
                "Left click. Hits the first creature within 6 blocks in front of you.");
    }

    @Override
    public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
        if (bp.isOnCooldown(NAME)) return;
        ServerLevel level = player.serverLevel();
        if (!WaterUtil.hasWaterAccess(player, WATER_SEARCH)) {
            player.displayClientMessage(Component.literal("There's no water nearby. Get close to water, wait for rain, or carry a water bottle.")
                    .withStyle(ChatFormatting.GRAY), true);
            return;
        }
        Vec3 look = player.getLookAngle();
        double range = Scaling.of("Range", RANGE);
        LivingEntity hit = null;
        for (double d = 1; d <= range && hit == null; d += 0.5) {
            Vec3 p = player.getEyePosition().add(look.scale(d)).add(0, -0.2, 0);
            BlockPos bpos = BlockPos.containing(p);
            if (Util.isSolid(level, bpos)) break;
            WaterUtil.showWater(level, bpos, 200, player);
            Util.particles(level, ParticleTypes.SPLASH, p, 3, 0.1, 0.0);
            var list = Util.livingAround(level, p, 0.6, player);
            if (!list.isEmpty()) hit = list.get(0);
        }
        bp.addCooldown(NAME, COOLDOWN);
        Util.sound(level, player.getEyePosition(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.6f, 1.6f);
        if (hit == null) return;
        Util.damage(hit, player, DAMAGE);
        Util.setVelocity(hit, hit.getDeltaMovement().add(look.scale(Scaling.of("Knockback", KNOCKBACK))).add(0, 0.15, 0));
        hit.clearFire();
        Util.particles(level, ParticleTypes.SPLASH, hit.getBoundingBox().getCenter(), 15, 0.3, 0.1);
    }
}
