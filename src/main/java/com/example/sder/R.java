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
    private static final String CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_.abcdefghijklmnopqrstuvwxyz";
    private static int next = 0;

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
        return cache.computeIfAbsent("c" + r, k -> {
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
        Identifier id = circle(r);
        for (int i = 0; i < 4; i++) {
            int cx = i % 2 == 0 ? x : x + w - r, cy = i < 2 ? y : y + h - r;
            c.drawTexture(RenderPipelines.GUI_TEXTURED, id, cx, cy, (i % 2) * r, (i / 2) * r, r, r, r * 2, r * 2, color);
        }
        c.fill(x + r, y, x + w - r, y + r, color);
        c.fill(x, y + r, x + w, y + h - r, color);
        c.fill(x + r, y + h - r, x + w - r, y + h, color);
    }

    private static int cell(int size) { return size + 4; }

    private static Identifier font(int size) {
        return cache.computeIfAbsent("f" + size, k -> {
            int n = cell(size);
            Paint p = new Paint(n * CHARS.length(), n);
            for (int i = 0; i < CHARS.length(); i++)
                p.text(String.valueOf(CHARS.charAt(i)), i * n + 2, 2, size, Math.max(1.3f, size * 0.14f), 0xFFFFFF);
            return upload(p);
        });
    }

    public static int width(String s, int size) { return (int) Paint.textWidth(s, size); }

    public static void text(DrawContext c, String s, int x, int y, int size, int color) {
        if ((color >>> 24) < 8) return;
        Identifier id = font(size);
        int n = cell(size);
        float pos = x;
        for (char ch : s.toCharArray()) {
            int i = CHARS.indexOf(ch);
            if (i >= 0) c.drawTexture(RenderPipelines.GUI_TEXTURED, id, Math.round(pos) - 2, y - 2, i * n, 0, n, n,
                    n * CHARS.length(), n, color);
            pos += size * 0.92f;
        }
    }
}
