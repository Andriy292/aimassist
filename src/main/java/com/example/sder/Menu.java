package com.example.sder;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Пять колонок, как в версии 1.16.5: тап по названию вкл/выкл, стрелка открывает настройки. */
public class Menu extends Screen {
    private static final String[] TABS = {"Combat", "Visual", "World", "Misc", "Settings"};
    private static final int COLW = 100, GAP = 5, HEAD = 22, PINK = 0xFFF06ACD;
    private static final double[] scroll = new double[5];

    private static class Row {
        final Mod m; final Mod.Opt o; final int col, x, y, w;
        Row(Mod m, Mod.Opt o, int col, int x, int y, int w) { this.m = m; this.o = o; this.col = col; this.x = x; this.y = y; this.w = w; }
        int h() { return height(o); }
        boolean hit(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h(); }
    }

    private static final int THEME = 0xFF9B6CFF, BOX = 0xF20A0C11, LINE = 0x18FFFFFF;

    private static int height(Mod.Opt o) { return o == null ? 20 : o.values == null ? 23 : 16; }

    private void box(DrawContext c, int x, int y, int w, int h, int fill) {
        Draw.round(c, x, y, x + w, y + h, 3, LINE);
        Draw.round(c, x + 1, y + 1, x + w - 1, y + h - 1, 3, fill);
    }

    private final List<Row> rows = new ArrayList<>();
    private float ui = 1f;
    private int left, top, panelH, dragCol = -1;
    private Row press, slide;
    private double startX, startY, lastY;
    private boolean moved;
    private final long openedAt = System.currentTimeMillis();
    private long closingAt = 0;

    @Override
    public void close() { if (closingAt == 0) closingAt = System.currentTimeMillis(); }

    public Menu() { super(Text.literal("Sder alpha")); }

    @Override
    public void renderBackground(DrawContext c, int mx, int my, float delta) {
        c.fill(0, 0, width, height, 0xB007090D);   // затемнение за меню
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        int total = 5 * COLW + 4 * GAP;
        ui = Math.min(1f, (width - 8) / (float) total);
        int vw = (int) (width / ui), vh = (int) (height / ui);
        panelH = Math.min(vh - 30, 260);
        left = (vw - total) / 2;
        top = (vh - panelH) / 2;
        long now = System.currentTimeMillis();
        if (closingAt != 0 && now - closingAt > 160) { super.close(); return; }
        float a = closingAt == 0 ? Math.min(1f, (now - openedAt) / 200f) : 1f - (now - closingAt) / 160f;
        a = 1 - (1 - a) * (1 - a);
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(0, (1 - a) * height * 0.6f);   // выезжает снизу
        c.getMatrices().scale(ui, ui);
        rows.clear();
        for (int t = 0; t < 5; t++) {
            int x = left + t * (COLW + GAP);
            box(c, x, top, COLW, HEAD, 0xFF0D0F14);
            c.drawTextWithShadow(textRenderer, TABS[t], x + 8, top + 7, 0xFFEEF1F7);
            int h = 0;
            for (Mod m : Mod.values()) if (m.tab.equals(TABS[t])) {
                h += height(null) + 3;
                if (m.open) for (Mod.Opt o : m.opts) h += height(o);
            }
            scroll[t] = Math.max(0, Math.min(scroll[t], Math.max(0, h - (panelH - HEAD - 4))));
            int y = top + HEAD + 3 - (int) scroll[t];
            for (Mod m : Mod.values()) {
                if (!m.tab.equals(TABS[t])) continue;
                add(c, new Row(m, null, t, x, y, COLW));
                y += height(null);
                if (m.open) for (Mod.Opt o : m.opts) {
                    add(c, new Row(m, o, t, x, y, COLW));
                    y += height(o);
                }
                y += 3;
            }
        }
        c.getMatrices().popMatrix();
    }

