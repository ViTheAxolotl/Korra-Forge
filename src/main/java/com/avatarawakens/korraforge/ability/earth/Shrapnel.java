package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Shrapnel (Avatar Awakens, Metal, unlocks at level 15): uses up one iron nugget. Left click to shatter it into a
 * cone of metal shards (6 blocks, about 40 degrees wide): 1.5 hearts to everyone in it. Cooldown 3 s.
 */
public class Shrapnel extends Ability {
    public static final String NAME = "Shrapnel";
    static final double RANGE = 6;
    static final double CONE_DEGREES = 40;
    static final float DAMAGE = 3;
    static final long COOLDOWN = 3000;

    public static class Def extends Shrapnel {}

    public Shrapnel() {
        super(NAME, SubElement.METAL, "Area attack: shatter an iron nugget into a spray of metal shards that hits everyone in front of you.",
                "Carry iron nuggets. Left click to fire a cone of shrapnel (uses one nugget).");
    }

    @Override
    public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
        if (bp.isOnCooldown(NAME)) return;
        if (!MetalUtil.take(player, Items.IRON_NUGGET)) {
            player.displayClientMessage(Component.literal("You need an iron nugget for shrapnel.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        var level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double range = Scaling.of("Range", RANGE);
        var shard = new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.IRON_NUGGET));
        for (int i = 0; i < 24; i++) {
            Vec3 dir = Util.rotateY(look, (level.random.nextDouble() - 0.5) * CONE_DEGREES).add(0, (level.random.nextDouble() - 0.5) * 0.4, 0).normalize();
            for (double d = 1; d <= range; d += 1.5) {
                Vec3 p = eye.add(dir.scale(d));
                if (Util.isSolid(level, BlockPos.containing(p))) break;
                Util.particles(level, d < 2 ? ParticleTypes.CRIT : shard, p, 1, 0.02, 0.0);
            }
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, eye).inflate(range + 1),
                e -> e != player && e.isAlive() && !e.isSpectator())) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            if (to.length() > range + 0.5 || Math.toDegrees(Util.angleBetween(look, to)) > CONE_DEGREES / 2 + 8) continue;
            Util.damage(e, player, DAMAGE);
        }
        Util.sound(level, eye, SoundEvents.CHAIN_BREAK, 1.0f, 0.8f);
        Util.sound(level, eye, SoundEvents.FIREWORK_ROCKET_BLAST, 0.6f, 1.6f);
        bp.addCooldown(NAME, COOLDOWN);
    }
}
