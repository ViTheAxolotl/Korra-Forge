package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.net.Network;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraftforge.client.gui.overlay.ForgeGui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 2.19.0: the bending board, drawn by the client instead of the scoreboard sidebar. A panel on the right of the screen
 * listing every move on your wheel (in columns when there are more than fit), each with its slot or Move key, the
 * selected one highlighted, and moves on cooldown dimmed with a bar and the seconds left. Underneath: whether bending
 * is off or your bending item isn't in hand, and the F key hints.
 */
public final class BendingHud {
    private BendingHud() {}

    // ---- state from the server ----

    private static boolean show;
    private static boolean hints = true;
    /** Move name -> {cooldown end on the server's clock, end on our clock, full length in ms}. */
    private static final Map<String, long[]> COOLDOWNS = new HashMap<>();

    public static void apply(Network.BoardSync msg) {
        show = msg.show();
        hints = msg.hints();
        long now = Util.getMillis();
        Map<String, long[]> next = new HashMap<>();
        for (int i = 0; i < msg.moves().size(); i++) {
            String move = msg.moves().get(i);
            long until = msg.until().get(i), left = msg.remaining().get(i);
            long[] old = COOLDOWNS.get(move);
            // The same cooldown as before keeps its full length, so the bar keeps shrinking smoothly.
            if (old != null && old[0] == until) next.put(move, new long[]{until, now + left, old[2]});
            else next.put(move, new long[]{until, now + left, Math.max(1, left)});
        }
        COOLDOWNS.clear();
        COOLDOWNS.putAll(next);
    }

    /** Forget everything (leaving a world). */
    public static void reset() {
        show = false;
        hints = true;
        COOLDOWNS.clear();
    }

    // ---- look ----

    /**
     * Drawn at the normal GUI scale: Minecraft's pixel font only stays crisp at whole pixels, so the board is kept small
     * by a compact layout rather than by shrinking it.
     */
    private static final int ROW_H = 10;
    private static final int PAD = 3;
    private static final int MARGIN = 4;
    private static final int BG = 0xB80C1118;
    private static final int ROW_SELECTED = 0x38FFFFFF;
    private static final int BADGE = 0x60000000;
    private static final int TEXT_DIM = 0x8A93A0;
    private static final int TEXT_FAINT = 0x5C6470;

