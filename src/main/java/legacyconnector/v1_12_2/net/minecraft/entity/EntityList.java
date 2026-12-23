package legacyconnector.v1_12_2.net.minecraft.entity;

import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.EntityEntry;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.ForgeRegistries;

/** Entity names: registered entries by class, vanilla entity classes by their class name ("EntityCow" is "minecraft:cow"). */
public class EntityList {
    /**
     * Spawn egg colours by entity name (filled when an entry gets its egg). Mods of older versions write it with their own keys: 1.8 by the
     * numeric global entity id ({@code entityEggs.put(id, new EntityEggInfo(id, a, b))}, right after {@code registerGlobalEntityID} and before
     * {@code registerModEntity}), 1.9 and 1.10 by the entity's string name. Such a key becomes the entity's registry name (see {@link EggMap}).
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static final java.util.Map<ResourceLocation, EntityEggInfo> ENTITY_EGGS = (java.util.Map) new EggMap();

    /**
     * The egg map. A ResourceLocation key is used as is. An Integer key (1.8) is the id {@code EntityRegistry.registerGlobalEntityID} gave a class:
     * the entry waits until that class has a registry name (registerModEntity usually comes after the egg) and is moved under it on the next
     * read or registration. A String key (1.9, 1.10) is {@code modid:name}, {@code modid.name} or a name of the active mod. 1.12 code reading
     * the map only ever sees ResourceLocation keys.
     */
    @SuppressWarnings({"unchecked", "rawtypes", "serial"})
    static final class EggMap extends java.util.concurrent.ConcurrentHashMap {
        private final java.util.Map<Integer, EntityEggInfo> pending = new java.util.concurrent.ConcurrentHashMap<>();

        /** Moves the waiting 1.8 entries whose class has a registry name now. */
        void resolvePending() {
            if (pending.isEmpty()) return;
            for (var it = pending.entrySet().iterator(); it.hasNext(); ) {
                var e = it.next();
                ResourceLocation key = legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.EntityRegistry.mcc$globalKey(e.getKey());
                if (key == null) continue;
                it.remove();
                EntityEggInfo info = e.getValue();
                if (!key.equals(info.spawnedID)) info = new EntityEggInfo(key, info.primaryColor, info.secondaryColor);
                putEgg(key, info);
            }
        }

        private static ResourceLocation stringKey(String name) {
            if (name.indexOf(':') >= 0) return new ResourceLocation(name.toLowerCase(java.util.Locale.ROOT));
            int dot = name.indexOf('.');
            String ns = dot > 0 ? name.substring(0, dot) : legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistryEntry.Impl.mcc$activeModId();
            String path = dot > 0 ? name.substring(dot + 1) : name;
            return new ResourceLocation(ns.toLowerCase(java.util.Locale.ROOT), path.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_"));
        }

        /** The ResourceLocation a key stands for, or null for a 1.8 id whose class has no name yet. */
        private ResourceLocation key(Object key) {
            if (key instanceof Integer id) return legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.EntityRegistry.mcc$globalKey(id);
            if (key instanceof String name) return stringKey(name);
            return key instanceof ResourceLocation r ? r : null;
        }

        private EntityEggInfo putEgg(ResourceLocation key, EntityEggInfo value) {
            EntityEggInfo old = (EntityEggInfo) super.put(key, value);
            // mods that add an egg straight to the map (not through EntityRegistry) still get a modern spawn egg item
            try {
                dev.modding.legacyconnector.v1_12_2.entity.Hosts1122.eggAdded(key, value);
            } catch (RuntimeException | LinkageError e) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Entities").warn("Could not make the spawn egg of {}: {}", key, e.toString());
            }
            return old;
        }

        @Override
        public Object put(Object rawKey, Object rawValue) {
            EntityEggInfo value = (EntityEggInfo) rawValue;
            ResourceLocation key = key(rawKey);
            if (key == null) {
                if (rawKey instanceof Integer id) return pending.put(id, value);
                return null;
            }
            if (rawKey instanceof Integer && !key.equals(value.spawnedID)) value = new EntityEggInfo(key, value.primaryColor, value.secondaryColor);
            return putEgg(key, value);
        }

        @Override
        public Object get(Object key) {
            resolvePending();
            if (key instanceof Integer id && pending.containsKey(id)) return pending.get(id);
            ResourceLocation k = key(key);
            return k == null ? null : super.get(k);
        }

        @Override
        public boolean containsKey(Object key) {
            return get(key) != null;
        }

