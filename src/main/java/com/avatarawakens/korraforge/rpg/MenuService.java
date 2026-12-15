package com.avatarawakens.korraforge.rpg;

import com.avatarawakens.korraforge.core.Abilities;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingBoard;
import com.avatarawakens.korraforge.core.BendingCommand;
import com.avatarawakens.korraforge.core.BendingData;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.SkillTree;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.net.MenuMessages;
import com.avatarawakens.korraforge.net.Network;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The server side of the bending menu (0.13.0). The menu itself is a client screen: the server sends it what to show
 * ({@link MenuMessages.MenuState}) and carries out what the player clicks ({@link MenuMessages.MenuAction}).
 * Every click is checked here again, so a modified client can't buy what it shouldn't.
 */
public final class MenuService {
    private MenuService() {}

    /** Open the bending menu on the player's screen (Shift+F, /bending rpg menu). */
    public static void open(ServerPlayer player) {
        send(player, true, "");
    }

    static void send(ServerPlayer player, boolean open, String notice) {
        Network.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), state(player, open, notice));
    }

    private static MenuMessages.MenuState state(ServerPlayer player, boolean open, String notice) {
        BendingPlayer bp = BendingData.get(player);
        boolean leveling;
        try {
            leveling = Leveling.enabled();
        } catch (IllegalStateException notLoaded) {
            leveling = false;
        }
        int level = Leveling.level(bp);
        long into = Leveling.xpIntoLevel(bp), need = Leveling.xpToNext(level);
        List<String> elements = new ArrayList<>();
        for (Element e : Element.values()) if (bp.hasElement(e)) elements.add(e.name());
        Map<String, String> blocked = new LinkedHashMap<>();
        List<String> unlocked = new ArrayList<>();
        List<String> combos = new ArrayList<>();
        boolean bypass = Leveling.bypasses(bp);
        for (Element e : Element.values()) {
            if (!bp.hasElement(e)) continue;
            SkillTree.Tree tree = SkillTree.of(e);
            if (tree != null) {
                for (SkillTree.Node n : tree.nodes) {
                    if (!n.isMove()) continue;
                    SubElement sub = Skills.missingSub(bp, n);
                    if (sub != null) blocked.put(n.move, sub.displayName);
                }
            }
            // Moves the player can put on their wheel: tree order first, then anything not on a tree.
            List<Ability> mine = new ArrayList<>();
            if (tree != null) for (SkillTree.Node n : tree.nodes) {
                Ability a = n.move == null ? null : Abilities.get(n.move);
                if (a != null) mine.add(a);
            }
            for (Ability a : Leveling.ordered(e)) if (!mine.contains(a)) mine.add(a);
            for (Ability a : mine) if (bp.canUse(a) && Leveling.isUnlocked(player, bp, a)) unlocked.add(a.name);
            for (var combo : com.avatarawakens.korraforge.combo.Combos.byElement(e)) {
                if (!bp.canUse(combo)) continue;
                Integer c = combo.color().getColor();
                combos.add(combo.name + "|" + (c == null ? 0xFFFFFF : c) + "|" + (combo.instructions == null ? "" : combo.instructions));
            }
        }
        // Dual moves (Mud Sling and the rest) are listed once, whichever of their two elements the player started with.
        for (Ability a : Abilities.all()) {
            if (a.partner != null && bp.canUse(a) && Leveling.isUnlocked(player, bp, a) && !unlocked.contains(a.name)) unlocked.add(a.name);
        }
        Map<String, Integer> ranks = new LinkedHashMap<>(bp.getRanks());
        ranks.putAll(bp.getScrolls());   // scroll ranks ride along under their "+" keys
        Element first = bp.primary();
        List<String> per = new ArrayList<>();
        for (Element e : Element.values()) {
            if (!bp.hasElement(e)) continue;
            int l = Leveling.level(bp, e);
            per.add(e.name() + "|" + l + "|" + Leveling.xpIntoLevel(bp, e) + "|" + Leveling.xpToNext(l) + "|" + Skills.points(bp, e) + "|" + Skills.total(bp, e));
        }
        // The first element leads the list, so the client knows which one the headline level belongs to.
        if (first != null && elements.remove(first.name())) elements.add(0, first.name());
        return new MenuMessages.MenuState(open, leveling, bypass, level, into, need,
                first == null ? 0 : Skills.points(bp, first), first == null ? 0 : Skills.total(bp, first),
                elements, bp.isRemoved(), bp.isToggled(), bp.hasFreeRespec(), player.experienceLevel, player.isCreative(),
                ranks, blocked, unlocked, combos, notice == null ? "" : notice, per, bp.maxElements());
    }

    public static void handle(ServerPlayer player, MenuMessages.MenuAction msg) {
        BendingPlayer bp = BendingData.get(player);
        String notice = "";
        switch (msg.action()) {
            case MenuMessages.MenuAction.CHOOSE_ELEMENT -> {
                Element e = Element.fromName(msg.arg());
                if (e == null) return;
                if (bp.hasElement(e)) notice = "You already bend " + e.displayName + ".";
                else if (!bp.canChooseMore()) notice = "You've already chosen an element.";
                else {
                    boolean extra = bp.hasAnyElement();
                    BendingCommand.chooseFromMenu(player, e);
                    notice = extra ? "You can now bend " + e.displayName + " as well!" : "You are now " + BendingCommand.benderName(e) + "!";
                }
                Network.syncWheel(player, true);
            }
            case MenuMessages.MenuAction.START_OVER -> {
                if (!bp.hasAnyElement()) return;
                BendingCommand.startOver(player);
                Network.syncWheel(player, true);
            }
            case MenuMessages.MenuAction.TOGGLE -> {
                if (!bp.hasAnyElement()) return;
                BendingCommand.toggle(player);
                BendingBoard.update(player, bp);
                Network.syncWheel(player, false);
            }
            case MenuMessages.MenuAction.BUY -> {
                String why = Skills.buy(player, bp, msg.arg());
                if (why != null) notice = why;
                else {
                    SkillTree.Node n = SkillTree.node(msg.arg());
                    if (n != null) {
                        int r = Skills.rank(bp, n);
                        notice = n.isMove() ? (r == 1 ? n.move + " unlocked! Add it to your wheel from its bubble." : n.move + " is now rank " + r + ".")
                                : n.boost.title + " boost is now rank " + r + ".";
                    }
                }
            }
            case MenuMessages.MenuAction.RESPEC -> {
                Element el = Element.fromName(msg.arg());
                String why = Skills.respec(player, bp, el);
                notice = why != null ? why : "Your " + (el == null ? "" : el.displayName + " ") + "skill tree was reset.";
            }
            case MenuMessages.MenuAction.WHEEL_ADD -> {
                Ability a = Abilities.get(msg.arg());
                if (a == null) return;
                Component error = BendingCommand.bindAbility(player, a);
                notice = error != null ? error.getString() : a.name + " added to your wheel.";
            }
            case MenuMessages.MenuAction.WHEEL_REMOVE -> {
                if (bp.removeFromWheel(msg.arg())) {
                    bp.save(player);
                    Network.syncWheel(player, false);
                }
            }
            case MenuMessages.MenuAction.WHEEL_SWAP -> {
                bp.swapOnWheel(msg.a(), msg.b());
                bp.save(player);
                Network.syncWheel(player, false);
            }
            case MenuMessages.MenuAction.WHEEL_TO_END -> {
                bp.moveOnWheel(msg.a(), bp.getWheel().size() - 1);
                bp.save(player);
                Network.syncWheel(player, false);
            }
            case MenuMessages.MenuAction.INFO -> {
                sendInfo(player, bp, msg.arg());
                return;
            }
            case MenuMessages.MenuAction.STATS -> {
                sendStats(player, bp, msg.arg());
                return;
            }
            case MenuMessages.MenuAction.REFRESH -> { }
            default -> {
                return;
            }
        }
        send(player, false, notice);
    }

    /** A move's popup details: description, how to use it, and its numbers now and at the next rank. */
    private static void sendInfo(ServerPlayer player, BendingPlayer bp, String move) {
        Ability a = Abilities.get(move);
        if (a == null) return;
        Element owner = a.partner != null && bp.primary() != null ? bp.primary() : a.element;
        SkillTree.Node node = a.partner != null ? SkillTree.dualNode(owner, a.name) : SkillTree.forMove(a.name);
        SkillTree.Tree tree = SkillTree.of(owner);
        int level = Leveling.level(bp, owner);
        int rank = node == null ? (Leveling.isUnlocked(player, bp, a) ? 1 : 0) : Skills.rank(bp, node);
        int max = node == null ? 1 : node.maxRank;
        List<String> stats = new ArrayList<>();
        for (MoveStats.Stat st : MoveStats.of(a)) {
            String attr = st.attribute();
            double now = st.base() * SkillTree.factor(tree, bp::storedRank, Math.max(1, rank), level, attr, a.name);
            String next = "", change = "";
            if (rank >= 1 && rank < max) {
                double nx = st.base() * SkillTree.factor(tree, bp::storedRank, rank + 1, level, attr, a.name);
                if (Math.abs(nx - now) > 1.0e-9) {
                    next = MoveStats.format(attr, nx);
                    change = MoveStats.formatChange(attr, nx - now);
                }
            }
            String label = attr.replaceAll("([a-z])([A-Z])", "$1 $2");
            if (attr.equals("Damage") && SkillTree.HEALING_MOVES.contains(a.name.toLowerCase(java.util.Locale.ROOT))) label = "Healing";
            stats.add(label + "|" + MoveStats.format(attr, now) + "|" + next + "|" + change);
        }
        Integer color = a.color().getColor();
        String type = a.subElement != null ? a.subElement.displayName + "bending" : a.partner != null
                ? a.element.displayName + " + " + a.partner.displayName : a.element.displayName;
        MenuMessages.MoveInfo info = new MenuMessages.MoveInfo(a.name, color == null ? 0xFFFFFF : color, type,
                a.description == null ? "" : a.description, a.instructions == null ? "" : a.instructions, rank, stats);
        Network.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), info);
    }

    // ---- the Stat Bonuses popup ----

    private static final String[][] STAT_ROWS = {
            {"Damage", "Damage"}, {"Healing", "Damage"}, {"Cooldown", "Cooldown"}, {"Charge Time", "ChargeTime"},
            {"Range", "Range"}, {"Radius", "Radius"}, {"Duration", "Duration"}, {"Speed", "Speed"}, {"Knockback", "Knockback"}};

    /** Every bonus the player has for an element's moves right now, by where it comes from. */
    private static void sendStats(ServerPlayer player, BendingPlayer bp, String elementName) {
        Element el = Element.fromName(elementName);
        SkillTree.Tree tree = el == null ? null : SkillTree.of(el);
        if (tree == null) return;
        Ability rep = tree.root == null || tree.root.move == null ? null : Abilities.get(tree.root.move);
        Ability healer = Abilities.get("HealingWaters");
        int level = Leveling.level(bp, el);
        boolean leveling = Leveling.enabled();
        List<String> rows = new ArrayList<>();
        for (String[] r : STAT_ROWS) {
            boolean healing = r[0].equals("Healing");
            if (healing && el != Element.WATER) continue;
            String attr = r[1];
            Ability a = healing && healer != null ? healer : rep;
            double treeF = leveling ? SkillTree.boostFactor(tree, bp::storedRank, attr, healing) * SkillTree.milestoneFactor(level, attr) : 1;
            double relicF = a == null ? 1 : com.avatarawakens.korraforge.relic.Relics.factor(player, bp, a, attr);
            double artF = a == null ? 1 : com.avatarawakens.korraforge.artifact.Artifacts.factor(player, bp, a, attr);
            double evF = a == null ? 1 : WorldEvents.factor(player.serverLevel(), a, attr);
            double total = treeF * relicF * artF * evF;
            rows.add(r[0] + "|" + pct(treeF) + "|" + pct(relicF) + "|" + pct(artF) + "|" + pct(evF) + "|" + pct(total) + "|"
                    + (SkillTree.lowerIsBetter(attr) ? "1" : "0"));
        }
        List<String> notes = new ArrayList<>();
        if (el == Element.WATER) {
            int reach = Skills.waterReach(player);
            if (reach > 0) notes.add("Water Reach: +" + reach + " blocks");
        }
        if (!leveling) notes.add("Levels are off on this server, so the skill tree adds nothing.");
        else notes.add("Level " + level + ": " + SkillTree.milestones(level) + " milestones (in the Tree column).");
        notes.add("Each move's own rank adds more on top: click its bubble to see its numbers.");
        notes.add("Relics count while worn, artifacts while carried, events while they last.");
        Network.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new MenuMessages.StatSheet(el.name(), rows, notes));
    }

    /**
     * A player's overall bonus to an attribute of their element's moves right now (the Total column of Stat Bonuses):
     * skill tree boosts and milestones, worn relics, a held artifact and world events. 1 if they have no element.
     */
    public static double elementFactor(ServerPlayer player, BendingPlayer bp, String attr) {
        if (player == null || bp == null || bp.getElements().isEmpty()) return 1;
        try {
            Element el = bp.primary();
            SkillTree.Tree tree = SkillTree.of(el);
            if (tree == null) return 1;
            Ability rep = tree.root == null || tree.root.move == null ? null : Abilities.get(tree.root.move);
            double f = Leveling.enabled() ? SkillTree.boostFactor(tree, bp::storedRank, attr, false)
                    * SkillTree.milestoneFactor(Leveling.level(bp, el), attr) : 1;
            if (rep != null) {
                f *= com.avatarawakens.korraforge.relic.Relics.factor(player, bp, rep, attr);
                f *= com.avatarawakens.korraforge.artifact.Artifacts.factor(player, bp, rep, attr);
                f *= WorldEvents.factor(player.serverLevel(), rep, attr);
            }
            return f;
        } catch (IllegalStateException notLoaded) {
            return 1;
        }
    }

    /** A multiplier as a change: 1.12 -> "+12%", 0.94 -> "-6%", 1 -> "-". */
    private static String pct(double f) {
        double p = (f - 1) * 100;
        if (Math.abs(p) < 0.05) return "-";
        String n = Math.abs(p - Math.round(p)) < 0.05 ? String.valueOf(Math.round(Math.abs(p))) : String.format(java.util.Locale.ROOT, "%.1f", Math.abs(p));
        return (p > 0 ? "+" : "-") + n + "%";
    }
}
