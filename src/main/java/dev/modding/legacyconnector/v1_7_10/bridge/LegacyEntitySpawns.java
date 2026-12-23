package dev.modding.legacyconnector.v1_7_10.bridge;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import legacyconnector.v1_7_10.cpw.mods.fml.common.registry.EntityRegistry;
import legacyconnector.v1_7_10.net.minecraft.entity.EnumCreatureType;
import legacyconnector.v1_7_10.net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.resources.ResourceLocation;
import dev.modding.legacyconnector.v1_7_10.entity.LegacyHosts;

/**
 * Legacy natural spawns as NeoForge add_spawns biome modifiers: {@code EntityRegistry.addSpawn} entries, and the mod entities a mod
 * put straight into a vanilla biome's lists ({@code BiomeGenBase.plains.getSpawnableList(type).add(...)}).
 */
public final class LegacyEntitySpawns {
    /** Modern ids of the 1.7.10 vanilla biomes, by legacy biome id (mutated variants at id + 128). */
    private static final Map<Integer, String> VANILLA = Map.ofEntries(
            Map.entry(0, "ocean"), Map.entry(1, "plains"), Map.entry(2, "desert"), Map.entry(3, "windswept_hills"),
            Map.entry(4, "forest"), Map.entry(5, "taiga"), Map.entry(6, "swamp"), Map.entry(7, "river"),
            Map.entry(8, "nether_wastes"), Map.entry(9, "the_end"), Map.entry(10, "frozen_ocean"), Map.entry(11, "frozen_river"),
            Map.entry(12, "snowy_plains"), Map.entry(13, "snowy_plains"), Map.entry(14, "mushroom_fields"), Map.entry(15, "mushroom_fields"),
            Map.entry(16, "beach"), Map.entry(17, "desert"), Map.entry(18, "forest"), Map.entry(19, "taiga"),
            Map.entry(20, "windswept_hills"), Map.entry(21, "jungle"), Map.entry(22, "jungle"), Map.entry(23, "sparse_jungle"),
            Map.entry(24, "deep_ocean"), Map.entry(25, "stony_shore"), Map.entry(26, "snowy_beach"), Map.entry(27, "birch_forest"),
            Map.entry(28, "birch_forest"), Map.entry(29, "dark_forest"), Map.entry(30, "snowy_taiga"), Map.entry(31, "snowy_taiga"),
            Map.entry(32, "old_growth_pine_taiga"), Map.entry(33, "old_growth_pine_taiga"), Map.entry(34, "windswept_forest"),
            Map.entry(35, "savanna"), Map.entry(36, "savanna_plateau"), Map.entry(37, "badlands"), Map.entry(38, "wooded_badlands"),
            Map.entry(39, "badlands"), Map.entry(129, "sunflower_plains"), Map.entry(130, "desert"), Map.entry(131, "windswept_gravelly_hills"),
            Map.entry(132, "flower_forest"), Map.entry(133, "taiga"), Map.entry(134, "swamp"), Map.entry(140, "ice_spikes"),
            Map.entry(149, "jungle"), Map.entry(151, "sparse_jungle"), Map.entry(155, "old_growth_birch_forest"),
            Map.entry(156, "old_growth_birch_forest"), Map.entry(157, "dark_forest"), Map.entry(158, "snowy_taiga"),
            Map.entry(160, "old_growth_spruce_taiga"), Map.entry(161, "old_growth_spruce_taiga"), Map.entry(162, "windswept_gravelly_hills"),
            Map.entry(163, "windswept_savanna"), Map.entry(164, "windswept_savanna"), Map.entry(165, "eroded_badlands"),
            Map.entry(166, "wooded_badlands"), Map.entry(167, "badlands"));

