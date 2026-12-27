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
        boolean hit(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + 16; }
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
    public void renderBackground(DrawContext c, int mx, int my, float delta) { }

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
            Draw.round(c, x, top, x + COLW, top + panelH, 8, 0xD80E0B12);
            c.drawTextWithShadow(textRenderer, TABS[t], x + 7, top + 7, 0xFFFFFFFF);
            Draw.round(c, x + COLW - 14, top + 7, x + COLW - 7, top + 14, 3, PINK);
            int h = 0;
            for (Mod m : Mod.values()) if (m.tab.equals(TABS[t])) h += 17 * (1 + (m.open ? m.opts.length : 0));
            scroll[t] = Math.max(0, Math.min(scroll[t], Math.max(0, h - (panelH - HEAD - 4))));
            int y = top + HEAD - (int) scroll[t];
            for (Mod m : Mod.values()) {
                if (!m.tab.equals(TABS[t])) continue;
                add(c, new Row(m, null, t, x + 4, y, COLW - 8));
                y += 17;
                if (m.open) for (Mod.Opt o : m.opts) {
                    add(c, new Row(m, o, t, x + 7, y, COLW - 11));
                    y += 17;
                }
            }
        }
        c.getMatrices().popMatrix();
    }

    private void add(DrawContext c, Row r) {
        if (r.y < top + HEAD || r.y + 16 > top + panelH - 4) return;
        rows.add(r);
        if (r.o == null) {
            Draw.round(c, r.x, r.y, r.x + r.w, r.y + 16, 5, r.m.on ? 0xE04A2442 : 0xE01C1820);
            text(c, r.m.title, r.x + 5, r.y + 4, r.w - 20, r.m.on ? 0xFFFFB0E8 : 0xFFC8C8C8);
            if (r.m.opts.length > 0) c.drawTextWithShadow(textRenderer, r.m.open ? "v" : ">", r.x + r.w - 10, r.y + 4, 0xFFA0A0A0);
            return;
        }
        Draw.round(c, r.x, r.y, r.x + r.w, r.y + 16, 4, 0xC0141018);
        if (r.o.values != null) {
            text(c, r.o.name, r.x + 4, r.y + 4, 30, 0xFFE0E0E0);
            text(c, r.o.values[(int) r.o.v], r.x + r.w - 48, r.y + 4, 46,
                    r.o.isColor ? Colors.get((int) r.o.v, 0) : 0xFFFFB0E8);
        } else {
            double k = (r.o.v - r.o.min) / (r.o.max - r.o.min);
            Draw.round(c, r.x, r.y, r.x + (int) Math.max(4, r.w * k), r.y + 16, 4, 0x90F06ACD);
            text(c, r.o.name + " " + String.format(r.o.max > 9 ? "%.0f" : "%.2f", r.o.v), r.x + 4, r.y + 4, r.w - 8, 0xFFFFFFFF);
        }
    }

    private void text(DrawContext c, String s, int x, int y, int max, int color) {
        c.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(s, max), x, y, color);
    }

    private void slide(Row r, double mx) {
        double k = Math.max(0, Math.min(1, (mx - r.x) / r.w));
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
                if (press.m.opts.length > 0 && x > press.x + press.w - 20) press.m.open = !press.m.open;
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
