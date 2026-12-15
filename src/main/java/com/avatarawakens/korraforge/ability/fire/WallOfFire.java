package com.avatarawakens.korraforge.ability.fire;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Raise a wall of flame in front of you. Ported from ProjectKorra's WallOfFire:
 * 3 blocks away, 4 wide, 4 high, lasts 5 s, 1 damage every 0.5 s to anything inside, cooldown 11 s.
 */
public class WallOfFire extends ActiveAbility {
    public static final String NAME = "WallOfFire";
    static final double DISTANCE = 3;
    static final double WIDTH = 4;
    static final double HEIGHT = 4;
    static final long DURATION = 5000;
    static final float DAMAGE = 2;
    static final long DAMAGE_INTERVAL = 500;
    static final long COOLDOWN = 11000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.FIRE, "Zone control: a wall of fire that burns anything passing through it and stops arrows.",
                    "Left click to raise a wall of fire a few blocks in front of you.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || player.isInWater()) return;
            AbilityManager.start(new WallOfFire(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
        }
    }

    private final Vec3 center;
    private final Vec3 side;
    private long lastDamage;

    public WallOfFire(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
        this.center = player.position().add(flat.scale(DISTANCE));
        this.side = new Vec3(-flat.z, 0, flat.x);
        Util.sound(level, center, SoundEvents.BLAZE_SHOOT, 0.8f, 0.6f);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (elapsed() > Scaling.of("Duration", DURATION)) return false;
        Vec3 a = center.add(side.scale(-Scaling.of("Width", WIDTH) / 2));
        Vec3 b = center.add(side.scale(Scaling.of("Width", WIDTH) / 2)).add(0, Scaling.of("Height", HEIGHT), 0);
        AABB box = new AABB(a, b).inflate(0.5, 0, 0.5);

        boolean damageNow = System.currentTimeMillis() - lastDamage >= DAMAGE_INTERVAL;
        if (damageNow) lastDamage = System.currentTimeMillis();
        for (var e : level.getEntities(player, box)) {
            if (e instanceof Projectile) {
                e.discard();
            } else if (e instanceof LivingEntity living && damageNow) {
                Util.damage(living, player, DAMAGE);
                Vec3 push = e.position().subtract(center);
                push = new Vec3(push.x, 0, push.z);
                if (push.lengthSqr() > 1.0e-4) Util.setVelocity(e, push.normalize().scale(0.3).add(0, 0.1, 0));
            }
        }

        for (int i = 0; i < 16; i++) {
            double w = (level.random.nextDouble() - 0.5) * Scaling.of("Width", WIDTH);
            double h = level.random.nextDouble() * Scaling.of("Height", HEIGHT);
            Util.particles(level, ParticleTypes.FLAME, center.add(side.scale(w)).add(0, h, 0), 1, 0.05, 0.01);
        }
        if (ticks % 20 == 0) Util.sound(level, center, SoundEvents.FIRE_AMBIENT, 0.8f, 1.0f);
        return true;
    }
}
