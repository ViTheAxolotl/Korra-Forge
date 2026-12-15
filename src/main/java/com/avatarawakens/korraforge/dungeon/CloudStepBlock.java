package com.avatarawakens.korraforge.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Cloud Step (2.8.0): a block of cloud you can stand on, but not for long. A little after you step onto one it thins
 * to nothing (you fall through it), and a few seconds later it condenses again. A "steady" cloud never fades by being
 * walked on: it only fades when something blows it away (the Storm Warden's Rend the Clouds), and then it returns too.
 */
public class CloudStepBlock extends Block {
    public static final BooleanProperty FADED = BooleanProperty.create("faded");
    public static final BooleanProperty STEADY = BooleanProperty.create("steady");
    /** Ticks from the step to the fade, and from the fade to the return. */
    private static final int FADE_DELAY = 14, RETURN_DELAY = 90;

    public CloudStepBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FADED, false).setValue(STEADY, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FADED, STEADY);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(FADED) ? Shapes.empty() : Shapes.block();
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(FADED) ? Shapes.empty() : Shapes.block();
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return state.getValue(FADED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(FADED);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (level.isClientSide || state.getValue(FADED) || state.getValue(STEADY) || !(entity instanceof LivingEntity)) return;
        if (!level.getBlockTicks().hasScheduledTick(pos, this)) level.scheduleTick(pos, this, FADE_DELAY);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(FADED)) {
            level.setBlock(pos, state.setValue(FADED, false), Block.UPDATE_CLIENTS);
            level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 4, 0.3, 0.1, 0.3, 0.01);
        } else {
            fade(level, pos, state);
        }
    }

    private static void fade(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state.setValue(FADED, true), Block.UPDATE_CLIENTS);
        level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 8, 0.35, 0.2, 0.35, 0.02);
        level.playSound(null, pos, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 0.5f, 1.4f);
        level.scheduleTick(pos, state.getBlock(), RETURN_DELAY);
    }

    /** Blows away every cloud step within the radius (flat), steady or not: they come back a few seconds later. */
    public static void fadeAround(ServerLevel level, Vec3 center, int radius) {
        BlockPos c = BlockPos.containing(center);
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-radius, -4, -radius), c.offset(radius, 2, radius))) {
            if (p.distToLowCornerSqr(center.x, p.getY(), center.z) > radius * radius) continue;
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof CloudStepBlock && !s.getValue(FADED)) fade(level, p.immutable(), s);
        }
    }
}
