package com.avatarawakens.korraforge.ability.air;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A spinning dome of air that pushes away creatures and projectiles.
 * Ported from ProjectKorra's AirShield: grows from radius 1 to 7, 5 streams, push 0.5, active while sneaking.
 */
public class AirShield extends ActiveAbility {
    public static final String NAME = "AirShield";
    static final double INITIAL_RADIUS = 1;
    static final double MAX_RADIUS = 7;
    static final int STREAMS = 5;
    static final double PUSH = 0.5;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.AIR, "Defense: whirling air that deflects arrows and keeps enemies away from you.",
                    "Hold sneak to keep the shield up.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (!AbilityManager.has(player, AirShield.class)) AbilityManager.start(new AirShield(player, bp));
        }
    }

    public AirShield(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!player.isShiftKeyDown() || !stillBound(NAME)) return false;
        double radius = Math.min(MAX_RADIUS, INITIAL_RADIUS + ticks * 0.5);
        Vec3 center = player.position().add(0, 1, 0);

        for (Entity e : level.getEntities(player, new AABB(center, center).inflate(radius))) {
            Vec3 c = e.getBoundingBox().getCenter();
            if (c.distanceToSqr(center) > radius * radius) continue;
            Vec3 away = c.subtract(center);
            if (away.lengthSqr() < 1.0e-4) away = new Vec3(0, 1, 0);
            away = away.normalize();
            if (e instanceof Projectile) {
                // Turn arrows and fireballs back outward.
                double speed = Math.max(0.5, e.getDeltaMovement().length());
                Util.setVelocity(e, away.scale(speed));
            } else if (e instanceof LivingEntity) {
                Util.setVelocity(e, e.getDeltaMovement().add(away.scale(PUSH)));
                e.resetFallDistance();
            }
        }

        // Streams spiralling over the dome.
        for (int s = 0; s < STREAMS; s++) {
            double theta = Math.toRadians((ticks * 18 + s * (360.0 / STREAMS)) % 360);
            double phi = Math.toRadians((ticks * 7 + s * 37) % 180);
            Vec3 p = center.add(radius * Math.sin(phi) * Math.cos(theta), radius * Math.cos(phi), radius * Math.sin(phi) * Math.sin(theta));
            Util.particles(level, ParticleTypes.CLOUD, p, 2, 0.1, 0.0);
        }
        return true;
    }
}
