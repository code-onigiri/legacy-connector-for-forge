package dev.modding.legacyconnector.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSites;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;

/**
 * Coremod hook site (generic, {@code CoremodSites.Client.BLOCK_REACH}): 1.7.10 coremods changed the distance at which the client reaches blocks
 * ({@code PlayerControllerMP.getBlockReachDistance}), which corresponds to {@code MultiPlayerGameMode.getPickRange()} in 1.20.1.
 */
@CoremodHook
@Mixin(MultiPlayerGameMode.class)
public abstract class PlayerBlockReachHookMixin {
    @Inject(method = "getPickRange", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$coremodBlockReach(CallbackInfoReturnable<Float> cir) {
        double reach = cir.getReturnValueF();
        if (CoremodSites.Client.BLOCK_REACH.listed()) reach = CoremodSites.Client.blockReach(reach);
        reach = dev.modding.legacyconnector.v1_7_10.client.LegacyRendererOverrides.blockReach(reach);
        if ((float) reach != cir.getReturnValueF()) cir.setReturnValue((float) reach);
    }
}
