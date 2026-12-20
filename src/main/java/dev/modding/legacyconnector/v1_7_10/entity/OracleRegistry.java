package dev.modding.legacyconnector.v1_7_10.entity;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * The registries the vanilla 1.7.10 oracle registers into (tools/dev/oracle/BuildOracle.java rewrites its copies of Block.registerBlocks and
 * Item.registerItems to call these): the shim's own registries are read-only views of the modern game's. A call on another registry (the
 * item registration reads the game's block registry) goes to that registry.
 */
public final class OracleRegistry {
    /** Name ("minecraft:stone") to object, in registration order, and the numeric ids. */
    public static final class Store {
        public final Map<String, Object> byName = new LinkedHashMap<>();
        public final Map<Integer, Object> byId = new LinkedHashMap<>();
        public final Map<Object, Integer> idOf = new java.util.IdentityHashMap<>();
        public final Map<Object, String> nameOf = new java.util.IdentityHashMap<>();
    }

    /** The registries of the current run: the block registry, then the item registry (Registry.run creates them in that order). */
    private static final java.util.List<Store> CREATED = new java.util.ArrayList<>();

    private OracleRegistry() {}

    public static Object create() {
        Store s = new Store();
        if (CREATED.size() == 2) CREATED.clear();
        CREATED.add(s);
        return s;
    }

    /**
     * 1.7.10's Item.getItemFromBlock for the oracle's code (BuildOracle redirects it here): an oracle block's oracle item (the item
     * registry holds it under the block's name), else the game's.
     */
    public static legacyconnector.v1_7_10.net.minecraft.item.Item itemOf(Object block) {
        if (CREATED.size() == 2) {
            String name = CREATED.get(0).nameOf.get(block);
            if (name != null) {
                Object item = CREATED.get(1).byName.get(name);
                return item instanceof legacyconnector.v1_7_10.net.minecraft.item.Item i ? i : null;
            }
        }
        return block instanceof legacyconnector.v1_7_10.net.minecraft.block.Block b ? legacyconnector.v1_7_10.net.minecraft.item.Item.getItemFromBlock(b) : null;
    }

    /** 1.7.10's Block.getBlockFromItem for the oracle's code: an oracle item's oracle block, else the game's. */
    public static legacyconnector.v1_7_10.net.minecraft.block.Block blockOf(Object item) {
        if (CREATED.size() == 2) {
            String name = CREATED.get(1).nameOf.get(item);
            if (name != null) {
                Object block = CREATED.get(0).byName.get(name);
                if (block instanceof legacyconnector.v1_7_10.net.minecraft.block.Block b) return b;
                return legacyconnector.v1_7_10.net.minecraft.init.Blocks.air;
            }
        }
        return item instanceof legacyconnector.v1_7_10.net.minecraft.item.Item i ? legacyconnector.v1_7_10.net.minecraft.block.Block.getBlockFromItem(i) : null;
    }

    private static String namespaced(String name) {
        return name.indexOf(':') < 0 ? "minecraft:" + name : name;
    }

    public static void add(Object registry, int id, String name, Object value) {
        if (registry instanceof Store s) {
            s.byName.put(namespaced(name), value);
            s.byId.put(id, value);
            s.idOf.put(value, id);
            s.nameOf.put(value, namespaced(name));
        } else {
            ((legacyconnector.v1_7_10.net.minecraft.util.RegistryNamespaced) registry).addObject(id, name, value);
        }
    }

    public static void put(Object registry, Object name, Object value) {
        if (registry instanceof Store s) {
            s.byName.put(namespaced(String.valueOf(name)), value);
            s.nameOf.put(value, namespaced(String.valueOf(name)));
        }
        else ((legacyconnector.v1_7_10.net.minecraft.util.RegistrySimple) registry).putObject(name, value);
    }

    public static Object get(Object registry, String name) {
        if (registry instanceof Store s) return s.byName.get(namespaced(name));
        return ((legacyconnector.v1_7_10.net.minecraft.util.RegistryNamespaced) registry).getObject(name);
    }

    public static Object byId(Object registry, int id) {
        if (registry instanceof Store s) return s.byId.get(id);
        return ((legacyconnector.v1_7_10.net.minecraft.util.RegistryNamespaced) registry).getObjectById(id);
    }

    public static int idOf(Object registry, Object value) {
        if (registry instanceof Store s) return s.idOf.getOrDefault(value, -1);
        return ((legacyconnector.v1_7_10.net.minecraft.util.RegistryNamespaced) registry).getIDForObject(value);
    }

    public static boolean contains(Object registry, Object name) {
        if (registry instanceof Store s) return s.byName.containsKey(namespaced(String.valueOf(name)));
        return ((legacyconnector.v1_7_10.net.minecraft.util.RegistrySimple) registry).containsKey(name);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Set keys(Object registry) {
        if (registry instanceof Store s) return s.byName.keySet();
        return ((legacyconnector.v1_7_10.net.minecraft.util.RegistrySimple) registry).getKeys();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Iterator iterator(Object registry) {
        if (registry instanceof Store s) return s.byName.values().iterator();
        return ((legacyconnector.v1_7_10.net.minecraft.util.RegistryNamespaced) registry).iterator();
    }
}
