package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

/**
 * Aura (Silent / body aim): поворачивает ИГРОКА (то, что видит сервер), камера на экране не двигается.
 * Бьёт автоматически по режиму Trigger Bot (1.8 spam / 1.9 / crits). Атака вызывается напрямую,
 * потому что кнопка атаки бьёт только то, на что смотрит камера.
 */
public class Aura {
    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) return;
        if (!c.auraEnabled || c.auraMode != 0) { Debug.aura = "off"; return; }
        if (c.oreEnabled || c.bridgeEnabled) { Debug.aura = "paused"; return; }
        if (mc.currentScreen != null) { Debug.aura = "menu open"; return; }

        // ближайшая подходящая цель в радиусе Aura
        Entity best = null;
        double bd = Double.MAX_VALUE;
        for (Entity e : mc.world.getEntities()) {
            if (!AimAssist.valid(p, e, c.auraRange)) continue;
            double d = p.squaredDistanceTo(e);
            if (d < bd) { bd = d; best = e; }
        }
        if (best == null) { Debug.aura = "no target in " + c.auraRange + " blocks"; return; }

        Vec3d eye = p.getCameraPosVec(1.0f);
        double y = best.getY() + (c.aimPart == 0 ? (best.getEyeY() - best.getY()) : best.getHeight() * 0.65);
        float[] a = AimAssist.angles(eye, best.getX(), y, best.getZ());

        // поворот "телом" — камера не трогается
        Silent.aim(p, a[0], a[1], 75.0f);

        // удар, если отправленный на сервер поворот уже смотрит на цель
        double err = Silent.applied ? Silent.errorFromApplied(a[0], a[1]) : 999;
        long now = System.currentTimeMillis();
        if (err < 14.0 && TriggerBot.ready(p, now)) {
            mc.interactionManager.attackEntity(p, best);
            p.swingHand(Hand.MAIN_HAND);
            Feedback.lastAttackMs = now;
            Debug.aura = "HIT " + best.getName().getString();
        } else {
            Debug.aura = best.getName().getString() + " off by " + (int) Math.min(err, 999) + " deg";
        }
    }
}
