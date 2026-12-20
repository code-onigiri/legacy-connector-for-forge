package dev.modding.legacyconnector.mixin;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.PLAYER_CHUNKS}): 1.7.10 coremods could skip a moving player's chunk update (no new chunks
 * load or are sent around that player while they do). The update itself is 1.21's; a no-op without such hooks.
 */
@CoremodHook
@Mixin(ChunkMap.class)
public abstract class PlayerChunksHookMixin {
    @Shadow @Final ServerLevel level;

    @Inject(method = "move", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodPlayerChunks(ServerPlayer player, CallbackInfo ci) {
        if (CoremodSitesWorld.PLAYER_CHUNKS.listed() && !CoremodSitesWorld.playerChunksUpdate(level, player)) ci.cancel();
    }
}
