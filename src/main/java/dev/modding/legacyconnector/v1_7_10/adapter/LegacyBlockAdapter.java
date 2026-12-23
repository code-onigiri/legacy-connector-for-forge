package dev.modding.legacyconnector.v1_7_10.adapter;

import legacyconnector.v1_7_10.net.minecraft.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * A real 1.21.1 block standing in for a 1.7.10 mod block: {@link LegacyPlainBlockAdapter} or, for a mod's track (a legacy {@code BlockRailBase}),
 * {@link LegacyRailBlockAdapter}, a modern rail. Both forward to the same logic, {@link LegacyBlockCore}. Metadata becomes the {@link #META}
 * block state property (read a state's metadata with {@link #metaOf}); metadata values with a subtype item of their own live in flattened
 * member blocks of the same legacy block ({@code BlockFlattening1710}).
 */
public interface LegacyBlockAdapter extends LegacyBlockHostBase, net.minecraft.world.level.block.Fallable {
    /** A modern falling block entity landed: the legacy BlockFalling hook (landing sound). */
    @Override
    default void onLand(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, BlockState state, BlockState replaced,
                        net.minecraft.world.entity.item.FallingBlockEntity entity) {
        LegacyBlockCore core = mcc$core();
        if (core != null) core.onFallingBlockLanded(level, pos, state);
    }

    IntegerProperty META = LegacyBlockCore.META;

    /** The host of a legacy block: a rail for a mod's track, an entity block when the legacy block has tile entities. */
    static LegacyBlockAdapter create(Block legacy) {
        return LegacyBlockCore.create(legacy);
    }

    /** Whether the mod's class (not the shim's) overrides the legacy method. */
    static boolean overrides(Object obj, String name, Class<?>... params) {
        return LegacyBlockCore.overrides(obj, name, params);
    }

    /** Whether two modern blocks hold states of the same legacy block (a base and its flattened members). */
    static boolean sameFamily(net.minecraft.world.level.block.Block a, net.minecraft.world.level.block.Block b) {
        return LegacyBlockCore.sameFamily(a, b);
    }

    /** The legacy metadata of a state of any legacy block host (base, member or deepslate twin); 0 for other blocks. */
    static int metaOf(BlockState state) {
        return LegacyBlockCore.metaOf(state);
    }

    /** See {@link LegacyBlockCore#refreshAll}. */
    static void refreshAll() {
        LegacyBlockCore.refreshAll();
    }

    /** A render id outside the vanilla ones (above 41 or negative) with no handler behind it: the block is invisible. */
    static boolean drawnByNobody(int type) {
        return LegacyBlockCore.drawnByNobody(type);
    }

    /** See {@link LegacyBlockCore#mcc$addedNow}. */
    static void mcc$addedNow(Level level, BlockPos pos) {
        LegacyBlockCore.mcc$addedNow(level, pos);
    }

    /**
     * Whether the block's collision may reach outside its cell (a post 1.5 high). The state cache that answers {@code hasLargeCollisionShape}
     * is built without a world, where such a block reports a plain cube; the mixin asks here so entities still collide with the part that sticks out.
     */
    default boolean mayCollideBeyondCell() {
        LegacyBlockCore core = mcc$core();
        return core != null && core.mayCollideBeyondCell();
    }

    /** This host as the modern block it is. */
    default net.minecraft.world.level.block.Block block() {
        return (net.minecraft.world.level.block.Block) this;
    }

    // Block's own methods, declared so that code holding the shared type reaches them (every host is a Block)

    BlockState defaultBlockState();

    net.minecraft.world.item.Item asItem();

    net.minecraft.world.level.block.state.StateDefinition<net.minecraft.world.level.block.Block, BlockState> getStateDefinition();

    boolean mcc$super$shouldCheckWeakPower(BlockState state, net.minecraft.world.level.SignalGetter level, BlockPos pos,
            net.minecraft.core.Direction direction);

    String getDescriptionId();
}
