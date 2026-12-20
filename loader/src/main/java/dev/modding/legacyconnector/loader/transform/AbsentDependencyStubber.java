package dev.modding.legacyconnector.loader.transform;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.MultiANewArrayInsnNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.TypeInsnNode;

/**
 * Integrations with mods that are not installed (IC2, Applied Energistics, ...) usually live in methods that are only
 * called when the mod is present. The JVM verifies a whole class at once, though, and verifying such a method may
 * require loading the absent API (e.g. to check an argument is assignable to {@code IRecipeInput}), so the entire
 * class fails to load. Methods whose code references classes that exist nowhere get the reference replaced by
 * {@code throw new NoClassDefFoundError(<class>)} from the first such reference on: the class verifies, and only that
 * path fails - lazily, as the mod expected. Methods that catch Throwable/Error/LinkageError themselves are left alone.
 */
public final class AbsentDependencyStubber {
    private AbsentDependencyStubber() {}

    public static int apply(ClassNode node, Hierarchy hierarchy) {
        return apply(node, hierarchy, null);
    }

    /** {@code report}: a class of a required modern library that is missing there is an unresolved link, not an optional integration; may be null. */
    public static int apply(ClassNode node, Hierarchy hierarchy, LinkReport report) {
        int stubbed = 0;
        for (MethodNode m : node.methods) {
            if (m.instructions.size() == 0 || guarded(m) || patternOnly(m)) continue;
            String unverifiable = failsVerification(node.name, m, hierarchy);
            if (unverifiable != null) {
                failWhole(m, unverifiable);
                if (report != null) report.absentRequiredLibClass(hierarchy, unverifiable.replace('.', '/'), node.name);
                stubbed++;
                continue;
            }
            if (stubMethod(m, hierarchy, report, node.name)) stubbed++;
        }
        return stubbed;
    }

    /** Annotations of methods whose code is data: a library reads the instructions from the class file as a pattern and never runs them. */
    private static final java.util.Set<String> PATTERN_ANNOTATIONS = java.util.Set.of(
            // KASMLib's HookReplacer (ASJCore, Alfheim): startFROM ... startTO ... stop() markers around the code to find and its replacement;
            // a stub would drop the stop() marker and the library's container parser throws, failing the whole coremod plugin
            "Lcom/KAIIIAK/classManipulators/HookReplacer;");

    private static boolean patternOnly(MethodNode m) {
        for (var list : java.util.Arrays.asList(m.visibleAnnotations, m.invisibleAnnotations)) {
            if (list != null) for (var a : list) if (PATTERN_ANNOTATIONS.contains(a.desc)) return true;
        }
        return false;
    }

    /**
     * The absent class the JVM's verifier would have to load to verify this method, or null. A value of an absent class type that is
     * passed to a parameter (or receiver, field, return type) of another class type needs that class loaded for the assignability
     * check, so on a real JVM the whole class fails to link and none of the method runs (IC2's BuildCraft submodule adds a canner
     * recipe first and only then reaches the oil fluid list: with the stubbed class verifying, the recipe was added with an empty
     * output). Types are tracked by a light data-flow pass; a value whose type is unknown (merged, loaded from a local of a loop) is
     * never reported, so this only fires where the verifier certainly loads the class.
     */
    private static String failsVerification(String owner, MethodNode m, Hierarchy h) {
        if (m.name.startsWith("<")) return null;
        boolean any = false;
        for (AbstractInsnNode n : m.instructions) {
            if (missingIn(n, h) != null) {
                any = true;
                break;
            }
        }
        if (!any) return null;
        org.objectweb.asm.tree.analysis.Frame<org.objectweb.asm.tree.analysis.BasicValue>[] frames;
        try {
            frames = new org.objectweb.asm.tree.analysis.Analyzer<>(new TypedInterpreter()).analyze(owner, m);
        } catch (org.objectweb.asm.tree.analysis.AnalyzerException | RuntimeException e) {
            return null;
        }
        AbstractInsnNode[] insns = m.instructions.toArray();
        for (int i = 0; i < insns.length; i++) {
            var f = frames[i];
            if (f == null) continue;
            AbstractInsnNode insn = insns[i];
            String bad = null;
            if (insn instanceof MethodInsnNode mi) {
                Type[] args = Type.getArgumentTypes(mi.desc);
                int top = f.getStackSize();
                for (int a = 0; a < args.length && bad == null; a++) {
                    bad = loaded(h, f.getStack(top - args.length + a).getType(), args[a]);
                }
                if (bad == null && mi.getOpcode() != Opcodes.INVOKESTATIC && mi.getOpcode() != Opcodes.INVOKEINTERFACE) {
                    bad = loaded(h, f.getStack(top - args.length - 1).getType(), Type.getObjectType(mi.owner));
                }
            } else if (insn instanceof FieldInsnNode fi && (fi.getOpcode() == Opcodes.PUTFIELD || fi.getOpcode() == Opcodes.PUTSTATIC)) {
                int top = f.getStackSize();
                bad = loaded(h, f.getStack(top - 1).getType(), Type.getType(fi.desc));
            } else if (insn.getOpcode() == Opcodes.ARETURN) {
                bad = loaded(h, f.getStack(f.getStackSize() - 1).getType(), Type.getReturnType(m.desc));
            }
            if (bad != null) return bad.replace('/', '.');
        }
        return null;
    }

