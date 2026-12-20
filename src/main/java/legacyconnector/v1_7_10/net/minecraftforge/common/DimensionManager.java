package legacyconnector.v1_7_10.net.minecraftforge.common;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import legacyconnector.v1_7_10.net.minecraft.world.WorldProvider;
import legacyconnector.v1_7_10.net.minecraft.world.WorldServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.server.ServerLifecycleHooks;

/**
 * Forge's dimension registry. Provider types and dimension ids that mods register are recorded (mods probe for free
 * ids and loop until registration succeeds); the vanilla dimensions 0, -1 and 1 are the running server's levels.
 * Mod dimensions registered during loading are data pack dimensions; those registered later get a level on first use
 * ({@code initDimension}, {@code worldServerForDimension}; see RuntimeDimensions).
 */
public class DimensionManager {
    /** FML's name and type (HEE reads the table by reflection to verify its End provider replaced the vanilla one). */
    private static final java.util.Hashtable<Integer, Class<?>> providers = new java.util.Hashtable<>();
    private static final Map<Integer, Boolean> SPAWN_LOADED = new ConcurrentHashMap<>();
    /** FML's dimension id to provider type table. */
    public static final java.util.Hashtable<Integer, Integer> dimensions = new java.util.Hashtable<>();
    private static final Map<Integer, Integer> DIMENSIONS = dimensions;
    /** Ids the world's save recorded as used (Forge keeps them so ids of removed dimensions are not handed out again). */
    private static final java.util.BitSet dimensionMap = new java.util.BitSet();

    static {
        providers.put(0, WorldProvider.class);
        providers.put(-1, WorldProvider.class);
        providers.put(1, WorldProvider.class);
        DIMENSIONS.put(0, 0);
        DIMENSIONS.put(-1, -1);
        DIMENSIONS.put(1, 1);
    }

    /** Dimension (or provider type) id -> legacy id of the mod that registered it (the active mod then), for dimension names. */
    private static final Map<Integer, String> OWNERS = new ConcurrentHashMap<>();

    private static void mcc$recordOwner(int id) {
        String owner = mcc$registeringMod();
        if (owner != null) OWNERS.putIfAbsent(id, owner);
    }

    /** The mod registering now: the active mod container, else the nearest legacy mod on the stack (registrations when the server starts). */
    private static String mcc$registeringMod() {
        try {
            var active = legacyconnector.v1_7_10.cpw.mods.fml.common.Loader.instance().activeModContainer();
            if (active != null && active.getModId() != null) return active.getModId();
        } catch (RuntimeException | LinkageError e) {
            // none active
        }
        return dev.modding.legacyconnector.v1_7_10.dimension.DimensionIds.callerMod();
    }

    /** The internal id of a dimension id a mod passed (see DimensionIds: only an id two mods registered depends on the caller). */
    public static int mcc$resolve(int dim) {
        return dev.modding.legacyconnector.v1_7_10.dimension.DimensionIds.DIMENSIONS.resolve(dim, null);
    }

    /** The id mods see for an internal dimension id. */
    public static int mcc$legacyId(int internal) {
        return dev.modding.legacyconnector.v1_7_10.dimension.DimensionIds.DIMENSIONS.legacyOf(internal);
    }

    /** True if internal dimension id {@code internal} is registered (the layer's own question, no caller view). */
    public static boolean mcc$registered(int internal) {
        synchronized (DIMENSIONS) {
            return DIMENSIONS.containsKey(internal);
        }
    }

