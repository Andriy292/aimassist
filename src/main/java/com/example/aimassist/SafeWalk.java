package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** Safe Walk: если под ногами впереди нет блока — сам нажимает шифт, чтобы ты не упал. */
public class SafeWalk {
    /** Нет опоры под ногами через lead тиков движения вперёд? */
    public static boolean unsupportedAhead(MinecraftClient mc, ClientPlayerEntity p, double lead) {
        Box b = p.getBoundingBox();
        Vec3d v = p.getVelocity();
        double dx = v.x * lead, dz = v.z * lead;
        Box probe = new Box(b.minX + dx, b.minY - 0.6, b.minZ + dz, b.maxX + dx, b.minY - 0.05, b.maxZ + dz);
        return mc.world.isSpaceEmpty(p, probe);
    }

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (!Config.I.safeWalk || p == null || mc.world == null || mc.currentScreen != null) return;
        if (p.isOnGround() && !p.abilities.flying && unsupportedAhead(mc, p, 2.0)) Sneak.want();
    }
}
