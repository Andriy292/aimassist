package com.example.sder;

import net.minecraft.client.gui.DrawContext;

public class Draw {
    /** Прямоугольник со скруглёнными углами. */
    public static void round(DrawContext c, int x1, int y1, int x2, int y2, int r, int color) {
        // 3 прямоугольника вместо десятков полосок: намного легче для FPS
        int k = r >= 4 ? 2 : r >= 2 ? 1 : 0;
        if (k == 0) { c.fill(x1, y1, x2, y2, color); return; }
        c.fill(x1 + k, y1, x2 - k, y1 + k, color);
        c.fill(x1, y1 + k, x2, y2 - k, color);
        c.fill(x1 + k, y2 - k, x2 - k, y2, color);
    }

    public static void line(DrawContext c, double x1, double y1, double x2, double y2, int color) {
        double len = Math.hypot(x2 - x1, y2 - y1);
        if (len < 0.5 || len > 2000) return;
        int sw = c.getScaledWindowWidth(), sh = c.getScaledWindowHeight();   // за экраном не рисуем
        if (Math.max(x1, x2) < 0 || Math.min(x1, x2) > sw || Math.max(y1, y2) < 0 || Math.min(y1, y2) > sh) return;
        if (Math.abs(x1 - x2) < 0.5) { c.fill((int) x1, (int) Math.min(y1, y2), (int) x1 + 1, (int) Math.max(y1, y2), color); return; }
        if (Math.abs(y1 - y2) < 0.5) { c.fill((int) Math.min(x1, x2), (int) y1, (int) Math.max(x1, x2), (int) y1 + 1, color); return; }
        c.getMatrices().pushMatrix();
        c.getMatrices().translate((float) x1, (float) y1);
        c.getMatrices().rotate((float) Math.atan2(y2 - y1, x2 - x1));
        c.fill(0, 0, (int) Math.ceil(len), 1, color);
        c.getMatrices().popMatrix();
    }
}
