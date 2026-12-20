package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.feature.SnowAndFreezeFeature;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesGen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook sites (generic, {@code CoremodSitesGen.ICE_ON_GEN/SNOW_ON_GEN}): 1.7.10 coremods answered where ChunkProviderGenerate.populate froze water and
 * laid snow; the modern game does that pass in the snow-and-freeze feature. The hook answers in place of the biome's check; without one the game's check runs.
 */
@CoremodHook
@Mixin(SnowAndFreezeFeature.class)
public abstract class SnowAndFreezeGenHookMixin {
    @WrapOperation(method = "place", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/biome/Biome;shouldFreeze(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Z)Z"), require = 0)
    private boolean legacyconnector$coremodIceOnGen(Biome biome, LevelReader level, BlockPos pos, boolean byWater, Operation<Boolean> original) {
        if (CoremodSitesGen.ICE_ON_GEN.listed()) {
            Boolean hooked = CoremodSitesGen.onGenFeature(false, level, pos);
            if (hooked != null) return hooked;
        }
        return original.call(biome, level, pos, byWater);
    }

    @WrapOperation(method = "place", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/biome/Biome;shouldSnow(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z"), require = 0)
    private boolean legacyconnector$coremodSnowOnGen(Biome biome, LevelReader level, BlockPos pos, Operation<Boolean> original) {
        if (CoremodSitesGen.SNOW_ON_GEN.listed()) {
            Boolean hooked = CoremodSitesGen.onGenFeature(true, level, pos);
            if (hooked != null) return hooked;
        }
        return original.call(biome, level, pos);
    }
}
