package dev.modding.legacyconnector.core.crossversion;

import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Calls into a hosted mod's classes from fills ({@link CrossFills}), which cannot be compiled against them. Arguments are converted to the
 * method's types as a cross-version call's are; a result stays what the method returns ({@link CrossVersion#convert} turns it).
 */
public final class CrossReflect {
    /**
     * What {@link #constructor} and {@link #method} answered for members of another version's class whose own parameters differ: the member is a
     * stand-in (reflection objects cannot be subclassed), and calling it goes through the converted call.
     */
    private static final Map<Object, java.lang.invoke.MethodHandle> ADAPTED = new com.google.common.collect.MapMaker().weakKeys().makeMap();

    /** {@code Class.getConstructor}/{@code getDeclaredConstructor} of a class that may be another version's. */
    public static Constructor<?> constructor(Class<?> owner, Class<?>[] types, boolean declared) throws NoSuchMethodException {
        try {
            return declared ? owner.getDeclaredConstructor(types) : owner.getConstructor(types);
        } catch (NoSuchMethodException e) {
            var h = CrossCalls.reflected(owner, "<init>", types);
            Constructor<?>[] all = owner.getDeclaredConstructors();
            if (h == null || all.length == 0) throw e;
            ADAPTED.put(all[0], h);
            return all[0];
        }
    }

    /** {@code Class.getMethod}/{@code getDeclaredMethod} of a class that may be another version's. */
    public static Method method(Class<?> owner, String name, Class<?>[] types, boolean declared) throws NoSuchMethodException {
        try {
            return declared ? owner.getDeclaredMethod(name, types) : owner.getMethod(name, types);
        } catch (NoSuchMethodException e) {
            var h = CrossCalls.reflected(owner, name, types);
            if (h == null) throw e;
            boolean isStatic = h.type().parameterCount() == (types == null ? 0 : types.length);
            for (Class<?> c = owner; c != null; c = c.getSuperclass()) {
                for (Method m : c.getDeclaredMethods()) {
                    if (!m.getName().equals(name) || Modifier.isStatic(m.getModifiers()) != isStatic) continue;
                    ADAPTED.put(m, h);
                    return m;
                }
            }
            throw e;
        }
    }

    public static Constructor<?> getConstructor(Class<?> owner, Class<?>[] types) throws NoSuchMethodException {
        return constructor(owner, types, false);
    }

    public static Constructor<?> getDeclaredConstructor(Class<?> owner, Class<?>[] types) throws NoSuchMethodException {
        return constructor(owner, types, true);
    }

    public static Method getMethod(Class<?> owner, String name, Class<?>[] types) throws NoSuchMethodException {
        return method(owner, name, types, false);
    }

    public static Method getDeclaredMethod(Class<?> owner, String name, Class<?>[] types) throws NoSuchMethodException {
        return method(owner, name, types, true);
    }

    public static Object newInstance(Constructor<?> c, Object[] args) throws InstantiationException, IllegalAccessException, InvocationTargetException {
        var h = ADAPTED.get(c);
        return h == null ? c.newInstance(args) : run(h, args == null ? new Object[0] : args);
    }

    public static Object invoke(Method m, Object target, Object[] args) throws IllegalAccessException, InvocationTargetException {
        var h = ADAPTED.get(m);
        if (h == null) return m.invoke(target, args);
        if (args == null) args = new Object[0];
        if (Modifier.isStatic(m.getModifiers())) return run(h, args);
        Object[] all = new Object[args.length + 1];
        all[0] = java.util.Objects.requireNonNull(target);
        System.arraycopy(args, 0, all, 1, args.length);
        return run(h, all);
    }

    private static Object run(java.lang.invoke.MethodHandle h, Object[] args) throws InvocationTargetException {
        if (args.length != h.type().parameterCount()) throw new IllegalArgumentException("wrong number of arguments");
        try {
            return h.invokeWithArguments(args);
        } catch (Throwable t) {
            throw new InvocationTargetException(t);
        }
    }

    private record Key(Class<?> owner, String name, boolean isStatic, List<Class<?>> args) {}

    private static final Map<Key, Executable> FOUND = new ConcurrentHashMap<>();

    private CrossReflect() {}

    public static Class<?> type(String name) {
        try {
            return Class.forName(name, true, CrossReflect.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new NoClassDefFoundError(name);
        }
    }

    public static Object call(Object target, String name, Object... args) {
        Method m = (Method) find(target.getClass(), name, false, args);
        return send(m, target, args);
    }

    public static Object callStatic(String owner, String name, Object... args) {
        return send((Method) find(type(owner), name, true, args), null, args);
    }

    public static Object create(String owner, Object... args) {
        Constructor<?> c = (Constructor<?>) find(type(owner), "<init>", false, args);
        try {
            return c.newInstance(convert(c.getParameterTypes(), args));
        } catch (InvocationTargetException e) {
            throw sneaky(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public static Object get(Object target, String name) {
        return field(target.getClass(), name, target);
    }

    public static Object getStatic(String owner, String name) {
        return field(type(owner), name, null);
    }

    private static Object field(Class<?> owner, String name, Object target) {
        for (Class<?> c = owner; c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (NoSuchFieldException e) {
                // look further up
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new NoSuchFieldError(owner.getName() + "." + name);
    }

    private static Object send(Method m, Object target, Object[] args) {
        try {
            return m.invoke(target, convert(m.getParameterTypes(), args));
        } catch (InvocationTargetException e) {
            throw sneaky(e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object[] convert(Class<?>[] types, Object[] args) {
        Object[] out = new Object[args.length];
        for (int i = 0; i < args.length; i++) out[i] = types[i].isPrimitive() ? args[i] : CrossVersion.convert(args[i], types[i]);
        return out;
    }

    private static Executable find(Class<?> owner, String name, boolean isStatic, Object[] args) {
        List<Class<?>> types = new ArrayList<>();
        for (Object a : args) types.add(a == null ? Void.class : a.getClass());
        return FOUND.computeIfAbsent(new Key(owner, name, isStatic, types), k -> search(owner, name, isStatic, types));
    }

    private static Executable search(Class<?> owner, String name, boolean isStatic, List<Class<?>> args) {
        List<Executable> all = new ArrayList<>();
        if (name.equals("<init>")) all.addAll(List.of(owner.getDeclaredConstructors()));
        else {
            List<Class<?>> todo = new ArrayList<>(List.of(owner));
            for (int i = 0; i < todo.size(); i++) {
                Class<?> c = todo.get(i);
                for (Method m : c.getDeclaredMethods()) if (m.getName().equals(name) && Modifier.isStatic(m.getModifiers()) == isStatic && !m.isSynthetic()) all.add(m);
                if (c.getSuperclass() != null) todo.add(c.getSuperclass());
                todo.addAll(List.of(c.getInterfaces()));
            }
        }
        for (Executable e : all) {
            Class<?>[] p = e.getParameterTypes();
            boolean ok = p.length == args.size();
            for (int i = 0; ok && i < p.length; i++) {
                Class<?> a = args.get(i);
                ok = a == Void.class ? !p[i].isPrimitive()
                        : p[i].isPrimitive() ? java.lang.invoke.MethodType.methodType(p[i]).wrap().returnType() == a
                        : CrossVersion.convertible(a, p[i]);
            }
            if (ok) {
                e.setAccessible(true);
                return e;
            }
        }
        throw new NoSuchMethodError("Legacy Connector: " + owner.getName() + "." + name + " with " + args);
    }

    @SuppressWarnings("unchecked")
    private static <T extends Throwable> RuntimeException sneaky(Throwable t) throws T {
        throw (T) t;
    }
}
