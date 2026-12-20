package dev.modding.legacyconnector.core.terrain;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Offline look at a legacy chunk provider's bytecode: does it contain the standard height-noise terrain algorithm (vanilla
 * {@code ChunkProviderGenerate}'s, which most mods copied for their dimensions)? The markers are its constants and the
 * biome reads it is built on; the runtime probe of the version adapter then checks the terrain it actually produces.
 */
public final class TerrainBytecodeScan {
    private TerrainBytecodeScan() {}

    /** What the class chain contains. */
    public record Markers(boolean readable, boolean noiseScale, boolean parabolicField, boolean biomesForGeneration, boolean biomeHeights,
            List<String> mapGenFields) {
        public boolean standard() {
            return readable && noiseScale && parabolicField && biomesForGeneration && biomeHeights;
        }

        /** The missing markers, for the verdict line. */
        public String missing() {
            if (!readable) return "class bytes not readable";
            List<String> out = new ArrayList<>();
            if (!noiseScale) out.add("no 684.412 noise scale");
            if (!parabolicField) out.add("no parabolic biome blend");
            if (!biomesForGeneration) out.add("no getBiomesForGeneration call");
            if (!biomeHeights) out.add("no biome height reads");
            return String.join(", ", out);
        }
    }

    /**
     * Scans {@code cls} and its superclasses up to (not including) {@code stop}. {@code biomeMethods}/{@code heightFields} name
     * the biome layout method and the biome height fields of the legacy version (deobfuscated and SRG names).
     */
    public static Markers scan(Class<?> cls, Class<?> stop, Set<String> biomeMethods, Set<String> heightFields) {
        boolean[] m = new boolean[5];
        m[0] = true;
        boolean sawFloat02 = false, sawFloat10 = false;
        List<String> mapGens = new ArrayList<>();
        boolean[] f = new boolean[2];
        for (Class<?> c = cls; c != null && c != stop && c != Object.class; c = c.getSuperclass()) {
            byte[] bytes = bytes(c);
            if (bytes == null) {
                m[0] = false;
                break;
            }
            new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
                    if (descriptor.contains("MapGen")) mapGens.add(name);
                    return null;
                }

                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitLdcInsn(Object value) {
                            if (value instanceof Double d && Math.abs(d - 684.412) < 1e-9) m[1] = true;
                            if (value instanceof Float x && Math.abs(x - 0.2F) < 1e-7) f[0] = true;
                            if (value instanceof Float x && x == 10.0F) f[1] = true;
                        }

                        @Override
                        public void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean isInterface) {
                            if (biomeMethods.contains(name)) m[3] = true;
                        }

                        @Override
                        public void visitFieldInsn(int opcode, String owner, String name, String descriptor) {
                            if (opcode == Opcodes.GETFIELD && heightFields.contains(name)) m[4] = true;
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        sawFloat02 = f[0];
        sawFloat10 = f[1];
        m[2] = sawFloat02 && sawFloat10;
        return new Markers(m[0], m[1], m[2], m[3], m[4], List.copyOf(mapGens));
    }

    /**
     * The fields whose type descriptor contains {@code typePart} in the order the methods named {@code methods} first read them
     * (subclass first, then its superclasses): the order a chunk provider runs its map generators in. Empty when unreadable.
     */
    public static List<String> fieldReadOrder(Class<?> cls, Set<String> methods, String typePart) {
        List<String> order = new ArrayList<>();
        for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass()) {
            byte[] bytes = bytes(c);
            if (bytes == null) break;
            new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    if (!methods.contains(name)) return null;
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitFieldInsn(int opcode, String owner, String fieldName, String fieldDescriptor) {
                            if ((opcode == Opcodes.GETFIELD || opcode == Opcodes.GETSTATIC) && fieldDescriptor.contains(typePart) && !order.contains(fieldName)) {
                                order.add(fieldName);
                            }
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            if (!order.isEmpty()) break; // the most derived provideChunk is the one that runs
        }
        return order;
    }

    private static byte[] bytes(Class<?> c) {
        String resource = c.getName().replace('.', '/') + ".class";
        ClassLoader loader = c.getClassLoader();
        try (InputStream in = loader != null ? loader.getResourceAsStream(resource) : ClassLoader.getSystemResourceAsStream(resource)) {
            return in == null ? null : in.readAllBytes();
        } catch (Exception e) {
            return null;
        }
    }
}
