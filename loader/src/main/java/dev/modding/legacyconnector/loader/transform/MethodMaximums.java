package dev.modding.legacyconnector.loader.transform;

import java.util.Arrays;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.ConstantDynamic;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.LookupSwitchInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.MultiANewArrayInsnNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Raises a method's operand stack and local variable maxima to what its instructions need, once, right before the class is written. Translated classes are written
 * with {@code new ClassWriter(0)} (their own stack map frames are kept), which writes {@code maxStack} and {@code maxLocals} as they are: a pass that inserted
 * instructions at the method's deepest point without raising them made the JVM refuse the whole class ("Operand stack overflow"). ASM's
 * {@code COMPUTE_MAXS} is not used because it counts unreachable code as empty, while the verifier checks that code from its stack map frame too.
 *
 * <p>The maxima are never lowered: a mod's own larger value stays. One visit per instruction, no type analysis.</p>
 */
public final class MethodMaximums {
    private MethodMaximums() {}

    /** What each opcode adds to the stack; instructions whose effect depends on their operands are handled in {@link #delta}. */
    private static final int[] DELTA = new int[200];

    private static void set(int delta, int... opcodes) {
        for (int o : opcodes) DELTA[o] = delta;
    }

    private static void range(int delta, int from, int to) {
        Arrays.fill(DELTA, from, to + 1, delta);
    }

    static {
        range(1, Opcodes.ACONST_NULL, Opcodes.SIPUSH);
        set(2, Opcodes.LCONST_0, Opcodes.LCONST_1, Opcodes.DCONST_0, Opcodes.DCONST_1, Opcodes.LLOAD, Opcodes.DLOAD);
        set(1, Opcodes.ILOAD, Opcodes.FLOAD, Opcodes.ALOAD);
        range(-1, Opcodes.IALOAD, Opcodes.SALOAD);
        set(0, Opcodes.LALOAD, Opcodes.DALOAD);
        range(-1, Opcodes.ISTORE, Opcodes.ASTORE);
        set(-2, Opcodes.LSTORE, Opcodes.DSTORE);
        range(-3, Opcodes.IASTORE, Opcodes.SASTORE);
        set(-4, Opcodes.LASTORE, Opcodes.DASTORE);
        set(-1, Opcodes.POP);
        set(-2, Opcodes.POP2);
        range(1, Opcodes.DUP, Opcodes.DUP_X2);
        range(2, Opcodes.DUP2, Opcodes.DUP2_X2);
        for (int o = Opcodes.IADD; o <= Opcodes.DREM; o++) DELTA[o] = (o - Opcodes.IADD) % 2 == 0 ? -1 : -2;
        range(-1, Opcodes.ISHL, Opcodes.LUSHR);
        for (int o = Opcodes.IAND; o <= Opcodes.LXOR; o++) DELTA[o] = (o - Opcodes.IAND) % 2 == 0 ? -1 : -2;
        set(1, Opcodes.I2L, Opcodes.I2D, Opcodes.F2L, Opcodes.F2D);
        set(-1, Opcodes.L2I, Opcodes.L2F, Opcodes.D2I, Opcodes.D2F);
        set(-3, Opcodes.LCMP, Opcodes.DCMPL, Opcodes.DCMPG);
        set(-1, Opcodes.FCMPL, Opcodes.FCMPG);
        range(-1, Opcodes.IFEQ, Opcodes.IFLE);
        range(-2, Opcodes.IF_ICMPEQ, Opcodes.IF_ACMPNE);
        set(-1, Opcodes.TABLESWITCH, Opcodes.LOOKUPSWITCH, Opcodes.IRETURN, Opcodes.FRETURN, Opcodes.ARETURN, Opcodes.ATHROW,
                Opcodes.MONITORENTER, Opcodes.MONITOREXIT, Opcodes.IFNULL, Opcodes.IFNONNULL);
        set(-2, Opcodes.LRETURN, Opcodes.DRETURN);
        set(1, Opcodes.NEW);
    }

    /**
     * A writer that keeps the class's own frames, after {@link #raise}: for {@code node.accept(writer)}. A method the translation made too long for the
     * class file is divided first ({@link MethodSplitter}).
     */
    static ClassWriter writer(ClassNode node) {
        MethodSplitter.apply(node);
        raise(node);
        return new ClassWriter(0);
    }

    /** Raises the maxima of the class's methods where they are too small; returns the number of methods changed. */
    public static int raise(ClassNode node) {
        int changed = 0;
        for (MethodNode m : node.methods) if (raise(m)) changed++;
        return changed;
    }

    static boolean raise(MethodNode m) {
        if (m.instructions == null || m.instructions.size() == 0) return false;
        int stack = Math.max(m.maxStack, stack(m)), locals = Math.max(m.maxLocals, locals(m));
        if (stack == m.maxStack && locals == m.maxLocals) return false;
        m.maxStack = stack;
        m.maxLocals = locals;
        return true;
    }

