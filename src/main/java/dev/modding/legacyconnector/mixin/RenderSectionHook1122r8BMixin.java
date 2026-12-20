package dev.modding.legacyconnector.mixin;

import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.client.CoremodSitesR8B1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site (generic, {@code CoremodSitesR8B1122.SECTION_MOVED}): 1.12.2 coremods see a chunk placed at a new position
 * ({@code RenderChunk.setPosition}, when the position changes); 1.21's {@code RenderSection.setOrigin} runs exactly then (the view area calls it only
 * for a changed origin, the constructor once). With Sodium the vanilla sections are not used and nothing fires. A no-op without such a hook.
 */
@CoremodHook
@Mixin(ChunkRenderDispatcher.RenderChunk.class)
public abstract class RenderSectionHook1122r8BMixin {
    @Inject(method = "setOrigin", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodR8SectionMoved(int x, int y, int z, CallbackInfo ci) {
        if (CoremodSitesR8B1122.SECTION_MOVED.listed()) CoremodSitesR8B1122.sectionMoved((ChunkRenderDispatcher.RenderChunk) (Object) this, x, y, z);
    }
}
