package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.TempBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Quicksand (Avatar Awakens, Sand, unlocks at level 17): left click sand, dirt or gravel (within 15 blocks) to churn
 * the ground there (radius 2) into quicksand for 5 s. Anyone else on it is bogged down: they barely move and can't
 * jump. You aren't affected. The ground goes back to normal afterwards. Cooldown 10 s.
 */
public class Quicksand extends ActiveAbility {
    public static final String NAME = "Quicksand";
    static final double RANGE = 15;
    static final double RADIUS = 2;
    static final long DURATION = 5000;
    static final long COOLDOWN = 10_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.SAND, "Control: churn the ground into quicksand so enemies on it are stuck and can't jump.",
                    "Left click sand, dirt or gravel. The quicksand lasts 5 seconds and doesn't affect you.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            BlockHitResult hit = Util.clip(player, Scaling.of("Range", RANGE), ClipContext.Fluid.NONE);
            if (hit.getType() == HitResult.Type.MISS || !churnable(player.serverLevel().getBlockState(hit.getBlockPos()))) {
                player.displayClientMessage(Component.literal("Left click sand, dirt or gravel.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new Quicksand(player, bp, hit.getBlockPos()));
            bp.addCooldown(NAME, COOLDOWN);
        }
    }

    static boolean churnable(BlockState s) {
        return s.is(BlockTags.SAND) || s.is(BlockTags.DIRT) || s.is(Blocks.GRAVEL) || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.SOUL_SAND) || s.is(Blocks.SOUL_SOIL);
    }

    private final Vec3 centre;
    private final double radius;

    public Quicksand(ServerPlayer player, BendingPlayer bp, BlockPos ground) {
        super(player, bp);
        this.centre = Vec3.atCenterOf(ground).add(0, 0.5, 0);
        this.radius = Scaling.of("Radius", RADIUS);
        int r = (int) Math.ceil(radius);
        BlockState quick = Blocks.SAND.defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(ground.offset(-r, -1, -r), ground.offset(r, 1, r))) {
            if (p.distSqr(ground) > (radius + 0.5) * (radius + 0.5)) continue;
            if (!churnable(level.getBlockState(p)) || !level.getBlockState(p.above()).isAir() && !level.getBlockState(p.above()).canBeReplaced()) continue;
            if (!Util.isSolid(level, p.below())) continue; // sand over a gap would fall
            if (!TempBlocks.isTemp(level, p)) TempBlocks.place(level, p.immutable(), quick, Scaling.of("Duration", DURATION), player, 2);
        }
        Util.sound(level, centre, SoundEvents.SAND_BREAK, 1.2f, 0.5f);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (elapsed() > Scaling.of("Duration", DURATION)) return false;
        var dust = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState());
        Util.particles(level, dust, centre, 6, radius * 0.6, 0.0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(centre, centre).inflate(radius + 0.5, 1.5, radius + 0.5),
                e -> e != player && e.isAlive() && !e.isSpectator() && e.onGround())) {
            Vec3 v = e.getDeltaMovement();
            Util.setVelocity(e, new Vec3(v.x * 0.15, Math.min(v.y, 0), v.z * 0.15));
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 4, false, false));
            e.addEffect(new MobEffectInstance(MobEffects.JUMP, 10, 128, false, false));
            if (ticks % 4 == 0) Util.particles(level, dust, e.position(), 4, 0.3, 0.02);
        }
        if (ticks % 10 == 0) Util.sound(level, centre, SoundEvents.SAND_STEP, 0.8f, 0.6f);
        return true;
    }
}
