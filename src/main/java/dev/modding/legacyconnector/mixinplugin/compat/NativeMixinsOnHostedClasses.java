package dev.modding.legacyconnector.mixinplugin.compat;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Mod-specific exceptions to {@code LegacyMixinPlugin}'s rule that keeps native mixins off classes of translated jars (the rule stops a modern port's
 * mixin from landing on a legacy mod that shares its class names). Each entry is one native mixin class and the one hosted class it may apply to.
 *
 * <p>Iris + Immersive Engineering: Iris's {@code MixinVBOIE} overwrites {@code IEGLShaders.getVboShader()} so that under a shader pack IE's vertex
 * buffers (windmill, watermill, bucket wheel) draw with Iris's program for them; IE 1.21.1 relies on it. Hosted IE 1.18 to 1.20.1 has the same
 * class, field and method, but the rule skipped the mixin, so the buffers drew with IE's own shader, which writes nothing a pack shows: the windmill
 * was invisible under any pack. Allowed only while every member the mixin shadows or overwrites exists on the hosted class with the same descriptor and
 * staticness, so a version of either mod that changes shape falls back to the rule.
 *
 * <p>Kept out of the generic rule on purpose: a blanket "same shape is enough" would reopen the name clash for every native mod.
 */
public final class NativeMixinsOnHostedClasses {
    private NativeMixinsOnHostedClasses() {}

    /** Native mixin class (binary name) to the hosted class (internal name) it may apply to. */
    static final Map<String, Set<String>> ALLOWED = Map.of(
            "net.irisshaders.iris.mixin.forge.MixinVBOIE", Set.of("blusunrize/immersiveengineering/client/utils/IEGLShaders"));

    private static final String SHADOW = "Lorg/spongepowered/asm/mixin/Shadow;";
    private static final String OVERWRITE = "Lorg/spongepowered/asm/mixin/Overwrite;";

    /** The native mixin may apply to the hosted class: it is listed for it and the class has every member it shadows or overwrites. */
    public static boolean allowed(String mixinClass, ClassNode mixin, String target, ClassNode targetNode) {
        Set<String> targets = ALLOWED.get(mixinClass);
        if (targets == null || !targets.contains(target) || mixin == null || targetNode == null) return false;
        for (FieldNode f : mixin.fields) {
            if (!marked(f.visibleAnnotations, f.invisibleAnnotations, SHADOW)) continue;
            if (targetNode.fields.stream().noneMatch(t -> t.name.equals(f.name) && t.desc.equals(f.desc) && isStatic(t.access) == isStatic(f.access))) {
                return false;
            }
        }
        for (MethodNode m : mixin.methods) {
            if (!marked(m.visibleAnnotations, m.invisibleAnnotations, SHADOW) && !marked(m.visibleAnnotations, m.invisibleAnnotations, OVERWRITE)) continue;
            if (targetNode.methods.stream().noneMatch(t -> t.name.equals(m.name) && t.desc.equals(m.desc) && isStatic(t.access) == isStatic(m.access))) {
                return false;
            }
        }
        return true;
    }

    private static boolean marked(List<AnnotationNode> visible, List<AnnotationNode> invisible, String desc) {
        return has(visible, desc) || has(invisible, desc);
    }

    private static boolean has(List<AnnotationNode> annotations, String desc) {
        if (annotations == null) return false;
        for (AnnotationNode a : annotations) if (desc.equals(a.desc)) return true;
        return false;
    }

    private static boolean isStatic(int access) {
        return (access & org.objectweb.asm.Opcodes.ACC_STATIC) != 0;
    }
}
