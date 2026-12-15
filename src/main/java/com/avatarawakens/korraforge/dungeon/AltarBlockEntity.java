package com.avatarawakens.korraforge.dungeon;

import com.avatarawakens.korraforge.boss.BossMob;
import com.avatarawakens.korraforge.boss.BossRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

/**
 * The Summoning Altar's memory: whether its boss has had its first visit, which boss is out now, and the boss
 * chest. The chest is hidden away when the temple first loads and only appears once the boss is beaten the first time.
 */
public class AltarBlockEntity extends DungeonBlockEntity {
    private boolean awoken, scanned, rewarded;
    private UUID boss;
    private BlockPos chestPos;
    private CompoundTag chestState, chestData;

    public AltarBlockEntity(BlockPos pos, BlockState st) {
        super(DungeonBlocks.ALTAR_BE.get(), pos, st);
    }

    @Override
    public void serverTick() {
        if (!scanned) {
            scanned = true;
            if (!awoken) hideChest();
            setChanged();
        }
        // The first visit: the boss is waiting when a player walks into the room.
        if (awoken || level.getGameTime() % 20 != 0) return;
        if (level.getDifficulty() != Difficulty.PEACEFUL && playerNear(12)) {
            awoken = true;
            summon();
            setChanged();
        }
    }

    /** Take the boss room's chest away (remembering it exactly, loot table and all) until the boss is beaten. */
    private void hideChest() {
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-8, -3, -8), worldPosition.offset(8, 2, 8))) {
            BlockEntity be = level.getBlockEntity(p);
            if (!(be instanceof RandomizableContainerBlockEntity rc)) continue;
            chestPos = p.immutable();
            chestState = NbtUtils.writeBlockState(level.getBlockState(p));
            chestData = rc.saveWithoutMetadata();
            rc.setLootTable(null, 0L);     // so nothing rolls or spills when it's removed
            level.removeBlockEntity(chestPos);
            level.setBlock(chestPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            return;
        }
    }

    /** The boss fell: the first time, its chest appears. */
    public void reward() {
        if (rewarded) return;
        rewarded = true;
        setChanged();
        if (chestPos == null || chestState == null) return;
        ServerLevel sl = serverLevel();
        BlockState st = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), chestState);
        sl.setBlock(chestPos, st, Block.UPDATE_ALL);
        BlockEntity be = sl.getBlockEntity(chestPos);
        if (be != null && chestData != null) {
            be.load(chestData);
            be.setChanged();
        }
        sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, chestPos.getX() + 0.5, chestPos.getY() + 0.8, chestPos.getZ() + 0.5, 40, 0.4, 0.5, 0.4, 0.3);
        sl.playSound(null, chestPos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 1.0f, 0.8f);
        for (Player p : sl.getEntitiesOfClass(Player.class, new net.minecraft.world.phys.AABB(chestPos).inflate(40))) {
            p.displayClientMessage(Component.literal("The guardian's treasure appears!").withStyle(ChatFormatting.GOLD), true);
        }
    }

    public boolean bossAlive() {
        if (boss == null) return false;
        Entity e = serverLevel().getEntity(boss);
        return e != null && e.isAlive();
    }

    /** Call the boss up next to the altar. */
    public void summon() {
        ServerLevel sl = serverLevel();
        Theme t = getBlockState().getValue(Theme.PROPERTY);
        BossMob b = BossRegistry.forTheme(t).create(sl);
        if (b == null) return;
        BlockPos at = worldPosition.north(3);
        b.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180, 0);
        if (!sl.noCollision(b)) b.moveTo(worldPosition.getX() + 0.5, worldPosition.getY() + 1.2, worldPosition.getZ() + 0.5, 180, 0);
        b.finalizeSpawn(sl, sl.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null, null);
        b.setHome(b.blockPosition());
        b.setAltar(worldPosition);
        sl.addFreshEntity(b);
        boss = b.getUUID();
        awoken = true;
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, b.getX(), b.getY() + 1.5, b.getZ(), 60, 0.6, 1.2, 0.6, 0.05);
        level.playSound(null, worldPosition, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.8f, 1.2f);
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean("Awoken", awoken);
        if (boss != null) tag.putUUID("Boss", boss);
        tag.putBoolean("Scanned", scanned);
        tag.putBoolean("Rewarded", rewarded);
        if (chestPos != null) tag.putLong("ChestPos", chestPos.asLong());
        if (chestState != null) tag.put("ChestState", chestState);
        if (chestData != null) tag.put("ChestData", chestData);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        awoken = tag.getBoolean("Awoken");
        boss = tag.hasUUID("Boss") ? tag.getUUID("Boss") : null;
        scanned = tag.getBoolean("Scanned");
        rewarded = tag.getBoolean("Rewarded");
        chestPos = tag.contains("ChestPos") ? BlockPos.of(tag.getLong("ChestPos")) : null;
        chestState = tag.contains("ChestState") ? tag.getCompound("ChestState") : null;
        chestData = tag.contains("ChestData") ? tag.getCompound("ChestData") : null;
    }
}
