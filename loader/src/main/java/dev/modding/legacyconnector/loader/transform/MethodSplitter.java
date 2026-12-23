package dev.modding.legacyconnector.loader.transform;

import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodTooLargeException;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.CodeSizeEvaluator;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.LookupSwitchInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicInterpreter;
import org.objectweb.asm.tree.analysis.BasicValue;
import org.objectweb.asm.tree.analysis.Frame;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Keeps a method that grew past the JVM's 64 KB while it was translated. A mod that registers hundreds of recipes in one method is close to the limit
 * already, and the conversions the translation adds to each call push it over: the class could not be written and the whole mod was lost. Runs of whole
 * statements are moved, in order, into private static methods of the class.
 *
 * <p>Only what can be moved without a change of behaviour is: straight code (no jump, no jump target, no stack map frame, no exception range) that starts and
 * ends with an empty stack, whose variables from outside are only read and have a known type, and whose own variables nothing after it reads. Where that
 * is not enough the method is left too large, and the writer reports it as before.</p>
 */
final class MethodSplitter {
    private static final int LIMIT = 65535, TARGET = 60000, PART = 24000, WORTH = 200;
    /** No instruction except a switch takes more than 6 bytes: a shorter method cannot reach the limit. */
    private static final int FEWEST_INSTRUCTIONS = 10000;

    /** Bounds the search in a method whose statements all depend on each other. */
    private static final int MOST_FAILURES = 2000;

    private MethodSplitter() {}

    /** Splits the class's methods that cannot be written; returns the number of methods split. */
    static int apply(ClassNode node) {
        int changed = 0;
        List<MethodNode> large = new ArrayList<>();
        for (MethodNode m : List.copyOf(node.methods)) {
            if (m.instructions != null && m.instructions.size() >= FEWEST_INSTRUCTIONS && size(m) > LIMIT) large.add(m);
        }
        while (!large.isEmpty()) {
            // the writer names one method at a time
            MethodNode m = large.stream().filter(x -> tooLarge(node, x)).findFirst().orElse(null);
            if (m == null || !split(node, m)) break;
            large.remove(m);
            changed++;
        }
        return changed;
    }

    private static int size(MethodNode m) {
        CodeSizeEvaluator size = new CodeSizeEvaluator(null);
        m.accept(size);
        return size.getMaxSize();
    }

    /** The evaluator's size is an upper bound; the writer knows. The whole class is written, because a constant past the 256th of the class takes a longer form. */
    private static boolean tooLarge(ClassNode node, MethodNode m) {
        ClassWriter writer = new ClassWriter(0);
        node.accept(writer);
        try {
            writer.toByteArray();
            return false;
        } catch (MethodTooLargeException e) {
            return e.getMethodName().equals(m.name) && e.getDescriptor().equals(m.desc);
        }
    }

    /** Marks a reference whose class is not known (null, an array element). */
    private static final BasicValue UNKNOWN = new BasicValue(Type.getObjectType("java/lang/Object"));

    /** {@link BasicInterpreter} that keeps the classes of references. */
    private static final class Types extends BasicInterpreter {
        Types() {
            super(Opcodes.ASM9);
        }

        @Override
        public BasicValue newValue(Type type) {
            if (type == null || type.getSort() < Type.ARRAY) return super.newValue(type);
            String name = type.getInternalName();
            return name.equals("null") || name.equals("java/lang/Object") ? UNKNOWN : new BasicValue(type);
        }
    }

