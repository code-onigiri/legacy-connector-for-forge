package dev.modding.legacyconnector.core;

/**
 * Marks a thread doing the server's work off the server thread: world generation (legacy chunk providers, world generators, structure
 * pieces) runs on generation workers, where 1.7.10 and 1.12.2 ran it on the server thread. Legacy mods ask {@code getEffectiveSide()} and
 * pick server or client paths by it: on a client's generation worker it answered CLIENT, so DragonAPI sent every sound a populated block
 * played as a client packet to the server, which played it to every player in the dimension (ChromatiCraft crystals dinging hundreds of
 * times while a world was created, from chunks far out of earshot). The vanilla worker pool also runs client work (chunk meshing), so the
 * thread name cannot decide it: the generation entry points mark the thread while they run.
 */
public final class ServerWork {
    private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    private ServerWork() {}

    public static void enter() {
        DEPTH.get()[0]++;
    }

    public static void exit() {
        int[] d = DEPTH.get();
        if (d[0] > 0) d[0]--;
    }

    /** Whether this thread is doing server work (world generation) right now. */
    public static boolean active() {
        return DEPTH.get()[0] > 0;
    }
}
