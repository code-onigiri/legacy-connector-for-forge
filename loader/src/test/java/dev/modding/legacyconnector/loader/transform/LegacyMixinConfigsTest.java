package dev.modding.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodNode;

class LegacyMixinConfigsTest {

    private static ClassNode classWithStrings(String... strings) {
        ClassNode node = new ClassNode();
        node.name = "example/Plugin";
        MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC, "injectData", "()V", null, null);
        for (String s : strings) {
            method.instructions.add(new LdcInsnNode(s));
            method.instructions.add(new InsnNode(Opcodes.POP));
        }
        method.instructions.add(new InsnNode(Opcodes.RETURN));
        node.methods.add(method);
        return node;
    }

    private static Object firstConstant(ClassNode node) {
        return ((LdcInsnNode) node.methods.get(0).instructions.getFirst()).cst;
    }

    // JourneyMap's MixinLoadingPlugin: Class.forName("org.spongepowered.asm.mixin.Mixins").getDeclaredMethod("addConfiguration", ...)
    @Test
    void reflectiveRegistrationGoesThroughTheBridge() {
        ClassNode node = classWithStrings("org.spongepowered.asm.mixin.Mixins", "addConfiguration", "mixins.journeymap.json");

        LegacyMixinConfigs.redirectRegistration(node);

        assertEquals("dev.modding.legacyconnector.mixinplugin.LegacyMixinRegistration", firstConstant(node));
    }

    @Test
    void otherUsesOfTheClassNameStay() {
        ClassNode node = classWithStrings("org.spongepowered.asm.mixin.Mixins");

        LegacyMixinConfigs.redirectRegistration(node);

        assertEquals("org.spongepowered.asm.mixin.Mixins", firstConstant(node));
    }
}
