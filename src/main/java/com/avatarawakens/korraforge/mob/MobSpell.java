package com.avatarawakens.korraforge.mob;

import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Something a bending mob has set going: a flying bolt, an expanding ring, an earth trap... Ticked by the mob that
 * cast it (BenderMob.tick); it ends when tick() returns false or the mob is gone.
 */
public abstract class MobSpell {
    protected final BenderMob caster;
    protected final ServerLevel level;
    protected int ticks;

    protected MobSpell(BenderMob caster) {
        this.caster = caster;
        this.level = (ServerLevel) caster.level();
    }

    /** One tick. False when it's over. */
    public abstract boolean tick();

    /** Who a mob's bending can hit: anything alive except bending mobs (they don't fight each other) and spectators. */
    public static boolean hittable(BenderMob caster, Entity e) {
        return e instanceof LivingEntity l && l != caster && l.isAlive() && !l.isSpectator() && !(l instanceof BenderMob)
                && !(l instanceof Player p && p.isCreative());
    }

    // ---- a flying bolt (water shot, fireball, boulder, gust...) ----

    public static class Bolt extends MobSpell {
        private Vec3 pos;
        private final Vec3 origin, dir;
        private final double speed, range, radius, knockback;
        private final float damage;
        private final ParticleOptions particle;
        private final int count;
        private Consumer<LivingEntity> onHit;
        private Set<Entity> shared;

        public Bolt(BenderMob caster, Vec3 from, Vec3 dir, double speed, double range, float damage, double radius,
                    double knockback, ParticleOptions particle, int count) {
            super(caster);
            this.pos = from;
            this.origin = from;
            this.dir = dir.normalize();
            this.speed = speed;
            this.range = range;
            this.damage = damage;
            this.radius = radius;
            this.knockback = knockback;
            this.particle = particle;
            this.count = count;
        }

        public Bolt onHit(Consumer<LivingEntity> effect) {
            onHit = effect;
            return this;
        }

        /** Bolts fired together (a fan) share who they've hit, so one target is only hit once. */
        public Bolt sharing(Set<Entity> hitSet) {
            shared = hitSet;
            return this;
        }

        @Override
        public boolean tick() {
            for (double moved = 0; moved < speed; moved += 0.5) {
                pos = pos.add(dir.scale(Math.min(0.5, speed - moved)));
                if (pos.distanceToSqr(origin) > range * range || Util.isSolid(level, BlockPos.containing(pos))) return false;
                List<Entity> hit = level.getEntities(caster, new AABB(pos, pos).inflate(radius + 0.3),
                        e -> hittable(caster, e) && e.getBoundingBox().inflate(radius).contains(pos) && (shared == null || !shared.contains(e)));
                if (!hit.isEmpty()) {
                    LivingEntity t = (LivingEntity) hit.get(0);
                    if (shared != null) shared.add(t);
                    caster.hitWithBending(t, damage);
                    if (knockback > 0) Util.setVelocity(t, t.getDeltaMovement().add(dir.scale(knockback)).add(0, 0.15 + knockback * 0.1, 0));
                    if (onHit != null) onHit.accept(t);
                    return false;
                }
                Util.particles(level, particle, pos, count, 0.06, 0.0);
            }
            return ++ticks < 200;
        }
    }

    // ---- a ring that spreads out over the ground (Shockwave, Downdraft) ----

    public static class Ring extends MobSpell {
        private final Vec3 center;
        private final double maxRadius;
        private final int growTicks;
        private final float damage;
        private final double push, lift;
        private final ParticleOptions particle;
        private final Set<Entity> done = new HashSet<>();
        private boolean groundOnly;

        /** Only hits what's standing on the ground (jump over it). */
        public Ring groundOnly() {
            groundOnly = true;
            return this;
        }

        public Ring(BenderMob caster, Vec3 center, double maxRadius, int growTicks, float damage, double push, double lift,
                    ParticleOptions particle) {
            super(caster);
            this.center = center;
            this.maxRadius = maxRadius;
            this.growTicks = Math.max(1, growTicks);
            this.damage = damage;
            this.push = push;
            this.lift = lift;
            this.particle = particle;
        }

