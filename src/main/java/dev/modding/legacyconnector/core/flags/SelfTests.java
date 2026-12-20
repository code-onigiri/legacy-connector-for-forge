package dev.modding.legacyconnector.core.flags;

import java.util.Locale;
import java.util.Set;

/**
 * Which parts of the server self test run ({@code -Dlegacyconnector.entitySelfTest=true}, narrowed by
 * {@code -Dlegacyconnector.selfTestParts=blocks,entities}). The dimension, world generation and village tests take most of a pack run
 * and stall the frozen world's ticks while they generate chunks; leaving them out makes a block/item/entity run a few minutes.
 */
public final class SelfTests {
    private SelfTests() {}

    /** The part names the switch knows. */
    public static final Set<String> PARTS = Set.of("blocks", "entities", "dimensions", "worldgen", "villages", "terrain", "placement", "probe");

    /** Whether the self test runs and includes {@code part}. */
    public static boolean on(String part) {
        if (!Flags.ENTITY_SELF_TEST.on()) return false;
        String parts = Flags.SELF_TEST_PARTS.get();
        return parts == null || parts.isBlank() || selected(parts, part);
    }

    /** Whether a comma list names {@code part} ("all" names every part). Unknown names are ignored. */
    static boolean selected(String parts, String part) {
        for (String p : parts.split(",")) {
            String n = p.trim().toLowerCase(Locale.ROOT);
            if (n.equals("all") || n.equals(part)) return true;
        }
        return false;
    }
}
