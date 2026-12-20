package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook sites (generic, {@code CoremodSitesGame1122.PISTON_TICK/PISTON_FINISHING/PISTON_SET_BLOCK/PISTON_PLACED}): 1.12.2 coremods hooked the moving
 * block of a piston ({@code TileEntityPiston.update} and {@code clearPistonTileEntity}): its tick, the end of the move, and the moved block put in place (a hook
 * may put it in place itself, for example with the block entity it carried). The 1.21 moving block's tick and final tick are those places. A no-op without
 * such hooks.
 */
@CoremodHook
@Mixin(PistonMovingBlockEntity.class)
public abstract class PistonMovingGame1122Mixin {
    @Inject(method = "tick", at = @At("HEAD"), require = 0)
    private static void legacyconnector$coremodPistonTick(Level level, BlockPos pos, BlockState state, PistonMovingBlockEntity moving, CallbackInfo ci) {
        if (CoremodSitesGame1122.PISTON_TICK.listed()) CoremodSitesGame1122.pistonTick(level, moving);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/piston/PistonMovingBlockEntity;setRemoved()V",
            shift = At.Shift.AFTER), require = 0)
    private static void legacyconnector$coremodPistonFinishing(Level level, BlockPos pos, BlockState state, PistonMovingBlockEntity moving, CallbackInfo ci) {
        if (CoremodSitesGame1122.PISTON_FINISHING.listed()) CoremodSitesGame1122.pistonFinishing(level, pos);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"), require = 0)
    private static boolean legacyconnector$coremodPistonLanding(Level level, BlockPos pos, BlockState state, int flags, Operation<Boolean> original,
            @Local(argsOnly = true) PistonMovingBlockEntity moving) {
        if (!CoremodSitesGame1122.movingListed()) return original.call(level, pos, state, flags);
        boolean result = CoremodSitesGame1122.pistonSetBlock(level, pos, state, flags) || original.call(level, pos, state, flags);
        CoremodSitesGame1122.pistonPlaced(level, moving);
        return result;
    }

    @WrapOperation(method = "finalTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"), require = 0)
    private boolean legacyconnector$coremodPistonFinalLanding(Level level, BlockPos pos, BlockState state, int flags, Operation<Boolean> original) {
        if (!CoremodSitesGame1122.movingListed()) return original.call(level, pos, state, flags);
        boolean result = CoremodSitesGame1122.pistonSetBlock(level, pos, state, flags) || original.call(level, pos, state, flags);
        CoremodSitesGame1122.pistonPlaced(level, (PistonMovingBlockEntity) (Object) this);
        return result;
    }
}
