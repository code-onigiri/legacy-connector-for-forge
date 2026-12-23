package dev.modding.legacyconnector.core.worldgen;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Which generation statuses count as a loaded chunk for a legacy generator ({@link RegionChunks#hasTerrain}). */
class RegionChunksTest {
    @Test void noLevelHasNoTerrain() {
        assertFalse(RegionChunks.hasTerrain(null, 0, 0));
    }

    /** The 2x2 chunks 1.12 needed before it populated one: that chunk and its neighbours in +x and +z. */
    @Test void theFourChunksOfAPopulationAreLoaded() {
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            boolean expected = (dx == 0 || dx == 1) && (dz == 0 || dz == 1);
            org.junit.jupiter.api.Assertions.assertEquals(expected, RegionChunks.populatedTogether(dx, dz), dx + "," + dz);
        }
    }

    /** A player in the middle of chunk 0,0: 1.12 made the chunks nearest to them first. */
    @Test void chunksNearerToThePlayerWereMadeBefore() {
        // chunk 5,0 is populated once 6,1 stands
        assertTrue(RegionChunks.madeBefore(8, 8, 10, 5, 0, 4, 0));
        assertTrue(RegionChunks.madeBefore(8, 8, 10, 5, 0, 6, 1));
        assertFalse(RegionChunks.madeBefore(8, 8, 10, 5, 0, 7, 0));
        // on the other side of the player the chunk itself is the last of its four
        assertTrue(RegionChunks.madeBefore(8, 8, 10, -5, 0, -4, 1));
        assertFalse(RegionChunks.madeBefore(8, 8, 10, -5, 0, -6, 0));
    }

    @Test void chunksOutOfViewWereNotMade() {
        assertTrue(RegionChunks.madeBefore(8, 8, 4, 4, 4, 4, 0));
        assertFalse(RegionChunks.madeBefore(8, 8, 3, 4, 4, 4, 0));
    }

    @Test void equallyFarChunksWereMadeInTheOrderOfXThenZ() {
        // the last of the four of 2,2 is 3,3; -3,-3, -3,3 and 3,-3 are as far from the player and sort before it
        assertTrue(RegionChunks.madeBefore(8, 8, 10, 2, 2, -3, 3));
        assertTrue(RegionChunks.madeBefore(8, 8, 10, 2, 2, 3, -3));
        // the last of the four of -3,-3 is itself; -3,3 is as far away and sorts after it
        assertFalse(RegionChunks.madeBefore(8, 8, 10, -3, -3, -3, 3));
    }
}
