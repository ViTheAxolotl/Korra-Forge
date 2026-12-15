package com.avatarawakens.korraforge.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Runs the vents (see {@link VentBlock}). */
public class VentBlockEntity extends DungeonBlockEntity {
    public VentBlockEntity(BlockPos pos, BlockState st) {
        super(DungeonBlocks.VENT_BE.get(), pos, st);
    }

    @Override
    public void serverTick() {
        if (!(getBlockState().getBlock() instanceof VentBlock v)) return;
        ServerLevel sl = serverLevel();
        long t = level.getGameTime();
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY(), z = worldPosition.getZ() + 0.5;
        switch (v.kind) {
            case UPDRAFT, SKY_UPDRAFT -> {
                boolean sky = v.kind == VentBlock.Kind.SKY_UPDRAFT;
                double bottom = sky ? y - 96 : y, top = sky ? y + 4 : y + 12;
                if (t % 4 == 0) {
                    double py = sky ? y - 2 - sl.random.nextDouble() * 30 : y + 0.5 + sl.random.nextDouble() * 11;
                    sl.sendParticles(ParticleTypes.CLOUD, x, py, z, 2, 0.4, 0.5, 0.4, 0.01);
                }
                // The lift is narrower than the 3x3 holes (just over the vent block), so at the top you can step off
                // onto the floor; crouch to sink back down through it.
                double w = sky ? 1.2 : 0.75;
                for (Entity e : sl.getEntities((Entity) null, new AABB(x - w, bottom, z - w, x + w, top, z + w),
                        e -> (e instanceof LivingEntity) && !e.isSpectator() && !e.isPassenger())) {
                    if (e instanceof Player p && p.getAbilities().flying) continue;
                    Vec3 m = e.getDeltaMovement();
                    e.fallDistance = 0;
                    if (e.isShiftKeyDown()) {
                        if (m.y < -0.25 || m.y > -0.15) {
                            e.setDeltaMovement(m.x, -0.2, m.z);
                            e.hurtMarked = true;
                        }
                        continue;
                    }
                    double up = e.getY() > top - 2.5 ? 0.25 : sky ? 0.9 : 0.55;
                    if (m.y < up) {
                        e.setDeltaMovement(m.x, up, m.z);
                        e.hurtMarked = true;
                    }
                }
            }
            case CURRENT -> {
                Direction d = getBlockState().hasProperty(CurrentBlock.FACING) ? getBlockState().getValue(CurrentBlock.FACING) : Direction.SOUTH;
                if (t % 6 == 0) sl.sendParticles(ParticleTypes.BUBBLE, x + d.getStepX() * 2, y + 0.5, z + d.getStepZ() * 2, 2, 0.5, 0.4, 0.5, 0.05);
                AABB box = new AABB(x - 1.5, y - 2, z - 1.5, x + 1.5, y + 2, z + 1.5).move(d.getStepX() * 2.0, 0, d.getStepZ() * 2.0);
                for (Entity e : sl.getEntities((Entity) null, box, e -> e instanceof LivingEntity && e.isInWater() && !e.isSpectator() && !e.isPassenger())) {
                    if (e instanceof Player p && p.getAbilities().flying) continue;
                    Vec3 m = e.getDeltaMovement();
                    e.setDeltaMovement(m.x + d.getStepX() * 0.025, m.y, m.z + d.getStepZ() * 0.025);
                    e.hurtMarked = true;
                }
            }
            case FIRE -> {
                // 1.5 s of flame, 2.5 s rest; neighbouring vents are offset so the bridge has a rhythm.
                long phase = (t + (worldPosition.getX() + worldPosition.getZ()) * 10L) % 80;
                if (phase >= 30) return;
                if (phase == 0) level.playSound(null, worldPosition, SoundEvents.BLAZE_SHOOT, SoundSource.BLOCKS, 0.8f, 0.8f);
                if (t % 2 == 0) sl.sendParticles(ParticleTypes.FLAME, x, y + 1.6, z, 8, 0.2, 0.6, 0.2, 0.02);
                for (Entity e : sl.getEntities((Entity) null, new AABB(x - 0.7, y + 1, z - 0.7, x + 0.7, y + 3.5, z + 0.7),
                        e -> e instanceof LivingEntity && !e.fireImmune())) {
                    e.setSecondsOnFire(3);
                    e.hurt(sl.damageSources().inFire(), 2f);
                }
            }
        }
    }
}