    /** The absent class of {@code value} when assigning it to {@code target} makes the verifier load it, else null. */
    private static String loaded(Hierarchy h, Type value, Type target) {
        if (value == null || value.getSort() != Type.OBJECT || target.getSort() != Type.OBJECT) return null;
        String v = value.getInternalName();
        String t = target.getInternalName();
        if (v.equals(t) || t.equals("java/lang/Object") || v.equals("null") || absent(h, v) == null) return null;
        var info = h.find(t);
        if (info != null && (info.access & Opcodes.ACC_INTERFACE) != 0) return null;
        return v;
    }

    /** Light type tracking for reference values (ASM's BasicInterpreter forgets them). */
    private static final class TypedInterpreter extends org.objectweb.asm.tree.analysis.BasicInterpreter {
        TypedInterpreter() {
            super(Opcodes.ASM9);
        }

        @Override
        public org.objectweb.asm.tree.analysis.BasicValue newValue(Type type) {
            if (type != null && (type.getSort() == Type.OBJECT || type.getSort() == Type.ARRAY)) {
                return new org.objectweb.asm.tree.analysis.BasicValue(type);
            }
            return super.newValue(type);
        }

        @Override
        public org.objectweb.asm.tree.analysis.BasicValue binaryOperation(AbstractInsnNode insn,
                org.objectweb.asm.tree.analysis.BasicValue a, org.objectweb.asm.tree.analysis.BasicValue b)
                throws org.objectweb.asm.tree.analysis.AnalyzerException {
            if (insn.getOpcode() == Opcodes.AALOAD) {
                Type arr = a.getType();
                if (arr != null && arr.getSort() == Type.ARRAY) {
                    return newValue(arr.getDimensions() > 1 ? Type.getType(arr.getDescriptor().substring(1)) : arr.getElementType());
                }
                return newValue(Type.getObjectType("java/lang/Object"));
            }
            return super.binaryOperation(insn, a, b);
        }

        @Override
        public org.objectweb.asm.tree.analysis.BasicValue merge(org.objectweb.asm.tree.analysis.BasicValue a,
                org.objectweb.asm.tree.analysis.BasicValue b) {
            if (a.equals(b)) return a;
            if (a.isReference() && b.isReference()) return org.objectweb.asm.tree.analysis.BasicValue.REFERENCE_VALUE;
            return org.objectweb.asm.tree.analysis.BasicValue.UNINITIALIZED_VALUE;
        }
    }

