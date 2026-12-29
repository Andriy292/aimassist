package com.example.aimassist;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;

/** Silent-поворот ("body aim"). */
public class Silent {
    public static volatile boolean active = false;
    public static volatile float yaw, pitch;
    public static volatile boolean physics = false;
    public static volatile boolean applied = false;
    public static volatile float appliedYaw, appliedPitch;

    private static boolean requested = false, held = false, physicsRequested = false;

    public static void tickStart() { requested = false; physicsRequested = false; }

    public static void tickEnd() {
        active = requested;
        physics = physicsRequested;
        if (!requested) held = false;
        applied = false;
    }

    public static void aim(ClientPlayerEntity p, float ty, float tp, float maxStep, boolean physicsMode) {
        if (!held) { yaw = p.getYaw(); pitch = p.getPitch(); held = true; }
        float dy = MathHelper.wrapDegrees(ty - yaw);
        float dp = tp - pitch;
        float d = (float) Math.hypot(dy, dp);
        if (d > maxStep && d > 0) { dy *= maxStep / d; dp *= maxStep / d; }
        yaw += dy;
        pitch = MathHelper.clamp(pitch + dp, -90.0f, 90.0f);
        requested = true;
        if (physicsMode) physicsRequested = true;
    }

    public static float currentYaw(ClientPlayerEntity p) {
        return held ? yaw : p.getYaw();
    }

    public static float currentPitch(ClientPlayerEntity p) {
        return held ? pitch : p.getPitch();
    }

    public static void aimDirect(ClientPlayerEntity p, float nextYaw, float nextPitch, boolean physicsMode) {
        if (!held) held = true;
        yaw = nextYaw;
        pitch = MathHelper.clamp(nextPitch, -90.0f, 90.0f);
        requested = true;
        if (physicsMode) physicsRequested = true;
    }

    public static double errorFromComputed(float ty, float tp) {
        return Math.hypot(MathHelper.wrapDegrees(ty - yaw), tp - pitch);
    }

    public static double errorFromApplied(float ty, float tp) {
        return Math.hypot(MathHelper.wrapDegrees(ty - appliedYaw), tp - appliedPitch);
    }
}
