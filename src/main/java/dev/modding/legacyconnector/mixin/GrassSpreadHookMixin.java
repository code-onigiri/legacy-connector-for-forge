package dev.modding.legacyconnector.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SpreadingSnowyDirtBlock;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesGen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook sites (generic, {@code CoremodSitesGen.GRASS_SPREAD/MYCELIUM_SPREAD}): 1.7.10 coremods replaced the grass and mycelium tick (dying in the
 * dark, spreading in the light). For vanilla grass and mycelium the hook runs the tick in its place; without one the game's tick runs.
 */
@CoremodHook
@Mixin(SpreadingSnowyDirtBlock.class)
public abstract class GrassSpreadHookMixin {
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodSpreadTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (!CoremodSitesGen.GRASS_SPREAD.listed() && !CoremodSitesGen.MYCELIUM_SPREAD.listed()) return;
        boolean mycelium = state.is(Blocks.MYCELIUM);
        if (!mycelium && !state.is(Blocks.GRASS_BLOCK)) return;
        if (CoremodSitesGen.spreadTick(mycelium, level, pos, state, random)) ci.cancel();
    }
}
