package dev.modding.legacyconnector.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EntityClickOnceTest {
    private int posted;

    private boolean post(boolean cancel) {
        posted++;
        return cancel;
    }

    @Test void oneClickIsOneEvent() {
        Object player = new Object(), cow = new Object();
        assertFalse(EntityClickOnce.canceled(player, cow, true, () -> post(false)));
        assertFalse(EntityClickOnce.canceled(player, cow, false, () -> post(false)));
        assertEquals(1, posted);
    }

    @Test void cancelingStopsBothHandsOfTheClickOnly() {
        Object player = new Object(), other = new Object(), cow = new Object(), pig = new Object();
        assertTrue(EntityClickOnce.canceled(player, cow, true, () -> post(true)));
        assertTrue(EntityClickOnce.canceled(player, cow, false, () -> post(false)));
        assertFalse(EntityClickOnce.canceled(player, pig, false, () -> post(false)));
        assertFalse(EntityClickOnce.canceled(other, cow, false, () -> post(false)));
        assertFalse(EntityClickOnce.canceled(player, cow, true, () -> post(false)));
        assertFalse(EntityClickOnce.canceled(player, cow, false, () -> post(false)));
        assertEquals(2, posted);
    }
}
