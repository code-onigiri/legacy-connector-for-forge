package dev.modding.legacyconnector.loader.transform;

import java.util.ArrayList;
import java.util.List;
import org.objectweb.asm.Label;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Code a coremod transformer inserted at the end of a constructor of a Minecraft class the shim has (Player API: {@code
 * ClientPlayerAPI.afterLocalConstructing(this, mc, world, session, dimension)} at the end of {@code EntityPlayerSP.<init>}, which creates the
 * per-player objects every mod of the API hangs its behaviour on). The shim builds its objects through its own constructors (a view of the
 * modern player: {@code EntityPlayerSP(Player)}), so the legacy constructor never runs; the generated mixin runs the inserted code at the end of
 * every constructor of the shim class instead, with the arguments of the legacy constructor the shim class gives for the object ({@code
 * mcc$takeLegacyConstructorArgs(descriptor)}, in the shape of that constructor: once per object, so a constructor that delegates to another runs it once; null when the class gives none).
 * The code a transformer inserted right after the super constructor call (Player API: {@code clientPlayerAPI = ClientPlayerAPI.create(this)},
 * {@code beforeLocalConstructing}) runs there too, first: the constructor's own body between them is the shim's construction.
 * Fail closed: only straight-line insertions right after the super constructor call and right before the constructor's one return, reading
 * nothing but {@code this} and the parameters; one changed constructor per class; the handler does nothing unless the arguments have the
 * constructor's count and types.
 */
final class CoremodConstructorTails {
    static final String TAKE = "mcc$takeLegacyConstructorArgs";
    static final String TAIL_PREFIX = "mcc$ctorTail$";
    private static final String CI = "org/spongepowered/asm/mixin/injection/callback/CallbackInfo";
    private static final String INJECT = "Lorg/spongepowered/asm/mixin/injection/Inject;";
    private static final String AT = "Lorg/spongepowered/asm/mixin/injection/At;";

    private CoremodConstructorTails() {}

    /** The inserted code (copied) and the constructor's descriptor, or null when the change is not such a tail insertion. */
    record Tail(String desc, InsnList code) {}

    /** The constructor-tail insertions of the change; {@code why} gets the reasons a changed constructor is left alone. */
    static List<Tail> find(ClassNode before, ClassNode after, List<String> why) {
        List<Tail> out = new ArrayList<>();
        for (MethodNode a : after.methods) {
            if (!a.name.equals("<init>")) continue;
            MethodNode b = null;
            for (MethodNode m : before.methods) if (m.name.equals("<init>") && m.desc.equals(a.desc)) b = m;
            if (b == null) continue;
            List<AbstractInsnNode> bi = real(b), ai = real(a);
            if (bi.size() == ai.size()) continue; // unchanged (or not by insertion)
            String reason = tail(bi, ai, a.desc, superCall(bi, before), out);
            if (reason != null) why.add("<init>" + a.desc + " (" + reason + ")");
        }
        if (out.size() > 1) {
            for (Tail t : out) why.add("<init>" + t.desc() + " (more than one constructor changed)");
            out.clear();
        }
        return out;
    }

    /** The index of the super (or this) constructor call in the original constructor, or -1. */
    private static int superCall(List<AbstractInsnNode> code, ClassNode owner) {
        for (int i = 0; i < code.size(); i++) {
            if (code.get(i) instanceof MethodInsnNode m && m.getOpcode() == Opcodes.INVOKESPECIAL && m.name.equals("<init>")
                    && (m.owner.equals(owner.superName) || m.owner.equals(owner.name))) return i;
        }
        return -1;
    }

