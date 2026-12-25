package com.example.sder;

import net.minecraft.client.gui.DrawContext;

public class Draw {
    /** Прямоугольник со скруглёнными углами. */
    public static void round(DrawContext c, int x1, int y1, int x2, int y2, int r, int color) {
        r = Math.max(0, Math.min(r, Math.min(x2 - x1, y2 - y1) / 2));
        c.fill(x1, y1 + r, x2, y2 - r, color);
        for (int i = 0; i < r; i++) {
            double d = r - i - 0.5;
            int in = r - (int) Math.round(Math.sqrt(r * r - d * d));
            c.fill(x1 + in, y1 + i, x2 - in, y1 + i + 1, color);
            c.fill(x1 + in, y2 - i - 1, x2 - in, y2 - i, color);
        }
    }

    public static void line(DrawContext c, double x1, double y1, double x2, double y2, int color) {
        double len = Math.hypot(x2 - x1, y2 - y1);
        if (len < 0.5 || len > 2000) return;
        c.getMatrices().pushMatrix();
        c.getMatrices().translate((float) x1, (float) y1);
        c.getMatrices().rotate((float) Math.atan2(y2 - y1, x2 - x1));
        c.fill(0, 0, (int) Math.ceil(len), 1, color);
        c.getMatrices().popMatrix();
    }
}
