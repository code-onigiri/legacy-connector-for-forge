package dev.modding.legacyconnector.api;

import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.api.internal.Convert;

/**
 * Block, block state and tile entity conversion. Legacy objects are opaque {@code Object}s (see {@link LegacyAccess}).
 *
 * <p>Legacy blocks keep their state as a metadata number 0-15; Legacy Connector represents it as one modern block with a
 * {@code meta} property (1.7.10: {@code LegacyBlockAdapter.META}; 1.12.2: mapped through the block's own
 * {@code getStateFromMeta}/{@code getMetaFromState}). On 1.7.10, metadata values that have a subtype item of their own live in
 * flattened subtype blocks ({@code mod:name_N}, the block of the item {@code mod:name_N}); use {@link #legacyMeta} and
 * {@link #fromLegacy} rather than reading the property, which those blocks name {@code meta} but hold fewer values of.
 */
public final class LegacyBlocks {
    private LegacyBlocks() {}

    /** The version of the legacy mod a block state belongs to (empty for vanilla and modern blocks). */
    public static Optional<LegacyVersion> versionOf(BlockState state) {
        return Convert.versionOf(state);
    }

    /**
     * The legacy {@code Block} of a modern state: the mod's own block for a legacy mod block, a stand-in for vanilla and modern
     * blocks (the ones the legacy version had are the real vanilla wrappers, so {@code Blocks.stone}-style comparisons work).
     */
    public static Optional<Object> legacyBlock(BlockState state, LegacyVersion version) {
        return Convert.blockToLegacy(state, version);
    }

    /** The legacy metadata value of a state (0-15). */
    public static OptionalInt legacyMeta(BlockState state, LegacyVersion version) {
        return Convert.metaToLegacy(state, version);
    }

    /** 1.12.2 only: the legacy {@code IBlockState} of a modern state. */
    public static Optional<Object> legacyState(BlockState state) {
        return Convert.stateToLegacy(state);
    }

    /** The modern state of a legacy block and metadata (1.7.10 blocks; for 1.12.2 pass a legacy {@code IBlockState} to {@link #fromLegacyState}). */
    public static Optional<BlockState> fromLegacy(Object legacyBlock, int meta) {
        return Convert.blockFromLegacy(legacyBlock, meta);
    }

    /** The modern state of a 1.12.2 {@code IBlockState}. */
    public static Optional<BlockState> fromLegacyState(Object legacyState) {
        return Convert.stateFromLegacy(legacyState);
    }

    /**
     * The legacy tile entity a block entity hosts: the mod's own {@code TileEntity} instance. Empty for block entities that are not
     * hosts of a legacy tile entity (vanilla or modern ones).
     */
    public static Optional<Object> legacyTile(BlockEntity blockEntity) {
        return Convert.tileOf(blockEntity);
    }

    /** As {@link #legacyTile(BlockEntity)} for the block entity at a position. */
    public static Optional<Object> legacyTile(Level level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        return be == null ? Optional.empty() : legacyTile(be);
    }

    /** The version of the legacy tile entity a block entity hosts. */
    public static Optional<LegacyVersion> tileVersion(BlockEntity blockEntity) {
        return Convert.tileVersion(blockEntity);
    }

    /**
     * Legacy code of {@code version}'s platform reads the world's {@code from} state as {@code to} (added in API 0.5): its block and metadata
     * (1.2.5 to 1.7.10) or its {@code IBlockState} (1.12.2) are those of {@code to}. Writes are not changed, and modern code sees the
     * real state. Use it when two blocks are one thing for legacy code, for example the same mod's block in two legacy versions: the other
     * version's block then counts as the mod's own in its multiblock and placement checks. The first pairing of a state wins; a state is
     * never mapped twice (no chains). Beta 1.7.3 and Forge 1.20.1 read the modern state directly: the call does nothing for them. Call it
     * before the world loads (from {@link LegacyPhase#REGISTERED} on); it is read on every legacy block read, on any thread.
     */
    public static void readAs(net.minecraft.world.level.block.state.BlockState from, net.minecraft.world.level.block.state.BlockState to,
            LegacyVersion version) {
        dev.modding.legacyconnector.api.internal.BlockReadAs.put(from, to, version);
    }

    /** What 1.7.10 code places instead of a block ({@link #onLegacyPlace}). */
    @FunctionalInterface
    public interface Placement {
        /** The state to place at {@code pos} instead of {@code state}; {@code null} places nothing (the handler did what the block stood for). */
        BlockState place(net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockState state);
    }

    /**
     * Replaces what legacy code places when it sets {@code block} (the modern block of a legacy block, see {@link #fromLegacy(Object, int)})
     * through the legacy {@code World.setBlock}: a mechanic another mod or version now carries (one mod's gas becoming another's aura value).
     * Only that call is affected; modern code and the world's own placement are not. 1.7.10 family (1.2.5 to 1.7.10); returns false (and
     * registers nothing) for other versions. A placement that throws places the block as it was. API 0.5.
     */
    public static boolean onLegacyPlace(net.minecraft.world.level.block.Block block, LegacyVersion version, Placement placement) {
        if (block == null || placement == null) return false;
        switch (version) {
            case V1_7_10, V1_7_2, V1_6_4, V1_5_2, V1_4_7, V1_2_5 -> {
                dev.modding.legacyconnector.api.internal.LegacyPlacements.register(block, placement);
                return true;
            }
            default -> {
                return false;
            }
        }
    }
}
