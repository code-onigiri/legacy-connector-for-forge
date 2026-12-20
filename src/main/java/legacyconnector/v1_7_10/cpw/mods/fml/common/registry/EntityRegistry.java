package legacyconnector.v1_7_10.cpw.mods.fml.common.registry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.entity.EnumCreatureType;
import legacyconnector.v1_7_10.net.minecraft.world.biome.BiomeGenBase;
import dev.modding.legacyconnector.v1_7_10.entity.LegacyHosts;

/** Legacy entity registration: each registered class becomes a modern entity type run by a host. */
public class EntityRegistry {
    private static final EntityRegistry INSTANCE = new EntityRegistry();
    private static final List<Spawn> SPAWNS = Collections.synchronizedList(new ArrayList<>());
    private static int nextGlobalId = 300;

    /** A natural spawn entry ({@code addSpawn}). */
    public record Spawn(Class<?> entityClass, int weight, int min, int max, EnumCreatureType type, List<BiomeGenBase> biomes) {}

    public static EntityRegistry instance() {
        return INSTANCE;
    }

    /**
     * The mod registering: the one whose lifecycle runs now, else the mod the entity class comes from (a registration from a static initializer,
     * another thread or a late callback), so the type is named after that mod and not the layer.
     */
    private static dev.modding.legacyconnector.core.LegacyModRecord registering(Class<?> entityClass) {
        var c = dev.modding.legacyconnector.v1_7_10.LegacyModContainer1710.active();
        return c != null ? c.record() : LegacyHosts.ownerOf(entityClass);
    }

    private static String activeModId(Class<?> entityClass) {
        var r = registering(entityClass);
        return r == null ? "legacyconnector" : r.modernId;
    }

    private static String activeLegacyModId(Class<?> entityClass) {
        var r = registering(entityClass);
        return r == null ? null : r.legacyId;
    }

    public static void registerModEntity(Class<?> entityClass, String entityName, int id, Object mod, int trackingRange,
            int updateFrequency, boolean sendsVelocityUpdates) {
        String legacyMod = activeLegacyModId(entityClass);
        // FML names mod entities "<legacy mod id>.<name>" (their translation key is entity.<that>.name).
        String legacyName = legacyMod == null ? entityName : legacyMod + "." + entityName;
        LegacyHosts.register(entityClass, entityName, activeModId(entityClass), legacyName, trackingRange, updateFrequency, sendsVelocityUpdates);
        // FML recorded mod entities in EntityList's name tables (not its id tables), but refused a class the tables already named
        // (a vanilla class, or one registered before): renaming it left the vanilla name without its id, and code that maps
        // getStringFromID back through stringToIDMapping got null (spawner lists sorted by entity id).
        if (!legacyconnector.v1_7_10.net.minecraft.entity.EntityList.classToStringMapping.containsKey(entityClass)) {
            legacyconnector.v1_7_10.net.minecraft.entity.EntityList.stringToClassMapping.put(legacyName, entityClass);
            legacyconnector.v1_7_10.net.minecraft.entity.EntityList.classToStringMapping.put(entityClass, legacyName);
        }
        legacyconnector.v1_7_10.net.minecraft.entity.EntityList.mcc$registered(entityClass);
        REGISTRATIONS.put(entityClass, new EntityRegistration(entityClass, entityName, id, mod, trackingRange, updateFrequency, sendsVelocityUpdates));
    }

    private static final java.util.Map<Class<?>, EntityRegistration> REGISTRATIONS = new java.util.concurrent.ConcurrentHashMap<>();

    // FML's registration tables, as phantom fields of the singleton (mods read and edit them by reflection): live views of REGISTRATIONS
    @Deprecated private com.google.common.collect.BiMap<Class<?>, EntityRegistration> entityClassRegistrations;
    @Deprecated private com.google.common.collect.ListMultimap<legacyconnector.v1_7_10.cpw.mods.fml.common.ModContainer, EntityRegistration> entityRegistrations;
    @Deprecated private java.util.Map<String, legacyconnector.v1_7_10.cpw.mods.fml.common.ModContainer> entityNames;

