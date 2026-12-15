package com.avatarawakens.korraforge.spirit;

import com.avatarawakens.korraforge.core.BendingData;
import com.avatarawakens.korraforge.rpg.Leveling;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Hollow Shade (2.1.0): a spirit gone dark. It hunts players and its touch dims their sight. It can be beaten, or
 * soothed: Calming Aura or Purify turn it back into a gentle spirit that never attacks again (and that is worth
 * bending XP). Hit a soothed shade and it turns dark again.
 */
public class HollowShade extends Monster {
    private static final EntityDataAccessor<Boolean> CALM = SynchedEntityData.defineId(HollowShade.class, EntityDataSerializers.BOOLEAN);

    public HollowShade(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 8;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(CALM, false);
    }

    public boolean isCalm() {
        return entityData.get(CALM);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, false) {
            @Override
            public boolean canUse() { return !isCalm() && super.canUse(); }

            @Override
            public boolean canContinueToUse() { return !isCalm() && super.canContinueToUse(); }
        });
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, t -> !isCalm()));
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(isCalm() ? null : target);
    }

    /** Its touch dims your sight for a few seconds. */
    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity le) le.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0));
        return hit;
    }

    /** Calming Aura or Purify reached it: the darkness lifts. The first time, the bender earns XP for it. */
    public void soothe(@Nullable ServerPlayer by) {
        if (isCalm() || level().isClientSide) return;
        entityData.set(CALM, true);
        super.setTarget(null);
        setAggressive(false);
        getNavigation().stop();
        setHealth(getMaxHealth());
        ServerLevel sl = (ServerLevel) level();
        sl.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1, getZ(), 30, 0.4, 0.8, 0.4, 0.05);
        sl.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.0f, 1.4f);
        if (by != null && !soothedOnce) {
            soothedOnce = true;
            // The XP goes to the element that soothed it (Calming Aura is air, Purify is water).
            var move = com.avatarawakens.korraforge.core.Scaling.currentAbility();
            if (move != null) BendingData.get(by).noteElement(move.element);
            Leveling.addXp(by, BendingData.get(by), 12);
        }
    }

    private boolean soothedOnce;

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        // Strike a soothed shade and the darkness takes it again.
        if (hurt && isCalm() && !level().isClientSide && source.getEntity() instanceof Player) {
            entityData.set(CALM, false);
            ((ServerLevel) level()).sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1, getZ(), 20, 0.4, 0.8, 0.4, 0.02);
        }
        return hurt;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide && random.nextInt(4) == 0) {
            level().addParticle(isCalm() ? ParticleTypes.END_ROD : ParticleTypes.SMOKE, getRandomX(0.5), getRandomY(), getRandomZ(0.5), 0, 0.01, 0);
        }
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return !isCalm();
    }

    @Override
    public boolean isPreventingPlayerRest(Player player) {
        return !isCalm();
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean hitByPlayer) {
        super.dropCustomDeathLoot(source, looting, hitByPlayer);
        int n = random.nextInt(3);
        if (n > 0) spawnAtLocation(new ItemStack(Items.AMETHYST_SHARD, n));
        if (hitByPlayer && random.nextFloat() < 0.05f) spawnAtLocation(new ItemStack(Items.ECHO_SHARD));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Calm", isCalm());
        tag.putBoolean("SoothedOnce", soothedOnce);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(CALM, tag.getBoolean("Calm"));
        soothedOnce = tag.getBoolean("SoothedOnce");
    }

    @Override
    protected SoundEvent getAmbientSound() { return isCalm() ? SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM : SoundEvents.PHANTOM_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.PHANTOM_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.PHANTOM_DEATH; }
}
