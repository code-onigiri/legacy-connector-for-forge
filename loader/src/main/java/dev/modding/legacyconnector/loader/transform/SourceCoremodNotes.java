package dev.modding.legacyconnector.loader.transform;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import dev.modding.legacyconnector.loader.LegacyJar;
import dev.modding.legacyconnector.loader.LegacyModDecl;

/**
 * Honest report for coremods of a source version hosted as 1.12.2 (1.8.9 to 1.11.2), and for one of 1.7.2 that writes obfuscated names. Such a coremod patches Minecraft's own classes by
 * the names of its Minecraft version; the layer shows it 1.12.2's classes under the MCP names of that version ({@link SourceCoremodView}) and replays the calls it
 * adds where there is a place for them. One that renames and wraps the game's methods (Render Player API 1.9.4) keeps only what it ADDS to game classes, and a mod
 * that needs the coremod for its effect then loads without it taking effect. Decision for issue 704: report it, do not pretend.
 * A coremod that names its targets by SRG id ({@link SourceCoremodNames}) is shown 1.12.2's classes and its hooks are replayed where they fit: its note says so.
 */
public final class SourceCoremodNotes {
    private SourceCoremodNotes() {}

    static boolean sourceCoremod(LegacyJar jar) {
        return jar.coreModClass != null && !jar.coreModClass.isBlank() && jar.sourceVersion != null && (jar.sourceVersion.isSourceOn1122()
                || jar.sourceVersion == dev.modding.legacyconnector.loader.LegacyVersion.V1_7_2 && SourceCoremodNames.kind(jar) == SourceCoremodNames.Kind.NOTCH);
    }

    private static List<String> ids(LegacyJar jar) {
        List<String> ids = new ArrayList<>(jar.containerModIds);
        for (LegacyModDecl m : jar.mods) if (m.legacyId != null) ids.add(m.legacyId);
        return ids;
    }

    /** True when the FML dependency string names {@code id}. */
    static boolean depends(String dependencies, String id) {
        return dependencies != null && Pattern.compile("(?:^|;)\\s*(?:required-after|required-before|after|before):" + Pattern.quote(id) + "(?:@|;|$)").matcher(dependencies).find();
    }

    /** Adds the report notes and returns the log lines (one per coremod jar). */
    public static List<String> apply(List<LegacyJar> jars) {
        List<String> log = new ArrayList<>();
        Map<LegacyJar, List<String>> needing = new LinkedHashMap<>();
        for (LegacyJar core : jars) {
            if (!sourceCoremod(core)) continue;
            String version = core.sourceVersion.id();
            if (SourceCoremodNames.bySrgId(core)) {
                core.notes.add("Coremod of Minecraft " + version + ": its patches of the game's own code are looked up in Minecraft 1.12.2's classes and replayed where 1.12.2 still has the same method and Legacy Connector has a place for it; the others are missing");
                log.add(core.fileName() + " is a Minecraft " + version + " coremod that names its targets by SRG id: its changes to the game's own code are replayed where Minecraft 1.12.2 has the same method");
                continue;
            }
            core.notes.add("Coremod of Minecraft " + version + ": what it adds to game classes works, and calls it adds to the game's own code are replayed where Minecraft 1.12.2 still has the same method and Legacy Connector has a place for it; methods it renames or replaces are not, so its effect may be missing");
            List<String> ids = ids(core);
            for (LegacyJar other : jars) {
                if (other == core) continue;
                for (LegacyModDecl m : other.mods) {
                    for (String id : ids) {
                        if (depends(m.dependencies, id)) {
                            needing.computeIfAbsent(other, k -> new ArrayList<>()).add(core.fileName());
                            other.notes.add(core.fileName() + " is required here, but a coremod of Minecraft " + version + " does not change the game's own code: what this mod does through it (for Render Player API: its player model and layers) will not work");
                        }
                    }
                }
            }
            log.add(core.fileName() + " is a Minecraft " + version + " coremod: only members it adds to game classes and calls it adds in places Legacy Connector knows are applied, not methods it renames or replaces"
                    + (needing.isEmpty() ? "" : "; mods needing it: " + needing.keySet().stream().map(LegacyJar::fileName).distinct().toList()));
        }
        return log;
    }
}
