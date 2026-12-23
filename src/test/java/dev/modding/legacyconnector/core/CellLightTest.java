package dev.modding.legacyconnector.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import dev.modding.legacyconnector.core.client.CellLight;

class CellLightTest {
    /** Extents as the game writes them: six directions (down, up, north, south, west, east), then one minus each. */
    private static float[] extents(float down, float up) {
        return new float[] {down, up, 0, 1, 0, 1, 1 - down, 1 - up, 1, 0, 1, 0};
    }

    /** The game's blend at the upper edge, over shaded ground (0.6) and under open sky (1.0). */
    private static float topBrightness(float[] e) {
        return 1.0F * e[1] + 0.6F * e[7];
    }

    @Test
    void faceAboveItsBlockTakesTheUpperCorner() {
        float[] e = extents(1, 2);
        assertTrue(topBrightness(e) > 1.0F, "unclamped, the colour byte overflows");
        CellLight.clampToCell(e);
        assertEquals(1.0F, topBrightness(e), 1.0E-6F);
        for (float v : e) assertTrue(v >= 0 && v <= 1);
    }

    @Test
    void faceWithinItsBlockIsUntouched() {
        float[] e = extents(0.125F, 0.75F), before = e.clone();
        CellLight.clampToCell(e);
        assertArrayEquals(before, e);
    }
}