    /**
     * The legacy id of the mod that registered dimension {@code id} (or its provider type): the mod active while it registered it, else the
     * mod whose jar holds the provider class; null if neither is known.
     */
    public static String mcc$owner(int id) {
        String owner = OWNERS.get(id);
        if (owner != null) return owner;
        Integer type;
        synchronized (DIMENSIONS) {
            type = DIMENSIONS.get(id);
        }
        if (type != null && OWNERS.containsKey(type)) return OWNERS.get(type);
        Class<?> provider = mcc$modDimensions().get(id);
        if (provider == null) return null;
        try {
            for (var record : dev.modding.legacyconnector.core.LegacyMods.all()) {
                Class<?> main = record.mainClass;
                if (main == null) continue;
                boolean same = provider.getModule().isNamed() ? main.getModule() == provider.getModule() : main.getClassLoader() == provider.getClassLoader();
                if (same) {
                    OWNERS.putIfAbsent(id, record.legacyId);
                    return record.legacyId;
                }
            }
        } catch (RuntimeException | LinkageError e) {
            // unknown
        }
        return null;
    }

    public static boolean registerProviderType(int id, Class<?> provider, boolean keepLoaded) {
        // the provider class tells whose type it is; a type id another mod holds becomes a hidden one (DimensionIds)
        String owner = dev.modding.legacyconnector.v1_7_10.dimension.DimensionIds.ownerOf(provider);
        if (owner == null) owner = mcc$registeringMod();
        int internal = id;
        synchronized (DIMENSIONS) {
            Class<?> held = providers.get(id);
            if (held != null) {
                String holder = mcc$owner(id);
                if (owner == null || holder == null || owner.equalsIgnoreCase(holder) || dev.modding.legacyconnector.v1_7_10.dimension.DimensionIds.TYPES.holds(id, owner)) return false;
                internal = dev.modding.legacyconnector.v1_7_10.dimension.DimensionIds.TYPES.hide(id, owner, providers::containsKey);
            } else {
                dev.modding.legacyconnector.v1_7_10.dimension.DimensionIds.TYPES.first(id, owner);
            }
            providers.put(internal, provider);
        }
        if (owner != null) OWNERS.putIfAbsent(internal, owner);
        else mcc$recordOwner(internal);
        SPAWN_LOADED.put(internal, keepLoaded);
        return true;
    }

    public static int[] unregisterProviderType(int providerId) {
        providerId = dev.modding.legacyconnector.v1_7_10.dimension.DimensionIds.TYPES.resolve(providerId, null);
        providers.remove(providerId);
        // Forge only reports the dimensions of the type; they stay registered. Mods that replace a provider (the overworld's,
        // type 0) unregister the type and register their own under the same id, and removing the dimensions unregistered
        // the overworld (Mystcraft then took its home dimension for dead and failed every login).
        List<Integer> dims = new ArrayList<>();
        synchronized (DIMENSIONS) {
            for (var e : DIMENSIONS.entrySet()) if (e.getValue() == providerId) dims.add(mcc$legacyId(e.getKey()));
        }
        return dims.stream().mapToInt(Integer::intValue).toArray();
    }

    /**
     * Reads the used dimension ids a world's save recorded ({@code DimensionArray}: one bit per id), or, with no data, those registered now.
     * The ids stay reserved for {@link #getNextFreeDimId}.
     */
    public static void loadDimensionDataMap(legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound compound) {
        dimensionMap.clear();
        if (compound == null) {
            synchronized (DIMENSIONS) {
                for (int id : DIMENSIONS.keySet()) if (id >= 0) dimensionMap.set(id);
            }
            return;
        }
        int[] words = compound.getIntArray("DimensionArray");
        for (int i = 0; i < words.length; i++) {
            for (int j = 0; j < 32; j++) {
                if ((words[i] & 1 << j) != 0) dimensionMap.set(i * 32 + j);
            }
        }
    }

    public static void init() {
    }

