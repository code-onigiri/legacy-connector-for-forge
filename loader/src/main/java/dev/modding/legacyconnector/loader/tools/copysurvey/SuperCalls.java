package dev.modding.legacyconnector.loader.tools.copysurvey;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.ZipFile;
import dev.modding.legacyconnector.loader.transform.ShimLinker;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Tells a stub a mod calls from one it only reaches as {@code super.x()} inside its own {@code x()}. The shim does not declare such an x, so nothing in the
 * game calls the mod's override either: filling the stub would change nothing.
 */
public final class SuperCalls {
    private final Set<String> asSuper = new HashSet<>();
    private final Set<String> plain = new HashSet<>();

    private SuperCalls() {}

    /** The members of {@code stubbed} ({@code owner.name+desc}) that a translated jar only calls through {@code super}. */
    public static Set<String> only(Path translatedJar, Set<String> stubbed) throws IOException {
        SuperCalls calls = new SuperCalls();
        try (ZipFile zip = new ZipFile(translatedJar.toFile())) {
            for (var en = zip.entries(); en.hasMoreElements(); ) {
                var e = en.nextElement();
                if (!e.getName().endsWith(".class")) continue;
                try (InputStream in = zip.getInputStream(e)) {
                    calls.read(in.readAllBytes());
                }
            }
        }
        return calls.only(stubbed);
    }

    void read(byte[] bytes) {
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(int access, String method, String methodDesc, String signature, String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public void visitMethodInsn(int op, String owner, String name, String desc, boolean itf) {
                        if (owner.endsWith(ShimLinker.HELPER_SUFFIX)) {
                            // the linker's helper: super$x(Owner, args), static$x(args) or x(Owner, args)
                            if (name.startsWith("static$")) plain.add(name.substring(7) + desc);
                            else if (name.startsWith("super$")) call(true, method, methodDesc, name.substring(6), withoutSelf(desc));
                            else plain.add(name + withoutSelf(desc));
                        } else {
                            call(op == Opcodes.INVOKESPECIAL, method, methodDesc, name, desc);
                        }
                    }

                    @Override
                    public void visitInvokeDynamicInsn(String name, String desc, Handle bsm, Object... args) {
                        for (Object a : args) if (a instanceof Handle h) plain.add(h.getName() + h.getDesc());
                    }
                };
            }
        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    }

    private void call(boolean special, String method, String methodDesc, String name, String desc) {
        // super.x() from another method than x is a use of its own
        (special && !name.startsWith("<") && name.equals(method) && desc.equals(methodDesc) ? asSuper : plain).add(name + desc);
    }

    private static String withoutSelf(String desc) {
        return desc.startsWith("(L") ? "(" + desc.substring(desc.indexOf(';') + 1) : desc;
    }

    Set<String> only(Set<String> stubbed) {
        Set<String> out = new TreeSet<>();
        for (String s : stubbed) {
            String member = s.substring(s.indexOf('.') + 1);
            if (asSuper.contains(member) && !plain.contains(member)) out.add(s);
        }
        return out;
    }
}
