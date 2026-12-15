package com.avatarawakens.korraforge.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Sleeping Stone: a ghostly outline you fall through, until the room's puzzle is solved and it wakes into a bridge. */
public class SleepingStoneBlock extends Block {
    public static final BooleanProperty AWAKE = BooleanProperty.create("awake");

    public SleepingStoneBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(AWAKE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(AWAKE);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(AWAKE) ? Shapes.block() : Shapes.empty();
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return !state.getValue(AWAKE);
    }

    @Override
    public boolean skipRendering(BlockState state, BlockState other, net.minecraft.core.Direction dir) {
        return other.is(this) && other.getValue(AWAKE) == state.getValue(AWAKE);
    }

    public static void setAll(Level level, BlockPos center, int radius, boolean awake) {
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-radius, -radius / 2, -radius), center.offset(radius, radius / 2, radius))) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof SleepingStoneBlock && s.getValue(AWAKE) != awake) {
                level.setBlock(p, s.setValue(AWAKE, awake), Block.UPDATE_CLIENTS);
                if (awake && level instanceof ServerLevel sl) {
                    sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s.setValue(AWAKE, true)), p.getX() + 0.5,
                            p.getY() + 0.5, p.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.05);
                }
            }
        }
    }
}
