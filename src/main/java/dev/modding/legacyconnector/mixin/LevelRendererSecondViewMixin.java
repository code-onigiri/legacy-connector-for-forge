package dev.modding.legacyconnector.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import dev.modding.legacyconnector.client.SecondWorldView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

/**
 * Second-view render state and dirty-section notifications for the legacy renderers.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererSecondViewMixin {

    /** Every changed section reaches the legacy renderers that keep render chunks of their own ({@link SecondWorldView#sectionDirty}). */
    @Inject(method = "setSectionDirty(IIIZ)V", at = @At("TAIL"), require = 0)
    private void legacyconnector$sectionDirty(int x, int y, int z, boolean immediate, CallbackInfo ci) {
        SecondWorldView.sectionDirty(x, y, z, immediate);
    }

    /**
     * renderLevel rebinds the main target without setting the viewport after drawing into a window-sized target (the entity outline target's
     * clear, the outline effect, the transparency chain). In the main view both are window-sized; a second view's target is not, so everything
     * drawn after (entities, block entities, particles) would land at the window's scale. During a second view the rebind sets the viewport too.
     */
    @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;bindWrite(Z)V"), require = 0)
    private void legacyconnector$secondViewViewport(com.mojang.blaze3d.pipeline.RenderTarget target, boolean setViewport, Operation<Void> original) {
        com.mojang.blaze3d.pipeline.RenderTarget activeTarget = SecondWorldView.activeTarget();
        if (activeTarget != null) activeTarget.bindWrite(true);
        else original.call(target, setViewport);
    }
}
