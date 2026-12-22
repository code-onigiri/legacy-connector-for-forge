package dev.modding.legacyconnector.loader.transform;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

/**
 * Class files of the libraries the host gives every mod once the game layer exists (MixinExtras, nested in NeoForge's own jar), for
 * the legacy coremod pass, which runs before that layer. Under LaunchWrapper all of these were one class path, so coremod plugins
 * check a library's presence by its class file ({@code getResource("/com/llamalad7/mixinextras/...class")}, GTNHLib's check for a
 * current UniMixins) and failed here although the library is there when their mod runs. Only class files are answered, and never the
 * game's own (Minecraft, NeoForge, FML): those a legacy plugin must not see.
 */
final class HostLibraries {
    private static final Set<String> GAME_JARS = Set.of("neoforge-", "minecraft-", "client-", "server-", "forge-");
    private static volatile Map<String, Library> index;

    private HostLibraries() {}

    /** A class file of a host library, or null. {@code path} is a resource path ({@code com/x/Y.class}, no leading slash). */
    static URL classFile(String path) {
        if (!path.endsWith(".class") || hidden(path)) return null;
        Library library = index().get(path);
        if (library == null) return null;
        byte[] bytes = library.read(path);
        return bytes == null ? null : url("legacyconnector-host:/" + path, bytes);
    }

    /** A URL that reads the given bytes (served class files have no file of their own). */
    static URL url(String spec, byte[] bytes) {
        try {
            return new URL(null, spec, new java.net.URLStreamHandler() {
                @Override
                protected java.net.URLConnection openConnection(URL u) {
                    return new java.net.URLConnection(u) {
                        @Override
                        public void connect() {
                        }

                        @Override
                        public InputStream getInputStream() {
                            return new ByteArrayInputStream(bytes);
                        }
                    };
                }
            });
        } catch (java.net.MalformedURLException e) {
            return null;
        }
    }

    static boolean hidden(String path) {
        return path.startsWith("net/minecraft/") || path.startsWith("net/minecraftforge/") || path.startsWith("net/neoforged/") || path.startsWith("cpw/mods/")
                || path.startsWith("com/mojang/") || path.startsWith("java/") || path.startsWith("javax/") || path.startsWith("jdk/")
                || path.startsWith("sun/") || path.startsWith("dev/modding/legacyconnector/") || path.startsWith("legacyconnector/");
    }

    private static Map<String, Library> index() {
        Map<String, Library> map = index;
        if (map == null) {
            synchronized (HostLibraries.class) {
                map = index;
                if (map == null) {
                    map = new java.util.HashMap<>();
                    for (Library library : discover(classPath(), forgeJar())) {
                        for (String name : library.classFiles()) if (!hidden(name)) map.putIfAbsent(name, library);
                    }
                    index = map;
                }
            }
        }
        return map;
    }

    /**
     * The jars FML keeps out of its own layers for the game layer ({@code ignoreList}: MixinExtras in a development launch), then the jars
     * nested in the game jars' and NeoForge's {@code META-INF/jarjar/}.
     */
    static List<Library> discover(List<Path> classPath, Path hostJar) {
        List<Library> out = new ArrayList<>();
        List<Path> nestedIn = new ArrayList<>();
        for (Path jar : classPath) {
            String name = jar.getFileName().toString();
            if (GAME_JARS.stream().anyMatch(name::startsWith)) nestedIn.add(jar);
            else if (deferred(name)) out.add(new Plain(jar));
        }
        if (hostJar != null && !nestedIn.contains(hostJar)) nestedIn.add(hostJar);
        for (Path jar : nestedIn) {
            try (ZipFile zip = new ZipFile(jar.toFile())) {
                for (var e = zip.entries(); e.hasMoreElements(); ) {
                    ZipEntry entry = e.nextElement();
                    if (!entry.getName().startsWith("META-INF/jarjar/") || !entry.getName().endsWith(".jar")) continue;
                    try (InputStream in = zip.getInputStream(entry)) {
                        out.add(new Nested(in.readAllBytes()));
                    }
                }
            } catch (IOException | RuntimeException ignored) {
                // an unreadable jar offers nothing
            }
        }
        return out;
    }

