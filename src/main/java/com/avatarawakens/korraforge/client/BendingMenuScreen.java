package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.core.BendingItem;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.SkillTree;
import com.avatarawakens.korraforge.net.MenuMessages;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/**
 * The bending menu's main page (Shift+F): your level and skill points, the five elements (choose one, or open your
 * skill tree), the move wheel, bending on/off and Start Over.
 */
public class BendingMenuScreen extends MenuScreenBase {
    private static final int W = 310, H = 226;

    public BendingMenuScreen() {
        super(Component.literal("Bending"), null);
    }

    private int left() { return width / 2 - W / 2; }

    private int top() { return height / 2 - H / 2; }

    static int elementColor(Element e) {
        Integer c = e.color.getColor();
        return c == null ? 0xFFFFFF : c;
    }

    static String benderName(Element e) {
        return e == Element.CHI ? "a Chiblocker" : (e == Element.AIR || e == Element.EARTH ? "an " : "a ") + e.displayName + "bender";
    }

    @Override
    protected void layout() {
        MenuMessages.MenuState s = ClientMenu.state;
        int x = left(), y = top();
        Element[] all = Element.values();
        boolean any = s != null && !s.elements().isEmpty();
        int tileW = 54, gap = 6;
        int rowX = width / 2 - (all.length * tileW + (all.length - 1) * gap) / 2;
        for (int i = 0; i < all.length; i++) {
            Element e = all[i];
            int bx = rowX + i * (tileW + gap), by = y + 66;
            boolean mine = ClientMenu.hasElement(e);
            Btn b;
            if (mine) {
                b = button(bx, by, tileW, 58, "", elementColor(e), () -> minecraft.setScreen(new SkillTreeScreen(this, e)));
                if (ClientMenu.elements().size() > 1) {
                    b.tip(e.displayName + " - Level " + ClientMenu.level(e), ClientMenu.xpInto(e) + " / " + ClientMenu.xpNeed(e) + " XP",
                            ClientMenu.points(e) + " skill point" + (ClientMenu.points(e) == 1 ? "" : "s") + " to spend", "Click to open its skill tree");
                } else {
                    b.tip(e.displayName + " - your element", "Click to open your skill tree");
                }
                b.selected = true;
            } else if (ClientMenu.canChoose()) {
                b = button(bx, by, tileW, 58, "", elementColor(e), () -> openPopup(choosePopup(e)));
                b.tip(e.displayName, any ? "Click to add " + e.displayName + " to your bending" : "Click to choose " + e.displayName);
            } else {
                b = button(bx, by, tileW, 58, "", 0x505860, () -> { });
                b.enabled = false;
                b.tip(e.displayName, s != null && s.removed() ? "Your bending has been removed." : "You already chose an element.");
            }
            b.icon(new ItemStack(BendingItem.forElement(e))).iconScale = 2f;
        }
        // 2.15.0: Team page, an icon button beside the title.
        button(x + 56, y + 3, 18, 18, "", GOLD & 0xFFFFFF, () -> minecraft.setScreen(new TeamScreen(this)))
                .icon(new ItemStack(Items.PLAYER_HEAD)).tip("Team", "Invite players: teammates can't hurt", "each other or each other's pets.");
        int by = y + H - 58;
        int bw = (W - 16 - 3 * 6) / 4;
        int bx = x + 8;
        Element first = ClientMenu.first();
        button(bx, by, bw, 20, "Skill Tree", GOLD & 0xFFFFFF, () -> {
            if (first != null) minecraft.setScreen(new SkillTreeScreen(this, first));
        }).enabled(first != null).icon(new ItemStack(Items.EXPERIENCE_BOTTLE)).tip("Spend skill points to unlock", "and rank up your moves.");
        bx += bw + 6;
        button(bx, by, bw, 20, "Wheel", 0x4FA8D8, () -> minecraft.setScreen(new WheelEditScreen(this)))
                .enabled(any).icon(new ItemStack(BendingItem.MENU_WHEEL.get())).tip("Arrange your move wheel:", "add, remove and swap moves.");
        bx += bw + 6;
        boolean on = s == null || s.toggled();
        button(bx, by, bw, 20, on ? "Bending ON" : "Bending OFF", on ? 0x3FAF5A : 0xC04040,
                () -> ClientMenu.send(MenuMessages.MenuAction.TOGGLE)).enabled(any)
                .tip("Turn bending on or off (Ctrl+F).", "While it's off, your hotbar works normally.");
        bx += bw + 6;
        button(bx, by, bw, 20, "Start Over", 0xB03838, () -> openPopup(startOverPopup()))
                .enabled(any).tip("Remove your element and reset", "your level, then choose again.");
    }

