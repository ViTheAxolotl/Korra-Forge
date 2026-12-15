package com.avatarawakens.korraforge.core;

import com.avatarawakens.korraforge.KorraForge;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The bending item: one per element, each with its own icon. Holding it, left click and sneak use the move selected
 * on your move wheel. Without it in your main hand you don't bend, so the rest of your hotbar is free for tools.
 * You can't drop it, store it, or lose it (see ItemEvents); opening the wheel gives you one if you don't have it.
 */
public class BendingItem extends Item {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, KorraForge.MODID);
    private static final Map<Element, RegistryObject<Item>> BY_ELEMENT = new EnumMap<>(Element.class);

    static {
        BY_ELEMENT.put(Element.AIR, ITEMS.register("air_bending", () -> new BendingItem(Element.AIR)));
        BY_ELEMENT.put(Element.WATER, ITEMS.register("water_bending", () -> new BendingItem(Element.WATER)));
        BY_ELEMENT.put(Element.EARTH, ITEMS.register("earth_bending", () -> new BendingItem(Element.EARTH)));
        BY_ELEMENT.put(Element.FIRE, ITEMS.register("fire_bending", () -> new BendingItem(Element.FIRE)));
        BY_ELEMENT.put(Element.CHI, ITEMS.register("chi_blocking", () -> new BendingItem(Element.CHI)));
    }

    /** Icons of the move wheel for the bending menu's "add to wheel" button, one per state. Not for players to hold. */
    public static final RegistryObject<Item> WHEEL_ADD = ITEMS.register("wheel_add", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> WHEEL_REMOVE = ITEMS.register("wheel_remove", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> WHEEL_FULL = ITEMS.register("wheel_full", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> MENU_WHEEL = ITEMS.register("menu_wheel", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> MENU_BACK = ITEMS.register("menu_back", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> WHEEL_LOCKED = ITEMS.register("wheel_locked", () -> new Item(new Item.Properties()));

    public final Element element;

    public BendingItem(Element element) {
        super(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.UNCOMMON));
        this.element = element;
    }

    public static Item forElement(Element e) {
        return BY_ELEMENT.get(e).get();
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Hold to bend: left click and sneak").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("use the move picked on your wheel.").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("F: move wheel  Shift+F: menu").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.literal("Ctrl+F: bending on/off").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.literal("Quick Swap key (Ctrl) + scroll: change move").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** True if the player is holding a bending item in their main hand. */
    public static boolean isHeld(ServerPlayer player) {
        return player.getMainHandItem().getItem() instanceof BendingItem
                || com.avatarawakens.korraforge.artifact.Artifacts.held(player) != null;
    }

    /** The element whose item this player should carry, or null if they have no bending. */
    static Element primary(BendingPlayer bp) {
        return bp.isRemoved() ? null : bp.primary();
    }

    /**
     * True if the player has their own element's finished artifact with them (anywhere in their inventory, or worn in
     * the Artifact slot, offhand or chest). The artifact bends like the focus, so with it they may get rid of the
     * focus; it comes back by itself if they ever lose the artifact.
     */
    public static boolean hasOwnArtifact(ServerPlayer player, BendingPlayer bp) {
        Element want = primary(bp);
        if (want == null) return false;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).getItem() instanceof com.avatarawakens.korraforge.artifact.ArtifactItem a && a.element() == want) return true;
        }
        return com.avatarawakens.korraforge.artifact.Artifacts.worn(player).getItem()
                instanceof com.avatarawakens.korraforge.artifact.ArtifactItem a && a.element() == want;
    }

    /** True if their own artifact is in a Curios slot (the Artifact slot). Nowhere else counts: not offhand, chest or inventory. */
    public static boolean artifactInCurios(ServerPlayer player, BendingPlayer bp) {
        Element want = primary(bp);
        if (want == null) return false;
        for (ItemStack st : com.avatarawakens.korraforge.relic.Relics.inCurios(player)) {
            if (st.getItem() instanceof com.avatarawakens.korraforge.artifact.ArtifactItem a && a.element() == want) return true;
        }
        return false;
    }

    /**
     * Make sure the player carries exactly one bending item, for their element: extra copies and the wrong element's
     * item are removed, and if give is true and they have none, they get one (in the selected slot if it's empty).
     * A player with their own artifact isn't given one (they may have put it away).
     */
    public static void ensure(ServerPlayer player, BendingPlayer bp, boolean give) {
        ensure(player, bp, give, false);
    }

    /** As above; with evenWithArtifact, a player who put their focus away gets it back although they have their artifact (F). */
    public static void ensure(ServerPlayer player, BendingPlayer bp, boolean give, boolean evenWithArtifact) {
        Element want = primary(bp);
        Inventory inv = player.getInventory();
        boolean have = false;
        boolean changed = false;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (!(st.getItem() instanceof BendingItem bi)) continue;
            if (want == null || bi.element != want || have) {
                inv.setItem(i, ItemStack.EMPTY);
                changed = true;
            } else {
                have = true;
            }
        }
        if (give && want != null && !have && (evenWithArtifact || !hasOwnArtifact(player, bp))) {
            ItemStack item = new ItemStack(forElement(want));
            if (inv.getSelected().isEmpty()) {
                inv.setItem(inv.selected, item);
                changed = true;
            } else if (inv.add(item)) {
                changed = true;
            } else {
                player.displayClientMessage(Component.literal("Make room in your inventory for your bending item.").withStyle(ChatFormatting.RED), true);
            }
            if (changed) player.displayClientMessage(Component.literal("You have your " + want.displayName.toLowerCase()
                    + (want == Element.CHI ? "blocking" : "bending") + " item. Hold it to bend.").withStyle(want.color), true);
        }
        if (changed) player.containerMenu.broadcastChanges();
    }
}
