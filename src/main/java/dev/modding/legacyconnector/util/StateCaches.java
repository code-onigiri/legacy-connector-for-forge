package dev.modding.legacyconnector.util;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Builds the cached answers of block states (solid, light, shapes) again after something they depend on changed. */
public final class StateCaches {
    private StateCaches() {}

    /** Every state of the block. */
    public static void rebuild(Block block) {
        for (BlockState state : block.getStateDefinition().getPossibleStates()) rebuild(state);
    }

    /** {@code initCache()} alone asks the state, whose answers come from the cache still in place: solid and light block would never change. */
    public static void rebuild(BlockState state) {
        state.cache = null;
        state.initCache();
    }
}
