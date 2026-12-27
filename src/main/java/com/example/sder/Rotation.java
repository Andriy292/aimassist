package com.example.sder;

import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Своя ротация по точкам (из редактора). Меняет только тело и голову. */
public final class Rotation {
    // {доля высоты, вправо, вперёд}
    private static final double[][] P = {
        {0.868, -0.034, 0.22}, {0.649, -0.016, 0.12}, {0.413, -0.012, 0.12}, {0.56, -0.269, 0.11},
        {0.547, 0.276, 0.11}, {0.224, 0.119, 0.11}, {0.886, 0.22, 0.095}, {0.612, 0.41, 0.014},
        {0.194, 0.225, 0.007}, {0.877, 0.027, -0.22}, {0.579, -0.108, -0.12}, {0.531, -0.352, -0.11},
        {0.395, -0.047, -0.12}, {0.218, 0.159, -0.11}, {0.176, -0.141, -0.11}, {0.198, -0.225, 0.047},
        {0.608, -0.41, -0.001}
    };
    private static int ticks, index, held;
    private static float spinLeft;
    public static float yaw, pitch;

    /** Раз в тик. false = идёт разворот на 360, бить не надо. */
    public static boolean tick(Vec3d eye, LivingEntity target) {
        ticks++;
        if (ticks % 108 == 0) spinLeft = 360f;
        if (spinLeft > 0) {
            float s = Math.min(45f, spinLeft);
            yaw += s;
            spinLeft -= s;
            return false;
        }
        double[] p = P[index % P.length];
        double a = Math.toRadians(target.getYaw());
        double x = target.getX() + Math.cos(a) * p[1] - Math.sin(a) * p[2] - eye.x;
        double z = target.getZ() + Math.sin(a) * p[1] + Math.cos(a) * p[2] - eye.z;
        double y = target.getY() + p[0] * target.getHeight() - eye.y;
        float wantYaw = (float) Math.toDegrees(Math.atan2(z, x)) - 90f;
        float wantPitch = (float) -Math.toDegrees(Math.atan2(y, Math.sqrt(x * x + z * z)));
        yaw += MathHelper.clamp(MathHelper.wrapDegrees(wantYaw - yaw), -90f, 90f);
        pitch = MathHelper.clamp(pitch + MathHelper.clamp(wantPitch - pitch, -45f, 45f), -90f, 90f);
        if (++held >= 2) { held = 0; index++; }
        return true;
    }
}
