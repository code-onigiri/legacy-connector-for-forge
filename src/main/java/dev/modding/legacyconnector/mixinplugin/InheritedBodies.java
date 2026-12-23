package dev.modding.legacyconnector.mixinplugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.LocalVariableNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Copies of inherited method bodies for translated mixins (loader: {@code Mixin1201.inheritedOverrides}, marker {@link #DESC}). A 1.16-1.20 mod hooks a
 * call or a constant inside a method its target class declared then (1.16 {@code BoatEntity.attackEntityFrom}); 1.21.1's class only inherits the method
 * ({@code VehicleEntity.hurt}), and Mixin injects only into methods a class declares. Before Mixin applies anything to the class, the generated mixin's
 * marker asks for each such method: the class gets a copy of the body it inherits (the nearest class above that declares it), so it behaves as before and
 * the body's own calls are there for the mod's injection. The copy is refused, with a log line, where it would not run the same from the subclass: a
 * private or other-package package-private member, a super or private call ({@code invokespecial}), a lambda of the class above (its synthetic method is
 * private there), or a class above that cannot be read.
 */
public final class InheritedBodies {
    /** The loader's marker on the generated mixin (values: name+desc of each method). */
    public static final String DESC = "Ldev/modding/legacyconnector/mixinplugin/InheritedBodies;";

    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

    private InheritedBodies() {}

    /** Adds to {@code target} the inherited bodies {@code mixin}'s marker asks for; {@code classes} reads a class by internal name (null when it cannot). */
    public static int apply(ClassNode target, ClassNode mixin, Function<String, ClassNode> classes) {
        List<String> wanted = wanted(mixin);
        int added = 0;
        for (String md : wanted) {
            int paren = md.indexOf('(');
            if (paren <= 0) continue;
            String name = md.substring(0, paren), desc = md.substring(paren);
            if (find(target, name, desc) != null) continue;
            String from = null;
            MethodNode body = null;
            String refusal = null;
            for (String c = target.superName; c != null && !c.equals("java/lang/Object"); ) {
                ClassNode cn = classes.apply(c);
                if (cn == null) {
                    refusal = "cannot read " + c;
                    break;
                }
                MethodNode m = find(cn, name, desc);
                if (m != null) {
                    from = c;
                    body = m;
                    break;
                }
                c = cn.superName;
            }
            if (refusal == null && body == null) refusal = "no class above declares it";
            if (refusal == null && (body.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE | Opcodes.ACC_STATIC | Opcodes.ACC_FINAL | Opcodes.ACC_PRIVATE)) != 0)
                refusal = from + " declares it abstract, native, static, final or private";
            if (refusal == null) refusal = refusal(target.name, body, classes);
            if (refusal != null) {
                if (LOGGED.add(target.name + "." + md))
                    System.out.println("[LegacyConnector] no copy of the inherited " + md + " in " + target.name.replace('/', '.') + " for a translated mixin's"
                            + " injection inside it: " + refusal + "; that injection finds nothing");
                continue;
            }
            MethodNode copy = new MethodNode(body.access & ~(Opcodes.ACC_SYNTHETIC | Opcodes.ACC_BRIDGE), name, desc, body.signature,
                    body.exceptions == null ? null : body.exceptions.toArray(new String[0]));
            body.accept(copy);
            // `this` is the subclass now: the frames and the local table that name the class above for it
            for (AbstractInsnNode in : copy.instructions) {
                if (in instanceof FrameNode f && (f.type == Opcodes.F_NEW || f.type == Opcodes.F_FULL) && f.local != null && !f.local.isEmpty()
                        && from.equals(f.local.get(0))) f.local.set(0, target.name);
            }
            if (copy.localVariables != null)
                for (LocalVariableNode lv : copy.localVariables) if (lv.index == 0 && ("L" + from + ";").equals(lv.desc)) lv.desc = "L" + target.name + ";";
            target.methods.add(copy);
            added++;
            if (LOGGED.add(target.name + "." + md))
                System.out.println("[LegacyConnector] copied the inherited " + md + " of " + from.replace('/', '.') + " into " + target.name.replace('/', '.')
                        + " for a translated mixin's injection inside it");
        }
        return added;
    }

    /** A class as Mixin's bytecode provider reads it, or null. */
    public static ClassNode readClass(String internalName) {
        try {
            return org.spongepowered.asm.service.MixinService.getService().getBytecodeProvider().getClassNode(internalName);
        } catch (Throwable t) {
            return null;
        }
    }

    /** The methods {@code mixin}'s marker names, empty without one. */
    static List<String> wanted(ClassNode mixin) {
        List<String> out = new ArrayList<>();
        if (mixin == null || mixin.invisibleAnnotations == null) return out;
        for (AnnotationNode a : mixin.invisibleAnnotations) {
            if (!DESC.equals(a.desc) || a.values == null) continue;
            for (int i = 0; i + 1 < a.values.size(); i += 2)
                if ("value".equals(a.values.get(i)) && a.values.get(i + 1) instanceof List<?> l) for (Object o : l) if (o instanceof String s) out.add(s);
        }
        return out;
    }

    /** Why the body of a class above cannot run as a method of {@code target}, or null. */
    static String refusal(String target, MethodNode body, Function<String, ClassNode> classes) {
        for (AbstractInsnNode in : body.instructions) {
            if (in instanceof MethodInsnNode mi) {
                if (mi.getOpcode() == Opcodes.INVOKESPECIAL && !"<init>".equals(mi.name)) return "it makes a super or private call (" + mi.owner + "." + mi.name + ")";
                String why = access(target, mi.owner, mi.name, mi.desc, true, classes);
                if (why != null) return why;
            } else if (in instanceof FieldInsnNode fi) {
                String why = access(target, fi.owner, fi.name, fi.desc, false, classes);
                if (why != null) return why;
            } else if (in instanceof InvokeDynamicInsnNode indy) {
                for (Object arg : indy.bsmArgs) {
                    if (!(arg instanceof Handle h)) continue;
                    boolean method = h.getTag() >= Opcodes.H_INVOKEVIRTUAL;
                    String why = access(target, h.getOwner(), h.getName(), h.getDesc(), method, classes);
                    if (why != null) return "a lambda or method reference: " + why;
                }
            }
        }
        return null;
    }

    /** Why {@code target} cannot reach the member, or null: private, or package-private in another package (searched from {@code owner} upwards). */
    private static String access(String target, String owner, String name, String desc, boolean method, Function<String, ClassNode> classes) {
        if (owner.startsWith("[") || owner.startsWith("java/")) return null; // the platform's members used by Minecraft's code are public or protected
        for (String c = owner; c != null; ) {
            ClassNode cn = classes.apply(c);
            if (cn == null) return "cannot read " + c;
            int access = -1;
            if (method) {
                MethodNode m = find(cn, name, desc);
                if (m != null) access = m.access;
            } else if (cn.fields != null) {
                for (FieldNode f : cn.fields) if (f.name.equals(name) && f.desc.equals(desc)) access = f.access;
            }
            if (access >= 0) {
                if ((access & Opcodes.ACC_PRIVATE) != 0) return c + "." + name + " is private";
                if ((access & (Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED)) == 0 && !packageOf(c).equals(packageOf(target)))
                    return c + "." + name + " is package-private to another package";
                return null;
            }
            // inherited: from the superclass, else (a default method, an interface constant) the member is public
            if (cn.superName == null || cn.superName.startsWith("java/")) return null;
            c = cn.superName;
        }
        return null;
    }

    private static String packageOf(String internalName) {
        int slash = internalName.lastIndexOf('/');
        return slash < 0 ? "" : internalName.substring(0, slash);
    }

    private static MethodNode find(ClassNode c, String name, String desc) {
        if (c.methods != null) for (MethodNode m : c.methods) if (m.name.equals(name) && m.desc.equals(desc)) return m;
        return null;
    }
}
