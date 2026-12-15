package com.avatarawakens.korraforge.dungeon;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** Puzzle Controller: hidden under a puzzle room's floor (see {@link PuzzleControllerBlockEntity}). */
public class PuzzleControllerBlock extends TickingBlock<PuzzleControllerBlockEntity> {
    public PuzzleControllerBlock(Properties props) {
        super(props, DungeonBlocks.PUZZLE_CONTROLLER_BE::get);
        registerDefaultState(stateDefinition.any().setValue(PuzzleType.PROPERTY, PuzzleType.SEQUENCE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(PuzzleType.PROPERTY);
    }
}
