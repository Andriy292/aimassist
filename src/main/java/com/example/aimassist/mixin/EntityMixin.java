package com.example.aimassist.mixin;

import com.example.aimassist.Config;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hitboxes: увеличивает хитбокс других игроков. Видно на F3+B. */
@Mixin(Entity.class)
public class EntityMixin {
    @Inject(method = "getBoundingBox", at = @At("RETURN"), cancellable = true, require = 0)
    private void aimassist$hitbox(CallbackInfoReturnable<Box> cir) {
        Config c = Config.I;
        if (!c.hitboxEnabled) return;
        Entity self = (Entity) (Object) this;
        if (!(self instanceof PlayerEntity)) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.player == null || self == mc.player) return;
        cir.setReturnValue(cir.getReturnValue().expand(c.hitboxWidth, c.hitboxHeight, c.hitboxWidth));
    }
}
