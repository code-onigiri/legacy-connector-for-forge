package dev.modding.legacyconnector.core;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Development aid of the placement self test: remembers what legacy code writes to a level while one item is placed, refuses writes past a number of
 * positions (a block whose {@code onBlockAdded} builds a whole city), and puts the old blocks back. It limits writes only: a loop that never ends
 * still hangs. Outside a test {@link #refuses} is one null check.
 */
public final class PlacementBudget {
    private static volatile PlacementBudget active;

    private final Thread thread = Thread.currentThread();
    private final LevelAccessor level;
    private final int limit;
    private final Long2ObjectLinkedOpenHashMap<BlockState> before = new Long2ObjectLinkedOpenHashMap<>();
    private int refused;
    private boolean closed;

    private PlacementBudget(LevelAccessor level, int limit) {
        this.level = level;
        this.limit = limit;
    }

    /** Starts to count the writes this thread makes to the level. */
    public static PlacementBudget begin(LevelAccessor level, int limit) {
        return active = new PlacementBudget(level, limit);
    }

    /** Called by a legacy world before it writes to a live level: true refuses the write. */
    public static boolean refuses(LevelAccessor level, BlockPos pos) {
        PlacementBudget b = active;
        return b != null && b.thread == Thread.currentThread() && b.level == level && b.refuse(pos);
    }

    private boolean refuse(BlockPos pos) {
        if (closed) return true;
        long key = pos.asLong();
        if (before.containsKey(key)) return false;
        if (before.size() >= limit) {
            refused++;
            return true;
        }
        before.put(key, level.getBlockState(pos));
        return false;
    }

    /**
     * Remembers the position as it is now, before the item is used. The game itself places the item's block, which is not counted here; when that block
     * then builds over itself, its own state would be taken for the old one, and putting it back would start the building again.
     */
    public void remember(BlockPos pos) {
        before.putIfAbsent(pos.asLong(), level.getBlockState(pos));
    }

    /** Whether a position other than this one was written. */
    public boolean wroteBeside(BlockPos pos) {
        return before.size() > (before.containsKey(pos.asLong()) ? 1 : 0);
    }

    /** Positions written or remembered. */
    public int written() {
        return before.size();
    }

    /** Writes refused because the limit was reached. */
    public int refused() {
        return refused;
    }

    /** The box of all positions written, or null. */
    public net.minecraft.world.phys.AABB box() {
        net.minecraft.world.phys.AABB box = null;
        for (long key : before.keySet()) {
            var one = new net.minecraft.world.phys.AABB(BlockPos.of(key));
            box = box == null ? one : box.minmax(one);
        }
        return box;
    }

    /** Puts the old blocks back, last write first, without drops or updates; what the removed blocks write meanwhile is refused. Ends the count. */
    public void restore() {
        closed = true;
        try {
            while (!before.isEmpty()) {
                BlockPos pos = BlockPos.of(before.lastLongKey());
                BlockState old = before.removeLast();
                if (level.getBlockState(pos) == old) continue;
                try {
                    Clearable.tryClear(level.getBlockEntity(pos));
                    level.setBlock(pos, old, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
                } catch (RuntimeException | LinkageError e) {
                    // a block that fails as it is removed: the rest still goes back
                }
            }
        } finally {
            active = null;
        }
    }
}
