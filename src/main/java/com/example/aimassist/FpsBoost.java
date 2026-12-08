package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.AoMode;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.GraphicsMode;
import net.minecraft.client.option.ParticlesMode;

/** FPS Boost: переключает тяжёлые настройки графики и возвращает их обратно при выключении. */
public class FpsBoost {
    private static boolean applied = false;
    private static GraphicsMode gm;
    private static ParticlesMode pm;
    private static CloudRenderMode cr;
    private static AoMode ao;
    private static boolean shadows;
    private static int blend, view;

    public static void tick(MinecraftClient mc) {
        boolean want = Config.I.fpsBoost;
        if (want == applied || mc.options == null) return;
        if (want) apply(mc); else restore(mc, true);
    }

    private static void apply(MinecraftClient mc) {
        GameOptions o = mc.options;
        gm = o.graphicsMode; pm = o.particles; cr = o.cloudRenderMode; ao = o.ao;
        shadows = o.entityShadows; blend = o.biomeBlendRadius; view = o.viewDistance;

        o.graphicsMode = GraphicsMode.FAST;
        o.particles = ParticlesMode.MINIMAL;
        o.cloudRenderMode = CloudRenderMode.OFF;
        o.ao = AoMode.OFF;
        o.entityShadows = false;
        o.biomeBlendRadius = 0;
        o.viewDistance = Math.min(o.viewDistance, 8);
        applied = true;
        if (mc.worldRenderer != null && mc.world != null) mc.worldRenderer.reload();
    }

    public static void restore(MinecraftClient mc, boolean reload) {
        if (!applied || mc.options == null) return;
        GameOptions o = mc.options;
        o.graphicsMode = gm; o.particles = pm; o.cloudRenderMode = cr; o.ao = ao;
        o.entityShadows = shadows; o.biomeBlendRadius = blend; o.viewDistance = view;
        applied = false;
        if (reload && mc.worldRenderer != null && mc.world != null) mc.worldRenderer.reload();
    }
}
