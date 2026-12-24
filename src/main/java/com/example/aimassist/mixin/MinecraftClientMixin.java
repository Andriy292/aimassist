package com.example.aimassist.mixin;

import com.example.aimassist.AutoApple;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Пока бот копает сам, игра не должна сбрасывать прогресс копания. */
@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {
    @Inject(method = "handleBlockBreaking", at = @At("HEAD"), cancellable = true, require = 0)
    private void aimassist$keepBreaking(boolean pressed, CallbackInfo ci) {
        if (AutoApple.digging) ci.cancel();
    }
}
