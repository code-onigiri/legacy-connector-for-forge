package dev.modding.legacyconnector.mixin.mixinextras;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.core.emulation.LegacyEmulation;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Legacy emulation: blocks that features (any mod's) place during world generation, outside structures: deepslate becomes stone, deepslate
 * ores their stone-layer ore, and tuff or the game's copper ore is not placed into the ground (elsewhere it becomes stone).
 */
@Mixin(WorldGenRegion.class)
public abstract class WorldGenRegionEmulationMixin {
    @WrapMethod(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z")
    private boolean legacyconnector$emulate(BlockPos pos, BlockState state, int flags, int recursionLeft, Operation<Boolean> original) {
        if (LegacyEmulation.WORLDGEN && state != null && !LegacyEmulation.inStructure()) {
            BlockState r = LegacyEmulation.generated(state, false);
            if (r == LegacyEmulation.SKIP) {
                BlockState there = ((WorldGenRegion) (Object) this).getBlockState(pos);
                if (there.is(BlockTags.BASE_STONE_OVERWORLD) || there.is(BlockTags.STONE_ORE_REPLACEABLES)) return false;
                r = Blocks.STONE.defaultBlockState();
            }
            state = r;
        }
        return original.call(pos, state, flags, recursionLeft);
    }
}
