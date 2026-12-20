package dev.modding.legacyconnector.core.worldgen;

import net.minecraft.core.BlockPos;

/**
 * Whether the thread runs {@code /place structure} (set by {@code PlaceCommandLegacyStructureMixin}). Legacy structures never start by
 * themselves in a modern chunk's structure step (their generators decide that during decoration); the command asks for one at a place,
 * so there they lay one out: a legacy {@code MapGenStructure} without its own start check, a structure class ({@link LegacyStructureClasses})
 * built where the command stands.
 */
public final class LegacyPlace {
    private static final ThreadLocal<BlockPos> AT = new ThreadLocal<>();

    private LegacyPlace() {}

    /** Where {@code /place structure} places on this thread, or null when the thread does not run it. */
    public static BlockPos at() {
        return AT.get();
    }

    /** Whether this thread runs {@code /place structure}: legacy start checks are skipped. */
    public static boolean forced() {
        return AT.get() != null;
    }

    public static BlockPos enter(BlockPos pos) {
        BlockPos previous = AT.get();
        AT.set(pos == null ? BlockPos.ZERO : pos.immutable());
        return previous;
    }

    public static void leave(BlockPos previous) {
        if (previous == null) AT.remove();
        else AT.set(previous);
    }
}