    static boolean split(ClassNode node, MethodNode m) {
        if ((node.access & Opcodes.ACC_INTERFACE) != 0 && (node.version & 0xFFFF) < Opcodes.V1_8) return false; // no methods with code there
        MethodMaximums.raise(m);
        AbstractInsnNode[] insns = m.instructions.toArray();
        for (AbstractInsnNode in : insns) if (in.getOpcode() == Opcodes.JSR || in.getOpcode() == Opcodes.RET) return false;
        int[] heights = MethodMaximums.heights(m);
        boolean[] join = joins(m, insns);
        boolean[] barrier = barriers(node, m, insns, join);
        Variables variables = new Variables(node, m, insns);
        Uses uses = new Uses(m, insns);
        int excess = size(m) - TARGET;
        List<Part> parts = new ArrayList<>();
        int next = 0, failures = 0;
        for (int i = 0; i < insns.length && excess > 0 && failures < MOST_FAILURES; i++) {
            variables.before(insns[i], join[i], heights[i]);
            if (i >= next && !barrier[i] && heights[i] == 1) {
                Part part = longest(insns, variables.frame, heights, barrier, uses, i);
                if (part == null) {
                    failures++;
                } else {
                    parts.add(part);
                    excess -= part.size;
                    next = part.end;
                }
            }
            variables.after(insns[i]);
        }
        if (parts.isEmpty()) return false;
        Set<String> names = new HashSet<>();
        for (MethodNode other : node.methods) names.add(other.name);
        int number = 0;
        for (Part part : parts) {
            String name;
            do {
                name = "mcc$part" + number++ + "$" + m.name.replaceAll("[<>]", "");
            } while (!names.add(name));
            move(node, m, insns, part, name);
        }
        dropLostLines(m);
        // names and lines of what moved: the variable table points at labels that are in another method now
        m.localVariables = null;
        m.visibleLocalVariableAnnotations = null;
        m.invisibleLocalVariableAnnotations = null;
        return true;
    }

    /** Statements {@code [start, end)} of the method, with the outer variables they read and the ones they set. */
    private record Part(int start, int end, int size, Map<Integer, Type> reads, Set<Integer> sets) {}

    /**
     * The types of the variables at one place, moved along the instructions: one frame, as one per instruction (ASM's Analyzer) does not fit the memory for
     * the methods this class is about. Where paths meet the stack map frame tells them; an old class without frames keeps the parameters it never sets.
     */
    private static final class Variables {
        final Frame<BasicValue> frame;
        private final Types types = new Types();
        private final BasicValue[] fixed;
        /** What the last stack map frame lists; a compressed frame changes it. */
        private final List<BasicValue> listed = new ArrayList<>();
        private boolean known = true;

        Variables(ClassNode node, MethodNode m, AbstractInsnNode[] insns) {
            frame = new Frame<>(m.maxLocals, m.maxStack);
            fixed = new BasicValue[m.maxLocals];
            java.util.Arrays.fill(fixed, BasicValue.UNINITIALIZED_VALUE);
            int slot = 0;
            if ((m.access & Opcodes.ACC_STATIC) == 0) listed.add(fixed[slot++] = types.newValue(Type.getObjectType(node.name)));
            for (Type arg : Type.getArgumentTypes(m.desc)) {
                listed.add(fixed[slot] = types.newValue(arg));
                slot += arg.getSize();
            }
            reset();
            for (AbstractInsnNode in : insns) {
                if (!(in instanceof VarInsnNode v) || !store(in)) continue;
                fixed[v.var] = BasicValue.UNINITIALIZED_VALUE;
                if (v.var > 0 && fixed[v.var - 1].getSize() == 2) fixed[v.var - 1] = BasicValue.UNINITIALIZED_VALUE;
                if (wide(in)) fixed[v.var + 1] = BasicValue.UNINITIALIZED_VALUE;
            }
        }

        private void reset() {
            for (int i = 0; i < fixed.length; i++) frame.setLocal(i, fixed[i]);
        }

        private void read(FrameNode f) {
            if (f.type == Opcodes.F_FULL || f.type == Opcodes.F_NEW) listed.clear();
            if (f.type == Opcodes.F_CHOP) {
                for (int i = 0; i < f.local.size() && !listed.isEmpty(); i++) listed.remove(listed.size() - 1);
            } else if (f.local != null && f.type != Opcodes.F_SAME && f.type != Opcodes.F_SAME1) {
                for (Object o : f.local) {
                    listed.add(o instanceof String s ? types.newValue(Type.getObjectType(s)) : o == Opcodes.LONG ? BasicValue.LONG_VALUE
                            : o == Opcodes.DOUBLE ? BasicValue.DOUBLE_VALUE : o == Opcodes.INTEGER ? BasicValue.INT_VALUE : o == Opcodes.FLOAT ? BasicValue.FLOAT_VALUE
                            : BasicValue.UNINITIALIZED_VALUE);
                }
            }
            for (int i = 0; i < fixed.length; i++) frame.setLocal(i, BasicValue.UNINITIALIZED_VALUE);
            int slot = 0;
            for (BasicValue v : listed) {
                if (slot >= fixed.length) return;
                frame.setLocal(slot, v);
                slot += v.getSize();
            }
        }

