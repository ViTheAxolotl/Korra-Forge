package com.avatarawakens.korraforge.ability.water;

import com.avatarawakens.korraforge.core.FakeBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Shared helpers for waterbending. */
public final class WaterUtil {
    private WaterUtil() {}

    /** The water source block the player is looking at within range, or null. */
    public static BlockPos selectSource(ServerPlayer player, double range) {
        BlockHitResult hit = Util.clip(player, range, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() == HitResult.Type.MISS) return null;
        BlockPos pos = hit.getBlockPos();
        return Util.isWaterSource(player.serverLevel(), pos) ? pos.immutable() : null;
    }

    /**
     * Show bent water at pos for a short time, only where there's air. It's visual only (never placed in the
     * world), so it can't flow, spread or leave puddles behind.
     */
    public static boolean showWater(ServerLevel level, BlockPos pos, long durationMs, ServerPlayer player) {
        return show(level, pos, Blocks.WATER.defaultBlockState(), durationMs);
    }

    /** Show any bent block (water or ice) where there's air. Visual only. */
    public static boolean show(ServerLevel level, BlockPos pos, BlockState state, long durationMs) {
        if (!level.getBlockState(pos).isAir() && !FakeBlocks.isShown(level, pos)) return false;
        FakeBlocks.show(level, pos, state, durationMs);
        return true;
    }

    // ---- bottlebending (ProjectKorra's WaterReturn) ----

    /** Inventory slot of a water bottle, or -1. */
    public static int waterBottleSlot(ServerPlayer player) {
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(Items.POTION) && PotionUtils.getPotion(s) == Potions.WATER) return i;
        }
        return -1;
    }

    public static boolean hasWaterBottle(ServerPlayer player) {
        return com.avatarawakens.korraforge.pouch.Pouch.hasWater(player) || waterBottleSlot(player) >= 0 || com.avatarawakens.korraforge.artifact.Artifacts.hasGourd(player);
    }

    /** Inventory slot of an empty glass bottle, or -1. */
    public static int emptyBottleSlot(ServerPlayer player) {
        return player.getInventory().findSlotMatchingItem(new ItemStack(Items.GLASS_BOTTLE));
    }

    /** True if there's an empty bottle to refill (in the Bender's Pouch or the inventory). */
    public static boolean hasEmptyBottle(ServerPlayer player) {
        return com.avatarawakens.korraforge.pouch.Pouch.hasEmpty(player) || emptyBottleSlot(player) >= 0;
    }

    /** Pour out one water bottle (it becomes an empty bottle). Returns false if there was none. The pouch goes first (2.17.0). */
    public static boolean useWaterBottle(ServerPlayer player) {
        // 2.18.5: the Tide Gourd comes first: it never runs dry, so no bottle is spent while you carry it.
        if (com.avatarawakens.korraforge.artifact.Artifacts.hasGourd(player)) return true;
        if (com.avatarawakens.korraforge.pouch.Pouch.useWater(player)) return true;
        int slot = waterBottleSlot(player);
        if (slot < 0) return com.avatarawakens.korraforge.artifact.Artifacts.hasGourd(player);   // the Tide Gourd never runs dry
        Inventory inv = player.getInventory();
        ItemStack s = inv.getItem(slot);
        if (s.getCount() <= 1) {
            inv.setItem(slot, new ItemStack(Items.GLASS_BOTTLE));
        } else {
            s.shrink(1);
            ItemStack empty = new ItemStack(Items.GLASS_BOTTLE);
            if (!inv.add(empty)) player.drop(empty, false);
        }
        return true;
    }

    /** Turn one empty glass bottle back into a water bottle. */
    public static void fillBottle(ServerPlayer player) {
        if (com.avatarawakens.korraforge.pouch.Pouch.fillOne(player)) return;
        int slot = emptyBottleSlot(player);
        if (slot < 0) return;
        Inventory inv = player.getInventory();
        ItemStack s = inv.getItem(slot);
        ItemStack water = PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER);
        if (s.getCount() <= 1) {
            inv.setItem(slot, water);
        } else {
            s.shrink(1);
            if (!inv.add(water)) player.drop(water, false);
        }
    }

    /** The air block just in front of the player's eyes, where bottled water appears; null if it's blocked. */
    public static BlockPos bottleSpot(ServerPlayer player) {
        BlockPos p = BlockPos.containing(player.getEyePosition().add(player.getLookAngle()));
        return player.serverLevel().getBlockState(p).isAir() ? p.immutable() : null;
    }

    /**
     * Water a bender can draw on without selecting a source: a water bottle, rain falling on you, or any water
     * within the given radius (WaterLash, Undertow, FrostDagger).
     */
    public static boolean hasWaterAccess(ServerPlayer player, int radius) {
        radius += com.avatarawakens.korraforge.rpg.Skills.waterReach(player);
        if (hasWaterBottle(player)) return true;
        ServerLevel level = player.serverLevel();
        if (level.isRainingAt(player.blockPosition().above())) return true;
        if (player.isInWater()) return true;
        BlockPos c = player.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-radius, -radius, -radius), c.offset(radius, radius, radius))) {
            if (level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) return true;
        }
        return false;
    }
}
