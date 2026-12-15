package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.core.BendingItem;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.MoveIcons;
import com.avatarawakens.korraforge.core.SkillTree;
import com.avatarawakens.korraforge.net.MenuMessages;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * An element's skill tree, drawn as its whirlpool: the root move in the centre and five currents curling outward. Drag
 * to move around, scroll to zoom. Click a bubble to see what it does (a move's description, how to use it, its numbers
 * now and at the next rank; a boost's effect) and confirm or cancel spending a point on it.
 */
public class SkillTreeScreen extends MenuScreenBase {
    /** Tree units to GUI pixels at zoom 1. */
    private static final float UNIT = 0.38f;
    private static final int TOP_BAR = 26;

    private final Element element;
    private final SkillTree.Tree tree;
    /** The side tree of mixed moves for a starting element (null for Chi); only the parts the player has opened are shown. */
    private final SkillTree.Tree dual;
    private float zoom = -1;
    private float panX, panY;
    private boolean dragging;
    private double dragDist;
    private SkillTree.Node popupNode;
    private boolean milestonesOpen = true;

    public SkillTreeScreen(Screen parent, Element element) {
        super(Component.literal(element.displayName + " Skill Tree"), parent);
        this.element = element;
        this.tree = SkillTree.of(element);
        this.dual = SkillTree.dualOf(element);
    }

    /** Everything drawn on the page: the whirlpool, and the dual tree's opened nodes beside it. */
    private List<SkillTree.Node> allNodes() {
        List<SkillTree.Node> out = new ArrayList<>(tree.nodes);
        if (dual != null) for (SkillTree.Node n : dual.nodes) if (ClientMenu.dualVisible(n)) out.add(n);
        return out;
    }

    private List<SkillTree.Current> allCurrents() {
        List<SkillTree.Current> out = new ArrayList<>(tree.currents);
        if (dual != null) for (SkillTree.Current c : dual.currents) if (!c.nodes().isEmpty() && ClientMenu.dualVisible(c.nodes().get(0))) out.add(c);
        return out;
    }

    private boolean dualOpen() { return dual != null && ClientMenu.dualVisible(dual.root); }

    /** Pan and zoom over to the dual tree, which sits off to the right of the whirlpool. */
    private void focusDual() {
        if (!dualOpen()) return;
        float avail = Math.min(width, height - TOP_BAR) / 2f - 14;
        zoom = (float) Math.max(0.35, Math.min(1.8, avail / (400 * UNIT)));
        panX = (float) -dual.root.x * UNIT * zoom;
        panY = 0;
    }

    private int color() {
        return BendingMenuScreen.elementColor(element);
    }

    @Override
    protected void layout() {
        if (zoom < 0) fit();
        int x = 6;
        button(x, 4, 46, 18, "Back", 0x707880, this::onClose).icon(new ItemStack(BendingItem.MENU_BACK.get()));
        MenuMessages.MenuState s = ClientMenu.state;
        int right = width - 6;
        int w = 66;
        Btn reset = button(right - w, 4, w, 18, "Reset", 0xB03838, () -> openPopup(respecPopup()));
        reset.enabled(s != null && s.ranks().keySet().stream().anyMatch(k -> !k.startsWith("+"))).tip("Reset your skill tree and get", "every point back to spend again.");
        right -= w + 4;
        Btn wheel = button(right - 18, 4, 18, 18, "", 0x4FA8D8, () -> minecraft.setScreen(new WheelEditScreen(this)));
        wheel.icon(new ItemStack(BendingItem.MENU_WHEEL.get())).tip("Arrange your move wheel");
        right -= 22;
        if (s != null && !s.combos().isEmpty()) {
            button(right - 18, 4, 18, 18, "", GOLD & 0xFFFFFF, () -> openPopup(combosPopup()))
                    .icon(new ItemStack(Items.KNOWLEDGE_BOOK)).tip("Combos");
            right -= 22;
        }
        button(right - 18, 4, 18, 18, "", 0x6E7E8A, () -> fit()).icon(new ItemStack(Items.COMPASS)).tip("Center the tree");
        right -= 22;
        if (dualOpen()) {
            button(right - 18, 4, 18, 18, "", 0xB070E0, this::focusDual).icon(new ItemStack(Items.AMETHYST_SHARD))
                    .tip("Dual Bending", "Jump to your tree of mixed moves.");
            right -= 22;
        }
        button(right - 18, 4, 18, 18, "", 0x58B868, () -> {
            ClientMenu.stats = null;
            ClientMenu.send(MenuMessages.MenuAction.STATS, element.name());
            openPopup(statsPopup().rebuildWith(this::statsPopup));
        }).icon(new ItemStack(Items.SPYGLASS)).tip("Stat Bonuses", "Everything boosting your " + element.displayName + " moves right now.");
        // Milestones panel toggle (bottom left).
        button(6, height - 20, 18, 14, milestonesOpen ? "-" : "+", 0xC09030, () -> {
            milestonesOpen = !milestonesOpen;
            rebuild();
        }).tip(milestonesOpen ? "Hide milestones" : "Show milestones");
    }

    /** Zoom and centre so the whole whirlpool fits under the top bar. */
    private void fit() {
        double extent = 1;
        if (tree != null) {
            for (SkillTree.Node n : tree.nodes) extent = Math.max(extent, Math.max(Math.abs(n.x), Math.abs(n.y)));
            for (SkillTree.Current c : tree.currents) extent = Math.max(extent, Math.max(Math.abs(c.labelX()), Math.abs(c.labelY())));
        }
        float avail = Math.min(width, height - TOP_BAR) / 2f - 14;
        zoom = (float) Math.max(0.35, Math.min(1.8, avail / ((extent + 30) * UNIT)));
        panX = 0;
        panY = 0;
    }

    private float cx() { return width / 2f + panX; }

    private float cy() { return TOP_BAR + (height - TOP_BAR) / 2f + panY; }

    private float sx(SkillTree.Node n) { return cx() + (float) n.x * UNIT * zoom; }

    private float sy(SkillTree.Node n) { return cy() + (float) n.y * UNIT * zoom; }

    private float moveHalf(SkillTree.Node n) {
        return (n.kind == SkillTree.Kind.ROOT ? 15 : 12) * zoom;
    }

    private float boostR() { return 9 * zoom; }

    private SkillTree.Node nodeAt(double mx, double my) {
        if (tree == null || my < TOP_BAR) return null;
        for (SkillTree.Node n : allNodes()) {
            float x = sx(n), y = sy(n);
            if (n.isMove()) {
                float h = moveHalf(n) + 2;
                if (mx >= x - h && mx <= x + h && my >= y - h && my <= y + h) return n;
            } else {
                float r = boostR() + 2;
                if ((mx - x) * (mx - x) + (my - y) * (my - y) <= r * r) return n;
            }
        }
        return null;
    }

    // ---- drawing ----

    @Override
    protected void drawPage(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        MenuMessages.MenuState s = ClientMenu.state;
        if (tree == null) {
            centred(g, "No skill tree for " + element.displayName + ".", width / 2, height / 2, MUTED);
            return;
        }
        // Faint whirlpool rings. The tree is drawn at the normal depth; the top bar, the milestones panel and the
        // buttons are drawn in front of it (overlayZ), so its icons never show through them.
        g.enableScissor(0, TOP_BAR, width, height);
        int rgb = color();
        for (int r = 130; r < 1500; r += 105) {
            float rr = r * UNIT * zoom;
            Draw.ring(g, cx(), cy(), rr - 0.6f, rr + 0.6f, 0x20000000 | Draw.mix(rgb, 0x101820, 0.4f));
        }
        // Lines along each current: lit once the node they lead to is unlocked.
        float lw = Math.max(1.2f, 2.2f * zoom);
        for (SkillTree.Current c : allCurrents()) {
            for (SkillTree.Node n : c.nodes()) {
                if (n.prev == null) continue;
                boolean lit = ClientMenu.rank(n) > 0;
                int col = lit ? 0xFF000000 | c.rgb() : 0xFF2A3640;
                Draw.line(g, sx(n.prev), sy(n.prev), sx(n), sy(n), lw, col);
            }
        }
        // Current names past the end of each arm.
        for (SkillTree.Current c : allCurrents()) {
            float lx = cx() + (float) c.labelX() * UNIT * zoom, ly = cy() + (float) c.labelY() * UNIT * zoom;
            String name = c.name().toUpperCase();
            int tw = font.width(name);
            g.pose().pushPose();
            g.pose().translate(lx, ly, 0);
            float sc = Math.max(0.6f, Math.min(1f, zoom));
            g.pose().scale(sc, sc, 1);
            g.fill(-tw / 2 - 5, -6, tw / 2 + 5, 6, 0xFF000000 | c.rgb());
            g.drawString(font, name, -tw / 2, -4, 0xFF06141C, false);
            g.pose().popPose();
        }
        SkillTree.Node hover = popup == null ? nodeAt(mouseX, mouseY) : null;
        // Node shapes first, then their icons (icons draw above shapes).
        List<SkillTree.Node> shown = allNodes();
        for (SkillTree.Node n : shown) drawShape(g, n, n == hover);
        for (SkillTree.Node n : shown) drawIcon(g, n, n == hover);
        if (dualOpen()) {
            String t = "DUAL BENDING";
            g.drawString(font, t, (int) (cx() + dual.root.x * UNIT * zoom - font.width(t) / 2f), (int) (cy() + 235 * UNIT * zoom), 0xFFB070E0, false);
        }
        g.disableScissor();
        g.pose().pushPose();
        g.pose().translate(0, 0, overlayZ());
        drawTopBar(g, s);
        if (milestonesOpen) drawMilestones(g, s);
        else g.drawString(font, "Milestones", 28, height - 17, GOLD, true);
        String help = tc("Drag to move  -  Scroll to zoom  -  Click a bubble");
        g.drawString(font, help, width - 6 - font.width(help), height - 12, DIM, false);
        if (hover != null) g.renderComponentTooltip(font, tooltip(hover), mouseX, mouseY);
        g.pose().popPose();
    }

    /** The tree's icons sit up to about z 400: the panels and buttons go in front of them. */
    @Override
    protected int overlayZ() {
        return 500;
    }

    private int curColor(SkillTree.Node n) {
        if (n.current < 0) return n.dual ? SkillTree.elementRgb(n.element) : 0xE9F6FB;
        if (n.dual) return dual.currents.get(n.current).rgb();
        return tree.currents.get(n.current).rgb();
    }

    /** Can be bought right now (shown brighter). */
    private boolean buyable(SkillTree.Node n) {
        return ClientMenu.whyNot(n) == null;
    }

    private void drawShape(GuiGraphics g, SkillTree.Node n, boolean hover) {
        float x = sx(n), y = sy(n);
        int rank = ClientMenu.rank(n);
        boolean owned = rank > 0;
        boolean reachable = n.prev == null || ClientMenu.rank(n.prev) > 0;
        boolean blocked = ClientMenu.blocked(n) != null;
        int col = curColor(n);
        int gold = 0xFFF0C050;
        if (n.isMove()) {
            float h = moveHalf(n);
            if (hover) h += 1.5f * zoom;
            int border = blocked ? 0xFF803838 : owned ? 0xFF000000 | col : reachable ? 0xFF000000 | Draw.mix(col, 0x101820, 0.45f) : 0xFF3A4650;
            int fill = owned ? 0xFF000000 | Draw.mix(col, 0x0A141C, 0.78f) : 0xFF0A1218;
            float t = Math.max(1.2f, 2.2f * zoom);
            if (n.capstone || n.kind == SkillTree.Kind.ROOT) {
                float o = 3 * zoom;
                Draw.box(g, x - h - o, y - h - o, x + h + o, y + h + o, n.kind == SkillTree.Kind.ROOT ? 0xFFE9F6FB : owned ? gold : 0xFF8A7030);
            }
            Draw.frame(g, x - h, y - h, x + h, y + h, t, fill, border);
            if (!owned && reachable && buyable(n)) {
                // Ready to buy: a soft pulse.
                float p = (float) (0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 250.0));
                int a = (int) (60 + 80 * p);
                Draw.outline(g, x - h - 2f, y - h - 2f, x + h + 2f, y + h + 2f, 1.2f, (a << 24) | 0xF0C050);
            }
        } else {
            float r = boostR() + (hover ? 1.5f * zoom : 0);
            int ringCol = owned ? gold : reachable ? 0xFFA08030 : 0xFF4A4430;
            if (!owned && reachable && buyable(n)) {
                // Ready to buy: the gold ring itself gently pulses (no extra circle around it).
                float p = (float) (0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 250.0));
                ringCol = 0xFF000000 | Draw.mix(0xA08030, 0xF0C050, p);
            }
            Draw.disc(g, x, y, r, owned ? 0xFF302814 : 0xFF141208);
            Draw.ring(g, x, y, r - Math.max(1.2f, 2f * zoom), r, ringCol);
        }
    }

    private void drawIcon(GuiGraphics g, SkillTree.Node n, boolean hover) {
        float x = sx(n), y = sy(n);
        Item icon = n.dual && n.kind == SkillTree.Kind.ROOT ? BendingItem.forElement(n.element)
                : n.isMove() ? MoveIcons.lookup(n.move) : MoveIcons.boost(n.boost);
        boolean owned = ClientMenu.rank(n) > 0;
        boolean reachable = n.prev == null || ClientMenu.rank(n.prev) > 0;
        float sc = n.isMove() ? (n.kind == SkillTree.Kind.ROOT ? 1.4f : 1.1f) * zoom : 0.6f * zoom;
        if (hover) sc *= 1.1f;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(sc, sc, 1);
        if (icon != null) g.renderItem(new ItemStack(icon), -8, -8);
        else if (n.isMove()) g.drawString(font, n.move.substring(0, Math.min(2, n.move.length())), -6, -4, TEXT, false);
        g.pose().popPose();
        // 2.18.8: the Move 1-10 key for this move, in the corner of its bubble (nothing when it has none).
        String key = owned && n.isMove() ? ClientSetup.moveKeyLabel(n.move) : null;
        if (key != null) {
            float h = moveHalf(n);
            int kw = font.width(key);
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            int kx = (int) (x + h) - kw - 1, ky = (int) (y + h) - 8;
            g.fill(kx - 2, ky - 1, kx + kw + 1, ky + 9, 0xD0101418);
            g.drawString(font, key, kx, ky, 0xFFF0C050, false);
            g.pose().popPose();
        }
        if (!owned) {
            // Not unlocked yet: dim the icon (darker when it can't be reached yet), in the bubble's own shape so
            // nothing pokes past a round border.
            int shade = reachable ? 0x60000000 : 0xA0000000;
            g.pose().pushPose();
            g.pose().translate(0, 0, 250);
            if (n.isMove()) {
                float h = moveHalf(n) - Math.max(1.2f, 2.2f * zoom);
                Draw.box(g, x - h, y - h, x + h, y + h, shade);
            } else {
                Draw.disc(g, x, y, boostR() - Math.max(1.2f, 2f * zoom), shade);
            }
            g.pose().popPose();
        }
    }

    private List<Component> tooltip(SkillTree.Node n) {
        List<Component> out = new ArrayList<>();
        int rank = ClientMenu.rank(n);
        boolean dualRoot = n.dual && n.kind == SkillTree.Kind.ROOT;
        out.add(Component.literal(tc(dualRoot ? "Dual Bending" : ClientMenu.label(n))).withStyle(s -> s.withColor(n.isMove() ? curColor(n) : 0xF0C050)));
        if (dualRoot) {
            out.add(Component.literal(tc(rank > 0 ? "Opened" : "Locked")).withStyle(s -> s.withColor(rank > 0 ? 0x9AB0BC : 0xFF6B6B)));
        } else if (n.isMove()) {
            out.add(Component.literal(tc(rank > 0 ? rankText(rank, n) : "Locked")).withStyle(s -> s.withColor(rank > 0 ? 0x9AB0BC : 0xFF6B6B)));
            if (n.capstone) out.add(Component.literal(tc("Capstone")).withStyle(s -> s.withColor(0xF0C050)));
            if (rank > 0 && ClientMenu.onWheel(n.move)) {
                String key = ClientSetup.moveKeyLabel(n.move);
                out.add(Component.literal(tc("On your move wheel") + (key == null ? "" : " (Key: " + key + ")")).withStyle(s -> s.withColor(0x4FA8D8)));
            }
        } else {
            out.add(Component.literal(tc(n.boost.perRank + " per rank (" + rank + " / " + n.maxRank + ")")).withStyle(s -> s.withColor(0x9AB0BC)));
        }
        String blocked = ClientMenu.blocked(n);
        if (blocked != null) out.add(Component.literal(tc("Needs " + blocked + " bending")).withStyle(s -> s.withColor(0xFF6B6B)));
        out.add(Component.literal(tc("Click for details")).withStyle(s -> s.withColor(0x5E7280)));
        return out;
    }

    private void drawTopBar(GuiGraphics g, MenuMessages.MenuState s) {
        g.fill(0, 0, width, TOP_BAR, 0xE80C1218);
        g.fill(0, TOP_BAR - 1, width, TOP_BAR, 0xFF000000 | color());
        String title = tc(element.displayName + "  -  " + tree.title);
        int tx = 58;
        g.drawString(font, title, tx, 6, 0xFF000000 | color(), true);
        if (s != null) {
            int pointsLeft = ClientMenu.points(element);
            String sub = tc("Level " + ClientMenu.level(element) + (s.leveling() ? "" : "  (levels are off on this server)"));
            g.drawString(font, sub, tx, 16, MUTED, false);
            // Points left to spend, big in the top middle.
            String pts = tc(pointsLeft + " point" + (pointsLeft == 1 ? "" : "s") + " to spend");
            g.pose().pushPose();
            g.pose().translate(width / 2f, 7, 0);
            g.pose().scale(1.5f, 1.5f, 1);
            g.drawString(font, pts, -font.width(pts) / 2, 0, pointsLeft > 0 ? GOLD : MUTED, true);
            g.pose().popPose();
        }
    }

    /** The every-5-levels milestones: what they give, what you have, and when the next one is. */
    private void drawMilestones(GuiGraphics g, MenuMessages.MenuState s) {
        int level = s == null ? 1 : ClientMenu.level(element);
        List<String> lines = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        lines.add("Every 5 levels, all your moves get:");
        colors.add(TEXT);
        lines.add("  +10% damage, -3% cooldown");
        colors.add(GREEN);
        lines.add("  (+5% / -1.5% after level 50)");
        colors.add(DIM);
        double dmg = SkillTree.milestoneFactor(level, "Damage"), cd = SkillTree.milestoneFactor(level, "Cooldown");
        int m = SkillTree.milestones(level);
        lines.add("You: " + m + " milestone" + (m == 1 ? "" : "s") + ", +" + SkillTree.trim((dmg - 1) * 100) + "% dmg, -"
                + SkillTree.trim((1 - cd) * 100) + "% cd");
        colors.add(MUTED);
        lines.add("Next at level " + SkillTree.nextMilestone(level));
        colors.add(GOLD);
        int w = 0;
        for (String l : lines) w = Math.max(w, font.width(tc(l)));
        w += 14;
        int h = 16 + lines.size() * 10;
        int x0 = 6, y1 = height - 24, y0 = y1 - h;
        Draw.panel(g, x0, y0, x0 + w, y1, 0xFFC09030);
        g.drawString(font, "Milestones", x0 + 7, y0 + 5, GOLD, true);
        int y = y0 + 16;
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(font, tc(lines.get(i)), x0 + 7, y, colors.get(i), false);
            y += 10;
        }
    }

    // ---- input ----

    @Override
    protected boolean clickPage(double mx, double my, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            dragging = true;
            dragDist = 0;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging && popup == null) {
            panX += (float) dx;
            panY += (float) dy;
            dragDist += Math.abs(dx) + Math.abs(dy);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragging && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            dragging = false;
            if (dragDist < 4 && popup == null) {
                SkillTree.Node n = nodeAt(mx, my);
                if (n != null) {
                    playClick();
                    openNode(n);
                }
            }
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (popup != null) return super.mouseScrolled(mx, my, delta);
        float old = zoom;
        zoom = (float) Math.max(0.35, Math.min(2.6, zoom * (delta > 0 ? 1.12 : 1 / 1.12)));
        // Zoom around the mouse.
        float k = zoom / old;
        float ox = (float) mx - width / 2f, oy = (float) my - (TOP_BAR + (height - TOP_BAR) / 2f);
        panX = ox - (ox - panX) * k;
        panY = oy - (oy - panY) * k;
        return true;
    }

    @Override
    public void onState(MenuMessages.MenuState s) {
        // Started over (or lost the element): back to the main page.
        if (!ClientMenu.hasElement(element)) {
            if (minecraft != null) minecraft.setScreen(parent);
            return;
        }
        super.onState(s);
        // A rank was bought: fetch the move's new numbers for the open popup.
        if (popup != null && popupNode != null && popupNode.isMove()) ClientMenu.send(MenuMessages.MenuAction.INFO, popupNode.move);
    }

    @Override
    protected void closePopup() {
        super.closePopup();
        popupNode = null;
    }

    // ---- popups ----

    private void openNode(SkillTree.Node n) {
        popupNode = n;
        if (n.dual && n.kind == SkillTree.Kind.ROOT) {
            openPopup(dualRootPopup());
            return;
        }
        if (n.isMove()) {
            ClientMenu.info = null;
            ClientMenu.send(MenuMessages.MenuAction.INFO, n.move);
        }
        openPopup(nodePopup(n));
    }

    /** The dual tree's own bubble: it is not bought, it opens with the first Avatar spirit's gift. */
    private Popup dualRootPopup() {
        Popup p = new Popup("Dual Bending", 0xFFB070E0, new ItemStack(Items.AMETHYST_SHARD), "Opened", MUTED).border(0xFFB070E0);
        p.para("Moves that mix two elements. Each branch grows when you take on that element, and you buy its moves with your " + element.displayName + " skill points.", TEXT);
        p.gap().text("Only your starting element's tree holds the dual moves.", DIM);
        p.button("Cancel", 0x707880, true, this::closePopup);
        return p;
    }

    private Popup nodePopup(SkillTree.Node n) {
        Popup p = n.isMove() ? movePopup(n) : boostPopup(n);
        return p.rebuildWith(() -> nodePopup(n));
    }

    private Popup movePopup(SkillTree.Node n) {
        MenuMessages.MenuState s = ClientMenu.state;
        int rank = ClientMenu.rank(n);
        int col = curColor(n);
        MenuMessages.MoveInfo info = ClientMenu.info != null && ClientMenu.info.name().equalsIgnoreCase(n.move) ? ClientMenu.info : null;
        String status = rank > 0 ? rankText(rank, n) : "Locked";
        if (n.capstone) status += "  -  Capstone";
        Item icon = MoveIcons.lookup(n.move);
        Popup p = new Popup(n.move, 0xFF000000 | col, icon == null ? ItemStack.EMPTY : new ItemStack(icon),
                status, rank > 0 ? MUTED : RED)
                .border(0xFF000000 | col);
        if (info == null) {
            p.text("Loading...", DIM);
        } else {
            if (!info.description().isBlank()) p.para(info.description(), TEXT);
            if (!info.instructions().isBlank()) p.header("How to use").para(info.instructions(), MUTED);
            List<String> stats = info.stats();
            if (!stats.isEmpty()) {
                boolean showNext = rank >= 1 && rank < n.maxRank;
                p.statHeader("Stats", rank < 1 ? "At rank 1" : "Now", showNext ? "Rank " + (rank + 1) : null);
                for (String line : stats) {
                    String[] parts = line.split("\\|", -1);
                    if (parts.length < 4) continue;
                    if (showNext) p.stat(parts[0], parts[1], parts[2], parts[3]);
                    else p.stat(parts[0], parts[1], null, null);
                }
            }
        }
        // Only say something more when it can't be bought (the button shows the cost).
        String why = ClientMenu.whyNot(n);
        if (why != null && rank < n.maxRank) p.gap().text(why, RED);
        boolean max = rank >= n.maxRank;
        String buy = rank < 1 ? "Unlock (1 pt)" : max ? "Max rank" : "Rank up (1 pt)";
        p.button(buy, 0x3FAF5A, why == null, () -> ClientMenu.send(MenuMessages.MenuAction.BUY, n.id));
        if (rank > 0 && ClientMenu.blocked(n) == null) {
            if (ClientMenu.onWheel(n.move)) {
                p.button("Off wheel", 0xC07030, true, () -> ClientMenu.send(MenuMessages.MenuAction.WHEEL_REMOVE, n.move));
            } else {
                boolean full = ClientWheel.names.size() >= 15;
                p.button(full ? "Wheel full" : "Add to wheel", 0x4FA8D8, !full, () -> ClientMenu.send(MenuMessages.MenuAction.WHEEL_ADD, n.move));
            }
        }
        p.button("Cancel", 0x707880, true, this::closePopup);
        return p;
    }

    /** The cost line, or why it can't be bought. */
    private void addBuyLine(Popup p, SkillTree.Node n, int rank) {
        MenuMessages.MenuState s = ClientMenu.state;
        String why = ClientMenu.whyNot(n);
        p.gap();
        if (why == null) {
            String what = n.isMove() ? (rank < 1 ? "Unlocking " + n.move : "Rank " + (rank + 1)) : "Rank " + (rank + 1);
            p.text(what + " costs 1 skill point. You have " + ClientMenu.points(element) + ".", GOLD);
        } else if (rank < n.maxRank) {
            p.text(why, RED);
        } else {
            p.text("This is at its highest rank.", GREEN);
        }
    }

    private Popup boostPopup(SkillTree.Node n) {
        int rank = ClientMenu.rank(n);
        SkillTree.Boost b = n.boost;
        Item icon = MoveIcons.boost(b);
        int totalNow = SkillTree.boostRanks(tree, b, ClientMenu::stored);
        Popup p = new Popup(b.title + " Boost", GOLD, icon == null ? ItemStack.EMPTY : new ItemStack(icon),
                rankText(rank, n), rank > 0 ? MUTED : RED)
                .border(0xFFC09030);
        p.text(b.explain(element.displayName), TEXT);
        p.gap();
        if (rank < n.maxRank) {
            p.pair("This bubble", MUTED, (rank == 0 ? "nothing" : b.total(rank)) + "  ->  " + b.total(rank + 1), GREEN);
            p.pair("All your " + b.title.toLowerCase() + " boosts", MUTED,
                    (totalNow == 0 ? "nothing" : b.total(totalNow)) + "  ->  " + b.total(totalNow + 1), GREEN);
        } else {
            p.pair("This bubble", MUTED, b.total(rank), GREEN);
            p.pair("All your " + b.title.toLowerCase() + " boosts", MUTED, b.total(totalNow), GREEN);
        }
        if (b == SkillTree.Boost.HEALING) p.text("Healing moves: Healing Waters, Purify, Restoring Mist, Aqua Ward, Mending Wave, Meditate.", DIM);
        if (b == SkillTree.Boost.CONTROL) p.text("Slows, holds and traps last longer (this adds to move durations).", DIM);
        addBuyLine(p, n, rank);
        p.button(rank < 1 ? "Unlock (1 pt)" : rank >= n.maxRank ? "Max rank" : "Rank up (1 pt)", 0x3FAF5A, ClientMenu.whyNot(n) == null,
                () -> ClientMenu.send(MenuMessages.MenuAction.BUY, n.id));
        p.button("Cancel", 0x707880, true, this::closePopup);
        return p;
    }

    private Popup respecPopup() {
        MenuMessages.MenuState s = ClientMenu.state;
        boolean free = s != null && (s.freeRespec() || s.creative());
        int have = s == null ? 0 : s.xpLevels();
        boolean can = free || have >= SkillTree.RESPEC_LEVELS;
        int spent = ClientMenu.totalPoints(element) - ClientMenu.points(element);
        Popup p = new Popup("Reset Skill Tree?", RED, new ItemStack(Items.EXPERIENCE_BOTTLE), "Get your points back to spend again", MUTED)
                .border(0xFFB03838)
                .text("All " + spent + " spent skill point" + (spent == 1 ? "" : "s") + " come back. Moves you no longer have unlocked are taken off your wheel.", TEXT)
                .gap();
        if (s != null && s.freeRespec()) p.text("This reset is free (a one-time gift for the new skill tree).", GREEN);
        else if (s != null && s.creative()) p.text("Free in creative mode.", GREEN);
        else p.text("Costs " + SkillTree.RESPEC_LEVELS + " XP levels. You have " + have + ".", can ? GOLD : RED);
        p.rebuildWith(this::respecPopup);
        p.button("Reset", 0xB03838, can, () -> {
            closePopup();
            ClientMenu.send(MenuMessages.MenuAction.RESPEC, element.name());
        });
        p.button("Cancel", 0x707880, true, this::closePopup);
        return p;
    }

    private Popup combosPopup() {
        MenuMessages.MenuState s = ClientMenu.state;
        Popup p = new Popup("Combos", GOLD, new ItemStack(Items.KNOWLEDGE_BOOK), "Do the steps with those moves on your wheel", MUTED)
                .border(0xFFC09030);
        if (s != null) for (String c : s.combos()) {
            String[] parts = c.split("\\|", 3);
            if (parts.length < 3) continue;
            int color;
            try {
                color = 0xFF000000 | Integer.parseInt(parts[1]);
            } catch (NumberFormatException e) {
                color = TEXT;
            }
            p.text(parts[0], color).para(parts[2], MUTED).gap();
        }
        p.button("Close", 0x707880, true, this::closePopup);
        return p;
    }

    /** Every bonus to this element's moves right now, by where it comes from (sent by the server). */
    private Popup statsPopup() {
        Popup p = new Popup("Stat Bonuses", GOLD, new ItemStack(Items.SPYGLASS), "", MUTED)
                .border(0xFF000000 | color());
        MenuMessages.StatSheet st = ClientMenu.stats;
        if (st == null || !st.element().equals(element.name())) {
            p.text("Loading...", MUTED);
        } else {
            p.row(new String[]{"Stat", "Tree", "Relics", "Artifact", "Events", "Total"}, new int[]{GOLD, GOLD, GOLD, GOLD, GOLD, GOLD});
            for (String r : st.rows()) {
                String[] c = r.split("\\|");
                if (c.length < 7) continue;
                boolean lower = c[6].equals("1");
                String[] t = new String[6];
                int[] col = new int[6];
                t[0] = c[0];
                col[0] = TEXT;
                for (int i = 1; i < 6; i++) {
                    t[i] = c[i];
                    boolean none = c[i].equals("-");
                    boolean up = c[i].startsWith("+");
                    col[i] = none ? DIM : (up != lower) ? (i == 5 ? GREEN : 0xFF9AD8A2) : 0xFFE07070;
                }
                p.row(t, col);
            }
            p.gap();
            for (String n : st.notes()) p.para(n, MUTED);
        }
        p.button("Close", 0x707880, true, this::closePopup);
        return p;
    }

    /** "Rank 3 / 5", or "Rank 6 (Scroll)" past the tree's limit. */
    static String rankText(int rank, SkillTree.Node n) {
        return rank > n.maxRank ? "Rank " + rank + " (Scroll)" : "Rank " + rank + " / " + n.maxRank;
    }
}
