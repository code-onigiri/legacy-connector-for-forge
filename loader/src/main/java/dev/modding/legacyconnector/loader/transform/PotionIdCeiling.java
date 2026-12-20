package dev.modding.legacyconnector.loader.transform;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * 1.7.10 synced potion ids as a signed byte, so mods guard their id allocation against 128 ({@code if (id > 127) warn},
 * {@code id < 128}). The layer has no such limit below 256: effects travel as modern registry entries and saved effects read the id
 * unsigned. In a method that reads {@code Potion.potionTypes}, an int compare against 127 or 128 is raised to 255 or 256, so those
 * mods neither warn about nor refuse slots the layer handles.
 */
public final class PotionIdCeiling {
    private PotionIdCeiling() {}

    public static int apply(ClassNode node, String linkPrefix) {
        String potion = linkPrefix + "net/minecraft/potion/Potion";
        int changed = 0;
        for (MethodNode m : node.methods) {
            if (m.instructions == null || !readsPotionTypes(m, potion)) continue;
            for (AbstractInsnNode i : m.instructions.toArray()) {
                if (!(i instanceof IntInsnNode c) || (c.getOpcode() != Opcodes.BIPUSH && c.getOpcode() != Opcodes.SIPUSH)) continue;
                if (c.operand != 127 && c.operand != 128) continue;
                AbstractInsnNode next = c.getNext();
                while (next != null && next.getOpcode() < 0) next = next.getNext();
                if (next == null || next.getOpcode() < Opcodes.IF_ICMPEQ || next.getOpcode() > Opcodes.IF_ICMPLE) continue;
                m.instructions.set(c, new IntInsnNode(Opcodes.SIPUSH, c.operand + 128));
                changed++;
            }
        }
        return changed;
    }

    private static boolean readsPotionTypes(MethodNode m, String potion) {
        for (AbstractInsnNode i : m.instructions) {
            if (i instanceof FieldInsnNode f && f.getOpcode() == Opcodes.GETSTATIC && f.owner.equals(potion)
                    && (f.name.equals("potionTypes") || f.name.equals("field_76425_a"))) return true;
        }
        return false;
    }
}
