package dev.modding.legacyconnector.loader.transform;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * A legacy mod's calls of its own {@code @Accessor}/{@code @Invoker} mixin interfaces on vanilla classes become direct accesses of the
 * vanilla class, before translation (legacy names). The vanilla class is a legacy API class here, so Mixin can apply such an accessor only
 * when the shim class has the very member (a field that is virtual on the shim, a static or protected method, a member the shim lacks: all
 * dropped), and GTNH-style configs list their mixins in code, so some accessor interfaces are in no config at all. Their callers then died
 * on Mixin's IllegalClassLoadError (an "unapplied mixin" class of a config's package), inside chunk generation for a village mod.
 *
 * <p>Each accessor method becomes a static helper in the calling class ({@code getfield}/{@code putfield}, {@code getstatic}, an
 * {@code invokevirtual}/{@code invokestatic} of the target method, a constructor for a factory invoker), named as the mod's refmap gives
 * it (SRG) or by the accessor's own name, and the rest of the translation treats that helper like the mod's own code (renaming, virtual
 * fields, linking). The interface type in the caller (casts, {@code instanceof}, frames, descriptors) becomes the vanilla class. Mixin
 * classes are left alone (they are applied by Mixin with the interface), and the accessor interfaces stay in the jar for other jars' use.
 */
final class AccessorCalls {
    private static final String MIXIN_DESC = "Lorg/spongepowered/asm/mixin/Mixin;";
    private static final String ACCESSOR_DESC = "Lorg/spongepowered/asm/mixin/gen/Accessor;";
    private static final String INVOKER_DESC = "Lorg/spongepowered/asm/mixin/gen/Invoker;";
    private static final byte[] MIXIN_BYTES = MIXIN_DESC.getBytes(StandardCharsets.UTF_8);
    private static final Gson GSON = new Gson();

    private AccessorCalls() {}

    /** One accessor method: how its call is done on the target class. */
    record Plan(String target, int opcode, String name, String desc, Type returnType, Type[] args, boolean isStatic) {}

    /** Rewrites the classes in place; returns the notes for the report. */
    /** Whether renaming the interfaces would give two of the class's methods (or fields) the same name and descriptor. */
    static boolean collides(ClassNode n, SimpleRemapper rename) {
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (MethodNode m : n.methods) if (!seen.add(m.name + rename.mapMethodDesc(m.desc))) return true;
        seen.clear();
        for (var f : n.fields) if (!seen.add(f.name + rename.mapDesc(f.desc))) return true;
        return false;
    }

