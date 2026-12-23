package dev.modding.legacyconnector.loader.transform;

import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.Label;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Lets legacy coremod visitors forward post-1.12 class features through the host ASM. */
final class LegacyAsmVisitorApi {
    private static final Set<String> VISITORS = Set.of("ClassVisitor", "FieldVisitor", "MethodVisitor",
            "AnnotationVisitor", "ModuleVisitor", "RecordComponentVisitor");
    private LegacyAsmVisitorApi() {}

    static byte[] upgrade(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        if (!upgrade(node)) return bytes;
        ClassWriter writer = MethodMaximums.writer(node);
        node.accept(writer);
        return writer.toByteArray();
    }

    /** Also upgrade visitors in translated mod jars, whose transformers may run again at runtime. */
    static boolean upgrade(ClassNode node) {
        if (node.superName == null || !node.superName.startsWith("org/objectweb/asm/")
                || !VISITORS.contains(node.superName.substring("org/objectweb/asm/".length()))) return false;
        boolean changed = false, fromAsm4 = false;
        for (var method : node.methods) {
            if (!method.name.equals("<init>")) continue;
            for (AbstractInsnNode n = method.instructions.getFirst(); n != null; n = n.getNext()) {
                if (!(n instanceof MethodInsnNode call) || call.getOpcode() != Opcodes.INVOKESPECIAL
                        || !call.owner.equals(node.superName) || !call.name.equals("<init>")
                        || !(call.desc.equals("(I)V") || call.desc.equals("(IL" + node.superName + ";)V"))) continue;
                AbstractInsnNode arg = previous(call);
                if (!call.desc.equals("(I)V")) {
                    if (!(arg instanceof VarInsnNode v) || v.getOpcode() != Opcodes.ALOAD) continue;
                    arg = previous(arg);
                }
                AbstractInsnNode receiver = previous(arg);
                if (!(receiver instanceof VarInsnNode v) || v.getOpcode() != Opcodes.ALOAD || v.var != 0) continue;
                if (arg instanceof LdcInsnNode literal && literal.cst instanceof Integer api
                        && api >= Opcodes.ASM4 && api < Opcodes.ASM9 && (api & 0xffff) == 0) {
                    if (api < Opcodes.ASM5) fromAsm4 = true;
                    literal.cst = Opcodes.ASM9;
                    changed = true;
                } else if (arg instanceof VarInsnNode level && level.getOpcode() == Opcodes.ILOAD
                        && !(level.getNext() instanceof LdcInsnNode raised && Integer.valueOf(Opcodes.ASM9).equals(raised.cst))) {
                    // an anonymous visitor (new ClassVisitor(ASM5, cv) { ... }) gets the level as a constructor argument: at least ASM9
                    method.instructions.insert(level, new MethodInsnNode(Opcodes.INVOKESTATIC, "java/lang/Math", "max", "(II)I", false));
                    method.instructions.insert(level, new LdcInsnNode(Opcodes.ASM9));
                    method.maxStack++; // the ASM9 operand sits on the stack beside the argument
                    changed = true;
                }
            }
        }
        if (fromAsm4 && node.superName.equals(METHOD_VISITOR)) bridgeOldMethodInsn(node);
        return changed;
    }

    private static final String METHOD_VISITOR = "org/objectweb/asm/MethodVisitor";
    private static final String OLD_CALL = "(ILjava/lang/String;Ljava/lang/String;Ljava/lang/String;)V";
    private static final String NEW_CALL = "(ILjava/lang/String;Ljava/lang/String;Ljava/lang/String;Z)V";
    private static final String SUPER_CALL = "mcc$superMethodInsn";

