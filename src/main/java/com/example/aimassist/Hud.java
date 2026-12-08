package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

/** Водяной знак Sder alpha, счётчик FPS и Target HUD (за кем сейчас бьёшь). */
public class Hud {
    private static int frames, fps;
    private static long lastSec = System.nanoTime();

    public static void hud(MatrixStack ms, float td) {
        Config c = Config.I;
        MinecraftClient mc = MinecraftClient.getInstance();

        frames++;
        long now = System.nanoTime();
        if (now - lastSec >= 1_000_000_000L) { fps = frames; frames = 0; lastSec = now; }

        if (mc.player == null || mc.options.hudHidden) return;
        TextRenderer tr = mc.textRenderer;

        if (mc.currentScreen == null) {
            int y = 4;
            if (c.watermark) {
                int w = tr.getWidth("Sder alpha") + 10;
                Ui.rounded(ms, 4, y, 4 + w, y + 14, 4, 0xB0000000);
                tr.drawWithShadow(ms, "Sder", 9, y + 3, 0xFF000000 | Ui.ACCENT);
                tr.drawWithShadow(ms, "alpha", 9 + tr.getWidth("Sder "), y + 3, 0xFFB0B0B0);
                y += 18;
            }
            if (c.fpsCounter) {
                String s = "FPS " + fps;
                int w = tr.getWidth(s) + 10;
                Ui.rounded(ms, 4, y, 4 + w, y + 14, 4, 0xB0000000);
                int col = fps >= 50 ? 0xFF60FF60 : (fps >= 25 ? 0xFFFFD040 : 0xFFFF5050);
                tr.drawWithShadow(ms, s, 9, y + 3, col);
            }
            if (c.targetHud) targetHud(ms, mc, tr);
        }
    }

    private static void targetHud(MatrixStack ms, MinecraftClient mc, TextRenderer tr) {
        Entity t = AimAssist.target();
        if (t == null && mc.crosshairTarget != null && mc.crosshairTarget.getType() == HitResult.Type.ENTITY) {
            t = ((EntityHitResult) mc.crosshairTarget).getEntity();
        }
        if (!(t instanceof LivingEntity) && Feedback.tracked != null
                && System.currentTimeMillis() - Feedback.trackedMs < 2500) {
            t = Feedback.tracked;
        }
        if (!(t instanceof LivingEntity)) return;
        LivingEntity le = (LivingEntity) t;

        int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
        int w = 134, h = 38, x = sw / 2 + 28, y = sh / 2 + 12;
        Ui.rounded(ms, x, y, x + w, y + h, 6, 0xC8000000);

        tr.drawWithShadow(ms, le.getName().getString(), x + 8, y + 6, 0xFFFFFFFF);

        float hp = le.getHealth(), max = Math.max(1.0f, le.getMaxHealth());
        double ratio = Math.max(0.0, Math.min(1.0, hp / max));
        int bx = x + 8, by = y + 20, bw = w - 16;
        Ui.rounded(ms, bx, by, bx + bw, by + 6, 3, 0xFF2A2A2A);
        Ui.rounded(ms, bx, by, bx + Math.max(6, (int) (bw * ratio)), by + 6, 3,
                0xFF000000 | Ui.mix(0xFF3030, 0x30FF30, ratio));

        String info = String.format("%.1f / %.0f", hp, max) + "   " + String.format("%.1f m", mc.player.distanceTo(le));
        tr.drawWithShadow(ms, info, x + 8, y + 28, 0xFFB0B0B0);
    }
}
