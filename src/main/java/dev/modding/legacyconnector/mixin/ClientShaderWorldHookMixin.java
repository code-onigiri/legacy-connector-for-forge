package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesShader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site of 1.7.10's {@code EntityRenderer.updateCameraAndRender} world draw (generic, {@link CoremodSitesShader#RENDER_WORLD}): runs
 * the hooks right after the modern world draw, before the GUI. No-op without such hooks.
 */
@CoremodHook
@Mixin(GameRenderer.class)
public abstract class ClientShaderWorldHookMixin {
    @WrapOperation(method = "render(FJZ)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel(FJLcom/mojang/blaze3d/vertex/PoseStack;)V"), require = 0)
    private void legacyconnector$coremodWorldDrawn(GameRenderer renderer, float partialTick, long finishTimeNano, PoseStack poseStack, Operation<Void> original) {
        original.call(renderer, partialTick, finishTimeNano, poseStack);
        if (CoremodSitesShader.RENDER_WORLD.listed()) CoremodSitesShader.worldDrawn(partialTick);
    }
}
