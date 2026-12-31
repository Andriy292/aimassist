package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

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
    public static String crystal = "";
    public static String elytra = "";

    public static void hud(DrawContext ctx, float td) {
        Config c = Config.I;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!c.debug || mc.player == null || mc.options.hudHidden) return;

        List<String> lines = new ArrayList<>();
        if (c.enabled || c.auraCamera()) lines.add((c.auraCamera() ? "AURA: " : "AIM: ") + aim);
        if (c.triggerEnabled || c.auraCamera()) lines.add("TRIG: " + trig);
        if (c.oreEnabled) lines.add("ORE: " + ore);
        if (c.bridgeEnabled) lines.add("BRIDGE: " + bridge);
        if (c.auraEnabled && !c.auraCamera()) lines.add("AURA: " + aura);
        if (c.crystalEnabled) lines.add("CRYSTAL: " + crystal);
        if (c.elytraTarget) lines.add("ELYTRA: " + elytra);
        if (c.chatCoords) lines.add("CHAT: " + chat);
        if (lines.isEmpty()) return;

        TextRenderer tr = mc.textRenderer;
        int sw = mc.getWindow().getScaledWidth();
        int y = 4;
        for (String s : lines) {
            ctx.drawTextWithShadow(tr, s, sw - tr.getWidth(s) - 4, y, 0xFFFFFFFF);
            y += 10;
        }
    }
}
