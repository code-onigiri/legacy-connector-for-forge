package dev.modding.legacyconnector.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * An add-on made for another version of its base mod: the base mod runs the add-on's plugin inside its own init, the plugin names a class the
 * base mod no longer has. That is the add-on's failure, not the base mod's, and not a missing layer API (#720).
 */
class ModApiMismatchTest {
    /** The class the JVM tests below link against. */
    public static final class Api {
        public static int present;
    }

    private static LegacyModRecord mod(String id, String version) {
        var meta = new JsonObject();
        meta.addProperty("modernId", id);
        meta.addProperty("version", version);
        return new LegacyModRecord("1.12.2", id, "example.Main", null, null, meta);
    }

    private static final ModApiMismatch.Side BASE = new ModApiMismatch.Side(mod("base", "2.0"), "base", Set.of("com.dev.base", "com.dev.base.entity"), "com.dev.base");
    private static final ModApiMismatch.Side ADDON = new ModApiMismatch.Side(mod("addon", "1.11"), "addon", Set.of("com.dev.addon"), "com.dev.addon");
    private static final List<ModApiMismatch.Side> MODS = List.of(BASE, ADDON);

    private static StackTraceElement frame(String module, String cls) {
        return new StackTraceElement(null, module, null, cls, "m", null, -1);
    }

    private static <T extends Throwable> T at(T t, StackTraceElement... frames) {
        t.setStackTrace(frames);
        return t;
    }

    private static final StackTraceElement IN_BASE = frame("base", "com.dev.base.Integrations");
    private static final StackTraceElement IN_ADDON = frame("addon", "com.dev.addon.Plugin");
    private static final StackTraceElement IN_LOADER = frame("java.base", "java.lang.ClassLoader");

    private static NoClassDefFoundError gone(String name) {
        var e = new NoClassDefFoundError(name);
        e.initCause(new ClassNotFoundException(name.replace('/', '.')));
        return e;
    }

    @Test
    void aPluginRunByItsBaseModIsTheOneThatDoesNotFit() {
        var error = at(gone("com/dev/base/entity/OldBoss"), IN_LOADER, IN_ADDON, IN_BASE);
        // the lifecycle wraps what a handler method threw
        var clash = ModApiMismatch.find(BASE, new RuntimeException(error), MODS);
        assertNotNull(clash);
        assertSame(ADDON.mod(), clash.user());
        assertSame(BASE.mod(), clash.provider());
        assertEquals("com.dev.base.entity.OldBoss", clash.missing());
        assertEquals("addon was made for another version of base (base 2.0 is installed)", clash.sentence());
    }

    @Test
    void theAddOnsOwnStepAndAPackageThatIsGoneToo() {
        var clash = ModApiMismatch.find(ADDON, at(gone("com/dev/base/lib/item/ItemMetadata"), IN_LOADER, IN_ADDON), MODS);
        assertNotNull(clash);
        assertSame(ADDON.mod(), clash.user());
        assertSame(BASE.mod(), clash.provider());
    }

    @Test
    void theMessageNamesTheTwoModsInsteadOfTheLayer() {
        var error = at(gone("com/dev/base/entity/OldBoss"), IN_ADDON);
        var clash = ModApiMismatch.find(ADDON, error, MODS);
        String message = new LegacyModException(ADDON.mod(), "preInit", error, clash).getMessage();
        assertTrue(message.contains("addon was made for another version of base"), message);
        assertFalse(message.contains("does not implement this legacy API"), message);
        assertTrue(new LegacyModException(ADDON.mod(), "preInit", error, null).getMessage().contains("does not implement this legacy API"));
    }

    @Test
    void otherFailuresKeepTheirMeaning() {
        // a layer class, an uninstalled mod's class, the base mod's own missing class, a class that failed to start, no linkage error
        assertNull(ModApiMismatch.find(BASE, at(gone("legacyconnector/v1_12_2/net/minecraft/Gone"), IN_ADDON, IN_BASE), MODS));
        assertNull(ModApiMismatch.find(ADDON, at(gone("com/other/Api"), IN_ADDON), MODS));
        assertNull(ModApiMismatch.find(BASE, at(gone("com/dev/base/entity/OldBoss"), IN_BASE), MODS));
        assertNull(ModApiMismatch.find(ADDON, at(new NoClassDefFoundError("Could not initialize class com.dev.base.entity.Boss"), IN_ADDON), MODS));
        assertNull(ModApiMismatch.find(BASE, at(new IllegalStateException("com.dev.base.entity.OldBoss"), IN_ADDON), MODS));
        // the class exists and its loading failed for another reason (a client class on a dedicated server)
        var client = at(new NoClassDefFoundError("com/dev/base/entity/Boss"), IN_ADDON);
        client.initCause(new RuntimeException("Attempted to load class for invalid dist DEDICATED_SERVER"));
        assertNull(ModApiMismatch.find(ADDON, client, MODS));
    }

    /** What this JVM really says for a missing method (with an object and a primitive return type) and a missing field. */
    @Test
    void theOwnerIsReadFromTheJvmsOwnMessages() throws Exception {
        String api = Api.class.getName();
        String pkg = Api.class.getPackageName();
        var owner = new ModApiMismatch.Side(mod("base", "2.0"), "base", Set.of(pkg), pkg);
        for (int kind = 0; kind < 3; kind++) {
            Runnable r = caller(kind);
            LinkageError e = assertThrows(LinkageError.class, r::run);
            var clash = ModApiMismatch.find(ADDON, e, List.of(owner, ADDON));
            assertNotNull(clash, e.toString());
            assertEquals(api, clash.missing(), e.toString());
        }
    }

    private static Runnable caller(int kind) throws Exception {
        String api = Api.class.getName().replace('.', '/');
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "gen/Caller", null, "java/lang/Object", new String[] {"java/lang/Runnable"});
        MethodVisitor init = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitVarInsn(Opcodes.ALOAD, 0);
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        init.visitInsn(Opcodes.RETURN);
        init.visitMaxs(0, 0);
        MethodVisitor run = cw.visitMethod(Opcodes.ACC_PUBLIC, "run", "()V", null, null);
        if (kind == 0) run.visitMethodInsn(Opcodes.INVOKESTATIC, api, "gone", "()Ljava/util/Map;", false);
        else if (kind == 1) run.visitMethodInsn(Opcodes.INVOKESTATIC, api, "gone", "()I", false);
        else run.visitFieldInsn(Opcodes.GETSTATIC, api, "gone", "Ljava/lang/String;");
        run.visitInsn(Opcodes.POP);
        run.visitInsn(Opcodes.RETURN);
        run.visitMaxs(0, 0);
        byte[] bytes = cw.toByteArray();
        ClassLoader loader = new ClassLoader(ModApiMismatchTest.class.getClassLoader()) {
            @Override
            protected Class<?> findClass(String name) {
                return defineClass(name, bytes, 0, bytes.length);
            }
        };
        return (Runnable) loader.loadClass("gen.Caller").getDeclaredConstructor().newInstance();
    }
}
