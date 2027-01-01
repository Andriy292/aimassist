package com.example.sder;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;

import java.io.InputStream;

/** Шрифт Inter (лицензия OFL), заранее нарисованный в textures/font.png. */
public class Glyphs {
    public static final String CHARS = "!\"#$%&'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\\]^_`abcdefghijklmnopqrstuvwxyz{|}~АБВГДЕЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯабвгдежзийклмнопрстуфхцчшщъыьэюяЁёІіЇїЄє";
    private static final int[] ADV = {21,33,41,42,64,42,21,24,24,35,43,20,30,20,24,42,27,40,41,43,40,41,37,41,41,20,21,43,43,43,35,64,47,42,47,46,39,38,48,48,18,37,45,36,59,49,49,41,49,42,42,42,47,47,65,46,46,42,24,24,24,31,30,22,37,40,37,40,38,25,40,39,17,17,36,17,58,39,39,40,40,25,35,23,39,38,54,36,38,36,29,23,29,43,47,41,42,37,55,39,66,41,49,49,45,48,59,48,49,48,41,47,42,43,53,46,48,45,63,64,53,58,42,47,66,42,37,39,37,29,42,38,54,33,39,39,36,38,51,39,39,39,40,37,32,38,48,36,41,38,54,56,43,50,37,37,55,36,39,38,18,17,18,17,47,37};
    private static byte[] alpha;
    private static int w, h;

    public static float advance(char c, float em) {
        int i = CHARS.indexOf(c);
        return (i < 0 ? 18 : ADV[i]) * em / 64f;
    }

    private static void load() {
        if (alpha != null) return;
        try (InputStream in = MinecraftClient.getInstance().getResourceManager()
                .open(Identifier.of("sderalpha", "textures/font.png"));
             NativeImage img = NativeImage.read(in)) {
            w = img.getWidth();
            h = img.getHeight();
            alpha = new byte[w * h];
            for (int y = 0; y < h; y++)
                for (int x = 0; x < w; x++) alpha[y * w + x] = (byte) (img.getColorArgb(x, y) >>> 24);
        } catch (Exception e) {
            w = h = 1;
            alpha = new byte[1];
        }
    }

    public static int cell(float em) { return (int) Math.ceil(em * 1.25f) + 1; }

    /** Прозрачность пикселя (x, y) буквы i при размере em: среднее по площади, без лесенок. */
    public static int sample(int i, int x, int y, float em) {
        load();
        float step = 64f / em;
        int cx = (i % 16) * 80, cy = (i / 16) * 80, sum = 0, n = Math.max(2, (int) Math.ceil(step));
        for (int a = 0; a < n; a++)
            for (int b = 0; b < n; b++) {
                int sx = (int) ((x + (a + 0.5f) / n) * step), sy = (int) ((y + (b + 0.5f) / n) * step);
                if (sx < 80 && sy < 80 && cx + sx < w && cy + sy < h) sum += alpha[(cy + sy) * w + cx + sx] & 255;
            }
        return sum / (n * n);
    }
}
