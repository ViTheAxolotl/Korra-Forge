package com.avatarawakens.korraforge.dungeon;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/**
 * Boulder Launcher (2.10.0): a carved block set in the end wall of a corridor. When someone walks into the far part of
 * the corridor in front of it, a boulder rolls down it (see {@link BoulderLauncherBlockEntity}).
 */
public class BoulderLauncherBlock extends TickingBlock<BoulderLauncherBlockEntity> {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public BoulderLauncherBlock(Properties props) {
        super(props, DungeonBlocks.BOULDER_BE::get);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
    }
}
