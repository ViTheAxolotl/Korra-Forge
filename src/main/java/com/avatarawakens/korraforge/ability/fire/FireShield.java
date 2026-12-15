package com.avatarawakens.korraforge.ability.fire;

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
 * A barrier of fire that burns attackers and destroys arrows. Ported from ProjectKorra's FireShield:
 * hold sneak for a dome (radius 3); left click for a short disc in front of you (radius 1.5, 1 s, cooldown 0.5 s).
 * Creatures inside are set on fire for 2 s.
 */
public class FireShield extends ActiveAbility {
    public static final String NAME = "FireShield";
    static final double SHIELD_RADIUS = 3;
    static final double DISC_RADIUS = 1.5;
    static final long DISC_DURATION = 1000;
    static final long DISC_COOLDOWN = 500;
    static final int FIRE_SECONDS = 2;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.FIRE, "Defense: a shield of flame that burns anything close and destroys projectiles.",
                    "Hold sneak for a dome of fire around you. Left click for a quick shield of fire in front of you.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (player.isInWater() || AbilityManager.has(player, FireShield.class)) return;
            AbilityManager.start(new FireShield(player, bp, false));
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || player.isInWater()) return;
            AbilityManager.start(new FireShield(player, bp, true));
            bp.addCooldown(NAME, DISC_COOLDOWN);
        }
    }

    private final boolean disc;

    public FireShield(ServerPlayer player, BendingPlayer bp, boolean disc) {
        super(player, bp);
        this.disc = disc;
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (player.isInWater()) return false;
        Vec3 center;
        double radius;
        if (disc) {
            if (elapsed() > DISC_DURATION) return false;
            center = player.getEyePosition().add(player.getLookAngle().scale(2));
            radius = DISC_RADIUS;
        } else {
            if (!player.isShiftKeyDown() || !stillBound(NAME)) return false;
            center = player.position().add(0, 1, 0);
            radius = SHIELD_RADIUS;
        }

        for (Entity e : level.getEntities(player, new AABB(center, center).inflate(radius))) {
            if (e.getBoundingBox().getCenter().distanceToSqr(center) > radius * radius) continue;
            if (e instanceof Projectile) {
                Util.particles(level, ParticleTypes.SMOKE, e.position(), 5, 0.1, 0.01);
                e.discard();
            } else if (e instanceof LivingEntity) {
                com.avatarawakens.korraforge.core.Util.ignite(e, FIRE_SECONDS);
            }
        }

        if (disc) {
            Vec3 look = player.getLookAngle().normalize();
            Vec3 side = look.cross(new Vec3(0, 1, 0));
            if (side.lengthSqr() < 1.0e-4) side = new Vec3(1, 0, 0);
            side = side.normalize();
            Vec3 up = side.cross(look).normalize();
            for (int i = 0; i < 12; i++) {
                double a = Math.toRadians(i * 30 + ticks * 15);
                double r = DISC_RADIUS * level.random.nextDouble();
                Vec3 p = center.add(side.scale(Math.cos(a) * r)).add(up.scale(Math.sin(a) * r));
                Util.particles(level, ParticleTypes.FLAME, p, 1, 0.02, 0.0);
            }
        } else {
            for (int i = 0; i < 10; i++) {
                double theta = level.random.nextDouble() * Math.PI * 2;
                double phi = level.random.nextDouble() * Math.PI;
                Vec3 p = center.add(radius * Math.sin(phi) * Math.cos(theta), radius * Math.cos(phi), radius * Math.sin(phi) * Math.sin(theta));
                Util.particles(level, ParticleTypes.FLAME, p, 1, 0.02, 0.0);
            }
        }
        return true;
    }
}
