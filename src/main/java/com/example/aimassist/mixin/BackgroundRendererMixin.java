package com.example.aimassist.mixin;

import com.example.aimassist.Config;
import com.example.aimassist.Diag;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.world.ClientWorld;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Кастомный цвет тумана/горизонта (World -> Fog Color). */
@Mixin(FogRenderer.class)
public class BackgroundRendererMixin {
    @Inject(method = "getFogColor", at = @At("RETURN"), cancellable = true, require = 0)
    private void aimassist$fogColor(Camera camera, float tickProgress, ClientWorld world, int viewDistance,
                                    float skyDarkness, CallbackInfoReturnable<Vector4f> cir) {
        Diag.fog = true;
        Config c = Config.I;
        if (!c.fogEnabled) return;
        cir.setReturnValue(new Vector4f((float) (c.fogR / 255.0), (float) (c.fogG / 255.0), (float) (c.fogB / 255.0), 1.0f));
    }
}
