package dev.modding.legacyconnector.loader.transform;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * The dimension library of 1.0 and 1.1 mods (a default-package class {@code DimensionBase}, separate or bundled): its constructor {@code (number, provider, teleporter)} fills
 * a static table {@code providerMap}, and {@code usePortal()} replaces the client's world, which had no server. The table entry is also registered as a dimension of the
 * server, and the portal asks the server to move the player ({@code PortalDimensions}). Recognised by that shape; the class stays the mod's otherwise.
 */
final class DimensionTables {
    static final String CLASS = "DimensionBase";
    static final String RUNTIME = "dev/modding/legacyconnector/v1_6_4/bridge/PortalDimensions";
    private static final String CTOR = "(ILjava/lang/Class;Ljava/lang/Class;)V";

    private DimensionTables() {}

    /** The class with its two methods changed, or null when it is not that library's. */
    static byte[] patch(byte[] bytes) {
        ClassReader reader = new ClassReader(bytes);
        if (!reader.getClassName().equals(CLASS)) return null;
        boolean[] seen = new boolean[5];
        reader.accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public org.objectweb.asm.FieldVisitor visitField(int access, String name, String desc, String signature, Object value) {
                boolean isStatic = (access & Opcodes.ACC_STATIC) != 0;
                if (isStatic && name.equals("providerMap")) seen[0] = true;
                if (!isStatic && name.equals("number") && desc.equals("I")) seen[1] = true;
                if (!isStatic && name.equals("teleporter") && desc.equals("Ljava/lang/Class;")) seen[4] = true;
                if (!isStatic && name.equals("worldProvider") && desc.equals("Ljava/lang/Class;")) seen[2] = true;
                return null;
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                if (name.equals("<init>") && desc.equals(CTOR)) seen[3] = true;
                return null;
            }
        }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        for (int i = 0; i < 4; i++) if (!seen[i]) return null;
        boolean teleporter = seen[4];
        ClassWriter out = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        reader.accept(new ClassVisitor(Opcodes.ASM9, out) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                MethodVisitor mv = super.visitMethod(access, name, desc, signature, exceptions);
                if (name.equals("<init>") && desc.equals(CTOR)) {
                    return new MethodVisitor(Opcodes.ASM9, mv) {
                        @Override
                        public void visitInsn(int opcode) {
                            if (opcode == Opcodes.RETURN) call(mv, "register", false);
                            super.visitInsn(opcode);
                        }
                    };
                }
                if (name.equals("usePortal") && desc.equals("()V") && (access & (Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT)) == 0) {
                    mv.visitCode();
                    call(mv, "use", teleporter);
                    mv.visitInsn(Opcodes.RETURN);
                    mv.visitMaxs(0, 0);
                    mv.visitEnd();
                    return null; // the old body worked on a world without a server
                }
                return mv;
            }
        }, 0);
        return out.toByteArray();
    }

    /** {@code PortalDimensions.<method>(this.number, this.worldProvider)}, with {@code this.teleporter} as well when asked for. */
    private static void call(MethodVisitor mv, String method, boolean teleporter) {
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, CLASS, "number", "I");
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, CLASS, "worldProvider", "Ljava/lang/Class;");
        if (teleporter) {
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            mv.visitFieldInsn(Opcodes.GETFIELD, CLASS, "teleporter", "Ljava/lang/Class;");
        }
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, RUNTIME, method, teleporter ? "(ILjava/lang/Class;Ljava/lang/Class;)V" : "(ILjava/lang/Class;)V", false);
    }
}
