package com.avatarawakens.korraforge.combo;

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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static com.avatarawakens.korraforge.combo.Combo.Click.LEFT_CLICK;
import static com.avatarawakens.korraforge.combo.Combo.Click.SNEAK_DOWN;
import static com.avatarawakens.korraforge.combo.Combo.Click.SNEAK_UP;

/** ProjectKorra's air combos: Twister, AirStream and AirSweep. */
final class AirCombos {
    private AirCombos() {}

    /** Height of the top of the ground at (x, z) near y, searching 3 blocks up and down, or NaN. */
    static double groundY(net.minecraft.server.level.ServerLevel level, Vec3 at) {
        BlockPos p = BlockPos.containing(at);
        for (int dy = 3; dy >= -3; dy--) {
            BlockPos q = p.above(dy);
            if (Util.isSolid(level, q) && !Util.isSolid(level, q.above())) return q.getY() + 1;
        }
        return Double.NaN;
    }

    // ---------------- Twister ----------------

    /**
     * A cyclone that travels along the ground and sucks up whatever it passes. ProjectKorra defaults: range 16,
     * speed 0.35, height 8, radius 3.5, lingers 1.5 s at the end, cooldown 10 s.
     */
    static final class Twister extends Combo {
        static final String NAME = "Twister";
        static final double RANGE = 16;
        static final double SPEED = 0.35;
        static final double HEIGHT = 8;
        static final double RADIUS = 3.5;
        static final long REMOVE_DELAY = 1500;
        static final long COOLDOWN = 10_000;

        Twister() {
            super(NAME, Element.AIR, "Create a cyclone of air that travels along the ground grabbing nearby entities.",
                    "AirShield (Tap Shift) > Tornado (Hold Shift) > AirBlast (Left Click)",
                    s("AirShield", SNEAK_DOWN), s("AirShield", SNEAK_UP), s("Tornado", SNEAK_DOWN), s("AirBlast", LEFT_CLICK));
        }

