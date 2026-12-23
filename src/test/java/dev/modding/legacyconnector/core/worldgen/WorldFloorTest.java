package dev.modding.legacyconnector.core.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Under the End's void a generator sees air, as in the old games (#307), and a downward scan ends all the same. */
class WorldFloorTest {
    @Test
    void aGeneratorSeesNoGroundUnderTheVoid() {
        assertEquals(WorldFloor.BELOW, WorldFloor.at(-1, 0, true));
        assertEquals(WorldFloor.INSIDE, WorldFloor.at(0, 0, true));
        assertEquals(WorldFloor.BELOW, WorldFloor.at(-65, -64, true));
    }

    @Test
    void aRunningWorldKeepsTheLayerThatEndsScans() {
        assertEquals(WorldFloor.FLOOR, WorldFloor.at(-1, 0, false));
        assertEquals(WorldFloor.BELOW, WorldFloor.at(-2, 0, false));
        assertEquals(WorldFloor.FLOOR, WorldFloor.at(-65, -64, false));
    }

    @Test
    void scansForGroundEndDuringGenerationToo() {
        int y = 0;
        while (WorldFloor.at(y, 0, true) != WorldFloor.FLOOR && y > -1000) y--;
        assertEquals(-1 - WorldFloor.SCAN_ROOM, y);
        assertEquals(WorldFloor.BELOW, WorldFloor.at(y - 1, 0, true), "a scan while solid ends as well");
    }
}
