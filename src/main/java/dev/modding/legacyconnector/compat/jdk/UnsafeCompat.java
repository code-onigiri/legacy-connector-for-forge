package dev.modding.legacyconnector.compat.jdk;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import sun.misc.Unsafe;

/** {@code Unsafe} methods legacy code calls that the JDK removed. Calls are redirected here by the loader ({@code JavaCompatRedirects}). */
public final class UnsafeCompat {
    private UnsafeCompat() {}

    /** Java 11 removed {@code fieldOffset(Field)}; it was the static or the object field offset of the field. */
    @SuppressWarnings("removal")
    public static int fieldOffset(Unsafe unsafe, Field field) {
        return (int) (Modifier.isStatic(field.getModifiers()) ? unsafe.staticFieldOffset(field) : unsafe.objectFieldOffset(field));
    }
}
