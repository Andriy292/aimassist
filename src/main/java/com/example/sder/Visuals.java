package com.example.sder;

import com.example.sder.mixin.CameraAccessor;
import com.example.sder.mixin.GameRendererInvoker;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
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
        if (Mod.HITFX.on) {
            int t = (int) Mod.HITFX.opt(0);
            var type = t == 0 ? ParticleTypes.CRIT : t == 1 ? ParticleTypes.ENCHANTED_HIT : ParticleTypes.HEART;
            for (int i = 0; i < (int) Mod.HITFX.opt(1); i++)
                mc.world.addParticleClient(type, false, false, l.getX(), l.getY() + l.getHeight() * 0.6, l.getZ(),
                        Math.random() - 0.5, Math.random() * 0.5, Math.random() - 0.5);
        }
        Sounds.hit(l);
        if (!Mod.HITSOUND.on || Mod.HITSOUND.opt(0) == 0) return;
        int s = (int) Mod.HITSOUND.opt(0) - 1;
        mc.player.playSound(s == 0 ? SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP
                : s == 1 ? SoundEvents.ENTITY_ARROW_HIT_PLAYER : SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 0.7f, 1.3f);
    }

    private static boolean dead = false;
    private static void targetStuff(DrawContext c, MinecraftClient mc) {
        long age = System.currentTimeMillis() - lastAt;
        if (last == null || age > 3000) { appear = 0; return; }
        if (!last.isAlive() && !dead && Mod.KILLFX.on) {
            int k = (int) Mod.KILLFX.opt(0);
            var type = k == 0 ? ParticleTypes.FLAME : k == 1 ? ParticleTypes.HEART : ParticleTypes.TOTEM_OF_UNDYING;
            for (int i = 0; i < 30; i++)
                mc.world.addParticleClient(type, false, false, last.getX() + Math.random() - 0.5, last.getY() + Math.random() * 2,
                        last.getZ() + Math.random() - 0.5, 0, 0.1, 0);
        }
        dead = !last.isAlive();
        if (!Mod.TARGETHUD.on) return;
        float goal = age > 2500 || !last.isAlive() ? 0f : 1f;
        appear += (goal - appear) * 0.12f;
        if (appear < 0.05f) return;
        int slide = (int) ((1 - appear) * 40);
        int x = Mod.TARGETHUD.opt(0) == 0 ? sw / 2 - 154 - slide : sw / 2 + 14 + slide, y = sh / 2 + 10;
        float k = Math.max(0, Math.min(1, last.getHealth() / last.getMaxHealth()));
        shownHp += (k - shownHp) * 0.15f;      // полоска HP убывает плавно
        Draw.round(c, x, y, x + 140, y + 46, 8, ((int) (0xE0 * appear) << 24) | 0x0E0B12);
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

    private static float shownHp = 1f, appear = 0f;

    private static void nametag(DrawContext c, MinecraftClient mc, LivingEntity l, int cx, int y) {
        var held = l.getMainHandStack();
        String s = l.getName().getString() + " " + Math.round(l.getHealth()) + "hp";
        int w = mc.textRenderer.getWidth(s);
        c.fill(cx - w / 2 - 3, y - 12, cx + w / 2 + 3, y - 1, 0xB0000000);
        c.drawTextWithShadow(mc.textRenderer, s, cx - w / 2, y - 10, 0xFFFFFFFF);
        java.util.List<net.minecraft.item.ItemStack> items = new java.util.ArrayList<>();
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND})
            if (!l.getEquippedStack(slot).isEmpty()) items.add(l.getEquippedStack(slot));
        int x = cx - items.size() * 9;
        for (var st : items) {
            c.drawItem(st, x, y - 30);
            if (st.isDamageable()) {
                int left = 100 * (st.getMaxDamage() - st.getDamage()) / st.getMaxDamage();
                c.drawTextWithShadow(mc.textRenderer, "" + left, x + 2, y - 39, left > 30 ? 0xFF80FF80 : 0xFFFF6060);
            }
            x += 18;
        }
        var effects = l.getStatusEffects();   // сервер передаёт чужие эффекты не всегда
        if (!effects.isEmpty()) {
            String e = effects.iterator().next().getEffectType().value().getName().getString();
            c.drawTextWithShadow(mc.textRenderer, e, cx - mc.textRenderer.getWidth(e) / 2, y - 48, 0xFFC080FF);
        }
        if (!held.isEmpty() && l.squaredDistanceTo(mc.player) < 100) {
            String n = held.getName().getString();
            c.drawTextWithShadow(mc.textRenderer, n, cx - mc.textRenderer.getWidth(n) / 2, y + 1, 0xFFD0D0D0);
        }
    }

    /** Радар справа сверху: игроки точками, верх радара = куда ты смотришь. */
    private static void radar(DrawContext c, MinecraftClient mc, ClientPlayerEntity p) {
        int size = 70, x = sw - size - 4, y = 40, cx = x + size / 2, cy = y + size / 2;
        Draw.round(c, x, y, x + size, y + size, 8, 0xC00E0B12);
        c.fill(cx, y + 4, cx + 1, y + size - 4, 0x40FFFFFF);
        c.fill(x + 4, cy, x + size - 4, cy + 1, 0x40FFFFFF);
        c.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFFFFFF);
        double yaw = Math.toRadians(p.getYaw());
        for (PlayerEntity o : mc.world.getPlayers()) {
            if (o == p) continue;
            double dx = o.getX() - p.getX(), dz = o.getZ() - p.getZ();
            double rx = -dx * Math.cos(yaw) - dz * Math.sin(yaw), rf = -dx * Math.sin(yaw) + dz * Math.cos(yaw);
            if (Math.abs(rx) > 48 || Math.abs(rf) > 48) continue;
            int px = cx + (int) (rx / 48 * (size / 2 - 3)), py = cy - (int) (rf / 48 * (size / 2 - 3));
            c.fill(px - 1, py - 1, px + 2, py + 2, 0xFFFF4060);
        }
    }

    private static final java.util.ArrayList<Object[]> rings = new java.util.ArrayList<>();
    private static boolean wasGround = true;

    private static void jumpRings(DrawContext c, ClientPlayerEntity p) {
        if (Mod.JUMPFX.on && wasGround && !p.isOnGround() && p.getVelocity().y > 0.2)
            rings.add(new Object[]{new Vec3d(p.getX(), p.getY(), p.getZ()), System.currentTimeMillis()});
        wasGround = p.isOnGround();
        rings.removeIf(r -> System.currentTimeMillis() - (Long) r[1] > 700);
        for (Object[] r : rings) {
            double rad = 0.3 + (System.currentTimeMillis() - (Long) r[1]) / 500.0;
            Vec3d at = (Vec3d) r[0], prev = null;
            for (int i = 0; i <= 14; i++) {
                double a = Math.PI * 2 * i / 14;
                Vec3d v = at.add(Math.cos(a) * rad, 0.05, Math.sin(a) * rad);
                if (prev != null) line(c, prev, v, Mod.JUMPFX.color(i / 14f));
                prev = v;
            }
        }
    }


    private static double[] project(Vec3d w) {
        Vec3d d = w.subtract(cam);
        double z = d.dotProduct(fwd);
        if (z < 0.3) return null;
        return new double[]{sw / 2.0 + d.dotProduct(right) / z * scale, sh / 2.0 - d.dotProduct(up) / z * scale};
    }

    static void line(DrawContext c, Vec3d a, Vec3d b, int color) {
        double[] p = project(a), q = project(b);
        if (p != null && q != null) Draw.line(c, p[0], p[1], q[0], q[1], color);
    }

    public static void render(DrawContext c, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) return;
        sw = c.getScaledWindowWidth();
        sh = c.getScaledWindowHeight();

        Features.frame(mc);
        // берём настоящую камеру и FOV игры, чтобы ESP не плавал
        var camera = mc.gameRenderer.getCamera();
        CameraAccessor ca = (CameraAccessor) camera;
        double yaw = Math.toRadians(ca.sder$yaw()), pitch = Math.toRadians(ca.sder$pitch());
        fwd = new Vec3d(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
        right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        up = right.crossProduct(fwd);
        cam = ca.sder$pos();
        boolean third = !mc.options.getPerspective().isFirstPerson();
        float fov = ((GameRendererInvoker) mc.gameRenderer).sder$fov(camera, delta, true);
        scale = sh / (2 * Math.tan(Math.toRadians(fov) / 2));
        boolean esp = Mod.ESP.on || Mod.SKELETON.on || Mod.LINES.on || Mod.NAMETAG.on || Mod.HPBAR.on;
        if (esp && mc.options.getBobView().getValue()) mc.options.getBobView().setValue(false);

        if (esp || Mod.HAT.on) {
            int n = 0;
            for (Entity e : mc.world.getEntities()) {
                if (!(e instanceof LivingEntity l) || !l.isAlive() || e == p && !third) continue;
                if (p.squaredDistanceTo(e) > 32 * 32 || n++ >= 10) continue;
                boolean target = Mod.PLAYERS.on && e instanceof PlayerEntity || Mod.MOBS.on && e instanceof MobEntity;
                Vec3d at = l.getLerpedPos(delta);
                double h = l.getHeight(), w = l.getWidth();
                if (Mod.HAT.on && e instanceof PlayerEntity) hat(c, at.add(0, h, 0));
                if (!target || e == p) continue;
                if (Mod.ESP.on) box(c, at, h, w, Mod.ESP.color(0));
                if (Mod.SKELETON.on) skeleton(c, l, at, h, w, delta, Mod.SKELETON.color(0));
                double[] top = project(at.add(0, h + 0.25, 0)), feet = project(at);
                if (top == null || feet == null) continue;
                if (Mod.LINES.on) Draw.line(c, sw / 2.0, sh - 2, feet[0], feet[1], Mod.LINES.color(0));
                if (Mod.HPBAR.on) {      // та же середина и ширина, что у бокса
                    double z = at.add(0, h / 2, 0).subtract(cam).dotProduct(fwd);
                    if (z > 0.3) {
                        int x = (int) ((top[0] + feet[0]) / 2 - w * 0.65 * scale / z) - 5, y1 = (int) top[1], y2 = (int) feet[1];
                        float max = Math.max(1, l.getMaxHealth());
                        float k = Math.max(0, Math.min(1, l.getHealth() / max));
                        c.fill(x - 1, y1 - 1, x + 3, y2 + 1, 0xD0000000);
                        c.fill(x, y2 - Math.round((y2 - y1) * k), x + 2, y2,
                                k > 0.5f ? 0xFF40FF60 : k > 0.25f ? 0xFFFFE030 : 0xFFFF4040);
                        String hp = "" + (int) Math.ceil(l.getHealth() + l.getAbsorptionAmount());
                        c.drawTextWithShadow(mc.textRenderer, hp, x - 2 - mc.textRenderer.getWidth(hp),
                                y2 - Math.round((y2 - y1) * k) - 4, 0xFFFFFFFF);
                    }
                }
                if (Mod.NAMETAG.on) nametag(c, mc, l, (int) top[0], (int) top[1]);
            }
        }
        if (Mod.TRAIL.on) trail(c, p, delta, third);
        if (Mod.XRAY.on) XRay.render(c);
        if (Mod.CRYSTAL.on) Crystal.render(c, mc);
        jumpRings(c, p);
        if (Mod.RADAR.on) radar(c, mc, p);
        R.k = mc.getWindow().getFramebufferWidth() / (float) sw;
        hud(c, mc);
        Extras.hud(c, mc);
        Scripts.hud(c);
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

    private static void skeleton(DrawContext c, LivingEntity e, Vec3d at, double h, double w, float delta, int color) {
        double yaw = Math.toRadians(MathHelper.lerpAngleDegrees(delta, e.lastBodyYaw, e.bodyYaw));
        Vec3d side = new Vec3d(Math.cos(yaw), 0, Math.sin(yaw));
        Vec3d front = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        boolean sneak = e.isInSneakingPose();
        double swing = Math.sin(e.limbAnimator.getAnimationProgress(delta) * 0.6662)
                * Math.min(1, e.limbAnimator.getAmplitude(delta)) * h * 0.2;
        Vec3d hip = at.add(0, h * 0.4, 0).subtract(front.multiply(sneak ? 0.25 : 0));
        Vec3d neck = at.add(0, h * (sneak ? 0.72 : 0.76), 0);
        Vec3d head = neck.add(0, h * 0.2, 0);
        Vec3d shoulder = side.multiply(w * 0.5), leg = side.multiply(w * 0.18);
        Vec3d chest = neck.add(0, -h * 0.03, 0);
        line(c, hip, neck, color);
        line(c, neck, head, color);
        line(c, chest.subtract(shoulder), chest.add(shoulder), color);
        line(c, hip.subtract(leg), hip.add(leg), color);
        for (int s = -1; s <= 1; s += 2) {
            Vec3d sh = chest.add(shoulder.multiply(s));
            Vec3d hand = sh.add(0, -h * 0.34, 0).add(front.multiply(swing * s * 0.8));
            line(c, sh, hand, color);
            Vec3d top = hip.add(leg.multiply(s));
            Vec3d foot = at.add(leg.multiply(s)).add(front.multiply(-swing * s));
            line(c, top, foot, color);
        }
    }

    private static void hat(DrawContext c, Vec3d head) {
        java.util.List<double[]> pts = new java.util.ArrayList<>();
        double[] apex = project(head.add(0, 0.32, 0));
        if (apex == null) return;
        pts.add(apex);
        for (int i = 0; i < 20; i++) {
            double a = Math.PI * 2 * i / 20;
            double[] p = project(head.add(Math.cos(a) * 0.62, -0.04, Math.sin(a) * 0.62));
            if (p == null) return;
            pts.add(p);
        }
        double minY = 1e9, maxY = -1e9;
        for (double[] p : pts) { minY = Math.min(minY, p[1]); maxY = Math.max(maxY, p[1]); }
        int y0 = (int) Math.max(0, minY), y1 = (int) Math.min(sh, Math.ceil(maxY));
        for (int y = y0; y < y1; y++) {      // края выпуклого конуса в этой строке
            double lo = 1e9, hi = -1e9, yy = y + 0.5;
            for (int i = 0; i < pts.size(); i++)
                for (int j = i + 1; j < pts.size(); j++) {
                    double[] a = pts.get(i), b = pts.get(j);
                    if ((a[1] - yy) * (b[1] - yy) > 0 || a[1] == b[1]) continue;
                    double x = a[0] + (b[0] - a[0]) * (yy - a[1]) / (b[1] - a[1]);
                    lo = Math.min(lo, x);
                    hi = Math.max(hi, x);
                }
            if (hi > lo) c.fill((int) Math.round(lo), y, (int) Math.round(hi), y + 1,
                    (Mod.HAT.color((float) ((y - minY) / (maxY - minY + 1)) * 0.5f) & 0xFFFFFF) | 0xB0000000);
        }
        for (int i = 1; i < pts.size(); i++) {
            double[] a = pts.get(i), b = pts.get(i == pts.size() - 1 ? 1 : i + 1);
            Draw.line(c, a[0], a[1], b[0], b[1], Mod.HAT.color(i / 20f));
        }
    }

    private static void trail(DrawContext c, ClientPlayerEntity p, float delta, boolean third) {
        if (System.currentTimeMillis() - trailAt > 120) {
            trailAt = System.currentTimeMillis();
            trail.addLast(p.getLerpedPos(delta));
            while (trail.size() > Mod.TRAIL.opt(1) / 4) trail.removeFirst();
        }
        Vec3d prev = null;
        int i = 0;
        for (Vec3d v : trail) {
            if (prev != null && (third || v.squaredDistanceTo(p.getLerpedPos(delta)) > 1.5)) {
                line(c, prev.add(0, 1.0, 0), v.add(0, 1.0, 0), Mod.TRAIL.color(i * 0.04f));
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
                Draw.round(c, 3, y - 2, 10 + R.width(m.title, 7), y + 10, 4, 0xC00E0B12);
                R.text(c, m.title, 6, y, 7, 0xFFF06ACD);
                y += 13;
            }
        }
    }

    private static void pills(DrawContext c, MinecraftClient mc, java.util.List<String> parts, int y) {
        if (parts.isEmpty()) return;
        int total = -3;
        for (String s : parts) total += R.width(s, 7) + 21;
        int x = (sw - total) / 2;
        for (String s : parts) {
            int w = R.width(s, 7) + 18;
            Draw.round(c, x, y, x + w, y + 15, 5, 0xD00E0B12);
            Draw.round(c, x + 5, y + 5, x + 10, y + 10, 2, Mod.WATERMARK.color(0));
            R.text(c, s, x + 13, y + 4, 7, 0xFFF0F0F0);
            x += w + 3;
        }
    }
}
