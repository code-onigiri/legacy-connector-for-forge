package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesPlants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook sites (generic, {@code CoremodSitesPlants}): 1.7.10 coremods asked first thing in a mushroom's random tick whether it may spread (ALLOW passes
 * the 1 in 25 chance, DENY stops it) and were told after it spread (AppleCore). A no-op without such a hook.
 */
@CoremodHook
@Mixin(MushroomBlock.class)
public abstract class MushroomGrowthHookMixin {
    @Inject(method = "randomTick", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodMushroomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (CoremodSitesPlants.any()) CoremodSitesPlants.begin((Block) (Object) this, state, level, pos, random);
    }

    @WrapOperation(method = "randomTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextInt(I)I", ordinal = 0), require = 0)
    private int legacyconnector$coremodMushroomChance(RandomSource random, int bound, Operation<Integer> original) {
        int draw = original.call(random, bound);
        return CoremodSitesPlants.any() ? CoremodSitesPlants.chance(draw) : draw;
    }

    @Inject(method = "randomTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z",
            shift = At.Shift.AFTER), require = 0)
    private void legacyconnector$coremodMushroomSpread(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (CoremodSitesPlants.any()) CoremodSitesPlants.grows(true);
    }

    @Inject(method = "randomTick", at = @At("RETURN"), require = 0)
    private void legacyconnector$coremodMushroomTickEnd(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (CoremodSitesPlants.any()) CoremodSitesPlants.end();
    }
}
