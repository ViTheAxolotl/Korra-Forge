package com.avatarawakens.korraforge.relic;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** A special relic (Ring, Bracelet, Belt or Charm). Wear it in its Curios slot, or hold it in your offhand. */
public class SpecialRelicItem extends Item {
    public static final long PHOENIX_RECHARGE = 12_000;
    public final SpecialRelic kind;

    public SpecialRelicItem(SpecialRelic kind) {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());
        this.kind = kind;
    }

    // ---- fused relics (2.16.0): special relics of the same type (rings with rings...), any element, fused in the Spirit Anvil ----

    private static final String EXTRA = "FusedPowers", BASE_SPENT = "BaseSpent";

    /** Every power this relic gives: its own (unless a fused Phoenix Charm has spent it) plus any fused into it. */
    public static List<SpecialRelic> powers(ItemStack stack) {
        List<SpecialRelic> out = new ArrayList<>();
        if (!(stack.getItem() instanceof SpecialRelicItem r)) return out;
        if (!stack.hasTag() || !stack.getTag().getBoolean(BASE_SPENT)) out.add(r.kind);
        if (stack.hasTag()) {
            net.minecraft.nbt.ListTag list = stack.getTag().getList(EXTRA, net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) {
                for (SpecialRelic k : SpecialRelic.values()) if (k.id.equals(list.getString(i)) && !out.contains(k)) out.add(k);
            }
        }
        return out;
    }

    public static final int MAX_TIER = 3;
    /** Powers with nothing to gain from a higher tier (they can't be fused onto themselves). */
    public static final java.util.Set<SpecialRelic> TIERLESS = java.util.EnumSet.of(SpecialRelic.RING_OF_THE_DEEP,
            SpecialRelic.CURRENT_BRACELET, SpecialRelic.RING_OF_EMBERS, SpecialRelic.DEEPSIGHT_BELT, SpecialRelic.FEATHER_RING);

    /** 2.16.2: a power's tier on this relic (0 = doesn't have it): fusing the same power again raises it, up to III. */
    public static int level(ItemStack stack, SpecialRelic kind) {
        if (!(stack.getItem() instanceof SpecialRelicItem r)) return 0;
        int n = r.kind == kind && !(stack.hasTag() && stack.getTag().getBoolean(BASE_SPENT)) ? 1 : 0;
        if (stack.hasTag()) {
            net.minecraft.nbt.ListTag list = stack.getTag().getList(EXTRA, net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) if (list.getString(i).equals(kind.id)) n++;
        }
        return Math.min(MAX_TIER, n);
    }

    /** What a power does at a tier (tooltips). */
    public static String describe(SpecialRelic k, int tier) {
        if (tier <= 1) return k.power;
        String r = tier == 2 ? "II" : "III";
        return switch (k) {
            case RAIN_SASH -> "Heals you " + (tier == 2 ? "twice" : "three times") + " as fast while you're in water or rain.";
            case MOON_CHARM -> "Waterbending does +" + 15 * tier + "% damage at night, +" + 25 * tier + "% on a full moon.";
            case SUN_BRACELET -> "Firebending does +" + 15 * tier + "% damage in the daytime.";
            case HEARTH_BELT -> "You never freeze, and hunger drains at 1/" + (tier + 1) + " speed.";
            case PHOENIX_CHARM -> "Cheats death once: back at " + (2 + 2 * tier) + " hearts in a burst of fire. Recharges in " + (tier == 2 ? 7 : 5) + " minutes.";
            case RING_OF_STONE -> "Resistance " + r + " while you stand on earth (dirt, stone, sand...).";
            case MINERS_BRACELET -> "Haste " + r + ".";
            case TREMOR_CHARM -> "While you stand on the ground, hostile mobs within " + (8 + 8 * tier) + " blocks glow through walls.";
            case GALE_BRACELET -> "Speed " + r + ".";
            case CLOUD_BELT -> "Jump Boost " + r + ".";
            case SKY_CHARM -> (tier == 2 ? "Triple" : "Quadruple") + " jump: press jump again in mid-air.";
            default -> k.power;
        };
    }

    public static boolean hasPower(ItemStack stack, SpecialRelic kind) {
        return powers(stack).contains(kind);
    }

    public static boolean isFused(ItemStack stack) {
        return stack.hasTag() && (!stack.getTag().getList(EXTRA, net.minecraft.nbt.Tag.TAG_STRING).isEmpty() || stack.getTag().getBoolean(BASE_SPENT));
    }

    /** Takes one power off (a fused relic's Phoenix Charm, once it has cheated death). */
    public static void removePower(ItemStack stack, SpecialRelic kind) {
        if (!(stack.getItem() instanceof SpecialRelicItem r)) return;
        if (r.kind == kind) {
            stack.getOrCreateTag().putBoolean(BASE_SPENT, true);
            return;
        }
        net.minecraft.nbt.ListTag list = stack.getOrCreateTag().getList(EXTRA, net.minecraft.nbt.Tag.TAG_STRING);
        for (int i = list.size() - 1; i >= 0; i--) if (list.getString(i).equals(kind.id)) list.remove(i);
        stack.getTag().put(EXTRA, list);
    }

    /** Why these two can't be fused, or null if they can. */
    @Nullable
    public static String fuseProblem(ItemStack a, ItemStack b) {
        if (!(a.getItem() instanceof SpecialRelicItem ra) || !(b.getItem() instanceof SpecialRelicItem rb)) return "Put in two relics";
        if (!ra.kind.slot.equals(rb.kind.slot)) return "Both must be " + ra.kind.slot + "s";   // 2.16.1: same type only
        List<SpecialRelic> y = powers(b);
        if (y.isEmpty()) return "That relic has no power left";
        for (SpecialRelic k : y) {
            int la = level(a, k), lb = level(b, k);
            if (la == 0) continue;
            if (TIERLESS.contains(k)) return "Its power can't go higher";
            if (la != lb) return "Its power must be the same tier";   // 2.16.3: I + I = II, II + II = III
            if (la >= MAX_TIER) return "Max Tier III";
        }
        return null;
    }

    /** The first relic with the second's powers added (it keeps the first one's slot), or EMPTY. */
    public static ItemStack fuse(ItemStack a, ItemStack b) {
        if (fuseProblem(a, b) != null) return ItemStack.EMPTY;
        ItemStack out = a.copy();
        out.setCount(1);
        net.minecraft.nbt.ListTag list = out.getOrCreateTag().getList(EXTRA, net.minecraft.nbt.Tag.TAG_STRING);
        for (SpecialRelic k : powers(b)) {
            // a power on both goes up one tier; a new one comes over at its own tier
            int add = level(a, k) > 0 ? 1 : level(b, k);
            for (int i = 0; i < add; i++) list.add(net.minecraft.nbt.StringTag.valueOf(k.id));
        }
        out.getTag().put(EXTRA, list);
        // the Phoenix Charm's recharge comes along with it
        if (b.hasTag() && b.getTag().contains("Ready")) out.getTag().putLong("Ready", Math.max(out.getTag().getLong("Ready"), b.getTag().getLong("Ready")));
        return out;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return isFused(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        String slot = Character.toUpperCase(kind.slot.charAt(0)) + kind.slot.substring(1);
        tip.add(Component.literal(kind.element.displayName + " Relic: " + slot).withStyle(kind.element.color));
        List<SpecialRelic> powers = powers(stack);
        if (isFused(stack)) {
            tip.add(Component.literal("Fused: " + powers.size() + " power" + (powers.size() == 1 ? "" : "s")).withStyle(ChatFormatting.LIGHT_PURPLE));
            for (SpecialRelic k : powers) {
                int t = level(stack, k);
                tip.add(Component.literal("- " + describe(k, t) + (t > 1 ? " (Tier " + (t == 2 ? "II" : "III") + ")" : "")).withStyle(k.element.color));
            }
        } else {
            tip.add(Component.literal(kind.power).withStyle(ChatFormatting.GRAY));
        }
        if (powers.contains(SpecialRelic.PHOENIX_CHARM) && level != null && !phoenixReady(stack, level.getGameTime())) {
            long left = (stack.getOrCreateTag().getLong("Ready") - level.getGameTime()) / 20;
            tip.add(Component.literal("Recharging: " + (left / 60) + ":" + String.format("%02d", left % 60)).withStyle(ChatFormatting.RED));
        }
        tip.add(Component.literal("Wear it in a " + slot + " slot (Curios) or your offhand.").withStyle(ChatFormatting.DARK_GRAY));
    }

    public static boolean phoenixReady(ItemStack stack, long now) {
        return !stack.hasTag() || stack.getTag().getLong("Ready") <= now;
    }

    public static void usePhoenix(ItemStack stack, long now) {
        int t = level(stack, SpecialRelic.PHOENIX_CHARM);
        stack.getOrCreateTag().putLong("Ready", now + (t >= 3 ? 6_000 : t == 2 ? 8_400 : PHOENIX_RECHARGE));
    }
}
