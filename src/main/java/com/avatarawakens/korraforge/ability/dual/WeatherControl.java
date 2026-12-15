package com.avatarawakens.korraforge.ability.dual;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Weather Control (Water + Air, dual). Left click calls rain, or clears the sky if it is already raining (rain only,
 * never thunder, Overworld only, long cooldown). Hold sneak to summon a tornado where you look and steer it with your
 * aim. It lifts mobs and spins them around, and when you let go of sneak it flings everything it was holding the way
 * you are facing. The tornado has its own cooldown so the rain's long rest does not block it.
 */
public final class WeatherControl {
    private WeatherControl() {}
    public static final String NAME = "WeatherControl";
    static final String TWISTER_CD = "WeatherControlTwister";
    static final long COOLDOWN = 180_000;
    /** How long called rain lasts (ticks): five minutes. */
    static final int RAIN_TICKS = 6000;
    /** How long cleared skies last before the weather may turn again (ticks): five minutes. */
    static final int CLEAR_TICKS = 6000;
    // Tornado tuning (read by the stats display through Scaling).
    static final double RADIUS = 6;
    static final double RANGE = 25;
    static final double SPEED = 0.6;
    static final long DURATION = 15_000;
    static final long TORNADO_COOLDOWN = 12_000;
    static final double HEIGHT = 14;
    static final double FLING = 2.2;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.WATER, Element.AIR,
                    "Weather (Water + Air): call rain, or clear the sky if it is already raining. Hold sneak to summon a tornado that lifts mobs and flings them.",
                    "Left click to start or stop the rain (Overworld only, never thunder). Hold sneak to summon a tornado where you look and steer it with your aim. Release sneak to fling everything it holds.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            ServerLevel level = player.serverLevel();
            if (level.dimension() != Level.OVERWORLD) {
                player.displayClientMessage(Component.literal("There is no weather here.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            boolean raining = level.isRaining() || level.isThundering();
            if (raining) {
                level.setWeatherParameters(CLEAR_TICKS, 0, false, false);
                player.displayClientMessage(Component.literal("The sky clears.").withStyle(ChatFormatting.AQUA), true);
            } else {
                level.setWeatherParameters(0, RAIN_TICKS, true, false);
                player.displayClientMessage(Component.literal("The rain comes.").withStyle(ChatFormatting.AQUA), true);
            }
            Util.particles(level, ParticleTypes.FALLING_WATER, player.position().add(0, 2.5, 0), 40, 1.5, 0.0);
            Util.sound(level, player.position(), SoundEvents.PLAYER_SPLASH, 1.0f, 0.8f);
            bp.addCooldown(NAME, COOLDOWN);
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(TWISTER_CD)) return;
            if (!AbilityManager.has(player, Twister.class)) AbilityManager.start(new Twister(player, bp));
        }
    }

    /** The held tornado. */
    public static class Twister extends ActiveAbility {
        private Vec3 base;
        private double height = 2;
        private final List<Entity> held = new ArrayList<>();

        public Twister(ServerPlayer player, BendingPlayer bp) {
            super(player, bp);
            this.base = groundAt(Util.targetPoint(player, Scaling.of("Range", RANGE)));
            Util.sound(level, base, SoundEvents.ELDER_GUARDIAN_AMBIENT, 0.6f, 1.6f);
        }

        @Override
        public String name() { return NAME; }

        private Vec3 groundAt(Vec3 p) {
            int g = Util.groundBelow(level, BlockPos.containing(p), 30);
            return g == Integer.MIN_VALUE ? p : new Vec3(p.x, g + 1, p.z);
        }

        @Override
        public boolean tick() {
            if (!player.isShiftKeyDown() || !stillBound(NAME)) return false;
            if (elapsed() > Scaling.of("Duration", DURATION)) return false;
            ticks++;
            double radius = Scaling.of("Radius", RADIUS);
            double maxH = HEIGHT;
            height = Math.min(maxH, height + 0.5);

            // Drift toward the aim point.
            Vec3 target = groundAt(Util.targetPoint(player, Scaling.of("Range", RANGE)));
            Vec3 move = new Vec3(target.x - base.x, 0, target.z - base.z);
            double sp = Scaling.of("Speed", SPEED);
            if (move.length() > sp) move = move.normalize().scale(sp);
            base = groundAt(base.add(move).add(0, 2, 0));

            held.clear();
            AABB box = new AABB(base.x - radius, base.y, base.z - radius, base.x + radius, base.y + height, base.z + radius);
            for (Entity e : level.getEntities((Entity) null, box, en -> !en.isSpectator() && en != player && !en.isPassengerOfSameVehicle(player))) {
                double dy = e.getY() - base.y;
                if (dy < 0 || dy > height) continue;
                double r = radius * (dy / maxH) + 1.5;
                double dx = e.getX() - base.x, dz = e.getZ() - base.z;
                if (dx * dx + dz * dz > r * r) continue;
                held.add(e);
                // Spin around the funnel, drawn in toward the middle, while rising.
                Vec3 tangent = new Vec3(-dz, 0, dx);
                tangent = tangent.lengthSqr() < 1.0e-4 ? Vec3.ZERO : tangent.normalize().scale(0.5);
                Vec3 in = new Vec3(-dx, 0, -dz).scale(0.08);
                double up = dy < height - 1 ? 0.4 : 0.0;
                Util.setVelocity(e, new Vec3(tangent.x + in.x + move.x * 0.5, up, tangent.z + in.z + move.z * 0.5));
                e.resetFallDistance();
            }

            // Draw the funnel.
            for (double y = 0; y < height; y += 1.5) {
                double r = radius * (y / maxH) + 0.5;
                double a = Math.toRadians((ticks * 30 + y * 25) % 360);
                Util.particles(level, ParticleTypes.CLOUD, base.add(Math.cos(a) * r, y, Math.sin(a) * r), 1, 0.1, 0.0);
                Util.particles(level, ParticleTypes.CLOUD, base.add(-Math.cos(a) * r, y, -Math.sin(a) * r), 1, 0.1, 0.0);
                if (((int) (y / 1.5) + ticks) % 3 == 0) {
                    Util.particles(level, ParticleTypes.FALLING_WATER, base.add(Math.sin(a) * r, y, Math.cos(a) * r), 1, 0.1, 0.0);
                }
            }
            if (ticks % 10 == 0) Util.sound(level, base, SoundEvents.ELYTRA_FLYING, 0.8f, 0.5f);
            return true;
        }

        /** Letting go throws everything the tornado was holding the way the caster faces. */
        @Override
        public void onRemove() {
            Vec3 look = player.getLookAngle();
            Vec3 dir = new Vec3(look.x, 0, look.z);
            dir = dir.lengthSqr() < 1.0e-4 ? Vec3.ZERO : dir.normalize();
            for (Entity e : held) {
                if (!e.isAlive()) continue;
                Util.setVelocity(e, new Vec3(dir.x * FLING, 0.7, dir.z * FLING));
                e.resetFallDistance();
            }
            if (!held.isEmpty()) Util.sound(level, base, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0f, 0.6f);
            held.clear();
            bp.addCooldown(TWISTER_CD, TORNADO_COOLDOWN);
        }
    }
}
