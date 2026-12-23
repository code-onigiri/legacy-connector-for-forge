package dev.modding.legacyconnector.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LevelRenderer.class)
public interface LevelRendererSecondViewAccess {
    @Accessor("viewArea") ViewArea legacyconnector$viewArea();
    @Accessor("cullingFrustum") Frustum legacyconnector$cullingFrustum();
    @Accessor("cullingFrustum") void legacyconnector$cullingFrustum(Frustum value);
    @Accessor("xTransparentOld") double legacyconnector$xTransparentOld();
    @Accessor("xTransparentOld") void legacyconnector$xTransparentOld(double value);
    @Accessor("yTransparentOld") double legacyconnector$yTransparentOld();
    @Accessor("yTransparentOld") void legacyconnector$yTransparentOld(double value);
    @Accessor("zTransparentOld") double legacyconnector$zTransparentOld();
    @Accessor("zTransparentOld") void legacyconnector$zTransparentOld(double value);
}
