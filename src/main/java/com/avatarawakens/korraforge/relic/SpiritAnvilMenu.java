package com.avatarawakens.korraforge.relic;

import com.avatarawakens.korraforge.dungeon.DungeonBlocks;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Spirit Anvil (needs 30 levels, takes 3): fuse two relic necklaces (same element, same tier) into one with both aspects, or
 * (2.16.0) two special relics of the same type (ring + ring, belt + belt...; any element) into one with all their powers.
 */
public class SpiritAnvilMenu extends ItemCombinerMenu {
    /** Like an enchanting table (2.18.2): you need 30 levels, but it only takes 3. */
    public static final int COST = 30, TAKES = 3;

    public SpiritAnvilMenu(int id, Inventory inv) {
        this(id, inv, ContainerLevelAccess.NULL);
    }

    public SpiritAnvilMenu(int id, Inventory inv, ContainerLevelAccess access) {
        super(RelicItems.SPIRIT_ANVIL_MENU.get(), id, inv, access);
    }

    @Override
    protected ItemCombinerMenuSlotDefinition createInputSlotDefinitions() {
        return ItemCombinerMenuSlotDefinition.create()
                .withSlot(0, 27, 31, SpiritAnvilMenu::fusable)
                .withSlot(1, 76, 31, SpiritAnvilMenu::fusable)
                .withResultSlot(2, 134, 31)
                .build();
    }

    private static boolean fusable(ItemStack s) {
        return s.getItem() instanceof NecklaceItem || s.getItem() instanceof SpecialRelicItem;
    }

    @Override
    protected boolean isValidBlock(BlockState state) {
        return state.is(DungeonBlocks.SPIRIT_ANVIL.get());
    }

    @Override
    protected boolean mayPickup(Player player, boolean hasStack) {
        return hasStack && (player.getAbilities().instabuild || player.experienceLevel >= COST);
    }

    @Override
    protected void onTake(Player player, ItemStack stack) {
        if (!player.getAbilities().instabuild) player.giveExperienceLevels(-TAKES);
        inputSlots.setItem(0, ItemStack.EMPTY);
        inputSlots.setItem(1, ItemStack.EMPTY);
        access.execute((level, pos) -> level.levelEvent(1030, pos, 0));
    }

    @Override
    public void createResult() {
        ItemStack a = inputSlots.getItem(0), b = inputSlots.getItem(1);
        resultSlots.setItem(0, a.getItem() instanceof SpecialRelicItem ? SpecialRelicItem.fuse(a, b) : NecklaceItem.fuse(a, b));
        broadcastChanges();
    }

    /** What's wrong with the two necklaces in the slots (for the screen), or null. */
    public String problem() {
        ItemStack a = getSlot(0).getItem(), b = getSlot(1).getItem();
        if (a.isEmpty() || b.isEmpty()) return null;
        if ((a.getItem() instanceof SpecialRelicItem) != (b.getItem() instanceof SpecialRelicItem)) return "Necklace + necklace only";
        return a.getItem() instanceof SpecialRelicItem ? SpecialRelicItem.fuseProblem(a, b) : NecklaceItem.fuseProblem(a, b);
    }
}
