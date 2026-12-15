package com.avatarawakens.korraforge.mount;

import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;

/**
 * A bending mount (1.2.0): a tameable, rideable animal with a chest, a saddle, its own armor and one bending move.
 * Peaceful: wild ones only fight back. Tamed ones sit or stand like wolves (sneak + right-click); standing, they
 * follow their owner and fight hostile mobs nearby, switching to whoever hurts the owner.
 *
 * Its food tames it (1 in 3), heals it, grows babies and breeds adults. Babies are tamed to whoever bred them and have
 * no move until they grow up. Each mount also has a special ability that can be switched off in its menu (E).
 */
public abstract class BendingMount extends AbstractChestedHorse {
    private static final EntityDataAccessor<Boolean> SITTING = SynchedEntityData.defineId(BendingMount.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ABILITY = SynchedEntityData.defineId(BendingMount.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ARMORED = SynchedEntityData.defineId(BendingMount.class, EntityDataSerializers.BOOLEAN);
    private static final UUID ARMOR_ID = UUID.fromString("6f1d5c2a-3b8e-4c47-9a0e-2d6f1a7b9c31");
    private static final UUID ARMOR_BOOST_ID = UUID.fromString("0b9d7e44-5c1a-4f3e-8e62-91a7c4d2e5f8");

    /** The client's "rise" key (jump) for a flying mount; only read on the client, where the rider's flight is worked out. */
    public static volatile boolean clientAscend;

    private long moveReadyAt;

    protected BendingMount(EntityType<? extends AbstractChestedHorse> type, Level level) {
        super(type, level);
    }

    // ---- what each mount is ----

    /** Tames, heals, grows and breeds it. */
    public abstract Item food();

    /** Its armor item (only adults can wear it). */
    public abstract Item armorItem();

    /** Name of its special ability for the menu button ("Flying", "Lava walking"...). */
    public abstract String abilityName();

    /** Its defense move, aimed at a point. */
    protected abstract void defenseMove(Vec3 at, LivingEntity target);

    /** Ticks between two uses of its move. */
    protected abstract int moveCooldown();

    /** How far its move reaches (the AI uses it from inside this range). */
    protected abstract double moveRange();

    // ---- state ----

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(SITTING, false);
        entityData.define(ABILITY, true);
        entityData.define(ARMORED, false);
    }

    public boolean isOrderedToSit() { return entityData.get(SITTING); }

    private int lastSitToggle = -100;

    public void setOrderedToSit(boolean sit) { entityData.set(SITTING, sit); }

    /** Its special ability (flying, lava walking, diving, mining) is switched on. */
    public boolean abilityOn() { return entityData.get(ABILITY); }

    public void setAbilityOn(boolean on) { entityData.set(ABILITY, on); }

    /** Wearing its armor (synced, so the client can draw it). */
    public boolean hasArmor() { return entityData.get(ARMORED); }

    /** For the Bending Guide's pictures only (a client-side model): show it armored and saddled. */
    public void dressForGuide(boolean armor) {
        entityData.set(ARMORED, armor);
        setFlag(4, true);
    }

    public boolean isOwnedBy(Entity e) {
        return e != null && isTamed() && e.getUUID().equals(getOwnerUUID());
    }

    public LivingEntity owner() {
        UUID id = getOwnerUUID();
        return id == null ? null : level().getPlayerByUUID(id);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Sitting", isOrderedToSit());
        tag.putBoolean("AbilityOn", abilityOn());
        // The armor slot is not part of a chested mount's own save, so it was lost whenever the mount was saved
        // and loaded again (Mount Satchel, relogging). Keep it here.
        if (inventory != null && inventory.getContainerSize() > 1 && !inventory.getItem(1).isEmpty()) {
            tag.put("ArmorItem", inventory.getItem(1).save(new CompoundTag()));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setOrderedToSit(tag.getBoolean("Sitting"));
        setAbilityOn(!tag.contains("AbilityOn") || tag.getBoolean("AbilityOn"));
        if (tag.contains("ArmorItem", 10) && inventory != null && inventory.getContainerSize() > 1) {
            ItemStack armor = ItemStack.of(tag.getCompound("ArmorItem"));
            if (!armor.isEmpty() && isArmor(armor)) inventory.setItem(1, armor);
        }
        updateArmor();
    }

    /** Fixed stats instead of a horse's random ones. */
    @Override
    protected void randomizeAttributes(RandomSource random) {
    }

    // ---- armor ----

    @Override
    public boolean canWearArmor() {
        return !isBaby();
    }

    @Override
    public boolean isArmor(ItemStack stack) {
        return stack.is(armorItem());
    }

    @Override
    public void containerChanged(Container container) {
        super.containerChanged(container);
        updateArmor();
    }

    /** +11 armor while it wears its armor (adults only), plus its armor's boost. */
    protected void updateArmor() {
        if (level().isClientSide) return;
        boolean on = !isBaby() && inventory != null && inventory.getContainerSize() > 1 && isArmor(inventory.getItem(1));
        entityData.set(ARMORED, on);
        AttributeInstance armor = getAttribute(Attributes.ARMOR);
        if (armor != null) {
            armor.removeModifier(ARMOR_ID);
            if (on) armor.addTransientModifier(new AttributeModifier(ARMOR_ID, "Mount armor", 11, AttributeModifier.Operation.ADDITION));
        }
        AttributeInstance boost = getAttribute(armorBoostAttribute());
        if (boost != null) {
            boost.removeModifier(ARMOR_BOOST_ID);
            if (on && armorBoostAmount() != 0) {
                boost.addTransientModifier(new AttributeModifier(ARMOR_BOOST_ID, "Mount armor boost", armorBoostAmount(), AttributeModifier.Operation.ADDITION));
            }
        }
    }

    /** An attribute its armor raises (Burrow Badger: knockback resistance); none by default. */
    protected net.minecraft.world.entity.ai.attributes.Attribute armorBoostAttribute() {
        return Attributes.ARMOR_TOUGHNESS;
    }

    protected double armorBoostAmount() {
        return 0;
    }

    @Override
    public void ageUp(int amount, boolean forced) {
        super.ageUp(amount, forced);
        if (!isBaby()) updateArmor();
    }

    // ---- interaction ----

    /** Everything it eats (most mounts: just food()). */
    protected Ingredient foodIngredient() {
        return Ingredient.of(food());
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return foodIngredient().test(stack);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean client = level().isClientSide;
        // The Mount Satchel picks it up.
        if (stack.getItem() instanceof MountSatchel) return MountSatchel.capture(stack, player, this);
        // Its food: tame, heal, grow, breed.
        if (isFood(stack)) {
            if (client) return InteractionResult.CONSUME;
            boolean used = false;
            if (!isTamed()) {
                used = true;
                if (random.nextInt(3) == 0) {
                    tameWithName(player);
                    setOrderedToSit(false);
                    level().broadcastEntityEvent(this, (byte) 7);
                    player.displayClientMessage(Component.literal(getName().getString() + " trusts you now.").withStyle(ChatFormatting.GREEN), true);
                } else {
                    level().broadcastEntityEvent(this, (byte) 6);
                }
            } else if (getHealth() < getMaxHealth()) {
                heal(6);
                used = true;
            } else if (isBaby()) {
                ageUp(20 * 60, true);   // a minute closer to grown up
                used = true;
            } else if (canFallInLove()) {
                setInLove(player);
                used = true;
            }
            if (isBaby() && !used) {
                ageUp(20 * 60, true);
                used = true;
            }
            if (used) {
                if (!player.getAbilities().instabuild) stack.shrink(1);
                gameEvent(net.minecraft.world.level.gameevent.GameEvent.EAT, this);
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }
        if (!isTamed()) return InteractionResult.PASS;   // wild: it doesn't let you ride or load it
        if (!isOwnedBy(player)) {
            // Friends can hop on a saddled Cloud Bison behind its owner.
            if (isSaddled() && isVehicle() && canAddPassenger(player)) {
                if (!client) player.startRiding(this);
                return InteractionResult.sidedSuccess(client);
            }
            return InteractionResult.PASS;
        }
        if (player.isSecondaryUseActive()) {
            // Sneak + right-click: sit / stand, like a wolf. Main hand only, and once per click (a click can reach the
            // mount twice, once per hand, which flipped it to sitting and straight back to standing).
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (!client) {
                if (tickCount - lastSitToggle < 8) return InteractionResult.CONSUME;
                lastSitToggle = tickCount;
                setOrderedToSit(!isOrderedToSit());
                getNavigation().stop();
                setTarget(null);
                player.displayClientMessage(Component.literal(isOrderedToSit() ? "Sitting" : "Standing: it follows you and protects you")
                        .withStyle(ChatFormatting.AQUA), true);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (isBaby()) return InteractionResult.PASS;
        if (stack.is(Items.SADDLE) && !isSaddled()) {
            if (!client) {
                equipSaddle(SoundSource.NEUTRAL);
                if (!player.getAbilities().instabuild) stack.shrink(1);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (stack.is(Items.CHEST) && !hasChest()) {
            if (!client) {
                setChest(true);
                playChestEquipsSound();
                createInventory();
                if (!player.getAbilities().instabuild) stack.shrink(1);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (isArmor(stack) && inventory.getItem(1).isEmpty()) {
            if (!client) {
                inventory.setItem(1, stack.split(1));
                playSound(SoundEvents.ARMOR_EQUIP_DIAMOND, 1.0f, 1.0f);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (isSaddled()) {
            if (!client) {
                setOrderedToSit(false);
                doPlayerRide(player);
            }
            return InteractionResult.sidedSuccess(client);
        }
        // Not saddled yet: open its inventory (saddle, armor and chest slots).
        if (!client) openCustomInventoryScreen(player);
        return InteractionResult.sidedSuccess(client);
    }

    /** Puts a chest on this mount (the menu's Add Chest button; the right-click path does the same steps). */
    public void addChestFromMenu() {
        setChest(true);
        playChestEquipsSound();
        createInventory();
    }

    /** Tell the client which mount's menu is opening, so it can add the ability button. */
    @Override
    public void openCustomInventoryScreen(Player player) {
        if (player instanceof ServerPlayer sp) MountNetwork.screenOpening(sp, this);
        super.openCustomInventoryScreen(player);
    }

    // ---- breeding ----

    @Override
    public boolean canMate(Animal other) {
        return other != this && other.getClass() == getClass() && canParent() && ((BendingMount) other).canParent();
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        Entity e = getType().create(level);
        if (!(e instanceof BendingMount baby)) return null;
        // The baby is tamed to whoever bred its parents.
        ServerPlayer cause = getLoveCause();
        if (cause == null && partner instanceof Animal a) cause = a.getLoveCause();
        UUID owner = cause != null ? cause.getUUID() : getOwnerUUID();
        if (owner != null) {
            baby.setTamed(true);
            baby.setOwnerUUID(owner);
        }
        return baby;
    }

    // ---- the defense move ----

    public boolean moveReady() {
        return level().getGameTime() >= moveReadyAt;
    }

    /** Use its move toward a point (AI: its target; R while riding: where the rider looks). Babies can't. */
    public boolean useMove(Vec3 at, LivingEntity target) {
        if (isBaby() || !moveReady() || level().isClientSide) return false;
        moveReadyAt = level().getGameTime() + Math.max(10, Math.round(moveCooldown() * stat("Cooldown")));
        swing(InteractionHand.MAIN_HAND);
        defenseMove(at, target);
        return true;
    }

    /** Whoever kills a mount earns bending XP: 15 for a grown one, 5 for a baby. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!level().isClientSide && source.getEntity() instanceof ServerPlayer killer) {
            com.avatarawakens.korraforge.rpg.Leveling.addXp(killer, com.avatarawakens.korraforge.core.BendingData.get(killer), isBaby() ? 5 : 15);
        }
    }

    /** Things its move may hit: not itself, its riders, its owner or the owner's other mounts and pets. */
    protected boolean hittable(Entity e) {
        if (!(e instanceof LivingEntity l) || e == this || !l.isAlive() || l.isSpectator() || hasPassenger(e)) return false;
        if (e instanceof Player p && (p.isCreative() || isOwnedBy(p))) return false;
        if (e instanceof BendingMount m && m.isTamed() && getOwnerUUID() != null && getOwnerUUID().equals(m.getOwnerUUID())) return false;
        if (e instanceof net.minecraft.world.entity.TamableAnimal t && getOwnerUUID() != null && getOwnerUUID().equals(t.getOwnerUUID())) return false;
        return true;
    }

    // ---- growing with its owner ----

    private long statTick = -1;
    private final java.util.Map<String, Double> stats = new java.util.HashMap<>();

    /**
     * Its moves grow with its owner: the owner's overall bonus to this attribute (Damage, Cooldown, Range, Knockback),
     * the same total as the owner's Stat Bonuses. 1 when wild, or when the owner isn't on.
     */
    protected double stat(String attr) {
        if (level().isClientSide || getOwnerUUID() == null) return 1;
        long now = level().getGameTime();
        if (now != statTick) {
            stats.clear();
            statTick = now;
        }
        return stats.computeIfAbsent(attr, a -> {
            if (!(level().getPlayerByUUID(getOwnerUUID()) instanceof ServerPlayer owner)) return 1.0;
            return com.avatarawakens.korraforge.rpg.MenuService.elementFactor(owner,
                    com.avatarawakens.korraforge.core.BendingData.get(owner), a);
        });
    }

    /** How far its move reaches (and how close a foe must be for it to use it on its own). */
    public double scaledRange() {
        return moveRange() * stat("Range");
    }

    protected void hit(LivingEntity e, float damage) {
        e.hurt(damageSources().mobAttack(this), (float) (damage * stat("Damage")));
    }

    protected Vec3 mouth() {
        return position().add(0, getBbHeight() * 0.7, 0).add(getLookAngle().scale(getBbWidth() * 0.6));
    }

    protected ServerLevel serverLevel() {
        return (ServerLevel) level();
    }

    protected void sound(SoundEvent s, float volume, float pitch) {
        level().playSound(null, getX(), getY(), getZ(), s, SoundSource.NEUTRAL, volume, pitch);
    }

    // ---- riding ----

    /** Its riders are kept safe and comfortable by its ability (subclasses add effects); runs on the server. */
    protected void tickRiders() {
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide && isVehicle()) tickRiders();
        if (!level().isClientSide && calledBy != null) tickCall();
        // Tell the Mount Whistle where it is, so its owner can call it from anywhere.
        if (!level().isClientSide && isTamed() && tickCount % 40 == 0) MountWhistle.track(this);
    }

    /** A spot near this entity where the mount fits with solid ground under it (or air for a flying bison), else null. */
    @Nullable
    public Vec3 roomNear(Entity near) {
        double reach = getBbWidth() / 2 + 1.5;
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI * 2 / 8 + (i / 8) * 0.4;
            double r = reach + (i / 8) * 1.5;
            double x = near.getX() + Math.cos(a) * r, z = near.getZ() + Math.sin(a) * r;
            for (int dy = 0; dy <= 2; dy++) {
                for (int sign : new int[]{1, -1}) {
                    Vec3 at = new Vec3(x, Math.floor(near.getY()) + dy * sign, z);
                    if (!level().noCollision(this, getDimensions(getPose()).makeBoundingBox(at))) continue;
                    if (!level().getBlockState(net.minecraft.core.BlockPos.containing(at).below()).isSolid() && !canFlyToOwner()) continue;
                    return at;
                }
            }
        }
        return null;
    }

    /** Whether it can wait in mid-air when catching up (the bison with flying on). */
    protected boolean canFlyToOwner() {
        return false;
    }

    /** Tamed mounts never suffocate in walls (big ones clip blocks when they turn or land). */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (isTamed() && source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)) return true;
        return super.isInvulnerableTo(source);
    }

    // ---- answering the Mount Whistle ----

    /** The player who whistled for it (it's travelling to them), or null. */
    private UUID calledBy;
    private int callLeft, callRepath;
    private Vec3 callLastPos;
    private int callStuck;

    /** Head for this player, walking (or flying), however far: its area is kept loaded around it on the way. */
    public void callTo(ServerPlayer player) {
        calledBy = player.getUUID();
        callLeft = 20 * 60 * 10;      // gives up after 10 minutes
        callRepath = 0;
        callStuck = 0;
        callLastPos = position();
        setOrderedToSit(false);
        ejectPassengers();
        setTarget(null);
    }

    public boolean isCalled() {
        return calledBy != null;
    }

    private void endCall(@Nullable ServerPlayer owner, @Nullable String message) {
        calledBy = null;
        getNavigation().stop();
        if (owner != null && message != null) owner.displayClientMessage(Component.literal(message).withStyle(ChatFormatting.GREEN), true);
    }

    private void tickCall() {
        ServerPlayer owner = level().getServer() == null ? null : level().getServer().getPlayerList().getPlayer(calledBy);
        if (owner == null || owner.level() != level() || !owner.isAlive() || isOrderedToSit() || isVehicle()) {
            endCall(null, null);
            return;
        }
        if (--callLeft <= 0) {
            endCall(owner, "Your " + getDisplayName().getString() + " couldn't find its way to you.");
            return;
        }
        // keep the ground around it loaded while it travels (each ticket lasts 5 s)
        if (tickCount % 20 == 0 && level() instanceof ServerLevel sl) {
            ChunkPos cp = new ChunkPos(blockPosition());
            sl.getChunkSource().addRegionTicket(MountWhistle.TICKET, cp, 2, cp);
        }
        double arrive = getBbWidth() / 2 + 3;
        if (distanceToSqr(owner) < arrive * arrive) {
            endCall(owner, "Your " + getDisplayName().getString() + " has arrived!");
            return;
        }
        getLookControl().setLookAt(owner, 10, getMaxHeadXRot());
        callMove(owner);
    }

    /** One step of the journey. Walkers path towards the player in hops they can plan (flyers override this). */
    protected void callMove(ServerPlayer owner) {
        if (--callRepath > 0 && !getNavigation().isDone()) return;
        callRepath = 20;
        // stuck for a while (wall, cliff): try a hop to the side
        if (callLastPos != null && position().distanceToSqr(callLastPos) < 1) callStuck++;
        else callStuck = 0;
        callLastPos = position();
        Vec3 to = owner.position().subtract(position());
        Vec3 target;
        if (to.horizontalDistance() > 14) {
            Vec3 dir = new Vec3(to.x, 0, to.z).normalize();
            if (callStuck >= 3) dir = dir.yRot((random.nextBoolean() ? 1 : -1) * (float) (Math.PI / 2.5));
            Vec3 step = position().add(dir.scale(12));
            int y = level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (int) Math.floor(step.x), (int) Math.floor(step.z));
            // underground (badger tunnels, caves): stay at its own height
            target = new Vec3(step.x, Math.abs(y - getY()) > 12 ? getY() : y, step.z);
        } else {
            target = owner.position();
        }
        getNavigation().moveTo(target.x, target.y, target.z, 1.5);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && reason.shouldDestroy()) MountWhistle.forget(this);
        super.remove(reason);
    }

    @Override
    public boolean isImmobile() {
        return super.isImmobile() || (isOrderedToSit() && !isVehicle());
    }

    @Override
    public void travel(Vec3 input) {
        if (isOrderedToSit() && !isVehicle()) {
            input = Vec3.ZERO;
            setDeltaMovement(getDeltaMovement().multiply(0, 1, 0));
        }
        super.travel(input);
    }

    // ---- sounds: not a horse ----

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        if (state.getFluidState().isEmpty()) playSound(state.getSoundType().getStepSound(), 0.15f, 1.0f);
    }

    @Override
    protected SoundEvent getAngrySound() {
        return getAmbientSound();
    }

    @Override
    protected SoundEvent getEatingSound() {
        return SoundEvents.GENERIC_EAT;
    }

    // ---- AI ----

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new BabyPanicGoal(this));
        goalSelector.addGoal(2, new SitGoal(this));
        goalSelector.addGoal(3, new FightGoal(this));
        goalSelector.addGoal(4, new BreedGoal(this, 1.0));
        goalSelector.addGoal(5, new TemptGoal(this, 1.2, foodIngredient(), false));
        goalSelector.addGoal(6, new FollowOwnerGoal(this));
        goalSelector.addGoal(7, new FollowParentGoal(this, 1.0));
        goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 6));
        goalSelector.addGoal(10, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new DefendSelfGoal(this));
        targetSelector.addGoal(2, new OwnerHurtGoal(this));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false,
                e -> isTamed() && !isOrderedToSit() && !isBaby() && e instanceof Enemy && !(e instanceof Creeper)
                        && owner() != null && e.distanceTo(owner()) < 16));
    }

    /** Babies run when hurt. */
    static class BabyPanicGoal extends PanicGoal {
        private final BendingMount mount;

        BabyPanicGoal(BendingMount mount) {
            super(mount, 1.4);
            this.mount = mount;
        }

        @Override
        public boolean canUse() {
            return mount.isBaby() && super.canUse();
        }
    }

    static class SitGoal extends Goal {
        private final BendingMount mount;

        SitGoal(BendingMount mount) {
            this.mount = mount;
            setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return mount.isTamed() && mount.isOrderedToSit() && !mount.isVehicle() && !mount.isInWater();
        }

        @Override
        public void start() {
            mount.getNavigation().stop();
        }
    }

    /** Fights its target: its move when it's ready and in range, otherwise it closes in and bites/rams. */
    static class FightGoal extends Goal {
        private final BendingMount mount;
        private int attackCooldown;
        private int repath;

        FightGoal(BendingMount mount) {
            this.mount = mount;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = mount.getTarget();
            return t != null && t.isAlive() && !mount.isBaby() && !mount.isVehicle() && !mount.isOrderedToSit();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            mount.getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity t = mount.getTarget();
            if (t == null) return;
            mount.getLookControl().setLookAt(t, 30, 30);
            double dist = mount.distanceTo(t);
            if (attackCooldown > 0) attackCooldown--;
            if (repath > 0) repath--;
            if (dist <= mount.scaledRange() && mount.moveReady() && mount.hasLineOfSight(t)) {
                mount.useMove(t.getBoundingBox().getCenter(), t);
            }
            if (repath <= 0) {
                mount.getNavigation().moveTo(t, 1.2);
                repath = 10;
            }
            double reach = mount.getBbWidth() * 0.8 + t.getBbWidth() * 0.5 + 0.8;
            if (dist <= reach && attackCooldown <= 0) {
                mount.swing(InteractionHand.MAIN_HAND);
                mount.doHurtTarget(t);
                attackCooldown = 20;
            }
        }
    }

    /** Standing tamed mounts follow their owner (teleporting if left far behind). */
    static class FollowOwnerGoal extends Goal {
        private final BendingMount mount;
        private int repath;

        FollowOwnerGoal(BendingMount mount) {
            this.mount = mount;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity o = mount.owner();
            return mount.isTamed() && !mount.isOrderedToSit() && !mount.isVehicle() && o != null && !o.isSpectator()
                    && o.level() == mount.level() && mount.distanceToSqr(o) > 36 && !mount.isLeashed() && !mount.isCalled();
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity o = mount.owner();
            return o != null && !mount.isOrderedToSit() && !mount.isVehicle() && mount.distanceToSqr(o) > 9 && !mount.isCalled();
        }

        @Override
        public void stop() {
            mount.getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity o = mount.owner();
            if (o == null) return;
            mount.getLookControl().setLookAt(o, 10, mount.getMaxHeadXRot());
            if (--repath > 0) return;
            repath = 10;
            // Left far behind: catch up, but only to a spot it fits (never into walls; the bison is huge).
            Vec3 spot = mount.distanceToSqr(o) > 400 && o.onGround() ? mount.roomNear(o) : null;
            if (spot != null) {
                mount.teleportTo(spot.x, spot.y, spot.z);
                mount.getNavigation().stop();
            } else {
                mount.getNavigation().moveTo(o, 1.25);
            }
        }
    }

    /** Fights back when hurt (and the herd joins in) - but never against its owner. */
    static class DefendSelfGoal extends HurtByTargetGoal {
        private final BendingMount mount;

        DefendSelfGoal(BendingMount mount) {
            super(mount);
            this.mount = mount;
            setAlertOthers();
        }

        @Override
        public boolean canUse() {
            LivingEntity attacker = mount.getLastHurtByMob();
            return !mount.isBaby() && !mount.isOwnedBy(attacker) && super.canUse();
        }
    }

    /** When the owner gets hurt, it turns on whoever did it. */
    static class OwnerHurtGoal extends TargetGoal {
        private final BendingMount mount;
        private LivingEntity attacker;
        private int lastTimestamp;

        OwnerHurtGoal(BendingMount mount) {
            super(mount, false);
            this.mount = mount;
            setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (!mount.isTamed() || mount.isOrderedToSit() || mount.isBaby()) return false;
            LivingEntity o = mount.owner();
            if (o == null) return false;
            attacker = o.getLastHurtByMob();
            int ts = o.getLastHurtByMobTimestamp();
            return ts != lastTimestamp && attacker != null && attacker != mount && !mount.isOwnedBy(attacker)
                    && canAttack(attacker, net.minecraft.world.entity.ai.targeting.TargetingConditions.DEFAULT);
        }

        @Override
        public void start() {
            mob.setTarget(attacker);
            LivingEntity o = mount.owner();
            if (o != null) lastTimestamp = o.getLastHurtByMobTimestamp();
            super.start();
        }
    }

    // ---- shared move effects ----

    /** A cone in front: everything inside gets the effect. */
    protected void cone(Vec3 dir, double range, double halfAngleDeg, java.util.function.Consumer<LivingEntity> effect) {
        range *= stat("Range");
        Vec3 eye = position().add(0, getBbHeight() * 0.6, 0);
        for (Entity e : level().getEntities(this, getBoundingBox().inflate(range), this::hittable)) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            if (to.length() > range) continue;
            if (Util.angleBetween(dir, to) > Math.toRadians(halfAngleDeg)) continue;
            effect.accept((LivingEntity) e);
        }
    }

    protected Vec3 dirTo(Vec3 at) {
        Vec3 d = at.subtract(position().add(0, getBbHeight() * 0.6, 0));
        return d.lengthSqr() < 1.0e-4 ? getLookAngle() : d.normalize();
    }

    protected void line(Vec3 from, Vec3 dir, double length, net.minecraft.core.particles.ParticleOptions p) {
        length *= stat("Range");
        for (double s = 0; s < length; s += 0.6) Util.particles(serverLevel(), p, from.add(dir.scale(s)), 2, 0.15, 0.0);
    }

    /** Hearts or smoke for taming (entity events 7 / 6, like wolves). */
    @Override
    public void handleEntityEvent(byte id) {
        if (id == 7 || id == 6) {
            net.minecraft.core.particles.ParticleOptions p = id == 7 ? ParticleTypes.HEART : ParticleTypes.SMOKE;
            for (int i = 0; i < 7; i++) {
                level().addParticle(p, getRandomX(1.0), getRandomY() + 0.5, getRandomZ(1.0),
                        random.nextGaussian() * 0.02, random.nextGaussian() * 0.02, random.nextGaussian() * 0.02);
            }
        } else {
            super.handleEntityEvent(id);
        }
    }
}
