package legacyconnector.v1_12_2.net.minecraftforge.registries;

import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

/** The registry implementation mods cast to for numeric ids (ids are the registration order here). */
public abstract class ForgeRegistry<V extends IForgeRegistryEntry<V>> implements IForgeRegistryInternal<V>, IForgeRegistryModifiable<V> {
    /** The builder's dummy factory, used by Forge registry placeholder lifecycle code. */
    private final IForgeRegistry.DummyFactory<V> dummyFactory;

    protected ForgeRegistry() { this(null); }

    protected ForgeRegistry(IForgeRegistry.DummyFactory<V> factory) {
        this.dummyFactory = factory;
    }

    /** The builder's add callbacks (called after each registration). */
    private final java.util.List<IForgeRegistry.AddCallback<V>> mcc$addCallbacks = new java.util.concurrent.CopyOnWriteArrayList<>();

    public void mcc$addCallback(IForgeRegistry.AddCallback<V> callback) {
        if (callback != null) mcc$addCallbacks.add(callback);
    }

    /** Tells the add callbacks about a registered entry. */
    protected void mcc$added(V value) {
        if (mcc$addCallbacks.isEmpty()) return;
        for (IForgeRegistry.AddCallback<V> c : mcc$addCallbacks) c.onAdd(this, RegistryManager.ACTIVE, getID(value), value, null);
    }

    /** Declared here, as in Forge: mods' mixins hook it (and cancel it, to keep an entry out). */
    @Override
    public void register(V value) {
        mcc$register(value);
    }

    protected void mcc$register(V value) {}

    public abstract int getID(V value);

    public abstract int getID(ResourceLocation name);

    public abstract V getValue(int id);

    // ------------------------------------------------------------------ 1.12's private tables (mods read and edit them by reflection)
    // Live views over the registry: they read it on every call, and writes register (put) or remove (remove) entries, as 1.12's register
    // and remove kept these maps. Aliases, overrides and slave maps are stores of their own; aliases answer getValue (see Registries1122).

    /** Phantom: entries by numeric id. */
    @Deprecated private com.google.common.collect.BiMap<Integer, V> ids;
    /** Phantom: entries by registry name. */
    @Deprecated private com.google.common.collect.BiMap<ResourceLocation, V> names;
    /** Phantom: entries by owner (here: by registry name). */
    @Deprecated private com.google.common.collect.BiMap<Object, V> owners;
    /** Name aliases: an old name answers the entry of the new one. */
    private final java.util.Map<ResourceLocation, ResourceLocation> aliases = new java.util.concurrent.ConcurrentHashMap<>();
    /** Entries replaced by a later registration under the same name. */
    private final com.google.common.collect.Multimap<ResourceLocation, V> overrides =
            com.google.common.collect.Multimaps.synchronizedMultimap(com.google.common.collect.ArrayListMultimap.create());
    /** Phantom: the slave maps the registry's callbacks keep (IForgeRegistryInternal.setSlaveMap). */
    @Deprecated private java.util.Map<ResourceLocation, ?> slaves;

    /** The name an alias stands for (followed to the end of a chain), or the name itself. */
    public ResourceLocation mcc$dealias(ResourceLocation name) {
        ResourceLocation n = name;
        for (int i = 0; i < 16 && n != null && aliases.containsKey(n); i++) n = aliases.get(n);
        return n;
    }

    /** Records the entry that a new registration under the same name replaces (1.12's overrides). */
    protected void mcc$overridden(ResourceLocation name, V old) {
        if (name != null && old != null) overrides.put(name, old);
    }

    /** A write to one of the tables: registers the entry under the name (it keeps a name it already has). */
    private static <V extends IForgeRegistryEntry<V>> void mcc$put(ForgeRegistry<V> r, ResourceLocation name, V value) {
        if (value == null) return;
        try {
            if (value.getRegistryName() == null && name != null) value.setRegistryName(name);
            if (!r.containsValue(value)) r.register(value);
        } catch (RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Registries").warn("A mod's write to a registry table was refused: {}", e.toString());
        }
    }

    private static <V extends IForgeRegistryEntry<V>> void mcc$remove(ForgeRegistry<V> r, ResourceLocation name) {
        if (name == null) return;
        try {
            r.remove(name);
        } catch (RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Registries").warn("A mod's removal from a registry table was refused: {}", e.toString());
        }
    }

    private static <V extends IForgeRegistryEntry<V>> com.google.common.collect.BiMap<Integer, V> mcc$idTable(ForgeRegistry<V> r) {
        com.google.common.collect.BiMap<Integer, V> out = com.google.common.collect.HashBiMap.create();
        for (V v : r.getValues()) {
            int id = r.getID(v);
            if (id >= 0 && !out.containsValue(v)) out.forcePut(id, v);
        }
        return out;
    }

    private static <V extends IForgeRegistryEntry<V>> com.google.common.collect.BiMap<ResourceLocation, V> mcc$nameTable(ForgeRegistry<V> r) {
        com.google.common.collect.BiMap<ResourceLocation, V> out = com.google.common.collect.HashBiMap.create();
        for (var e : r.getEntries()) if (e.getKey() != null && e.getValue() != null && !out.containsValue(e.getValue())) out.forcePut(e.getKey(), e.getValue());
        return out;
    }

    public static <V extends IForgeRegistryEntry<V>> com.google.common.collect.BiMap<Integer, V> mcc$get$ids(ForgeRegistry<V> r) {
        return dev.modding.legacyconnector.core.LiveMaps.biMap(() -> mcc$idTable(r), (id, v) -> mcc$put(r, null, v), id -> {
            V v = r.getValue(id);
            if (v != null) mcc$remove(r, v.getRegistryName());
        });
    }

    public static <V extends IForgeRegistryEntry<V>> com.google.common.collect.BiMap<ResourceLocation, V> mcc$get$names(ForgeRegistry<V> r) {
        return dev.modding.legacyconnector.core.LiveMaps.biMap(() -> mcc$nameTable(r), (name, v) -> mcc$put(r, name, v), name -> mcc$remove(r, name));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static <V extends IForgeRegistryEntry<V>> com.google.common.collect.BiMap<Object, V> mcc$get$owners(ForgeRegistry<V> r) {
        return dev.modding.legacyconnector.core.LiveMaps.<Object, V>biMap(() -> (com.google.common.collect.BiMap) mcc$nameTable(r),
                (owner, v) -> mcc$put(r, owner instanceof ResourceLocation name ? name : null, v),
                owner -> { if (owner instanceof ResourceLocation name) mcc$remove(r, name); });
    }

    public static <V extends IForgeRegistryEntry<V>> java.util.Map<ResourceLocation, ?> mcc$get$slaves(ForgeRegistry<V> r) {
        synchronized (IForgeRegistryInternal.SLAVE_MAPS) {
            return IForgeRegistryInternal.SLAVE_MAPS.computeIfAbsent(r, k -> new java.util.HashMap<>());
        }
    }

    public int getMaxId() {
        return getValues().size();
    }
}
