package com.avatarawakens.korraforge.mount;

import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Cinder Rhino (fire): fireproof, walks on lava (menu toggle), its riders can't burn, never slowed by soul sand.
 * Fire Snort: a fireball that sets its target alight. Armor: sets attackers on fire, Fire Snort recharges 30% faster.
 */
public class CinderRhino extends BendingMount {
    public CinderRhino(EntityType<? extends AbstractChestedHorse> type, Level level) {
        super(type, level);
        setPathfindingMalus(BlockPathTypes.LAVA, 0.0f);
        setPathfindingMalus(BlockPathTypes.DANGER_FIRE, 0.0f);
        setPathfindingMalus(BlockPathTypes.DAMAGE_FIRE, 0.0f);
    }

    public static AttributeSupplier.Builder attributes() {
        return AbstractHorse.createBaseHorseAttributes().add(Attributes.MAX_HEALTH, 56).add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.JUMP_STRENGTH, 0.45).add(Attributes.ARMOR, 6).add(Attributes.ATTACK_DAMAGE, 6)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5);
    }

    @Override public Item food() { return Items.CRIMSON_FUNGUS; }

    @Override public Item armorItem() { return MountRegistry.CINDER_RHINO_ARMOR.get(); }

    @Override public String abilityName() { return "Lava walking"; }

    @Override protected int moveCooldown() { return hasArmor() ? 70 : 100; }

    @Override protected double moveRange() { return 14; }

    /** Fire Snort: a fireball along a line; the first thing it meets takes damage and burns for 3 s. */
    @Override
    protected void defenseMove(Vec3 at, LivingEntity target) {
        Vec3 from = mouth();
        Vec3 dir = at.subtract(from);
        dir = dir.lengthSqr() < 1.0e-4 ? getLookAngle() : dir.normalize();
        Vec3 pos = from;
        for (double s = 0, reach = 16 * stat("Range"); s < reach; s += 0.5) {
            pos = from.add(dir.scale(s));
            if (Util.isSolid(serverLevel(), BlockPos.containing(pos))) break;
            Util.particles(serverLevel(), ParticleTypes.FLAME, pos, 3, 0.08, 0.0);
            Vec3 p = pos;
            var hit = level().getEntities(this, new AABB(p, p).inflate(0.8), this::hittable);
            if (!hit.isEmpty()) {
                LivingEntity e = (LivingEntity) hit.get(0);
                hit(e, 4);
                e.setSecondsOnFire((int) Math.round(3 * stat("Duration")));
                break;
            }
        }
        Util.particles(serverLevel(), ParticleTypes.LAVA, pos, 6, 0.2, 0.0);
        sound(SoundEvents.BLAZE_SHOOT, 1.0f, 0.7f);
    }

    /** Walks on lava while its ability is on. */
    @Override
    public boolean canStandOnFluid(FluidState fluid) {
        return abilityOn() && fluid.is(FluidTags.LAVA);
    }

    /** Never slowed by soul sand (or anything else underfoot). */
    @Override
    protected float getBlockSpeedFactor() {
        return 1.0f;
    }

    @Override
    protected void tickRiders() {
        for (Entity e : getPassengers()) {
            if (e instanceof LivingEntity l) {
                l.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, false, false));
                l.clearFire();
            }
        }
    }

    /** With its armor on, whatever hits it catches fire. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && hasArmor() && source.getEntity() instanceof LivingEntity attacker && attacker != this && !hasPassenger(attacker)) {
            attacker.setSecondsOnFire(4);
        }
        return hurt;
    }

    @Override
    public double getPassengersRidingOffset() {
        return 1.6;
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.HOGLIN_AMBIENT; }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.HOGLIN_HURT; }

    @Override protected SoundEvent getDeathSound() { return SoundEvents.HOGLIN_DEATH; }

    @Override public float getVoicePitch() { return 0.7f; }
}
