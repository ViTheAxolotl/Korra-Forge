package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.mount.BendingMount;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Bending Guide: named bookmarks over an open book. The left page lists a tab's entries; the right page shows
 * the picked entry, spread over as many pages as it needs (arrows at the bottom, or the arrow keys).
 *
 * Entry lines: "#Heading", "- bullet", plain text, "" (a gap), "@page" (start a new page), "@recipe",
 * "@model:<entity id>[:armor|:baby]" (a live model) and "@move:<texture>|<Name>|<what it does>".
 */
public class GuideScreen extends Screen {
    private static final ResourceLocation TEX = new ResourceLocation(KorraForge.MODID, "textures/gui/guide_book.png");
    private static final int W = 320, H = 200, TEX_W = 512, TEX_H = 256;
    private static final int INK = 0x3B2A1A, HEAD = 0x8A4E10, MUTED = 0x8A7A62;
    private static final int PX0 = 170, PX1 = 302, LX0 = 18, PY0 = 14, PY1 = H - 22;
    private static int lastTab, lastEntry = -1, lastPage;

    private int left, top, tab, entry, page;
    private double listScroll;
    private final Map<String, Entity> models = new HashMap<>();
    private List<List<Block>> pages = List.of();

    /** One laid-out piece of a page. */
    private record Block(String kind, int height, Object data) {}

