package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.GraphicsPreset;
import net.minecraft.particle.ParticlesMode;

/** FPS Boost: переключает тяжёлые настройки графики и возвращает их обратно при выключении. */
public class FpsBoost {
    private static boolean applied = false;
    private static GraphicsPreset gp;
    private static ParticlesMode pm;
    private static CloudRenderMode cr;
    private static boolean ao, shadows;
    private static int blend, view;

    public static void tick(MinecraftClient mc) {
        boolean want = Config.I.fpsBoost;
        if (want == applied || mc.options == null) return;
        if (want) apply(mc); else restore(mc, true);
    }

    private static void apply(MinecraftClient mc) {
        GameOptions o = mc.options;
        gp = o.getPreset().getValue();
        pm = o.getParticles().getValue();
        cr = o.getCloudRenderMode().getValue();
        ao = o.getAo().getValue();
        shadows = o.getEntityShadows().getValue();
        blend = o.getBiomeBlendRadius().getValue();
        view = o.getViewDistance().getValue();

        o.getPreset().setValue(GraphicsPreset.FAST);
        o.getParticles().setValue(ParticlesMode.MINIMAL);
        o.getCloudRenderMode().setValue(CloudRenderMode.OFF);
        o.getAo().setValue(false);
        o.getEntityShadows().setValue(false);
        o.getBiomeBlendRadius().setValue(0);
        o.getViewDistance().setValue(Math.min(view, 8));
        applied = true;
        if (mc.worldRenderer != null && mc.world != null) mc.worldRenderer.reload();
    }

    public static void restore(MinecraftClient mc, boolean reload) {
        if (!applied || mc.options == null) return;
        GameOptions o = mc.options;
        o.getPreset().setValue(gp);
        o.getParticles().setValue(pm);
        o.getCloudRenderMode().setValue(cr);
        o.getAo().setValue(ao);
        o.getEntityShadows().setValue(shadows);
        o.getBiomeBlendRadius().setValue(blend);
        o.getViewDistance().setValue(view);
        applied = false;
        if (reload && mc.worldRenderer != null && mc.world != null) mc.worldRenderer.reload();
    }
}
