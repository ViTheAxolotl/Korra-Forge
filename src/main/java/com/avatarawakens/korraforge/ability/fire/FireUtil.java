package com.avatarawakens.korraforge.ability.fire;

import com.avatarawakens.korraforge.core.TempBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.BaseFireBlock;

/** Shared helpers for firebending. */
public final class FireUtil {
    private FireUtil() {}

    /** Place temporary fire on the ground at or just above pos. Returns true if fire was placed. */
    public static boolean placeFire(ServerLevel level, BlockPos pos, ServerPlayer player, long durationMs) {
        for (int dy = 1; dy >= -2; dy--) {
            BlockPos p = pos.above(dy);
            if (level.getBlockState(p).isAir() && BaseFireBlock.canBePlacedAt(level, p, Direction.UP)
                    && !level.getBlockState(p.below()).isAir()) {
                return TempBlocks.place(level, p, BaseFireBlock.getState(level, p), durationMs, player);
            }
        }
        return false;
    }
}
