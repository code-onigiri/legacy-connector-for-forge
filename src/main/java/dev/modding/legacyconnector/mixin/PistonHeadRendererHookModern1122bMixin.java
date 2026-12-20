package dev.modding.legacyconnector.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.PistonHeadRenderer;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesModern1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site (generic, {@code CoremodSitesModern1122b.Client.PISTON_DRAW}): 1.12.2 coremods draw a moving piston block themselves
 * ({@code TileEntityPistonRenderer.render}, 1.21's {@code PistonHeadRenderer.render}, first thing; true leaves the game's drawing out). A no-op without
 * such a hook.
 */
@CoremodHook
@Mixin(PistonHeadRenderer.class)
public abstract class PistonHeadRendererHookModern1122bMixin {
    @Inject(method = "render(Lnet/minecraft/world/level/block/piston/PistonMovingBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/MultiBufferSource;II)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodModernPistonDrawn(PistonMovingBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light,
            int overlay, CallbackInfo ci) {
        if (CoremodSitesModern1122b.Client.PISTON_DRAW.listed() && CoremodSitesModern1122b.Client.pistonDrawn(be, partialTick, pose, buffers, light, overlay)) {
            ci.cancel();
        }
    }
}
