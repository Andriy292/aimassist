package com.example.sder.mixin;

import com.example.sder.Bots;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Пока бот копает сам, игра не должна сбрасывать прогресс. */
@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {
    @Inject(method = "handleBlockBreaking", at = @At("HEAD"), cancellable = true)
    private void sder$keepBreaking(boolean breaking, CallbackInfo ci) {
        if (Bots.digging) ci.cancel();
    }
}
