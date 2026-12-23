package dev.modding.legacyconnector.loader.transform;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.ClassNode;

/**
 * Calls of Minecraft 1.7.2 libraries that 1.7.6 changed (see {@code docs/wiki/Legacy-1.7.2.md}), for jars whose source version is 1.7.2. Members of the Minecraft
 * and Forge classes that 1.7.10 removed live on the 1.7.10 shim instead; this covers authlib, which is not shim code:
 * {@code new GameProfile(String id, String name)} became {@code (UUID, String)}. The string id is converted in place on the stack (both operands are single
 * slot references, so a swap brings the id on top, the helper converts it and a second swap restores the order).
 */
public final class Mc172Calls {
    static final String PROFILE = "com/mojang/authlib/GameProfile";
    static final String HELPER = "dev/modding/legacyconnector/v1_7_10/bridge/Compat172";
    static final String OLD_CTOR = "(Ljava/lang/String;Ljava/lang/String;)V";
    static final String NEW_CTOR = "(Ljava/util/UUID;Ljava/lang/String;)V";

    private Mc172Calls() {}

    /** Number of calls rewritten in {@code node}. */
    public static int apply(ClassNode node) {
        int n = 0;
        for (MethodNode method : node.methods) {
            int before = n;
            for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (!(insn instanceof MethodInsnNode m) || m.getOpcode() != Opcodes.INVOKESPECIAL) continue;
                if (!m.owner.equals(PROFILE) || !m.name.equals("<init>") || !m.desc.equals(OLD_CTOR)) continue;
                // stack: ..., id, name  ->  ..., uuid, name
                // the helper wants both the id and the name: duplicate the pair through swaps
                method.instructions.insertBefore(m, new InsnNode(Opcodes.DUP2)); // id name id name
                method.instructions.insertBefore(m, new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "profileId", "(Ljava/lang/String;Ljava/lang/String;)Ljava/util/UUID;", false)); // id name uuid
                method.instructions.insertBefore(m, new InsnNode(Opcodes.DUP_X2)); // uuid id name uuid
                method.instructions.insertBefore(m, new InsnNode(Opcodes.POP)); // uuid id name
                method.instructions.insertBefore(m, new InsnNode(Opcodes.SWAP)); // uuid name id
                method.instructions.insertBefore(m, new InsnNode(Opcodes.POP)); // uuid name
                m.desc = NEW_CTOR;
                n++;
            }
            if (n > before) method.maxStack += 2; // the duplicated pair on top of whatever is below the constructor's arguments
        }
        return n;
    }
}
