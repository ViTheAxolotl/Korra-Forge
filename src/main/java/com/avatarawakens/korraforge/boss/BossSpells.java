package com.avatarawakens.korraforge.boss;

import com.avatarawakens.korraforge.core.Util;
import com.avatarawakens.korraforge.mob.BenderMob;
import com.avatarawakens.korraforge.mob.MobSpell;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/** The bosses' own spells (on top of the grunts' Bolt, Ring, Grab...). */
public final class BossSpells {
    private BossSpells() {}

    static List<Entity> around(MobSpell s, BenderMob caster, Vec3 c, double r, double h) {
        return caster.level().getEntities(caster, new AABB(c, c).inflate(r, h, r), e -> MobSpell.hittable(caster, e));
    }

    /** Tornado: a funnel that drifts toward its target, pulling things in and throwing them up. */
    public static class Tornado extends MobSpell {
        private Vec3 pos;
        private final LivingEntity target;
        private final int life;
        private final float damage;

        public Tornado(BenderMob caster, Vec3 from, LivingEntity target, int life, float damage) {
            super(caster);
            this.pos = from;
            this.target = target;
            this.life = life;
            this.damage = damage;
        }

        @Override
        public boolean tick() {
            ticks++;
            if (target.isAlive()) {
                Vec3 to = new Vec3(target.getX(), pos.y, target.getZ()).subtract(pos);
                if (to.lengthSqr() > 0.01) pos = pos.add(to.normalize().scale(0.18));
            }
            BlockPos ground = BlockPos.containing(pos);
            if (Util.isSolid(level, ground)) pos = pos.add(0, 1, 0);
            else if (!Util.isSolid(level, ground.below())) pos = pos.add(0, -0.5, 0);
            for (int i = 0; i < 6; i++) {
                double y = (ticks * 0.3 + i) % 6, a = ticks * 0.6 + i * 1.05, r = 0.4 + y * 0.35;
                Util.particles(level, ParticleTypes.CLOUD, pos.add(Math.cos(a) * r, y, Math.sin(a) * r), 1, 0.02, 0.0);
            }
            for (Entity e : around(this, caster, pos.add(0, 2, 0), 3.2, 3.5)) {
                Vec3 in = pos.subtract(e.position()).multiply(1, 0, 1);
                double d = in.length();
                Vec3 pull = d > 0.3 ? in.normalize().scale(0.18) : Vec3.ZERO;
                Util.setVelocity(e, e.getDeltaMovement().multiply(0.6, 0, 0.6).add(pull).add(0, d < 1.5 ? 0.45 : 0.15, 0));
                e.fallDistance = 0;
                if (ticks % 20 == 0 && e instanceof LivingEntity l) caster.hitWithBending(l, damage);
            }
            return ticks < life;
        }
    }

    /** Hold a target in place (Suffocate, Frost Prison): it takes damage over time until it breaks free (3 swings). */
    public static class Hold extends MobSpell {
        private final LivingEntity target;
        private final Vec3 at;
        private final int max;
        private final float perSecond;
        private final ParticleOptions particle;
        private int swings;
        private boolean wasSwinging;

        public Hold(BenderMob caster, LivingEntity target, int maxTicks, float perSecond, ParticleOptions particle) {
            super(caster);
            this.target = target;
            this.at = target.position();
            this.max = maxTicks;
            this.perSecond = perSecond;
            this.particle = particle;
        }

        @Override
        public boolean tick() {
            if (!target.isAlive() || ++ticks > max) return false;
            if (target instanceof Player p) {
                if (p.swinging && !wasSwinging) {
                    swings++;
                    Util.particles(level, particle, target.position().add(0, 1, 0), 10, 0.4, 0.05);
                }
                wasSwinging = p.swinging;
                if (swings >= 3) return false;
            }
            if (target.position().distanceToSqr(at) > 0.04) target.teleportTo(at.x, at.y, at.z);
            Util.setVelocity(target, Vec3.ZERO);
            if (ticks % 4 == 0) Util.particles(level, particle, target.position().add(0, 1, 0), 5, 0.35, 0.02);
            if (ticks % 20 == 0) caster.hitWithBending(target, perSecond);
            return true;
        }
    }

    /** Torrent's grab: whirl the target round the caster, then slam it down. */
    public static class Whirl extends MobSpell {
        private final LivingEntity target;
        private final float damage;

        public Whirl(BenderMob caster, LivingEntity target, float damage) {
            super(caster);
            this.target = target;
            this.damage = damage;
        }

        @Override
        public boolean tick() {
            if (!target.isAlive()) return false;
            ticks++;
            if (ticks < 30) {
                double a = ticks * 0.35;
                Vec3 c = caster.position().add(Math.cos(a) * 3, 2.5, Math.sin(a) * 3);
                Util.setVelocity(target, c.subtract(target.position()).scale(0.5));
                target.fallDistance = 0;
                Util.particles(level, ParticleTypes.SPLASH, target.position().add(0, 1, 0), 8, 0.4, 0.1);
                Util.particles(level, ParticleTypes.DRIPPING_WATER, target.position().add(0, 1, 0), 4, 0.5, 0.0);
                return true;
            }
            Util.setVelocity(target, new Vec3(0, -1.6, 0));
            caster.hitWithBending(target, damage);
            Util.particles(level, ParticleTypes.SPLASH, target.position(), 40, 1.0, 0.3);
            caster.playBendingSound(target.position(), net.minecraft.sounds.SoundEvents.GENERIC_SPLASH, 1.2f, 0.7f);
            return false;
        }
    }

