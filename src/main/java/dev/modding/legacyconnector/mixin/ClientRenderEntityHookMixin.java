package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site of entity rendering (generic, {@link CoremodSitesRender#ENTITY_RENDER}): 1.7.10's RenderManager.renderEntityWithPosYaw called
 * {@code Render.doRender} here; a hook that replaced that call decides whether the modern renderer draws (through a legacy Render view). Shadow, fire
 * and hit box stay the dispatcher's, as they stayed RenderManager's. A no-op without such a hook.
 */
@CoremodHook
@Mixin(EntityRenderDispatcher.class)
public abstract class ClientRenderEntityHookMixin {
    @WrapOperation(method = "render(Lnet/minecraft/world/entity/Entity;DDDFFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;render(Lnet/minecraft/world/entity/Entity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"),
            require = 0)
    private void legacyconnector$coremodEntityRender(EntityRenderer<?> renderer, Entity entity, float yaw, float partialTicks, PoseStack pose,
            MultiBufferSource buffers, int light, Operation<Void> original, @Local(argsOnly = true, ordinal = 0) double x,
            @Local(argsOnly = true, ordinal = 1) double y, @Local(argsOnly = true, ordinal = 2) double z) {
        if (!CoremodSitesRender.ENTITY_RENDER.listed()
                || !CoremodSitesRender.modernEntity(renderer, entity, x, y, z, yaw, partialTicks, pose, buffers, light, original)) {
            original.call(renderer, entity, yaw, partialTicks, pose, buffers, light);
        }
    }
}
