package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Aim Assist / Aura. Работает раз в тик, как в первой версии (она у тебя работала),
 * но цель "залипает" (не прыгает между целями) и есть мёртвая зона (не дёргается на цели).
 * Скорость и остальное настраивается как раньше.
 */
public class AimAssist {
    private static Entity locked;

    static boolean valid(PlayerEntity me, Entity e) {
        Config c = Config.I;
        if (e == me || !(e instanceof LivingEntity) || !e.isAlive()) return false;
        boolean pl = e instanceof PlayerEntity;
        if (pl ? !c.players : !c.mobs) return false;
        if (me.distanceTo(e) > c.range) return false;
        if (c.visibleOnly && !me.canSee(e)) return false;
        return true;
    }

    /** Углы {yaw, pitch}, чтобы смотреть из eye в точку (x, y, z). */
    public static float[] angles(Vec3d eye, double x, double y, double z) {
        double dx = x - eye.x, dy = y - eye.y, dz = z - eye.z;
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        return new float[]{yaw, pitch};
    }

    private static float[] anglesToEntity(Vec3d eye, Entity e) {
        double y = e.getY() + (Config.I.aimPart == 0 ? (e.getEyeY() - e.getY()) : e.getHeight() * 0.65);
        return angles(eye, e.getX(), y, e.getZ());
    }

    /** Доворачивает камеру к углам на долю k за тик. Возвращает ошибку в градусах до поворота. */
    public static double step(ClientPlayerEntity me, float ty, float tp, double k) {
        float dyaw = MathHelper.wrapDegrees(ty - me.yaw);
        float dpitch = tp - me.pitch;
        double err = Math.hypot(dyaw, dpitch);
        if (err < 0.3) return err; // уже на цели

        double sy = MathHelper.clamp(dyaw * k, -30.0, 30.0);
        double sp = MathHelper.clamp(dpitch * k, -30.0, 30.0);
        me.yaw += (float) sy;
        me.pitch = MathHelper.clamp(me.pitch + (float) sp, -90.0f, 90.0f);
        return err;
    }

    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        ClientPlayerEntity me = mc.player;
        boolean aura = c.auraEnabled;

        if (me == null || mc.world == null) { locked = null; return; }
        if (!(c.enabled || aura)) { locked = null; Debug.aim = "off"; return; }
        if (c.oreEnabled) { locked = null; Debug.aim = "paused (Auto Ore)"; return; }
        if (mc.currentScreen != null) { locked = null; Debug.aim = "menu open"; return; }
        if (!aura && c.onlyWhileAttacking && !mc.options.keyAttack.isPressed() && !c.triggerEnabled) {
            locked = null; Debug.aim = "hold attack button"; return;
        }

        double fovEff = aura ? 360.0 : c.fov;
        Vec3d eye = me.getCameraPosVec(1.0f);

        Entity target = null;
        float ty = 0, tp = 0;

        // 1) держим текущую цель, пока она подходит
        if (locked != null && valid(me, locked)) {
            float[] a = anglesToEntity(eye, locked);
            double ang = Math.hypot(MathHelper.wrapDegrees(a[0] - me.yaw), a[1] - me.pitch);
            if (ang <= fovEff / 2.0 * 1.5) { target = locked; ty = a[0]; tp = a[1]; }
        }
        // 2) иначе берём ближайшую к прицелу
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
        if (target == null) { Debug.aim = "no target (range " + c.range + ", fov " + (int) fovEff + ")"; return; }

        double err = step(me, ty, tp, c.speed);
        Debug.aim = target.getName().getString() + " off by " + (int) err + " deg";
    }
}
