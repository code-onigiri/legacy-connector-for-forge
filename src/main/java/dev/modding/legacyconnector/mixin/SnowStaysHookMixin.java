package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.SNOW_STAYS}): 1.7.10 coremods let snow lie on blocks of theirs. Additive (never removes snow the
 * game allows); live levels only. A no-op without such hooks.
 */
@CoremodHook
@Mixin(SnowLayerBlock.class)
public abstract class SnowStaysHookMixin {
    @ModifyReturnValue(method = "canSurvive", at = @At("RETURN"), require = 0)
    private boolean legacyconnector$coremodSnow(boolean survives, BlockState state, LevelReader level, BlockPos pos) {
        return survives || CoremodSitesWorld.SNOW_STAYS.listed() && CoremodSitesWorld.snowStays(level, pos);
    }
}
