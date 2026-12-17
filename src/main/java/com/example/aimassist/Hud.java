package com.example.aimassist;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

import java.util.ArrayList;
import java.util.List;

/** Watermark (+FPS, +ping), список клавиш и красивый Target HUD. */
public class Hud {
    private static int frames, fps;
    private static long lastSec = System.nanoTime();
    private static double thAlpha = 0;
    private static LivingEntity thTarget = null;

    public static void hud(MatrixStack ms, float td) {
        Config c = Config.I;
        MinecraftClient mc = MinecraftClient.getInstance();

        frames++;
        long now = System.nanoTime();
        if (now - lastSec >= 1_000_000_000L) { fps = frames; frames = 0; lastSec = now; }

        if (mc.player == null || mc.options.hudHidden || mc.currentScreen != null) return;
        TextRenderer tr = mc.textRenderer;
        int sw = mc.getWindow().getScaledWidth();

        // ---------- Watermark по центру сверху (слева на телефоне закрыто кнопками лаунчера) ----------
        List<String> parts = new ArrayList<>();
        if (c.watermark) parts.add("Sder alpha");
        if (c.fpsCounter) parts.add(fps + " fps");
        if (c.pingCounter) parts.add(ping(mc) + " ms");
        if (!parts.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.size(); i++) { if (i > 0) sb.append("  |  "); sb.append(parts.get(i)); }
            String text = sb.toString();
            int w = tr.getWidth(text) + 14;
            int x = (sw - w) / 2, y = 4;
            Ui.rounded(ms, x, y, x + w, y + 15, 7, 0xC8000000);
            int tx = x + 7;
            for (int i = 0; i < parts.size(); i++) {
                String s = parts.get(i);
                int col = (c.watermark && i == 0) ? (0xFF000000 | Ui.ACCENT) : 0xFFE0E0E0;
                tr.drawWithShadow(ms, s, tx, y + 4, col);
                tx += tr.getWidth(s);
                if (i < parts.size() - 1) { tr.drawWithShadow(ms, "  |  ", tx, y + 4, 0xFF707070); tx += tr.getWidth("  |  "); }
            }
        }

