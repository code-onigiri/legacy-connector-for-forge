package dev.modding.legacyconnector.loader.transform;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import java.util.zip.ZipFile;
import dev.modding.legacyconnector.api.loader.LegacyClassPatcher;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Finds and runs addons' {@link LegacyClassPatcher}s: jars directly in the mods folder that name one in their service file. Each jar gets a
 * class loader whose parent is the loader's; a patcher that fails to load is logged and left out.
 */
public final class AddonClassPatchers {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/AddonPatches");
    static final String SERVICE = "META-INF/services/" + LegacyClassPatcher.class.getName();

    /** One patcher with the digest of the jar it came from. */
    record Loaded(LegacyClassPatcher patcher, String jar, byte[] digest) {}

    private static volatile List<Loaded> loaded = List.of();
    /** Classes (internal names) of the jars that hold a loaded patcher. */
    private static volatile Set<String> addonClasses = Set.of();
    /** Version -> target class -> patchers. */
    private static final Map<String, Map<String, List<Loaded>>> TARGETS = new ConcurrentHashMap<>();
    private static final List<URLClassLoader> LOADERS = new ArrayList<>();

    private AddonClassPatchers() {}

    /** Reads the mods folder once per launch (the locator calls it before translating). */
    public static synchronized void init(Path modsDir, Properties config) {
        TARGETS.clear();
        for (URLClassLoader old : LOADERS) {
            try {
                old.close();
            } catch (IOException ignored) {
                // a second launch in one JVM (tests): the old loaders are no longer used
            }
        }
        LOADERS.clear();
        if (!"true".equalsIgnoreCase(config.getProperty("addons.classPatches", "true").trim())) {
            loaded = List.of();
            addonClasses = Set.of();
            LOG.info("Addon class patches are off (addons.classPatches=false)");
            return;
        }
        List<Loaded> found = new ArrayList<>();
        Set<String> classes = new java.util.HashSet<>();
        List<Path> jars;
        try (Stream<Path> s = Files.list(modsDir)) {
            jars = s.filter(p -> p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar") && Files.isRegularFile(p)).sorted().toList();
        } catch (IOException e) {
            jars = List.of();
        }
        for (Path jar : jars) {
            if (!declares(jar)) continue;
            try {
                byte[] digest = sha256(jar);
                int before = found.size();
                URLClassLoader cl = new URLClassLoader(new URL[] {jar.toUri().toURL()}, LegacyClassPatcher.class.getClassLoader());
                LOADERS.add(cl);
                for (ServiceLoader.Provider<LegacyClassPatcher> provider : providers(ServiceLoader.load(LegacyClassPatcher.class, cl), jar)) {
                    try {
                        // ServiceLoader also asks the parent loader: only this jar's own patchers
                        if (provider.type().getClassLoader() != cl) continue;
                        LegacyClassPatcher p = provider.get();
                        p.configure(modsDir.toAbsolutePath().getParent());
                        String id = p.id();
                        if (id == null || !id.matches("[a-z0-9_]+")) {
                            LOG.warn("Addon class patcher {} of {} has no valid id; left out", provider.type().getName(), jar.getFileName());
                            continue;
                        }
                        if (!"true".equalsIgnoreCase(config.getProperty("addons.classPatches." + id, "true").trim())) {
                            LOG.info("Addon class patcher {} ({}) is off", id, jar.getFileName());
                            continue;
                        }
                        found.add(new Loaded(p, jar.getFileName().toString(), digest));
                    } catch (RuntimeException | LinkageError | ServiceConfigurationError e) {
                        // ServiceConfigurationError: the provider's constructor threw or the class is not a patcher
                        LOG.warn("Addon class patcher of {} failed to load: {}", jar.getFileName(), e.toString());
                    }
                }
                if (found.size() > before) classes.addAll(classesOf(jar));
            } catch (IOException | RuntimeException | LinkageError | ServiceConfigurationError e) {
                LOG.warn("Cannot read addon class patchers of {}: {}", jar.getFileName(), e.toString());
            }
        }
        loaded = List.copyOf(found);
        addonClasses = Set.copyOf(classes);
        if (!found.isEmpty()) {
            LOG.info("Addon class patchers: {}", found.stream().map(l -> l.patcher().id() + " (" + l.jar() + ")").toList());
        }
    }

    /**
     * The providers a jar's service file names. A line naming a missing class, a class that is not a patcher or a class file that cannot be
     * defined makes the service loader throw while it lists them: that line is logged and the rest are still read.
     */
    private static List<ServiceLoader.Provider<LegacyClassPatcher>> providers(ServiceLoader<LegacyClassPatcher> loader, Path jar) {
        List<ServiceLoader.Provider<LegacyClassPatcher>> out = new ArrayList<>();
        java.util.Iterator<ServiceLoader.Provider<LegacyClassPatcher>> it = loader.stream().iterator();
        for (int errors = 0; errors < 64; ) {
            try {
                if (!it.hasNext()) break;
                out.add(it.next());
            } catch (ServiceConfigurationError | LinkageError e) {
                // LinkageError: the named class is there but cannot be defined (a malformed or incompatible class file)
                errors++;
                LOG.warn("Addon class patcher entry of {} cannot be read: {}", jar.getFileName(), e.toString());
            }
        }
        return out;
    }

    private static Set<String> classesOf(Path jar) {
        Set<String> out = new java.util.HashSet<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            zip.stream().map(java.util.zip.ZipEntry::getName)
                    .filter(n -> n.endsWith(".class") && !n.startsWith("META-INF/") && !n.equals("module-info.class"))
                    .forEach(n -> out.add(n.substring(0, n.length() - 6)));
        } catch (IOException e) {
            // unreadable: its classes count as absent, as without the hook
        }
        return out;
    }

