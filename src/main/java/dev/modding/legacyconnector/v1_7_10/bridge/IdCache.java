package dev.modding.legacyconnector.v1_7_10.bridge;

/**
 * Generation of the modern-only legacy ids that {@link ItemBridge#idOf} and {@link BlockBridge#idOf} remember on the item or block
 * ({@code mcc$modernIdCache}). Those ids come from the modern registries and from which legacy object answers a name, so the generation
 * moves on whenever either can change: a legacy id or name is registered, a mod block takes over a vanilla block's identity, or NeoForge
 * remaps registry ids (a client joining a server). Ids registered for legacy content are kept on the object separately and never move.
 */
public final class IdCache {
    private static volatile int generation = 1;

    private IdCache() {}

    public static void invalidate() {
        generation++;
    }

    static int generation() {
        return generation;
    }

    /** The cached id if it was computed in generation {@code gen}, else {@link Integer#MIN_VALUE}. */
    static int read(long packed, int gen) {
        return packed != 0 && (int) (packed >>> 32) == gen ? (int) packed : Integer.MIN_VALUE;
    }

    static long pack(int gen, int id) {
        return ((long) gen << 32) | (id & 0xFFFFFFFFL);
    }
}
