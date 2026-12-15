package com.avatarawakens.korraforge.mount;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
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
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Tundra Hound (water): the fastest mount on land and in water, jumps high, and its riders breathe underwater.
 * Surface swimming (menu toggle): on, it races along the surface; off, it dives and walks the bottom (jump to rise).
 * Ice Spray: slows what it hits. Armor: swims 25% faster and heals in water.
 */
public class TundraHound extends BendingMount {
    public TundraHound(EntityType<? extends AbstractChestedHorse> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return AbstractHorse.createBaseHorseAttributes().add(Attributes.MAX_HEALTH, 44).add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.JUMP_STRENGTH, 0.85).add(Attributes.ARMOR, 2).add(Attributes.ATTACK_DAMAGE, 5);
    }

    @Override public Item food() { return Items.COD; }

    @Override protected Ingredient foodIngredient() { return Ingredient.of(Items.COD, Items.SALMON); }

    @Override public Item armorItem() { return MountRegistry.TUNDRA_HOUND_ARMOR.get(); }

    @Override public String abilityName() { return "Surface swimming"; }

    @Override protected int moveCooldown() { return 120; }

    @Override protected double moveRange() { return 6; }

    /** Ice Spray: a cone of ice that damages and slows. */
    @Override
    protected void defenseMove(Vec3 at, LivingEntity target) {
        Vec3 dir = dirTo(at);
        cone(dir, 6, 25, e -> {
            hit(e, 3);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, (int) Math.round(60 * stat("Duration")), 1));
        });
        line(mouth(), dir, 6, ParticleTypes.SNOWFLAKE);
        sound(SoundEvents.GLASS_BREAK, 0.7f, 1.6f);
    }

    /** It's a water animal: it never drowns (babies and wild ones too). */
    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    /** Riders stay with it under water (Forge's hook for riding under a fluid). */
    @Override
    public boolean canBeRiddenUnderFluidType(net.minecraftforge.fluids.FluidType type, Entity rider) {
        return true;
    }

    @Override
    protected float getWaterSlowDown() {
        return hasArmor() ? 0.99f : 0.96f;
    }

    @Override
    public void travel(Vec3 input) {
        if (isInWater() && isVehicle()) {
            Vec3 v = getDeltaMovement();
            if (clientAscend && isControlledByLocalInstance()) v = new Vec3(v.x, Math.max(v.y, 0.12), v.z);
            else if (abilityOn()) {
                // Surface swimming: float up to the top.
                if (isEyeInFluid(net.minecraft.tags.FluidTags.WATER)) v = v.add(0, 0.06, 0);
            } else {
                v = v.add(0, -0.03, 0);   // dive
            }
            setDeltaMovement(v);
        }
        super.travel(input);
    }

    @Override
    protected void tickRiders() {
        for (Entity e : getPassengers()) {
            if (e instanceof LivingEntity l) l.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, false, false));
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        // With its armor on it heals 1 heart every 4 s in water.
        if (!level().isClientSide && hasArmor() && isInWater() && tickCount % 80 == 0 && getHealth() < getMaxHealth()) heal(2);
    }

    @Override
    public double getPassengersRidingOffset() {
        return 1.45;
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.WOLF_AMBIENT; }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WOLF_HURT; }

    @Override protected SoundEvent getDeathSound() { return SoundEvents.WOLF_DEATH; }

    @Override public float getVoicePitch() { return 0.75f; }
}
