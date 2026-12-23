package dev.modding.legacyconnector.v1_12_2.bridge;

import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The two names of 1.12's own biomes: the registry name, which for six of them is not the name of their {@code Biomes} constant ({@code ICE_PLAINS} is
 * {@code minecraft:ice_flats}), and the display name mods read as text ({@code getBiomeName()}, "Extreme Hills"). The same in 1.8 to 1.12.
 */
public final class VanillaBiomeNames1122 {
    private static final Map<String, String> REGISTRY = Map.of("beach", "beaches", "cold_taiga", "taiga_cold", "cold_taiga_hills", "taiga_cold_hills",
            "extreme_hills_edge", "smaller_extreme_hills", "ice_plains", "ice_flats", "savanna_plateau", "savanna_rock");
    private static final Map<String, String> CONSTANT = REGISTRY.entrySet().stream().collect(Collectors.toUnmodifiableMap(Map.Entry::getValue, Map.Entry::getKey));

    /** The display names that are not the constant's words with capitals. */
    private static final Map<String, String> DISPLAY = Map.ofEntries(Map.entry("SKY", "The End"), Map.entry("VOID", "The Void"), Map.entry("DEFAULT", "Ocean"),
            Map.entry("FROZEN_OCEAN", "FrozenOcean"), Map.entry("FROZEN_RIVER", "FrozenRiver"), Map.entry("MUSHROOM_ISLAND", "MushroomIsland"),
            Map.entry("MUSHROOM_ISLAND_SHORE", "MushroomIslandShore"), Map.entry("DESERT_HILLS", "DesertHills"), Map.entry("FOREST_HILLS", "ForestHills"),
            Map.entry("TAIGA_HILLS", "TaigaHills"), Map.entry("JUNGLE_HILLS", "JungleHills"), Map.entry("JUNGLE_EDGE", "JungleEdge"),
            Map.entry("REDWOOD_TAIGA", "Mega Taiga"), Map.entry("REDWOOD_TAIGA_HILLS", "Mega Taiga Hills"), Map.entry("EXTREME_HILLS_WITH_TREES", "Extreme Hills+"),
            Map.entry("MESA_ROCK", "Mesa Plateau F"), Map.entry("MESA_CLEAR_ROCK", "Mesa Plateau"), Map.entry("MUTATED_PLAINS", "Sunflower Plains"),
            Map.entry("MUTATED_FOREST", "Flower Forest"), Map.entry("MUTATED_ICE_FLATS", "Ice Plains Spikes"), Map.entry("MUTATED_JUNGLE_EDGE", "JungleEdge M"),
            Map.entry("MUTATED_TAIGA_COLD", "Cold Taiga M"), Map.entry("MUTATED_REDWOOD_TAIGA", "Mega Spruce Taiga"),
            Map.entry("MUTATED_REDWOOD_TAIGA_HILLS", "Redwood Taiga Hills M"), Map.entry("MUTATED_EXTREME_HILLS_WITH_TREES", "Extreme Hills+ M"),
            Map.entry("MUTATED_SAVANNA_ROCK", "Savanna Plateau M"), Map.entry("MUTATED_MESA", "Mesa (Bryce)"), Map.entry("MUTATED_MESA_ROCK", "Mesa Plateau F M"),
            Map.entry("MUTATED_MESA_CLEAR_ROCK", "Mesa Plateau M"));

    private VanillaBiomeNames1122() {}

    /** The 1.12 registry path of a biome constant (or of its lower-case name). */
    public static String registryPath(String constant) {
        String path = constant.toLowerCase(Locale.ROOT);
        return REGISTRY.getOrDefault(path, path);
    }

    /** The {@code Biomes} constant of a 1.12 registry path. */
    public static String constant(String registryPath) {
        return CONSTANT.getOrDefault(registryPath, registryPath).toUpperCase(Locale.ROOT);
    }

    /** {@code getBiomeName()} of a biome constant. */
    public static String display(String constant) {
        String known = DISPLAY.get(constant);
        if (known != null) return known;
        boolean mutated = constant.startsWith("MUTATED_");
        StringBuilder out = new StringBuilder();
        for (String word : (mutated ? constant.substring("MUTATED_".length()) : constant).split("_")) {
            if (!out.isEmpty()) out.append(' ');
            out.append(word.charAt(0)).append(word.substring(1).toLowerCase(Locale.ROOT));
        }
        return mutated ? out.append(" M").toString() : out.toString();
    }
}
