package com.example.aimassist.mixin;

import com.example.aimassist.Config;
import com.example.aimassist.Diag;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** F3+B рисует расширенный хитбокс (только при показе хитбоксов, на производительность не влияет). */
@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {
    @Redirect(method = "renderHitbox",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;getBoundingBox()Lnet/minecraft/util/math/Box;"),
            require = 0)
    private static Box aimassist$hitboxBox(Entity entity) {
        Box b = entity.getBoundingBox();
        Diag.hitbox = true;
        Config c = Config.I;
        if (!c.hitboxEnabled || !(entity instanceof LivingEntity)) return b;
        boolean pl = entity instanceof PlayerEntity;
        if (pl ? !c.players : !c.mobs) return b;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || entity == mc.player) return b;
        return b.expand(c.hitboxWidth, c.hitboxHeight, c.hitboxWidth);
    }
}
