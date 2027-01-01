package com.example.sder.mixin;

import com.example.sder.Extras;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class ZoomMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void sder$zoom(CallbackInfoReturnable<Float> cir) {
        float k = Extras.zoom();
        if (k > 1) cir.setReturnValue(cir.getReturnValueF() / k);
    }
}
