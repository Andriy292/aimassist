package com.example.sder;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.*;

/** Выпадающие колонки на своём рендере, с анимациями. */
public class Menu extends Screen {
    private static final String[] TABS = {"Combat", "Visual", "World", "Misc", "Settings"};
    private static final int COLW = 156, GAP = 10, HEAD = 34, MODH = 28, THEME = 0x9B6CFF;
    private static final double[] scroll = new double[5];
    private static final Map<Mod, float[]> anim = new HashMap<>();   // {открытие, включение}

    private static class Row {
        final Mod m; final Mod.Opt o; final int x, y, h;
        Row(Mod m, Mod.Opt o, int x, int y, int h) { this.m = m; this.o = o; this.x = x; this.y = y; this.h = h; }
        boolean hit(double mx, double my) { return mx >= x && mx < x + COLW && my >= y && my < y + h; }
    }

    private final List<Row> rows = new ArrayList<>();
    private final long openedAt = System.currentTimeMillis();
    private long closingAt = 0, frameAt = System.currentTimeMillis();
    private float scale = 1;       // физические пиксели -> наши координаты
    private int left, top, panelH, dragCol = -1;
    private Row press, slide;
    private double startX, startY, lastY;
    private boolean moved;

    public Menu() { super(Text.literal("Sder alpha")); }

