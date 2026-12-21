package com.example.aimassist.mixin;

import com.example.aimassist.Silent;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Silent-повороты. Два режима подмены:
 *  - только пакет (Attack Aura): сервер видит поворот на цель, а ходишь ты как раньше — по камере;
 *  - на весь тик (Elytra Target): поворот влияет и на полёт.
 */
@Mixin(ClientPlayerEntity.class)
public class ClientPlayerEntityMixin {
    @Unique private float aimassist$yaw, aimassist$pitch;
    @Unique private boolean aimassist$tickSwap = false, aimassist$packetSwap = false;

    // ---------- на весь тик ----------
    @Inject(method = "tick", at = @At("HEAD"), require = 0)
    private void aimassist$tickHead(CallbackInfo ci) {
        com.example.aimassist.Diag.silentTick = true;
        if (!Silent.active || !Silent.physics) return;
        Entity self = (Entity) (Object) this;
        aimassist$yaw = self.yaw;
        aimassist$pitch = self.pitch;
        self.yaw = Silent.yaw;
        self.pitch = Silent.pitch;
        Silent.applied = true;
        Silent.appliedYaw = Silent.yaw;
        Silent.appliedPitch = Silent.pitch;
        aimassist$tickSwap = true;
    }

    @Inject(method = "tick", at = @At("RETURN"), require = 0)
    private void aimassist$tickTail(CallbackInfo ci) {
        if (!aimassist$tickSwap) return;
        aimassist$tickSwap = false;
        Entity self = (Entity) (Object) this;
        self.yaw = aimassist$yaw;
        self.pitch = aimassist$pitch;
        self.prevYaw = aimassist$yaw;
        self.prevPitch = aimassist$pitch;
    }

    // ---------- визуал body aim: тело и голова модели смотрят на цель (камера не двигается) ----------
    @Inject(method = "tick", at = @At("RETURN"), require = 0)
    private void aimassist$bodyVisual(CallbackInfo ci) {
        if (!Silent.active) return;
        net.minecraft.entity.LivingEntity self = (net.minecraft.entity.LivingEntity) (Object) this;
        self.bodyYaw = Silent.yaw;
        self.prevBodyYaw = Silent.yaw;
        self.headYaw = Silent.yaw;
        self.prevHeadYaw = Silent.yaw;
    }

    // ---------- только пакет движения ----------
    @Inject(method = "sendMovementPackets", at = @At("HEAD"), require = 0)
    private void aimassist$packetHead(CallbackInfo ci) {
        com.example.aimassist.Diag.silentPacket = true;
        if (!Silent.active || aimassist$tickSwap) return;
        Entity self = (Entity) (Object) this;
        aimassist$yaw = self.yaw;
        aimassist$pitch = self.pitch;
        self.yaw = Silent.yaw;
        self.pitch = Silent.pitch;
        Silent.applied = true;
        Silent.appliedYaw = Silent.yaw;
        Silent.appliedPitch = Silent.pitch;
        aimassist$packetSwap = true;
    }

    @Inject(method = "sendMovementPackets", at = @At("RETURN"), require = 0)
    private void aimassist$packetTail(CallbackInfo ci) {
        if (!aimassist$packetSwap) return;
        aimassist$packetSwap = false;
        Entity self = (Entity) (Object) this;
        self.yaw = aimassist$yaw;
        self.pitch = aimassist$pitch;
    }
}
