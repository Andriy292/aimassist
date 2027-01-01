package com.example.sder;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

/** Свой гладкий рендер: круги и буквы считаются Paint один раз в текстуры. Координаты в пикселях экрана. */
public class R {
    private static final Map<String, Identifier> cache = new HashMap<>();
    private static int next = 0;
    /** Во сколько раз координаты меню увеличиваются на экране: текстуры делаем сразу такого размера. */
    public static float k = 1;

    private static Identifier upload(Paint p) {
        NativeImage img = new NativeImage(p.w, p.h, false);
        for (int y = 0; y < p.h; y++)
            for (int x = 0; x < p.w; x++)   // белый цвет, яркость = прозрачность
                img.setColorArgb(x, y, (((p.px[y * p.w + x] >> 16) & 255) << 24) | 0xFFFFFF);
        Identifier id = Identifier.of("sderalpha", "r" + next++);
        var tex = new NativeImageBackedTexture(() -> "sder", img);
        MinecraftClient.getInstance().getTextureManager().registerTexture(id, tex);
        tex.upload();
        return id;
    }

    private static Identifier circle(int r) {
        return cache.computeIfAbsent("c" + r, key -> {
            Paint p = new Paint(r * 2, r * 2);
            p.line(r, r, r, r, r, 0xFFFFFF, 1);
            return upload(p);
        });
    }

    /** Скруглённый прямоугольник со сглаженными углами. */
    public static void round(DrawContext c, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) return;
        if (r < 1) { c.fill(x, y, x + w, y + h, color); return; }
        int big = Math.max(1, Math.round(r * k));
        Identifier id = circle(big);
        for (int i = 0; i < 4; i++) {
            int cx = i % 2 == 0 ? x : x + w - r, cy = i < 2 ? y : y + h - r;
            c.drawTexture(RenderPipelines.GUI_TEXTURED, id, cx, cy, (i % 2) * big, (i / 2) * big, r, r, big, big,
                    big * 2, big * 2, color);
        }
        c.fill(x + r, y, x + w - r, y + r, color);
        c.fill(x, y + r, x + w, y + h - r, color);
        c.fill(x + r, y + h - r, x + w - r, y + h, color);
    }

    /** Карточка с диагональным градиентом (справа сверху c1, слева снизу c2). */
    public static void gradient(DrawContext c, int x, int y, int w, int h, int r, int c1, int c2, float alpha) {
        int bw = Math.max(1, Math.round(w * k)), bh = Math.max(1, Math.round(h * k));
        float br = r * k;
        Identifier id = cache.computeIfAbsent("g" + bw + "x" + bh + ":" + c1 + ":" + c2, key -> {
            NativeImage img = new NativeImage(bw, bh, false);
            for (int j = 0; j < bh; j++)
                for (int i = 0; i < bw; i++) {
                    double qx = Math.abs(i + 0.5 - bw / 2.0) - (bw / 2.0 - br), qy = Math.abs(j + 0.5 - bh / 2.0) - (bh / 2.0 - br);
                    double d = Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0) - br;
                    int a = (int) (255 * Math.max(0, Math.min(1, 0.5 - d)));
                    float t = Math.max(0, Math.min(1, ((bw - i) / (float) bw + j / (float) bh) / 2 * 1.5f - 0.25f));
                    int red = (int) (((c1 >> 16) & 255) * (1 - t) + ((c2 >> 16) & 255) * t);
                    int g = (int) (((c1 >> 8) & 255) * (1 - t) + ((c2 >> 8) & 255) * t);
                    int b = (int) ((c1 & 255) * (1 - t) + (c2 & 255) * t);
                    img.setColorArgb(i, j, a << 24 | red << 16 | g << 8 | b);
                }
            Identifier made = Identifier.of("sderalpha", "r" + next++);
            var tex = new NativeImageBackedTexture(() -> "sder", img);
            MinecraftClient.getInstance().getTextureManager().registerTexture(made, tex);
            tex.upload();
            return made;
        });
        c.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, w, h, bw, bh, bw, bh,
                (int) (Math.max(0, Math.min(1, alpha)) * 255) << 24 | 0xFFFFFF);
    }

    private static final int COLS = 16;

    private static Identifier font(int em) {
        return cache.computeIfAbsent("f" + em, key -> {
            int n = Glyphs.cell(em), count = Glyphs.CHARS.length();
            NativeImage img = new NativeImage(n * COLS, n * ((count + COLS - 1) / COLS), true);
            for (int i = 0; i < count; i++)
                for (int y = 0; y < n; y++)
                    for (int x = 0; x < n; x++)
                        img.setColorArgb((i % COLS) * n + x, (i / COLS) * n + y, Glyphs.sample(i, x, y, em) << 24 | 0xFFFFFF);
            Identifier id = Identifier.of("sderalpha", "r" + next++);
            var tex = new NativeImageBackedTexture(() -> "sder font", img);
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, tex);
            tex.upload();
            return id;
        });
    }

    public static int width(String s, int size) { return Math.round(Paint.textWidth(s, size)); }

    public static void text(DrawContext c, String s, int x, int y, int size, int color) {
        if ((color >>> 24) < 8) return;
        int em = Math.max(6, Math.round(size * 1.3f * k)), n = Glyphs.cell(em);
        float scale = size * 1.3f / em;
        Identifier id = font(em);
        int tw = n * COLS, th = n * ((Glyphs.CHARS.length() + COLS - 1) / COLS);
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x, y);
        c.getMatrices().scale(scale, scale);
        float pos = 0;
        for (char ch : s.toCharArray()) {
            int i = Glyphs.CHARS.indexOf(ch);
            if (i >= 0) c.drawTexture(RenderPipelines.GUI_TEXTURED, id, Math.round(pos - 8f * em / 64),
                    Math.round(-13.5f * em / 64), (i % COLS) * n, (i / COLS) * n, n, n, tw, th, color);
            pos += Glyphs.advance(ch, em);
        }
        c.getMatrices().popMatrix();
    }
}
