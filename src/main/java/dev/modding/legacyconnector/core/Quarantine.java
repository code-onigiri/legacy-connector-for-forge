package dev.modding.legacyconnector.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Writer of the quarantine list the loader reads at the next start.
 */
public final class Quarantine {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Quarantine");

    private Quarantine() {}

    public static void install(Set<String> modIds) {
        // Forge 1.20.1 does not expose NeoForge 1.21's ModLoadingIssue list; runtime quarantine uses recordNow/mark.
    }

    public static void recordNow(String modId, String reason) {
        if (!LegacyConfig.quarantineEnabled()) return;
        Path dir = FMLPaths.GAMEDIR.get().resolve(".legacyconnector");
        String jar = loaded(dir.resolve("loaded-1201.tsv")).get(modId);
        if (jar == null) return;
        try {
            Path file = dir.resolve("quarantine.tsv");
            List<String> lines = new ArrayList<>();
            if (Files.isRegularFile(file)) lines.addAll(Files.readAllLines(file, StandardCharsets.UTF_8));
            lines.removeIf(l -> l.startsWith(modId + "\t"));
            lines.add(modId + "\t" + jar + "\t" + clean(reason));
            Files.write(file, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOG.warn("Could not write the quarantine list: {}", e.toString());
        }
    }

    public static synchronized void mark(String modId, String reason) {
        if (modId == null || !LegacyConfig.quarantineEnabled()) return;
        String text = reason == null ? "" : reason.replaceAll("[\\t\\r\\n]+", " ");
        write(Map.of(modId, text));
    }

    private static synchronized void write(Map<String, String> failed) {
        if (failed.isEmpty()) return;
        Path dir = FMLPaths.GAMEDIR.get().resolve(".legacyconnector");
        Map<String, String> loaded = loaded(dir.resolve("loaded-1201.tsv"));
        List<String> lines = new ArrayList<>();
        try {
            Path file = dir.resolve("quarantine.tsv");
            if (Files.isRegularFile(file)) lines.addAll(Files.readAllLines(file, StandardCharsets.UTF_8));
            for (Map.Entry<String, String> e : failed.entrySet()) {
                String jar = loaded.get(e.getKey());
                if (jar == null) continue;
                lines.removeIf(l -> l.startsWith(e.getKey() + "\t"));
                lines.add(e.getKey() + "\t" + jar + "\t" + clean(e.getValue()));
                LOG.error("Legacy Connector will leave {} out on the next launch: {}", e.getKey(), e.getValue());
            }
            Files.write(file, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOG.warn("Could not write the quarantine list: {}", e.toString());
        }
    }

    public static final String CLIENT_ONLY = "client-only: ";

    public static String clientOnlyReason(Throwable t) {
        if (t == null || !net.minecraftforge.fml.loading.FMLEnvironment.dist.isDedicatedServer()) return null;
        for (int i = 0; t != null && i < 16; i++, t = t.getCause() == t ? null : t.getCause()) {
            String m = t.getMessage();
            if (m == null) continue;
            java.util.regex.Matcher c = java.util.regex.Pattern.compile("load class (\\S+) for invalid dist DEDICATED_SERVER").matcher(m);
            if (c.find()) return CLIENT_ONLY + "loading it needs the client class " + c.group(1).replace('/', '.') + " on a dedicated server";
        }
        return null;
    }

    private static String clean(String reason) {
        return reason == null ? "" : reason.replaceAll("[\\t\\r\\n]+", " ");
    }

    static Map<String, String> loaded(Path file) {
        Map<String, String> out = new LinkedHashMap<>();
        try {
            if (!Files.isRegularFile(file)) return out;
            for (String l : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                int tab = l.indexOf('\t');
                if (tab > 0 && tab < l.length() - 1) out.putIfAbsent(l.substring(0, tab), l.substring(tab + 1));
            }
        } catch (IOException ignored) {}
        return out;
    }
}
