package com.avatarawakens.korraforge.mob;

import com.avatarawakens.korraforge.core.BendingData;
import com.avatarawakens.korraforge.core.Util;
import com.avatarawakens.korraforge.rpg.Leveling;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A rogue bender (1.1.0): a mob that fights with its element's moves. Every mob has a rank (I-III, 1-3 points in its
 * moves, like a player's skill tree ranks): each rank past I gives +60% damage, -8% cooldown and +8% range. Cooldowns
 * are twice a player's, and every move is telegraphed for half a second before it fires.
 *
 * Chi: any chi move that hits one blocks its bending for 4 s (Counter: 6 s, Paralyze freezes it too) and chi moves deal
 * +30% to it. While its chi is blocked it can only punch.
 */
public abstract class BenderMob extends Monster {
    private static final EntityDataAccessor<Integer> RANK = SynchedEntityData.defineId(BenderMob.class, EntityDataSerializers.INT);
    /** Ticks a move is telegraphed before it fires. */
    protected static final int WINDUP = 10;
    /** Ticks between two moves at the least. */
    private static final int CAST_GAP = 20;

    /** A move this mob can use: its range window, cooldown (player's, in ms; doubled for mobs) and what it does. */
    protected record Move(String name, double minRange, double maxRange, long playerCooldownMs, int windup, Consumer<LivingEntity> cast) {}

    private final List<Move> moves = new ArrayList<>();
    private final Map<String, Long> readyAt = new HashMap<>();
    private final List<MobSpell> spells = new ArrayList<>();
    private long nextCast;
    private long chiBlockedUntil;
    private Move casting;
    private LivingEntity castTarget;
    private int castTicks;

    protected BenderMob(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        addMoves();
    }

    /** Add this mob's moves with addMove (called once from the constructor). */
    protected abstract void addMoves();

    protected void addMove(String name, double minRange, double maxRange, long playerCooldownMs, Consumer<LivingEntity> cast) {
        moves.add(new Move(name, minRange, maxRange, playerCooldownMs, WINDUP, cast));
    }

    protected void addMove(String name, double minRange, double maxRange, long playerCooldownMs, int windup, Consumer<LivingEntity> cast) {
        moves.add(new Move(name, minRange, maxRange, playerCooldownMs, windup, cast));
    }

    /** The element particle and sound used to telegraph a move. */
    protected abstract ParticleOptions castParticle();

    protected abstract SoundEvent castSound();

    /** The distance this mob likes to fight from. */
    protected abstract double keepMin();

    protected abstract double keepMax();

    /** Its Bending Essence item. */
    protected abstract Item essence();

    /** Small extra drops (vanilla items). */
    protected abstract void dropExtras();

    /** False if it can't bend right now for an element reason (the Brute off the earth). */
    protected boolean canBendHere() {
        return true;
    }

    /** Damage multiplier for its element right now (fire in the rain...). */
    protected float elementFactor() {
        return 1.0f;
    }

    /** Whether it would start a fight with this target (the Spirit Realm's fighters leave benders of their own element alone). */
    protected boolean wantsToAttack(LivingEntity target) {
        return true;
    }

    /** Whether it attacks players on sight (the Gale Drifter doesn't). */
    protected boolean hostile() {
        return true;
    }

    // ---- rank ----

    public int rank() {
        return Math.max(1, Math.min(3, entityData.get(RANK)));
    }

    public void setRank(int r) {
        entityData.set(RANK, Math.max(1, Math.min(3, r)));
        xpReward = 4 + 4 * rank();
    }

    public float rankDamage() { return 1 + 0.6f * (rank() - 1); }

    public double rankRange() { return 1 + 0.08 * (rank() - 1); }

    /** A mob's cooldown: twice the player's, -8% per rank. */
    protected long cooldownTicks(long playerMs) {
        return Math.round(playerMs / 50.0 * 2 * (1 - 0.08 * (rank() - 1)));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(RANK, 1);
    }

