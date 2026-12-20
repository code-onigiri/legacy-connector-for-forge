package dev.modding.legacyconnector.loader.transform;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;

/**
 * Rewrites the class names in a translated Kotlin class's {@code @kotlin.Metadata} string table ({@code d2}) to the relocated ones.
 * kotlin-reflect builds a class's supertypes and member signatures from that table, not from the class file: unchanged it names
 * {@code net/minecraftforge/fml/common/network/simpleimpl/IMessage}, which no longer exists, and fails with "Incomplete hierarchy for
 * class ..., unresolved classes [...]".
 *
 * <p>The table holds internal names ({@code a/b/C}, nested classes as {@code a/b/C.D} or {@code a/b/C$D}), type descriptors and method
 * descriptors next to plain identifiers; only the first three are mapped (plain identifiers carry no package and are left alone).</p>
 */
public final class KotlinMetadataRelocator {
    private static final String METADATA = "Lkotlin/Metadata;";

    private KotlinMetadataRelocator() {}

    /** @param relocate legacy internal class name to the name the class has after translation; returns the number of strings changed */
    public static int apply(ClassNode node, UnaryOperator<String> relocate) {
        int changed = 0;
        for (List<AnnotationNode> list : List.of(node.visibleAnnotations == null ? List.<AnnotationNode>of() : node.visibleAnnotations,
                node.invisibleAnnotations == null ? List.<AnnotationNode>of() : node.invisibleAnnotations)) {
            for (AnnotationNode a : list) {
                if (!METADATA.equals(a.desc) || a.values == null) continue;
                for (int i = 0; i + 1 < a.values.size(); i += 2) {
                    if (!"d2".equals(a.values.get(i)) || !(a.values.get(i + 1) instanceof List<?> strings)) continue;
                    List<Object> out = new ArrayList<>(strings.size());
                    for (Object o : strings) {
                        Object mapped = o instanceof String s ? map(s, relocate) : o;
                        if (mapped != o && !mapped.equals(o)) changed++;
                        out.add(mapped);
                    }
                    a.values.set(i + 1, out);
                }
            }
        }
        return changed;
    }

    static String map(String s, UnaryOperator<String> relocate) {
        if (s.isEmpty() || s.indexOf('/') < 0 || !plain(s)) return s;
        char c = s.charAt(0);
        try {
            if (c == '(') return mapMethodDesc(s, relocate);
            if (c == 'L' && s.endsWith(";")) return mapType(Type.getType(s), relocate).getDescriptor();
            if (c == '[') return mapType(Type.getType(s), relocate).getDescriptor();
        } catch (RuntimeException e) {
            return s;
        }
        return mapName(s, relocate);
    }

    /** An internal name; Kotlin's class ids write nested classes with '.', which the relocation (on JVM names) sees as '$'. */
    private static String mapName(String name, UnaryOperator<String> relocate) {
        int slash = name.lastIndexOf('/');
        boolean dotted = name.indexOf('.', slash + 1) >= 0;
        String jvm = dotted ? name.substring(0, slash + 1) + name.substring(slash + 1).replace('.', '$') : name;
        String mapped = relocate.apply(jvm);
        if (mapped == null || mapped.equals(jvm)) return name;
        if (!dotted) return mapped;
        int at = mapped.lastIndexOf('/');
        return mapped.substring(0, at + 1) + mapped.substring(at + 1).replace('$', '.');
    }

    private static String mapMethodDesc(String desc, UnaryOperator<String> relocate) {
        Type m = Type.getMethodType(desc);
        Type[] args = m.getArgumentTypes();
        for (int i = 0; i < args.length; i++) args[i] = mapType(args[i], relocate);
        return Type.getMethodDescriptor(mapType(m.getReturnType(), relocate), args);
    }

    private static Type mapType(Type t, UnaryOperator<String> relocate) {
        if (t.getSort() == Type.ARRAY) {
            Type element = mapType(t.getElementType(), relocate);
            return Type.getType("[".repeat(t.getDimensions()) + element.getDescriptor());
        }
        if (t.getSort() != Type.OBJECT) return t;
        String mapped = relocate.apply(t.getInternalName());
        return mapped == null ? t : Type.getObjectType(mapped);
    }

    /** Only names and descriptors: no spaces or other text. */
    private static boolean plain(String s) {
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (!(Character.isJavaIdentifierPart(ch) || ch == '/' || ch == '.' || ch == ';' || ch == '(' || ch == ')' || ch == '[' || ch == '<' || ch == '>'))
                return false;
        }
        return true;
    }
}
