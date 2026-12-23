package dev.modding.legacyconnector.core;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Which inventory an array handed to a mod is a copy of. An inventory's slot arrays were its storage in old versions; the shims answer a new array of the
 * modern slots. In a method that assigns elements of such an array the loader (SlotArrayWrites) asks for a remembered one, so that the assignment finds
 * the inventory. Arrays are compared by identity and forgotten with the last reference to them.
 */
public final class SnapshotArrays {
    private static final Map<Object[], Object> OWNERS = Collections.synchronizedMap(new WeakHashMap<>());

    private SnapshotArrays() {}

    public static <T> T[] remember(T[] array, Object owner) {
        if (array != null) OWNERS.put(array, owner);
        return array;
    }

    /** The owner given to {@link #remember}, null for any other array. */
    public static Object owner(Object[] array) {
        return OWNERS.get(array);
    }
}
