package dev.modding.legacyconnector.loader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Stand-in mods embedded in the distributable jar ({@code META-INF/legacyconnector/standins/}, each jar as plain entries through
 * {@link EmbeddedJar}, as the distributable carries no nested archives): modern mods that provide a modern
 * mod id on top of a hosted legacy mod, so add-ons written for the modern mod run on the legacy one. {@code index.txt} lists one per
 * line: {@code <jar file> <provided mod id> <legacy mod id>}. A stand-in is added when a legacy jar declares the legacy mod id, a native
 * mod of the pack names the modern id as a dependency (required or optional: something calls for it), and no installed native mod already
 * provides the modern id (a real install always wins). Without a mod that calls for it, the legacy mod and its own add-ons run alone. {@code -Dlegacyconnector.standins=false} turns
 * them all off. Development runs, which have no distributable jar, read them from the folder {@code -Dlegacyconnector.standinsDir} (the
 * build's {@code build/standins}, filled by {@code syncStandIns}).
 */
final class StandIns {
    private static final Logger LOG = LoggerFactory.getLogger("Legacy Connector");
    private static final String DIR = "/META-INF/legacyconnector/standins/";

    private StandIns() {}

    private record Entry(String file, String provides, String legacyId) {}

    static List<Path> select(Path cacheDir, List<LegacyJar> legacy, List<Path> nativeArchives) {
        if ("false".equalsIgnoreCase(LoaderFlags.STANDINS.get())) return List.of();
        List<Entry> entries = index();
        if (entries.isEmpty()) return List.of();
        Set<String> legacyIds = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (LegacyJar jar : legacy) for (LegacyModDecl mod : jar.mods) if (mod.legacyId != null) legacyIds.add(mod.legacyId);
        List<Path> out = new ArrayList<>();
        Set<String> nativeIds = null;
        Set<String> wanted = null;
        for (Entry e : entries) {
            if (!legacyIds.contains(e.legacyId)) continue;
            if (nativeIds == null) {
                nativeIds = new TreeSet<>();
                wanted = new TreeSet<>();
                nativeModIds(nativeArchives, nativeIds, wanted);
            }
            if (nativeIds.contains(e.provides)) {
                LOG.info("Legacy Connector: {} is installed, so the embedded {} stand-in on {} is not used", e.provides, e.provides, e.legacyId);
                continue;
            }
            if (!wanted.contains(e.provides)) {
                LOG.info("Legacy Connector: no mod of the pack calls for {}, so the embedded {} stand-in on {} is not used", e.provides, e.provides, e.legacyId);
                continue;
            }
            try {
                Path p = extract(cacheDir, e.file);
                if (p == null) continue;
                out.add(p);
                LOG.info("Legacy Connector: mod {} provided by the embedded stand-in on the legacy {} ({})", e.provides, e.legacyId, e.file);
            } catch (IOException ex) {
                LOG.error("Legacy Connector: could not extract the embedded stand-in {}", e.file, ex);
            }
        }
        return out;
    }

    private static InputStream open(String file) throws IOException {
        String dir = LoaderFlags.STANDINS_DIR.get();
        if (dir != null && !dir.isBlank()) {
            Path p = Path.of(dir).resolve(file);
            return Files.exists(p) ? Files.newInputStream(p) : null;
        }
        return StandIns.class.getResourceAsStream(DIR + file);
    }

    /** Lower-case modern mod ids a stand-in can provide, keyed by the lower-case legacy mod id it sits on. */
    static java.util.Map<String, String> providedIds() {
        java.util.Map<String, String> out = new java.util.HashMap<>();
        if ("false".equalsIgnoreCase(LoaderFlags.STANDINS.get())) return out;
        for (Entry e : index()) out.put(e.provides().toLowerCase(java.util.Locale.ROOT), e.legacyId().toLowerCase(java.util.Locale.ROOT));
        return out;
    }

    private static List<Entry> index() {
        List<Entry> out = new ArrayList<>();
        try (InputStream in = open("index.txt")) {
            if (in == null) return out;
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                String[] f = line.trim().split("\\s+");
                if (f.length == 3 && !f[0].startsWith("#")) out.add(new Entry(f[0], f[1], f[2]));
            }
        } catch (IOException e) {
            LOG.warn("Legacy Connector: unreadable stand-in index", e);
        }
        return out;
    }

    /** The mod ids the archives declare into {@code ids}, and the ids their dependency tables name into {@code wanted}. */
    private static void nativeModIds(List<Path> archives, Set<String> ids, Set<String> wanted) {
        for (Path archive : archives) {
            try (ZipFile zip = new ZipFile(archive.toFile())) {
                for (String name : new String[] {"META-INF/neoforge.mods.toml", "META-INF/mods.toml"}) {
                    ZipEntry entry = zip.getEntry(name);
                    if (entry == null) continue;
                    try (InputStream in = zip.getInputStream(entry)) {
                        String toml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                        ids.addAll(declaredModIds(toml));
                        wanted.addAll(dependencyIds(toml));
                    }
                }
            } catch (IOException e) {
                // not a readable mod archive: nothing it could provide
            }
        }
    }

    /** The mod ids a mods.toml depends on: {@code modId} keys inside {@code [[dependencies.<mod>]]} tables ({@link ModsToml}). */
    static List<String> dependencyIds(String toml) {
        return ModsToml.dependencyIds(toml);
    }

    /** The mod ids a mods.toml declares: {@code modId} keys inside {@code [[mods]]} tables only (dependency tables name other mods). */
    static List<String> declaredModIds(String toml) {
        return ModsToml.modIds(toml);
    }

    private static Path extract(Path cacheDir, String file) throws IOException {
        String stem = file.endsWith(".jar") ? file.substring(0, file.length() - 4) : file;
        String dir = LoaderFlags.STANDINS_DIR.get();
        if (dir == null || dir.isBlank()) {
            // the distributable: the jar is stored as plain entries
            EmbeddedJar embedded = EmbeddedJar.find(DIR + stem);
            if (embedded == null) return null;
            String hash = HexFormat.of().formatHex(embedded.sha256()).substring(0, 16);
            Path target = cacheDir.resolve("standin-" + stem + "-" + hash + ".jar");
            if (!Files.exists(target)) embedded.extract(target);
            return target;
        }
        try (InputStream in = open(file)) {
            if (in == null) return null;
            byte[] bytes = in.readAllBytes();
            String hash = HexFormat.of().formatHex(SplitPackageResolver.sha256().digest(bytes)).substring(0, 16);
            Path target = cacheDir.resolve("standin-" + stem + "-" + hash + ".jar");
            if (!Files.exists(target)) Files.write(target, bytes);
            return target;
        }
    }
}
