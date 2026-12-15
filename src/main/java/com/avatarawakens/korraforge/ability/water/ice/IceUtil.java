package com.avatarawakens.korraforge.ability.water.ice;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Shared helpers for icebending. */
public final class IceUtil {
    private IceUtil() {}

    /** Per-target "can't be slowed again yet" timers (ProjectKorra's SlowCooldown). */
    private static final Map<UUID, Long> SLOWED_UNTIL = new HashMap<>();

    public static boolean isIce(BlockState s) {
        return s.is(Blocks.ICE) || s.is(Blocks.PACKED_ICE) || s.is(Blocks.BLUE_ICE) || s.is(Blocks.FROSTED_ICE);
    }

    public static boolean isSnow(BlockState s) {
        return s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.SNOW) || s.is(Blocks.POWDER_SNOW);
    }

    /** Ice, snow or a water source: things an icebender can pull ice spikes and blasts out of. */
    public static boolean isIceSource(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return isIce(s) || isSnow(s) || (s.is(Blocks.WATER) && level.getFluidState(pos).isSource());
    }

    /** Slow a target unless it was slowed by ice within the last slowCooldown ms. */
    public static void slow(LivingEntity target, int amplifier, int ticks, long slowCooldown) {
        long now = System.currentTimeMillis();
        Long until = SLOWED_UNTIL.get(target.getUUID());
        if (until != null && until > now) return;
        SLOWED_UNTIL.put(target.getUUID(), now + slowCooldown);
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, amplifier));
        if (SLOWED_UNTIL.size() > 512) SLOWED_UNTIL.values().removeIf(t -> t < now);
    }
}
