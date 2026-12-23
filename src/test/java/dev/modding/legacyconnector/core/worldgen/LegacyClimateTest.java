package dev.modding.legacyconnector.core.worldgen;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class LegacyClimateTest {
    private static final LegacyClimate FOREST = new LegacyClimate(0.7F, 0.8F, false, true, 0xFFFFFF);
    private static final LegacyClimate DESERT = new LegacyClimate(2.0F, 0.0F, false, false, 0xFFFFFF);

    @Test
    void anUntouchedBiomeHasNoChange() {
        assertNull(FOREST.changeTo(new LegacyClimate(0.7F, 0.8F, false, true, 0xFFFFFF)));
    }

    @Test
    void onlyWhatAModWroteIsCarriedOver() {
        // biome.temperature = 0; biome.setEnableSnow(): the forest already had precipitation
        assertEquals(new LegacyClimate.Change(0.0F, null, null, null), FOREST.changeTo(new LegacyClimate(0.0F, 0.8F, true, true, 0xFFFFFF)));
        // the desert had none: setEnableSnow() makes snow fall there
        assertEquals(new LegacyClimate.Change(0.0F, null, true, null), DESERT.changeTo(new LegacyClimate(0.0F, 0.0F, true, false, 0xFFFFFF)));
        assertEquals(new LegacyClimate.Change(null, 0.1F, false, null), FOREST.changeTo(new LegacyClimate(0.7F, 0.1F, false, false, 0xFFFFFF)));
    }

    @Test
    void theWaterMultiplierBecomesAModernTint() {
        assertEquals(0x3F76E4, LegacyClimate.modernWater(0xFFFFFF));
        assertEquals(new LegacyClimate.Change(null, null, null, 0x3F0000), FOREST.changeTo(new LegacyClimate(0.7F, 0.8F, false, true, 0xFF0000)));
    }
}
