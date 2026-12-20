package dev.modding.legacyconnector.api.internal;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.api.LegacyVersion;

/**
 * {@link dev.modding.legacyconnector.api.LegacyBlocks#readAs}: block states that legacy code of one platform reads as another state.
 * Asked on every legacy block read, so an empty table costs one volatile read.
 */
public final class BlockReadAs {
    private static final Map<BlockState, BlockState> V1710 = new ConcurrentHashMap<>();
    private static final Map<BlockState, BlockState> V1122 = new ConcurrentHashMap<>();
    private static volatile boolean any1710;
    private static volatile boolean any1122;

    private BlockReadAs() {}

    public static void put(BlockState from, BlockState to, LegacyVersion version) {
        if (from == null || to == null || version == null) throw new IllegalArgumentException("from, to and version are required");
        if (from == to) return;
        switch (version) {
            case V1_7_10, V1_7_2, V1_6_4, V1_5_2, V1_4_7, V1_2_5 -> {
                V1710.putIfAbsent(from, to);
                any1710 = true;
            }
            case V1_12_2, V1_11_2 -> {
                V1122.putIfAbsent(from, to);
                any1122 = true;
            }
            default -> {} // Beta and 1.20.1 read modern states directly (Beta: its own numeric ids; 1.20.1: the state itself)
        }
    }

    /** The state legacy code of the 1.7.10 platform (1.2.5 to 1.7.10) reads in place of {@code state}. */
    public static BlockState as1710(BlockState state) {
        if (!any1710) return state;
        BlockState to = V1710.get(state);
        return to == null ? state : to;
    }

    /** The state legacy code of the 1.12.2 platform reads in place of {@code state}. */
    public static BlockState as1122(BlockState state) {
        if (!any1122) return state;
        BlockState to = V1122.get(state);
        return to == null ? state : to;
    }
}
