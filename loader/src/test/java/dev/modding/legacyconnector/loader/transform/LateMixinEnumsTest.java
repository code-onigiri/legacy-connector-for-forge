package dev.modding.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

class LateMixinEnumsTest {
    private static final String B = "legacyconnector/v1_7_10/com/gtnewhorizon/gtnhmixins/builders/";
    private static final String BUILDER = B + "MixinBuilder";
    private static final String PHASE = B + "IBaseTransformer$Phase";

    private static void entry(MethodNode init, String add, String phase, String extraCall, String... mixins) {
        init.visitTypeInsn(Opcodes.NEW, "example/Mixins");
        init.visitLdcInsn("ENTRY");
        init.visitTypeInsn(Opcodes.NEW, BUILDER);
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, BUILDER, "<init>", "()V", false);
        for (String m : mixins) init.visitLdcInsn(m);
        init.visitMethodInsn(Opcodes.INVOKEVIRTUAL, BUILDER, add, "([Ljava/lang/String;)L" + BUILDER + ";", false);
        if (extraCall != null) init.visitMethodInsn(Opcodes.INVOKEVIRTUAL, BUILDER, extraCall, "()L" + BUILDER + ";", false);
        init.visitFieldInsn(Opcodes.GETSTATIC, PHASE, phase, "L" + PHASE + ";");
        init.visitMethodInsn(Opcodes.INVOKEVIRTUAL, BUILDER, "setPhase", "()L" + BUILDER + ";", false);
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "example/Mixins", "<init>", "()V", false);
    }

    private static ClassNode mixins() {
        ClassNode node = new ClassNode();
        node.name = "example/Mixins";
        node.superName = "java/lang/Enum";
        MethodNode init = new MethodNode(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        entry(init, "addCommonMixins", "LATE", "addRequiredMod", "MixinBOPBlocks", "bop.Second");
        entry(init, "addCommonMixins", "LATE", "setApplyIf", "Configured");
        entry(init, "addCommonMixins", "EARLY", null, "Early");
        entry(init, "addClientMixins", "LATE", null, "client.Renderer");
        node.methods.add(init);
        return node;
    }

    @Test
    void onlyLateCommonMixinsWithoutAConditionAreTaken() {
        assertEquals(Set.of("MixinBOPBlocks", "bop.Second"), LateMixinEnums.unconditional(List.of(mixins())));
    }

    @Test
    void theyJoinTheConfigOfTheirOwnPackage() {
        ClassNode mixin = new ClassNode();
        mixin.name = "example/mixins/late/MixinBOPBlocks";
        mixin.superName = "java/lang/Object";
        mixin.interfaces.add("example/Added");
        mixin.invisibleAnnotations = List.of(new AnnotationNode(Type.getObjectType("org/spongepowered/asm/mixin/Mixin").getDescriptor()));
        Map<String, ClassNode> nodes = new HashMap<>(Map.of(mixin.name, mixin));
        Set<String> interfaceOnly = new HashSet<>();
        var late = new com.google.gson.JsonObject();
        LegacyMixinConfigs.addCodeListedAccessors(late, "example/mixins/late/", nodes, interfaceOnly, Set.of("MixinBOPBlocks"));
        assertEquals("[\"MixinBOPBlocks\"]", late.get("mixins").toString());
        assertTrue(interfaceOnly.isEmpty());
        var parent = new com.google.gson.JsonObject();
        LegacyMixinConfigs.addCodeListedAccessors(parent, "example/mixins/", nodes, interfaceOnly, Set.of("MixinBOPBlocks"));
        assertFalse(parent.has("mixins"));
    }
}
