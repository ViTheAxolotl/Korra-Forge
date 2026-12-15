package com.avatarawakens.korraforge.core;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Consumer;

/**
 * A small, fast projectile drawn with particles that hits the first creature it touches: used by the simpler
 * Avatar Awakens moves (GaleDarts, RockShard, Stiletto). It stops at walls and at the end of its range.
 */
public class Shot extends ActiveAbility {
    private final String abilityName;
    private Vec3 location;
    private final Vec3 origin;
    private final Vec3 direction;
    private final double blocksPerTick;
    private final double range;
    private final float damage;
    private final double collisionRadius;
    private final double knockback;
    private final ParticleOptions particle;
    private final int particleCount;
    private Consumer<LivingEntity> onHit;
    private Runnable onEnd;

    public Shot(ServerPlayer player, BendingPlayer bp, String abilityName, Vec3 origin, Vec3 direction, double blocksPerTick,
                double range, float damage, double collisionRadius, double knockback, ParticleOptions particle, int particleCount) {
        super(player, bp);
        this.abilityName = abilityName;
        this.origin = origin;
        this.location = origin;
        this.direction = direction.normalize();
        this.blocksPerTick = blocksPerTick;
        this.range = range;
        this.damage = damage;
        this.collisionRadius = collisionRadius;
        this.knockback = knockback;
        this.particle = particle;
        this.particleCount = particleCount;
    }

    /** Extra effect on whatever it hits (after the damage). */
    public Shot onHit(Consumer<LivingEntity> effect) {
        this.onHit = effect;
        return this;
    }

    /** Effect where the shot ends (hit, wall or out of range). */
    public Shot onEnd(Runnable effect) {
        this.onEnd = effect;
        return this;
    }

    public Vec3 location() { return location; }

    /** Aim from the origin at whoever is under the crosshair, or else where the player is looking. */
    public static Vec3 aim(ServerPlayer player, Vec3 from, double range) {
        LivingEntity target = Util.targetEntity(player, range);
        Vec3 to = target != null ? target.getBoundingBox().getCenter() : Util.targetPoint(player, range);
        Vec3 d = to.subtract(from);
        return d.lengthSqr() < 1.0e-4 ? player.getLookAngle() : d.normalize();
    }

    @Override
    public String name() { return abilityName; }

    @Override
    public boolean tick() {
        for (double moved = 0; moved < blocksPerTick; moved += 0.5) {
            location = location.add(direction.scale(Math.min(0.5, blocksPerTick - moved)));
            if (location.distanceToSqr(origin) > range * range || Util.isSolid(level, BlockPos.containing(location))) {
                end();
                return false;
            }
            List<LivingEntity> hit = Util.livingAround(level, location, collisionRadius, player);
            if (!hit.isEmpty()) {
                LivingEntity target = hit.get(0);
                Util.damage(target, player, damage);
                if (knockback > 0) Util.setVelocity(target, target.getDeltaMovement().add(direction.scale(knockback)).add(0, 0.15, 0));
                if (onHit != null) onHit.accept(target);
                end();
                return false;
            }
            Util.particles(level, particle, location, particleCount, 0.05, 0.0);
        }
        return true;
    }

    private void end() {
        if (onEnd != null) onEnd.run();
    }
}
