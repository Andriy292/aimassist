package com.example.aimassist;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

/** Elytra Target: на элитрах летит на игрока, пускает фейерверк и берёт меч. */
public class ElytraTarget {
    public static boolean fireworkRequested = false;

    private static int state = 0;
    private static long lastFwMs = 0;

    private static int findItem(ClientPlayerEntity p, Item item) {
        for (int i = 0; i < 9; i++) {
            ItemStack s = p.getInventory().getStack(i);
            if (!s.isEmpty() && s.getItem() == item) return i;
        }
        return -1;
    }

    private static float attackDamage(ItemStack s) {
        AttributeModifiersComponent mods = s.get(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        if (mods == null) return 0;
        double sum = 0;
        for (AttributeModifiersComponent.Entry e : mods.modifiers()) {
            if (e.attribute().equals(EntityAttributes.ATTACK_DAMAGE)) sum += e.modifier().value();
        }
        return (float) sum;
    }

    private static int bestSword(ClientPlayerEntity p) {
        int best = -1;
        float dmg = -1;
        for (int i = 0; i < 9; i++) {
            ItemStack s = p.getInventory().getStack(i);
            if (!s.isEmpty() && s.isIn(ItemTags.SWORDS)) {
                float d = attackDamage(s);
                if (d > dmg) { dmg = d; best = i; }
            }
        }
        return best;
    }

    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) { state = 0; return; }
        if (!c.elytraTarget) { state = 0; fireworkRequested = false; Debug.elytra = "off"; return; }
        if (mc.currentScreen != null) { Debug.elytra = "menu open"; return; }

        long now = System.currentTimeMillis();
        boolean flying = p.isGliding();
        if (!flying) { state = 0; Debug.elytra = "not flying (jump and open elytra)"; return; }

        PlayerEntity target = null;
        double bd = c.elytraRange * c.elytraRange;
        for (PlayerEntity e : mc.world.getPlayers()) {
            if (e == p || !e.isAlive() || e.isSpectator()) continue;
            double d = p.squaredDistanceTo(e);
            if (d < bd) { bd = d; target = e; }
        }

        double speed = p.getVelocity().length();
        if (target != null) {
            double dist = Math.sqrt(bd);
            double t = Math.min(dist / Math.max(0.5, speed), 12.0);
            double vx = target.getX() - target.lastX, vy = target.getY() - target.lastY, vz = target.getZ() - target.lastZ;
            Vec3d eye = p.getCameraPosVec(1.0f);
            double tx = target.getX() + vx * t, ty = target.getY() + target.getHeight() * 0.55 + vy * t, tz = target.getZ() + vz * t;
            float[] a = AimAssist.angles(eye, tx, ty, tz);
            Silent.aim(p, a[0], a[1], 25.0f, true);
            Debug.elytra = target.getName().getString() + " " + (int) dist + " m, speed " + String.format("%.1f", speed);

            if (c.elytraAttack && dist <= 3.0 && state == 0 && TriggerBot.ready(p, now)) {
                mc.interactionManager.attackEntity(p, target);
                p.swingHand(Hand.MAIN_HAND);
                Feedback.lastAttackMs = now;
            }
        } else {
            Debug.elytra = "no player within " + (int) c.elytraRange + " m";
        }

        if (state == 1) {
            KeyBinding.onKeyPressed(KeyBindingHelper.getBoundKeyOf(mc.options.useKey));
            lastFwMs = now;
            state = 2;
        } else if (state == 2) {
            if (c.elytraAutoSword) {
                int sw = bestSword(p);
                if (sw >= 0) p.getInventory().setSelectedSlot(sw);
            }
            state = 0;
        } else {
            boolean want = fireworkRequested
                    || (c.elytraAutoFirework && target != null && speed < c.elytraMinSpeed
                        && bd > 64.0 && now - lastFwMs > 1500);
            if (want) {
                int fw = findItem(p, Items.FIREWORK_ROCKET);
                if (fw >= 0) {
                    p.getInventory().setSelectedSlot(fw);
                    state = 1;
                    lastFwMs = now;
                }
            }
            fireworkRequested = false;
        }
    }
}
