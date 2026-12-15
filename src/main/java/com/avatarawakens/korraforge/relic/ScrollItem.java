package com.avatarawakens.korraforge.relic;

import com.avatarawakens.korraforge.core.BendingData;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.SkillTree;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.rpg.Leveling;
import com.avatarawakens.korraforge.rpg.Skills;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Bending Scrolls (dungeon loot). Each is for one move, picked at random when the scroll is made (loot) or first
 * picked up. Novice: a free rank (up to 5). Master: rank 6. Grandmaster: rank 7. Only that element's bender can
 * read it; the rest are for trading.
 */
public class ScrollItem extends Item {
    public static final int NOVICE = 1, MASTER = 2, GRANDMASTER = 3;
    /** Elements a scroll can be for (Chi included: chiblockers have a tree too). */
    private static final Element[] ELEMENTS = {Element.WATER, Element.FIRE, Element.EARTH, Element.AIR, Element.CHI};
    public final int tier;

    public ScrollItem(int tier) {
        super(new Item.Properties().stacksTo(16).rarity(tier == NOVICE ? Rarity.UNCOMMON : tier == MASTER ? Rarity.RARE : Rarity.EPIC));
        this.tier = tier;
    }

    @Nullable
    public static String move(ItemStack stack) {
        CompoundTag t = stack.getTag();
        return t != null && t.contains("Move") ? t.getString("Move") : null;
    }

    /** Pick this scroll's move: from the favoured element 60% of the time (if given), otherwise any element. */
    public static void roll(ItemStack stack, RandomSource random, @Nullable Element favoured) {
        Element el = favoured != null && random.nextFloat() < 0.6f ? favoured : ELEMENTS[random.nextInt(ELEMENTS.length)];
        SkillTree.Tree tree = SkillTree.of(el);
        if (tree == null) return;
        List<SkillTree.Node> moves = new ArrayList<>();
        for (SkillTree.Node n : tree.nodes) if (n.isMove() && n.move != null) moves.add(n);
        if (moves.isEmpty()) return;
        SkillTree.Node n = moves.get(random.nextInt(moves.size()));
        stack.getOrCreateTag().putString("Move", n.move);
    }

    @Override
    public Component getName(ItemStack stack) {
        String m = move(stack);
        Component base = super.getName(stack);
        return m == null ? base : Component.empty().append(base).append(": " + m);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        String m = move(stack);
        SkillTree.Node n = m == null ? null : SkillTree.forMove(m);
        if (n == null) {
            tip.add(Component.literal("Its move is revealed when you pick it up.").withStyle(ChatFormatting.GRAY));
        } else {
            tip.add(Component.literal(n.element.displayName + " move").withStyle(n.element.color));
        }
        tip.add(Component.literal(switch (tier) {
            case NOVICE -> "+1 rank, free: no skill points, no tree path. Up to rank 5.";
            case MASTER -> "Raises the move to Rank 6 (needs rank 5).";
            default -> "Raises the move to Rank 7 (needs rank 6).";
        }).withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Right-click to read. Kept when you reset your tree.").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!level.isClientSide && move(stack) == null) roll(stack, level.random, null);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        ServerPlayer sp = (ServerPlayer) player;
        String why = read(sp, stack);
        if (why != null) {
            sp.displayClientMessage(Component.literal(why).withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(stack);
        }
        if (!sp.getAbilities().instabuild) stack.shrink(1);
        level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1f, 1.2f);
        level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.4f);
        return InteractionResultHolder.consume(stack);
    }

    /** Read the scroll. Returns why it can't be read, or null when it worked. */
    private String read(ServerPlayer sp, ItemStack stack) {
        String m = move(stack);
        if (m == null) { roll(stack, sp.getRandom(), null); m = move(stack); }
        SkillTree.Node n = m == null ? null : SkillTree.forMove(m);
        if (n == null) return "This scroll's writing has faded: its move doesn't exist any more.";
        if (!Leveling.enabled()) return "Levels are turned off on this server: every move is already unlocked.";
        BendingPlayer bp = BendingData.get(sp);
        if (!bp.hasElement(n.element)) return "Only " + n.element.displayName.toLowerCase() + " benders can read this scroll. Trade it!";
        SubElement sub = Skills.missingSub(bp, n);
        if (sub != null) return n.move + " needs " + sub.displayName + " bending, which an admin grants.";
        int r = Skills.rank(bp, n);
        switch (tier) {
            case NOVICE -> {
                if (r >= SkillTree.MOVE_MAX_RANK) return n.move + " is already rank 5. Novice Scrolls only go up to rank 5.";
                bp.addScroll(SkillTree.SCROLL_NOVICE + n.id, 1);
            }
            case MASTER -> {
                if (r < SkillTree.MOVE_MAX_RANK) return n.move + " must be rank 5 first (it's " + (r == 0 ? "locked" : "rank " + r) + ").";
                if (r > SkillTree.MOVE_MAX_RANK) return n.move + " is already past rank 5.";
                bp.addScroll(SkillTree.SCROLL_BEYOND + n.id, 1);
            }
            default -> {
                if (r < SkillTree.MOVE_MAX_RANK + 1) return n.move + " must be rank 6 first (read a Master Scroll).";
                if (r >= SkillTree.SCROLL_MAX_RANK) return n.move + " is already rank 7, the highest.";
                bp.addScroll(SkillTree.SCROLL_BEYOND + n.id, 1);
            }
        }
        bp.save(sp);
        int now = Skills.rank(bp, n);
        sp.sendSystemMessage(Component.literal(now == 1 ? "You learned " + n.move + " from the scroll!"
                : n.move + " is now rank " + now + "!").withStyle(ChatFormatting.GOLD));
        com.avatarawakens.korraforge.net.Network.syncWheel(sp, true);
        return null;
    }
}
