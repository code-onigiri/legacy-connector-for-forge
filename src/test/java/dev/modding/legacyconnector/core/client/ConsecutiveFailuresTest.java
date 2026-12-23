package dev.modding.legacyconnector.core.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ConsecutiveFailuresTest {
    @Test
    void oneFailureDoesNotGiveUp() {
        var f = new ConsecutiveFailures<String>(3);
        assertTrue(f.failed("a"));
        assertFalse(f.failed("a"));
        assertFalse(f.givenUp("a"));
        f.succeeded("a");
        f.failed("a");
        f.failed("a");
        assertFalse(f.givenUp("a"));
        f.failed("a");
        assertTrue(f.givenUp("a"));
        f.succeeded("a");
        assertTrue(f.givenUp("a"));
        assertFalse(f.givenUp("b"));
    }
}
