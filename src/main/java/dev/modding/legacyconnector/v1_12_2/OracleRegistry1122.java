package dev.modding.legacyconnector.v1_12_2;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * The registries the vanilla 1.12.2 oracle registers into (tools/dev/oracle/BuildOracle1122.java rewrites its copies of Block.registerBlocks
 * and Item.registerItems to call these): the shim's own registries are read-only views of the modern game's, and an oracle object must never
 * reach them. A call on another registry (the item registration reads the game's block registry for the names of the game's blocks) goes to
 * that registry. Keys are what 1.12.2 passed (ResourceLocations); lookups go by their text.
 */
public final class OracleRegistry1122 {
    /** Name ("minecraft:stone") to object, in registration order, and the numeric ids. */
    public static final class Store {
        public final Map<String, Object> byName = new LinkedHashMap<>();
        public final TreeMap<Integer, Object> byId = new TreeMap<>();
        public final Map<Object, Integer> idOf = new IdentityHashMap<>();
        public final Map<Object, String> nameOf = new IdentityHashMap<>();
        /** The key object 1.12.2 registered each value under (getNameForObject answers it). */
        public final Map<Object, Object> keyOf = new IdentityHashMap<>();
        /** 1.12.2's block registry is defaulted by key (minecraft:air): an unknown name gives the default. */
        final String defaultKey;

        Store(String defaultKey) {
            this.defaultKey = defaultKey;
        }
    }

    /** The registries of the current run: the block registry, then the item registry (Registry.run creates them in that order). */
    private static final List<Store> CREATED = new ArrayList<>();

    private OracleRegistry1122() {}

    /** Set once an oracle run made its registries; until then the game's lookups never ask the oracle. */
    public static volatile boolean active;

    public static Object create() {
        active = true;
        if (CREATED.size() == 2) CREATED.clear();
        Store s = new Store(CREATED.isEmpty() ? "minecraft:air" : null);
        CREATED.add(s);
        return s;
    }

    /**
     * A vanilla constant (Blocks.LAPIS_ORE, Items.DYE) as the oracle's copied code reads it (BuildOracle1122 wraps those reads): the
     * oracle's own block or item of the same registry name, when it is of the field's type; else the game's. 1.12.2's code compares
     * itself with these constants (BlockOre's drops, stems' fruit), which only holds for the oracle's own objects.
     */
    public static Object twin(Object constant, Class<?> type) {
        if (CREATED.size() != 2 || constant == null) return constant;
        String name = null;
        Store store = null;
        if (constant instanceof legacyconnector.v1_12_2.net.minecraft.block.Block b && b.getRegistryName() != null) {
            name = b.getRegistryName().toString();
            store = CREATED.get(0);
        } else if (constant instanceof legacyconnector.v1_12_2.net.minecraft.item.Item i && i.getRegistryName() != null) {
            name = i.getRegistryName().toString();
            store = CREATED.get(1);
        }
        if (store == null) return constant;
        Object own = store.byName.get(name);
        return own != null && type.isInstance(own) ? own : constant;
    }

