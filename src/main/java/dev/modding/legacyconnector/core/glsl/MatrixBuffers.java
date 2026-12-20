package dev.modding.legacyconnector.core.glsl;

import java.nio.ByteOrder;
import java.nio.DoubleBuffer;
import java.nio.FloatBuffer;
import org.joml.Matrix4d;
import org.joml.Matrix4f;

/**
 * Matrices moved between JOML and a buffer a legacy mod passed to an emulated GL call ({@code glGetFloat(GL_MODELVIEW_MATRIX, buf)},
 * {@code glLoadMatrix}, {@code glMultMatrix}, {@code gluProject}). LWJGL 2 accepted any buffer there. JOML's fast path writes and reads
 * at the buffer's raw address and assumes a direct buffer in native byte order: for a heap buffer ({@code FloatBuffer.allocate(16)}) that
 * address is the array offset, so a store wrote to absolute address 16 and killed the JVM; a direct buffer in the other byte order read
 * swapped bytes. Those buffers go through an array instead, element by element at the buffer's position, which is left unchanged.
 */
public final class MatrixBuffers {
    private MatrixBuffers() {
    }

    private static boolean fast(FloatBuffer b) {
        return b.isDirect() && b.order() == ByteOrder.nativeOrder();
    }

    private static boolean fast(DoubleBuffer b) {
        return b.isDirect() && b.order() == ByteOrder.nativeOrder();
    }

    /** Stores {@code m} (column-major) into {@code out} at its position. */
    public static void put(Matrix4f m, FloatBuffer out) {
        int p = out.position();
        if (fast(out)) {
            m.get(p, out);
            return;
        }
        float[] a = m.get(new float[16]);
        for (int i = 0; i < 16; i++) out.put(p + i, a[i]);
    }

    /** The matrix (column-major) at the position of {@code in}. */
    public static Matrix4f read(FloatBuffer in) {
        int p = in.position();
        if (fast(in)) return new Matrix4f().set(p, in);
        float[] a = new float[16];
        for (int i = 0; i < 16; i++) a[i] = in.get(p + i);
        return new Matrix4f().set(a);
    }

    /** The matrix (column-major) at the position of {@code in}, in single precision. */
    public static Matrix4f read(DoubleBuffer in) {
        int p = in.position();
        if (fast(in)) return new Matrix4f(new Matrix4d().set(p, in));
        double[] a = new double[16];
        for (int i = 0; i < 16; i++) a[i] = in.get(p + i);
        return new Matrix4f(new Matrix4d().set(a));
    }
}
