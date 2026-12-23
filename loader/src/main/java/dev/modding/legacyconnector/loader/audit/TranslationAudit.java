package dev.modding.legacyconnector.loader.audit;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import dev.modding.legacyconnector.loader.LegacyVersion;
import dev.modding.legacyconnector.loader.mapping.McpMappings;
import dev.modding.legacyconnector.loader.shim.ClassInfo;
import dev.modding.legacyconnector.loader.shim.ShimIndex;
import dev.modding.legacyconnector.loader.shim.ShimLiveness;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/**
 * Translation-time audit of one translated mod jar against the shim's {@link ShimLiveness liveness index}. It reads bytecode only; it
 * says where a mod and the layer do not meet, never that the mod misbehaves. Findings, by kind:
 *
 * <ul>
 * <li>{@link #OVERRIDE_DEAD}: the mod overrides a shim method nothing in the layer ever calls (a hook the layer never fires);
 * {@link #OVERRIDE_SHIM_ONLY}: only code that is itself never run by the layer calls it.</li>
 * <li>{@link #OVERRIDE_ERA}: the mod overrides a method the layer calls but its own version's game never did (see {@link AuditEras}).</li>
 * <li>{@link #FIELD_READ_NEVER_WRITTEN}: the mod reads a legacy field nothing ever writes (not the layer, not the mod itself).
 * Fields only a constructor sets are not reported: that is how value classes (Vec3d, AxisAlignedBB, Slot) work.</li>
 * <li>{@link #FIELD_WRITE_NEVER_READ}: the mod writes a legacy field no layer code ever reads back.</li>
 * <li>{@link #CALL_STUB}: the mod calls a shim method whose body is empty or a throw ({@link #CALL_CONST}: returns a constant, often the right default), that the layer itself never calls
 * (the default of a hook the layer calls is not a stub).</li>
 * <li>{@link #VFIELD_READ_LOCAL}, {@link #VFIELD_READ_CONST}, {@link #VFIELD_WRITE_DROPPED}: the same checks for fields the shim shows through
 * {@code mcc$get$} / {@code mcc$set$} accessors.</li>
 * <li>{@link #REFLECT_UNRESOLVED}: a constant name given to a reflection helper does not exist in the shim class (the hierarchy included);
 * {@link #REFLECT_PHANTOM}: it names a field the shim only declares for reflection and updates through accessors.</li>
 * </ul>
 */
public final class TranslationAudit {
    public static final String OVERRIDE_DEAD = "override-never-called";
    public static final String OVERRIDE_SHIM_ONLY = "override-shim-only";
    public static final String FIELD_READ_NEVER_WRITTEN = "field-read-never-updated";
    public static final String FIELD_WRITE_NEVER_READ = "field-write-never-read";
    /** The mod writes a field the layer never reads, but the mod reads it itself: usually a scratch field of the mod's own code, low value. */
    public static final String FIELD_WRITE_SELF_READ = "field-write-self-read";
    public static final String CALL_STUB = "call-to-stub";
    public static final String VFIELD_READ_LOCAL = "vfield-read-never-updated";
    public static final String VFIELD_READ_CONST = "vfield-read-constant";
    public static final String VFIELD_WRITE_DROPPED = "vfield-write-dropped";
    public static final String CALL_CONST = "call-to-constant-stub";
    public static final String OVERRIDE_ERA = "override-era-uncalled";
    public static final String REFLECT_UNRESOLVED = "reflection-unresolved";
    public static final String REFLECT_PHANTOM = "reflection-phantom-field";
    // kinds of the 1.20.1 lane (transform/Audit1201)
    public static final String OVERRIDE_REMOVED = "override-removed-method";
    public static final String SOFT_HOT = "soft-link-hot";
    public static final String SOFT_LINK = "soft-link";
    public static final String MIXIN_DROPPED = "mixin-dropped";
    public static final String MIXIN_NEUTRALISED = "mixin-neutralised";
    public static final String EVENT_NEVER = "event-never-posted";
    public static final String FACADE_STUB = "facade-stub";
    public static final String DATA_NOT_CONVERTED = "data-not-converted";
    /** In report order; the first kinds are the clearest defects. */
    public static final List<String> KINDS = List.of(OVERRIDE_REMOVED, SOFT_HOT, MIXIN_DROPPED, EVENT_NEVER, FACADE_STUB, SOFT_LINK, MIXIN_NEUTRALISED, DATA_NOT_CONVERTED,
            OVERRIDE_DEAD, FIELD_READ_NEVER_WRITTEN, VFIELD_READ_LOCAL, VFIELD_READ_CONST, VFIELD_WRITE_DROPPED,
            FIELD_WRITE_NEVER_READ, FIELD_WRITE_SELF_READ, CALL_STUB, REFLECT_UNRESOLVED, REFLECT_PHANTOM, OVERRIDE_ERA, CALL_CONST, OVERRIDE_SHIM_ONLY);

