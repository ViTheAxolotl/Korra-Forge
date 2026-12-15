package com.avatarawakens.korraforge.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;

/** Wind Chime (Air Temple): rings its own note. Ring them back in the order the tower plays. */
public class ChimeBlock extends PuzzleNodeBlock {
    private static final float[] PITCH = {0.6f, 0.8f, 1.0f, 1.2f, 1.5f, 1.8f};

    public ChimeBlock(Properties props) {
        super(props);
    }

    @Override
    public void flash(ServerLevel level, BlockPos pos, BlockState state, int index, float volume) {
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1.5f * volume, PITCH[index % PITCH.length]);
        level.sendParticles(ParticleTypes.NOTE, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 1, 0, 0, 0, index / 24.0);
        level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.4, 0.4, 0.4, 0.02);
    }
}
