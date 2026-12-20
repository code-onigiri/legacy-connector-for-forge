package dev.modding.legacyconnector.v1_7_10.bridge;

import java.util.function.IntFunction;

/**
 * {@code chunk.getBlockStorageArray()[y >> 4]} of legacy code (1.7.10 and 1.12.2 alike; the loader rewrites the array read, see
 * {@code ChunkSectionIndexRewriter}). The legacy array holds the 16 sections of heights 0..255. A position below 0 or above 255 of the modern world has no
 * slot in it: the read answers a section view of the chunk at that height when the array is the one the calling thread got last from a chunk (the shim's
 * {@code getBlockStorageArray} remembers it), so the code edits the real blocks there, and null (an empty section) otherwise. It never throws.
 */
public final class ChunkSections {
    private ChunkSections() {}

    private static final class Last {
        Object[] array;
        IntFunction<Object> views;
    }

    private static final ThreadLocal<Last> LAST = ThreadLocal.withInitial(Last::new);

    /** Called by the shim's {@code Chunk.getBlockStorageArray}: the array it just handed out and how to make a section view of its chunk at any index. */
    public static void remember(Object[] array, IntFunction<Object> views) {
        Last l = LAST.get();
        l.array = array;
        l.views = views;
    }

    public static Object section(Object[] sections, int index) {
        if (index >= 0 && index < sections.length) return sections[index];
        Last l = LAST.get();
        return l.array == sections && l.views != null ? l.views.apply(index) : null;
    }
}
