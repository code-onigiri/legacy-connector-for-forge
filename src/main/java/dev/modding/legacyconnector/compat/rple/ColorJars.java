package dev.modding.legacyconnector.compat.rple;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The block colors registered by the jars in the user's mods folders: RPLE's own default table, read from the user's copy of it (nothing of
 * it is shipped here), then what other mods register through its API. Jars without such calls are remembered in a small file, so only new or
 * changed jars are searched on later starts.
 */
final class ColorJars {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Light");
    private static final String DEFAULTS = "com/falsepattern/rple/internal/RPLEDefaultValues";
    private static final String CACHE_VERSION = "# jars without colored light registrations, 1";

    /** In the order RPLE applied them: its defaults first, later calls win. */
    final List<ColorizerCalls.Call> calls = new ArrayList<>();
    int unreadable;
    /** RPLE's jar, null when the user has none. */
    Path rple;
    /** RPLE's own named colors (constant name to {@code 0xRGB}), read from its jar; empty without it. */
    Map<String, Integer> palette = Map.of();
    /** Mod jars other than RPLE's that register colors. */
    final List<String> registering = new ArrayList<>();

    private ColorJars() {}

    /** @param cache file that remembers the jars without registrations, or null */
    static ColorJars scan(List<Path> folders, Path cache) {
        ColorJars out = new ColorJars();
        Set<String> known = readCache(cache);
        Set<String> without = new TreeSet<>();
        List<Path> rest = new ArrayList<>();
        for (Path jar : jars(folders)) {
            String key = key(jar);
            if (known.contains(key)) without.add(key);
            else if (out.rple == null && hasDefaults(jar)) out.rple = jar;
            else rest.add(jar);
        }
        try (ZipFile rpleZip = out.rple == null ? null : new ZipFile(out.rple.toFile())) {
            if (rpleZip != null) {
                ColorizerCalls reader = new ColorizerCalls(name -> bytes(rpleZip, name));
                reader.read(bytes(rpleZip, DEFAULTS));
                out.add(reader);
                out.palette = Map.copyOf(reader.colorFields("com/falsepattern/rple/api/common/color/DefaultColor"));
            }
            for (Path jar : rest) {
                if (out.readMod(jar, rpleZip)) out.registering.add(jar.getFileName().toString());
                else without.add(key(jar));
            }
        } catch (IOException | RuntimeException ex) {
            LOG.warn("Block light colors of {} cannot be read: {}", out.rple, ex.toString());
        }
        if (!without.equals(known)) writeCache(cache, without);
        return out;
    }

    private static List<Path> jars(List<Path> folders) {
        List<Path> out = new ArrayList<>();
        for (Path folder : folders) {
            if (!Files.isDirectory(folder)) continue;
            try (Stream<Path> files = Files.list(folder)) {
                files.filter(f -> f.getFileName().toString().endsWith(".jar") && Files.isRegularFile(f)).sorted().forEach(out::add);
            } catch (IOException | RuntimeException ex) {
                LOG.warn("Mods folder {} cannot be searched for block light colors: {}", folder, ex.toString());
            }
        }
        return out;
    }

    private void add(ColorizerCalls reader) {
        calls.addAll(reader.calls);
        unreadable += reader.unreadable;
    }

    /** Reads the jar's registrations; whether it has any. */
    private boolean readMod(Path jar, ZipFile rpleZip) {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            Function<String, byte[]> classes = name -> {
                byte[] own = bytes(zip, name);
                return own != null || rpleZip == null ? own : bytes(rpleZip, name);
            };
            ColorizerCalls reader = new ColorizerCalls(classes);
            for (var entries = zip.entries(); entries.hasMoreElements(); ) {
                ZipEntry e = entries.nextElement();
                // a bundled copy of the API declares the methods, it registers nothing
                if (!e.getName().endsWith(".class") || e.getName().startsWith("com/falsepattern/rple/")) continue;
                byte[] bytes = bytes(zip, e);
                if (ColorizerCalls.mentions(bytes)) reader.read(bytes);
            }
            add(reader);
            return !reader.calls.isEmpty() || reader.unreadable > 0;
        } catch (IOException | RuntimeException ex) {
            LOG.debug("{} cannot be searched for block light colors", jar, ex); // a broken jar is reported by the loader
            return false;
        }
    }

    private static boolean hasDefaults(Path jar) {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            return zip.getEntry(DEFAULTS + ".class") != null;
        } catch (IOException | RuntimeException ex) {
            return false;
        }
    }

    private static byte[] bytes(ZipFile zip, String className) {
        ZipEntry entry = zip.getEntry(className + ".class");
        return entry == null ? null : bytes(zip, entry);
    }

    private static byte[] bytes(ZipFile zip, ZipEntry entry) {
        try (InputStream in = zip.getInputStream(entry)) {
            return in.readAllBytes();
        } catch (IOException ex) {
            throw new java.io.UncheckedIOException(ex);
        }
    }

    private static String key(Path jar) {
        try {
            return jar.getFileName() + "|" + Files.size(jar) + "|" + Files.getLastModifiedTime(jar).toMillis();
        } catch (IOException ex) {
            return jar.getFileName() + "|?";
        }
    }

    private static Set<String> readCache(Path cache) {
        try {
            if (cache == null || !Files.isRegularFile(cache)) return Set.of();
            List<String> lines = Files.readAllLines(cache, StandardCharsets.UTF_8);
            return lines.isEmpty() || !lines.get(0).equals(CACHE_VERSION) ? Set.of() : new HashSet<>(lines.subList(1, lines.size()));
        } catch (IOException ex) {
            return Set.of(); // the jars are searched again
        }
    }

    private static void writeCache(Path cache, Set<String> jars) {
        if (cache == null) return;
        try {
            Files.createDirectories(cache.getParent());
            List<String> lines = new ArrayList<>();
            lines.add(CACHE_VERSION);
            lines.addAll(jars);
            Files.write(cache, lines, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            LOG.debug("{} cannot be written, the jars are searched again next time", cache, ex);
        }
    }
}
