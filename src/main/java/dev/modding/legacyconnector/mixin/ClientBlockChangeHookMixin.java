package dev.modding.legacyconnector.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site of block changes sent by the server (generic, {@link CoremodSitesClient#BLOCK_CHANGE_RECEIVED}): first thing of 1.7.10's
 * {@code WorldClient.invalidateRegionAndSetBlock} (single and multi-block change packets). A no-op without such a hook.
 */
@CoremodHook
@Mixin(ClientLevel.class)
public abstract class ClientBlockChangeHookMixin {
    @Inject(method = "setServerVerifiedBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)V", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodBlockChangeReceived(BlockPos pos, BlockState state, int flags, CallbackInfo ci) {
        if (CoremodSitesClient.BLOCK_CHANGE_RECEIVED.listed()) CoremodSitesClient.blockChangeReceived(pos, state);
    }
}
