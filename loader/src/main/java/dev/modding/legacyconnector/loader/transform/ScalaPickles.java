package dev.modding.legacyconnector.loader.transform;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;

/**
 * The class names inside a Scala class's pickled signature ({@code @ScalaSignature} / {@code @ScalaLongSignature}, Scala 2's symbol table of the class).
 * The class file's own references are renamed by the translation; the pickle still names the old classes (a Forge 1.16 jar: MCP names such as
 * {@code net.minecraft.util.math.shapes.ISelectionContext}). Code that reads the pickle and checks it against the class file (a Scala trait compiler
 * that turns traits into mixins: "found in scala signature but not in class file") then finds neither. Every external class reference whose name the
 * translation renames is pointed at the new name: the reference entry keeps its index and gets a new name and owner chain appended at the end of
 * the table (package path and enclosing classes), so no other entry moves.
 *
 * <p>Format (Scala 2.10-2.13, version 5.x): {@code nat major, nat minor, nat count}, then per entry {@code nat tag, nat length, bytes}; naturals are
 * big-endian base 128 with the high bit on every byte but the last. Tags used here: 1 TERMname, 2 TYPEname, 9 EXTref and 10 EXTMODCLASSref
 * ({@code nat name [nat owner]}; no owner = the root package). The annotation string is the pickle in Scala's ByteCodecs encoding (7-bit groups,
 * each stored +1, 0x7f as the zero character).</p>
 */
public final class ScalaPickles {
    static final String SIGNATURE = "Lscala/reflect/ScalaSignature;";
    static final String LONG_SIGNATURE = "Lscala/reflect/ScalaLongSignature;";
    private static final int TERM_NAME = 1;
    private static final int TYPE_NAME = 2;
    private static final int EXT_REF = 9;
    private static final int EXT_MOD_CLASS_REF = 10;
    /** The longest string a class file constant holds (modified UTF-8 bytes); a longer pickle is split into a ScalaLongSignature. */
    private static final int MAX_CONSTANT = 65535;

    private ScalaPickles() {}

    /**
     * Renames the classes the pickle of {@code node} references, with {@code rename} (internal names, the translation's class renaming).
     *
     * @return the number of class references renamed
     */
    public static int apply(ClassNode node, UnaryOperator<String> rename) {
        if (node.visibleAnnotations == null) return 0;
        for (int a = 0; a < node.visibleAnnotations.size(); a++) {
            AnnotationNode ann = node.visibleAnnotations.get(a);
            boolean isLong = ann.desc.equals(LONG_SIGNATURE);
            if (!isLong && !ann.desc.equals(SIGNATURE)) continue;
            if (ann.values == null) continue;
            String text = null;
            int valueAt = -1;
            for (int i = 0; i + 1 < ann.values.size(); i += 2) {
                if (!"bytes".equals(ann.values.get(i))) continue;
                Object v = ann.values.get(i + 1);
                if (v instanceof String s) text = s;
                else if (v instanceof List<?> parts) {
                    StringBuilder sb = new StringBuilder();
                    for (Object p : parts) sb.append(p);
                    text = sb.toString();
                }
                valueAt = i + 1;
            }
            if (text == null) continue;
            byte[] pickle;
            Pickle parsed;
            try {
                pickle = decode(text);
                parsed = Pickle.read(pickle);
            } catch (RuntimeException e) {
                return 0; // not a pickle this reader understands: left as it is
            }
            int renamed = parsed.renameClasses(rename);
            if (renamed == 0) return 0;
            String encoded = encode(parsed.write());
            if (modifiedUtf8Length(encoded) <= MAX_CONSTANT) {
                ann.desc = SIGNATURE;
                ann.values.set(valueAt, encoded);
            } else {
                ann.desc = LONG_SIGNATURE;
                ann.values.set(valueAt, split(encoded));
            }
            return renamed;
        }
        return 0;
    }

