package com.avatarawakens.korraforge.relic;

import com.google.gson.JsonObject;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;

/** A normal shaped recipe whose result keeps the aspects of the relic necklace in the grid (Tier I to II, II to III). */
public class RelicUpgradeRecipe extends ShapedRecipe {
    public RelicUpgradeRecipe(ShapedRecipe base) {
        super(base.getId(), base.getGroup(), base.category(), base.getWidth(), base.getHeight(), copy(base.getIngredients()),
                base.getResultItem(RegistryAccess.EMPTY));
    }

    private static NonNullList<Ingredient> copy(NonNullList<Ingredient> in) {
        NonNullList<Ingredient> out = NonNullList.withSize(in.size(), Ingredient.EMPTY);
        for (int i = 0; i < in.size(); i++) out.set(i, in.get(i));
        return out;
    }

    @Override
    public ItemStack assemble(CraftingContainer grid, RegistryAccess access) {
        ItemStack out = super.assemble(grid, access);
        for (int i = 0; i < grid.getContainerSize(); i++) {
            ItemStack s = grid.getItem(i);
            if (s.getItem() instanceof NecklaceItem && s.hasTag()) {
                out.setTag(s.getTag().copy());
                break;
            }
        }
        return out;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return RelicItems.RELIC_UPGRADE.get();
    }

    public static class Serializer implements RecipeSerializer<RelicUpgradeRecipe> {
        @Override
        public RelicUpgradeRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new RelicUpgradeRecipe(RecipeSerializer.SHAPED_RECIPE.fromJson(id, json));
        }

        @Override
        public RelicUpgradeRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new RelicUpgradeRecipe(RecipeSerializer.SHAPED_RECIPE.fromNetwork(id, buf));
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, RelicUpgradeRecipe recipe) {
            RecipeSerializer.SHAPED_RECIPE.toNetwork(buf, recipe);
        }
    }
}
