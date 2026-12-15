package com.avatarawakens.korraforge.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * A column of stone under the foot of a floating dungeon's stair tower: everything soft (air, water, leaves, snow)
 * from the tower's floor down to solid ground is filled in, so the tower never stands on nothing.
 */
public class DungeonFootingPiece extends StructurePiece {
    private final BlockState fill;

    public DungeonFootingPiece(BoundingBox box, BlockState fill) {
        super(DungeonStructures.FOOTING.get(), 0, box);
        this.fill = fill;
    }

    public DungeonFootingPiece(CompoundTag tag) {
        super(DungeonStructures.FOOTING.get(), tag);
        Block block = BuiltInRegistries.BLOCK.get(new ResourceLocation(tag.getString("Fill")));
        this.fill = block == Blocks.AIR ? Blocks.STONE_BRICKS.defaultBlockState() : block.defaultBlockState();
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putString("Fill", BuiltInRegistries.BLOCK.getKey(fill.getBlock()).toString());
    }

    private static boolean soft(BlockState state) {
        return state.isAir() || state.canBeReplaced() || !state.getFluidState().isEmpty() || state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS)
                || state.is(BlockTags.SNOW);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Math.max(boundingBox.minX(), chunkBox.minX()); x <= Math.min(boundingBox.maxX(), chunkBox.maxX()); x++) {
            for (int z = Math.max(boundingBox.minZ(), chunkBox.minZ()); z <= Math.min(boundingBox.maxZ(), chunkBox.maxZ()); z++) {
                for (int y = boundingBox.maxY(); y >= boundingBox.minY(); y--) {
                    pos.set(x, y, z);
                    if (!soft(level.getBlockState(pos))) break;
                    level.setBlock(pos, fill, Block.UPDATE_CLIENTS);
                }
            }
        }
    }
}
