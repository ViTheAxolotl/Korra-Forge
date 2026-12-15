package com.avatarawakens.korraforge.artifact;

import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Soulbinding in a crafting grid (2.18.0): any one of Korra Forge's one-per-slot items plus a Soul Thread, anywhere in
 * the grid. The result is the same item, soulbound to whoever crafts it (filled in by Artifacts.crafted).
 */
public class SoulbindRecipe extends CustomRecipe {
    public SoulbindRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    private static ItemStack[] find(CraftingContainer grid) {
        ItemStack item = ItemStack.EMPTY, thread = ItemStack.EMPTY;
        for (int i = 0; i < grid.getContainerSize(); i++) {
            ItemStack s = grid.getItem(i);
            if (s.isEmpty()) continue;
            if (s.getItem() instanceof SoulThread) {
                if (!thread.isEmpty()) return null;
                thread = s;
            } else if (Artifacts.bindable(s) && !Artifacts.isBound(s)) {
                if (!item.isEmpty()) return null;
                item = s;
            } else {
                return null;
            }
        }
        return item.isEmpty() || thread.isEmpty() ? null : new ItemStack[]{item, thread};
    }

    @Override
    public boolean matches(CraftingContainer grid, Level level) {
        return find(grid) != null;
    }

    @Override
    public ItemStack assemble(CraftingContainer grid, RegistryAccess access) {
        ItemStack[] f = find(grid);
        if (f == null) return ItemStack.EMPTY;
        ItemStack out = f[0].copy();
        out.setCount(1);
        net.minecraft.world.entity.player.Player crafter = net.minecraftforge.common.ForgeHooks.getCraftingPlayer();
        if (crafter != null) Artifacts.bind(out, crafter);
        else Artifacts.bindPending(out);
        return out;
    }

    @Override
    public boolean canCraftInDimensions(int w, int h) {
        return w * h >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return com.avatarawakens.korraforge.relic.RelicItems.SOULBIND.get();
    }
}
