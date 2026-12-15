package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.core.MoveIcons;
import com.avatarawakens.korraforge.net.MenuMessages;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Arrange your move wheel. The wheel is drawn exactly like the real one (same place in the middle of the screen, same
 * size and colours), so what you arrange here is what you see when you hold F. Click a move to pick it up, then
 * another to swap them; right-click a move to take it off. Your other unlocked moves are listed on the left: click
 * one to add it.
 */
public class WheelEditScreen extends MenuScreenBase {
    private int picked = -1;

    public WheelEditScreen(Screen parent) {
        super(Component.literal("Move Wheel"), parent);
    }

    // The same placement and size as the real wheel (WheelScreen).
    private float cx() { return width / 2f; }

    private float cy() { return height / 2f; }

    private float outer() { return Math.min(width, height) * 0.36f; }

    private float inner() { return outer() * 0.38f; }

    private int sliceAt(double mx, double my) {
        double dx = mx - cx(), dy = my - cy();
        if (dx * dx + dy * dy > (outer() + 8) * (outer() + 8)) return -1;
        return WheelScreen.sliceAt(cx(), cy(), inner(), mx, my);
    }

    /** Unlocked moves that aren't on the wheel. */
    private List<String> spare() {
        List<String> out = new ArrayList<>();
        MenuMessages.MenuState s = ClientMenu.state;
        if (s != null) for (String m : s.unlocked()) if (!ClientMenu.onWheel(m)) out.add(m);
        return out;
    }

    /** The spare moves sit in a grid left of the wheel. */
    private int listLeft() { return 8; }

    private int listRight() { return (int) (cx() - outer() - 14); }

    @Override
    protected void layout() {
        button(6, 4, 46, 18, "Back", 0x707880, this::onClose).icon(new ItemStack(com.avatarawakens.korraforge.core.BendingItem.MENU_BACK.get()));
        List<String> spare = spare();
        int cell = 22, x0 = listLeft(), y0 = 48;
        int cols = Math.max(1, (listRight() - x0) / cell);
        boolean full = ClientWheel.names.size() >= ClientWheel.cap;
        for (int i = 0; i < spare.size(); i++) {
            String m = spare.get(i);
            int x = x0 + (i % cols) * cell, y = y0 + (i / cols) * cell;
            Item icon = MoveIcons.lookup(m);
            // Each spare move is edged in its element's colour, like its slice on the wheel.
            com.avatarawakens.korraforge.core.Ability ab = com.avatarawakens.korraforge.core.Abilities.get(m);
            Btn b = button(x, y, 20, 20, icon == null ? m.substring(0, 2) : "", ab == null ? 0x4FA8D8 : BendingMenuScreen.elementColor(ab.element),
                    () -> ClientMenu.send(MenuMessages.MenuAction.WHEEL_ADD, m));
            if (icon != null) b.icon(new ItemStack(icon));
            b.enabled(!full).tip(m, full ? "Your wheel is full" : "Click to add to your wheel");
        }
    }

    /** No dimming: the wheel looks exactly as it does in game. */
    @Override
    public void renderBackground(GuiGraphics g) {
    }

    @Override
    public void onState(MenuMessages.MenuState s) {
        if (picked >= ClientWheel.names.size()) picked = -1;
        super.onState(s);
    }

    @Override
    protected void drawPage(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // A nearly solid backdrop, so the world moving behind doesn't make the wheel hard to read.
        g.fill(0, 0, width, height, 0xE80A0E12);
        g.fill(0, 0, width, 26, 0xFF0C1218);
        g.fill(0, 25, width, 26, 0xFF4FA8D8);
        g.drawString(font, "Arrange Your Wheel", 58, 6, TEXT, true);
        g.drawString(font, ClientWheel.names.size() + " / " + ClientWheel.cap + " Moves", 58, 16, MUTED, false);
        String help = picked >= 0 ? "Now Click Another Move to Swap Them" : "Click Two Moves to Swap  -  Right-Click to Remove";
        g.drawString(font, help, width - 8 - font.width(help), 9, picked >= 0 ? GOLD : MUTED, false);

        int hover = popup == null ? sliceAt(mouseX, mouseY) : -1;
        float cx = cx(), cy = cy();
        WheelScreen.paint(g, cx, cy, outer(), inner(), hover, picked, true);
        // The centre, in the wheel's own black text.
        List<String> names = ClientWheel.names;
        if (names.isEmpty()) {
            centredAt(g, "Empty", cx, (int) cy - 2, 0xFF000000);
            centredAt(g, "Add Moves", cx, (int) cy + 9, 0xFF404040);
        } else {
            int show = picked >= 0 ? picked : hover >= 0 ? hover : ClientWheel.selected;
            if (show >= 0 && show < names.size()) centredAt(g, names.get(show), cx, (int) cy, 0xFF000000);
            String sub = picked >= 0 ? "Picked Up" : hover >= 0 ? "Place " + (hover + 1) : "Current Move";
            centredAt(g, sub, cx, (int) cy + 11, 0xFF404040);
        }
        // Your other unlocked moves, on the left.
        g.drawString(font, "Add a Move", listLeft(), 34, GOLD, true);
        if (spare().isEmpty()) {
            List<net.minecraft.util.FormattedCharSequence> lines = font.split(
                    net.minecraft.network.chat.FormattedText.of("None Left - Unlock More on Your Skill Tree."), Math.max(60, listRight() - listLeft()));
            int y = 48;
            for (var l : lines) {
                g.drawString(font, l, listLeft(), y, DIM, false);
                y += 10;
            }
        }
        if (hover >= 0 && hover < names.size()) {
            List<Component> tip = new ArrayList<>();
            tip.add(Component.literal((hover + 1) + ". " + names.get(hover)));
            if (hover == ClientWheel.selected) tip.add(Component.literal("Your Current Move").withStyle(st -> st.withColor(0x4FA8D8)));
            tip.add(Component.literal(picked >= 0 ? "Click to Swap" : "Click to Pick Up, Right-Click to Remove").withStyle(st -> st.withColor(0x5E7280)));
            g.renderComponentTooltip(font, tip, mouseX, mouseY);
        }
    }

    private void centredAt(GuiGraphics g, String s, float cx, int y, int color) {
        g.drawString(font, s, (int) (cx - font.width(s) / 2f), y, color, false);
    }

    @Override
    protected boolean clickPage(double mx, double my, int button) {
        int i = sliceAt(mx, my);
        int n = ClientWheel.names.size();
        if (i < 0 || i >= n) {
            picked = -1;
            return false;
        }
        playClick();
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            ClientMenu.send(MenuMessages.MenuAction.WHEEL_REMOVE, ClientWheel.names.get(i));
            picked = -1;
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        if (picked < 0) {
            picked = i;
        } else {
            int from = picked;
            picked = -1;
            if (from != i) ClientMenu.send(MenuMessages.MenuAction.WHEEL_SWAP, from, i);
        }
        return true;
    }
}
