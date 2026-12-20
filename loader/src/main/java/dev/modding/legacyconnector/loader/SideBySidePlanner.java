package dev.modding.legacyconnector.loader;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Decides which legacy libraries run as isolated units next to another copy ({@link SideBySide}) across 1.7.10 and 1.12.2 families.
 */
public final class SideBySidePlanner {
    private SideBySidePlanner() {}

    public record Result(SideBySide plan, Map<LegacyJar, String> notes) {}

    public static Result plan(List<LegacyJar> legacy, Set<String> modernIds, Properties config, List<SideBySide.Unit> crossVersion) {
        return plan(legacy, modernIds, config, crossVersion, jar -> false);
    }

    public static Result plan(List<LegacyJar> legacy, Set<String> modernIds, Properties config, List<SideBySide.Unit> crossVersion,
            Predicate<LegacyJar> bridged) {
        Map<LegacyJar, String> notes = new IdentityHashMap<>();
        if (!SideBySide.enabled(config)) return new Result(SideBySide.NONE, notes);
        List<SideBySide.Unit> units = new ArrayList<>(crossVersion);
        SideBySide plan = SideBySide.of(units);
        Map<String, SideBySide.Unit> byKey = new LinkedHashMap<>();
        for (SideBySide.Unit u : units) byKey.put(u.version().id() + ":" + u.modId(), u);
        for (LegacyJar jar : legacy) {
            if (bridged.test(jar)) continue;
            for (LegacyModDecl m : jar.mods) {
                SideBySide.Unit u = byKey.get(SideBySide.unitVersion(jar).id() + ":" + m.modernId());
                if (u == null || SideBySide.reserved(u)) continue;
                if (u.roots().isEmpty() && !crossVersion.contains(u)) continue;
                m.fmlIdOverride = u.newId();
                boolean ownNamespace = crossVersion.contains(u) && ownNamespace(jar.version);
                if (ownNamespace) m.namespaceOverride = u.newId();
                notes.put(jar, "  side-by-side: " + m.modernId() + " loads as " + u.newId() + " next to its other copy (" + u.reason() + ")"
                        + (u.roots().isEmpty() ? "" : ", packages " + u.roots() + " relocated under " + SideBySide.prefix(u.version()))
                        + (ownNamespace ? ", its content registered as " + u.newId() + ":..." : "") + "\n");
            }
        }
        return new Result(plan, notes);
    }

    static boolean ownNamespace(LegacyVersion version) {
        return version.family() == LegacyVersion.V1_7_10;
    }
}
