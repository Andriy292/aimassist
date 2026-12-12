package com.example.aimassist;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

/**
 * Бьёт, когда прицел на цели. По умолчанию нажимает настоящую кнопку атаки.
 * Работает вместе с Aim Assist и с Aura в режиме Camera (там он включается автоматически).
 */
public class TriggerBot {
    private static long nextAttackMs = 0;
    private static int fired = 0;

    public static final String[] MODES = {"1.8 Spam", "1.9 Cooldown", "1.9 Crits"};

    /** Пора ли бить по выбранному режиму (используют Trigger Bot, Aura и Elytra Target). */
    public static boolean ready(ClientPlayerEntity p, long now) {
        Config c = Config.I;
        switch (c.triggerMode) {
            case 0: // 1.8 spam — по CPS с небольшим разбросом
                if (now >= nextAttackMs) {
                    double base = 1000.0 / Math.max(1.0, c.cps);
                    nextAttackMs = now + (long) (base * (0.85 + Math.random() * 0.3));
                    return true;
                }
                return false;
            case 1: // 1.9 — когда кулдаун оружия заряжен
                return p.getAttackCooldownProgress(0.5f) >= 0.92f;
            default: // 1.9 crits — кулдаун + условия крита (нужно падать после прыжка)
                return p.getAttackCooldownProgress(0.5f) >= 0.92f && canCrit(p);
        }
    }

    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) return;
        boolean auraCamera = c.auraEnabled && c.auraMode == 1;
        if (!(c.triggerEnabled || auraCamera)) { Debug.trig = "off"; return; }
        if (c.oreEnabled || c.bridgeEnabled) { Debug.trig = "paused"; return; }
        if (mc.currentScreen != null) { Debug.trig = "menu open"; return; }

        if (mc.crosshairTarget == null || mc.crosshairTarget.getType() != HitResult.Type.ENTITY) {
            Debug.trig = "crosshair not on entity (fired " + fired + ")";
            return;
        }
        Entity t = ((EntityHitResult) mc.crosshairTarget).getEntity();
        if (!(t instanceof LivingEntity) || !t.isAlive()) { Debug.trig = "target not living"; return; }
        boolean pl = t instanceof PlayerEntity;
        if (pl ? !c.players : !c.mobs) { Debug.trig = (pl ? "players" : "mobs") + " filter is OFF"; return; }

        long now = System.currentTimeMillis();
        if (!ready(p, now)) { Debug.trig = "on " + t.getName().getString() + ", waiting (" + MODES[c.triggerMode] + ")"; return; }

        if (c.directAttack) {
            mc.interactionManager.attackEntity(p, t);
            p.swingHand(Hand.MAIN_HAND);
        } else {
            // нажимаем кнопку атаки так, как будто её нажал игрок
            KeyBinding.onKeyPressed(KeyBindingHelper.getBoundKeyOf(mc.options.keyAttack));
        }
        Feedback.lastAttackMs = now;
        fired++;
        Debug.trig = "HIT " + t.getName().getString() + " (fired " + fired + ")";
    }

    private static boolean canCrit(ClientPlayerEntity p) {
        return p.fallDistance > 0.0f && !p.isOnGround() && !p.isClimbing()
                && !p.isTouchingWater() && !p.hasVehicle() && !p.isSprinting();
    }
}