    @Override
    public void onState(MenuMessages.MenuState s) {
        // Choosing or starting over changes which page fits: close the confirm popup it came from.
        if (popup != null && popup.rebuild == null) closePopup();
        super.onState(s);
    }

    private Popup choosePopup(Element e) {
        if (!ClientMenu.elements().isEmpty()) return addPopup(e);
        return new Popup("Choose " + e.displayName + "?", 0xFF000000 | elementColor(e), new ItemStack(BendingItem.forElement(e)),
                "Become " + benderName(e), MUTED)
                .border(0xFF000000 | elementColor(e))
                .text("Choosing an element is permanent and locks all the others.", TEXT)
                .gap()
                .text("You start with " + startMove(e) + " unlocked in the center of your skill tree, plus "
                        + SkillTree.POINTS_PER_LEVEL + " skill points for every bending level.", MUTED)
                .button("Confirm", 0x3FAF5A, true, () -> {
                    closePopup();
                    ClientMenu.send(MenuMessages.MenuAction.CHOOSE_ELEMENT, e.name());
                })
                .button("Cancel", 0x707880, true, this::closePopup);
    }

    /** Choosing another element (earned from an Avatar spirit): nothing is lost, the new one starts fresh. */
    private Popup addPopup(Element e) {
        MenuMessages.MenuState s = ClientMenu.state;
        int left = s == null ? 1 : s.slots() - s.elements().size();
        return new Popup("Add " + e.displayName + "?", 0xFF000000 | elementColor(e), new ItemStack(BendingItem.forElement(e)),
                "A new element to master", MUTED)
                .border(0xFF000000 | elementColor(e))
                .text("This choice is permanent. You have " + left + " to make.", TEXT)
                .gap()
                .text(e.displayName + " starts at level 1 with its own skill tree, and " + startMove(e) + " unlocked. It levels up when you use it.", MUTED)
                .text("Your other elements keep everything, and your wheel gains " + com.avatarawakens.korraforge.core.BendingPlayer.WHEEL_PER_ELEMENT + " places.", MUTED)
                .button("Confirm", 0x3FAF5A, true, () -> {
                    closePopup();
                    ClientMenu.send(MenuMessages.MenuAction.CHOOSE_ELEMENT, e.name());
                })
                .button("Cancel", 0x707880, true, this::closePopup);
    }

    private static String startMove(Element e) {
        SkillTree.Tree t = SkillTree.of(e);
        return t == null ? "a move" : t.root.move;
    }

    private Popup startOverPopup() {
        MenuMessages.MenuState s = ClientMenu.state;
        String els = String.join(", ", ClientMenu.elements().stream().map(e -> e.displayName).toList());
        boolean many = ClientMenu.elements().size() > 1;
        int slots = s == null ? 1 : s.slots();
        return new Popup("Start over?", RED, new ItemStack(Items.RECOVERY_COMPASS), "This can't be undone!", RED)
                .border(0xFFB03838)
                .text("You will lose:", TEXT)
                .indented("- your element" + (many ? "s: " : ": ") + (els.isEmpty() ? "none" : els), MUTED)
                .indented("- your sub-elements and move wheel", MUTED)
                .indented("- your skill tree" + (many ? "s" : ""), MUTED)
                .indented(many ? "- every element's level" : "- bending level " + (s == null ? 1 : s.level()), MUTED)
                .gap()
                .text(slots > 1 ? "You'll start again at level 1 and choose " + slots + " elements." : "You'll start again at level 1 and choose a new element.", TEXT)
                .button("Yes, start over", 0xB03838, true, () -> {
                    closePopup();
                    ClientMenu.send(MenuMessages.MenuAction.START_OVER);
                })
                .button("Keep my bending", 0x3FAF5A, true, this::closePopup);
    }