    /** A jar FML's {@code ignoreList} defers to the game layer. */
    private static boolean deferred(String name) {
        String list = System.getProperty("ignoreList");
        if (list == null) return false;
        for (String prefix : list.split(",")) if (!prefix.isBlank() && name.startsWith(prefix.trim())) return true;
        return false;
    }

    private static List<Path> classPath() {
        Set<String> entries = new LinkedHashSet<>();
        try {
            for (String key : new String[] {"legacyClassPath", "java.class.path"}) {
                String inline = System.getProperty(key);
                if (inline != null) for (String s : inline.split(java.io.File.pathSeparator)) if (!s.isBlank()) entries.add(s.trim());
            }
            String file = System.getProperty("legacyClassPath.file");
            if (file != null && Files.isRegularFile(Path.of(file))) {
                for (String s : Files.readAllLines(Path.of(file))) if (!s.isBlank()) entries.add(s.trim());
            }
        } catch (IOException | RuntimeException ignored) {
            // what was read so far
        }
        List<Path> out = new ArrayList<>();
        for (String e : entries) {
            try {
                Path p = Path.of(e);
                if (e.endsWith(".jar") && Files.isRegularFile(p)) out.add(p);
            } catch (RuntimeException ignored) {
                // not a path
            }
        }
        return out;
    }

    /** Forge's jar in a production launch: {@code <libraryDirectory>/net/minecraftforge/forge/<mc>-<forge>/forge-<mc>-<forge>-universal.jar}. */
    private static Path forgeJar() {
        try {
            String dir = System.getProperty("libraryDirectory");
            if (dir == null) return null;
            Object info = Class.forName("net.minecraftforge.fml.loading.FMLLoader").getMethod("versionInfo").invoke(null);
            String version = (String) info.getClass().getMethod("mcAndForgeVersion").invoke(info);
            Path jar = Path.of(dir, "net", "minecraftforge", "forge", version, "forge-" + version + "-universal.jar");
            return Files.isRegularFile(jar) ? jar : null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return null;
        }
    }

    interface Library {
        byte[] read(String path);

        List<String> classFiles();
    }

    private record Plain(Path jar) implements Library {
        @Override
        public List<String> classFiles() {
            try (ZipFile zip = new ZipFile(jar.toFile())) {
                return zip.stream().map(ZipEntry::getName).filter(n -> n.endsWith(".class")).toList();
            } catch (IOException | RuntimeException e) {
                return List.of();
            }
        }

        @Override
        public byte[] read(String path) {
            try (ZipFile zip = new ZipFile(jar.toFile())) {
                ZipEntry entry = zip.getEntry(path);
                if (entry == null) return null;
                try (InputStream in = zip.getInputStream(entry)) {
                    return in.readAllBytes();
                }
            } catch (IOException | RuntimeException e) {
                return null;
            }
        }
    }

    /** A nested jar's class files, kept in memory (the host's few nested libraries are small). */
    private static final class Nested implements Library {
        private final byte[] jar;
        private volatile Map<String, byte[]> entries;

        Nested(byte[] jar) {
            this.jar = jar;
        }

        @Override
        public List<String> classFiles() {
            return List.copyOf(entries().keySet());
        }

        @Override
        public byte[] read(String path) {
            return entries().get(path);
        }

        private Map<String, byte[]> entries() {
            Map<String, byte[]> map = entries;
            if (map == null) {
                map = new ConcurrentHashMap<>();
                try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(jar))) {
                    for (ZipEntry e; (e = in.getNextEntry()) != null; ) {
                        if (e.getName().endsWith(".class")) map.put(e.getName(), in.readAllBytes());
                    }
                } catch (IOException ignored) {
                    // what was read so far
                }
                entries = map;
            }
            return map;
        }
    }
}
