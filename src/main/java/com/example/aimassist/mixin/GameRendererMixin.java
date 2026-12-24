package com.example.aimassist.mixin;

import com.example.aimassist.Diag;
import com.example.aimassist.Zoom;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zoom: уменьшает FOV мира (клавиша Z). ESP берёт FOV отсюда же, поэтому боксы не съезжают. */
@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true, require = 0)
    private void aimassist$zoom(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        Diag.zoom = true;
        if (!changingFov) return;
        double f = Zoom.factor();
        if (f > 1.001) cir.setReturnValue((float) (cir.getReturnValue() / f));
    }
}
