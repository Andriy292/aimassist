package com.example.aimassist;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Matrix4f;
import org.lwjgl.opengl.GL11;

/** Помощники для рисования: гладкие скруглённые прямоугольники, цвета. */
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

    /**
     * Скруглённый прямоугольник из четырёхугольников (самый совместимый режим, как у обычного fill) с обходом
     * против часовой стрелки — иначе на некоторых телефонах фигура считается "обратной стороной" и не рисуется.
     */
    public static void rounded(MatrixStack ms, float x1, float y1, float x2, float y2, float r, int argb) {
        int a = (argb >>> 24) & 255;
        if (a == 0 || x2 <= x1 || y2 <= y1) return;
        r = Math.min(r, Math.min((x2 - x1) / 2f, (y2 - y1) / 2f));
        float fr = ((argb >> 16) & 255) / 255f, fg = ((argb >> 8) & 255) / 255f, fb = (argb & 255) / 255f, fa = a / 255f;

        Matrix4f m = ms.peek().getModel();
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        RenderSystem.disableTexture();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        b.begin(GL11.GL_QUADS, VertexFormats.POSITION_COLOR);

        float mx = (x1 + x2) / 2f, my = (y1 + y2) / 2f;
        int seg = r < 2f ? 1 : (r <= 5f ? 3 : (r <= 9f ? 5 : 8));
        // обход по контуру против часовой стрелки: верх-лево -> низ-лево -> низ-право -> верх-право
        float[] cx = {x1 + r, x1 + r, x2 - r, x2 - r};
        float[] cy = {y1 + r, y2 - r, y2 - r, y1 + r};
        double[] start = {270, 180, 90, 0};
        int n = 4 * (seg + 1);
        float[] px = new float[n + 1], py = new float[n + 1];
        int k = 0;
        for (int c = 0; c < 4; c++) {
            for (int i = 0; i <= seg; i++) {
                double ang = Math.toRadians(start[c] - 90.0 * i / seg);
                px[k] = (float) (cx[c] + r * Math.cos(ang));
                py[k] = (float) (cy[c] + r * Math.sin(ang));
                k++;
            }
        }
        px[n] = px[0];
        py[n] = py[0];
        for (int i = 0; i < n; i++) {
            // треугольник (центр, P[i], P[i+1]) как вырожденный четырёхугольник
            b.vertex(m, mx, my, 0f).color(fr, fg, fb, fa).next();
            b.vertex(m, px[i], py[i], 0f).color(fr, fg, fb, fa).next();
            b.vertex(m, px[i + 1], py[i + 1], 0f).color(fr, fg, fb, fa).next();
            b.vertex(m, px[i + 1], py[i + 1], 0f).color(fr, fg, fb, fa).next();
        }
        t.draw();
        RenderSystem.enableTexture();
    }
}
