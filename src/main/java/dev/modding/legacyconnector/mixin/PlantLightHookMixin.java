package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StemBlock;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesPlants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesPlants}): the light check of the crop and stem random ticks. The patched 1.7.10 tick asked the
 * "may it grow" hook before its light check, so an ALLOW answer passes it (and a DENY fails it); the other plants have no light check.
 */
@CoremodHook
@Mixin({CropBlock.class, StemBlock.class})
public abstract class PlantLightHookMixin {
    @WrapOperation(method = "randomTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;getRawBrightness(Lnet/minecraft/core/BlockPos;I)I"), require = 0)
    private int legacyconnector$coremodPlantLight(ServerLevel level, BlockPos pos, int darkening, Operation<Integer> original) {
        int light = original.call(level, pos, darkening);
        return CoremodSitesPlants.any() ? CoremodSitesPlants.light(light) : light;
    }
}
