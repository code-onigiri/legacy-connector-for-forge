package dev.modding.legacyconnector.core.crossversion;

import java.lang.invoke.CallSite;
import java.lang.invoke.ConstantCallSite;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Links a call from one legacy version's mod into a class of another version's mod (the loader's {@code CrossVersionCalls} turns such calls into
 * {@code invokedynamic} with this bootstrap). The two sides name their game types after different shims (a 1.12.2 mod passes a
 * {@code legacyconnector.v1_12_2...ItemStack}, the 1.7.10 API takes a {@code legacyconnector.v1_7_10...ItemStack}), so the descriptor the caller
 * was compiled against does not exist in the target. The member is found by name, number of parameters and convertible types; each argument
 * and the result go through {@link CrossVersion#convert}. A call that finds no member throws {@link NoSuchMethodError} when it runs, as the
 * unbridged call would have, and is logged once.
 */
public final class CrossCalls {
    private static final Logger LOG = LoggerFactory.getLogger("Legacy Connector");

    public static final int STATIC = 0, VIRTUAL = 1, INTERFACE = 2, SPECIAL = 3, NEW = 4, GET_FIELD = 5, PUT_FIELD = 6, GET_STATIC = 7, PUT_STATIC = 8;
    /** {@link #invoke} only: a {@link #bridge} method, whose name is given as the owner and whose own descriptor as the member. */
    public static final int BRIDGE = 9;

    /** Bootstrap descriptor the loader emits. */
    public static final String BOOTSTRAP_DESC =
            "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/String;Ljava/lang/String;I)Ljava/lang/invoke/CallSite;";

    private static final Set<String> REPORTED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private CrossCalls() {}

    /**
     * @param type   the caller's view: for instance members the receiver comes first; a constructor returns the new object
     * @param owner  internal name of the class the caller named
     * @param member member name ({@code <init>} for constructors)
     * @param kind   one of the constants above
     */
    public static CallSite link(MethodHandles.Lookup caller, String indyName, MethodType type, String owner, String member, int kind) throws Throwable {
        // the loader names both sides' families in the upper bits, for values whose static type says nothing
        String from = family(kind >> 8 & 15), to = family(kind >> 12 & 15);
        kind &= 255;
        Class<?> ownerClass;
        try {
            ownerClass = Class.forName(owner.replace('/', '.'), false, caller.lookupClass().getClassLoader());
        } catch (ClassNotFoundException e) {
            return failing(type, new NoClassDefFoundError(owner), caller, owner, member);
        }
        try {
            MethodHandle target = CrossFills.find(caller, owner, member, type, kind);
            if (target == null) target = switch (kind) {
                case GET_FIELD, PUT_FIELD, GET_STATIC, PUT_STATIC -> field(caller, ownerClass, member, type, kind);
                case NEW -> constructor(caller, ownerClass, type);
                default -> method(caller, ownerClass, member, type, kind);
            };
            if (target != null) return new ConstantCallSite(opaque(target.asType(type), type, kind, from, to));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return failing(type, new NoSuchMethodError(owner + "." + member + type + ": " + e), caller, owner, member);
        }
        return failing(type, new NoSuchMethodError("Legacy Connector: no member of " + owner + " named " + member + " fits the call " + type
                + " from " + caller.lookupClass().getName()), caller, owner, member);
    }

    private static final String[] FAMILIES = {null, "1.7.10", "1.12.2", "b1.7.3"};

    private static String family(int i) {
        return i < FAMILIES.length ? FAMILIES[i] : null;
    }

    private static final MethodHandle ADAPT;
    static {
        try {
            ADAPT = MethodHandles.lookup().findStatic(CrossVersion.class, "adapt", MethodType.methodType(Object.class, Object.class, String.class));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    /** Object, Object[] and collection types: what is inside is only known at run time. */
    static boolean opaque(Class<?> c) {
        return c == Object.class || c == Object[].class || c == java.util.List.class || c == java.util.Collection.class || c == java.util.Set.class;
    }

    /** Puts {@link CrossVersion#adapt} on the arguments and the result whose types say nothing. */
    private static MethodHandle opaque(MethodHandle h, MethodType type, int kind, String from, String to) {
        if (from == null || to == null || from.equals(to)) return h;
        int skip = kind == STATIC || kind == NEW || kind == GET_STATIC || kind == PUT_STATIC ? 0 : 1;
        for (int i = skip; i < type.parameterCount(); i++) {
            if (opaque(type.parameterType(i))) h = MethodHandles.filterArguments(h, i, adapter(type.parameterType(i), to));
        }
        // a field's collection stays the live one: registries are public lists mods add to and remove from
        boolean field = kind >= GET_FIELD;
        if (opaque(type.returnType()) && !(field && type.returnType() != Object.class)) h = MethodHandles.filterReturnValue(h, adapter(type.returnType(), from));
        return h;
    }

    private static MethodHandle adapter(Class<?> c, String family) {
        return MethodHandles.insertArguments(ADAPT, 1, family).asType(MethodType.methodType(c, c));
    }

    /**
     * Bootstrap of a bridge method the loader adds to a class that overrides another version's method of a different parameter shape: calls the
     * override, whose own descriptor is {@code desc}, with the other version's arguments.
     */
    public static CallSite bridge(MethodHandles.Lookup caller, String name, MethodType type, String desc) throws Throwable {
        Class<?> self = caller.lookupClass();
        MethodType own = MethodType.fromMethodDescriptorString(desc, self.getClassLoader());
        MethodHandle h = caller.findVirtual(self, name, own).asFixedArity();
        var steps = CrossFold.plan(type.parameterList().subList(1, type.parameterCount()), own.parameterList());
        if (steps == null) return failing(type, new NoSuchMethodError("Legacy Connector: " + self.getName() + "." + name + desc + " does not take " + type), caller, self.getName(), name);
        return new ConstantCallSite(result(CrossFold.fold(h, steps, type, 1), own.returnType(), type.returnType()).asType(type));
    }

    /** {@code h} (returning Object) with its result, a {@code have}, converted to {@code want}. */
    private static MethodHandle result(MethodHandle h, Class<?> have, Class<?> want) {
        if (want == void.class || want.isPrimitive() || have.isPrimitive()) return h;
        return MethodHandles.filterReturnValue(h, CrossVersion.alwaysConverter(want));
    }

    /** Linked sites of {@link #invoke}, spread to take an argument array. */
    private static final java.util.Map<String, MethodHandle> SPREAD = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * The same link for classes too old for {@code invokedynamic} (class files before Java 7, most 1.7.10 mods): the loader replaces the call with a
     * generated static method of the caller that boxes the arguments into an array and calls this; the result is unboxed there.
     *
     * @param desc the call site's descriptor (receiver first for instance members)
     */
    public static Object invoke(Class<?> caller, String owner, String member, int kind, String desc, Object[] args) throws Throwable {
        String key = caller.getName() + ' ' + kind + ' ' + owner + '.' + member + desc;
        MethodHandle h = SPREAD.get(key);
        if (h == null) {
            MethodType type = MethodType.fromMethodDescriptorString(desc, caller.getClassLoader());
            MethodHandles.Lookup lookup;
            try {
                lookup = MethodHandles.privateLookupIn(caller, MethodHandles.lookup());
            } catch (IllegalAccessException e) {
                lookup = MethodHandles.lookup().in(caller);
            }
            h = (kind == BRIDGE ? bridge(lookup, owner, type, member) : link(lookup, "cross", type, owner, member, kind)).getTarget()
                    .asSpreader(Object[].class, type.parameterCount())
                    .asType(MethodType.methodType(Object.class, Object[].class));
            SPREAD.put(key, h);
        }
        return h.invokeExact(args);
    }

    private static CallSite failing(MethodType type, Throwable error, MethodHandles.Lookup caller, String owner, String member) {
        if (REPORTED.add(caller.lookupClass().getName() + " " + owner + "." + member))
            LOG.warn("Legacy Connector: cross-version call from {} to {}.{} does not link: {}", caller.lookupClass().getName(), owner, member, error.getMessage());
        MethodHandle thrower = MethodHandles.throwException(type.returnType(), error.getClass()).bindTo(error);
        return new ConstantCallSite(MethodHandles.dropArguments(thrower, 0, type.parameterList()));
    }

    /** A member found by reflection with the caller's version's parameter types, converted as a linked call is; null when none fits. */
    static MethodHandle reflected(Class<?> owner, String name, Class<?>[] types) {
        MethodHandles.Lookup lookup = MethodHandles.lookup();
        List<Class<?>> params = types == null ? List.of() : List.of(types);
        try {
            if (name.equals("<init>")) return constructor(lookup, owner, MethodType.methodType(owner, params));
            for (int kind : new int[] {VIRTUAL, STATIC}) {
                MethodType type = MethodType.methodType(Object.class, params);
                MethodHandle h = method(lookup, owner, name, kind == STATIC ? type : type.insertParameterTypes(0, owner), kind);
                if (h != null) return h;
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            // no such member for this caller
        }
        return null;
    }

    // ---- methods ----

    private static MethodHandle method(MethodHandles.Lookup caller, Class<?> owner, String name, MethodType type, int kind) throws ReflectiveOperationException {
        boolean isStatic = kind == STATIC;
        int skip = isStatic ? 0 : 1;
        List<Class<?>> callerParams = type.parameterList().subList(skip, type.parameterCount());
        Method best = null;
        int bestScore = -1;
        for (Method m : candidates(owner)) {
            if (!m.getName().equals(name) || Modifier.isStatic(m.getModifiers()) != isStatic || m.getParameterCount() != callerParams.size()) continue;
            int score = score(callerParams, m.getParameterTypes(), type.returnType(), m.getReturnType());
            if (score > bestScore) {
                best = m;
                bestScore = score;
            }
        }
        List<CrossFold.Step> steps = null;
        if (best == null) {
            for (Method m : candidates(owner)) {
                if (!m.getName().equals(name) || Modifier.isStatic(m.getModifiers()) != isStatic || !returns(m.getReturnType(), type.returnType())) continue;
                var plan = CrossFold.plan(callerParams, List.of(m.getParameterTypes()));
                if (plan == null || steps != null && steps.size() <= plan.size()) continue;
                best = m;
                steps = plan;
            }
        }
        if (best == null) return null;
        MethodHandle h;
        if (kind == SPECIAL) {
            h = caller.findSpecial(best.getDeclaringClass(), best.getName(), MethodType.methodType(best.getReturnType(), best.getParameterTypes()), caller.lookupClass())
                    .asFixedArity();
        } else {
            h = unreflect(caller, best);
        }
        if (steps != null) return result(CrossFold.fold(h, steps, type, skip), best.getReturnType(), type.returnType());
        return adapt(h, type, skip);
    }

    private static MethodHandle constructor(MethodHandles.Lookup caller, Class<?> owner, MethodType type) throws ReflectiveOperationException {
        Constructor<?> best = null;
        int bestScore = -1;
        for (Constructor<?> c : owner.getDeclaredConstructors()) {
            if (c.getParameterCount() != type.parameterCount()) continue;
            int score = score(type.parameterList(), c.getParameterTypes(), void.class, void.class);
            if (score > bestScore) {
                best = c;
                bestScore = score;
            }
        }
        List<CrossFold.Step> steps = null;
        if (best == null) {
            for (Constructor<?> c : owner.getDeclaredConstructors()) {
                var plan = CrossFold.plan(type.parameterList(), List.of(c.getParameterTypes()));
                if (plan == null || steps != null && steps.size() <= plan.size()) continue;
                best = c;
                steps = plan;
            }
        }
        if (best == null) return null;
        MethodHandle h;
        try {
            h = caller.unreflectConstructor(best).asFixedArity();
        } catch (IllegalAccessException e) {
            best.setAccessible(true);
            h = MethodHandles.lookup().unreflectConstructor(best).asFixedArity();
        }
        if (steps != null) return CrossFold.fold(h, steps, type, 0);
        return adapt(h, type, 0);
    }

    private static MethodHandle field(MethodHandles.Lookup caller, Class<?> owner, String name, MethodType type, int kind) throws ReflectiveOperationException {
        Field f = findField(owner, name);
        if (f == null) return null;
        boolean get = kind == GET_FIELD || kind == GET_STATIC;
        MethodHandle h;
        try {
            h = get ? caller.unreflectGetter(f) : caller.unreflectSetter(f);
        } catch (IllegalAccessException e) {
            f.setAccessible(true);
            h = get ? MethodHandles.lookup().unreflectGetter(f) : MethodHandles.lookup().unreflectSetter(f);
        }
        int skip = kind == GET_FIELD || kind == PUT_FIELD ? 1 : 0;
        if (get && !CrossVersion.convertible(f.getType(), type.returnType())) return null;
        if (!get && !CrossVersion.convertible(type.parameterType(skip), f.getType())) return null;
        return adapt(h, type, skip);
    }

    private static Field findField(Class<?> owner, String name) {
        for (Class<?> c = owner; c != null; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) if (f.getName().equals(name)) return f;
            for (Class<?> i : c.getInterfaces()) {
                Field f = findField(i, name);
                if (f != null) return f;
            }
        }
        return null;
    }

    /** Methods of the class and its ancestors, nearest first (public ones of interfaces included). */
    private static List<Method> candidates(Class<?> owner) {
        Set<Method> out = new LinkedHashSet<>();
        List<Class<?>> todo = new ArrayList<>();
        todo.add(owner);
        Set<Class<?>> seen = new java.util.HashSet<>();
        for (int i = 0; i < todo.size(); i++) {
            Class<?> c = todo.get(i);
            if (c == null || !seen.add(c)) continue;
            for (Method m : c.getDeclaredMethods()) if (!m.isSynthetic() || m.isBridge()) out.add(m);
            todo.add(c.getSuperclass());
            todo.addAll(List.of(c.getInterfaces()));
        }
        return new ArrayList<>(out);
    }

    private static boolean returns(Class<?> have, Class<?> want) {
        return want == void.class || have == want || want.isAssignableFrom(have) || have != void.class && CrossVersion.convertible(have, want) || have == Object.class;
    }

    private static MethodHandle unreflect(MethodHandles.Lookup caller, Method m) throws IllegalAccessException {
        try {
            // fixed arity: the call site passes a varargs method's array itself; a collector would wrap it again when the types are adapted
            return caller.unreflect(m).asFixedArity();
        } catch (IllegalAccessException e) {
            m.setAccessible(true);
            return MethodHandles.lookup().unreflect(m).asFixedArity();
        }
    }

    /** How well the target's types fit the caller's: -1 when a parameter or the result cannot be converted, higher for more exact matches. */
    private static int score(List<Class<?>> callerParams, Class<?>[] targetParams, Class<?> callerReturn, Class<?> targetReturn) {
        int score = 0;
        for (int i = 0; i < targetParams.length; i++) {
            Class<?> from = callerParams.get(i), to = targetParams[i];
            if (from == to) score += 3;
            else if (to.isAssignableFrom(from)) score += 2;
            else if (CrossVersion.convertible(from, to)) score += 1;
            else return -1;
        }
        if (callerReturn == void.class || callerReturn == targetReturn) return score + 1;
        if (callerReturn.isAssignableFrom(targetReturn)) return score;
        return CrossVersion.convertible(targetReturn, callerReturn) || targetReturn == Object.class ? score : -1;
    }

    /** Puts the conversions between the caller's types and the target's around {@code h}; the first {@code skip} parameters (receiver) are cast only. */
    private static MethodHandle adapt(MethodHandle h, MethodType callerType, int skip) {
        MethodType t = h.type();
        for (int i = skip; i < t.parameterCount(); i++) {
            MethodHandle filter = CrossVersion.converter(callerType.parameterType(i), t.parameterType(i));
            if (filter != null) h = MethodHandles.filterArguments(h, i, filter);
        }
        Class<?> want = callerType.returnType();
        Class<?> have = h.type().returnType();
        if (want == void.class) {
            if (have != void.class) h = h.asType(h.type().changeReturnType(void.class));
        } else if (have != void.class) {
            MethodHandle filter = CrossVersion.converter(have, want);
            if (filter != null) h = MethodHandles.filterReturnValue(h, filter);
        }
        return h;
    }
}
