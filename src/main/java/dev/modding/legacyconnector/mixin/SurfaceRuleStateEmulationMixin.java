package dev.modding.legacyconnector.mixin;

import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.core.emulation.LegacyEmulation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Legacy emulation (noDeepslate): the surface rule's deepslate layer is stone (any dimension's or mod's surface rule). */
@Mixin(targets = "net.minecraft.world.level.levelgen.SurfaceRules$StateRule")
public abstract class SurfaceRuleStateEmulationMixin {
    @Inject(method = "tryApply", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$emulate(int x, int y, int z, CallbackInfoReturnable<BlockState> cir) {
        if (!LegacyEmulation.NO_DEEPSLATE) return;
        BlockState s = cir.getReturnValue();
        BlockState r = LegacyEmulation.surface(s);
        if (r != s) cir.setReturnValue(r);
    }
}
