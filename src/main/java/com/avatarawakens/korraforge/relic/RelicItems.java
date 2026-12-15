package com.avatarawakens.korraforge.relic;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.core.BendingItem;
import com.avatarawakens.korraforge.core.Element;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Dungeon loot items (1.3.0): Bending Scrolls, relic necklaces, special relics, plus the Spirit Anvil's menu. */
public final class RelicItems {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, KorraForge.MODID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, KorraForge.MODID);
    public static final DeferredRegister<LootItemFunctionType> LOOT_FUNCTIONS = DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, KorraForge.MODID);

    public static final RegistryObject<Item> NOVICE_SCROLL = BendingItem.ITEMS.register("novice_scroll", () -> new ScrollItem(ScrollItem.NOVICE));
    public static final RegistryObject<Item> MASTER_SCROLL = BendingItem.ITEMS.register("master_scroll", () -> new ScrollItem(ScrollItem.MASTER));
    public static final RegistryObject<Item> GRANDMASTER_SCROLL = BendingItem.ITEMS.register("grandmaster_scroll", () -> new ScrollItem(ScrollItem.GRANDMASTER));

    /** Necklaces by element, Tier I-III (index 0-2). */
    public static final Map<Element, List<RegistryObject<Item>>> NECKLACES = new EnumMap<>(Element.class);
    public static final Map<SpecialRelic, RegistryObject<Item>> SPECIALS = new EnumMap<>(SpecialRelic.class);

    static {
        for (Element e : new Element[]{Element.WATER, Element.FIRE, Element.EARTH, Element.AIR}) {
            List<RegistryObject<Item>> tiers = new ArrayList<>();
            for (int t = 1; t <= 3; t++) {
                final int tier = t;
                tiers.add(BendingItem.ITEMS.register(NecklaceItem.id(e, t), () -> new NecklaceItem(e, tier)));
            }
            NECKLACES.put(e, tiers);
        }
        for (SpecialRelic r : SpecialRelic.values()) SPECIALS.put(r, BendingItem.ITEMS.register(r.id, () -> new SpecialRelicItem(r)));
    }

    public static final RegistryObject<MenuType<SpiritAnvilMenu>> SPIRIT_ANVIL_MENU = MENUS.register("spirit_anvil",
            () -> new MenuType<>(SpiritAnvilMenu::new, FeatureFlags.VANILLA_SET));
    /** 2.17.0: the Bender's Pouch. */
    public static final RegistryObject<Item> BENDERS_POUCH = BendingItem.ITEMS.register("benders_pouch",
            () -> new com.avatarawakens.korraforge.pouch.BendersPouch(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<MenuType<com.avatarawakens.korraforge.pouch.PouchMenu>> POUCH_MENU = MENUS.register("benders_pouch",
            () -> net.minecraftforge.common.extensions.IForgeMenuType.create(com.avatarawakens.korraforge.pouch.PouchMenu::new));
    /** 2.18.0: a Korra Forge item + a Soul Thread in a crafting grid. */
    public static final RegistryObject<RecipeSerializer<com.avatarawakens.korraforge.artifact.SoulbindRecipe>> SOULBIND = SERIALIZERS.register("soulbind",
            () -> new net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer<>(com.avatarawakens.korraforge.artifact.SoulbindRecipe::new));
    public static final RegistryObject<RecipeSerializer<RelicUpgradeRecipe>> RELIC_UPGRADE = SERIALIZERS.register("relic_upgrade",
            RelicUpgradeRecipe.Serializer::new);
    public static final RegistryObject<LootItemFunctionType> ROLL_RELIC = LOOT_FUNCTIONS.register("roll_relic",
            () -> new LootItemFunctionType(new RollRelicFunction.Serializer()));

    private RelicItems() {}

    public static void init(IEventBus modBus) {
        MENUS.register(modBus);
        SERIALIZERS.register(modBus);
        LOOT_FUNCTIONS.register(modBus);
        MinecraftForge.EVENT_BUS.register(Relics.class);
    }

    /** Every item here, for the creative tab. */
    public static List<Item> all() {
        List<Item> out = new ArrayList<>();
        out.add(NOVICE_SCROLL.get());
        out.add(MASTER_SCROLL.get());
        out.add(GRANDMASTER_SCROLL.get());
        out.add(BENDERS_POUCH.get());
        for (List<RegistryObject<Item>> tiers : NECKLACES.values()) for (RegistryObject<Item> r : tiers) out.add(r.get());
        for (RegistryObject<Item> r : SPECIALS.values()) out.add(r.get());
        return out;
    }
}
