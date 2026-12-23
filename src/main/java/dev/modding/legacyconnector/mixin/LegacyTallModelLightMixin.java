package dev.modding.legacyconnector.mixin;

import java.util.BitSet;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.core.client.CellLight;
import dev.modding.legacyconnector.v1_12_2.adapter.Legacy1122Block;
import dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Models of hosted legacy blocks that are larger than their block keep a valid light under smooth lighting ({@link CellLight}). */
@Mixin(ModelBlockRenderer.class)
public class LegacyTallModelLightMixin {
    @Inject(method = "calculateShape", at = @At("TAIL"), require = 0)
    private void legacyconnector$lightWithinCell(BlockAndTintGetter level, BlockState state, BlockPos pos, int[] vertices, Direction direction,
            float[] shape, BitSet flags, CallbackInfo ci) {
        if (shape != null && (state.getBlock() instanceof Legacy1122Block || state.getBlock() instanceof LegacyBlockAdapter
               )) CellLight.clampToCell(shape);
    }
}