    /** Dimension id -> provider class of every mod dimension registered so far (vanilla's 0, -1 and 1 excluded). */
    public static Map<Integer, Class<?>> mcc$modDimensions() {
        Map<Integer, Class<?>> out = new TreeMap<>();
        synchronized (DIMENSIONS) {
            for (var e : DIMENSIONS.entrySet()) {
                int id = e.getKey();
                if (id == 0 || id == -1 || id == 1) continue;
                Class<?> provider = providers.get(e.getValue());
                if (provider != null) out.put(id, provider);
            }
            // Mods such as Galacticraft register their planets' dimensions only when the server starts, long after the
            // dimension data is written: a provider type nobody has a dimension for gets one under its own id (the id
            // those mods register it under).
            for (var e : providers.entrySet()) {
                int id = e.getKey();
                if (id == 0 || id == -1 || id == 1 || DIMENSIONS.containsKey(id) || DIMENSIONS.containsValue(id)) continue;
                out.putIfAbsent(id, e.getValue());
            }
        }
        return out;
    }

    /**
     * The mod class that took over a vanilla dimension (it unregistered the provider type and registered its own, as the
     * End overhauls do) and brings its own chunk generator, else null.
     */
    public static Class<?> mcc$replacedGeneratorProvider(int id) {
        Class<?> provider;
        synchronized (DIMENSIONS) {
            Integer type = DIMENSIONS.get(id);
            provider = type == null ? null : providers.get(type);
        }
        for (Class<?> c = provider; c != null && !c.getName().startsWith("legacyconnector."); c = c.getSuperclass()) {
            try {
                c.getDeclaredMethod("createChunkGenerator");
                return provider;
            } catch (NoSuchMethodException e) {
                // inherited
            } catch (LinkageError e) {
                return null;
            }
        }
        return null;
    }

    public static void registerDimension(int id, int providerType) {
        String owner = mcc$registeringMod();
        int type = dev.modding.legacyconnector.v1_7_10.dimension.DimensionIds.TYPES.resolve(providerType, owner);
        if (!providers.containsKey(type)) {
            throw new IllegalArgumentException(String.format("Failed to register dimension for id %d, provider type %d does not exist", id, providerType));
        }
        int internal = id;
        synchronized (DIMENSIONS) {
            if (DIMENSIONS.containsKey(id)) {
                // another mod's id: this mod gets it as a hidden id (DimensionIds); the same mod twice, or an unknown mod, is Forge's error
                String holder = mcc$owner(id);
                if (owner == null || holder == null || owner.equalsIgnoreCase(holder) || dev.modding.legacyconnector.v1_7_10.dimension.DimensionIds.DIMENSIONS.holds(id, owner) || id == 0 || id == -1 || id == 1) {
                    throw new IllegalArgumentException(String.format("Failed to register dimension for id %d, One is already registered", id));
                }
                internal = dev.modding.legacyconnector.v1_7_10.dimension.DimensionIds.DIMENSIONS.hide(id, owner, DIMENSIONS::containsKey);
            } else {
                dev.modding.legacyconnector.v1_7_10.dimension.DimensionIds.DIMENSIONS.first(id, owner);
            }
            DIMENSIONS.put(internal, type);
        }
        if (owner != null) OWNERS.putIfAbsent(internal, owner);
    }

    public static void unregisterDimension(int id) {
        id = mcc$resolve(id);
        dev.modding.legacyconnector.v1_7_10.dimension.DimensionIds.DIMENSIONS.remove(id);
        synchronized (DIMENSIONS) {
            if (!DIMENSIONS.containsKey(id)) {
                throw new IllegalArgumentException(String.format("Failed to unregister dimension for id %d; No provider registered", id));
            }
            DIMENSIONS.remove(id);
        }
    }

    /**
     * As the asking mod sees it: an id only other mods registered is free for it (it may register it and gets a hidden id, DimensionIds).
     * Asked with nobody's code on the stack, the global answer.
     */
    public static boolean isDimensionRegistered(int dim) {
        synchronized (DIMENSIONS) {
            if (!DIMENSIONS.containsKey(dim)) return false;
        }
        if (dim == 0 || dim == -1 || dim == 1 || dim >= dev.modding.legacyconnector.v1_7_10.dimension.DimensionIds.HIDDEN_BASE) return true;
        String asking = dev.modding.legacyconnector.v1_7_10.dimension.DimensionIds.callerMod();
        if (asking == null) return true;
        String holder = mcc$owner(dim);
        return holder == null || asking.equalsIgnoreCase(holder) || dev.modding.legacyconnector.v1_7_10.dimension.DimensionIds.DIMENSIONS.holds(dim, asking);
    }

