package dev.modding.legacyconnector.v1_12_2.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Which textures make a block item blend: those with a texel 1.12 neither drew opaque nor discarded. */
class BlendedBlockItems1122Test {
    @Test void stainedGlassBlendsAndClearGlassDoesNot() {
        assertTrue(BlendedBlockItems1122.blends(2, 2, (x, y) -> x == 1 && y == 1 ? 0x64FF0000 : 0xFFFF0000));
        assertFalse(BlendedBlockItems1122.blends(2, 2, (x, y) -> x == 1 ? 0x00FFFFFF : 0xFFFFFFFF), "opaque and clear texels are cut out");
        assertFalse(BlendedBlockItems1122.blends(1, 1, (x, y) -> 0x19FFFFFF), "alpha up to 0.1 was discarded");
        assertTrue(BlendedBlockItems1122.blends(1, 1, (x, y) -> 0x1AFFFFFF));
    }

}