    private static int optH(Mod.Opt o) { return o.values == null ? 32 : 24; }
    private static int argb(float a, int rgb) { return ((int) (Math.max(0, Math.min(1, a)) * 255) << 24) | rgb; }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        return r << 16 | g << 8 | (int) ((a & 255) * (1 - t) + (b & 255) * t);
    }

    @Override
    public void renderBackground(DrawContext c, int mx, int my, float delta) { }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        long now = System.currentTimeMillis();
        float dt = Math.min(0.1f, (now - frameAt) / 1000f);
        frameAt = now;
        float out = closingAt == 0 ? 0 : (now - closingAt) / 180f;
        if (out >= 1) { super.close(); return; }
        float fade = Math.min(1, (now - openedAt) / 220f) * (1 - out);
        c.fill(0, 0, width, height, argb(0.7f * fade, 0x07090D));

        int fw = MinecraftClient.getInstance().getWindow().getFramebufferWidth();
        int fh = MinecraftClient.getInstance().getWindow().getFramebufferHeight();
        int total = 5 * COLW + 4 * GAP;
        float px = Math.min((fw - 16f) / total, (fh - 16f) / 380f);   // во сколько раз увеличить
        px = Math.max(1f, Math.round(px * 4) / 4f);
        scale = fw / (float) width;
        int vw = (int) (fw / px), vh = (int) (fh / px);
        left = (vw - total) / 2;
        top = 14;
        panelH = vh - 28;
        c.getMatrices().pushMatrix();
        c.getMatrices().scale(px / scale, px / scale);
        scale = scale / px;

        rows.clear();
        for (int t = 0; t < 5; t++) {
            float in = Math.max(0, Math.min(1, (now - openedAt - t * 45) / 260f)) * (1 - out);
            float ease = 1 - (1 - in) * (1 - in) * (1 - in);
            if (ease <= 0.02f) continue;
            int x = left + t * (COLW + GAP), y0 = top + (int) ((1 - ease) * -40);
            R.round(c, x, y0, COLW, HEAD, 8, argb(ease, 0x1B1E28));
            R.round(c, x + 1, y0 + 1, COLW - 2, HEAD - 2, 7, argb(ease, 0x0D0F14));
            R.round(c, x + 10, y0 + 13, 8, 8, 4, argb(ease, THEME));
            R.text(c, TABS[t], x + 24, y0 + 11, 12, argb(ease, 0xEEF1F7));

            int content = 0;
            for (Mod m : Mod.values()) if (m.tab.equals(TABS[t])) {
                content += MODH + 4;
                if (m.open) for (Mod.Opt o : m.opts) content += optH(o);
            }
            scroll[t] = Math.max(0, Math.min(scroll[t], Math.max(0, content - (panelH - HEAD - 8))));
            int y = y0 + HEAD + 5 - (int) scroll[t];
            int low = y0 + HEAD + 2, high = top + panelH;
            for (Mod m : Mod.values()) {
                if (!m.tab.equals(TABS[t])) continue;
                float[] a = anim.computeIfAbsent(m, k -> new float[]{m.open ? 1 : 0, m.on ? 1 : 0});
                a[0] += ((m.open ? 1 : 0) - a[0]) * Math.min(1, dt * 14);
                a[1] += ((m.on ? 1 : 0) - a[1]) * Math.min(1, dt * 12);
                if (y >= low && y + MODH <= high) {
                    R.round(c, x, y, COLW, MODH, 7, argb(ease * 0.96f, mix(0x0A0C11, 0x241B3D, a[1])));
                    R.text(c, m.title, x + 10, y + 9, 10, argb(ease, mix(0x9AA0AE, 0xFFFFFF, a[1])));
                    if (a[1] > 0.03f) R.round(c, x + COLW - 28, y + 7, 4, (int) (14 * a[1]), 2, argb(ease, THEME));
                    if (m.opts.length > 0) for (int d = 0; d < 3; d++)
                        R.round(c, x + COLW - 16, y + 7 + d * 6, 4, 4, 2, argb(ease, m.open ? THEME : 0xCFD3DC));
                    rows.add(new Row(m, null, x, y, MODH));
                }
                y += MODH;
                int shown = 0;
                for (Mod.Opt o : m.opts) shown += optH(o);
                int limit = y + Math.round(shown * a[0]);
                if (a[0] > 0.02f) for (Mod.Opt o : m.opts) {
                    int h = optH(o);
                    if (y >= low && y + h <= Math.min(high, limit)) {
                        option(c, o, x, y, ease * a[0]);
                        if (m.open) rows.add(new Row(m, o, x, y, h));
                    }
                    y += h;
                }
                y = limit - (a[0] > 0.02f ? 0 : Math.round(shown * a[0])) + 4;
            }
        }
        c.getMatrices().popMatrix();
    }

    private void option(DrawContext c, Mod.Opt o, int x, int y, float a) {
        R.round(c, x + 3, y + 1, COLW - 6, optH(o) - 2, 6, argb(a * 0.9f, 0x0F1218));
        R.text(c, o.name, x + 10, y + 7, 9, argb(a, 0xD8DCE4));
        if (o.values != null) {
            String v = o.values[(int) o.v];
            int rgb = o.isColor ? Colors.get((int) o.v, 0) & 0xFFFFFF : THEME;
            R.text(c, v, x + COLW - 10 - R.width(v, 9), y + 7, 9, argb(a, rgb));
            return;
        }
        String v = String.format(Locale.ROOT, o.max > 9 ? "%.0f" : "%.2f", o.v);
        R.text(c, v, x + COLW - 10 - R.width(v, 9), y + 7, 9, argb(a, 0xF1F3F8));
        double k = (o.v - o.min) / (o.max - o.min);
        int sx = x + 10, sw = COLW - 20, knob = sx + (int) (sw * k);
        R.round(c, sx, y + 22, sw, 4, 2, argb(a, 0x242731));
        R.round(c, sx, y + 22, knob - sx, 4, 2, argb(a, THEME));
        R.round(c, knob - 5, y + 19, 10, 10, 5, argb(a, 0xF6F7FF));
    }

    private void slide(Row r, double mx) {
        double k = Math.max(0, Math.min(1, (mx - r.x - 10) / (COLW - 20)));
        r.o.v = r.o.min + k * (r.o.max - r.o.min);
        if (r.m == Mod.SLOT) r.o.v = Math.round(r.o.v);
    }

    @Override
    public void close() { if (closingAt == 0) closingAt = System.currentTimeMillis(); }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double x = click.x() * scale, y = click.y() * scale;
        press = slide = null;
        moved = false;
        startX = x;
        startY = lastY = y;
        int t = (int) Math.floor((x - left) / (COLW + GAP));
        dragCol = t >= 0 && t < 5 ? t : -1;
        for (Row r : rows) if (r.hit(x, y)) press = r;
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        double x = click.x() * scale, y = click.y() * scale;
        if (slide == null && !moved && press != null && press.o != null && press.o.values == null
                && Math.abs(x - startX) > 4 && Math.abs(x - startX) > Math.abs(y - startY)) slide = press;
        if (slide != null) { slide(slide, x); return true; }
        if (Math.abs(y - startY) > 6) moved = true;
        if (moved && dragCol >= 0) scroll[dragCol] -= y - lastY;
        lastY = y;
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        double x = click.x() * scale;
        Row r = press;
        boolean tap = slide == null && !moved && r != null;
        press = slide = null;
        if (tap) {
            if (r.o == null) {
                if (r.m.opts.length > 0 && x > r.x + COLW - 24) r.m.open = !r.m.open;
                else r.m.flip();
            } else if (r.o.values != null) {
                r.o.v = ((int) r.o.v + 1) % r.o.values.length;
                if (r.m == Mod.AURA && r.o.name.equals("Look") && r.o.v == 2) {
                    Mod.save();
                    client.setScreen(new RotationScreen(this));
                    return true;
                }
            } else slide(r, x);
        }
        Mod.save();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        int t = (int) Math.floor((mx * scale - left) / (COLW + GAP));
        if (t >= 0 && t < 5) scroll[t] -= vertical * 28;
        return true;
    }

    @Override
    public boolean shouldPause() { return false; }
}
