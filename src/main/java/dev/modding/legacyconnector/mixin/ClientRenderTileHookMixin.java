package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site of block entity rendering (generic, {@link CoremodSitesRender#TILE_RENDER}): 1.7.10's TileEntityRendererDispatcher called the
 * renderer here; a hook that replaced that call decides whether the modern renderer draws (through a legacy renderer view). A no-op without such a hook.
 */
@CoremodHook
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class ClientRenderTileHookMixin {
    @WrapOperation(method = "setupAndRender",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;render(Lnet/minecraft/world/level/block/entity/BlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V"),
            require = 0)
    private static void legacyconnector$coremodTileRender(BlockEntityRenderer<?> renderer, BlockEntity be, float partialTick, PoseStack pose,
            MultiBufferSource buffers, int light, int overlay, Operation<Void> original) {
        if (!CoremodSitesRender.TILE_RENDER.listed()
                || !CoremodSitesRender.modernTile(renderer, be, partialTick, pose, buffers, light, overlay, original)) {
            original.call(renderer, be, partialTick, pose, buffers, light, overlay);
        }
    }
}
