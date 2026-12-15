package com.avatarawakens.korraforge.mob;

import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/**
 * Ember Zealot: a fire fanatic of the Nether and the lava caves. Immune to fire; its fire is 30% weaker in rain or
 * water. FireJab, FireBlast, Blaze, FireJet.
 */
public class EmberZealot extends BenderMob {
    public EmberZealot(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.ARMOR, 2)
                .add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override
    protected void addMoves() {
        // FireJab: a quick punch of fire at close range.
        addMove("FireJab", 0, 4, 500, t -> {
            Vec3 from = hands();
            addSpell(new MobSpell.Bolt(this, from, aimAt(t, from), 1.4, 4 * rankRange(), 2, 0.6, 0.2, ParticleTypes.FLAME, 4)
                    .onHit(e -> e.setSecondsOnFire(2)));
            playBendingSound(from, SoundEvents.FIRECHARGE_USE, 0.6f, 1.5f);
        });
        // FireBlast: a fireball from range.
        addMove("FireBlast", 4, 20, 1500, t -> {
            Vec3 from = hands();
            addSpell(new MobSpell.Bolt(this, from, aimAt(t, from), 1.1, 20 * rankRange(), 4, 0.6, 0.3, ParticleTypes.FLAME, 8)
                    .onHit(e -> e.setSecondsOnFire(3)));
            playBendingSound(from, SoundEvents.BLAZE_SHOOT, 0.8f, 1.0f);
        });
        // Blaze: an arc of fire along the ground that sets you alight for 6 s.
        addMove("Blaze", 0, 7, 1000, t -> {
            Vec3 from = position().add(0, 0.3, 0);
            Vec3 dir = aimAt(t, from);
            dir = new Vec3(dir.x, 0, dir.z);
            if (dir.lengthSqr() < 1.0e-4) dir = getLookAngle();
            Set<Entity> hit = new HashSet<>();
            for (int i = -3; i <= 3; i++) {
                addSpell(new MobSpell.Bolt(this, from, Util.rotateY(dir.normalize(), i * 8), 0.7, 7 * rankRange(), 0, 0.6, 0, ParticleTypes.FLAME, 2)
                        .sharing(hit).onHit(e -> e.setSecondsOnFire(6)));
            }
            playBendingSound(from, SoundEvents.FIRE_AMBIENT, 1.0f, 1.0f);
        });
        // FireJet: jets away when you get too close.
        addMove("FireJet", 0, 4, 7000, 4, t -> {
            Vec3 away = position().subtract(t.position());
            away = new Vec3(away.x, 0, away.z);
            away = away.lengthSqr() < 1.0e-4 ? getLookAngle().reverse() : away.normalize();
            Util.setVelocity(this, away.scale(1.3).add(0, 0.55, 0));
            addSpell(new MobSpell.Trail(this, 14, ParticleTypes.FLAME));
            playBendingSound(position(), SoundEvents.FIRECHARGE_USE, 1.0f, 0.8f);
        });
    }

    /** Its fire is weaker in the rain or in water. */
    @Override
    protected float elementFactor() {
        return isInWaterOrRain() ? 0.7f : 1.0f;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && !isInWaterOrRain()) target.setSecondsOnFire(2);
        return hit;
    }

    @Override
    protected ParticleOptions castParticle() { return ParticleTypes.FLAME; }

    @Override
    protected SoundEvent castSound() { return SoundEvents.BLAZE_BURN; }

    @Override
    protected double keepMin() { return 4; }

    @Override
    protected double keepMax() { return 12; }

    @Override
    protected EntityType<? extends net.minecraft.world.entity.Mob> companionMount() {
        return com.avatarawakens.korraforge.mount.MountRegistry.CINDER_RHINO.get();
    }

    @Override
    protected Item essence() { return MobRegistry.FIRE_ESSENCE.get(); }

    @Override
    protected void dropExtras() {
        dropSome(Items.BLAZE_POWDER, 0, 1);
        dropSome(Items.MAGMA_CREAM, 0, 1);
    }
}
