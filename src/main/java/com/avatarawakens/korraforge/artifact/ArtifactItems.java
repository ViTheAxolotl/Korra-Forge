package com.avatarawakens.korraforge.artifact;

import com.avatarawakens.korraforge.core.BendingItem;
import com.avatarawakens.korraforge.core.Element;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** The bending artifacts (1.4.0), complete and incomplete (boss drops). */
public final class ArtifactItems {
    public static final Map<Element, RegistryObject<Item>> INCOMPLETE = new EnumMap<>(Element.class);
    public static final Map<Element, RegistryObject<Item>> COMPLETE = new EnumMap<>(Element.class);

    /** The Soul Thread: soulbinds an artifact so it stays with you when you die. */
    public static final RegistryObject<Item> SOUL_THREAD = BendingItem.ITEMS.register("soul_thread", SoulThread::new);

    static {
        for (ArtifactItem.Kind k : ArtifactItem.Kind.values()) {
            INCOMPLETE.put(k.element, BendingItem.ITEMS.register(k.brokenId, () -> new Incomplete(k)));
            COMPLETE.put(k.element, BendingItem.ITEMS.register(k.id, () -> new ArtifactItem(k)));
        }
    }

    private ArtifactItems() {}

    public static void init() {
        MinecraftForge.EVENT_BUS.register(Artifacts.class);
    }

    public static List<Item> all() {
        List<Item> out = new ArrayList<>();
        for (Element e : INCOMPLETE.keySet()) { out.add(INCOMPLETE.get(e).get()); out.add(COMPLETE.get(e).get()); }
        return out;
    }

    /** A boss's drop: craft it into the working artifact. */
    public static class Incomplete extends Item {
        private final ArtifactItem.Kind kind;

        Incomplete(ArtifactItem.Kind kind) {
            super(new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());
            this.kind = kind;
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.literal(kind.element.displayName + " artifact, incomplete").withStyle(kind.element.color));
            tip.add(Component.literal("Complete it at a crafting table: " + kind.recipe).withStyle(ChatFormatting.GRAY));
        }
    }
}
