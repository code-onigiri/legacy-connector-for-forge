package dev.modding.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodNode;

class StagedMixinRegistrationsTest {

    private static byte[] pluginClass(String... strings) {
        ClassNode node = new ClassNode();
        node.version = Opcodes.V1_8;
        node.access = Opcodes.ACC_PUBLIC;
        node.name = "example/Plugin";
        node.superName = "java/lang/Object";
        MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC, "injectData", "()V", null, null);
        for (String s : strings) {
            method.instructions.add(new LdcInsnNode(s));
            method.instructions.add(new InsnNode(Opcodes.POP));
        }
        method.instructions.add(new InsnNode(Opcodes.RETURN));
        node.methods.add(method);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static Object firstConstant(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return ((LdcInsnNode) node.methods.get(0).instructions.getFirst()).cst;
    }

    // JourneyMap's MixinLoadingPlugin registers through reflection while it is staged
    @Test
    void reflectiveRegistrationReachesTheBridge() {
        byte[] out = StagedMixinRegistrations.redirect(pluginClass("org.spongepowered.asm.mixin.Mixins", "addConfiguration"));

        assertEquals("dev.modding.legacyconnector.loader.transform.StagedMixinRegistrations", firstConstant(out));
    }

    @Test
    void registrationOutsideCaptureIsDropped() {
        assertDoesNotThrow(() -> StagedMixinRegistrations.addConfiguration("mixins.journeymap.json"));
    }
}
