package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook sites (generic, {@code CoremodSitesWorld.RANDOM_TICK/SCHEDULED_TICK}): 1.7.10 coremods replaced WorldServer's call of
 * {@code Block.updateTick} for random and scheduled ticks (DragonAPI's block-tick event, which lets mods speed up, stop or watch block ticks).
 * The hook runs the tick in its place; without such a hook the game's own call runs.
 */
@CoremodHook
@Mixin(ServerLevel.class)
public abstract class ServerLevelBlockTickHookMixin {
    @WrapOperation(method = "tickChunk", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;randomTick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"),
            require = 0)
    private void legacyconnector$coremodRandomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, Operation<Void> original) {
        if (CoremodSitesWorld.RANDOM_TICK.listed() && CoremodSitesWorld.blockTick(false, level, pos, state)) return;
        original.call(state, level, pos, random);
    }

    @WrapOperation(method = "tickBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;tick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"),
            require = 0)
    private void legacyconnector$coremodScheduledTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, Operation<Void> original) {
        if (CoremodSitesWorld.SCHEDULED_TICK.listed() && CoremodSitesWorld.blockTick(true, level, pos, state)) return;
        original.call(state, level, pos, random);
    }
}