    @Override
    protected void drawPage(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        MenuMessages.MenuState s = ClientMenu.state;
        int x = left(), y = top();
        Draw.panel(g, x, y, x + W, y + H, EDGE);
        text(g, "Bending", x + 10, y + 9, GOLD);
        if (s == null) {
            centred(g, "Loading...", width / 2, y + H / 2, MUTED);
            return;
        }
        // With several elements the bar is the first element's; the others show their level under their tile.
        boolean many = s.elements().size() > 1;
        Element lead = ClientMenu.first();
        String lvl = (many && lead != null ? lead.displayName + " " : "") + "Level " + s.level();
        text(g, lvl, x + W - 10 - font.width(lvl), y + 9, many && lead != null ? 0xFF000000 | elementColor(lead) : GOLD);
        // XP bar.
        int barX = x + 10, barY = y + 23, barW = W - 20;
        g.fill(barX, barY, barX + barW, barY + 6, 0xFF0A1015);
        int fill = s.xpNeed() <= 0 ? barW : (int) Math.min(barW, s.xpInto() * barW / s.xpNeed());
        g.fill(barX, barY, barX + fill, barY + 6, 0xFF4FC060);
        g.fill(barX, barY, barX + fill, barY + 1, 0x60FFFFFF);
        // XP on the right, under the level it leads to; skill points on the left.
        String xp = s.xpInto() + " / " + s.xpNeed() + " XP";
        g.drawString(font, xp, x + W - 10 - font.width(xp), y + 32, GOLD, false);
        if (!s.elements().isEmpty()) {
            int left = ClientMenu.points();
            String pts = tc(left + " skill point" + (left == 1 ? "" : "s") + " to spend");
            g.drawString(font, pts, x + 10, y + 32, left > 0 ? GOLD : MUTED, false);
        }
        String prompt;
        if (s.removed()) prompt = "Your bending has been removed by an admin.";
        else if (s.elements().isEmpty()) prompt = "Choose your element:";
        else if (ClientMenu.canChoose()) {
            int n = Math.min(s.slots(), Element.values().length) - s.elements().size();
            prompt = "Choose " + (n == 1 ? "a new element!" : n + " new elements!");
        }
        else prompt = s.bypass() ? "You are the Avatar: every move is unlocked." : "Click your element to open its skill tree.";
        centred(g, prompt, width / 2, y + 52, s.elements().isEmpty() || ClientMenu.canChoose() ? GOLD : MUTED);
        // Element names under the tiles (the tiles are buttons, drawn after this).
        Element[] all = Element.values();
        int tileW = 54, gap = 6;
        int rowX = width / 2 - (all.length * tileW + (all.length - 1) * gap) / 2;
        for (int i = 0; i < all.length; i++) {
            Element e = all[i];
            boolean mine = ClientMenu.hasElement(e);
            boolean open = mine || ClientMenu.canChoose();
            int cx = rowX + i * (tileW + gap) + tileW / 2;
            centred(g, e.displayName, cx, y + 128, open ? 0xFF000000 | elementColor(e) : DIM);
            if (mine && many) centred(g, "Level " + ClientMenu.level(e), cx, y + 139, MUTED);
        }
        // Controls, two to a line so they stay inside the panel.
        int cy = y + H - 32;
        String[][] keys = {{"F (hold): move wheel", "Shift+F: this menu"}, {"Ctrl+F: bending on/off", ClientSetup.QUICK_SWAP_KEY.getTranslatedKeyMessage().getString() + "+scroll: change move"}};
        for (String[] row : keys) {
            String line = row[0] + "     " + row[1];
            line = tc(line);
            g.drawString(font, line, width / 2 - font.width(line) / 2, cy, DIM, false);
            cy += 11;
        }
        if (!s.toggled()) centred(g, "Bending is OFF", width / 2, y + (many ? 152 : 140), RED);
    }
}
