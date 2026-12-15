package com.avatarawakens.korraforge.dungeon;

import com.avatarawakens.korraforge.mob.BenderMob;
import com.avatarawakens.korraforge.mob.MobRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Guard Spawner, set in the floor of a fight room. When a player walks in, it calls up the room's guards and closes
 * the room's seals; when every guard is beaten, the seals open. A day later (with nobody around) it's ready again.
 */
public class GuardSpawnerBlockEntity extends DungeonBlockEntity {
    public static final long RESET_TICKS = 24_000;
    private static final int READY = 0, FIGHTING = 1, DONE = 2;
    private int state = READY;
    private long since;
    private final List<UUID> guards = new ArrayList<>();
    /** Mega dungeons (2.5.0): how many waves come one after another, and whether this room holds an Echo. */
    private int waves = 1, wave;
    private boolean elite;
    /** Overworld mega dungeons (2.8.0): the room holds its temple's mini boss, with a pair of benders. */
    private boolean miniBoss;

    public GuardSpawnerBlockEntity(BlockPos pos, BlockState st) {
        super(DungeonBlocks.GUARD_SPAWNER_BE.get(), pos, st);
    }

    private Theme theme() {
        return getBlockState().getValue(Theme.PROPERTY);
    }

    @Override
    public void serverTick() {
        if (level.getGameTime() % 10 != 0) return;
        ServerLevel sl = serverLevel();
        long now = level.getGameTime();
        switch (state) {
            case READY -> {
                if (sl.getDifficulty() != Difficulty.PEACEFUL && playerNear(7)) {
                    wave = 1;
                    spawnGuards(sl);
                    SealBlock.setAll(level, worldPosition, 12, false, false);
                    state = FIGHTING;
                    since = now;
                    setChanged();
                }
            }
            case FIGHTING -> {
                guards.removeIf(id -> {
                    Entity e = sl.getEntity(id);
                    // a soothed Hollow Shade counts as beaten
                    return e == null || !e.isAlive() || e instanceof com.avatarawakens.korraforge.spirit.HollowShade shade && shade.isCalm();
                });
                boolean abandoned = now - since > 6000 && !anyoneNear(24);
                if (guards.isEmpty() && !abandoned && wave < waves) {
                    // the next wave
                    wave++;
                    spawnGuards(sl);
                    since = now;
                    for (net.minecraft.world.entity.player.Player p : sl.getEntitiesOfClass(net.minecraft.world.entity.player.Player.class,
                            new net.minecraft.world.phys.AABB(worldPosition).inflate(16))) {
                        p.displayClientMessage(net.minecraft.network.chat.Component.literal("Wave " + wave + " of " + waves + "!")
                                .withStyle(net.minecraft.ChatFormatting.RED, net.minecraft.ChatFormatting.BOLD), true);
                    }
                    setChanged();
                    return;
                }
                if (guards.isEmpty() || abandoned) {
                    if (abandoned) for (UUID id : guards) {
                        Entity e = sl.getEntity(id);
                        if (e != null) e.discard();
                    }
                    guards.clear();
                    SealBlock.setAll(level, worldPosition, 12, true, false);
                    state = abandoned ? READY : DONE;
                    since = now;
                    if (!abandoned) level.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.8f, 0.8f);
                    setChanged();
                }
            }
            default -> {
                if (now - since > RESET_TICKS && !anyoneNear(24)) {
                    state = READY;
                    setChanged();
                }
            }
        }
    }

    private void spawnGuards(ServerLevel sl) {
        List<EntityType<? extends Mob>> types = new ArrayList<>();
        if (elite) {
            // The Echo of this element's temple boss, and a pair of shades.
            EntityType<? extends Mob> boss = switch (theme()) {
                case AIR -> com.avatarawakens.korraforge.boss.BossRegistry.STORM_ABBOT.get();
                case WATER -> com.avatarawakens.korraforge.boss.BossRegistry.TIDE_MATRON.get();
                case FIRE -> com.avatarawakens.korraforge.boss.BossRegistry.CINDER_TYRANT.get();
                case EARTH -> com.avatarawakens.korraforge.boss.BossRegistry.ROOT_KING.get();
            };
            types.add(boss);
            types.add(com.avatarawakens.korraforge.spirit.SpiritMobs.HOLLOW_SHADE.get());
            types.add(com.avatarawakens.korraforge.spirit.SpiritMobs.HOLLOW_SHADE.get());
            summon(sl, types);
            return;
        }
        if (sl.dimension() == com.avatarawakens.korraforge.spirit.SpiritRealm.DIMENSION) {
            // The Spirit Realm's dungeons are guarded by its own spirits: the theme's fighters, shades and benders, in a
            // different mix each wave.
            types.addAll(com.avatarawakens.korraforge.spirit.SpiritMobs.guardTypes(theme(), Math.max(0, wave - 1),
                    sl.getDifficulty() == Difficulty.HARD, sl.random));
            summon(sl, types);
            return;
        }
        if (miniBoss) {
            EntityType<? extends Mob> boss = switch (theme()) {
                case AIR -> MobRegistry.STORM_WARDEN.get();
                case WATER -> MobRegistry.FROST_MATRON.get();
                case EARTH -> MobRegistry.ROOT_ELDER.get();
                case FIRE -> MobRegistry.SLAG_MARSHAL.get();
                default -> null;
            };
            if (boss != null) {
                types.add(boss);
                EntityType<? extends Mob> escort = switch (theme()) {
                    case AIR -> MobRegistry.GALE_DRIFTER.get();
                    case WATER -> MobRegistry.RIPTIDE_RAIDER.get();
                    case FIRE -> MobRegistry.EMBER_ZEALOT.get();
                    case EARTH -> MobRegistry.QUARRY_BRUTE.get();
                };
                for (int i = 0; i < (sl.getDifficulty() == Difficulty.HARD ? 3 : 2); i++) types.add(escort);
                summon(sl, types);
                return;
            }
        }
        int benders = sl.getDifficulty() == Difficulty.HARD ? 3 : 2;
        EntityType<? extends Mob> bender = switch (theme()) {
            case AIR -> MobRegistry.GALE_DRIFTER.get();
            case WATER -> MobRegistry.RIPTIDE_RAIDER.get();
            case FIRE -> MobRegistry.EMBER_ZEALOT.get();
            case EARTH -> MobRegistry.QUARRY_BRUTE.get();
        };
        for (int i = 0; i < benders; i++) types.add(bender);
        switch (theme()) {
            case WATER -> types.add(EntityType.STRAY);
            case FIRE -> types.add(sl.random.nextBoolean() ? EntityType.BLAZE : EntityType.MAGMA_CUBE);
            case EARTH -> { types.add(EntityType.ZOMBIE); types.add(EntityType.CAVE_SPIDER); }
            default -> types.add(bender);
        }
        summon(sl, types);
    }

    private void summon(ServerLevel sl, List<EntityType<? extends Mob>> types) {
        for (EntityType<? extends Mob> t : types) {
            Mob m = t.create(sl);
            if (m == null) continue;
            BlockPos at = spot(sl, m);
            if (at == null) continue;
            m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, sl.random.nextFloat() * 360, 0);
            m.finalizeSpawn(sl, sl.getCurrentDifficultyAt(at), MobSpawnType.SPAWNER, null, null);
            m.setPersistenceRequired();
            if (m instanceof com.avatarawakens.korraforge.boss.BossMob boss) boss.makeEcho(worldPosition.above());
            else if (m instanceof BenderMob b) b.makeGuard(worldPosition.above());
            else if (m instanceof net.minecraft.world.entity.PathfinderMob pm) pm.restrictTo(worldPosition.above(), 10);
            sl.addFreshEntity(m);
            guards.add(m.getUUID());
            sl.sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + 1, m.getZ(), 12, 0.3, 0.6, 0.3, 0.02);
        }
        level.playSound(null, worldPosition, SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 1.0f, 1.0f);
    }

    /** A free spot 2-5 blocks from the spawner, on the floor. */
    private BlockPos spot(ServerLevel sl, Mob m) {
        for (int tries = 0; tries < 24; tries++) {
            BlockPos p = worldPosition.offset(sl.random.nextInt(9) - 4, 1, sl.random.nextInt(9) - 4);
            if (p.distManhattan(worldPosition) < 2) continue;
            m.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
            if (sl.noCollision(m) && !sl.getBlockState(p.below()).isAir()) return p;
        }
        return null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("State", state);
        tag.putLong("Since", since);
        ListTag list = new ListTag();
        for (UUID id : guards) list.add(NbtUtils.createUUID(id));
        tag.put("Guards", list);
        tag.putInt("Waves", waves);
        tag.putInt("Wave", wave);
        tag.putBoolean("Elite", elite);
        tag.putBoolean("MiniBoss", miniBoss);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        state = tag.getInt("State");
        since = tag.getLong("Since");
        guards.clear();
        for (Tag t : tag.getList("Guards", Tag.TAG_INT_ARRAY)) guards.add(NbtUtils.loadUUID(t));
        waves = Math.max(1, tag.getInt("Waves"));
        wave = tag.getInt("Wave");
        elite = tag.getBoolean("Elite");
        miniBoss = tag.getBoolean("MiniBoss");
    }
}
