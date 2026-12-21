package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.client.CoremodSitesR8B1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesR8B1122.RESORT}): 1.12.2 coremods do a chunk's translucency resort themselves
 * ({@code RenderChunk.resortTransparency}); 1.21's resort task reads the section's vertex sorting right before it sorts (after its own "has translucent
 * geometry" checks). The hook runs there with legacy views; the 1.21 sort still follows (it orders the index buffer of every quad of the section). With
 * Sodium the vanilla task does not run and nothing fires. A no-op without such a hook.
 */
@CoremodHook
@Mixin(targets = "net.minecraft.client.renderer.chunk.ChunkRenderDispatcher$RenderChunk$ResortTransparencyTask")
public abstract class ResortTaskHook1122r8BMixin {
    @WrapOperation(method = "doTask", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/ChunkRenderDispatcher$RenderChunk;beginLayer(Lcom/mojang/blaze3d/vertex/BufferBuilder;)V"),
            require = 0)
    private void legacyconnector$coremodR8Resort(ChunkRenderDispatcher.RenderChunk section, com.mojang.blaze3d.vertex.BufferBuilder builder,
            Operation<Void> original) {
        if (CoremodSitesR8B1122.RESORT.listed()) CoremodSitesR8B1122.resorted(section);
        original.call(section, builder);
    }
}
