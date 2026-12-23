package dev.modding.legacyconnector.loader.transform.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import dev.modding.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.Label;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;

class TinkersTraitHooks1710Test implements Opcodes {
    private static final String MC = "legacyconnector/v1_7_10/net/minecraft/";
    private static final String STACK = "L" + MC + "item/ItemStack;", LIVING = "L" + MC + "entity/EntityLivingBase;",
            ENTITY = "L" + MC + "entity/Entity;", TAG = "L" + MC + "nbt/NBTTagCompound;", SOURCE = "L" + MC + "util/DamageSource;",
            TOOL = "Ltconstruct/library/tools/ToolCore;";

    /** The parts of the original's onLeftClickEntity and damageTool the hooks hang on. */
    private static ClassNode helper() {
        ClassNode node = new ClassNode();
        node.version = V1_6;
        node.name = TinkersTraitHooks1710.OWNER;
        node.superName = "java/lang/Object";
        MethodNode hit = new MethodNode(ACC_PUBLIC | ACC_STATIC, "onLeftClickEntity", "(" + STACK + LIVING + ENTITY + TOOL + "I)Z", null, null);
        hit.visitVarInsn(ALOAD, 0);
        hit.visitMethodInsn(INVOKEVIRTUAL, MC + "item/ItemStack", "getTagCompound", "()" + TAG, false);
        hit.visitVarInsn(ASTORE, 5);
        hit.visitVarInsn(ALOAD, 5);
        hit.visitLdcInsn("InfiTool");
        hit.visitMethodInsn(INVOKEVIRTUAL, MC + "nbt/NBTTagCompound", "getCompoundTag", "(Ljava/lang/String;)" + TAG, false);
        hit.visitVarInsn(ASTORE, 6);
        hit.visitInsn(ICONST_0);
        hit.visitVarInsn(ISTORE, 14);
        Label no = new Label();
        hit.visitMethodInsn(INVOKESTATIC, "tconstruct/library/ActiveToolMod", "doesCriticalHit", "()Z", false);
        hit.visitJumpInsn(IFEQ, no);
        hit.visitInsn(ICONST_1);
        hit.visitVarInsn(ISTORE, 14);
        hit.visitLabel(no);
        hit.visitVarInsn(ALOAD, 2);
        hit.visitInsn(ACONST_NULL);
        hit.visitTypeInsn(CHECKCAST, MC + "util/DamageSource");
        hit.visitVarInsn(ILOAD, 4);
        hit.visitInsn(I2F);
        hit.visitMethodInsn(INVOKEVIRTUAL, MC + "entity/Entity", "attackEntityFrom", "(" + SOURCE + "F)Z", false);
        hit.visitInsn(IRETURN);
        hit.visitMaxs(3, 15);
        MethodNode damage = new MethodNode(ACC_PUBLIC | ACC_STATIC, "damageTool", "(" + STACK + "I" + TAG + LIVING + "Z)V", null, null);
        damage.visitInsn(RETURN);
        damage.visitMaxs(0, 5);
        node.methods.add(hit);
        node.methods.add(damage);
        return node;
    }

    private static List<String> calls(MethodNode m) {
        List<String> out = new ArrayList<>();
        for (AbstractInsnNode insn : m.instructions)
            if (insn instanceof MethodInsnNode c && c.owner.equals(TinkersTraitHooks1710.HOOKS)) out.add(c.name);
        return out;
    }

    @Test
    void theHitAndTheToolDamageGoThroughTheTraits() throws Exception {
        ClassNode node = helper();
        assertEquals(2, TinkersTraitHooks1710.apply(node, LegacyVersion.V1_7_10));
        assertEquals(List.of("attack", "tags", "toolTags"), calls(node.methods.get(0)));
        assertEquals(List.of("toolDamage", "tags"), calls(node.methods.get(1)));
        for (MethodNode m : node.methods) {
            for (AbstractInsnNode insn : m.instructions) assertTrue(!(insn instanceof MethodInsnNode c) || !c.name.equals("attackEntityFrom"));
            m.maxStack = 12;
            new Analyzer<>(new BasicVerifier()).analyze(node.name, m);
        }
    }

