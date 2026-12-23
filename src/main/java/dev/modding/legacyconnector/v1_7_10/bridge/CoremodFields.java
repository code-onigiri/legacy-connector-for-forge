package dev.modding.legacyconnector.v1_7_10.bridge;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import dev.modding.legacyconnector.core.flags.Flags;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The instance fields legacy coremods' class transformers added to Minecraft's classes, at run time. The game objects here are 1.21 objects (or shim views
 * of them) that have no such field, so the state lives in {@link CoremodState} (per game object, under {@code <SimpleClass>.<field>}), and this class is the
 * one way to it for every kind of access:
 * <ul>
 * <li>the accessors a coremod added with an interface (mixins the loader generates, {@code CoremodAdditionMixins});</li>
 * <li>direct {@code getfield}/{@code putfield} of such a field anywhere in the mod set (a hook class reading the field its transformer added, a body the
 * transformer rewrote): the loader rewrites them to the static methods here ({@code CoremodAddedFields});</li>
 * <li>reflection: {@link #reflect} answers {@code Class.getDeclaredField}/{@code getField} (and so {@code ReflectionHelper.findField}) for such a field with a
 * stand-in {@link Field} of {@link Slot}, whose {@code get}/{@code set} calls {@link #reflectGet}/{@link #reflectSet} serve
 * ({@code ReflectionCompat} asks {@link #isSlot} first).</li>
 * </ul>
 * The fields and their initialisers come from the list the loader's hook scan writes next to the hook list ({@code coremod-structure-<mc>.txt}:
 * {@code field TAB class TAB name TAB desc TAB access [TAB init]}); a field the transformer initialised in a constructor it patched ({@code new ArrayList()},
 * a constant) reads as that value until written. The hook list's sixth column names the added field a hook's result is stored into ({@link #storeOf}).
 * Nothing here knows a mod: everything is keyed by the transformers' output.
 *
 * <p>Known limits: the stand-in field reports the name and declaring class of its {@link Slot} member (its type is the field's primitive type or
 * {@code Object}); {@code MethodHandles} made from it and {@code Field.getByte/getShort/getChar} (not redirected for legacy code) do not reach the state.
 */
public final class CoremodFields {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Coremods");

    /** Stored for a {@code null} written to a field that has an initialiser (so the next read is null, not a new initial value). */
    private static final Object NULL = new Object();

    private static final Object INIT_LOCK = new Object();

    private CoremodFields() {}

    /** The members a stand-in {@link Field} is taken from: one per primitive type, and one for references. */
    @SuppressWarnings("unused")
    public static final class Slot {
        public boolean z;
        public byte b;
        public char c;
        public short s;
        public int i;
        public long j;
        public float f;
        public double d;
        public Object l;

        private Slot() {}
    }

    /** One added field: legacy owner (internal name), name, descriptor, access, the boxed initial constant (or null), the class an initialiser creates (or null). */
    private record Spec(String owner, String name, String desc, int access, Object constant, String newType) {
        String key() {
            return owner.substring(owner.lastIndexOf('/') + 1) + "." + name;
        }

        char sort() {
            return desc.charAt(0);
        }
    }

    private record Registry(Map<String, Spec> byKey, Map<String, Map<String, Spec>> byClass, Map<String, String> stores) {}

    private static final class Holder {
        /** Null only where the bridges run unlinked (the coremod pass): read it null-safe. */
        static final Registry REGISTRY = load();
    }

    // ---------------------------------------------------------------- direct access (the loader's rewritten getfield/putfield, generated accessors)

    /** An added reference field, read with its legacy type: a back reference nothing wrote reads as the object's owner ({@link CoremodState#get(Object, String, String)}). */
    public static Object get(Object view, String field, String type) {
        Object v = CoremodState.get(view, field);
        if (v == NULL) return null;
        if (v != null) return v;
        Object made = initial(view, field);
        if (made != null) return made;
        return CoremodState.get(view, field, type);
    }

    public static Object get(Object view, String field) {
        Object v = CoremodState.get(view, field);
        if (v == NULL) return null;
        if (v != null) return v;
        return initial(view, field);
    }

    public static void put(Object view, Object value, String field) {
        if (value == null) {
            Spec spec = spec(field);
            CoremodState.put(view, spec != null && (spec.newType() != null || spec.constant() != null) ? NULL : null, field);
            return;
        }
        CoremodState.put(view, value, field);
    }

    public static int getInt(Object view, String field) {
        Object v = CoremodState.get(view, field);
        if (v == null) return defaultOf(field) instanceof Number n ? n.intValue() : 0;
        return asInt(v);
    }

    public static void putInt(Object view, int value, String field) {
        CoremodState.put(view, value, field);
    }

    public static long getLong(Object view, String field) {
        Object v = CoremodState.get(view, field);
        if (v == null) return defaultOf(field) instanceof Number n ? n.longValue() : 0L;
        return v instanceof Number n ? n.longValue() : asInt(v);
    }

    public static void putLong(Object view, long value, String field) {
        CoremodState.put(view, value, field);
    }

    public static float getFloat(Object view, String field) {
        Object v = CoremodState.get(view, field);
        if (v == null) return defaultOf(field) instanceof Number n ? n.floatValue() : 0F;
        return v instanceof Number n ? n.floatValue() : asInt(v);
    }

    public static void putFloat(Object view, float value, String field) {
        CoremodState.put(view, value, field);
    }

    public static double getDouble(Object view, String field) {
        Object v = CoremodState.get(view, field);
        if (v == null) return defaultOf(field) instanceof Number n ? n.doubleValue() : 0D;
        return v instanceof Number n ? n.doubleValue() : asInt(v);
    }

    public static void putDouble(Object view, double value, String field) {
        CoremodState.put(view, value, field);
    }

    private static int asInt(Object v) {
        if (v instanceof Number n) return n.intValue();
        if (v instanceof Boolean b) return b ? 1 : 0;
        if (v instanceof Character c) return c;
        return 0;
    }

    private static Spec spec(String field) {
        Registry registry = Holder.REGISTRY;
        return registry == null ? null : registry.byKey().get(field);
    }

    /** The initial constant of a primitive (or String) field, or null. */
    private static Object defaultOf(String field) {
        Spec spec = spec(field);
        return spec == null ? null : spec.constant();
    }

    /** The value a reference field has before anything wrote it: its constant, or a new object of its initialiser (kept, so it is the same object from then on). */
    private static Object initial(Object view, String field) {
        Spec spec = spec(field);
        if (spec == null) return null;
        if (spec.newType() == null) return spec.constant();
        synchronized (INIT_LOCK) {
            Object v = CoremodState.get(view, field);
            if (v != null) return v == NULL ? null : v;
            Object made = make(spec, view);
            if (made != null) CoremodState.put(view, made, field);
            return made;
        }
    }

    /** Spec -> the no-argument constructor of its initialiser's class, or {@link #NULL} when it cannot be made. */
    private static final Map<Spec, Object> CONSTRUCTORS = new ConcurrentHashMap<>();

    private static Object make(Spec spec, Object view) {
        Object c = CONSTRUCTORS.computeIfAbsent(spec, s -> {
            Constructor<?> found = constructor(s.newType(), view);
            return found != null ? found : NULL;
        });
        if (!(c instanceof Constructor<?> ctor)) return null;
        try {
            return ctor.newInstance();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOG.debug("The initial value of the coremod field {} could not be made: {}", spec.key(), e.toString());
            return null;
        }
    }

    /** The class of an initialiser by its legacy internal name: a Java class, a class of the legacy API (under the view's shim root) or a mod class. */
    private static Constructor<?> constructor(String internalName, Object view) {
        String name = internalName.replace('/', '.');
        ClassLoader loader = view == null ? CoremodFields.class.getClassLoader() : view.getClass().getClassLoader();
        String root = null;
        for (Class<?> c = view == null ? null : view.getClass(); c != null; c = c.getSuperclass()) {
            String n = c.getName();
            if (n.startsWith("legacyconnector.v")) {
                root = n.substring(0, n.indexOf('.', "legacyconnector.".length()) + 1);
                break;
            }
        }
        for (String candidate : root == null || name.startsWith("java.") ? new String[] {name} : new String[] {root + name, name}) {
            try {
                Class<?> type = Class.forName(candidate, false, name.startsWith("java.") ? null : loader);
                Constructor<?> ctor = type.getDeclaredConstructor();
                ctor.setAccessible(true);
                return ctor;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                // the next candidate
            }
        }
        LOG.debug("The initialiser class {} of a coremod field is not available", internalName);
        return null;
    }

    // ---------------------------------------------------------------- the hook list: where a hook's result is stored

    /** The state key of the added field the transformer stored the result of the hook at this place into ({@code SimpleClass.field}), or null. */
    public static String storeOf(String siteKey) {
        Registry registry = Holder.REGISTRY;
        return registry == null ? null : registry.stores().get(siteKey);
    }

    // ---------------------------------------------------------------- reflection

    /** Placeholder field -> its added field; identity keys (stand-ins of the same slot type are equal fields). */
    private static final Map<Field, Spec> PLACEHOLDERS = new com.google.common.collect.MapMaker().weakKeys().makeMap();
    private static final Map<String, Field> PLACEHOLDER_OF = new ConcurrentHashMap<>();

    /** Whether a field is a stand-in of an added field (cheap: one class comparison). */
    public static boolean isSlot(Field field) {
        return field != null && field.getDeclaringClass() == Slot.class;
    }

    /**
     * The stand-in for {@code owner.getDeclaredField(name)} ({@code declared}) or {@code owner.getField(name)} when a coremod added that field to the game class
     * {@code owner} is the shim of (or, for {@code getField}, to a superclass, if the field is public); null otherwise.
     */
    public static Field reflect(Class<?> owner, String name, boolean declared) {
        if (owner == null || name == null) return null;
        Registry registry = Holder.REGISTRY;
        // null in the coremod pass's class loader, which cuts the bridges' calls that name shim-root text (load() returns a Registry of
        // dev/modding/legacyconnector/v1_7_10/...): no coremod has added a field yet there
        if (registry == null || registry.byClass().isEmpty()) return null;
        for (Class<?> c = owner; c != null; c = declared ? null : c.getSuperclass()) {
            String legacy = legacyName(c);
            if (legacy == null) continue;
            Map<String, Spec> fields = registry.byClass().get(legacy);
            Spec spec = fields == null ? null : fields.get(name);
            if (spec == null) continue;
            if (!declared && (spec.access() & java.lang.reflect.Modifier.PUBLIC) == 0) return null;
            return PLACEHOLDER_OF.computeIfAbsent(spec.key() + ":" + spec.desc(), k -> {
                try {
                    Field f = Slot.class.getDeclaredField(slot(spec.desc()));
                    PLACEHOLDERS.put(f, spec);
                    return f;
                } catch (NoSuchFieldException e) {
                    throw new IllegalStateException(e);
                }
            });
        }
        return null;
    }

    /** Holder of the value of a static stand-in ({@link #standIn}), per field. */
    private static final Map<String, Object> STATIC_HOLDERS = new ConcurrentHashMap<>();

    /**
     * A stand-in for a field the legacy game class declared and its shim {@code owner} does not, so a mod that takes fields by their position
     * still finds the later ones where they were ({@code LegacyFieldOrder}). It holds what is written to it per object (on its class when
     * static), as the fields coremods added; it reads as its type's default until then.
     */
    public static Field standIn(Class<?> owner, String name, String desc, boolean isStatic) {
        String legacy = legacyName(owner);
        String internal = legacy != null ? legacy : owner.getName().replace('.', '/');
        int access = java.lang.reflect.Modifier.PUBLIC | (isStatic ? java.lang.reflect.Modifier.STATIC : 0);
        Spec spec = new Spec(internal, name, desc, access, null, null);
        return PLACEHOLDER_OF.computeIfAbsent("absent:" + internal + "." + name + ":" + desc, k -> {
            try {
                Field f = Slot.class.getDeclaredField(slot(desc));
                PLACEHOLDERS.put(f, spec);
                return f;
            } catch (NoSuchFieldException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    /** The object a stand-in's value is kept on: the target, or for a static stand-in one holder per field. */
    private static Object holderOf(Spec spec, Object target, String verb) {
        if (target != null) return target;
        if ((spec.access() & java.lang.reflect.Modifier.STATIC) == 0) {
            throw new NullPointerException("Cannot " + verb + " the instance field " + spec.key() + " of null");
        }
        return STATIC_HOLDERS.computeIfAbsent(spec.owner() + "." + spec.name(), k -> new Object());
    }

    /** {@code field.get(target)} for a stand-in field: the value boxed as the field's own type. */
    public static Object reflectGet(Field field, Object target) throws IllegalAccessException {
        Spec spec = PLACEHOLDERS.get(field);
        if (spec == null) return field.get(target);
        target = holderOf(spec, target, "read");
        String key = spec.key();
        return switch (spec.sort()) {
            case 'Z' -> Boolean.valueOf(getInt(target, key) != 0);
            case 'B' -> Byte.valueOf((byte) getInt(target, key));
            case 'C' -> Character.valueOf((char) getInt(target, key));
            case 'S' -> Short.valueOf((short) getInt(target, key));
            case 'I' -> Integer.valueOf(getInt(target, key));
            case 'J' -> Long.valueOf(getLong(target, key));
            case 'F' -> Float.valueOf(getFloat(target, key));
            case 'D' -> Double.valueOf(getDouble(target, key));
            case 'L' -> get(target, key, spec.desc().substring(1, spec.desc().length() - 1));
            default -> get(target, key);
        };
    }

    /** {@code field.set(target, value)} for a stand-in field (also its {@code setInt}, {@code setBoolean}... with the value boxed). */
    public static void reflectSet(Field field, Object target, Object value) throws IllegalAccessException {
        Spec spec = PLACEHOLDERS.get(field);
        if (spec == null) {
            field.set(target, value);
            return;
        }
        target = holderOf(spec, target, "write");
        String key = spec.key();
        char sort = spec.sort();
        if (sort == 'L' || sort == '[') {
            put(target, value, key);
            return;
        }
        if (value == null) throw new IllegalArgumentException("Cannot set the " + spec.desc() + " field " + spec.key() + " to null");
        switch (sort) {
            case 'Z', 'B', 'C', 'S', 'I' -> putInt(target, asInt(value), key);
            case 'J' -> putLong(target, value instanceof Number n ? n.longValue() : asInt(value), key);
            case 'F' -> putFloat(target, value instanceof Number n ? n.floatValue() : asInt(value), key);
            case 'D' -> putDouble(target, value instanceof Number n ? n.doubleValue() : asInt(value), key);
            default -> put(target, value, key);
        }
    }

    private static String slot(String desc) {
        return switch (desc.charAt(0)) {
            case 'Z' -> "z";
            case 'B' -> "b";
            case 'C' -> "c";
            case 'S' -> "s";
            case 'I' -> "i";
            case 'J' -> "j";
            case 'F' -> "f";
            case 'D' -> "d";
            default -> "l";
        };
    }

    /** The legacy internal name a shim (or synthesized) class stands for, or null for any other class. */
    private static String legacyName(Class<?> c) {
        String n = c.getName();
        if (!n.startsWith("legacyconnector.v") && !n.startsWith("legacyconnector_synth.v")) return null;
        int first = n.indexOf('.');
        int second = n.indexOf('.', first + 1);
        return second < 0 ? null : n.substring(second + 1).replace('.', '/');
    }

    // ---------------------------------------------------------------- loading

    private static Registry load() {
        Map<String, Spec> byKey = new HashMap<>();
        Map<String, Map<String, Spec>> byClass = new HashMap<>();
        Map<String, String> stores = new HashMap<>();
        String files = Flags.COREMOD_HOOKS.get();
        if (files == null || files.isBlank()) return new Registry(byKey, byClass, stores);
        for (String file : files.split(java.util.regex.Pattern.quote(java.io.File.pathSeparator))) {
            if (file.isBlank()) continue;
            try {
                Path hooks = Path.of(file);
                if (Files.isRegularFile(hooks)) {
                    for (String line : Files.readAllLines(hooks, StandardCharsets.UTF_8)) {
                        String[] p = line.split("\t");
                        if (p.length < 6 || p[5].isEmpty()) continue;
                        stores.putIfAbsent(p[0], p[5]);
                        stores.putIfAbsent(p[0].replaceFirst("@\\d+$", ""), p[5]);
                    }
                }
                Path structure = hooks.resolveSibling(hooks.getFileName().toString().replace("coremod-hooks-", "coremod-structure-"));
                if (!Files.isRegularFile(structure)) continue;
                for (String line : Files.readAllLines(structure, StandardCharsets.UTF_8)) {
                    String[] p = line.split("\t");
                    if (p.length < 5 || !p[0].equals("field") || p[3].isEmpty()) continue;
                    int access;
                    try {
                        access = Integer.parseInt(p[4].trim());
                    } catch (NumberFormatException e) {
                        continue;
                    }
                    if ((access & java.lang.reflect.Modifier.STATIC) != 0) continue;
                    String init = p.length > 5 ? p[5] : "";
                    Spec spec = new Spec(p[1], p[2], p[3], access, constant(init, p[3]), init.startsWith("new:") && init.length() > 4 ? init.substring(4) : null);
                    byKey.putIfAbsent(spec.key(), spec);
                    byClass.computeIfAbsent(p[1], k -> new HashMap<>()).putIfAbsent(p[2], spec);
                }
            } catch (java.io.IOException | RuntimeException e) {
                LOG.warn("The coremod field list next to {} could not be read: {}", file, e.toString());
            }
        }
        if (!byKey.isEmpty()) LOG.debug("{} field(s) legacy coremods added to Minecraft classes are kept per object", byKey.size());
        return new Registry(byKey, byClass, stores);
    }

    /** The boxed constant of an initialiser {@code =<value>} for a field of type {@code desc}, or null. */
    private static Object constant(String init, String desc) {
        if (!init.startsWith("=")) return null;
        String v = init.substring(1);
        try {
            return switch (desc) {
                case "Z", "B", "C", "S", "I" -> Integer.valueOf(v);
                case "J" -> Long.valueOf(v);
                case "F" -> Float.valueOf(v);
                case "D" -> Double.valueOf(v);
                case "Ljava/lang/String;" -> v;
                default -> null;
            };
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
