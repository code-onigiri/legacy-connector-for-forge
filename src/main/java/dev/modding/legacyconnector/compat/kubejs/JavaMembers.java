package dev.modding.legacyconnector.compat.kubejs;

import dev.latvian.mods.rhino.Function;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Calls on Java objects from translated scripts: {@code mods.*} add-on classes ({@code @ZenMethod}, {@code @ZenGetter} and
 * {@code @ZenExpansion} members), objects they return, strings and {@code Math}. Arguments become the parameter types: numbers to
 * int/float/double by the parameter, script items, ore entries and liquids to the legacy API's {@code IItemStack}/{@code IOreDictEntry}/
 * {@code ILiquidStack} ({@link ShimArgs}), arrays element by element, script functions to the functional interface asked for.
 */
final class JavaMembers {
    static final Object FAIL = new Object();

    private JavaMembers() {}

    static Object get(Z z, Object target, Class<?> type, String name) {
        boolean statics = target == null;
        for (Method m : methods(type)) {
            if (m.getParameterCount() != 0 || statics && !Modifier.isStatic(m.getModifiers())) continue;
            String getter = ZenAddons.annotationValue(m, ".ZenGetter");
            if (getter != null && (getter.isEmpty() ? m.getName() : getter).equals(name)) return invoke(z, m, target, new Object[0]);
        }
        String cap = name.isEmpty() ? name : Character.toUpperCase(name.charAt(0)) + name.substring(1);
        for (String candidate : new String[] {"get" + cap, "is" + cap, name}) {
            for (Method m : methods(type)) {
                if (!m.getName().equals(candidate) || m.getParameterCount() != 0) continue;
                if (statics && !Modifier.isStatic(m.getModifiers())) continue;
                if (m.getDeclaringClass() == Object.class) continue;
                return invoke(z, m, target, new Object[0]);
            }
        }
        try {
            Field f = type.getField(name);
            if (!statics || Modifier.isStatic(f.getModifiers())) return fromJava(z, f.get(target));
        } catch (NoSuchFieldException | IllegalAccessException | RuntimeException | LinkageError ignored) {
            // not a field
        }
        return Z.NONE;
    }

    static boolean set(Z z, Object target, Class<?> type, String name, Object value) {
        String cap = name.isEmpty() ? name : Character.toUpperCase(name.charAt(0)) + name.substring(1);
        for (Method m : methods(type)) {
            if (m.getParameterCount() != 1 || target == null && !Modifier.isStatic(m.getModifiers())) continue;
            String setter = ZenAddons.annotationValue(m, ".ZenSetter");
            boolean match = setter != null ? (setter.isEmpty() ? m.getName() : setter).equals(name) : m.getName().equals("set" + cap);
            if (!match) continue;
            Object v = convert(z, value, m.getParameterTypes()[0]);
            if (v == FAIL) continue;
            invoke(z, m, target, new Object[] {v});
            return true;
        }
        try {
            Field f = type.getField(name);
            Object v = convert(z, value, f.getType());
            if (v != FAIL) {
                f.set(target, v);
                return true;
            }
        } catch (NoSuchFieldException | IllegalAccessException | RuntimeException | LinkageError ignored) {
            // not a field
        }
        return false;
    }

    /** {@code target.name(args)}, or a static call when {@code target} is null. {@link Z#NONE} when no method takes the arguments. */
    static Object call(Z z, Object target, Class<?> type, String name, List<Object> args) {
        List<Method> candidates = new ArrayList<>();
        for (Method m : methods(type)) {
            if (target == null && !Modifier.isStatic(m.getModifiers())) continue;
            String alias = ZenAddons.annotationValue(m, ".ZenMethod");
            boolean named = m.getName().equals(name) || alias != null && alias.equals(name);
            if (named && m.getDeclaringClass() != Object.class) candidates.add(m);
        }
        // @ZenMethod first: those are the script API, other public methods of the class come after
        candidates.sort(Comparator.comparingInt(m -> ZenAddons.annotated(m, ".ZenMethod") ? 0 : 1));
        Object[] best = null;
        Method bestMethod = null;
        int bestScore = -1;
        for (Method m : candidates) {
            Object[] converted = convertAll(z, m, args);
            if (converted == null) continue;
            int score = score(m, args);
            if (score > bestScore) {
                best = converted;
                bestMethod = m;
                bestScore = score;
            }
        }
        if (bestMethod == null) return Z.NONE;
        return invoke(z, bestMethod, target, best);
    }