    /** The common (c:) biome tag standing for the modded relatives of a vanilla biome (none where the biome is too specific). */
    private static final Map<String, String> COMMON_TAGS = Map.ofEntries(
            Map.entry("plains", "c:is_plains"), Map.entry("sunflower_plains", "c:is_plains"), Map.entry("desert", "c:is_desert"),
            Map.entry("windswept_hills", "c:is_windswept"), Map.entry("windswept_gravelly_hills", "c:is_windswept"),
            Map.entry("windswept_forest", "c:is_windswept"), Map.entry("windswept_savanna", "c:is_windswept"),
            Map.entry("forest", "c:is_forest"), Map.entry("flower_forest", "c:is_forest"), Map.entry("birch_forest", "c:is_birch_forest"),
            Map.entry("old_growth_birch_forest", "c:is_birch_forest"), Map.entry("taiga", "c:is_taiga"), Map.entry("snowy_taiga", "c:is_taiga"),
            Map.entry("old_growth_pine_taiga", "c:is_taiga"), Map.entry("old_growth_spruce_taiga", "c:is_taiga"),
            Map.entry("swamp", "c:is_swamp"), Map.entry("river", "c:is_river"), Map.entry("frozen_river", "c:is_river"),
            Map.entry("ocean", "c:is_shallow_ocean"), Map.entry("deep_ocean", "c:is_deep_ocean"), Map.entry("frozen_ocean", "c:is_aquatic_icy"),
            Map.entry("snowy_plains", "c:is_snowy_plains"), Map.entry("mushroom_fields", "c:is_mushroom"), Map.entry("beach", "c:is_beach"),
            Map.entry("snowy_beach", "c:is_beach"), Map.entry("jungle", "c:is_jungle"), Map.entry("sparse_jungle", "c:is_jungle"),
            Map.entry("savanna", "c:is_savanna"), Map.entry("savanna_plateau", "c:is_savanna"), Map.entry("badlands", "c:is_badlands"),
            Map.entry("eroded_badlands", "c:is_badlands"), Map.entry("wooded_badlands", "c:is_badlands"), Map.entry("stony_shore", "c:is_stony_shores"),
            Map.entry("nether_wastes", "c:is_nether"), Map.entry("the_end", "c:is_end"));

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/Spawns");

    private static volatile Map<ResourceLocation, Integer> reverse;

    private LegacyEntitySpawns() {}

    /** The legacy biome a modern biome corresponds to (a generated mod biome, or the vanilla legacy biome). */
    public static BiomeGenBase legacyBiome(ResourceLocation modern) {
        if (modern == null) return null;
        // a vanilla biome is its vanilla legacy biome: mod biomes that are not generated themselves stand on vanilla ids
        // (Thaumcraft's Tainted Land on dark_forest) and must not answer for it (Biome Wand sampled id 192 in a dark forest)
        BiomeGenBase mod = modern.getNamespace().equals("minecraft") ? null : LegacyBiomes.byModernId(modern);
        if (mod != null) return mod;
        Map<ResourceLocation, Integer> r = reverse;
        if (r == null) {
            java.util.Map<ResourceLocation, Integer> m = new java.util.HashMap<>();
            new java.util.TreeMap<>(VANILLA).forEach((id, name) -> m.putIfAbsent(new ResourceLocation("minecraft", name), id));
            m.put(new ResourceLocation("minecraft", "meadow"), 1);
            m.put(new ResourceLocation("minecraft", "cherry_grove"), 4);
            m.put(new ResourceLocation("minecraft", "grove"), 30);
            m.put(new ResourceLocation("minecraft", "snowy_slopes"), 13);
            m.put(new ResourceLocation("minecraft", "frozen_peaks"), 13);
            m.put(new ResourceLocation("minecraft", "jagged_peaks"), 13);
            m.put(new ResourceLocation("minecraft", "stony_peaks"), 3);
            m.put(new ResourceLocation("minecraft", "mangrove_swamp"), 6);
            m.put(new ResourceLocation("minecraft", "lush_caves"), 4);
            m.put(new ResourceLocation("minecraft", "dripstone_caves"), 1);
            m.put(new ResourceLocation("minecraft", "deep_dark"), 1);
            m.put(new ResourceLocation("minecraft", "soul_sand_valley"), 8);
            m.put(new ResourceLocation("minecraft", "crimson_forest"), 8);
            m.put(new ResourceLocation("minecraft", "warped_forest"), 8);
            m.put(new ResourceLocation("minecraft", "basalt_deltas"), 8);
            r = reverse = m;
        }
        Integer id = r.get(modern);
        if (id == null) {
            String path = modern.getPath();
            id = path.contains("ocean") ? 0 : path.contains("end") ? 9 : 1;
        }
        return BiomeGenBase.mcc$biomeOrOcean(id);
    }

    /** The modern biome a legacy biome generates as, or null. */
    /** Whether a legacy biome id is one of 1.7.10's own biomes (0-39 and its mutated variants; 128-167 has gaps mods fill). */
    public static boolean isVanillaBiomeId(int id) {
        return VANILLA.containsKey(id);
    }

