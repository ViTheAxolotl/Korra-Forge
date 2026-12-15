package com.avatarawakens.korraforge.combo;

import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * A small moving trail of particles, ProjectKorra's FireComboStream: used by FireKick, FireSpin, JetBlaze,
 * AirSweep and IceBullet. The combo that owns it decides what happens when it touches something.
 */
final class Stream {
    Vec3 location;
    final Vec3 origin;
    final Vec3 direction;
    final double speed;
    final double range;
    ParticleOptions particle;
    int density = 1;
    double spread;
    boolean collides = true;
    double collisionRadius = 2.0;
    int delay;
    boolean alive = true;

    Stream(Vec3 origin, Vec3 direction, double range, double speed, ParticleOptions particle) {
        this.origin = origin;
        this.location = origin;
        this.direction = direction.lengthSqr() < 1.0e-6 ? new Vec3(0, 0, 1) : direction.normalize();
        this.range = range;
        this.speed = speed;
        this.particle = particle;
    }

    /** Move one tick. Returns false once the stream is finished (out of range or hit a wall). */
    boolean tick(ServerLevel level) {
        if (!alive) return false;
        if (delay > 0) {
            delay--;
            return true;
        }
        if (Util.isSolid(level, BlockPos.containing(location))) {
            alive = false;
            return false;
        }
        Util.particles(level, particle, location, density, spread, 0.0);
        location = location.add(direction.scale(speed));
        if (location.distanceToSqr(origin) > range * range) alive = false;
        return alive;
    }
}
