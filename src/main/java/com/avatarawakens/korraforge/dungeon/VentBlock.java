package com.avatarawakens.korraforge.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Vents: Updraft (lifts you up to 12 blocks), Sky Updraft (lifts you from up to 96 blocks below it, used to reach the
 * Floating Air Temple), and Fire Vent (bursts flame on a rhythm). Updrafts are a grate you can fall through.
 */
public class VentBlock extends TickingBlock<VentBlockEntity> {
    public enum Kind { UPDRAFT, SKY_UPDRAFT, FIRE, CURRENT }

    public final Kind kind;

    public VentBlock(Properties props, Kind kind) {
        super(props, DungeonBlocks.VENT_BE::get);
        this.kind = kind;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return kind == Kind.FIRE ? Shapes.block() : Shapes.empty();
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return kind == Kind.FIRE ? Shapes.block() : box(0, 0, 0, 16, 2, 16);
    }
}
