package dev.modding.legacyconnector.loader.transform;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import dev.modding.legacyconnector.loader.shim.ClassInfo;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * A mod class that declares a method under a readable name ({@code write(PacketBuffer)}) and calls an inherited game method through its SRG id
 * ({@code func_148840_b(PacketBuffer)}, Mojang's {@code write}) meant two different methods on Forge, which ran with SRG ids. Renaming the id to the
 * Mojang name makes them one: the call reaches the mod's own method (it calls itself, a StackOverflowError) and the game's callers of the vanilla
 * method dispatch to the mod's. The mod's own method is renamed instead ({@link #SUFFIX}), with every jar class that overrides it and every reference the
 * jar makes to it (calls, method handles), so the SRG call still reaches the game's method after its rename. Same rule as the 1.7.10 path's
 * {@code LegacyRemapper.preventInheritedCallCollisions}; run on the jar's classes before its SRG ids are renamed.
 * <p>
 * Only concrete methods are separated: one that still has the Mojang name in a production jar was not an override of the game method when the mod was
 * built (the reobfuscation would have given it the SRG id). A family with an abstract declaration (a mod interface that a game class implements by
 * name, as in a mod built with Mojang's names) keeps its name: the Mojang rename makes the game method its implementation again. So does a method that
 * also implements a type outside the jar and the game (a JDK or library interface that declares the same name and descriptor): renaming it there would
 * break that contract. Kept ones are reported.
 * <p>
 * Across the mod set: each jar's peer scan runs the pass too and publishes what it renamed on the class's {@link ClassInfo#selfCallRenamed}. Another
 * jar's references to such a method (an add-on calling its base mod's packet's {@code write}) and its own overrides of it follow the rename; the peer
 * lookups behind that are recorded questions of the per-jar cache ({@link TranslationDeps}), so a change of the other jar re-translates this one.
 * String constants that name a renamed method (reflection by name) are not renamed; they are reported ({@link Result#reflected}).
 */
public final class SelfCallCollisions {
    /** Appended to the mod's own method name (the 1.7.10 path's suffix too). */
    public static final String SUFFIX = "$mod";

    private SelfCallCollisions() {}

    /**
     * What the pass did: methods renamed ({@code owner.name+desc}, their original names; with those that follow a peer jar's rename), those kept because
     * a type outside the jar may declare them, and string constants naming a renamed method ({@code class: name}: reflection by name finds the game's).
     */
    public record Result(Set<String> renamed, Set<String> kept, Set<String> reflected) {
        public boolean isEmpty() {
            return renamed.isEmpty() && kept.isEmpty();
        }

        /** The methods renamed in {@code owner} ({@code name+desc}, original names), for its {@link ClassInfo#selfCallRenamed}. */
        public Set<String> renamedIn(String owner) {
            Set<String> out = new HashSet<>();
            // an internal class name has no dot: the key's first dot ends the owner
            for (String k : renamed) if (k.substring(0, k.indexOf('.')).equals(owner)) out.add(k.substring(k.indexOf('.') + 1));
            return out;
        }
    }

    private static final Result NONE = new Result(Set.of(), Set.of(), Set.of());

    /** {@link #apply(Map, Function, Predicate, Function)} without a mod set (the jar alone). */
    public static Result apply(Map<String, byte[]> classes, Function<String, String> srgName, Predicate<String> gameType) {
        return apply(classes, srgName, gameType, null);
    }

    /**
     * @param classes  the jar's classes by internal name, renamed in place where a collision is found
     * @param srgName  the Mojang name of an SRG method id, or null when {@code name} is not one
     * @param gameType a class of the game or its loader (the side that has SRG ids); never renamed, never a reason to keep, never asked of the set
     * @param peers    the classes of the other jars of the set by name (null: none), with what their own pass renamed
     */
    public static Result apply(Map<String, byte[]> classes, Function<String, String> srgName, Predicate<String> gameType, Function<String, ClassInfo> peers) {
        Map<String, ClassNode> nodes = new HashMap<>();
        for (var e : classes.entrySet()) {
            // only the structure of a class without SRG ids is needed, unless the set may have renamed something it calls
            boolean code = peers != null || mentionsSrg(e.getValue());
            ClassNode n = new ClassNode();
            try {
                new ClassReader(e.getValue()).accept(n, (code ? 0 : ClassReader.SKIP_CODE) | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            } catch (RuntimeException ex) {
                continue;
            }
            nodes.put(e.getKey(), n);
        }
        Index index = new Index(nodes);
        PeerRenames peerRenames = new PeerRenames(peers, nodes, gameType);

        // 1. a call through an SRG id whose Mojang name the receiver's jar class (or a jar ancestor) declares itself, with the same descriptor
        Set<String> found = new LinkedHashSet<>();
        for (ClassNode n : nodes.values()) {
            for (MethodNode m : n.methods) {
                if (m.instructions == null) continue;
                for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (!(insn instanceof MethodInsnNode call) || !nodes.containsKey(call.owner)) continue;
                    String mojang = srgName.apply(call.name);
                    if (mojang == null || mojang.equals(call.name)) continue;
                    String declarer = index.declarer(call.owner, mojang, call.desc);
                    if (declarer != null) found.add(declarer + "." + mojang + call.desc);
                }
            }
        }

        // 2. each one with the jar's other declarations of the same method (ancestors and subclasses); kept whole when a type outside may declare it
        Set<String> renamed = new LinkedHashSet<>();
        Set<String> kept = new LinkedHashSet<>();
        for (String key : found) {
            if (renamed.contains(key)) continue;
            int dot = key.indexOf('.');
            int paren = key.indexOf('(');
            String owner = key.substring(0, dot);
            String name = key.substring(dot + 1, paren);
            String desc = key.substring(paren);
            Set<String> family = index.family(owner, name, desc);
            // an abstract declaration (an interface the game class fills by name, as in a mod built with Mojang's names: the Mojang rename makes the game
            // method its implementation again) is not a second method of the mod's: kept, as every member of a family with one
            boolean outside = family.stream().anyMatch(c -> index.isAbstract(c, name, desc));
            for (String member : family) {
                for (String a : index.outsideAncestors(member)) {
                    if (gameType.test(a) || a.equals("java/lang/Object")) continue;
                    if (!jdkDeclares(a, name, desc, true)) continue;
                    outside = true;
                }
            }
            for (String member : family) (outside ? kept : renamed).add(member + "." + name + desc);
        }

        // 2b. the jar's own overrides of a method another jar of the set renamed (a subclass of the base mod's packet): they follow it, as a subclass
        // in that jar would
        if (peers != null) {
            for (ClassNode n : nodes.values()) {
                for (MethodNode m : n.methods) {
                    if (m.name.startsWith("<") || renamed.contains(n.name + "." + m.name + m.desc)) continue;
                    if (!peerRenames.inherits(n.name, m.name, m.desc)) continue;
                    for (String member : index.family(n.name, m.name, m.desc)) renamed.add(member + "." + m.name + m.desc);
                }
            }
        }

        // 3. the declarations and the jar's references to them renamed (references to a peer's renamed method too)
        Remapper remapper = new Remapper() {
            @Override
            public String mapMethodName(String owner, String name, String descriptor) {
                if (owner == null || owner.startsWith("[")) return name;
                if (nodes.containsKey(owner)) {
                    String declarer = index.declarer(owner, name, descriptor);
                    if (declarer != null) return renamed.contains(declarer + "." + name + descriptor) ? name + SUFFIX : name;
                }
                return peerRenames.inherits(owner, name, descriptor) ? name + SUFFIX : name;
            }
        };
        Set<String> touched = new HashSet<>();
        for (String key : renamed) touched.add(key.substring(0, key.indexOf('.')));
        if (peers != null) for (ClassNode n : nodes.values()) if (peerRenames.referencedBy(n)) touched.add(n.name);
        if (touched.isEmpty() && kept.isEmpty()) return NONE;
        Set<String> names = new HashSet<>();
        for (String key : renamed) names.add(key.substring(key.indexOf('.') + 1, key.indexOf('(')));
        names.addAll(peerRenames.names());
        for (var e : classes.entrySet()) {
            byte[] data = e.getValue();
            if (!touched.contains(e.getKey()) && !mentionsAnyName(data, names)) continue;
            try {
                ClassReader reader = new ClassReader(data);
                ClassWriter writer = new ClassWriter(0);
                reader.accept(new ClassRemapper(writer, remapper), 0);
                e.setValue(writer.toByteArray());
            } catch (RuntimeException ex) {
                // an unreadable class is reported where it is translated
            }
        }

        // 4. strings that name a renamed method: reflection by name would now find the game's method (reported, not changed)
        Set<String> reflected = new LinkedHashSet<>();
        for (var e : classes.entrySet()) {
            if (!mentionsAnyName(e.getValue(), names)) continue;
            ClassNode n = new ClassNode();
            try {
                new ClassReader(e.getValue()).accept(n, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            } catch (RuntimeException ex) {
                continue;
            }
            for (MethodNode m : n.methods) {
                if (m.instructions == null) continue;
                for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (insn instanceof LdcInsnNode ldc && ldc.cst instanceof String str && names.contains(str)) reflected.add(n.name + ": " + str);
                }
            }
        }
        return new Result(Set.copyOf(renamed), Set.copyOf(kept), Set.copyOf(reflected));
    }

    /** What the other jars of the set renamed, as their classes publish it; asked only of classes outside the jar and the game. */
    private static final class PeerRenames {
        private final Function<String, ClassInfo> peers;
        private final Map<String, ClassNode> nodes;
        private final Predicate<String> gameType;
        /** Per class: the renamed methods ({@code name+desc}) it has from the set (its own and inherited ones). */
        private final Map<String, Set<String>> memo = new HashMap<>();
        private final Set<String> names = new HashSet<>();

        PeerRenames(Function<String, ClassInfo> peers, Map<String, ClassNode> nodes, Predicate<String> gameType) {
            this.peers = peers;
            this.nodes = nodes;
            this.gameType = gameType;
        }

        boolean inherits(String owner, String name, String desc) {
            return peers != null && renamedOf(owner, new HashSet<>()).contains(name + desc);
        }

        Set<String> names() {
            return names;
        }

        /** True when a reference in {@code n} reaches a method the set renamed. */
        boolean referencedBy(ClassNode n) {
            for (MethodNode m : n.methods) {
                if (m.instructions == null) continue;
                for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (insn instanceof MethodInsnNode call && inherits(call.owner, call.name, call.desc)) return true;
                    if (insn instanceof InvokeDynamicInsnNode indy) {
                        for (Object arg : indy.bsmArgs) if (arg instanceof Handle h && inherits(h.getOwner(), h.getName(), h.getDesc())) return true;
                    }
                }
            }
            return false;
        }

        private Set<String> renamedOf(String cls, Set<String> seen) {
            if (cls == null || cls.startsWith("[") || gameType.test(cls) || cls.startsWith("java/") || !seen.add(cls)) return Set.of();
            Set<String> known = memo.get(cls);
            if (known != null) return known;
            Set<String> out = new HashSet<>();
            ClassNode own = nodes.get(cls);
            List<String> supers;
            if (own != null) {
                supers = Index.supers(own);
            } else {
                ClassInfo info = peers.apply(cls);
                if (info == null) {
                    memo.put(cls, Set.of());
                    return Set.of();
                }
                out.addAll(info.selfCallRenamed);
                for (String sig : info.selfCallRenamed) names.add(sig.substring(0, sig.indexOf('(')));
                supers = new ArrayList<>();
                if (info.superName != null) supers.add(info.superName);
                supers.addAll(info.interfaces);
            }
            for (String s : supers) out.addAll(renamedOf(s, seen));
            Set<String> result = out.isEmpty() ? Set.of() : out;
            memo.put(cls, result);
            return result;
        }
    }

    /** The class's constant pool may name an SRG method id (a cheap filter: an id is plain text in it). */
    private static boolean mentionsSrg(byte[] data) {
        // ids are "func_" (1.16) or "m_" (1.17+); both are short ASCII prefixes
        return contains(data, "func_") || contains(data, "m_");
    }

    private static boolean mentionsAnyName(byte[] data, Set<String> names) {
        for (String name : names) if (contains(data, name)) return true;
        return false;
    }

    private static boolean contains(byte[] data, String s) {
        byte[] b = s.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        outer:
        for (int i = 0; i <= data.length - b.length; i++) {
            for (int j = 0; j < b.length; j++) if (data[i + j] != b[j]) continue outer;
            return true;
        }
        return false;
    }

    /**
     * True when a type outside the jar may declare {@code name+desc} as an overridable method: a JDK type that has it, or any other type (a library,
     * unknown here) when {@code unknownMeansYes}. Descriptors naming a non-JDK type cannot be a JDK method.
     */
    static boolean jdkDeclares(String type, String name, String desc, boolean unknownMeansYes) {
        if (!type.startsWith("java/") && !type.startsWith("javax/")) return unknownMeansYes;
        for (Type t : Type.getArgumentTypes(desc)) if (!jdkType(t)) return false;
        if (!jdkType(Type.getReturnType(desc))) return false;
        try {
            Class<?> c = Class.forName(type.replace('/', '.'), false, ClassLoader.getPlatformClassLoader());
            for (Class<?> k = c; k != null; k = k.getSuperclass()) if (declares(k, name, desc)) return true;
            Deque<Class<?>> todo = new ArrayDeque<>(List.of(c.getInterfaces()));
            while (!todo.isEmpty()) {
                Class<?> i = todo.pop();
                if (declares(i, name, desc)) return true;
                todo.addAll(List.of(i.getInterfaces()));
            }
            return false;
        } catch (ClassNotFoundException | LinkageError e) {
            return unknownMeansYes;
        }
    }

    private static boolean declares(Class<?> c, String name, String desc) {
        for (var m : c.getDeclaredMethods()) {
            if (!m.getName().equals(name) || java.lang.reflect.Modifier.isPrivate(m.getModifiers()) || java.lang.reflect.Modifier.isStatic(m.getModifiers())) continue;
            if (Type.getMethodDescriptor(m).equals(desc)) return true;
        }
        return false;
    }

    private static boolean jdkType(Type t) {
        Type e = t.getSort() == Type.ARRAY ? t.getElementType() : t;
        if (e.getSort() != Type.OBJECT) return true;
        String n = e.getInternalName();
        return n.startsWith("java/") || n.startsWith("javax/");
    }

    /** The jar's class structure: supertypes, subclasses, declared methods. */
    private static final class Index {
        final Map<String, ClassNode> nodes;
        final Map<String, List<String>> subs = new HashMap<>();
        final Map<String, Set<String>> declared = new HashMap<>();

        Index(Map<String, ClassNode> nodes) {
            this.nodes = nodes;
            for (ClassNode n : nodes.values()) {
                Set<String> d = new HashSet<>();
                for (MethodNode m : n.methods) d.add(m.name + m.desc);
                declared.put(n.name, d);
                for (String s : supers(n)) subs.computeIfAbsent(s, k -> new ArrayList<>()).add(n.name);
            }
        }

        static List<String> supers(ClassNode n) {
            List<String> out = new ArrayList<>();
            if (n.superName != null) out.add(n.superName);
            out.addAll(n.interfaces);
            return out;
        }

        boolean isAbstract(String cls, String name, String desc) {
            ClassNode n = nodes.get(cls);
            if (n == null) return false;
            for (MethodNode m : n.methods) if (m.name.equals(name) && m.desc.equals(desc)) return (m.access & org.objectweb.asm.Opcodes.ACC_ABSTRACT) != 0;
            return false;
        }

        boolean declares(String cls, String name, String desc) {
            Set<String> d = declared.get(cls);
            return d != null && d.contains(name + desc);
        }

        /** The nearest jar class from {@code owner} up (super classes first, then interfaces) that declares the method, or null. */
        String declarer(String owner, String name, String desc) {
            for (String c = owner; c != null && nodes.containsKey(c); c = nodes.get(c).superName) if (declares(c, name, desc)) return c;
            Deque<String> todo = new ArrayDeque<>();
            Set<String> seen = new HashSet<>();
            todo.add(owner);
            while (!todo.isEmpty()) {
                String c = todo.pop();
                if (!seen.add(c) || !nodes.containsKey(c)) continue;
                if (declares(c, name, desc)) return c;
                todo.addAll(supers(nodes.get(c)));
            }
            return null;
        }

        /**
         * The jar's declarations of the method that override or are overridden by {@code owner}'s: its jar ancestors that declare it, then every
         * jar subclass of those that declares it (through classes that do not, an override two levels down). A sibling that only shares a
         * super class which does not declare it is a method of its own and stays out.
         */
        Set<String> family(String owner, String name, String desc) {
            Set<String> tops = new LinkedHashSet<>();
            Deque<String> up = new ArrayDeque<>(List.of(owner));
            Set<String> seen = new HashSet<>();
            while (!up.isEmpty()) {
                String c = up.pop();
                if (!seen.add(c) || !nodes.containsKey(c)) continue;
                if (declares(c, name, desc)) tops.add(c);
                up.addAll(supers(nodes.get(c)));
            }
            Set<String> out = new LinkedHashSet<>(tops);
            Deque<String> down = new ArrayDeque<>(tops);
            seen.clear();
            while (!down.isEmpty()) {
                String c = down.pop();
                if (!seen.add(c)) continue;
                if (declares(c, name, desc)) out.add(c);
                down.addAll(subs.getOrDefault(c, List.of()));
            }
            return out;
        }

        /** The supertypes outside the jar that {@code cls} reaches (through jar classes). */
        Set<String> outsideAncestors(String cls) {
            Set<String> out = new LinkedHashSet<>();
            Deque<String> todo = new ArrayDeque<>(List.of(cls));
            Set<String> seen = new HashSet<>();
            while (!todo.isEmpty()) {
                String c = todo.pop();
                if (!seen.add(c)) continue;
                ClassNode n = nodes.get(c);
                if (n == null) {
                    out.add(c);
                    continue;
                }
                todo.addAll(supers(n));
            }
            return out;
        }
    }
}
