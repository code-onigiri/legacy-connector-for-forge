package dev.modding.legacyconnector.compat.jdk;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Classes that legacy mods generate at run time and that hold the same method more than once.
 *
 * <p>A generator that walks an interface and its parents without removing repeats (ForgeMultipart up to 1.0.0.219, for 1.5.2 and 1.6.4) works as
 * long as no method is reached twice. The hosted API is the newest one: {@code IEnergyHandler} stood alone in 1.6.4, in 1.7.10 it repeats the
 * methods of its two parents, which also share two of them. The interfaces have to keep that shape for 1.7.10 mods, so the repeats are taken
 * out of the generated class. The JVM refuses such a class in every Java version, so no class that ever loaded is changed.</p>
 */
final class RepeatedMethods {
    private RepeatedMethods() {}

    /**
     * The arguments of a {@code ClassLoader.defineClass} call that failed, with the repeated methods taken out of the class; null when the call
     * is another one, failed for another reason, or the methods of one name and descriptor differ (then nothing says which one is meant).
     */
    static Object[] withoutRepeats(java.lang.reflect.Method method, Object[] args, Throwable failure) {
        if (!(failure instanceof ClassFormatError) || method.getDeclaringClass() != ClassLoader.class || !method.getName().equals("defineClass")) return null;
        for (int i = 0; i + 2 < args.length; i++) {
            if (!(args[i] instanceof byte[] bytes) || !(args[i + 1] instanceof Integer offset) || !(args[i + 2] instanceof Integer length)) continue;
            byte[] cleaned;
            try {
                cleaned = withoutRepeats(java.util.Arrays.copyOfRange(bytes, offset, offset + length));
            } catch (RuntimeException unreadable) {
                return null; // not a class ASM can read: the JVM's own error stands
            }
            if (cleaned == null) return null;
            Object[] out = args.clone();
            out[i] = cleaned;
            out[i + 1] = 0;
            out[i + 2] = cleaned.length;
            return out;
        }
        return null;
    }

    /** The class with each repeated method once, or null when there is none or two of them differ. */
    static byte[] withoutRepeats(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        Map<String, MethodNode> first = new HashMap<>();
        boolean removed = false;
        for (Iterator<MethodNode> it = node.methods.iterator(); it.hasNext();) {
            MethodNode method = it.next();
            MethodNode earlier = first.putIfAbsent(method.name + method.desc, method);
            if (earlier == null) continue;
            if (!java.util.Arrays.equals(alone(earlier), alone(method))) return null;
            it.remove();
            removed = true;
        }
        if (!removed) return null;
        ClassWriter out = new ClassWriter(0);
        node.accept(out);
        return out.toByteArray();
    }

    /** A class file with only that method: equal bytes mean equal flags, code, exceptions and annotations. */
    private static byte[] alone(MethodNode method) {
        ClassWriter out = new ClassWriter(0);
        out.visit(Opcodes.V1_8, Opcodes.ACC_ABSTRACT, "M", null, "java/lang/Object", null);
        method.accept(out);
        return out.toByteArray();
    }
}
