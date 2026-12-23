package dev.modding.legacyconnector.loader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Recognises Forge-era FML language providers. A class of its own, without FML types: the offline gap report ({@code tools/Gap1201}) asks it too, and
 * {@link LegacyModLocator} cannot load there (it implements an FML interface the report's class path does not hold).
 */
public final class ForgeLanguageProviders {
    private ForgeLanguageProviders() {}

    /**
     * A jar of the Forge era that is, or nests under {@code META-INF/jarjar/}, an FML language provider ({@code FMLModType: LANGPROVIDER}: Forge's Kotlin for
     * Forge 4.x, Scala providers). NeoForge 1.21.1's FML has no such type and stops the launch on it. A jar with {@code neoforge.mods.toml} is not taken.
     */
    public static boolean isProvider(Path archive) {
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            if (zip.getEntry("META-INF/neoforge.mods.toml") != null) return false;
            for (var en = zip.entries(); en.hasMoreElements(); ) {
                ZipEntry e = en.nextElement();
                String n = e.getName();
                if (n.equals("META-INF/MANIFEST.MF")) {
                    try (InputStream in = zip.getInputStream(e)) {
                        if (langProviderManifest(in.readAllBytes())) return true;
                    }
                } else if (n.startsWith("META-INF/jarjar/") && n.endsWith(".jar")) {
                    try (InputStream in = zip.getInputStream(e)) {
                        if (nestedLanguageProvider(in.readAllBytes(), 1)) return true;
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            return false;
        }
        return false;
    }

    private static boolean nestedLanguageProvider(byte[] data, int depth) {
        if (depth > 3) return false;
        try (java.util.zip.ZipInputStream zin = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(data))) {
            for (ZipEntry e = zin.getNextEntry(); e != null; e = zin.getNextEntry()) {
                String n = e.getName();
                if (n.equals("META-INF/MANIFEST.MF") && langProviderManifest(zin.readAllBytes())) return true;
                if (n.startsWith("META-INF/jarjar/") && n.endsWith(".jar") && nestedLanguageProvider(zin.readAllBytes(), depth + 1)) return true;
            }
        } catch (IOException | RuntimeException e) {
            return false;
        }
        return false;
    }

    private static boolean langProviderManifest(byte[] manifest) throws IOException {
        String type = new java.util.jar.Manifest(new java.io.ByteArrayInputStream(manifest)).getMainAttributes().getValue("FMLModType");
        return type != null && type.strip().equalsIgnoreCase("LANGPROVIDER");
    }
}