    private static final int EXAMPLES = 3;
    private static final AuditEras ERAS = AuditEras.load();

    private TranslationAudit() {}

    /** All findings of one jar. */
    public static final class Result {
        public int classes;
        public int methods;
        /** kind -> member -> aggregate. */
        public final Map<String, Map<String, Agg>> findings = new LinkedHashMap<>();
        /** Findings dropped by the allowlist. */
        public int allowed;

        public void add(String kind, String member, String site) {
            Agg a = findings.computeIfAbsent(kind, k -> new TreeMap<>()).computeIfAbsent(member, m -> new Agg());
            a.sites++;
            if (a.examples.size() < EXAMPLES && !a.examples.contains(site)) a.examples.add(site);
        }

        public int total() {
            return findings.values().stream().mapToInt(m -> m.values().stream().mapToInt(a -> a.sites).sum()).sum();
        }

        public int distinct(String kind) {
            Map<String, Agg> m = findings.get(kind);
            return m == null ? 0 : m.size();
        }

        /** Short text for the report: one line of counts and the {@code top} biggest entries of each kind. */
        public String text(int top, String indent) {
            StringBuilder b = new StringBuilder();
            if (findings.isEmpty()) return indent + "audit: nothing found (" + classes + " classes against the shim's liveness index)\n";
            StringBuilder counts = new StringBuilder();
            for (String k : KINDS) if (findings.containsKey(k)) counts.append(counts.length() == 0 ? "" : ", ").append(distinct(k)).append(' ').append(k);
            b.append(indent).append("audit (translation-time, bytecode only; full list in logs/legacyconnector-audit.json): ").append(counts).append('\n');
            for (String k : KINDS) {
                Map<String, Agg> m = findings.get(k);
                if (m == null) continue;
                List<Map.Entry<String, Agg>> sorted = new ArrayList<>(m.entrySet());
                sorted.sort((x, y) -> y.getValue().sites != x.getValue().sites ? y.getValue().sites - x.getValue().sites : x.getKey().compareTo(y.getKey()));
                b.append(indent).append("  ").append(k).append(" (").append(m.size()).append("):\n");
                for (int i = 0; i < Math.min(top, sorted.size()); i++) {
                    var e = sorted.get(i);
                    b.append(indent).append("    ").append(e.getKey()).append("  x").append(e.getValue().sites).append("  e.g. ").append(String.join(", ", e.getValue().examples)).append('\n');
                }
                if (sorted.size() > top) b.append(indent).append("    ... ").append(sorted.size() - top).append(" more\n");
            }
            return b.toString();
        }

        /** Every finding (the report text is the top of it). */
        public JsonObject json() {
            JsonObject o = new JsonObject();
            o.addProperty("classes", classes);
            o.addProperty("allowlisted", allowed);
            JsonObject kinds = new JsonObject();
            for (String k : KINDS) {
                Map<String, Agg> m = findings.get(k);
                if (m == null) continue;
                JsonArray arr = new JsonArray();
                for (var e : m.entrySet()) {
                    JsonObject f = new JsonObject();
                    f.addProperty("member", e.getKey());
                    f.addProperty("sites", e.getValue().sites);
                    JsonArray ex = new JsonArray();
                    e.getValue().examples.forEach(ex::add);
                    f.add("examples", ex);
                    arr.add(f);
                }
                kinds.add(k, arr);
            }
            o.add("kinds", kinds);
            return o;
        }
    }

    public static final class Agg {
        public int sites;
        public final List<String> examples = new ArrayList<>();
    }

