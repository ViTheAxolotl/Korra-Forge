package com.avatarawakens.korraforge.ability.water.plant;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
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
 * LeafStorm (Avatar Awakens, Plant, unlocks at level 17): hold sneak with plants nearby to whip up a storm of razor
 * leaves around you (radius 4), for up to 4 s. Everything caught in it takes half a heart every half second.
 * Cooldown 10 s after it ends.
 */
public class LeafStorm extends ActiveAbility {
    public static final String NAME = "LeafStorm";
    static final double RADIUS = 4;
    static final float DAMAGE = 1;
    static final long DURATION = 4000;
    static final long COOLDOWN = 10_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.PLANT, "Area attack: a whirling storm of razor-sharp leaves that cuts everyone around you.",
                    "Hold sneak with plants nearby (leaves, grass, flowers, vines), for up to 4 seconds.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, LeafStorm.class)) return;
            if (!PlantUtil.hasPlantsNear(player, 6)) {
                player.displayClientMessage(Component.literal("There are no plants near you to bend.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new LeafStorm(player, bp));
            Util.sound(player.serverLevel(), player.position(), SoundEvents.AZALEA_LEAVES_BREAK, 1.0f, 0.6f);
        }
    }

    public LeafStorm(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!player.isShiftKeyDown() || !stillBound(NAME) || elapsed() > Scaling.of("Duration", DURATION)) return false;
        double radius = Scaling.of("Radius", RADIUS);
        var leaf = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_LEAVES.defaultBlockState());
        for (int i = 0; i < 10; i++) {
            double a = ticks * 0.35 + i * Math.PI / 5;
            double r = 1.2 + (i % 3) * (radius - 1.2) / 2;
            Vec3 p = player.position().add(Math.cos(a) * r, 0.3 + (i % 4) * 0.5, Math.sin(a) * r);
            Util.particles(level, leaf, p, 1, 0.05, 0.0);
            if (i % 3 == 0) Util.particles(level, ParticleTypes.CHERRY_LEAVES, p, 1, 0.1, 0.0);
        }
        if (ticks % 10 == 0) {
            for (LivingEntity e : Util.livingAround(level, player.position().add(0, 1, 0), radius, player)) {
                e.invulnerableTime = 0;
                Util.damage(e, player, DAMAGE);
            }
            Util.sound(level, player.position(), SoundEvents.AZALEA_LEAVES_STEP, 0.8f, 1.4f);
        }
        return true;
    }

    @Override
    public void onRemove() {
        bp.addCooldown(NAME, COOLDOWN);
    }
}
