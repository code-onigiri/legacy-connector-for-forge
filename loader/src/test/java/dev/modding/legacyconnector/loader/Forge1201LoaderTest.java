package dev.modding.legacyconnector.loader;

import static org.junit.jupiter.api.Assertions.*;

import dev.modding.legacyconnector.loader.meta.ModMetadataGenerator;
import dev.modding.legacyconnector.loader.shim.ShimIndex;
import dev.modding.legacyconnector.loader.transform.LegacyJarTransformer;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

class Forge1201LoaderTest {

    @TempDir
    Path tempDir;

    @Test
    void detects1710ModAndTranslatesToForge1201Jar() throws IOException {
        Path legacyJar = tempDir.resolve("Sample1710-1.2.3.jar");
        writeModJar(legacyJar,
                "com/example/sample1710/Sample1710Mod",
                "Lcpw/mods/fml/common/Mod;",
                "Lcpw/mods/fml/common/Mod$EventHandler;",
                "cpw/mods/fml/common/event/FMLInitializationEvent",
                "sample1710",
                "Sample 1.7.10 Mod",
                "1.2.3",
                "1.7.10");

        LegacyJar inspected = LegacyJarInspector.inspect(legacyJar);
        assertNotNull(inspected, "1.7.10 mod jar must be recognized");
        assertEquals(LegacyVersion.V1_7_10, inspected.version);
        assertEquals(1, inspected.mods.size());
        assertEquals("sample1710", inspected.mods.get(0).legacyId);

        Path outputJar = tempDir.resolve("translated-1710.jar");
        new LegacyJarTransformer(ShimIndex.empty(), getClass().getClassLoader()).transform(inspected, outputJar);
        assertTrue(Files.isRegularFile(outputJar));

        try (JarFile jf = new JarFile(outputJar.toFile())) {
            JarEntry tomlEntry = jf.getJarEntry("META-INF/mods.toml");
            assertNotNull(tomlEntry, "Translated jar must contain Forge 1.20.1 META-INF/mods.toml");
            assertNull(jf.getJarEntry("META-INF/neoforge.mods.toml"), "Translated jar must not emit neoforge.mods.toml");

            String toml = readString(jf, tomlEntry);
            assertTrue(toml.contains("modLoader=\"javafml\""));
            assertTrue(toml.contains("loaderVersion=\"[47,)\""));
            assertEquals(java.util.List.of("sample1710"), ModsToml.modIds(toml));
            Map<String, Boolean> deps = ModsToml.dependencies(toml);
            assertEquals(Boolean.TRUE, deps.get("legacyconnector"), "Runtime dependency must be mandatory");

            String epPath = ModMetadataGenerator.entrypointName(inspected.mods.get(0)) + ".class";
            JarEntry epEntry = jf.getJarEntry(epPath);
            assertNotNull(epEntry, "Generated @Mod entrypoint class must exist");
            byte[] epBytes = readBytes(jf, epEntry);
            int major = ((epBytes[6] & 0xFF) << 8) | (epBytes[7] & 0xFF);
            assertEquals(Opcodes.V17, major, "Generated entrypoint bytecode must target Java 17 (major 61)");

            JarEntry modClass = jf.getJarEntry("com/example/sample1710/Sample1710Mod.class");
            assertNotNull(modClass);
            String relocatedRefs = extractClassDescriptors(readBytes(jf, modClass));
            assertTrue(relocatedRefs.contains("legacyconnector/v1_7_10/cpw/mods/fml/"),
                    "1.7.10 FML references must be relocated under legacyconnector/v1_7_10/");
        }
    }

    @Test
    void detects1122ModAndTranslatesToForge1201Jar() throws IOException {
        Path legacyJar = tempDir.resolve("Sample1122-2.0.0.jar");
        writeModJar(legacyJar,
                "com/example/sample1122/Sample1122Mod",
                "Lnet/minecraftforge/fml/common/Mod;",
                "Lnet/minecraftforge/fml/common/Mod$EventHandler;",
                "net/minecraftforge/fml/common/event/FMLPreInitializationEvent",
                "sample1122",
                "Sample 1.12.2 Mod",
                "2.0.0",
                "1.12.2");

        LegacyJar inspected = LegacyJarInspector.inspect(legacyJar);
        assertNotNull(inspected, "1.12.2 mod jar must be recognized");
        assertEquals(LegacyVersion.V1_12_2, inspected.version);
        assertEquals(1, inspected.mods.size());
        assertEquals("sample1122", inspected.mods.get(0).legacyId);

        Path outputJar = tempDir.resolve("translated-1122.jar");
        new LegacyJarTransformer(ShimIndex.empty(), getClass().getClassLoader()).transform(inspected, outputJar);
        assertTrue(Files.isRegularFile(outputJar));

        try (JarFile jf = new JarFile(outputJar.toFile())) {
            assertNotNull(jf.getJarEntry("META-INF/mods.toml"));
            assertNotNull(jf.getJarEntry(ModMetadataGenerator.LEGACY_JSON));
            JarEntry modClass = jf.getJarEntry("com/example/sample1122/Sample1122Mod.class");
            assertNotNull(modClass);
            String relocatedRefs = extractClassDescriptors(readBytes(jf, modClass));
            assertTrue(relocatedRefs.contains("legacyconnector/v1_12_2/net/minecraftforge/fml/"),
                    "1.12.2 FML references must be relocated under legacyconnector/v1_12_2/");
        }
    }

