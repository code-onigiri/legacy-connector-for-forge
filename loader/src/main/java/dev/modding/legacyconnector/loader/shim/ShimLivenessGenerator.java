package dev.modding.legacyconnector.loader.shim;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/**
 * Build-time analysis behind {@link ShimLiveness}: for every member of the shim, whether the layer ever uses it.
 *
 * <p>Input: every class file of the runtime (the shim under {@code legacyconnector/} and the layer around it: bridges,
 * adapters, core, mixins). Call graph facts, not behaviour: a method is <b>layer-live</b> when a call from layer code reaches it
 * (through a supertype's declaration, or into a live shim method's body, to a fixed point), so a legacy mod's override of it
 * can run; <b>shim-only</b> when only the body of a method nothing live calls refers to it (it runs only if a mod calls that
 * method); otherwise dead. Constructors and static initialisers of the shim are roots (every legacy subclass runs them), and so is
 * every method that overrides a JDK or modern (host) method, which the host calls by itself.</p>
 */
public final class ShimLivenessGenerator {
    private static final char V = 'v', S = 's', T = 't', GET = 'g', PUT = 'p', GETS = 'G', PUTS = 'P';

    private ShimLivenessGenerator() {}

    /** One method body of a shim class. */
    private static final class Body {
        final String key;
        final String name;
        final boolean ctor;
        int[] refs = new int[0];
        String stub; // "E", "C:..", "T", "G:field", "SS:field", or null
        boolean hasCode;

        Body(String key, String name) {
            this.key = key;
            this.name = name;
            this.ctor = name.equals("<init>") || name.equals("<clinit>");
        }
    }

    private static final class Collector {
        final Map<String, Integer> ids = new HashMap<>();
        final List<String> keys = new ArrayList<>();
        final Map<String, Body> bodies = new HashMap<>(); // shim method decl key -> body
        final Set<Integer> layerRefs = new HashSet<>();
        /** Shim classes some other class constructs (not just its own subclasses' super call): who posts a facade event. */
        final Set<String> built = new HashSet<>();

        int ref(char kind, String owner, String name, String desc) {
            String k = kind + owner + '\0' + name + '\0' + desc;
            Integer id = ids.get(k);
            if (id != null) return id;
            ids.put(k, keys.size());
            keys.add(k);
            return keys.size() - 1;
        }
    }

    /** {@code classFiles}: every class of the runtime. */
    public static ShimLiveness analyze(List<byte[]> classFiles) {
        Map<String, ClassInfo> shim = new HashMap<>();
        for (byte[] b : classFiles) {
            ClassReader r = new ClassReader(b);
            if (!r.getClassName().startsWith(ShimIndexGenerator.SHIM_ROOT)) continue;
            ClassInfo info = ShimIndexGenerator.read(r);
            shim.put(info.name, info);
        }
        Collector col = new Collector();
        for (byte[] b : classFiles) collect(new ClassReader(b), col);
        ShimLiveness out = new Solver(shim, col).solve();
        out.built.addAll(col.built);
        return out;
    }

    // ------------------------------------------------------------------ collecting

