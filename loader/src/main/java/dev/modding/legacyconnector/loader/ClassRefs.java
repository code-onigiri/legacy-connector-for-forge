package dev.modding.legacyconnector.loader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * The classes a class file really references, for the version detectors ({@link Mc1165Jars}, {@link Mc1171Jars}): the constant pool's class entries,
 * the descriptors of its member references, and the descriptors and generic signatures of its own fields and methods. Strings do not count: a mixin
 * names its targets in strings, and some mods name classes of other versions there (Architectury's mixins of a 1.16 jar use Mojang's 1.17+ names), so
 * a byte search over the class file takes such jars for the wrong version.
 */
final class ClassRefs {
    private ClassRefs() {}

    /**
     * The referenced class names and member descriptors of a class entry, one per line, or null for an entry that is no class file. A class file ASM
     * cannot read gives its raw bytes (ISO-8859-1), the detectors' old evidence.
     */
    static String of(ZipFile zip, ZipEntry e) throws IOException {
        if (e.isDirectory() || !e.getName().endsWith(".class") || e.getName().startsWith("META-INF/")) return null;
        byte[] bytes;
        try (InputStream in = zip.getInputStream(e)) {
            bytes = in.readAllBytes();
        }
        return of(bytes);
    }

    static String of(byte[] bytes) {
        StringBuilder out = new StringBuilder();
        try {
            ClassReader cr = new ClassReader(bytes);
            char[] buf = new char[cr.getMaxStringLength()];
            for (int i = 1; i < cr.getItemCount(); i++) {
                int offset = cr.getItem(i);
                if (offset <= 0) continue;
                int tag = bytes[offset - 1];
                if (tag == 7) out.append(cr.readUTF8(offset, buf)).append('\n');                 // CONSTANT_Class
                else if (tag == 12) out.append(cr.readUTF8(offset + 2, buf)).append('\n');       // CONSTANT_NameAndType: the descriptor
            }
            cr.accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                    if (signature != null) out.append(signature).append('\n');
                }

                @Override
                public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
                    out.append(descriptor).append('\n');
                    if (signature != null) out.append(signature).append('\n');
                    return null;
                }

                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    out.append(descriptor).append('\n');
                    if (signature != null) out.append(signature).append('\n');
                    return null;
                }
            }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        } catch (RuntimeException unreadable) {
            return new String(bytes, StandardCharsets.ISO_8859_1);
        }
        return out.toString();
    }
}
