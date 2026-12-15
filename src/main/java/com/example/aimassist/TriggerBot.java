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

    /** Пора ли бить по режиму mode (0 = 1.8 spam, 1 = 1.9, 2 = 1.9 crits). cpsAdd — добавка к CPS (Combo). */
    public static boolean ready(ClientPlayerEntity p, long now, int mode, double cpsAdd) {
        Config c = Config.I;
        switch (mode) {
            case 0: // 1.8 spam — по CPS с небольшим разбросом
                if (now >= nextAttackMs) {
                    double base = 1000.0 / Math.max(1.0, c.cps + cpsAdd);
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

    public static boolean ready(ClientPlayerEntity p, long now) {
        return ready(p, now, Config.I.triggerMode, 0);
    }

    /** Режим Attack Aura -> режим удара (0/1/2). */
    public static int auraHitMode(int auraAttack) {
        switch (auraAttack) {
            case 0: case 4: return 0;
            case 2: case 3: return 2;
            default: return 1;
        }
    }

    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) return;
        boolean auraCamera = c.auraCamera();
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
        // режим удара: у Trigger Bot свой, а если бьёт только Attack Aura (Camera/Legit) — режим Aura
        int hitMode = c.triggerEnabled ? c.triggerMode : auraHitMode(c.auraAttack);
        double cpsAdd = (!c.triggerEnabled && c.auraAttack == 4) ? 4.0 : 0.0;
        boolean wantJump = (c.triggerEnabled && c.triggerJump && c.triggerMode == 2)
                || (!c.triggerEnabled && c.auraAttack == 3);
        if (wantJump && p.isOnGround() && p.getAttackCooldownProgress(0.5f) >= 0.85f) Jump.request(2);
        if (!ready(p, now, hitMode, cpsAdd)) { Debug.trig = "on " + t.getName().getString() + ", waiting (" + MODES[hitMode] + ")"; return; }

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

    public static boolean canCrit(ClientPlayerEntity p) {
        return p.fallDistance > 0.0f && !p.isOnGround() && !p.isClimbing()
                && !p.isTouchingWater() && !p.hasVehicle() && !p.isSprinting();
    }
}
