package com.example.sder.mixin;

import com.example.sder.Extras;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityMixin {
    @Inject(method = "getTargetingMargin", at = @At("RETURN"), cancellable = true)
    private void sder$hitbox(CallbackInfoReturnable<Float> cir) {
        float add = Extras.hitbox((Entity) (Object) this);
        if (add > 0) cir.setReturnValue(cir.getReturnValueF() + add);
    }
}
