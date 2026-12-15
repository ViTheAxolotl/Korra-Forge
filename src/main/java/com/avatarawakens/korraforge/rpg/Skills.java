package com.avatarawakens.korraforge.rpg;

import com.avatarawakens.korraforge.core.Abilities;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingData;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.SkillTree;
import com.avatarawakens.korraforge.core.SubElement;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * The skill tree rules on the server: spending points, resetting the tree, which moves are unlocked and how strong
 * they are. The trees themselves (and the numbers) are in {@link SkillTree}.
 */
public final class Skills {
    private Skills() {}

    public static int rank(BendingPlayer bp, SkillTree.Node n) {
        // The dual tree's root is lit by the first Avatar's gift instead of by having the element.
        boolean has = n.dual && n.kind == SkillTree.Kind.ROOT ? bp.dualUnlocked() && bp.primary() == n.element : bp.hasElement(n.element);
        return SkillTree.effectiveRank(n, bp::storedRank, has);
    }

    /** Points spent on one element's tree. */
    public static int spent(BendingPlayer bp, Element e) {
        return SkillTree.spent(bp.getRanks(e));
    }

    /** Points an element's level has earned (each element has its own level and its own points). */
    public static int total(BendingPlayer bp, Element e) {
        return SkillTree.totalPoints(Leveling.level(bp, e));
    }

    /** Points left to spend on one element's tree. */
    public static int points(BendingPlayer bp, Element e) {
        return Math.max(0, total(bp, e) - spent(bp, e));
    }

    /** Points left to spend across every element the player has. */
    public static int points(BendingPlayer bp) {
        int n = 0;
        for (Element e : Element.values()) if (bp.hasElement(e)) n += points(bp, e);
        return n;
    }

    public static int total(BendingPlayer bp) {
        int n = 0;
        for (Element e : Element.values()) if (bp.hasElement(e)) n += total(bp, e);
        return n;
    }

    /** The sub-element a tree move needs that this player doesn't have, or null. */
    public static SubElement missingSub(BendingPlayer bp, SkillTree.Node n) {
        if (n.move == null) return null;
        Ability a = Abilities.get(n.move);
        if (a == null || a.subElement == null) return null;
        return bp.hasSubElement(a.subElement) ? null : a.subElement;
    }

    /** Why this player can't buy the next rank of a node right now, or null if they can. */
    public static String whyNot(BendingPlayer bp, SkillTree.Node n) {
        if (!Leveling.enabled()) return "Levels are turned off on this server: every move is already unlocked.";
        if (!bp.hasElement(n.element)) return "This isn't your element.";
        if (n.dual) {
            if (n.kind == SkillTree.Kind.ROOT) return "This opens when you beat your first Avatar spirit.";
            if (bp.primary() != n.element) return "Dual bending grows on your starting element's tree.";
            if (!bp.dualUnlocked()) return "Beat an Avatar spirit to open dual bending.";
            if (n.partner != null && !bp.hasElement(n.partner)) return "You need to take on " + n.partner.displayName + " first.";
        }
        int r = rank(bp, n);
        if (r >= n.maxRank) return "Already at the highest rank.";
        if (n.prev != null && rank(bp, n.prev) < 1) return "Unlock " + label(n.prev) + " first.";
        SubElement sub = missingSub(bp, n);
        if (sub != null) return "Needs " + sub.displayName + " bending, which an admin grants.";
        if (points(bp, n.element) < 1) return "No skill points left. You get " + SkillTree.POINTS_PER_LEVEL + " every " + n.element.displayName + " level.";
        return null;
    }

    public static String label(SkillTree.Node n) {
        return n.isMove() ? n.move : n.boost.title + " boost";
    }

    /** Buy one rank. Returns the reason it failed, or null. */
    public static String buy(ServerPlayer player, BendingPlayer bp, String nodeId) {
        SkillTree.Node n = SkillTree.node(nodeId);
        if (n == null) return "Unknown skill.";
        String why = whyNot(bp, n);
        if (why != null) return why;
        bp.setRank(n.id, SkillTree.rank(n, bp::storedRank, n.dual ? false : bp.hasElement(n.element)) + 1);
        int r = rank(bp, n);
        bp.save(player);
        if (n.isMove()) {
            player.displayClientMessage(Component.literal(r == 1 ? n.move + " unlocked!" : n.move + " is now rank " + r + ".")
                    .withStyle(ChatFormatting.GREEN), true);
        } else {
            player.displayClientMessage(Component.literal(n.boost.title + " boost: rank " + r + ".").withStyle(ChatFormatting.GOLD), true);
        }
        return null;
    }

