package com.avatarawakens.korraforge.combo;

import com.avatarawakens.korraforge.ability.fire.FireJet;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.avatarawakens.korraforge.combo.Combo.Click.LEFT_CLICK;
import static com.avatarawakens.korraforge.combo.Combo.Click.RIGHT_CLICK_BLOCK;
import static com.avatarawakens.korraforge.combo.Combo.Click.SNEAK_DOWN;
import static com.avatarawakens.korraforge.combo.Combo.Click.SNEAK_UP;

/** ProjectKorra's fire combos: FireKick, FireSpin, FireWheel, JetBlast and JetBlaze. */
final class FireCombos {
    private FireCombos() {}

    /** A burst of fire streams; each creature is hit once. Shared by FireKick and FireSpin. */
    static class StreamBurst extends ActiveAbility {
        final String abilityName;
        final List<Stream> streams = new ArrayList<>();
        final Set<Integer> hit = new HashSet<>();
        final float damage;
        final double knockback;
        final int burnSeconds;

        StreamBurst(ServerPlayer player, BendingPlayer bp, String abilityName, float damage, double knockback, int burnSeconds) {
            super(player, bp);
            this.abilityName = abilityName;
            this.damage = damage;
            this.knockback = knockback;
            this.burnSeconds = burnSeconds;
        }

        @Override
        public String name() { return abilityName; }

        @Override
        public boolean tick() {
            streams.removeIf(st -> !st.tick(level));
            for (Stream st : streams) {
                if (!st.collides || st.delay > 0) continue;
                for (LivingEntity e : Util.livingAround(level, st.location, st.collisionRadius, player)) {
                    if (!hit.add(e.getId())) continue;
                    Util.damage(e, player, damage);
                    if (knockback > 0) Util.setVelocity(e, st.direction.scale(Scaling.of("Knockback", knockback)));
                    if (burnSeconds > 0) com.avatarawakens.korraforge.core.Util.ignite(e, burnSeconds);
                    Util.sound(level, e.position(), SoundEvents.VILLAGER_HURT, 0.3f, 0.3f);
                }
            }
            return !streams.isEmpty();
        }
    }

    // ---------------- FireKick ----------------

    /** An arc of fire kicked out from your feet. ProjectKorra defaults: range 7, damage 3, speed 1, cooldown 6 s. */
    static final class FireKick extends Combo {
        static final String NAME = "FireKick";
        static final double RANGE = 7;
        static final float DAMAGE = 5;
        static final double SPEED = 1;
        static final long COOLDOWN = 6000;

        FireKick() {
            super(NAME, Element.FIRE, "A short ranged arc of fire launches from the player's feet dealing moderate damage to enemies.",
                    "FireBlast (Left Click) > FireBlast (Left Click) > FireBlast (Hold sneak) > FireBlast (Left Click)",
                    s("FireBlast", LEFT_CLICK), s("FireBlast", LEFT_CLICK), s("FireBlast", SNEAK_DOWN), s("FireBlast", LEFT_CLICK));
        }

