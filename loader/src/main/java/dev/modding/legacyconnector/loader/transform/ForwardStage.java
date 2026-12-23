package dev.modding.legacyconnector.loader.transform;

import java.io.IOException;
import dev.modding.legacyconnector.loader.LoaderFlags;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One stage of the modern-version chain (docs/wiki/Legacy-1.16-1.19-Plan.md): a pure data description of "a jar of {@link #source} becomes a jar of
 * {@link #target}", whose tables live in {@code legacyconnector/forward/<dir>/}. The transform classes are the engine; a stage only says where its
 * rows are and which package holds its migration helpers. Stages chain: {@code 1.15.2 -> 1.16.5 -> 1.17.1 -> 1.18.2 -> 1.19.2 -> 1.20.1 -> 1.21.1}; a jar of version V goes
 * through {@link #chainFrom(String)} in order.
 *
 * @param source        game version the stage reads
 * @param target        game version the stage produces (the next stage's source, or the host version)
 * @param dir           folder below {@code legacyconnector/forward/}
 * @param helperPackage internal package prefix (trailing slash) of the stage's static migration helpers, used by {@code mc-calls.tsv} rows
 */
public record ForwardStage(String source, String target, String dir, String helperPackage) {
    /** Stage D: Forge 1.20.1 jars to the 1.21.1 host. */
    public static final ForwardStage D_1201 = new ForwardStage("1.20.1", "1.21.1", "1.20.1", "dev/modding/legacyconnector/v1_20_1/migrate/");
    /** Stage C (1.19.2 to 1.20.1): runs for the jars the inspector marks {@code LegacyVersion.V1_19_2} ({@code Mc1192Jars}), then stage D. */
    public static final ForwardStage C_1192 = new ForwardStage("1.19.2", "1.20.1", "1.19.2", "dev/modding/legacyconnector/v1_19_2/migrate/");
    /** Stage B (1.18.2 to 1.19.2): runs for the jars the inspector marks {@code LegacyVersion.V1_18_2} ({@code Mc1182Jars}), then stages C and D. */
    public static final ForwardStage B_1182 = new ForwardStage("1.18.2", "1.19.2", "1.18.2", "dev/modding/legacyconnector/v1_18_2/migrate/");

    /** Stage A2 (1.17.1 to 1.18.2): runs for the jars the inspector marks {@code LegacyVersion.V1_17_1} ({@code Mc1171Jars}), then stages B, C and D. */
    public static final ForwardStage A2_1171 = new ForwardStage("1.17.1", "1.18.2", "1.17.1", "dev/modding/legacyconnector/v1_17_1/migrate/");

    /**
     * Stage A1 (1.16.5 to 1.17.1): runs for the jars the inspector marks {@code LegacyVersion.V1_16_5} ({@code Mc1165Jars}), then stages A2, B, C and D.
     * Its tables are keyed by Mojang's 1.16.5 names: {@link Mcp1165Names} renames the jar's MCP classes and SRG ids to those first.
     */
    public static final ForwardStage A1_1165 = new ForwardStage("1.16.5", "1.17.1", "1.16.5", "dev/modding/legacyconnector/v1_16_5/migrate/");

    /**
     * Stage A0 (1.15.2 to 1.16.5): runs for the jars the inspector marks {@code LegacyVersion.V1_15_2} ({@code Mc1152Jars}), then stages A1 to D. Its tables are
     * keyed by Mojang's 1.15.2 names ({@code Mcp1165Names.get("1.15.2")} renames the jar's MCP classes and SRG ids to those first); its rows name the
     * final (host) classes, like every stage's. docs/wiki/Legacy-1.15.2.md.
     */
    public static final ForwardStage A0_1152 = new ForwardStage("1.15.2", "1.16.5", "1.15.2", "dev/modding/legacyconnector/v1_15_2/migrate/");

    /**
     * Stage Z0 (1.14.4 to 1.15.2): runs for the jars the inspector marks {@code LegacyVersion.V1_14_4} ({@code Mc1144Jars}), then stages A0 to D. Its tables are
     * keyed by Mojang's 1.14.4 names ({@code Mcp1165Names.get("1.14.4")} renames the jar's MCP classes and SRG ids to those first); its rows name the final
     * (host) classes, like every stage's. docs/wiki/Legacy-1.14.4.md.
     */
    public static final ForwardStage Z0_1144 = new ForwardStage("1.14.4", "1.15.2", "1.14.4", "dev/modding/legacyconnector/v1_14_4/migrate/");

    /**
     * Stage Y0 (1.13.2 to 1.14.4): runs for the jars the inspector marks {@code LegacyVersion.V1_13_2} ({@code Mc1132Jars}), then stages Z0 to D. Mojang has no
     * 1.13.2 names, so its tables are keyed by Mojang's 1.14.4 names ({@code Mcp1165Names.get("1.13.2")}, joined by {@code mapping.SrgJoin1132}), and a member or
     * class 1.14.4 does not have by its SRG id or MCP name; its rows name the final (host) classes, like every stage's. docs/wiki/Legacy-1.13.2.md.
     */
    public static final ForwardStage Y0_1132 = new ForwardStage("1.13.2", "1.14.4", "1.13.2", "dev/modding/legacyconnector/v1_13_2/migrate/");

    /** All known stages, oldest first. */
    public static final List<ForwardStage> ALL = List.of(Y0_1132, Z0_1144, A0_1152, A1_1165, A2_1171, B_1182, C_1192, D_1201);

    /** Resource path of a table file of this stage, e.g. {@code legacyconnector/forward/1.20.1/mc-classes.tsv}. */
    public String resource(String file) {
        return "legacyconnector/forward/" + dir + "/" + file;
    }

    /** Opens a table file of this stage, or null when the stage has none. */
    public InputStream open(String file) {
        return ForwardStage.class.getClassLoader().getResourceAsStream(resource(file));
    }

    /** The whole file, or null when absent. */
    public byte[] read(String file) {
        try (InputStream in = open(file)) {
            return in == null ? null : in.readAllBytes();
        } catch (IOException e) {
            throw new IllegalStateException("Corrupt table " + resource(file), e);
        }
    }

    /**
     * The default source version: {@code gap.source}, default 1.20.1. The game never sets it; there the transformer takes the chain of each jar from its
     * {@code LegacyJar.sourceVersion} (1.19.2 jars run stage C first) and uses this only for jars without one. Offline tools set it to force a chain.
     */
    public static String sourceVersion() {
        return LoaderFlags.GAP_SOURCE.get("1.20.1");
    }

    /** The stages a jar of {@code version} goes through, in order, ending at the host version; empty for an unknown version. */
    public static List<ForwardStage> chainFrom(String version) {
        return chainFrom(ALL, version);
    }

    static List<ForwardStage> chainFrom(List<ForwardStage> all, String version) {
        List<ForwardStage> out = new ArrayList<>();
        String at = version;
        for (ForwardStage s : all) {
            if (s.source.equals(at)) {
                out.add(s);
                at = s.target;
            }
        }
        return out;
    }

    /**
     * Composes the rename maps of consecutive stages (one map per stage, oldest first) into one that takes a name of the FIRST version to the host's:
     * a name that stage 1 renames to X and stage 2 renames X to Y becomes {@code name -> Y}. A key of a later stage that no earlier stage produces
     * is kept as it is (the class did not change before that stage). Rows that end up mapping a name to itself are dropped. Pure renaming only: stages
     * with semantic steps (helpers, bridges) keep their own tables and run in order.
     */
    public static Map<String, String> composeRenames(List<Map<String, String>> perStage) {
        Map<String, String> out = new LinkedHashMap<>();
        for (Map<String, String> stage : perStage) {
            for (Map.Entry<String, String> e : out.entrySet()) {
                String next = stage.get(e.getValue());
                if (next != null) e.setValue(next);
            }
            for (Map.Entry<String, String> e : stage.entrySet()) out.putIfAbsent(e.getKey(), e.getValue());
        }
        out.entrySet().removeIf(e -> e.getKey().equals(e.getValue()));
        return out;
    }
}