        @Override
        public void start(ServerPlayer player, BendingPlayer bp) {
            AbilityManager.start(new Active(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
        }

        static final class Active extends ActiveAbility {
            private final Vec3 direction;
            private final Vec3 origin;
            private Vec3 location;
            private boolean moving = true;
            private long stoppedAt;
            private final Set<LivingEntity> caught = new LinkedHashSet<>();

            Active(ServerPlayer player, BendingPlayer bp) {
                super(player, bp);
                Vec3 look = player.getLookAngle();
                Vec3 flat = new Vec3(look.x, 0, look.z);
                this.direction = flat.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : flat.normalize();
                this.origin = player.position().add(direction.scale(2));
                this.location = origin;
            }

            @Override
            public String name() { return NAME; }

            @Override
            public boolean tick() {
                if (moving) {
                    if (location.distanceTo(origin) < Scaling.of("Range", RANGE)) {
                        location = location.add(direction.scale(Scaling.of("Speed", SPEED)));
                    } else {
                        moving = false;
                        stoppedAt = System.currentTimeMillis();
                    }
                } else if (System.currentTimeMillis() - stoppedAt >= REMOVE_DELAY) {
                    return false;
                }
                double ground = groundY(level, location);
                if (Double.isNaN(ground)) return false;
                location = new Vec3(location.x, ground, location.z);
                double height = Scaling.of("Height", HEIGHT);
                double radius = Scaling.of("Radius", RADIUS);
                for (double y = 0; y < height; y += 1.25) {
                    double r = radius / height * y;
                    for (int deg = 0; deg < 360; deg += 30) {
                        double a = Math.toRadians(deg + ticks * 20);
                        Util.particles(level, ParticleTypes.CLOUD, location.add(Math.cos(a) * r, y, Math.sin(a) * r), 1, 0.0, 0.0);
                    }
                }
                if (ticks % 8 == 0) Util.sound(level, location, SoundEvents.PHANTOM_FLAP, 0.6f, 0.6f);
                for (double y = 0; y < height; y += 3) {
                    for (LivingEntity e : Util.livingAround(level, location.add(0, y, 0), radius * 0.75, player)) caught.add(e);
                }
                Vec3 top = location.add(0, height, 0);
                for (LivingEntity e : caught) {
                    if (!e.isAlive()) continue;
                    Vec3 d = top.subtract(e.position());
                    if (d.lengthSqr() > 1.0e-4) Util.setVelocity(e, d.normalize().scale(0.3));
                    e.fallDistance = 0;
                }
                return true;
            }
        }
    }

    // ---------------- AirStream ----------------

    /**
     * A stream of air you steer with your aim; anything it touches is carried along. ProjectKorra defaults:
     * speed 0.5, range 40, carries for 4 s, max height 14 above the start, cooldown 7 s. Keep holding sneak.
     */
    static final class AirStream extends Combo {
        static final String NAME = "AirStream";
        static final double SPEED = 0.5;
        static final double RANGE = 40;
        static final long DURATION = 4000;
        static final double HEIGHT = 14;
        static final long COOLDOWN = 7000;

        AirStream() {
            super(NAME, Element.AIR, "Control a large stream of air that grabs onto enemies allowing you to direct them temporarily.",
                    "AirShield (Hold Shift) > AirSuction (Left Click) > AirBlast (Left Click). Keep holding shift and aim to steer it.",
                    s("AirShield", SNEAK_DOWN), s("AirSuction", LEFT_CLICK), s("AirBlast", LEFT_CLICK));
        }

        @Override
        public void start(ServerPlayer player, BendingPlayer bp) {
            if (!player.isShiftKeyDown()) return;
            AbilityManager.start(new Active(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
        }

        static final class Active extends ActiveAbility {
            private final Vec3 origin;
            private Vec3 location;
            private long carryingSince = -1;
            private final Set<LivingEntity> carried = new LinkedHashSet<>();

            Active(ServerPlayer player, BendingPlayer bp) {
                super(player, bp);
                this.origin = player.getEyePosition();
                this.location = origin;
            }

            @Override
            public String name() { return NAME; }

            @Override
            public boolean tick() {
                if (!player.isShiftKeyDown()) return false;
                double range = Scaling.of("Range", RANGE);
                LivingEntity target = Util.targetEntity(player, range);
                Vec3 destination = target != null && target.position().distanceToSqr(location) > 49
                        ? target.position() : Util.targetPoint(player, range);
                Vec3 d = destination.subtract(location);
                if (d.length() < 0.3) return false;
                Vec3 dir = d.normalize();
                location = location.add(dir.scale(Scaling.of("Speed", SPEED)));
                if (player.position().distanceToSqr(location) > range * range) return false;
                if (carryingSince >= 0 && System.currentTimeMillis() - carryingSince >= Scaling.of("Duration", DURATION)) return false;
                if (Util.isSolid(level, BlockPos.containing(location))) return false;
                if (location.y - origin.y > HEIGHT) return false;
                // A ring of air around the stream's head.
                Vec3 side = dir.cross(new Vec3(0, 1, 0));
                if (side.lengthSqr() < 1.0e-4) side = new Vec3(1, 0, 0);
                side = side.normalize();
                Vec3 up = side.cross(dir).normalize();
                for (int a = 0; a < 360; a += 45) {
                    double r = Math.toRadians(a);
                    Util.particles(level, ParticleTypes.CLOUD, location.add(side.scale(Math.cos(r) * 0.5)).add(up.scale(Math.sin(r) * 0.5)), 1, 0.0, 0.0);
                }
                if (ticks % 6 == 0) Util.sound(level, location, SoundEvents.PHANTOM_FLAP, 0.5f, 1.2f);
                for (LivingEntity e : Util.livingAround(level, location, 2.8, player)) {
                    if (carried.isEmpty()) carryingSince = System.currentTimeMillis();
                    carried.add(e);
                }
                for (LivingEntity e : carried) {
                    if (!e.isAlive()) continue;
                    Vec3 f = location.subtract(e.position());
                    if (f.lengthSqr() > 1.0e-4) Util.setVelocity(e, f.normalize().scale(Scaling.of("Speed", SPEED)));
                    e.fallDistance = 0;
                }
                return true;
            }
        }
    }

    // ---------------- AirSweep ----------------

    /**
     * Sweep a wide arc of air: after the combo, move your aim within about half a second and the sweep follows
     * it. ProjectKorra defaults: 30 gusts, speed 1.4, range 14, damage 3, knockback 3.5, cooldown 6 s.
     */
    static final class AirSweep extends Combo {
        static final String NAME = "AirSweep";
        static final double SPEED = 1.4;
        static final double RANGE = 14;
        static final float DAMAGE = 3;
        static final double KNOCKBACK = 3.5;
        static final double RADIUS = 1;
        static final long COOLDOWN = 6000;

        AirSweep() {
            super(NAME, Element.AIR, "Sweep the air in front of you hitting multiple enemies, causing moderate damage and a large knockback. Right after the combo, move your aim in a sweeping motion: the gusts follow it.",
                    "AirSwipe (Left Click) > AirSwipe (Left Click) > AirBurst (Hold Shift) > AirBurst (Left Click)",
                    s("AirSwipe", LEFT_CLICK), s("AirSwipe", LEFT_CLICK), s("AirBurst", SNEAK_DOWN), s("AirBurst", LEFT_CLICK));
        }

        @Override
        public void start(ServerPlayer player, BendingPlayer bp) {
            AbilityManager.start(new Active(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
        }

        static final class Active extends ActiveAbility {
            private final Vec3 firstAim;
            private final List<Stream> streams = new ArrayList<>();
            private final Set<Integer> hit = new HashSet<>();
            private boolean launched;

            Active(ServerPlayer player, BendingPlayer bp) {
                super(player, bp);
                this.firstAim = player.getEyePosition().add(player.getLookAngle().scale(10));
            }

            @Override
            public String name() { return NAME; }

            @Override
            public boolean tick() {
                if (ticks < 8) return true;
                if (!launched) {
                    launched = true;
                    Vec3 hand = player.getEyePosition().add(0, -0.3, 0);
                    Vec3 secondAim = hand.add(player.getLookAngle().scale(10));
                    Vec3 across = secondAim.subtract(firstAim);
                    for (int i = 0; i < 30; i++) {
                        Vec3 end = firstAim.add(across.scale(i / 30.0));
                        Stream st = new Stream(hand, end.subtract(hand), Scaling.of("Range", RANGE), Scaling.of("Speed", SPEED), ParticleTypes.CLOUD);
                        st.delay = (int) (i / 2.5);
                        st.collisionRadius = RADIUS + 0.5;
                        streams.add(st);
                    }
                    Util.sound(level, hand, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.8f);
                }
                streams.removeIf(st -> !st.tick(level));
                for (Stream st : streams) {
                    if (st.delay > 0) continue;
                    for (LivingEntity e : Util.livingAround(level, st.location, st.collisionRadius, player)) {
                        if (!hit.add(e.getId())) continue;
                        Util.damage(e, player, DAMAGE);
                        Util.setVelocity(e, st.direction.scale(Scaling.of("Knockback", KNOCKBACK)).add(0, 0.2, 0));
                    }
                }
                return !streams.isEmpty();
            }
        }
    }
}