    /** The original's modify: the tag, the worked out repair, the damage written into the tag. */
    private static ClassNode repair(String increase) {
        ClassNode node = new ClassNode();
        node.version = V1_6;
        node.name = TinkersTraitHooks1710.REPAIR;
        node.superName = "java/lang/Object";
        MethodNode m = new MethodNode(ACC_PUBLIC, "modify", "([" + STACK + STACK + ")V", null, null);
        m.visitVarInsn(ALOAD, 2);
        m.visitMethodInsn(INVOKEVIRTUAL, MC + "item/ItemStack", "getTagCompound", "()" + TAG, false);
        m.visitLdcInsn("InfiTool");
        m.visitMethodInsn(INVOKEVIRTUAL, MC + "nbt/NBTTagCompound", "getCompoundTag", "(Ljava/lang/String;)" + TAG, false);
        m.visitVarInsn(ASTORE, 3);
        m.visitVarInsn(ALOAD, 0);
        m.visitVarInsn(ALOAD, 2);
        m.visitInsn(ICONST_1);
        m.visitInsn(ICONST_1);
        m.visitMethodInsn(INVOKESPECIAL, node.name, increase, "(" + STACK + "II)I", false);
        m.visitVarInsn(ISTORE, 4);
        m.visitVarInsn(ALOAD, 3);
        m.visitLdcInsn("Damage");
        m.visitVarInsn(ILOAD, 4);
        m.visitMethodInsn(INVOKEVIRTUAL, MC + "nbt/NBTTagCompound", "setInteger", "(Ljava/lang/String;I)V", false);
        m.visitInsn(RETURN);
        m.visitMaxs(4, 5);
        node.methods.add(m);
        return node;
    }

    @Test
    void aRepairIsToldBeforeTheDamageIsWritten() throws Exception {
        ClassNode node = repair("calculateIncrease");
        assertEquals(1, TinkersTraitHooks1710.apply(node, LegacyVersion.V1_7_10));
        MethodNode m = node.methods.get(0);
        assertEquals(List.of("repaired", "toolTagsOf"), calls(m));
        List<String> order = new ArrayList<>();
        for (AbstractInsnNode insn : m.instructions) if (insn instanceof MethodInsnNode c) order.add(c.name);
        assertEquals(List.of("getTagCompound", "getCompoundTag", "calculateIncrease", "repaired", "toolTagsOf", "setInteger"), order);
        new Analyzer<>(new BasicVerifier()).analyze(node.name, m);
        assertEquals(0, TinkersTraitHooks1710.apply(repair("somethingElse"), LegacyVersion.V1_7_10));
        assertEquals(0, TinkersTraitHooks1710.apply(repair("calculateIncrease"), LegacyVersion.V1_12_2));
    }

    @Test
    void otherClassesAndVersionsStay() {
        ClassNode node = helper();
        assertEquals(0, TinkersTraitHooks1710.apply(node, LegacyVersion.V1_12_2));
        node.name = "other/AbilityHelper";
        assertEquals(0, TinkersTraitHooks1710.apply(node, LegacyVersion.V1_7_10));
    }

    @Test
    void anUnknownShapeStays() {
        ClassNode node = helper();
        node.methods.remove(1);
        for (AbstractInsnNode insn : node.methods.get(0).instructions.toArray())
            if (insn instanceof MethodInsnNode c && c.name.equals("doesCriticalHit")) c.name = "somethingElse";
        assertEquals(0, TinkersTraitHooks1710.apply(node, LegacyVersion.V1_7_10));
        assertEquals(List.of(), calls(node.methods.get(0)));
    }
}