    private static int locals(MethodNode m) {
        int max = (Type.getArgumentsAndReturnSizes(m.desc) >> 2) - ((m.access & Opcodes.ACC_STATIC) != 0 ? 1 : 0);
        for (AbstractInsnNode in = m.instructions.getFirst(); in != null; in = in.getNext()) {
            if (in instanceof VarInsnNode v) {
                int op = v.getOpcode();
                boolean wide = op == Opcodes.LLOAD || op == Opcodes.DLOAD || op == Opcodes.LSTORE || op == Opcodes.DSTORE;
                max = Math.max(max, v.var + (wide ? 2 : 1));
            } else if (in instanceof IincInsnNode i) {
                max = Math.max(max, i.var + 1);
            } else if (in instanceof FrameNode f && (f.type == Opcodes.F_FULL || f.type == Opcodes.F_NEW)) {
                max = Math.max(max, size(f.local));
            }
        }
        return max;
    }

    private static int stack(MethodNode m) {
        return stack(m, new int[m.instructions.size()]);
    }

    /** The stack's height before each instruction, plus one; 0 = not reached. */
    static int[] heights(MethodNode m) {
        int[] height = new int[m.instructions.size()];
        stack(m, height);
        return height;
    }

    private static int stack(MethodNode m, int[] height) {
        AbstractInsnNode[] insns = m.instructions.toArray();
        Walk w = new Walk(m, height, new int[insns.length]);
        w.reach(0, 0);
        if (m.tryCatchBlocks != null) for (TryCatchBlockNode t : m.tryCatchBlocks) w.reach(t.handler, 1);
        w.run(insns);
        // code no jump reaches is verified all the same, from the frame it starts with
        for (int i = 0; i < insns.length; i++) {
            if (height[i] != 0 || !(insns[i] instanceof FrameNode f)) continue;
            w.reach(i, f.type == Opcodes.F_FULL || f.type == Opcodes.F_NEW || f.type == Opcodes.F_SAME1 ? size(f.stack) : 0);
            w.run(insns);
        }
        return w.max;
    }

    private static int size(java.util.List<Object> types) {
        if (types == null) return 0;
        int n = 0;
        for (Object t : types) n += t == Opcodes.LONG || t == Opcodes.DOUBLE ? 2 : 1;
        return n;
    }

    /** The instructions still to visit; each is visited once, with the height it was first reached with (the verifier wants the same height on every path). */
    private static final class Walk {
        private final MethodNode method;
        private final int[] height, open;
        private int count;
        int max;

        Walk(MethodNode method, int[] height, int[] open) {
            this.method = method;
            this.height = height;
            this.open = open;
        }

        void reach(AbstractInsnNode at, int h) {
            reach(method.instructions.indexOf(at), h);
        }

        void reach(int at, int h) {
            max = Math.max(max, h);
            if (at < 0 || at >= height.length || height[at] != 0) return; // -1: a label a pass took out
            height[at] = h + 1;
            open[count++] = at;
        }

        void run(AbstractInsnNode[] insns) {
            while (count > 0) {
                int at = open[--count];
                AbstractInsnNode in = insns[at];
                int op = in.getOpcode();
                int after = Math.max(0, height[at] - 1 + delta(in));
                if (in instanceof JumpInsnNode j) {
                    reach(j.label, op == Opcodes.JSR ? after + 1 : after); // the return address; the subroutine takes it off again
                } else if (in instanceof TableSwitchInsnNode s) {
                    reach(s.dflt, after);
                    for (LabelNode l : s.labels) reach(l, after);
                } else if (in instanceof LookupSwitchInsnNode s) {
                    reach(s.dflt, after);
                    for (LabelNode l : s.labels) reach(l, after);
                }
                boolean ends = op == Opcodes.GOTO || op == Opcodes.RET || op == Opcodes.ATHROW || op >= Opcodes.TABLESWITCH && op <= Opcodes.RETURN;
                if (!ends) reach(at + 1, after);
            }
        }
    }

    private static int delta(AbstractInsnNode in) {
        int op = in.getOpcode();
        if (op < 0) return 0;
        if (in instanceof MethodInsnNode c) return call(c.desc, op == Opcodes.INVOKESTATIC);
        if (in instanceof InvokeDynamicInsnNode d) return call(d.desc, true);
        if (in instanceof FieldInsnNode f) {
            int size = Type.getType(f.desc).getSize();
            return switch (op) {
                case Opcodes.GETSTATIC -> size;
                case Opcodes.PUTSTATIC -> -size;
                case Opcodes.GETFIELD -> size - 1;
                default -> -size - 1;
            };
        }
        if (in instanceof LdcInsnNode l) {
            return l.cst instanceof Long || l.cst instanceof Double || l.cst instanceof ConstantDynamic c && c.getSize() == 2 ? 2 : 1;
        }
        if (in instanceof MultiANewArrayInsnNode a) return 1 - a.dims;
        return DELTA[op];
    }

    private static int call(String desc, boolean isStatic) {
        int sizes = Type.getArgumentsAndReturnSizes(desc); // the arguments' size counts a receiver
        return (sizes & 3) - (sizes >> 2) + (isStatic ? 1 : 0);
    }
}
