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

    // ------------------------------------------------------------ свой шрифт (сетка 4 x 6)
    private static final String CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_.";
    private static final String[] GLYPHS = {
            "06,02,20,42,46 04,44", "00,06,36,45,44,33,03 33,42,41,30,00", "41,30,10,01,05,16,36,45", "00,06,26,44,42,20,00",
            "40,00,06,46 03,33", "40,00,06 03,33", "41,30,10,01,05,16,36,45,43,23", "00,06 40,46 03,43", "10,30 20,26 16,36",
            "40,45,36,16,05", "00,06 40,04 13,46", "00,06,46", "06,00,23,40,46", "06,00,46,40", "10,30,41,45,36,16,05,01,10",
            "06,00,30,41,42,33,03", "10,30,41,45,36,16,05,01,10 24,46", "06,00,30,41,42,33,03 23,46",
            "41,30,10,01,02,13,33,44,45,36,16,05", "00,40 20,26", "00,05,16,36,45,40", "00,26,40", "00,16,23,36,40",
            "00,46 40,06", "00,23,40 23,26", "00,40,06,46",
            "10,30,41,45,36,16,05,01,10 14,32", "11,20,26 16,36", "01,10,30,41,42,06,46", "00,40,23,43,45,36,16,05",
            "36,30,04,44", "40,00,03,33,44,45,36,06", "40,10,01,05,16,36,45,44,33,03", "00,40,16",
            "13,02,01,10,30,41,42,33,13,04,05,16,36,45,44,33", "43,13,02,01,10,30,41,45,36,06", "06,46", "26,26"};

    public static final String CYR = "АБВГДЕЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯ";
    private static final String[] CYR_GLYPHS = {
            "06,02,20,42,46 04,44", "40,00,06,36,45,44,33,03", "00,06,36,45,44,33,03 33,42,41,30,00", "40,00,06",
            "06,05,45,46 15,20,30,35", "40,00,06,46 03,33", "20,26 00,23,06 40,23,46", "01,10,30,41,42,33,44,45,36,16,05 13,33",
            "00,06,40,46", "01,06,41,46 10,30", "00,06 40,04 13,46", "06,15,20,40,46", "06,00,23,40,46", "00,06 40,46 03,43",
            "10,30,41,45,36,16,05,01,10", "06,00,40,46", "06,00,30,41,42,33,03", "41,30,10,01,05,16,36,45", "00,40 20,26",
            "00,23 40,23,16,06", "20,26 11,31,42,33,13,02,11", "00,46 40,06", "00,05,35,30 35,45,46", "00,02,13,43 40,46",
            "00,06,46,40 20,26", "00,05,35,30 20,25 35,45,46", "00,10,16,36,45,44,33,13", "00,06,16,25,24,13,03 40,46",
            "00,06,36,45,44,33,03", "01,10,30,41,45,36,16,05 43,13", "00,06 03,23 30,41,45,36,25,21,30", "46,40,10,01,02,13,43 23,06"};

    private static float advance(char ch) {
        if (ch == ' ') return 0.55f;
        if (ch == '.' || ch == ',') return 0.5f;
        return Character.isLowerCase(ch) ? 0.72f : 0.92f;
    }

    public static float textWidth(String s, float size) {
        float w = 0;
        for (char ch : s.toCharArray()) w += advance(ch) * size;
        return w - size * 0.2f;
    }

    /** size = высота буквы, bold = толщина штриха. Строчные рисуются меньшими заглавными. */
    public void text(String s, float x, float y, float size, float bold, int color) {
        for (char ch : s.toCharArray()) {
            int i = CHARS.indexOf(Character.toUpperCase(ch));
            float k = Character.isLowerCase(ch) ? 0.78f : 1f;
            float ux = size * 0.67f * k / 4, uy = size * k / 6, top = y + size * (1 - k);
            int ru = CYR.indexOf(Character.toUpperCase(ch == 'ё' ? 'е' : ch));
            String glyph = i >= 0 ? GLYPHS[i] : ru >= 0 ? CYR_GLYPHS[ru] : null;
            if (glyph != null) for (String stroke : glyph.split(" ")) {
                String[] p = stroke.split(",");
                for (int n = 0; n + 1 < p.length; n++)
                    line(x + (p[n].charAt(0) - '0') * ux, top + (p[n].charAt(1) - '0') * uy,
                            x + (p[n + 1].charAt(0) - '0') * ux, top + (p[n + 1].charAt(1) - '0') * uy, bold / 2, color, 1);
            }
            x += advance(ch) * size;
        }
    }

    private static float clamp(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        return r << 16 | g << 8 | (int) ((a & 255) * (1 - t) + (b & 255) * t);
    }
}
