package dev.modding.legacyconnector.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.client.CoremodSitesRender1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site (generic, {@code CoremodSitesRender1122.TILE_DRAW}): 1.12.2 coremods were told of every tile entity drawn
 * (TileEntityRendererDispatcher.render). Here vanilla's block entity dispatcher tells them, with the legacy tile entity. A no-op without such hooks.
 */
@CoremodHook
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityRenderDispatcherRender1122Mixin {
    @Inject(method = "render(Lnet/minecraft/world/level/block/entity/BlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;)V",
            at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodRender1122TileDraw(BlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, CallbackInfo ci) {
        if (CoremodSitesRender1122.TILE_DRAW.listed()) CoremodSitesRender1122.tileDraw(be);
    }
}