    /**
     * 1.12.2's Item.getItemFromBlock for an oracle block reached through the game's own code (the shim's base methods, which a copy
     * inherits): the oracle's BLOCK_TO_ITEM (its ItemBlocks only; a bed or wheat block has none: air), or null for a block that is not
     * the oracle's.
     */
    public static legacyconnector.v1_12_2.net.minecraft.item.Item exactItemOf(Object block) {
        if (!active || !CREATED.isEmpty() && !CREATED.get(0).nameOf.containsKey(block)) return null;
        if (CREATED.isEmpty()) return null;
        try {
            Object map = Class.forName("lcoracle1122.Registry", false, block.getClass().getClassLoader()).getField("blockToItem").get(null);
            // 1.12.2's item registration wraps the game's blocks (Blocks.*): its BLOCK_TO_ITEM is keyed by them, so the oracle block is
            // looked up as the game's block of the same name
            Object item = null;
            if (map instanceof Map<?, ?> m) {
                item = m.get(block);
                String name = CREATED.get(0).nameOf.get(block);
                var shim = name == null ? null : legacyconnector.v1_12_2.net.minecraft.block.Block.getBlockFromName(name);
                if (item == null && shim != null) item = m.get(shim);
            }
            return item instanceof legacyconnector.v1_12_2.net.minecraft.item.Item i ? i : legacyconnector.v1_12_2.net.minecraft.init.Items.AIR;
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    /** Whether the object is one of the oracle's (registered in its block or item registry). */
    public static boolean isOracle(Object o) {
        for (Store s : CREATED) if (s.nameOf.containsKey(o)) return true;
        return false;
    }

    /**
     * 1.12.2's Item.getItemFromBlock for the oracle's code (BuildOracle1122 redirects it here): an oracle block's oracle item (the item
     * registry holds it under the block's name) or air, else the game's answer.
     */
    public static legacyconnector.v1_12_2.net.minecraft.item.Item itemOf(Object block) {
        if (CREATED.size() == 2) {
            String name = CREATED.get(0).nameOf.get(block);
            if (name != null) {
                Object item = CREATED.get(1).byName.get(name);
                return item instanceof legacyconnector.v1_12_2.net.minecraft.item.Item i ? i : legacyconnector.v1_12_2.net.minecraft.init.Items.AIR;
            }
        }
        return block instanceof legacyconnector.v1_12_2.net.minecraft.block.Block b ? legacyconnector.v1_12_2.net.minecraft.item.Item.getItemFromBlock(b)
                : legacyconnector.v1_12_2.net.minecraft.init.Items.AIR;
    }

    /** 1.12.2's Block.getBlockFromItem for the oracle's code: an oracle item's oracle block (or air), else the game's answer. */
    public static legacyconnector.v1_12_2.net.minecraft.block.Block blockOf(Object item) {
        if (CREATED.size() == 2) {
            String name = CREATED.get(1).nameOf.get(item);
            if (name != null) {
                Object block = CREATED.get(0).byName.get(name);
                return block instanceof legacyconnector.v1_12_2.net.minecraft.block.Block b ? b : legacyconnector.v1_12_2.net.minecraft.init.Blocks.AIR;
            }
        }
        return item instanceof legacyconnector.v1_12_2.net.minecraft.item.Item i ? legacyconnector.v1_12_2.net.minecraft.block.Block.getBlockFromItem(i)
                : legacyconnector.v1_12_2.net.minecraft.init.Blocks.AIR;
    }

    private static String text(Object key) {
        String name = String.valueOf(key);
        return name.indexOf(':') < 0 ? "minecraft:" + name : name;
    }

    @SuppressWarnings("rawtypes")
    private static legacyconnector.v1_12_2.net.minecraft.util.registry.RegistryNamespaced namespaced(Object registry) {
        return (legacyconnector.v1_12_2.net.minecraft.util.registry.RegistryNamespaced) registry;
    }

    @SuppressWarnings("rawtypes")
    private static legacyconnector.v1_12_2.net.minecraft.util.registry.RegistrySimple simple(Object registry) {
        return (legacyconnector.v1_12_2.net.minecraft.util.registry.RegistrySimple) registry;
    }

    @SuppressWarnings("unchecked")
    public static void add(Object registry, int id, Object key, Object value) {
        if (registry instanceof Store s) {
            String name = text(key);
            Object previous = s.byId.put(id, value);
            if (previous != null && previous != value) s.idOf.remove(previous);
            s.byName.put(name, value);
            s.idOf.put(value, id);
            s.nameOf.put(value, name);
            s.keyOf.put(value, key);
        } else {
            namespaced(registry).register(id, key, value);
        }
    }

    @SuppressWarnings("unchecked")
    public static void put(Object registry, Object key, Object value) {
        if (registry instanceof Store s) {
            if (!s.byName.containsKey(text(key))) {
                add(registry, s.byId.isEmpty() ? 0 : s.byId.lastKey() + 1, key, value);
                return;
            }
            s.byName.put(text(key), value);
            s.nameOf.put(value, text(key));
            s.keyOf.put(value, key);
        } else {
            ((legacyconnector.v1_12_2.net.minecraft.util.registry.IRegistry) registry).putObject(key, value);
        }
    }

    @SuppressWarnings("unchecked")
    public static Object get(Object registry, Object key) {
        if (registry instanceof Store s) {
            Object v = s.byName.get(text(key));
            return v == null && s.defaultKey != null ? s.byName.get(s.defaultKey) : v;
        }
        return ((legacyconnector.v1_12_2.net.minecraft.util.registry.IRegistry) registry).getObject(key);
    }

    @SuppressWarnings("unchecked")
    public static Object nameOf(Object registry, Object value) {
        if (registry instanceof Store s) return s.keyOf.get(value);
        return namespaced(registry).getNameForObject(value);
    }

    @SuppressWarnings("unchecked")
    public static int idOf(Object registry, Object value) {
        if (registry instanceof Store s) return s.idOf.getOrDefault(value, -1);
        return namespaced(registry).getIDForObject(value);
    }

    public static Object byId(Object registry, int id) {
        if (registry instanceof Store s) return s.byId.get(id);
        return namespaced(registry).getObjectById(id);
    }

    @SuppressWarnings("unchecked")
    public static boolean contains(Object registry, Object key) {
        if (registry instanceof Store s) return s.byName.containsKey(text(key));
        return simple(registry).containsKey(key);
    }

    @SuppressWarnings("rawtypes")
    public static Set keys(Object registry) {
        if (registry instanceof Store s) {
            Set<Object> out = new java.util.LinkedHashSet<>();
            for (Object v : s.byName.values()) out.add(s.keyOf.get(v));
            return out;
        }
        return ((legacyconnector.v1_12_2.net.minecraft.util.registry.IRegistry) registry).getKeys();
    }

    /** 1.12.2 iterated a namespaced registry in id order. */
    @SuppressWarnings("rawtypes")
    public static Iterator iterator(Object registry) {
        if (registry instanceof Store s) return new ArrayList<>(s.byId.values()).iterator();
        return ((Iterable) registry).iterator();
    }

    /** RegistryNamespacedDefaultedByKey.validateKey: 1.12.2 checked that the default key was registered. */
    public static void validate(Object registry) {
        if (registry instanceof Store s && s.defaultKey != null && !s.byName.containsKey(s.defaultKey)) {
            throw new IllegalStateException("oracle registry: missing default entry " + s.defaultKey);
        }
    }

    public static Object random(Object registry, java.util.Random random) {
        if (registry instanceof Store s) {
            List<Object> values = new ArrayList<>(s.byId.values());
            return values.isEmpty() ? null : values.get(random.nextInt(values.size()));
        }
        return simple(registry).getRandomObject(random);
    }
}
