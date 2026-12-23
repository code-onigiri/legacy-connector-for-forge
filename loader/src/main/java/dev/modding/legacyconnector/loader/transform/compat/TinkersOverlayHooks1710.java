package dev.modding.legacyconnector.loader.transform.compat;

import dev.modding.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * MOD-SPECIFIC (Tinkers' Construct 1.7.10, {@code ToolCore} and its bows): a tool's layers that hold no 1.7.10 effect, which are drawn blank, are
 * offered to the runtime's {@code compat.tinkers.Overlays1122On1710} for the pictures of 1.12.2 add-ons' modifiers. Nothing is written on the tool.
 */
public final class TinkersOverlayHooks1710 {
    static final String TOOL = "tconstruct/library/tools/ToolCore";
    static final String HOOKS = "dev/modding/legacyconnector/compat/tinkers/Overlays1122On1710";

    private TinkersOverlayHooks1710() {}

    /** @return how many places were changed */
    public static int apply(ClassNode node, LegacyVersion version) {
        if (version != LegacyVersion.V1_7_10 || !node.name.equals(TOOL) && !node.name.equals("tconstruct/library/weaponry/ProjectileWeapon")
                && !node.name.equals("tconstruct/weaponry/weapons/Crossbow")) return 0;
        String mc = version.linkPrefix() + "net/minecraft/";
        String stack = "L" + mc + "item/ItemStack;", icon = "L" + mc + "util/IIcon;", register = "L" + mc + "client/renderer/texture/IIconRegister;";
        int changed = 0;
        for (MethodNode m : node.methods) {
            if (m.name.equals("getIcon") && m.desc.equals("(" + stack + "I)" + icon)) {
                for (AbstractInsnNode insn : m.instructions.toArray()) {
                    if (!(insn instanceof FieldInsnNode f) || !f.name.equals("blankSprite") || f.getNext().getOpcode() != Opcodes.ARETURN) continue;
                    InsnList more = new InsnList();
                    more.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    more.add(new VarInsnNode(Opcodes.ALOAD, 1));
                    more.add(new VarInsnNode(Opcodes.ILOAD, 2));
                    more.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    more.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, node.name, "getPartAmount", "()I", false));
                    more.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "icon", "(" + icon + "Ljava/lang/Object;" + stack + "II)" + icon, false));
                    m.instructions.insert(f, more);
                    m.maxStack = Math.max(m.maxStack, 5);
                    changed++;
                }
            } else if (node.name.equals(TOOL) && m.name.equals("registerIcons") && m.desc.equals("(" + register + ")V")) {
                InsnList first = new InsnList();
                first.add(new VarInsnNode(Opcodes.ALOAD, 0));
                first.add(new VarInsnNode(Opcodes.ALOAD, 1));
                first.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "register", "(Ljava/lang/Object;" + register + ")V", false));
                m.instructions.insert(first);
                m.maxStack = Math.max(m.maxStack, 2);
                changed++;
            }
        }
        return changed;
    }
}
