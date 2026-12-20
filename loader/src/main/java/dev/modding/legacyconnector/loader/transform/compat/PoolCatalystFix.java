package dev.modding.legacyconnector.loader.transform.compat;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * 1.7.10 Botania's mana pool knows two catalysts (alchemy, conjuration). A 1.12.2 add-on can give a recipe any block as catalyst: the pool asks
 * {@code compat.botania.BotaniaFills.poolMatches}, which also wants that block below the pool.
 */
public final class PoolCatalystFix {
    private static final String POOL = "vazkii/botania/common/block/tile/mana/TilePool", RECIPE = "vazkii/botania/api/recipe/RecipeManaInfusion";
    static final String FILLS = "dev/modding/legacyconnector/compat/botania/BotaniaFills";

    private PoolCatalystFix() {}

    public static void apply(ClassNode node) {
        if (!node.name.equals(POOL)) return;
        for (MethodNode m : node.methods) {
            if (!m.name.equals("collideEntityItem")) continue;
            boolean changed = false;
            for (AbstractInsnNode insn : m.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode mi) || !mi.owner.equals(RECIPE) || !mi.name.equals("matches") || !mi.desc.endsWith(")Z")) continue;
                InsnList code = new InsnList();
                code.add(new VarInsnNode(Opcodes.ALOAD, 0));
                code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, FILLS, "poolMatches", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Z", false));
                m.instructions.insert(insn, code);
                m.instructions.remove(insn);
                changed = true;
            }
            if (changed) m.maxStack++;
        }
    }
}
