package dev.modding.legacyconnector.v1_7_10.dimension;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.function.Supplier;
import legacyconnector.v1_7_10.net.minecraft.world.WorldProvider;
import legacyconnector.v1_7_10.net.minecraftforge.common.DimensionManager;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Mod dimensions. A dimension a legacy mod registers with {@code DimensionManager.registerDimension(id, type)}
 * becomes a modern dimension whose chunk generator ({@link LegacyChunkGenerator}) runs the mod's
 * {@code WorldProvider.createChunkGenerator()}, whose biomes come from the provider's chunk manager, and whose world
 * provider object is an instance of the mod's provider class. Its key is {@code <mod>:<name>} when {@code dimensions.names}
 * names it ({@link dev.modding.legacyconnector.core.NameMappings}: {@code lotr:middle_earth}), else
 * {@code legacyconnector:dim/<id>}. The key of older versions, {@code legacyconnector:dim_<id>}, stays an alias: the server
 * answers it with the dimension's level (commands, saved players and respawn points), and a world saved under it keeps its
 * folder ({@code MinecraftServerLevelAliasMixin}, {@code DimensionStorageFolderMixin}).
 */
public final class LegacyDimensions {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Dimensions");
    private static final String NAMESPACE = "legacyconnector";
    /** The key of a dimension without a name: {@code legacyconnector:dim/<id>}. */
    private static final String PREFIX = "dim/";
    /** The key of older versions, still read: {@code legacyconnector:dim_<id>}. */
    private static final String OLD_PREFIX = "dim_";
    /** The dimension special effects every mod dimension names (registered on the client). */
    public static final ResourceLocation EFFECTS = new ResourceLocation(NAMESPACE, "legacy_dimension");

    private LegacyDimensions() {}