    /**
     * An ASM4 method visitor that overrides the 4-argument {@code visitMethodInsn}: from ASM5 on, ASM calls the 5-argument form, which no longer
     * falls back to the 4-argument one, so the raised visitor would never see a method call (Player API's constructor visitor inserts its
     * per-player object after the super constructor call there). The visitor gets a 5-argument override that calls its 4-argument one (a call
     * the old API cannot express, an interface flag that does not follow from the opcode, goes on unchanged), and its own {@code super} calls of
     * the 4-argument form go to the 5-argument super method (the 4-argument super method would call the new override again).
     */
    private static void bridgeOldMethodInsn(ClassNode node) {
        boolean old = false;
        for (MethodNode m : node.methods) {
            if (m.name.equals("visitMethodInsn") && m.desc.equals(NEW_CALL)) return;
            if (m.name.equals("visitMethodInsn") && m.desc.equals(OLD_CALL) && (m.access & (Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT)) == 0) old = true;
        }
        if (!old) return;
        for (MethodNode m : node.methods) {
            for (AbstractInsnNode n : m.instructions) {
                if (n instanceof MethodInsnNode call && call.getOpcode() == Opcodes.INVOKESPECIAL && call.owner.equals(METHOD_VISITOR)
                        && call.name.equals("visitMethodInsn") && call.desc.equals(OLD_CALL)) {
                    call.owner = node.name;
                    call.name = SUPER_CALL;
                }
            }
        }
        // the super method with the flag the old API implied
        MethodNode sup = new MethodNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC, SUPER_CALL, OLD_CALL, null, null);
        sup.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        for (int i = 1; i <= 4; i++) sup.instructions.add(new VarInsnNode(i == 1 ? Opcodes.ILOAD : Opcodes.ALOAD, i));
        interfaceFlag(sup);
        sup.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, METHOD_VISITOR, "visitMethodInsn", NEW_CALL, false));
        sup.instructions.add(new InsnNode(Opcodes.RETURN));
        sup.maxStack = 8;
        sup.maxLocals = 5;
        node.methods.add(sup);
        // the new override
        MethodNode bridge = new MethodNode(Opcodes.ACC_PUBLIC, "visitMethodInsn", NEW_CALL, null, null);
        LabelNode passOn = new LabelNode(new Label());
        bridge.instructions.add(new VarInsnNode(Opcodes.ILOAD, 5));
        interfaceFlag(bridge);
        bridge.instructions.add(new JumpInsnNode(Opcodes.IF_ICMPNE, passOn));
        bridge.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        for (int i = 1; i <= 4; i++) bridge.instructions.add(new VarInsnNode(i == 1 ? Opcodes.ILOAD : Opcodes.ALOAD, i));
        bridge.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, node.name, "visitMethodInsn", OLD_CALL, false));
        bridge.instructions.add(new InsnNode(Opcodes.RETURN));
        bridge.instructions.add(passOn);
        if ((node.version & 0xFFFF) >= Opcodes.V1_6) bridge.instructions.add(new org.objectweb.asm.tree.FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        bridge.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        for (int i = 1; i <= 5; i++) bridge.instructions.add(new VarInsnNode(i == 1 || i == 5 ? Opcodes.ILOAD : Opcodes.ALOAD, i));
        bridge.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, METHOD_VISITOR, "visitMethodInsn", NEW_CALL, false));
        bridge.instructions.add(new InsnNode(Opcodes.RETURN));
        bridge.maxStack = 8;
        bridge.maxLocals = 6;
        node.methods.add(bridge);
    }

    /** Pushes {@code opcode == INVOKEINTERFACE} for the opcode in local 1, without a branch (no stack map frame): 1 - ((x | -x) >>> 31), x = opcode - 185. */
    private static void interfaceFlag(MethodNode m) {
        m.instructions.add(new VarInsnNode(Opcodes.ILOAD, 1));
        m.instructions.add(new org.objectweb.asm.tree.IntInsnNode(Opcodes.SIPUSH, Opcodes.INVOKEINTERFACE));
        m.instructions.add(new InsnNode(Opcodes.ISUB));
        m.instructions.add(new InsnNode(Opcodes.DUP));
        m.instructions.add(new InsnNode(Opcodes.INEG));
        m.instructions.add(new InsnNode(Opcodes.IOR));
        m.instructions.add(new org.objectweb.asm.tree.IntInsnNode(Opcodes.BIPUSH, 31));
        m.instructions.add(new InsnNode(Opcodes.IUSHR));
        m.instructions.add(new InsnNode(Opcodes.ICONST_1));
        m.instructions.add(new InsnNode(Opcodes.SWAP));
        m.instructions.add(new InsnNode(Opcodes.ISUB));
    }

    private static AbstractInsnNode previous(AbstractInsnNode node) {
        do { node = node.getPrevious(); } while (node != null && node.getOpcode() < 0);
        return node;
    }
}
