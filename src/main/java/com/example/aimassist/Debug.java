package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.util.math.MatrixStack;

import java.util.ArrayList;
import java.util.List;

/** Маленький экран справа сверху: показывает, что сейчас делает каждая функция и почему не срабатывает. */
public class Debug {
    public static String aim = "";
    public static String trig = "";
    public static String ore = "";
    public static String chat = "";
    public static String bridge = "";
    public static String aura = "";
    public static String elytra = "";

    public static void hud(MatrixStack ms, float td) {
        Config c = Config.I;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!c.debug || mc.player == null || mc.options.hudHidden) return;

        List<String> lines = new ArrayList<>();
        if (c.enabled || (c.auraEnabled && c.auraMode == 1)) lines.add(((c.auraEnabled && c.auraMode == 1) ? "AURA: " : "AIM: ") + aim);
        if (c.triggerEnabled || (c.auraEnabled && c.auraMode == 1)) lines.add("TRIG: " + trig);
        if (c.oreEnabled) lines.add("ORE: " + ore);
        if (c.bridgeEnabled) lines.add("BRIDGE: " + bridge);
        if (c.auraEnabled && c.auraMode == 0) lines.add("AURA: " + aura);
        if (c.elytraTarget) lines.add("ELYTRA: " + elytra);
        if (c.chatCoords) lines.add("CHAT: " + chat);
        if (lines.isEmpty()) return;

        TextRenderer tr = mc.textRenderer;
        int sw = mc.getWindow().getScaledWidth();
        int y = 4;
        for (String s : lines) {
            tr.drawWithShadow(ms, s, sw - tr.getWidth(s) - 4, y, 0xFFFFFF);
            y += 10;
        }
    }
}
