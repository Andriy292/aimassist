package com.example.sder;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;

/** HUD и визуалы: точки мира переводятся в экранные и рисуются поверх игры. */
public class Visuals {
    private static Vec3d cam, fwd, right, up;
    private static double scale;
    private static int sw, sh;
    private static final ArrayDeque<Vec3d> trail = new ArrayDeque<>();
    private static long trailAt = 0;

    private static LivingEntity last;
    private static long lastAt = 0;

    /** Вызывается перед ударом: звук и цель для Target HUD. */
    public static void onHit(Entity e) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!(e instanceof LivingEntity l)) return;
        last = l;
        lastAt = System.currentTimeMillis();
        if (!Mod.HITSOUND.on) return;
        int s = (int) Mod.HITSOUND.opt(0);
        mc.player.playSound(s == 0 ? SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP
                : s == 1 ? SoundEvents.ENTITY_ARROW_HIT_PLAYER : SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 0.7f, 1.3f);
    }

    private static boolean dead = false;
    private static void targetStuff(DrawContext c, MinecraftClient mc) {
        if (last == null || System.currentTimeMillis() - lastAt > 3000) return;
        if (!last.isAlive() && !dead && Mod.KILLFX.on) {
            int k = (int) Mod.KILLFX.opt(0);
            var type = k == 0 ? ParticleTypes.FLAME : k == 1 ? ParticleTypes.HEART : ParticleTypes.TOTEM_OF_UNDYING;
            for (int i = 0; i < 30; i++)
                mc.world.addParticleClient(type, false, false, last.getX() + Math.random() - 0.5, last.getY() + Math.random() * 2,
                        last.getZ() + Math.random() - 0.5, 0, 0.1, 0);
        }
        dead = !last.isAlive();
        if (!Mod.TARGETHUD.on) return;
        int x = sw / 2 + 14, y = sh / 2 + 10;
        float k = Math.max(0, Math.min(1, last.getHealth() / last.getMaxHealth()));
        shownHp += (k - shownHp) * 0.15f;      // полоска HP убывает плавно
        Draw.round(c, x, y, x + 140, y + 46, 8, 0xE00E0B12);
        var entry = last instanceof PlayerEntity ? mc.getNetworkHandler().getPlayerListEntry(last.getUuid()) : null;
        if (entry != null) PlayerSkinDrawer.draw(c, entry.getSkinTextures(), x + 6, y + 7, 32);
        else {
            Draw.round(c, x + 6, y + 7, x + 38, y + 39, 6, 0xFF2A2430);
            String first = last.getName().getString().isEmpty() ? "?" : last.getName().getString().substring(0, 1);
            c.drawTextWithShadow(mc.textRenderer, first, x + 19, y + 19, 0xFFF06ACD);
        }
        if (last.hurtTime > 0) c.fill(x + 6, y + 7, x + 38, y + 39, 0x70FF2030);
        c.drawTextWithShadow(mc.textRenderer, mc.textRenderer.trimToWidth(last.getName().getString(), 92), x + 44, y + 5, 0xFFFFFFFF);
        int ix = x + 43;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                EquipmentSlot.FEET, EquipmentSlot.MAINHAND}) {
            var st = last.getEquippedStack(slot);
            if (!st.isEmpty()) { c.drawItem(st, ix, y + 15); ix += 17; }
        }
        Draw.round(c, x + 44, y + 33, x + 134, y + 41, 3, 0xFF2A2430);
        Draw.round(c, x + 44, y + 33, x + 44 + (int) (90 * shownHp), y + 41, 3, 0xFFF06ACD);
        c.drawTextWithShadow(mc.textRenderer, String.format("%.1f", last.getHealth()), x + 76, y + 33, 0xFFFFFFFF);
    }

    private static float shownHp = 1f;

    private static double[] project(Vec3d w) {
        Vec3d d = w.subtract(cam);
        double z = d.dotProduct(fwd);
        if (z < 0.3) return null;
        return new double[]{sw / 2.0 + d.dotProduct(right) / z * scale, sh / 2.0 - d.dotProduct(up) / z * scale};
    }

    private static void line(DrawContext c, Vec3d a, Vec3d b, int color) {
        double[] p = project(a), q = project(b);
        if (p != null && q != null) Draw.line(c, p[0], p[1], q[0], q[1], color);
    }

    public static void render(DrawContext c, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) return;
        sw = c.getScaledWindowWidth();
        sh = c.getScaledWindowHeight();

        // камера (в режиме F5 считаем её в 4 блоках позади или впереди)
        double yaw = Math.toRadians(p.getYaw()), pitch = Math.toRadians(p.getPitch());
        fwd = new Vec3d(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
        right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        up = right.crossProduct(fwd);
        cam = p.getCameraPosVec(delta);
        boolean third = !mc.options.getPerspective().isFirstPerson();
        if (third) {
            if (mc.options.getPerspective().isFrontView()) {
                cam = cam.add(fwd.multiply(4));
                fwd = fwd.multiply(-1);
                right = right.multiply(-1);
            } else cam = cam.subtract(fwd.multiply(4));
        }
        scale = sh / (2 * Math.tan(Math.toRadians(mc.options.getFov().getValue()) / 2));

        if (Mod.ESP.on || Mod.SKELETON.on || Mod.HAT.on) {
            int n = 0;
            for (Entity e : mc.world.getEntities()) {
                if (!(e instanceof LivingEntity l) || !l.isAlive() || e == p && !third) continue;
                if (p.squaredDistanceTo(e) > 48 * 48 || n++ > 30) continue;
                boolean target = Mod.PLAYERS.on && e instanceof PlayerEntity || Mod.MOBS.on && e instanceof MobEntity;
                Vec3d at = l.getLerpedPos(delta);
                double h = l.getHeight(), w = l.getWidth();
                if (Mod.HAT.on && e instanceof PlayerEntity) hat(c, at.add(0, h, 0));
                if (!target || e == p) continue;
                if (Mod.ESP.on) box(c, at, h, w, Mod.ESP.color(0));
                if (Mod.SKELETON.on) skeleton(c, l, at, h, w, Mod.SKELETON.color(0));
            }
        }
        if (Mod.TRAIL.on) trail(c, p, delta, third);
        hud(c, mc);
        targetStuff(c, mc);
    }

    private static void box(DrawContext c, Vec3d at, double h, double w, int color) {
        double[] top = project(at.add(0, h + 0.1, 0)), bot = project(at);
        double z = at.add(0, h / 2, 0).subtract(cam).dotProduct(fwd);
        if (top == null || bot == null || z < 0.3) return;
        double half = w * 0.65 * scale / z, x = (top[0] + bot[0]) / 2;
        Draw.line(c, x - half, top[1], x + half, top[1], color);
        Draw.line(c, x - half, bot[1], x + half, bot[1], color);
        Draw.line(c, x - half, top[1], x - half, bot[1], color);
        Draw.line(c, x + half, top[1], x + half, bot[1], color);
    }

    private static void skeleton(DrawContext c, LivingEntity e, Vec3d at, double h, double w, int color) {
        double yaw = Math.toRadians(e.bodyYaw);
        Vec3d side = new Vec3d(Math.cos(yaw), 0, Math.sin(yaw));
        Vec3d hip = at.add(0, h * 0.4, 0), neck = at.add(0, h * 0.75, 0);
        Vec3d sh2 = side.multiply(w * 0.55), leg = side.multiply(w * 0.2);
        line(c, hip, neck, color);
        line(c, neck, at.add(0, h * 0.95, 0), color);
        line(c, neck.subtract(sh2), neck.add(sh2), color);
        line(c, neck.subtract(sh2), hip.subtract(sh2), color);
        line(c, neck.add(sh2), hip.add(sh2), color);
        line(c, hip.subtract(leg), hip.add(leg), color);
        line(c, hip.subtract(leg), at.subtract(leg), color);
        line(c, hip.add(leg), at.add(leg), color);
    }

    private static void hat(DrawContext c, Vec3d head) {
        Vec3d apex = head.add(0, 0.32, 0), prev = null;
        for (int i = 0; i <= 24; i++) {
            double a = Math.PI * 2 * i / 24;
            Vec3d rim = head.add(Math.cos(a) * 0.62, -0.04, Math.sin(a) * 0.62);
            int color = Mod.HAT.color(i / 24f);
            line(c, apex, rim, color);
            if (prev != null) line(c, prev, rim, color);
            prev = rim;
        }
    }

    private static void trail(DrawContext c, ClientPlayerEntity p, float delta, boolean third) {
        if (System.currentTimeMillis() - trailAt > 50) {
            trailAt = System.currentTimeMillis();
            trail.addLast(p.getLerpedPos(delta));
            while (trail.size() > Mod.TRAIL.opt(1)) trail.removeFirst();
        }
        Vec3d prev = null;
        int i = 0;
        for (Vec3d v : trail) {
            if (prev != null && (third || v.squaredDistanceTo(p.getLerpedPos(delta)) > 1.5)) {
                for (double off : new double[]{0.1, 1.0, 1.6})
                    line(c, prev.add(0, off, 0), v.add(0, off, 0), Mod.TRAIL.color(i * 0.02f));
            }
            prev = v;
            i++;
        }
    }

    private static void hud(DrawContext c, MinecraftClient mc) {
        java.util.List<String> parts = new java.util.ArrayList<>();
        if (Mod.WATERMARK.on) {
            double mx = mc.player.getX() - mc.player.lastX, mz = mc.player.getZ() - mc.player.lastZ;
            pills(c, mc, java.util.List.of(mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ(),
                    String.format("%.1f Bps", Math.hypot(mx, mz) * 20)), 20);
        }
        if (Mod.WATERMARK.on) { parts.add("Sder alpha"); parts.add(mc.getSession().getUsername()); }
        if (Mod.FPS.on) parts.add(mc.getCurrentFps() + " Fps");
        if (Mod.PING.on) {
            var entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            parts.add((entry == null ? 0 : entry.getLatency()) + " Ping");
        }
        pills(c, mc, parts, 3);
        if (Mod.KEYBINDS.on) {
            int y = 40;
            for (Mod m : Mod.values()) {
                if (!m.on || m.tab.equals("Settings") || m == Mod.KEYBINDS || m == Mod.WATERMARK) continue;
                Draw.round(c, 3, y - 2, 9 + mc.textRenderer.getWidth(m.title), y + 10, 4, 0xC00E0B12);
                c.drawTextWithShadow(mc.textRenderer, m.title, 6, y, 0xFFF06ACD);
                y += 13;
            }
        }
    }

    private static void pills(DrawContext c, MinecraftClient mc, java.util.List<String> parts, int y) {
        if (parts.isEmpty()) return;
        int total = -3;
        for (String s : parts) total += mc.textRenderer.getWidth(s) + 21;
        int x = (sw - total) / 2;
        for (String s : parts) {
            int w = mc.textRenderer.getWidth(s) + 18;
            Draw.round(c, x, y, x + w, y + 15, 5, 0xD00E0B12);
            Draw.round(c, x + 5, y + 5, x + 10, y + 10, 2, Mod.WATERMARK.color(0));
            c.drawTextWithShadow(mc.textRenderer, s, x + 13, y + 4, 0xFFF0F0F0);
            x += w + 3;
        }
    }
}
