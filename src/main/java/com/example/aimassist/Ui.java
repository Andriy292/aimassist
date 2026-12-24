package com.example.aimassist;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

/** Помощники для рисования: гладкие скруглённые прямоугольники, цвета (совместимо с 1.21.11 DrawContext). */
public class Ui {
    public static final int ACCENT = 0xF06ACD;

    public static int argb(int alpha, int rgb) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
    }

    public static int mix(int c1, int c2, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) (((c1 >> 16) & 255) * (1 - t) + ((c2 >> 16) & 255) * t);
        int g = (int) (((c1 >> 8) & 255) * (1 - t) + ((c2 >> 8) & 255) * t);
        int b = (int) ((c1 & 255) * (1 - t) + (c2 & 255) * t);
        return (r << 16) | (g << 8) | b;
    }

    /** Радуга: hue 0..1 -> rgb. */
    public static int hue(float h) {
        return MathHelper.hsvToRgb(h - (float) Math.floor(h), 0.85f, 1.0f) & 0xFFFFFF;
    }

    public static float time(double periodSec) {
        return (float) ((System.currentTimeMillis() % (long) (periodSec * 1000)) / (periodSec * 1000.0));
    }

    /**
     * Скруглённый прямоугольник через горизонтальные полосы DrawContext.fill().
     * Полностью совместимо с GuiRenderState в 1.21.11 (без прямых OpenGL-вызовов и шейдеров).
     */
    public static void rounded(DrawContext ctx, float x1, float y1, float x2, float y2, float r, int argb) {
        int a = (argb >>> 24) & 255;
        if (a == 0 || x2 <= x1 || y2 <= y1) return;
        int ix1 = Math.round(x1), iy1 = Math.round(y1), ix2 = Math.round(x2), iy2 = Math.round(y2);
        if (ix2 <= ix1 || iy2 <= iy1) return;
        int ir = Math.min(Math.round(r), Math.min((ix2 - ix1) / 2, (iy2 - iy1) / 2));
        if (ir <= 0) {
            ctx.fill(ix1, iy1, ix2, iy2, argb);
            return;
        }
        // средняя полоса без скруглений
        if (iy2 - ir > iy1 + ir) {
            ctx.fill(ix1, iy1 + ir, ix2, iy2 - ir, argb);
        }
        // верхние и нижние скруглённые строки
        for (int i = 0; i < ir; i++) {
            double dy = ir - i - 0.5;
            int inset = ir - (int) Math.round(Math.sqrt(Math.max(0.0, ir * ir - dy * dy)));
            ctx.fill(ix1 + inset, iy1 + i, ix2 - inset, iy1 + i + 1, argb);
            ctx.fill(ix1 + inset, iy2 - 1 - i, ix2 - inset, iy2 - i, argb);
        }
    }
}