    static List<String> rewrite(Map<String, byte[]> classes, Map<String, byte[]> resources) {
        Map<String, String> targets = new HashMap<>(); // accessor interface -> target class
        Map<String, Map<String, Plan>> plans = new HashMap<>(); // accessor interface -> name+desc -> plan
        Map<String, Map<String, String>> refmap = null;
        for (var e : classes.entrySet()) {
            byte[] b = e.getValue();
            if (e.getKey().startsWith("META-INF/") || indexOf(b, MIXIN_BYTES) < 0) continue;
            ClassNode n = read(b);
            if (n == null) continue;
            String target = vanillaTarget(n, classes);
            if (target == null) continue;
            if ((n.access & Opcodes.ACC_INTERFACE) == 0) {
                // Some mixins implement a separate interface entirely through shadow-field getters.
                for (String name : n.interfaces) {
                    byte[] api = classes.get(name);
                    if (api == null) continue;
                    ClassNode iface = read(api);
                    if (iface == null || !iface.interfaces.isEmpty() || iface.methods.isEmpty()) continue;
                    Map<String, Plan> own = new HashMap<>();
                    for (MethodNode method : iface.methods) {
                        if ((method.access & Opcodes.ACC_ABSTRACT) == 0) break;
                        Plan p;
                        if (target.equals("net/minecraft/client/renderer/Tessellator")
                                && name.equals("com/gtnewhorizon/gtnhlib/client/renderer/ITessellatorInstance")) {
                            // CapturingTessellator supplies its own implementations, so keep dispatch virtual.
                            if (!List.of("discard()V", "gtnhlib$isCompiling()Z", "gtnhlib$setCompiling(Z)V").contains(method.name + method.desc)) break;
                            p = new Plan(target, Opcodes.INVOKEVIRTUAL, method.name, method.desc,
                                    Type.getReturnType(method.desc), Type.getArgumentTypes(method.desc), false);
                        } else {
                            if (!method.desc.startsWith("()")) break;
                            p = shadowGetter(n, method, target);
                        }
                        if (p == null) break;
                        own.put(method.name + method.desc, p);
                    }
                    if (own.size() == iface.methods.size()) {
                        targets.put(name, target);
                        plans.put(name, own);
                    }
                }
                continue;
            }
            if (refmap == null) refmap = refmaps(resources);
            Map<String, Plan> own = plan(n, target, refmap.getOrDefault(n.name, Map.of()));
            if (own == null || own.isEmpty()) continue;
            targets.put(n.name, target);
            plans.put(n.name, own);
        }
        if (targets.isEmpty()) return List.of();
        // a class with overloads for both an interface and its target (isPlayerSlot(Slot) next to isPlayerSlot(SlotAccessor)) would get one
        // member twice: such interfaces stay as written in the whole jar, so no caller is moved to the other overload
        for (boolean changed = true; changed && !targets.isEmpty(); ) {
            changed = false;
            SimpleRemapper probe = new SimpleRemapper(targets);
            for (var e : classes.entrySet()) {
                if (e.getKey().startsWith("META-INF/") || targets.containsKey(e.getKey())) continue;
                byte[] b = e.getValue();
                List<String> named = new ArrayList<>();
                for (String a : targets.keySet()) if (indexOf(b, a.getBytes(StandardCharsets.UTF_8)) >= 0) named.add(a);
                if (named.isEmpty()) continue;
                ClassNode n = read(b);
                if (n == null || !collides(n, probe)) continue;
                for (String a : named) {
                    targets.remove(a);
                    plans.remove(a);
                }
                changed = true;
                break;
            }
        }
        if (targets.isEmpty()) return List.of();
        List<byte[]> needles = new ArrayList<>();
        for (String a : targets.keySet()) needles.add(a.getBytes(StandardCharsets.UTF_8));
        SimpleRemapper rename = new SimpleRemapper(targets);
        int calls = 0, rewritten = 0;
        for (var e : classes.entrySet()) {
            String name = e.getKey();
            if (name.startsWith("META-INF/") || targets.containsKey(name)) continue;
            byte[] b = e.getValue();
            boolean mentions = false;
            for (byte[] needle : needles) {
                if (indexOf(b, needle) >= 0) { mentions = true; break; }
            }
            if (!mentions) continue;
            ClassNode n = read(b);
            if (n == null || isMixin(n)) continue;
            boolean inInterface = (n.access & Opcodes.ACC_INTERFACE) != 0;
            Map<String, String> helpers = new HashMap<>();
            List<MethodNode> added = new ArrayList<>();
            int here = 0;
            for (MethodNode m : n.methods) {
                for (AbstractInsnNode insn : m.instructions.toArray()) {
                    if (!(insn instanceof MethodInsnNode call)) continue;
                    Map<String, Plan> own = plans.get(call.owner);
                    if (own == null) continue;
                    Plan p = own.get(call.name + call.desc);
                    if (p == null) continue;
                    String key = call.owner + "." + call.name + call.desc;
                    String helper = helpers.get(key);
                    String helperDesc = helperDesc(call, p);
                    if (helper == null) {
                        helper = "lc$accessor$" + helpers.size();
                        helpers.put(key, helper);
                        MethodNode generated = helperMethod(helper, helperDesc, p, call.getOpcode() == Opcodes.INVOKESTATIC);
                        // Default methods also call accessors. Java 8 interfaces require public static helpers.
                        if (inInterface) generated.access = Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC;
                        added.add(generated);
                    }
                    m.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, n.name, helper, helperDesc, inInterface));
                    here++;
                }
            }
            n.methods.addAll(added);
            // the interface type itself (casts, instanceof, frames, descriptors of the class's own members) is the vanilla class now
            ClassWriter w = new ClassWriter(0);
            // An actual implementation still implements the interface, never the vanilla class it extends.
            n.accept(new ClassRemapper(w, rename) {
                @Override
                public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                    className = name;
                    cv.visit(version, access, name, remapper.mapSignature(signature, false), remapper.mapType(superName), interfaces);
                }
            });
            e.setValue(w.toByteArray());
            calls += here;
            rewritten++;
        }
        if (rewritten == 0) return List.of();
        return List.of(calls + " call(s) of " + targets.size() + " accessor/invoker mixin interface(s) on vanilla classes in " + rewritten
                + " class(es) access the vanilla class directly (translated like the mod's own code; the interfaces are not applied on legacy API classes)");
    }

    /** The helper's descriptor: the call's own, with the receiver first for an instance call (typed as the target class after renaming). */
    private static String helperDesc(MethodInsnNode call, Plan p) {
        if (call.getOpcode() == Opcodes.INVOKESTATIC) return call.desc;
        Type[] args = Type.getArgumentTypes(call.desc);
        Type[] withSelf = new Type[args.length + 1];
        withSelf[0] = Type.getObjectType(call.owner);
        System.arraycopy(args, 0, withSelf, 1, args.length);
        return Type.getMethodDescriptor(Type.getReturnType(call.desc), withSelf);
    }

    private static MethodNode helperMethod(String name, String desc, Plan p, boolean staticCall) {
        MethodNode m = new MethodNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC, name, desc, null, null);
        Type[] args = Type.getArgumentTypes(desc);
        Type ret = Type.getReturnType(desc);
        int slot = 0, first = 0;
        var in = m.instructions;
        if (p.opcode == Opcodes.NEW) {
            in.add(new TypeInsnNode(Opcodes.NEW, p.target));
            in.add(new InsnNode(Opcodes.DUP));
            if (!staticCall) {
                slot = 1; // an instance factory invoker: the receiver is not a constructor argument
                first = 1;
            }
        } else if (!staticCall && !p.isStatic) {
            in.add(new VarInsnNode(Opcodes.ALOAD, 0));
            in.add(new TypeInsnNode(Opcodes.CHECKCAST, p.target));
            slot = 1;
            first = 1;
        } else if (!staticCall) {
            slot = 1; // an instance accessor of a static member: the receiver is not needed
            first = 1;
        }
        Type[] targetArgs = p.args;
        for (int i = first, j = 0; i < args.length; i++, j++) {
            in.add(new VarInsnNode(args[i].getOpcode(Opcodes.ILOAD), slot));
            if (j < targetArgs.length) castIfNeeded(in, args[i], targetArgs[j]);
            slot += args[i].getSize();
        }
        switch (p.opcode) {
            case Opcodes.GETFIELD, Opcodes.GETSTATIC, Opcodes.PUTFIELD, Opcodes.PUTSTATIC ->
                    in.add(new FieldInsnNode(p.opcode, p.target, p.name, p.desc));
            case Opcodes.NEW -> in.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, p.target, "<init>", p.desc, false));
            default -> in.add(new MethodInsnNode(p.opcode, p.target, p.name, p.desc, false));
        }
        Type produced = p.opcode == Opcodes.NEW ? Type.getObjectType(p.target) : p.returnType;
        if (p.opcode == Opcodes.GETFIELD && produced.equals(Type.INT_TYPE) && ret.equals(Type.BOOLEAN_TYPE)) {
            // The only non-identity shadow getter accepted below is `count > 0`.
            in.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "java/lang/Integer", "signum", "(I)I", false));
            in.add(new InsnNode(Opcodes.ICONST_0));
            in.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "java/lang/Math", "max", "(II)I", false));
        }
        if (ret.getSort() != Type.VOID && produced.getSort() == Type.VOID) {
            in.add(new InsnNode(Opcodes.ACONST_NULL)); // cannot happen for a valid accessor; keeps the helper verifiable
        } else if (ret.getSort() == Type.VOID && produced.getSort() != Type.VOID) {
            in.add(new InsnNode(produced.getSize() == 2 ? Opcodes.POP2 : Opcodes.POP));
        } else if (ret.getSort() != Type.VOID) {
            castIfNeeded(in, produced, ret);
        }
        in.add(new InsnNode(ret.getOpcode(Opcodes.IRETURN)));
        m.maxLocals = slot;
        m.maxStack = Math.max(slot + 2, 4);
        return m;
    }

    private static void castIfNeeded(org.objectweb.asm.tree.InsnList in, Type have, Type want) {
        if (have.equals(want)) return;
        if ((want.getSort() == Type.OBJECT || want.getSort() == Type.ARRAY) && !want.getDescriptor().equals("Ljava/lang/Object;")) {
            in.add(new TypeInsnNode(Opcodes.CHECKCAST, want.getSort() == Type.ARRAY ? want.getDescriptor() : want.getInternalName()));
        }
    }

    private static Plan shadowGetter(ClassNode mixin, MethodNode getter, String target) {
        for (MethodNode m : mixin.methods) {
            if (!m.name.equals(getter.name) || !m.desc.equals(getter.desc)) continue;
            var code = new ArrayList<AbstractInsnNode>(3);
            for (var op : m.instructions) if (op.getOpcode() >= 0) code.add(op);
            Type ret = Type.getReturnType(m.desc);
            if (code.size() < 3 || !(code.get(0) instanceof VarInsnNode self) || self.getOpcode() != Opcodes.ALOAD || self.var != 0
                    || !(code.get(1) instanceof FieldInsnNode f) || f.getOpcode() != Opcodes.GETFIELD || !f.owner.equals(mixin.name)) return null;
            boolean direct = code.size() == 3 && f.desc.equals(ret.getDescriptor()) && code.get(2).getOpcode() == ret.getOpcode(Opcodes.IRETURN);
            boolean positive = code.size() == 7 && f.desc.equals("I") && ret.equals(Type.BOOLEAN_TYPE)
                    && code.get(2).getOpcode() == Opcodes.IFLE && jumpTarget(code.get(2)) == code.get(5)
                    && code.get(3).getOpcode() == Opcodes.ICONST_1 && code.get(4).getOpcode() == Opcodes.GOTO && jumpTarget(code.get(4)) == code.get(6)
                    && code.get(5).getOpcode() == Opcodes.ICONST_0 && code.get(6).getOpcode() == Opcodes.IRETURN;
            if (!direct && !positive) return null;
            for (var field : mixin.fields) {
                if (field.name.equals(f.name) && field.desc.equals(f.desc) && field.visibleAnnotations != null
                        && field.visibleAnnotations.stream().anyMatch(a -> a.desc.equals("Lorg/spongepowered/asm/mixin/Shadow;")))
                    return new Plan(target, Opcodes.GETFIELD, f.name, f.desc, Type.getType(f.desc), new Type[0], false);
            }
        }
        return null;
    }

    private static AbstractInsnNode jumpTarget(AbstractInsnNode jump) {
        AbstractInsnNode next = ((org.objectweb.asm.tree.JumpInsnNode) jump).label;
        while (next != null && next.getOpcode() < 0) next = next.getNext();
        return next;
    }

    /** The plans of an accessor-only interface mixin, or null when any method is not an accessor/invoker (then it is left alone). */
    private static Map<String, Plan> plan(ClassNode n, String target, Map<String, String> refs) {
        Map<String, Plan> out = new HashMap<>();
        for (MethodNode m : n.methods) {
            if (m.name.startsWith("<")) continue;
            AnnotationNode accessor = find(m, ACCESSOR_DESC), invoker = find(m, INVOKER_DESC);
            // any other method (abstract, default or static) keeps the interface in use: left to Mixin as it was
            if (accessor == null && invoker == null) return null;
            boolean isStatic = (m.access & Opcodes.ACC_STATIC) != 0;
            Type[] args = Type.getArgumentTypes(m.desc);
            Type ret = Type.getReturnType(m.desc);
            String value = value(accessor != null ? accessor : invoker);
            if (accessor != null) {
                String field = value != null && !value.isEmpty() ? value : inflect(m.name, false);
                if (field == null) return null;
                String ref = refs.get(field);
                String fieldName = field, fieldDesc = null;
                if (ref != null) {
                    ref = stripOwner(ref);
                    int colon = ref.indexOf(':');
                    fieldName = colon >= 0 ? ref.substring(0, colon) : ref;
                    if (colon >= 0) fieldDesc = ref.substring(colon + 1);
                }
                boolean getter = args.length == 0 && ret.getSort() != Type.VOID;
                boolean setter = args.length == 1 && ret.getSort() == Type.VOID;
                if (!getter && !setter) return null;
                if (fieldDesc == null) fieldDesc = getter ? ret.getDescriptor() : args[0].getDescriptor();
                // a static accessor method reads a static field; an instance one an instance field
                int op = getter ? (isStatic ? Opcodes.GETSTATIC : Opcodes.GETFIELD) : (isStatic ? Opcodes.PUTSTATIC : Opcodes.PUTFIELD);
                Type fieldType = Type.getType(fieldDesc);
                out.put(m.name + m.desc, new Plan(target, op, fieldName, fieldDesc, getter ? fieldType : Type.VOID_TYPE,
                        getter ? new Type[0] : new Type[] {fieldType}, isStatic));
            } else {
                String method = value != null && !value.isEmpty() ? value : null;
                boolean factory = "<init>".equals(method) || method == null && factoryName(m.name) && ret.getSort() == Type.OBJECT;
                if (factory) {
                    String ref = refs.get("<init>");
                    String desc = ref != null && stripOwner(ref).startsWith("<init>(") ? stripOwner(ref).substring("<init>".length())
                            : Type.getMethodDescriptor(Type.VOID_TYPE, args);
                    out.put(m.name + m.desc, new Plan(target, Opcodes.NEW, "<init>", desc, Type.getObjectType(target), Type.getArgumentTypes(desc), true));
                    continue;
                }
                if (method == null) method = inflect(m.name, true);
                if (method == null) return null;
                String ref = refs.get(method);
                String name = method, desc = m.desc;
                if (ref != null) {
                    ref = stripOwner(ref);
                    int paren = ref.indexOf('(');
                    if (paren > 0) {
                        name = ref.substring(0, paren);
                        desc = ref.substring(paren);
                    } else {
                        name = ref;
                    }
                }
                out.put(m.name + m.desc, new Plan(target, isStatic ? Opcodes.INVOKESTATIC : Opcodes.INVOKEVIRTUAL, name, desc,
                        Type.getReturnType(desc), Type.getArgumentTypes(desc), isStatic));
            }
        }
        return out;
    }

    /** {@code Lowner;name...} -> {@code name...} (refmap entries may carry the owner). */
    private static String stripOwner(String ref) {
        if (ref.startsWith("L")) {
            int semi = ref.indexOf(';');
            int paren = ref.indexOf('('), colon = ref.indexOf(':');
            int end = paren < 0 ? colon : colon < 0 ? paren : Math.min(paren, colon);
            if (semi > 0 && (end < 0 || semi < end)) return ref.substring(semi + 1);
        }
        return ref;
    }

    /** Mixin's name inference: getFoo/setFoo/isFoo (accessors), callFoo/invokeFoo (invokers); an all-uppercase rest stays as it is. */
    static String inflect(String method, boolean invoker) {
        String[] prefixes = invoker ? new String[] {"call", "invoke"} : new String[] {"get", "set", "is"};
        for (String prefix : prefixes) {
            if (!method.startsWith(prefix) || method.length() <= prefix.length()) continue;
            String rest = method.substring(prefix.length());
            return rest.equals(rest.toUpperCase(java.util.Locale.ROOT)) ? rest : Character.toLowerCase(rest.charAt(0)) + rest.substring(1);
        }
        return null;
    }

    private static boolean factoryName(String method) {
        return method.startsWith("new") || method.startsWith("create");
    }

    /** The single vanilla Minecraft/Forge/FML class the mixin targets (not one of the jar's own classes), or null. */
    private static String vanillaTarget(ClassNode mixin, Map<String, byte[]> classes) {
        if (mixin.invisibleAnnotations == null) return null;
        String found = null;
        for (AnnotationNode a : mixin.invisibleAnnotations) {
            if (!MIXIN_DESC.equals(a.desc) || a.values == null) continue;
            for (int i = 0; i + 1 < a.values.size(); i += 2) {
                String key = (String) a.values.get(i);
                if (!("value".equals(key) || "targets".equals(key)) || !(a.values.get(i + 1) instanceof List<?> list)) continue;
                for (Object o : list) {
                    String t = o instanceof Type type ? type.getInternalName() : String.valueOf(o).replace('.', '/');
                    if (classes.containsKey(t) || !(t.startsWith("net/minecraft/") || t.startsWith("net/minecraftforge/") || t.startsWith("cpw/mods/fml/"))) return null;
                    if (found != null && !found.equals(t)) return null;
                    found = t;
                }
            }
        }
        return found;
    }

    /** Merged refmap "mappings": mixin class -> reference -> obfuscated (SRG) reference. */
    private static Map<String, Map<String, String>> refmaps(Map<String, byte[]> resources) {
        Map<String, Map<String, String>> out = new HashMap<>();
        for (var e : resources.entrySet()) {
            String name = e.getKey();
            if (!name.endsWith(".json") || e.getValue().length > 4 * 1024 * 1024 || indexOf(e.getValue(), "\"mappings\"".getBytes(StandardCharsets.UTF_8)) < 0) continue;
            try {
                JsonElement parsed = GSON.fromJson(new String(e.getValue(), StandardCharsets.UTF_8), JsonElement.class);
                if (parsed == null || !parsed.isJsonObject()) continue;
                JsonElement mappings = parsed.getAsJsonObject().get("mappings");
                if (mappings == null || !mappings.isJsonObject()) continue;
                for (var cls : mappings.getAsJsonObject().entrySet()) {
                    if (!cls.getValue().isJsonObject()) continue;
                    Map<String, String> refs = out.computeIfAbsent(cls.getKey(), k -> new HashMap<>());
                    for (var ref : ((JsonObject) cls.getValue()).entrySet()) {
                        if (ref.getValue().isJsonPrimitive()) refs.putIfAbsent(ref.getKey(), ref.getValue().getAsString());
                    }
                }
            } catch (RuntimeException ex) {
                // not a refmap
            }
        }
        return out;
    }

    private static boolean isMixin(ClassNode n) {
        return find(n.invisibleAnnotations, MIXIN_DESC) != null || find(n.visibleAnnotations, MIXIN_DESC) != null;
    }

    private static AnnotationNode find(MethodNode m, String desc) {
        AnnotationNode a = find(m.invisibleAnnotations, desc);
        return a != null ? a : find(m.visibleAnnotations, desc);
    }

    private static AnnotationNode find(List<AnnotationNode> list, String desc) {
        if (list == null) return null;
        for (AnnotationNode a : list) if (desc.equals(a.desc)) return a;
        return null;
    }

    private static String value(AnnotationNode a) {
        if (a == null || a.values == null) return null;
        for (int i = 0; i + 1 < a.values.size(); i += 2) if ("value".equals(a.values.get(i)) && a.values.get(i + 1) instanceof String s) return s;
        return null;
    }

    private static ClassNode read(byte[] b) {
        try {
            ClassNode n = new ClassNode();
            new ClassReader(b).accept(n, 0);
            return n;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static int indexOf(byte[] hay, byte[] needle) {
        outer:
        for (int i = 0; i + needle.length <= hay.length; i++) {
            for (int j = 0; j < needle.length; j++) if (hay[i + j] != needle[j]) continue outer;
            return i;
        }
        return -1;
    }
}
