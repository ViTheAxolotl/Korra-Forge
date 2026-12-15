package com.avatarawakens.korraforge.dungeon;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** Guard Spawner: the glyph in a fight room's floor (see {@link GuardSpawnerBlockEntity}). */
public class GuardSpawnerBlock extends TickingBlock<GuardSpawnerBlockEntity> {
    public GuardSpawnerBlock(Properties props) {
        super(props, DungeonBlocks.GUARD_SPAWNER_BE::get);
        registerDefaultState(stateDefinition.any().setValue(Theme.PROPERTY, Theme.AIR));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(Theme.PROPERTY);
    }
}
