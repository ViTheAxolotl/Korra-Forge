package com.avatarawakens.korraforge.ability.water.plant;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * VineWhip (Avatar Awakens, Plant, unlocks at level 14): left click with plants nearby (leaves, grass, flowers,
 * vines... within 6 blocks) to lash out a vine up to 8 blocks. It hits for 1.5 hearts and yanks the target toward
 * you. Cooldown 1.5 s.
 */
public class VineWhip extends Ability {
    public static final String NAME = "VineWhip";
    static final double RANGE = 8;
    static final float DAMAGE = 3;
    static final double KNOCKBACK = 0.9;
    static final long COOLDOWN = 1500;

    public static class Def extends VineWhip {}

    public VineWhip() {
        super(NAME, SubElement.PLANT, "Attack: lash a vine at an enemy to hit them and yank them toward you.",
                "Left click with plants nearby (leaves, grass, flowers, vines). Hits whoever is under your crosshair, up to 8 blocks away.");
    }

    @Override
    public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
        if (bp.isOnCooldown(NAME)) return;
        if (!PlantUtil.hasPlantsNear(player, 6)) {
            player.displayClientMessage(Component.literal("There are no plants near you to bend.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        var level = player.serverLevel();
        double range = Scaling.of("Range", RANGE);
        LivingEntity target = Util.targetEntity(player, range);
        Vec3 from = player.getEyePosition().add(0, -0.4, 0);
        Vec3 to = target != null ? target.getBoundingBox().getCenter() : Util.targetPoint(player, range);
        Vec3 d = to.subtract(from);
        double len = d.length();
        for (double t = 0.5; t < len; t += 0.35) {
            Vec3 p = from.add(d.scale(t / len)).add(0, Math.sin(t * 1.5) * 0.15, 0);
            Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.VINE.defaultBlockState()), p, 1, 0.02, 0.0);
            if (((int) (t * 3)) % 3 == 0) Util.particles(level, ParticleTypes.COMPOSTER, p, 1, 0.02, 0.0);
        }
        Util.sound(level, player.position(), SoundEvents.VINE_STEP, 1.0f, 0.8f);
        if (target != null) {
            Util.damage(target, player, DAMAGE);
            Vec3 pull = player.position().subtract(target.position());
            pull = new Vec3(pull.x, 0, pull.z);
            if (pull.lengthSqr() > 1.0e-4) Util.setVelocity(target, pull.normalize().scale(Scaling.of("Knockback", KNOCKBACK)).add(0, 0.35, 0));
            Util.sound(level, target.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 1.3f);
        }
        bp.addCooldown(NAME, COOLDOWN);
    }
}
