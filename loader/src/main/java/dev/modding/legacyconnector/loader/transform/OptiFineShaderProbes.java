package dev.modding.legacyconnector.loader.transform;

import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * A legacy mod's "are OptiFine shaders on?" probe goes to the layer, which answers it from Iris ({@code compat/OptiFineShaderProbe} at run time):
 * "present" only while Iris has a shader pack on. Keyed on the probe's constants, in any legacy class (never on the mod):
 * <ul>
 *   <li>a class naming {@code net.optifine.shaders.Shaders} or {@code optifine.OptiFineClassTransformer}, or naming {@code net.optifine.Config} and
 *       {@code isShaders}: its {@code Class.forName} calls go to the probe, which answers those names with a stand-in holding only the member the
 *       probe reads, and looks every other name up as before;</li>
 *   <li>a class naming the package {@code net.optifine} (or {@code net.optifine.shaders}): its {@code Package.getPackage} and
 *       {@code ClassLoader.getDefinedPackage} calls go to the probe;</li>
 *   <li>a class naming OptiFine's shader settings file ({@code optionsshaders.txt}): the name becomes a file the layer writes with Iris's state.</li>
 * </ul>
 * A class that only checks whether {@code net.optifine.Config} exists means "OptiFine installed" and keeps its plain lookup (absent).
 */
final class OptiFineShaderProbes {
    static final String PROBE = "dev/modding/legacyconnector/compat/OptiFineShaderProbe";
    private static final String LAYER_FOR_NAME_OWNER = "legacyconnector/v1_20_1/Early1201";
    private static final String SETTINGS = "optionsshaders.txt";
    private static final String FOR_NAME = "(Ljava/lang/String;)Ljava/lang/Class;";
    private static final String FOR_NAME_LOADER = "(Ljava/lang/String;ZLjava/lang/ClassLoader;)Ljava/lang/Class;";
    private static final Set<String> PACKAGES = Set.of("net.optifine", "net.optifine.shaders");

    private OptiFineShaderProbes() {}

    static int apply(ClassNode node) {
        boolean shaders = false, config = false, isShaders = false, pkg = false, settings = false;
        for (MethodNode m : node.methods) {
            if (m.instructions == null) continue;
            for (AbstractInsnNode insn : m.instructions) {
                if (insn instanceof LdcInsnNode ldc && ldc.cst instanceof String s) {
                    shaders |= s.equals("net.optifine.shaders.Shaders") || s.equals("optifine.OptiFineClassTransformer");
                    config |= s.equals("net.optifine.Config");
                    isShaders |= s.equals("isShaders");
                    pkg |= PACKAGES.contains(s);
                    settings |= s.equals(SETTINGS);
                }
            }
        }
        boolean configProbe = config && isShaders;
        boolean classes = shaders || configProbe;
        if (!classes && !pkg && !settings) return 0;
        Type self = Type.getObjectType(node.name);
        int n = 0;
        for (MethodNode m : node.methods) {
            if (m.instructions == null) continue;
            for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof MethodInsnNode call) {
                    String to = null, desc = null;
                    if (classes && call.getOpcode() == Opcodes.INVOKESTATIC && call.name.equals("forName") && call.owner.equals("java/lang/Class")
                            && call.desc.equals(FOR_NAME)) {
                        to = "forName";
                        desc = "(Ljava/lang/String;Ljava/lang/Class;Z)Ljava/lang/Class;";
                    } else if (classes && call.getOpcode() == Opcodes.INVOKESTATIC && call.name.equals("forName") && call.owner.equals("java/lang/Class")
                            && call.desc.equals(FOR_NAME_LOADER)) {
                        to = "forName";
                        desc = "(Ljava/lang/String;ZLjava/lang/ClassLoader;Ljava/lang/Class;Z)Ljava/lang/Class;";
                    } else if (classes && call.getOpcode() == Opcodes.INVOKESTATIC && call.name.equals("classForName")
                            && call.owner.equals(LAYER_FOR_NAME_OWNER) && call.desc.equals(FOR_NAME)) {
                        // Class.forName the translation had already sent to the layer's own lookup
                        to = "layerForName";
                        desc = "(Ljava/lang/String;Ljava/lang/Class;Z)Ljava/lang/Class;";
                    }
                    if (to != null) {
                        InsnList extra = new InsnList();
                        extra.add(new LdcInsnNode(self));
                        extra.add(new InsnNode(configProbe ? Opcodes.ICONST_1 : Opcodes.ICONST_0));
                        m.instructions.insertBefore(call, extra);
                        redirect(call, to, desc);
                        n++;
                    } else if (pkg && call.getOpcode() == Opcodes.INVOKESTATIC && call.owner.equals("java/lang/Package") && call.name.equals("getPackage")
                            && call.desc.equals("(Ljava/lang/String;)Ljava/lang/Package;")) {
                        m.instructions.insertBefore(call, new LdcInsnNode(self));
                        redirect(call, "getPackage", "(Ljava/lang/String;Ljava/lang/Class;)Ljava/lang/Package;");
                        n++;
                    } else if (pkg && call.getOpcode() == Opcodes.INVOKEVIRTUAL && call.owner.equals("java/lang/ClassLoader")
                            && call.name.equals("getDefinedPackage") && call.desc.equals("(Ljava/lang/String;)Ljava/lang/Package;")) {
                        m.instructions.insertBefore(call, new LdcInsnNode(self));
                        redirect(call, "getDefinedPackage", "(Ljava/lang/ClassLoader;Ljava/lang/String;Ljava/lang/Class;)Ljava/lang/Package;");
                        n++;
                    }
                } else if (settings && insn instanceof LdcInsnNode ldc && SETTINGS.equals(ldc.cst)) {
                    InsnList file = new InsnList();
                    file.add(new LdcInsnNode(self));
                    MethodInsnNode get = new MethodInsnNode(Opcodes.INVOKESTATIC, PROBE, "optionsShadersFile", "(Ljava/lang/Class;)Ljava/lang/String;", false);
                    file.add(get);
                    m.instructions.insertBefore(ldc, file);
                    m.instructions.remove(ldc);
                    insn = get;
                    n++;
                }
            }
        }
        return n;
    }

    private static void redirect(MethodInsnNode call, String name, String desc) {
        call.setOpcode(Opcodes.INVOKESTATIC);
        call.owner = PROBE;
        call.name = name;
        call.desc = desc;
        call.itf = false;
    }
}
