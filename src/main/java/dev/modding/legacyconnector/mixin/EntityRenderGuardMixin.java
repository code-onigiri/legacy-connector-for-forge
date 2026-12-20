package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import dev.modding.legacyconnector.core.client.TranslatedRenderGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A translated mod's entity renderer keeps the frame's pose stack balanced ({@link TranslatedRenderGuard}); other renderers draw as before. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderGuardMixin {
    @WrapOperation(method = "render",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;render(Lnet/minecraft/world/entity/Entity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"),
            require = 0)
    private void legacyconnector$guardTranslatedEntityRenderer(EntityRenderer<?> renderer, Entity entity, float yaw, float partialTick, PoseStack pose,
            MultiBufferSource buffers, int light, Operation<Void> original) {
        TranslatedRenderGuard.render(renderer, pose, () -> original.call(renderer, entity, yaw, partialTick, pose, buffers, light));
    }
}
