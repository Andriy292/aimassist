package com.example.sder;

public class Colors {
    public static final String[] NAMES = {"Rainbow", "White", "Red", "Orange", "Yellow", "Green", "Cyan", "Blue", "Purple", "Pink"};
    private static final int[] RGB = {0, 0xFFFFFF, 0xFF4040, 0xFF9020, 0xFFE030, 0x40FF60, 0x30E8FF, 0x4070FF, 0xA050FF, 0xF06ACD};

    public static int get(int i, float phase) {
        if (i > 0 && i < RGB.length) return 0xFF000000 | RGB[i];
        float h = ((System.currentTimeMillis() % 3000L) / 3000f + phase) % 1f;
        return 0xFF000000 | java.awt.Color.HSBtoRGB(h, 0.6f, 1f);
    }
}
