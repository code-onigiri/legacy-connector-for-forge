package dev.modding.legacyconnector.loader.transform;

import dev.modding.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Forge 1.7.10's {@code Block.getDrops(World, x, y, z, metadata, fortune)} is called once the block is gone (the harvest runs after the
 * removal), so a block that asks the world for the metadata of its own position there reads the air's 0 instead of the broken block's. The
 * call is replaced by the {@code metadata} parameter: the same value whenever the block is still there (callers pass the metadata they read),
 * and the meant one when it is not. Matched only as the exact run {@code world.getBlockMetadata(x, y, z)} over the method's own unmodified
 * parameters.
 */
public final class DropsMetaParameter {
    private DropsMetaParameter() {}

    public static int apply(ClassNode node, LegacyVersion version) {
        if (version.family() != LegacyVersion.V1_7_10 || (node.access & Opcodes.ACC_INTERFACE) != 0) return 0;
        String world = version.linkPrefix() + "net/minecraft/world/World";
        String desc = "(L" + world + ";IIIII)Ljava/util/ArrayList;";
        int n = 0;
        for (MethodNode m : node.methods) {
            if (!m.name.equals("getDrops") || !m.desc.equals(desc) || (m.access & Opcodes.ACC_STATIC) != 0 || m.instructions == null) continue;
            if (writes(m, 1) || writes(m, 2) || writes(m, 3) || writes(m, 4) || writes(m, 5)) continue;
            for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (!isLoad(insn, Opcodes.ALOAD, 1)) continue;
                AbstractInsnNode x = next(insn), y = next(x), z = next(y), call = next(z);
                if (!isLoad(x, Opcodes.ILOAD, 2) || !isLoad(y, Opcodes.ILOAD, 3) || !isLoad(z, Opcodes.ILOAD, 4)) continue;
                if (!(call instanceof MethodInsnNode mi) || mi.getOpcode() != Opcodes.INVOKEVIRTUAL || !mi.owner.equals(world)
                        || !mi.name.equals("getBlockMetadata") || !mi.desc.equals("(III)I")) continue;
                VarInsnNode meta = new VarInsnNode(Opcodes.ILOAD, 5);
                m.instructions.insert(call, meta);
                m.instructions.remove(insn);
                m.instructions.remove(x);
                m.instructions.remove(y);
                m.instructions.remove(z);
                m.instructions.remove(call);
                insn = meta;
                n++;
            }
        }
        return n;
    }

    private static AbstractInsnNode next(AbstractInsnNode insn) {
        AbstractInsnNode n = insn == null ? null : insn.getNext();
        while (n != null && n.getOpcode() < 0) n = n.getNext(); // labels, line numbers, frames
        return n;
    }

    private static boolean isLoad(AbstractInsnNode insn, int opcode, int slot) {
        return insn instanceof VarInsnNode v && v.getOpcode() == opcode && v.var == slot;
    }

    private static boolean writes(MethodNode m, int slot) {
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof VarInsnNode v && v.var == slot && v.getOpcode() >= Opcodes.ISTORE && v.getOpcode() <= Opcodes.ASTORE) return true;
            if (insn instanceof IincInsnNode i && i.var == slot) return true;
        }
        return false;
    }
}
