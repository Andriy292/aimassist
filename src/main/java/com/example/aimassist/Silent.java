package com.example.aimassist;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;

/**
 * Silent-поворот ("body aim"): поворачиваем игрока для сервера (и для движения), а камера на экране не двигается.
 * Подмену делает ClientPlayerEntityMixin на время одного тика игрока.
 */
public class Silent {
    public static volatile boolean active = false;
    public static volatile float yaw, pitch;
    public static volatile boolean physics = false;      // true = подмена на весь тик (меняет и движение, как у Elytra), false = только пакет на сервер
    public static volatile boolean applied = false;      // подмена сработала в этом тике
    public static volatile float appliedYaw, appliedPitch;

    private static boolean requested = false, held = false, physicsRequested = false;

    public static void tickStart() { requested = false; physicsRequested = false; }

    public static void tickEnd() {
        active = requested;
        physics = physicsRequested;
        if (!requested) held = false;
        applied = false;
    }

    /** Плавно доворачиваем "тело" к углам (не больше maxStep градусов за тик). */
    public static void aim(ClientPlayerEntity p, float ty, float tp, float maxStep, boolean physicsMode) {
        if (!held) { yaw = p.yaw; pitch = p.pitch; held = true; }
        float dy = MathHelper.wrapDegrees(ty - yaw);
        float dp = tp - pitch;
        float d = (float) Math.hypot(dy, dp);
        if (d > maxStep && d > 0) { dy *= maxStep / d; dp *= maxStep / d; }
        yaw += dy;
        pitch = MathHelper.clamp(pitch + dp, -90.0f, 90.0f);
        requested = true;
        if (physicsMode) physicsRequested = true;
    }

    /** Насколько расчётный (а не подтверждённый) поворот отличается от нужного. */
    public static double errorFromComputed(float ty, float tp) {
        return Math.hypot(MathHelper.wrapDegrees(ty - yaw), tp - pitch);
    }

    /** Насколько реально отправленный на сервер поворот отличается от нужного. */
    public static double errorFromApplied(float ty, float tp) {
        return Math.hypot(MathHelper.wrapDegrees(ty - appliedYaw), tp - appliedPitch);
    }
}
