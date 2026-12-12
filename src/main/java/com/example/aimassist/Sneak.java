package com.example.aimassist;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;

/** Общий "нажиматель" шифта: Safe Walk и Auto Bridge просят шифт, а здесь он нажимается и отпускается. */
public class Sneak {
    private static boolean wanted = false, weSneak = false;

    public static void begin() { wanted = false; }

    public static void want() { wanted = true; }

    public static void apply(MinecraftClient mc) {
        KeyBinding k = mc.options.keySneak;
        if (wanted) {
            weSneak = true;
            k.setPressed(true);
        } else if (weSneak) {
            weSneak = false;
            k.setPressed(physical(mc, k)); // вернуть то, что реально держит игрок
        }
    }

    private static boolean physical(MinecraftClient mc, KeyBinding k) {
        try {
            return InputUtil.isKeyPressed(mc.getWindow().getHandle(), KeyBindingHelper.getBoundKeyOf(k).getCode());
        } catch (Exception e) {
            return false;
        }
    }
}