    /** Whether {@code name} (internal) is a class of a jar that holds a loaded patcher. */
    public static boolean providesClass(String name) {
        return addonClasses.contains(name);
    }

    private static boolean declares(Path jar) {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            return zip.getEntry(SERVICE) != null;
        } catch (IOException e) {
            return false;
        }
    }

    private static byte[] sha256(Path file) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            try (InputStream in = Files.newInputStream(file)) {
                byte[] buf = new byte[1 << 16];
                int n;
                while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            }
            return md.digest();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Target class -> patchers, for a version. */
    private static Map<String, List<Loaded>> targets(String version) {
        return TARGETS.computeIfAbsent(version, v -> {
            Map<String, List<Loaded>> map = new LinkedHashMap<>();
            for (Loaded l : loaded) {
                try {
                    Set<String> t = l.patcher().targets(v);
                    if (t != null) for (String name : t) map.computeIfAbsent(name.replace('.', '/'), k -> new ArrayList<>()).add(l);
                } catch (RuntimeException | LinkageError e) {
                    LOG.warn("Addon class patcher {} failed to name its targets for {}: {}", l.patcher().id(), v, e.toString());
                }
            }
            return map;
        });
    }

    /** Whether any patcher is loaded. */
    public static boolean any() {
        return !loaded.isEmpty();
    }

    /** Applies the patchers that target {@code node}; returns their report lines (each prefixed with the patcher's id). */
    public static List<String> apply(ClassNode node, String version) {
        return apply(node, null, version);
    }

    /**
     * Applies the patchers that target {@code node} by its translated name or by {@code originalName}, its name in the legacy jar (they differ
     * for a class the translation moved: a default-package class, a relocated root, a package shared between versions); returns their
     * report lines (each prefixed with the patcher's id).
     */
    public static List<String> apply(ClassNode node, String originalName, String version) {
        if (loaded.isEmpty()) return List.of();
        Map<String, List<Loaded>> targets = targets(version);
        List<Loaded> patchers = targets.get(node.name);
        if (originalName != null && !originalName.equals(node.name)) {
            List<Loaded> byOriginal = targets.get(originalName);
            if (byOriginal != null) {
                List<Loaded> both = new ArrayList<>(patchers == null ? List.of() : patchers);
                for (Loaded l : byOriginal) if (!both.contains(l)) both.add(l);
                patchers = both;
            }
        }
        if (patchers == null) return List.of();
        List<String> notes = new ArrayList<>();
        for (Loaded l : patchers) {
            ClassNode backup = new ClassNode();
            node.accept(backup);
            try {
                List<String> lines = l.patcher().patch(node, version);
                if (lines != null) for (String line : lines) notes.add("[" + l.patcher().id() + "] " + line);
            } catch (RuntimeException | LinkageError e) {
                restore(node, backup);
                notes.add("[" + l.patcher().id() + "] skipped for " + node.name + " (" + e + ")");
                LOG.warn("Addon class patcher {} failed on {}: {}", l.patcher().id(), node.name, e.toString());
            }
        }
        return notes;
    }

    /** Puts {@code backup}'s content back into {@code node} (same object: the caller holds it). */
    private static void restore(ClassNode node, ClassNode backup) {
        node.methods.clear();
        node.fields.clear();
        node.interfaces = new ArrayList<>(backup.interfaces);
        node.innerClasses = new ArrayList<>(backup.innerClasses);
        node.version = backup.version;
        node.access = backup.access;
        node.name = backup.name;
        node.signature = backup.signature;
        node.superName = backup.superName;
        node.methods.addAll(backup.methods);
        node.fields.addAll(backup.fields);
        node.visibleAnnotations = backup.visibleAnnotations;
        node.invisibleAnnotations = backup.invisibleAnnotations;
        node.sourceFile = backup.sourceFile;
        node.outerClass = backup.outerClass;
        node.outerMethod = backup.outerMethod;
        node.outerMethodDesc = backup.outerMethodDesc;
        node.nestHostClass = backup.nestHostClass;
        node.nestMembers = backup.nestMembers;
        node.permittedSubclasses = backup.permittedSubclasses;
        node.recordComponents = backup.recordComponents;
        node.visibleTypeAnnotations = backup.visibleTypeAnnotations;
        node.invisibleTypeAnnotations = backup.invisibleTypeAnnotations;
        node.attrs = backup.attrs;
        node.module = backup.module;
        node.sourceDebug = backup.sourceDebug;
    }

    /**
     * Adds to a jar's cache key, for each patcher target the jar holds, the target's name, the patcher's id and the digest of the patcher's
     * jar, and nothing when it holds none: an addon update re-translates only the jars it patches, and a patcher whose config moves it from
     * one class of a jar to another re-translates that jar. A target matches a class of the jar by the class's name in the jar or by the name
     * the translation gives it ({@link #originalsOf}). {@code version} is the version the patchers are asked for: the jar's source version.
     */
    public static void updateDigest(MessageDigest md, Path jar, String version) {
        if (loaded.isEmpty()) return;
        Map<String, List<Loaded>> targets = targets(version);
        if (targets.isEmpty()) return;
        java.util.Set<String> digests = new java.util.TreeSet<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (var e : targets.entrySet()) {
                boolean held = zip.getEntry(e.getKey() + ".class") != null;
                for (String original : originalsOf(e.getKey())) held |= zip.getEntry(original + ".class") != null;
                if (!held) continue;
                for (Loaded l : e.getValue()) digests.add(e.getKey() + ">" + l.patcher().id() + "=" + HexFormat.of().formatHex(l.digest()));
            }
        } catch (IOException e) {
            return;
        }
        for (String d : digests) md.update(("|patch:" + d).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * The possible names in the legacy jar of a class the translation moved, from its translated name; empty when the name is not a moved
     * one: {@code legacyconnector_extra/<mod>/root/X} (a default-package class {@code X}), {@code legacyconnector_extra/<mod>/a/B} (a relocated
     * root) and {@code legacyconnector_relocated/<version>/a/B} (a package shared between versions).
     */
    static List<String> originalsOf(String translated) {
        for (String root : List.of("legacyconnector_extra/", "legacyconnector_relocated/")) {
            if (!translated.startsWith(root)) continue;
            int slash = translated.indexOf('/', root.length());
            if (slash < 0) return List.of();
            String rest = translated.substring(slash + 1);
            if (rest.isEmpty()) return List.of();
            if (root.equals("legacyconnector_extra/") && rest.startsWith("root/") && rest.length() > 5 && rest.indexOf('/', 5) < 0) {
                return List.of(rest.substring(5), rest);
            }
            return List.of(rest);
        }
        return List.of();
    }

}
