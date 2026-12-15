package com.avatarawakens.korraforge.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

/** Shapes for the bending menu screens: discs, rings, thick lines and rounded boxes (in GUI coordinates, with floats). */
public final class Draw {
    private Draw() {}

    private static BufferBuilder begin() {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        return b;
    }

    private static void end(BufferBuilder b) {
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void tri(BufferBuilder b, Matrix4f m, float x0, float y0, float x1, float y1, float x2, float y2, int argb) {
        int a = argb >>> 24, r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, bl = argb & 0xFF;
        b.vertex(m, x0, y0, 0).color(r, g, bl, a).endVertex();
        b.vertex(m, x1, y1, 0).color(r, g, bl, a).endVertex();
        b.vertex(m, x2, y2, 0).color(r, g, bl, a).endVertex();
    }

    /** A filled circle. */
    public static void disc(GuiGraphics g, float cx, float cy, float r, int argb) {
        ring(g, cx, cy, 0, r, argb);
    }

    /** A ring between two radii (a disc when r0 is 0). */
    public static void ring(GuiGraphics g, float cx, float cy, float r0, float r1, int argb) {
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = begin();
        int steps = Math.max(16, Math.min(256, (int) (r1 * 1.5f)));
        for (int s = 0; s < steps; s++) {
            double t0 = Math.PI * 2 * s / steps, t1 = Math.PI * 2 * (s + 1) / steps;
            float c0 = (float) Math.cos(t0), s0 = (float) Math.sin(t0), c1 = (float) Math.cos(t1), s1 = (float) Math.sin(t1);
            float ix0 = cx + c0 * r0, iy0 = cy + s0 * r0, ix1 = cx + c1 * r0, iy1 = cy + s1 * r0;
            float ox0 = cx + c0 * r1, oy0 = cy + s0 * r1, ox1 = cx + c1 * r1, oy1 = cy + s1 * r1;
            tri(b, m, ix0, iy0, ox0, oy0, ox1, oy1, argb);
            if (r0 > 0) tri(b, m, ix0, iy0, ox1, oy1, ix1, iy1, argb);
        }
        end(b);
    }

    /** Part of a ring, from angle a0 to a1 (radians, 0 = right, clockwise on screen). */
    public static void arc(GuiGraphics g, float cx, float cy, float r0, float r1, double a0, double a1, int argb) {
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = begin();
        int steps = Math.max(2, (int) Math.ceil(Math.abs(a1 - a0) / 0.1));
        for (int s = 0; s < steps; s++) {
            double t0 = a0 + (a1 - a0) * s / steps, t1 = a0 + (a1 - a0) * (s + 1) / steps;
            float c0 = (float) Math.cos(t0), s0 = (float) Math.sin(t0), c1 = (float) Math.cos(t1), s1 = (float) Math.sin(t1);
            tri(b, m, cx + c0 * r0, cy + s0 * r0, cx + c0 * r1, cy + s0 * r1, cx + c1 * r1, cy + s1 * r1, argb);
            tri(b, m, cx + c0 * r0, cy + s0 * r0, cx + c1 * r1, cy + s1 * r1, cx + c1 * r0, cy + s1 * r0, argb);
        }
        end(b);
    }

    /** A thick straight line. */
    public static void line(GuiGraphics g, float x0, float y0, float x1, float y1, float width, int argb) {
        float dx = x1 - x0, dy = y1 - y0;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.01f) return;
        float nx = -dy / len * width / 2, ny = dx / len * width / 2;
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = begin();
        tri(b, m, x0 + nx, y0 + ny, x1 + nx, y1 + ny, x1 - nx, y1 - ny, argb);
        tri(b, m, x0 + nx, y0 + ny, x1 - nx, y1 - ny, x0 - nx, y0 - ny, argb);
        end(b);
    }

    /** A filled box with float corners. */
    public static void box(GuiGraphics g, float x0, float y0, float x1, float y1, int argb) {
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = begin();
        tri(b, m, x0, y0, x1, y0, x1, y1, argb);
        tri(b, m, x0, y0, x1, y1, x0, y1, argb);
        end(b);
    }

    /** A box with a border of the given thickness. */
    public static void frame(GuiGraphics g, float x0, float y0, float x1, float y1, float t, int fill, int border) {
        box(g, x0, y0, x1, y1, border);
        box(g, x0 + t, y0 + t, x1 - t, y1 - t, fill);
    }

    /** Just the border of a box. */
    public static void outline(GuiGraphics g, float x0, float y0, float x1, float y1, float t, int argb) {
        box(g, x0, y0, x1, y0 + t, argb);
        box(g, x0, y1 - t, x1, y1, argb);
        box(g, x0, y0 + t, x0 + t, y1 - t, argb);
        box(g, x1 - t, y0 + t, x1, y1 - t, argb);
    }

    /** A panel: dark fill, coloured border, a soft shadow. Integer coordinates. */
    public static void panel(GuiGraphics g, int x0, int y0, int x1, int y1, int border) {
        g.fill(x0 + 3, y0 + 3, x1 + 3, y1 + 3, 0x66000000);
        g.fill(x0, y0, x1, y1, border);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, 0xF0101820);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, 0x30FFFFFF);
    }

    public static int mix(int rgb, int other, float t) {
        int r = (int) (((rgb >> 16) & 0xFF) * (1 - t) + ((other >> 16) & 0xFF) * t);
        int g = (int) (((rgb >> 8) & 0xFF) * (1 - t) + ((other >> 8) & 0xFF) * t);
        int b = (int) ((rgb & 0xFF) * (1 - t) + (other & 0xFF) * t);
        return (r << 16) | (g << 8) | b;
    }
}
