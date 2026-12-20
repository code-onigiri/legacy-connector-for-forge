package dev.modding.legacyconnector.core.crossversion;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Game objects of one legacy version handed to a mod of another version. Each shim family (1.7.10, which 1.2.5 to 1.6.4 forward to; 1.12.2;
 * Beta 1.7.3) registers its kinds of game object: the legacy class, how to reach the modern object behind it, and how to view a modern object
 * as one. Every conversion goes through the modern object, so a 1.12.2 stack reaches a 1.7.10 mod as the 1.7.10 view of the same modern stack,
 * a Beta world as the 1.12.2 view of the same level, and a modern type (a 1.20.1 mod's parameter) gets the modern object itself.
 * <p>
 * Used by {@link CrossCalls} (calls from one version's mod into another version's classes, linked by the loader's {@code CrossVersionCalls}),
 * by loader-generated bridge methods ({@link #convert}) and by the shared ore dictionary and inter-mod messages ({@link CrossOreDict},
 * {@link CrossImc}).
 */
public final class CrossVersion {
    private static final Logger LOG = LoggerFactory.getLogger("Legacy Connector");

    /** The families' registration classes; each has {@code public static void install()} and is skipped when its shim is not on the class path. */
    private static final String[] INSTALLERS = {
            "dev.modding.legacyconnector.v1_7_10.bridge.CrossVersion1710",
            "dev.modding.legacyconnector.v1_12_2.bridge.CrossVersion1122",
            "dev.modding.legacyconnector.vb1_7_3.CrossVersionB173",
    };

    /**
     * One kind of game object of one family.
     *
     * @param family     the family id ("1.7.10", "1.12.2", "b1.7.3")
     * @param name       what it is ("itemstack", "item", "block", ...), for messages
     * @param type       the legacy class (subclasses count: a 1.7.10 EntityPlayer is an "entity")
     * @param modernType the modern class the conversions go through
     */
    public record Kind(String family, String name, Class<?> type, Class<?> modernType, Function<Object, Object> toModern, Function<Object, Object> fromModern) {}

    /** What stands for "nothing" of a type in a version whose code never passes null (1.11 made it the empty stack), by the legacy class. */
    private static final Map<Class<?>, java.util.function.Supplier<Object>> EMPTY = new ConcurrentHashMap<>();
    /** Family to its block metadata. */
    private static final Map<String, States> STATES = new ConcurrentHashMap<>();

    /** A family's block metadata. */
    public interface States {
        /** The 0-15 metadata this family's code sees on a modern block state. */
        int meta(Object modernState);

        /** The modern state of one of this family's blocks with metadata. */
        Object modern(Object block, int meta);

        /** Whether a modern block hosts a block of a mod of this family. */
        default boolean owns(net.minecraft.world.level.block.Block modern) {
            return false;
        }

        /** Whether a modern item hosts an item of a mod of this family that keeps its subtypes in one legacy item. */
        default boolean owns(net.minecraft.world.item.Item modern) {
            return false;
        }

        /** The metadata of a stack of an owned item. */
        default int damage(net.minecraft.world.item.ItemStack modern) {
            return 0;
        }

        /** The same stack with another metadata (its item may change: each subtype can be a modern item of its own). */
        default net.minecraft.world.item.ItemStack withDamage(net.minecraft.world.item.ItemStack modern, int damage) {
            return modern;
        }
    }

    /** The value handed over for null where a family's code expects one (an empty stack, the main hand). */
    public static void registerEmpty(Class<?> type, java.util.function.Supplier<Object> value) {
        EMPTY.put(type, value);
    }

    public static void registerStates(String family, States states) {
        STATES.put(family, states);
    }

    /** The family other than {@code family} whose mod a modern block belongs to, or null. */
    private static States ownerOf(String family, net.minecraft.world.level.block.Block modern) {
        installAll();
        for (var e : STATES.entrySet()) if (!e.getKey().equals(family) && e.getValue().owns(modern)) return e.getValue();
        return null;
    }

    private static States ownerOf(String family, net.minecraft.world.item.Item modern) {
        installAll();
        for (var e : STATES.entrySet()) if (!e.getKey().equals(family) && e.getValue().owns(modern)) return e.getValue();
        return null;
    }

    /** The metadata another family's mod block has in this state, for {@code family}'s stand-in of the block; -1 when no other family owns it. */
    public static int foreignMeta(String family, net.minecraft.world.level.block.state.BlockState state) {
        States s = ownerOf(family, state.getBlock());
        return s == null ? -1 : s.meta(state) & 15;
    }

    /** The modern state of another family's mod block with metadata, or null when no other family owns it. */
    public static net.minecraft.world.level.block.state.BlockState foreignState(String family, net.minecraft.world.level.block.Block block, int meta) {
        States s = ownerOf(family, block);
        if (s == null) return null;
        for (Kind k : KINDS) {
            if (!k.name.equals("block") || STATES.get(k.family) != s) continue;
            Object legacy = k.fromModern.apply(block);
            return legacy == null ? null : (net.minecraft.world.level.block.state.BlockState) s.modern(legacy, meta);
        }
        return null;
    }

    private static final Map<net.minecraft.world.item.Item, net.minecraft.world.item.Item> BASE_ITEMS = new ConcurrentHashMap<>();

    /** The one modern item that stands for all subtypes of another family's item (its metadata 0), so {@code family}'s code sees one item. */
    public static net.minecraft.world.item.Item foreignBase(String family, net.minecraft.world.item.Item item) {
        States s = ownerOf(family, item);
        if (s == null) return item;
        var known = BASE_ITEMS.get(item);
        if (known != null) return known;
        var base = s.withDamage(new net.minecraft.world.item.ItemStack(item), 0).getItem();
        if (base == net.minecraft.world.item.Items.AIR || !s.owns(base)) return item;
        BASE_ITEMS.put(item, base);
        return base;
    }

    /** The metadata of a stack of another family's item, or -1. */
    public static int foreignDamage(String family, net.minecraft.world.item.ItemStack stack) {
        States s = ownerOf(family, stack.getItem());
        return s == null ? -1 : s.damage(stack);
    }

    /** A stack of another family's item with the metadata {@code family}'s code gave it. */
    public static net.minecraft.world.item.ItemStack withForeignDamage(String family, net.minecraft.world.item.ItemStack stack, int damage) {
        States s = stack.isEmpty() ? null : ownerOf(family, stack.getItem());
        return s == null || s.damage(stack) == damage ? stack : s.withDamage(stack, damage);
    }

    private static final List<Kind> KINDS = new CopyOnWriteArrayList<>();
    private static final Map<Class<?>, java.util.Optional<Kind>> BY_CLASS = new ConcurrentHashMap<>();
    private static final Map<Class<?>, java.util.Optional<Kind>> BY_TARGET = new ConcurrentHashMap<>();
    private static volatile boolean installed;

    private CrossVersion() {}

    /** The switch {@code legacyconnector.crossVersion} (on unless set to false). */
    public static boolean enabled() {
        return !"false".equalsIgnoreCase(dev.modding.legacyconnector.core.flags.Flags.CROSS_VERSION.get());
    }

    /** Registers a kind (called by the family installers). */
    public static void register(String family, String name, Class<?> type, Class<?> modernType, Function<Object, Object> toModern, Function<Object, Object> fromModern) {
        KINDS.add(new Kind(family, name, type, modernType, toModern, fromModern));
        BY_CLASS.clear();
        BY_TARGET.clear();
    }

    /** Runs the families' installers once (each registers its kinds, ore dictionary and message queue). */
    public static void installAll() {
        if (installed) return;
        synchronized (CrossVersion.class) {
            if (installed) return;
            installed = true;
            for (String installer : INSTALLERS) {
                try {
                    Class.forName(installer, true, CrossVersion.class.getClassLoader()).getMethod("install").invoke(null);
                } catch (ClassNotFoundException | NoClassDefFoundError e) {
                    LOG.debug("Legacy Connector: cross-version kinds of {} not available", installer);
                } catch (Throwable t) {
                    LOG.warn("Legacy Connector: cross-version kinds of {} could not be registered", installer, t);
                }
            }
        }
    }

    /** The family of a shim class by its package ({@code legacyconnector.v1_6_4.} forwards to 1.7.10), or null for anything else. */
    public static String familyOf(Class<?> c) {
        while (c.isArray()) c = c.getComponentType();
        String n = c.getName();
        if (n.startsWith("legacyconnector.v1_7_10.") || n.startsWith("legacyconnector.v1_6_4.") || n.startsWith("legacyconnector_synth.v1_7_10.")
                || n.startsWith("legacyconnector_synth.v1_6_4.") || n.startsWith("legacyconnector_synth.v1_5_2.") || n.startsWith("legacyconnector_synth.v1_4_7.")) return "1.7.10";
        if (n.startsWith("legacyconnector.v1_12_2.") || n.startsWith("legacyconnector_synth.v1_12_2.")) return "1.12.2";
        if (n.startsWith("legacyconnector.vb1_7_3.") || n.startsWith("legacyconnector_synth.vb1_7_3.")) return "b1.7.3";
        return null;
    }

    /** The kind a value of class {@code c} is (the most specific registered type it extends), or null. */
    public static Kind kindOf(Class<?> c) {
        installAll();
        return BY_CLASS.computeIfAbsent(c, k -> {
            Kind best = null;
            for (Kind kind : KINDS) {
                if (!kind.type.isAssignableFrom(k)) continue;
                if (best == null || best.type.isAssignableFrom(kind.type)) best = kind;
            }
            return java.util.Optional.ofNullable(best);
        }).orElse(null);
    }

    /** The kind whose view a parameter of type {@code target} takes: target is the kind's type, a superclass of it, or (EntityPlayer) a subclass. */
    private static Kind kindForTarget(Class<?> target) {
        installAll();
        return BY_TARGET.computeIfAbsent(target, t -> {
            String family = familyOf(t);
            Kind best = null;
            for (Kind kind : KINDS) {
                if (family != null && !family.equals(kind.family)) continue;
                if (kind.type.isAssignableFrom(t)) {
                    // the nearest registered ancestor (EntityPlayer -> Entity)
                    if (best == null || best.type.isAssignableFrom(kind.type)) best = kind;
                } else if (t.isAssignableFrom(kind.type) && t != Object.class && family != null && best == null) {
                    best = kind; // a shim interface or superclass the kind implements
                }
            }
            return java.util.Optional.ofNullable(best);
        }).orElse(null);
    }

    /** True when a value of static type {@code from} can be handed to a parameter of type {@code to}, as it is or converted. */
    public static boolean convertible(Class<?> from, Class<?> to) {
        if (to.isAssignableFrom(from)) return true;
        if (from.isPrimitive() || to.isPrimitive()) return false;
        if (from.isArray() && to.isArray()) return convertible(from.getComponentType(), to.getComponentType());
        if (from.isArray() || to.isArray()) return false;
        Kind src = kindOf(from);
        Kind dst = kindForTarget(to);
        if (src == null && dst == null) return false;
        if (src != null && dst == null) return to.isAssignableFrom(src.modernType) || src.modernType.isAssignableFrom(to);
        if (src == null) return dst.modernType.isAssignableFrom(from) || from.isAssignableFrom(dst.modernType) || from == Object.class;
        return src.modernType.isAssignableFrom(dst.modernType) || dst.modernType.isAssignableFrom(src.modernType)
                || src.name.equals(dst.name) || compatibleNames(src.name, dst.name);
    }

    /** Kinds that go through related modern objects (a 1.12.2 block state to a 1.7.10 block). */
    private static boolean compatibleNames(String a, String b) {
        return (a.equals("blockstate") && b.equals("block")) || (a.equals("block") && b.equals("blockstate"));
    }

    /**
     * {@code value} as a {@code target}: unchanged when it already is one, else through the modern object. Arrays are converted element by element.
     *
     * @throws ClassCastException when there is no conversion
     */
    public static Object convert(Object value, Class<?> target) {
        if (value == null) return empty(target);
        if (target.isInstance(value)) return value;
        if (target.isArray() && value.getClass().isArray()) {
            int n = java.lang.reflect.Array.getLength(value);
            Object out = java.lang.reflect.Array.newInstance(target.getComponentType(), n);
            for (int i = 0; i < n; i++) java.lang.reflect.Array.set(out, i, convert(java.lang.reflect.Array.get(value, i), target.getComponentType()));
            return out;
        }
        Kind src = kindOf(value.getClass());
        Object modern = src == null ? value : src.toModern.apply(value);
        if (modern == null) return null;
        if (target.isInstance(modern)) return modern;
        Kind dst = kindForTarget(target);
        if (dst == null) throw new ClassCastException("Legacy Connector: no cross-version conversion of " + value.getClass().getName() + " to " + target.getName());
        Object out = dst.fromModern.apply(modern);
        if (out == null || target.isInstance(out)) return out;
        throw new ClassCastException("Legacy Connector: " + value.getClass().getName() + " converted to " + out.getClass().getName() + ", not the "
                + target.getName() + " the other version's code takes");
    }

    /** The {@code target}'s value for nothing: null, or what its family uses instead. */
    public static Object empty(Class<?> target) {
        installAll();
        var e = EMPTY.get(target);
        return e == null ? null : e.get();
    }

    /** The modern object behind a legacy one (the value itself when it is none). */
    public static Object modern(Object value) {
        Kind k = value == null ? null : kindOf(value.getClass());
        return k == null ? value : k.toModern.apply(value);
    }

    /** The 0-15 metadata that goes with a block state (of any family) where {@code block}'s family takes a block and its metadata. */
    static int metaOf(Object state, Class<?> block) {
        Object modern = modern(state);
        Kind k = kindForTarget(block);
        States s = modern == null || k == null ? null : STATES.get(k.family);
        return s == null ? 0 : s.meta(modern);
    }

    /** {@code block} (of some family) with that family's metadata, as a {@code target} block state. */
    static Object stateOf(Object block, int meta, Class<?> target) {
        if (block == null) return null;
        Kind k = kindOf(block.getClass());
        States s = k == null ? null : STATES.get(k.family);
        return convert(s == null ? block : s.modern(block, meta), target);
    }

    // ---- values behind Object, arrays and collections ----

    /**
     * A value whose static type says nothing ({@code Object}, a recipe's input list), as {@code family}'s code expects it: a game object of another
     * family becomes that family's, arrays and collections holding such objects are copied with theirs. Everything else is returned as it is.
     */
    public static Object adapt(Object value, String family) {
        if (value == null || family == null) return value;
        if (value instanceof Object[] a) {
            Object[] out = null;
            for (int i = 0; i < a.length; i++) {
                Object v = adapt(a[i], family);
                if (v == a[i]) continue;
                // only an array that can hold the other family's objects (Object[]) is copied; a typed one is converted where its type is known
                if (a.getClass().getComponentType() != Object.class) return value;
                if (out == null) out = a.clone();
                out[i] = v;
            }
            return out == null ? value : out;
        }
        if (value instanceof java.util.Collection<?> c) {
            if (c.isEmpty() || !(value instanceof List<?> || value instanceof java.util.Set<?>)) return value;
            boolean foreign = false;
            for (Object o : c) {
                if (o == null) continue;
                foreign = adapt(o, family) != o;
                break;
            }
            if (!foreign) return value;
            java.util.Collection<Object> out = value instanceof List<?> ? new java.util.ArrayList<>(c.size()) : new java.util.LinkedHashSet<>();
            for (Object o : c) out.add(adapt(o, family));
            return out;
        }
        if (value instanceof String || value instanceof Number) return value;
        Kind src = kindOf(value.getClass());
        if (src == null || src.family.equals(family)) return value;
        Kind dst = null;
        for (Kind k : KINDS) {
            if (!k.family.equals(family) || !(k.name.equals(src.name) || compatibleNames(src.name, k.name))) continue;
            if (dst == null || k.name.equals(src.name)) dst = k;
        }
        if (dst == null) return value;
        Object modern = src.toModern.apply(value);
        Object out = modern == null ? null : dst.fromModern.apply(modern);
        return out == null ? value : out;
    }

    // ---- what an object is for another version's code ----

    /**
     * Whether a class is one a view of another version's object can have: the shim's own item, block, tile entity and entity classes. A mod's own
     * subclass is the object itself. Decided once per class: the check runs in front of every failed {@code instanceof}.
     */
    private static final ClassValue<Boolean> VIEW = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> c) {
            if (!c.getName().startsWith("legacyconnector.")) return false;
            Kind k = kindOf(c);
            return k != null && switch (k.name) {
                case "item", "block", "tileentity", "entity" -> true;
                default -> false;
            };
        }
    };

    private static final Object NONE = new Object();
    /** Views of items and blocks (which live as long as the game) to what they are for a class, {@link #NONE} for nothing. */
    private static final Map<Object, Map<Class<?>, Object>> OWN = java.util.Collections.synchronizedMap(new java.util.IdentityHashMap<>());

    /**
     * {@code value instanceof type}, where {@code value} may be its own version's view of another version's item, block, tile entity or entity:
     * a 1.7.10 mod asking whether the item in a stack implements its interface is asking about the 1.12.2 add-on's item, not about the 1.7.10
     * view of it. The loader puts this in place of the checks whose answer can differ ({@code CrossVersionCalls}).
     */
    public static boolean is(Object value, Class<?> type) {
        return type.isInstance(value) || value != null && own(value, type) != null;
    }

    /** {@code (type) value} under the same rule; the caller casts the result, so a value that is none fails there as it always did. */
    public static Object cast(Object value, Class<?> type) {
        if (value == null || type.isInstance(value)) return value;
        Object own = own(value, type);
        return own == null ? value : own;
    }

    private static Object own(Object value, Class<?> type) {
        if (!VIEW.get(value.getClass())) return null;
        Kind src = kindOf(value.getClass());
        if (!src.name.equals("item") && !src.name.equals("block")) return own(src, value, type, null);
        Map<Class<?>, Object> known = OWN.computeIfAbsent(value, v -> new ConcurrentHashMap<>());
        Object own = known.get(type);
        if (own == null) {
            own = own(src, value, type, known);
            if (own != null) known.put(type, own);
        }
        return own == NONE ? null : own;
    }

    private static Object own(Kind src, Object value, Class<?> type, Map<Class<?>, Object> known) {
        Object modern;
        try {
            modern = src.toModern.apply(value);
        } catch (RuntimeException e) {
            return null;
        }
        if (modern == null) return null;
        for (Kind k : KINDS) {
            if (k.family.equals(src.family) || !k.name.equals(src.name)) continue;
            Object other = k.fromModern.apply(modern);
            if (type.isInstance(other)) return other;
        }
        // an item or block asked about before its registration reads as air: that answer is not kept
        boolean unset = modern == net.minecraft.world.item.Items.AIR || modern == net.minecraft.world.level.block.Blocks.AIR;
        return known == null || unset ? null : NONE;
    }

    private static final MethodHandle CONVERT;
    static {
        try {
            CONVERT = MethodHandles.lookup().findStatic(CrossVersion.class, "convert", MethodType.methodType(Object.class, Object.class, Class.class));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    /** A filter {@code (Object) -> Object} converting to {@code to}. */
    static MethodHandle alwaysConverter(Class<?> to) {
        return MethodHandles.insertArguments(CONVERT, 1, to);
    }

    /** A filter {@code (from) -> to} converting one value, or null when {@code from} is already a {@code to}. */
    public static MethodHandle converter(Class<?> from, Class<?> to) {
        if (to.isAssignableFrom(from)) return null;
        if (from.isPrimitive() || to.isPrimitive()) return null; // asType boxes and unboxes
        return MethodHandles.insertArguments(CONVERT, 1, to).asType(MethodType.methodType(to, from));
    }
}