    /** A class of the audited jar. */
    private static final class Own {
        String name, superName;
        String[] interfaces = new String[0];
        final Map<String, Integer> methods = new HashMap<>();
        final Set<String> fields = new HashSet<>();
        boolean isInterface;
    }

    /** Runs the audit over a translated jar. {@code allow} may be null. */
    public static Result run(Path jar, LegacyVersion version, ShimIndex shim, ShimLiveness live, AuditAllowlist allow) throws IOException {
        Result result = new Result();
        Map<String, Own> own = new HashMap<>();
        List<byte[]> classes = new ArrayList<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (var en = zip.entries(); en.hasMoreElements(); ) {
                ZipEntry e = en.nextElement();
                String n = e.getName();
                if (!n.endsWith(".class") || n.startsWith("META-INF/") || n.startsWith("legacyconnector/")) continue;
                try (InputStream in = zip.getInputStream(e)) {
                    classes.add(in.readAllBytes());
                }
            }
        }
        for (byte[] b : classes) {
            Own o = new Own();
            new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public void visit(int v, int access, String name, String sig, String sup, String[] ifaces) {
                    o.name = name;
                    o.superName = sup;
                    if (ifaces != null) o.interfaces = ifaces;
                    o.isInterface = (access & Opcodes.ACC_INTERFACE) != 0;
                }

                @Override
                public org.objectweb.asm.FieldVisitor visitField(int access, String name, String desc, String sig, Object value) {
                    o.fields.add(name + ":" + desc);
                    return null;
                }

                @Override
                public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                    o.methods.put(name + desc, access);
                    return null;
                }
            }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            own.put(o.name, o);
        }
        result.classes = own.size();
        Auditor a = new Auditor(own, shim, live, version, result);
        for (byte[] b : classes) a.scan(new ClassReader(b));
        a.evaluate();
        if (allow != null) allow.apply(result);
        return result;
    }

    private static final class Pending {
        final String decl, site;

        Pending(String decl, String site) {
            this.decl = decl;
            this.site = site;
        }
    }

    private static final class Auditor {
        final Map<String, Own> own;
        final ShimIndex shim;
        final ShimLiveness live;
        final LegacyVersion version;
        final Result result;
        final Map<String, String> methodMemo = new HashMap<>();
        final Map<String, String> fieldMemo = new HashMap<>();
        final List<Pending> fieldReads = new ArrayList<>(), fieldWrites = new ArrayList<>();
        final List<Pending> vGet = new ArrayList<>(), vSet = new ArrayList<>();
        final Set<String> modReadFields = new HashSet<>(), modWrittenFields = new HashSet<>(), modSetVirtual = new HashSet<>();
        McpMappings mappings;
        boolean mappingsTried;

        Auditor(Map<String, Own> own, ShimIndex shim, ShimLiveness live, LegacyVersion version, Result result) {
            this.own = own;
            this.shim = shim;
            this.live = live;
            this.version = version;
            this.result = result;
        }

        // ---------------------------------------------------------- resolution

        /** The shim class declaring {@code sig} as seen from {@code owner} (own classes first; a method declared by the mod itself gives null). */
        String methodDecl(String owner, String sig) {
            String key = owner + "." + sig;
            String memo = methodMemo.get(key);
            if (memo != null) return memo.isEmpty() ? null : memo;
            String r = resolveMethod(owner, sig, new HashSet<>());
            methodMemo.put(key, r == null ? "" : r);
            return r;
        }

        private String resolveMethod(String owner, String sig, Set<String> seen) {
            if (!seen.add(owner)) return null;
            Own o = own.get(owner);
            if (o != null) {
                if (o.methods.containsKey(sig) && !o.isInterface) return null;
                String r = o.superName == null ? null : resolveMethod(o.superName, sig, seen);
                if (r != null) return r;
                for (String i : o.interfaces) if ((r = resolveMethod(i, sig, seen)) != null) return r;
                return null;
            }
            ClassInfo c = shim.get(owner);
            if (c == null) return null;
            ArrayDeque<String> q = new ArrayDeque<>();
            q.add(owner);
            Set<String> visited = new HashSet<>();
            // superclass chain first, as the JVM resolves, then interfaces
            for (ClassInfo k = c; k != null; k = k.superName == null ? null : shim.get(k.superName)) {
                if (k.methods.containsKey(sig)) return k.name;
            }
            for (ClassInfo k = c; k != null; k = k.superName == null ? null : shim.get(k.superName)) q.addAll(k.interfaces);
            while (!q.isEmpty()) {
                String n = q.poll();
                if (!visited.add(n)) continue;
                ClassInfo k = shim.get(n);
                if (k == null) continue;
                if (k.methods.containsKey(sig)) return k.name;
                q.addAll(k.interfaces);
            }
            return null;
        }

        /** True when another shim declaration of {@code sig} above {@code cls} (not {@code except}), a super class's or an interface's, is called by the layer: the mod's method then implements that one. */
        boolean otherDeclLive(String cls, String except, String sig) {
            Set<String> seen = new HashSet<>();
            ArrayDeque<String> q = new ArrayDeque<>();
            q.add(cls);
            while (!q.isEmpty()) {
                String n = q.poll();
                if (!seen.add(n)) continue;
                Own o = own.get(n);
                if (o != null) {
                    if (o.superName != null) q.add(o.superName);
                    q.addAll(java.util.Arrays.asList(o.interfaces));
                    continue;
                }
                ClassInfo k = shim.get(n);
                if (k == null) continue;
                if (!n.equals(except) && k.methods.containsKey(sig)) {
                    char t = live.tier(n + "." + sig);
                    if (t != '0' && t != 'S') return true;
                }
                if (k.superName != null) q.add(k.superName);
                q.addAll(k.interfaces);
            }
            return false;
        }

        /** The nearest shim declaration of {@code sig} above class {@code cls} (the class's own declaration excluded). */
        String declAbove(String cls, String sig) {
            Own o = own.get(cls);
            if (o == null) return null;
            Set<String> seen = new HashSet<>();
            seen.add(cls);
            String r = o.superName == null ? null : resolveAbove(o.superName, sig, seen);
            if (r != null) return r;
            for (String i : o.interfaces) if ((r = resolveAbove(i, sig, seen)) != null) return r;
            return null;
        }

        private String resolveAbove(String owner, String sig, Set<String> seen) {
            if (!seen.add(owner)) return null;
            Own o = own.get(owner);
            if (o == null) return shim.contains(owner) ? shimDecl(owner, sig) : null;
            String r = o.superName == null ? null : resolveAbove(o.superName, sig, seen);
            if (r != null) return r;
            for (String i : o.interfaces) if ((r = resolveAbove(i, sig, seen)) != null) return r;
            return null;
        }

        private String shimDecl(String owner, String sig) {
            return resolveMethod(owner, sig, new HashSet<>());
        }

        String fieldDecl(String owner, String fsig) {
            String key = owner + "." + fsig;
            String memo = fieldMemo.get(key);
            if (memo != null) return memo.isEmpty() ? null : memo;
            String r = resolveField(owner, fsig, new HashSet<>());
            fieldMemo.put(key, r == null ? "" : r);
            return r;
        }

        private String resolveField(String owner, String fsig, Set<String> seen) {
            if (!seen.add(owner)) return null;
            Own o = own.get(owner);
            if (o != null) {
                if (o.fields.contains(fsig)) return null;
                String r = o.superName == null ? null : resolveField(o.superName, fsig, seen);
                if (r != null) return r;
                for (String i : o.interfaces) if ((r = resolveField(i, fsig, seen)) != null) return r;
                return null;
            }
            ClassInfo c = shim.get(owner);
            if (c == null) return null;
            if (c.fields.containsKey(fsig)) return c.name;
            String r = c.superName == null ? null : resolveField(c.superName, fsig, seen);
            if (r != null) return r;
            for (String i : c.interfaces) if ((r = resolveField(i, fsig, seen)) != null) return r;
            return null;
        }

        /** True when {@code name} is a member name somewhere in the shim hierarchy of {@code type} (fields: any descriptor). */
        boolean shimHasName(String type, String name, boolean method, Set<String> seen) {
            if (!seen.add(type)) return false;
            ClassInfo c = shim.get(type);
            if (c == null) return false;
            if (method) {
                for (String k : c.methods.keySet()) if (k.startsWith(name) && k.length() > name.length() && k.charAt(name.length()) == '(') return true;
            } else if (c.hasFieldNamed(name)) {
                return true;
            }
            if (c.superName != null && shimHasName(c.superName, name, method, seen)) return true;
            for (String i : c.interfaces) if (shimHasName(i, name, method, seen)) return true;
            return false;
        }

        boolean phantomField(String type, String name, Set<String> seen) {
            if (!seen.add(type)) return false;
            ClassInfo c = shim.get(type);
            if (c == null) return false;
            if (c.hasFieldNamed(name)) {
                for (String k : c.methods.keySet()) if (k.startsWith(ShimIndex.GETTER_PREFIX + name + "(")) return true;
                return false;
            }
            return c.superName != null && phantomField(c.superName, name, seen);
        }

        // ---------------------------------------------------------- scan

        /**
         * The methods of {@code self} that one of its live bridges calls ({@link dev.modding.legacyconnector.loader.transform.BridgeMethods}
         * gives a mod class a synthetic method of the host's shape that calls the mod's old-shaped override; javac's covariant bridges work the
         * same way). Such an override is reached through the bridge, so it is not dead.
         */
        Set<String> bridgeCallees(ClassReader reader, String self) {
            Set<String> out = new java.util.HashSet<>();
            reader.accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                    if ((access & Opcodes.ACC_SYNTHETIC) == 0 || (access & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) != 0 || name.startsWith("<")) return null;
                    String d = declAbove(self, name + desc);
                    if (d == null) return null;
                    char tier = live.tier(d + "." + name + desc);
                    if (tier == '0' || tier == 'S') return null;
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitMethodInsn(int op, String owner, String mName, String mDesc, boolean itf) {
                            if (op != Opcodes.INVOKESTATIC && owner.equals(self) && !(mName.equals(name) && mDesc.equals(desc))) out.add(mName + mDesc);
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return out;
        }

        void scan(ClassReader reader) {
            String self = reader.getClassName();
            Own o = own.get(self);
            Set<String> bridged = bridgeCallees(reader, self);
            reader.accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                    result.methods++;
                    String site = self + "." + name;
                    if ((access & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC | Opcodes.ACC_BRIDGE)) == 0 && !name.startsWith("<")
                            && !bridged.contains(name + desc)) {
                        String d = declAbove(self, name + desc);
                        if (d != null) {
                            char tier = live.tier(d + "." + name + desc);
                            if ((tier == '0' || tier == 'S') && otherDeclLive(self, d, name + desc)) tier = 'L'; // also implements a live interface/super declaration
                            if (tier == '0') result.add(OVERRIDE_DEAD, display(d + "." + name + desc), site);
                            else if (tier == 'S') result.add(OVERRIDE_SHIM_ONLY, display(d + "." + name + desc), site);
                            else if (ERAS.uncalledIn(version.id(), display(d + "." + name + desc))) result.add(OVERRIDE_ERA, display(d + "." + name + desc), site);
                        }
                    }
                    return new MethodVisitor(Opcodes.ASM9) {
                        String lastClass;
                        int sinceClass = 99;
                        final List<String> strings = new ArrayList<>();

                        @Override
                        public void visitLdcInsn(Object v) {
                            sinceClass++;
                            if (v instanceof Type t && t.getSort() == Type.OBJECT) {
                                lastClass = t.getInternalName();
                                sinceClass = 0;
                                strings.clear();
                            } else if (v instanceof String s) {
                                strings.add(s);
                                if (strings.size() > 8) strings.remove(0);
                            }
                        }

                        @Override
                        public void visitInsn(int op) {
                            sinceClass++;
                        }

                        @Override
                        public void visitVarInsn(int op, int v) {
                            sinceClass++;
                        }

                        @Override
                        public void visitTypeInsn(int op, String t) {
                            sinceClass++;
                        }

                        @Override
                        public void visitIntInsn(int op, int v) {
                            sinceClass++;
                        }

                        @Override
                        public void visitFieldInsn(int op, String owner, String fname, String fdesc) {
                            sinceClass++;
                            String d = fieldDecl(owner, fname + ":" + fdesc);
                            if (d == null) return;
                            String key = d + "." + fname + ":" + fdesc;
                            if (op == Opcodes.GETFIELD || op == Opcodes.GETSTATIC) {
                                fieldReads.add(new Pending(key, site));
                                modReadFields.add(key);
                            }
                            else {
                                fieldWrites.add(new Pending(key, site));
                                modWrittenFields.add(key);
                            }
                        }

                        @Override
                        public void visitInvokeDynamicInsn(String n, String d, Handle bsm, Object... args) {
                            sinceClass++;
                        }

                        @Override
                        public void visitMethodInsn(int op, String owner, String mname, String mdesc, boolean itf) {
                            sinceClass++;
                            checkReflection(op, owner, mname, mdesc, site);
                            strings.clear();
                            if (mname.startsWith("<")) return;
                            String d = methodDecl(owner, mname + mdesc);
                            if (d == null) return;
                            String key = d + "." + mname + mdesc;
                            if (op == Opcodes.INVOKESTATIC && mname.startsWith(ShimIndex.GETTER_PREFIX)) {
                                vGet.add(new Pending(key, site));
                                return;
                            }
                            if (op == Opcodes.INVOKESTATIC && mname.startsWith(ShimIndex.SETTER_PREFIX)) {
                                vSet.add(new Pending(key, site));
                                modSetVirtual.add(key);
                                return;
                            }
                            if (op == Opcodes.INVOKESPECIAL && !owner.equals(self)) return; // super.foo(): the inherited default is meant
                            String stub = live.stub(key);
                            if (stub != null && live.tier(key) != 'L') result.add(stub.startsWith("C:") ? CALL_CONST : CALL_STUB, display(key) + "  [" + stubName(stub) + "]", site);
                        }

                        void checkReflection(int op, String owner, String mname, String mdesc, String site) {
                            boolean field;
                            List<String> names;
                            String target;
                            if (op == Opcodes.INVOKESTATIC && (owner.endsWith("/ObfuscationReflectionHelper") || owner.endsWith("/ReflectionHelper"))
                                    && (mname.equals("getPrivateValue") || mname.equals("setPrivateValue") || mname.equals("findField") || mname.equals("findMethod"))) {
                                if (lastClass == null || sinceClass > 40 || mdesc.contains("I)") && mname.endsWith("PrivateValue")) return;
                                field = !mname.equals("findMethod");
                                names = new ArrayList<>(strings);
                                target = lastClass;
                            } else if (op == Opcodes.INVOKEVIRTUAL && owner.equals("java/lang/Class") && !strings.isEmpty() && lastClass != null && sinceClass < 12
                                    && (mname.equals("getDeclaredField") || mname.equals("getField") || mname.equals("getDeclaredMethod") || mname.equals("getMethod"))) {
                                field = mname.endsWith("Field");
                                names = List.of(strings.get(strings.size() - 1));
                                target = lastClass;
                            } else {
                                return;
                            }
                            if (names.isEmpty() || !shim.contains(target)) return;
                            boolean resolved = false, phantom = false;
                            for (String n : names) {
                                for (String cand : new String[] {n, mapped(n)}) {
                                    if (shimHasName(target, cand, !field, new HashSet<>())) {
                                        resolved = true;
                                        if (field && phantomField(target, cand, new HashSet<>())) phantom = true;
                                    }
                                }
                            }
                            String m = display(target) + "." + String.join("|", names) + (field ? " [field]" : " [method]");
                            if (!resolved) result.add(REFLECT_UNRESOLVED, m, site);
                            else if (phantom) result.add(REFLECT_PHANTOM, m, site);
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }

        String mapped(String n) {
            if (!n.startsWith("field_") && !n.startsWith("func_")) return n;
            if (!mappingsTried) {
                mappingsTried = true;
                try {
                    mappings = McpMappings.forVersion(version);
                } catch (RuntimeException | LinkageError e) {
                    mappings = null;
                }
            }
            return mappings == null ? n : mappings.anyMember(n);
        }

        // ---------------------------------------------------------- evaluation

        void evaluate() {
            for (Pending p : fieldReads) {
                ClassInfo c = shim.get(p.decl.substring(0, p.decl.indexOf('.')));
                String fsig = p.decl.substring(p.decl.indexOf('.') + 1);
                if (c == null || skipField(c, fsig)) continue;
                if (modWrittenFields.contains(p.decl)) continue;
                char w = live.written(p.decl);
                if (w == '0') result.add(FIELD_READ_NEVER_WRITTEN, display(p.decl), p.site);
            }
            for (Pending p : fieldWrites) {
                ClassInfo c = shim.get(p.decl.substring(0, p.decl.indexOf('.')));
                String fsig = p.decl.substring(p.decl.indexOf('.') + 1);
                if (c == null || skipField(c, fsig)) continue;
                if (live.read(p.decl) == '0') result.add(modReadFields.contains(p.decl) ? FIELD_WRITE_SELF_READ : FIELD_WRITE_NEVER_READ, display(p.decl), p.site);
            }
            for (Pending p : vGet) {
                String stub = live.stub(p.decl);
                if (stub == null) continue;
                String owner = p.decl.substring(0, p.decl.indexOf('.'));
                String mname = p.decl.substring(p.decl.indexOf('.') + 1, p.decl.indexOf('('));
                if (stub.startsWith("C:") || stub.equals("E") || stub.equals("T")) {
                    result.add(VFIELD_READ_CONST, display(p.decl) + "  [" + stubName(stub) + "]", p.site);
                } else if (stub.startsWith("G:")) {
                    String setter = ShimIndex.SETTER_PREFIX + mname.substring(ShimIndex.GETTER_PREFIX.length());
                    boolean layerSets = false, modSets = false;
                    ClassInfo c = shim.get(owner);
                    if (c != null) {
                        for (String k : c.methods.keySet()) {
                            if (!k.startsWith(setter + "(")) continue;
                            String key = owner + "." + k;
                            if (live.tier(key) == 'L') layerSets = true;
                            if (modSetVirtual.contains(key)) modSets = true;
                        }
                    }
                    if (!layerSets && !modSets) result.add(VFIELD_READ_LOCAL, display(p.decl), p.site);
                }
            }
            for (Pending p : vSet) {
                String stub = live.stub(p.decl);
                if (stub == null) continue;
                String owner = p.decl.substring(0, p.decl.indexOf('.'));
                if (stub.equals("E")) {
                    result.add(VFIELD_WRITE_DROPPED, display(p.decl) + "  [empty setter]", p.site);
                } else if (stub.startsWith("SS:")) {
                    String f = stub.substring(3);
                    ClassInfo c = shim.get(owner);
                    boolean read = false;
                    if (c != null) {
                        for (String fk : c.fields.keySet()) {
                            if (fk.startsWith(f + ":") && live.read(owner + "." + fk) != '0') read = true;
                        }
                    }
                    if (!read) result.add(VFIELD_WRITE_DROPPED, display(p.decl) + "  [stored in " + f + ", read by no live code]", p.site);
                }
            }
        }

        /** Constants, synthetic storage and the layer's own members are not part of the legacy field contract. */
        boolean skipField(ClassInfo c, String fsig) {
            String f = fsig;
            Integer acc = c.fields.get(f);
            if (acc == null) return true;
            String name = f.substring(0, f.indexOf(':'));
            return (acc & Opcodes.ACC_FINAL) != 0 || name.startsWith("mcc$") || (acc & Opcodes.ACC_SYNTHETIC) != 0;
        }
    }

    public static String stubName(String stub) {
        if (stub.equals("E")) return "empty body";
        if (stub.equals("T")) return "throws";
        if (stub.startsWith("C:")) return "returns constant " + stub.substring(2);
        return stub;
    }

    /** {@code legacyconnector/v1_7_10/net/Foo.bar(Llegacyconnector/v1_7_10/net/Baz;)V} to {@code v1_7_10:net/Foo.bar(Lnet/Baz;)V}. */
    public static String display(String key) {
        String k = key.startsWith("legacyconnector/") ? key.substring("legacyconnector/".length()) : key;
        int slash = k.indexOf('/');
        String ver = slash > 0 && k.startsWith("v") ? k.substring(0, slash) : "";
        String rest = ver.isEmpty() ? k : k.substring(slash + 1);
        rest = rest.replace("Llegacyconnector/" + ver + "/", "L").replace("legacyconnector/" + ver + "/", "");
        return ver.isEmpty() ? rest : ver + ":" + rest;
    }
}
