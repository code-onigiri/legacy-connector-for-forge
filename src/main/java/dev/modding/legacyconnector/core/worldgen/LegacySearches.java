package dev.modding.legacyconnector.core.worldgen;

import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import dev.modding.legacyconnector.core.ReadyChunks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Bounds what a mod generator's own structure search ({@code getNearestStructurePos}, {@code findClosestStructure}) may cost the server thread, where
 * {@code /locate} and eyes of ender run it. Its code cannot be stopped from outside, so it runs out of chunks instead: after {@link #MAX_CHUNKS} loaded
 * ones, or {@link #SLOW_MILLIS}, the chunks it still asks for read as not loaded, and it ends as over unknown land. The answer of a search that went
 * over either bound is kept for the next questions from about the same place. One log line for each generator and structure name.
 */
public final class LegacySearches {
    static final int MAX_CHUNKS = 64;
    static final long SLOW_MILLIS = 5_000;
    /** A remembered answer serves a question from no further than this away: the walk to the place where the next eye is thrown. */
    static final int NEAR = 256;

    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Structures");
    private static final ThreadLocal<Budget> RUNNING = new ThreadLocal<>();
    private static final Map<Object, Map<String, Answer>> SLOW = new WeakHashMap<>();
    private static final Set<String> REPORTED = ConcurrentHashMap.newKeySet();

    private LegacySearches() {}

    private static final class Budget {
        final long start = System.nanoTime();
        int loaded;
        boolean refused;

        long millis() {
            return (System.nanoTime() - start) / 1_000_000L;
        }
    }

    private record Answer(int x, int z, Object found) {}

    /** Runs a generator's search; {@code repeatable} is false for one that must not answer the same structure twice (maps to unexplored ones). */
    @SuppressWarnings("unchecked")
    public static <T> T run(Object generator, String name, int x, int z, boolean repeatable, Supplier<T> search) {
        if (RUNNING.get() != null) return search.get(); // a search inside a search shares its budget
        if (repeatable) {
            synchronized (SLOW) {
                Answer known = SLOW.getOrDefault(generator, Map.of()).get(name);
                if (known != null && Math.abs((long) known.x - x) <= NEAR && Math.abs((long) known.z - z) <= NEAR) return (T) known.found;
            }
        }
        Budget budget = new Budget();
        RUNNING.set(budget);
        T found;
        try {
            found = search.get();
        } finally {
            RUNNING.remove();
        }
        long millis = budget.millis();
        if (budget.refused || millis > SLOW_MILLIS) {
            if (repeatable) {
                synchronized (SLOW) {
                    SLOW.computeIfAbsent(generator, g -> new ConcurrentHashMap<>()).put(name, new Answer(x, z, found));
                }
            }
            if (REPORTED.add(generator.getClass().getName() + ":" + name)) {
                LOG.warn("The search of {} for the structure {} took {} ms and loaded {} chunks{}; its answer ({}) is kept for searches from nearby", generator.getClass().getName(),
                        name, millis, budget.loaded, budget.refused ? ", and got no more" : "", found == null ? "none" : "found");
            }
        }
        return found;
    }

    /** Whether legacy code may load a chunk now: always outside such a search, and inside it while the search is within its bounds. */
    public static boolean mayLoad(ServerLevel level, int chunkX, int chunkZ) {
        return RUNNING.get() == null || ReadyChunks.ready(level, chunkX, chunkZ) || take();
    }

    static boolean take() {
        Budget budget = RUNNING.get();
        if (budget == null) return true;
        if (budget.loaded >= MAX_CHUNKS || budget.millis() > SLOW_MILLIS) {
            budget.refused = true;
            return false;
        }
        budget.loaded++;
        return true;
    }
}
