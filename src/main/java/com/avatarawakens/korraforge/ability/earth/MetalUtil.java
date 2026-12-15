package com.avatarawakens.korraforge.ability.earth;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Shared helpers for metalbending moves that need metal from your inventory. */
final class MetalUtil {
    private MetalUtil() {}

    static boolean has(ServerPlayer player, Item item) {
        if (player.isCreative()) return true;
        if (com.avatarawakens.korraforge.pouch.Pouch.has(player, item)) return true;   // 2.17.0
        for (ItemStack s : player.getInventory().items) if (s.is(item)) return true;
        return player.getOffhandItem().is(item);
    }

    /** Use up one of the item (not in creative). False if the player has none. */
    static boolean take(ServerPlayer player, Item item) {
        if (player.isCreative()) return true;
        if (com.avatarawakens.korraforge.pouch.Pouch.take(player, item)) return true;   // 2.17.0: the pouch goes first
        for (ItemStack s : player.getInventory().items) {
            if (s.is(item)) {
                s.shrink(1);
                return true;
            }
        }
        if (player.getOffhandItem().is(item)) {
            player.getOffhandItem().shrink(1);
            return true;
        }
        return false;
    }
}