    public GuideScreen() {
        super(Component.translatable("item.korraforge.bending_guide"));
        tab = lastTab;
        entry = lastEntry;
        page = lastPage;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2 + 12;
        layout();
        page = Math.max(0, Math.min(page, spreads() - 1));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private List<GuideContent.Tab> tabs() {
        return GuideContent.tabs();
    }

    private GuideContent.Entry current() {
        List<GuideContent.Entry> es = tabs().get(tab).entries();
        return entry >= 0 && entry < es.size() ? es.get(entry) : null;
    }

    // ---- laying an entry out into pages ----

    private void layout() {
        GuideContent.Entry e = current();
        List<String> lines = new ArrayList<>();
        if (e == null) {
            // the tab's home page, laid out like an entry
            lines.addAll(tabs().get(tab).intro());
            if (tabs().get(tab).entries().size() > 1) {
                // the hint goes at the end of the opening text (before any extra pages, like the Mounts tab's tools)
                int at = lines.indexOf("@page");
                if (at < 0) at = lines.size();
                lines.add(at, "@muted:Pick a section on the left to learn more\u2026");
                lines.add(at, "");
            }
        } else {
            if (e.entity() != null) {
                ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(e.entity().get());
                if (id != null) lines.add("@model:" + id);
            }
            lines.addAll(e.body());
        }
        int width = PX1 - PX0, room = PY1 - PY0 - 14;
        // 1. Turn every line into its blocks ("@page" becomes an empty marker group).
        List<List<Block>> groups = new ArrayList<>();
        for (String raw : lines) {
            List<Block> blocks = new ArrayList<>();
            if (raw.equals("@page")) {
                blocks.add(new Block("break", 0, null));
            } else if (raw.isEmpty()) {
                blocks.add(new Block("gap", 5, null));
            } else if (raw.startsWith("@model:")) {
                blocks.add(new Block("model", 70, raw.substring(7)));
            } else if (raw.startsWith("@grid:")) {
                blocks.add(new Block("grid", 62, raw.substring(6)));
            } else if (raw.equals("@recipe")) {
                if (e != null && e.recipe() != null) blocks.add(new Block("recipe", 62, null));
            } else if (raw.startsWith("@move:")) {
                String[] m = raw.substring(6).split("\\|", 3);
                List<FormattedCharSequence> desc = font.split(Component.literal(m.length > 2 ? m[2] : ""), width - 24);
                blocks.add(new Block("move", Math.max(22, 12 + desc.size() * 10) + 2, new Object[]{m[0], m[1], desc}));
            } else if (raw.startsWith("@center:") || raw.startsWith("@muted:")) {
                boolean center = raw.startsWith("@center:");
                for (FormattedCharSequence l : font.split(Component.literal(raw.substring(center ? 8 : 7)), width - 8)) {
                    blocks.add(new Block(center ? "center" : "muted", 11, l));
                }
            } else {
                boolean head = raw.startsWith("#"), bullet = raw.startsWith("- ");
                String text = head ? raw.substring(1) : bullet ? raw.substring(2) : raw;
                List<FormattedCharSequence> ls = font.split(head ? Component.literal(text).withStyle(ChatFormatting.BOLD) : styled(text),
                        width - 6 - (bullet ? 8 : 0));
                for (int i = 0; i < ls.size(); i++) {
                    String kind = head ? "head" : bullet ? (i == 0 ? "bullet" : "bullet2") : "text";
                    blocks.add(new Block(kind, head && i == ls.size() - 1 ? 11 : 10, ls.get(i)));
                }
            }
            if (!blocks.isEmpty()) groups.add(blocks);
        }
        // 2. Fill pages. Pictures, recipes, moves and short paragraphs stay whole; long paragraphs may continue
        // on the next page (never leaving a single line behind); a heading always comes with the start of its section.
        List<List<Block>> out = new ArrayList<>();
        List<Block> cur = new ArrayList<>();
        int used = 0;
        for (int gi = 0; gi < groups.size(); gi++) {
            List<Block> grp = groups.get(gi);
            String kind = grp.get(0).kind();
            if (kind.equals("break")) {
                if (!cur.isEmpty()) { out.add(cur); cur = new ArrayList<>(); used = 0; }
                continue;
            }
            if (kind.equals("gap")) {
                if (used > 0 && used + 5 <= room) { cur.add(grp.get(0)); used += 5; }
                continue;
            }
            int h = 0;
            for (Block b : grp) h += b.height();
            if (kind.equals("head")) {
                // a section that fits on one page stays together; a longer one at least keeps its heading with its start
                int section = h, pendingGap = 0;
                for (int j = gi + 1; j < groups.size(); j++) {
                    String k = groups.get(j).get(0).kind();
                    if (k.equals("head") || k.equals("break")) break;
                    if (k.equals("gap")) { pendingGap += 5; continue; }   // a gap at the section's end doesn't count
                    section += pendingGap;
                    pendingGap = 0;
                    for (Block b : groups.get(j)) section += b.height();
                }
                int need = section <= room ? section : h + leadHeight(groups, gi + 1);
                // squeeze out the gap above it if that's all that keeps it from fitting
                if (used + need > room && !cur.isEmpty() && cur.get(cur.size() - 1).kind().equals("gap") && used - 5 + need <= room) {
                    cur.remove(cur.size() - 1);
                    used -= 5;
                }
                if (used + need > room && !cur.isEmpty()) { out.add(trim(cur)); cur = new ArrayList<>(); used = 0; }
                cur.addAll(grp);
                used += h;
                continue;
            }
            if (kind.equals("move") && used + h > room) {
                // a move with a long description: it may carry over to the next page rather than run past the bottom
                Object[] md = (Object[]) grp.get(0).data();
                @SuppressWarnings("unchecked") List<FormattedCharSequence> desc = (List<FormattedCharSequence>) md[2];
                int fit = (room - used - 14) / 10;
                if (fit < 2 && !cur.isEmpty()) {
                    out.add(trim(cur));
                    cur = new ArrayList<>();
                    used = 0;
                    fit = (room - 14) / 10;
                }
                if (used + h > room && fit >= 2 && fit < desc.size()) {
                    cur.add(new Block("move", 14 + fit * 10, new Object[]{md[0], md[1], new ArrayList<>(desc.subList(0, fit))}));
                    out.add(trim(cur));
                    cur = new ArrayList<>();
                    used = 0;
                    List<FormattedCharSequence> rest = new ArrayList<>(desc.subList(fit, desc.size()));
                    while (!rest.isEmpty()) {
                        int take = Math.max(1, Math.min(rest.size(), (room - used) / 10));
                        cur.add(new Block("movecont", take * 10 + 2, new Object[]{md[0], md[1], new ArrayList<>(rest.subList(0, take))}));
                        used += take * 10 + 2;
                        rest = new ArrayList<>(rest.subList(take, rest.size()));
                        if (!rest.isEmpty()) {
                            out.add(trim(cur));
                            cur = new ArrayList<>();
                            used = 0;
                        }
                    }
                    continue;
                }
            }
            boolean text = kind.equals("text") || kind.equals("bullet") || kind.equals("center") || kind.equals("muted");
            if (used + h <= room) {
                cur.addAll(grp);
                used += h;
            } else if (text && grp.size() >= 6 && room - used >= 20) {
                // a long paragraph: fill this page, carry the rest over (at least two lines on each side)
                int fit = Math.min((room - used) / 10, grp.size() - 2);
                for (int i = 0; i < fit; i++) cur.add(grp.get(i));
                out.add(trim(cur));
                cur = new ArrayList<>(grp.subList(fit, grp.size()));
                used = 0;
                for (Block b : cur) used += b.height();
            } else {
                if (!cur.isEmpty()) { out.add(trim(cur)); cur = new ArrayList<>(); used = 0; }
                cur.addAll(grp);
                used += h;
            }
        }
        if (!cur.isEmpty() || out.isEmpty()) out.add(trim(cur));
        pages = out;
    }

    /** How much of the next section must sit under its heading: all of it if it can't be split, else two lines. */
    private static int leadHeight(List<List<Block>> groups, int from) {
        for (int i = from; i < groups.size(); i++) {
            List<Block> g = groups.get(i);
            String k = g.get(0).kind();
            if (k.equals("gap")) continue;
            if (k.equals("break") || k.equals("head")) return 0;
            if (k.equals("text") || k.equals("bullet") || k.equals("center") || k.equals("muted")) {
                int h = 0;
                for (int j = 0; j < (g.size() >= 6 ? 2 : g.size()); j++) h += g.get(j).height();
                return h;
            }
            return g.get(0).height();
        }
        return 0;
    }

    /** No gap left dangling at the bottom of a page. */
    private static List<Block> trim(List<Block> page) {
        while (!page.isEmpty() && page.get(page.size() - 1).kind().equals("gap")) page.remove(page.size() - 1);
        return page;
    }

    /** Text with **bold** parts. */
    private static Component styled(String text) {
        MutableComponent out = Component.empty();
        String[] parts = text.split("\\*\\*", -1);
        for (int i = 0; i < parts.length; i++) {
            if (parts[i].isEmpty()) continue;
            out.append(i % 2 == 1 ? Component.literal(parts[i]).withStyle(ChatFormatting.BOLD) : Component.literal(parts[i]));
        }
        return out;
    }

    // ---- drawing ----

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        List<GuideContent.Tab> ts = tabs();
        for (int i = 0; i < ts.size(); i++) if (i != tab) drawTab(g, i, false, mx, my);
        g.blit(TEX, left, top, 0, 0, W, H, TEX_W, TEX_H);
        drawTab(g, tab, true, mx, my);
        if (page == 0) {
            drawList(g, mx, my);
            drawPage(g, 0, PX0, mx, my);
        } else {
            drawPage(g, 2 * page - 1, LX0, mx, my);
            drawPage(g, 2 * page, PX0, mx, my);
        }
        drawControls(g, mx, my);
        super.render(g, mx, my, pt);
    }

