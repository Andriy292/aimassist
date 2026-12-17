package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

/**
 * Attack Aura (Silent / body aim): поворачивает ИГРОКА для сервера на ТУЛОВИЩЕ цели, а камера и твоё движение не меняются
 * (куда бы ты ни смотрел). Режимы удара: 1.8 Spam, 1.9, 1.9 Crits, Jump Crits (сам прыгает), Combo, Legit.
 * Legit и поворот Camera обрабатываются в AimAssist + TriggerBot (камерой, кнопкой атаки, без пакетов, прицел на голову).
 */
public class Aura {
    public static final String[] ATTACK = {"1.8 Spam", "1.9", "1.9 Crits", "Jump Crits", "Combo", "Legit (no packet)"};

    /** Расстояние от глаз до ближайшей точки хитбокса цели. */
    private static double distToBox(Vec3d eye, Entity e) {
        net.minecraft.util.math.Box b = e.getBoundingBox();
        double dx = Math.max(Math.max(b.minX - eye.x, 0), eye.x - b.maxX);
        double dy = Math.max(Math.max(b.minY - eye.y, 0), eye.y - b.maxY);
        double dz = Math.max(Math.max(b.minZ - eye.z, 0), eye.z - b.maxZ);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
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

        // поворот "телом" на пакет: камера и направление ходьбы остаются твоими
        Silent.aim(p, a[0], a[1], 75.0f, false);

        long now = System.currentTimeMillis();

        // Jump Crits: сам прыгает, когда оружие почти заряжено
        if (c.auraAttack == 3 && p.isOnGround() && p.getAttackCooldownProgress(0.5f) >= 0.85f) Jump.request(2);

        // удар, если отправленный на сервер поворот уже смотрит на цель
        // если mixin подмены не подключился (смотри Settings -> Diagnostics), ориентируемся на расчётный поворот
        boolean mixinOk = Diag.silentPacket || Diag.silentTick;
        double err = Silent.applied ? Silent.errorFromApplied(a[0], a[1])
                : (mixinOk ? 999 : Silent.errorFromComputed(a[0], a[1]));
        int hitMode = TriggerBot.auraHitMode(c.auraAttack);
        double cpsAdd = c.auraAttack == 4 ? 4.0 : 0.0;
        if (err < 14.0 && TriggerBot.ready(p, now, hitMode, cpsAdd)) {
            mc.interactionManager.attackEntity(p, best);
            p.swingHand(Hand.MAIN_HAND);
            Feedback.lastAttackMs = now;
            Debug.aura = "HIT " + best.getName().getString() + " [" + ATTACK[c.auraAttack] + "]";
        } else {
            Debug.aura = best.getName().getString() + " off by " + (int) Math.min(err, 999) + " deg [" + ATTACK[c.auraAttack] + "]"
                    + (mixinOk ? "" : " (mixin off)");
        }
    }
}
