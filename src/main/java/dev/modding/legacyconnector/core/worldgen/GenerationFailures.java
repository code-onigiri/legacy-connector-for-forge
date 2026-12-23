package dev.modding.legacyconnector.core.worldgen;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import dev.modding.legacyconnector.core.SafeLog;
import dev.modding.legacyconnector.core.degraded.Ledgers;
import org.slf4j.Logger;

/**
 * The log lines of legacy code that fails while chunks generate. Pre-generating a world runs these paths thousands of times, so a failure is
 * logged with its mod, place and stack the first time, and after that only when its count reaches a power of two. The count is per
 * (site, legacy class, mod, exception type): one mod that always fails must not use up the lines of another.
 */
public final class GenerationFailures {
    /** Distinct failures told apart; a mod that throws under ever new names shares one counter after that. */
    private static final int MAX_KEYS = 2000;
    private static final Map<String, AtomicLong> COUNTS = new ConcurrentHashMap<>();

    private GenerationFailures() {}

    /**
     * Reports a failure the caller absorbs.
     *
     * @param site what failed, for the log ("world generator", "chunk load events")
     * @param legacy the legacy object that ran, or null when several mods' code did (the mod is then read from the stack)
     * @param where the dimension and chunk
     */
    public static void report(Logger log, String site, Object legacy, String where, Throwable error) {
        Ledgers.swallowed(site, legacy, error);
        String mod = Ledgers.ownerOf(legacy, error);
        String what = legacy == null ? site : site + " " + legacy.getClass().getName();
        long n = count(what + " | " + mod + " | " + error.getClass().getName());
        if (n == 1) {
            SafeLog.error(log, "Legacy mod {}: {} failed in {}; the chunk goes on without it (stack logged once, counted after)", mod, what, where, error);
        } else if (isLogged(n)) {
            SafeLog.warn(log, "Legacy mod {}: {} has failed {} times (last in {}: {})", mod, what, n, where, error.toString());
        }
    }

    static long count(String key) {
        AtomicLong n = COUNTS.get(key);
        if (n == null) n = COUNTS.computeIfAbsent(COUNTS.size() < MAX_KEYS ? key : "(more)", k -> new AtomicLong());
        return n.incrementAndGet();
    }

    static boolean isLogged(long n) {
        return Long.bitCount(n) == 1;
    }
}
