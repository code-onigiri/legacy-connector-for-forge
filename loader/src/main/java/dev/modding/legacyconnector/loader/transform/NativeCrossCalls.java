package dev.modding.legacyconnector.loader.transform;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import dev.modding.legacyconnector.loader.LegacyJar;
import dev.modding.legacyconnector.loader.LegacyVersion;
import dev.modding.legacyconnector.loader.shim.ClassInfo;
import dev.modding.legacyconnector.loader.shim.ShimIndex;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Native 1.21.1 mods calling a library that runs here as a hosted 1.12.2 or 1.7.10 jar. A mod written for the library's 1.21.1 release finds the
 * hosted jar's classes under the same names (legacy jars keep their package names), but every method that takes or returns a game object names
 * the old version's class ({@code worksWith(World, BlockPos, EnumFacing)} where the 1.21.1 release has {@code worksWith(Level, BlockPos, Direction)}),
 * so the native call ends in {@code NoSuchMethodError} and the native class's override is never called.
 *
 * <p>While the mods are discovered, {@link #prepare} lists the classes of the native jars whose constant pool names a class only a hosted legacy jar
 * has. When the game loads one of them, the loader's coremod ({@code NativeCrossCallsCoreMod}) hands it to {@link #rewrite}: the same cross-version
 * rewrite legacy versions use between themselves ({@link CrossVersionCalls#applyNative}), with the native class's modern game types converted to the
 * hosted version's at each call and in a bridge for each override. Calls whose descriptors hold no game types link as they are.
 *
 * <p>Limits: an API whose names changed between the releases is not matched (the call still fails, now at link time with the member named); a
 * subclass of a rewritten native class gets no bridges of its own; values typed {@code Object} or as a collection are passed unconverted.
 * Jar-in-Jar jars of native mods are scanned too (a mod shipped as a thin jar around its real one), two levels deep.
 */
public final class NativeCrossCalls {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/NativeCrossCalls");
    private static final String CACHE = "native-cross-calls.txt";

    /** A jar of native classes: a file of the mods folder, or a Jar-in-Jar jar inside one ({@code nested}: entry paths, outermost first). */
    record Unit(Path file, List<String> nested) {
        String key() {
            try {
                return file.toAbsolutePath() + "|" + Files.size(file) + "|" + Files.getLastModifiedTime(file).toMillis() + (nested.isEmpty() ? "" : "!" + String.join("!", nested));
            } catch (IOException e) {
                return null;
            }
        }

        String label() {
            return nested.isEmpty() ? file.getFileName().toString() : file.getFileName() + "!" + nested.get(nested.size() - 1);
        }

        /** Every entry of the unit (name and bytes), in jar order. */
        void each(java.util.function.BiConsumer<String, byte[]> visit) throws IOException {
            if (nested.isEmpty()) {
                try (ZipFile zip = new ZipFile(file.toFile())) {
                    var en = zip.entries();
                    while (en.hasMoreElements()) {
                        ZipEntry e = en.nextElement();
                        if (e.isDirectory()) continue;
                        try (InputStream in = zip.getInputStream(e)) {
                            visit.accept(e.getName(), in.readAllBytes());
                        }
                    }
                }
                return;
            }
            byte[] bytes;
            try (ZipFile zip = new ZipFile(file.toFile())) {
                ZipEntry e = zip.getEntry(nested.get(0));
                if (e == null) return;
                try (InputStream in = zip.getInputStream(e)) {
                    bytes = in.readAllBytes();
                }
            }
            for (int i = 1; i < nested.size() && bytes != null; i++) bytes = entry(bytes, nested.get(i));
            if (bytes != null) entries(bytes, visit);
        }
    }

    private record State(CrossVersionFit.Result fit, ShimIndex shim, BiFunction<LegacyVersion, String, String> linkDesc, Map<String, Unit> targets) {}

    private static volatile State state;
    private static final Map<Unit, Map<String, ClassInfo>> PEERS = new ConcurrentHashMap<>();
    private static final AtomicInteger REWRITTEN = new AtomicInteger();

    private NativeCrossCalls() {}

    /**
     * Finds the native classes to rewrite. {@code hosted}: the legacy jars that load; {@code candidates}: the jars of the mods folder (legacy ones
     * and the layer's own jar are told apart and skipped). Results per native jar are cached in {@code cacheDir} by jar size, time and the hosted
     * classes' fingerprint.
     */
    public static void prepare(List<LegacyJar> hosted, List<Path> candidates, ShimIndex shim, BiFunction<LegacyVersion, String, String> linkDesc, Path cacheDir) {
        state = null;
        called = Set.of();
        List<Unit> natives = new ArrayList<>();
        Set<String> nativePackages = ConcurrentHashMap.newKeySet();
        for (Path p : candidates) {
            try (ZipFile zip = new ZipFile(p.toFile())) {
                // a native mod, or a thin native jar that only carries its real one as Jar-in-Jar (no metadata of its own); a legacy jar has
                // Forge's mods.toml or mcmod.info instead
                boolean thin = zip.getEntry("META-INF/jarjar/metadata.json") != null && zip.getEntry("META-INF/mods.toml") == null
                        && zip.getEntry("mcmod.info") == null;
                if (zip.getEntry("META-INF/mods.toml") == null && !thin) continue;
                if (zip.getEntry("dev/modding/legacyconnector/LegacyConnector.class") != null) continue; // the layer's own runtime
            } catch (IOException | RuntimeException e) {
                continue; // not a readable jar: FML reports it
            }
            collect(new Unit(p, List.of()), natives, nativePackages);
        }
        if (natives.isEmpty()) return;
        ClassLoader game = NativeCrossCalls.class.getClassLoader();
        // a class the game's own class path holds (a library a legacy jar bundles a copy of, such as JNA) is that library's, not the hosted jar's
        CrossVersionFit.Result fit = CrossVersionFit.forNative(hosted, nativePackages, c -> game != null && game.getResource(c + ".class") != null);
        if (fit.owners().isEmpty()) return;
        String fingerprint = Integer.toHexString(new TreeMap<>(fit.owners()).hashCode());
        Path cacheFile = cacheDir == null ? null : cacheDir.resolve(CACHE);
        Map<String, List<String>> cached = readCache(cacheFile, fingerprint);
        Map<String, List<String>> found = new ConcurrentHashMap<>();
        natives.parallelStream().forEach(u -> {
            String key = u.key();
            List<String> hit = key == null ? null : cached.get(key);
            found.put(key == null ? u.toString() : key, hit != null ? hit : scan(u, fit.owners().keySet()));
        });
        writeCache(cacheFile, fingerprint, found);
        Map<String, Unit> targets = new HashMap<>();
        Map<String, Integer> perJar = new TreeMap<>();
        Set<String> named = new HashSet<>();
        for (Unit u : natives) {
            String key = u.key();
            List<String> classes = new ArrayList<>();
            for (String c : found.getOrDefault(key == null ? u.toString() : key, List.of())) {
                if (c.startsWith("@")) named.add(c.substring(1));
                else classes.add(c);
            }
            for (String c : classes) targets.put(c.replace('/', '.'), u);
            if (!classes.isEmpty()) perJar.put(u.label(), classes.size());
        }
        if (targets.isEmpty()) return;
        // the hosted mods these classes call: their postInit waits for the native mods' common setup (the runtime's LegacyLifecycle)
        Set<String> calledMods = new java.util.TreeSet<>();
        for (String c : named) {
            LegacyJar j = fit.classes().jarOf(c);
            if (j != null) for (var m : j.mods) if (m.legacyId != null) calledMods.add(m.legacyId.toLowerCase(java.util.Locale.ROOT));
        }
        called = Set.copyOf(calledMods);
        state = new State(fit, shim, linkDesc, Collections.unmodifiableMap(targets));
        LOG.info("Legacy Connector: {} classes of native mods call classes of hosted legacy jars; their game objects are converted at those calls: {}",
                targets.size(), perJar);
        if (!called.isEmpty()) LOG.info("Legacy Connector: native mods call {}; their postInit runs after the native mods' common setup", called);
    }

    private static volatile Set<String> called = Set.of();

    /** The legacy ids (lower case) of the hosted mods whose classes native mods call; empty when none (or before {@link #prepare}). */
    public static Set<String> calledMods() {
        return called;
    }

    /** Adds {@code u} and the Jar-in-Jar jars inside it (two levels) to {@code out}, and the packages their classes are in to {@code packages}. */
    private static void collect(Unit u, List<Unit> out, Set<String> packages) {
        out.add(u);
        List<String> inner = new ArrayList<>();
        try {
            u.each((n, b) -> {
                int slash = n.lastIndexOf('/');
                if (n.endsWith(".class") && slash > 0 && !n.startsWith("META-INF/")) packages.add(n.substring(0, slash));
                else if (n.startsWith("META-INF/jarjar/") && n.endsWith(".jar")) inner.add(n);
            });
        } catch (IOException | RuntimeException e) {
            LOG.debug("Legacy Connector: could not read {}: {}", u.label(), e.toString());
        }
        if (u.nested().size() >= 2) return;
        for (String n : inner) {
            List<String> path = new ArrayList<>(u.nested());
            path.add(n);
            collect(new Unit(u.file(), List.copyOf(path)), out, packages);
        }
    }

    /** The bytes of one entry of a jar held in memory, or null. */
    private static byte[] entry(byte[] jar, String name) throws IOException {
        try (var in = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(jar))) {
            for (ZipEntry e; (e = in.getNextEntry()) != null; ) if (e.getName().equals(name)) return in.readAllBytes();
        }
        return null;
    }

    private static void entries(byte[] jar, java.util.function.BiConsumer<String, byte[]> visit) throws IOException {
        try (var in = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(jar))) {
            for (ZipEntry e; (e = in.getNextEntry()) != null; ) if (!e.isDirectory()) visit.accept(e.getName(), in.readAllBytes());
        }
    }

    /** The binary names ({@code a.b.C}) of the native classes to rewrite; empty when none (or before {@link #prepare}). */
    public static Set<String> targets() {
        State s = state;
        return s == null ? Set.of() : s.targets().keySet();
    }

    /** Rewrites one native class (see the class comment); returns whether it changed. */
    public static boolean rewrite(ClassNode node) {
        State s = state;
        if (s == null) return false;
        Unit unit = s.targets().get(node.name.replace('/', '.'));
        if (unit == null) return false;
        Hierarchy hierarchy = new Hierarchy(s.shim(), NativeCrossCalls.class.getClassLoader(), peers(unit), LegacyVersion.V1_20_1);
        hierarchy.addLocal(ClassInfo.of(node));
        CrossVersionCalls.Result r;
        try {
            r = CrossVersionCalls.applyNative(node, s.fit(), hierarchy, s.shim(), s.linkDesc());
        } catch (RuntimeException e) {
            LOG.warn("Legacy Connector: could not convert the calls of native class {} into hosted legacy classes: {}", node.name, e.toString());
            return false;
        }
        if (!r.changed()) return false;
        int n = REWRITTEN.incrementAndGet();
        LOG.debug("Legacy Connector: native class {}: {} call(s) and {} bridge(s) to hosted legacy classes", node.name, r.calls(), r.bridges());
        if (n == 1) LOG.info("Legacy Connector: converting native mods' calls into hosted legacy classes (first: {})", node.name);
        return true;
    }

    /**
     * The internal names of the unit's classes whose constant pool names one of {@code hosted}, sorted, then the hosted classes they name, each
     * prefixed with {@code @}.
     */
    static List<String> scan(Unit unit, Set<String> hosted) {
        List<String> out = new ArrayList<>();
        Set<String> named = new java.util.TreeSet<>();
        try {
            unit.each((n, b) -> {
                if (!n.endsWith(".class") || n.startsWith("META-INF/") || n.endsWith("module-info.class")) return;
                if (named(b, hosted, named)) out.add(n.substring(0, n.length() - ".class".length()));
            });
        } catch (IOException | RuntimeException e) {
            LOG.debug("Legacy Connector: could not scan {} for calls into hosted legacy classes: {}", unit.label(), e.toString());
        }
        Collections.sort(out);
        for (String c : named) out.add("@" + c);
        return out;
    }

    static boolean namesAny(byte[] classFile, Set<String> hosted) {
        return named(classFile, hosted, new HashSet<>());
    }

    /** Whether the class file's constant pool has a class entry (or a descriptor) naming one of {@code hosted}. */
    static boolean named(byte[] classFile, Set<String> hosted, Set<String> out) {
        boolean any = false;
        ClassReader r;
        try {
            r = new ClassReader(classFile);
        } catch (RuntimeException notAClass) {
            return false;
        }
        char[] buf = new char[r.getMaxStringLength()];
        for (int i = 1; i < r.getItemCount(); i++) {
            int off = r.getItem(i);
            if (off == 0) continue; // the second slot of a long or double
            int tag = classFile[off - 1];
            if (tag == 7) { // CONSTANT_Class
                String name = r.readUTF8(off, buf);
                if (name == null) continue;
                if (name.startsWith("[")) {
                    int l = name.indexOf('L');
                    if (l < 0) continue;
                    name = name.substring(l + 1, name.length() - 1);
                }
                if (hosted.contains(name)) {
                    out.add(name);
                    any = true;
                }
            } else if (tag == 12) { // CONSTANT_NameAndType: a field or method typed with a hosted class
                String desc = r.readUTF8(off + 2, buf);
                if (desc != null) any |= descNames(desc, hosted, out);
            }
        }
        return any;
    }

    private static boolean descNames(String desc, Set<String> hosted, Set<String> out) {
        boolean any = false;
        for (int i = desc.indexOf('L'); i >= 0; i = desc.indexOf('L', i + 1)) {
            int end = desc.indexOf(';', i);
            if (end < 0) return any;
            String c = desc.substring(i + 1, end);
            if (hosted.contains(c)) {
                out.add(c);
                any = true;
            }
            i = end;
        }
        return any;
    }

    /** The unit's classes (declarations only) as hierarchy peers, read once per unit that has a class to rewrite. */
    private static Map<String, ClassInfo> peers(Unit unit) {
        return PEERS.computeIfAbsent(unit, u -> {
            Map<String, ClassInfo> out = new HashMap<>();
            try {
                u.each((n, b) -> {
                    if (!n.endsWith(".class") || n.startsWith("META-INF/")) return;
                    try {
                        ClassNode c = new ClassNode();
                        new ClassReader(b).accept(c, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                        out.put(c.name, ClassInfo.of(c));
                    } catch (RuntimeException notAClass) {
                        // skipped
                    }
                });
            } catch (IOException | RuntimeException e) {
                LOG.debug("Legacy Connector: could not read {}: {}", u.label(), e.toString());
            }
            return out;
        });
    }

    /** Cache file: a fingerprint line, then per jar {@code key\tclass,class,...}. */
    private static Map<String, List<String>> readCache(Path file, String fingerprint) {
        Map<String, List<String>> out = new HashMap<>();
        if (file == null || !Files.isRegularFile(file)) return out;
        try {
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            if (lines.isEmpty() || !lines.get(0).equals(fingerprint)) return out;
            for (String l : lines.subList(1, lines.size())) {
                int tab = l.lastIndexOf('\t');
                if (tab < 0) continue;
                String v = l.substring(tab + 1);
                out.put(l.substring(0, tab), v.isEmpty() ? List.of() : List.of(v.split(",")));
            }
        } catch (IOException | RuntimeException e) {
            out.clear();
        }
        return out;
    }

    private static void writeCache(Path file, String fingerprint, Map<String, List<String>> found) {
        if (file == null) return;
        StringBuilder sb = new StringBuilder(fingerprint).append('\n');
        for (var e : new TreeMap<>(found).entrySet()) sb.append(e.getKey()).append('\t').append(String.join(",", e.getValue())).append('\n');
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(CACHE + ".tmp");
            Files.writeString(tmp, sb, StandardCharsets.UTF_8);
            Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException e) {
            LOG.debug("Legacy Connector: could not write {}: {}", file, e.toString());
        }
    }
}
