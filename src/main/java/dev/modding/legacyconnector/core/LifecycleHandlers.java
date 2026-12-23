package dev.modding.legacyconnector.core;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** The methods of a legacy mod that get its lifecycle events, chosen as FML's {@code FMLModContainer.gatherAnnotations} chose them. */
public final class LifecycleHandlers {
    private LifecycleHandlers() {}

    /**
     * The mod class's own one-parameter methods that {@code annotated} accepts. FML (1.6.4 to 1.12.2) read {@code getDeclaredMethods()} of the
     * class only: a superclass handler runs when the mod's own handler calls it, and calling it from here as well ran it twice.
     *
     * <p>For a Scala {@code object Foo} the layer's mod class is the singleton's {@code Foo$}, but FML asked {@code Foo}, whose static
     * forwarders scalac writes, annotations included, for inherited methods too. A handler {@code Foo$} only inherits is taken from there.
     */
    public static List<Method> of(Class<?> modClass, Predicate<Method> annotated) {
        List<Method> out = new ArrayList<>();
        for (Method m : modClass.getDeclaredMethods()) if (m.getParameterCount() == 1 && annotated.test(m)) out.add(m);
        Class<?> forwarders = forwarderClass(modClass);
        if (forwarders == null) return out;
        for (Method m : forwarders.getDeclaredMethods()) {
            if (m.getParameterCount() != 1 || !Modifier.isStatic(m.getModifiers()) || !annotated.test(m)) continue;
            if (out.stream().noneMatch(o -> o.getName().equals(m.getName()) && o.getParameterTypes()[0] == m.getParameterTypes()[0])) out.add(m);
        }
        return out;
    }

    private static Class<?> forwarderClass(Class<?> modClass) {
        String name = modClass.getName();
        if (!name.endsWith("$")) return null;
        try {
            modClass.getField("MODULE$");
            return Class.forName(name.substring(0, name.length() - 1), false, modClass.getClassLoader());
        } catch (ClassNotFoundException | NoSuchFieldException e) {
            return null;
        }
    }
}
