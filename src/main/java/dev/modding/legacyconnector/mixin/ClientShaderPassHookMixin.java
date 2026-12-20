package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesShader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site of 1.7.10's {@code Minecraft.runGameLoop} final framebuffer draw (generic, {@link CoremodSitesShader#FRAME_TO_SCREEN}): the
 * main target's blit to the window; a hook that ran stands in for it (it draws its post-processing passes and then the frame). No-op without such hooks.
 */
@CoremodHook
@Mixin(Minecraft.class)
public abstract class ClientShaderPassHookMixin {
    @WrapOperation(method = "runTick(Z)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen(II)V"), require = 0)
    private void legacyconnector$coremodFrameToScreen(RenderTarget target, int width, int height, Operation<Void> original) {
        if (CoremodSitesShader.FRAME_TO_SCREEN.listed() && CoremodSitesShader.frameToScreen(width, height)) return;
        original.call(target, width, height);
    }
}
