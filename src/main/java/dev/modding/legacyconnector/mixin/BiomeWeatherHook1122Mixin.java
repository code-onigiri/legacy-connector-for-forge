package dev.modding.legacyconnector.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesMore1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook sites (generic, {@code CoremodSitesMore1122.FREEZES}, {@code SNOWS}): 1.12.2 coremods replace the whole freezing and snow checks of a world ({@code World.canBlockFreezeBody}, {@code canSnowAtBody}) with a hook that takes a state object answered by another hook in the same method. A no-op without such a hook.
 */
@CoremodHook
@Mixin(Biome.class)
public abstract class BiomeWeatherHook1122Mixin {
    @Inject(method = "shouldFreeze(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Z)Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodFreezes(LevelReader level, BlockPos pos, boolean mustBeAtEdge, CallbackInfoReturnable<Boolean> cir) {
        if (!CoremodSitesMore1122.FREEZES.listed()) return;
        // 1.12.2's noWaterAdj is the modern mustBeAtEdge (true: only water next to a non-water block freezes)
        Boolean answer = CoremodSitesMore1122.worldRule(CoremodSitesMore1122.FREEZES, level, pos, mustBeAtEdge);
        if (answer != null) cir.setReturnValue(answer);
    }

    @Inject(method = "shouldSnow", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodSnows(LevelReader level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!CoremodSitesMore1122.SNOWS.listed()) return;
        Boolean answer = CoremodSitesMore1122.worldRule(CoremodSitesMore1122.SNOWS, level, pos, Boolean.TRUE);
        if (answer != null) cir.setReturnValue(answer);
    }
}
