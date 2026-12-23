package dev.modding.legacyconnector.core.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A removed legacy projectile gets exactly one more tick on the client, and never stays when it does not tick (#151). */
class LateProjectileRemovalTest {
    @Test
    void oneMoreTick() {
        assertFalse(LateProjectileRemoval.due(7, 7, 1));
        assertTrue(LateProjectileRemoval.due(7, 8, 1));
    }

    @Test
    void theInPlaceVersionsThatQueuedRemovals() {
        for (String v : new String[] {"1.13.2", "1.14.4", "1.15.2", "1.16.5"}) assertTrue(LateProjectileRemoval.queued(v), v);
        for (String v : new String[] {"", "1.17.1", "1.18.2", "1.19.2", "1.20.1", "1.21.1"}) assertFalse(LateProjectileRemoval.queued(v), v);
    }

    @Test
    void anEntityThatDoesNotTickIsRemovedAnyway() {
        assertFalse(LateProjectileRemoval.due(7, 7, LateProjectileRemoval.LIMIT - 1));
        assertTrue(LateProjectileRemoval.due(7, 7, LateProjectileRemoval.LIMIT));
    }
}
