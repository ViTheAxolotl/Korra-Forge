package com.avatarawakens.korraforge.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A block in a SEQUENCE puzzle (Wind Chime, Brazier): the controller shows the order on them, players repeat it. */
public abstract class PuzzleNodeBlock extends Block {
    protected PuzzleNodeBlock(Properties props) {
        super(props);
    }

    /** Light up / ring for a moment (the controller showing the order, or a player pressing it). */
    public abstract void flash(ServerLevel level, BlockPos pos, BlockState state, int index, float volume);

    /** A wrong answer: back to the resting look. */
    public void douse(Level level, BlockPos pos, BlockState state) {}

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        PuzzleControllerBlockEntity c = PuzzleControllerBlockEntity.near(level, pos);
        if (c != null) c.press(pos.immutable());
        return InteractionResult.CONSUME;
    }
}
