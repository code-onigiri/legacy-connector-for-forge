package dev.modding.legacyconnector.loader.transform;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.MultiANewArrayInsnNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Finds the hooks a legacy coremod put into one of Minecraft's classes: the class before and after its transformer are compared method by method, and every
 * static call to a class outside Minecraft that the transformer added is a hook, described by where it sits (its {@link Hook#site site}). The site names the
 * place in 1.7.10's code in SRG names and nothing of the mod, so the run time can offer the same place on the modern game to any mod that hooked it
 * ({@code CoremodHooks}); a site the run time does not offer is reported instead of silently lost.
 *
 * <p>Site forms, after {@code <class>.<method><desc>#}:
 * <ul>
 * <li>{@code head-cancel}: called first; the method returns on the hook's answer (true, or false where the list's op column says {@code ifne_return});</li>
 * <li>{@code replace:<name><desc>}: stands in for that call (the hook takes the receiver first);</li>
 * <li>{@code const:<value>}: receives or replaces that constant;</li>
 * <li>{@code tail}: called before the method's last return;</li>
 * <li>{@code before:<instruction>} / {@code after:<instruction>}: anything else, by its neighbour.</li>
 * </ul>
 * The same site repeated in a method gets {@code @2}, {@code @3}...
 */
public final class CoremodHookDiscovery {
    private CoremodHookDiscovery() {}

    /** One hook call: where it is, what is called, and the other instructions of the same edit. */
    /** {@link Hook#combineOp()} of a hook after which the method returns when the hook answers false. */
    public static final String RETURNS_ON_FALSE = "ifne_return";

    /**
     * {@code raw}: the key the instruction diff gave before {@link #canonical} moved the insertion to its real place, or "" when it is the same as
     * {@code site}. Places written against such a key before the move keep their hook through it (the run time's fallback).
     */
    public record Hook(String site, String owner, String name, String desc, List<String> added, List<String> removed, String raw) {
        public Hook(String site, String owner, String name, String desc, List<String> added, List<String> removed) {
            this(site, owner, name, desc, added, removed, "");
        }

        /**
         * The arithmetic instruction the transformer put right after the call ({@code fmul}: the value on the stack is combined with the hook's result
         * without a helper method), or "" when there is none.
         */
        public String combineOp() {
            int at = added.indexOf("invokestatic " + owner + "." + name + desc);
            if (at < 0 || at + 1 >= added.size()) return "";
            String next = added.get(at + 1);
            // a head hook that jumps over the return when it answers true: the method returns when it answers false
            if (next.equals("ifne") && at + 2 < added.size() && added.get(at + 2).endsWith("return") && desc.endsWith(")Z")) return RETURNS_ON_FALSE;
            if (!removed.isEmpty()) return "";
            if (!next.matches("[ifd](mul|div|add|sub)|iand|ior|ixor")) return "";
            // Only record the simple proven shape: DUP, reference-argument loads, hook, operation. Other stack edits are not inferred.
            boolean duplicate = !added.isEmpty() && added.get(0).equals("dup")
                    && added.subList(1, at).stream().allMatch(s -> s.matches("aload \\d+"));
            return duplicate ? next + "_dup" : next;
        }

        /**
         * The field of the patched class the transformer stores the hook's result into ({@code putfield} right after the call, e.g. a field the same
         * transformer added), as {@code <simple class name>.<field>} (the run time's state key of an added field), or "" when the result goes elsewhere.
         */
        public String store() {
            int at = added.indexOf("invokestatic " + owner + "." + name + desc);
            if (at < 0 || at + 1 >= added.size() || desc.endsWith(")V")) return "";
            int dot = site.indexOf('.');
            if (dot <= 0) return "";
            String cls = site.substring(0, dot);
            String prefix = "putfield " + cls + ".";
            String next = added.get(at + 1);
            if (!next.startsWith(prefix)) return "";
            String rest = next.substring(prefix.length());
            int space = rest.indexOf(' ');
            return space <= 0 ? "" : cls.substring(cls.lastIndexOf('/') + 1) + "." + rest.substring(0, space);
        }

        @Override
        public String toString() {
            return site + " -> " + owner + "." + name + desc;
        }
    }

    /** One edit of a method: the instructions removed and added between two instructions the transformer kept. */
    public record Run(int index, String previous, String next, List<String> removed, List<String> added) {}

    /**
     * One structural addition a transformer made to a Minecraft class: {@code kind} is {@code interface}, {@code field} or {@code method}; {@code desc}
     * is empty for an interface; {@code access} is the member's access flags.
     */
    public record Addition(String className, String kind, String name, String desc, int access) {
        @Override
        public String toString() {
            return kind + "\t" + className + "\t" + name + "\t" + desc + "\t" + access;
        }
    }

    /** The interfaces, fields and methods {@code after} has and {@code before} lacks (a coremod that extends a game class, e.g. adds state to {@code Chunk}); SRG names. */
    public static List<Addition> additions(ClassNode before, ClassNode after) {
        List<Addition> out = new ArrayList<>();
        for (String i : after.interfaces) if (!before.interfaces.contains(i)) out.add(new Addition(before.name, "interface", i, "", 0));
        java.util.Set<String> fields = new java.util.HashSet<>();
        for (var f : before.fields) fields.add(f.name + ":" + f.desc);
        for (var f : after.fields) if (!fields.contains(f.name + ":" + f.desc)) out.add(new Addition(before.name, "field", f.name, f.desc, f.access));
        java.util.Set<String> methods = new java.util.HashSet<>();
        for (MethodNode m : before.methods) methods.add(m.name + m.desc);
        for (MethodNode m : after.methods) if (!methods.contains(m.name + m.desc)) out.add(new Addition(before.name, "method", m.name, m.desc, m.access));
        return out;
    }

    /** The hooks {@code after} has and {@code before} lacks; both in SRG names. */
    public static List<Hook> hooks(ClassNode before, ClassNode after) {
        List<Hook> out = new ArrayList<>();
        Map<String, MethodNode> methods = new HashMap<>();
        for (MethodNode m : before.methods) methods.put(m.name + m.desc, m);
        for (MethodNode m : after.methods) {
            MethodNode old = methods.get(m.name + m.desc);
            if (old == null) continue;
            Map<String, Integer> seen = new HashMap<>();
            Map<String, Integer> seenRaw = new HashMap<>();
            List<String> was = text(old);
            String method = before.name + "." + m.name + m.desc + "#";
            for (Run found : runs(was, text(m))) {
                Run run = canonical(found, was);
                Map<String, Integer> occurrence = new HashMap<>();
                for (int i = 0; i < run.added.size(); i++) {
                    String insn = run.added.get(i);
                    if (!insn.startsWith("invokestatic ")) continue;
                    String target = insn.substring("invokestatic ".length());
                    int dot = target.indexOf('.');
                    int paren = target.indexOf('(');
                    String owner = target.substring(0, dot);
                    if (isPlatform(owner)) continue;
                    String site = method + anchor(run, i);
                    int n = seen.merge(site, 1, Integer::sum);
                    if (n > 1) site += "@" + n;
                    // the same call in the run as the diff found it: its key there, counted as the diff's keys were
                    int nth = occurrence.merge(insn, 1, Integer::sum);
                    int j = nthIndex(found.added, insn, nth);
                    String raw = "";
                    if (j >= 0) {
                        raw = method + anchor(found, j);
                        int r = seenRaw.merge(raw, 1, Integer::sum);
                        if (r > 1) raw += "@" + r;
                        if (raw.equals(site)) raw = "";
                    }
                    out.add(new Hook(site, owner, target.substring(dot + 1, paren), target.substring(paren), List.copyOf(run.added), List.copyOf(run.removed), raw));
                }
            }
        }
        return out;
    }

    /**
     * The same insertion, moved to the place its {@code after:} key names. The diff matches the first instruction a transformer inserted (often
     * {@code aload 0}, the hook's first argument) with an equal instruction the method has right after the insertion, so the run starts one later and
     * its key says {@code after:aload 0}; such a key without {@code @n} names the first {@code aload 0} of the method, the head, while the call runs
     * further down (a hook put right after a call in the method's body was replayed before it). Only then is the insertion moved back over the
     * instructions it repeats, to the instruction the transformer put it after; a key that already names the right place stays as it is.
     */
    /** The index of the {@code nth} (from 1) occurrence of {@code insn} in {@code list}, or -1. */
    private static int nthIndex(List<String> list, String insn, int nth) {
        int k = 0;
        for (int i = 0; i < list.size(); i++) if (list.get(i).equals(insn) && ++k == nth) return i;
        return -1;
    }

    static Run canonical(Run run, List<String> was) {
        Run r = run;
        while (r.removed().isEmpty() && r.previous() != null && !r.added().isEmpty() && r.added().get(r.added().size() - 1).equals(r.previous())
                && was.indexOf(r.previous()) < r.index() - 1) {
            List<String> added = new ArrayList<>(r.added().size());
            added.add(r.previous());
            added.addAll(r.added().subList(0, r.added().size() - 1));
            int at = r.index() - 1;
            r = new Run(at, at == 0 ? null : was.get(at - 1), was.get(at), List.of(), List.copyOf(added));
        }
        return r;
    }

    private static boolean isPlatform(String owner) {
        return owner.startsWith("net/minecraft/") || owner.startsWith("java/") || owner.startsWith("javax/") || owner.startsWith("org/lwjgl/")
                || owner.startsWith("cpw/mods/fml/") || owner.startsWith("net/minecraftforge/") || owner.startsWith("com/google/") || owner.startsWith("org/apache/");
    }

    private static String anchor(Run run, int at) {
        List<String> added = run.added;
        boolean cancels = at + 2 < added.size() && (added.get(at + 1).equals("ifeq") || added.get(at + 1).equals("ifne")) && added.get(at + 2).endsWith("return");
        if (cancels && run.index <= 1) return "head-cancel";
        for (String gone : run.removed) {
            if (gone.startsWith("invoke")) {
                String target = gone.substring(gone.indexOf(' ') + 1);
                return "replace:" + target.substring(target.indexOf('.') + 1);
            }
        }
        for (String gone : run.removed) if (isConstant(gone)) return "const:" + constant(gone);
        // A constant pushed just before the call is the value the hook adjusts.
        String before = at > 0 ? added.get(at - 1) : run.previous;
        if (before != null && isConstant(before)) return "const:" + constant(before);
        if (cancels) return "cancel-after:" + run.previous;
        if (run.next != null && run.next.endsWith("return") && at == added.size() - 1) return "tail";
        if (run.previous == null) return "head";
        return at == added.size() - 1 && run.next != null && !run.removed.isEmpty() ? "before:" + run.next : "after:" + run.previous;
    }

    private static boolean isConstant(String insn) {
        return insn.startsWith("ldc ") || insn.startsWith("bipush ") || insn.startsWith("sipush ") || insn.matches("[ilfd]const_(m1|\\d)");
    }

    private static String constant(String insn) {
        int space = insn.indexOf(' ');
        if (space > 0) return insn.substring(space + 1);
        String v = insn.substring(insn.indexOf('_') + 1);
        return v.equals("m1") ? "-1" : v;
    }

    /**
     * Whether two versions of a class are the same for everything the scan reads: super class, interfaces, fields (name, descriptor, access) and methods
     * (name, descriptor, access, instruction text). Constant pool order, debug info and frames do not count.
     */
    public static boolean sameStructure(ClassNode a, ClassNode b) {
        if (!java.util.Objects.equals(a.superName, b.superName) || a.access != b.access || !new java.util.HashSet<>(a.interfaces).equals(new java.util.HashSet<>(b.interfaces))) return false;
        if (a.fields.size() != b.fields.size() || a.methods.size() != b.methods.size()) return false;
        Map<String, Integer> fields = new HashMap<>();
        a.fields.forEach(f -> fields.put(f.name + ":" + f.desc, f.access));
        for (var f : b.fields) if (!java.util.Objects.equals(fields.get(f.name + ":" + f.desc), f.access)) return false;
        Map<String, org.objectweb.asm.tree.MethodNode> methods = new HashMap<>();
        a.methods.forEach(m -> methods.put(m.name + m.desc, m));
        for (var m : b.methods) {
            var old = methods.get(m.name + m.desc);
            if (old == null || old.access != m.access || !text(old).equals(text(m))) return false;
        }
        return true;
    }

    /** The edits that turn instruction list {@code a} into {@code b} (longest common subsequence). */
    public static List<Run> runs(List<String> a, List<String> b) {
        int n = a.size();
        int m = b.size();
        int[][] lcs = new int[n + 1][m + 1];
        for (int i = n - 1; i >= 0; i--) {
            for (int j = m - 1; j >= 0; j--) {
                lcs[i][j] = a.get(i).equals(b.get(j)) ? lcs[i + 1][j + 1] + 1 : Math.max(lcs[i + 1][j], lcs[i][j + 1]);
            }
        }
        List<Run> out = new ArrayList<>();
        int i = 0;
        int j = 0;
        while (i < n || j < m) {
            if (i < n && j < m && a.get(i).equals(b.get(j))) {
                i++;
                j++;
                continue;
            }
            int start = i;
            List<String> removed = new ArrayList<>();
            List<String> added = new ArrayList<>();
            while ((i < n || j < m) && !(i < n && j < m && a.get(i).equals(b.get(j)))) {
                if (j < m && (i == n || lcs[i][j + 1] >= lcs[i + 1][j])) added.add(b.get(j++));
                else removed.add(a.get(i++));
            }
            out.add(new Run(start, start == 0 ? null : a.get(start - 1), i < n ? a.get(i) : null, removed, added));
        }
        return out;
    }

    /** A method's instructions as text, one per instruction; labels, line numbers and jump targets are left out (they move with every insertion). */
    public static List<String> text(MethodNode m) {
        List<String> out = new ArrayList<>();
        for (AbstractInsnNode insn : m.instructions) {
            int op = insn.getOpcode();
            if (op < 0) continue;
            String name = OPCODES[op];
            String line;
            if (insn instanceof VarInsnNode v) line = name + " " + v.var;
            else if (insn instanceof FieldInsnNode f) line = name + " " + f.owner + "." + f.name + " " + f.desc;
            else if (insn instanceof MethodInsnNode mi) line = name + " " + mi.owner + "." + mi.name + mi.desc;
            else if (insn instanceof TypeInsnNode t) line = name + " " + t.desc;
            else if (insn instanceof LdcInsnNode l) line = name + " " + (l.cst instanceof String s ? "\"" + s + "\"" : String.valueOf(l.cst));
            else if (insn instanceof IntInsnNode in) line = name + " " + in.operand;
            else if (insn instanceof IincInsnNode ii) line = name + " " + ii.var + " " + ii.incr;
            else if (insn instanceof JumpInsnNode) line = name;
            else if (insn instanceof InvokeDynamicInsnNode d) line = name + " " + d.name + d.desc;
            else if (insn instanceof MultiANewArrayInsnNode ma) line = name + " " + ma.desc + " " + ma.dims;
            else line = name;
            out.add(line);
        }
        return out;
    }

    private static final String[] OPCODES = new String[256];

    static {
        // Opcodes declares the instruction constants last, after the access flags, frame types and handle kinds that share small values.
        try {
            boolean instructions = false;
            for (var f : Opcodes.class.getFields()) {
                if (f.getName().equals("NOP")) instructions = true;
                if (!instructions || f.getType() != int.class) continue;
                int v = f.getInt(null);
                if (v >= 0 && v < 256 && OPCODES[v] == null) OPCODES[v] = f.getName().toLowerCase(Locale.ROOT);
            }
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }
}
