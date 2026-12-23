package dev.modding.legacyconnector.loader.transform;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The Forge universal jar of a legacy version, whose binary patches ({@link ForgeBinPatches}) turn the vanilla classes of
 * {@link VanillaJar} into the classes legacy coremods were written against. Like the vanilla jar it is never shipped: it is taken from a
 * launcher's library folder or {@code .legacyconnector/vanilla/}, or downloaded once from Forge's own Maven repository (the same
 * {@code coremods.downloadVanilla} switch). Only the exact official file is accepted (SHA-1).
 */
public final class ForgeJar {
    private static final Logger LOG = LoggerFactory.getLogger("Legacy Connector");

    /** The last Forge build of each legacy version the scan needs (the builds packs ran) and its SHA-1 (Forge's Maven). */
    private record Build(String version, String sha1) {}

    private static final java.util.Map<String, Build> BUILDS = java.util.Map.of(
            "1.7.10", new Build("1.7.10-10.13.4.1614-1.7.10", "25fd97f72beca728112256938e03e8105b1b78cc"),
            "1.12.2", new Build("1.12.2-14.23.5.2860", "029250575d3aa2cf80b56dffb66238a1eeaea2ac"));

    private ForgeJar() {}

    /** Whether the scan of this Minecraft version uses Forge's patches. */
    static boolean knows(String mc) {
        return BUILDS.containsKey(mc);
    }

    /** The patches of the Forge universal jar for {@code mc} ({@link #find}), unpacked once and cached; {@link ForgeBinPatches#NONE} without the jar. */
    public static ForgeBinPatches patches(Path gameDir, Path jar, String mc) {
        if (jar == null) return ForgeBinPatches.NONE;
        Path cache = gameDir.resolve(".legacyconnector").resolve("vanilla").resolve("forge-" + BUILDS.get(mc).version() + "-binpatches.jar");
        return ForgeBinPatches.read(jar, cache);
    }

    static String url(String mc) {
        String version = BUILDS.get(mc).version();
        return "https://maven.minecraftforge.net/net/minecraftforge/forge/" + version + "/forge-" + version + "-universal.jar";
    }

    /** The jar where a launcher or an earlier run left it, without downloading and without a log line; null when there is none. */
    static Path findLocal(Path gameDir, String mc) {
        return find(gameDir, null, mc);
    }

    /** The jar, or null (after one log line). */
    public static Path find(Path gameDir, Properties config, String mc) {
        Build build = BUILDS.get(mc);
        if (build == null) return null;
        String file = "forge-" + build.version() + "-universal.jar";
        Path own = gameDir.resolve(".legacyconnector").resolve("vanilla").resolve(file);
        String library = "libraries/net/minecraftforge/forge/" + build.version() + "/" + file;
        List<Path> candidates = new ArrayList<>();
        candidates.add(own);
        String home = System.getProperty("user.home", "");
        String appData = System.getenv("APPDATA");
        if (appData != null) {
            candidates.add(Path.of(appData, ".minecraft", library));
            candidates.add(Path.of(appData, "PrismLauncher", library));
            candidates.add(Path.of(appData, "MultiMC", library));
        }
        if (!home.isEmpty()) {
            candidates.add(Path.of(home, ".minecraft", library));
            candidates.add(Path.of(home, "Library", "Application Support", "minecraft", library));
            candidates.add(Path.of(home, "Library", "Application Support", "PrismLauncher", library));
            candidates.add(Path.of(home, ".local", "share", "PrismLauncher", library));
            candidates.add(Path.of(home, "curseforge", "minecraft", "Install", library));
        }
        // Prism and MultiMC instances: <root>/instances/<name>/.minecraft
        Path root = gameDir.toAbsolutePath().normalize();
        for (int i = 0; i < 3 && root != null; i++) root = root.getParent();
        if (root != null) candidates.add(root.resolve(library));
        for (Path p : candidates) {
            try {
                if (Files.isRegularFile(p) && build.sha1().equals(sha1(p))) return p;
            } catch (IOException | RuntimeException e) {
                LOG.debug("Legacy Connector: {} could not be read: {}", p, e.toString());
            }
        }
        if (config == null) return null;
        if (!"true".equalsIgnoreCase(config.getProperty("coremods.downloadVanilla", "true").trim())) {
            LOG.info("Legacy Connector: the Forge {} jar was not found and coremods.downloadVanilla is off: legacy coremods are shown Minecraft's classes "
                    + "without Forge's changes, so their patches of Forge-changed code are not replayed (copy {} to {})", mc, file, own);
            return null;
        }
        String url = url(mc);
        try {
            Files.createDirectories(own.getParent());
            Path part = own.resolveSibling(own.getFileName() + ".part");
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build();
            HttpResponse<Path> response = client.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60)).build(),
                    HttpResponse.BodyHandlers.ofFile(part));
            if (response.statusCode() == 200 && build.sha1().equals(sha1(part))) {
                Files.move(part, own, StandardCopyOption.REPLACE_EXISTING);
                LOG.info("Legacy Connector: downloaded the Forge {} jar from Forge's Maven to {} (coremods.downloadVanilla)", mc, own);
                return own;
            }
            Files.deleteIfExists(part);
            LOG.warn("Legacy Connector: the Forge {} jar could not be downloaded (HTTP {} or a wrong checksum)", mc, response.statusCode());
        } catch (IOException | RuntimeException e) {
            LOG.warn("Legacy Connector: the Forge {} jar could not be downloaded: {}", mc, e.toString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return null;
    }

    private static String sha1(Path file) throws IOException {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-1");
            try (var in = Files.newInputStream(file)) {
                byte[] buf = new byte[1 << 16];
                for (int n; (n = in.read(buf)) > 0; ) md.update(buf, 0, n);
            }
            return java.util.HexFormat.of().formatHex(md.digest());
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }
}
