package dev.modding.legacyconnector.loader.transform.compat;

import dev.modding.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * MOD-SPECIFIC (Tinkers' Construct 1.7.10, {@code ProjectileBase}: arrows, bolts, thrown weapons): the launch, each tick, the movement and the hit are told to
 * the runtime's {@code compat.tinkers.Projectiles1122On1710}, at the places where 1.12.2's {@code EntityProjectileBase} calls its projectile traits. Without
 * such a trait the hooks do nothing but the original call.
 */
public final class TinkersProjectileHooks1710 {
    static final String OWNER = "tconstruct/library/entity/ProjectileBase";
    static final String HOOKS = "dev/modding/legacyconnector/compat/tinkers/Projectiles1122On1710";

    private TinkersProjectileHooks1710() {}

    /** @return how many hooks were added */
    public static int apply(ClassNode node, LegacyVersion version) {
        if (version != LegacyVersion.V1_7_10 || !node.name.equals(OWNER)) return 0;
        String mc = version.linkPrefix() + "net/minecraft/";
        String entity = "L" + mc + "entity/Entity;";
        String launched = "(L" + mc + "world/World;L" + mc + "entity/player/EntityPlayer;FFL" + mc + "item/ItemStack;)V";
        String deal = "(FLtconstruct/library/tools/ToolCore;L" + mc + "nbt/NBTTagCompound;" + entity + ")Z";
        int changed = 0;
        for (MethodNode m : node.methods) {
            if (m.name.equals("<init>") && m.desc.equals(launched)) {
                changed += beforeReturns(m, "launched", "(" + entity + ")V", false);
            } else if (m.name.equals("onUpdate") && m.desc.equals("()V")) {
                InsnList first = new InsnList();
                first.add(new VarInsnNode(Opcodes.ALOAD, 0));
                first.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "update", "(" + entity + ")V", false));
                m.instructions.insert(first);
                changed++;
            } else if (m.name.equals("updateInAir") && m.desc.equals("()V")) {
                changed += beforeReturns(m, "moved", "(" + entity + "D)V", true);
            } else if (m.name.equals("onHitEntity")) {
                for (AbstractInsnNode insn : m.instructions.toArray()) {
                    if (insn instanceof MethodInsnNode call && call.getOpcode() == Opcodes.INVOKEVIRTUAL && call.name.equals("dealDamage") && call.desc.equals(deal)) {
                        m.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "hit", "(" + entity
                                + "FLjava/lang/Object;L" + mc + "nbt/NBTTagCompound;" + entity + ")Z", false));
                        changed++;
                    }
                }
            }
        }
        return changed;
    }

    private static int beforeReturns(MethodNode m, String hook, String desc, boolean slowdown) {
        int changed = 0;
        for (AbstractInsnNode insn : m.instructions.toArray()) {
            if (insn.getOpcode() != Opcodes.RETURN) continue;
            InsnList more = new InsnList();
            more.add(new VarInsnNode(Opcodes.ALOAD, 0));
            if (slowdown) {
                more.add(new VarInsnNode(Opcodes.ALOAD, 0));
                more.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, OWNER, "getSlowdown", "()D", false));
            }
            more.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, hook, desc, false));
            m.instructions.insertBefore(insn, more);
            changed++;
        }
        if (slowdown && changed > 0) m.maxStack = Math.max(m.maxStack, 4);
        else m.maxStack = Math.max(m.maxStack, 1);
        return changed;
    }
}
