package com.example.aimassist.mixin;

import com.example.aimassist.Config;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.BackgroundRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Кастомный цвет тумана/горизонта (World -> Fog Color). */
@Mixin(BackgroundRenderer.class)
public class BackgroundRendererMixin {
    @Shadow private static float red;
    @Shadow private static float green;
    @Shadow private static float blue;

    @Inject(method = "render", at = @At("TAIL"), require = 0)
    private static void aimassist$fogColor(CallbackInfo ci) {
        com.example.aimassist.Diag.fog = true;
        Config c = Config.I;
        if (!c.fogEnabled) return;
        red = (float) (c.fogR / 255.0);
        green = (float) (c.fogG / 255.0);
        blue = (float) (c.fogB / 255.0);
        RenderSystem.clearColor(red, green, blue, 0.0f);
    }
}
