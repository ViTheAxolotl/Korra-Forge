package com.avatarawakens.korraforge.core;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Something thrown that lights up where it lands (Flare, Glowstick): it arcs through the air, sticks to the first
 * block it hits, and leaves a light there for 5 minutes (see PlacedBlock).
 */
public class ThrownLight extends ActiveAbility {
    private final String key;
    private final ParticleOptions particle;
    private final int cap;
    private final double revealRadius;
    private final boolean fizzlesInWater;
    private Vec3 location;
    private Vec3 velocity;

    public ThrownLight(ServerPlayer player, BendingPlayer bp, String key, ParticleOptions particle, int cap, double revealRadius,
                       boolean fizzlesInWater, double speed) {
        super(player, bp);
        this.key = key;
        this.particle = particle;
        this.cap = cap;
        this.revealRadius = revealRadius;
        this.fizzlesInWater = fizzlesInWater;
        this.location = player.getEyePosition().add(player.getLookAngle().scale(0.5));
        this.velocity = player.getLookAngle().scale(speed);
    }

    @Override
    public String name() { return key; }

    @Override
    public boolean tick() {
        if (ticks > 80) {
            stick(BlockPos.containing(location));
            return false;
        }
        for (int i = 0; i < 4; i++) {
            Vec3 next = location.add(velocity.scale(0.25));
            BlockPos np = BlockPos.containing(next);
            if (fizzlesInWater && level.getFluidState(np).is(FluidTags.WATER)) {
                Util.particles(level, ParticleTypes.SMOKE, next, 8, 0.2, 0.02);
                Util.sound(level, next, SoundEvents.FIRE_EXTINGUISH, 0.6f, 1.5f);
                return false;
            }
            if (Util.isSolid(level, np) || level.getFluidState(np).is(FluidTags.LAVA)) {
                stick(BlockPos.containing(location));
                return false;
            }
            location = next;
        }
        velocity = velocity.add(0, -0.05, 0).scale(0.99);
        Util.particles(level, particle, location, 2, 0.05, 0.0);
        return true;
    }

    private void stick(BlockPos pos) {
        BlockState light = PlacedBlock.lightFor(level, pos);
        if (light == null || !PlacedBlock.place(player, bp, key, pos, light, PlacedBlock.FIVE_MINUTES, cap, particle, revealRadius)) {
            Util.particles(level, ParticleTypes.SMOKE, location, 6, 0.1, 0.01);
            return;
        }
        Util.particles(level, particle, Vec3.atCenterOf(pos), 12, 0.25, 0.02);
        Util.sound(level, Vec3.atCenterOf(pos), SoundEvents.LANTERN_PLACE, 0.8f, 1.3f);
    }
}
