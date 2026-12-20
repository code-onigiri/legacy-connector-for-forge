package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.NaturalSpawner;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.CAN_SPAWN_HERE}): 1.7.10 coremods answered whether a creature type may spawn at a position during
 * natural spawning. A no-op without such hooks.
 */
@CoremodHook
@Mixin(NaturalSpawner.class)
public abstract class NaturalSpawnCheckHookMixin {
    @WrapOperation(method = "isValidSpawnPostitionForType", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/SpawnPlacements;isSpawnPositionOk(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z"),
            require = 0)
    private static boolean legacyconnector$coremodSpawnCheck(EntityType<?> type, LevelReader reader, BlockPos pos, Operation<Boolean> original,
            @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) MobCategory category) {
        boolean ok = original.call(type, reader, pos);
        return CoremodSitesWorld.CAN_SPAWN_HERE.listed() ? CoremodSitesWorld.canSpawnHere(level, category, pos, ok) : ok;
    }
}
