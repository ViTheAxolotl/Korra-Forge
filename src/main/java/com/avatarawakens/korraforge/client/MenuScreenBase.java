package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.net.MenuMessages;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * The base of the bending menu screens (0.13.0): custom-drawn buttons, a notice line, and popups that sit on top of the
 * page with their own buttons (Confirm / Cancel...). Esc closes a popup first, then goes back a page.
 */
public abstract class MenuScreenBase extends Screen {
    public static final int TEXT = 0xFFE8F0F4, MUTED = 0xFF9AB0BC, DIM = 0xFF5E7280, GOLD = 0xFFF0C050, GREEN = 0xFF6EDC7A,
            RED = 0xFFFF6B6B, EDGE = 0xFF3A5568;

    protected final Screen parent;
    protected final List<Btn> buttons = new ArrayList<>();
    protected Popup popup;
    private String notice = "";
    private long noticeAt;

    protected MenuScreenBase(Component title, Screen parent) {
        super(title);
        this.parent = parent;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        buttons.clear();
        layout();
        if (popup != null) popup.layout();
    }

    /** Place the page's buttons (called on open and on resize). */
    protected abstract void layout();

    /** Draw the page itself (under its buttons and any popup). */
    protected abstract void drawPage(GuiGraphics g, int mouseX, int mouseY, float partialTick);

    /** A click on the page that no button took. */
    protected boolean clickPage(double mx, double my, int button) {
        return false;
    }

    /** New menu state from the server: re-place buttons and refresh any popup. */
    public void onState(MenuMessages.MenuState s) {
        if (s.notice() != null && !s.notice().isEmpty()) {
            notice = tc(s.notice());
            noticeAt = System.currentTimeMillis();
        }
        rebuild();
    }

    public void onInfo(MenuMessages.MoveInfo info) {
        rebuild();
    }

    /** Re-place everything, keeping the popup open (it rebuilds itself from the new state). */
    protected void rebuild() {
        buttons.clear();
        layout();
        if (popup != null) {
            Popup fresh = popup.rebuild != null ? popup.rebuild.get() : popup;
            if (fresh != null && fresh != popup) fresh.scroll = popup.scroll;
            popup = fresh;
            if (popup != null) popup.layout();
        }
    }

    protected void openPopup(Popup p) {
        popup = p;
        if (p != null) p.layout();
    }

    protected void closePopup() {
        popup = null;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        boolean blocked = popup != null;
        int mx = blocked ? -1000 : mouseX, my = blocked ? -1000 : mouseY;
        drawPage(g, mx, my, partialTick);
        g.pose().pushPose();
        g.pose().translate(0, 0, overlayZ());
        for (Btn b : buttons) b.draw(g, mx, my);
        if (!notice.isEmpty() && System.currentTimeMillis() - noticeAt < 4000) {
            int w = font.width(notice) + 12;
            int x = width / 2 - w / 2, y = height - 22;
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            g.fill(x, y, x + w, y + 14, 0xE0101820);
            g.fill(x, y + 13, x + w, y + 14, GOLD);
            g.drawString(font, notice, x + 6, y + 3, TEXT, false);
            g.pose().popPose();
        }
        for (Btn b : buttons) if (!blocked && b.hit(mouseX, mouseY) && b.tooltip != null) {
            g.renderComponentTooltip(font, b.tooltip, mouseX, mouseY);
        }
        g.pose().popPose();
        if (popup != null) popup.draw(g, mouseX, mouseY);
    }

