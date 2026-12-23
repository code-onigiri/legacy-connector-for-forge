package dev.modding.legacyconnector.core.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PeerNamesTest {
    @Test
    void aNameIsNewOnceAndOnlySoManyAreKept() {
        var names = new PeerNames();
        assertTrue(names.first("Thaumcraft"));
        assertFalse(names.first("Thaumcraft"));
        int logged = 1;
        for (int i = 0; i < 10_000; i++) if (names.first("c" + i)) logged++;
        assertEquals(PeerNames.MAX_NAMES, logged);
        assertEquals(PeerNames.MAX_NAMES, names.size());
    }

    @Test
    void aNameIsShownShortAndOnOneLine() {
        assertEquals("MC|ItemName", PeerNames.shown("MC|ItemName"));
        assertEquals("null", PeerNames.shown(null));
        assertEquals("a?b?c?d", PeerNames.shown("a\nb\u001bc\u202ed"));
        assertEquals(PeerNames.MAX_LENGTH + 3, PeerNames.shown("x".repeat(32767)).length());
    }
}
