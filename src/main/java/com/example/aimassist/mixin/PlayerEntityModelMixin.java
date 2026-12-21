package com.example.aimassist.mixin;

import com.example.aimassist.Dance;
import com.example.aimassist.Diag;
import com.example.aimassist.Silent;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Модель игрока (вызывается только для игроков, поэтому почти бесплатно):
 *  - Dance: анимация танца твоей модели;
 *  - Body aim: наклон головы модели вниз/вверх на цель (вид от третьего лица).
 */
@Mixin(PlayerEntityModel.class)
public class PlayerEntityModelMixin {
    @Inject(method = "setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V", at = @At("TAIL"), require = 0)
    private void aimassist$model(LivingEntity entity, float f, float g, float h, float i, float j, CallbackInfo ci) {
        Diag.playerModel = true;
        if (!Dance.active && !Silent.active) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || entity != mc.player) return;
        PlayerEntityModel<?> m = (PlayerEntityModel<?>) (Object) this;

        if (Dance.active) {
            float[] p = Dance.pose(Dance.ticks + mc.getTickDelta());
            m.head.pitch += r(p[0]);
            m.head.yaw += r(p[1]);
            m.body.yaw = r(p[2]);
            m.rightArm.pitch = r(p[3]);  m.rightArm.yaw = r(p[4]);  m.rightArm.roll = r(p[5]);
            m.leftArm.pitch = r(p[6]);   m.leftArm.yaw = r(p[7]);   m.leftArm.roll = r(p[8]);
            m.rightLeg.pitch = r(p[9]);  m.rightLeg.yaw = r(p[10]); m.rightLeg.roll = r(p[11]);
            m.leftLeg.pitch = r(p[12]);  m.leftLeg.yaw = r(p[13]);  m.leftLeg.roll = r(p[14]);
        } else {
            m.head.pitch = r(Silent.pitch);
        }
        // второй слой скина повторяет основной
        m.hat.copyTransform(m.head);
        m.jacket.copyTransform(m.body);
        m.rightSleeve.copyTransform(m.rightArm);
        m.leftSleeve.copyTransform(m.leftArm);
        m.rightPants.copyTransform(m.rightLeg);
        m.leftPants.copyTransform(m.leftLeg);
    }

    private static float r(float deg) { return deg * 0.017453292f; }
}
