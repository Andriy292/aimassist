package com.example.aimassist;

/** Цвета для визуалов. */
public class Colors {
    public static final String[] NAMES = {"Rainbow", "White", "Red", "Orange", "Yellow", "Green", "Cyan", "Blue", "Purple", "Pink", "Theme"};
    private static final int[] RGB = {0, 0xFFFFFF, 0xFF4040, 0xFF9020, 0xFFE030, 0x40FF60, 0x30E8FF, 0x4070FF, 0xA050FF, 0xFF60C0};

    public static int get(int i, float phase) {
        if (i <= 0) return Ui.hue(Ui.time(3.0) + phase);
        if (i >= RGB.length) return Ui.ACCENT;
        return RGB[i];
    }

    public static int hud() { return get(Config.I.hudColor, 0f); }
}
