package dev.modding.legacyconnector.mixin;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseChunk;
import dev.modding.legacyconnector.core.emulation.LegacyEmulation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Legacy emulation: ore veins' tuff, raw ore blocks, deepslate ores and copper, as the terrain noise produces them. */
@Mixin(NoiseChunk.class)
public abstract class NoiseChunkEmulationMixin {
    @Inject(method = "getInterpolatedState", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$emulate(CallbackInfoReturnable<BlockState> cir) {
        if (!LegacyEmulation.WORLDGEN) return;
        BlockState s = cir.getReturnValue();
        if (s == null) return;
        BlockState r = LegacyEmulation.generated(s, true);
        if (r != s) cir.setReturnValue(r == LegacyEmulation.SKIP ? net.minecraft.world.level.block.Blocks.STONE.defaultBlockState() : r);
    }
}
