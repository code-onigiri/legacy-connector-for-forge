package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BaseSpawner;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.SPAWNER_SPAWNED}): 1.7.10 coremods were told about every entity a mob spawner spawned
 * (spawner mobs marked or changed). Spawner blocks only; a no-op without such hooks.
 */
@CoremodHook
@Mixin(BaseSpawner.class)
public abstract class BaseSpawnerSpawnedHookMixin {
    @WrapOperation(method = "serverTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;tryAddFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)Z"), require = 0)
    private boolean legacyconnector$coremodSpawned(ServerLevel level, Entity entity, Operation<Boolean> original,
            @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) ServerLevel serverLevel, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) BlockPos pos) {
        boolean added = original.call(level, entity);
        if (added && CoremodSitesWorld.SPAWNER_SPAWNED.listed()) CoremodSitesWorld.spawnerSpawned(serverLevel, pos, entity);
        return added;
    }
}
