package com.example.aimassist;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.hit.HitResult;

/** Auto Clicker: пока зажата кнопка атаки, сам кликает с нужным CPS (по умолчанию — только когда прицел на сущности). */
public class AutoClicker {
    private static long next = 0;

    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        if (!c.clickerEnabled || mc.player == null || mc.world == null || mc.currentScreen != null) return;
        if (c.oreEnabled || c.bridgeEnabled) return;
        if (!mc.options.attackKey.isPressed()) return;
        if (c.clickerOnlyEntity && (mc.crosshairTarget == null || mc.crosshairTarget.getType() != HitResult.Type.ENTITY)) return;

        long now = System.currentTimeMillis();
        if (now < next) return;
        next = now + (long) (1000.0 / Math.max(1.0, c.clickerCps) * (0.85 + Math.random() * 0.3));
        KeyBinding.onKeyPressed(KeyBindingHelper.getBoundKeyOf(mc.options.attackKey));
        Feedback.lastAttackMs = now;
    }
}