        void before(AbstractInsnNode in, boolean join, int height) {
            if (join) {
                if (in instanceof FrameNode f) read(f);
                else reset();
                known = false;
            }
            if (!known && height == 1) {
                frame.clearStack();
                known = true;
            }
        }

        void after(AbstractInsnNode in) {
            if (in.getOpcode() < 0) return;
            if (known) {
                try {
                    frame.execute(in, types);
                    return;
                } catch (AnalyzerException | RuntimeException e) {
                    known = false;
                }
            }
            if (in instanceof VarInsnNode v && store(in)) {
                frame.setLocal(v.var, BasicValue.UNINITIALIZED_VALUE);
                if (wide(in)) frame.setLocal(v.var + 1, BasicValue.UNINITIALIZED_VALUE);
            }
        }
    }

    private static boolean store(AbstractInsnNode in) {
        return in.getOpcode() >= Opcodes.ISTORE && in.getOpcode() <= Opcodes.ASTORE;
    }

    private static boolean wide(AbstractInsnNode in) {
        return in.getOpcode() == Opcodes.LSTORE || in.getOpcode() == Opcodes.DSTORE;
    }

    /** The places more than one path can lead to. */
    private static boolean[] joins(MethodNode m, AbstractInsnNode[] insns) {
        Set<LabelNode> targets = new HashSet<>();
        for (AbstractInsnNode in : insns) {
            if (in instanceof JumpInsnNode j) targets.add(j.label);
            else if (in instanceof TableSwitchInsnNode s) {
                targets.add(s.dflt);
                targets.addAll(s.labels);
            } else if (in instanceof LookupSwitchInsnNode s) {
                targets.add(s.dflt);
                targets.addAll(s.labels);
            }
        }
        if (m.tryCatchBlocks != null) for (TryCatchBlockNode t : m.tryCatchBlocks) targets.add(t.handler);
        boolean[] out = new boolean[insns.length];
        for (int i = 0; i < insns.length; i++) out[i] = insns[i] instanceof FrameNode || insns[i] instanceof LabelNode l && targets.contains(l);
        return out;
    }

    private static boolean[] barriers(ClassNode node, MethodNode m, AbstractInsnNode[] insns, boolean[] join) {
        boolean[] out = join.clone();
        for (int i = 0; i < insns.length; i++) {
            int op = insns[i].getOpcode();
            out[i] |= insns[i] instanceof JumpInsnNode || op >= Opcodes.RET && op <= Opcodes.RETURN || op == Opcodes.ATHROW || op == Opcodes.MONITORENTER || op == Opcodes.MONITOREXIT
                    // a final field is set by the initializer itself only
                    || insns[i] instanceof FieldInsnNode f && (op == Opcodes.PUTFIELD || op == Opcodes.PUTSTATIC) && isFinal(node, f);
        }
        if (m.tryCatchBlocks != null) {
            for (TryCatchBlockNode t : m.tryCatchBlocks) {
                for (int i = m.instructions.indexOf(t.start), end = m.instructions.indexOf(t.end); i <= end && i < insns.length; i++) out[i] = true;
            }
        }
        if (m.name.equals("<init>")) {
            // nothing before the call of the other constructor
            for (int i = 0; i < insns.length; i++) {
                out[i] = true;
                if (insns[i] instanceof MethodInsnNode c && c.name.equals("<init>") && (c.owner.equals(node.superName) || c.owner.equals(node.name))) break;
            }
        }
        return out;
    }

