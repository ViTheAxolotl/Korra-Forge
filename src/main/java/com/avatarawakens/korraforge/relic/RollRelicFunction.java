package com.avatarawakens.korraforge.relic;

import com.avatarawakens.korraforge.core.Element;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.Locale;

/**
 * Loot function "korraforge:roll_relic": picks a scroll's move (favouring "element") or a necklace's aspect when a
 * chest's loot is made, so each player's Lootr chest has its own.
 */
public class RollRelicFunction extends LootItemConditionalFunction {
    private final Element favoured;

    protected RollRelicFunction(LootItemCondition[] conditions, Element favoured) {
        super(conditions);
        this.favoured = favoured;
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext ctx) {
        if (stack.getItem() instanceof ScrollItem) ScrollItem.roll(stack, ctx.getRandom(), favoured);
        else if (stack.getItem() instanceof NecklaceItem) NecklaceItem.roll(stack, ctx.getRandom());
        return stack;
    }

    @Override
    public LootItemFunctionType getType() {
        return RelicItems.ROLL_RELIC.get();
    }

    public static class Serializer extends LootItemConditionalFunction.Serializer<RollRelicFunction> {
        @Override
        public void serialize(JsonObject json, RollRelicFunction f, JsonSerializationContext ctx) {
            super.serialize(json, f, ctx);
            if (f.favoured != null) json.addProperty("element", f.favoured.name().toLowerCase(Locale.ROOT));
        }

        @Override
        public RollRelicFunction deserialize(JsonObject json, JsonDeserializationContext ctx, LootItemCondition[] conditions) {
            Element e = json.has("element") ? Element.fromName(GsonHelper.getAsString(json, "element")) : null;
            return new RollRelicFunction(conditions, e);
        }
    }
}