    /**
     * The code inserted right after the super constructor call (head) and right before the one return (tail), in that order, as one list; the rest
     * of the constructor must be unchanged. Null reason = found.
     */
    private static String tail(List<AbstractInsnNode> bi, List<AbstractInsnNode> ai, String desc, int sup, List<Tail> out) {
        if (ai.size() < bi.size() || bi.isEmpty()) return "not an insertion";
        if (bi.get(bi.size() - 1).getOpcode() != Opcodes.RETURN || ai.get(ai.size() - 1).getOpcode() != Opcodes.RETURN) return "no return at the end";
        for (AbstractInsnNode i : bi.subList(0, bi.size() - 1)) if (i.getOpcode() == Opcodes.RETURN) return "more than one return";
        for (AbstractInsnNode i : ai.subList(0, ai.size() - 1)) if (i.getOpcode() == Opcodes.RETURN) return "more than one return";
        int n = bi.size() - 1, added = ai.size() - bi.size();
        int start = sup + 1; // the head goes right after the super call (nothing before it may change)
        for (int i = 0; i < start; i++) if (!same(bi.get(i), ai.get(i))) return "changed before its end";
        int head = -1;
        for (int h = sup < 0 ? 0 : added; h >= 0 && head < 0; h--) {
            boolean match = true;
            for (int i = start; i < n && match; i++) match = same(bi.get(i), ai.get(i + h));
            if (match) head = h;
        }
        if (head < 0) return "changed before its end";
        List<AbstractInsnNode> inserted = new ArrayList<>(ai.subList(start, start + head));
        inserted.addAll(ai.subList(n + head, ai.size() - 1));
        int slots = 1;
        for (Type t : Type.getArgumentTypes(desc)) slots += t.getSize();
        InsnList code = new InsnList();
        for (AbstractInsnNode i : inserted) {
            int t = i.getType();
            if (t == AbstractInsnNode.JUMP_INSN || t == AbstractInsnNode.TABLESWITCH_INSN || t == AbstractInsnNode.LOOKUPSWITCH_INSN
                    || t == AbstractInsnNode.INVOKE_DYNAMIC_INSN || t == AbstractInsnNode.MULTIANEWARRAY_INSN) return "branches";
            if (i instanceof VarInsnNode v && (v.var >= slots || v.getOpcode() >= Opcodes.ISTORE)) return "uses locals of its own";
            if (i instanceof IincInsnNode) return "uses locals of its own";
            code.add(i.clone(java.util.Map.of()));
        }
        if (code.size() == 0) return "nothing inserted";
        out.add(new Tail(desc, code));
        return null;
    }

    /** The instructions that execute (no labels, line numbers or frames). */
    private static List<AbstractInsnNode> real(MethodNode m) {
        List<AbstractInsnNode> out = new ArrayList<>();
        for (AbstractInsnNode i : m.instructions) if (i.getOpcode() >= 0) out.add(i);
        return out;
    }

    private static boolean same(AbstractInsnNode x, AbstractInsnNode y) {
        if (x.getOpcode() != y.getOpcode() || x.getType() != y.getType()) return false;
        if (x instanceof MethodInsnNode a && y instanceof MethodInsnNode b) return a.owner.equals(b.owner) && a.name.equals(b.name) && a.desc.equals(b.desc);
        if (x instanceof FieldInsnNode a && y instanceof FieldInsnNode b) return a.owner.equals(b.owner) && a.name.equals(b.name) && a.desc.equals(b.desc);
        if (x instanceof VarInsnNode a && y instanceof VarInsnNode b) return a.var == b.var;
        if (x instanceof TypeInsnNode a && y instanceof TypeInsnNode b) return a.desc.equals(b.desc);
        if (x instanceof LdcInsnNode a && y instanceof LdcInsnNode b) return a.cst.equals(b.cst);
        if (x instanceof IntInsnNode a && y instanceof IntInsnNode b) return a.operand == b.operand;
        return true; // jumps compare by opcode (their targets may move with the insertion)
    }