    private static boolean isFinal(ClassNode node, FieldInsnNode f) {
        return f.owner.equals(node.name) && node.fields.stream().anyMatch(x -> x.name.equals(f.name) && x.desc.equals(f.desc) && (x.access & Opcodes.ACC_FINAL) != 0);
    }

    private static Part longest(AbstractInsnNode[] insns, Frame<BasicValue> before, int[] heights, boolean[] barrier, Uses uses, int start) {
        CodeSizeEvaluator size = new CodeSizeEvaluator(null);
        Map<Integer, Type> reads = new TreeMap<>();
        Set<Integer> sets = new HashSet<>();
        Part best = null;
        for (int i = start; i < insns.length && !barrier[i]; i++) {
            AbstractInsnNode in = insns[i];
            int var = variable(in);
            if (var >= 0) {
                boolean store = store(in);
                if (!store && !sets.contains(var)) {
                    // changed in place: the change would be lost
                    if (in instanceof IincInsnNode) break;
                    BasicValue value = before.getLocal(var);
                    if (value == null || value.getType() == null || value.equals(UNKNOWN)) break;
                    reads.put(var, value.getType());
                }
                if (store) {
                    if (reads.containsKey(var)) break; // one slot, two variables: not worth the bookkeeping
                    sets.add(var);
                    if (wide(in)) sets.add(var + 1);
                }
            }
            if (in.getOpcode() >= 0) in.accept(size);
            if (size.getMaxSize() > PART) break;
            int end = i + 1;
            if (in.getOpcode() < 0 || end >= insns.length || heights[end] != 1 || size.getMaxSize() < WORTH || slots(reads) > 200) continue;
            if (unused(insns, barrier, uses, end, sets)) best = new Part(start, end, size.getMaxSize(), Map.copyOf(reads), Set.copyOf(sets));
        }
        return best;
    }

    private static int slots(Map<Integer, Type> reads) {
        return reads.values().stream().mapToInt(Type::getSize).sum();
    }

    private static int variable(AbstractInsnNode in) {
        return in instanceof VarInsnNode v ? v.var : in instanceof IincInsnNode i ? i.var : -1;
    }

    /**
     * Whether the rest of the method does without the variables set in {@code [start, end)}: the next use is a new value in the same straight code, or no
     * path reads the old one and no stack map frame lists the variable.
     */
    private static boolean unused(AbstractInsnNode[] insns, boolean[] barrier, Uses uses, int end, Set<Integer> sets) {
        Set<Integer> open = new HashSet<>(sets);
        int i = end;
        for (; i < insns.length && !open.isEmpty() && !barrier[i]; i++) {
            int var = variable(insns[i]);
            if (var < 0) continue;
            boolean store = store(insns[i]);
            if (!store && open.contains(var)) return false;
            if (store) {
                open.remove(var);
                if (wide(insns[i])) open.remove(var + 1);
            }
        }
        for (int var : open) if (uses.framed.get(var) || i < insns.length && uses.live[i].get(var)) return false;
        return true;
    }

    /** Which variables are read later, for each instruction, and which ones the method's stack map frames list. */
    private static final class Uses {
        final BitSet[] live;
        final BitSet framed = new BitSet();

        Uses(MethodNode m, AbstractInsnNode[] insns) {
            live = new BitSet[insns.length + 1];
            for (int i = 0; i < live.length; i++) live[i] = new BitSet();
            boolean changed = true;
            while (changed) {
                changed = false;
                for (int i = insns.length - 1; i >= 0; i--) {
                    AbstractInsnNode in = insns[i];
                    int op = in.getOpcode();
                    BitSet now = new BitSet();
                    boolean ends = op == Opcodes.GOTO || op == Opcodes.ATHROW || op >= Opcodes.TABLESWITCH && op <= Opcodes.RETURN;
                    if (!ends) now.or(live[i + 1]);
                    if (in instanceof JumpInsnNode j) now.or(at(m, j.label));
                    else if (in instanceof TableSwitchInsnNode s) {
                        now.or(at(m, s.dflt));
                        for (LabelNode l : s.labels) now.or(at(m, l));
                    } else if (in instanceof LookupSwitchInsnNode s) {
                        now.or(at(m, s.dflt));
                        for (LabelNode l : s.labels) now.or(at(m, l));
                    }
                    int var = variable(in);
                    if (var >= 0) now.set(var, !store(in));
                    if (m.tryCatchBlocks != null) {
                        for (TryCatchBlockNode t : m.tryCatchBlocks) {
                            if (i >= m.instructions.indexOf(t.start) && i < m.instructions.indexOf(t.end)) now.or(at(m, t.handler));
                        }
                    }
                    if (now.equals(live[i])) continue;
                    live[i] = now;
                    changed = true;
                }
            }
            frames(m, insns);
        }

