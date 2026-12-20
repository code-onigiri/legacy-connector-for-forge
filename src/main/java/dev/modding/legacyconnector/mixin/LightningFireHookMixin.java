package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.LIGHTNING_FIRE}): 1.7.10 coremods set the fire a lightning bolt starts themselves, or
 * left it out (a "no lightning grief" option). A no-op without such hooks.
 */
@CoremodHook
@Mixin(LightningBolt.class)
public abstract class LightningFireHookMixin {
    @WrapOperation(method = "spawnFire", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"),
            require = 0)
    private boolean legacyconnector$coremodLightningFire(Level level, BlockPos pos, BlockState state, Operation<Boolean> original) {
        if (CoremodSitesWorld.LIGHTNING_FIRE.listed() && CoremodSitesWorld.lightningFire(level, pos)) return true;
        return original.call(level, pos, state);
    }
}
