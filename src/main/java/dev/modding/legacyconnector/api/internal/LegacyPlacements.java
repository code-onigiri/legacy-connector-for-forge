package dev.modding.legacyconnector.api.internal;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.api.LegacyBlocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Addons' replacements of what 1.7.10 code places ({@link LegacyBlocks#onLegacyPlace}); read by the 1.7.10 {@code World.setBlock}. */
public final class LegacyPlacements {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/AddonApi");
    private static final Map<Block, LegacyBlocks.Placement> BY_BLOCK = new ConcurrentHashMap<>();

    private LegacyPlacements() {}

    public static void register(Block block, LegacyBlocks.Placement placement) {
        BY_BLOCK.put(block, placement);
    }

    /** The state 1.7.10 code really places at {@code pos}: {@code state} unless an addon replaced its block's placement; null places nothing. */
    public static BlockState placed(LevelAccessor level, BlockPos pos, BlockState state) {
        if (state == null || BY_BLOCK.isEmpty()) return state;
        LegacyBlocks.Placement placement = BY_BLOCK.get(state.getBlock());
        if (placement == null) return state;
        try {
            return placement.place(level, pos, state);
        } catch (RuntimeException | LinkageError e) {
            LOG.debug("An addon's placement of {} failed; the block is placed as it is: {}", state, e.toString());
            return state;
        }
    }
}