    private int tabX(int i) { return left + 8 + i * 51; }

    private boolean overTab(int i, int mx, int my) {
        int x = tabX(i);
        return mx >= x && mx < x + 50 && my >= top - 26 && my < top + 2;
    }

    /** A bookmark with the tab's name on it (two-word names on two lines). */
    private void drawTab(GuiGraphics g, int i, boolean picked, int mx, int my) {
        int x = tabX(i), y = top - (picked ? 28 : 24);
        g.blit(TEX, x, y, picked ? 50 : 0, 208, 50, 30, TEX_W, TEX_H);
        String name = tabs().get(i).name();
        int color = picked ? 0xFFF2D0 : (overTab(i, mx, my) ? 0xFFE8B0 : 0xE8D2A8);
        String[] words = name.split(" ");
        if (words.length == 1) {
            g.drawString(font, name, x + 25 - font.width(name) / 2, y + 10, color, true);
        } else {
            g.drawString(font, words[0], x + 25 - font.width(words[0]) / 2, y + 4, color, true);
            g.drawString(font, words[1], x + 25 - font.width(words[1]) / 2, y + 14, color, true);
        }
    }

    private void drawIcon(GuiGraphics g, GuideContent.Entry e, int x, int y) {
        if (e.iconTex() != null) g.blit(e.iconTex(), x, y, 16, 16, 0, 0, 32, 32, 32, 32);
        else g.renderItem(e.icon().get(), x, y);
    }

