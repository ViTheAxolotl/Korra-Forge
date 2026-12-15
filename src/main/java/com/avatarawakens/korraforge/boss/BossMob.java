package com.avatarawakens.korraforge.boss;

import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import com.avatarawakens.korraforge.mob.BenderMob;
import com.avatarawakens.korraforge.relic.NecklaceItem;
import com.avatarawakens.korraforge.relic.RelicItems;
import com.avatarawakens.korraforge.relic.SpecialRelic;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A temple boss (1.4.0): a rank III bender with its own stronger moves, three phases (new moves at 2/3 and 1/3
 * health), a boss bar, knockback immunity and only a 1 s chiblock. More health for every extra player nearby. If
 * everyone leaves, it heals and goes back to its altar. Drops its artifact piece, a relic and lots of XP, but no
 * Bending Essence (it's summoned with essence).
 */
public abstract class BossMob extends BenderMob {
    private final ServerBossEvent bar;
    private BlockPos home;
    /** The Summoning Altar that called it (its first defeat makes the boss chest appear). */
    private BlockPos altar;
    private int lonely;
    private int lastPhase = 1;
    private final List<UUID> minions = new ArrayList<>();

    protected BossMob(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        bar = new ServerBossEvent(Component.translatable(type.getDescriptionId()), barColor(), BossEvent.BossBarOverlay.NOTCHED_6);
        setPersistenceRequired();
        xpReward = 250;
    }

    protected abstract BossEvent.BossBarColor barColor();

    /** The phase (1-3) a move first appears in. */
    protected abstract int movePhase(String move);

    /** This boss's element (for its relic drop). */
    protected abstract Element element();

    /** Its incomplete artifact. */
    protected abstract Item artifactPiece();

    /** Something special when a new phase starts (armor plates, summons...). */
    protected void onPhase(int phase) {}

    public int phase() {
        float f = getHealth() / getMaxHealth();
        return f > 2f / 3f ? 1 : f > 1f / 3f ? 2 : 3;
    }

    public void setHome(BlockPos pos) {
        home = pos.immutable();
    }

    public void setAltar(BlockPos pos) {
        altar = pos.immutable();
    }

    /** An Echo (2.5.0): a weaker copy that guards a room of a mega dungeon. No artifact piece, 60% health. */
    private boolean echo;

    public boolean isEcho() {
        return echo;
    }

    /** Call after finalizeSpawn. */
    public void makeEcho(BlockPos homePos) {
        echo = true;
        home = homePos.immutable();
        AttributeInstance hp = getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(hp.getBaseValue() * 0.6);
        setHealth(getMaxHealth());
        xpReward = 120;
        setCustomName(Component.literal("Echo of the " + Component.translatable(getType().getDescriptionId()).getString()));
    }

    @Override
    public void die(net.minecraft.world.damagesource.DamageSource source) {
        super.die(source);
        if (!level().isClientSide && altar != null
                && level().getBlockEntity(altar) instanceof com.avatarawakens.korraforge.dungeon.AltarBlockEntity a) {
            a.reward();
        }
    }

    @Override
    protected boolean moveAllowed(String move) {
        return movePhase(move) <= phase();
    }

    @Override
    protected int castGap() {
        return phase() == 3 ? 8 : 12;
    }

    /** Bosses use their moves at a player's pace, not twice as slowly like the grunts. */
    @Override
    protected long cooldownTicks(long playerMs) {
        return Math.round(playerMs / 50.0 * (phase() == 3 ? 0.8 : 1.0));
    }

    @Override
    protected int essenceDrop() {
        return 0;
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable(getType().getDescriptionId());
    }

    /** Chiblocking only stuns a boss for a moment. */
    @Override
    public void chiBlock(long millis) {
        super.chiBlock(Math.min(millis, 1000));
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }

    @Override
    public boolean canChangeDimensions() {
        return false;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data, tag);
        setRank(3);
        xpReward = 250;
        // +50% health for each extra player who came to the fight.
        int players = level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(32), p -> !p.isSpectator()).size();
        AttributeInstance hp = getAttribute(Attributes.MAX_HEALTH);
        if (hp != null && players > 1) hp.setBaseValue(hp.getBaseValue() * (1 + 0.5 * (players - 1)));
        setHealth(getMaxHealth());
        return out;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bar.setProgress(getHealth() / getMaxHealth());
        int p = phase();
        if (p > lastPhase) {
            lastPhase = p;
            ServerLevel sl = (ServerLevel) level();
            Util.particles(sl, castParticle(), position().add(0, 1.5, 0), 60, 1.2, 0.15);
            playBendingSound(position(), SoundEvents.WITHER_SPAWN, 0.6f, 1.4f);
            for (ServerPlayer sp : bar.getPlayers()) {
                sp.displayClientMessage(Component.literal(getDisplayName().getString() + " grows stronger!").withStyle(ChatFormatting.RED), true);
            }
            onPhase(p);
        }
        // Nobody at all around (any game mode) for 30 s: heal up and go home.
        if (tickCount % 20 == 0) {
            boolean anyone = !level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(48), pl -> !pl.isSpectator()).isEmpty();
            lonely = anyone ? 0 : lonely + 1;
            if (lonely >= 30 && (getHealth() < getMaxHealth() || home != null && distanceToSqr(Vec3.atCenterOf(home)) > 25)) {
                setHealth(getMaxHealth());
                lastPhase = 1;
                setTarget(null);
                if (home != null) teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
            }
        }
    }

    // ---- minions ----

    /** Call up to `count` helpers (its element's bender mob), never more than 2 alive at once. */
    protected void summon(EntityType<? extends Mob> type, int count) {
        ServerLevel sl = (ServerLevel) level();
        minions.removeIf(id -> {
            var e = sl.getEntity(id);
            return e == null || !e.isAlive();
        });
        for (int i = 0; i < count && minions.size() < 2; i++) {
            Mob m = type.create(sl);
            if (m == null) return;
            Vec3 at = position().add(random.nextInt(7) - 3, 0.5, random.nextInt(7) - 3);
            m.moveTo(at.x, at.y, at.z, random.nextFloat() * 360, 0);
            if (!sl.noCollision(m)) m.moveTo(getX(), getY() + 0.5, getZ());
            m.finalizeSpawn(sl, sl.getCurrentDifficultyAt(blockPosition()), MobSpawnType.MOB_SUMMONED, null, null);
            if (m instanceof BenderMob b) b.makeGuard(home != null ? home : blockPosition());
            m.setTarget(getTarget());
            sl.addFreshEntity(m);
            minions.add(m.getUUID());
            Util.particles(sl, ParticleTypes.POOF, m.position().add(0, 1, 0), 15, 0.4, 0.05);
        }
    }

    /** Players this boss is fighting (near it). */
    protected List<Player> foes(double radius) {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius), p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }

    // ---- drops ----

    @Override
    protected void dropExtras() {
        if (!echo) spawnAtLocation(new ItemStack(artifactPiece()));
        if (random.nextBoolean()) {
            List<SpecialRelic> mine = new ArrayList<>();
            for (SpecialRelic r : SpecialRelic.values()) if (r.element == element()) mine.add(r);
            spawnAtLocation(new ItemStack(RelicItems.SPECIALS.get(mine.get(random.nextInt(mine.size()))).get()));
        } else {
            int tier = random.nextFloat() < 0.7f ? 2 : 3;
            ItemStack n = new ItemStack(RelicItems.NECKLACES.get(element()).get(tier - 1).get());
            NecklaceItem.roll(n, random);
            spawnAtLocation(n);
        }
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return true;
    }

    // ---- boss bar ----

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        bar.setName(getDisplayName());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) tag.putLong("Home", home.asLong());
        if (altar != null) tag.putLong("Altar", altar.asLong());
        tag.putBoolean("Echo", echo);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Home")) home = BlockPos.of(tag.getLong("Home"));
        if (tag.contains("Altar")) altar = BlockPos.of(tag.getLong("Altar"));
        echo = tag.getBoolean("Echo");
        if (hasCustomName()) bar.setName(getDisplayName());
    }

}