    public static void render(ForgeGui gui, GuiGraphics g, float partialTick, int sw, int sh) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            if (show) reset();
            return;
        }
        if (!show || ClientWheel.element.isEmpty() || mc.options.hideGui || mc.options.renderDebug) return;
        if (mc.screen instanceof WheelScreen) return;   // the wheel shows the same moves, bigger
        draw(mc, g, sw, sh);
    }

    private static void draw(Minecraft mc, GuiGraphics g, int sw, int sh) {
        Font font = mc.font;
        List<String> names = ClientWheel.names;
        int n = names.size();
        boolean on = ClientWheel.toggled;
        var hand = mc.player.getMainHandItem().getItem();
        boolean held = hand instanceof com.avatarawakens.korraforge.core.BendingItem
                || hand instanceof com.avatarawakens.korraforge.artifact.ArtifactItem;
        int accent = elementColor(ClientWheel.element);
        long now = Util.getMillis();

        // Header: the element, and a dot that's green when you can bend, yellow without your item, red when off.
        Component title = Component.literal(elementTitle(ClientWheel.element)).withStyle(Style.EMPTY.withBold(true));
        String count = n + "/" + ClientWheel.cap;

        // Footer lines (status, then the key hints).
        List<Component> footer = new ArrayList<>();
        if (!on) footer.add(Component.literal("Bending is off").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        else if (!held) footer.add(Component.literal("Hold your bending item").withStyle(ChatFormatting.YELLOW));
        if (hints) {
            String k = ClientSetup.WHEEL_KEY.isUnbound() ? "?" : ClientSetup.WHEEL_KEY.getTranslatedKeyMessage().getString();
            footer.add(hint(k, "Wheel", "Sh+" + k, "Menu"));
            footer.add(hint("Ctl+" + k, on ? "Turn off" : "Turn on", null, null));
        }

        // Rows and columns: as many rows as fit on screen, then another column.
        int headerH = 12;
        int footerH = footer.isEmpty() ? 0 : 3 + footer.size() * 9;
        int maxRows = Math.max(4, (sh - 2 * MARGIN - 2 * PAD - headerH - footerH) / ROW_H);
        int shown = Math.max(1, n);
        int cols = (shown + maxRows - 1) / maxRows;
        int rows = (shown + cols - 1) / cols;

        String[] badges = new String[n];
        int badgeW = font.width("00") - 2;
        int nameW = 0;
        for (int i = 0; i < n; i++) {
            String key = i < 10 ? ClientSetup.moveKeyLabel(i) : null;
            badges[i] = key != null ? key : String.valueOf(i + 1);
            badgeW = Math.max(badgeW, font.width(badges[i]));
            // Names aren't bold (the selected move has its highlight instead), so the board is only as wide as the
            // longest name and doesn't change width when you change move.
            nameW = Math.max(nameW, font.width(names.get(i)));
        }
        // While a move is on cooldown its badge shows the seconds left instead, so the badge fits "0.0" too.
        badgeW = Math.max(badgeW, font.width("0.0")) + 2;
        int colW = 3 + badgeW + 3 + Math.max(nameW, 40) + 3;
        if (n == 0) colW = font.width("Your wheel is empty") + 8;

        int width = cols * colW + (cols - 1) * 3;
        width = Math.max(width, font.width(title) + 12 + font.width(count));
        for (Component c : footer) width = Math.max(width, font.width(c));
        width += 2 * PAD;
        int height = 2 * PAD + headerH + rows * ROW_H + footerH;

        int x1 = sw - MARGIN, x0 = x1 - width;
        // A little above the middle of the screen (clear of the hotbar side), but below the corner icons other mods put there.
        int y0 = Math.max(MARGIN + 20, Math.min((int) (sh * 0.4f) - height / 2, sh - height - MARGIN));
        y0 = Math.max(MARGIN, y0);
        int y1 = y0 + height;

        // Panel: dark glass with a thin line of the element's colour along the top.
        g.fill(x0, y0, x1, y1, BG);
        g.fill(x0, y0, x1, y0 + 1, 0xFF000000 | accent);
        g.fill(x0, y1 - 1, x1, y1, 0x40000000 | accent);

        int tx = x0 + PAD, ty = y0 + PAD;
        int dot = !on ? 0xFFE04848 : !held ? 0xFFE8C040 : 0xFF50D070;
        g.fill(tx, ty + 2, tx + 4, ty + 6, dot);
        g.drawString(font, title, tx + 7, ty, 0xFF000000 | accent, false);
        g.drawString(font, count, x1 - PAD - font.width(count), ty, 0xFF000000 | TEXT_FAINT, false);
        g.fill(tx, ty + 9, x1 - PAD, ty + 10, 0x30FFFFFF);

        int listY = ty + headerH;
        if (n == 0) {
            g.drawString(font, "Your wheel is empty", tx + 2, listY + 2, 0xFF000000 | TEXT_DIM, false);
        }
        for (int i = 0; i < n; i++) {
            int col = i / rows, row = i % rows;
            int rx = tx + col * (colW + 3), ry = listY + row * ROW_H;
            int color = i < ClientWheel.colors.size() ? ClientWheel.colors.get(i) & 0xFFFFFF : 0xFFFFFF;
            boolean selected = i == ClientWheel.selected;
            long[] cd = COOLDOWNS.get(names.get(i));
            long left = cd == null ? 0 : cd[1] - now;
            boolean cooling = left > 0;

            if (selected) g.fill(rx, ry, rx + colW, ry + ROW_H - 1, ROW_SELECTED);
            // The element's colour as a strip on the left: solid for the selected move.
            g.fill(rx, ry, rx + (selected ? 2 : 1), ry + ROW_H - 1, (selected ? 0xFF000000 : 0x90000000) | color);

            int bx = rx + 3;
            g.fill(bx, ry, bx + badgeW, ry + ROW_H - 1, BADGE);
            boolean isKey = i < 10 && ClientSetup.moveKeyLabel(i) != null;
            String badge = badges[i];
            int badgeColor = isKey ? 0xFFE6E6E6 : 0xFF000000 | TEXT_FAINT;
            if (cooling) {
                badge = left >= 9_950 ? String.valueOf((left + 999) / 1000) : String.format(java.util.Locale.ROOT, "%.1f", left / 1000f);
                badgeColor = 0xFF000000 | Draw.mix(color, 0xFFFFFF, 0.35f);
            }
            g.drawString(font, badge, bx + (badgeW - font.width(badge)) / 2 + 1, ry + 1, badgeColor, false);

            int nx = bx + badgeW + 3;
            int nameColor = color;
            if (cooling || !on) nameColor = Draw.mix(color, 0x505860, 0.6f);
            if (selected && !cooling && on) nameColor = Draw.mix(color, 0xFFFFFF, 0.25f);
            g.drawString(font, names.get(i), nx, ry + 1, 0xFF000000 | nameColor, selected && !cooling && on);

            if (cooling) {
                float frac = Math.min(1f, left / (float) cd[2]);
                int barX1 = rx + colW - 1;
                int barW = barX1 - nx;
                g.fill(nx, ry + ROW_H - 1, barX1, ry + ROW_H, 0x40000000 | color);
                g.fill(nx, ry + ROW_H - 1, nx + Math.max(1, Math.round(barW * frac)), ry + ROW_H, 0xD0000000 | color);
            }
        }

        if (!footer.isEmpty()) {
            int fy = listY + rows * ROW_H + 1;
            g.fill(tx, fy, x1 - PAD, fy + 1, 0x30FFFFFF);
            fy += 3;
            for (Component c : footer) {
                g.drawString(font, c, tx, fy, 0xFFFFFFFF, false);
                fy += 9;
            }
        }
    }

    private static Component hint(String key1, String what1, String key2, String what2) {
        var c = Component.literal(key1).withStyle(ChatFormatting.WHITE)
                .append(Component.literal(" " + what1).withStyle(ChatFormatting.DARK_GRAY));
        if (key2 != null) {
            c.append(Component.literal("  " + key2).withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(" " + what2).withStyle(ChatFormatting.DARK_GRAY));
        }
        return c;
    }

    private static int elementColor(String element) {
        Element e = Element.fromName(element);
        Integer c = e == null ? null : e.color.getColor();
        return c == null ? 0xFFFFFF : c;
    }

    private static String elementTitle(String element) {
        Element e = Element.fromName(element);
        if (e == null) return "Bending";
        return e == Element.CHI ? "Chiblocking" : e.displayName + "bending";
    }
}
