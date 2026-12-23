package dev.modding.legacyconnector.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import dev.modding.legacyconnector.client.SecondWorldView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Diagnostics of a whole second view (client/SecondWorldView): the pose each block entity of the frame gets. Free outside such a frame. */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class SecondViewBlockEntityProbeMixin {
    @Inject(method = "render(Lnet/minecraft/world/level/block/entity/BlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;)V",
            at = @At("HEAD"), require = 0)
    private void legacyconnector$secondViewBlockEntity(BlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, CallbackInfo ci) {
        if (SecondWorldView.drawingWholeView()) SecondWorldView.probeBlockEntity(be, pose);
    }
}