    /** The legacy biome the modern one is (not merely reads as: a meadow reads as plains, a mod's modern forest as some forest), or null. */
    static BiomeGenBase ownLegacyBiome(ResourceLocation modern) {
        BiomeGenBase legacy = legacyBiome(modern);
        return legacy != null && modern.equals(modernBiome(legacy)) ? legacy : null;
    }

    public static ResourceLocation modernBiome(BiomeGenBase biome) {
        if (biome == null) return null;
        if (biome.mcc$isModBiome()) return biome.mcc$modernId();
        String v = VANILLA.get(biome.biomeID);
        return v == null ? null : new ResourceLocation("minecraft", v);
    }

    /** Matches the same exact biome ids and optional common-family tags used by spawn data generation. */
    public static boolean matchesBiome(net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> biome,Iterable<String> ids) {
        for(String value:ids){
            ResourceLocation id=new ResourceLocation(value);
            if(biome.is(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME,id)))return true;
            String common=id.getNamespace().equals("minecraft")?COMMON_TAGS.get(id.getPath()):null;
            if(common!=null&&biome.is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BIOME,new ResourceLocation(common))))return true;
        }
        return false;
    }

    /** The legacy creature types each mob class is listed under (filled when the spawn modifiers are generated; read by the spawn placement). */
    private static final Map<Class<?>, Set<EnumCreatureType>> LISTED = new java.util.concurrent.ConcurrentHashMap<>();

    /** Whether the mob class is on a spawn list of the given legacy creature type. */
    public static boolean listedAs(Class<?> cls, EnumCreatureType type) {
        Set<EnumCreatureType> t = LISTED.get(cls);
        return t != null && t.contains(type);
    }

    /** Whether the mob class is on a spawn list of any other type than the given one. */
    public static boolean listedOtherThan(Class<?> cls, EnumCreatureType type) {
        Set<EnumCreatureType> t = LISTED.get(cls);
        if (t == null) return false;
        for (EnumCreatureType e : t) if (e != type) return true;
        return false;
    }

    private static volatile boolean collected;

    /**
     * Every creature type each mob class is listed under (addSpawn, the vanilla biome lists, the mods' own biomes' lists) and its one modern
     * category from that, once: the biome data and the spawn modifiers both file the mob under the type's category, so they must agree.
     */
    static synchronized void collectListed() {
        if (collected) return;
        collected = true;
        Map<Class<?>, Set<EnumCreatureType>> listed = new java.util.HashMap<>();
        List<EntityRegistry.Spawn> spawns = new ArrayList<>(EntityRegistry.mcc$spawns());
        spawns.addAll(vanillaListAdditions(spawns));
        for (EntityRegistry.Spawn s : spawns) {
            if (s.weight() > 0 && s.type() != null) listed.computeIfAbsent(s.entityClass(), k -> new LinkedHashSet<>()).add(s.type());
        }
        for (BiomeGenBase b : LegacyBiomes.allModBiomes()) {
            for (EnumCreatureType type : EnumCreatureType.values()) {
                try {
                    var list = b.getSpawnableList(type);
                    if (list == null) continue;
                    for (var e : list) if (e != null && e.itemWeight > 0 && e.entityClass != null) listed.computeIfAbsent(e.entityClass, k -> new LinkedHashSet<>()).add(type);
                } catch (RuntimeException | LinkageError e) {
                    // an unreadable list adds nothing
                }
            }
        }
        LISTED.putAll(listed);
        listed.forEach((cls, types) -> {
            LegacyHosts.Info info = LegacyHosts.info(cls);
            if (info != null && !types.isEmpty()) adoptCategory(info.type(), chosenCategory(types, types.iterator().next()));
        });
    }

    private static net.minecraft.world.entity.MobCategory chosenCategory(Set<EnumCreatureType> all, EnumCreatureType own) {
        if (all == null || all.size() < 2) return own.mcc$modern();
        for (EnumCreatureType t : new EnumCreatureType[] {EnumCreatureType.monster, EnumCreatureType.waterCreature, EnumCreatureType.creature, EnumCreatureType.ambient}) {
            if (all.contains(t)) return t.mcc$modern();
        }
        return own.mcc$modern();
    }

    /** Writes exact ids and optional common-family tags, returning the generated tag reference. */
    public static String biomeTag(Map<String, Supplier<byte[]>> out, String tag, Iterable<String> biomes) {
        JsonObject tagJson = new JsonObject();
        JsonArray values = new JsonArray();
        Set<String> seen = new LinkedHashSet<>();
        for (String b : biomes) {
            if (seen.add(b)) values.add(b);
            ResourceLocation rl = new ResourceLocation(b);
            String common = rl.getNamespace().equals("minecraft") ? COMMON_TAGS.get(rl.getPath()) : null;
            if (common != null && seen.add("#" + common)) {
                JsonObject opt = new JsonObject();
                opt.addProperty("id", "#" + common);
                opt.addProperty("required", false);
                values.add(opt);
            }
        }
        tagJson.add("values", values);
        byte[] tagBytes = tagJson.toString().getBytes(StandardCharsets.UTF_8);
        out.put("data/legacyconnector/tags/worldgen/biome/" + tag + ".json", () -> tagBytes);
        return "#legacyconnector:" + tag;
    }

    public static void contribute(Map<String, Supplier<byte[]>> out) {
        fortressSpawns(out);
        Set<ResourceLocation> generated = new java.util.HashSet<>();
        for (BiomeGenBase b : LegacyBiomes.allModBiomes()) generated.add(b.mcc$modernId());
        int n = 0;
        List<EntityRegistry.Spawn> spawns = new ArrayList<>(EntityRegistry.mcc$spawns());
        spawns.addAll(vanillaListAdditions(spawns));
        collectListed();
        for (EntityRegistry.Spawn s : spawns) {
            LegacyHosts.Info info = LegacyHosts.info(s.entityClass());
            if (info == null || s.weight() <= 0) continue;
            Set<String> biomes = new LinkedHashSet<>();
            for (BiomeGenBase b : s.biomes()) {
                ResourceLocation id = modernBiome(b);
                if (id != null && (id.getNamespace().equals("minecraft") || generated.contains(id))) biomes.add(id.toString());
            }
            if (biomes.isEmpty()) continue;
            JsonObject json = new JsonObject();
            json.addProperty("type", "forge:add_spawns");
            // a tag instead of the bare vanilla ids: the pack's own biomes (Biomes O' Plenty, Terralith...) replace the vanilla ones
            // in the overworld, and a mob listed for "forest" must also spawn in the forests those mods add
            json.addProperty("biomes", biomeTag(out, "legacy_spawn_" + info.id().getNamespace() + "_" + info.id().getPath() + "_" + n, biomes));
            JsonObject spawner = new JsonObject();
            spawner.addProperty("type", info.id().toString());
            spawner.addProperty("weight", s.weight());
            spawner.addProperty("minCount", Math.max(1, s.min()));
            spawner.addProperty("maxCount", Math.max(Math.max(1, s.min()), s.max()));
            json.add("spawners", spawner);
            byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
            out.put("data/legacyconnector/forge/biome_modifier/spawns/" + info.id().getNamespace() + "_" + info.id().getPath() + "_" + (n++) + ".json", () -> bytes);
        }
    }

    /** Mod mobs coremods added to the fortress spawn list ({@link CoremodSitesWorld#FORTRESS_SPAWNS}): spawn overrides of the modern fortress. */
    private static void fortressSpawns(Map<String, Supplier<byte[]>> out) {
        if (!CoremodSitesWorld.FORTRESS_SPAWNS.listed()) return;
        int n = 0;
        for (Object o : new legacyconnector.v1_7_10.net.minecraft.world.gen.structure.MapGenNetherBridge().getSpawnList()) {
            if (!(o instanceof BiomeGenBase.SpawnListEntry e) || e.itemWeight <= 0) continue;
            LegacyHosts.Info info = LegacyHosts.info(e.entityClass);
            if (info == null) continue; // vanilla's own fortress mobs
            adoptMiscCategory(info.type(), net.minecraft.world.entity.MobCategory.MONSTER);
            JsonObject json = new JsonObject();
            json.addProperty("type", "forge:add_spawns");
            json.addProperty("structures", "minecraft:fortress");
            JsonObject spawner = new JsonObject();
            spawner.addProperty("type", info.id().toString());
            spawner.addProperty("weight", e.itemWeight);
            spawner.addProperty("minCount", Math.max(1, e.minGroupCount));
            spawner.addProperty("maxCount", Math.max(Math.max(1, e.minGroupCount), e.maxGroupCount));
            json.add("spawners", spawner);
            byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
            out.put("data/legacyconnector/neoforge/structure_modifier/fortress_spawns/" + info.id().getNamespace() + "_" + info.id().getPath() + "_" + (n++) + ".json",
                    () -> bytes);
        }
    }

    /**
     * Mod entities a mod added to the spawn lists of the vanilla biomes themselves. The modern biomes never read those lists, so each
     * becomes a spawn like an {@code addSpawn} one. A type has one modern category: a mob listed both as creature and monster spawns as
     * a monster, and one that also has an {@code addSpawn} entry keeps that entry's category.
     */
    private static List<EntityRegistry.Spawn> vanillaListAdditions(List<EntityRegistry.Spawn> registered) {
        record Key(Class<?> cls, ResourceLocation biome) {}
        record Found(EnumCreatureType type, BiomeGenBase biome, int weight, int min, int max) {}
        Map<Key, Found> found = new LinkedHashMap<>();
        // monster first: it wins when both lists name the mob
        EnumCreatureType[] types = EnumCreatureType.values();
        for (BiomeGenBase biome : BiomeGenBase.getBiomeGenArray()) {
            if (biome == null || biome.mcc$isModBiome()) continue;
            ResourceLocation modern = modernBiome(biome);
            if (modern == null) continue;
            for (EnumCreatureType type : types) {
                try {
                    var entries = biome.getSpawnableList(type);
                    if (entries == null) continue; // a type a mod added: only the biomes that know it have a list
                    for (var e : List.copyOf(entries)) {
                        if (e == null || e.itemWeight <= 0 || LegacyHosts.info(e.entityClass) == null) continue;
                        found.putIfAbsent(new Key(e.entityClass, modern), new Found(type, biome, e.itemWeight, e.minGroupCount, e.maxGroupCount));
                    }
                } catch (RuntimeException | LinkageError e) {
                    LOG.warn("Could not read the spawn list of {}: {}", modern, e.toString());
                }
            }
        }
        Map<Class<?>, EnumCreatureType> category = new java.util.HashMap<>();
        for (EntityRegistry.Spawn s : registered) category.put(s.entityClass(), s.type());
        found.forEach((key, f) -> category.merge(key.cls(), f.type(), (a, b) -> registered.stream().anyMatch(s -> s.entityClass() == key.cls()) ? a
                : a == EnumCreatureType.monster || b == EnumCreatureType.monster ? EnumCreatureType.monster : a));
        record Group(Class<?> cls, int weight, int min, int max) {}
        Map<Group, List<BiomeGenBase>> groups = new LinkedHashMap<>();
        found.forEach((key, f) -> groups.computeIfAbsent(new Group(key.cls(), f.weight(), f.min(), f.max()), g -> new ArrayList<>()).add(f.biome()));
        List<EntityRegistry.Spawn> out = new ArrayList<>();
        groups.forEach((g, biomes) -> out.add(new EntityRegistry.Spawn(g.cls(), g.weight(), g.min(), g.max(), category.get(g.cls()), biomes)));
        if (!out.isEmpty()) LOG.info("{} spawn entries added to vanilla biome lists become biome modifiers", out.size());
        return out;
    }

    /**
     * Entity types are built before a mod says what kind of creature it spawns (the category comes from the class
     * hierarchy), and the natural spawner only runs the categories it knows: a mob registered as MISC would never
     * spawn. The kind the mod passed to addSpawn is authoritative.
     */
    /** {@link #adoptCategory} for a type the class hierarchy left as MISC (a MISC type in a biome's spawn list becomes a pig). */
    static void adoptMiscCategory(net.minecraft.world.entity.EntityType<?> type, net.minecraft.world.entity.MobCategory wanted) {
        if (type != null && type.getCategory() == net.minecraft.world.entity.MobCategory.MISC && LegacyHosts.info(type) != null) adoptCategory(type, wanted);
    }

    static void adoptCategory(net.minecraft.world.entity.EntityType<?> type, net.minecraft.world.entity.MobCategory wanted) {
        if (type == null || wanted == null || type.getCategory() == wanted) return;
        try {
            java.lang.reflect.Field f = dev.modding.legacyconnector.core.util.SrgReflect.field(net.minecraft.world.entity.EntityType.class, "category");
            dev.modding.legacyconnector.compat.jdk.ReflectionCompat.set(f, type, wanted);
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOG.warn("Could not set the spawn category of {}: {}", type, e.toString());
        }
    }
}