    /** An {@code @ZenExpansion} member: a static method whose first parameter is the expanded value. */
    static Object callExpansion(Z z, Class<?> type, ZenObject target, String name, List<Object> args, boolean getter) {
        for (Method m : methods(type)) {
            if (!Modifier.isStatic(m.getModifiers()) || m.getParameterCount() != args.size() + 1) continue;
            String alias = ZenAddons.annotationValue(m, getter ? ".ZenGetter" : ".ZenMethod");
            if (alias == null || !(alias.isEmpty() ? m.getName() : alias).equals(name)) continue;
            List<Object> all = new ArrayList<>();
            all.add(target);
            all.addAll(args);
            Object[] converted = convertAll(z, m, all);
            if (converted != null) return invoke(z, m, null, converted);
        }
        return Z.NONE;
    }

    private static int score(Method m, List<Object> args) {
        int score = 0;
        Class<?>[] p = m.getParameterTypes();
        for (int i = 0; i < Math.min(p.length, args.size()); i++) {
            Object a = args.get(i);
            if (a != null && p[i].isInstance(a)) score += 3;
            else if (a instanceof Number && (p[i].isPrimitive() || Number.class.isAssignableFrom(p[i]))) {
                boolean integral = Z.isIntegral(a);
                boolean intParam = p[i] == int.class || p[i] == Integer.class || p[i] == long.class || p[i] == Long.class
                        || p[i] == short.class || p[i] == byte.class;
                score += integral == intParam ? 2 : 1;
            } else {
                score += 1;
            }
        }
        if (!m.isVarArgs()) score += 1;
        return score;
    }

    private static Object[] convertAll(Z z, Method m, List<Object> args) {
        Class<?>[] p = m.getParameterTypes();
        if (m.isVarArgs()) {
            if (args.size() < p.length - 1) return null;
            Object[] out = new Object[p.length];
            for (int i = 0; i < p.length - 1; i++) {
                out[i] = convert(z, args.get(i), p[i]);
                if (out[i] == FAIL) return null;
            }
            Class<?> component = p[p.length - 1].getComponentType();
            List<Object> rest = args.subList(p.length - 1, args.size());
            if (rest.size() == 1 && (rest.get(0) instanceof List<?> || rest.get(0) != null && rest.get(0).getClass().isArray())) {
                Object arr = convert(z, rest.get(0), p[p.length - 1]);
                if (arr != FAIL) {
                    out[p.length - 1] = arr;
                    return out;
                }
            }
            Object arr = Array.newInstance(component, rest.size());
            for (int i = 0; i < rest.size(); i++) {
                Object v = convert(z, rest.get(i), component);
                if (v == FAIL) return null;
                Array.set(arr, i, v);
            }
            out[p.length - 1] = arr;
            return out;
        }
        if (args.size() != p.length) return null;
        Object[] out = new Object[p.length];
        for (int i = 0; i < p.length; i++) {
            out[i] = convert(z, args.get(i), p[i]);
            if (out[i] == FAIL) return null;
        }
        return out;
    }

    /** A script value as a Java parameter of type {@code to}, or {@link #FAIL}. */
    static Object convert(Z z, Object value, Class<?> to) {
        Object v = Z.norm(value);
        if (to.isPrimitive() || Number.class.isAssignableFrom(to) || to == Boolean.class || to == Character.class) {
            if (v == null) return to.isPrimitive() ? defaultOf(to) : null;
            if (v instanceof ZData d) v = d.value;
            if (to == boolean.class || to == Boolean.class) return v instanceof Boolean ? v : FAIL;
            if (to == char.class || to == Character.class) return v instanceof String s && s.length() == 1 ? s.charAt(0) : FAIL;
            if (!(v instanceof Number) && !(v instanceof Boolean)) return FAIL;
            if (to == int.class || to == Integer.class) return Z.toInt(v);
            if (to == long.class || to == Long.class) return Z.toLong(v);
            if (to == float.class || to == Float.class) return (float) Z.toDouble(v);
            if (to == double.class || to == Double.class) return Z.toDouble(v);
            if (to == short.class || to == Short.class) return (short) Z.toInt(v);
            if (to == byte.class || to == Byte.class) return (byte) Z.toInt(v);
            if (to == Number.class) return v;
            return FAIL;
        }
        if (v == null) return null;
        if (to == String.class) {
            if (v instanceof String) return v;
            if (v instanceof Number || v instanceof Boolean) return Z.str(v);
            if (v instanceof ZData d && d.value instanceof String s) return s;
            return FAIL;
        }
        if (to.isInstance(v)) return v;
        if (to.isArray()) {
            List<Object> items = Z.args(v instanceof ZOr or ? or.options() : v);
            Object arr = Array.newInstance(to.getComponentType(), items.size());
            for (int i = 0; i < items.size(); i++) {
                Object x = convert(z, items.get(i), to.getComponentType());
                if (x == FAIL) return FAIL;
                Array.set(arr, i, x);
            }
            return arr;
        }
        if ((to == List.class || to == Collection.class || to == Iterable.class) && v instanceof List<?> l) {
            List<Object> out = new ArrayList<>();
            for (Object o : l) {
                Object x = toLegacy(z, o);
                out.add(x);
            }
            return out;
        }
        if (to == Map.class && v instanceof Map<?, ?>) return v;
        if (to.isInterface() && v instanceof Function f) return proxy(z, f, to);
        if (to.getName().startsWith("legacyconnector.")) return ShimArgs.toShim(z, v, to);
        if (to == Object.class) return v;
        return FAIL;
    }

