package dev.modding.legacyconnector.core.pack;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Every file under {@code assets/} of the loaded mod files, listed once. Asset translation asks the game class loader for tens of
 * thousands of {@code assets/...} paths; such a path lies in no Java package, so each lookup scans every module of the layer through
 * the union file system (the largest cost of the 1.12 asset phase at startup). Mod files do not change while the game runs, so one
 * listing answers those lookups directly.
 *
 * <p>Answers stay those of the class loader: a path held by exactly one mod file is read from it; a path two files hold, and any path
 * of a namespace no listed file has assets for (a library outside the mod list), still goes to the class loader. A namespace some
 * listed file has assets for, but not this path, is absent.
 */
public final class ModAssetIndex {
    private ModAssetIndex() {}

    /** Marks a path more than one mod file holds: the class loader decides which one wins. */
    private static final Object SHARED = new Object();

    private record Index(Map<String, Object> files, Set<String> namespaces) {}

    private static volatile Index index;
    private static volatile boolean failed;

    private static Index index() {
        Index i = index;
        if (i != null || failed) return i;
        synchronized (ModAssetIndex.class) {
            if (index != null || failed) return index;
            try {
                var list = net.minecraftforge.fml.ModList.get();
                if (list == null) return null;
                Map<String, Object> files = new ConcurrentHashMap<>(1 << 17);
                Set<String> namespaces = ConcurrentHashMap.newKeySet();
                list.getModFiles().parallelStream().forEach(info -> {
                    Path root = info.getFile().findResource("assets");
                    if (root == null || !Files.isDirectory(root)) return;
                    try (var walk = Files.walk(root)) {
                        walk.forEach(f -> {
                            if (f.equals(root)) return;
                            String rel = root.relativize(f).toString().replace('\\', '/');
                            if (rel.indexOf('/') < 0) {
                                namespaces.add(rel);
                                return;
                            }
                            if (!Files.isRegularFile(f)) return;
                            files.merge("assets/" + rel, f, (a, b) -> a.equals(b) ? a : SHARED);
                        });
                    } catch (IOException | RuntimeException e) {
                        throw new IllegalStateException(e);
                    }
                });
                index = new Index(files, namespaces);
                return index;
            } catch (RuntimeException | LinkageError e) {
                failed = true;
                return null;
            }
        }
    }

    private static volatile Map<String, java.util.List<String>> byNamespace;

    /** Every listed path under {@code assets/<namespace>/}, for work that reads a namespace's files up front; empty when unlisted. */
    public static java.util.List<String> paths(String namespace) {
        Map<String, java.util.List<String>> by = byNamespace;
        if (by == null) {
            Index i = index();
            if (i == null) return java.util.List.of();
            synchronized (ModAssetIndex.class) {
                if (byNamespace == null) {
                    Map<String, java.util.List<String>> out = new java.util.HashMap<>();
                    for (String path : i.files().keySet()) {
                        int slash = path.indexOf('/', 7);
                        if (slash > 7) out.computeIfAbsent(path.substring(7, slash), k -> new java.util.ArrayList<>()).add(path);
                    }
                    byNamespace = out;
                }
                by = byNamespace;
            }
        }
        return by.getOrDefault(namespace, java.util.List.of());
    }

    /** True or false when the listing settles it, null when only the class loader can tell. */
    private static Boolean known(String path) {
        if (!path.startsWith("assets/")) return null;
        Index i = index();
        if (i == null) return null;
        Object hit = i.files().get(path);
        if (hit == SHARED) return null;
        if (hit != null) return Boolean.TRUE;
        int slash = path.indexOf('/', 7);
        if (slash < 0) return null;
        return i.namespaces().contains(path.substring(7, slash)) ? Boolean.FALSE : null;
    }

    /** Whether the class loader would find {@code path}. */
    public static boolean exists(String path, ClassLoader loader) {
        Boolean k = known(path);
        return k != null ? k : loader.getResource(path) != null;
    }

    /** The class loader's stream for {@code path}, or null when it has none. */
    public static InputStream open(String path, ClassLoader loader) {
        Boolean k = known(path);
        if (k == null) return loader.getResourceAsStream(path);
        if (!k) return null;
        try {
            return Files.newInputStream((Path) index.files().get(path));
        } catch (IOException | RuntimeException e) {
            return loader.getResourceAsStream(path);
        }
    }
}
