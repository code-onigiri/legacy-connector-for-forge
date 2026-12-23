package dev.modding.legacyconnector.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import dev.modding.legacyconnector.client.SecondWorldView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** While a whole second view is drawn, the frame's camera is that view's ({@link SecondWorldView#viewCamera}). */
@Mixin(GameRenderer.class)
public abstract class GameRendererSecondViewMixin {
    @Inject(method = "getMainCamera", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$secondViewCamera(CallbackInfoReturnable<Camera> cir) {
        Camera camera = SecondWorldView.viewCamera();
        if (camera != null && RenderSystem.isOnRenderThread()) cir.setReturnValue(camera);
    }
}
