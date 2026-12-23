package dev.modding.legacyconnector.mixin;

import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Camera.class)
public interface CameraSecondViewAccess {
    @Accessor("eyeHeight") float legacyconnector$eyeHeight();
    @Accessor("eyeHeight") void legacyconnector$eyeHeight(float value);
    @Accessor("eyeHeightOld") float legacyconnector$eyeHeightOld();
    @Accessor("eyeHeightOld") void legacyconnector$eyeHeightOld(float value);
}
