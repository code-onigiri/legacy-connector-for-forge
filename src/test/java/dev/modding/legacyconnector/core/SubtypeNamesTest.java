package dev.modding.legacyconnector.core;

import static org.junit.jupiter.api.Assertions.*;

import dev.modding.legacyconnector.core.NameMappings.Kind;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** A subtype's id is the same on every start (NameMappings.subtype with the names kept by LearnedNames). */
class SubtypeNamesTest {
    private final Map<String, String> kept = new HashMap<>();
    private final Set<ResourceLocation> registered = new HashSet<>();

    /** A new start of the game with the names the last one kept. */
    @BeforeEach
    void start() {
        registered.clear();
        NameMappings.configureForTest(Kind.BLOCK_ITEM, "");
        LearnedNames.useForTests(kept);
    }

    @AfterEach
    void reset() {
        NameMappings.configureForTest(Kind.BLOCK_ITEM, null);
        LearnedNames.resetForTests();
    }

    private String register(String base, int sub, Supplier<String> name) {
        ResourceLocation id = NameMappings.subtype(Kind.BLOCK_ITEM, new ResourceLocation("mod", base), sub, null, name, null, registered::contains);
        assertTrue(registered.add(id), () -> id + " registered twice");
        String learned = LearnedNames.get("mod", base + "_" + sub);
        if (learned != null) kept.put("mod\t" + base + "_" + sub, learned);
        return id.getPath();
    }

    @Test
    void aKeptNameStandsWhenTheModNamesTheSubtypeDifferently() {
        assertEquals("cake_glove", register("glove", 1, () -> "Cake Glove"));
        start();
        assertEquals("cake_glove", register("glove", 1, () -> "Pizza Glove"));
    }

    @Test
    void aNameDrawnAtRandomIsNoId() {
        int[] asked = {0};
        assertEquals("glove_1", register("glove", 1, () -> "Glove " + (char) ('a' + asked[0]++ % 4)));
        assertNull(LearnedNames.get("mod", "glove_1"));
    }

    @Test
    void aNameKeptForAnItemRegisteredLaterIsNotTaken() {
        kept.put("mod\tsword_31", "thaumium");
        start();
        assertEquals("plate_thaumium", register("plate", 31, () -> "Thaumium"));
        assertEquals("thaumium", register("sword", 31, () -> "Thaumium"));
    }

    @Test
    void itemsThatKeptOneNameSettleOnTheirOwn() {
        kept.put("mod\tplate_31", "thaumium");
        kept.put("mod\tsword_31", "thaumium");
        start();
        assertEquals("thaumium", register("plate", 31, () -> "Thaumium"));
        assertEquals("sword_thaumium", register("sword", 31, () -> "Thaumium"));
        assertEquals("sword_thaumium", kept.get("mod\tsword_31"));
        start();
        // also when the other one is registered first this time
        assertEquals("sword_thaumium", register("sword", 31, () -> "Thaumium"));
        assertEquals("thaumium", register("plate", 31, () -> "Thaumium"));
    }

    @Test
    void namesKeptByAnEarlierBuildBecomeTheIdsOfItsLastStart() {
        kept.put("mod\tpick_31", "thaumium");
        kept.put("mod\tscythe_31", "thaumium");
        kept.put("mod\tgem_4", "ruby");
        start();

        assertEquals(1, LearnedNames.correctForTests(java.util.List.of(
                "[biome] 1", "mod  scythe_31  mod:elsewhere  name",
                "[block-item] 3 renamed", "mod  legacy  id  source",
                "mod  pick_31    mod:pick_thaumium  name",
                "mod  scythe_31  mod:thaumium       cached",
                "mod  gem_4      mod:stone_4        name")));

        assertEquals("pick_thaumium", register("pick", 31, () -> "Thaumium"));
        assertEquals("thaumium", register("scythe", 31, () -> "Thaumium"));
        assertEquals("ruby", register("gem", 4, () -> "Ruby"));
    }
}
