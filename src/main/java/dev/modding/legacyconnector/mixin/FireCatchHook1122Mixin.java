package dev.modding.legacyconnector.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSites1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@CoremodHook
@Mixin(FireBlock.class)
public abstract class FireCatchHook1122Mixin {
    @Inject(method = "canCatchFire", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void legacyconnector$fire(BlockGetter level, BlockPos pos, Direction face, CallbackInfoReturnable<Boolean> cir) {
        if (CoremodSites1122.FIRE_CATCH.listed()) cir.setReturnValue(CoremodSites1122.canCatchFire(cir.getReturnValueZ(), level, pos));
    }

    @WrapOperation(method = "checkBurnOut", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getFlammability(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)I"), require = 0)
    private int legacyconnector$burn(BlockState state, BlockGetter level, BlockPos pos, Direction face, Operation<Integer> original) {
        int value = original.call(state, level, pos, face);
        return CoremodSites1122.FIRE_BURN.listed() ? CoremodSites1122.fireRate(CoremodSites1122.FIRE_BURN, value, level, pos, null) : value;
    }

    @WrapOperation(method = "getIgniteOdds(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)I", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getFireSpreadSpeed(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)I"), require = 0)
    private int legacyconnector$spread(BlockState state, BlockGetter level, BlockPos neighbor, Direction neighborFace, Operation<Integer> original) {
        int value = original.call(state, level, neighbor, neighborFace);
        // Forge's Block.getFireSpreadSpeed (the neighbour's own method, its position) first, then the fire's use of it (the fire's position)
        if (CoremodSites1122.FIRE_SPREAD_AT.listed()) value = CoremodSites1122.fireRate(CoremodSites1122.FIRE_SPREAD_AT, value, level, neighbor, neighborFace);
        return CoremodSites1122.FIRE_SPREAD.listed()
                ? CoremodSites1122.fireRate(CoremodSites1122.FIRE_SPREAD, value, level, neighbor.relative(neighborFace), neighborFace.getOpposite()) : value;
    }
}
