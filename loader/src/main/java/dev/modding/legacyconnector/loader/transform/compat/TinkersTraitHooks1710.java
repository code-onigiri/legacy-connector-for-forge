package dev.modding.legacyconnector.loader.transform.compat;

import dev.modding.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * MOD-SPECIFIC (Tinkers' Construct 1.7.10, {@code AbilityHelper}): the hit and the damage a tool takes go through the runtime's
 * {@code compat.tinkers.Traits1122On1710}, which runs the 1.12.2 traits of an add-on's material there. The hooks are the plain calls unless the 1.7.10
 * mod stands in for the 1.12.2 one and the tool has such a trait. A repair ({@code ModToolRepair}) is told in the same way.
 */
public final class TinkersTraitHooks1710 {
    static final String OWNER = "tconstruct/library/tools/AbilityHelper";
    static final String REPAIR = "tconstruct/modifiers/tools/ModToolRepair";
    static final String HOOKS = "dev/modding/legacyconnector/compat/tinkers/Traits1122On1710";

    private TinkersTraitHooks1710() {}

    /** @return how many calls were changed */
    public static int apply(ClassNode node, LegacyVersion version) {
        if (version != LegacyVersion.V1_7_10 || !node.name.equals(OWNER) && !node.name.equals(REPAIR)) return 0;
        String mc = version.linkPrefix() + "net/minecraft/";
        String stack = "L" + mc + "item/ItemStack;", living = "L" + mc + "entity/EntityLivingBase;", entity = "L" + mc + "entity/Entity;",
                tag = "L" + mc + "nbt/NBTTagCompound;", source = "L" + mc + "util/DamageSource;";
        if (node.name.equals(REPAIR)) return repair(node, stack, tag);
        int changed = 0;
        for (MethodNode m : node.methods) {
            if (m.name.equals("onLeftClickEntity") && m.desc.startsWith("(" + stack + living + entity) && m.desc.endsWith("I)Z")) {
                int tags = -1, toolTags = -1, critical = -1;
                for (AbstractInsnNode insn : m.instructions) {
                    if (!(insn instanceof MethodInsnNode call)) continue;
                    AbstractInsnNode next = next(call);
                    if (call.name.equals("getTagCompound") && tags < 0 && next.getOpcode() == Opcodes.ASTORE) tags = ((VarInsnNode) next).var;
                    if (call.name.equals("getCompoundTag") && toolTags < 0 && call.getPrevious() instanceof LdcInsnNode l && "InfiTool".equals(l.cst)
                            && next.getOpcode() == Opcodes.ASTORE) toolTags = ((VarInsnNode) next).var;
                    if (call.name.equals("doesCriticalHit") && next.getOpcode() == Opcodes.IFEQ && next(next).getOpcode() == Opcodes.ICONST_1
                            && next(next(next)).getOpcode() == Opcodes.ISTORE) critical = ((VarInsnNode) next(next(next))).var;
                }
                if (tags < 0 || toolTags < 0 || critical < 0) continue; // not the release this was written for
                for (AbstractInsnNode insn : m.instructions.toArray()) {
                    if (!(insn instanceof MethodInsnNode call) || !call.name.equals("attackEntityFrom") || !call.desc.equals("(" + source + "F)Z")) continue;
                    InsnList more = new InsnList();
                    more.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    more.add(new VarInsnNode(Opcodes.ALOAD, 1));
                    more.add(new VarInsnNode(Opcodes.ILOAD, critical));
                    m.instructions.insertBefore(call, more);
                    InsnList after = new InsnList();
                    reload(after, tags, stack, tag);
                    after.add(new VarInsnNode(Opcodes.ALOAD, tags));
                    after.add(new VarInsnNode(Opcodes.ALOAD, toolTags));
                    after.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "toolTags", "(" + tag + tag + ")" + tag, false));
                    after.add(new VarInsnNode(Opcodes.ASTORE, toolTags));
                    m.instructions.insert(call, after);
                    m.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "attack", "(" + entity + source + "F" + stack + living + "Z)Z", false));
                    changed++;
                }
            } else if (m.name.equals("damageTool") && m.desc.equals("(" + stack + "I" + tag + living + "Z)V")) {
                InsnList first = new InsnList();
                first.add(new VarInsnNode(Opcodes.ALOAD, 0));
                first.add(new VarInsnNode(Opcodes.ILOAD, 1));
                first.add(new VarInsnNode(Opcodes.ALOAD, 3));
                first.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "toolDamage", "(" + stack + "I" + living + ")I", false));
                first.add(new VarInsnNode(Opcodes.ISTORE, 1));
                reload(first, 2, stack, tag);
                m.instructions.insert(first);
                changed++;
            }
        }
        return changed;
    }

    /** The repair is worked out and the tool no longer broken, but not yet less damaged: where 1.12.2's {@code ToolHelper.repairTool} fires its event. */
    private static int repair(ClassNode node, String stack, String tag) {
        for (MethodNode m : node.methods) {
            if (!m.name.equals("modify") || !m.desc.equals("([" + stack + stack + ")V")) continue;
            MethodInsnNode increase = null;
            int toolTags = -1;
            for (AbstractInsnNode insn : m.instructions) {
                if (!(insn instanceof MethodInsnNode call)) continue;
                if (call.name.equals("getCompoundTag") && toolTags < 0 && next(call).getOpcode() == Opcodes.ASTORE) toolTags = ((VarInsnNode) next(call)).var;
                if (call.name.equals("calculateIncrease") && call.desc.equals("(" + stack + "II)I")) increase = call;
            }
            if (toolTags < 0 || increase == null) return 0; // not the release this was written for
            InsnList more = new InsnList();
            more.add(new VarInsnNode(Opcodes.ALOAD, 2));
            more.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "repaired", "(I" + stack + ")I", false));
            more.add(new VarInsnNode(Opcodes.ALOAD, 2));
            more.add(new VarInsnNode(Opcodes.ALOAD, toolTags));
            more.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "toolTagsOf", "(" + stack + tag + ")" + tag, false));
            more.add(new VarInsnNode(Opcodes.ASTORE, toolTags));
            m.instructions.insert(increase, more);
            m.maxStack = Math.max(m.maxStack, 3);
            return 1;
        }
        return 0;
    }

    private static void reload(InsnList out, int tags, String stack, String tag) {
        out.add(new VarInsnNode(Opcodes.ALOAD, 0));
        out.add(new VarInsnNode(Opcodes.ALOAD, tags));
        out.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "tags", "(" + stack + tag + ")" + tag, false));
        out.add(new VarInsnNode(Opcodes.ASTORE, tags));
    }

    private static AbstractInsnNode next(AbstractInsnNode insn) {
        do insn = insn.getNext(); while (insn != null && insn.getOpcode() < 0);
        return insn;
    }
}