    private void drawList(GuiGraphics g, int mx, int my) {
        GuideContent.Tab t = tabs().get(tab);
        int x0 = left + 18, x1 = left + 152, y0 = top + 14;
        Component name = Component.literal(t.name()).withStyle(ChatFormatting.BOLD);
        g.drawString(font, name, (x0 + x1) / 2 - font.width(name) / 2, y0, HEAD, false);
        g.blit(TEX, (x0 + x1) / 2 - 30, y0 + 11, 0, 244, 60, 5, TEX_W, TEX_H);
        int ly0 = y0 + 20, ly1 = top + H - 14;
        g.enableScissor(x0 - 8, ly0, x1 + 6, ly1);
        int y = ly0 - (int) listScroll;
        List<GuideContent.Entry> es = t.entries();
        for (int i = 0; i < es.size(); i++) {
            boolean over = mx >= x0 && mx < x1 && my >= y && my < y + 20 && my >= ly0 && my < ly1;
            boolean picked = i == entry;
            if (picked) g.blit(TEX, x0 - 7, y + 1, 120, 208, 6, 18, TEX_W, TEX_H);   // a ribbon marks the open page
            drawIcon(g, es.get(i), x0 + 2, y + 2);
            int color = picked ? HEAD : over ? 0x6A4A2A : INK;
            g.drawString(font, es.get(i).title(), x0 + 22, y + 6, color, false);
            if (picked || over) {
                int w = font.width(es.get(i).title());
                g.fill(x0 + 22, y + 16, x0 + 22 + w, y + 17, picked ? 0xC08A4E10 : 0x606A4A2A);
            }
            y += 21;
        }
        g.disableScissor();
    }

    /** Spreads: the first has the list on the left and page 1 on the right; after that, two pages side by side. */
    private int spreads() {
        return 1 + pages.size() / 2;
    }

