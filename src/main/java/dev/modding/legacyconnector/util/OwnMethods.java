package dev.modding.legacyconnector.util;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Finds the class that supplies an instance method of a type. Only the named method is resolved: {@code Class.getMethod} reads every public signature of
 * the hierarchy first and fails when one of them names a class that is not installed.
 */
public final class OwnMethods {
    private OwnMethods() {}

    /** The method as called on a {@code type}, and the class that declares it. */
    public record Found(MethodHandle handle, Class<?> declaredBy) {}

    /** The method {@code name} of {@code type} (its own or inherited), or null when there is none that can be reached. */
    public static Found find(Class<?> type, String name, MethodType desc) {
        try {
            OwnMethods.class.getModule().addReads(type.getModule());
            MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(type, MethodHandles.lookup());
            MethodHandle h = lookup.findVirtual(type, name, desc);
            return new Found(h, lookup.revealDirect(h).getDeclaringClass());
        } catch (ReflectiveOperationException | IllegalArgumentException | LinkageError e) {
            return null;
        }
    }
}
