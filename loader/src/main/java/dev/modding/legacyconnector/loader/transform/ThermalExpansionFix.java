package dev.modding.legacyconnector.loader.transform;

import static org.objectweb.asm.Opcodes.*;

import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Thermal Expansion 4 (1.7.10). Keep CoFH's own tier defaults, proxy guards and packet decoding. */
final class ThermalExpansionFix {
    private static final String STACK = "legacyconnector/v1_7_10/net/minecraft/item/ItemStack";

    private ThermalExpansionFix() {}

    static void apply(ClassNode node) {
        switch (node.name) {
            case "cofh/thermalexpansion/block/cell/BlockCell" -> {
                for (var m : node.methods) if (m.name.equals("onBlockPlacedBy") && m.desc.endsWith("L" + STACK + ";)V")) initCell(m);
            }
            case "cofh/thermalexpansion/block/device/TileExtender" -> {
                for (var m : node.methods) if (m.name.equals("checkPollingAndNeighbor") && m.desc.equals("()Z")) fixProxy(m);
            }
            case "cofh/thermalexpansion/network/PacketTEBase" -> {
                for (var m : node.methods) if (m.name.equals("handlePacket")) guardRedstone(m);
            }
        }
    }

    // A modern item can be placed without ever running ItemBlockCell's tooltip initializer.
    private static void initCell(MethodNode m) {
        var ready = new LabelNode();
        var init = new InsnList();
        init.add(new VarInsnNode(ALOAD, 6));
        init.add(new MethodInsnNode(INVOKEVIRTUAL, STACK, "hasTagCompound", "()Z", false));
        init.add(new JumpInsnNode(IFNE, ready));
        init.add(new VarInsnNode(ALOAD, 6));
        init.add(new InsnNode(ICONST_0));
        init.add(new MethodInsnNode(INVOKESTATIC, "cofh/thermalexpansion/block/cell/ItemBlockCell", "setDefaultTag",
                "(L" + STACK + ";I)L" + STACK + ";", false));
        init.add(new InsnNode(POP));
        init.add(ready);
        init.add(new FrameNode(F_SAME, 0, null, 0, null));
        m.instructions.insert(init);
    }

    // Callers abort on true. TE 4.1.5 also returns true for a valid target. Invert only that final
    // ternary, not the early return that prevents recursion and client-side transfers.
    private static void fixProxy(MethodNode m) {
        for (var insn : m.instructions) {
            if (!(insn instanceof MethodInsnNode call) || !call.name.equals("isInvalid")) continue;
            if (!(call.getNext() instanceof JumpInsnNode invalid) || invalid.getOpcode() != IFNE) continue;
            var valid = invalid.getNext();
            var missing = invalid.label.getNext();
            while (missing != null && missing.getOpcode() < 0) missing = missing.getNext();
            if (valid.getOpcode() == ICONST_1 && missing != null && missing.getOpcode() == ICONST_0) {
                m.instructions.set(valid, new InsnNode(ICONST_0));
                m.instructions.set(missing, new InsnNode(ICONST_1));
                return;
            }
        }
    }

    // A power/control packet may arrive after the target was removed or replaced.
    private static void guardRedstone(MethodNode m) {
        for (var insn : m.instructions) {
            if (!(insn instanceof TypeInsnNode cast) || cast.getOpcode() != CHECKCAST || !cast.desc.equals("cofh/api/tileentity/IRedstoneControl")) continue;
            if (!(cast.getPrevious() instanceof MethodInsnNode get) || !get.name.equals("getTileEntity")) continue;
            var present = new LabelNode();
            var guard = new InsnList();
            guard.add(new InsnNode(DUP));
            guard.add(new TypeInsnNode(INSTANCEOF, cast.desc));
            guard.add(new JumpInsnNode(IFNE, present));
            guard.add(new InsnNode(POP));
            guard.add(new InsnNode(RETURN));
            guard.add(present);
            guard.add(new FrameNode(F_SAME1, 0, null, 1, new Object[] {"legacyconnector/v1_7_10/net/minecraft/tileentity/TileEntity"}));
            m.instructions.insertBefore(cast, guard);
        }
    }
}
