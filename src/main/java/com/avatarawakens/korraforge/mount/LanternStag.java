package com.avatarawakens.korraforge.mount;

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
import net.minecraft.world.phys.Vec3;

/**
 * Lantern Stag (the Spirit Realm's mount, 2.7.0): a tall stag with lantern-light antlers. Fast, jumps high and walks
 * on water (menu toggle); its riders see in the dark. Lantern Flash: a burst of light that blinds and lights up what is
 * near it. Armor: attackers are lit up, Lantern Flash recharges 30% faster. Tamed like the other mounts, with glow berries.
 */
public class LanternStag extends BendingMount {
    public LanternStag(EntityType<? extends AbstractChestedHorse> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return AbstractHorse.createBaseHorseAttributes().add(Attributes.MAX_HEALTH, 44).add(Attributes.MOVEMENT_SPEED, 0.30)
                .add(Attributes.JUMP_STRENGTH, 0.8).add(Attributes.ARMOR, 3).add(Attributes.ATTACK_DAMAGE, 4);
    }

    @Override public Item food() { return Items.GLOW_BERRIES; }

    @Override public Item armorItem() { return MountRegistry.LANTERN_STAG_ARMOR.get(); }

    @Override public String abilityName() { return "Water walking"; }

    @Override protected int moveCooldown() { return hasArmor() ? 84 : 120; }

    @Override protected double moveRange() { return 8; }

    /** Lantern Flash: everything near it is lit up for 10 s and blinded for 3 s. */
    @Override
    protected void defenseMove(Vec3 at, LivingEntity target) {
        double r = 6 * stat("Range");
        for (Entity e : level().getEntities(this, getBoundingBox().inflate(r), this::hittable)) {
            if (e instanceof LivingEntity l) {
                l.addEffect(new MobEffectInstance(MobEffects.GLOWING, (int) Math.round(200 * stat("Duration")), 0));
                l.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, (int) Math.round(60 * stat("Duration")), 0));
            }
        }
        com.avatarawakens.korraforge.core.Util.particles(serverLevel(), ParticleTypes.END_ROD, position().add(0, 1.5, 0), 40, r * 0.4, 0.1);
        sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 1.2f);
    }

    /** Walks on water while its ability is on. */
    @Override
    public boolean canStandOnFluid(FluidState fluid) {
        return abilityOn() && fluid.is(FluidTags.WATER);
    }

    @Override
    protected void tickRiders() {
        for (Entity e : getPassengers()) {
            if (e instanceof LivingEntity l) l.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 240, 0, false, false));
        }
    }

    /** With its armor on, whatever hits it is lit up for a few seconds. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && hasArmor() && source.getEntity() instanceof LivingEntity attacker && attacker != this && !hasPassenger(attacker)) {
            attacker.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
        }
        return hurt;
    }

    @Override
    public double getPassengersRidingOffset() {
        return 1.3;
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.HORSE_AMBIENT; }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.HORSE_HURT; }

    @Override protected SoundEvent getDeathSound() { return SoundEvents.HORSE_DEATH; }

    @Override public float getVoicePitch() { return 1.3f; }
}
