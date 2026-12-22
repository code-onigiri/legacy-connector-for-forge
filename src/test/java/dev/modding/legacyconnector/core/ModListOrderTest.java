package dev.modding.legacyconnector.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

public class ModListOrderTest {
    // GregTech moves itself behind BartWorks, whose fluids its init reads; "modern" is a mod of another version, absent from the 1.7.10 list
    @Test
    void movesOnlyTheModsOfTheListAndKeepsTheOthersInPlace() {
        assertEquals(List.of("forestry", "modern", "bartworks", "gregtech"),
                ModListOrder.apply(List.of("forestry", "modern", "gregtech", "bartworks"), List.of("Minecraft", "forestry", "bartworks", "gregtech")));
    }

    @Test
    void aModMissingFromTheListStillRuns() {
        assertEquals(List.of("b", "c", "a"), ModListOrder.apply(List.of("a", "c", "b"), List.of("b", "a")));
    }
}
