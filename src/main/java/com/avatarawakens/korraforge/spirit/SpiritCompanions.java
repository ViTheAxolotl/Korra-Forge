package com.avatarawakens.korraforge.spirit;

import com.avatarawakens.korraforge.core.BendingData;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.rpg.Leveling;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/**
 * The Spirit Realm's four companions (2.7.0), one per element: Cinder Fox, Mist Otter, Moss Beaver and Gale Hare.
 * Wild ones are calm (they only fight back when hit). Feed one its favorite food and it may take to you; a tamed one
 * follows you, sits when told (right-click with an empty hand), fights what attacks you, and while it is near it
 * gives you a bond effect that grows with your level in its element.
 */
public final class SpiritCompanions {
    private SpiritCompanions() {}

    public abstract static class Companion extends TamableAnimal {
        protected Companion(EntityType<? extends TamableAnimal> type, Level level) {
            super(type, level);
        }

        public abstract Element element();

        /** True for the food it likes. */
        protected abstract boolean likes(ItemStack stack);

        /** Its bond with the owner: called every second while the owner is within 16 blocks. {@code amp} is 0, 1 or 2. */
        protected abstract void bond(LivingEntity owner, int amp);

        public static AttributeSupplier.Builder base(double health, double speed, double damage) {
            return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.MOVEMENT_SPEED, speed)
                    .add(Attributes.ATTACK_DAMAGE, damage).add(Attributes.FOLLOW_RANGE, 20);
        }

