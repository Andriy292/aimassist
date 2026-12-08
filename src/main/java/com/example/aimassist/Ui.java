package com.example.aimassist;

import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;

/** Мелкие помощники для рисования: скруглённые прямоугольники, цвета. */
public class Ui {
    public static final int ACCENT = 0x8E5CFF;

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

    public static void rounded(MatrixStack ms, int x1, int y1, int x2, int y2, int r, int color) {
        if (x2 <= x1 || y2 <= y1) return;
        r = Math.min(r, Math.min((x2 - x1) / 2, (y2 - y1) / 2));
        if (r <= 0) { DrawableHelper.fill(ms, x1, y1, x2, y2, color); return; }
        DrawableHelper.fill(ms, x1, y1 + r, x2, y2 - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = (int) Math.round(r - Math.sqrt(r * (double) r - dy * dy));
            DrawableHelper.fill(ms, x1 + inset, y1 + i, x2 - inset, y1 + i + 1, color);
            DrawableHelper.fill(ms, x1 + inset, y2 - i - 1, x2 - inset, y2 - i, color);
        }
    }
}
