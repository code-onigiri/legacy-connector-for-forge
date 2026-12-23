package dev.modding.legacyconnector.loader.transform;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import dev.modding.legacyconnector.loader.LegacyJar;
import dev.modding.legacyconnector.loader.LegacyVersion;
import dev.modding.legacyconnector.loader.mapping.ForwardRenames;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

/**
 * How a coremod of a source version hosted as 1.12.2 (1.8.9 to 1.11.2) or as 1.7.10 (1.7.2) names the game members it patches. The SRG ids ({@code func_78087_a}) are the same in
 * every Minecraft version that has the method, the obfuscated names are not. A coremod that looks its targets up by SRG id can therefore be told that it runs
 * on the obfuscated game and be shown the hosting version's classes in SRG names: it finds the methods that version still has, and its hooks are replayed like
 * those of a coremod of that version. One that writes its own version's obfuscated names (Render Player API, issue 704) can not: the hosting version's table reads them as other classes.
 */
final class SourceCoremodNames {
    private static final Pattern METHOD_ID = Pattern.compile("(?<![A-Za-z0-9_])func_\\d+_[A-Za-z]+");
    /** A class in the root package named by one to three small letters, in a descriptor. */
    private static final Pattern NOTCH_DESC = Pattern.compile("(?<![A-Za-z0-9_/$])L([a-z]{1,3}(?:\\$[a-z]{1,2})?);");
    private static final Pattern NOTCH_CLASS = Pattern.compile("[a-z]{1,3}(?:\\$[a-z]{1,2})?");
    private static final byte[] TRANSFORMER = "net/minecraft/launchwrapper/IClassTransformer".getBytes(StandardCharsets.UTF_8);
    private static final byte[] ASM = "org/objectweb/asm/".getBytes(StandardCharsets.UTF_8);

    private SourceCoremodNames() {}

    /** How the patching code names game members: mostly by SRG id, mostly by the obfuscated names of its version, or by neither (MCP names, mod classes only). */
    enum Kind { SRG_ID, NOTCH, OTHER }

    /** Whether {@code jar} is a source version's coremod that names the game methods it patches by SRG id. */
    static boolean bySrgId(LegacyJar jar) {
        return kind(jar) == Kind.SRG_ID;
    }

    /** {@link Kind#OTHER} also for a jar that is no coremod of 1.7.2 or 1.8.9 to 1.11.2. */
    static Kind kind(LegacyJar jar) {
        if (jar.coreModClass == null || jar.coreModClass.isBlank() || jar.path == null || jar.sourceVersion == null
                || !jar.sourceVersion.isSourceOn1122() && jar.sourceVersion != LegacyVersion.V1_7_2) return Kind.OTHER;
        Map<String, byte[]> classes = new HashMap<>();
        Set<String> packages = new HashSet<>();
        try (ZipFile zip = new ZipFile(jar.path.toFile())) {
            for (var entries = zip.entries(); entries.hasMoreElements();) {
                ZipEntry e = entries.nextElement();
                String name = e.getName();
                if (!name.endsWith(".class") || name.startsWith("org/spongepowered/") || name.startsWith("org/objectweb/")) continue;
                byte[] bytes;
                try (InputStream in = zip.getInputStream(e)) {
                    bytes = in.readAllBytes();
                }
                if (indexOf(bytes, TRANSFORMER) >= 0) packages.add(name.substring(0, name.lastIndexOf('/') + 1));
                else if (indexOf(bytes, ASM) < 0 && indexOf(bytes, FUNC) < 0) continue;
                classes.put(name, bytes);
            }
        } catch (IOException | RuntimeException e) {
            return Kind.OTHER;
        }
        List<String> strings = new ArrayList<>();
        for (var c : classes.entrySet()) {
            // the code that patches: what uses ASM, and the helpers and tables beside a transformer; not the mod's own reflection by SRG name elsewhere
            String pkg = c.getKey().substring(0, c.getKey().lastIndexOf('/') + 1);
            if (indexOf(c.getValue(), ASM) >= 0 || !pkg.isEmpty() && packages.stream().anyMatch(p -> !p.isEmpty() && pkg.startsWith(p))) strings(c.getValue(), strings);
        }
        return kind(strings);
    }

    private static final byte[] FUNC = "func_".getBytes(StandardCharsets.UTF_8);

    /**
     * From the string constants of the patching code. A coremod that knows a target by its MCP, SRG and obfuscated name (Quark) has about as many obfuscated
     * descriptors as SRG ids; one with more than twice as many finds and writes most of its targets by obfuscated name and uses an id here and there.
     */
    static Kind kind(Iterable<String> strings) {
        Set<String> ids = new HashSet<>();
        Set<String> notch = new HashSet<>();
        for (String s : strings) {
            for (Matcher m = METHOD_ID.matcher(s); m.find();) ids.add(m.group());
            if (NOTCH_DESC.matcher(s).find()) notch.add(s);
        }
        if (notch.size() > 2 * ids.size()) return Kind.NOTCH;
        return ids.isEmpty() ? Kind.OTHER : Kind.SRG_ID;
    }

    private static void strings(byte[] bytes, List<String> out) {
        try {
            ClassReader r = new ClassReader(bytes);
            char[] buffer = new char[r.getMaxStringLength()];
            for (int i = 1; i < r.getItemCount(); i++) {
                int at = r.getItem(i);
                if (at > 0 && r.readByte(at - 1) == 8) out.add(r.readUTF8(at, buffer));
            }
        } catch (RuntimeException e) {
            // a class this ASM cannot read names nothing
        }
    }

    /** The obfuscated class names {@code after} uses and {@code before} does not: names of the coremod's own Minecraft version, meaningless in 1.12.2. */
    static Set<String> writtenNotch(byte[] before, byte[] after) {
        Set<String> out = classes(after);
        out.removeIf(n -> !NOTCH_CLASS.matcher(n).matches());
        if (!out.isEmpty()) out.removeAll(classes(before));
        return out;
    }

    /**
     * {@code after} with the classes its Minecraft version names otherwise under their 1.12.2 names (the hook descriptors: {@code VertexBuffer} is
     * {@code BufferBuilder}), as the mod's own classes are translated. A name {@code before} uses is 1.12.2's own class of that name and stays.
     */
    static byte[] renamed(LegacyVersion source, byte[] before, byte[] after) {
        Map<String, String> renames = ForwardRenames.forVersion(source);
        Set<String> used = classes(after);
        used.retainAll(renames.keySet());
        if (used.isEmpty()) return after;
        used.removeAll(classes(before));
        if (used.isEmpty()) return after;
        ClassWriter writer = new ClassWriter(0);
        new ClassReader(after).accept(new ClassRemapper(writer, new Remapper() {
            @Override
            public String map(String name) {
                return used.contains(name) ? renames.get(name) : name;
            }
        }), 0);
        return writer.toByteArray();
    }

    /** Every class a class file names, in code, descriptors and signatures. */
    private static Set<String> classes(byte[] bytes) {
        Set<String> out = new HashSet<>();
        new ClassReader(bytes).accept(new ClassRemapper(new ClassWriter(0), new Remapper() {
            @Override
            public String map(String name) {
                out.add(name);
                return name;
            }
        }), 0);
        return out;
    }

    private static int indexOf(byte[] data, byte[] needle) {
        outer:
        for (int i = 0; i <= data.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) if (data[i + j] != needle[j]) continue outer;
            return i;
        }
        return -1;
    }
}
