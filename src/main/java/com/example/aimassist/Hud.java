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
    private static String[] wmTop = new String[0], wmBottom = new String[0];
    private static long wmAt = 0;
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

        // ---------- Watermark: плашки по центру сверху ----------
        long nowMs = System.currentTimeMillis();
        if (nowMs - wmAt > 250) { wmAt = nowMs; refreshWatermark(mc, c); }
        pills(ms, tr, wmTop, sw, 3);
        pills(ms, tr, wmBottom, sw, 20);

        if (c.keybindHud) keybinds(ms, mc, tr);
        if (c.targetHud) targetHud(ms, mc, tr);
    }

    private static void refreshWatermark(MinecraftClient mc, Config c) {
        List<String> top = new ArrayList<>(), bottom = new ArrayList<>();
        if (c.watermark) {
            top.add("Sder alpha");
            top.add(mc.getSession().getUsername());
        }
        if (c.fpsCounter) top.add(fps + " Fps");
        if (c.pingCounter) top.add(ping(mc) + " Ping");
        if (c.watermark) {
            bottom.add((int) Math.floor(mc.player.getX()) + " " + (int) Math.floor(mc.player.getY())
                    + " " + (int) Math.floor(mc.player.getZ()));
            double dx = mc.player.getX() - mc.player.prevX, dz = mc.player.getZ() - mc.player.prevZ;
            bottom.add(String.format("%.1f Bps", Math.sqrt(dx * dx + dz * dz) * 20));
        }
        wmTop = top.toArray(new String[0]);
        wmBottom = bottom.toArray(new String[0]);
    }

    private static void pills(MatrixStack ms, TextRenderer tr, String[] parts, int sw, int y) {
        if (parts.length == 0) return;
        int total = -3;
        for (String p : parts) total += tr.getWidth(p) + 18 + 3;
        int x = (sw - total) / 2;
        for (int i = 0; i < parts.length; i++) {
            int w = tr.getWidth(parts[i]) + 18;
            Ui.rounded(ms, x, y, x + w, y + 15, 5, 0xD00E0B12);
            Ui.rounded(ms, x + 5, y + 5, x + 10, y + 10, 2, 0xFF000000 | Colors.hud());
            tr.drawWithShadow(ms, parts[i], x + 13, y + 4, 0xFFF0F0F0);
            x += w + 3;
        }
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
    private static final String[] KB_LABELS = {"Aim Assist", "Trigger Bot", "Attack Aura", "Zoom", "Firework", "Auto Bamboo", "Dance", "Menu"};
    private static final String[] kbKeys = new String[KB_LABELS.length];
    private static final int[] kbLabelW = new int[KB_LABELS.length], kbKeyW = new int[KB_LABELS.length];
    private static int kbW = 0;
    private static long kbAt = 0;

    private static void keybinds(MatrixStack ms, MinecraftClient mc, TextRenderer tr) {
        Config c = Config.I;
        long now = System.currentTimeMillis();
        if (now - kbAt > 1000) {
            kbAt = now;
            KeyBinding[] keys = {AimAssistMod.toggleKey, AimAssistMod.triggerKey, AimAssistMod.auraKey, AimAssistMod.zoomKey,
                    AimAssistMod.fireworkKey, AimAssistMod.bambooKey, AimAssistMod.danceKey, AimAssistMod.menuKey};
            kbW = 0;
            for (int i = 0; i < KB_LABELS.length; i++) {
                kbKeys[i] = "[" + keyName(keys[i]) + "]";
                kbLabelW[i] = tr.getWidth(KB_LABELS[i]);
                kbKeyW[i] = tr.getWidth(kbKeys[i]);
                kbW = Math.max(kbW, kbLabelW[i] + kbKeyW[i] + 34);
            }
        }
        boolean[] on = {c.enabled, c.triggerEnabled, c.auraEnabled, c.zoomEnabled, c.elytraTarget,
                c.bambooEnabled, c.danceEnabled, true};
        int x = 6, y = 40, rowH = 11, h = KB_LABELS.length * rowH + 8;
        Ui.rounded(ms, x, y, x + kbW, y + h, 6, 0xA8000000);
        for (int i = 0; i < KB_LABELS.length; i++) {
            int ry = y + 5 + i * rowH;
            DrawableHelper.fill(ms, x + 6, ry + 2, x + 9, ry + 5, on[i] ? 0xFF50E070 : 0xFF6A6A6A);
            tr.drawWithShadow(ms, KB_LABELS[i], x + 13, ry, on[i] ? 0xFFFFFFFF : 0xFFA0A0A0);
            tr.drawWithShadow(ms, kbKeys[i], x + kbW - 6 - kbKeyW[i], ry, 0xFF000000 | Colors.hud());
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