    /** Names reserved through the entityNames table without a registration (FML used the table to refuse duplicate names). */
    private static final java.util.Map<String, legacyconnector.v1_7_10.cpw.mods.fml.common.ModContainer> MCC$RESERVED_NAMES = new java.util.concurrent.ConcurrentHashMap<>();

    public static com.google.common.collect.BiMap<Class<?>, EntityRegistration> mcc$get$entityClassRegistrations(EntityRegistry r) {
        return dev.modding.legacyconnector.core.LiveMaps.biMap(() -> com.google.common.collect.HashBiMap.create(REGISTRATIONS), (cls, reg) -> {
            if (cls != null && reg != null) REGISTRATIONS.put(cls, reg);
        }, REGISTRATIONS::remove);
    }

    public static com.google.common.collect.ListMultimap<legacyconnector.v1_7_10.cpw.mods.fml.common.ModContainer, EntityRegistration> mcc$get$entityRegistrations(EntityRegistry r) {
        return new com.google.common.collect.ForwardingListMultimap<>() {
            @Override
            protected com.google.common.collect.ListMultimap<legacyconnector.v1_7_10.cpw.mods.fml.common.ModContainer, EntityRegistration> delegate() {
                com.google.common.collect.ListMultimap<legacyconnector.v1_7_10.cpw.mods.fml.common.ModContainer, EntityRegistration> out = com.google.common.collect.ArrayListMultimap.create();
                for (EntityRegistration reg : REGISTRATIONS.values()) if (reg.getContainer() != null) out.put(reg.getContainer(), reg);
                return out;
            }

            @Override
            public boolean put(legacyconnector.v1_7_10.cpw.mods.fml.common.ModContainer mod, EntityRegistration reg) {
                if (reg == null || reg.getEntityClass() == null) return false;
                return REGISTRATIONS.put(reg.getEntityClass(), reg) != reg;
            }

            @Override
            public boolean remove(Object mod, Object reg) {
                return reg instanceof EntityRegistration er && er.getEntityClass() != null && REGISTRATIONS.remove(er.getEntityClass(), er);
            }
        };
    }

    public static java.util.Map<String, legacyconnector.v1_7_10.cpw.mods.fml.common.ModContainer> mcc$get$entityNames(EntityRegistry r) {
        return dev.modding.legacyconnector.core.LiveMaps.map(() -> {
            java.util.Map<String, legacyconnector.v1_7_10.cpw.mods.fml.common.ModContainer> out = new java.util.HashMap<>(MCC$RESERVED_NAMES);
            for (EntityRegistration reg : REGISTRATIONS.values()) if (reg.getEntityName() != null) out.put(reg.getEntityName(), reg.getContainer());
            return out;
        }, (name, mod) -> {
            if (name != null && mod != null) MCC$RESERVED_NAMES.put(name, mod);
        }, name -> {
            MCC$RESERVED_NAMES.remove(name);
            REGISTRATIONS.values().removeIf(reg -> name.equals(reg.getEntityName()));
        });
    }

    /** What a mod passed to {@link #registerModEntity}. */
    public static class EntityRegistration {
        private final Class<?> entityClass;
        private final String entityName;
        private final int modEntityId;
        private final Object mod;
        private final int trackingRange;
        private final int updateFrequency;
        private final boolean sendsVelocityUpdates;

        EntityRegistration(Class<?> entityClass, String entityName, int id, Object mod, int trackingRange, int updateFrequency, boolean velocity) {
            this.entityClass = entityClass;
            this.entityName = entityName;
            this.modEntityId = id;
            this.mod = mod;
            this.trackingRange = trackingRange;
            this.updateFrequency = updateFrequency;
            this.sendsVelocityUpdates = velocity;
        }

        public Class<?> getEntityClass() {
            return entityClass;
        }

        public String getEntityName() {
            return entityName;
        }

        public int getModEntityId() {
            return modEntityId;
        }

        /** The mod that registered the entity (1.7.10 kept its container; the registration remembers the mod object it was given). */
        public legacyconnector.v1_7_10.cpw.mods.fml.common.ModContainer getContainer() {
            return mod instanceof legacyconnector.v1_7_10.cpw.mods.fml.common.ModContainer c ? c
                    : legacyconnector.v1_7_10.cpw.mods.fml.common.FMLCommonHandler.instance().findContainerFor(mod);
        }

