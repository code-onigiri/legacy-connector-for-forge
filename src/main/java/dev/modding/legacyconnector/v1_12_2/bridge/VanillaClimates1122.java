package dev.modding.legacyconnector.v1_12_2.bridge;

import java.util.HashMap;
import java.util.Map;
import dev.modding.legacyconnector.core.worldgen.LegacyClimate;

/** The climates of 1.12.2's own biomes by {@code Biomes} field ({@code Biome.registerBiomes}): mods read them, and an edit shows as a difference from them. */
final class VanillaClimates1122 {
    private VanillaClimates1122() {}

    private static final int WHITE = 0xFFFFFF, SWAMP = 14745518;
    private static final Map<String, LegacyClimate> TABLE = new HashMap<>();

    private static void rain(float temperature, float rainfall, String... fields) {
        for (String f : fields) TABLE.put(f, new LegacyClimate(temperature, rainfall, false, true, f.contains("SWAMPLAND") ? SWAMP : WHITE));
    }

    private static void snow(float temperature, float rainfall, String... fields) {
        for (String f : fields) TABLE.put(f, new LegacyClimate(temperature, rainfall, true, true, WHITE));
    }

    private static void dry(float temperature, float rainfall, String... fields) {
        for (String f : fields) TABLE.put(f, new LegacyClimate(temperature, rainfall, false, false, WHITE));
    }

    static {
        rain(0.5F, 0.5F, "OCEAN", "DEEP_OCEAN", "RIVER");
        rain(0.8F, 0.4F, "PLAINS", "MUTATED_PLAINS", "BEACH");
        rain(0.2F, 0.3F, "EXTREME_HILLS", "EXTREME_HILLS_EDGE", "EXTREME_HILLS_WITH_TREES", "MUTATED_EXTREME_HILLS", "MUTATED_EXTREME_HILLS_WITH_TREES", "STONE_BEACH");
        rain(0.7F, 0.8F, "FOREST", "FOREST_HILLS", "MUTATED_FOREST", "ROOFED_FOREST", "MUTATED_ROOFED_FOREST");
        rain(0.6F, 0.6F, "BIRCH_FOREST", "BIRCH_FOREST_HILLS", "MUTATED_BIRCH_FOREST", "MUTATED_BIRCH_FOREST_HILLS");
        rain(0.25F, 0.8F, "TAIGA", "TAIGA_HILLS", "MUTATED_TAIGA", "MUTATED_REDWOOD_TAIGA", "MUTATED_REDWOOD_TAIGA_HILLS");
        rain(0.3F, 0.8F, "REDWOOD_TAIGA", "REDWOOD_TAIGA_HILLS");
        rain(0.8F, 0.9F, "SWAMPLAND", "MUTATED_SWAMPLAND");
        rain(0.9F, 1.0F, "MUSHROOM_ISLAND", "MUSHROOM_ISLAND_SHORE");
        rain(0.95F, 0.9F, "JUNGLE", "JUNGLE_HILLS", "MUTATED_JUNGLE");
        rain(0.95F, 0.8F, "JUNGLE_EDGE", "MUTATED_JUNGLE_EDGE");
        snow(0.0F, 0.5F, "FROZEN_OCEAN", "FROZEN_RIVER", "ICE_PLAINS", "ICE_MOUNTAINS", "MUTATED_ICE_FLATS");
        snow(0.05F, 0.3F, "COLD_BEACH");
        snow(-0.5F, 0.4F, "COLD_TAIGA", "COLD_TAIGA_HILLS", "MUTATED_TAIGA_COLD");
        dry(2.0F, 0.0F, "DESERT", "DESERT_HILLS", "MUTATED_DESERT", "HELL", "MESA", "MESA_ROCK", "MESA_CLEAR_ROCK", "MUTATED_MESA", "MUTATED_MESA_ROCK",
                "MUTATED_MESA_CLEAR_ROCK");
        dry(1.2F, 0.0F, "SAVANNA");
        dry(1.1F, 0.0F, "MUTATED_SAVANNA");
        dry(1.0F, 0.0F, "SAVANNA_PLATEAU", "MUTATED_SAVANNA_ROCK");
        dry(0.5F, 0.5F, "SKY", "VOID");
    }

    static LegacyClimate of(String field) {
        LegacyClimate c = TABLE.get(field);
        return c != null ? c : new LegacyClimate(0.5F, 0.5F, false, true, WHITE);
    }

    static java.util.Set<String> fields() {
        return TABLE.keySet();
    }
}
