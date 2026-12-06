package com.example.aimassist;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

/**
 * Бьёт, когда прицел на цели. Нажимает настоящую кнопку атаки (без отправки пакетов).
 * Aura (K) = Aim Assist на все 360° + этот же триггер.
 */
public class TriggerBot {
    private static long nextAttackMs = 0;

    public static final String[] MODES = {"1.8 Spam", "1.9 Cooldown", "1.9 Crits"};

    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        ClientPlayerEntity p = mc.player;
        if (!(c.triggerEnabled || c.auraEnabled) || c.oreEnabled) return;
        if (p == null || mc.world == null || mc.currentScreen != null) return;
        if (mc.crosshairTarget == null || mc.crosshairTarget.getType() != HitResult.Type.ENTITY) return;

        Entity t = ((EntityHitResult) mc.crosshairTarget).getEntity();
        if (!(t instanceof LivingEntity) || !t.isAlive()) return;
        boolean pl = t instanceof PlayerEntity;
        if (pl ? !c.players : !c.mobs) return;

        boolean fire = false;
        long now = System.currentTimeMillis();
        switch (c.triggerMode) {
            case 0: // 1.8 spam — по CPS с небольшим разбросом
                if (now >= nextAttackMs) {
                    fire = true;
                    double base = 1000.0 / Math.max(1.0, c.cps);
                    nextAttackMs = now + (long) (base * (0.85 + Math.random() * 0.3));
                }
                break;
            case 1: // 1.9 — бьёт, когда кулдаун оружия заряжен
                fire = p.getAttackCooldownProgress(0.5f) >= 0.92f;
                break;
            default: // 1.9 crits — кулдаун + условия крита (нужно падать после прыжка)
                fire = p.getAttackCooldownProgress(0.5f) >= 0.92f && canCrit(p);
                break;
        }
        if (fire) {
            // нажимаем кнопку атаки так, как будто её нажал игрок
            KeyBinding.onKeyPressed(KeyBindingHelper.getBoundKeyOf(mc.options.keyAttack));
        }
    }

    private static boolean canCrit(ClientPlayerEntity p) {
        return p.fallDistance > 0.0f && !p.isOnGround() && !p.isClimbing()
                && !p.isTouchingWater() && !p.hasVehicle() && !p.isSprinting();
    }
}
