package dev.modding.legacyconnector.core.swap;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import dev.modding.legacyconnector.core.flags.Flags;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The class swaps legacy coremods made ({@code coremod-swaps-<mc>.txt}, written by the loader's {@code CoremodClassSwaps}): Minecraft constructed as a
 * subclass from a mod. The run time gives the legacy view of such a game object that class ({@code PlayerSwaps1122}) and forwards the methods the class
 * overrides ({@link PlayerSwapRuntime}).
 */
public final class ClassSwaps {
    private static final Logger LOG = LoggerFactory.getLogger("Legacy Connector");

    /** One swap of the loader's list. */
    public record Swap(String mc, String kind, String vanilla, String mod, String site, String ctorDesc) {}

    private static final Map<String, Swap> BY_VANILLA = new HashMap<>();
    private static final List<Swap> ALL = new ArrayList<>();
    /** Whether any version has a swap the run time can replay (cheap test of the hot mixin handlers). */
    public static final boolean ACTIVE;
    /** Whether a swap names a class other than a player's (the entity handlers then look at every entity, else only at players). */
    public static final boolean NON_PLAYER;

    static {
        load();
        ACTIVE = BY_VANILLA.size() > 0;
        NON_PLAYER = BY_VANILLA.values().stream().anyMatch(s -> !s.vanilla().contains("Player"));
    }

    private ClassSwaps() {}

    private static void load() {
        String files = Flags.COREMOD_HOOKS.get();
        if (files == null || files.equals("unset")) return;
        for (String file : files.split(java.util.regex.Pattern.quote(java.io.File.pathSeparator))) {
            try {
                Path hooks = Path.of(file);
                String name = hooks.getFileName().toString();
                if (!name.startsWith("coremod-hooks-")) continue;
                String mc = name.substring("coremod-hooks-".length(), name.length() - ".txt".length());
                Path swaps = hooks.resolveSibling(name.replace("coremod-hooks-", "coremod-swaps-"));
                if (!Files.isRegularFile(swaps)) continue;
                for (String line : Files.readAllLines(swaps, StandardCharsets.UTF_8)) {
                    String[] p = line.split("\t", -1);
                    if (p.length < 5) continue;
                    Swap swap = new Swap(mc, p[0], p[1], p[2], p[3], p[4]);
                    ALL.add(swap);
                    if (swap.kind().equals("new") && (mc.equals("1.7.10") || mc.equals("1.12.2"))) BY_VANILLA.putIfAbsent(mc + "|" + swap.vanilla(), swap);
                }
            } catch (java.io.IOException | RuntimeException e) {
                LOG.warn("The coremod class swap list {} could not be read: {}", file, e.toString());
            }
        }
    }

    /** The swap of a Minecraft class (internal name, SRG) in a version's list, or null. */
    public static Swap find(String mc, String vanilla) {
        return BY_VANILLA.get(mc + "|" + vanilla);
    }

    /** Every swap listed, whether or not the run time can replay it. */
    public static List<Swap> all() {
        return ALL;
    }
}
