package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import dev.modding.legacyconnector.core.client.TranslatedRenderGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Each entity the world renderer draws leaves the frame's pose stack as it found it ({@link TranslatedRenderGuard#balance}): a translated mod's
 * layer or render event listener running inside a vanilla entity renderer that left an entry pushed ended the frame with "Pose stack not empty"
 * (ATM 7 client run). Vanilla's own renderers are balanced, so for them nothing changes.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelEntityPoseGuardMixin {
    @WrapOperation(method = "renderEntity",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;render(Lnet/minecraft/world/entity/Entity;DDDFFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"),
            require = 0)
    private void legacyconnector$balanceEntityPose(EntityRenderDispatcher dispatcher, Entity entity, double x, double y, double z, float yaw, float partialTick,
            PoseStack pose, MultiBufferSource buffers, int light, Operation<Void> original) {
        PoseStack.Pose top = pose.last();
        try {
            original.call(dispatcher, entity, x, y, z, yaw, partialTick, pose, buffers, light);
        } finally {
            TranslatedRenderGuard.balance(pose, top, entity.getType());
        }
    }
}
