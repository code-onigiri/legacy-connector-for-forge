package dev.modding.legacyconnector.loader.transform;

import java.util.List;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * The SuperWrapper library (com.KAIIIAK.superwrapper, bundled with hooklib-based coremods such as ASJCore): a static method annotated
 * {@code @SuperWrapper} whose first parameter is the target object is a placeholder (its body throws) that the library's class transformer
 * turns into a non-virtual "super" call of the same-named method of the target class, through a bridge method it injects into that class.
 * Under the layer the targets are mostly shim classes (ItemTool, Entity, BlockContainer...), which no legacy transformer ever sees, so the
 * placeholder kept throwing (ASJCore's reach hooks broke every LOTR dagger's attribute lookup).
 *
 * <p>Here each such method's body becomes one invokedynamic whose bootstrap ({@code core.SuperWrapperCalls}) resolves, at first call, the
 * method of the target class as {@code invokespecial} from inside that class would: the target class's own (or inherited) implementation,
 * skipping overrides of subclasses. The call site's descriptor is the container's own (already translated), so types need no mapping.</p>
 */
public final class SuperWrappers {
    private SuperWrappers() {}

    static final String ANNOTATION = "Lcom/KAIIIAK/superwrapper/SuperWrapper;";
    private static final Handle BOOTSTRAP = new Handle(Opcodes.H_INVOKESTATIC, "dev/modding/legacyconnector/core/SuperWrapperCalls", "bootstrap",
            "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/String;)Ljava/lang/invoke/CallSite;", false);

    /** @return the number of placeholder methods given a real body */
    public static int apply(ClassNode node) {
        int changed = 0;
        // invokedynamic needs class file 51; older classes would need stack map frames for all their methods (SuperWrapper itself targets Java 8)
        if ((node.version & 0xFFFF) < Opcodes.V1_7) return 0;
        for (MethodNode m : node.methods) {
            if ((m.access & Opcodes.ACC_STATIC) == 0 || (m.access & Opcodes.ACC_ABSTRACT) != 0) continue;
            AnnotationNode wrapper = find(m.visibleAnnotations);
            if (wrapper == null) wrapper = find(m.invisibleAnnotations);
            if (wrapper == null) continue;
            Type[] args = Type.getArgumentTypes(m.desc);
            if (args.length == 0 || args[0].getSort() != Type.OBJECT) continue;
            String targetClass = value(wrapper, "targetClass");
            String targetMethod = value(wrapper, "targetMethod");
            String name = targetMethod.isEmpty() ? m.name : targetMethod;
            InsnList code = new InsnList();
            int slot = 0;
            for (Type t : args) {
                code.add(new VarInsnNode(t.getOpcode(Opcodes.ILOAD), slot));
                slot += t.getSize();
            }
            code.add(new InvokeDynamicInsnNode(name, m.desc, BOOTSTRAP, targetClass));
            code.add(new InsnNode(Type.getReturnType(m.desc).getOpcode(Opcodes.IRETURN)));
            m.instructions.clear();
            m.instructions.add(code);
            m.tryCatchBlocks.clear();
            if (m.localVariables != null) m.localVariables.clear();
            m.maxStack = Math.max(slot, 2);
            m.maxLocals = Math.max(m.maxLocals, slot);
            changed++;
        }
        return changed;
    }

    private static AnnotationNode find(List<AnnotationNode> list) {
        if (list == null) return null;
        for (AnnotationNode a : list) if (ANNOTATION.equals(a.desc)) return a;
        return null;
    }

    private static String value(AnnotationNode a, String key) {
        if (a.values == null) return "";
        for (int i = 0; i + 1 < a.values.size(); i += 2) {
            if (key.equals(a.values.get(i)) && a.values.get(i + 1) instanceof String s) return s.replace('/', '.');
        }
        return "";
    }
}
