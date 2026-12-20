package dev.modding.legacyconnector.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesMore1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook sites (generic, {@code CoremodSitesMore1122.HARDNESS}): 1.12.2 coremods answer a block's hardness at a position last thing in {@code IBlockState.getBlockHardness}. A no-op without such a hook.
 */
@CoremodHook
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateHardnessHook1122Mixin {
    @Inject(method = "getDestroySpeed", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$coremodHardness(BlockGetter level, BlockPos pos, CallbackInfoReturnable<Float> cir) {
        if (!CoremodSitesMore1122.HARDNESS.listed()) return;
        float value = cir.getReturnValueF();
        float changed = CoremodSitesMore1122.hardness(level, pos, value);
        if (changed != value) cir.setReturnValue(changed);
    }
}