    /** How far in front of the page the buttons, notice and tooltips are drawn (raised where the page has icons). */
    protected int overlayZ() {
        return 0;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (popup != null) {
            popup.click(mx, my, button);
            return true;
        }
        for (Btn b : new ArrayList<>(buttons)) {
            if (b.enabled && b.hit(mx, my) && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                playClick();
                b.action.run();
                return true;
            }
        }
        if (clickPage(mx, my, button)) return true;
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (popup != null) {
            popup.scrollBy(delta);
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            // Esc closes the whole menu, back to the game. (Back buttons and Cancel step back one page.)
            if (minecraft != null) minecraft.setScreen(null);
            return true;
        }
        // The inventory key closes the menu too, like a chest.
        if (popup == null && minecraft != null && minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            minecraft.setScreen(null);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(parent);
    }

    private static final java.util.Set<String> SMALL = java.util.Set.of("a", "an", "the", "and", "or", "of", "to", "in", "on", "at", "for", "by", "with", "from", "as", "per");

    /**
     * Title Case for menu text: every word starts with a capital, except small words (to, of, the...) that aren't
     * first. Letters already in capitals stay (XP, RockShard). Move descriptions don't go through this.
     */
    public static String tc(String s) {
        if (s == null || s.isEmpty()) return s;
        StringBuilder out = new StringBuilder(s.length());
        boolean first = true;
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (!Character.isLetter(c)) {
                out.append(c);
                i++;
                continue;
            }
            int j = i;
            while (j < s.length() && Character.isLetter(s.charAt(j))) j++;
            String word = s.substring(i, j);
            char before = i == 0 ? ' ' : s.charAt(i - 1);
            boolean afterSpace = before == ' ' || before == '(' || before == '-' || before == '/' || before == '+';
            // Pairs like on/off are always both capitalised (On/Off).
            boolean paired = before == '/' || (j < s.length() && s.charAt(j) == '/');
            if (afterSpace && (first || paired || !SMALL.contains(word.toLowerCase(java.util.Locale.ROOT)))) {
                word = Character.toUpperCase(word.charAt(0)) + word.substring(1);
            }
            out.append(word);
            first = false;
            i = j;
        }
        return out.toString();
    }

    public static void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    protected void text(GuiGraphics g, String s, int x, int y, int color) {
        g.drawString(font, tc(s), x, y, color, true);
    }

    protected void centred(GuiGraphics g, String s, int cx, int y, int color) {
        s = tc(s);
        g.drawString(font, s, cx - font.width(s) / 2, y, color, true);
    }

    protected Btn button(int x, int y, int w, int h, String label, int color, Runnable action) {
        Btn b = new Btn(x, y, w, h, label, color, action);
        buttons.add(b);
        return b;
    }

    // ---- buttons ----

    /** A flat button with an optional icon. Disabled buttons are greyed out and can't be clicked. */
    public class Btn {
        public int x, y, w, h;
        public String label;
        public int color;
        public boolean enabled = true;
        public boolean selected;
        public ItemStack icon = ItemStack.EMPTY;
        /** Icon size (1 = 16 px). A button with no label shows its icon centred at this size. */
        public float iconScale = 1;
        public List<Component> tooltip;
        public final Runnable action;

        Btn(int x, int y, int w, int h, String label, int color, Runnable action) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.label = tc(label);
            this.color = color;
            this.action = action;
        }

        public Btn icon(ItemStack stack) {
            icon = stack;
            return this;
        }

        public Btn enabled(boolean on) {
            enabled = on;
            return this;
        }

        public Btn tip(String... lines) {
            tooltip = new ArrayList<>();
            for (String l : lines) tooltip.add(Component.literal(tc(l)));
            return this;
        }

        boolean hit(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }

