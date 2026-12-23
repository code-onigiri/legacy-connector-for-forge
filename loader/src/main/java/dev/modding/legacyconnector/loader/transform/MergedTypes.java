package dev.modding.legacyconnector.loader.transform;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Two types of an old API that a later version merged (Forge 1.8's {@code IFlexibleBakedModel} and {@code IPerspectiveAwareModel}, both
 * {@code IBakedModel} since) leave a class that implements both with the same interface twice, and the covariant bridge method javac wrote for one of
 * them with the name and descriptor of the declared one. The JVM refuses either. The interface is listed once, the synthetic copy of the method is
 * dropped.
 */
final class MergedTypes {
    private MergedTypes() {}

    /** @return the number of interface entries and methods removed */
    static int apply(ClassNode node) {
        int n = 0;
        if (node.interfaces != null && node.interfaces.size() > 1) {
            List<String> once = List.copyOf(new LinkedHashSet<>(node.interfaces));
            n = node.interfaces.size() - once.size();
            if (n > 0) node.interfaces = new java.util.ArrayList<>(once);
        }
        Set<String> declared = new HashSet<>();
        Set<String> twice = new HashSet<>();
        for (MethodNode m : node.methods) if (!declared.add(m.name + m.desc)) twice.add(m.name + m.desc);
        if (twice.isEmpty()) return n;
        for (var it = node.methods.iterator(); it.hasNext(); ) {
            MethodNode m = it.next();
            if ((m.access & Opcodes.ACC_BRIDGE) == 0 || !twice.contains(m.name + m.desc)) continue;
            // several bridges and no declared method cannot come from javac; keep the last of them then
            long left = node.methods.stream().filter(o -> o.name.equals(m.name) && o.desc.equals(m.desc)).count();
            if (left < 2) continue;
            it.remove();
            n++;
        }
        return n;
    }
}
