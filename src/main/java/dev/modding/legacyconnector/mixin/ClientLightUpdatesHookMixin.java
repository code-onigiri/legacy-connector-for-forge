package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesClient.CLIENT_CHUNK_UPDATES}): 1.7.10 coremods replaced the client tick's
 * {@code chunkProvider.unloadQueuedChunks()} call (its relight-check pass) in {@code WorldClient.tick}. Its place is 1.21's client light pass,
 * the {@code ClientLevel.pollLightUpdates} call of {@code LevelRenderer.renderLevel}: it runs when the hook calls through. A no-op without such a hook.
 */
@CoremodHook
@Mixin(LevelRenderer.class)
public abstract class ClientLightUpdatesHookMixin {
    @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;pollLightUpdates()V"), require = 0)
    private void legacyconnector$coremodLightUpdates(ClientLevel level, Operation<Void> original) {
        if (!CoremodSitesClient.CLIENT_CHUNK_UPDATES.listed()) {
            original.call(level);
            return;
        }
        CoremodSitesClient.lightUpdates(level, () -> original.call(level));
    }
}