    private void drawPage(GuiGraphics g, int index, int px0, int mx, int my) {
        if (index < 0 || index >= pages.size()) return;
        int x0 = left + px0, width = PX1 - PX0;
        int y = top + PY0;
        GuideContent.Entry e = current();
        if (e != null) {
            Component title = Component.literal(e.title()).withStyle(ChatFormatting.BOLD);
            g.drawString(font, title, x0 + (width - font.width(title)) / 2, y, HEAD, false);
            y += 14;
        }
        for (Block b : pages.get(index)) {
            switch (b.kind()) {
                case "head" -> g.drawString(font, (FormattedCharSequence) b.data(), x0 + 2, y, HEAD, false);
                case "text" -> g.drawString(font, (FormattedCharSequence) b.data(), x0 + 2, y, INK, false);
                case "bullet" -> {
                    g.drawString(font, "•", x0 + 2, y, HEAD, false);
                    g.drawString(font, (FormattedCharSequence) b.data(), x0 + 10, y, INK, false);
                }
                case "bullet2" -> g.drawString(font, (FormattedCharSequence) b.data(), x0 + 10, y, INK, false);
                case "center" -> {
                    FormattedCharSequence l = (FormattedCharSequence) b.data();
                    g.drawString(font, l, x0 + (width - font.width(l)) / 2, y, INK, false);
                }
                case "muted" -> g.drawString(font, (FormattedCharSequence) b.data(), x0 + 2, y, MUTED, false);
                case "model" -> {
                    Entity m = model((String) b.data());
                    if (m instanceof LivingEntity le) {
                        float size = Math.max(0.6f, Math.max(le.getBbHeight(), le.getBbWidth() * 0.8f));
                        int scale = (int) Math.min(30, 58 / size);
                        int cx = x0 + width / 2, base = y + 64;
                        InventoryScreen.renderEntityInInventoryFollowsMouse(g, cx, base, scale, cx - mx, base - 30 - my, le);
                    }
                }
                case "recipe" -> drawRecipe(g, e, x0 + 8, y);
                case "grid" -> drawGrid(g, gridStacks((String) b.data()), x0 + 8, y);
                case "move" -> {
                    Object[] m = (Object[]) b.data();
                    g.blit(TEX, x0 + 1, y, 100, 208, 18, 18, TEX_W, TEX_H);
                    g.blit(new ResourceLocation((String) m[0]), x0 + 2, y + 1, 0, 0, 16, 16, 16, 16);
                    g.drawString(font, (String) m[1], x0 + 23, y + 1, HEAD, false);
                    int yy = y + 12;
                    @SuppressWarnings("unchecked") List<FormattedCharSequence> desc = (List<FormattedCharSequence>) m[2];
                    for (FormattedCharSequence l : desc) { g.drawString(font, l, x0 + 23, yy, INK, false); yy += 10; }
                }
                case "movecont" -> {
                    Object[] m = (Object[]) b.data();
                    @SuppressWarnings("unchecked") List<FormattedCharSequence> desc = (List<FormattedCharSequence>) m[2];
                    int yy = y;
                    for (FormattedCharSequence l : desc) { g.drawString(font, l, x0 + 23, yy, INK, false); yy += 10; }
                }
                default -> {}
            }
            y += b.height();
        }
    }

    /** Each page's number ("2 / 6"), the arrows, and on the last spread a back button to the start. */
    private void drawControls(GuiGraphics g, int mx, int my) {
        int ay = top + H - 20, width = PX1 - PX0;
        int n = pages.size();
        if (n > 1) {
            int leftIndex = page == 0 ? -1 : 2 * page - 1, rightIndex = page == 0 ? 0 : 2 * page;
            if (leftIndex >= 0) {
                String num = (leftIndex + 1) + " / " + n;
                g.drawString(font, num, left + LX0 + (width - font.width(num)) / 2, ay + 1, MUTED, false);
            }
            if (rightIndex < n) {
                String num = (rightIndex + 1) + " / " + n;
                g.drawString(font, num, left + PX0 + (width - font.width(num)) / 2, ay + 1, MUTED, false);
            }
        }
        if (page > 0) g.blit(TEX, left + LX0 + 2, ay, overArrow(-1, mx, my) ? 166 : 154, 208, 12, 10, TEX_W, TEX_H);
        if (page < spreads() - 1) {
            g.blit(TEX, left + PX1 - 14, ay, overArrow(1, mx, my) ? 142 : 130, 208, 12, 10, TEX_W, TEX_H);
        } else if (page > 0) {
            // the last spread: back to the start, like the bending menu's back button
            boolean over = overArrow(1, mx, my);
            g.blit(TEX, left + PX1 - 16, ay - 3, over ? 196 : 180, 208, 16, 16, TEX_W, TEX_H);
        }
    }

    private boolean overArrow(int dir, double mx, double my) {
        int ay = top + H - 20;
        int ax = dir < 0 ? left + LX0 + 2 : left + PX1 - 14;
        return mx >= ax - 3 && mx < ax + 15 && my >= ay - 4 && my < ay + 13;
    }

    private void drawRecipe(GuiGraphics g, GuideContent.Entry e, int x, int y) {
        if (e == null || e.recipe() == null) return;
        drawGrid(g, e.recipe().get(), x, y);
    }

    private final Map<String, ItemStack[]> grids = new HashMap<>();