    /** "Ember Zealot II". */
    @Override
    protected Component getTypeName() {
        String numeral = rank() == 3 ? "III" : rank() == 2 ? "II" : "I";
        return super.getTypeName().copy().append(" " + numeral);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        SpawnGroupData data, CompoundTag tag) {
        Difficulty d = level.getDifficulty();
        float roll = random.nextFloat();
        int r = switch (d) {
            case PEACEFUL, EASY -> 1;
            case NORMAL -> roll < 0.65f ? 1 : 2;
            case HARD -> roll < 0.6f ? 2 : 3;
        };
        setRank(r);
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data, tag);
        // 20% of naturally spawned benders bring a wild mount of their element along.
        if ((reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION) && random.nextFloat() < 0.2f) {
            EntityType<? extends net.minecraft.world.entity.Mob> type = companionMount();
            net.minecraft.world.entity.Mob mount = type == null ? null : type.create(level.getLevel());
            if (mount != null) {
                mount.moveTo(getX() + random.nextInt(5) - 2, getY(), getZ() + random.nextInt(5) - 2, random.nextFloat() * 360, 0);
                if (level.noCollision(mount)) {
                    mount.finalizeSpawn(level, difficulty, MobSpawnType.EVENT, null, null);
                    if (mount instanceof net.minecraft.world.entity.AgeableMob baby) baby.setAge(0);   // always an adult
                    level.addFreshEntity(mount);
                }
            }
        }
        return result;
    }

    /** The wild mount that sometimes comes with this bender (its element's mount). */
    protected EntityType<? extends net.minecraft.world.entity.Mob> companionMount() {
        return null;
    }

    // ---- dungeon guards ----

    /** Spawned by a dungeon's Guard Spawner: always fights players, stays in its room, never despawns. */
    private boolean guard;
    private BlockPos guardHome;

    public boolean isGuard() { return guard; }

    public void makeGuard(BlockPos home) {
        guard = true;
        guardHome = home;
        setPersistenceRequired();
        restrictTo(home, 10);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Rank", rank());
        if (guard && guardHome != null) tag.putLong("GuardHome", guardHome.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Rank")) setRank(tag.getInt("Rank"));
        if (tag.contains("GuardHome")) makeGuard(BlockPos.of(tag.getLong("GuardHome")));
    }

    /** People, not night creatures: they don't prefer the dark (so they spawn and wander by day too). */
    @Override
    public float getWalkTargetValue(BlockPos pos, LevelReader level) {
        return 0.0f;
    }

    // ---- chi ----

    public boolean isChiBlocked() {
        return level().getGameTime() < chiBlockedUntil;
    }

    /** Block its bending for a while: it stops what it was casting and can only punch. */
    public void chiBlock(long millis) {
        chiBlockedUntil = Math.max(chiBlockedUntil, level().getGameTime() + millis / 50);
        casting = null;
        if (level() instanceof ServerLevel sl) {
            Util.particles(sl, ParticleTypes.CRIT, getEyePosition(), 10, 0.3, 0.1);
        }
    }

    // ---- hitting things ----

    /** Damage from one of its moves, scaled by its rank and element. */
    public void hitWithBending(LivingEntity target, float baseDamage) {
        if (baseDamage <= 0) return;
        target.hurt(damageSources().mobAttack(this), baseDamage * rankDamage() * elementFactor());
    }

    public void playBendingSound(Vec3 at, SoundEvent sound, float volume, float pitch) {
        level().playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    public void addSpell(MobSpell spell) {
        spells.add(spell);
    }

    /** Where its moves come from: a little in front of its chest. */
    protected Vec3 hands() {
        return getEyePosition().add(getLookAngle().scale(0.6)).add(0, -0.35, 0);
    }

    protected Vec3 aimAt(LivingEntity target, Vec3 from) {
        Vec3 to = target.getBoundingBox().getCenter();
        Vec3 d = to.subtract(from);
        return d.lengthSqr() < 1.0e-4 ? getLookAngle() : d.normalize();
    }

    // ---- ticking ----

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        // Tick a copy: a spell can start new ones while it ticks (a volley firing its bolts), which would break the loop.
        if (!spells.isEmpty()) {
            List<MobSpell> running = new ArrayList<>(spells);
            spells.clear();
            for (MobSpell s : running) {
                if (s.tick()) spells.add(s);
            }
        }
        if (casting != null) {
            castTicks--;
            if (castTicks % 3 == 0) Util.particles((ServerLevel) level(), castParticle(), hands(), 3, 0.15, 0.01);
            if (castTarget != null) getLookControl().setLookAt(castTarget, 30, 30);
            if (castTicks <= 0) {
                Move m = casting;
                casting = null;
                if (castTarget != null && castTarget.isAlive() && !isChiBlocked() && canBendHere()) {
                    swing(InteractionHand.MAIN_HAND);
                    m.cast().accept(castTarget);
                }
            }
        }
    }

    /** Try to start a move against this target (from the attack goal). */
    private boolean tryCast(LivingEntity target, double dist) {
        long now = level().getGameTime();
        if (now < nextCast || casting != null || isChiBlocked() || !canBendHere() || !hasLineOfSight(target)) return false;
        List<Move> options = new ArrayList<>();
        for (Move m : moves) {
            if (dist < m.minRange() || dist > m.maxRange() * rankRange()) continue;
            if (now < readyAt.getOrDefault(m.name(), 0L)) continue;
            if (!moveAllowed(m.name())) continue;
            options.add(m);
        }
        if (options.isEmpty()) return false;
        Collections.shuffle(options, new java.util.Random(random.nextLong()));
        Move m = options.get(0);
        casting = m;
        castTarget = target;
        castTicks = m.windup();
        readyAt.put(m.name(), now + cooldownTicks(m.playerCooldownMs()));
        nextCast = now + m.windup() + castGap();
        playBendingSound(position(), castSound(), 0.8f, 1.0f + random.nextFloat() * 0.2f);
        return true;
    }

    /** Bosses: only some moves in each phase. */
    protected boolean moveAllowed(String move) {
        return true;
    }

    /** Ticks between two moves at the least (bosses cast faster). */
    protected int castGap() {
        return CAST_GAP;
    }

    /** How much Bending Essence it drops when a player kills it (bosses drop none: they're summoned with it). */
    protected int essenceDrop() {
        int r = rank();
        return r == 1 ? 1 + random.nextInt(2) : r == 2 ? 2 + random.nextInt(2) : 4 + random.nextInt(2);
    }

    /** True while it's winding up a move. */
    public boolean isCasting() {
        return casting != null;
    }

    // ---- death ----

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean hitByPlayer) {
        super.dropCustomDeathLoot(source, looting, hitByPlayer);
        if (hitByPlayer) {
            int n = essenceDrop();
            if (n > 0) spawnAtLocation(new ItemStack(essence(), n));
        }
        dropExtras();
    }

    protected void dropSome(Item item, int min, int max) {
        int n = min + random.nextInt(max - min + 1);
        if (n > 0) spawnAtLocation(new ItemStack(item, n));
    }

    protected void dropChance(Item item, float chance) {
        if (random.nextFloat() < chance) spawnAtLocation(new ItemStack(item));
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        // Bending XP for whoever killed it: 10 / 15 / 25 by rank.
        if (!level().isClientSide && source.getEntity() instanceof ServerPlayer killer) {
            int r = rank();
            Leveling.addXp(killer, BendingData.get(killer), r == 1 ? 10 : r == 2 ? 15 : 25);
        }
    }

    // ---- AI ----

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new net.minecraft.world.entity.ai.goal.FloatGoal(this));
        goalSelector.addGoal(2, new BendingAttackGoal(this));
        goalSelector.addGoal(6, new net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new net.minecraft.world.entity.ai.goal.LookAtPlayerGoal(this, net.minecraft.world.entity.player.Player.class, 10));
        goalSelector.addGoal(8, new net.minecraft.world.entity.ai.goal.RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal(this).setAlertOthers(getClass()));
        // Hostile benders hunt players; peaceful ones (Gale Drifter) only do when guarding a dungeon.
        targetSelector.addGoal(2, new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(this,
                net.minecraft.world.entity.player.Player.class, 10, true, false, t -> (hostile() || guard) && wantsToAttack(t)));
    }

    /**
     * Fights from its favourite distance with its moves; walks closer or backs off to stay there. While its chi is
     * blocked it closes in and punches instead.
     */
    static class BendingAttackGoal extends Goal {
        private final BenderMob mob;
        private int punchCooldown;
        private int repath;

        BendingAttackGoal(BenderMob mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = mob.getTarget();
            return t != null && t.isAlive();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void stop() {
            mob.getNavigation().stop();
            mob.setAggressive(false);
        }

        @Override
        public void start() {
            mob.setAggressive(true);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity t = mob.getTarget();
            if (t == null) return;
            mob.getLookControl().setLookAt(t, 30, 30);
            double dist = mob.distanceTo(t);
            if (punchCooldown > 0) punchCooldown--;
            if (repath > 0) repath--;
            if (mob.isChiBlocked() || !mob.canBendHere()) {
                // No bending: close in and punch.
                if (repath <= 0) {
                    mob.getNavigation().moveTo(t, 1.1);
                    repath = 10;
                }
                if (dist < 2.2 && punchCooldown <= 0) {
                    mob.swing(InteractionHand.MAIN_HAND);
                    mob.doHurtTarget(t);
                    punchCooldown = 20;
                }
                return;
            }
            if (mob.isCasting()) {
                mob.getNavigation().stop();
                return;
            }
            boolean sees = mob.hasLineOfSight(t);
            if (dist > mob.keepMax() || !sees) {
                if (repath <= 0) {
                    mob.getNavigation().moveTo(t, 1.0);
                    repath = 10;
                }
            } else if (dist < mob.keepMin()) {
                if (repath <= 0) {
                    Vec3 away = DefaultRandomPos.getPosAway(mob, 8, 4, t.position());
                    if (away != null) mob.getNavigation().moveTo(away.x, away.y, away.z, 1.15);
                    repath = 15;
                }
            } else if (repath <= 0) {
                mob.getNavigation().stop();
            }
            if (mob.tryCast(t, dist)) mob.getNavigation().stop();
        }
    }
}
