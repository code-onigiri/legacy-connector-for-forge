package dev.modding.legacyconnector.mixin;

import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import dev.modding.legacyconnector.v1_7_10.bridge.TerrainEvents1710;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Forge 1.7.10's {@code ChunkProviderEvent.ReplaceBiomeBlocks}, which NeoForge has no event for: between the bare terrain and the biomes' surface. */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class NoiseSurfaceHookMixin {
    @Inject(method = "buildSurface(Lnet/minecraft/server/level/WorldGenRegion;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/chunk/ChunkAccess;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$replaceBiomeBlocks(WorldGenRegion region, StructureManager structures, RandomState random, ChunkAccess chunk, CallbackInfo ci) {
        if (TerrainEvents1710.surface(region, chunk)) ci.cancel();
    }
}
