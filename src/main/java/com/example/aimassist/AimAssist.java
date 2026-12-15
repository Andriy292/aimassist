package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class AimAssist {
    private static Entity locked;
    private static boolean active = false;
    private static long lastFrameNs = 0, lastNs = 0;
    private static double fvy = 0, fvp = 0;          // скорость поворота по кадрам, град/сек
    private static double velYaw = 0, velPitch = 0;  // запасной режим (по тикам)

    static boolean valid(PlayerEntity me, Entity e) {
        Config c = Config.I;
        return valid(me, e, c.auraCamera() ? c.auraRange : c.range);
    }

    static boolean valid(PlayerEntity me, Entity e, double range) {
        Config c = Config.I;
        if (e == me || !(e instanceof LivingEntity) || !e.isAlive()) return false;
        boolean pl = e instanceof PlayerEntity;
        if (pl ? !c.players : !c.mobs) return false;
        if (me.distanceTo(e) > range) return false;
        if (c.visibleOnly && !me.canSee(e)) return false;
        return true;
    }

    public static float[] angles(Vec3d eye, double x, double y, double z) {
        double dx = x - eye.x, dy = y - eye.y, dz = z - eye.z;
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        return new float[]{yaw, pitch};
    }

    private static double aimY(Entity e) {
        // Attack Aura в режиме Camera/Legit целится в голову; обычный Aim Assist — по настройке
        boolean head = Config.I.auraCamera() || Config.I.aimPart == 0;
        return head ? (e.getEyeY() - e.getY()) : e.getHeight() * 0.65;
    }

    private static float[] anglesToEntity(Vec3d eye, Entity e) {
        return angles(eye, e.getX(), e.getY() + aimY(e), e.getZ());
    }

    /** Простой доворот за тик (используется Auto Ore). */
    public static double step(ClientPlayerEntity me, float ty, float tp, double k) {
        float dyaw = MathHelper.wrapDegrees(ty - me.yaw);
        float dpitch = tp - me.pitch;
        double err = Math.hypot(dyaw, dpitch);
        if (err < 0.3) return err;
        double sy = MathHelper.clamp(dyaw * k, -30.0, 30.0);
        double sp = MathHelper.clamp(dpitch * k, -30.0, 30.0);
        me.yaw += (float) sy;
        me.pitch = MathHelper.clamp(me.pitch + (float) sp, -90.0f, 90.0f);
        return err;
    }

    /** Запасной плавный режим по тикам (если покадровый не работает). */
    public static double smoothStep(ClientPlayerEntity me, float ty, float tp) {
        Config c = Config.I;
        float dyaw = MathHelper.wrapDegrees(ty - me.yaw);
        float dpitch = tp - me.pitch;
        double err = Math.hypot(dyaw, dpitch);
        boolean close = err < 0.15;
        double wantYaw = close ? 0 : dyaw * c.speed;
        double wantPitch = close ? 0 : dpitch * c.speed;
        double a = Math.max(0.05, 1.0 - c.smoothness);
        velYaw += (wantYaw - velYaw) * a;
        velPitch += (wantPitch - velPitch) * a;
        velYaw = MathHelper.clamp(velYaw, -25.0, 25.0);
        velPitch = MathHelper.clamp(velPitch, -25.0, 25.0);
        me.yaw += (float) velYaw;
        me.pitch = MathHelper.clamp(me.pitch + (float) velPitch, -90.0f, 90.0f);
        return err;
    }

    private static double rate(double speed) {
        double s = Math.min(Math.max(speed, 0.02), 0.98);
        return -Math.log(1.0 - s) * 20.0; // та же скорость сходимости, что "доля за тик", но в секундах
    }

    /** Текущая цель наводки (для Target HUD и эффектов). */
    public static Entity target() { return active ? locked : null; }

    private static void reset() {
        locked = null;
        fvy = fvp = 0;
        velYaw = velPitch = 0;
    }

    /**
     * КАЖДЫЙ КАДР: камера плавно разгоняется к цели и плавно тормозит у неё.
     * Скорость ограничена ускорением (Smoothness) и "кривой торможения", поэтому нет рывков и перелёта.
     */
    public static void frame(MinecraftClient mc, float td) {
        long now = System.nanoTime();
        double dt = lastNs == 0 ? 0.016 : Math.min(Math.max((now - lastNs) / 1.0e9, 0.001), 0.1);
        lastNs = now;
        lastFrameNs = now;

        ClientPlayerEntity me = mc.player;
        Entity t = locked;
        if (!active || t == null || me == null || mc.world == null || mc.currentScreen != null || !t.isAlive()) {
            fvy = fvp = 0;
            return;
        }
        Config c = Config.I;

        Vec3d eye = me.getCameraPosVec(td);
        double x = MathHelper.lerp(td, t.lastRenderX, t.getX());
        double y = MathHelper.lerp(td, t.lastRenderY, t.getY()) + aimY(t);
        double z = MathHelper.lerp(td, t.lastRenderZ, t.getZ());
        float[] a = angles(eye, x, y, z);

        double ey = MathHelper.wrapDegrees(a[0] - me.getYaw(td));
        double ep = a[1] - me.getPitch(td);
        double err = Math.hypot(ey, ep);

        double r = rate(c.speed);
        double amax = 150.0 + 5000.0 * Math.pow(1.0 - c.smoothness, 2.0); // град/сек^2
        double vmax = 720.0;

        double dvy = 0, dvp = 0;
        if (err > 0.05) {
            double sp = Math.min(Math.min(r * err, Math.sqrt(2.0 * amax * err)), vmax);
            dvy = ey / err * sp;
            dvp = ep / err * sp;
        }
        double ay = dvy - fvy, ap = dvp - fvp;
        double am = Math.hypot(ay, ap), lim = amax * dt;
        if (am > lim) { ay *= lim / am; ap *= lim / am; }
        fvy += ay;
        fvp += ap;

        me.changeLookDirection(fvy * dt / 0.15, fvp * dt / 0.15); // как обычное движение мыши
    }

    /** Раз в тик: выбор цели и проверки. Если покадровый режим не запущен — крутит сам. */
    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        ClientPlayerEntity me = mc.player;
        boolean aura = c.auraCamera();   // Silent-режим камеру не трогает
        active = false;

        if (me == null || mc.world == null) { reset(); return; }
        if (!(c.enabled || aura)) { reset(); Debug.aim = "off"; return; }
        if (c.oreEnabled || c.bridgeEnabled) { reset(); Debug.aim = "paused (Ore/Bridge)"; return; }
        if (mc.currentScreen != null) { reset(); Debug.aim = "menu open"; return; }
        if (!aura && c.onlyWhileAttacking && !mc.options.keyAttack.isPressed() && !c.triggerEnabled) {
            locked = null; Debug.aim = "hold attack button"; return;
        }

        double fovEff = aura ? c.auraFov : c.fov;
        Vec3d eye = me.getCameraPosVec(1.0f);
        Entity target = null;
        float ty = 0, tp = 0;

        if (locked != null && valid(me, locked)) {
            float[] a = anglesToEntity(eye, locked);
            double ang = Math.hypot(MathHelper.wrapDegrees(a[0] - me.yaw), a[1] - me.pitch);
            if (ang <= fovEff / 2.0 * 1.5) { target = locked; ty = a[0]; tp = a[1]; }
        }
        if (target == null) {
            double best = fovEff / 2.0;
            for (Entity e : mc.world.getEntities()) {
                if (!valid(me, e)) continue;
                float[] a = anglesToEntity(eye, e);
                double ang = Math.hypot(MathHelper.wrapDegrees(a[0] - me.yaw), a[1] - me.pitch);
                if (ang < best) { best = ang; target = e; ty = a[0]; tp = a[1]; }
            }
        }
        locked = target;
        if (target == null) {
            fvy = fvp = 0;
            Debug.aim = "no target (range " + c.range + ", fov " + (int) fovEff + ")";
            return;
        }
        active = true;

        boolean frameAlive = System.nanoTime() - lastFrameNs < 250_000_000L;
        double err = frameAlive
                ? Math.hypot(MathHelper.wrapDegrees(ty - me.yaw), tp - me.pitch)
                : smoothStep(me, ty, tp);
        Debug.aim = target.getName().getString() + " off by " + (int) err + " deg" + (frameAlive ? "" : " (tick mode)");
    }
}
