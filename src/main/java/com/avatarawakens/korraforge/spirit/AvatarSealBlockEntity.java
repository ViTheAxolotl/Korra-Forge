package com.avatarawakens.korraforge.spirit;

import com.avatarawakens.korraforge.boss.AvatarSpirit;
import com.avatarawakens.korraforge.boss.BossRegistry;
import com.avatarawakens.korraforge.dungeon.DungeonBlockEntity;
import com.avatarawakens.korraforge.dungeon.DungeonBlocks;
import com.avatarawakens.korraforge.dungeon.Theme;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.UUID;

/**
 * The Avatar Seal's memory: whether its Avatar has had the first visit, which one is out now, and the hall's chest
 * (hidden when the dungeon first loads, and given back the first time the Avatar falls).
 */
public class AvatarSealBlockEntity extends DungeonBlockEntity {
    private boolean awoken, scanned, rewarded;
    private UUID boss;
    private BlockPos chestPos;
    private CompoundTag chestState, chestData;

    public AvatarSealBlockEntity(BlockPos pos, BlockState st) {
        super(DungeonBlocks.AVATAR_SEAL_BE.get(), pos, st);
    }

    @Override
    public void serverTick() {
        if (!scanned) {
            scanned = true;
            if (!awoken) hideChest();
            setChanged();
        }
        // The first visit: the Avatar appears when a player walks into the hall.
        if (awoken || level.getGameTime() % 20 != 0) return;
        if (level.getDifficulty() != Difficulty.PEACEFUL && playerNear(14)) {
            awoken = true;
            summon();
            setChanged();
        }
    }

    private void hideChest() {
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-8, -3, -8), worldPosition.offset(8, 3, 8))) {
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

    /** The Avatar fell: the first time, the hall's chest appears. */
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
        sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, chestPos.getX() + 0.5, chestPos.getY() + 0.8, chestPos.getZ() + 0.5, 60, 0.4, 0.5, 0.4, 0.3);
        sl.playSound(null, chestPos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 1.0f, 0.8f);
        for (Player p : sl.getEntitiesOfClass(Player.class, new AABB(chestPos).inflate(48))) {
            p.displayClientMessage(Component.literal("The Avatar's treasure appears!").withStyle(ChatFormatting.GOLD), true);
        }
    }

    public boolean bossAlive() {
        if (boss == null) return false;
        Entity e = serverLevel().getEntity(boss);
        return e != null && e.isAlive();
    }

    /** Call the Avatar spirit to the seal. */
    public void summon() {
        ServerLevel sl = serverLevel();
        Theme t = getBlockState().getValue(Theme.PROPERTY);
        AvatarSpirit b = BossRegistry.avatarFor(t).create(sl);
        if (b == null) return;
        b.moveTo(worldPosition.getX() + 0.5, worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5, 0, 0);
        b.finalizeSpawn(sl, sl.getCurrentDifficultyAt(worldPosition), MobSpawnType.EVENT, null, null);
        b.setHome(worldPosition.above());
        b.setSeal(worldPosition);
        sl.addFreshEntity(b);
        boss = b.getUUID();
        awoken = true;
        sl.sendParticles(ParticleTypes.END_ROD, b.getX(), b.getY() + 1.5, b.getZ(), 120, 0.6, 1.4, 0.6, 0.08);
        level.playSound(null, worldPosition, SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 0.7f, 1.2f);
        AvatarSpirit.Who who = b.who();
        for (Player p : sl.getEntitiesOfClass(Player.class, new AABB(worldPosition).inflate(48))) {
            p.displayClientMessage(Component.literal(who.title + " answers.").withStyle(who.birth.color, ChatFormatting.BOLD), true);
        }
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