        if (c.keybindHud) keybinds(ms, mc, tr);
        if (c.targetHud) targetHud(ms, mc, tr);
    }

    private static int ping(MinecraftClient mc) {
        try {
            PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            return e == null ? 0 : e.getLatency();
        } catch (Exception ex) {
            return 0;
        }
    }

    // ---------- Список клавиш и состояние функций ----------
    private static void keybinds(MatrixStack ms, MinecraftClient mc, TextRenderer tr) {
        Config c = Config.I;
        Object[][] items = {
                {"Aim Assist", AimAssistMod.toggleKey, c.enabled},
                {"Trigger Bot", AimAssistMod.triggerKey, c.triggerEnabled},
                {"Attack Aura", AimAssistMod.auraKey, c.auraEnabled},
                {"Zoom", AimAssistMod.zoomKey, c.zoomEnabled},
                {"Firework", AimAssistMod.fireworkKey, c.elytraTarget},
                {"Auto Bamboo", AimAssistMod.bambooKey, c.bambooEnabled},
                {"Menu", AimAssistMod.menuKey, true}
        };
        int w = 0;
        for (Object[] it : items) w = Math.max(w, tr.getWidth((String) it[0]) + tr.getWidth(keyName((KeyBinding) it[1])) + 34);
        int x = 6, y = 40, rowH = 11, h = items.length * rowH + 8;
        Ui.rounded(ms, x, y, x + w, y + h, 6, 0xA8000000);
        for (int i = 0; i < items.length; i++) {
            int ry = y + 5 + i * rowH;
            boolean on = (Boolean) items[i][2];
            DrawableHelper.fill(ms, x + 6, ry + 2, x + 9, ry + 5, on ? 0xFF50E070 : 0xFF6A6A6A);
            tr.drawWithShadow(ms, (String) items[i][0], x + 13, ry, on ? 0xFFFFFFFF : 0xFFA0A0A0);
            String k = "[" + keyName((KeyBinding) items[i][1]) + "]";
            tr.drawWithShadow(ms, k, x + w - 6 - tr.getWidth(k), ry, 0xFF000000 | Ui.ACCENT);
        }
    }

    private static String keyName(KeyBinding k) {
        try { return k.getBoundKeyLocalizedText().getString(); } catch (Exception e) { return "?"; }
    }

    // ---------- Target HUD ----------
    private static void targetHud(MatrixStack ms, MinecraftClient mc, TextRenderer tr) {
        Entity t = AimAssist.target();
        if (t == null && mc.crosshairTarget != null && mc.crosshairTarget.getType() == HitResult.Type.ENTITY) {
            t = ((EntityHitResult) mc.crosshairTarget).getEntity();
        }
        if (!(t instanceof LivingEntity) && Feedback.tracked != null
                && System.currentTimeMillis() - Feedback.trackedMs < 2500) {
            t = Feedback.tracked;
        }
        if (t instanceof LivingEntity) {
            thTarget = (LivingEntity) t;
            thAlpha += (1.0 - thAlpha) * 0.25;
        } else {
            thAlpha += (0.0 - thAlpha) * 0.15;
            if (thAlpha < 0.03) { thTarget = null; thAlpha = 0; }
        }
        if (thTarget == null) return;
        LivingEntity le = thTarget;
        double al = thAlpha;

        int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
        int w = 156, h = 62, x = sw / 2 + 26, y = sh / 2 + 10 + (int) ((1 - al) * 8);
        Ui.rounded(ms, x, y, x + w, y + h, 8, Ui.argb((int) (0xD0 * al), 0x000000));

        // 2D-голова (лицо скина), краснеет при уроне и возвращается к норме
        int hx = x + 7, hy = y + 7, hs = 26;
        double flash = Math.min(1.0, le.hurtTime / 10.0);
        if (le instanceof AbstractClientPlayerEntity) {
            RenderSystem.enableTexture();
            RenderSystem.enableBlend();
            RenderSystem.color4f(1.0f, (float) (1.0 - 0.75 * flash), (float) (1.0 - 0.75 * flash), (float) al);
            mc.getTextureManager().bindTexture(((AbstractClientPlayerEntity) le).getSkinTexture());
            DrawableHelper.drawTexture(ms, hx, hy, hs, hs, 8.0f, 8.0f, 8, 8, 64, 64);
            DrawableHelper.drawTexture(ms, hx, hy, hs, hs, 40.0f, 8.0f, 8, 8, 64, 64);
            RenderSystem.color4f(1.0f, 1.0f, 1.0f, 1.0f);
        } else {
            Ui.rounded(ms, hx, hy, hx + hs, hy + hs, 5, Ui.argb((int) (0xFF * al), Ui.mix(0x3A3A3A, 0xFF3030, flash)));
            String ch = le.getName().getString().isEmpty() ? "?" : le.getName().getString().substring(0, 1).toUpperCase();
            tr.drawWithShadow(ms, ch, hx + (hs - tr.getWidth(ch)) / 2, hy + 9, Ui.argb((int) (0xFF * al), 0xFFFFFF));
        }

        int tx = x + 40;
        tr.drawWithShadow(ms, le.getName().getString(), tx, y + 7, Ui.argb((int) (0xFF * al), 0xFFFFFF));

        float hp = le.getHealth(), max = Math.max(1.0f, le.getMaxHealth());
        double ratio = Math.max(0.0, Math.min(1.0, hp / max));
        int bw = w - 48;
        Ui.rounded(ms, tx, y + 19, tx + bw, y + 25, 3, Ui.argb((int) (0xFF * al), 0x2A2A2A));
        Ui.rounded(ms, tx, y + 19, tx + Math.max(6, (int) (bw * ratio)), y + 25, 3,
                Ui.argb((int) (0xFF * al), Ui.mix(0xFF3030, 0x30FF30, ratio)));

        float ago = Feedback.hpAgo(le, System.currentTimeMillis());
        String info = String.format("%.1f/%.0f", hp, max) + "  " + String.format("%.1fm", mc.player.distanceTo(le))
                + "  1m ago: " + (ago < 0 ? "-" : String.format("%.1f", ago));
        tr.drawWithShadow(ms, info, tx, y + 29, Ui.argb((int) (0xFF * al), 0xB0B0B0));

        // броня и предмет в руке
        if (al > 0.5) {
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            int ix = x + 7;
            for (EquipmentSlot s : slots) {
                ItemStack st = le.getEquippedStack(s);
                if (!st.isEmpty()) mc.getItemRenderer().renderGuiItemIcon(st, ix, y + 42);
                ix += 19;
            }
            ItemStack hand = le.getMainHandStack();
            if (!hand.isEmpty()) mc.getItemRenderer().renderGuiItemIcon(hand, ix + 6, y + 42);
        }
        RenderSystem.enableTexture();
    }
}
