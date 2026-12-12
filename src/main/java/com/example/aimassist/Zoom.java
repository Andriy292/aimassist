package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;

/** Zoom на кнопку (по умолчанию Z): плавное приближение, пока кнопка зажата. */
public class Zoom {
    public static KeyBinding key;
    private static double cur = 1.0;

    public static double factor() { return cur; }

    /** Вызывается каждый кадр. */
    public static void frame(MinecraftClient mc) {
        double target = (Config.I.zoomEnabled && key != null && mc.currentScreen == null && key.isPressed())
                ? Config.I.zoomFactor : 1.0;
        cur += (target - cur) * 0.25;
        if (Math.abs(cur - target) < 0.005) cur = target;
    }
}
