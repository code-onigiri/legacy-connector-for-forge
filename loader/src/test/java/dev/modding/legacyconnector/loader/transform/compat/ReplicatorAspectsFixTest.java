package dev.modding.legacyconnector.loader.transform.compat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;

class ReplicatorAspectsFixTest {
    private static final String RECIPES = "flaxbeard/thaumicexploration/research/ReplicatorRecipes";
    private static final String MANAGER = "thaumcraft/common/lib/crafting/ThaumcraftCraftingManager", ASPECTS = "thaumcraft/api/aspects/AspectList";

    private static ClassNode type(String name) {
        ClassNode node = new ClassNode();
        node.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, name, null, "java/lang/Object", null);
        return node;
    }

    private static byte[] bytes(ClassNode node) {
        ClassWriter writer = new ClassWriter(0);
        node.accept(writer);
        return writer.toByteArray();
    }

    @Test
    void anItemWithoutAspectsHasAnEmptyList() throws Exception {
        ClassNode aspects = type(ASPECTS);
        var init = aspects.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitVarInsn(Opcodes.ALOAD, 0);
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        init.visitInsn(Opcodes.RETURN);
        init.visitMaxs(1, 1);
        String desc = "(Ljava/lang/Object;)L" + ASPECTS + ";";
        ClassNode manager = type(MANAGER);
        var tags = manager.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "getObjectTags", desc, null, null);
        tags.visitInsn(Opcodes.ACONST_NULL);
        tags.visitInsn(Opcodes.ARETURN);
        tags.visitMaxs(1, 1);
        ClassNode recipes = type(RECIPES);
        var ask = recipes.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "ask", desc, null, null);
        ask.visitVarInsn(Opcodes.ALOAD, 0);
        ask.visitMethodInsn(Opcodes.INVOKESTATIC, MANAGER, "getObjectTags", desc, false);
        ask.visitInsn(Opcodes.ARETURN);
        ask.visitMaxs(1, 1);

        ReplicatorAspectsFix.apply(recipes);

        Map<String, byte[]> classes = Map.of(ASPECTS.replace('/', '.'), bytes(aspects), MANAGER.replace('/', '.'), bytes(manager), RECIPES.replace('/', '.'), bytes(recipes));
        ClassLoader loader = new ClassLoader(getClass().getClassLoader()) {
            @Override
            protected Class<?> findClass(String name) throws ClassNotFoundException {
                byte[] b = classes.get(name);
                if (b == null) throw new ClassNotFoundException(name);
                return defineClass(name, b, 0, b.length);
            }
        };
        Object answer = loader.loadClass(RECIPES.replace('/', '.')).getMethod("ask", Object.class).invoke(null, "item");
        assertEquals(ASPECTS.replace('/', '.'), answer.getClass().getName());
    }
}