    /** The method body becomes the throw of the class the verifier would not have been able to load. */
    private static void failWhole(MethodNode m, String missing) {
        InsnList body = new InsnList();
        body.add(new TypeInsnNode(Opcodes.NEW, "java/lang/NoClassDefFoundError"));
        body.add(new InsnNode(Opcodes.DUP));
        body.add(new LdcInsnNode(missing));
        body.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, "java/lang/NoClassDefFoundError", "<init>", "(Ljava/lang/String;)V", false));
        body.add(new InsnNode(Opcodes.ATHROW));
        m.instructions.clear();
        m.instructions.add(body);
        m.tryCatchBlocks.clear();
        m.localVariables = null;
        m.visibleLocalVariableAnnotations = null;
        m.invisibleLocalVariableAnnotations = null;
        m.maxStack = Math.max(m.maxStack, 3);
    }

    /**
     * Replaces each instruction that references an absent class by the throw, and drops the straight-line code that
     * followed it (up to the next stack map frame, i.e. the next jump target). The code before it stays, so the
     * mod's own "is the other mod loaded" guards (an early return) keep working.
     */
    private static boolean stubMethod(MethodNode m, Hierarchy hierarchy, LinkReport report, String owner) {
        boolean changed = false;
        java.util.Set<org.objectweb.asm.tree.LabelNode> targets = null;
        AbstractInsnNode insn = m.instructions.getFirst();
        while (insn != null) {
            if (insn.getOpcode() == Opcodes.INSTANCEOF && !((TypeInsnNode) insn).desc.startsWith("[") && absent(hierarchy, ((TypeInsnNode) insn).desc) != null
                    && hierarchy.requiredLibrary(((TypeInsnNode) insn).desc) == null) {
                // Nothing is an instance of a class that exists nowhere: an optional-integration test ("is this tile one of the other
                // mod's?") is false instead of throwing (RotaryCraft asked whether a tile was ChromatiCraft's NBTTile; BUGS.md #3272).
                AbstractInsnNode next = insn.getNext();
                m.instructions.insertBefore(insn, new InsnNode(Opcodes.POP));
                m.instructions.insertBefore(insn, new InsnNode(Opcodes.ICONST_0));
                m.instructions.remove(insn);
                insn = next;
                continue;
            }
            String missing = insn.getOpcode() >= 0 && !untypedFieldUse(m, insn, hierarchy) ? missingIn(insn, hierarchy) : null;
            if (missing == null) missing = unverifiableReturn(m, insn, hierarchy);
            if (missing == null) {
                insn = insn.getNext();
                continue;
            }
            changed = true;
            if (report != null) report.absentRequiredLibClass(hierarchy, missing.replace('.', '/'), owner);
            InsnList body = new InsnList();
            body.add(new TypeInsnNode(Opcodes.NEW, "java/lang/NoClassDefFoundError"));
            body.add(new InsnNode(Opcodes.DUP));
            body.add(new LdcInsnNode(missing));
            body.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, "java/lang/NoClassDefFoundError", "<init>", "(Ljava/lang/String;)V", false));
            body.add(new InsnNode(Opcodes.ATHROW));
            AbstractInsnNode next = insn.getNext();
            m.instructions.insert(insn, body);
            m.instructions.remove(insn);
            // Dead tail: real instructions until a branch target (labels and line numbers stay; try/catch ranges use them). Class files
            // older than Java 6 carry no stack-map frames, so a target is also a label that a jump, switch or handler names: stopping only
            // at frames cut the rest of such a method, and the branches into it then ran off the end of the code.
            if (targets == null) targets = branchTargets(m);
            while (next != null && !(next instanceof FrameNode) && !(next instanceof org.objectweb.asm.tree.LabelNode l && targets.contains(l))) {
                AbstractInsnNode after = next.getNext();
                if (next.getOpcode() >= 0) m.instructions.remove(next);
                next = after;
            }
            insn = next;
        }
        if (changed) {
            // The replacement throw can cut off entire control-flow regions, including loops with
            // frames that refer to allocations removed with the initial straight-line tail. Remove
            // those now-unreachable instructions and frames; changing an uninitialized value to null
            // is invalid if the unreachable tail still invokes its constructor.
            m.maxStack += 3;
            expandFrames(owner, m);
            pruneUnreachable(owner, m);
            for (AbstractInsnNode n : m.instructions) {
                if (n instanceof FrameNode frame) {
                    forgetRemovedAllocations(frame.local);
                    forgetRemovedAllocations(frame.stack);
                }
            }
            m.localVariables = null;
            m.visibleLocalVariableAnnotations = null;
            m.invisibleLocalVariableAnnotations = null;
            // A try range whose code was removed is empty, which the class file format rejects.
            m.tryCatchBlocks.removeIf(t -> {
                for (AbstractInsnNode n = t.start; n != null && n != t.end; n = n.getNext()) {
                    if (n.getOpcode() >= 0) return false;
                }
                return true;
            });
            // Remove line entries whose entire source span was deleted. Keeping the rest preserves
            // useful stack traces; a trailing line at code_length is invalid in a class file.
            for (AbstractInsnNode n = m.instructions.getFirst(); n != null; ) {
                AbstractInsnNode after = n.getNext();
                if (n instanceof org.objectweb.asm.tree.LineNumberNode) {
                    AbstractInsnNode code = after;
                    while (code != null && code.getOpcode() < 0
                            && !(code instanceof org.objectweb.asm.tree.LineNumberNode)) code = code.getNext();
                    if (code == null || code instanceof org.objectweb.asm.tree.LineNumberNode) m.instructions.remove(n);
                }
                n = after;
            }
        }
        return changed;
    }

    /** The labels control can reach other than by falling through: jump and switch targets, exception handlers. */
    private static java.util.Set<org.objectweb.asm.tree.LabelNode> branchTargets(MethodNode m) {
        java.util.Set<org.objectweb.asm.tree.LabelNode> out = new java.util.HashSet<>();
        for (AbstractInsnNode n : m.instructions) {
            if (n instanceof org.objectweb.asm.tree.JumpInsnNode j) out.add(j.label);
            else if (n instanceof org.objectweb.asm.tree.TableSwitchInsnNode t) {
                out.add(t.dflt);
                out.addAll(t.labels);
            } else if (n instanceof org.objectweb.asm.tree.LookupSwitchInsnNode t) {
                out.add(t.dflt);
                out.addAll(t.labels);
            }
        }
        for (TryCatchBlockNode t : m.tryCatchBlocks) out.add(t.handler);
        return out;
    }

    /** Compressed stack-map frames depend on all preceding frames, including ones pruned below. */
    private static void expandFrames(String owner, MethodNode method) {
        java.util.List<Object> locals = new java.util.ArrayList<>();
        if ((method.access & Opcodes.ACC_STATIC) == 0) {
            locals.add("<init>".equals(method.name) ? Opcodes.UNINITIALIZED_THIS : owner);
        }
        for (Type type : Type.getArgumentTypes(method.desc)) {
            locals.add(switch (type.getSort()) {
                case Type.BOOLEAN, Type.BYTE, Type.CHAR, Type.SHORT, Type.INT -> Opcodes.INTEGER;
                case Type.FLOAT -> Opcodes.FLOAT;
                case Type.LONG -> Opcodes.LONG;
                case Type.DOUBLE -> Opcodes.DOUBLE;
                case Type.ARRAY -> type.getDescriptor();
                default -> type.getInternalName();
            });
        }
        for (AbstractInsnNode n = method.instructions.getFirst(); n != null; n = n.getNext()) {
            if (!(n instanceof FrameNode frame)) continue;
            switch (frame.type) {
                case Opcodes.F_NEW, Opcodes.F_FULL -> locals = new java.util.ArrayList<>(frame.local == null ? java.util.List.of() : frame.local);
                case Opcodes.F_APPEND -> locals.addAll(frame.local);
                case Opcodes.F_CHOP -> {
                    int count = frame.local.size();
                    locals.subList(locals.size() - count, locals.size()).clear();
                }
                case Opcodes.F_SAME, Opcodes.F_SAME1 -> { }
                default -> throw new IllegalStateException("Unknown stack-map frame type " + frame.type);
            }
            frame.type = Opcodes.F_FULL;
            frame.local = new java.util.ArrayList<>(locals);
            frame.stack = frame.stack == null ? new java.util.ArrayList<>() : new java.util.ArrayList<>(frame.stack);
        }
    }

    private static void pruneUnreachable(String owner, MethodNode method) {
        org.objectweb.asm.tree.analysis.Frame<org.objectweb.asm.tree.analysis.BasicValue>[] frames;
        try {
            frames = new org.objectweb.asm.tree.analysis.Analyzer<>(
                    new org.objectweb.asm.tree.analysis.BasicInterpreter()).analyze(owner, method);
        } catch (org.objectweb.asm.tree.analysis.AnalyzerException e) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/OptionalStubs").warn(
                    "Cannot analyze unreachable code in {}.{}{}: {}", owner, method.name, method.desc, e.toString());
            return;
        }
        AbstractInsnNode[] instructions = method.instructions.toArray();
        for (int i = 0; i < instructions.length; i++) {
            AbstractInsnNode insn = instructions[i];
            if (frames[i] == null && (insn.getOpcode() >= 0 || insn instanceof FrameNode)) {
                method.instructions.remove(insn);
            }
        }
    }

    private static void forgetRemovedAllocations(java.util.List<Object> types) {
        if (types == null) return;
        types.replaceAll(type -> {
            if (!(type instanceof org.objectweb.asm.tree.LabelNode label)) return type;
            AbstractInsnNode allocation = realNeighbour(label, true);
            return allocation != null && allocation.getOpcode() == Opcodes.NEW ? type : Opcodes.NULL;
        });
    }

    /**
     * A field of a present class whose type is absent, used in ways the JVM never loads that type for: storing null or a
     * parameter of the same declared type, null-testing it, or returning it as the same type. ComputerCraft's widgets
     * keep a field typed with a class of the absent ComputerCraftEdu addon and only ever set it to null.
     */
    private static boolean untypedFieldUse(MethodNode m, AbstractInsnNode insn, Hierarchy h) {
        if (!(insn instanceof FieldInsnNode fi) || absent(h, fi.owner) != null) return false;
        switch (fi.getOpcode()) {
            case Opcodes.PUTFIELD, Opcodes.PUTSTATIC -> {
                AbstractInsnNode prev = realNeighbour(insn, false);
                if (prev == null) return false;
                if (prev.getOpcode() == Opcodes.ACONST_NULL) return true;
                return prev instanceof org.objectweb.asm.tree.VarInsnNode v && v.getOpcode() == Opcodes.ALOAD
                        && fi.desc.equals(parameterType(m, v.var));
            }
            case Opcodes.GETFIELD, Opcodes.GETSTATIC -> {
                AbstractInsnNode next = realNeighbour(insn, true);
                if (next == null) return false;
                int op = next.getOpcode();
                return op == Opcodes.IFNULL || op == Opcodes.IFNONNULL || op == Opcodes.POP
                        || op == Opcodes.ARETURN && Type.getReturnType(m.desc).getDescriptor().equals(fi.desc);
            }
            default -> {
                return false;
            }
        }
    }

    /**
     * {@code areturn} in a method whose return type is absent: the verifier must check that the returned value is assignable to the
     * absent type, which loads it (Applied Energistics' {@code ElectricTool.getManager} returns {@code this} as IC2's
     * {@code IElectricItemManager}). Returning null, or a parameter of that very type, needs no check.
     */
    private static String unverifiableReturn(MethodNode m, AbstractInsnNode insn, Hierarchy h) {
        if (insn.getOpcode() != Opcodes.ARETURN) return null;
        Type ret = Type.getReturnType(m.desc);
        String c = absent(h, ret);
        if (c == null || ret.getSort() == Type.ARRAY) return null;
        AbstractInsnNode prev = realNeighbour(insn, false);
        if (prev == null || prev.getOpcode() == Opcodes.ACONST_NULL) return null;
        if (prev instanceof org.objectweb.asm.tree.VarInsnNode v && v.getOpcode() == Opcodes.ALOAD && ret.getDescriptor().equals(parameterType(m, v.var))) return null;
        return c.replace('/', '.');
    }

    private static AbstractInsnNode realNeighbour(AbstractInsnNode insn, boolean forward) {
        AbstractInsnNode n = forward ? insn.getNext() : insn.getPrevious();
        while (n != null && n.getOpcode() < 0) n = forward ? n.getNext() : n.getPrevious();
        return n;
    }

    /** Descriptor of the parameter in local slot {@code slot}, or null if the slot is not a parameter. */
    private static String parameterType(MethodNode m, int slot) {
        int at = (m.access & Opcodes.ACC_STATIC) != 0 ? 0 : 1;
        for (Type t : Type.getArgumentTypes(m.desc)) {
            if (at == slot) return t.getDescriptor();
            at += t.getSize();
        }
        return null;
    }

    private static boolean guarded(MethodNode m) {
        for (TryCatchBlockNode t : m.tryCatchBlocks) {
            if (t.type == null || t.type.equals("java/lang/Throwable") || t.type.equals("java/lang/Error")
                    || t.type.equals("java/lang/LinkageError") || t.type.equals("java/lang/NoClassDefFoundError")) {
                return true;
            }
        }
        return false;
    }

    private static String missingIn(AbstractInsnNode insn, Hierarchy h) {
        String found;
        if (insn instanceof MethodInsnNode mi) found = missing(h, mi.owner, Type.getMethodType(mi.desc));
        else if (insn instanceof FieldInsnNode fi) found = missing(h, fi.owner, Type.getType(fi.desc));
        else if (insn instanceof TypeInsnNode ti) found = missing(h, ti.desc, null);
        else if (insn instanceof MultiANewArrayInsnNode ma) found = missing(h, ma.desc, null);
        else found = null;
        return found == null ? null : found.replace('/', '.');
    }

    private static String missing(Hierarchy h, String owner, Type desc) {
        String c = absent(h, owner);
        if (c != null || desc == null) return c;
        if (desc.getSort() == Type.METHOD) {
            for (Type t : desc.getArgumentTypes()) if ((c = absent(h, t)) != null) return c;
            return absent(h, desc.getReturnType());
        }
        return absent(h, desc);
    }

    private static String absent(Hierarchy h, Type t) {
        if (t.getSort() == Type.ARRAY) t = t.getElementType();
        return t.getSort() == Type.OBJECT ? absent(h, t.getInternalName()) : null;
    }

    private static String absent(Hierarchy h, String name) {
        if (name.startsWith("[")) return absent(h, Type.getType(name));
        return h.isAbsent(name) ? name : null;
    }
}
