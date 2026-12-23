package dev.modding.legacyconnector.core.worldgen;

/**
 * The climate fields of a legacy biome (1.7.10's {@code BiomeGenBase}, 1.12.2's {@code Biome}): kept once as the game made the biome and compared with
 * the fields after the mods ran, so that only what a mod changed is carried over to the modern biome. {@code water} is the legacy water multiplier.
 */
public record LegacyClimate(float temperature, float rainfall, boolean snow, boolean rain, int water) {
    private static final int DEFAULT_WATER = 0x3F76E4;

    /** What a mod changed, in modern terms; a null part is unchanged. */
    public record Change(Float temperature, Float downfall, Boolean precipitation, Integer waterColor) {}

    /** The change from this climate to {@code now}, or null when they are the same. */
    public Change changeTo(LegacyClimate now) {
        Float t = Float.compare(now.temperature, temperature) != 0 ? now.temperature : null;
        Float r = Float.compare(now.rainfall, rainfall) != 0 ? now.rainfall : null;
        // the old game drew precipitation where either flag was set (snow or rain by the temperature)
        boolean falls = now.snow || now.rain;
        Boolean p = falls != (snow || rain) ? falls : null;
        Integer w = (now.water & 0xFFFFFF) != (water & 0xFFFFFF) ? modernWater(now.water) : null;
        return t == null && r == null && p == null && w == null ? null : new Change(t, r, p, w);
    }

    /** The old water texture was blue and multiplied by the biome's colour; the modern one is grey and tinted, so the default blue is multiplied here. */
    public static int modernWater(int multiplier) {
        int out = 0;
        for (int shift = 0; shift <= 16; shift += 8) out |= ((DEFAULT_WATER >> shift & 0xFF) * (multiplier >> shift & 0xFF) / 255) << shift;
        return out;
    }
}
