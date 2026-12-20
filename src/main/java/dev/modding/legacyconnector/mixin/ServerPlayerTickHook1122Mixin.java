package dev.modding.legacyconnector.mixin;

import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesMore1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook sites (generic, {@code CoremodSitesMore1122.PLAYER_UPDATE_START}, {@code PLAYER_UPDATE_END}): 1.12.2 coremods call hooks around the full player tick ({@code EntityPlayerMP.onUpdateEntity}, called from the connection's tick); a start hook answering true leaves the tick out. A no-op without such a hook.
 */
@CoremodHook
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerTickHook1122Mixin {
    @Inject(method = "doTick", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodPlayerUpdateStart(CallbackInfo ci) {
        if (CoremodSitesMore1122.PLAYER_UPDATE_START.listed() && CoremodSitesMore1122.updateCancelled(CoremodSitesMore1122.PLAYER_UPDATE_START, (ServerPlayer) (Object) this)) {
            ci.cancel();
        }
    }

    @Inject(method = "doTick", at = @At("TAIL"), require = 0)
    private void legacyconnector$coremodPlayerUpdateEnd(CallbackInfo ci) {
        if (CoremodSitesMore1122.PLAYER_UPDATE_END.listed()) CoremodSitesMore1122.entityFires(CoremodSitesMore1122.PLAYER_UPDATE_END, (ServerPlayer) (Object) this);
    }
}