        void draw(GuiGraphics g, int mx, int my) {
            boolean hover = enabled && hit(mx, my);
            int rgb = color & 0xFFFFFF;
            int border = !enabled ? 0xFF3A4048 : hover || selected ? 0xFF000000 | Draw.mix(rgb, 0xFFFFFF, 0.35f) : 0xFF000000 | rgb;
            int fill = !enabled ? 0xF0181C20 : hover ? 0xF0000000 | Draw.mix(rgb, 0x101820, 0.55f) : 0xF0000000 | Draw.mix(rgb, 0x101820, 0.78f);
            g.fill(x, y, x + w, y + h, border);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
            int tx = x + w / 2;
            int textW = font.width(label);
            if (!icon.isEmpty() && label.isEmpty()) {
                g.pose().pushPose();
                g.pose().translate(x + w / 2f, y + h / 2f, 0);
                g.pose().scale(iconScale, iconScale, 1);
                g.renderItem(icon, -8, -8);
                g.pose().popPose();
            } else if (!icon.isEmpty()) {
                int total = 16 + (label.isEmpty() ? 0 : 3 + textW);
                int ix = x + (w - total) / 2;
                g.renderItem(icon, ix, y + (h - 16) / 2);
                tx = ix + 19 + textW / 2;
            }
            if (!label.isEmpty()) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.drawString(font, label, tx - textW / 2, y + (h - 8) / 2, enabled ? TEXT : DIM, enabled);
                g.pose().popPose();
            }
        }
    }

    // ---- popups ----

    /** A box over the page: a title (with an icon), lines of text, and buttons along the bottom. */
    public class Popup {
        private record Line(FormattedCharSequence text, String plain, int color, int indent, boolean right, String rightText, int rightColor) {}

        /** A table row: each cell drawn at its own x (from the popup's left text edge). */
        private record Cells(String[] text, int[] x, int[] color) {}

        private final List<Cells> cells = new ArrayList<>();

        private final String title;
        private final int titleColor;
        private final ItemStack icon;
        private final String subtitle;
        private final int subtitleColor;
        private final List<Object[]> pending = new ArrayList<>();
        private final List<Line> lines = new ArrayList<>();
        final List<Btn> popButtons = new ArrayList<>();
        private final List<Object[]> pendingButtons = new ArrayList<>();
        /** Builds this popup again from fresh state (after a purchase, or when move details arrive). */
        java.util.function.Supplier<Popup> rebuild;
        int scroll;
        private int x0, y0, w, h, contentTop, contentH, fullH;
        private int border = EDGE;

        public Popup(String title, int titleColor, ItemStack icon, String subtitle, int subtitleColor) {
            this.title = tc(title);
            this.titleColor = titleColor;
            this.icon = icon == null ? ItemStack.EMPTY : icon;
            this.subtitle = tc(subtitle);
            this.subtitleColor = subtitleColor;
        }

        public Popup border(int argb) {
            border = argb;
            return this;
        }

        public Popup rebuildWith(java.util.function.Supplier<Popup> supplier) {
            rebuild = supplier;
            return this;
        }

        /** Wrapped text, in Title Case. */
        public Popup text(String s, int color) {
            pending.add(new Object[]{"text", tc(s), color, 0});
            return this;
        }

        /**
         * Wrapped text kept as written (move descriptions and how to use them), except a short label before a colon
         * at the start, which is a title: "Starter attack: kick..." becomes "Starter Attack: kick...".
         */
        public Popup para(String s, int color) {
            int colon = s.indexOf(": ");
            if (colon > 0 && colon <= 30 && s.substring(0, colon).split(" ").length <= 4) {
                s = tc(s.substring(0, colon)) + s.substring(colon);
            }
            pending.add(new Object[]{"text", s, color, 0});
            return this;
        }

        public Popup indented(String s, int color) {
            pending.add(new Object[]{"text", tc(s), color, 8});
            return this;
        }

        public Popup header(String s) {
            pending.add(new Object[]{"gap"});
            pending.add(new Object[]{"text", tc(s), GOLD, 0});
            return this;
        }

        public Popup gap() {
            pending.add(new Object[]{"gap"});
            return this;
        }

        /** A label on the left and a value on the right of the same line. */
        /** A stats table row: name, value now, and (if it changes) the value at the next rank and the difference. */
        public Popup stat(String label, String now, String next, String change) {
            pending.add(new Object[]{"stat", tc(label), tc(now), next == null ? "" : tc(next), change == null ? "" : tc(change)});
            return this;
        }

        /** A plain table row: the columns line up across every row() of this popup. */
        public Popup row(String[] texts, int[] colors) {
            pending.add(new Object[]{"row", texts, colors});
            return this;
        }

        /** Column titles over the stats rows. */
        public Popup statHeader(String title, String nowTitle, String nextTitle) {
            pending.add(new Object[]{"gap"});
            pending.add(new Object[]{"stathead", tc(title), tc(nowTitle), nextTitle == null ? "" : tc(nextTitle)});
            return this;
        }

        public Popup pair(String label, int labelColor, String value, int valueColor) {
            pending.add(new Object[]{"pair", tc(label), labelColor, tc(value), valueColor});
            return this;
        }

        public Popup button(String label, int color, boolean enabled, Runnable action) {
            pendingButtons.add(new Object[]{label, color, enabled, action});
            return this;
        }

        void layout() {
            w = Math.min(320, width - 20);
            int inner = w - 16;
            lines.clear();
            cells.clear();
            // Column widths for stats rows (the header's titles count too).
            int labelW = 0, nowW = 0, nextW = 0;
            for (Object[] p : pending) {
                if (p[0].equals("stat") || p[0].equals("stathead")) {
                    labelW = Math.max(labelW, font.width((String) p[1]));
                    nowW = Math.max(nowW, font.width((String) p[2]));
                    nextW = Math.max(nextW, font.width((String) p[3]));
                }
            }
            // Column widths for plain table rows.
            int[] rowW = new int[8];
            for (Object[] p : pending) {
                if (!p[0].equals("row")) continue;
                String[] t = (String[]) p[1];
                for (int i = 0; i < t.length && i < rowW.length; i++) rowW[i] = Math.max(rowW[i], font.width(t[i]));
            }
            int rowGap = 8, rowTotal = 0;
            for (int wd : rowW) rowTotal += wd;
            int cols = 0;
            for (int wd : rowW) if (wd > 0) cols++;
            if (cols > 1) rowGap = Math.max(4, Math.min(14, (inner - rowTotal) / (cols - 1)));
            int arrowW = font.width("->");
            int colNow = labelW + 10, colArrow = colNow + nowW + 6, colNext = colArrow + arrowW + 6, colChange = colNext + nextW + 5;
            for (Object[] p : pending) {
                switch ((String) p[0]) {
                    case "gap" -> lines.add(new Line(FormattedCharSequence.EMPTY, "", 0, 0, false, null, 0));
                    case "text" -> {
                        int indent = (Integer) p[3];
                        for (FormattedCharSequence seq : font.split(FormattedText.of((String) p[1]), inner - indent)) {
                            lines.add(new Line(seq, null, (Integer) p[2], indent, false, null, 0));
                        }
                    }
                    case "pair" -> {
                        String label = (String) p[1], value = (String) p[3];
                        if (font.width(label) + font.width(value) + 8 <= inner) {
                            lines.add(new Line(FormattedCharSequence.forward(label, net.minecraft.network.chat.Style.EMPTY), label,
                                    (Integer) p[2], 0, true, value, (Integer) p[4]));
                        } else {
                            lines.add(new Line(FormattedCharSequence.forward(label, net.minecraft.network.chat.Style.EMPTY), label, (Integer) p[2], 0, false, null, 0));
                            for (FormattedCharSequence seq : font.split(FormattedText.of(value), inner - 8)) {
                                lines.add(new Line(seq, null, (Integer) p[4], 8, false, null, 0));
                            }
                        }
                    }
                    case "row" -> {
                        String[] t = (String[]) p[1];
                        int[] col = (int[]) p[2];
                        int[] xs = new int[t.length];
                        int[] cs = new int[t.length];
                        int x = 0;
                        for (int i = 0; i < t.length; i++) {
                            // the first column is left-aligned, the number columns are centred
                            xs[i] = i == 0 ? 0 : x + (rowW[i] - font.width(t[i])) / 2;
                            cs[i] = i < col.length ? col[i] : TEXT;
                            x += rowW[i] + rowGap;
                        }
                        lines.add(null);
                        cells.add(new Cells(t, xs, cs));
                    }
                    case "stathead" -> {
                        lines.add(null);
                        cells.add(new Cells(new String[]{(String) p[1], (String) p[2], ((String) p[3]).isEmpty() ? "" : (String) p[3]},
                                new int[]{0, colNow, colNext}, new int[]{GOLD, GOLD, GOLD}));
                    }
                    case "stat" -> {
                        String label = (String) p[1], now = (String) p[2], next = (String) p[3], change = (String) p[4];
                        boolean changes = !next.isEmpty();
                        int changeColor = 0xFF7FD08A;
                        if (!changes) {
                            lines.add(null);
                            cells.add(new Cells(new String[]{label, now}, new int[]{0, colNow}, new int[]{TEXT, MUTED}));
                        } else if (colChange + font.width("(" + change + ")") <= inner) {
                            lines.add(null);
                            cells.add(new Cells(new String[]{label, now, "->", next, "(" + change + ")"},
                                    new int[]{0, colNow, colArrow, colNext, colChange}, new int[]{TEXT, MUTED, DIM, GREEN, changeColor}));
                        } else {
                            // Too narrow for one line: the next-rank value goes underneath.
                            lines.add(null);
                            cells.add(new Cells(new String[]{label, now}, new int[]{0, colNow}, new int[]{TEXT, MUTED}));
                            lines.add(null);
                            cells.add(new Cells(new String[]{"->", next, "(" + change + ")"},
                                    new int[]{colNow, colNow + arrowW + 6, colNow + arrowW + 12 + font.width(next)}, new int[]{DIM, GREEN, changeColor}));
                        }
                    }
                    default -> { }
                }
            }
            int headH = subtitle == null || subtitle.isEmpty() ? 26 : 34;
            fullH = lines.size() * 10;
            int buttonsH = pendingButtons.isEmpty() ? 6 : 28;
            int maxContent = Math.max(30, height - 30 - headH - buttonsH);
            contentH = Math.min(fullH, maxContent);
            h = headH + contentH + buttonsH + 4;
            x0 = width / 2 - w / 2;
            y0 = height / 2 - h / 2;
            contentTop = y0 + headH;
            scroll = Math.max(0, Math.min(scroll, fullH - contentH));
            popButtons.clear();
            int n = pendingButtons.size();
            if (n > 0) {
                int gap = 6, bw = Math.min(110, (w - 16 - gap * (n - 1)) / n);
                int total = bw * n + gap * (n - 1);
                int bx = x0 + w / 2 - total / 2, by = y0 + h - 25;
                for (Object[] pb : pendingButtons) {
                    Btn b = new Btn(bx, by, bw, 18, (String) pb[0], (Integer) pb[1], (Runnable) pb[3]);
                    b.enabled = (Boolean) pb[2];
                    popButtons.add(b);
                    bx += bw + gap;
                }
            }
        }

        void scrollBy(double delta) {
            scroll = (int) Math.max(0, Math.min(fullH - contentH, scroll - delta * 12));
        }

        void click(double mx, double my, int button) {
            for (Btn b : popButtons) {
                if (b.enabled && b.hit(mx, my) && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                    playClick();
                    b.action.run();
                    return;
                }
            }
            // A click outside the popup closes it, like Cancel.
            if (mx < x0 || mx > x0 + w || my < y0 || my > y0 + h) closePopup();
        }

        void draw(GuiGraphics g, int mx, int my) {
            g.pose().pushPose();
            // Well in front of everything on the page (the skill tree's icons and its overlays).
            g.pose().translate(0, 0, 1200);
            g.fill(0, 0, width, height, 0x90000000);
            Draw.panel(g, x0, y0, x0 + w, y0 + h, border);
            // Title and subtitle centred, with the icon just left of them.
            int mid = x0 + w / 2;
            int titleW = font.width(title), subW = subtitle == null ? 0 : font.width(subtitle);
            if (!icon.isEmpty()) g.renderItem(icon, mid - Math.max(titleW, subW) / 2 - 22, y0 + 6);
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.drawString(font, title, mid - titleW / 2, y0 + 7, titleColor, true);
            if (subtitle != null && !subtitle.isEmpty()) g.drawString(font, subtitle, mid - subW / 2, y0 + 18, subtitleColor, false);
            g.pose().popPose();
            int sepY = contentTop - 4;
            g.fill(x0 + 6, sepY, x0 + w - 6, sepY + 1, 0x40FFFFFF);
            g.enableScissor(x0 + 2, contentTop, x0 + w - 2, contentTop + contentH);
            int y = contentTop - scroll;
            int cellNo = 0;
            for (Line l : lines) {
                if (l == null) {
                    Cells c = cells.get(cellNo++);
                    if (y + 10 >= contentTop && y <= contentTop + contentH) {
                        for (int i = 0; i < c.text.length; i++) g.drawString(font, c.text[i], x0 + 8 + c.x[i], y, c.color[i], false);
                    }
                    y += 10;
                    continue;
                }
                if (y + 10 >= contentTop && y <= contentTop + contentH) {
                    g.drawString(font, l.text, x0 + 8 + l.indent, y, l.color, false);
                    if (l.right) g.drawString(font, l.rightText, x0 + w - 8 - font.width(l.rightText), y, l.rightColor, false);
                }
                y += 10;
            }
            g.disableScissor();
            if (fullH > contentH) {
                // A thin scroll bar, and a hint.
                int barH = Math.max(10, contentH * contentH / fullH);
                int barY = contentTop + (contentH - barH) * scroll / Math.max(1, fullH - contentH);
                g.fill(x0 + w - 4, contentTop, x0 + w - 3, contentTop + contentH, 0x30FFFFFF);
                g.fill(x0 + w - 5, barY, x0 + w - 2, barY + barH, 0xA0FFFFFF);
            }
            for (Btn b : popButtons) b.draw(g, mx, my);
            g.pose().popPose();
        }
    }
}
