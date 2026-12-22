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

    // GregTech's ForgeShapedRecipeMixin
    private static ClassNode widthAccessor() {
        ClassNode node = new ClassNode();
        node.name = "example/WidthMixin";
        node.superName = "java/lang/Object";
        node.interfaces.add("example/WidthAccessor");
        var field = new org.objectweb.asm.tree.FieldNode(Opcodes.ACC_PRIVATE, "width", "I", null, null);
        field.visibleAnnotations = new java.util.ArrayList<>(java.util.List.of(new org.objectweb.asm.tree.AnnotationNode("Lorg/spongepowered/asm/mixin/Shadow;")));
        node.fields.add(field);
        MethodNode get = new MethodNode(Opcodes.ACC_PUBLIC, "getWidth", "()I", null, null);
        get.visitVarInsn(Opcodes.ALOAD, 0);
        get.visitFieldInsn(Opcodes.GETFIELD, node.name, "width", "I");
        get.visitInsn(Opcodes.IRETURN);
        node.methods.add(get);
        return node;
    }

    private static dev.modding.legacyconnector.loader.shim.ClassInfo recipe(String fieldType) {
        var info = new dev.modding.legacyconnector.loader.shim.ClassInfo("legacyconnector/Recipe", "java/lang/Object", java.util.List.of(), Opcodes.ACC_PUBLIC);
        info.fields.put("width:" + fieldType, Opcodes.ACC_PRIVATE);
        return info;
    }

    @Test
    void aClassThatOnlyReadsShadowedFieldsIsAnAccessor() {
        ClassNode node = widthAccessor();
        assertTrue(LegacyMixinConfigs.fieldAccessOnly(node));
        assertTrue(LegacyMixinConfigs.fieldAccessFits(node, recipe("I")));
        assertFalse(LegacyMixinConfigs.fieldAccessFits(node, recipe("J")));
    }

    @Test
    void aClassThatCallsCodeIsNot() {
        ClassNode node = widthAccessor();
        node.methods.get(0).instructions.insert(new org.objectweb.asm.tree.MethodInsnNode(Opcodes.INVOKESTATIC, "example/Hooks", "run", "()V", false));
        assertFalse(LegacyMixinConfigs.fieldAccessOnly(node));
    }

    // mixins.gregtech.early.json
    @Test
    void emptyListsAreFilledByTheModsCode() {
        var json = com.google.gson.JsonParser.parseString("{\"mixins\":[],\"client\":[],\"server\":[]}").getAsJsonObject();
        assertFalse(LegacyMixinConfigs.listsMixins(json));
        json.getAsJsonArray("client").add("ExampleMixin");
        assertTrue(LegacyMixinConfigs.listsMixins(json));
    }

    private static final String TESSELLATOR = "legacyconnector/v1_7_10/Tessellator";

    // GTNHLib's MixinTessellator: discard() through the shadowed reset(), a flag of its own, and an injector into draw()
    private static ClassNode tessellatorMixin() {
        ClassNode node = new ClassNode();
        node.name = "example/MixinTessellator";
        node.superName = "java/lang/Object";
        node.interfaces.add("example/ITessellatorInstance");
        var mixin = new org.objectweb.asm.tree.AnnotationNode("Lorg/spongepowered/asm/mixin/Mixin;");
        mixin.values = new java.util.ArrayList<>(java.util.List.of("value", java.util.List.of(org.objectweb.asm.Type.getObjectType(TESSELLATOR))));
        node.invisibleAnnotations = new java.util.ArrayList<>(java.util.List.of(mixin));
        node.fields.add(new org.objectweb.asm.tree.FieldNode(Opcodes.ACC_PRIVATE, "compiling", "Z", null, null));
        node.fields.add(new org.objectweb.asm.tree.FieldNode(Opcodes.ACC_PRIVATE, "draws", "I", null, null));

        MethodNode reset = new MethodNode(Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT, "reset", "()V", null, null);
        reset.visibleAnnotations = new java.util.ArrayList<>(java.util.List.of(new org.objectweb.asm.tree.AnnotationNode("Lorg/spongepowered/asm/mixin/Shadow;")));
        node.methods.add(reset);
        MethodNode discard = new MethodNode(Opcodes.ACC_PUBLIC, "discard", "()V", null, null);
        discard.visitVarInsn(Opcodes.ALOAD, 0);
        discard.visitMethodInsn(Opcodes.INVOKEVIRTUAL, node.name, "reset", "()V", false);
        discard.visitInsn(Opcodes.RETURN);
        node.methods.add(discard);
        MethodNode compiling = new MethodNode(Opcodes.ACC_PUBLIC, "isCompiling", "()Z", null, null);
        compiling.visitVarInsn(Opcodes.ALOAD, 0);
        compiling.visitFieldInsn(Opcodes.GETFIELD, node.name, "compiling", "Z");
        compiling.visitInsn(Opcodes.IRETURN);
        node.methods.add(compiling);
        MethodNode inject = new MethodNode(Opcodes.ACC_PRIVATE, "onDraw", "()V", null, null);
        inject.visibleAnnotations = new java.util.ArrayList<>(java.util.List.of(new org.objectweb.asm.tree.AnnotationNode("Lorg/spongepowered/asm/mixin/injection/Inject;")));
        inject.visitVarInsn(Opcodes.ALOAD, 0);
        inject.visitInsn(Opcodes.ICONST_1);
        inject.visitFieldInsn(Opcodes.PUTFIELD, node.name, "draws", "I");
        inject.visitInsn(Opcodes.RETURN);
        node.methods.add(inject);
        return node;
    }

    private Hierarchy tessellators(String... shimMethods) {
        var shim = new dev.modding.legacyconnector.loader.shim.ClassInfo(TESSELLATOR, "java/lang/Object", java.util.List.of(), Opcodes.ACC_PUBLIC);
        for (String m : shimMethods) shim.methods.put(m, Opcodes.ACC_PUBLIC);
        var hierarchy = new Hierarchy(new dev.modding.legacyconnector.loader.shim.ShimIndex(java.util.Map.of(TESSELLATOR, shim)), getClass().getClassLoader());
        var api = new dev.modding.legacyconnector.loader.shim.ClassInfo("example/ITessellatorInstance", "java/lang/Object", java.util.List.of(),
                Opcodes.ACC_PUBLIC | Opcodes.ACC_INTERFACE | Opcodes.ACC_ABSTRACT);
        api.methods.put("discard()V", Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT);
        api.methods.put("isCompiling()Z", Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT);
        hierarchy.addLocal(api);
        return hierarchy;
    }

    @Test
    void theInterfaceAMixinAddsIsKeptWithoutItsPatches() {
        ClassNode node = tessellatorMixin();
        assertTrue(LegacyMixinConfigs.keepInterfacePart(node, tessellators("reset()V")));
        assertEquals(java.util.List.of("reset", "discard", "isCompiling"), node.methods.stream().map(m -> m.name).toList());
        assertEquals(java.util.List.of("compiling"), node.fields.stream().map(f -> f.name).toList());
    }

    @Test
    void aMixinWhoseInterfaceNeedsAMissingMethodIsLeftAlone() {
        ClassNode node = tessellatorMixin();
        assertFalse(LegacyMixinConfigs.keepInterfacePart(node, tessellators()));
        assertEquals(4, node.methods.size());
    }

    // Thaumcraft4Tweaks: applied whole, its patches of Thaumcraft's classes stopped two mods
    @Test
    void aMixinTheModsCodeListsOnlyGetsItsInterfaceApplied() {
        ClassNode node = tessellatorMixin();
        var hierarchy = tessellators();
        var target = new dev.modding.legacyconnector.loader.shim.ClassInfo("example/Gui", "java/lang/Object", java.util.List.of(), Opcodes.ACC_PUBLIC);
        target.methods.put("reset()V", Opcodes.ACC_PUBLIC);
        hierarchy.addLocal(target);
        node.invisibleAnnotations.get(0).values.set(1, java.util.List.of(org.objectweb.asm.Type.getObjectType("example/Gui")));

        assertTrue(LegacyMixinConfigs.keepInterfacePart(node, hierarchy));
        assertTrue(node.methods.stream().noneMatch(m -> m.name.equals("onDraw")));
    }

    @Test
    void aMethodTheTargetHasIsNotReplaced() {
        ClassNode node = tessellatorMixin();
        assertTrue(LegacyMixinConfigs.keepInterfacePart(node, tessellators("discard()V")));
        assertEquals(java.util.List.of("isCompiling"), node.methods.stream().map(m -> m.name).toList());
    }
}