        @Override
        public boolean tick() {
            ticks++;
            double r = maxRadius * ticks / growTicks;
            int points = Math.max(8, (int) (r * 6));
            for (int i = 0; i < points; i++) {
                double a = Math.PI * 2 * i / points;
                Util.particles(level, particle, center.add(Math.cos(a) * r, 0.2, Math.sin(a) * r), 1, 0.05, 0.0);
            }
            for (Entity e : level.getEntities(caster, new AABB(center, center).inflate(r + 1, 2.5, r + 1), e -> hittable(caster, e))) {
                if (done.contains(e)) continue;
                double dx = e.getX() - center.x, dz = e.getZ() - center.z;
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > r + 0.6) continue;
                if (groundOnly && d < r - 1.5) { done.add(e); continue; }   // the wave already passed under them
                if (groundOnly && !e.onGround()) continue;
                done.add(e);
                caster.hitWithBending((LivingEntity) e, damage);
                Vec3 away = d < 0.01 ? Vec3.ZERO : new Vec3(dx / d, 0, dz / d);
                Util.setVelocity(e, e.getDeltaMovement().add(away.scale(push)).add(0, lift, 0));
            }
            return ticks < growTicks;
        }
    }

    // ---- EarthGrab: holds the target in place until it breaks out (3 swings) or time runs out ----

    public static class Grab extends MobSpell {
        private final LivingEntity target;
        private final Vec3 at;
        private final int maxTicks;
        private int swings;
        private boolean wasSwinging;

        public Grab(BenderMob caster, LivingEntity target, int maxTicks) {
            super(caster);
            this.target = target;
            this.at = target.position();
            this.maxTicks = maxTicks;
        }

        @Override
        public boolean tick() {
            if (!target.isAlive() || ++ticks > maxTicks) return end();
            if (target instanceof Player p) {
                // Each new arm swing (left click) chips at the earth around your legs.
                if (p.swinging && !wasSwinging) {
                    swings++;
                    Util.particles(level, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,
                            net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState()), target.position().add(0, 0.4, 0), 12, 0.3, 0.1);
                    caster.playBendingSound(target.position(), net.minecraft.sounds.SoundEvents.GRAVEL_BREAK, 1.0f, 1.0f);
                }
                wasSwinging = p.swinging;
                if (swings >= 3) return end();
            }
            if (Math.abs(target.getX() - at.x) > 0.1 || Math.abs(target.getZ() - at.z) > 0.1) target.teleportTo(at.x, target.getY(), at.z);
            Vec3 v = target.getDeltaMovement();
            Util.setVelocity(target, new Vec3(0, Math.min(v.y, 0), 0));
            if (ticks % 4 == 0) {
                Util.particles(level, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,
                        net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState()), target.position().add(0, 0.3, 0), 4, 0.3, 0.0);
            }
            return true;
        }

        private boolean end() {
            Util.particles(level, ParticleTypes.POOF, target.position().add(0, 0.3, 0), 6, 0.3, 0.02);
            return false;
        }
    }

    // ---- run something a few ticks later (a volley of darts, daggers...) ----

    public static class Later extends MobSpell {
        private final int delay;
        private final Runnable action;

        public Later(BenderMob caster, int delay, Runnable action) {
            super(caster);
            this.delay = delay;
            this.action = action;
        }

        @Override
        public boolean tick() {
            if (++ticks >= delay) {
                if (caster.isAlive() && !caster.isChiBlocked()) action.run();
                return false;
            }
            return true;
        }
    }

    // ---- particles that follow the mob for a while (FireJet's flames) ----

    public static class Trail extends MobSpell {
        private final int length;
        private final ParticleOptions particle;

        public Trail(BenderMob caster, int length, ParticleOptions particle) {
            super(caster);
            this.length = length;
            this.particle = particle;
        }

        @Override
        public boolean tick() {
            Util.particles(level, particle, caster.position().add(0, 0.3, 0), 4, 0.15, 0.02);
            caster.fallDistance = 0;
            return ++ticks < length;
        }
    }
}
