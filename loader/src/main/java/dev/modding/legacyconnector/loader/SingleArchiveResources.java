package dev.modding.legacyconnector.loader;

import cpw.mods.niofs.union.UnionFileSystem;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraftforge.forgespi.locating.IModFile;

/** Resource namespaces in the actual mounted filesystem of our single-path translated archives. */
public final class SingleArchiveResources {
    private record Entry(java.nio.file.FileSystem filesystem, Set<String> namespaces) {}
    private static final Map<Object, Entry> ENTRIES = Collections.synchronizedMap(new IdentityHashMap<>());
    private SingleArchiveResources() {}

    static void record(IModFile file, Path path) {
        try {
            if (file == null || !Files.isRegularFile(path)) return;
            Path root = file.getSecureJar().getRootPath();
            if (!(root.getFileSystem() instanceof UnionFileSystem union)) return;
            if (union.getFilesystemFilter() != null && !(union.getFilesystemFilter() instanceof OverlayJars.Filter)) return;
            Set<String> namespaces = new HashSet<>();
            collect(root.resolve("assets"), namespaces);
            collect(root.resolve("legacyconnector_raw/assets"), namespaces);
            ENTRIES.put(file, new Entry(union, Set.copyOf(namespaces)));
        } catch (IOException | RuntimeException e) {
            // Unknown filesystems remain on the ordinary lookup path.
        }
    }

    private static void collect(Path assets, Set<String> namespaces) throws IOException {
        if (Files.notExists(assets)) return;
        try (var dirs = Files.list(assets)) {
            for (var it = dirs.iterator(); it.hasNext();) {
                Path child = it.next();
                if (Files.readAttributes(child, java.nio.file.attribute.BasicFileAttributes.class).isDirectory())
                    namespaces.add(child.getFileName().toString());
            }
        }
    }

    /** Unknown or closed filesystems must always be probed by the caller. */
    public static boolean mayContain(Object file, String namespace) {
        Entry entry = ENTRIES.get(file);
        return entry == null || !entry.filesystem().isOpen() || entry.namespaces().contains(namespace);
    }
}
