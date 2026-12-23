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

class TinkersProjectileHooks1710Test implements Opcodes {
    private static final String MC = "legacyconnector/v1_7_10/net/minecraft/", OWNER = TinkersProjectileHooks1710.OWNER;
    private static final String ENTITY = "L" + MC + "entity/Entity;", TAG = "L" + MC + "nbt/NBTTagCompound;", TOOL = "Ltconstruct/library/tools/ToolCore;";

    private static MethodNode method(ClassNode node, String name, String desc, int locals) {
        MethodNode m = new MethodNode(ACC_PUBLIC, name, desc, null, null);
        m.visitMaxs(6, locals);
        node.methods.add(m);
        return m;
    }

    /** The parts of the original the hooks hang on. */
    private static ClassNode projectile() {
        ClassNode node = new ClassNode();
        node.version = V1_6;
        node.name = OWNER;
        node.superName = "java/lang/Object";
        MethodNode made = method(node, "<init>", "(L" + MC + "world/World;L" + MC + "entity/player/EntityPlayer;FFL" + MC + "item/ItemStack;)V", 6);
        made.visitVarInsn(ALOAD, 0);
        made.visitMethodInsn(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        made.visitInsn(RETURN);
        method(node, "<init>", "(L" + MC + "world/World;)V", 2).visitInsn(RETURN);
        method(node, "onUpdate", "()V", 1).visitInsn(RETURN);
        MethodNode air = method(node, "updateInAir", "()V", 1);
        Label on = new Label();
        air.visitInsn(ICONST_0);
        air.visitJumpInsn(IFEQ, on);
        air.visitInsn(RETURN);
        air.visitLabel(on);
        air.visitInsn(RETURN);
        MethodNode hit = method(node, "onHitEntity", "(L" + MC + "util/MovingObjectPosition;)V", 2);
        hit.visitVarInsn(ALOAD, 0);
        hit.visitInsn(FCONST_1);
        hit.visitInsn(ACONST_NULL);
        hit.visitInsn(ACONST_NULL);
        hit.visitInsn(ACONST_NULL);
        hit.visitMethodInsn(INVOKEVIRTUAL, OWNER, "dealDamage", "(F" + TOOL + TAG + ENTITY + ")Z", false);
        hit.visitInsn(POP);
        hit.visitInsn(RETURN);
        return node;
    }

    private static List<String> calls(MethodNode m) {
        List<String> out = new ArrayList<>();
        for (AbstractInsnNode insn : m.instructions)
            if (insn instanceof MethodInsnNode c && c.owner.equals(TinkersProjectileHooks1710.HOOKS)) out.add(c.name);
        return out;
    }

    @Test
    void launchTickFlightAndHitAreTold() throws Exception {
        ClassNode node = projectile();
        assertEquals(5, TinkersProjectileHooks1710.apply(node, LegacyVersion.V1_7_10));
        assertEquals(List.of(List.of("launched"), List.of(), List.of("update"), List.of("moved", "moved"), List.of("hit")),
                node.methods.stream().map(TinkersProjectileHooks1710Test::calls).toList());
        for (AbstractInsnNode insn : node.methods.get(4).instructions) assertTrue(!(insn instanceof MethodInsnNode c) || !c.name.equals("dealDamage"));
        for (MethodNode m : node.methods) if (!m.desc.equals("(L" + MC + "world/World;)V")) new Analyzer<>(new BasicVerifier()).analyze(node.name, m);
    }

    @Test
    void otherClassesAndVersionsStay() {
        ClassNode node = projectile();
        assertEquals(0, TinkersProjectileHooks1710.apply(node, LegacyVersion.V1_12_2));
        node.name = "other/ProjectileBase";
        assertEquals(0, TinkersProjectileHooks1710.apply(node, LegacyVersion.V1_7_10));
    }
}
