package dev.modding.legacyconnector.compat.kubejs;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import dev.modding.legacyconnector.compat.kubejs.zen.ZenTranslator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Translates the legacy ZenScript folders ({@code legacy-scripts/1.7.10}, {@code legacy-scripts/1.12.2}) into KubeJS server scripts under
 * an output folder ({@code <version>/<path>.js}), removing outputs whose source is gone. A file's translation diagnostics are logged when
 * it is translated, so once per change rather than on every reload. No KubeJS types.
 */
public final class ZenScriptFiles {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/ZenScript");

    /** Source text by output file, from the last translation: an unchanged file is not translated (or logged) again. */
    private static final Map<Path, String> LAST = new ConcurrentHashMap<>();

    /** What a translation pass did. */
    public record Report(int files, int translated, int diagnostics, List<Path> outputs) {}

    private ZenScriptFiles() {}

    public static Report translate(Path scriptsRoot, Path outRoot, List<String> versions) throws IOException {
        Files.createDirectories(outRoot);
        Set<Path> keep = new HashSet<>();
        List<Path> outputs = new ArrayList<>();
        int files = 0, translated = 0, diagnostics = 0;
        for (String version : versions) {
            Path dir = scriptsRoot.resolve(version);
            if (!Files.isDirectory(dir)) continue;
            List<Path> sources;
            try (Stream<Path> s = Files.walk(dir)) {
                sources = s.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".zs")).sorted().toList();
            }
            for (Path src : sources) {
                files++;
                String rel = dir.relativize(src).toString().replace('\\', '/');
                Path out = outRoot.resolve(version).resolve(rel.substring(0, rel.length() - 3) + ".js");
                keep.add(out.toAbsolutePath().normalize());
                outputs.add(out);
                String text;
                try {
                    text = Files.readString(src, StandardCharsets.UTF_8);
                } catch (IOException e) {
                    LOG.warn("Could not read {}: {}", src, e.toString());
                    continue;
                }
                if (text.equals(LAST.get(out)) && Files.isRegularFile(out)) continue;
                ZenTranslator.Result r = ZenTranslator.translate(text, version, rel);
                Files.createDirectories(out.getParent());
                Files.writeString(out, r.js(), StandardCharsets.UTF_8);
                LAST.put(out, text);
                translated++;
                diagnostics += r.diagnostics().size();
                for (ZenTranslator.Diagnostic d : r.diagnostics()) {
                    LOG.warn("legacy-scripts/{}/{}:{}: {}", version, rel, d.line(), d.message());
                }
            }
        }
        // outputs of deleted or renamed scripts
        try (Stream<Path> s = Files.walk(outRoot)) {
            for (Path p : s.filter(p -> p.toString().endsWith(".js")).toList()) {
                if (!keep.contains(p.toAbsolutePath().normalize())) {
                    Files.deleteIfExists(p);
                    LAST.remove(p);
                }
            }
        }
        return new Report(files, translated, diagnostics, outputs);
    }
}