        @Override
        public Object remove(Object key) {
            if (key instanceof Integer id && pending.containsKey(id)) return pending.remove(id);
            ResourceLocation k = key(key);
            return k == null ? null : super.remove(k);
        }

        @Override
        public int size() {
            resolvePending();
            return super.size() + pending.size();
        }

        @Override
        public boolean isEmpty() {
            return size() == 0;
        }

        @Override
        public java.util.Set entrySet() {
            resolvePending();
            return super.entrySet();
        }

        @Override
        public KeySetView keySet() {
            resolvePending();
            return super.keySet();
        }

        @Override
        public java.util.Collection values() {
            resolvePending();
            return super.values();
        }

        @Override
        public void forEach(java.util.function.BiConsumer action) {
            resolvePending();
            super.forEach(action);
        }
    }

    /** Registration of an entity: 1.8 eggs keyed by its global id move under its name now (see {@link EggMap}). */
    public static void mcc$entityRegistered() {
        ((EggMap) (Object) ENTITY_EGGS).resolvePending();
    }

    /** A spawn egg's entity and colours. */
    public static class EntityEggInfo {
        public final ResourceLocation spawnedID;
        public final int primaryColor;
        public final int secondaryColor;
        /** The statistics of killing this kind of entity and of being killed by it. */
        public final legacyconnector.v1_12_2.net.minecraft.stats.StatBase killEntityStat;
        public final legacyconnector.v1_12_2.net.minecraft.stats.StatBase entityKilledByStat;

        /** The 1.9 and 1.10 constructor: the entity's registered string name (the active mod's namespace when it has none). */
        public EntityEggInfo(String id, int primaryColor, int secondaryColor) {
            this(id != null && id.indexOf(':') >= 0 ? new ResourceLocation(id)
                    : new ResourceLocation(legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistryEntry.Impl.mcc$activeModId(), String.valueOf(id).toLowerCase(java.util.Locale.ROOT)), primaryColor, secondaryColor);
        }

        /** The 1.8 constructor: the numeric id {@code EntityRegistry.registerGlobalEntityID} gave the entity (its name, or a guess from it until registered). */
        public EntityEggInfo(int id, int primaryColor, int secondaryColor) {
            this(legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.EntityRegistry.mcc$globalGuess(id), primaryColor, secondaryColor);
        }

        public EntityEggInfo(ResourceLocation id, int primaryColor, int secondaryColor) {
            this.spawnedID = id;
            this.primaryColor = primaryColor;
            this.secondaryColor = secondaryColor;
            String name = id == null ? "unknown" : id.getPath();
            var entityName = new legacyconnector.v1_12_2.net.minecraft.util.text.TextComponentTranslation("entity." + name + ".name");
            this.killEntityStat = new legacyconnector.v1_12_2.net.minecraft.stats.StatBase("stat.killEntity." + name,
                    new legacyconnector.v1_12_2.net.minecraft.util.text.TextComponentTranslation("stat.entityKill", entityName));
            this.entityKilledByStat = new legacyconnector.v1_12_2.net.minecraft.stats.StatBase("stat.entityKilledBy." + name,
                    new legacyconnector.v1_12_2.net.minecraft.util.text.TextComponentTranslation("stat.entityKilledBy", entityName));
        }
    }

    /** Answers of {@link #getKey(Class)} for the registry state they were computed from (its snapshot list changes with every registration). */
    private static final java.util.concurrent.ConcurrentHashMap<Class<?>, java.util.Optional<ResourceLocation>> KEYS = new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile java.util.List<?> keysFor;

    public static ResourceLocation getKey(Class<? extends Entity> cls) {
        var values = ForgeRegistries.ENTITIES.getValues();
        if (values != keysFor) { // the registry changed (or first use)
            KEYS.clear();
            keysFor = values;
        }
        var hit = KEYS.get(cls);
        if (hit == null) {
            hit = java.util.Optional.ofNullable(computeKey(cls, values));
            KEYS.put(cls, hit);
        }
        return hit.orElse(null);
    }

    static EntityEntry findClassEntry(Class<? extends Entity> cls, java.util.List<EntityEntry> values) {
        // Prefer a mod's explicit registration if it uses the same class as a vanilla entry.
        for (EntityEntry e : values) {
            if (e.getEntityClass() == cls && !"minecraft".equals(e.getRegistryName().getNamespace())) return e;
        }
        for (EntityEntry e : values) {
            // Several vanilla entries without concrete shims share EntityLiving or Entity. Those
            // are not unique reverse keys and must not pick the first arbitrary vanilla id.
            if (e.getEntityClass() == cls && e.mcc$hasConcreteVanillaClass()
                    && "minecraft".equals(e.getRegistryName().getNamespace())) return e;
        }
        return null;
    }