    /** A list element for a raw {@code List} parameter: script values become the legacy API's values. */
    private static Object toLegacy(Z z, Object o) {
        o = Z.norm(o);
        if (o instanceof ZItem || o instanceof ZOre || o instanceof ZLiquid) {
            Object shim = ShimArgs.toShim(z, o, null);
            return shim == FAIL ? o : shim;
        }
        return o;
    }

    private static Object defaultOf(Class<?> p) {
        if (p == boolean.class) return false;
        if (p == char.class) return (char) 0;
        if (p == long.class) return 0L;
        if (p == float.class) return 0f;
        if (p == double.class) return 0d;
        if (p == short.class) return (short) 0;
        if (p == byte.class) return (byte) 0;
        return 0;
    }

    /** A script function as a Java functional interface (recipe functions, callbacks of add-on handlers). */
    private static Object proxy(Z z, Function f, Class<?> type) {
        return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (self, method, a) -> {
            if (method.getDeclaringClass() == Object.class) {
                return switch (method.getName()) {
                    case "equals" -> self == a[0];
                    case "hashCode" -> System.identityHashCode(self);
                    default -> "script function as " + type.getSimpleName();
                };
            }
            if (method.isDefault()) return java.lang.reflect.InvocationHandler.invokeDefault(self, method, a);
            List<Object> args = new ArrayList<>();
            if (a != null) for (Object o : a) args.add(fromJava(z, o));
            Object r = z.callFunction(f, args);
            Object out = convert(z, r, method.getReturnType() == void.class ? Object.class : method.getReturnType());
            return method.getReturnType() == void.class ? null : out == FAIL ? null : out;
        });
    }

    private static Object invoke(Z z, Method m, Object target, Object[] args) {
        try {
            try {
                m.setAccessible(true);
            } catch (RuntimeException ignored) {
                // public API: callable without it
            }
            return fromJava(z, m.invoke(target, args));
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            z.error(m.getDeclaringClass().getSimpleName() + "." + m.getName() + " failed: " + cause);
            return null;
        } catch (IllegalAccessException | RuntimeException | LinkageError e) {
            z.error(m.getDeclaringClass().getSimpleName() + "." + m.getName() + " could not be called: " + e);
            return null;
        }
    }

    /** A Java result as a script value: the legacy API's items, ores and liquids become script values, arrays lists. */
    static Object fromJava(Z z, Object r) {
        if (r == null) return null;
        if (r.getClass().isArray() && !r.getClass().getComponentType().isPrimitive()) {
            List<Object> out = new ArrayList<>();
            for (Object o : (Object[]) r) out.add(fromJava(z, o));
            return out;
        }
        if (r.getClass().getName().startsWith("legacyconnector.") || r instanceof List<?> && !((List<?>) r).isEmpty()
                && ((List<?>) r).get(0) != null && ((List<?>) r).get(0).getClass().getName().startsWith("legacyconnector.")) {
            if (r instanceof List<?> l) {
                List<Object> out = new ArrayList<>();
                for (Object o : l) out.add(fromJava(z, o));
                return out;
            }
            return ShimArgs.fromShim(z, r);
        }
        return r;
    }

    private static List<Method> methods(Class<?> type) {
        try {
            return Arrays.asList(type.getMethods());
        } catch (RuntimeException | LinkageError e) {
            return List.of();
        }
    }
}
