package dev.modding.legacyconnector.loader.transform;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.function.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Which original jars {@link CoremodHookScan} had to do without, per Minecraft version, kept in the translation cache ({@code coremod-scan-missed.txt}:
 * version TAB jar). What the scan finds is part of every translated jar of that version and of the hook lists beside them, so a set translated without a jar
 * stays without those hooks until it is translated again: that happens at the first start that finds the jar.
 */
public final class CoremodScanNotes {
    private static final Logger LOG = LoggerFactory.getLogger("Legacy Connector");
    public static final String FILE = "coremod-scan-missed.txt";
    static final String MINECRAFT = "minecraft", FORGE = "forge";

    private final Path file;
    private final Map<String, Set<String>> missed = new TreeMap<>();

    public CoremodScanNotes(Path cacheDir) {
        this.file = cacheDir.resolve(FILE);
        if (!Files.isRegularFile(file)) return;
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String[] f = line.split("\t");
                if (f.length == 2) missed.computeIfAbsent(f[0], k -> new TreeSet<>()).add(f[1]);
            }
        } catch (IOException e) {
            LOG.debug("Legacy Connector: {} could not be read", file, e);
        }
    }

    /** What the scan of a version did without; an empty set: nothing. */
    public synchronized void scanned(String mc, Set<String> without) {
        Set<String> was = without.isEmpty() ? missed.remove(mc) : missed.put(mc, new TreeSet<>(without));
        if (without.equals(was) || was == null && without.isEmpty()) return;
        StringBuilder text = new StringBuilder();
        missed.forEach((version, jars) -> jars.forEach(jar -> text.append(version).append('\t').append(jar).append('\n')));
        try {
            if (text.length() == 0) Files.deleteIfExists(file);
            else {
                Files.createDirectories(file.getParent());
                Files.writeString(file, text, StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            LOG.warn("Legacy Connector: {} could not be written: {}", file.getFileName(), e.toString());
        }
    }

    /** Whether the translations of this version lack what a scan with all jars would find. */
    public synchronized boolean incomplete(String mc) {
        return missed.containsKey(mc);
    }

    public synchronized Set<String> versions() {
        return new TreeSet<>(missed.keySet());
    }

    /**
     * The versions to translate again because a jar their scan did without is there now; their notes go, and the new scan writes its own. A version none of
     * whose mods ({@code withCoremods}) has a coremod any more needs no scan.
     *
     * @param missingNow the jars of a version that still cannot be had (this may download them)
     */
    public synchronized Set<String> retry(Collection<String> withCoremods, Function<String, Set<String>> missingNow) {
        Set<String> out = new TreeSet<>();
        for (String mc : versions()) {
            if (!withCoremods.contains(mc)) scanned(mc, Set.of());
            else if (!missingNow.apply(mc).containsAll(missed.get(mc))) {
                scanned(mc, Set.of());
                out.add(mc);
            }
        }
        return out;
    }

    /** Whether the player lets the layer download the original jars ({@code coremods.downloadVanilla}). */
    public static boolean mayDownload(Properties config) {
        return "true".equalsIgnoreCase(config.getProperty("coremods.downloadVanilla", "true").trim());
    }

    /** How long a start waits to learn that there is no internet. */
    private static final Duration PATIENCE = Duration.ofSeconds(2);

    /**
     * {@link #missing} for a later start: looks where the jars may lie by now, and tries the download only when its host answers, as this is asked at
     * every start until the jars are there.
     */
    public static Function<String, Set<String>> missingNow(Path gameDir, Properties config) {
        Map<String, Boolean> hosts = new HashMap<>(); // asked once a start, however many versions wait
        return mc -> missingNow(mc, mayDownload(config), v -> VanillaJar.findLocal(gameDir, v), v -> ForgeJar.findLocal(gameDir, v),
                url -> hosts.computeIfAbsent(URI.create(url).getHost(), h -> answers(url, PATIENCE)), v -> VanillaJar.find(gameDir, config, v), v -> ForgeJar.find(gameDir, config, v));
    }

    static Set<String> missingNow(String mc, boolean download, Function<String, Path> localVanilla, Function<String, Path> localForge, Predicate<String> answers,
            Function<String, Path> vanilla, Function<String, Path> forge) {
        Set<String> missing = missing(localVanilla.apply(mc), localForge.apply(mc), mc);
        if (missing.isEmpty() || !download || !answers.test(missing.contains(MINECRAFT) ? VanillaJar.url(mc) : ForgeJar.url(mc))) return missing;
        return missing(vanilla.apply(mc), forge.apply(mc), mc);
    }

    /** Whether the host of {@code url} answers at all within {@code patience}, the name lookup included (which no timeout of the HTTP client covers). */
    static boolean answers(String url, Duration patience) {
        CompletableFuture<Boolean> answer = new CompletableFuture<>();
        Thread asking = new Thread(() -> {
            try {
                HttpClient client = HttpClient.newBuilder().connectTimeout(patience).build();
                client.send(HttpRequest.newBuilder(URI.create(url)).timeout(patience).method("HEAD", HttpRequest.BodyPublishers.noBody()).build(),
                        HttpResponse.BodyHandlers.discarding());
                answer.complete(true);
            } catch (IOException | InterruptedException | RuntimeException e) {
                answer.complete(false);
            }
        }, "legacyconnector-host-check");
        asking.setDaemon(true);
        asking.start();
        try {
            return answer.get(patience.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (ExecutionException | TimeoutException e) {
            return false;
        }
    }

    /** The original jars of a version that cannot be had, after looking for them and trying the download. */
    public static Set<String> missing(Path vanillaJar, Path forgeJar, String mc) {
        Set<String> out = new TreeSet<>();
        if (vanillaJar == null) out.add(MINECRAFT);
        if ((vanillaJar == null || forgeJar == null) && ForgeJar.knows(mc)) out.add(FORGE);
        return out;
    }
}