    static ResourceLocation computeKey(Class<? extends Entity> cls, java.util.List<EntityEntry> values) {
        EntityEntry registered = findClassEntry(cls, values);
        if (registered != null) return registered.getRegistryName();
        String n = cls.getSimpleName();
        if (n.startsWith("Entity")) n = n.substring("Entity".length());
        return n.isEmpty() ? null : new ResourceLocation("minecraft", n.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(java.util.Locale.ROOT));
    }

    public static ResourceLocation getKey(Entity entity) {
        return getKey(entity.getClass());
    }

    public static String getEntityString(Entity entity) {
        ResourceLocation key = getKey(entity);
        return key == null ? null : key.toString();
    }

    public static Class<? extends Entity> getClass(ResourceLocation name) {
        EntityEntry e = ForgeRegistries.ENTITIES.getValue(name);
        return e == null ? null : e.getEntityClass();
    }

    public static java.util.Set<ResourceLocation> getEntityNameList() {
        return ForgeRegistries.ENTITIES.getKeys();
    }

    public static boolean isRegistered(ResourceLocation name) {
        return name != null && ForgeRegistries.ENTITIES.containsKey(name);
    }

    public static String getTranslationName(ResourceLocation name) {
        EntityEntry e = name == null ? null : ForgeRegistries.ENTITIES.getValue(name);
        return e == null ? null : e.getName();
    }

    // ------------------------------------------------------------------ creating entities by name, id and NBT (area E, 1.12.2)

    /** 1.12 vanilla entity names the 1.13+ renames changed (legacy -> modern). */
    private static final java.util.Map<String, String> RENAMES = java.util.Map.ofEntries(java.util.Map.entry("zombie_pigman", "zombified_piglin"),
            java.util.Map.entry("snowman", "snow_golem"), java.util.Map.entry("villager_golem", "iron_golem"),
            java.util.Map.entry("commandblock_minecart", "command_block_minecart"), java.util.Map.entry("xp_orb", "experience_orb"),
            java.util.Map.entry("xp_bottle", "experience_bottle"), java.util.Map.entry("ender_crystal", "end_crystal"),
            java.util.Map.entry("evocation_illager", "evoker"), java.util.Map.entry("vindication_illager", "vindicator"),
            java.util.Map.entry("illusion_illager", "illusioner"), java.util.Map.entry("evocation_fangs", "evoker_fangs"),
            java.util.Map.entry("fireworks_rocket", "firework_rocket"), java.util.Map.entry("eye_of_ender_signal", "eye_of_ender"));

    /** The modern path of a 1.12 vanilla entity name ({@code zombie_pigman} is {@code zombified_piglin}); the name itself when it was not renamed. */
    public static String modernVanillaPath(String path) {
        return RENAMES.getOrDefault(path, path);
    }

    /**
     * A new entity of a registered name, not yet spawned: a mod entity through its modern type (its host constructs the legacy object),
     * a vanilla one as a view of a new modern entity. Null for unknown names or without a real world.
     */
    public static Entity createEntityByIDFromName(ResourceLocation name, legacyconnector.v1_12_2.net.minecraft.world.World world) {
        if (name == null || world == null || world.mcc$level() == null) return null;
        var level = world.mcc$level();
        EntityEntry entry = ForgeRegistries.ENTITIES.getValue(name);
        if (entry != null && !"minecraft".equals(name.getNamespace())) {
            var info = dev.modding.legacyconnector.v1_12_2.entity.Hosts1122.info(entry.getEntityClass());
            if (info != null) {
                var modern = info.type().create(level);
                return modern == null ? null : dev.modding.legacyconnector.v1_12_2.bridge.EntityBridge1122.wrap(modern);
            }
            try {
                return entry.newInstance(world);
            } catch (RuntimeException | LinkageError e) {
                return null;
            }
        }
        var type = mcc$modernType(name);
        var modern = type == null ? null : type.create(level);
        return modern == null ? null : dev.modding.legacyconnector.v1_12_2.bridge.EntityBridge1122.wrap(modern);
    }

