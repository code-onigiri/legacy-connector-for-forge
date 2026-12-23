package dev.modding.legacyconnector.core.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

/** A failure during chunk generation is logged at once per failing thing, and then ever more rarely. */
class GenerationFailuresTest {
    @Test
    void everyFailureGetsItsOwnFirstLine() {
        for (int i = 0; i < 500; i++) GenerationFailures.count("test noisy mod");
        assertEquals(1, GenerationFailures.count("test other mod"), "a mod that always fails does not use up another's first line");
        assertEquals(501, GenerationFailures.count("test noisy mod"));
    }

    @Test
    void tenThousandFailuresAreAFewLines() {
        assertEquals(14, LongStream.rangeClosed(1, 10_000).filter(GenerationFailures::isLogged).count());
    }
}
