package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.core.BendingItem;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.net.Network;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

/**
 * The move wheel, like Iron's Spells': hold F and it opens around your crosshair. Move the mouse toward a move and
 * let go of F to pick it (or click it). A quick tap of F leaves the wheel open until you click or press F again.
 */
public class WheelScreen extends Screen {
    private static final long TAP_MS = 250;
    private final long openedAt = System.currentTimeMillis();
    private int hovered = -1;
    /** The wheel key is still held down from opening the wheel (its auto-repeat must not close the wheel). */
    private boolean keyHeld = true;

    public WheelScreen() {
        super(Component.literal("Move Wheel"));
    }

    void onSync() {
        if (hovered >= ClientWheel.names.size()) hovered = -1;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private float outer() {
        return Math.min(width, height) * 0.36f;
    }

    private float inner() {
        return outer() * 0.38f;
    }

    private int sliceAt(double mx, double my) {
        return sliceAt(width / 2f, height / 2f, inner(), mx, my);
    }

    /** Which slice of a wheel drawn at (cx, cy) is under the mouse, or -1. */
    static int sliceAt(float cx, float cy, float ri, double mx, double my) {
        int n = ClientWheel.names.size();
        if (n == 0) return -1;
        double dx = mx - cx, dy = my - cy;
        if (dx * dx + dy * dy < (ri * 0.6) * (ri * 0.6)) return -1;
        double slice = Math.PI * 2 / n;
        // Angle measured clockwise from straight up, shifted so slice 0 is centred on the top.
        double a = Math.atan2(dy, dx) + Math.PI / 2 + slice / 2;
        a = ((a % (Math.PI * 2)) + Math.PI * 2) % (Math.PI * 2);
        return Math.min(n - 1, (int) (a / slice));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int n = ClientWheel.names.size();
        hovered = sliceAt(mouseX, mouseY);
        float cx = width / 2f, cy = height / 2f;
        float ro = outer();
        paint(g, cx, cy, ro, inner(), hovered, -1, false);
        if (n == 0) {
            centred(g, "Your Wheel Is Empty", cy - 2, 0xFF000000);
            centred(g, "Shift+F: Add Your Unlocked Moves", cy + 9, 0xFF404040);
        } else {
            int show = hovered >= 0 ? hovered : ClientWheel.selected;
            if (show >= 0 && show < n) centred(g, ClientWheel.names.get(show), cy, 0xFF000000);
            centred(g, hovered >= 0 ? "Release to Pick" : "Current Move", cy + 11, 0xFF404040);
        }
        if (!ClientWheel.toggled) centred(g, "Bending Is OFF (Ctrl+F)", cy + ro + 14, 0xFFFF5555);
        super.render(g, mouseX, mouseY, partialTick);
    }

    /**
     * Draw the move wheel: the centre disc with your bending item, one slice per move in its colour, and each move's
     * icon. The selected move and the one under the mouse glow brighter (no rings).
     */
    static void paint(GuiGraphics g, float cx, float cy, float ro, float ri, int hovered, int picked, boolean flat) {
        int n = ClientWheel.names.size();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        // The centre disc.
        ring(b, m, cx, cy, 0, ri - 3, 0, (float) (Math.PI * 2), 0xE0F0F0F0);
        double slice = n == 0 ? Math.PI * 2 : Math.PI * 2 / n;
        double gap = n > 1 ? 0.02 : 0;
        for (int i = 0; i < Math.max(n, 1); i++) {
            double start = -Math.PI / 2 - slice / 2 + i * slice + gap;
            double end = start + slice - gap * 2;
            int color;
            if (n == 0) {
                color = 0xC0D8D8D8;
            } else {
                int rgb = ClientWheel.colors.get(i) & 0xFFFFFF;
                if (i == hovered || i == picked) color = 0xF0000000 | rgb;
                else if (i == ClientWheel.selected) color = 0xD8000000 | darken(rgb, 0.8f);
                else color = 0xC8000000 | darken(rgb, 0.6f);
            }
            // No ring round the selected move: it just glows brighter. "flat" (the arrange page) also skips the growing slice.
            float grow = !flat && (i == hovered || i == picked) ? 6 : 0;
            ring(b, m, cx, cy, ri, ro + grow, (float) start, (float) end, color);
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
        RenderSystem.disableBlend();

        // Each move's icon in its slice. The icon sits a little past the middle of the slice and is sized to fit
        // both its depth and its width, so it never spills over the edges.
        float iconR = ri + (ro - ri) * 0.56f;
        float depth = (ro - ri) * 0.62f;
        float arc = n == 0 ? depth : (float) (2 * Math.PI * iconR / n) * 0.62f;
        float iconScale = Math.max(0.75f, Math.min(3f, Math.min(depth, arc) / 16f));
        net.minecraft.client.gui.Font font = net.minecraft.client.Minecraft.getInstance().font;
        for (int i = 0; i < n; i++) {
            double mid = -Math.PI / 2 + i * slice;
            boolean big = !flat && (i == hovered || i == picked);
            float r = iconR + (big ? 3 : 0);
            float x = cx + (float) Math.cos(mid) * r, y = cy + (float) Math.sin(mid) * r;
            String name = ClientWheel.names.get(i);
            net.minecraft.world.item.Item icon = com.avatarawakens.korraforge.core.MoveIcons.lookup(name);
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            if (icon != null) {
                float sc = big ? iconScale * 1.1f : iconScale;
                g.pose().scale(sc, sc, 1);
                g.renderItem(new ItemStack(icon), -8, -8);
            } else {
                g.pose().scale(0.75f, 0.75f, 1);
                g.drawString(font, name, -font.width(name) / 2, -4, 0xFF000000, false);
            }
            g.pose().popPose();
        }
        // 2.18.8: the key set for each of the first ten slots, just outside its slice (nothing when it has none).
        for (int i = 0; i < Math.min(n, 10); i++) {
            String key = ClientSetup.moveKeyLabel(i);
            if (key == null) continue;
            double mid = -Math.PI / 2 + i * slice;
            float kr = ro + 9;
            float kx = cx + (float) Math.cos(mid) * kr, ky = cy + (float) Math.sin(mid) * kr;
            int kw = font.width(key);
            g.fill((int) kx - kw / 2 - 2, (int) ky - 6, (int) kx + kw - kw / 2 + 2, (int) ky + 5, 0xC0101418);
            g.drawString(font, key, (int) kx - kw / 2, (int) ky - 4, 0xFFF0C050, false);
        }
        // Your bending item above the centre text.
        try {
            if (!ClientWheel.element.isEmpty()) {
                ItemStack icon = new ItemStack(BendingItem.forElement(Element.valueOf(ClientWheel.element)));
                g.renderItem(icon, (int) cx - 8, (int) cy - 22);
            }
        } catch (IllegalArgumentException ignored) {
        }
    }

    private void centred(GuiGraphics g, String text, float y, int color) {
        g.drawString(font, text, (int) (width / 2f - font.width(text) / 2f), (int) y, color, color == 0xFFFF5555);
    }

    /** A ring segment (or a full disc when r0 is 0) between two angles, as triangles. */
    static void ring(BufferBuilder b, Matrix4f m, float cx, float cy, float r0, float r1, float a0, float a1, int argb) {
        int a = argb >>> 24, r = (argb >> 16) & 0xFF, gr = (argb >> 8) & 0xFF, bl = argb & 0xFF;
        int steps = Math.max(2, (int) Math.ceil((a1 - a0) / 0.08));
        for (int s = 0; s < steps; s++) {
            float t0 = a0 + (a1 - a0) * s / steps, t1 = a0 + (a1 - a0) * (s + 1) / steps;
            float c0 = (float) Math.cos(t0), s0 = (float) Math.sin(t0), c1 = (float) Math.cos(t1), s1 = (float) Math.sin(t1);
            float ix0 = cx + c0 * r0, iy0 = cy + s0 * r0, ix1 = cx + c1 * r0, iy1 = cy + s1 * r0;
            float ox0 = cx + c0 * r1, oy0 = cy + s0 * r1, ox1 = cx + c1 * r1, oy1 = cy + s1 * r1;
            b.vertex(m, ix0, iy0, 0).color(r, gr, bl, a).endVertex();
            b.vertex(m, ox0, oy0, 0).color(r, gr, bl, a).endVertex();
            b.vertex(m, ox1, oy1, 0).color(r, gr, bl, a).endVertex();
            b.vertex(m, ix0, iy0, 0).color(r, gr, bl, a).endVertex();
            b.vertex(m, ox1, oy1, 0).color(r, gr, bl, a).endVertex();
            b.vertex(m, ix1, iy1, 0).color(r, gr, bl, a).endVertex();
        }
    }

    static int darken(int rgb, float f) {
        int r = (int) (((rgb >> 16) & 0xFF) * f), g = (int) (((rgb >> 8) & 0xFF) * f), b = (int) ((rgb & 0xFF) * f);
        return (r << 16) | (g << 8) | b;
    }

    private static int lighten(int rgb) {
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        r = r + (255 - r) / 3;
        g = g + (255 - g) / 3;
        b = b + (255 - b) / 3;
        return (r << 16) | (g << 8) | b;
    }

    private boolean isWheelKey(int keyCode, int scanCode) {
        return !ClientSetup.WHEEL_KEY.isUnbound()
                && ClientSetup.WHEEL_KEY.getKey().equals(com.mojang.blaze3d.platform.InputConstants.getKey(keyCode, scanCode));
    }

    private void pick(int index) {
        if (index >= 0 && index < ClientWheel.names.size()) {
            ClientWheel.selected = index;
            Network.CHANNEL.sendToServer(new Network.SelectMove(index));
        }
        onClose();
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (isWheelKey(keyCode, scanCode)) {
            keyHeld = false;
            // A quick tap with nothing aimed at leaves the wheel open to click.
            if (hovered < 0 && System.currentTimeMillis() - openedAt < TAP_MS) return true;
            pick(hovered);
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (isWheelKey(keyCode, scanCode)) {
            // Holding F sends repeated presses: ignore them. Only a new press (after a tap left the wheel open) picks.
            if (!keyHeld) pick(hovered);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            pick(sliceAt(mouseX, mouseY));
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
