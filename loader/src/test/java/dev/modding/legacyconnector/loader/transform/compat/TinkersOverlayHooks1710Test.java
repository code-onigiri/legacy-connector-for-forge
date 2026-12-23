package dev.modding.legacyconnector.loader.transform.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;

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

class TinkersOverlayHooks1710Test implements Opcodes {
    private static final String MC = "legacyconnector/v1_7_10/net/minecraft/", ICON = "L" + MC + "util/IIcon;";

    private static ClassNode tool(String name) {
        ClassNode node = new ClassNode();
        node.version = V1_6;
        node.name = name;
        node.superName = "java/lang/Object";
        MethodNode icon = new MethodNode(ACC_PUBLIC, "getIcon", "(L" + MC + "item/ItemStack;I)" + ICON, null, null);
        Label none = new Label();
        icon.visitVarInsn(ALOAD, 1);
        icon.visitJumpInsn(IFNULL, none);
        icon.visitFieldInsn(GETSTATIC, name, "blankSprite", ICON);
        icon.visitInsn(ARETURN);
        icon.visitLabel(none);
        icon.visitFieldInsn(GETSTATIC, name, "emptyIcon", ICON);
        icon.visitInsn(ARETURN);
        icon.visitMaxs(1, 3);
        node.methods.add(icon);
        MethodNode register = new MethodNode(ACC_PUBLIC, "registerIcons", "(L" + MC + "client/renderer/texture/IIconRegister;)V", null, null);
        register.visitInsn(RETURN);
        register.visitMaxs(0, 2);
        node.methods.add(register);
        return node;
    }

    private static int hooks(ClassNode node) throws Exception {
        int found = 0;
        for (MethodNode m : node.methods) {
            for (AbstractInsnNode insn : m.instructions) if (insn instanceof MethodInsnNode c && c.owner.equals(TinkersOverlayHooks1710.HOOKS)) found++;
            new Analyzer<>(new BasicVerifier()).analyze(node.name, m);
        }
        return found;
    }

    @Test
    void onlyTheBlankLayerIsOffered() throws Exception {
        ClassNode tool = tool(TinkersOverlayHooks1710.TOOL);
        assertEquals(2, TinkersOverlayHooks1710.apply(tool, LegacyVersion.V1_7_10));
        assertEquals(2, hooks(tool));
        // its pictures are registered once, by the class the bows extend
        ClassNode bow = tool("tconstruct/library/weaponry/ProjectileWeapon");
        assertEquals(1, TinkersOverlayHooks1710.apply(bow, LegacyVersion.V1_7_10));
        assertEquals(1, hooks(bow));
    }

    @Test
    void nothingElseIsTouched() throws Exception {
        assertEquals(0, TinkersOverlayHooks1710.apply(tool("some/other/ToolCore"), LegacyVersion.V1_7_10));
        assertEquals(0, TinkersOverlayHooks1710.apply(tool(TinkersOverlayHooks1710.TOOL), LegacyVersion.V1_12_2));
    }
}
