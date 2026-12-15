package com.avatarawakens.korraforge.pouch;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;

/**
 * The Bender's Pouch's contents (2.17.0): 18 slots kept on the pouch item, holding only bending materials. Water and
 * empty bottles stack to 16 in it. Bending takes from the pouch before the rest of the inventory.
 */
public final class Pouch {
    private Pouch() {}

    public static final int SIZE = 18, BOTTLE_STACK = 16;

    public static boolean isWater(ItemStack s) {
        return s.is(Items.POTION) && PotionUtils.getPotion(s) == Potions.WATER;
    }

    /** What may go in a pouch. */
    public static boolean allowed(ItemStack s) {
        return isWater(s) || s.is(Items.GLASS_BOTTLE) || s.is(Items.IRON_INGOT) || s.is(Items.IRON_NUGGET);
    }

    public static int maxStack(ItemStack s) {
        return isWater(s) || s.is(Items.GLASS_BOTTLE) ? BOTTLE_STACK : s.getMaxStackSize();
    }

    public static ItemStack water(int count) {
        ItemStack w = PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER);
        w.setCount(count);
        return w;
    }

    // ---- reading and writing the pouch item ----

    public static NonNullList<ItemStack> load(ItemStack pouch) {
        NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        if (pouch.hasTag()) ContainerHelper.loadAllItems(pouch.getTag(), items);
        return items;
    }

    public static void save(ItemStack pouch, NonNullList<ItemStack> items) {
        CompoundTag tag = pouch.getOrCreateTag();
        tag.remove("Items");
        ContainerHelper.saveAllItems(tag, items, false);
    }

    /** The first pouch the player carries (offhand, then inventory), or EMPTY. */
    public static ItemStack find(Player player) {
        if (player.getOffhandItem().getItem() instanceof BendersPouch) return player.getOffhandItem();
        Inventory inv = player.getInventory();
        for (ItemStack s : inv.items) if (s.getItem() instanceof BendersPouch) return s;
        return ItemStack.EMPTY;
    }

    /** Puts as much of the stack as fits into the slots (same items first, then empty slots). Returns what's left. */
    public static ItemStack insert(NonNullList<ItemStack> items, ItemStack stack) {
        if (stack.isEmpty() || !allowed(stack)) return stack;
        ItemStack left = stack.copy();
        int max = maxStack(left);
        for (int i = 0; i < items.size() && !left.isEmpty(); i++) {
            ItemStack s = items.get(i);
            if (!s.isEmpty() && ItemStack.isSameItemSameTags(s, left) && s.getCount() < max) {
                int move = Math.min(max - s.getCount(), left.getCount());
                s.grow(move);
                left.shrink(move);
            }
        }
        for (int i = 0; i < items.size() && !left.isEmpty(); i++) {
            if (items.get(i).isEmpty()) {
                int move = Math.min(max, left.getCount());
                items.set(i, left.split(move));
            }
        }
        return left;
    }

    // ---- what bending uses ----

    private static int slotOf(NonNullList<ItemStack> items, java.util.function.Predicate<ItemStack> test) {
        for (int i = 0; i < items.size(); i++) if (!items.get(i).isEmpty() && test.test(items.get(i))) return i;
        return -1;
    }

    public static boolean has(Player player, java.util.function.Predicate<ItemStack> test) {
        ItemStack pouch = find(player);
        return !pouch.isEmpty() && slotOf(load(pouch), test) >= 0;
    }

    public static boolean has(Player player, Item item) {
        return has(player, s -> s.is(item));
    }

    /** Uses up one of the item from the pouch. False if the pouch has none. */
    public static boolean take(Player player, Item item) {
        ItemStack pouch = find(player);
        if (pouch.isEmpty()) return false;
        NonNullList<ItemStack> items = load(pouch);
        int slot = slotOf(items, s -> s.is(item));
        if (slot < 0) return false;
        items.get(slot).shrink(1);
        save(pouch, items);
        return true;
    }

    public static boolean hasWater(Player player) {
        return has(player, Pouch::isWater);
    }

    public static boolean hasEmpty(Player player) {
        return has(player, Items.GLASS_BOTTLE);
    }

    /** Pours out one water bottle from the pouch; the empty bottle goes back in (or into the inventory if full). */
    public static boolean useWater(ServerPlayer player) {
        ItemStack pouch = find(player);
        if (pouch.isEmpty()) return false;
        NonNullList<ItemStack> items = load(pouch);
        int slot = slotOf(items, Pouch::isWater);
        if (slot < 0) return false;
        items.get(slot).shrink(1);
        ItemStack left = insert(items, new ItemStack(Items.GLASS_BOTTLE));
        save(pouch, items);
        if (!left.isEmpty() && !player.getInventory().add(left)) player.drop(left, false);
        return true;
    }

    /** Fills one empty bottle in the pouch with water. False if the pouch has no empty bottle. */
    public static boolean fillOne(ServerPlayer player) {
        ItemStack pouch = find(player);
        if (pouch.isEmpty()) return false;
        NonNullList<ItemStack> items = load(pouch);
        int slot = slotOf(items, s -> s.is(Items.GLASS_BOTTLE));
        if (slot < 0) return false;
        items.get(slot).shrink(1);
        ItemStack left = insert(items, water(1));
        save(pouch, items);
        if (!left.isEmpty() && !player.getInventory().add(left)) player.drop(left, false);
        return true;
    }

    /** Turns every empty bottle in the pouch into a water bottle (clicking water with it). Returns how many. */
    public static int fillAll(ItemStack pouch) {
        NonNullList<ItemStack> items = load(pouch);
        int filled = 0;
        for (int i = 0; i < items.size(); i++) {
            ItemStack s = items.get(i);
            if (s.is(Items.GLASS_BOTTLE)) {
                filled += s.getCount();
                items.set(i, water(s.getCount()));
            }
        }
        if (filled > 0) save(pouch, items);
        return filled;
    }
}
