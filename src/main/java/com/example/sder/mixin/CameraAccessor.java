package com.example.sder.mixin;

import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Camera.class)
public interface CameraAccessor {
    @Accessor("pos") Vec3d sder$pos();
    @Accessor("yaw") float sder$yaw();
    @Accessor("pitch") float sder$pitch();
}
