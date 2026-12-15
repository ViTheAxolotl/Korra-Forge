package com.avatarawakens.korraforge.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Rolls a boulder (a rounded 3 x 3 x 3 lump of cobblestone, placed and cleared block by block, so there is no
 * entity to track) down the corridor the launcher faces. The launcher sits at the height of the boulder's middle. It
 * starts when a survival player is in the corridor between 10 blocks and the full length away from it; the boulder
 * flings anything it meets and stops after Length blocks, and the launcher re-arms half a minute later. Players dodge
 * into side niches.
 */
public class BoulderLauncherBlockEntity extends DungeonBlockEntity {
    private static final BlockState ROCK = Blocks.COBBLESTONE.defaultBlockState();
    private int length = 16;
    private int step = -1;
    private long armedAt;

    public BoulderLauncherBlockEntity(BlockPos pos, BlockState st) {
        super(DungeonBlocks.BOULDER_BE.get(), pos, st);
    }

    private Direction facing() {
        return getBlockState().hasProperty(BoulderLauncherBlock.FACING) ? getBlockState().getValue(BoulderLauncherBlock.FACING) : Direction.SOUTH;
    }

    @Override
    public void serverTick() {
        ServerLevel sl = serverLevel();
        long t = level.getGameTime();
        Direction d = facing();
        if (step >= 0) {
            if (t % 4 == 0) advance(sl, d);
            return;
        }
        if (t % 10 != 0 || t < armedAt) return;
        BlockPos a = worldPosition.relative(d, 10), b = worldPosition.relative(d, length);
        AABB lane = new AABB(a).minmax(new AABB(b)).inflate(1.0, 2.0, 1.0);
        for (Player p : sl.getEntitiesOfClass(Player.class, lane)) {
            if (!p.isSpectator() && !p.isCreative()) {
                step = 0;
                sl.playSound(null, worldPosition, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 1.5f, 0.5f);
                setChanged();
                return;
            }
        }
    }

    /** The 3 x 3 cross-section with its corners left off. */
    private static boolean inLump(int side, int up) {
        return !(Math.abs(side) == 1 && Math.abs(up) == 1);
    }

    private void layer(ServerLevel sl, Direction d, int dist, boolean place) {
        if (dist < 1) return;
        Direction side = d.getClockWise();
        for (int s = -1; s <= 1; s++) {
            for (int u = -1; u <= 1; u++) {
                if (!inLump(s, u)) continue;
                BlockPos p = worldPosition.relative(d, dist).relative(side, s).above(u);
                BlockState cur = sl.getBlockState(p);
                if (place) {
                    if (cur.isAir() || cur.canBeReplaced()) sl.setBlock(p, ROCK, Block.UPDATE_ALL);
                } else if (cur.is(ROCK.getBlock())) {
                    sl.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
    }

    private void advance(ServerLevel sl, Direction d) {
        int front = step + 1;
        if (front > length) {
            for (int k = step - 1; k <= step + 1; k++) layer(sl, d, k, false);   // dissolve what is left
            sl.sendParticles(ParticleTypes.POOF, worldPosition.relative(d, step).getX() + 0.5, worldPosition.getY(), worldPosition.relative(d, step).getZ() + 0.5, 20, 1, 1, 1, 0.05);
            sl.playSound(null, worldPosition.relative(d, step), SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 1.5f, 0.6f);
            step = -1;
            armedAt = level.getGameTime() + 600;
            setChanged();
            return;
        }
        // whoever is in the way is flung ahead of it
        BlockPos c = worldPosition.relative(d, front);
        AABB box = new AABB(c).inflate(1.0, 1.0, 1.0);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, box)) {
            if (e instanceof Player p && (p.isSpectator() || p.isCreative())) continue;
            e.hurt(sl.damageSources().generic(), 8.0f);
            e.setDeltaMovement(d.getStepX() * 1.2, 0.45, d.getStepZ() * 1.2);
            e.hurtMarked = true;
        }
        layer(sl, d, front, true);
        layer(sl, d, front - 3, false);
        sl.playSound(null, c, SoundEvents.STONE_STEP, SoundSource.BLOCKS, 1.2f, 0.5f);
        sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, c.getX() + 0.5, c.getY() + 0.2, c.getZ() + 0.5, 2, 0.8, 0.1, 0.8, 0.0);
        step++;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Length", length);
        tag.putInt("Step", step);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Length")) length = Math.max(4, Math.min(40, tag.getInt("Length")));
        step = tag.getInt("Step");
        if (!tag.contains("Step")) step = -1;
    }
}
