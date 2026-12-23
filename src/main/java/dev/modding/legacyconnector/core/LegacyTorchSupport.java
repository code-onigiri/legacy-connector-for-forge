package dev.modding.legacyconnector.core;

import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * 1.7.10's {@code BlockTorch.onBlockAdded}: a torch (redstone torches too) written with metadata 0 has no direction yet and takes the first solid
 * face beside it, west, east, north, south, and the floor last. Structure pieces relied on it: {@code getMetadataWithOffset} never turned torches,
 * so they were all written with 0. Since 1.8 metadata 0 is a standing torch and nothing is chosen.
 */
public final class LegacyTorchSupport {
    private static final Direction[] ORDER = {Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH};

    private LegacyTorchSupport() {}

    /** A standing torch of the game's own, which is what metadata 0 flattens to. */
    public static boolean standing(BlockState state) {
        return state.is(Blocks.TORCH) || state.is(Blocks.REDSTONE_TORCH);
    }

    /** @param noDirection the torch was written with metadata 0 by a mod of 1.7.10 or older: it takes a wall even where it could stand */
    public static BlockState settle(net.minecraft.world.level.LevelReader level, BlockPos pos, BlockState state, boolean noDirection) {
        if (!noDirection) return settle(level, pos, state);
        return attach(state, pos, (at, side) -> level.hasChunkAt(at) && level.getBlockState(at).isFaceSturdy(level, at, side));
    }

    /** A torch whose write waited for its chunk: when it stands on nothing it had no direction, and its walls can be read only now. */
    public static BlockState settle(net.minecraft.world.level.LevelReader level, BlockPos pos, BlockState state) {
        if (!standing(state) || state.canSurvive(level, pos)) return state;
        return attach(state, pos, (at, side) -> level.hasChunkAt(at) && level.getBlockState(at).isFaceSturdy(level, at, side));
    }

    /**
     * The torch as 1.7.10 left it: on the first wall that holds it, else the standing torch as it is.
     *
     * @param solid whether the block at a position has a solid face on the given side (false where it cannot be read)
     */
    public static BlockState attach(BlockState torch, BlockPos pos, BiPredicate<BlockPos, Direction> solid) {
        if (!standing(torch)) return torch;
        for (Direction side : ORDER) {
            Direction facing = side.getOpposite();
            if (!solid.test(pos.relative(side), facing)) continue;
            if (torch.is(Blocks.TORCH)) return Blocks.WALL_TORCH.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing);
            return Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing)
                    .setValue(BlockStateProperties.LIT, torch.getValue(BlockStateProperties.LIT));
        }
        return torch;
    }
}
