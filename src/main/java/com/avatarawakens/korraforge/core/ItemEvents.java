package com.avatarawakens.korraforge.core;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;

/**
 * Keeps the bending item with its owner: it can't be dropped, left in a chest, lost on death or duplicated.
 */
public class ItemEvents {
    /** Pressing Q (or dragging it out of the inventory) puts it straight back. */
    @SubscribeEvent
    public void onToss(ItemTossEvent event) {
        ItemStack stack = event.getEntity().getItem();
        if (!(stack.getItem() instanceof BendingItem)) return;
        event.setCanceled(true);
        if (event.getPlayer() instanceof ServerPlayer player) {
            // With their own artifact (inventory or worn), they can throw the focus away: it's gone, not dropped.
            if (BendingItem.hasOwnArtifact(player, BendingData.get(player))) {
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "You set your focus aside. It returns if you part with your artifact.").withStyle(net.minecraft.ChatFormatting.GRAY), true);
                player.containerMenu.broadcastChanges();
                return;
            }
            player.getInventory().add(stack.copy());
            player.containerMenu.broadcastChanges();
        }
    }

    /** Not dropped on death: you get it back when you respawn. */
    @SubscribeEvent
    public void onDrops(LivingDropsEvent event) {
        event.getDrops().removeIf(e -> e.getItem().getItem() instanceof BendingItem);
    }

    /** It never exists as an item on the ground, whatever the route (broken chests, hoppers, explosions). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof ItemEntity item && item.getItem().getItem() instanceof BendingItem) {
            event.setCanceled(true);
        }
    }

    /** Put in a chest, furnace or any other container: it comes back to you when you close it. */
    @SubscribeEvent
    public void onContainerClose(PlayerContainerEvent.Close event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        boolean taken = false;
        for (Slot slot : event.getContainer().slots) {
            if (slot.container == player.getInventory()) continue;
            if (slot.getItem().getItem() instanceof BendingItem) {
                slot.set(ItemStack.EMPTY);
                taken = true;
            }
        }
        if (taken) BendingItem.ensure(player, BendingData.get(player), true);
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            BendingPlayer bp = BendingData.get(player);
            if (bp.hasAnyElement()) BendingItem.ensure(player, bp, true);
        }
    }

    /** Every 2 s: remove extra copies, and the item of an element you no longer have. */
    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER) return;
        if (!(event.player instanceof ServerPlayer player) || player.tickCount % 40 != 0) return;
        BendingPlayer bp = BendingData.get(player);
        BendingItem.ensure(player, bp, false);
        // Got rid of the focus and then lost the artifact: the focus comes back (once there's room for it).
        if (player.tickCount % 200 == 0 && bp.hasAnyElement() && player.isAlive() && player.getInventory().getFreeSlot() >= 0
                && !player.getInventory().hasAnyMatching(s -> s.getItem() instanceof BendingItem)) {
            BendingItem.ensure(player, bp, true);
        }
    }
}
