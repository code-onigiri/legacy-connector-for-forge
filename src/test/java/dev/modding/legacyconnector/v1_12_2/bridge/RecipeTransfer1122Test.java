package dev.modding.legacyconnector.v1_12_2.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RecipeTransfer1122Test {
    private static final List<Integer> GRID = List.of(0, 1, 2, 3, 4, 5, 6, 7, 8);
    private static final List<Integer> INVENTORY = List.of(9, 10, 11, 12, 13, 14, 15, 16, 17);
    @Test
    void theRequestSurvivesThePacket() throws Exception {
        var bytes = RecipeTransfer1122.encode(Map.of(0, 9, 4, 12), GRID, INVENTORY, true, false);
        var r = RecipeTransfer1122.decode(bytes);
        assertEquals(Map.of(0, 9, 4, 12), r.recipeMap());
        assertEquals(GRID, r.craftingSlots());
        assertEquals(INVENTORY, r.inventorySlots());
        assertTrue(r.maxTransfer());
        assertTrue(!r.requireCompleteSets());
    }
}