    @Test
    void ignoresModernForge1201AndFabricJars() throws IOException {
        Path forge1201Jar = tempDir.resolve("ModernForge1201.jar");
        try (JarOutputStream jos = new JarOutputStream(Files.newOutputStream(forge1201Jar))) {
            jos.putNextEntry(new JarEntry("META-INF/mods.toml"));
            jos.write("""
                    modLoader="javafml"
                    loaderVersion="[47,)"
                    license="MIT"
                    [[mods]]
                    modId="modernmod"
                    version="1.0.0"
                    displayName="Modern Mod"
                    [[dependencies.modernmod]]
                    modId="minecraft"
                    mandatory=true
                    versionRange="[1.20.1,1.21)"
                    """.getBytes(StandardCharsets.UTF_8));
            jos.closeEntry();
        }
        assertNull(LegacyJarInspector.inspect(forge1201Jar), "Native Forge 1.20.1 jar must be left to Forge");

        Path fabricJar = tempDir.resolve("FabricMod.jar");
        try (JarOutputStream jos = new JarOutputStream(Files.newOutputStream(fabricJar))) {
            jos.putNextEntry(new JarEntry("fabric.mod.json"));
            jos.write("{\"schemaVersion\":1,\"id\":\"fabricmod\",\"version\":\"1.0.0\"}".getBytes(StandardCharsets.UTF_8));
            jos.closeEntry();
        }
        assertNull(LegacyJarInspector.inspect(fabricJar), "Fabric mod jar must be ignored");
    }

    // GTNH's late mixins: the config lists none, the mod's code does
    @Test
    void theTranslatedJarHoldsOnlyTheInterfacePartOfACodeListedMixin() throws IOException {
        Path plain = tempDir.resolve("plain.jar");
        writeModJar(plain, "com/example/hover/HoverMod", "Lcpw/mods/fml/common/Mod;", "Lcpw/mods/fml/common/Mod$EventHandler;",
                "cpw/mods/fml/common/event/FMLInitializationEvent", "hover", "Hover", "1.0", "1.7.10");
        Path legacyJar = tempDir.resolve("Hover-1.0.jar");
        try (JarFile in = new JarFile(plain.toFile()); JarOutputStream jos = new JarOutputStream(Files.newOutputStream(legacyJar))) {
            for (JarEntry e : java.util.Collections.list(in.entries())) {
                jos.putNextEntry(new JarEntry(e.getName()));
                jos.write(readBytes(in, e));
                jos.closeEntry();
            }
            Map<String, byte[]> added = Map.of(
                    "mixins.hover.late.json", "{\"package\":\"com.example.hover.mixins\",\"mixins\":[]}".getBytes(StandardCharsets.UTF_8),
                    "com/example/hover/Hover.class", hoverClass("com/example/hover/Hover", Opcodes.ACC_INTERFACE | Opcodes.ACC_ABSTRACT, false),
                    "com/example/hover/Browser.class", hoverClass("com/example/hover/Browser", Opcodes.ACC_SUPER, false),
                    "com/example/hover/mixins/MixinBrowser.class", hoverClass("com/example/hover/mixins/MixinBrowser", Opcodes.ACC_SUPER, true));
            for (var e : added.entrySet()) {
                jos.putNextEntry(new JarEntry(e.getKey()));
                jos.write(e.getValue());
                jos.closeEntry();
            }
        }

        Path outputJar = tempDir.resolve("translated-hover.jar");
        new LegacyJarTransformer(ShimIndex.empty(), getClass().getClassLoader()).transform(LegacyJarInspector.inspect(legacyJar), outputJar);

        try (JarFile jf = new JarFile(outputJar.toFile())) {
            var mixin = new org.objectweb.asm.tree.ClassNode();
            new ClassReader(readBytes(jf, jf.getJarEntry("com/example/hover/mixins/MixinBrowser.class"))).accept(mixin, 0);
            assertEquals(java.util.Set.of("<init>", "hovered"), mixin.methods.stream().map(m -> m.name).collect(java.util.stream.Collectors.toSet()));
        }
    }