        public int getTrackingRange() {
            return trackingRange;
        }

        public int getUpdateFrequency() {
            return updateFrequency;
        }

        /** True when the entity is tracked by the vanilla rules (a mod without its own spawn packet): every layer entity is. */
        public boolean usesVanillaSpawning() {
            return true;
        }

        public boolean sendsVelocityUpdates() {
            return sendsVelocityUpdates;
        }
    }

    public EntityRegistration lookupModSpawn(Class<?> entityClass, boolean keyByEntityClass) {
        return REGISTRATIONS.get(entityClass);
    }

    /** The registration a mod made with the given mod entity id. */
    public EntityRegistration lookupModSpawn(legacyconnector.v1_7_10.cpw.mods.fml.common.ModContainer mod, int modEntityId) {
        for (EntityRegistration r : REGISTRATIONS.values()) {
            if (r.getModEntityId() == modEntityId && (mod == null || r.mod == null || r.mod == mod || r.mod.equals(mod.getMod()))) {
                return r;
            }
        }
        return null;
    }

    public static void registerGlobalEntityID(Class<?> entityClass, String entityName, int id) {
        boolean fresh = LegacyHosts.info(entityClass) == null;
        LegacyHosts.register(entityClass, entityName, activeModId(entityClass), 80, 3, true);
        if (fresh) LegacyHosts.markDefaultTracking(entityClass);
        legacyconnector.v1_7_10.net.minecraft.entity.EntityList.addMapping(entityClass, entityName, id);
    }

    public static void registerGlobalEntityID(Class<?> entityClass, String entityName, int id, int backgroundEggColour, int foregroundEggColour) {
        boolean fresh = LegacyHosts.info(entityClass) == null;
        LegacyHosts.register(entityClass, entityName, activeModId(entityClass), 80, 3, true);
        if (fresh) LegacyHosts.markDefaultTracking(entityClass);
        // The egg is created by EntityList when the egg info is recorded.
        legacyconnector.v1_7_10.net.minecraft.entity.EntityList.addMapping(entityClass, entityName, id, backgroundEggColour, foregroundEggColour);
    }

    public static synchronized int findGlobalUniqueEntityId() {
        return nextGlobalId++;
    }

    public static void addSpawn(Class<?> entityClass, int weightedProb, int min, int max, EnumCreatureType typeOfCreature, BiomeGenBase... biomes) {
        if (entityClass == null || typeOfCreature == null || biomes == null) return;
        List<BiomeGenBase> list = new ArrayList<>();
        for (BiomeGenBase b : biomes) if (b != null) list.add(b);
        SPAWNS.add(new Spawn(entityClass, weightedProb, min, max, typeOfCreature, list));
    }

    /** {@code addSpawn} by the entity's registered name. */
    public static void addSpawn(String entityName, int weightedProb, int min, int max, EnumCreatureType typeOfCreature, BiomeGenBase... biomes) {
        Class<?> cls = legacyconnector.v1_7_10.net.minecraft.entity.EntityList.stringToClassMapping.get(entityName);
        if (cls != null) addSpawn(cls, weightedProb, min, max, typeOfCreature, biomes);
    }

    public static void removeSpawn(String entityName, EnumCreatureType typeOfCreature, BiomeGenBase... biomes) {
        Class<?> cls = legacyconnector.v1_7_10.net.minecraft.entity.EntityList.stringToClassMapping.get(entityName);
        if (cls != null) removeSpawn(cls, typeOfCreature, biomes);
    }

    /** FML's hook that lets the tracker decide for a mod entity: the modern tracker handles every entity, so mods never get to take over. */
    public boolean tryTrackingEntity(legacyconnector.v1_7_10.net.minecraft.entity.EntityTracker tracker,
            legacyconnector.v1_7_10.net.minecraft.entity.Entity entity) {
        return false;
    }

    public static void removeSpawn(Class<?> entityClass, EnumCreatureType typeOfCreature, BiomeGenBase... biomes) {
        SPAWNS.removeIf(s -> s.entityClass() == entityClass && s.type() == typeOfCreature);
    }

    public static List<Spawn> mcc$spawns() {
        synchronized (SPAWNS) {
            return List.copyOf(SPAWNS);
        }
    }
}