    /** Keys decided so far (once the dimension's mod is known); and back. */
    private static final Map<Integer, ResourceLocation> KEYS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<ResourceLocation, Integer> IDS = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * The level key's location of mod dimension {@code dimension}: its configured name, else the name its provider class suggests
     * ({@link #inferredName}), else {@code legacyconnector:dim/<id>}.
     */
    public static ResourceLocation id(int dimension) {
        ResourceLocation known = KEYS.get(dimension);
        if (known != null) return known;
        String owner = DimensionManager.mcc$owner(dimension);
        // a hidden id (the second mod of a shared id, DimensionIds): named and recorded by the id its mod registered
        int legacy = DimensionIds.DIMENSIONS.legacyOf(dimension);
        boolean hidden = legacy != dimension;
        ResourceLocation key = null;
        String mod = null, source = "derived";
        if (owner != null) {
            var record = dev.modding.legacyconnector.core.LegacyMods.byLegacyId(owner);
            // the mod's own NeoForge id: the separate one it gets when a modern mod already uses the name (witchery_legacy)
            String namespace = (record != null && record.container != null ? record.container.getModId() : owner).toLowerCase(java.util.Locale.ROOT);
            mod = namespace;
            String name = dev.modding.legacyconnector.core.NameMappings.name(
                    dev.modding.legacyconnector.core.NameMappings.Kind.DIMENSION, owner, record == null ? null : record.modernId, legacy);
            // in order: the configured name, the name of the provider class (WorldProviderPocketPlane -> pocket_plane; with the id when
            // the mod's provider class serves several dimensions), the id under the mod's namespace (a hidden id only)
            java.util.List<String[]> candidates = new java.util.ArrayList<>(4);
            if (name != null) candidates.add(new String[] {name, dev.modding.legacyconnector.core.NameMappings.source(
                    dev.modding.legacyconnector.core.NameMappings.Kind.DIMENSION, owner, record == null ? null : record.modernId, legacy)});
            String inferred = inferredName(DimensionManager.mcc$modDimensions().get(dimension));
            if (inferred != null) {
                candidates.add(new String[] {inferred, "inferred"});
                candidates.add(new String[] {inferred + "_" + (legacy < 0 ? "m" + -legacy : Integer.toString(legacy)), "inferred"});
            }
            if (hidden) candidates.add(new String[] {PREFIX + legacy, "derived"});
            if (ResourceLocation.isValidNamespace(namespace)) {
                for (String[] c : candidates) {
                    if (!ResourceLocation.isValidPath(c[0])) continue;
                    ResourceLocation named = new ResourceLocation(namespace, c[0]);
                    Integer taken = IDS.putIfAbsent(named, dimension);
                    if (taken == null || taken == dimension) {
                        key = named;
                        source = c[1];
                        break;
                    }
                    if (!"inferred".equals(c[1])) LOG.warn("Dimensions {} and {} are both named {}; {} gets another key", label(taken), legacy, named, legacy);
                }
            }
        }
        if (key == null) key = new ResourceLocation(NAMESPACE, PREFIX + dimension);
        // decided for good only once the dimension is registered (its mod known); an early question gets the plain key, not kept
        if (owner != null || DimensionManager.mcc$registered(dimension)) {
            ResourceLocation previous = KEYS.putIfAbsent(dimension, key);
            if (previous != null) return previous;
            IDS.putIfAbsent(key, dimension);
            // the table of resolved names (config/legacyconnector/names.txt)
            dev.modding.legacyconnector.core.NameMappings.record(dev.modding.legacyconnector.core.NameMappings.Kind.DIMENSION,
                    mod != null ? mod : "?", legacy, key, source);
        }
        return key;
    }

    /**
     * The name a provider class suggests: the part after the last {@code WorldProvider} (before it when nothing follows), else the name without
     * {@code Provider}, as a resource path ({@code LOTRWorldProviderMiddleEarth} -> {@code middle_earth}, {@code BedrockWorldProvider} ->
     * {@code bedrock}); null for none or a vanilla-shaped name.
     */
    public static String inferredName(Class<?> provider) {
        if (provider == null || provider.getName().startsWith("legacyconnector.")) return null;
        String s = provider.getSimpleName();
        for (String marker : new String[] {"WorldProvider", "Provider"}) {
            int at = s.lastIndexOf(marker);
            if (at < 0) continue;
            String after = s.substring(at + marker.length());
            s = after.isEmpty() ? s.substring(0, at) : after;
            break;
        }
        String path = dev.modding.legacyconnector.core.NameMappings.readablePath(s, null);
        if (path == null || path.equals("overworld") || path.equals("the_nether") || path.equals("the_end") || path.startsWith("dim/")) return null;
        return path;
    }

    /** A mod dimension for log lines: its level key and id ({@code lotr:middle_earth (100)}) once decided, else the id. */
    public static String label(int dimension) {
        ResourceLocation key = KEYS.get(dimension);
        return key == null ? Integer.toString(dimension) : key + " (" + dimension + ")";
    }

    public static ResourceKey<Level> levelKey(int dimension) {
        return ResourceKey.create(Registries.DIMENSION, id(dimension));
    }

    /**
     * The legacy dimension id of a mod dimension's key: {@code legacyconnector:dim/<id>}, the older {@code legacyconnector:dim_<id>} or a
     * configured name ({@code lotr:middle_earth}); null for any other location.
     */
    public static Integer idOf(ResourceLocation location) {
        Integer plain = plainIdOf(location);
        // a plain key answers only for a dimension that has no name: a named one (configured or inferred) is not known by its number
        if (plain != null) return plainKey(plain) ? plain : null;
        Integer named = IDS.get(location);
        if (named != null) return named;
        if (NAMESPACE.equals(location.getNamespace()) || "minecraft".equals(location.getNamespace())) return null;
        // a modern mod's dimension, asked per frame on the client: answered from the misses until another key is decided
        int decided = KEYS.size();
        Integer missedAt = MISSES.get(location);
        if (missedAt != null && missedAt == decided) return null;
        // a name asked before its key was decided: decide the keys of the registered dimensions
        for (int id : DimensionManager.mcc$modDimensions().keySet()) id(id);
        Integer found = IDS.get(location);
        if (found == null) MISSES.put(location, KEYS.size());
        return found;
    }

    private static final Map<ResourceLocation, Integer> MISSES = new java.util.concurrent.ConcurrentHashMap<>();

    /** True when dimension {@code id} has no name, so its key is {@code legacyconnector:dim/<id>} (and {@code dim_<id>} an alias of it). */
    private static boolean plainKey(int id) {
        return NAMESPACE.equals(id(id).getNamespace());
    }

    /** The id in {@code legacyconnector:dim/<id>} or {@code legacyconnector:dim_<id>}, else null. */
    private static Integer plainIdOf(ResourceLocation location) {
        if (!NAMESPACE.equals(location.getNamespace())) return null;
        String path = location.getPath();
        String number = path.startsWith(PREFIX) ? path.substring(PREFIX.length()) : path.startsWith(OLD_PREFIX) ? path.substring(OLD_PREFIX.length()) : null;
        if (number == null) return null;
        try {
            return Integer.parseInt(number);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * The current key of a mod dimension asked for by another of its keys ({@code legacyconnector:dim_<id>} of older versions, or
     * {@code legacyconnector:dim/<id>} of a dimension that now has a name), else null.
     */
    public static ResourceKey<Level> alias(ResourceKey<Level> key) {
        if (key == null) return null;
        Integer id = plainIdOf(key.location());
        // a named dimension's old plain key is an alias too (a world saved before the dimension had a name); unknown ids give null
        if (id == null || !DimensionManager.mcc$registered(id)) return null;
        ResourceKey<Level> current = levelKey(id);
        return current.location().equals(key.location()) ? null : current;
    }

    /**
     * The storage folders a mod dimension's chunks may already be in, for a world saved by another version or with other names: the
     * folders of {@code legacyconnector:dim_<id>}, {@code legacyconnector:dim/<id>} and the configured name, other than {@code current}.
     */
    public static java.util.List<ResourceLocation> otherKeys(ResourceLocation current) {
        Integer id = idOf(current);
        if (id == null || DimensionIds.DIMENSIONS.legacyOf(id) != id) return java.util.List.of();
        // the folders only: a world saved under the number before the dimension had a name keeps its chunks (no key alias, see idOf)
        java.util.List<ResourceLocation> out = new java.util.ArrayList<>(3);
        for (ResourceLocation k : new ResourceLocation[] {new ResourceLocation(NAMESPACE, OLD_PREFIX + id),
                new ResourceLocation(NAMESPACE, PREFIX + id), id(id)}) {
            if (!k.equals(current) && !out.contains(k)) out.add(k);
        }
        // a dimension of a jar with several mods was named after whichever of them loaded first (kubatech:mod for toxiceverglades:mod)
        Class<?> provider = DimensionManager.mcc$modDimensions().get(id);
        if (provider != null) for (var mod : DimensionIds.jarMods(provider)) {
            if (!ResourceLocation.isValidNamespace(mod.modernId)) continue;
            ResourceLocation k = new ResourceLocation(mod.modernId, current.getPath());
            if (!k.equals(current) && !out.contains(k) && !IDS.containsKey(k)) out.add(k);
        }
        return out;
    }

    /** The provider of a mod dimension's level (null before the level exists). */
    public static WorldProvider provider(int dimension) {
        var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return null;
        // dimension 0: the overworld of a world created with a mod's world type that has its own chunk generator (LegacyWorldPresets);
        // dimension 1: the End of a mod that replaced its provider (ReplacedEnd)
        var level = dimension == 0 ? server.overworld() : server.getLevel(dimension == 1 ? Level.END : levelKey(dimension));
        if (level == null) return null;
        if (BROKEN.contains(dimension)) return null;
        try {
            return legacyconnector.v1_7_10.net.minecraft.world.World.mcc$get$provider(legacyconnector.v1_7_10.net.minecraft.world.World.mcc$wrap(level));
        } catch (RuntimeException | LinkageError e) {
            // A mod's provider that cannot be built here (Mystcraft's needs the age data of a real age) must not take the
            // server down: the dimension generates with the fallback provider's defaults.
            if (BROKEN.add(dimension)) {
                if (!DimensionManager.mcc$registered(dimension)) {
                    // A provider TYPE id (Mystcraft registers its provider type; the real dimensions are the ages, registered with their own ids
                    // when they are created): the level of this id is a placeholder no player enters and the provider cannot exist without
                    // its dimension's data. Not an error.
                    LOG.info("Dimension {} is a provider type without a dimension of its own ({}); its placeholder level uses the default provider", label(dimension), e.toString());
                } else {
                    LOG.error("The world provider of dimension {} cannot be created; using defaults", label(dimension), e);
                }
            }
            return null;
        }
    }

    /** True once the dimension's provider failed to be built (a provider type used as a dimension, see {@code EventBridge1710}). */
    public static boolean providerBroken(int dimension) {
        return BROKEN.contains(dimension);
    }

    private static final java.util.Set<Integer> BROKEN = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** The provider object of a level: the mod's class for mod dimensions, the shim's plain one otherwise. */
    public static WorldProvider newProvider(Level level) {
        Integer id = idOf(level.dimension().location());
        if (id == null && level.dimension() == Level.END && ReplacedEnd.provider() != null) id = 1;
        if (id != null) {
            Class<?> cls = id == 1 ? ReplacedEnd.provider() : DimensionManager.mcc$modDimensions().get(id);
            if (cls != null) {
                try {
                    var ctor = cls.getDeclaredConstructor();
                    ctor.setAccessible(true);
                    WorldProvider p = (WorldProvider) ctor.newInstance();
                    p.setDimension(id);
                    return p;
                } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                    LOG.error("Could not create the world provider {} of dimension {}", cls.getName(), id, e);
                }
            }
        }
        return new WorldProvider(level.dimension(), level.dimensionType().hasSkyLight(), level.dimensionType().ultraWarm());
    }

    /** The dimension type of a mod dimension: 1.7.10's 0-255 world with the provider's sky and ambient light. */
    static JsonObject dimensionType(boolean sky, float ambient) {
        return dimensionType(sky, ambient, true);
    }

    /** {@code bedWorks}: the provider's {@code canRespawnHere} (a bed where players cannot respawn explodes, as 1.7.10's did). */
    static JsonObject dimensionType(boolean sky, float ambient, boolean bedWorks) {
        JsonObject type = new JsonObject();
        type.addProperty("ultrawarm", false);
        type.addProperty("natural", true);
        type.addProperty("coordinate_scale", 1.0);
        type.addProperty("has_skylight", sky);
        type.addProperty("has_ceiling", false);
        type.addProperty("ambient_light", ambient);
        type.addProperty("monster_spawn_light_level", 7);
        type.addProperty("monster_spawn_block_light_limit", 0);
        type.addProperty("piglin_safe", false);
        type.addProperty("bed_works", bedWorks);
        type.addProperty("respawn_anchor_works", false);
        type.addProperty("has_raids", false);
        type.addProperty("logical_height", 256);
        type.addProperty("min_y", 0);
        type.addProperty("height", 256);
        type.addProperty("infiniburn", "#minecraft:infiniburn_overworld");
        type.addProperty("effects", EFFECTS.toString()); // client: LegacyDimensionEffects asks the provider
        return type;
    }

    /** Sky flag and ambient light read from one provider instance per dimension (constructing a provider may create the mod's biomes). */
    private static final Map<Integer, float[]> PROVIDER_PROPS = new java.util.HashMap<>();

    /**
     * Constructs every registered mod provider once. Providers create biomes in their constructors (OreSpawn's dimensions make Chaos, Utopia,
     * Villages...), so this runs before the biome data is written: otherwise the dimension's biome list names biomes that have no generated
     * definition and the dimension registry fails to load (world creation screen).
     */
    public static synchronized void warmProviders() {
        for (var e : DimensionManager.mcc$modDimensions().entrySet()) {
            if (PROVIDER_PROPS.containsKey(e.getKey())) continue;
            float sky = 1.0F;
            float ambient = 0.0F;
            float respawn = 1.0F;
            try {
                var ctor = e.getValue().getDeclaredConstructor();
                ctor.setAccessible(true);
                WorldProvider p = (WorldProvider) ctor.newInstance();
                sky = p.hasNoSky ? 0.0F : 1.0F;
                ambient = p.mcc$ambientLight();
                respawn = p.canRespawnHere() ? 1.0F : 0.0F;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                // keep the overworld-like defaults
            }
            PROVIDER_PROPS.put(e.getKey(), new float[] {sky, ambient, respawn});
        }
    }

    /** Dimension types and dimensions of every mod dimension registered by the end of legacy loading. */
    public static void contribute(Map<String, Supplier<byte[]>> out) {
        RuntimeDimensions.contribute(out);
        ReplacedEnd.contribute(out);
        warmProviders();
        for (var e : DimensionManager.mcc$modDimensions().entrySet()) {
            int id = e.getKey();
            float[] props = PROVIDER_PROPS.get(id);
            boolean sky = props[0] > 0.5F;
            float ambient = props[1];
            JsonObject type = dimensionType(sky, ambient, props[2] > 0.5F);
            byte[] typeBytes = type.toString().getBytes(StandardCharsets.UTF_8);
            ResourceLocation key = id(id);
            out.put("data/" + key.getNamespace() + "/dimension_type/" + key.getPath() + ".json", () -> typeBytes);

            JsonObject biomeSource = new JsonObject();
            biomeSource.addProperty("type", NAMESPACE + ":legacy");
            biomeSource.addProperty("dimension", id);
            JsonArray biomes = new JsonArray();
            LegacyBiomeSource.allBiomeIds().forEach(biomes::add);
            biomeSource.add("biomes", biomes);
            JsonObject generator = new JsonObject();
            generator.addProperty("type", NAMESPACE + ":legacy");
            generator.addProperty("dimension", id);
            generator.add("biome_source", biomeSource);
            JsonObject stem = new JsonObject();
            stem.addProperty("type", key.toString());
            stem.add("generator", generator);
            byte[] stemBytes = stem.toString().getBytes(StandardCharsets.UTF_8);
            out.put("data/" + key.getNamespace() + "/dimension/" + key.getPath() + ".json", () -> stemBytes);
            int legacy = DimensionIds.DIMENSIONS.legacyOf(id);
            LOG.info("Mod dimension {} ({}) is available as {}", legacy, e.getValue().getName(), key);
        }
    }
}
