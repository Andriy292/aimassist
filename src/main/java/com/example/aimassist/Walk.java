package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Общие действия ботов: повернуться, идти, копать, отпустить кнопки. */
public class Walk {
    public static float look(ClientPlayerEntity p, double x, double y, double z) {
        float[] a = AimAssist.angles(p.getCameraPosVec(1.0f), x, y, z);
        AimAssist.step(p, a[0], a[1], 0.45);
        return Math.abs(MathHelper.wrapDegrees(a[0] - p.getYaw()));
    }

    public static void keys(MinecraftClient mc, boolean forward, boolean jump, boolean attack) {
        mc.options.forwardKey.setPressed(forward);
        mc.options.jumpKey.setPressed(jump);
        mc.options.attackKey.setPressed(attack);
    }

    public static void toward(MinecraftClient mc, Vec3d t) {
        ClientPlayerEntity p = mc.player;
        float err = look(p, t.x, p.getCameraPosVec(1.0f).y - 0.5, t.z);
        keys(mc, err < 40, p.horizontalCollision && p.isOnGround(), false);
    }
}
