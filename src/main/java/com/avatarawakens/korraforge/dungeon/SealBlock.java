package com.avatarawakens.korraforge.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Elemental Seal: a glowing barrier in a dungeon doorway. Fight rooms close theirs while guards are alive; puzzle
 * rooms open theirs when solved. Open, it's invisible and you walk through it. Can't be broken.
 */
public class SealBlock extends Block {
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    /** Opened by a puzzle (true) or by beating a fight room's guards (false). */
    public static final BooleanProperty PUZZLE = BooleanProperty.create("puzzle");

    public SealBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(OPEN, false).setValue(PUZZLE, false).setValue(Theme.PROPERTY, Theme.AIR));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(OPEN, PUZZLE, Theme.PROPERTY);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return state.getValue(OPEN) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(OPEN) ? Shapes.empty() : Shapes.block();
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(OPEN) ? Shapes.empty() : Shapes.block();
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0f;
    }

    /** Open or close every puzzle (or fight) seal within the radius. */
    public static void setAll(Level level, BlockPos center, int radius, boolean open, boolean puzzle) {
        boolean changed = false;
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-radius, -radius / 2, -radius), center.offset(radius, radius / 2, radius))) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof SealBlock && s.getValue(PUZZLE) == puzzle && s.getValue(OPEN) != open) {
                level.setBlock(p, s.setValue(OPEN, open), Block.UPDATE_CLIENTS);
                if (level instanceof ServerLevel sl) {
                    sl.sendParticles(open ? ParticleTypes.END_ROD : ParticleTypes.ENCHANT, p.getX() + 0.5, p.getY() + 0.5,
                            p.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.02);
                }
                changed = true;
            }
        }
        if (changed) {
            level.playSound(null, center, open ? SoundEvents.BEACON_DEACTIVATE : SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0f, open ? 1.2f : 0.8f);
        }
    }
}