    /** The interface with {@code hovered()}, the class a mixin adds it to, or that mixin with a patch beside it. */
    private static byte[] hoverClass(String name, int access, boolean mixin) {
        boolean itf = (access & Opcodes.ACC_INTERFACE) != 0;
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC | access, name, null, "java/lang/Object", mixin ? new String[] {"com/example/hover/Hover"} : null);
        if (mixin) {
            AnnotationVisitor targets = cw.visitAnnotation("Lorg/spongepowered/asm/mixin/Mixin;", false).visitArray("value");
            targets.visit(null, org.objectweb.asm.Type.getObjectType("com/example/hover/Browser"));
            targets.visitEnd();
            MethodVisitor patch = cw.visitMethod(Opcodes.ACC_PRIVATE, "extendTooltip", "(Lorg/spongepowered/asm/mixin/injection/invoke/arg/Args;)V", null, null);
            patch.visitAnnotation("Lorg/spongepowered/asm/mixin/injection/ModifyArgs;", true).visitEnd();
            patch.visitInsn(Opcodes.RETURN);
            patch.visitMaxs(0, 0);
        }
        if (!itf) {
            MethodVisitor init = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
            init.visitVarInsn(Opcodes.ALOAD, 0);
            init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
            init.visitInsn(Opcodes.RETURN);
            init.visitMaxs(0, 0);
        }
        if (itf || mixin) {
            MethodVisitor m = cw.visitMethod(Opcodes.ACC_PUBLIC | (itf ? Opcodes.ACC_ABSTRACT : 0), "hovered", "()Z", null, null);
            if (mixin) {
                m.visitInsn(Opcodes.ICONST_1);
                m.visitInsn(Opcodes.IRETURN);
                m.visitMaxs(0, 0);
            }
        }
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static void writeModJar(
            Path path,
            String internalClassName,
            String modAnnDesc,
            String eventHandlerDesc,
            String eventInternalName,
            String modId,
            String modName,
            String version,
            String mcVersion) throws IOException {
        ClassWriter cw = new ClassWriter(0);
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER, internalClassName, null, "java/lang/Object", null);
        AnnotationVisitor av = cw.visitAnnotation(modAnnDesc, true);
        av.visit("modid", modId);
        av.visit("name", modName);
        av.visit("version", version);
        av.visitEnd();

        MethodVisitor init = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitCode();
        init.visitVarInsn(Opcodes.ALOAD, 0);
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        init.visitInsn(Opcodes.RETURN);
        init.visitMaxs(1, 1);
        init.visitEnd();

        MethodVisitor handler = cw.visitMethod(Opcodes.ACC_PUBLIC, "onInit", "(L" + eventInternalName + ";)V", null, null);
        handler.visitAnnotation(eventHandlerDesc, true).visitEnd();
        handler.visitCode();
        handler.visitInsn(Opcodes.RETURN);
        handler.visitMaxs(0, 2);
        handler.visitEnd();
        cw.visitEnd();

        String mcmodInfo = "[{\"modid\":\"" + modId + "\",\"name\":\"" + modName + "\",\"version\":\"" + version
                + "\",\"mcversion\":\"" + mcVersion + "\"}]";

        try (JarOutputStream jos = new JarOutputStream(Files.newOutputStream(path))) {
            jos.putNextEntry(new JarEntry("mcmod.info"));
            jos.write(mcmodInfo.getBytes(StandardCharsets.UTF_8));
            jos.closeEntry();

            jos.putNextEntry(new JarEntry(internalClassName + ".class"));
            jos.write(cw.toByteArray());
            jos.closeEntry();
        }
    }

    private static String readString(JarFile jf, JarEntry entry) throws IOException {
        return new String(readBytes(jf, entry), StandardCharsets.UTF_8);
    }

    private static byte[] readBytes(JarFile jf, JarEntry entry) throws IOException {
        try (InputStream in = jf.getInputStream(entry)) {
            return in.readAllBytes();
        }
    }

    private static String extractClassDescriptors(byte[] classBytes) {
        StringBuilder sb = new StringBuilder();
        ClassReader cr = new ClassReader(classBytes);
        cr.accept(new org.objectweb.asm.ClassVisitor(Opcodes.ASM9) {
            @Override
            public AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
                sb.append(descriptor).append('\n');
                return null;
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                sb.append(descriptor).append('\n');
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public AnnotationVisitor visitAnnotation(String desc, boolean vis) {
                        sb.append(desc).append('\n');
                        return null;
                    }
                };
            }
        }, 0);
        return sb.toString();
    }
}