        private BitSet at(MethodNode m, LabelNode label) {
            return live[m.instructions.indexOf(label)];
        }

        private void frames(MethodNode m, AbstractInsnNode[] insns) {
            int parameters = (Type.getArgumentsAndReturnSizes(m.desc) >> 2) - ((m.access & Opcodes.ACC_STATIC) != 0 ? 1 : 0);
            int appended = 0;
            for (AbstractInsnNode in : insns) {
                if (!(in instanceof FrameNode f)) continue;
                framed.set(0, parameters);
                // a compressed frame adds to the one before: count every addition as if none was taken back
                if (f.type == Opcodes.F_FULL || f.type == Opcodes.F_NEW) {
                    framed.set(0, Math.max(1, size(f.local)));
                    appended = Math.max(appended, size(f.local));
                } else if (f.type == Opcodes.F_APPEND) {
                    appended = Math.max(appended, parameters) + size(f.local);
                    framed.set(0, appended);
                }
            }
        }

        private static int size(List<Object> types) {
            int n = 0;
            if (types != null) for (Object t : types) n += t == Opcodes.LONG || t == Opcodes.DOUBLE ? 2 : 1;
            return n;
        }
    }

    /** Line numbers whose label stayed in the other method. */
    private static void dropLostLines(MethodNode m) {
        Set<LabelNode> labels = new HashSet<>();
        for (AbstractInsnNode in : m.instructions) if (in instanceof LabelNode l) labels.add(l);
        for (AbstractInsnNode in : m.instructions.toArray()) if (in instanceof LineNumberNode l && !labels.contains(l.start)) m.instructions.remove(in);
    }

    private static void move(ClassNode node, MethodNode m, AbstractInsnNode[] insns, Part part, String name) {
        Map<Integer, Integer> slots = new TreeMap<>();
        StringBuilder desc = new StringBuilder("(");
        InsnList call = new InsnList();
        int next = 0;
        for (var read : new TreeMap<>(part.reads).entrySet()) {
            Type type = read.getValue();
            slots.put(read.getKey(), next);
            next += type.getSize();
            desc.append(type.getDescriptor());
            call.add(new VarInsnNode(type.getOpcode(Opcodes.ILOAD), read.getKey()));
        }
        // the part's own variables keep their distance, so that a long stays in two slots
        int own = next - part.sets.stream().mapToInt(Integer::intValue).min().orElse(0);
        desc.append(")V");
        boolean itf = (node.access & Opcodes.ACC_INTERFACE) != 0;
        call.add(new MethodInsnNode(Opcodes.INVOKESTATIC, node.name, name, desc.toString(), itf));
        m.instructions.insertBefore(insns[part.start], call);
        MethodNode out = new MethodNode(Opcodes.ASM9, Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC, name, desc.toString(), null, null);
        for (int i = part.start; i < part.end; i++) {
            AbstractInsnNode in = insns[i];
            m.instructions.remove(in);
            if (in instanceof VarInsnNode v) v.var = slots.getOrDefault(v.var, v.var + own);
            else if (in instanceof IincInsnNode c) c.var = slots.getOrDefault(c.var, c.var + own);
            out.instructions.add(in);
        }
        out.instructions.add(new org.objectweb.asm.tree.InsnNode(Opcodes.RETURN));
        dropLostLines(out);
        out.maxStack = m.maxStack;
        out.maxLocals = next;
        MethodMaximums.raise(out);
        node.methods.add(out);
    }
}
