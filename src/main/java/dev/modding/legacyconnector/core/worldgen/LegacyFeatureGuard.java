package dev.modding.legacyconnector.core.worldgen;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import dev.modding.legacyconnector.core.problems.LegacyProblems;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The feature guard of {@code LegacyFeatureGuardMixin}: which features belong to a hosted legacy mod of the in-place Forge pipeline (1.16.5 to 1.20.1;
 * the feature class's module is that mod's), and the throttled report of one that threw while a chunk generated (logged with its stack the first
 * time, then counted; recorded once per feature class for the mod's report).
 */
public final class LegacyFeatureGuard {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/FeatureGuard");
    private static final Map<Class<?>, Boolean> LEGACY = new ConcurrentHashMap<>();
    private static final Map<Class<?>, AtomicLong> FAILURES = new ConcurrentHashMap<>();

    private LegacyFeatureGuard() {}

    /** How deep the calling thread is in legacy features ({@link #enter} / {@link #exit}); see {@link LegacyLevelRandom}. */
    private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    /** A hosted legacy mod's feature starts placing on this thread. */
    public static void enter() {
        DEPTH.get()[0]++;
    }

    /** That feature is done (placed, or threw). */
    public static void exit() {
        int[] d = DEPTH.get();
        if (d[0] > 0) d[0]--;
    }

    /** Whether a hosted legacy mod's feature is placing on this thread. */
    public static boolean inLegacyFeature() {
        return DEPTH.get()[0] > 0;
    }

    public static boolean isLegacy(Object feature) {
        return feature != null && LEGACY.computeIfAbsent(feature.getClass(), LegacyFeatureGuard::ofLegacyMod);
    }

    private static boolean ofLegacyMod(Class<?> type) {
        return false;
    }

    /** The hosted legacy mod whose code threw {@code error}, or null. */
    public static String legacyModIn(Throwable error) {
        return null;
    }

    static String legacyModIn(Throwable error, java.util.function.Predicate<String> hosted) {
        java.util.Set<Throwable> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (Throwable t = error; t != null && seen.add(t); t = t.getCause()) {
            for (StackTraceElement frame : t.getStackTrace()) {
                String module = frame.getModuleName();
                if (module != null && hosted.test(module)) return module;
            }
        }
        return null;
    }

    /** A feature that is no legacy mod's threw from {@code mod}'s code: logged once per mod and feature class, then counted, as {@link #failed}. */
    public static void failedIn(String mod, Object feature, BlockPos origin, Throwable error) {
        Class<?> type = feature.getClass();
        long n = FAILURES_IN.computeIfAbsent(mod + " " + type.getName(), k -> new AtomicLong()).incrementAndGet();
        if (n == 1) {
            LOG.error("Legacy mod {}'s code threw inside feature {} while a chunk generated at {}; the feature places nothing there (logged once, counted after)",
                    mod, type.getName(), origin, error);
            LegacyProblems.record(LegacyProblems.Kind.RUNTIME_ERROR, mod, "inside feature " + type.getName(), String.valueOf(error));
        } else if (Long.bitCount(n) == 1) {
            LOG.warn("Legacy mod {}'s code has thrown {} times inside feature {} while chunks generated ({})", mod, n, type.getName(), error);
        }
    }

    private static final Map<String, AtomicLong> FAILURES_IN = new ConcurrentHashMap<>();

    public static void failed(Object feature, BlockPos origin, Throwable error) {
        Class<?> type = feature.getClass();
        long n = FAILURES.computeIfAbsent(type, t -> new AtomicLong()).incrementAndGet();
        String mod = type.getModule().getName();
        if (n == 1) {
            LOG.error("Legacy mod {}'s feature {} threw while a chunk generated at {}; it places nothing there (logged once, counted after)",
                    mod, type.getName(), origin, error);
            LegacyProblems.record(LegacyProblems.Kind.RUNTIME_ERROR, mod, "feature " + type.getName(), String.valueOf(error));
        } else if (Long.bitCount(n) == 1) {
            LOG.warn("Legacy mod {}'s feature {} has thrown {} times while chunks generated ({})", mod, type.getName(), n, error);
        }
    }
}
