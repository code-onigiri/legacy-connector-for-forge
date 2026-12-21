package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook sites (generic, {@code CoremodSitesWorld.WALL_CONNECTS}): 1.7.10 coremods decided which blocks walls connect to. Additive here (a hook can connect, never cut a connection the game makes); live levels only, no-ops without such hooks.
 */
@CoremodHook
@Mixin(WallBlock.class)
public abstract class WallConnectHookMixin {
    @WrapOperation(method = {"getStateForPlacement", "updateShape", "sideUpdate"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;isFaceSturdy(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z"),
            require = 0)
    private boolean legacyconnector$coremodNeighbour(BlockState state, BlockGetter getter, BlockPos pos, Direction face, Operation<Boolean> original) {
        if (CoremodSitesWorld.FENCE_CONNECTS.listed() || CoremodSitesWorld.WALL_CONNECTS.listed()) CoremodSitesWorld.neighbour(getter, pos);
        return original.call(state, getter, pos, face);
    }

    @WrapOperation(method = {"getStateForPlacement", "updateShape", "sideUpdate"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/WallBlock;connectsTo(Lnet/minecraft/world/level/block/state/BlockState;ZLnet/minecraft/core/Direction;)Z"), require = 0)
    private boolean legacyconnector$coremodConnects(WallBlock self, BlockState neighbour, boolean sturdy, Direction direction, Operation<Boolean> original) {
        boolean connects = original.call(self, neighbour, sturdy, direction);
        if (!CoremodSitesWorld.FENCE_CONNECTS.listed() && !CoremodSitesWorld.WALL_CONNECTS.listed()) return connects;
        return CoremodSitesWorld.connects(true, connects);
    }
}