        @Override
        public void start(ServerPlayer player, BendingPlayer bp) {
            StreamBurst burst = new StreamBurst(player, bp, NAME, DAMAGE, 0, 0);
            Vec3 look = player.getLookAngle();
            Vec3 feet = player.position().add(0, 0.3, 0);
            for (int deg = -30; deg <= 30; deg += 5) {
                Vec3 dir = Util.rotateY(look, deg);
                Stream st = new Stream(feet, dir, Scaling.of("Range", RANGE), Scaling.of("Speed", SPEED), ParticleTypes.FLAME);
                st.density = 5;
                st.spread = 0.2;
                st.collides = burst.streams.size() % 3 == 0;
                burst.streams.add(st);
            }
            AbilityManager.start(burst);
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.HORSE_JUMP, 0.5f, 0f);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.CREEPER_PRIMED, 0.5f, 1f);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.FLINTANDSTEEL_USE, 0.5f, 1f);
        }
    }

    // ---------------- FireSpin ----------------

    /** A ring of fire spinning out around you. ProjectKorra defaults: range 7, damage 3, knockback 3, speed 0.3, cooldown 5 s. */
    static final class FireSpin extends Combo {
        static final String NAME = "FireSpin";
        static final double RANGE = 7;
        static final float DAMAGE = 4;
        static final double KNOCKBACK = 3;
        static final double SPEED = 0.3;
        static final long COOLDOWN = 5000;

        FireSpin() {
            super(NAME, Element.FIRE, "A circular array of fire that causes damage and massive knockback to nearby enemies.",
                    "FireBlast (Left Click) > FireBlast (Left Click) > FireShield (Left Click) > FireShield (Tap Shift)",
                    s("FireBlast", LEFT_CLICK), s("FireBlast", LEFT_CLICK), s("FireShield", LEFT_CLICK), s("FireShield", SNEAK_DOWN), s("FireShield", SNEAK_UP));
        }

        @Override
        public void start(ServerPlayer player, BendingPlayer bp) {
            StreamBurst burst = new StreamBurst(player, bp, NAME, DAMAGE, KNOCKBACK, 0);
            Vec3 center = player.position().add(0, 1, 0);
            for (int deg = 0; deg < 360; deg += 5) {
                double r = Math.toRadians(deg);
                Stream st = new Stream(center, new Vec3(Math.cos(r), 0, Math.sin(r)), Scaling.of("Range", RANGE), Scaling.of("Speed", SPEED), ParticleTypes.FLAME);
                st.collides = burst.streams.size() % 10 == 0;
                burst.streams.add(st);
            }
            AbilityManager.start(burst);
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.CREEPER_PRIMED, 0.5f, 0.5f);
        }
    }

    // ---------------- FireWheel ----------------

    /**
     * A wheel of fire that rolls along the ground. ProjectKorra defaults: range 20, damage 4, speed 0.55,
     * sets on fire for 2.5 s, 2 blocks tall, cooldown 6 s. Stops at water, walls and drops.
     */
    static final class FireWheel extends Combo {
        static final String NAME = "FireWheel";
        static final double RANGE = 20;
        static final float DAMAGE = 6;
        static final double SPEED = 0.55;
        static final int BURN_SECONDS = 3;
        static final double HEIGHT = 2;
        static final long COOLDOWN = 6000;

        FireWheel() {
            super(NAME, Element.FIRE, "A high-speed wheel of fire that travels along the ground for long distances dealing high damage.",
                    "FireShield (Hold Shift) > Right Click a block in front of you twice > Switch to Blaze > Release Shift",
                    s("FireShield", SNEAK_DOWN), s("FireShield", RIGHT_CLICK_BLOCK), s("FireShield", RIGHT_CLICK_BLOCK), s("Blaze", SNEAK_UP));
        }

        @Override
        public void start(ServerPlayer player, BendingPlayer bp) {
            if (Double.isNaN(AirCombos.groundY(player.serverLevel(), player.position()))) return;
            AbilityManager.start(new Active(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
        }

        static final class Active extends ActiveAbility {
            private final Vec3 origin;
            private final Vec3 direction;
            private Vec3 location;
            private final Set<Integer> hit = new HashSet<>();

            Active(ServerPlayer player, BendingPlayer bp) {
                super(player, bp);
                Vec3 look = player.getLookAngle();
                Vec3 flat = new Vec3(look.x, 0, look.z);
                this.direction = flat.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : flat.normalize();
                this.location = player.position();
                this.origin = location;
            }

            @Override
            public String name() { return NAME; }

            @Override
            public boolean tick() {
                double range = Scaling.of("Range", RANGE);
                if (location.distanceToSqr(origin) > range * range) return false;
                BlockPos at = BlockPos.containing(location);
                double ground = Double.NaN;
                for (int dy = 2; dy >= -3; dy--) {
                    BlockPos q = at.above(dy);
                    if (level.getFluidState(q).is(FluidTags.WATER)) return false;
                    if (Util.isSolid(level, q)) {
                        if (Util.isSolid(level, q.above()) || level.getFluidState(q.above()).is(FluidTags.WATER)) return false;
                        ground = q.getY() + 1;
                        break;
                    }
                }
                if (Double.isNaN(ground)) return false;
                double radius = Scaling.of("Height", HEIGHT) / 2;
                Vec3 center = new Vec3(location.x, ground + radius, location.z);
                for (int deg = 0; deg < 360; deg += 10) {
                    double r = Math.toRadians(deg);
                    Util.particles(level, ParticleTypes.FLAME, center.add(direction.scale(radius * Math.cos(r))).add(0, radius * Math.sin(r), 0), 1, 0.0, 0.0);
                }
                for (LivingEntity e : Util.livingAround(level, center, radius + 0.5, player)) {
                    if (!hit.add(e.getId())) continue;
                    Util.damage(e, player, DAMAGE);
                    com.avatarawakens.korraforge.core.Util.ignite(e, BURN_SECONDS);
                }
                location = new Vec3(location.x, ground, location.z).add(direction.scale(Scaling.of("Speed", SPEED)));
                if (ticks % 4 == 0) Util.sound(level, center, SoundEvents.FIRE_AMBIENT, 1.0f, 1.0f);
                return true;
            }
        }
    }

    // ---------------- JetBlast / JetBlaze ----------------

    /** Boost a FireJet that's running. Shared by JetBlast and JetBlaze. */
    abstract static class JetCombo extends Combo {
        JetCombo(String name, String description, String instructions, Step... steps) {
            super(name, Element.FIRE, description, instructions, steps);
        }

        abstract double speed();

        abstract ActiveAbility trail(ServerPlayer player, BendingPlayer bp, FireJet jet);

        @Override
        public void start(ServerPlayer player, BendingPlayer bp) {
            FireJet jet = AbilityManager.get(player, FireJet.class);
            if (jet == null || AbilityManager.has(player, JetTrail.class)) return;
            jet.boost(speed(), 5000);
            AbilityManager.start(trail(player, bp, jet));
            bp.addCooldown(name, 6000);
        }
    }

    /** The trail behind a boosted FireJet; ends with the jet. */
    static class JetTrail extends ActiveAbility {
        final String abilityName;
        final FireJet jet;

        JetTrail(ServerPlayer player, BendingPlayer bp, String abilityName, FireJet jet) {
            super(player, bp);
            this.abilityName = abilityName;
            this.jet = jet;
        }

        @Override
        public String name() { return abilityName; }

        @Override
        public boolean tick() {
            return AbilityManager.getAll(player, FireJet.class).contains(jet);
        }
    }

    /** An explosive blast that makes your FireJet faster. ProjectKorra defaults: speed 1.2, lasts 5 s, cooldown 6 s. */
    static final class JetBlast extends JetCombo {
        static final String NAME = "JetBlast";

        JetBlast() {
            super(NAME, "Create an explosive blast that propels your FireJet at higher speeds.",
                    "FireJet (Tap Shift) > FireJet (Tap Shift) > FireShield (Tap Shift) > FireJet (Left Click)",
                    s("FireJet", SNEAK_DOWN), s("FireJet", SNEAK_UP), s("FireJet", SNEAK_DOWN), s("FireJet", SNEAK_UP),
                    s("FireShield", SNEAK_DOWN), s("FireShield", SNEAK_UP), s("FireJet", LEFT_CLICK));
        }

        @Override
        double speed() { return 1.2; }

        @Override
        ActiveAbility trail(ServerPlayer player, BendingPlayer bp, FireJet jet) {
            Util.particles(player.serverLevel(), ParticleTypes.EXPLOSION, player.position(), 2, 0.5, 0.0);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.GENERIC_EXPLODE, 1.0f, 1.2f);
            return new JetTrail(player, bp, NAME, jet) {
                @Override
                public boolean tick() {
                    if (!super.tick()) return false;
                    Util.particles(level, ParticleTypes.FLAME, player.position(), 6, 0.6, 0.02);
                    return true;
                }
            };
        }
    }

    /**
     * A FireJet that leaves a scorching trail: anything caught in it takes damage and burns.
     * ProjectKorra defaults: speed 1.1, lasts 5 s, damage 4, burns 2.5 s, cooldown 6 s.
     */
    static final class JetBlaze extends JetCombo {
        static final String NAME = "JetBlaze";
        static final float DAMAGE = 4;

        JetBlaze() {
            super(NAME, "Damages and burns all enemies in the proximity of your FireJet.",
                    "FireJet (Tap Shift) > FireJet (Tap Shift) > Blaze (Tap Shift) > FireJet (Left Click)",
                    s("FireJet", SNEAK_DOWN), s("FireJet", SNEAK_UP), s("FireJet", SNEAK_DOWN), s("FireJet", SNEAK_UP),
                    s("Blaze", SNEAK_DOWN), s("Blaze", SNEAK_UP), s("FireJet", LEFT_CLICK));
        }

        @Override
        double speed() { return 1.1; }

        @Override
        ActiveAbility trail(ServerPlayer player, BendingPlayer bp, FireJet jet) {
            Set<Integer> hit = new HashSet<>();
            return new JetTrail(player, bp, NAME, jet) {
                @Override
                public boolean tick() {
                    if (!super.tick()) return false;
                    Vec3 behind = player.getDeltaMovement().scale(-1);
                    for (double d = 0; d < 5; d += 1) {
                        Vec3 p = player.position().add(behind.lengthSqr() < 1.0e-4 ? Vec3.ZERO : behind.normalize().scale(d));
                        Util.particles(level, ParticleTypes.LARGE_SMOKE, p, 4, 0.6, 0.0);
                        Util.particles(level, ParticleTypes.FLAME, p, 2, 0.6, 0.0);
                        for (LivingEntity e : Util.livingAround(level, p, 2, player)) {
                            if (!hit.add(e.getId())) continue;
                            Util.damage(e, player, DAMAGE);
                            com.avatarawakens.korraforge.core.Util.ignite(e, 3);
                        }
                    }
                    if (ticks % 6 == 0) Util.sound(level, player.position(), SoundEvents.CREEPER_PRIMED, 1.0f, 0f);
                    return true;
                }
            };
        }
    }
}
