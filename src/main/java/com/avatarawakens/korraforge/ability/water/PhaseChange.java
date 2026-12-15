package com.avatarawakens.korraforge.ability.water;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.TempBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Freeze water (left click) or melt ice and snow (sneak) around the spot you look at.
 * A simplified port of ProjectKorra's PhaseChange: radius 3, range 16. Frozen and melted blocks revert after a while.
 */
public class PhaseChange extends Ability {
    public static final String NAME = "PhaseChange";
    static final double RANGE = 16;
    static final int RADIUS = 3;
    static final long COOLDOWN = 1000;
    static final long REVERT_TIME = 30_000;

    public static class Def extends PhaseChange {}

    public PhaseChange() {
        super(NAME, SubElement.ICE, "Turn water into ice, or melt ice and snow back into water.",
                "Left click on water to freeze it. Tap sneak while looking at ice or snow to melt it.");
    }

    @Override
    public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
        if (bp.isOnCooldown(NAME)) return;
        BlockHitResult hit = Util.clip(player, Scaling.of("Range", RANGE), ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() == HitResult.Type.MISS) return;
        ServerLevel level = player.serverLevel();
        BlockPos center = hit.getBlockPos();
        int changed = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-Scaling.of("Radius", RADIUS), -Scaling.of("Radius", RADIUS), -Scaling.of("Radius", RADIUS)), center.offset(Scaling.of("Radius", RADIUS), Scaling.of("Radius", RADIUS), Scaling.of("Radius", RADIUS)))) {
            if (pos.distSqr(center) > Scaling.of("Radius", RADIUS) * Scaling.of("Radius", RADIUS)) continue;
            // Only plain water source blocks, so waterlogged blocks are never touched.
            if (level.getBlockState(pos).is(Blocks.WATER) && Util.isWaterSource(level, pos)) {
                BlockPos p = pos.immutable();
                if (TempBlocks.isTemp(level, p)) continue;
                if (TempBlocks.place(level, p, Blocks.ICE.defaultBlockState(), REVERT_TIME, player)) changed++;
            }
        }
        if (changed > 0) {
            bp.addCooldown(NAME, COOLDOWN);
            Util.particles(level, ParticleTypes.SNOWFLAKE, Vec3.atCenterOf(center).add(0, 1, 0), 30, Scaling.of("Radius", RADIUS) * 0.5, 0.02);
            Util.sound(level, Vec3.atCenterOf(center), SoundEvents.GLASS_PLACE, 0.8f, 1.4f);
        }
    }

    @Override
    public void onSneak(ServerPlayer player, BendingPlayer bp) {
        if (bp.isOnCooldown(NAME)) return;
        BlockHitResult hit = Util.clip(player, Scaling.of("Range", RANGE), ClipContext.Fluid.NONE);
        if (hit.getType() == HitResult.Type.MISS) return;
        ServerLevel level = player.serverLevel();
        BlockPos center = hit.getBlockPos();
        int changed = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-Scaling.of("Radius", RADIUS), -Scaling.of("Radius", RADIUS), -Scaling.of("Radius", RADIUS)), center.offset(Scaling.of("Radius", RADIUS), Scaling.of("Radius", RADIUS), Scaling.of("Radius", RADIUS)))) {
            if (pos.distSqr(center) > Scaling.of("Radius", RADIUS) * Scaling.of("Radius", RADIUS)) continue;
            BlockPos p = pos.immutable();
            BlockState s = level.getBlockState(p);
            if (s.is(Blocks.ICE) || s.is(Blocks.FROSTED_ICE)) {
                // Ice we froze ourselves just goes back to water; natural ice melts temporarily.
                if (TempBlocks.revert(level, p) || TempBlocks.place(level, p, Blocks.WATER.defaultBlockState(), REVERT_TIME, player)) changed++;
            } else if (s.is(Blocks.SNOW) || s.is(Blocks.SNOW_BLOCK)) {
                if (TempBlocks.place(level, p, Blocks.AIR.defaultBlockState(), REVERT_TIME, player)) changed++;
            }
        }
        if (changed > 0) {
            bp.addCooldown(NAME, COOLDOWN);
            Util.particles(level, ParticleTypes.CLOUD, Vec3.atCenterOf(center).add(0, 1, 0), 20, Scaling.of("Radius", RADIUS) * 0.5, 0.02);
            Util.sound(level, Vec3.atCenterOf(center), SoundEvents.FIRE_EXTINGUISH, 0.6f, 1.6f);
        }
    }
}
