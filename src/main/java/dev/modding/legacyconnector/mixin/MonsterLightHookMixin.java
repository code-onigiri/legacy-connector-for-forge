package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.LevelReader;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.MONSTER_PATH_LIGHT}): 1.7.10 coremods changed the light a monster weighs a position by
 * when it picks where to walk (monsters that seek the light, or ignore it). A no-op without such hooks.
 */
@CoremodHook
@Mixin(Monster.class)
public abstract class MonsterLightHookMixin {
    @WrapOperation(method = "getWalkTargetValue", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/LevelReader;getPathfindingCostFromLightLevels(Lnet/minecraft/core/BlockPos;)F"), require = 0)
    private float legacyconnector$coremodPathLight(LevelReader level, BlockPos pos, Operation<Float> original) {
        float cost = original.call(level, pos);
        return CoremodSitesWorld.MONSTER_PATH_LIGHT.listed() ? CoremodSitesWorld.monsterPathCost((Monster) (Object) this, cost) : cost;
    }
}
