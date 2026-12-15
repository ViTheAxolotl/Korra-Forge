package com.avatarawakens.korraforge.ability.water.plant;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Shared helpers for plantbending: it draws on living plants around you. */
public final class PlantUtil {
    private PlantUtil() {}

    public static boolean isPlant(BlockState s) {
        return s.is(BlockTags.LEAVES) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS) || s.is(BlockTags.CROPS)
                || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.GRASS) || s.is(Blocks.TALL_GRASS) || s.is(Blocks.FERN) || s.is(Blocks.LARGE_FERN)
                || s.is(Blocks.VINE) || s.is(Blocks.MOSS_BLOCK) || s.is(Blocks.MOSS_CARPET) || s.is(Blocks.AZALEA) || s.is(Blocks.FLOWERING_AZALEA)
                || s.is(Blocks.CACTUS) || s.is(Blocks.SUGAR_CANE) || s.is(Blocks.BAMBOO) || s.is(Blocks.KELP) || s.is(Blocks.KELP_PLANT)
                || s.is(Blocks.LILY_PAD) || s.is(BlockTags.NYLIUM) || s.is(Blocks.WARPED_ROOTS) || s.is(Blocks.CRIMSON_ROOTS)
                || s.is(Blocks.WEEPING_VINES) || s.is(Blocks.TWISTING_VINES) || s.is(Blocks.SWEET_BERRY_BUSH);
    }

    /** True if there are living plants within this many blocks of the player. */
    public static boolean hasPlantsNear(ServerPlayer player, int radius) {
        ServerLevel level = player.serverLevel();
        BlockPos c = player.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-radius, -radius, -radius), c.offset(radius, radius, radius))) {
            if (isPlant(level.getBlockState(p))) return true;
        }
        return false;
    }

    /** Ground plants can grow from: grass, dirt, moss, mud, farmland, podzol and the like. */
    public static boolean isSoil(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(Blocks.FARMLAND) || s.is(Blocks.GRASS_BLOCK) || s.is(BlockTags.NYLIUM);
    }
}
