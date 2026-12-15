package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.SkillTree;
import com.avatarawakens.korraforge.net.MenuMessages;
import com.avatarawakens.korraforge.net.Network;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The client's copy of what the bending menu shows, as last sent by the server. */
public final class ClientMenu {
    public static MenuMessages.MenuState state;
    public static MenuMessages.MoveInfo info;
    public static MenuMessages.StatSheet stats;

    private ClientMenu() {}

    public static void apply(MenuMessages.MenuState s) {
        state = s;
        Minecraft mc = Minecraft.getInstance();
        if (s.open() && !(mc.screen instanceof MenuScreenBase)) mc.setScreen(new BendingMenuScreen());
        if (mc.screen instanceof MenuScreenBase m) m.onState(s);
    }

    public static void applyInfo(MenuMessages.MoveInfo i) {
        info = i;
        if (Minecraft.getInstance().screen instanceof MenuScreenBase m) m.onInfo(i);
    }

    public static void applyStats(MenuMessages.StatSheet st) {
        stats = st;
        if (Minecraft.getInstance().screen instanceof MenuScreenBase m) m.onInfo(null);
    }

    public static void send(int action) {
        Network.CHANNEL.sendToServer(new MenuMessages.MenuAction(action));
    }

    public static void send(int action, String arg) {
        Network.CHANNEL.sendToServer(new MenuMessages.MenuAction(action, arg));
    }

    public static void send(int action, int a, int b) {
        Network.CHANNEL.sendToServer(new MenuMessages.MenuAction(action, "", a, b));
    }

    // ---- reading the state ----

    public static int stored(String nodeId) {
        if (state == null) return 0;
        Integer r = state.ranks().get(nodeId);
        return r == null ? 0 : r;
    }

    public static boolean hasElement(Element e) {
        return state != null && state.elements().contains(e.name());
    }

    public static List<Element> elements() {
        List<Element> out = new ArrayList<>();
        if (state != null) for (String n : state.elements()) {
            try {
                out.add(Element.valueOf(n));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return out;
    }

    public static int rank(SkillTree.Node n) {
        boolean has = n.dual && n.kind == SkillTree.Kind.ROOT ? dualUnlocked() && first() == n.element : hasElement(n.element);
        return SkillTree.effectiveRank(n, ClientMenu::stored, has);
    }

    /** True once the first Avatar spirit's gift (or a second element) has opened dual bending. */
    public static boolean dualUnlocked() {
        return state != null && (state.slots() > 1 || state.elements().size() > 1);
    }

    /** Is this dual-tree node showing: the root once dual bending is open, a branch once its second element is taken. */
    public static boolean dualVisible(SkillTree.Node n) {
        if (!n.dual) return true;
        if (!dualUnlocked() || first() != n.element) return false;
        return n.partner == null || hasElement(n.partner);
    }

    /** One number of an element's "ELEMENT|level|xpInto|xpNeed|points|totalPoints" entry, or the fallback. */
    private static long per(Element e, int field, long fallback) {
        if (state == null || e == null) return fallback;
        for (String row : state.perElement()) {
            String[] p = row.split("\\|");
            if (p.length < 6 || !p[0].equals(e.name())) continue;
            try {
                return Long.parseLong(p[field]);
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    /** Each element has its own level, XP and skill points. */
    public static int level(Element e) { return (int) per(e, 1, 1); }
    public static long xpInto(Element e) { return per(e, 2, 0); }
    public static long xpNeed(Element e) { return per(e, 3, 1); }
    public static int points(Element e) { return (int) per(e, 4, 0); }
    public static int totalPoints(Element e) { return (int) per(e, 5, 0); }

    /** Points to spend across every element. */
    public static int points() {
        int n = 0;
        for (Element e : elements()) n += points(e);
        return n;
    }

    public static int level() {
        return state == null ? 1 : state.level();
    }

    /** The element chosen first (the server lists it first), or null. */
    public static Element first() {
        List<Element> all = elements();
        return all.isEmpty() ? null : all.get(0);
    }

    /** True if the player may choose another element now (none yet, or more earned than chosen). */
    public static boolean canChoose() {
        return state != null && !state.removed() && state.elements().size() < Math.max(1, state.slots())
                && state.elements().size() < Element.values().length;
    }

    /** The sub-element a tree move needs that the player doesn't have, or null. */
    public static String blocked(SkillTree.Node n) {
        if (state == null || n.move == null) return null;
        Map<String, String> b = state.blocked();
        return b.get(n.move);
    }

    public static boolean onWheel(String move) {
        for (String n : ClientWheel.names) if (n.equalsIgnoreCase(move)) return true;
        return false;
    }

    /** Why the next rank of this node can't be bought (the same rules the server checks), or null. */
    public static String whyNot(SkillTree.Node n) {
        if (state == null) return "Loading...";
        if (!state.leveling()) return "Levels are turned off on this server: every move is already unlocked.";
        if (!hasElement(n.element)) return "This isn't your element.";
        if (n.dual) {
            if (n.kind == SkillTree.Kind.ROOT) return "This opens when you beat your first Avatar spirit.";
            if (first() != n.element) return "Dual bending grows on your starting element's tree.";
            if (!dualUnlocked()) return "Beat an Avatar spirit to open dual bending.";
            if (n.partner != null && !hasElement(n.partner)) return "You need to take on " + n.partner.displayName + " first.";
        }
        int r = rank(n);
        if (r >= n.maxRank) return "Already at the highest rank.";
        if (n.prev != null && rank(n.prev) < 1) return "Unlock " + label(n.prev) + " first.";
        String sub = blocked(n);
        if (sub != null) return "Needs " + sub + " bending, which an admin grants.";
        if (points(n.element) < 1) return "No skill points left. You get " + SkillTree.POINTS_PER_LEVEL + " every " + n.element.displayName + " level.";
        return null;
    }

    public static String label(SkillTree.Node n) {
        return n.isMove() ? n.move : n.boost.title + " boost";
    }
}