        @Override
        protected void registerGoals() {
            goalSelector.addGoal(1, new FloatGoal(this));
            goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
            goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.2, true));
            goalSelector.addGoal(5, new FollowOwnerGoal(this, 1.1, 8.0f, 2.0f, false));
            goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.9));
            goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0f));
            goalSelector.addGoal(8, new RandomLookAroundGoal(this));
            targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
            targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
            targetSelector.addGoal(3, new HurtByTargetGoal(this).setAlertOthers());
        }

        @Override
        public boolean isFood(ItemStack stack) {
            return likes(stack);
        }

        @Nullable
        @Override
        public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
            return null;
        }

        @Override
        public InteractionResult mobInteract(Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            // 2.15.3: the Mount Satchel picks up your companion too.
            if (stack.getItem() instanceof com.avatarawakens.korraforge.mount.MountSatchel && isTame())
                return com.avatarawakens.korraforge.mount.MountSatchel.capture(stack, player, this);
            if (level().isClientSide) {
                boolean useful = likes(stack) || (isTame() && isOwnedBy(player));
                return useful ? InteractionResult.SUCCESS : InteractionResult.PASS;
            }
            if (!isTame()) {
                if (!likes(stack)) return InteractionResult.PASS;
                if (!player.getAbilities().instabuild) stack.shrink(1);
                if (random.nextInt(3) == 0) {
                    tame(player);
                    navigation.stop();
                    setTarget(null);
                    setOrderedToSit(false);
                    level().broadcastEntityEvent(this, (byte) 7);   // hearts
                } else {
                    level().broadcastEntityEvent(this, (byte) 6);   // smoke: not yet
                }
                return InteractionResult.SUCCESS;
            }
            if (isOwnedBy(player)) {
                if (likes(stack) && getHealth() < getMaxHealth()) {
                    if (!player.getAbilities().instabuild) stack.shrink(1);
                    heal(4);
                    return InteractionResult.SUCCESS;
                }
                if (hand == InteractionHand.MAIN_HAND && stack.isEmpty()) {
                    setOrderedToSit(!isOrderedToSit());
                    jumping = false;
                    navigation.stop();
                    setTarget(null);
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.PASS;
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !isTame() || tickCount % 20 != 0) return;
            // the bond only reaches an owner who is close by (16 blocks, same world); sitting does not stop it
            if (getOwner() instanceof ServerPlayer owner && owner.level() == level() && distanceToSqr(owner) < 16 * 16) {
                int amp = Math.min(2, Leveling.level(BendingData.get(owner), element()) / 20);
                bond(owner, amp);
            }
        }

        /** Effects from a companion don't show particles. */
        protected static void give(LivingEntity owner, net.minecraft.world.effect.MobEffect effect, int amp) {
            owner.addEffect(new MobEffectInstance(effect, 50, amp, true, false));   // 2.5 s, refreshed each second: it fades soon after you leave
        }
    }

    /** Cinder Fox (fire): fireproof, bites set things alight; its owner resists fire. */
    public static class CinderFox extends Companion {
        public CinderFox(EntityType<? extends TamableAnimal> type, Level level) { super(type, level); }

        public static AttributeSupplier.Builder attributes() { return base(14, 0.34, 3); }

        @Override public Element element() { return Element.FIRE; }

        @Override
        protected boolean likes(ItemStack s) {
            return s.is(Items.COOKED_CHICKEN) || s.is(Items.COOKED_PORKCHOP) || s.is(Items.COOKED_BEEF) || s.is(Items.COOKED_MUTTON) || s.is(Items.COOKED_RABBIT);
        }

        @Override
        protected void bond(LivingEntity owner, int amp) {
            give(owner, MobEffects.FIRE_RESISTANCE, 0);
            owner.clearFire();
        }

        @Override
        public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
            boolean hit = super.doHurtTarget(target);
            if (hit) target.setSecondsOnFire(3 + 2 * (isTame() ? 1 : 0));
            return hit;
        }

        @Override protected SoundEvent getAmbientSound() { return SoundEvents.FOX_AMBIENT; }
        @Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.FOX_HURT; }
        @Override protected SoundEvent getDeathSound() { return SoundEvents.FOX_DEATH; }
    }

    /** Mist Otter (water): swims fast; its owner breathes water and heals when wet. */
    public static class MistOtter extends Companion {
        public MistOtter(EntityType<? extends TamableAnimal> type, Level level) { super(type, level); }

        public static AttributeSupplier.Builder attributes() { return base(14, 0.30, 2); }

        @Override public Element element() { return Element.WATER; }

        @Override
        protected boolean likes(ItemStack s) {
            return s.is(Items.COD) || s.is(Items.SALMON) || s.is(Items.TROPICAL_FISH);
        }

        @Override
        protected void bond(LivingEntity owner, int amp) {
            give(owner, MobEffects.WATER_BREATHING, 0);
            if (owner.isInWaterOrRain()) {
                give(owner, MobEffects.DOLPHINS_GRACE, 0);
                if (tickCount % 40 == 0 && owner.getHealth() < owner.getMaxHealth()) owner.heal(1 + amp);   // every two seconds, as before
            }
        }

        @Override protected SoundEvent getAmbientSound() { return SoundEvents.AXOLOTL_IDLE_WATER; }
        @Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.AXOLOTL_HURT; }
        @Override protected SoundEvent getDeathSound() { return SoundEvents.AXOLOTL_DEATH; }
    }

    /** Moss Beaver (earth; the class and id keep the old "badger" name so saved worlds still load): tough; its owner takes less damage and digs faster. */
    public static class MossBadger extends Companion {
        public MossBadger(EntityType<? extends TamableAnimal> type, Level level) { super(type, level); }

        public static AttributeSupplier.Builder attributes() { return base(24, 0.26, 4).add(Attributes.ARMOR, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0.5); }

        @Override public Element element() { return Element.EARTH; }

        @Override
        protected boolean likes(ItemStack s) {
            return s.is(Items.SWEET_BERRIES) || s.is(Items.GLOW_BERRIES);
        }

        @Override
        protected void bond(LivingEntity owner, int amp) {
            give(owner, MobEffects.DAMAGE_RESISTANCE, amp == 2 ? 1 : 0);
            give(owner, MobEffects.DIG_SPEED, amp > 0 ? 1 : 0);
        }

        @Override protected SoundEvent getAmbientSound() { return SoundEvents.PANDA_SNEEZE; }
        @Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.PANDA_HURT; }
        @Override protected SoundEvent getDeathSound() { return SoundEvents.PANDA_DEATH; }
    }

    /** Gale Hare (air): quick; its owner runs faster and lands softly. */
    public static class GaleHare extends Companion {
        public GaleHare(EntityType<? extends TamableAnimal> type, Level level) { super(type, level); }

        public static AttributeSupplier.Builder attributes() { return base(10, 0.40, 2); }

        @Override public Element element() { return Element.AIR; }

        @Override
        protected boolean likes(ItemStack s) {
            return s.is(Items.GOLDEN_CARROT) || s.is(Items.CARROT);
        }

        @Override
        protected void bond(LivingEntity owner, int amp) {
            give(owner, MobEffects.MOVEMENT_SPEED, amp > 1 ? 1 : 0);
            give(owner, MobEffects.SLOW_FALLING, 0);
        }

        @Override
        public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

        @Override protected SoundEvent getAmbientSound() { return SoundEvents.RABBIT_AMBIENT; }
        @Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.RABBIT_HURT; }
        @Override protected SoundEvent getDeathSound() { return SoundEvents.RABBIT_DEATH; }
    }
}
