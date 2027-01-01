package com.example.sder;

/** Собственный рендер: всё считается по пикселям со сглаживанием. */
public class Paint {
    public final int w, h;
    public final int[] px;

    public Paint(int w, int h) { this.w = w; this.h = h; px = new int[w * h]; }

    private void blend(int x, int y, int rgb, float a) {
        if (a <= 0.004f || x < 0 || y < 0 || x >= w || y >= h) return;
        if (a > 1) a = 1;
        int i = y * w + x, d = px[i];
        int r = (int) (((d >> 16) & 255) * (1 - a) + ((rgb >> 16) & 255) * a);
        int g = (int) (((d >> 8) & 255) * (1 - a) + ((rgb >> 8) & 255) * a);
        int b = (int) ((d & 255) * (1 - a) + (rgb & 255) * a);
        px[i] = 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** Свой фон: закатное небо, солнце, плавные холмы и огоньки. */
    public void background() {
        for (int y = 0; y < h; y++) {
            float t = y / (float) h;
            int sky = mix(0x241238, 0xC0607A, Math.min(1, t / 0.65f));
            for (int x = 0; x < w; x++) {
                int c = sky;
                double sd = Math.hypot(x - w * 0.22, y - h * 0.45) / h;
                c = mix(c, 0xFFD0A0, (float) Math.exp(-sd * 5));
                double far = h * (0.62 + 0.05 * Math.sin(x * 6.0 / w + 1) + 0.025 * Math.sin(x * 17.0 / w));
                double near = h * (0.76 + 0.06 * Math.sin(x * 4.0 / w + 4) + 0.02 * Math.sin(x * 23.0 / w));
                c = mix(c, 0x45244E, clamp((float) (y - far + 0.5)));
                c = mix(c, 0x1C0F26, clamp((float) (y - near + 0.5)));
                px[y * w + x] = 0xFF000000 | c;
            }
        }
        java.util.Random rnd = new java.util.Random(7);
        for (int i = 0; i < 50; i++) {
            int x = rnd.nextInt(w), y = rnd.nextInt(h);
            line(x, y, x, y, h * 0.0025f, 0xFFB0E0, 0.8f);
        }
    }

    /** Скруглённый прямоугольник: заливка, рамка и свечение снаружи. */
    public void panel(float x, float y, float bw, float bh, float r, int fill, float fillA, int edge, float glow) {
        float spread = bh * 0.16f;
        int m = (int) (spread * 4) + 2;
        for (int j = (int) y - m; j < y + bh + m; j++)
            for (int i = (int) x - m; i < x + bw + m; i++) {
                double qx = Math.abs(i + 0.5 - (x + bw / 2)) - (bw / 2 - r);
                double qy = Math.abs(j + 0.5 - (y + bh / 2)) - (bh / 2 - r);
                float d = (float) (Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0) - r);
                if (d > 0.5f) { blend(i, j, edge, glow * (float) Math.exp(-d / spread)); continue; }
                float cover = clamp(0.5f - d);
                float side = Math.abs(i - (x + bw / 2)) / (bw / 2);   // края розовее середины
                blend(i, j, mix(fill, edge, side * side * side * 0.55f), fillA * cover);
                blend(i, j, edge, clamp(1.5f - Math.abs(d + 1f)) * cover);
            }
    }

    /** Отрезок с круглыми концами. */
    public void line(float x1, float y1, float x2, float y2, float r, int color, float a) {
        float dx = x2 - x1, dy = y2 - y1, len = dx * dx + dy * dy;
        for (int j = (int) (Math.min(y1, y2) - r - 1); j <= Math.max(y1, y2) + r + 1; j++)
            for (int i = (int) (Math.min(x1, x2) - r - 1); i <= Math.max(x1, x2) + r + 1; i++) {
                float t = len == 0 ? 0 : clamp(((i + 0.5f - x1) * dx + (j + 0.5f - y1) * dy) / len);
                float d = (float) Math.hypot(i + 0.5f - x1 - dx * t, j + 0.5f - y1 - dy * t);
                blend(i, j, color, clamp(r - d + 0.5f) * a);
            }
    }

    public void ring(float x, float y, float rad, float r, int color) {
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12, b = (i + 1) * Math.PI / 12;
            line((float) (x + Math.cos(a) * rad), (float) (y + Math.sin(a) * rad),
                    (float) (x + Math.cos(b) * rad), (float) (y + Math.sin(b) * rad), r, color, 1);
        }
    }

    // ------------------------------------------------------------ шрифт
    public static float textWidth(String s, float size) {
        float w = 0;
        for (char ch : s.toCharArray()) w += Glyphs.advance(ch, size * 1.3f);
        return w;
    }

    /** y = верх заглавной буквы. */
    public void text(String s, float x, float y, float size, float bold, int color) {
        float em = size * 1.3f;
        int n = Glyphs.cell(em);
        for (char ch : s.toCharArray()) {
            int i = Glyphs.CHARS.indexOf(ch);
            if (i >= 0) {
                int ox = Math.round(x - 8 * em / 64), oy = Math.round(y - 13.5f * em / 64);
                for (int j = 0; j < n; j++)
                    for (int k = 0; k < n; k++) blend(ox + k, oy + j, color, Glyphs.sample(i, k, j, em) / 255f);
            }
            x += Glyphs.advance(ch, em);
        }
    }

    private static float clamp(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        return r << 16 | g << 8 | (int) ((a & 255) * (1 - t) + (b & 255) * t);
    }
}
