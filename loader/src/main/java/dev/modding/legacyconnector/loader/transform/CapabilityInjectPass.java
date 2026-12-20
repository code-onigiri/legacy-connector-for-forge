package dev.modding.legacyconnector.loader.transform;

import java.util.ArrayList;
import java.util.List;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Forge 36/37 (1.16.5, 1.17.1) {@code @CapabilityInject(IFoo.class)} on static fields and static methods: Forge found them in the mod's scan data and
 * filled them when the capability was registered; Forge 38 removed the annotation ({@code CapabilityToken} replaced it). The end of the class
 * initializer (after the mod's own {@code FOO = null}) sets every annotated field to
 * {@code CapabilityInject1165.inject("a.b.IFoo", ThisClass.class)} and calls every annotated method with it when it is not null. The interface is named
 * by string: a class literal of an optional mod's interface would fail the initializer when that mod is missing.
 */
final class CapabilityInjectPass {
    static final String HELPER = "dev/modding/legacyconnector/v1_16_5/migrate/CapabilityInject1165";
    static final String CAPABILITY = "legacyconnector/v1_20_1/net/minecraftforge/common/capabilities/Capability";
    static final String INJECT_DESC = "(Ljava/lang/String;Ljava/lang/Class;)L" + CAPABILITY + ";";

    private CapabilityInjectPass() {}

    /** The annotation in any of the names a translated class can carry for it (Forge's, or a stage's rename of it). */
    static boolean isInject(String desc) {
        return desc.endsWith("/CapabilityInject;");
    }

    static Type target(List<AnnotationNode> annotations) {
        if (annotations == null) return null;
        for (AnnotationNode a : annotations) {
            if (!isInject(a.desc) || a.values == null) continue;
            for (int i = 0; i + 1 < a.values.size(); i += 2) if ("value".equals(a.values.get(i)) && a.values.get(i + 1) instanceof Type t) return t;
        }
        return null;
    }

    static int apply(ClassNode node) {
        InsnList code = new InsnList();
        int n = 0;
        for (FieldNode f : node.fields) {
            if ((f.access & Opcodes.ACC_STATIC) == 0) continue;
            Type t = target(f.visibleAnnotations);
            if (t == null) t = target(f.invisibleAnnotations);
            if (t == null) continue;
            load(node, code, t);
            code.add(new FieldInsnNode(Opcodes.PUTSTATIC, node.name, f.name, f.desc));
            if ((f.access & Opcodes.ACC_FINAL) != 0 && f.value == null) f.access &= ~Opcodes.ACC_FINAL;
            n++;
        }
        for (MethodNode m : node.methods) {
            if ((m.access & Opcodes.ACC_STATIC) == 0 || Type.getArgumentTypes(m.desc).length != 1) continue;
            Type t = target(m.visibleAnnotations);
            if (t == null) t = target(m.invisibleAnnotations);
            if (t == null) continue;
            LabelNode skip = new LabelNode();
            load(node, code, t);
            code.add(new InsnNode(Opcodes.DUP));
            LabelNode call = new LabelNode();
            code.add(new JumpInsnNode(Opcodes.IFNONNULL, call));
            code.add(new InsnNode(Opcodes.POP));
            code.add(new JumpInsnNode(Opcodes.GOTO, skip));
            code.add(call);
            Type param = Type.getArgumentTypes(m.desc)[0];
            if (!param.getInternalName().equals(CAPABILITY)) code.add(new org.objectweb.asm.tree.TypeInsnNode(Opcodes.CHECKCAST, param.getInternalName()));
            code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, node.name, m.name, m.desc, (node.access & Opcodes.ACC_INTERFACE) != 0));
            Type ret = Type.getReturnType(m.desc);
            if (ret.getSize() == 1) code.add(new InsnNode(Opcodes.POP));
            else if (ret.getSize() == 2) code.add(new InsnNode(Opcodes.POP2));
            code.add(skip);
            n++;
        }
        if (n == 0) return 0;
        MethodNode clinit = null;
        for (MethodNode m : node.methods) if (m.name.equals("<clinit>")) clinit = m;
        if (clinit == null) {
            clinit = new MethodNode(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
            clinit.instructions.add(new InsnNode(Opcodes.RETURN));
            node.methods.add(clinit);
        }
        // before every return of the initializer; the code is copied for all but the last
        List<AbstractInsnNode> returns = new ArrayList<>();
        for (AbstractInsnNode in : clinit.instructions) if (in.getOpcode() == Opcodes.RETURN) returns.add(in);
        for (int i = 0; i < returns.size(); i++) {
            InsnList copy = i == returns.size() - 1 ? code : clone(code);
            clinit.instructions.insertBefore(returns.get(i), copy);
        }
        clinit.maxStack = Math.max(clinit.maxStack, 3);
        return n;
    }

    private static void load(ClassNode node, InsnList code, Type t) {
        code.add(new LdcInsnNode(t.getClassName()));
        code.add(new LdcInsnNode(Type.getObjectType(node.name)));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "inject", INJECT_DESC, false));
    }

    private static InsnList clone(InsnList code) {
        java.util.Map<LabelNode, LabelNode> labels = new java.util.HashMap<>();
        for (AbstractInsnNode in : code) if (in instanceof LabelNode l) labels.put(l, new LabelNode());
        InsnList out = new InsnList();
        for (AbstractInsnNode in : code) out.add(in.clone(labels));
        return out;
    }
}
