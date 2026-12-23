package dev.modding.legacyconnector.core.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The row heights of Forge's GuiIngameForge (renderHealth, renderHealthMount). */
class LegacyHudRowsTest {
    @Test
    void hearts() {
        // rowHeight is 11 for a single row (10 - (1 - 2)); Forge takes the extra pixel back: 11 + (10 - 11)
        assertEquals(10, LegacyHudRows.health(20, 0));
        assertEquals(20, LegacyHudRows.health(20, 4));
        assertEquals(20, LegacyHudRows.health(40, 0));
        // three rows of 9, and 1 more
        assertEquals(28, LegacyHudRows.health(60, 0));
        // never closer than 3
        assertEquals(20 * 3 + 7, LegacyHudRows.health(400, 0));
    }

    @Test
    void mountHearts() {
        assertEquals(10, LegacyHudRows.mountHealth(20));
        assertEquals(20, LegacyHudRows.mountHealth(30));
        assertEquals(30, LegacyHudRows.mountHealth(200));
        assertEquals(0, LegacyHudRows.mountHealth(0));
    }
}
