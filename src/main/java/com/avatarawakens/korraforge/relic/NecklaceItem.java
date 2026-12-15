package com.avatarawakens.korraforge.relic;

import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.SkillTree;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * A relic necklace (Tide Pearl, Ember Heart, Root Stone, Wind Charm), Tier I-III. It holds 1-3 aspects (boosts to
 * its element's bending; 2.18.0: fused necklaces can hold any number, from any element): rolled at random when a Tier I is crafted or found, kept when it's upgraded, and combined
 * in a Spirit Anvil. 2.18.1: anyone who bends can use it, and it boosts every element they bend.
 */
public class NecklaceItem extends Item {
    public final Element element;
    public final int tier;

    public NecklaceItem(Element element, int tier) {
        super(new Item.Properties().stacksTo(1).rarity(tier == 1 ? Rarity.UNCOMMON : tier == 2 ? Rarity.RARE : Rarity.EPIC));
        this.element = element;
        this.tier = tier;
    }

    /** How much one aspect gives at this tier: +5/10/15%, or +2/3/4 blocks of Water Reach. */
    public double amount(SkillTree.Boost b) {
        return b == SkillTree.Boost.REACH ? 1 + tier : 0.05 * tier;
    }

    /** One aspect: a boost to one element's bending (2.18.0: a fused necklace can carry other elements' aspects). */
    public record Aspect(Element element, SkillTree.Boost boost) {}

    /**
     * Every aspect on the necklace. Stored as "boost" (the necklace's own element, as before) or "element:boost"
     * (one fused in from another element's necklace).
     */
    public static List<Aspect> allAspects(ItemStack stack) {
        List<Aspect> out = new ArrayList<>();
        if (!stack.hasTag() || !(stack.getItem() instanceof NecklaceItem n)) return out;
        ListTag list = stack.getTag().getList("Aspects", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            String key = list.getString(i);
            Element el = n.element;
            int colon = key.indexOf(':');
            try {
                if (colon > 0) {
                    el = Element.valueOf(key.substring(0, colon).toUpperCase(Locale.ROOT));
                    key = key.substring(colon + 1);
                }
                Aspect a = new Aspect(el, SkillTree.Boost.fromKey(key));
                boolean dup = false;
                for (Aspect o : out) if (o.boost() == a.boost()) dup = true;
                if (!dup) out.add(a);
            } catch (IllegalArgumentException ignored) {
            }
        }
        return out;
    }

    /** The necklace's aspects for one element. */
    public static List<SkillTree.Boost> aspects(ItemStack stack, Element element) {
        List<SkillTree.Boost> out = new ArrayList<>();
        for (Aspect a : allAspects(stack)) if (a.element() == element) out.add(a.boost());
        return out;
    }

    /** Its own element's aspects. */
    public static List<SkillTree.Boost> aspects(ItemStack stack) {
        return stack.getItem() instanceof NecklaceItem n ? aspects(stack, n.element) : new ArrayList<>();
    }

    public static void setAspects(ItemStack stack, List<SkillTree.Boost> aspects) {
        List<Aspect> all = new ArrayList<>();
        if (stack.getItem() instanceof NecklaceItem n) for (SkillTree.Boost b : aspects) all.add(new Aspect(n.element, b));
        setAll(stack, all);
    }

    public static void setAll(ItemStack stack, List<Aspect> aspects) {
        ListTag list = new ListTag();
        Element own = stack.getItem() instanceof NecklaceItem n ? n.element : null;
        for (Aspect a : aspects) list.add(StringTag.valueOf(a.element() == own ? a.boost().key : lower(a.element()) + ":" + a.boost().key));
        stack.getOrCreateTag().put("Aspects", list);
    }

    /** The aspects this element's necklaces can have: the boosts on its skill tree. */
    public static List<SkillTree.Boost> pool(Element element) {
        Set<SkillTree.Boost> set = EnumSet.noneOf(SkillTree.Boost.class);
        SkillTree.Tree tree = SkillTree.of(element);
        if (tree != null) for (SkillTree.Node n : tree.nodes) if (n.boost != null) set.add(n.boost);
        if (set.isEmpty()) set.add(SkillTree.Boost.DAMAGE);
        return new ArrayList<>(set);
    }

    /** Give it one random aspect if it has none yet. */
    public static void roll(ItemStack stack, RandomSource random) {
        if (!(stack.getItem() instanceof NecklaceItem n) || !allAspects(stack).isEmpty()) return;
        List<SkillTree.Boost> pool = pool(n.element);
        setAspects(stack, List.of(pool.get(random.nextInt(pool.size()))));
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!level.isClientSide) roll(stack, level.random);
    }

    @Override
    public void onCraftedBy(ItemStack stack, Level level, Player player) {
        if (!level.isClientSide) roll(stack, level.random);
    }

    // ---- the Spirit Anvil ----

    /**
     * Why these two can't be fused, or null if they can. 2.18.0: any elements, no limit on aspects; still the same tier,
     * and no aspect twice. 2.18.1: every aspect boosts all of the wearer's bending.
     */
    @Nullable
    public static String fuseProblem(ItemStack a, ItemStack b) {
        if (!(a.getItem() instanceof NecklaceItem na) || !(b.getItem() instanceof NecklaceItem nb)) return "Put in two relic necklaces";
        if (na.tier != nb.tier) return "Both must be the same tier";
        List<Aspect> x = allAspects(a), y = allAspects(b);
        if (x.isEmpty() || y.isEmpty()) return "Wear them once first";
        for (Aspect as : y) for (Aspect o : x) if (o.boost() == as.boost()) return "They share an aspect";
        return null;
    }

    /** The fused necklace (the left one, with every aspect of both), or EMPTY if they can't be fused. */
    public static ItemStack fuse(ItemStack a, ItemStack b) {
        if (fuseProblem(a, b) != null) return ItemStack.EMPTY;
        ItemStack out = a.copy();
        out.setCount(1);
        List<Aspect> all = new ArrayList<>(allAspects(a));
        all.addAll(allAspects(b));
        setAll(out, all);
        return out;
    }

    // ---- looks ----

    public static String describe(SkillTree.Boost b, double amount) {
        if (b == SkillTree.Boost.REACH) return "+" + (int) amount + " blocks Water Reach";
        String sign = b == SkillTree.Boost.COOLDOWN || b == SkillTree.Boost.CHARGE ? "-" : "+";
        return sign + Math.round(amount * 100) + "% " + b.title;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        List<Aspect> all = allAspects(stack);
        if (all.isEmpty()) tip.add(Component.literal("Its aspect is revealed when you pick it up.").withStyle(ChatFormatting.GRAY));
        for (Aspect a : all) tip.add(Component.literal(describe(a.boost(), amount(a.boost()))).withStyle(ChatFormatting.BLUE));
        if (!all.isEmpty()) tip.add(Component.literal("Boosts all of your bending").withStyle(element.color));
        tip.add(Component.literal("Necklace slot (Curios) or offhand. Fuse any same-tier necklaces in a Spirit Anvil.")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    public static String baseName(Element e) {
        return switch (e) {
            case WATER -> "tide_pearl";
            case FIRE -> "ember_heart";
            case EARTH -> "root_stone";
            default -> "wind_charm";
        };
    }

    public static String id(Element e, int tier) {
        return baseName(e) + "_" + tier;
    }

    public static String roman(int tier) {
        return tier == 1 ? "I" : tier == 2 ? "II" : "III";
    }

    static String lower(Element e) { return e.name().toLowerCase(Locale.ROOT); }
}
