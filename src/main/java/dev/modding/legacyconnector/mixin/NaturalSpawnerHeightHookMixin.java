package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.SPAWN_Y}): 1.7.10 coremods chose the height natural spawning tries in a column (mobs
 * kept off the surface or out of caves). A no-op without such hooks.
 */
@CoremodHook
@Mixin(NaturalSpawner.class)
public abstract class NaturalSpawnerHeightHookMixin {
    @ModifyReturnValue(method = "getRandomPosWithin", at = @At("RETURN"), require = 0)
    private static BlockPos legacyconnector$coremodSpawnHeight(BlockPos pos, Level level, LevelChunk chunk) {
        return CoremodSitesWorld.SPAWN_Y.listed() ? CoremodSitesWorld.spawnHeight(level, pos) : pos;
    }
}
