package com.example.aimassist.mixin;

import com.example.aimassist.Config;
import com.example.aimassist.Diag;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hitboxes: расширяем "запас наведения" сущности — им игра пользуется только при наведении прицела
 * (раз в кадр для ближайших сущностей), поэтому это не тормозит игру. Раньше был хук на getBoundingBox,
 * который игра вызывает миллионы раз в секунду, — он и давал просадку FPS.
 */
@Mixin(Entity.class)
public class EntityMixin {
    @Inject(method = "getTargetingMargin", at = @At("RETURN"), cancellable = true, require = 0)
    private void aimassist$margin(CallbackInfoReturnable<Float> cir) {
        Diag.hitbox = true;
        Config c = Config.I;
        if (!c.hitboxEnabled || (c.hitboxWidth <= 0.001 && c.hitboxHeight <= 0.001)) return;
        Entity self = (Entity) (Object) this;
        if (!(self instanceof LivingEntity)) return;
        boolean pl = self instanceof PlayerEntity;
        if (pl ? !c.players : !c.mobs) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.player == null || self == mc.player) return;
        cir.setReturnValue(Math.max(cir.getReturnValue(), (float) Math.max(c.hitboxWidth, c.hitboxHeight)));
    }
}
