package dev.modding.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.modding.legacyconnector.compat.jdk.AbstractLoggerWrapper;
import java.util.ArrayList;
import java.util.List;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.message.Message;
import org.apache.logging.log4j.message.SimpleMessage;
import org.apache.logging.log4j.spi.ExtendedLoggerWrapper;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;
import org.objectweb.asm.tree.ClassNode;

/** Library API the game's copies lack, translated as in a mod and run against those copies. */
public class NewerLibraryApiTest {
    private static final String MAP = "it/unimi/dsi/fastutil/ints/Int2ObjectOpenHashMap";
    private static final String CONSUMER = "it/unimi/dsi/fastutil/ints/IntObjectBiConsumer";

    public static final List<String> SEEN = new ArrayList<>();

    public static void see(int key, Object value) {
        SEEN.add(key + "=" + value);
    }

    /** {@code class IdMap extends Int2ObjectOpenHashMap { void register() { forEach(NewerLibraryApiTest::see); } }} */
    private static byte[] idMap() {
        String self = "example/IdMap";
        String test = Type.getInternalName(NewerLibraryApiTest.class);
        ClassWriter w = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        w.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, self, null, MAP, null);
        MethodVisitor init = w.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitVarInsn(Opcodes.ALOAD, 0);
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, MAP, "<init>", "()V", false);
        init.visitInsn(Opcodes.RETURN);
        init.visitMaxs(0, 0);
        MethodVisitor m = w.visitMethod(Opcodes.ACC_PUBLIC, "register", "()V", null, null);
        m.visitVarInsn(Opcodes.ALOAD, 0);
        m.visitInvokeDynamicInsn("accept", "()L" + CONSUMER + ";",
                new Handle(Opcodes.H_INVOKESTATIC, "java/lang/invoke/LambdaMetafactory", "metafactory",
                        "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodType;"
                                + "Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;", false),
                Type.getType("(ILjava/lang/Object;)V"),
                new Handle(Opcodes.H_INVOKESTATIC, test, "see", "(ILjava/lang/Object;)V", false),
                Type.getType("(ILjava/lang/Object;)V"));
        m.visitMethodInsn(Opcodes.INVOKEVIRTUAL, self, "forEach", "(L" + CONSUMER + ";)V", false);
        m.visitInsn(Opcodes.RETURN);
        m.visitMaxs(0, 0);
        w.visitEnd();
        return w.toByteArray();
    }

    // GregTech's MaterialsIDMap
    @Test
    @SuppressWarnings("unchecked")
    void unboxedForEachOfAMapSubclassRunsOnTheGamesFastutil() throws Exception {
        ClassNode node = new ClassNode();
        new ClassReader(idMap()).accept(new ClassRemapper(node, new SimpleRemapper(LegacyRemapper.JDK_RELOCATIONS)), 0);
        assertEquals(1, JavaCompatRedirects.apply(node));
        ClassWriter w = new ClassWriter(0);
        node.accept(w);
        byte[] translated = w.toByteArray();
        Class<?> type = new ClassLoader(getClass().getClassLoader()) {
            Class<?> define() {
                return defineClass("example.IdMap", translated, 0, translated.length);
            }
        }.define();

        SEEN.clear();
        var map = (java.util.Map<Integer, Object>) type.getConstructor().newInstance();
        map.put(7, "iron");
        type.getMethod("register").invoke(map);

        assertEquals(List.of("7=iron"), SEEN);
    }

    // the SLF4J binding UniLib shades
    @Test
    void beta9LoggerWrapperPassesTheMessageOn() {
        List<String> logged = new ArrayList<>();
        var target = new ExtendedLoggerWrapper(null, "target", null) {
            @Override
            public void logMessage(String fqcn, Level level, Marker marker, Message message, Throwable t) {
                logged.add(fqcn + " " + level + " " + message.getFormattedMessage());
            }
        };

        new AbstractLoggerWrapper(target, "unilib", null).log((Marker) null, "caller", Level.WARN, new SimpleMessage("hello"), null);

        assertEquals(List.of("caller WARN hello"), logged);
    }
}
