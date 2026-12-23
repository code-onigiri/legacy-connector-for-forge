package dev.modding.legacyconnector.compat.tinkers;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The {@code TinkerSmeltery.registerOredictMeltingCasting(fluid, oreSuffix)} calls of 1.12.2 add-ons, kept while a native 1.21.1 Tinkers'
 * Construct replaces the original (the loader's {@code TinkersApiBootstrap1122} turns the method into a call of {@link #record}: its
 * original body needs the smeltery module's cast items, which never exist next to the native mod). {@link FoundryTinkers1122} writes the
 * melting and casting of the ore dictionary shapes (ingot, nugget, block, ore, dust) of each recorded fluid.
 */
public final class OredictCasting1122 {
    private static final Map<String, Object> BY_SUFFIX = new LinkedHashMap<>();

    private OredictCasting1122() {}

    /** Called by the rewritten {@code registerOredictMeltingCasting}; the fluid is the add-on's 1.12.2 {@code Fluid}. */
    public static void record(Object fluid, String oreSuffix) {
        if (fluid == null || oreSuffix == null || oreSuffix.isEmpty()) return;
        synchronized (BY_SUFFIX) {
            BY_SUFFIX.putIfAbsent(oreSuffix, fluid);
        }
    }

    /** Whether the installed Tinkers casts its own tool parts from the material: the original's {@code registerToolpartMeltingCasting} then does nothing. */
    public static boolean ownParts() {
        return Tinkers1122On1710.active() || NativeTinkers.id() != null;
    }

    /** The recorded calls: ore suffix to fluid, in call order (the first fluid of a suffix wins, as the first recipe did). */
    static Map<String, Object> recorded() {
        synchronized (BY_SUFFIX) {
            return new LinkedHashMap<>(BY_SUFFIX);
        }
    }
}