    /**
     * A new entity of a class (not yet spawned): through its registered name when it has one (mod entities get their modern host),
     * otherwise its {@code (World)} constructor. Null when neither works.
     */
    public static Entity newEntity(Class<? extends Entity> clazz, legacyconnector.v1_12_2.net.minecraft.world.World world) {
        if (clazz == null) return null;
        for (EntityEntry e : ForgeRegistries.ENTITIES.getValues()) {
            if (e.getEntityClass() == clazz && !"minecraft".equals(e.getRegistryName().getNamespace())) return createEntityByIDFromName(e.getRegistryName(), world);
        }
        try {
            var ctor = clazz.getConstructor(legacyconnector.v1_12_2.net.minecraft.world.World.class);
            return ctor.newInstance(world);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** The modern type of a vanilla 1.12 entity name (renamed ids included), or null. */
    public static net.minecraft.world.entity.EntityType<?> mcc$modernType(ResourceLocation name) {
        if (name == null) return null;
        String path = RENAMES.getOrDefault(name.getPath(), name.getPath());
        var id = net.minecraft.resources.ResourceLocation.tryBuild(name.getNamespace(), path);
        return id == null ? null : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
    }

    /** An entity made from its saved NBT ({@code id} names the type), with the rest of the tag read into it. */
    public static Entity createEntityFromNBT(legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound tag, legacyconnector.v1_12_2.net.minecraft.world.World world) {
        if (tag == null) return null;
        Entity entity = createEntityByIDFromName(new ResourceLocation(tag.getString("id")), world);
        if (entity == null) return null;
        try {
            entity.readFromNBT(tag);
        } catch (RuntimeException | LinkageError e) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Entities").warn("Entity {} failed to read its NBT: {}", tag.getString("id"), e.toString());
            return null;
        }
        return entity;
    }

    /** By the numeric id of its registry entry. */
    public static Entity createEntityByID(int id, legacyconnector.v1_12_2.net.minecraft.world.World world) {
        EntityEntry e = dev.modding.legacyconnector.v1_12_2.bridge.Registries1122.ENTITIES.getValue(id);
        return e == null ? null : createEntityByIDFromName(e.getRegistryName(), world);
    }

    /** The numeric id of the class's registry entry, or -1. */
    public static int getID(Class<? extends Entity> cls) {
        EntityEntry entry = findClassEntry(cls, ForgeRegistries.ENTITIES.getValues());
        return entry == null ? -1 : dev.modding.legacyconnector.v1_12_2.bridge.Registries1122.ENTITIES.getID(entry);
    }

    public static Class<? extends Entity> getClassFromID(int id) {
        EntityEntry e = dev.modding.legacyconnector.v1_12_2.bridge.Registries1122.ENTITIES.getValue(id);
        return e == null ? null : e.getEntityClass();
    }

    /** The class of a name ("minecraft:pig" or an old bare name such as "Pig"). */
    public static Class<? extends Entity> getClassFromName(String name) {
        if (name == null || name.isEmpty()) return null;
        String n = name.indexOf(':') < 0 && !name.equals(name.toLowerCase(java.util.Locale.ROOT))
                ? name.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(java.util.Locale.ROOT) : name;
        return getClass(new ResourceLocation(n));
    }

    /** Forge: whether the entity is registered under that name. */
    public static boolean isMatchingName(Entity entity, ResourceLocation name) {
        return entity != null && name != null && name.equals(getKey(entity));
    }

    /** 1.8: the name of a numeric entity id. */
    public static String getStringFromID(int id) {
        Class<? extends Entity> cls = getClassFromID(id);
        ResourceLocation key = cls == null ? null : getKey(cls);
        return key == null ? null : getTranslationName(key);
    }

    // ------------------------------------------------------------------ by old name (1.8 to 1.10)

    /** The numeric id of an old name; an unknown one gave the pig's. */
    public static int getIDFromString(String name) {
        Class<? extends Entity> cls = getClassFromName(name);
        int id = cls == null ? -1 : getID(cls);
        return id < 0 ? 90 : id;
    }

    public static int getEntityID(Entity entity) {
        return entity == null ? 0 : Math.max(0, getID(entity.getClass()));
    }

    public static boolean isRegistered(String name) {
        return getClassFromName(name) != null;
    }

    public static Entity createEntityByIDFromName(String name, legacyconnector.v1_12_2.net.minecraft.world.World world) {
        Class<? extends Entity> cls = getClassFromName(name);
        return cls == null ? null : newEntity(cls, world);
    }
}
