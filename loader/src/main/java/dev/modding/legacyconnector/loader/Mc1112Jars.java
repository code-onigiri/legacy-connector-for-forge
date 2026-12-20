package dev.modding.legacyconnector.loader;

import com.google.gson.JsonObject;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.Map;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Minecraft 1.11.2 (Forge 13.20.x) jars: recognised among the jars the inspector files under 1.12.2 and marked {@link LegacyJar#sourceVersion} =
 * {@link LegacyVersion#V1_11_2}. The jar's hosted version stays 1.12.2 (same shim, same platform); the marker makes the transformer read the tables of
 * {@code legacyconnector/forward/1.11.2/} and the 1.11.2 MCP names. See docs/wiki/Legacy-1.11.2-Estimate.md.
 *
 * <p>Switching it off ({@code versions.minecraft1112=false}) keeps the old behaviour: such jars are translated as plain 1.12.2 jars.</p>
 */
public final class Mc1112Jars {
    /** The folder {@code mods/1.11.2/} holds 1.11.2 jars only. */
    public static final String FOLDER = "1.11.2";
    public static final String CONFIG_KEY = "versions.minecraft1112";
    public static final String PROPERTY = LoaderFlags.MC1112.property();

    private static volatile boolean configured = true;

    private Mc1112Jars() {}

    /** Reads the toggle from the layer's config (next to the mods folder); called once per startup by the locator. */
    public static void configure(Properties config) {
        String v = config.getProperty(CONFIG_KEY);
        configured = v == null || v.isBlank() || !v.trim().equalsIgnoreCase("false");
    }

    /** THE question "is 1.11.2 handling on": the system property when set, else the config key; default true. */
    public static boolean enabled() {
        String prop = LoaderFlags.MC1112.get();
        if (prop != null && !prop.isBlank()) return Boolean.parseBoolean(prop.trim());
        return configured;
    }

    /** Evidence text when the jar (already judged a 1.12.2-family jar) is a 1.11.2 jar, else null. */
    static String evidence(ZipFile zip, LegacyJar jar, Map<String, JsonObject> infos) {
        if (!enabled()) return null;
        boolean declared112 = false;
        String declared111 = null;
        for (LegacyModDecl decl : jar.mods) {
            Boolean r = declares111(decl.acceptedMinecraftVersions);
            if (r == null) continue;
            if (r) declared111 = "@Mod(acceptedMinecraftVersions=" + decl.acceptedMinecraftVersions + ")";
            else declared112 = true;
        }
        for (JsonObject info : infos.values()) {
            if (!info.has("mcversion")) continue;
            String mc = info.get("mcversion").getAsString().strip();
            if (mc.startsWith("1.12")) declared112 = true;
            else if (mc.startsWith("1.11") && declared111 == null) declared111 = "mcmod.info mcversion=" + mc;
        }
        if (declared112) return null;
        if (declared111 != null) return declared111;
        Path path = jar.path;
        if (path != null && path.getParent() != null && path.getParent().getFileName() != null && path.getParent().getFileName().toString().equals(FOLDER)) {
            return "the file is in mods/" + FOLDER + "/";
        }
        return classEvidence(zip);
    }

    /**
     * True when a version spec names 1.11 and not 1.12, false when it names 1.12, null when it names neither (or is absent). Ranges follow Maven's syntax
     * ({@code [1.11,1.12)} stops before 1.12); a plain string is read by its text.
     */
    static Boolean declares111(String spec) {
        if (spec == null || spec.isBlank()) return null;
        boolean ranged = spec.indexOf('[') >= 0 || spec.indexOf('(') >= 0;
        boolean has112 = ranged ? LegacyJarInspector.rangeContains(spec, new int[] {1, 12, 2}) : spec.contains("1.12");
        if (has112) return false;
        boolean has111 = ranged ? (LegacyJarInspector.rangeContains(spec, new int[] {1, 11, 2}) || LegacyJarInspector.rangeContains(spec, new int[] {1, 11, 0})) : spec.contains("1.11");
        return has111 ? Boolean.TRUE : null;
    }

    /**
     * A jar that declares no version: the 1.11.2 API names it uses give it away. {@code fml/common/registry/IForgeRegistryEntry} (1.12 moved it to
     * {@code net.minecraftforge.registries}) and {@code client/renderer/VertexBuffer} (1.12: BufferBuilder) mean 1.11 or older; any use of
     * {@code RegistryEvent$Register} or {@code ITooltipFlag} means 1.12.
     */
    private static String classEvidence(ZipFile zip) {
        byte[] oldEntry = "net/minecraftforge/fml/common/registry/IForgeRegistryEntry".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
        byte[] oldBuffer = "net/minecraft/client/renderer/VertexBuffer".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
        byte[][] twelve = {
                "RegistryEvent$Register".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1),
                "net/minecraft/client/util/ITooltipFlag".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1),
                "net/minecraft/client/renderer/BufferBuilder".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1)};
        boolean hit = false;
        try {
            Enumeration<? extends ZipEntry> en = zip.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                if (e.isDirectory() || !e.getName().endsWith(".class")) continue;
                byte[] b;
                try (var in = zip.getInputStream(e)) {
                    b = in.readAllBytes();
                }
                for (byte[] t : twelve) if (indexOf(b, t)) return null;
                if (!hit && (indexOf(b, oldEntry) || indexOf(b, oldBuffer))) hit = true;
            }
        } catch (java.io.IOException | RuntimeException e) {
            return null;
        }
        return hit ? "uses the 1.11 registry/render API names (IForgeRegistryEntry in fml.common.registry, VertexBuffer) and no 1.12 ones" : null;
    }

    private static boolean indexOf(byte[] haystack, byte[] needle) {
        outer:
        for (int i = 0; i + needle.length <= haystack.length; i++) {
            if (haystack[i] != needle[0]) continue;
            for (int j = 1; j < needle.length; j++) if (haystack[i + j] != needle[j]) continue outer;
            return true;
        }
        return false;
    }
}