    /**
     * A marked spot that bursts after a delay (Ice Spike Field, Eruption): a telegraph on the ground, then whatever
     * is still standing on it is hit and thrown up.
     */
    public static class Burst extends MobSpell {
        private final Vec3 at;
        private final int delay;
        private final float damage;
        private final double lift;
        private final ParticleOptions warn, boom;
        private final Consumer<LivingEntity> extra;
        private final SoundEvent sound;

        public Burst(BenderMob caster, Vec3 at, int delay, float damage, double lift, ParticleOptions warn, ParticleOptions boom,
                     SoundEvent sound, Consumer<LivingEntity> extra) {
            super(caster);
            this.at = at;
            this.delay = delay;
            this.damage = damage;
            this.lift = lift;
            this.warn = warn;
            this.boom = boom;
            this.sound = sound;
            this.extra = extra;
        }

        @Override
        public boolean tick() {
            ticks++;
            if (ticks < delay) {
                if (ticks % 3 == 0) {
                    for (int i = 0; i < 8; i++) {
                        double a = i * Math.PI / 4;
                        Util.particles(level, warn, at.add(Math.cos(a) * 1.2, 0.1, Math.sin(a) * 1.2), 1, 0.0, 0.0);
                    }
                }
                return true;
            }
            for (double y = 0; y < 3; y += 0.5) Util.particles(level, boom, at.add(0, y, 0), 6, 0.35, 0.05);
            caster.playBendingSound(at, sound, 1.0f, 0.9f);
            for (Entity e : around(this, caster, at.add(0, 1, 0), 1.4, 1.5)) {
                caster.hitWithBending((LivingEntity) e, damage);
                Util.setVelocity(e, e.getDeltaMovement().add(0, lift, 0));
                if (extra != null) extra.accept((LivingEntity) e);
            }
            return false;
        }
    }

    /** Fissure: a line of erupting earth that runs along the ground. */
    public static class Line extends MobSpell {
        private Vec3 pos;
        private final Vec3 dir;
        private final int length;
        private final float damage;
        private final Set<Entity> hit = new HashSet<>();

        public Line(BenderMob caster, Vec3 from, Vec3 dir, int length, float damage) {
            super(caster);
            this.pos = from;
            this.dir = new Vec3(dir.x, 0, dir.z).normalize();
            this.length = length;
            this.damage = damage;
        }

        @Override
        public boolean tick() {
            ticks++;
            if (ticks % 2 != 0) return true;
            pos = pos.add(dir);
            BlockPos b = BlockPos.containing(pos);
            if (Util.isSolid(level, b)) pos = pos.add(0, 1, 0);
            else if (!Util.isSolid(level, b.below())) pos = pos.add(0, -1, 0);
            var state = level.getBlockState(BlockPos.containing(pos).below());
            if (!state.isAir()) Util.particles(level, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, state),
                    pos.add(0, 0.3, 0), 14, 0.4, 0.2);
            if (ticks % 4 == 0) caster.playBendingSound(pos, net.minecraft.sounds.SoundEvents.GRAVEL_BREAK, 0.8f, 0.6f);
            for (Entity e : around(this, caster, pos.add(0, 1, 0), 1.3, 1.5)) {
                if (!hit.add(e)) continue;
                caster.hitWithBending((LivingEntity) e, damage);
                Util.setVelocity(e, e.getDeltaMovement().add(0, 0.8, 0));
            }
            return ticks < length * 2;
        }
    }

    /** Healing Waters: the caster heals while it channels; getting hit stops it. */
    public static class Channel extends MobSpell {
        private final int length;
        private final float perTick;
        private final float startHealth;

        public Channel(BenderMob caster, int length, float healEvery10Ticks) {
            super(caster);
            this.length = length;
            this.perTick = healEvery10Ticks;
            this.startHealth = caster.getHealth();
        }

        @Override
        public boolean tick() {
            ticks++;
            if (caster.getHealth() < startHealth - 0.5f || caster.hurtTime > 0) {
                Util.particles(level, ParticleTypes.SPLASH, caster.position().add(0, 1, 0), 20, 0.6, 0.2);
                return false;
            }
            caster.getNavigation().stop();
            Util.particles(level, ParticleTypes.HAPPY_VILLAGER, caster.position().add(0, 1, 0), 2, 0.5, 0.0);
            Util.particles(level, ParticleTypes.DRIPPING_WATER, caster.position().add(0, 2, 0), 4, 0.6, 0.0);
            if (ticks % 10 == 0) caster.heal(perTick);
            return ticks < length;
        }
    }
}
