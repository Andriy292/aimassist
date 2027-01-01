package com.example.sder;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.ArrayDeque;
import java.util.regex.Pattern;

/** Hitboxes, Zoom, Dance, Chat Coords, FPS Boost, Debug HUD. */
public class Extras {
    public static boolean zoomKey = false;
    private static final ArrayDeque<String> coords = new ArrayDeque<>();
    private static final Pattern XYZ = Pattern.compile("(-?\\d{1,7})[ ,]+(-?\\d{1,3})[ ,]+(-?\\d{1,7})");

    public static float hitbox(Entity e) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!Mod.HITBOX.on || mc.world == null || mc.world.getEntityById(e.getId()) != e || e == mc.player || !(e instanceof LivingEntity)) return 0;
        boolean ok = Mod.PLAYERS.on && e instanceof PlayerEntity || Mod.MOBS.on && e instanceof MobEntity;
        return ok ? (float) Mod.HITBOX.opt(0) : 0;
    }

    public static float zoom() { return Mod.ZOOM.on || zoomKey ? (float) Mod.ZOOM.opt(0) : 1; }

    public static void dance(BipedEntityModel<?> m, int id) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!Mod.DANCE.on || mc.player == null || id != mc.player.getId()) return;
        float t = (System.currentTimeMillis() % 100000) / 1000f * 5f * (float) Mod.DANCE.opt(0);
        float s = (float) Math.sin(t), c = (float) Math.cos(t);
        m.rightArm.pitch = -2.2f + s * 0.7f;
        m.rightArm.roll = 0.3f + c * 0.3f;
        m.leftArm.pitch = -2.2f - s * 0.7f;
        m.leftArm.roll = -0.3f + c * 0.3f;
        m.head.roll = s * 0.25f;
        m.body.yaw = s * 0.25f;
        m.rightLeg.roll = Math.max(0, s) * 0.3f;
        m.leftLeg.roll = Math.min(0, s) * 0.3f;
    }

    private static void chat(String text) {
        if (!Mod.COORDS.on) return;
        var m = XYZ.matcher(text);
        if (!m.find()) return;
        String who = text.length() > 24 ? text.substring(0, 24) : text;
        coords.addLast(who.substring(0, Math.min(who.length(), Math.max(0, m.start()))).trim()
                + " " + m.group(1) + " " + m.group(2) + " " + m.group(3));
        while (coords.size() > 4) coords.removeFirst();
    }

    public static void init() {
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> { if (!overlay) chat(message.getString()); });
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> chat(message.getString()));
    }

    // FPS Boost: запоминаем настройки и возвращаем при выключении
    private static boolean boosted = false, oldShadows;
    private static int oldDistance;
    private static CloudRenderMode oldClouds;

    public static void tick(MinecraftClient mc) {
        if (Mod.BOOST.on && !boosted) {
            boosted = true;
            oldShadows = mc.options.getEntityShadows().getValue();
            oldDistance = mc.options.getViewDistance().getValue();
            oldClouds = mc.options.getCloudRenderMode().getValue();
            mc.options.getEntityShadows().setValue(false);
            mc.options.getViewDistance().setValue(Math.min(oldDistance, 6));
            mc.options.getCloudRenderMode().setValue(CloudRenderMode.OFF);
        } else if (!Mod.BOOST.on && boosted) {
            boosted = false;
            mc.options.getEntityShadows().setValue(oldShadows);
            mc.options.getViewDistance().setValue(oldDistance);
            mc.options.getCloudRenderMode().setValue(oldClouds);
        }
    }

    public static void hud(DrawContext c, MinecraftClient mc) {
        int y = c.getScaledWindowHeight() - 60;
        if (Mod.COORDS.on) for (String s : coords) {
            R.text(c, s, 4, y, 7, 0xFFFFE080);
            y -= 11;
        }
        if (!Mod.DEBUG.on) return;
        Runtime r = Runtime.getRuntime();
        int on = 0;
        for (Mod m : Mod.values()) if (m.on) on++;
        String[] lines = {"FPS " + mc.getCurrentFps(), "RAM " + (r.totalMemory() - r.freeMemory()) / 1048576 + " / " + r.maxMemory() / 1048576 + " MB",
                "Modules " + on, String.format("XYZ %.1f %.1f %.1f", mc.player.getX(), mc.player.getY(), mc.player.getZ()),
                String.format("Yaw %.1f Pitch %.1f", mc.player.getYaw(), mc.player.getPitch())};
        int ly = c.getScaledWindowHeight() / 2;
        for (String s : lines) {
            R.text(c, s, 4, ly, 7, 0xFFFFFFFF);
            ly += 11;
        }
    }
}
