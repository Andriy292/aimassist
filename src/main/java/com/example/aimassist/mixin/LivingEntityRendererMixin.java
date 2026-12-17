package com.example.aimassist.mixin;

import com.example.aimassist.Diag;
import com.example.aimassist.Silent;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Body aim (визуал): пока Attack Aura работает в Silent-режиме, МОДЕЛЬ твоего игрока (вид от третьего лица F5)
 * поворачивает голову и тело на цель. Камера на экране при этом остаётся твоей.
 */
@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {
    @Unique private float aimassist$bodyYaw, aimassist$prevBodyYaw, aimassist$headYaw, aimassist$prevHeadYaw;
    @Unique private float aimassist$pitch, aimassist$prevPitch;
    @Unique private boolean aimassist$swapped = false;

    @Inject(method = "render(Lnet/minecraft/entity/LivingEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At("HEAD"), require = 0)
    private void aimassist$head(LivingEntity e, float f, float g, MatrixStack ms, VertexConsumerProvider vcp, int i, CallbackInfo ci) {
        Diag.bodyRender = true;
        if (!Silent.active) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || e != mc.player) return;
        aimassist$bodyYaw = e.bodyYaw;
        aimassist$prevBodyYaw = e.prevBodyYaw;
        aimassist$headYaw = e.headYaw;
        aimassist$prevHeadYaw = e.prevHeadYaw;
        aimassist$pitch = e.pitch;
        aimassist$prevPitch = e.prevPitch;
        e.bodyYaw = Silent.yaw;
        e.prevBodyYaw = Silent.yaw;
        e.headYaw = Silent.yaw;
        e.prevHeadYaw = Silent.yaw;
        e.pitch = Silent.pitch;
        e.prevPitch = Silent.pitch;
        aimassist$swapped = true;
    }

    @Inject(method = "render(Lnet/minecraft/entity/LivingEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At("RETURN"), require = 0)
    private void aimassist$tail(LivingEntity e, float f, float g, MatrixStack ms, VertexConsumerProvider vcp, int i, CallbackInfo ci) {
        if (!aimassist$swapped) return;
        aimassist$swapped = false;
        e.bodyYaw = aimassist$bodyYaw;
        e.prevBodyYaw = aimassist$prevBodyYaw;
        e.headYaw = aimassist$headYaw;
        e.prevHeadYaw = aimassist$prevHeadYaw;
        e.pitch = aimassist$pitch;
        e.prevPitch = aimassist$prevPitch;
    }
}
