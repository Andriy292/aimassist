package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Attack Aura (Silent / Matrix body aim): поворачивает ИГРОКА для сервера на ТУЛОВИЩЕ цели, а камера и твоё движение не меняются.
 * Режимы поворота:
 *  - Silent (body): плавный доворот к туловищу цели;
 *  - Camera: поворот камерой (обрабатывается в AimAssist + TriggerBot, прицел на голову);
 *  - Matrix: ротация с адаптивной скоростью после удара (0.10 -> 0.15 -> 0.25 -> 0.70), пропорциональным лимитом
 *    yaw/pitch и плавным синусоидальным джиттером в ожидании удара.
 */
public class Aura {
    public static final String[] ATTACK = {"1.8 Spam", "1.9", "1.9 Crits", "Jump Crits", "Combo", "Legit (no packet)"};
    public static final String[] ROTATIONS = {"Silent (body)", "Camera", "Matrix"};

    private static long lastAttackMs = 0;

    /** Расстояние от глаз до ближайшей точки хитбокса цели. */
    private static double distToBox(Vec3d eye, Entity e) {
        net.minecraft.util.math.Box b = e.getBoundingBox();
        double dx = Math.max(Math.max(b.minX - eye.x, 0), eye.x - b.maxX);
        double dy = Math.max(Math.max(b.minY - eye.y, 0), eye.y - b.maxY);
        double dz = Math.max(Math.max(b.minZ - eye.z, 0), eye.z - b.maxZ);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Matrix-ограничитель поворота (портировано из LegitAngle). */
    private static void applyMatrixRotation(ClientPlayerEntity p, float targetYaw, float targetPitch,
                                            boolean canAttack, long now) {
        float curYaw = Silent.currentYaw(p);
        float curPitch = Silent.currentPitch(p);

        float yawDelta = MathHelper.wrapDegrees(targetYaw - curYaw);
        float pitchDelta = targetPitch - curPitch;
        float rotationDifference = (float) Math.hypot(Math.abs(yawDelta), Math.abs(pitchDelta));

        long sinceAttack = now - lastAttackMs;
        float speed;
        if (sinceAttack < 250) speed = 0.10f;
        else if (sinceAttack < 350) speed = 0.15f;
        else if (sinceAttack < 500) speed = 0.25f;
        else speed = 0.70f;

        float moveYaw = 0.0f;
        float movePitch = 0.0f;
        if (rotationDifference > 0.001f) {
            float lineYaw = Math.abs(yawDelta / rotationDifference) * (canAttack ? 360.0f : 100.0f);
            float linePitch = Math.abs(pitchDelta / rotationDifference) * 180.0f;
            moveYaw = MathHelper.clamp(yawDelta, -lineYaw, lineYaw);
            movePitch = MathHelper.clamp(pitchDelta, -linePitch, linePitch);
        }

        float jitterYaw = canAttack ? 0.0f : (float) (3.0 * Math.sin(now / 85.0));
        float jitterPitch = canAttack ? 0.0f : (float) (2.0 * Math.cos(now / 85.0));

        float nextYaw = MathHelper.lerp(speed, curYaw, curYaw + moveYaw) + jitterYaw;
        float nextPitch = MathHelper.lerp(speed, curPitch, curPitch + movePitch) + jitterPitch;
        Silent.aimDirect(p, nextYaw, nextPitch, false);
    }

    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) return;
        if (!c.auraEnabled) { Debug.aura = "off"; return; }
        if (c.auraCamera()) { Debug.aura = "camera/legit mode (see AIM/TRIG)"; return; }
        if (c.oreEnabled || c.bridgeEnabled || AutoBamboo.running()) { Debug.aura = "paused"; return; }
        if (mc.currentScreen != null) { Debug.aura = "menu open"; return; }

        // ближайшая подходящая цель в радиусе Attack Aura
        Entity best = null;
        double bd = Double.MAX_VALUE;
        for (Entity e : mc.world.getEntities()) {
            if (!AimAssist.valid(p, e, c.auraRange + 2.0)) continue;
            if (distToBox(p.getCameraPosVec(1.0f), e) > c.auraRange) continue;
            double d = p.squaredDistanceTo(e);
            if (d < bd) { bd = d; best = e; }
        }
        if (best == null) { Debug.aura = "no target in " + c.auraRange + " blocks"; return; }

        // Body aim: целимся в туловище (центр тела), а не в голову
        Vec3d eye = p.getCameraPosVec(1.0f);
        double y = best.getY() + best.getHeight() * 0.55;
        float[] a = AimAssist.angles(eye, best.getX(), y, best.getZ());

        long now = System.currentTimeMillis();
        int hitMode = TriggerBot.auraHitMode(c.auraAttack);
        double cpsAdd = c.auraAttack == 4 ? 4.0 : 0.0;

        // поворот "телом" на пакет: камера и направление ходьбы остаются твоими
        if (c.auraMode == 2) {
            boolean canAttack = TriggerBot.peekReady(p, now, hitMode);
            applyMatrixRotation(p, a[0], a[1], canAttack, now);
        } else {
            Silent.aim(p, a[0], a[1], 75.0f, false);
        }

        // Jump Crits: сам прыгает, когда оружие почти заряжено
        if (c.auraAttack == 3 && p.isOnGround() && p.getAttackCooldownProgress(0.5f) >= 0.85f) Jump.request(2);

        // удар, если отправленный на сервер поворот уже смотрит на цель
        boolean mixinOk = Diag.silentPacket || Diag.silentTick;
        double err = Silent.applied ? Silent.errorFromApplied(a[0], a[1])
                : (mixinOk ? 999 : Silent.errorFromComputed(a[0], a[1]));
        if (err < 14.0 && TriggerBot.ready(p, now, hitMode, cpsAdd)) {
            mc.interactionManager.attackEntity(p, best);
            p.swingHand(Hand.MAIN_HAND);
            lastAttackMs = now;
            Feedback.lastAttackMs = now;
            Debug.aura = "HIT " + best.getName().getString() + " [" + ATTACK[c.auraAttack] + " / " + ROTATIONS[c.auraMode] + "]";
        } else {
            Debug.aura = best.getName().getString() + " off by " + (int) Math.min(err, 999) + " deg [" + ATTACK[c.auraAttack] + " / " + ROTATIONS[c.auraMode] + "]"
                    + (mixinOk ? "" : " (mixin off)");
        }
    }
}