    /**
     * Adds the tail's code as {@code mcc$ctorTail$<n>(constructor parameters)} and a TAIL injection into every constructor of the target that takes
     * the legacy arguments from the shim class and calls it. {@code target}: the Minecraft class (legacy name), {@code fields}: rewrites reads and
     * writes of fields the transformer added.
     */
    static void apply(ClassNode mixin, String target, Tail tail, int n, java.util.function.Consumer<InsnList> fields) {
        String body = TAIL_PREFIX + n;
        MethodNode m = new MethodNode(Opcodes.ACC_PUBLIC, body, tail.desc(), null, null);
        InsnList code = new InsnList();
        for (AbstractInsnNode i : tail.code()) code.add(i.clone(java.util.Map.of()));
        fields.accept(code);
        m.instructions = code;
        m.instructions.add(new org.objectweb.asm.tree.InsnNode(Opcodes.RETURN));
        int slots = 1;
        Type[] args = Type.getArgumentTypes(tail.desc());
        for (Type t : args) slots += t.getSize();
        m.maxLocals = slots;
        m.maxStack = code.size() + 4;
        mixin.methods.add(m);

        MethodNode h = new MethodNode(Opcodes.ACC_PRIVATE, body + "$inject", "(L" + CI + ";)V", null, null);
        Label skip = new Label();
        h.visitVarInsn(Opcodes.ALOAD, 0);
        // the constructor's descriptor (legacy names): the shim class gives the arguments in that version's shape (1.6.4's EntityPlayerMP takes a name)
        h.visitLdcInsn(tail.desc());
        h.visitMethodInsn(Opcodes.INVOKEVIRTUAL, target, TAKE, "(Ljava/lang/String;)[Ljava/lang/Object;", false);
        h.visitVarInsn(Opcodes.ASTORE, 2);
        h.visitVarInsn(Opcodes.ALOAD, 2);
        h.visitJumpInsn(Opcodes.IFNULL, skip);
        h.visitVarInsn(Opcodes.ALOAD, 2);
        h.visitInsn(Opcodes.ARRAYLENGTH);
        h.visitIntInsn(Opcodes.BIPUSH, args.length);
        h.visitJumpInsn(Opcodes.IF_ICMPNE, skip);
        for (int i = 0; i < args.length; i++) {
            h.visitVarInsn(Opcodes.ALOAD, 2);
            h.visitIntInsn(Opcodes.BIPUSH, i);
            h.visitInsn(Opcodes.AALOAD);
            h.visitTypeInsn(Opcodes.INSTANCEOF, boxed(args[i]));
            h.visitJumpInsn(Opcodes.IFEQ, skip);
        }
        h.visitVarInsn(Opcodes.ALOAD, 0);
        for (int i = 0; i < args.length; i++) {
            h.visitVarInsn(Opcodes.ALOAD, 2);
            h.visitIntInsn(Opcodes.BIPUSH, i);
            h.visitInsn(Opcodes.AALOAD);
            h.visitTypeInsn(Opcodes.CHECKCAST, boxed(args[i]));
            unbox(h, args[i]);
        }
        h.visitMethodInsn(Opcodes.INVOKEVIRTUAL, mixin.name, body, tail.desc(), false);
        h.visitLabel(skip);
        h.visitInsn(Opcodes.RETURN);
        h.visitMaxs(slots + 4, 3);
        AnnotationNode at = new AnnotationNode(AT);
        at.values = new ArrayList<>(List.of("value", "TAIL"));
        AnnotationNode inject = new AnnotationNode(INJECT);
        inject.values = new ArrayList<>(List.of("method", new ArrayList<>(List.of("<init>")), "at", new ArrayList<>(List.of(at)),
                "remap", Boolean.FALSE, "require", 0));
        h.visibleAnnotations = new ArrayList<>(List.of(inject));
        mixin.methods.add(h);
    }

    private static String boxed(Type t) {
        return switch (t.getSort()) {
            case Type.BOOLEAN -> "java/lang/Boolean";
            case Type.BYTE -> "java/lang/Byte";
            case Type.CHAR -> "java/lang/Character";
            case Type.SHORT -> "java/lang/Short";
            case Type.INT -> "java/lang/Integer";
            case Type.LONG -> "java/lang/Long";
            case Type.FLOAT -> "java/lang/Float";
            case Type.DOUBLE -> "java/lang/Double";
            default -> t.getInternalName();
        };
    }

    private static void unbox(MethodNode h, Type t) {
        String owner = boxed(t);
        switch (t.getSort()) {
            case Type.BOOLEAN -> h.visitMethodInsn(Opcodes.INVOKEVIRTUAL, owner, "booleanValue", "()Z", false);
            case Type.BYTE -> h.visitMethodInsn(Opcodes.INVOKEVIRTUAL, owner, "byteValue", "()B", false);
            case Type.CHAR -> h.visitMethodInsn(Opcodes.INVOKEVIRTUAL, owner, "charValue", "()C", false);
            case Type.SHORT -> h.visitMethodInsn(Opcodes.INVOKEVIRTUAL, owner, "shortValue", "()S", false);
            case Type.INT -> h.visitMethodInsn(Opcodes.INVOKEVIRTUAL, owner, "intValue", "()I", false);
            case Type.LONG -> h.visitMethodInsn(Opcodes.INVOKEVIRTUAL, owner, "longValue", "()J", false);
            case Type.FLOAT -> h.visitMethodInsn(Opcodes.INVOKEVIRTUAL, owner, "floatValue", "()F", false);
            case Type.DOUBLE -> h.visitMethodInsn(Opcodes.INVOKEVIRTUAL, owner, "doubleValue", "()D", false);
            default -> { }
        }
    }

    /** Whether the change leaves a constructor tail to apply (for callers deciding whether the class needs a mixin at all). */
    static boolean any(ClassNode before, ClassNode after) {
        return !find(before, after, new ArrayList<>()).isEmpty();
    }
}
