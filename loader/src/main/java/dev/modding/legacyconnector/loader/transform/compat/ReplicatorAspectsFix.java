package dev.modding.legacyconnector.loader.transform.compat;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

/**
 * MOD-SPECIFIC FIX (Thaumic Exploration), kept isolated so it is easy to remove. Its replicator reads the aspects of every registered item of an
 * allowed kind; Thaumcraft answers null for one it knows no aspects of, and the whole NEI page failed on it. Such an item has an empty list.
 */
public final class ReplicatorAspectsFix {
    private static final String RECIPES = "flaxbeard/thaumicexploration/research/ReplicatorRecipes";
    private static final String MANAGER = "thaumcraft/common/lib/crafting/ThaumcraftCraftingManager", ASPECTS = "thaumcraft/api/aspects/AspectList";

    private ReplicatorAspectsFix() {}

    public static void apply(ClassNode node) {
        if (!node.name.equals(RECIPES)) return;
        for (MethodNode m : node.methods) {
            boolean changed = false;
            for (AbstractInsnNode insn : m.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode mi) || !mi.owner.equals(MANAGER) || !mi.name.equals("getObjectTags")) continue;
                InsnList code = new InsnList();
                code.add(new TypeInsnNode(Opcodes.NEW, ASPECTS));
                code.add(new InsnNode(Opcodes.DUP));
                code.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, ASPECTS, "<init>", "()V", false));
                code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "java/util/Objects", "requireNonNullElse",
                        "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;", false));
                code.add(new TypeInsnNode(Opcodes.CHECKCAST, ASPECTS));
                m.instructions.insert(insn, code);
                changed = true;
            }
            if (changed) m.maxStack += 2;
        }
    }
}
