package dev.modding.legacyconnector.loader;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Native bridging of 1.12.2 APIs ({@code experimental.nativeApiLibraries} in {@code config/legacyconnector.properties}, on by default).
 * A 1.12.2 mod whose mod id a native NeoForge 1.21.1 mod of the pack already holds
 * (the same mod, ported) is not run: the native mod owns the id, its content and its lifecycle. The jar stays where it is (it is not moved
 * or changed) and serves the 1.12.2 add-ons as the native mod's API library ({@link LegacyApiLibraries1122#addInPlace}): they
 * link against the original classes, and the runtime fills the library's object holders with the native mod's blocks and items
 * ({@code v1_12_2/bridge/ApiLibraryHolders1122}); mod-specific adapters of such libraries (loader {@code transform/compat}) also run only then.
 *
 * <p>A jar that registers nothing itself ({@link #registersNothing}: a pure code library) and that
 * another 1.12.2 mod requires keeps running beside the native build as {@code <id>_legacy}: the
 * native mod has no content of it to own, and its add-ons need what its own startup sets up (a block model library's blockstate loader and sprite lists;
 * without them its add-ons' machines and tanks were plain blocks). One that no mod requires (a map, a key binding or tooltip mod) would only do
 * everything twice beside its port, so it is not run.
 *
 * <p>With {@code experimental.nativeApiLibraries = false}, both copies are left as they are and a warning names the clash. Jars a library bridge replaces (JEI, Baubles, ...) are
 * left to the bridge. {@code mods.nativeApi.exclude = id, id} keeps a jar running as a mod.
 */
public final class NativeSuccessorApis1122 {
    private static final Logger LOG = LoggerFactory.getLogger("Legacy Connector");
    /** The config key of the switch (read by the loader at startup). */
    public static final String KEY = "experimental.nativeApiLibraries";
    private static volatile boolean enabled;

    private NativeSuccessorApis1122() {}

    /** Whether native bridging of 1.12.2 API libraries is on for this launch (set by {@link #apply}). */
    public static boolean enabled() {
        return enabled;
    }

    public static void apply(Path modsDir, List<LegacyJar> legacy, Set<String> modernIds, List<LibraryBridges.Bridge> bridges) {
        java.util.Properties config = LibraryBridges.readConfig(modsDir);
        enabled = !"false".equalsIgnoreCase(config.getProperty(KEY, "true").strip());
        if (modernIds == null || modernIds.isEmpty()) return;
        Set<String> natives = new java.util.HashSet<>();
        for (String m : modernIds) natives.add(m.toLowerCase(Locale.ROOT));
        Set<String> exclude = new java.util.TreeSet<>();
        for (String v : config.getProperty("mods.nativeApi.exclude", "").split(",")) {
            if (!v.isBlank()) exclude.add(v.strip().toLowerCase(Locale.ROOT));
        }
        Path apiDir = modsDir.resolve("1.12.2").resolve("api");
        for (LegacyJar jar : List.copyOf(legacy)) {
            if (jar.version != LegacyVersion.V1_12_2 || !jar.hasMods() || jar.path == null) continue;
            if (jar.path.getParent() != null && jar.path.getParent().equals(apiDir)) continue;
            if (LibraryBridges.replacing(jar, bridges) != null) continue;
            String id = jar.mods.get(0).modernId().toLowerCase(Locale.ROOT);
            if (exclude.contains(id)) continue;
            // every mod of the jar is held natively: a jar that also holds a mod the pack has no native build of must still run
            if (!jar.mods.stream().allMatch(m -> natives.contains(LibraryBridges.alias(m.modernId()).toLowerCase(Locale.ROOT)))) continue;
            if (!enabled) {
                LOG.warn("Legacy Connector: {} (1.12.2) and a native mod both hold the mod id '{}'; remove one of them, or remove {} = false to run the "
                        + "1.12.2 jar as the native mod's API library for its 1.12.2 add-ons", jar.path.getFileName(), id, KEY);
                continue;
            }
            if (requiredByAnother(jar, legacy) && registersNothing(jar.path)) {
                LOG.info("Legacy Connector: {} (1.12.2) runs beside the native mod '{}': it is a library without content of its own that other 1.12.2 mods require", jar.path.getFileName(), id);
                continue;
            }
            legacy.remove(jar);
            if (!java.nio.file.Files.exists(apiDir.resolve(jar.path.getFileName()))) LegacyApiLibraries1122.addInPlace(jar.path);
            LOG.info("Legacy Connector: {} (1.12.2) is not loaded because the native mod '{}' is installed; it serves its 1.12.2 add-ons as the API library",
                    jar.path.getFileName(), id);
        }
    }

    /** Whether another 1.12.2 jar of the pack names a mod of this one as a required dependency: it is a library of theirs. */
    static boolean requiredByAnother(LegacyJar library, List<LegacyJar> jars) {
        Set<String> ids = new java.util.HashSet<>();
        for (LegacyModDecl m : library.mods) {
            if (m.legacyId != null) ids.add(m.legacyId.toLowerCase(Locale.ROOT));
            ids.add(m.modernId().toLowerCase(Locale.ROOT));
        }
        for (LegacyJar other : jars) {
            if (other == library || other.version != LegacyVersion.V1_12_2) continue;
            for (LegacyModDecl m : other.mods) {
                for (LegacyDependencies.Dep d : LegacyDependencies.parse(m.dependencies)) if (d.required() && ids.contains(d.id().toLowerCase(Locale.ROOT))) return true;
            }
        }
        return false;
    }

    private static final byte[][] REGISTERING = {
            "net/minecraftforge/event/RegistryEvent$Register".getBytes(java.nio.charset.StandardCharsets.UTF_8),
            "net/minecraftforge/fml/common/registry/GameRegistry".getBytes(java.nio.charset.StandardCharsets.UTF_8)};

    /**
     * Whether a mod jar brings no content into the game: no blockstate or item model file, and no class that names Forge's registry event or
     * {@code GameRegistry}. False when the jar cannot be read.
     */
    static boolean registersNothing(Path path) {
        try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(path.toFile())) {
            boolean classes = false;
            for (var entry : (Iterable<java.util.zip.ZipEntry>) zip.stream().map(e -> (java.util.zip.ZipEntry) e)::iterator) {
                String name = entry.getName();
                if (name.startsWith("assets/") && !entry.isDirectory() && (name.contains("/blockstates/") || name.contains("/models/item/"))) return false;
                if (!name.endsWith(".class")) continue;
                classes = true;
                byte[] bytes;
                try (var in = zip.getInputStream(entry)) {
                    bytes = in.readAllBytes();
                }
                for (byte[] use : REGISTERING) if (contains(bytes, use)) return false;
            }
            return classes;
        } catch (java.io.IOException | RuntimeException e) {
            return false;
        }
    }

    private static boolean contains(byte[] in, byte[] what) {
        outer:
        for (int i = 0; i <= in.length - what.length; i++) {
            for (int j = 0; j < what.length; j++) if (in[i + j] != what[j]) continue outer;
            return true;
        }
        return false;
    }
}
