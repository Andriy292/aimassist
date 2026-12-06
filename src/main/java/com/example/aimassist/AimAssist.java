package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Плавная наводка: вызывается КАЖДЫЙ КАДР, а не раз в тик, поэтому без рывков. */
public class AimAssist {
    private static Entity locked;
    private static long lastNs = 0;

    private static boolean valid(PlayerEntity me, Entity e) {
        Config c = Config.I;
        if (e == me || !(e instanceof LivingEntity) || !e.isAlive()) return false;
        boolean pl = e instanceof PlayerEntity;
        if (pl ? !c.players : !c.mobs) return false;
        if (me.distanceTo(e) > c.range) return false;
        if (c.visibleOnly && !me.canSee(e)) return false;
        return true;
    }

    private static float[] anglesTo(Vec3d eye, Entity e, float td) {
        double x = MathHelper.lerp(td, e.lastRenderX, e.getX());
        double y = MathHelper.lerp(td, e.lastRenderY, e.getY()) + e.getHeight() * 0.85;
        double z = MathHelper.lerp(td, e.lastRenderZ, e.getZ());
        double dx = x - eye.x, dy = y - eye.y, dz = z - eye.z;
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        return new float[]{yaw, pitch};
    }

    public static void frame(MinecraftClient mc, float td) {
        long now = System.nanoTime();
        double dt = lastNs == 0 ? 0.016 : Math.min((now - lastNs) / 1.0e9, 0.1);
        lastNs = now;

        Config c = Config.I;
        ClientPlayerEntity me = mc.player;
        if (!c.enabled || me == null || mc.world == null || mc.currentScreen != null) { locked = null; return; }
        if (c.onlyWhileAttacking && !mc.options.keyAttack.isPressed() && !c.triggerEnabled) { locked = null; return; }

        Vec3d eye = me.getCameraPosVec(td);
        float vy = MathHelper.lerp(td, me.prevYaw, me.yaw);
        float vp = MathHelper.lerp(td, me.prevPitch, me.pitch);

        Entity target = null;
        float ty = 0, tp = 0;

        // 1) держим текущую цель, пока она подходит (чтобы не прыгало между целями)
        if (locked != null && valid(me, locked)) {
            float[] a = anglesTo(eye, locked, td);
            double ang = Math.hypot(MathHelper.wrapDegrees(a[0] - vy), a[1] - vp);
            if (ang <= c.fov / 2.0 * 1.5) { target = locked; ty = a[0]; tp = a[1]; }
        }
        // 2) иначе берём ближайшую к прицелу
        if (target == null) {
            double best = c.fov / 2.0;
            for (Entity e : mc.world.getEntities()) {
                if (!valid(me, e)) continue;
                float[] a = anglesTo(eye, e, td);
                double ang = Math.hypot(MathHelper.wrapDegrees(a[0] - vy), a[1] - vp);
                if (ang < best) { best = ang; target = e; ty = a[0]; tp = a[1]; }
            }
        }
        locked = target;
        if (target == null) return;

        float dyaw = MathHelper.wrapDegrees(ty - vy);
        float dpitch = tp - vp;
        if (Math.hypot(dyaw, dpitch) < 0.3) return; // уже на цели, не дёргаем

        double alpha = 1.0 - Math.exp(-c.smooth * dt); // плавное приближение
        double sy = dyaw * alpha, sp = dpitch * alpha;
        double mag = Math.hypot(sy, sp), cap = c.maxSpeed * dt;
        if (mag > cap) { sy *= cap / mag; sp *= cap / mag; }

        me.changeLookDirection(sy / 0.15, sp / 0.15); // как обычное движение мыши
    }
}
