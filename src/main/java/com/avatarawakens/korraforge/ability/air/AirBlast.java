package com.avatarawakens.korraforge.ability.air;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** A gust of air that pushes whatever it hits. Ported from ProjectKorra's AirBlast (defaults from its config). */
public class AirBlast extends ActiveAbility {
    public static final String NAME = "AirBlast";
    static final double SPEED = 15;        // blocks per second
    static final double RANGE = 20;
    static final double RADIUS = 0.5;      // collision radius around the gust
    static final double PUSH_OTHERS = 1.6;
    static final int PARTICLES = 6;
    static final long COOLDOWN = 500;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.AIR, "Utility: a gust of wind that shoves creatures and players and puts out fires. No damage.",
                    "Left click to send a gust of air where you're looking.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            Vec3 dir = player.getLookAngle();
            AbilityManager.start(new AirBlast(player, bp, player.getEyePosition(), dir, PUSH_OTHERS, Scaling.of("Range", RANGE), 1.0, 0f));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.getEyePosition(), SoundEvents.PHANTOM_FLAP, 0.6f, 1.6f);
        }
    }

    private Vec3 location;
    private final Vec3 origin;
    private final Vec3 direction;
    private final double push;
    private final double range;
    private final double particleChance;
    private final float damage;
    private final Set<Integer> affected = new HashSet<>();

    public AirBlast(ServerPlayer player, BendingPlayer bp, Vec3 origin, Vec3 direction, double push, double range,
                    double particleChance, float damage) {
        super(player, bp);
        this.origin = origin;
        this.location = origin;
        this.direction = direction.normalize();
        this.push = push;
        this.range = range;
        this.particleChance = particleChance;
        this.damage = damage;
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        double step = Scaling.of("Speed", SPEED) / 20.0;
        // Move in small steps so fast gusts don't skip through thin walls or entities.
        for (double moved = 0; moved < step; moved += 0.25) {
            location = location.add(direction.scale(0.25));
            if (location.distanceToSqr(origin) > range * range) return false;

            BlockPos pos = BlockPos.containing(location);
            if (Util.isSolid(level, pos)) return false;
            if (level.getFluidState(pos).is(FluidTags.WATER)) return false;

            for (LivingEntity e : Util.livingAround(level, location, Scaling.of("Radius", RADIUS) + 0.75, player)) {
                if (!affected.add(e.getId())) continue;
                affect(e);
            }
        }
        if (particleChance >= 1.0 || level.random.nextDouble() < particleChance) {
            Util.particles(level, ParticleTypes.CLOUD, location, PARTICLES, 0.275, 0.0);
        }
        return true;
    }

    private void affect(LivingEntity e) {
        double travelled = location.distanceTo(origin);
        double factor = Math.max(0.25, 1.0 - travelled / range);
        Vec3 v = direction.scale(push * factor);
        // Keep the push from slamming targets into the ground.
        Vec3 current = e.getDeltaMovement();
        double y = Math.max(v.y, Math.min(current.y, 0) + 0.1 * factor);
        Util.setVelocity(e, new Vec3(v.x, y, v.z));
        e.clearFire();
        e.resetFallDistance();
        if (damage > 0) Util.damage(e, player, damage);
    }
}
