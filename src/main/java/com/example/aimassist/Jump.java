package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;

/** Сам нажимает прыжок на пару тиков (для критов у Trigger Bot и Attack Aura). */
public class Jump {
    private static int ticks = 0;
    private static boolean weJump = false;

    public static void request(int t) { ticks = Math.max(ticks, t); }

    public static void apply(MinecraftClient mc) {
        KeyBinding k = mc.options.keyJump;
        if (ticks > 0) {
            ticks--;
            weJump = true;
            k.setPressed(true);
        } else if (weJump) {
            weJump = false;
            k.setPressed(Sneak.physical(mc, k)); // вернуть то, что реально держит игрок
        }
    }
}
