package com.avatarawakens.korraforge.ability.water.ice;

import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.FakeBlocks;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.TempBlocks;
import com.avatarawakens.korraforge.core.Util;
import com.avatarawakens.korraforge.ability.water.WaterUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * A selected ice source that can be shot as a chunk of ice. Shared by IceBlast and IceSpike's blast.
 * While selected, the source shows snowflakes. Once launched, it flies as a (visual-only) ice block, hurts and
 * slows the first thing it hits, and shatters on walls.
 */
public class IceProjectile extends ActiveAbility {
    static final long SELECT_TIMEOUT = 15_000;
    /** How long the hole left by the source stays open. */
    static final long SOURCE_REGROW = 10_000;

    public static final class Stats {
        final String name;
        final double selectRange, range, collisionRadius;
        final float damage;
        final double blocksPerTick;
        final int slowAmplifier, slowTicks;
        final long slowCooldown;

        public Stats(String name, double selectRange, double range, float damage, double collisionRadius, double blocksPerTick,
                     int slowAmplifier, int slowTicks, long slowCooldown) {
            this.name = name;
            this.selectRange = selectRange;
            this.range = range;
            this.damage = damage;
            this.collisionRadius = collisionRadius;
            this.blocksPerTick = blocksPerTick;
            this.slowAmplifier = slowAmplifier;
            this.slowTicks = slowTicks;
            this.slowCooldown = slowCooldown;
        }
    }

    private final Stats stats;
    private final BlockPos source;
    boolean launched;
    private Vec3 location;
    private Vec3 direction;
    private BlockPos shown;

    public IceProjectile(ServerPlayer player, BendingPlayer bp, Stats stats, BlockPos source) {
        super(player, bp);
        this.stats = stats;
        this.source = source;
    }

    @Override
    public String name() { return stats.name; }

    public boolean isLaunched() { return launched; }

    public void launch() {
        launched = true;
        // The ice pops up out of the surface first. Fired straight from inside a frozen lake, it used to hit the ice
        // right next to it on the first step and shatter before it went anywhere.
        location = liftedStart();
        double range = Scaling.of("Range", stats.range);
        // Aim assist: if someone is under the crosshair, fly straight at them; otherwise where you're looking.
        LivingEntity target = Util.targetEntity(player, range);
        Vec3 aim = target != null ? target.getBoundingBox().getCenter() : Util.targetPoint(player, range);
        direction = aim.subtract(location);
        if (direction.lengthSqr() < 1.0e-4) direction = player.getLookAngle();
        direction = direction.normalize();
        // The ice is pulled out of the source; the hole fills back in later. (Only real, non-bent blocks.)
        if (!TempBlocks.isTemp(level, source)) {
            TempBlocks.place(level, source, Blocks.AIR.defaultBlockState(), SOURCE_REGROW, player, 2);
        }
        Util.sound(level, location, SoundEvents.GLASS_HIT, 1.0f, 1.4f);
    }

    /** A clear spot just above the source, or (if it's buried) just in front of the player. */
    private Vec3 liftedStart() {
        Vec3 base = Vec3.atCenterOf(source);
        for (double up = 1.0; up <= 2.0; up += 0.5) {
            Vec3 p = base.add(0, up, 0);
            if (!Util.isSolid(level, BlockPos.containing(p))) return p;
        }
        return player.getEyePosition().add(player.getLookAngle().scale(1.5));
    }

    @Override
    public boolean tick() {
        if (!launched) {
            if (elapsed() > SELECT_TIMEOUT || !IceUtil.isIceSource(level, source)) return false;
            if (player.position().distanceToSqr(Vec3.atCenterOf(source)) > (stats.selectRange + 4) * (stats.selectRange + 4)) return false;
            if (ticks % 4 == 0) Util.particles(level, ParticleTypes.SNOWFLAKE, Vec3.atCenterOf(source).add(0, 0.7, 0), 6, 0.3, 0.0);
            return true;
        }
        for (double moved = 0; moved < Scaling.of("Speed", stats.blocksPerTick); moved += 0.5) {
            location = location.add(direction.scale(0.5));
            if (location.distanceTo(Vec3.atCenterOf(source)) > Scaling.of("Range", stats.range) + 2) {
                shatter();
                return false;
            }
            BlockPos pos = BlockPos.containing(location);
            if (Util.isSolid(level, pos)) {
                shatter();
                return false;
            }
            List<LivingEntity> hit = Util.livingAround(level, location, stats.collisionRadius - 0.5, player);
            if (!hit.isEmpty()) {
                LivingEntity target = hit.get(0);
                Util.damage(target, player, stats.damage);
                IceUtil.slow(target, stats.slowAmplifier, stats.slowTicks, stats.slowCooldown);
                shatter();
                return false;
            }
        }
        BlockPos head = BlockPos.containing(location);
        if (!head.equals(shown)) {
            if (shown != null) FakeBlocks.hide(level, shown);
            shown = WaterUtil.show(level, head, Blocks.PACKED_ICE.defaultBlockState(), 250) ? head : null;
        }
        Util.particles(level, ParticleTypes.SNOWFLAKE, location, 3, 0.2, 0.0);
        return true;
    }

    private void shatter() {
        Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), location, 25, 0.4, 0.1);
        Util.sound(level, location, SoundEvents.GLASS_BREAK, 1.0f, 1.0f);
    }

    @Override
    public void onRemove() {
        if (shown != null) FakeBlocks.hide(level, shown);
    }
}