    public static int getProviderType(int dim) {
        int internal = mcc$resolve(dim);
        synchronized (DIMENSIONS) {
            Integer type = DIMENSIONS.get(internal);
            if (type == null) throw new IllegalArgumentException(String.format("Could not get provider type for dimension %d, does not exist", dim));
            return dev.modding.legacyconnector.v1_7_10.dimension.DimensionIds.TYPES.legacyOf(type);
        }
    }

    public static WorldProvider getProvider(int dim) {
        WorldServer w = getWorld(dim);
        return w == null ? null : World.mcc$get$provider(w);
    }

    public static Integer[] getIDs() {
        List<Integer> ids = new ArrayList<>();
        for (WorldServer w : getWorlds()) ids.add(World.mcc$get$provider(w).dimensionId);
        return ids.toArray(Integer[]::new);
    }

    public static Integer[] getStaticDimensionIDs() {
        java.util.TreeSet<Integer> ids = new java.util.TreeSet<>();
        synchronized (DIMENSIONS) {
            for (int id : DIMENSIONS.keySet()) ids.add(mcc$legacyId(id));
        }
        return ids.toArray(Integer[]::new);
    }

    public static int getNextFreeDimId() {
        synchronized (DIMENSIONS) {
            int next = 0;
            while (DIMENSIONS.containsKey(next) || dimensionMap.get(next)) next++;
            return next;
        }
    }

    /** Forge let mods swap the world of a dimension; the host owns its levels, so the call changes nothing. */
    public static void setWorld(int id, WorldServer world) {
    }

    public static WorldServer getWorld(int id) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return null;
        ServerLevel level = dev.modding.legacyconnector.v1_7_10.bridge.DimensionBridge.loaded(server, id);
        return level != null && World.mcc$wrap(level) instanceof WorldServer w ? w : null;
    }

    public static WorldServer[] getWorlds() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return new WorldServer[0];
        List<WorldServer> out = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            if (World.mcc$wrap(level) instanceof WorldServer w) out.add(w);
        }
        return out.toArray(WorldServer[]::new);
    }

    public static void initDimension(int dim) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) dev.modding.legacyconnector.v1_7_10.dimension.RuntimeDimensions.getOrCreate(server, mcc$resolve(dim));
    }

    public static void unloadWorld(int id) {
    }

    public static WorldProvider createProviderFor(int dim) {
        WorldServer w = getWorld(dim);
        if (w != null) return World.mcc$get$provider(w);
        // Not loaded (mods ask during init): a fresh provider of the registered type, as FML builds it.
        dim = mcc$resolve(dim);
        Integer type;
        synchronized (DIMENSIONS) {
            type = DIMENSIONS.get(dim);
        }
        Class<?> cls = type == null ? null : providers.get(type);
        if (cls == null) return null;
        try {
            WorldProvider provider = (WorldProvider) cls.getDeclaredConstructor().newInstance();
            provider.setDimension(dim);
            return provider;
        } catch (ReflectiveOperationException | RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Dimensions").warn("Could not create the provider {} for dimension {}", cls.getName(), dim, e);
            return null;
        }
    }

    public static File getCurrentSaveRootDirectory() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server == null ? null : server.getWorldPath(LevelResource.ROOT).toFile();
    }

    public static boolean shouldLoadSpawn(int dim) {
        int internal = mcc$resolve(dim);
        Integer type;
        synchronized (DIMENSIONS) {
            type = DIMENSIONS.get(internal);
        }
        return SPAWN_LOADED.getOrDefault(type == null ? internal : type, dim == 0);
    }
}
