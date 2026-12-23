package dev.modding.legacyconnector.core.registry;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class RenamedIdsTest {
    private static ResourceLocation id(String path) {
        return new ResourceLocation("mod", path);
    }

    @Test
    void followsRenamesToTheRegisteredId() {
        var renamed = Map.of(id("glove_1"), id("pizza"), id("pizza"), id("cake"));
        assertEquals(id("cake"), RenamedIds.resolve(id("glove_1"), renamed::get, Set.of(id("cake"))::contains));
        assertNull(RenamedIds.resolve(id("other"), renamed::get, Set.of(id("cake"))::contains));
    }

    @Test
    void endsWhenRenamesLeadInACircle() {
        var renamed = Map.of(id("a"), id("b"), id("b"), id("a"));
        assertNull(RenamedIds.resolve(id("a"), renamed::get, r -> false));
    }
}
