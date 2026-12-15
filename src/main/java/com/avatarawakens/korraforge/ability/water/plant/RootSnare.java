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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * RootSnare (Avatar Awakens, Plant, unlocks at level 16): left click a creature standing on grass, dirt or other
 * soil (within 12 blocks): roots burst up and hold it in place for 2 s, for 1 heart. Cooldown 8 s.
 */
public class RootSnare extends ActiveAbility {
    public static final String NAME = "RootSnare";
    static final double RANGE = 12;
    static final float DAMAGE = 2;
    static final long DURATION = 2000;
    static final long COOLDOWN = 8000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.PLANT, "Control: roots burst out of the ground and hold an enemy in place for a moment.",
                    "Left click a creature or player standing on grass, dirt or other soil, up to 12 blocks away.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            LivingEntity target = Util.targetEntity(player, Scaling.of("Range", RANGE));
            if (target == null) return;
            if (!PlantUtil.isSoil(player.serverLevel().getBlockState(target.getOnPos()))) {
                player.displayClientMessage(Component.literal("Roots can only grab someone standing on soil.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new RootSnare(player, bp, target));
            bp.addCooldown(NAME, COOLDOWN);
        }
    }

    private final LivingEntity target;
    private final Vec3 hold;

    public RootSnare(ServerPlayer player, BendingPlayer bp, LivingEntity target) {
        super(player, bp);
        this.target = target;
        this.hold = target.position();
        Util.damage(target, player, DAMAGE);
        int ticks = (int) (Scaling.of("Duration", DURATION) / 50);
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 127, false, false));
        target.addEffect(new MobEffectInstance(MobEffects.JUMP, ticks, 128, false, false));
        Util.sound(level, hold, SoundEvents.ROOTED_DIRT_BREAK, 1.2f, 0.6f);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!target.isAlive() || elapsed() > Scaling.of("Duration", DURATION)) return false;
        Vec3 v = target.getDeltaMovement();
        Util.setVelocity(target, new Vec3(0, Math.min(0, v.y), 0));
        if (ticks % 3 == 0) {
            Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), hold.add(0, 0.3, 0), 6, 0.35, 0.02);
            Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.HANGING_ROOTS.defaultBlockState()), hold.add(0, 0.8, 0), 3, 0.3, 0.02);
        }
        return true;
    }
}
