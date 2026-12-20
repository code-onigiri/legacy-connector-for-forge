package dev.modding.legacyconnector.loader;

import com.google.gson.JsonObject;

import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;

/**
 * Minecraft 1.7.2 (Forge 10.12.x) jars, see {@code docs/wiki/Legacy-1.7.2.md}. Their code is what a 1.7.10 jar's is (SRG names, {@code cpw.mods.fml}), so a jar
 * that is 1.7.2 is hosted on the 1.7.10 shim as is: {@link LegacyJar#version} stays 1.7.10 and {@link LegacyJar#sourceVersion} records 1.7.2 (the addon API
 * and the report show it). What 1.7.10 changed is bridged on the 1.7.10 shim (the pools, {@code getPlayerForUsername}, ...) and in
 * {@code transform.Mc172Calls}.
 *
 * <p>A jar counts as 1.7.2 when it says so: a declared Minecraft version of exactly 1.7.2 ({@code @Mod(acceptedMinecraftVersions)}, mcmod.info
 * {@code mcversion}), or the {@code mods/1.7.2/} folder. A jar that says nothing is a 1.7.10 jar (it runs the same way).</p>
 */
public final class Mc172Jars {
    /** Folder of {@code mods/} whose jars are taken as 1.7.2. */
    public static final String FOLDER = "1.7.2";
    public static final String CONFIG_KEY = "versions.minecraft172";
    public static final String PROPERTY = LoaderFlags.MC172.property();

    private static volatile boolean configured = true;

    private Mc172Jars() {}

    /** Reads the toggle from the layer's config (next to the mods folder); called once per startup by the locator. */
    public static void configure(Properties config) {
        String v = config.getProperty(CONFIG_KEY);
        configured = v == null || v.isBlank() || !v.trim().equalsIgnoreCase("false");
    }

    /** Is 1.7.2 hosting on: the system property when set, else the config key; default true. */
    public static boolean enabled() {
        String prop = LoaderFlags.MC172.get();
        if (prop != null && !prop.isBlank()) return Boolean.parseBoolean(prop.trim());
        return configured;
    }

    /** True when a Minecraft version string names 1.7.2 and nothing else: {@code 1.7.2}, {@code [1.7.2]}, {@code 1.7.2-10.12.0.1000}. A range ({@code [1.7.2,1.7.10]}) is not. */
    static boolean namesOnly172(String mcVersion) {
        if (mcVersion == null) return false;
        String v = mcVersion.replaceAll("[\\[\\]()\\s]", "");
        return v.equals("1.7.2") || v.startsWith("1.7.2-");
    }

    /** Why the jar is a 1.7.2 jar, or null when it does not say. */
    static String evidence(LegacyJar jar, Map<String, JsonObject> infos, Path path) {
        Path folder = path == null || path.getParent() == null ? null : path.getParent().getFileName();
        if (folder != null && folder.toString().equals(FOLDER)) return "in mods/" + FOLDER;
        for (LegacyModDecl decl : jar.mods) {
            if (namesOnly172(decl.acceptedMinecraftVersions)) return "@Mod(acceptedMinecraftVersions=" + decl.acceptedMinecraftVersions + ")";
        }
        for (JsonObject info : infos.values()) {
            if (info.has("mcversion") && namesOnly172(info.get("mcversion").getAsString())) return "mcmod.info mcversion=" + info.get("mcversion").getAsString();
        }
        return null;
    }

    /** Report line of a 1.7.2 jar that is not hosted because support is switched off. */
    public static String reportLine(String fileName, String evidence) {
        return fileName + ": Minecraft 1.7.2 (support is switched off): " + evidence + "; not loaded (set " + CONFIG_KEY + "=true in config/legacyconnector.properties)";
    }
}