    /** The pickle bytes of a ScalaSignature string (ByteCodecs.decode: regenerateZero, then decode7to8). */
    static byte[] decode(String s) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(s.length());
        int acc = 0, bits = 0;
        for (int i = 0; i < s.length(); i++) {
            int c = s.charAt(i);
            int x = c == 0 ? 0x7f : (c - 1) & 0x7f;
            acc |= x << bits;
            bits += 7;
            if (bits >= 8) {
                out.write(acc & 0xff);
                acc >>>= 8;
                bits -= 8;
            }
        }
        return out.toByteArray();
    }

    /** The ScalaSignature string of pickle bytes (ByteCodecs.encode: encode8to7, then avoidZero). */
    static String encode(byte[] pickle) {
        StringBuilder out = new StringBuilder(pickle.length * 8 / 7 + 2);
        int acc = 0, bits = 0;
        for (byte b : pickle) {
            acc |= (b & 0xff) << bits;
            bits += 8;
            while (bits >= 7) {
                out.append(zeroFree(acc & 0x7f));
                acc >>>= 7;
                bits -= 7;
            }
        }
        if (bits > 0) out.append(zeroFree(acc & 0x7f));
        return out.toString();
    }

    private static char zeroFree(int x) {
        return x == 0x7f ? (char) 0 : (char) (x + 1);
    }

    private static int modifiedUtf8Length(String s) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            n += c != 0 && c < 0x80 ? 1 : c < 0x800 ? 2 : 3;
        }
        return n;
    }

    private static List<String> split(String s) {
        List<String> parts = new ArrayList<>();
        int start = 0, size = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int len = c != 0 && c < 0x80 ? 1 : c < 0x800 ? 2 : 3;
            if (size + len > MAX_CONSTANT) {
                parts.add(s.substring(start, i));
                start = i;
                size = 0;
            }
            size += len;
        }
        parts.add(s.substring(start));
        return parts;
    }

    /** A pickle's entry table. */
    static final class Pickle {
        final int major, minor;
        final List<Integer> tags = new ArrayList<>();
        final List<byte[]> data = new ArrayList<>();

        private Pickle(int major, int minor) {
            this.major = major;
            this.minor = minor;
        }

        static Pickle read(byte[] p) {
            int[] at = {0};
            Pickle out = new Pickle(nat(p, at), nat(p, at));
            int count = nat(p, at);
            for (int i = 0; i < count; i++) {
                int tag = nat(p, at);
                int len = nat(p, at);
                if (at[0] + len > p.length) throw new IllegalArgumentException("truncated pickle");
                out.tags.add(tag);
                out.data.add(java.util.Arrays.copyOfRange(p, at[0], at[0] + len));
                at[0] += len;
            }
            return out;
        }

        byte[] write() {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            writeNat(out, major);
            writeNat(out, minor);
            writeNat(out, tags.size());
            for (int i = 0; i < tags.size(); i++) {
                writeNat(out, tags.get(i));
                writeNat(out, data.get(i).length);
                out.writeBytes(data.get(i));
            }
            return out.toByteArray();
        }

        private int[] refs(int entry) {
            byte[] d = data.get(entry);
            int[] at = {0};
            List<Integer> out = new ArrayList<>();
            while (at[0] < d.length) out.add(nat(d, at));
            return out.stream().mapToInt(Integer::intValue).toArray();
        }

        private String name(int entry) {
            int tag = tags.get(entry);
            if (tag != TERM_NAME && tag != TYPE_NAME) return null;
            return new String(data.get(entry), StandardCharsets.UTF_8);
        }

        /** The internal name an external reference stands for (packages joined by /, enclosing classes by $), or null. */
        String internalName(int entry) {
            return internalName(entry, 0);
        }

        private String internalName(int entry, int depth) {
            if (depth > 64) return null;
            int tag = tags.get(entry);
            if (tag != EXT_REF && tag != EXT_MOD_CLASS_REF) return null;
            int[] r = refs(entry);
            if (r.length == 0 || r[0] >= tags.size()) return null;
            String simple = name(r[0]);
            if (simple == null) return null;
            if (r.length < 2) return simple;
            if (r[1] >= tags.size()) return null;
            String owner = internalName(r[1], depth + 1);
            if (owner == null) return null;
            if (owner.equals("<root>") || owner.equals("<empty>")) return simple;
            // a class reference owned by another class (EXTref of a TYPEname): a nested class
            boolean ownerIsClass = tags.get(r[1]) == EXT_REF && tags.get(refs(r[1])[0]) == TYPE_NAME;
            return owner + (ownerIsClass ? "$" : "/") + simple;
        }

        private final Map<String, Integer> appendedNames = new HashMap<>();
        private final Map<String, Integer> appendedPackages = new HashMap<>();

        private int addName(int tag, String s) {
            return appendedNames.computeIfAbsent(tag + ":" + s, k -> {
                tags.add(tag);
                data.add(s.getBytes(StandardCharsets.UTF_8));
                return tags.size() - 1;
            });
        }

        private int addEntry(int tag, int... refs) {
            ByteArrayOutputStream d = new ByteArrayOutputStream();
            for (int r : refs) writeNat(d, r);
            tags.add(tag);
            data.add(d.toByteArray());
            return tags.size() - 1;
        }

        /** The EXTMODCLASSref chain of a package path ({@code a/b/c}), appended once per pickle. */
        private int addPackage(String path) {
            Integer known = appendedPackages.get(path);
            if (known != null) return known;
            int slash = path.lastIndexOf('/');
            int ref = slash < 0
                    ? addEntry(EXT_MOD_CLASS_REF, addName(TERM_NAME, path))
                    : addEntry(EXT_MOD_CLASS_REF, addName(TERM_NAME, path.substring(slash + 1)), addPackage(path.substring(0, slash)));
            appendedPackages.put(path, ref);
            return ref;
        }

        /** Renames the external class references; returns how many changed. */
        int renameClasses(UnaryOperator<String> rename) {
            int changed = 0;
            int original = tags.size();
            for (int e = 0; e < original; e++) {
                if (tags.get(e) != EXT_REF) continue;
                int[] r = refs(e);
                if (r.length < 2 || r[0] >= original || tags.get(r[0]) != TYPE_NAME) continue;   // classes only (TYPEname); terms are members
                String old = internalName(e);
                if (old == null || old.indexOf('/') < 0) continue;
                String now = rename.apply(old);
                if (now == null || now.equals(old)) continue;
                int slash = now.lastIndexOf('/');
                String pkg = slash < 0 ? "" : now.substring(0, slash);
                String[] path = now.substring(slash + 1).split("\\$", -1);
                if (pkg.isEmpty() || java.util.Arrays.stream(path).anyMatch(String::isEmpty)) continue;
                int owner = addPackage(pkg);
                for (int i = 0; i < path.length - 1; i++) owner = addEntry(EXT_REF, addName(TYPE_NAME, path[i]), owner);
                ByteArrayOutputStream d = new ByteArrayOutputStream();
                writeNat(d, addName(TYPE_NAME, path[path.length - 1]));
                writeNat(d, owner);
                data.set(e, d.toByteArray());
                changed++;
            }
            return changed;
        }
    }

    static int nat(byte[] b, int[] at) {
        long x = 0;
        int c;
        do {
            if (at[0] >= b.length) throw new IllegalArgumentException("truncated pickle");
            c = b[at[0]++] & 0xff;
            x = (x << 7) | (c & 0x7f);
            if (x > Integer.MAX_VALUE) throw new IllegalArgumentException("pickle number out of range");
        } while ((c & 0x80) != 0);
        return (int) x;
    }

    static void writeNat(ByteArrayOutputStream out, int x) {
        long v = x & 0xffffffffL;
        int groups = 1;
        for (long t = v >>> 7; t != 0; t >>>= 7) groups++;
        for (int g = groups - 1; g >= 0; g--) {
            int b = (int) ((v >>> (7 * g)) & 0x7f);
            out.write(g == 0 ? b : b | 0x80);
        }
    }
}
