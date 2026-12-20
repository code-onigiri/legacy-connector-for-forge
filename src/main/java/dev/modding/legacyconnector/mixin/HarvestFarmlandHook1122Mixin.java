package dev.modding.legacyconnector.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.HarvestFarmland;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesMore1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook sites (generic, {@code CoremodSitesMore1122.BLOCK_CHANGE_ALLOWED}): 1.12.2 coremods keep a farming villager from harvesting or planting at a position a hook protects. A no-op without such a hook.
 */
@CoremodHook
@Mixin(HarvestFarmland.class)
public abstract class HarvestFarmlandHook1122Mixin {
    @Inject(method = "validPos", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$coremodFarmAllowed(BlockPos pos, ServerLevel level, CallbackInfoReturnable<Boolean> cir) {
        if (CoremodSitesMore1122.BLOCK_CHANGE_ALLOWED.listed() && cir.getReturnValueZ() && !CoremodSitesMore1122.blockChangeAllowed(level, pos)) cir.setReturnValue(false);
    }
}