    /** "@grid:<result>|<9 comma-separated ids>" as stacks (the 9 cells, then the result). */
    private ItemStack[] gridStacks(String spec) {
        return grids.computeIfAbsent(spec, k -> {
            String[] parts = k.split("\\|", 2);
            String[] ids = parts.length > 1 ? parts[1].split(",", -1) : new String[0];
            ItemStack[] out = new ItemStack[10];
            for (int i = 0; i < 9; i++) out[i] = i < ids.length ? stack(ids[i]) : ItemStack.EMPTY;
            out[9] = stack(parts[0]);
            return out;
        });
    }

    private static ItemStack stack(String id) {
        if (id == null || id.isBlank()) return ItemStack.EMPTY;
        var item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id.contains(":") ? id : "korraforge:" + id));
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    private void drawGrid(GuiGraphics g, ItemStack[] r, int x, int y) {
        for (int i = 0; i < 9; i++) {
            int sx = x + (i % 3) * 19, sy = y + (i / 3) * 19;
            g.blit(TEX, sx, sy, 100, 208, 18, 18, TEX_W, TEX_H);
            if (!r[i].isEmpty()) g.renderItem(r[i], sx + 1, sy + 1);
        }
        g.blit(TEX, x + 62, y + 23, 130, 208, 12, 10, TEX_W, TEX_H);
        g.blit(TEX, x + 80, y + 18, 100, 208, 18, 18, TEX_W, TEX_H);
        g.renderItem(r[9], x + 81, y + 19);
    }

    /** A client-side model for the pictures: "<id>", "<id>:armor" or "<id>:baby". */
    private Entity model(String key) {
        return models.computeIfAbsent(key, k -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return null;
            String[] parts = k.split(":");
            if (parts.length < 2) return null;
            EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(parts[0], parts[1]));
            if (type == null) return null;
            Entity ent = type.create(mc.level);
            String variant = parts.length > 2 ? parts[2] : "";
            if (ent instanceof AgeableMob am && variant.equals("baby")) am.setAge(-24000);
            if (ent instanceof BendingMount bm && !variant.equals("baby")) bm.dressForGuide(variant.equals("armor"));
            return ent;
        });
    }

    // ---- input ----

    private void open(int newTab, int newEntry) {
        tab = newTab;
        entry = newEntry;
        page = 0;
        layout();
        flip();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        List<GuideContent.Tab> ts = tabs();
        for (int i = 0; i < ts.size(); i++) {
            if (overTab(i, (int) mx, (int) my)) {
                if (tab != i) {
                    listScroll = 0;
                    open(i, ts.get(i).entries().size() == 1 ? 0 : -1);
                }
                return true;
            }
        }
        if (page > 0 && overArrow(-1, mx, my)) { page--; flip(); return true; }
        if (overArrow(1, mx, my)) {
            if (page < spreads() - 1) { page++; flip(); return true; }
            if (page > 0) { page = 0; flip(); return true; }   // the back button on the last spread
        }
        if (page > 0) return super.mouseClicked(mx, my, button);
        int x0 = left + 18, x1 = left + 152, ly0 = top + 34, ly1 = top + H - 14;
        if (mx >= x0 && mx < x1 && my >= ly0 && my < ly1) {
            int i = (int) ((my - ly0 + listScroll) / 21);
            if (i >= 0 && i < ts.get(tab).entries().size() && i != entry) open(tab, i);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (mx < left + 160 && page == 0) {
            int rows = tabs().get(tab).entries().size();
            double max = Math.max(0, rows * 21 - (H - 48));
            listScroll = Math.max(0, Math.min(max, listScroll - delta * 12));
        } else if (delta < 0 && page < spreads() - 1) {
            page++; flip();
        } else if (delta > 0 && page > 0) {
            page--; flip();
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_RIGHT && page < spreads() - 1) { page++; flip(); return true; }
        if (key == GLFW.GLFW_KEY_BACKSPACE && page > 0) { page = 0; flip(); return true; }
        if (key == GLFW.GLFW_KEY_LEFT && page > 0) { page--; flip(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    private void flip() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0f));
    }

    @Override
    public void removed() {
        lastTab = tab;
        lastEntry = entry;
        lastPage = page;
        super.removed();
    }
}
