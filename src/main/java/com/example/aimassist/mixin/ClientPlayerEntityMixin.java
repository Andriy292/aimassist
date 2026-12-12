package com.example.aimassist.mixin;

import com.example.aimassist.Silent;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** На время тика игрока подставляет silent-углы: сервер видит поворот, а камера остаётся прежней. */
@Mixin(ClientPlayerEntity.class)
public class ClientPlayerEntityMixin {
    @Unique private float aimassist$yaw, aimassist$pitch;
    @Unique private boolean aimassist$swapped = false;

    @Inject(method = "tick", at = @At("HEAD"), require = 0)
    private void aimassist$head(CallbackInfo ci) {
        if (!Silent.active) return;
        Entity self = (Entity) (Object) this;
        aimassist$yaw = self.yaw;
        aimassist$pitch = self.pitch;
        self.yaw = Silent.yaw;
        self.pitch = Silent.pitch;
        Silent.applied = true;
        Silent.appliedYaw = Silent.yaw;
        Silent.appliedPitch = Silent.pitch;
        aimassist$swapped = true;
    }

    @Inject(method = "tick", at = @At("RETURN"), require = 0)
    private void aimassist$tail(CallbackInfo ci) {
        if (!aimassist$swapped) return;
        aimassist$swapped = false;
        Entity self = (Entity) (Object) this;
        self.yaw = aimassist$yaw;
        self.pitch = aimassist$pitch;
        self.prevYaw = aimassist$yaw;
        self.prevPitch = aimassist$pitch;
    }
}
