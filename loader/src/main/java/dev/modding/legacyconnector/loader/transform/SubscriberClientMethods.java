package dev.modding.legacyconnector.loader.transform;

import java.util.ArrayList;
import java.util.List;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * NeoForge's automatic event subscriber reads every declared method of an {@code @EventBusSubscriber} class ({@code getDeclaredMethods}), which loads the
 * classes their signatures name, private helpers included. Forge (1.18.2, 1.19.2) only looked at public methods, so a common subscriber class could keep a
 * private client helper ({@code registerFactory(ParticleType, ParticleEngine.SpriteParticleRegistration)}) next to its {@code @OnlyIn(CLIENT)} event
 * method. On a dedicated server that load fails and the mod is not constructed. Such methods (a signature naming a client-only class, in a subscriber
 * class not restricted to the client) are marked {@code @OnlyIn(CLIENT)}, so the server strips them, as it strips the event method that calls them.
 */
final class SubscriberClientMethods {
    static final String SUBSCRIBER = "Lnet/minecraftforge/fml/common/Mod$EventBusSubscriber;";
    static final String ONLY_IN = "Lnet/minecraftforge/api/distmarker/OnlyIn;";
    static final String DIST = "Lnet/minecraftforge/api/distmarker/Dist;";

    private SubscriberClientMethods() {}

    /** Returns the number of methods marked. */
    static int apply(ClassNode node) {
        AnnotationNode subscriber = annotation(node.visibleAnnotations, SUBSCRIBER);
        if (subscriber == null || clientOnly(subscriber) || annotation(node.visibleAnnotations, ONLY_IN) != null) return 0;
        java.util.Set<MethodNode> marked = new java.util.HashSet<>();
        java.util.Set<MethodNode> onlyIn = new java.util.HashSet<>();
        for (MethodNode m : node.methods) {
            if (annotation(m.visibleAnnotations, ONLY_IN) != null) onlyIn.add(m);
            else if (namesClientClass(m.desc)) marked.add(m);
        }
        if (marked.isEmpty()) return 0;
        java.util.Map<MethodNode, java.util.Set<MethodNode>> users = users(node);
        // a private method only client-only code uses is client-only too (its lambdas and helpers go with it)
        boolean changed = true;
        while (changed) {
            changed = false;
            for (MethodNode m : node.methods) {
                if ((m.access & org.objectweb.asm.Opcodes.ACC_PRIVATE) == 0 || marked.contains(m) || onlyIn.contains(m)) continue;
                java.util.Set<MethodNode> u = users.get(m);
                if (u == null || u.isEmpty()) continue;
                boolean client = true;
                for (MethodNode x : u) if (!marked.contains(x) && !onlyIn.contains(x)) client = false;
                if (client && marked.add(m)) changed = true;
            }
        }
        // a method that code kept on the server still calls (or takes a handle of) stays: stripping it would break that code
        changed = true;
        while (changed) {
            changed = false;
            for (MethodNode m : new ArrayList<>(marked)) {
                java.util.Set<MethodNode> u = users.get(m);
                if (u == null) continue;
                for (MethodNode x : u) {
                    if (!marked.contains(x) && !onlyIn.contains(x)) {
                        marked.remove(m);
                        changed = true;
                        break;
                    }
                }
            }
        }
        for (MethodNode m : marked) {
            if (m.visibleAnnotations == null) m.visibleAnnotations = new ArrayList<>();
            AnnotationNode mark = new AnnotationNode(ONLY_IN);
            mark.visitEnum("value", DIST, "CLIENT");
            m.visibleAnnotations.add(mark);
        }
        return marked.size();
    }

    /** For each method of the class, the methods of the class that call it or take a handle of it. */
    private static java.util.Map<MethodNode, java.util.Set<MethodNode>> users(ClassNode node) {
        java.util.Map<MethodNode, java.util.Set<MethodNode>> users = new java.util.HashMap<>();
        for (MethodNode user : node.methods) {
            if (user.instructions == null) continue;
            for (org.objectweb.asm.tree.AbstractInsnNode in : user.instructions) {
                List<MethodNode> targets = new ArrayList<>();
                if (in instanceof org.objectweb.asm.tree.MethodInsnNode c && c.owner.equals(node.name)) targets.add(find(node, c.name, c.desc));
                else if (in instanceof org.objectweb.asm.tree.InvokeDynamicInsnNode d) {
                    for (Object a : d.bsmArgs) {
                        if (a instanceof org.objectweb.asm.Handle h && h.getOwner().equals(node.name)) targets.add(find(node, h.getName(), h.getDesc()));
                    }
                } else if (in instanceof org.objectweb.asm.tree.LdcInsnNode l && l.cst instanceof org.objectweb.asm.Handle h && h.getOwner().equals(node.name)) {
                    targets.add(find(node, h.getName(), h.getDesc()));
                }
                for (MethodNode t : targets) if (t != null && t != user) users.computeIfAbsent(t, k -> new java.util.HashSet<>()).add(user);
            }
        }
        return users;
    }

    private static MethodNode find(ClassNode node, String name, String desc) {
        for (MethodNode m : node.methods) if (m.name.equals(name) && m.desc.equals(desc)) return m;
        return null;
    }

    /** A class Forge marks client-only (its dist cleaner refuses it on a server). */
    static boolean clientClass(String internalName) {
        return internalName.startsWith("net/minecraft/client/") || internalName.startsWith("com/mojang/blaze3d/")
                || internalName.startsWith("net/minecraftforge/client/");
    }

    static boolean namesClientClass(String desc) {
        Type t = Type.getMethodType(desc);
        if (isClient(t.getReturnType())) return true;
        for (Type a : t.getArgumentTypes()) if (isClient(a)) return true;
        return false;
    }

    private static boolean isClient(Type t) {
        if (t.getSort() == Type.ARRAY) t = t.getElementType();
        return t.getSort() == Type.OBJECT && clientClass(t.getInternalName());
    }

    /** Whether the subscriber's {@code value} lists only the client. */
    private static boolean clientOnly(AnnotationNode subscriber) {
        if (subscriber.values == null) return false;
        for (int i = 0; i + 1 < subscriber.values.size(); i += 2) {
            if (!"value".equals(subscriber.values.get(i))) continue;
            if (subscriber.values.get(i + 1) instanceof List<?> dists) {
                return dists.size() == 1 && dists.get(0) instanceof String[] e && "CLIENT".equals(e[1]);
            }
        }
        return false;
    }

    private static AnnotationNode annotation(List<AnnotationNode> list, String desc) {
        if (list == null) return null;
        for (AnnotationNode a : list) if (a.desc.equals(desc)) return a;
        return null;
    }
}
