package dev.modding.legacyconnector.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Blank slots a mod listed in its creative tab come back on the screen (#151: suits, two a row, ran into each other). */
class CreativeGapsTest {
    private static List<String> gaps(List<String> shown, List<String> listing) {
        return CreativeGaps.withGaps(shown, listing, String::isEmpty, String::equals, "");
    }

    @Test
    void twoSuitsARowKeepTheirGap() {
        List<String> listing = List.of("a1", "a2", "a3", "a4", "", "b1", "b2", "b3", "b4", "c1", "c2", "", "c4", "", "d1");
        List<String> shown = listing.stream().filter(s -> !s.isEmpty()).toList();
        assertEquals(listing, gaps(shown, listing));
    }

    @Test
    void aStackTheListingLacksStaysInPlace() {
        assertEquals(List.of("a", "twin", "", "b"), gaps(List.of("a", "twin", "b"), List.of("a", "", "b")));
    }

    @Test
    void blanksAtTheEndAreDropped() {
        assertEquals(List.of("a"), gaps(List.of("a"), List.of("a", "", "")));
    }
}