    private void add(DrawContext c, Row r) {
        if (r.y < top + HEAD || r.y + r.h() > top + panelH) return;
        rows.add(r);
        if (r.o == null) {
            box(c, r.x, r.y, r.w, r.h(), BOX);
            text(c, r.m.title, r.x + 8, r.y + 6, r.w - 32, r.m.on ? 0xFFFFFFFF : 0xFF9AA0AE);
            if (r.m.on) Draw.round(c, r.x + r.w - 22, r.y + 5, r.x + r.w - 19, r.y + 15, 1, THEME);
            if (r.m.opts.length > 0) c.drawTextWithShadow(textRenderer, "\u2699", r.x + r.w - 13, r.y + 6, r.m.open ? THEME : 0xFFCFD3DC);
            return;
        }
        c.fill(r.x, r.y, r.x + r.w, r.y + r.h(), BOX);
        if (r.o.values != null) {
            text(c, r.o.name, r.x + 8, r.y + 4, 34, 0xFFD8DCE4);
            String v = textRenderer.trimToWidth(r.o.values[(int) r.o.v], 50);
            text(c, v, r.x + r.w - 8 - textRenderer.getWidth(v), r.y + 4, 52,
                    r.o.isColor ? Colors.get((int) r.o.v, 0) : THEME);
            return;
        }
        String v = String.format(r.o.max > 9 ? "%.0f" : "%.2f", r.o.v);
        text(c, r.o.name, r.x + 8, r.y + 3, r.w - 46, 0xFFD8DCE4);
        text(c, v, r.x + r.w - 8 - textRenderer.getWidth(v), r.y + 3, 40, 0xFFF1F3F8);
        double k = (r.o.v - r.o.min) / (r.o.max - r.o.min);
        int sx = r.x + 8, sw = r.w - 16, sy = r.y + 16, knob = sx + (int) (sw * k);
        c.fill(sx, sy, sx + sw, sy + 2, 0xFF242731);
        c.fill(sx, sy, knob, sy + 2, THEME);
        Draw.round(c, knob - 3, sy - 2, knob + 3, sy + 4, 3, 0xFFF6F7FF);
    }

    private void text(DrawContext c, String s, int x, int y, int max, int color) {
        c.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(s, max), x, y, color);
    }

    private void slide(Row r, double mx) {
        double k = Math.max(0, Math.min(1, (mx - r.x - 8) / (r.w - 16)));
        r.o.v = r.o.min + k * (r.o.max - r.o.min);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double x = click.x() / ui, y = click.y() / ui;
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
        double x = click.x() / ui, y = click.y() / ui;
        if (slide == null && !moved && press != null && press.o != null && press.o.values == null
                && Math.abs(x - startX) > 3 && Math.abs(x - startX) > Math.abs(y - startY)) slide = press;
        if (slide != null) { slide(slide, x); return true; }
        if (Math.abs(y - startY) > 4) moved = true;
        if (moved && dragCol >= 0) scroll[dragCol] -= y - lastY;
        lastY = y;
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        double x = click.x() / ui;
        if (slide == null && !moved && press != null) {
            if (press.o == null) {
                if (press.m.opts.length > 0 && x > press.x + press.w - 18) press.m.open = !press.m.open;
                else press.m.flip();
            } else if (press.o.values != null) {
                press.o.v = ((int) press.o.v + 1) % press.o.values.length;
                if (press.m == Mod.AURA && press.o.name.equals("Look") && press.o.v == 2) {
                    press = slide = null;
                    Mod.save();
                    client.setScreen(new RotationScreen(this));
                    return true;
                }
            }
            else slide(press, x);
            if (press.o != null && press.m == Mod.SLOT) press.o.v = Math.round(press.o.v);
        }
        press = slide = null;
        Mod.save();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        int t = (int) Math.floor((mx / ui - left) / (COLW + GAP));
        if (t >= 0 && t < 5) scroll[t] -= vertical * 20;
        return true;
    }

    @Override
    public boolean shouldPause() { return false; }
}
