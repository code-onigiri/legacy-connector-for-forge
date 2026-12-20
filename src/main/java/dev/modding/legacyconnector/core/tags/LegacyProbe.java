package dev.modding.legacyconnector.core.tags;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A legacy entity class asked a question that needs an instance ({@code getCreatureAttribute()}, {@code isNonBoss()}) while the data
 * pack is generated, when no world exists to construct one in. The class is allocated without running a constructor (as the
 * 1.12.2 generator providers are): such methods return a constant, and one that needs state throws and is left unanswered.
 */
public final class LegacyProbe {
    private static final Object NONE = new Object();
    private static final Map<Class<?>, Object> BLANKS = new ConcurrentHashMap<>();
    private static volatile sun.misc.Unsafe unsafe;

    private LegacyProbe() {}

    /** A blank instance of {@code cls}, or null when it cannot be allocated. */
    public static Object blank(Class<?> cls) {
        Object o = BLANKS.computeIfAbsent(cls, c -> {
            try {
                if (unsafe == null) {
                    Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
                    f.setAccessible(true);
                    unsafe = (sun.misc.Unsafe) f.get(null);
                }
                return unsafe.allocateInstance(c);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                return NONE;
            }
        });
        return o == NONE ? null : o;
    }

    /** Whether {@code cls} (or a class between it and {@code base}) declares the method, so that asking it is worth an instance. */
    public static boolean declaresBelow(Class<?> cls, Class<?> base, String method) {
        for (Class<?> c = cls; c != null && c != base && c != Object.class; c = c.getSuperclass()) {
            for (var m : c.getDeclaredMethods()) {
                if (m.getName().equals(method) && m.getParameterCount() == 0) return true;
            }
        }
        return false;
    }
}
