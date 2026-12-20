package dev.modding.legacyconnector.loader.transform;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Runtime dependency downloaders that libraries shade into the mods using them, turned off: they fetch Maven libraries into
 * LaunchWrapper's class path at coremod time, which the layer has no use for. The jars they add would load untranslated,
 * the libraries they list are the ones Minecraft 1.21.1 ships itself (fastutil, JOML, Brigadier, DataFixerUpper) or
 * back-ports for old Java, and a failure inside them aborts the coremod's static initializer and with it the whole mod.
 *
 * <ul>
 *   <li>FalsePattern's Deploader ({@code <shade prefix>/falsepattern/deploader/DeploaderStub}): {@code bootstrap(Z)V} unpacks
 *   and starts the deploader jar, {@code runDepLoader()V} downloads every dependency list it found; both become no-ops.</li>
 *   <li>ChickenBones' DepLoader ({@code [<shade prefix>/]codechicken/core/launch/DepLoader}, CodeChickenCore's and the copies mods shade,
 *   e.g. under {@code thaumcraft/}): the static {@code load()} and the setup hook {@code call()} run {@code DepLoadInst.load()}, which
 *   downloads the mod's listed dependencies (Baubles, ForgeMultipart, CodeChickenLib) from dead links and shows a dialog that stops the
 *   launch when that fails. All three return at once: the dependencies are bridged or must be installed like any mod.</li>
 * </ul>
 */
final class DependencyLoaderStubs {
    private DependencyLoaderStubs() {}

    /**
     * The same for a class read as bytes by the coremod class loader (the plugin classes run there before translation: CodeChickenCore's
     * constructor calls {@code DepLoader.load()}, which looked for its libraries, downloaded and could block on a dialog).
     */
    static byte[] applyToBytes(byte[] bytes) {
        try {
            org.objectweb.asm.ClassReader cr = new org.objectweb.asm.ClassReader(bytes);
            String n = cr.getClassName();
            if (!n.endsWith("codechicken/core/launch/DepLoader") && !n.endsWith("codechicken/core/launch/DepLoader$DepLoadInst")
                    && !n.endsWith("falsepattern/deploader/DeploaderStub")) return bytes;
            ClassNode node = new ClassNode();
            cr.accept(node, 0);
            if (apply(node) == 0) return bytes;
            org.objectweb.asm.ClassWriter cw = new org.objectweb.asm.ClassWriter(0);
            node.accept(cw);
            return cw.toByteArray();
        } catch (RuntimeException e) {
            return bytes;
        }
    }

    /** Number of downloader entry points emptied in this class. */
    static int apply(ClassNode node) {
        if (node.name.endsWith("codechicken/core/launch/DepLoader") || node.name.endsWith("codechicken/core/launch/DepLoader$DepLoadInst")) {
            return chickenBones(node);
        }
        if (!node.name.endsWith("falsepattern/deploader/DeploaderStub")) return 0;
        int n = 0;
        for (MethodNode m : node.methods) {
            boolean entry = (m.access & Opcodes.ACC_STATIC) != 0 && m.desc.endsWith(")V")
                    && (m.name.equals("bootstrap") || m.name.equals("runDepLoader"));
            if (!entry) continue;
            m.instructions = new InsnList();
            m.instructions.add(new InsnNode(Opcodes.RETURN));
            m.tryCatchBlocks.clear();
            m.localVariables = null;
            m.maxStack = 0;
            m.maxLocals = org.objectweb.asm.Type.getArgumentsAndReturnSizes(m.desc) >> 2;
            n++;
        }
        return n;
    }

    private static int chickenBones(ClassNode node) {
        int n = 0;
        for (MethodNode m : node.methods) {
            boolean stat = (m.access & Opcodes.ACC_STATIC) != 0;
            boolean load = m.name.equals("load") && m.desc.equals("()V");
            boolean call = !stat && m.name.equals("call") && m.desc.equals("()Ljava/lang/Void;");
            if (!load && !call) continue;
            if ((m.access & Opcodes.ACC_ABSTRACT) != 0) continue;
            m.instructions = new InsnList();
            if (call) m.instructions.add(new InsnNode(Opcodes.ACONST_NULL));
            m.instructions.add(new InsnNode(call ? Opcodes.ARETURN : Opcodes.RETURN));
            m.tryCatchBlocks.clear();
            m.localVariables = null;
            m.maxStack = call ? 1 : 0;
            m.maxLocals = stat ? 0 : 1;
            n++;
        }
        return n;
    }
}