    private static void collect(ClassReader reader, Collector col) {
        String self = reader.getClassName();
        boolean inShim = self.startsWith(ShimIndexGenerator.SHIM_ROOT);
        reader.accept(new ClassVisitor(Opcodes.ASM9) {
            String superName;

            @Override
            public void visit(int v, int access, String name, String sig, String sup, String[] ifaces) {
                superName = sup;
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                final boolean ctorOfSelf = name.equals("<init>");
                Body body = inShim ? new Body(self + "." + name + desc, name) : null;
                if (body != null) col.bodies.put(body.key, body);
                boolean accessor = name.startsWith(ShimIndex.GETTER_PREFIX) || name.startsWith(ShimIndex.SETTER_PREFIX);
                return new MethodVisitor(Opcodes.ASM9) {
                    final List<Integer> refs = new ArrayList<>();
                    final List<Integer> ops = new ArrayList<>();
                    Object ldc;
                    String firstField;
                    boolean modernField;
                    int invokes;

                    private void op(int opcode) {
                        if (ops.size() < 16) ops.add(opcode);
                        else if (ops.size() == 16) ops.add(-1);
                    }

                    private void add(int ref) {
                        if (body != null) refs.add(ref);
                        else col.layerRefs.add(ref);
                    }

                    @Override
                    public void visitCode() {
                        if (body != null) body.hasCode = true;
                    }

                    @Override
                    public void visitInsn(int opcode) {
                        op(opcode);
                    }

                    @Override
                    public void visitIntInsn(int opcode, int operand) {
                        op(opcode);
                        ldc = operand;
                    }

                    @Override
                    public void visitLdcInsn(Object value) {
                        op(Opcodes.LDC);
                        ldc = value;
                    }

                    @Override
                    public void visitTypeInsn(int opcode, String type) {
                        op(opcode);
                    }

                    @Override
                    public void visitVarInsn(int opcode, int var) {
                        op(opcode);
                    }

                    @Override
                    public void visitJumpInsn(int opcode, org.objectweb.asm.Label label) {
                        op(opcode);
                    }

                    @Override
                    public void visitFieldInsn(int opcode, String owner, String fname, String fdesc) {
                        op(opcode);
                        if (firstField == null) firstField = fname;
                        if (!owner.startsWith(ShimIndexGenerator.SHIM_ROOT)) modernField = true;
                        char kind = switch (opcode) {
                            case Opcodes.GETFIELD -> GET;
                            case Opcodes.PUTFIELD -> PUT;
                            case Opcodes.GETSTATIC -> GETS;
                            default -> PUTS;
                        };
                        add(col.ref(kind, owner, fname, fdesc));
                    }

                    @Override
                    public void visitMethodInsn(int opcode, String owner, String mname, String mdesc, boolean itf) {
                        op(opcode);
                        invokes++;
                        if (opcode == Opcodes.INVOKESPECIAL && mname.equals("<init>") && !owner.equals(self)
                                && !(ctorOfSelf && owner.equals(superName)) && owner.startsWith(ShimIndexGenerator.SHIM_ROOT)) col.built.add(owner);
                        char kind = opcode == Opcodes.INVOKESTATIC ? T : opcode == Opcodes.INVOKESPECIAL ? S : V;
                        add(col.ref(kind, owner, mname, mdesc));
                    }

                    @Override
                    public void visitInvokeDynamicInsn(String n, String d, Handle bsm, Object... args) {
                        op(Opcodes.INVOKEDYNAMIC);
                        invokes++;
                        for (Object a : args) {
                            if (a instanceof Handle h) {
                                switch (h.getTag()) {
                                    case Opcodes.H_INVOKESTATIC -> add(col.ref(T, h.getOwner(), h.getName(), h.getDesc()));
                                    case Opcodes.H_INVOKESPECIAL, Opcodes.H_NEWINVOKESPECIAL -> add(col.ref(S, h.getOwner(), h.getName(), h.getDesc()));
                                    case Opcodes.H_INVOKEVIRTUAL, Opcodes.H_INVOKEINTERFACE -> add(col.ref(V, h.getOwner(), h.getName(), h.getDesc()));
                                    default -> {
                                    }
                                }
                            }
                        }
                    }

                    @Override
                    public void visitEnd() {
                        if (body == null) return;
                        body.refs = refs.stream().mapToInt(Integer::intValue).toArray();
                        if (!body.hasCode || body.ctor) return;
                        body.stub = stubKind(ops, ldc, accessor && !modernField, name, invokes, firstField);
                    }
                };
            }
        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    }

    private static boolean isConst(int op) {
        return op >= Opcodes.ACONST_NULL && op <= Opcodes.LDC;
    }

    private static boolean isReturn(int op) {
        return op >= Opcodes.IRETURN && op <= Opcodes.RETURN;
    }

    /** "E" empty, "C:value" constant, "T" throws, "G:field" / "SS:field" an accessor that only touches one field of its own, else null. */
    static String stubKind(List<Integer> ops, Object ldc, boolean accessor, String name, int invokes, String firstField) {
        if (ops.size() == 1 && ops.get(0) == Opcodes.RETURN) return "E";
        if (ops.size() == 2 && isConst(ops.get(0)) && isReturn(ops.get(1)) && ops.get(1) != Opcodes.RETURN) {
            int op = ops.get(0);
            String v = op == Opcodes.ACONST_NULL ? "null" : op == Opcodes.LDC || op == Opcodes.BIPUSH || op == Opcodes.SIPUSH ? String.valueOf(ldc)
                    : op <= Opcodes.ICONST_5 ? String.valueOf(op - Opcodes.ICONST_0) : op <= Opcodes.LCONST_1 ? String.valueOf(op - Opcodes.LCONST_0)
                    : op <= Opcodes.FCONST_2 ? String.valueOf(op - Opcodes.FCONST_0) : String.valueOf(op - Opcodes.DCONST_0);
            return "C:" + v.replace(' ', '_');
        }
        if (!ops.isEmpty() && ops.get(ops.size() - 1) == Opcodes.ATHROW && invokes == 1 && ops.size() <= 8) return "T";
        if (accessor && invokes == 0 && firstField != null) {
            if (name.startsWith(ShimIndex.GETTER_PREFIX) && ops.contains(Opcodes.GETFIELD)) return "G:" + firstField;
            if (name.startsWith(ShimIndex.SETTER_PREFIX) && ops.contains(Opcodes.PUTFIELD)) return "SS:" + firstField;
        }
        return null;
    }

    // ------------------------------------------------------------------ solving

    private static final class Solver {
        final Map<String, ClassInfo> shim;
        final Collector col;
        final Map<String, List<String>> subs = new HashMap<>();
        final Map<Integer, String> resolved = new HashMap<>(); // ref id -> decl key or "" (none)
        final Set<String> live = new HashSet<>();
        final Set<String> shimOnly = new HashSet<>();
        final Map<String, Character> fieldWrite = new HashMap<>(); // decl -> 'W' live, 'S' dead-body only, 'I' init only
        final Map<String, Character> fieldRead = new HashMap<>(); // decl -> 'R' live, 'S' dead-body only
        final ArrayDeque<String> work = new ArrayDeque<>();
        final Map<String, Set<String>> hostMethods = new HashMap<>(); // class -> signatures the host calls by itself ("*" = all)

        Solver(Map<String, ClassInfo> shim, Collector col) {
            this.shim = shim;
            this.col = col;
            for (ClassInfo c : shim.values()) {
                if (c.superName != null) subs.computeIfAbsent(c.superName, k -> new ArrayList<>()).add(c.name);
                for (String i : c.interfaces) subs.computeIfAbsent(i, k -> new ArrayList<>()).add(c.name);
            }
        }

        // ---- hierarchy

        /** The declaring class of a method seen through {@code owner} (superclasses first, then interfaces), or null. */
        String declaring(String owner, String sig) {
            for (ClassInfo c = shim.get(owner); c != null; c = c.superName == null ? null : shim.get(c.superName)) {
                if (c.methods.containsKey(sig)) return c.name;
            }
            ArrayDeque<String> q = new ArrayDeque<>();
            Set<String> seen = new HashSet<>();
            for (ClassInfo c = shim.get(owner); c != null; c = c.superName == null ? null : shim.get(c.superName)) q.addAll(c.interfaces);
            while (!q.isEmpty()) {
                String n = q.poll();
                if (!seen.add(n)) continue;
                ClassInfo c = shim.get(n);
                if (c == null) continue;
                if (c.methods.containsKey(sig)) return c.name;
                q.addAll(c.interfaces);
                if (c.superName != null) q.add(c.superName);
            }
            return null;
        }

        String declaringField(String owner, String fsig) {
            ArrayDeque<String> q = new ArrayDeque<>();
            Set<String> seen = new HashSet<>();
            q.add(owner);
            while (!q.isEmpty()) {
                String n = q.poll();
                if (!seen.add(n)) continue;
                ClassInfo c = shim.get(n);
                if (c == null) continue;
                if (c.fields.containsKey(fsig)) return c.name;
                if (c.superName != null) q.add(c.superName);
                q.addAll(c.interfaces);
            }
            return null;
        }

        String resolve(int ref) {
            return resolved.computeIfAbsent(ref, r -> {
                String k = col.keys.get(r);
                char kind = k.charAt(0);
                String[] p = k.substring(1).split("\0");
                if (!p[0].startsWith(ShimIndexGenerator.SHIM_ROOT) && !shim.containsKey(p[0])) return "";
                if (kind == GET || kind == PUT || kind == GETS || kind == PUTS) {
                    String d = declaringField(p[0], p[1] + ":" + p[2]);
                    return d == null ? "" : d + "." + p[1] + ":" + p[2];
                }
                String d = declaring(p[0], p[1] + p[2]);
                return d == null ? "" : d + "." + p[1] + p[2];
            });
        }

        static String sigOf(String declKey) {
            return declKey.substring(declKey.indexOf('.') + 1);
        }

        static String ownerOf(String declKey) {
            return declKey.substring(0, declKey.indexOf('.'));
        }

        // ---- host methods

        void markHost() {
            for (ClassInfo c : shim.values()) {
                Set<String> sigs = new HashSet<>();
                hostSigs(c.name, sigs, new HashSet<>());
                if (!sigs.isEmpty()) hostMethods.put(c.name, sigs);
            }
            for (ClassInfo c : shim.values()) {
                Set<String> sigs = hostMethods.get(c.name);
                if (sigs == null) continue;
                for (String sig : c.methods.keySet()) {
                    if ((c.methods.get(sig) & Opcodes.ACC_STATIC) != 0) continue;
                    if (sigs.contains("*") || sigs.contains(sig)) markLive(c.name + "." + sig, false);
                }
            }
        }

        /** Signatures of JDK supertypes' methods (reflection) and "*" when a supertype is neither shim nor JDK (a modern class: the host's own dispatch). */
        void hostSigs(String name, Set<String> sigs, Set<String> seen) {
            if (!seen.add(name)) return;
            ClassInfo c = shim.get(name);
            if (c == null) {
                if (name.startsWith("java/")) {
                    try {
                        Class<?> k = Class.forName(name.replace('/', '.'), false, null);
                        for (var m : k.getMethods()) sigs.add(m.getName() + Type.getMethodDescriptor(m));
                        for (var m : k.getDeclaredMethods()) sigs.add(m.getName() + Type.getMethodDescriptor(m));
                        if (k == Object.class || !k.isInterface()) for (var m : Object.class.getMethods()) sigs.add(m.getName() + Type.getMethodDescriptor(m));
                    } catch (ClassNotFoundException | LinkageError e) {
                        // unknown JDK class: nothing to add
                    }
                } else if (!name.equals("java/lang/Object")) {
                    sigs.add("*");
                }
                return;
            }
            if (c.superName != null) hostSigs(c.superName, sigs, seen);
            for (String i : c.interfaces) hostSigs(i, sigs, seen);
        }

        // ---- fixed point

        List<String> overriders(String declKey) {
            String sig = sigOf(declKey);
            List<String> out = new ArrayList<>();
            ArrayDeque<String> q = new ArrayDeque<>(subs.getOrDefault(ownerOf(declKey), List.of()));
            Set<String> seen = new HashSet<>();
            while (!q.isEmpty()) {
                String n = q.poll();
                if (!seen.add(n)) continue;
                ClassInfo c = shim.get(n);
                if (c != null && c.methods.containsKey(sig)) out.add(n + "." + sig);
                q.addAll(subs.getOrDefault(n, List.of()));
            }
            return out;
        }

        void markLive(String decl, boolean virtual) {
            if (live.add(decl)) work.add(decl);
            if (!virtual) return;
            int acc = shim.get(ownerOf(decl)).methods.get(sigOf(decl));
            if ((acc & (Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC)) != 0 || sigOf(decl).startsWith("<")) return;
            for (String o : overriders(decl)) if (live.add(o)) work.add(o);
        }

        void useRef(int ref, boolean ctor) {
            String decl = resolve(ref);
            if (decl.isEmpty()) return;
            char kind = col.keys.get(ref).charAt(0);
            switch (kind) {
                case V -> markLive(decl, true);
                case S, T -> markLive(decl, false);
                case GET, GETS -> fieldRead.merge(decl, 'R', (a, b) -> a);
                default -> fieldWrite.merge(decl, ctor ? 'I' : 'W', (a, b) -> a == 'W' || b == 'W' ? 'W' : a);
            }
        }

        ShimLiveness solve() {
            markHost();
            for (int ref : col.layerRefs) useRef(ref, false);
            for (Body b : col.bodies.values()) if (b.ctor) markLive(b.key, false);
            while (!work.isEmpty()) {
                String decl = work.poll();
                Body b = col.bodies.get(decl);
                if (b == null) continue;
                for (int ref : b.refs) useRef(ref, b.ctor);
            }
            // the bodies nothing live runs: what they use is reachable only if a mod calls them
            Map<String, Character> deadWrite = new HashMap<>(), deadRead = new HashMap<>();
            for (Body b : col.bodies.values()) {
                if (live.contains(b.key)) continue;
                for (int ref : b.refs) {
                    String decl = resolve(ref);
                    if (decl.isEmpty()) continue;
                    char kind = col.keys.get(ref).charAt(0);
                    switch (kind) {
                        case V, S, T -> {
                            if (!live.contains(decl)) {
                                shimOnly.add(decl);
                                if (kind == V) for (String o : overriders(decl)) if (!live.contains(o)) shimOnly.add(o);
                            }
                        }
                        case GET, GETS -> deadRead.put(decl, 'S');
                        default -> deadWrite.put(decl, 'S');
                    }
                }
            }
            deadWrite.forEach(fieldWrite::putIfAbsent);
            deadRead.forEach(fieldRead::putIfAbsent);

            ShimLiveness out = new ShimLiveness();
            for (String d : live) out.methodTier.put(d, 'L');
            for (String d : shimOnly) out.methodTier.putIfAbsent(d, 'S');
            for (Body b : col.bodies.values()) {
                if (b.stub == null) continue;
                // a "stub" that a shim subclass implements for real is the default of a hook, not a gap
                boolean overridden = false;
                for (String o : overriders(b.key)) {
                    Body ob = col.bodies.get(o);
                    if (ob == null || ob.stub == null) overridden = true;
                }
                if (!overridden) out.stubs.put(b.key, b.stub);
            }
            fieldWrite.forEach((k, v) -> out.fieldWrite.put(k, v));
            fieldRead.forEach((k, v) -> out.fieldRead.put(k, v));
            out.classes = shim.size();
            out.methods = col.bodies.size();
            return out;
        }
    }
}
