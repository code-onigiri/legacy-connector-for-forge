package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.injection.At;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesMore1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook sites (generic, {@code CoremodSitesMore1122.Client.RAIN_TEMPERATURE}, {@code RAIN_PARTICLES}): 1.12.2 coremods answer the biome temperature the rain renderer and the rain particles use (rain at 0.15 and above, snow below), and whether a biome gets rain particles. A no-op without such a hook.
 */
@CoremodHook
@Mixin(LevelRenderer.class)
public abstract class LevelRendererWeatherHook1122Mixin {
    @WrapOperation(method = "tickRain", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;"), require = 0)
    private Biome.Precipitation legacyconnector$coremodRainParticles(Biome biome, BlockPos pos, Operation<Biome.Precipitation> original) {
        Biome.Precipitation value = original.call(biome, pos);
        return CoremodSitesMore1122.Client.RAIN_TEMPERATURE.listed() || CoremodSitesMore1122.Client.RAIN_PARTICLES.listed()
                ? CoremodSitesMore1122.Client.precipitation(biome, pos, value, true) : value;
    }

    @WrapOperation(method = "renderSnowAndRain", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;"), require = 0)
    private Biome.Precipitation legacyconnector$coremodRainRendered(Biome biome, BlockPos pos, Operation<Biome.Precipitation> original) {
        Biome.Precipitation value = original.call(biome, pos);
        return CoremodSitesMore1122.Client.RAIN_TEMPERATURE.listed() ? CoremodSitesMore1122.Client.precipitation(biome, pos, value, false) : value;
    }
}