    /** Why the player can't reset this element's tree right now (null element: every tree), or null. */
    public static String whyNotRespec(ServerPlayer player, BendingPlayer bp, Element el) {
        if (el == null ? bp.getRanks().isEmpty() : bp.getRanks(el).isEmpty()) return "There's nothing to reset yet.";
        if (bp.hasFreeRespec() || player.isCreative()) return null;
        if (player.experienceLevel < SkillTree.RESPEC_LEVELS) {
            return "Needs " + SkillTree.RESPEC_LEVELS + " XP levels (you have " + player.experienceLevel + ").";
        }
        return null;
    }

    /** Reset one element's tree (null: every tree): its points come back. Costs vanilla XP levels unless it's the free one. */
    public static String respec(ServerPlayer player, BendingPlayer bp, Element el) {
        String why = whyNotRespec(player, bp, el);
        if (why != null) return why;
        if (bp.hasFreeRespec()) bp.setFreeRespec(false);
        else if (!player.isCreative()) player.giveExperienceLevels(-SkillTree.RESPEC_LEVELS);
        if (el == null) bp.clearRanks();
        else bp.clearRanks(el);
        bp.save(player);
        Leveling.enforceBinds(player, bp);
        com.avatarawakens.korraforge.net.Network.syncWheel(player, false);
        player.sendSystemMessage(Component.literal("Your " + (el == null ? "" : el.displayName + " ") + "skill tree has been reset. You have "
                + (el == null ? points(bp) : points(bp, el)) + " skill points to spend.").withStyle(ChatFormatting.GOLD));
        return null;
    }

    /** After losing levels (an admin lowered them): a tree with more points spent than its element has is reset for free. */
    public static void checkOverspent(ServerPlayer player, BendingPlayer bp) {
        for (Element el : Element.values()) {
            if (!bp.hasElement(el) || spent(bp, el) <= total(bp, el)) continue;
            bp.clearRanks(el);
            bp.save(player);
            player.sendSystemMessage(Component.literal("Your " + el.displayName + " level went down, so that skill tree was reset. Spend your "
                    + points(bp, el) + " points again with Shift+F.").withStyle(ChatFormatting.YELLOW));
        }
    }

    /**
     * True/false if the move is on a skill tree and unlocked, or null if it isn't on any tree (those, like
     * Bloodbending, keep unlocking by level).
     */
    public static Boolean treeUnlocked(BendingPlayer bp, Ability a) {
        if (a.partner != null) {
            // A dual move: bought on the dual tree of the player's starting element.
            SkillTree.Node d = SkillTree.dualNode(bp.primary(), a.name);
            return d != null && rank(bp, d) >= 1;
        }
        SkillTree.Node n = SkillTree.forMove(a.name);
        if (n == null) return null;
        return rank(bp, n) >= 1;
    }

    /** The skill tree multiplier (move rank, element boosts, milestones) for one attribute of a player's move. */
    public static double factor(BendingPlayer bp, Ability ability, String attribute) {
        if (ability == null) return SkillTree.milestoneFactor(Leveling.level(bp), attribute);
        // Each element has its own level: a move is as strong as its own element's level makes it. A dual move
        // grows with the player's starting element: its level, its boosts and its rank on the dual tree.
        Element owner = ability.partner != null && bp.primary() != null ? bp.primary() : ability.element;
        int level = Leveling.level(bp, bp.hasElement(owner) ? owner : bp.primary());
        SkillTree.Tree tree = SkillTree.of(owner);
        SkillTree.Node n = ability.partner != null ? SkillTree.dualNode(owner, ability.name) : SkillTree.forMove(ability.name);
        int r = n == null ? 1 : Math.max(1, rank(bp, n));
        return SkillTree.factor(tree, bp::storedRank, r, level, attribute, ability.name);
    }

    /** Extra blocks of water reach from the Water Reach boost. */
    public static int waterReach(ServerPlayer player) {
        int relic = com.avatarawakens.korraforge.relic.Relics.waterReach(player);
        if (!Leveling.enabled()) return relic;
        BendingPlayer bp = BendingData.get(player);
        return relic + (int) SkillTree.Boost.REACH.amount
                * SkillTree.boostRanks(SkillTree.of(com.avatarawakens.korraforge.core.Element.WATER), SkillTree.Boost.REACH, bp::storedRank);
    }
}
