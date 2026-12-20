package dev.modding.legacyconnector.loader;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A jar that only declares mixin configs ({@code MixinConfigs} with Mixin's own {@code TweakClass}, no {@code @Mod}, no coremod). 1.7.10
 * mods split themselves this way to load their mixins after their coremod (Solaris: {@code solaris-mixins.jar} holds
 * {@code mixins.solaris.json} and its refmap, the mixin classes are in the main jar). Such a jar is skipped (its tweaker cannot run
 * here); its configs are given to the jar that holds the config's mixin package, which applies them as if it had declared them.
 */
final class MixinOnlyJars {
    private static final Logger LOG = LoggerFactory.getLogger("Legacy Connector");

    private MixinOnlyJars() {}

    /**
     * @param dirs the legacy mod folders: a jar without classes is not a legacy jar of the set (nothing tells its version), so mixin-only
     *             jars are also looked for there
     */
    static void adopt(List<LegacyJar> legacy, List<java.nio.file.Path> dirs) {
        java.util.Set<java.nio.file.Path> known = new java.util.HashSet<>();
        for (LegacyJar jar : legacy) known.add(jar.path.toAbsolutePath().normalize());
        for (java.nio.file.Path dir : dirs) {
            if (!java.nio.file.Files.isDirectory(dir)) continue;
            try (var files = java.nio.file.Files.list(dir)) {
                for (java.nio.file.Path file : (Iterable<java.nio.file.Path>) files::iterator) {
                    String n = file.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
                    if (!n.endsWith(".jar") || known.contains(file.toAbsolutePath().normalize())) continue;
                    adoptFrom(legacy, file, null);
                }
            } catch (IOException e) {
                LOG.debug("Legacy Connector: could not list {}: {}", dir, e.toString());
            }
        }
        for (LegacyJar donor : legacy) {
            if (donor.hasMods() || donor.coreModClass != null) continue;
            adoptFrom(legacy, donor.existing(), donor);
        }
    }

    /**
     * True for a jar that only declares mixin configs (Mixin's tweaker, no coremod, no classes): it is claimed by the legacy locator so
     * NeoForge's own scan of mods/ does not report it as "not a valid mod file" (its configs are applied by {@link #adopt}).
     */
    static boolean isMixinOnly(java.nio.file.Path file) {
        try (ZipFile zip = new ZipFile(file.toFile())) {
            ZipEntry mf = zip.getEntry("META-INF/MANIFEST.MF");
            if (mf == null) return false;
            var attrs = new java.util.jar.Manifest(zip.getInputStream(mf)).getMainAttributes();
            String configs = attrs.getValue("MixinConfigs"), tweak = attrs.getValue("TweakClass");
            if (configs == null || tweak == null || !tweak.toLowerCase(java.util.Locale.ROOT).contains("mixin") || attrs.getValue("FMLCorePlugin") != null) return false;
            if (zip.getEntry("META-INF/neoforge.mods.toml") != null || zip.getEntry("META-INF/mods.toml") != null) return false;
            var entries = zip.entries();
            while (entries.hasMoreElements()) if (entries.nextElement().getName().endsWith(".class")) return false;
            return true;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    /**
     * The tweak's name (its {@code TweakName}, else the class) when the jar is only a LaunchWrapper tweaker: a {@code TweakClass} with no Forge
     * coremod, no mod metadata of any loader and no mixin configs (those are {@link #isMixinOnly}'s); null otherwise.
     */
    static String tweakerOnly(java.nio.file.Path file) {
        try (ZipFile zip = new ZipFile(file.toFile())) {
            ZipEntry mf = zip.getEntry("META-INF/MANIFEST.MF");
            if (mf == null) return null;
            var attrs = new java.util.jar.Manifest(zip.getInputStream(mf)).getMainAttributes();
            String tweak = attrs.getValue("TweakClass");
            if (tweak == null || tweak.isBlank() || attrs.getValue("FMLCorePlugin") != null || attrs.getValue("MixinConfigs") != null) return null;
            for (String meta : new String[] {"META-INF/neoforge.mods.toml", "META-INF/mods.toml", "fabric.mod.json", "mcmod.info", "quilt.mod.json"}) {
                if (zip.getEntry(meta) != null) return null;
            }
            String name = attrs.getValue("TweakName");
            return name != null && !name.isBlank() ? name.trim() : tweak.trim();
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static void adoptFrom(List<LegacyJar> legacy, java.nio.file.Path file, LegacyJar self) {
        try (ZipFile zip = new ZipFile(file.toFile())) {
            ZipEntry mf = zip.getEntry("META-INF/MANIFEST.MF");
            if (mf == null) return;
            var attrs = new java.util.jar.Manifest(zip.getInputStream(mf)).getMainAttributes();
            String configs = attrs.getValue("MixinConfigs"), tweak = attrs.getValue("TweakClass");
            if (configs == null || tweak == null || !tweak.toLowerCase(java.util.Locale.ROOT).contains("mixin") || attrs.getValue("FMLCorePlugin") != null) return;
            if (self == null) {
                var entries = zip.entries();
                while (entries.hasMoreElements()) if (entries.nextElement().getName().endsWith(".class")) return; // a jar with classes is a legacy jar of its own
            }
            String donorName = file.getFileName().toString();
            {
                for (String config : configs.split(",")) {
                    config = config.trim();
                    ZipEntry entry = zip.getEntry(config);
                    if (entry == null) continue;
                    byte[] json = zip.getInputStream(entry).readAllBytes();
                    JsonObject cfg = JsonParser.parseString(new String(json, StandardCharsets.UTF_8)).getAsJsonObject();
                    if (!cfg.has("package")) continue;
                    String pkg = cfg.get("package").getAsString().replace('.', '/') + "/";
                    LegacyJar owner = holder(legacy, self, pkg);
                    if (owner == null) {
                        LOG.info("Legacy Connector: mixin config {} of {} names package {}, which no legacy jar holds; not applied", config, donorName, pkg);
                        continue;
                    }
                    if (hasEntry(owner, config) || owner.adoptedResources.containsKey(config)) continue; // the owner declares it itself
                    owner.adoptedResources.put(config, json);
                    LOG.info("Legacy Connector: mixin config {} of {} is applied with {}, which holds its mixin classes", config, donorName, owner.fileName());
                }
            }
        } catch (IOException | RuntimeException e) {
            LOG.warn("Legacy Connector: could not read the mixin configs of {}: {}", file.getFileName(), e.toString());
        }
    }

    private static LegacyJar holder(List<LegacyJar> legacy, LegacyJar self, String pkg) throws IOException {
        for (LegacyJar jar : legacy) {
            if (jar == self || (self != null && jar.version != self.version)) continue;
            try (ZipFile zip = new ZipFile(jar.existing().toFile())) {
                var entries = zip.entries();
                while (entries.hasMoreElements()) {
                    String n = entries.nextElement().getName();
                    if (n.startsWith(pkg) && n.endsWith(".class")) return jar;
                }
            }
        }
        return null;
    }

    private static boolean hasEntry(LegacyJar jar, String name) throws IOException {
        try (ZipFile zip = new ZipFile(jar.existing().toFile())) {
            return zip.getEntry(name) != null;
        }
    }
}
