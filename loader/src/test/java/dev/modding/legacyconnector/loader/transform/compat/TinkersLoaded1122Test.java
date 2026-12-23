package dev.modding.legacyconnector.loader.transform.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

class TinkersLoaded1122Test implements Opcodes {
    private static final String T = "slimeknights/tconstruct/", MODIFIER = "L" + T + "library/modifiers/Modifier;";

    private static ClassNode type(String name) {
        ClassNode node = new ClassNode();
        node.version = V1_8;
        node.access = ACC_PUBLIC;
        node.name = name;
        node.superName = "java/lang/Object";
        return node;
    }

    private static MethodNode method(ClassNode node, String name) {
        MethodNode m = new MethodNode(ACC_PUBLIC | ACC_STATIC, name, "()V", null, null);
        node.methods.add(m);
        return m;
    }

    private static TinkersLoaded1122.Library library() {
        ClassNode registry = type(T + "library/TinkerRegistry");
        method(registry, "register").visitInsn(RETURN);
        ClassNode modifiers = type(T + "tools/TinkerModifiers");
        for (String f : new String[] {"modLuck", "never"}) modifiers.fields.add(new FieldNode(ACC_PUBLIC | ACC_STATIC, f, MODIFIER, null, null));
        MethodNode set = method(modifiers, "registerModifiers");
        set.visitInsn(ACONST_NULL);
        set.visitFieldInsn(PUTSTATIC, modifiers.name, "modLuck", MODIFIER);
        return new TinkersLoaded1122.Library(registry, modifiers, type(T + "library/modifiers/Modifier"), type(T + "tools/common/block/BlockToolTable"));
    }

    /** A mod that asks in one class and does something with Tinkers in another. */
    private static Map<String, byte[]> mod(Consumer<MethodNode> tinkers) {
        ClassNode main = type("some/mod/Main"), compat = type("some/mod/Compat");
        MethodNode ask = method(main, "init");
        for (String id : new String[] {"tconstruct", "other"}) {
            ask.visitLdcInsn(id);
            ask.visitMethodInsn(INVOKESTATIC, "net/minecraftforge/fml/common/Loader", "isModLoaded", "(Ljava/lang/String;)Z", false);
            ask.visitInsn(POP);
        }
        ask.visitInsn(RETURN);
        tinkers.accept(method(compat, "init"));
        Map<String, byte[]> out = new HashMap<>();
        for (ClassNode n : List.of(main, compat)) {
            ClassWriter w = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            n.accept(w);
            out.put(n.name, w.toByteArray());
        }
        return out;
    }

    private static void check(String expected, int changed, Consumer<MethodNode> tinkers) {
        Map<String, byte[]> classes = mod(tinkers);
        List<String> lines = TinkersLoaded1122.apply(classes, library());
        assertEquals(1, lines.size());
        assertTrue(lines.get(0).contains(expected), lines.get(0));
        ClassNode main = new ClassNode();
        new ClassReader(classes.get("some/mod/Main")).accept(main, 0);
        int found = 0;
        for (MethodNode m : main.methods) for (var insn : m.instructions) if (insn instanceof MethodInsnNode c && c.owner.equals(TinkersLoaded1122.ANSWER)) found++;
        assertEquals(changed, found);
    }

    private static void register(MethodNode m) {
        m.visitMethodInsn(INVOKESTATIC, T + "library/TinkerRegistry", "register", "()V", false);
    }

    @Test
    void anIntegrationThatWorksHereGetsTheYes() {
        check("counts as loaded", 2, m -> {
            register(m);
            m.visitFieldInsn(GETSTATIC, T + "tools/TinkerModifiers", "modLuck", MODIFIER);
        });
    }

    @Test
    void theOthersKeepNoWithTheReason() {
        check("none of its classes", 0, m -> {});
        check("nothing that reaches", 0, m -> m.visitTypeInsn(INSTANCEOF, T + "library/modifiers/Modifier"));
        check("TinkerRegistry.gone is not in", 0, m -> m.visitMethodInsn(INVOKESTATIC, T + "library/TinkerRegistry", "gone", "()V", false));
        check("library/Gone".substring(8) + " is not in", 0, m -> m.visitTypeInsn(NEW, T + "library/Gone"));
        check("reads TinkerModifiers.never", 0, m -> {
            register(m);
            m.visitFieldInsn(GETSTATIC, T + "tools/TinkerModifiers", "never", MODIFIER);
        });
        check("builds on BlockToolTable", 0, m -> {
            register(m);
            m.visitTypeInsn(NEW, T + "tools/common/block/BlockToolTable");
        });
    }

    @Test
    void aModThatDoesNotAskIsLeftAlone() {
        Map<String, byte[]> classes = mod(TinkersLoaded1122Test::register);
        classes.remove("some/mod/Main");
        assertEquals(List.of(), TinkersLoaded1122.apply(classes, library()));
    }
}
