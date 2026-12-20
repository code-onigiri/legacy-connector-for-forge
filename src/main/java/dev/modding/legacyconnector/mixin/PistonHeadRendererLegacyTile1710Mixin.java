package dev.modding.legacyconnector.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.PistonHeadRenderer;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import dev.modding.legacyconnector.v1_7_10.bridge.LegacyMovingPiston1710;
import dev.modding.legacyconnector.v1_7_10.client.LegacyBlockEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A mod's own moving-piston tile entity ({@link LegacyMovingPiston1710}) is drawn by the mod's tile entity renderer, as in 1.7.10. */
@Mixin(PistonHeadRenderer.class)
public abstract class PistonHeadRendererLegacyTile1710Mixin {
    @Inject(method = "render(Lnet/minecraft/world/level/block/piston/PistonMovingBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/MultiBufferSource;II)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$legacyTileDrawn(PistonMovingBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light,
            int overlay, CallbackInfo ci) {
        if (be instanceof LegacyMovingPiston1710 legacy) {
            LegacyBlockEntityRenderer.renderTile(be, legacy.legacy(), partialTick, pose, buffers, light, overlay);
            ci.cancel();
        }
    }
}
