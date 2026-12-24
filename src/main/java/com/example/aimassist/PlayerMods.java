package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;

/** Player: Speed, Fly, High Jump. */
public class PlayerMods {
    private static boolean flyWas = false;
    private static boolean prevGround = true;

    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) { flyWas = false; return; }

        if (c.flyEnabled) {
            p.getAbilities().allowFlying = true;
            p.getAbilities().flying = true;
            p.getAbilities().setFlySpeed((float) (0.05 * c.flySpeed));
            flyWas = true;
        } else if (flyWas) {
            p.getAbilities().flying = false;
            p.getAbilities().allowFlying = p.isCreative() || p.isSpectator();
            p.getAbilities().setFlySpeed(0.05f);
            flyWas = false;
        }

        boolean ground = p.isOnGround();
        if (mc.currentScreen == null) {
            Vec3d v = p.getVelocity();

            if (c.speedEnabled && !p.getAbilities().flying) {
                boolean moving = mc.options.forwardKey.isPressed() || mc.options.backKey.isPressed()
                        || mc.options.leftKey.isPressed() || mc.options.rightKey.isPressed();
                double hs = Math.hypot(v.x, v.z);
                double cap = 0.28 * c.speedMult;
                if (moving && hs > 0.02 && hs < cap) {
                    double k = Math.min(1.0 + 0.25 * (c.speedMult - 1.0), 1.5);
                    p.setVelocity(v.x * k, v.y, v.z * k);
                    v = p.getVelocity();
                }
            }

            if (c.jumpEnabled && prevGround && !ground && v.y > 0.2 && !p.getAbilities().flying) {
                p.setVelocity(v.x, v.y * c.jumpMult, v.z);
            }
        }
        prevGround = ground;
    }
}
