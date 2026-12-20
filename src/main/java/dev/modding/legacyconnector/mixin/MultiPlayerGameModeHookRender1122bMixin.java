package dev.modding.legacyconnector.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.client.CoremodSitesRender1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site (generic, {@code CoremodSitesRender1122b.STOP_USING}): 1.12.2 coremods hooked {@code PlayerControllerMP.onStoppedUsingItem} after the held
 * item is synced: true leaves the release packet and the release out. 1.21's {@code MultiPlayerGameMode.releaseUsingItem} has the same steps (the legacy
 * shim's PlayerControllerMP calls it). A no-op without such a hook.
 */
@CoremodHook
@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeHookRender1122bMixin {
    @Inject(method = "releaseUsingItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;ensureHasSentCarriedItem()V",
            shift = At.Shift.AFTER), cancellable = true, require = 0)
    private void legacyconnector$coremodStopUsing(Player player, CallbackInfo ci) {
        if (CoremodSitesRender1122b.STOP_USING.listed() && CoremodSitesRender1122b.cancels(CoremodSitesRender1122b.STOP_USING)) ci.cancel();
    }
}
